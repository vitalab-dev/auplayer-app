package com.example.data.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.widget.MusicWidgetStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class HeadsetBatteryInfo(
    val isConnected: Boolean = false,
    val isBluetooth: Boolean = false,
    val mainBattery: Int = -1,
    val leftBattery: Int = -1,
    val rightBattery: Int = -1,
    val caseBattery: Int = -1
) {
    fun hasAnyBattery(): Boolean {
        return mainBattery in 0..100 ||
            leftBattery in 0..100 ||
            rightBattery in 0..100 ||
            caseBattery in 0..100
    }
}

object HeadsetBatteryMonitor {

    private const val ACTION_BATTERY_LEVEL_CHANGED =
        "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val EXTRA_BATTERY_LEVEL =
        "android.bluetooth.device.extra.BATTERY_LEVEL"
    private const val ACTION_HF_INDICATORS_VALUE_CHANGED =
        "android.bluetooth.headset.action.HF_INDICATORS_VALUE_CHANGED"
    private const val EXTRA_HF_INDICATORS_IND_ID =
        "android.bluetooth.headset.extra.HF_INDICATORS_IND_ID"
    private const val EXTRA_HF_INDICATORS_IND_VALUE =
        "android.bluetooth.headset.extra.HF_INDICATORS_IND_VALUE"
    private const val PROFILE_LE_AUDIO = 22
    private const val HF_INDICATOR_BATTERY_LEVEL = 2

    private const val METADATA_UNTETHERED_LEFT_BATTERY = 10
    private const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
    private const val METADATA_UNTETHERED_CASE_BATTERY = 12
    private const val METADATA_MAIN_BATTERY = 18

    private val UUID_BATTERY_SERVICE = UUID.fromString("0000180F-0000-1000-8000-00805F9B34FB")
    private val UUID_BATTERY_LEVEL_CHAR = UUID.fromString("00002A19-0000-1000-8000-00805F9B34FB")
    private val PARCEL_UUID_BATTERY_SERVICE = ParcelUuid(UUID_BATTERY_SERVICE)

    private const val PROBE_COOLDOWN_MS = 25_000L
    private const val BLE_SCAN_DURATION_MS = 2_500L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val bleScanActive = AtomicBoolean(false)

    private val broadcastBatteryByAddress = ConcurrentHashMap<String, Int>()
    private val gattBatteryByAddress = ConcurrentHashMap<String, Int>()
    private val lastGattProbeAt = ConcurrentHashMap<String, Long>()

    @Volatile
    private var lastBleScanAt: Long = 0L

    @Volatile
    private var lastBroadcastMainBattery: Int = -1

    fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasBluetoothScanPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_ADMIN
                ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun ensureStarted(context: Context) {
        val appContext = context.applicationContext
        if (started.compareAndSet(false, true)) {
            registerAudioCallback(appContext)
            registerReceivers(appContext)
        }
        refreshAsync(appContext)
    }

