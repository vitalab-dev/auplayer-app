package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.R
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

data class MusicWidgetSnapshot(
    val songId: Long = -1L,
    val title: String = "Выберите трек",
    val artist: String = "Нажмите, чтобы открыть плеер",
    val album: String = "",
    val albumArtUri: String? = null,
    val isPlaying: Boolean = false,
    val isFavorite: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isDark: Boolean = true,
    val accentColor: AppAccentColor = AppAccentColor.CORAL,
    val headsetConnected: Boolean = false,
    val headsetIsBluetooth: Boolean = false,
    val headsetBattery: Int = -1,
    val headsetLeftBattery: Int = -1,
    val headsetRightBattery: Int = -1,
    val headsetCaseBattery: Int = -1,
    val version: Long = 0L
)

object MusicWidgetStateKeys {
    val SONG_ID = longPreferencesKey("w_song_id")
    val TITLE = stringPreferencesKey("w_title")
    val ARTIST = stringPreferencesKey("w_artist")
    val ALBUM = stringPreferencesKey("w_album")
    val ART_URI = stringPreferencesKey("w_art_uri")
    val IS_PLAYING = booleanPreferencesKey("w_is_playing")
    val IS_FAVORITE = booleanPreferencesKey("w_is_favorite")
    val POSITION_MS = longPreferencesKey("w_position_ms")
    val DURATION_MS = longPreferencesKey("w_duration_ms")
    val IS_DARK = booleanPreferencesKey("w_is_dark")
    val ACCENT_COLOR = stringPreferencesKey("w_accent_color")
    val HEADSET_CONNECTED = booleanPreferencesKey("w_headset_connected")
    val HEADSET_IS_BLUETOOTH = booleanPreferencesKey("w_headset_is_bt")
    val HEADSET_BATTERY = intPreferencesKey("w_headset_battery")
    val HEADSET_LEFT_BATTERY = intPreferencesKey("w_headset_left_battery")
    val HEADSET_RIGHT_BATTERY = intPreferencesKey("w_headset_right_battery")
    val HEADSET_CASE_BATTERY = intPreferencesKey("w_headset_case_battery")
    val VERSION = longPreferencesKey("w_version")
}

object MusicWidgetStateStore {
    private const val PREFS_NAME = "music_widget_state"
    private const val KEY_SONG_ID = "song_id"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_ALBUM = "album"
    private const val KEY_ART_URI = "art_uri"
    private const val KEY_IS_PLAYING = "is_playing"
    private const val KEY_IS_FAVORITE = "is_favorite"
    private const val KEY_POSITION_MS = "position_ms"
    private const val KEY_DURATION_MS = "duration_ms"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_COLOR = "accent_color"
    private const val KEY_HEADSET_CONNECTED = "headset_connected"
    private const val KEY_HEADSET_IS_BLUETOOTH = "headset_is_bluetooth"
    private const val KEY_HEADSET_BATTERY = "headset_battery"
    private const val KEY_HEADSET_LEFT_BATTERY = "headset_left_battery"
    private const val KEY_HEADSET_RIGHT_BATTERY = "headset_right_battery"
    private const val KEY_HEADSET_CASE_BATTERY = "headset_case_battery"
    private const val KEY_VERSION = "version"

    private val versionCounter = AtomicLong(0L)
    private val updateMutex = Mutex()

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(MusicWidgetSnapshot())

    @Volatile
    private var cachedArtUri: String? = null

    @Volatile
    private var cachedArtBitmap: Bitmap? = null

    @Volatile
    private var cachedFallbackArtBitmap: Bitmap? = null

    fun observe(context: Context): StateFlow<MusicWidgetSnapshot> {
        ensureInitialized(context)
        return _state.asStateFlow()
    }

    fun ensureInitialized(context: Context): MusicWidgetSnapshot {
        if (!initialized) {
            val loaded = read(context.applicationContext)
            versionCounter.updateAndGet { cur -> maxOf(cur, loaded.version) }
            _state.value = loaded
            initialized = true
        }
        return _state.value
    }

    fun getCachedArt(uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        val bmp = cachedArtBitmap
        return if (cachedArtUri == uriString && bmp != null && !bmp.isRecycled) bmp else null
    }

