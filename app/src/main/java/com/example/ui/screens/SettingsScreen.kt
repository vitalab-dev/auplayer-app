package com.example.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.audio.HeadsetBatteryMonitor
import com.example.ui.AudioPlayerViewModel
import com.example.ui.components.AboutAppDialog
import com.example.ui.components.AuPlayerGuideContent
import com.example.ui.components.AuPlayerReleaseInfo
import com.example.ui.components.BipolarCenterSlider
import com.example.ui.components.FolderExclusionDialog
import com.example.ui.components.HiddenTracksDialog
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.NeumorphicIconButton
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.UserGuideDialog
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppIcons
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic
import com.example.widget.MusicAppWidgetReceiver
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: AudioPlayerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var widgetPinStatus by remember { mutableStateOf<String?>(null) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showFolderExclusion by remember { mutableStateOf(false) }
    var showHiddenTracks by remember { mutableStateOf(false) }
    var showUserGuide by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val durationOptions = listOf(0 to "Все", 15 to "15 сек", 30 to "30 сек", 60 to "60 сек")
    val crossfadeOptions = listOf(0 to "Выкл", 2 to "2с", 4 to "4с", 6 to "6с", 8 to "8с")

    // Notification permission state on Android 13+
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    var notifRequestedOnce by remember { mutableStateOf(false) }

    var hasBluetoothPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_SCAN
                    ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    var bluetoothRequestedOnce by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    hasNotificationPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    hasBluetoothPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.BLUETOOTH_SCAN
                        ) == PackageManager.PERMISSION_GRANTED
                    if (hasBluetoothPermission) {
                        HeadsetBatteryMonitor.refreshAsync(context)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        notifRequestedOnce = true
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val connectGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else true
        val scanGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else true
        hasBluetoothPermission = connectGranted && scanGranted
        bluetoothRequestedOnce = true
        if (connectGranted || results.values.any { it }) {
            HeadsetBatteryMonitor.refreshAsync(context)
        }
    }

    // SAF zero-permission export/import launchers
    val exportM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        if (uri != null) viewModel.exportPlaylistsM3u(uri)
    }

    val importM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importPlaylistsM3u(uri)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportFullBackupJson(uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFullBackupJson(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.backgroundTop, colors.backgroundBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeumorphicIconButton(
                onClick = onBack,
                size = 44.dp,
                inactiveTint = colors.textPrimary,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = "Настройки",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            NeumorphicIconButton(
                onClick = { showUserGuide = true },
                size = 44.dp,
                isActive = showUserGuide,
                inactiveTint = colors.textPrimary,
                modifier = Modifier.testTag("settings_top_guide_button")
            ) {
                Icon(
                    imageVector = AppIcons.HelpOutline,
                    contentDescription = "Инструкция и чек-лист",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Optional notification permission banner on Android 13+ when denied
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                SettingsSectionCard(
                    icon = AppIcons.NotificationsActive,
                    title = "Уведомления плеера",
                    subtitle = "Разрешите уведомления для управления треками из шторки и экрана блокировки"
                ) {
                    NeumorphicButton(
                        text = if (notifRequestedOnce) "Открыть настройки уведомлений" else "Разрешить уведомления",
                        inactiveTextColor = colors.accent,
                        onClick = {
                            if (!notifRequestedOnce) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        cornerRadius = 12.dp,
                        shadowElevation = 4.dp,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_enable_notifications_button")
                    )
                }
            }

            // Optional Bluetooth permission banner on Android 12+ for headset battery level in widget
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasBluetoothPermission) {
                SettingsSectionCard(
                    icon = AppIcons.Headphones,
                    title = "Заряд наушников на виджете",
                    subtitle = "Разрешите доступ к Bluetooth-устройствам, чтобы отображать точный процент заряда"
                ) {
                    NeumorphicButton(
                        text = if (bluetoothRequestedOnce) "Открыть настройки приложения" else "Разрешить доступ к Bluetooth",
                        inactiveTextColor = colors.accent,
                        onClick = {
                            if (!bluetoothRequestedOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                bluetoothPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_CONNECT,
                                        Manifest.permission.BLUETOOTH_SCAN
                                    )
                                )
                            } else {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        cornerRadius = 12.dp,
                        shadowElevation = 4.dp,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_enable_bluetooth_button")
                    )
                }
            }

            // 1. Theme selector
            SettingsSectionCard(
                icon = AppIcons.Palette,
                title = "Тема оформления",
                subtitle = "Текущая: ${uiState.themeMode.label}"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        NeumorphicButton(
                            text = mode.label,
                            isActive = uiState.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            cornerRadius = 10.dp,
                            shadowElevation = 3.dp,
                            fontSize = 12.sp,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("settings_theme_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // 2. Accent color selector + Dynamic cover color
            SettingsSectionCard(
                icon = AppIcons.ColorLens,
                title = "Акцентный цвет",
                subtitle = if (uiState.dynamicAccentEnabled) {
                    "Из обложки трека (запасной: ${uiState.accentColor.label})"
                } else {
                    "Текущий: ${uiState.accentColor.label}"
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppAccentColor.entries.forEach { accent ->
                        val swatchColor = if (colors.isDark) accent.darkAccent else accent.lightAccent
                        val isSelected = uiState.accentColor == accent && !uiState.dynamicAccentEnabled
                        AccentSwatchItem(
                            label = accent.label,
                            swatchColor = swatchColor,
                            isSelected = isSelected,
                            onClick = {
                                if (uiState.dynamicAccentEnabled) {
                                    viewModel.setDynamicAccentEnabled(false)
                                }
                                viewModel.setAccentColor(accent)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_accent_${accent.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Динамический цвет из обложки",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                BinaryToggleRow(
                    isEnabled = uiState.dynamicAccentEnabled,
                    onSelect = { viewModel.setDynamicAccentEnabled(it) },
                    onTag = "settings_dynamic_accent_on",
                    offTag = "settings_dynamic_accent_off"
                )
            }

            // 3. Comfort Audio & Playback features
            SettingsSectionCard(
                icon = AppIcons.GraphicEq,
                title = "Звук и воспроизведение",
                subtitle = "Плавность, пропуск пауз, кроссфейд и стерео-баланс"
            ) {
                Text(
                    text = "Пропуск тишины",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                BinaryToggleRow(
                    isEnabled = uiState.skipSilenceEnabled,
                    onSelect = { viewModel.setSkipSilenceEnabled(it) },
                    onTag = "settings_skip_silence_on",
                    offTag = "settings_skip_silence_off"
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Плавный старт и пауза (~0.26 сек)",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                BinaryToggleRow(
                    isEnabled = uiState.smoothFadeEnabled,
                    onSelect = { viewModel.setSmoothFadeEnabled(it) },
                    onTag = "settings_smooth_fade_on",
                    offTag = "settings_smooth_fade_off"
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Кроссфейд (мягкий переход между треками)",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    crossfadeOptions.forEach { (sec, label) ->
                        NeumorphicButton(
                            text = label,
                            isActive = uiState.crossfadeSeconds == sec,
                            onClick = { viewModel.setCrossfadeSeconds(sec) },
                            cornerRadius = 10.dp,
                            shadowElevation = 3.dp,
                            fontSize = 11.sp,
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("settings_crossfade_$sec")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val balancePercent = (uiState.audioBalance * 100f).roundToInt()
                val balanceLabel = when {
                    abs(balancePercent) < 3 -> "Центр (0%)"
                    balancePercent < 0 -> "Левый ${abs(balancePercent)}%"
                    else -> "Правый $balancePercent%"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Баланс Л / П: $balanceLabel",
                        color = if (abs(balancePercent) >= 3) colors.accent else colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = if (abs(balancePercent) >= 3) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (abs(balancePercent) >= 3) {
                        NeumorphicButton(
                            text = "Центр",
                            onClick = { viewModel.setAudioBalance(0f) },
                            cornerRadius = 8.dp,
                            shadowElevation = 2.dp,
                            fontSize = 11.sp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(28.dp)
                                .testTag("settings_balance_reset")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Л",
                        color = if (balancePercent <= -3) colors.accent else colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    BipolarCenterSlider(
                        value = uiState.audioBalance,
                        min = -1f,
                        max = 1f,
                        centerSnapThreshold = 0.03f,
                        sliderTestTag = "settings_balance_slider",
                        onValueChange = { viewModel.setAudioBalance(it) },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "П",
                        color = if (balancePercent >= 3) colors.accent else colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // 4. Interface & gestures (Haptics + Mini-player swipe)
            SettingsSectionCard(
                icon = AppIcons.TouchApp,
                title = "Интерфейс и жесты",
                subtitle = "Тактильный отклик кнопок и управление мини-плеером"
            ) {
                Text(
                    text = "Тактильный отклик (вибрация)",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                BinaryToggleRow(
                    isEnabled = uiState.hapticsEnabled,
                    onSelect = { viewModel.setHapticsEnabled(it) },
                    onTag = "settings_haptics_on",
                    offTag = "settings_haptics_off"
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Свайп влево/вправо по мини-плееру",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                BinaryToggleRow(
                    isEnabled = uiState.miniPlayerSwipeEnabled,
                    onSelect = { viewModel.setMiniPlayerSwipeEnabled(it) },
                    onTag = "settings_mini_swipe_on",
                    offTag = "settings_mini_swipe_off"
                )
            }

            // 5. Minimum duration filter
            SettingsSectionCard(
                icon = AppIcons.FilterList,
                title = "Фильтр коротких аудио",
                subtitle = "Скрывать рингтоны и короткие системные звуки"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    durationOptions.forEach { (seconds, label) ->
                        NeumorphicButton(
                            text = label,
                            isActive = uiState.minDurationSeconds == seconds,
                            onClick = { viewModel.setMinDurationSeconds(seconds) },
                            cornerRadius = 10.dp,
                            shadowElevation = 3.dp,
                            fontSize = 11.sp,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("settings_duration_$seconds")
                        )
                    }
                }
            }

            // 6. Library, Excluded Folders & Hidden Tracks
            SettingsSectionCard(
                icon = AppIcons.LibraryMusic,
                title = "Медиатека",
                subtitle = "Видимых треков: ${uiState.songs.size}"
            ) {
                val hiddenCount = uiState.excludedFolders.size
                NeumorphicButton(
                    text = if (hiddenCount > 0) "Скрытые папки (скрыто: $hiddenCount)" else "Скрытые папки",
                    onClick = { showFolderExclusion = true },
                    cornerRadius = 12.dp,
                    shadowElevation = 4.dp,
                    fontSize = 14.sp,
                    inactiveTextColor = if (hiddenCount > 0) colors.accent else colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_excluded_folders_button")
                )

                Spacer(modifier = Modifier.height(12.dp))

                val hiddenTracksCount = uiState.excludedSongIds.size
                NeumorphicButton(
                    text = if (hiddenTracksCount > 0) "Скрытые треки (скрыто: $hiddenTracksCount)" else "Скрытые треки",
                    onClick = { showHiddenTracks = true },
                    cornerRadius = 12.dp,
                    shadowElevation = 4.dp,
                    fontSize = 14.sp,
                    inactiveTextColor = if (hiddenTracksCount > 0) colors.accent else colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_hidden_tracks_button")
                )

                Spacer(modifier = Modifier.height(12.dp))

                NeumorphicButton(
                    text = if (uiState.isRefreshingLibrary) "Сканирование..." else "Обновить библиотеку",
                    isActive = uiState.isRefreshingLibrary,
                    enabled = !uiState.isRefreshingLibrary,
                    onClick = { viewModel.loadSongs() },
                    cornerRadius = 12.dp,
                    shadowElevation = 4.dp,
                    fontSize = 14.sp,
                    inactiveTextColor = colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_rescan_button")
                )
            }

            // 7. Backup & Playlists Export/Import
            SettingsSectionCard(
                icon = AppIcons.Backup,
                title = "Экспорт и резервная копия",
                subtitle = ".m3u — только плейлисты • .json — плейлисты, избранное, скрытые папки и все настройки"
            ) {
                Text(
                    text = "Плейлисты (совместимо с другими плеерами)",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeumorphicButton(
                        text = "Экспорт .m3u",
                        enabled = !uiState.backupBusy,
                        onClick = { exportM3uLauncher.launch("auplayer_playlists.m3u") },
                        cornerRadius = 10.dp,
                        shadowElevation = 3.dp,
                        fontSize = 12.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("settings_export_m3u")
                    )
                    NeumorphicButton(
                        text = "Импорт .m3u",
                        enabled = !uiState.backupBusy,
                        onClick = {
                            importM3uLauncher.launch(
                                arrayOf(
                                    "audio/x-mpegurl",
                                    "audio/mpegurl",
                                    "application/vnd.apple.mpegurl",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        },
                        cornerRadius = 10.dp,
                        shadowElevation = 3.dp,
                        fontSize = 12.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("settings_import_m3u")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Полный бэкап (музыка + все настройки AuPlayer)",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeumorphicButton(
                        text = "Сохранить .json",
                        enabled = !uiState.backupBusy,
                        onClick = { exportJsonLauncher.launch("auplayer_backup.json") },
                        cornerRadius = 10.dp,
                        shadowElevation = 3.dp,
                        fontSize = 12.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("settings_export_json")
                    )
                    NeumorphicButton(
                        text = "Восстановить",
                        enabled = !uiState.backupBusy,
                        onClick = {
                            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        cornerRadius = 10.dp,
                        shadowElevation = 3.dp,
                        fontSize = 12.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("settings_import_json")
                    )
                }

                uiState.backupStatusMessage?.let { status ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp, shadowElevation = 2.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.clearBackupStatus() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("settings_backup_status")
                    ) {
                        Text(
                            text = status,
                            color = colors.accent,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // 8. Home screen widget shortcut
            SettingsSectionCard(
                icon = AppIcons.Widgets,
                title = "Виджет на экран (4×1)",
                subtitle = "Растягивается по ширине и высоте под рабочий стол"
            ) {
                NeumorphicButton(
                    text = "Добавить виджет на экран",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val manager = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(context, MusicAppWidgetReceiver::class.java)
                            if (manager.isRequestPinAppWidgetSupported) {
                                val accepted = manager.requestPinAppWidget(provider, null, null)
                                widgetPinStatus = if (accepted) {
                                    "Запрос на добавление отправлен лаунчеру"
                                } else {
                                    "Добавьте виджет вручную через меню виджетов"
                                }
                            } else {
                                widgetPinStatus =
                                    "Лаунчер не поддерживает авто-добавление — выберите виджет на рабочем столе"
                            }
                        } else {
                            widgetPinStatus =
                                "Удерживайте пустое место на рабочем столе и выберите AuPlayer"
                        }
                    },
                    cornerRadius = 12.dp,
                    shadowElevation = 4.dp,
                    fontSize = 14.sp,
                    inactiveTextColor = colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_pin_widget_button")
                )
                widgetPinStatus?.let { status ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = status,
                        color = colors.accent,
                        fontSize = 12.sp
                    )
                }
            }

            // 9. About & Privacy Policy card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .neumorphic(NeumorphicStyle.Inset(cornerRadius = 18.dp, shadowElevation = 4.dp))
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "AuPlayer",
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Версия ${BuildConfig.VERSION_NAME} • ${AuPlayerReleaseInfo.DEVELOPER}",
                                color = colors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val checkedCount = uiState.guideCheckedSteps.size
                        .coerceAtMost(AuPlayerGuideContent.TOTAL_CHECKLIST_STEPS)
                    NeumorphicButton(
                        text = "Инструкция и чек-лист ($checkedCount/${AuPlayerGuideContent.TOTAL_CHECKLIST_STEPS})",
                        isActive = showUserGuide,
                        onClick = { showUserGuide = true },
                        cornerRadius = 12.dp,
                        shadowElevation = 3.dp,
                        fontSize = 13.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("settings_user_guide_button")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    NeumorphicButton(
                        text = "О приложении и что нового",
                        isActive = showAboutDialog,
                        onClick = { showAboutDialog = true },
                        cornerRadius = 12.dp,
                        shadowElevation = 3.dp,
                        fontSize = 13.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("settings_about_button")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    NeumorphicButton(
                        text = "Политика конфиденциальности",
                        isActive = showPrivacyPolicy,
                        onClick = { showPrivacyPolicy = true },
                        cornerRadius = 12.dp,
                        shadowElevation = 3.dp,
                        fontSize = 13.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("settings_privacy_policy_button")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showUserGuide) {
        UserGuideDialog(
            checkedSteps = uiState.guideCheckedSteps,
            onToggleStep = { viewModel.toggleGuideStep(it) },
            onResetChecklist = { viewModel.resetGuideChecklist() },
            onDismiss = { showUserGuide = false }
        )
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false })
    }

    if (showFolderExclusion) {
        FolderExclusionDialog(
            folders = uiState.allFolders,
            excludedFolders = uiState.excludedFolders,
            onToggleFolder = { viewModel.toggleExcludedFolder(it) },
            onShowAll = { viewModel.clearExcludedFolders() },
            onDismiss = { showFolderExclusion = false }
        )
    }

    if (showHiddenTracks) {
        HiddenTracksDialog(
            hiddenSongs = viewModel.getExcludedSongs(),
            onRestoreSong = { viewModel.restoreSong(it) },
            onRestoreAll = { viewModel.restoreAllExcludedSongs() },
            onDismiss = { showHiddenTracks = false }
        )
    }

    if (showAboutDialog) {
        AboutAppDialog(
            onOpenPrivacyPolicy = {
                showAboutDialog = false
                showPrivacyPolicy = true
            },
            onDismiss = { showAboutDialog = false }
        )
    }
}

@Composable
private fun BinaryToggleRow(
    isEnabled: Boolean,
    onSelect: (Boolean) -> Unit,
    onTag: String,
    offTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NeumorphicButton(
            text = "Вкл",
            isActive = isEnabled,
            onClick = { onSelect(true) },
            cornerRadius = 10.dp,
            shadowElevation = 3.dp,
            fontSize = 13.sp,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .testTag(onTag)
        )
        NeumorphicButton(
            text = "Выкл",
            isActive = !isEnabled,
            onClick = { onSelect(false) },
            cornerRadius = 10.dp,
            shadowElevation = 3.dp,
            fontSize = 13.sp,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .testTag(offTag)
        )
    }
}

@Composable
private fun AccentSwatchItem(
    label: String,
    swatchColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDepressed = isSelected || isPressed

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "accent_swatch_scale"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isDepressed) swatchColor else colors.textMuted,
        animationSpec = tween(durationMillis = 120),
        label = "accent_swatch_label"
    )

    Column(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = swatchColor.copy(alpha = 0.2f)),
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .scale(scale)
                .neumorphic(
                    if (isDepressed) NeumorphicStyle.CircleInset(shadowElevation = 4.dp)
                    else NeumorphicStyle.CircleRaised(shadowElevation = 4.dp)
                )
                .padding(7.dp)
                .clip(CircleShape)
                .background(swatchColor),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = labelColor,
            fontSize = 10.sp,
            fontWeight = if (isDepressed) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = NeumorphicTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .neumorphic(NeumorphicStyle.Raised(cornerRadius = 20.dp, shadowElevation = 6.dp))
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        color = colors.textMuted,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