    fun refreshAsync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            refreshNow(appContext)
        }
    }

    suspend fun refreshNow(context: Context) {
        val appContext = context.applicationContext
        val info = readCurrentHeadsetInfo(appContext)
        MusicWidgetStateStore.saveHeadsetBatteryAndRefresh(
            context = appContext,
            connected = info.isConnected,
            isBluetooth = info.isBluetooth,
            battery = info.mainBattery,
            leftBattery = info.leftBattery,
            rightBattery = info.rightBattery,
            caseBattery = info.caseBattery
        )
        if (info.isBluetooth && hasBluetoothPermission(appContext)) {
            queryProfilesAsync(
                context = appContext,
                fallbackNames = readConnectedBtDeviceNames(appContext),
                needActiveBleFallback = !info.hasAnyBattery()
            )
        }
    }

    private fun registerAudioCallback(appContext: Context) {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            audioManager.registerAudioDeviceCallback(
                object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                        refreshAsync(appContext)
                    }

                    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                        refreshAsync(appContext)
                    }
                },
                Handler(Looper.getMainLooper())
            )
        }
    }

    private fun registerReceivers(appContext: Context) {
        val filter = IntentFilter().apply {
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
            addAction(ACTION_HF_INDICATORS_VALUE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(Intent.ACTION_HEADSET_PLUG)
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val safeIntent = intent ?: return
                when (safeIntent.action) {
                    ACTION_BATTERY_LEVEL_CHANGED -> {
                        val level = safeIntent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                        val device = getBluetoothDeviceExtra(safeIntent)
                        if (level in 0..100) {
                            lastBroadcastMainBattery = level
                            safeAddress(appContext, device)?.let { addr ->
                                broadcastBatteryByAddress[addr] = level
                            }
                        } else if (device != null) {
                            safeAddress(appContext, device)?.let { addr ->
                                broadcastBatteryByAddress.remove(addr)
                            }
                        }
                    }

                    ACTION_HF_INDICATORS_VALUE_CHANGED -> {
                        val indId = safeIntent.getIntExtra(EXTRA_HF_INDICATORS_IND_ID, -1)
                        if (indId == HF_INDICATOR_BATTERY_LEVEL) {
                            val level = safeIntent.getIntExtra(EXTRA_HF_INDICATORS_IND_VALUE, -1)
                            val device = getBluetoothDeviceExtra(safeIntent)
                            if (level in 0..100) {
                                lastBroadcastMainBattery = level
                                safeAddress(appContext, device)?.let { addr ->
                                    broadcastBatteryByAddress[addr] = level
                                }
                            }
                        }
                    }

                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        val device = getBluetoothDeviceExtra(safeIntent)
                        safeAddress(appContext, device)?.let { addr ->
                            broadcastBatteryByAddress.remove(addr)
                            gattBatteryByAddress.remove(addr)
                        }
                        if (!hasAnyBtOutput(appContext)) {
                            lastBroadcastMainBattery = -1
                        }
                    }

                    BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED,
                    BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
                    BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                        val state = safeIntent.getIntExtra(
                            BluetoothProfile.EXTRA_STATE,
                            BluetoothProfile.STATE_DISCONNECTED
                        )
                        if (state == BluetoothProfile.STATE_DISCONNECTED && !hasAnyBtOutput(appContext)) {
                            lastBroadcastMainBattery = -1
                        }
                    }
                }
                refreshAsync(appContext)
            }
        }

        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun getBluetoothDeviceExtra(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeAddress(context: Context, device: BluetoothDevice?): String? {
        if (device == null) return null
        return runCatching {
            if (hasBluetoothPermission(context)) device.address else null
        }.getOrNull()
    }

    private fun readConnectedBtDeviceNames(context: Context): Set<String> {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return emptySet()
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter { isBluetoothOutputType(it.type) }
            .mapNotNull { it.productName?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            .toSet()
    }

    private fun hasAnyBtOutput(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .any { isBluetoothOutputType(it.type) }
    }

    @SuppressLint("MissingPermission")
    private fun readStickyBatteryBroadcast(context: Context) {
        val sticky = runCatching {
            ContextCompat.registerReceiver(
                context,
                null,
                IntentFilter(ACTION_BATTERY_LEVEL_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
        }.getOrNull() ?: return

        val level = sticky.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
        if (level in 0..100) {
            lastBroadcastMainBattery = level
            val device = getBluetoothDeviceExtra(sticky)
            safeAddress(context, device)?.let { addr ->
                broadcastBatteryByAddress[addr] = level
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun readCurrentHeadsetInfo(context: Context): HeadsetBatteryInfo {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return HeadsetBatteryInfo()

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val btDevices = outputs.filter { isBluetoothOutputType(it.type) }
        val wiredConnected = outputs.any { isWiredOutputType(it.type) }
        val btConnected = btDevices.isNotEmpty()

        if (!btConnected && !wiredConnected) {
            lastBroadcastMainBattery = -1
            return HeadsetBatteryInfo(isConnected = false)
        }

        if (!btConnected) {
            return HeadsetBatteryInfo(
                isConnected = true,
                isBluetooth = false
            )
        }

        readStickyBatteryBroadcast(context)

        val btProductNames = btDevices
            .mapNotNull { it.productName?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            .toSet()

        if (hasBluetoothPermission(context)) {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter
            if (adapter != null && adapter.isEnabled) {
                val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
                val activeDevice = selectBestConnectedDevice(
                    context = context,
                    devices = bonded,
                    btProductNames = btProductNames,
                    requireConnectedCheck = true
                )
                if (activeDevice != null) {
                    val info = extractInfoFromBluetoothDevice(context, activeDevice)
                    if (!info.hasAnyBattery()) {
                        readGattBatteryIfNeeded(context, activeDevice)
                    }
                    return info
                }
            }
        }

        // Fallback to cached broadcast level
        val fallbackMain = lastBroadcastMainBattery.takeIf { it in 0..100 } ?: -1
        return HeadsetBatteryInfo(
            isConnected = true,
            isBluetooth = true,
            mainBattery = fallbackMain
        )
    }

    @SuppressLint("MissingPermission")
    private fun queryProfilesAsync(
        context: Context,
        fallbackNames: Set<String>,
        needActiveBleFallback: Boolean
    ) {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
        val adapter = btManager.adapter ?: return
        if (!adapter.isEnabled) return

        val profiles = buildList {
            add(BluetoothProfile.A2DP)
            add(BluetoothProfile.HEADSET)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(PROFILE_LE_AUDIO)
            }
        }

        for (profile in profiles) {
            runCatching {
                adapter.getProfileProxy(
                    context,
                    object : BluetoothProfile.ServiceListener {
                        override fun onServiceConnected(profileId: Int, proxy: BluetoothProfile?) {
                            if (proxy == null) return
                            scope.launch {
                                runCatching {
                                    val candidates = LinkedHashSet<BluetoothDevice>()
                                    getActiveDeviceReflection(proxy)?.let { candidates.add(it) }
                                    proxy.connectedDevices?.let { candidates.addAll(it) }

                                    val chosen = selectBestConnectedDevice(
                                        context = context,
                                        devices = candidates,
                                        btProductNames = fallbackNames,
                                        requireConnectedCheck = false
                                    )
                                    if (chosen != null && hasAnyBtOutput(context)) {
                                        val info = extractInfoFromBluetoothDevice(context, chosen)
                                        if (info.hasAnyBattery()) {
                                            MusicWidgetStateStore.saveHeadsetBatteryAndRefresh(
                                                context = context,
                                                connected = true,
                                                isBluetooth = true,
                                                battery = info.mainBattery,
                                                leftBattery = info.leftBattery,
                                                rightBattery = info.rightBattery,
                                                caseBattery = info.caseBattery
                                            )
                                        } else if (needActiveBleFallback) {
                                            readGattBatteryIfNeeded(context, chosen)
                                            startBleBatteryScanIfNeeded(
                                                context = context,
                                                targetAddresses = candidates.mapNotNull {
                                                    safeAddress(context, it)
                                                }.toSet(),
                                                targetNames = fallbackNames
                                            )
                                        }
                                    }
                                }
                                runCatching { adapter.closeProfileProxy(profileId, proxy) }
                            }
                        }

                        override fun onServiceDisconnected(profileId: Int) = Unit
                    },
                    profile
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun selectBestConnectedDevice(
        context: Context,
        devices: Collection<BluetoothDevice>,
        btProductNames: Set<String>,
        requireConnectedCheck: Boolean
    ): BluetoothDevice? {
        if (devices.isEmpty()) return null

        val activeCandidates = if (requireConnectedCheck) {
            devices.filter { dev ->
                isDeviceConnectedReflection(dev) || matchesProductName(context, dev, btProductNames)
            }
        } else {
            devices.toList()
        }
        if (activeCandidates.isEmpty()) return null

        // Score candidates: name match + valid battery + audio device class
        return activeCandidates.maxByOrNull { dev ->
            val nameScore = if (matchesProductName(context, dev, btProductNames)) 100 else 0
            val info = extractInfoFromBluetoothDevice(context, dev)
            val battScore = if (info.hasAnyBattery()) 50 else 0
            val classScore = if (isAudioBluetoothClass(context, dev)) 10 else 0
            val connectedScore = if (isDeviceConnectedReflection(dev)) 5 else 0
            nameScore + battScore + classScore + connectedScore
        }
    }

    @SuppressLint("MissingPermission")
    private fun matchesProductName(
        context: Context,
        device: BluetoothDevice,
        btProductNames: Set<String>
    ): Boolean {
        if (btProductNames.isEmpty() || !hasBluetoothPermission(context)) return false
        val devName = runCatching { device.name?.trim() }.getOrNull().orEmpty()
        if (devName.isEmpty()) return false
        return btProductNames.any {
            it.equals(devName, ignoreCase = true) ||
                it.contains(devName, ignoreCase = true) ||
                devName.contains(it, ignoreCase = true)
        }
    }

    @SuppressLint("MissingPermission")
    private fun isAudioBluetoothClass(context: Context, device: BluetoothDevice): Boolean {
        if (!hasBluetoothPermission(context)) return true
        val major = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
        return major == android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO || major == null
    }

    private fun extractInfoFromBluetoothDevice(
        context: Context,
        device: BluetoothDevice
    ): HeadsetBatteryInfo {
        val reflectionBattery = readBatteryLevelReflection(device)
        val metadataMain = readMetadataInt(device, METADATA_MAIN_BATTERY)
        val addr = safeAddress(context, device)
        val cachedBroadcastForAddr = if (addr != null) broadcastBatteryByAddress[addr] ?: -1 else -1
        val cachedGattForAddr = if (addr != null) gattBatteryByAddress[addr] ?: -1 else -1

        val left = readMetadataInt(device, METADATA_UNTETHERED_LEFT_BATTERY)
        val right = readMetadataInt(device, METADATA_UNTETHERED_RIGHT_BATTERY)
        val caseBatt = readMetadataInt(device, METADATA_UNTETHERED_CASE_BATTERY)

        val resolvedMain = when {
            reflectionBattery in 0..100 -> reflectionBattery
            metadataMain in 0..100 -> metadataMain
            cachedBroadcastForAddr in 0..100 -> cachedBroadcastForAddr
            cachedGattForAddr in 0..100 -> cachedGattForAddr
            left in 0..100 && right in 0..100 -> minOf(left, right)
            left in 0..100 -> left
            right in 0..100 -> right
            lastBroadcastMainBattery in 0..100 -> lastBroadcastMainBattery
            else -> -1
        }

        return HeadsetBatteryInfo(
            isConnected = true,
            isBluetooth = true,
            mainBattery = resolvedMain,
            leftBattery = left,
            rightBattery = right,
            caseBattery = caseBatt
        )
    }

    @SuppressLint("MissingPermission")
    private fun readGattBatteryIfNeeded(context: Context, device: BluetoothDevice) {
        if (!hasBluetoothPermission(context)) return
        val addr = safeAddress(context, device) ?: return
        val now = SystemClock.elapsedRealtime()
        val prevProbe = lastGattProbeAt[addr] ?: 0L
        if (now - prevProbe < PROBE_COOLDOWN_MS) return
        lastGattProbeAt[addr] = now

        runCatching {
            val gattHolder = arrayOfNulls<BluetoothGatt>(1)
            val callback = object : BluetoothGattCallback() {
                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                        runCatching { gatt.discoverServices() }
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        runCatching { gatt.close() }
                    }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        runCatching {
                            gatt.disconnect()
                            gatt.close()
                        }
                        return
                    }
                    val batteryChar = gatt.getService(UUID_BATTERY_SERVICE)
                        ?.getCharacteristic(UUID_BATTERY_LEVEL_CHAR)
                    if (batteryChar != null) {
                        runCatching { gatt.readCharacteristic(batteryChar) }
                    } else {
                        runCatching {
                            gatt.disconnect()
                            gatt.close()
                        }
                    }
                }

                @Deprecated("Deprecated in API 33")
                override fun onCharacteristicRead(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                    status: Int
                ) {
                    if (status == BluetoothGatt.GATT_SUCCESS &&
                        characteristic.uuid == UUID_BATTERY_LEVEL_CHAR
                    ) {
                        @Suppress("DEPRECATION")
                        val bytes = characteristic.value
                        val level = bytes?.firstOrNull()?.toInt()?.and(0xFF) ?: -1
                        if (level in 0..100) {
                            gattBatteryByAddress[addr] = level
                            refreshAsync(context)
                        }
                    }
                    runCatching {
                        gatt.disconnect()
                        gatt.close()
                    }
                }

                override fun onCharacteristicRead(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                    value: ByteArray,
                    status: Int
                ) {
                    if (status == BluetoothGatt.GATT_SUCCESS &&
                        characteristic.uuid == UUID_BATTERY_LEVEL_CHAR
                    ) {
                        val level = value.firstOrNull()?.toInt()?.and(0xFF) ?: -1
                        if (level in 0..100) {
                            gattBatteryByAddress[addr] = level
                            refreshAsync(context)
                        }
                    }
                    runCatching {
                        gatt.disconnect()
                        gatt.close()
                    }
                }
            }

            gattHolder[0] = device.connectGatt(
                context.applicationContext,
                false,
                callback,
                BluetoothDevice.TRANSPORT_LE
            )

            scope.launch {
                delay(4_500L)
                runCatching {
                    gattHolder[0]?.disconnect()
                    gattHolder[0]?.close()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBleBatteryScanIfNeeded(
        context: Context,
        targetAddresses: Set<String>,
        targetNames: Set<String>
    ) {
        if (!hasBluetoothScanPermission(context)) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastBleScanAt < PROBE_COOLDOWN_MS) return
        if (!bleScanActive.compareAndSet(false, true)) return
        lastBleScanAt = now

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val scanner = btManager?.adapter?.bluetoothLeScanner
        if (scanner == null) {
            bleScanActive.set(false)
            return
        }

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                val res = result ?: return
                val resAddr = runCatching { res.device?.address }.getOrNull()
                val resName = runCatching {
                    res.scanRecord?.deviceName ?: if (hasBluetoothPermission(context)) res.device?.name else null
                }.getOrNull()?.trim()

                val matchesDevice = (resAddr != null && targetAddresses.contains(resAddr)) ||
                    (!resName.isNullOrEmpty() && targetNames.any {
                        it.equals(resName, ignoreCase = true) ||
                            it.contains(resName, ignoreCase = true) ||
                            resName.contains(it, ignoreCase = true)
                    })
                if (!matchesDevice) return

                val battServiceData = res.scanRecord?.getServiceData(PARCEL_UUID_BATTERY_SERVICE)
                val level = battServiceData?.firstOrNull()?.toInt()?.and(0xFF) ?: -1
                if (level in 0..100) {
                    if (resAddr != null) {
                        gattBatteryByAddress[resAddr] = level
                    }
                    lastBroadcastMainBattery = level
                    refreshAsync(context)
                    runCatching { scanner.stopScan(this) }
                    bleScanActive.set(false)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                bleScanActive.set(false)
            }
        }

        runCatching {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, scanCallback)
            scope.launch {
                delay(BLE_SCAN_DURATION_MS)
                runCatching { scanner.stopScan(scanCallback) }
                bleScanActive.set(false)
            }
        }.onFailure {
            bleScanActive.set(false)
        }
    }

    private fun getActiveDeviceReflection(proxy: BluetoothProfile): BluetoothDevice? {
        return runCatching {
            val method = proxy.javaClass.getMethod("getActiveDevice")
            method.invoke(proxy) as? BluetoothDevice
        }.getOrNull()
    }

    private fun isDeviceConnectedReflection(device: BluetoothDevice): Boolean {
        return runCatching {
            val method = device.javaClass.getMethod("isConnected")
            (method.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
    }

    private fun readBatteryLevelReflection(device: BluetoothDevice): Int {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val level = method.invoke(device) as? Int ?: -1
            if (level in 0..100) level else -1
        }.getOrDefault(-1)
    }

    private fun readMetadataInt(device: BluetoothDevice, key: Int): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return -1
        return runCatching {
            val method = device.javaClass.getMethod("getMetadata", Int::class.javaPrimitiveType)
            val bytes = method.invoke(device, key) as? ByteArray ?: return -1
            val raw = String(bytes, Charsets.UTF_8).trim().removeSuffix("%")
            val parsed = raw.toIntOrNull()
            when {
                parsed != null && parsed in 0..100 -> parsed
                bytes.size == 1 && (bytes[0].toInt() and 0xFF) in 0..100 -> bytes[0].toInt() and 0xFF
                else -> -1
            }
        }.getOrDefault(-1)
    }

    private fun isBluetoothOutputType(type: Int): Boolean {
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            type == AudioDeviceInfo.TYPE_HEARING_AID ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET)
    }

    private fun isWiredOutputType(type: Int): Boolean {
        return type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && type == AudioDeviceInfo.TYPE_USB_HEADSET)
    }
}