    fun getFallbackArt(context: Context): Bitmap? {
        val existing = cachedFallbackArtBitmap
        if (existing != null && !existing.isRecycled) return existing
        val decoded = decodeAppIconFallbackBitmap(context.applicationContext, targetSizePx = 192)
        if (decoded != null) {
            cachedFallbackArtBitmap = decoded
        }
        return decoded
    }

    suspend fun preloadArt(context: Context, uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) {
            cachedArtUri = null
            cachedArtBitmap = null
            return null
        }
        getCachedArt(uriString)?.let { return it }
        val decoded = withContext(Dispatchers.IO) {
            decodeScaledAlbumArt(context.applicationContext, uriString, maxSizePx = 192)
        }
        cachedArtUri = uriString
        cachedArtBitmap = decoded
        return decoded
    }

    fun read(context: Context): MusicWidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val themeRaw = prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.name)
        val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeRaw } ?: AppThemeMode.DARK
        val isDark = resolveIsDark(context, themeMode)
        val accentRaw = prefs.getString(KEY_ACCENT_COLOR, AppAccentColor.CORAL.name)
        val accent = AppAccentColor.entries.firstOrNull { it.name == accentRaw } ?: AppAccentColor.CORAL

        return MusicWidgetSnapshot(
            songId = prefs.getLong(KEY_SONG_ID, -1L),
            title = prefs.getString(KEY_TITLE, null)?.takeIf { it.isNotBlank() } ?: "Выберите трек",
            artist = prefs.getString(KEY_ARTIST, null)?.takeIf { it.isNotBlank() } ?: "Нажмите, чтобы открыть плеер",
            album = prefs.getString(KEY_ALBUM, null).orEmpty(),
            albumArtUri = prefs.getString(KEY_ART_URI, null)?.takeIf { it.isNotBlank() },
            isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false),
            isFavorite = prefs.getBoolean(KEY_IS_FAVORITE, false),
            positionMs = prefs.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L),
            durationMs = prefs.getLong(KEY_DURATION_MS, 0L).coerceAtLeast(0L),
            isDark = isDark,
            accentColor = accent,
            headsetConnected = prefs.getBoolean(KEY_HEADSET_CONNECTED, false),
            headsetIsBluetooth = prefs.getBoolean(KEY_HEADSET_IS_BLUETOOTH, false),
            headsetBattery = prefs.getInt(KEY_HEADSET_BATTERY, -1),
            headsetLeftBattery = prefs.getInt(KEY_HEADSET_LEFT_BATTERY, -1),
            headsetRightBattery = prefs.getInt(KEY_HEADSET_RIGHT_BATTERY, -1),
            headsetCaseBattery = prefs.getInt(KEY_HEADSET_CASE_BATTERY, -1),
            version = prefs.getLong(KEY_VERSION, 0L)
        )
    }

    suspend fun savePlaybackAndRefresh(
        context: Context,
        songId: Long,
        title: String?,
        artist: String?,
        album: String?,
        albumArtUri: String?,
        isPlaying: Boolean,
        isFavorite: Boolean,
        positionMs: Long,
        durationMs: Long
    ) {
        val appContext = context.applicationContext
        val previous = ensureInitialized(appContext)
        val safeTitle = title?.takeIf { it.isNotBlank() } ?: "Выберите трек"
        val safeArtist = artist?.takeIf { it.isNotBlank() } ?: "Нажмите, чтобы открыть плеер"
        val safeAlbum = album.orEmpty()
        val safeArtUri = albumArtUri?.takeIf { it.isNotBlank() }
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = when {
            durationMs > 0L -> durationMs
            songId != -1L && songId == previous.songId && previous.durationMs > 0L -> previous.durationMs
            else -> 0L
        }
        val nextVersion = versionCounter.incrementAndGet()

        preloadArt(appContext, safeArtUri)

        val updated = previous.copy(
            songId = songId,
            title = safeTitle,
            artist = safeArtist,
            album = safeAlbum,
            albumArtUri = safeArtUri,
            isPlaying = isPlaying,
            isFavorite = isFavorite,
            positionMs = safePos,
            durationMs = safeDur,
            version = nextVersion
        )

        withContext(Dispatchers.IO) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putLong(KEY_SONG_ID, updated.songId)
                .putString(KEY_TITLE, updated.title)
                .putString(KEY_ARTIST, updated.artist)
                .putString(KEY_ALBUM, updated.album)
                .putString(KEY_ART_URI, updated.albumArtUri)
                .putBoolean(KEY_IS_PLAYING, updated.isPlaying)
                .putBoolean(KEY_IS_FAVORITE, updated.isFavorite)
                .putLong(KEY_POSITION_MS, updated.positionMs)
                .putLong(KEY_DURATION_MS, updated.durationMs)
                .putLong(KEY_VERSION, updated.version)
                .apply()
        }

        _state.value = updated
        pushToAllWidgets(appContext, updated)
    }

    suspend fun saveFavoriteOnlyAndRefresh(
        context: Context,
        songId: Long,
        isFavorite: Boolean
    ) {
        val appContext = context.applicationContext
        val previous = ensureInitialized(appContext)
        if (previous.songId != songId || songId == -1L) return
        val nextVersion = versionCounter.incrementAndGet()
        val updated = previous.copy(isFavorite = isFavorite, version = nextVersion)

        withContext(Dispatchers.IO) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_IS_FAVORITE, isFavorite)
                .putLong(KEY_VERSION, nextVersion)
                .apply()
        }

        _state.value = updated
        pushToAllWidgets(appContext, updated)
    }

    suspend fun savePositionOnlyAndRefresh(
        context: Context,
        songId: Long,
        positionMs: Long,
        durationMs: Long
    ) {
        val appContext = context.applicationContext
        val previous = ensureInitialized(appContext)
        if (previous.songId != songId || songId == -1L) return
        val nextVersion = versionCounter.incrementAndGet()
        val safeDur = if (durationMs > 0L) durationMs else previous.durationMs
        val updated = previous.copy(
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = safeDur,
            version = nextVersion
        )

        withContext(Dispatchers.IO) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putLong(KEY_POSITION_MS, updated.positionMs)
                .putLong(KEY_DURATION_MS, updated.durationMs)
                .putLong(KEY_VERSION, nextVersion)
                .apply()
        }

        _state.value = updated
        pushToAllWidgets(appContext, updated)
    }

    suspend fun saveAppearanceAndRefresh(
        context: Context,
        themeMode: AppThemeMode,
        accentColor: AppAccentColor
    ) {
        val appContext = context.applicationContext
        val previous = ensureInitialized(appContext)
        val isDark = resolveIsDark(appContext, themeMode)
        val nextVersion = versionCounter.incrementAndGet()
        val updated = previous.copy(
            isDark = isDark,
            accentColor = accentColor,
            version = nextVersion
        )

        withContext(Dispatchers.IO) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_THEME_MODE, themeMode.name)
                .putString(KEY_ACCENT_COLOR, accentColor.name)
                .putLong(KEY_VERSION, nextVersion)
                .apply()
        }

        _state.value = updated
        pushToAllWidgets(appContext, updated)
    }

    suspend fun saveHeadsetBatteryAndRefresh(
        context: Context,
        connected: Boolean,
        isBluetooth: Boolean,
        battery: Int,
        leftBattery: Int,
        rightBattery: Int,
        caseBattery: Int
    ) {
        val appContext = context.applicationContext
        val previous = ensureInitialized(appContext)
        if (previous.headsetConnected == connected &&
            previous.headsetIsBluetooth == isBluetooth &&
            previous.headsetBattery == battery &&
            previous.headsetLeftBattery == leftBattery &&
            previous.headsetRightBattery == rightBattery &&
            previous.headsetCaseBattery == caseBattery
        ) {
            return
        }
        val nextVersion = versionCounter.incrementAndGet()
        val updated = previous.copy(
            headsetConnected = connected,
            headsetIsBluetooth = isBluetooth,
            headsetBattery = battery,
            headsetLeftBattery = leftBattery,
            headsetRightBattery = rightBattery,
            headsetCaseBattery = caseBattery,
            version = nextVersion
        )

        withContext(Dispatchers.IO) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_HEADSET_CONNECTED, connected)
                .putBoolean(KEY_HEADSET_IS_BLUETOOTH, isBluetooth)
                .putInt(KEY_HEADSET_BATTERY, battery)
                .putInt(KEY_HEADSET_LEFT_BATTERY, leftBattery)
                .putInt(KEY_HEADSET_RIGHT_BATTERY, rightBattery)
                .putInt(KEY_HEADSET_CASE_BATTERY, caseBattery)
                .putLong(KEY_VERSION, nextVersion)
                .apply()
        }

        _state.value = updated
        pushToAllWidgets(appContext, updated)
    }

    private suspend fun pushToAllWidgets(appContext: Context, snapshot: MusicWidgetSnapshot) {
        updateMutex.withLock {
            runCatching {
                val manager = GlanceAppWidgetManager(appContext)
                val glanceIds = manager.getGlanceIds(MusicAppWidget::class.java)
                if (glanceIds.isEmpty()) return@runCatching
                val latest = _state.value.let { if (it.version >= snapshot.version) it else snapshot }
                val widget = MusicAppWidget()
                glanceIds.forEach { glanceId ->
                    updateAppWidgetState(
                        context = appContext,
                        definition = PreferencesGlanceStateDefinition,
                        glanceId = glanceId
                    ) { prefs ->
                        prefs.toMutablePreferences().apply {
                            this[MusicWidgetStateKeys.SONG_ID] = latest.songId
                            this[MusicWidgetStateKeys.TITLE] = latest.title
                            this[MusicWidgetStateKeys.ARTIST] = latest.artist
                            this[MusicWidgetStateKeys.ALBUM] = latest.album
                            if (latest.albumArtUri != null) {
                                this[MusicWidgetStateKeys.ART_URI] = latest.albumArtUri
                            } else {
                                remove(MusicWidgetStateKeys.ART_URI)
                            }
                            this[MusicWidgetStateKeys.IS_PLAYING] = latest.isPlaying
                            this[MusicWidgetStateKeys.IS_FAVORITE] = latest.isFavorite
                            this[MusicWidgetStateKeys.POSITION_MS] = latest.positionMs
                            this[MusicWidgetStateKeys.DURATION_MS] = latest.durationMs
                            this[MusicWidgetStateKeys.IS_DARK] = latest.isDark
                            this[MusicWidgetStateKeys.ACCENT_COLOR] = latest.accentColor.name
                            this[MusicWidgetStateKeys.HEADSET_CONNECTED] = latest.headsetConnected
                            this[MusicWidgetStateKeys.HEADSET_IS_BLUETOOTH] = latest.headsetIsBluetooth
                            this[MusicWidgetStateKeys.HEADSET_BATTERY] = latest.headsetBattery
                            this[MusicWidgetStateKeys.HEADSET_LEFT_BATTERY] = latest.headsetLeftBattery
                            this[MusicWidgetStateKeys.HEADSET_RIGHT_BATTERY] = latest.headsetRightBattery
                            this[MusicWidgetStateKeys.HEADSET_CASE_BATTERY] = latest.headsetCaseBattery
                            this[MusicWidgetStateKeys.VERSION] = latest.version
                        }
                    }
                    widget.update(appContext, glanceId)
                }
            }
        }
    }

    private fun resolveIsDark(context: Context, themeMode: AppThemeMode): Boolean {
        val isSystemDark =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        return when (themeMode) {
            AppThemeMode.DARK -> true
            AppThemeMode.LIGHT -> false
            AppThemeMode.SYSTEM -> isSystemDark
        }
    }

    private fun decodeScaledAlbumArt(context: Context, uriString: String, maxSizePx: Int): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return@runCatching null
            var sample = 1
            while (maxDim / sample > maxSizePx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@runCatching null
            if (decoded.width > maxSizePx || decoded.height > maxSizePx) {
                val scaled = Bitmap.createScaledBitmap(decoded, maxSizePx, maxSizePx, true)
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        }.getOrNull()
    }

    private fun decodeAppIconFallbackBitmap(context: Context, targetSizePx: Int): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 } // 256x256 from 1024x1024
            val raw = BitmapFactory.decodeResource(
                context.resources,
                R.drawable.auplayer_app_icon_1796760876557,
                opts
            ) ?: return@runCatching null
            // Slightly crop inner ~82% so the sculpted vinyl disc fills compact widget thumbnails cleanly
            val side = minOf(raw.width, raw.height)
            val cropSide = (side * 0.82f).toInt().coerceAtLeast(1)
            val offsetX = ((raw.width - cropSide) / 2).coerceAtLeast(0)
            val offsetY = ((raw.height - cropSide) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(raw, offsetX, offsetY, cropSide, cropSide)
            if (cropped !== raw) raw.recycle()
            if (cropped.width != targetSizePx || cropped.height != targetSizePx) {
                val scaled = Bitmap.createScaledBitmap(cropped, targetSizePx, targetSizePx, true)
                if (scaled !== cropped) cropped.recycle()
                scaled
            } else {
                cropped
            }
        }.getOrNull()
    }
}
