package com.example.data.preference

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.media3.common.Player
import com.example.ui.VisualizerMode
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "playback_preferences")

enum class TrackSortOrder(val label: String) {
    TITLE("Название"),
    ARTIST("Артист"),
    ALBUM("Альбом"),
    DURATION("Длит.")
}

data class RestoredPlaybackState(
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val eqPresetName: String = "NORMAL",
    val eqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassBoost: Float = 0f,
    val sleepFadeEnabled: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val smoothFadeEnabled: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val audioBalance: Float = 0f
)

data class FullSettingsSnapshot(
    val themeMode: String = AppThemeMode.DARK.name,
    val accentColor: String = AppAccentColor.CORAL.name,
    val dynamicAccentEnabled: Boolean = false,
    val minDurationSeconds: Int = 30,
    val sortOrder: String = TrackSortOrder.TITLE.name,
    val sortAscending: Boolean = true,
    val sleepFadeEnabled: Boolean = true,
    val miniPlayerSwipeEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val smoothFadeEnabled: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val audioBalance: Float = 0f,
    val playbackSpeed: Float = 1.0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val eqPresetName: String = "NORMAL",
    val eqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassBoost: Float = 0f
)

class PlaybackPreferences(private val context: Context) {
    companion object {
        val SHUFFLE_KEY = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_KEY = booleanPreferencesKey("repeat_enabled")
        val REPEAT_MODE_KEY = intPreferencesKey("repeat_mode")
        val LAST_SONG_ID_KEY = longPreferencesKey("last_song_id")
        val LAST_POSITION_MS_KEY = longPreferencesKey("last_position_ms")
        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR_KEY = stringPreferencesKey("accent_color")
        val MIN_DURATION_SEC_KEY = intPreferencesKey("min_duration_seconds")
        val SORT_ORDER_KEY = stringPreferencesKey("sort_order")
        val SORT_ASCENDING_KEY = booleanPreferencesKey("sort_ascending")
        val PLAYBACK_SPEED_KEY = floatPreferencesKey("playback_speed")
        val EQ_PRESET_KEY = stringPreferencesKey("eq_preset")
        val EQ_BANDS_KEY = stringPreferencesKey("eq_bands_csv")
        val BASS_BOOST_KEY = floatPreferencesKey("bass_boost")
        val SLEEP_FADE_ENABLED_KEY = booleanPreferencesKey("sleep_fade_enabled")
        val MINI_PLAYER_SWIPE_KEY = booleanPreferencesKey("mini_player_swipe_enabled")

        // New v2 professional preferences
        val EXCLUDED_FOLDERS_KEY = stringSetPreferencesKey("excluded_folders")
        val EXCLUDED_SONG_IDS_KEY = stringSetPreferencesKey("excluded_song_ids")
        val ADDED_FOLDER_URIS_KEY = stringSetPreferencesKey("added_folder_uris")
        val RECENT_SONG_IDS_KEY = stringPreferencesKey("recent_song_ids_csv")
        val PLAY_COUNTS_KEY = stringPreferencesKey("play_counts_csv")
        val SKIP_SILENCE_KEY = booleanPreferencesKey("skip_silence_enabled")
        val SMOOTH_FADE_KEY = booleanPreferencesKey("smooth_fade_enabled")
        val CROSSFADE_SEC_KEY = intPreferencesKey("crossfade_seconds")
        val AUDIO_BALANCE_KEY = floatPreferencesKey("audio_balance")
        val HAPTICS_ENABLED_KEY = booleanPreferencesKey("haptics_enabled")
        val DYNAMIC_ACCENT_KEY = booleanPreferencesKey("dynamic_accent_enabled")
        val GUIDE_CHECKED_STEPS_KEY = stringSetPreferencesKey("guide_checked_steps")
        val VISUALIZER_MODE_KEY = stringPreferencesKey("visualizer_mode")

        private const val MAX_RECENT_ITEMS = 60
        private const val MAX_PLAY_COUNT_ENTRIES = 500
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[THEME_MODE_KEY] ?: AppThemeMode.DARK.name
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.DARK
    }

    val accentColor: Flow<AppAccentColor> = context.dataStore.data.map { prefs ->
        val raw = prefs[ACCENT_COLOR_KEY] ?: AppAccentColor.CORAL.name
        AppAccentColor.entries.firstOrNull { it.name == raw } ?: AppAccentColor.CORAL
    }

