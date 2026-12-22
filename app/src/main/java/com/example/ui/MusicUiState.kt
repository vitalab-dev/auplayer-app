package com.example.ui

import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.media3.common.Player
import com.example.data.local.entity.PlaylistEntity
import com.example.data.model.Song
import com.example.data.preference.TrackSortOrder
import com.example.data.repository.SongLyrics
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppThemeMode

enum class EqualizerPreset(
    val label: String,
    val bandsDb: List<Float>,
    val bassBoost: Float
) {
    NORMAL("Норм", listOf(0f, 0f, 0f, 0f, 0f), 0f),
    ROCK("Рок", listOf(5f, 3f, -2f, 4f, 6f), 500f),
    POP("Поп", listOf(-2f, 4f, 5f, 2f, -1f), 200f),
    JAZZ("Джаз", listOf(3f, 2f, -1f, 3f, 4f), 250f),
    CUSTOM("Свой", listOf(0f, 0f, 0f, 0f, 0f), 0f)
}

enum class MusicFilter {
    ALL, FAVORITES, ALBUMS, FOLDERS, PLAYLISTS, RECENT;

    companion object {
        val primaryTabs = listOf(ALL, FAVORITES, ALBUMS, FOLDERS)
    }
}

enum class HistoryMode(val label: String) {
    RECENT("Недавние"),
    MOST_PLAYED("Часто слушаемые")
}

enum class PlaylistSortOrder(val label: String) {
    RECENT("Новые"),
    NAME("Название"),
    TRACK_COUNT("Треки")
}

enum class VisualizerMode(val label: String) {
    WAVE("Волна"),
    BARS("Лучи"),
    OFF("Выкл")
}

enum class SmartPlaylistKind(
    val title: String,
    val subtitle: String
) {
    RECENTLY_ADDED("Недавно добавленные", "Свежие файлы в медиатеке"),
    MOST_PLAYED("Часто слушаемые", "Топ по количеству запусков"),
    FAVORITES("Любимые треки", "Быстрый сборник избранного"),
    UNPLAYED("Ещё не слушали", "Треки без прослушиваний")
}

data class AlbumGroup(
    val name: String,
    val artist: String,
    val albumArtUri: Uri?,
    val songs: List<Song>
)

data class FolderGroup(
    val name: String,
    val path: String,
    val songs: List<Song>
)

data class FolderNode(
    val id: String,
    val name: String,
    val uri: String? = null,
    val isUserRoot: Boolean = false,
    val path: String = "",
    val subfolders: List<FolderNode> = emptyList(),
    val directTracks: List<Song> = emptyList(),
    val trackCount: Int = 0
) {
    fun collectAllTracks(): List<Song> {
        val result = mutableListOf<Song>()
        result.addAll(directTracks)
        subfolders.forEach { child ->
            result.addAll(child.collectAllTracks())
        }
        return result
    }
}

data class PlaylistGroup(
    val playlist: PlaylistEntity,
    val songs: List<Song>
)

data class SmartPlaylistGroup(
    val kind: SmartPlaylistKind,
    val songs: List<Song>
)

data class MusicUiState(
    val songs: List<Song> = emptyList(),
    val allFolders: List<FolderGroup> = emptyList(),
    val excludedFolders: Set<String> = emptySet(),
    val excludedSongIds: Set<Long> = emptySet(),
    val addedFolderUris: Set<String> = emptySet(),
    val userFolderTreeNodes: List<FolderNode> = emptyList(),
    val expandedFolderIds: Set<String> = emptySet(),
    val isScanningFolders: Boolean = false,
    val recentSongIds: List<Long> = emptyList(),
    val playCounts: Map<Long, Int> = emptyMap(),
    val historyMode: HistoryMode = HistoryMode.RECENT,
    val queue: List<Song> = emptyList(),
    val currentQueueIndex: Int = -1,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0L,
    val totalDuration: Long = 0L,
    val searchQuery: String = "",
    val selectedFilter: MusicFilter = MusicFilter.ALL,
    val selectedAlbum: String? = null,
    val selectedFolder: String? = null,
    val selectedPlaylistId: Long? = null,
    val selectedSmartPlaylist: SmartPlaylistKind? = null,
    val favoriteSongIds: Set<Long> = emptySet(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val playlistSongMap: Map<Long, Set<Long>> = emptyMap(),
    val playlistOrderedSongIds: Map<Long, List<Long>> = emptyMap(),
    val playlistSortOrder: PlaylistSortOrder = PlaylistSortOrder.RECENT,
    val playlistSortAscending: Boolean = false,
    val useManualPlaylistOrder: Boolean = true,
    val currentSongPlaylistIds: Set<Long> = emptySet(),
    val isShuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val isRepeatOne: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerMinutes: Int = 0,
    val sleepTimerRemainingSec: Int = 0,
    val sleepTimerFadeEnabled: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val smoothFadeEnabled: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val audioBalance: Float = 0f,
    val hapticsEnabled: Boolean = true,
    val dynamicAccentEnabled: Boolean = false,
    val dynamicAccentColor: Color? = null,
    val visualizerMode: VisualizerMode = VisualizerMode.WAVE,
    val equalizerPreset: EqualizerPreset = EqualizerPreset.NORMAL,
    val equalizerBands: List<Float> = EqualizerPreset.NORMAL.bandsDb,
    val bassBoostStrength: Float = 0f,
    val isEqualizerActive: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentColor: AppAccentColor = AppAccentColor.CORAL,
    val minDurationSeconds: Int = 30,
    val sortOrder: TrackSortOrder = TrackSortOrder.TITLE,
    val sortAscending: Boolean = true,
    val miniPlayerSwipeEnabled: Boolean = true,
    val isRefreshingLibrary: Boolean = false,
    val currentLyrics: SongLyrics? = null,
    val isLoadingLyrics: Boolean = false,
    val backupBusy: Boolean = false,
    val backupStatusMessage: String? = null,
    val guideCheckedSteps: Set<String> = emptySet()
)