    val minDurationSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[MIN_DURATION_SEC_KEY] ?: 30
    }

    val sortOrder: Flow<TrackSortOrder> = context.dataStore.data.map { prefs ->
        val raw = prefs[SORT_ORDER_KEY] ?: TrackSortOrder.TITLE.name
        TrackSortOrder.entries.firstOrNull { it.name == raw } ?: TrackSortOrder.TITLE
    }

    val sortAscending: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[SORT_ASCENDING_KEY] ?: true
    }

    val sleepFadeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[SLEEP_FADE_ENABLED_KEY] ?: true
    }

    val miniPlayerSwipeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[MINI_PLAYER_SWIPE_KEY] ?: true
    }

    val excludedFolders: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[EXCLUDED_FOLDERS_KEY] ?: emptySet()
    }

    val excludedSongIds: Flow<Set<Long>> = context.dataStore.data.map { prefs ->
        prefs[EXCLUDED_SONG_IDS_KEY]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
    }

    val addedFolderUris: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[ADDED_FOLDER_URIS_KEY] ?: emptySet()
    }

    val recentSongIds: Flow<List<Long>> = context.dataStore.data.map { prefs ->
        parseLongCsv(prefs[RECENT_SONG_IDS_KEY])
    }

    val playCounts: Flow<Map<Long, Int>> = context.dataStore.data.map { prefs ->
        parsePlayCounts(prefs[PLAY_COUNTS_KEY])
    }

    val skipSilenceEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[SKIP_SILENCE_KEY] ?: false
    }

    val smoothFadeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[SMOOTH_FADE_KEY] ?: true
    }

    val crossfadeSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[CROSSFADE_SEC_KEY] ?: 0).coerceIn(0, 8)
    }

    val audioBalance: Flow<Float> = context.dataStore.data.map { prefs ->
        (prefs[AUDIO_BALANCE_KEY] ?: 0f).coerceIn(-1f, 1f)
    }

    val hapticsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[HAPTICS_ENABLED_KEY] ?: true
    }

    val dynamicAccentEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[DYNAMIC_ACCENT_KEY] ?: false
    }

    val guideCheckedSteps: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[GUIDE_CHECKED_STEPS_KEY] ?: emptySet()
    }

    val visualizerMode: Flow<VisualizerMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[VISUALIZER_MODE_KEY] ?: VisualizerMode.WAVE.name
        VisualizerMode.entries.firstOrNull { it.name == raw } ?: VisualizerMode.WAVE
    }

    suspend fun loadPlaybackSnapshot(): RestoredPlaybackState {
        val prefs = context.dataStore.data.first()
        val legacyRepeat = prefs[REPEAT_KEY] ?: false
        val savedRepeatMode = prefs[REPEAT_MODE_KEY]
            ?: if (legacyRepeat) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        val parsedBands = prefs[EQ_BANDS_KEY]
            ?.split(",")
            ?.mapNotNull { it.trim().toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(0f, 0f, 0f, 0f, 0f)
        val speed = (prefs[PLAYBACK_SPEED_KEY] ?: 1.0f).coerceIn(0.5f, 2.0f)

        return RestoredPlaybackState(
            lastSongId = prefs[LAST_SONG_ID_KEY] ?: -1L,
            lastPositionMs = (prefs[LAST_POSITION_MS_KEY] ?: 0L).coerceAtLeast(0L),
            shuffleEnabled = prefs[SHUFFLE_KEY] ?: false,
            repeatMode = savedRepeatMode,
            playbackSpeed = speed,
            eqPresetName = prefs[EQ_PRESET_KEY] ?: "NORMAL",
            eqBands = parsedBands,
            bassBoost = (prefs[BASS_BOOST_KEY] ?: 0f).coerceIn(0f, 1000f),
            sleepFadeEnabled = prefs[SLEEP_FADE_ENABLED_KEY] ?: true,
            skipSilenceEnabled = prefs[SKIP_SILENCE_KEY] ?: false,
            smoothFadeEnabled = prefs[SMOOTH_FADE_KEY] ?: true,
            crossfadeSeconds = (prefs[CROSSFADE_SEC_KEY] ?: 0).coerceIn(0, 8),
            audioBalance = (prefs[AUDIO_BALANCE_KEY] ?: 0f).coerceIn(-1f, 1f)
        )
    }

    suspend fun exportSettingsSnapshot(): FullSettingsSnapshot {
        val prefs = context.dataStore.data.first()
        val parsedBands = prefs[EQ_BANDS_KEY]
            ?.split(",")
            ?.mapNotNull { it.trim().toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(0f, 0f, 0f, 0f, 0f)
        return FullSettingsSnapshot(
            themeMode = prefs[THEME_MODE_KEY] ?: AppThemeMode.DARK.name,
            accentColor = prefs[ACCENT_COLOR_KEY] ?: AppAccentColor.CORAL.name,
            dynamicAccentEnabled = prefs[DYNAMIC_ACCENT_KEY] ?: false,
            minDurationSeconds = prefs[MIN_DURATION_SEC_KEY] ?: 30,
            sortOrder = prefs[SORT_ORDER_KEY] ?: TrackSortOrder.TITLE.name,
            sortAscending = prefs[SORT_ASCENDING_KEY] ?: true,
            sleepFadeEnabled = prefs[SLEEP_FADE_ENABLED_KEY] ?: true,
            miniPlayerSwipeEnabled = prefs[MINI_PLAYER_SWIPE_KEY] ?: true,
            hapticsEnabled = prefs[HAPTICS_ENABLED_KEY] ?: true,
            skipSilenceEnabled = prefs[SKIP_SILENCE_KEY] ?: false,
            smoothFadeEnabled = prefs[SMOOTH_FADE_KEY] ?: true,
            crossfadeSeconds = (prefs[CROSSFADE_SEC_KEY] ?: 0).coerceIn(0, 8),
            audioBalance = (prefs[AUDIO_BALANCE_KEY] ?: 0f).coerceIn(-1f, 1f),
            playbackSpeed = (prefs[PLAYBACK_SPEED_KEY] ?: 1.0f).coerceIn(0.5f, 2.0f),
            shuffleEnabled = prefs[SHUFFLE_KEY] ?: false,
            repeatMode = prefs[REPEAT_MODE_KEY] ?: Player.REPEAT_MODE_OFF,
            eqPresetName = prefs[EQ_PRESET_KEY] ?: "NORMAL",
            eqBands = parsedBands,
            bassBoost = (prefs[BASS_BOOST_KEY] ?: 0f).coerceIn(0f, 1000f)
        )
    }

    suspend fun importSettingsSnapshot(snapshot: FullSettingsSnapshot, excludedFolders: Set<String>? = null) {
        val safeTheme = AppThemeMode.entries.firstOrNull { it.name == snapshot.themeMode }?.name
            ?: AppThemeMode.DARK.name
        val safeAccent = AppAccentColor.entries.firstOrNull { it.name == snapshot.accentColor }?.name
            ?: AppAccentColor.CORAL.name
        val safeSort = TrackSortOrder.entries.firstOrNull { it.name == snapshot.sortOrder }?.name
            ?: TrackSortOrder.TITLE.name
        val safeBands = snapshot.eqBands.takeIf { it.size == 5 }
            ?.map { it.coerceIn(-12f, 12f) }
            ?: listOf(0f, 0f, 0f, 0f, 0f)
        val safeRepeat = when (snapshot.repeatMode) {
            Player.REPEAT_MODE_ONE, Player.REPEAT_MODE_ALL -> snapshot.repeatMode
            else -> Player.REPEAT_MODE_OFF
        }

        context.dataStore.edit { prefs ->
            prefs[THEME_MODE_KEY] = safeTheme
            prefs[ACCENT_COLOR_KEY] = safeAccent
            prefs[DYNAMIC_ACCENT_KEY] = snapshot.dynamicAccentEnabled
            prefs[MIN_DURATION_SEC_KEY] = snapshot.minDurationSeconds.coerceIn(0, 300)
            prefs[SORT_ORDER_KEY] = safeSort
            prefs[SORT_ASCENDING_KEY] = snapshot.sortAscending
            prefs[SLEEP_FADE_ENABLED_KEY] = snapshot.sleepFadeEnabled
            prefs[MINI_PLAYER_SWIPE_KEY] = snapshot.miniPlayerSwipeEnabled
            prefs[HAPTICS_ENABLED_KEY] = snapshot.hapticsEnabled
            prefs[SKIP_SILENCE_KEY] = snapshot.skipSilenceEnabled
            prefs[SMOOTH_FADE_KEY] = snapshot.smoothFadeEnabled
            prefs[CROSSFADE_SEC_KEY] = snapshot.crossfadeSeconds.coerceIn(0, 8)
            prefs[AUDIO_BALANCE_KEY] = snapshot.audioBalance.coerceIn(-1f, 1f)
            prefs[PLAYBACK_SPEED_KEY] = snapshot.playbackSpeed.coerceIn(0.5f, 2.0f)
            prefs[SHUFFLE_KEY] = snapshot.shuffleEnabled
            prefs[REPEAT_MODE_KEY] = safeRepeat
            prefs[REPEAT_KEY] = safeRepeat != Player.REPEAT_MODE_OFF
            prefs[EQ_PRESET_KEY] = snapshot.eqPresetName
            prefs[EQ_BANDS_KEY] = safeBands.joinToString(",")
            prefs[BASS_BOOST_KEY] = snapshot.bassBoost.coerceIn(0f, 1000f)
            if (excludedFolders != null) {
                prefs[EXCLUDED_FOLDERS_KEY] = excludedFolders
            }
        }
    }

    suspend fun recordSongPlayed(songId: Long) {
        context.dataStore.edit { prefs ->
            val currentRecent = parseLongCsv(prefs[RECENT_SONG_IDS_KEY]).toMutableList()
            currentRecent.remove(songId)
            currentRecent.add(0, songId)
            prefs[RECENT_SONG_IDS_KEY] = currentRecent.take(MAX_RECENT_ITEMS).joinToString(",")

            val currentCounts = parsePlayCounts(prefs[PLAY_COUNTS_KEY]).toMutableMap()
            currentCounts[songId] = (currentCounts[songId] ?: 0) + 1
            val trimmed = if (currentCounts.size > MAX_PLAY_COUNT_ENTRIES) {
                currentCounts.entries.sortedByDescending { it.value }.take(MAX_PLAY_COUNT_ENTRIES)
                    .associate { it.key to it.value }
            } else currentCounts
            prefs[PLAY_COUNTS_KEY] = trimmed.entries.joinToString(",") { "${it.key}:${it.value}" }
        }
    }

    suspend fun clearListeningHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(RECENT_SONG_IDS_KEY)
            prefs.remove(PLAY_COUNTS_KEY)
        }
    }

    suspend fun setExcludedFolders(folders: Set<String>) {
        context.dataStore.edit { prefs -> prefs[EXCLUDED_FOLDERS_KEY] = folders }
    }

    suspend fun setExcludedSongIds(ids: Set<Long>) {
        context.dataStore.edit { prefs ->
            prefs[EXCLUDED_SONG_IDS_KEY] = ids.map { it.toString() }.toSet()
        }
    }

    suspend fun excludeSong(id: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[EXCLUDED_SONG_IDS_KEY] ?: emptySet()
            prefs[EXCLUDED_SONG_IDS_KEY] = current + id.toString()
        }
    }

    suspend fun excludeSongs(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val strIds = ids.map { it.toString() }.toSet()
        context.dataStore.edit { prefs ->
            val current = prefs[EXCLUDED_SONG_IDS_KEY] ?: emptySet()
            prefs[EXCLUDED_SONG_IDS_KEY] = current + strIds
        }
    }

    suspend fun restoreSong(id: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[EXCLUDED_SONG_IDS_KEY] ?: emptySet()
            prefs[EXCLUDED_SONG_IDS_KEY] = current - id.toString()
        }
    }

    suspend fun clearExcludedSongs() {
        context.dataStore.edit { prefs ->
            prefs.remove(EXCLUDED_SONG_IDS_KEY)
        }
    }

    suspend fun removeExclusions(folders: Set<String>, songIds: Set<Long>) {
        if (folders.isEmpty() && songIds.isEmpty()) return
        val strIds = songIds.map { it.toString() }.toSet()
        context.dataStore.edit { prefs ->
            if (folders.isNotEmpty()) {
                val curFolders = prefs[EXCLUDED_FOLDERS_KEY] ?: emptySet()
                val nextFolders = curFolders - folders
                if (nextFolders != curFolders) {
                    prefs[EXCLUDED_FOLDERS_KEY] = nextFolders
                }
            }
            if (strIds.isNotEmpty()) {
                val curSongs = prefs[EXCLUDED_SONG_IDS_KEY] ?: emptySet()
                val nextSongs = curSongs - strIds
                if (nextSongs != curSongs) {
                    prefs[EXCLUDED_SONG_IDS_KEY] = nextSongs
                }
            }
        }
    }

    suspend fun addFolderUri(uri: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[ADDED_FOLDER_URIS_KEY] ?: emptySet()
            prefs[ADDED_FOLDER_URIS_KEY] = current + uri
        }
    }

    suspend fun removeFolderUri(uri: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[ADDED_FOLDER_URIS_KEY] ?: emptySet()
            prefs[ADDED_FOLDER_URIS_KEY] = current - uri
        }
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[SKIP_SILENCE_KEY] = enabled }
    }

    suspend fun setSmoothFadeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[SMOOTH_FADE_KEY] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.dataStore.edit { prefs -> prefs[CROSSFADE_SEC_KEY] = seconds.coerceIn(0, 8) }
    }

    suspend fun setAudioBalance(balance: Float) {
        context.dataStore.edit { prefs -> prefs[AUDIO_BALANCE_KEY] = balance.coerceIn(-1f, 1f) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[HAPTICS_ENABLED_KEY] = enabled }
    }

    suspend fun setDynamicAccentEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[DYNAMIC_ACCENT_KEY] = enabled }
    }

    suspend fun setGuideCheckedSteps(steps: Set<String>) {
        context.dataStore.edit { prefs -> prefs[GUIDE_CHECKED_STEPS_KEY] = steps }
    }

    suspend fun setVisualizerMode(mode: VisualizerMode) {
        context.dataStore.edit { prefs -> prefs[VISUALIZER_MODE_KEY] = mode.name }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[SHUFFLE_KEY] = enabled }
    }

    suspend fun setRepeatMode(mode: Int) {
        context.dataStore.edit { prefs ->
            prefs[REPEAT_MODE_KEY] = mode
            prefs[REPEAT_KEY] = mode != Player.REPEAT_MODE_OFF
        }
    }

    suspend fun setLastPlaybackPosition(songId: Long, positionMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[LAST_SONG_ID_KEY] = songId
            prefs[LAST_POSITION_MS_KEY] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { prefs -> prefs[THEME_MODE_KEY] = mode.name }
    }

    suspend fun setAccentColor(accent: AppAccentColor) {
        context.dataStore.edit { prefs -> prefs[ACCENT_COLOR_KEY] = accent.name }
    }

    suspend fun setMinDurationSeconds(seconds: Int) {
        context.dataStore.edit { prefs -> prefs[MIN_DURATION_SEC_KEY] = seconds }
    }

    suspend fun setSortOrder(order: TrackSortOrder) {
        context.dataStore.edit { prefs -> prefs[SORT_ORDER_KEY] = order.name }
    }

    suspend fun setSortAscending(ascending: Boolean) {
        context.dataStore.edit { prefs -> prefs[SORT_ASCENDING_KEY] = ascending }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { prefs -> prefs[PLAYBACK_SPEED_KEY] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setEqualizerState(presetName: String, bands: List<Float>, bassBoost: Float) {
        context.dataStore.edit { prefs ->
            prefs[EQ_PRESET_KEY] = presetName
            prefs[EQ_BANDS_KEY] = bands.joinToString(",")
            prefs[BASS_BOOST_KEY] = bassBoost.coerceIn(0f, 1000f)
        }
    }

    suspend fun setSleepFadeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[SLEEP_FADE_ENABLED_KEY] = enabled }
    }

    suspend fun setMiniPlayerSwipeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[MINI_PLAYER_SWIPE_KEY] = enabled }
    }

    private fun parseLongCsv(raw: String?): List<Long> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toLongOrNull() }
    }

    private fun parsePlayCounts(raw: String?): Map<Long, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<Long, Int>()
        raw.split(",").forEach { token ->
            val parts = token.split(":")
            if (parts.size == 2) {
                val id = parts[0].trim().toLongOrNull()
                val count = parts[1].trim().toIntOrNull()
                if (id != null && count != null && count > 0) {
                    result[id] = count
                }
            }
        }
        return result
    }
}
