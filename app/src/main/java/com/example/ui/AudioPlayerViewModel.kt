package com.example.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.backup.BackupManager
import com.example.data.local.MusicDatabase
import com.example.data.local.entity.FavoriteSongEntity
import com.example.data.local.entity.PlaylistEntity
import com.example.data.local.entity.PlaylistSongEntity
import com.example.data.local.entity.SongMetadataOverrideEntity
import com.example.data.model.Song
import com.example.data.playback.PlaybackService
import com.example.data.playback.VisualizerBus
import com.example.data.preference.PlaybackPreferences
import com.example.data.preference.TrackSortOrder
import com.example.data.repository.CoverArtStorage
import com.example.data.repository.LocalAudioRepository
import com.example.data.repository.LyricsRepository
import com.example.ui.theme.AlbumColorExtractor
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppThemeMode
import com.example.widget.MusicWidgetStateStore
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class, UnstableApi::class)
class AudioPlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LocalAudioRepository(application)
    private val lyricsRepository = LyricsRepository(application)
    private val database = MusicDatabase.getDatabase(application)
    private val musicDao = database.musicDao()
    private val preferences = PlaybackPreferences(application)

    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()
    val visualizerBands: StateFlow<FloatArray> = VisualizerBus.bands

    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lyricsJob: Job? = null
    private var accentJob: Job? = null
    private var folderScanJob: Job? = null

    private var rawScannedSongs: List<Song> = emptyList()
    private var externalSongs: List<Song> = emptyList()
    private var safFolderSongs: List<Song> = emptyList()
    private val pendingReaddedFolderUris = mutableSetOf<String>()
    private var metadataOverridesMap: Map<Long, SongMetadataOverrideEntity> = emptyMap()
    private var allSongsRaw: List<Song> = emptyList()
    private var pendingExternalUris: List<Uri>? = null
    private var pendingExternalReadyCallback: (() -> Unit)? = null
    private var isExternalLaunchActive: Boolean = false
    private var hasLoadedSnapshot = false
    private var hasRestoredQueue = false
    private var pendingRestoreSongId: Long = -1L
    private var pendingRestorePositionMs: Long = 0L
    private var lastSavedPositionTickMs: Long = 0L
    private var lastRecordedPlaySongId: Long = -1L

    init {
        observeMetadataOverrides()
        loadSongs()
        restorePlaybackSnapshot()
        initializeMediaController(application)
        observePreferences()
        observeFavorites()
        observePlaylists()
        observeCurrentSongPlaylists()
    }

    private fun restorePlaybackSnapshot() {
        viewModelScope.launch {
            val snap = preferences.loadPlaybackSnapshot()
            if (!isExternalLaunchActive) {
                pendingRestoreSongId = snap.lastSongId
                pendingRestorePositionMs = snap.lastPositionMs
            }

            val preset = EqualizerPreset.entries.firstOrNull { it.name == snap.eqPresetName }
                ?: matchPreset(snap.eqBands, snap.bassBoost)
            val eqActive = snap.eqBands.any { abs(it) > 0.05f } || snap.bassBoost > 1f

            _uiState.update {
                it.copy(
                    isShuffleEnabled = if (isExternalLaunchActive) false else snap.shuffleEnabled,
                    repeatMode = snap.repeatMode,
                    isRepeatOne = snap.repeatMode == Player.REPEAT_MODE_ONE,
                    playbackSpeed = snap.playbackSpeed,
                    equalizerPreset = preset,
                    equalizerBands = snap.eqBands,
                    bassBoostStrength = snap.bassBoost,
                    isEqualizerActive = eqActive,
                    sleepTimerFadeEnabled = snap.sleepFadeEnabled,
                    skipSilenceEnabled = snap.skipSilenceEnabled,
                    smoothFadeEnabled = snap.smoothFadeEnabled,
                    crossfadeSeconds = snap.crossfadeSeconds,
                    audioBalance = snap.audioBalance
                )
            }
            PlaybackService.applyEqualizerSettings(snap.eqBands, snap.bassBoost)
            PlaybackService.applyAudioComfortSettings(
                skipSilence = snap.skipSilenceEnabled,
                smoothFade = snap.smoothFadeEnabled,
                crossfadeSec = snap.crossfadeSeconds,
                balance = snap.audioBalance
            )
            applyControllerSettings()
            hasLoadedSnapshot = true
            if (!isExternalLaunchActive) {
                tryRestoreInitialQueue()
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
                MusicWidgetStateStore.saveAppearanceAndRefresh(
                    getApplication(),
                    mode,
                    _uiState.value.accentColor
                )
            }
        }
        viewModelScope.launch {
            preferences.accentColor.collect { accent ->
                _uiState.update { it.copy(accentColor = accent) }
                MusicWidgetStateStore.saveAppearanceAndRefresh(
                    getApplication(),
                    _uiState.value.themeMode,
                    accent
                )
            }
        }
        viewModelScope.launch {
            preferences.sortOrder.collect { order ->
                _uiState.update { it.copy(sortOrder = order) }
            }
        }
        viewModelScope.launch {
            preferences.sortAscending.collect { ascending ->
                _uiState.update { it.copy(sortAscending = ascending) }
            }
        }
        viewModelScope.launch {
            preferences.sleepFadeEnabled.collect { enabled ->
                _uiState.update { it.copy(sleepTimerFadeEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            preferences.miniPlayerSwipeEnabled.collect { enabled ->
                _uiState.update { it.copy(miniPlayerSwipeEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            preferences.excludedFolders.collect { excluded ->
                _uiState.update { it.copy(excludedFolders = excluded) }
                applyFolderExclusions()
            }
        }
        viewModelScope.launch {
            preferences.excludedSongIds.collect { excludedIds ->
                _uiState.update { it.copy(excludedSongIds = excludedIds) }
                applyFolderExclusions()
            }
        }
        viewModelScope.launch {
            preferences.addedFolderUris.collect { uris ->
                _uiState.update { it.copy(addedFolderUris = uris) }
                refreshAddedFolderTrees(uris)
            }
        }
        viewModelScope.launch {
            preferences.recentSongIds.collect { recent ->
                _uiState.update { it.copy(recentSongIds = recent) }
            }
        }
        viewModelScope.launch {
            preferences.playCounts.collect { counts ->
                _uiState.update { it.copy(playCounts = counts) }
            }
        }
        viewModelScope.launch {
            preferences.skipSilenceEnabled.collect { enabled ->
                _uiState.update { it.copy(skipSilenceEnabled = enabled) }
                syncAudioComfortToService()
            }
        }
        viewModelScope.launch {
            preferences.smoothFadeEnabled.collect { enabled ->
                _uiState.update { it.copy(smoothFadeEnabled = enabled) }
                syncAudioComfortToService()
            }
        }
        viewModelScope.launch {
            preferences.crossfadeSeconds.collect { sec ->
                _uiState.update { it.copy(crossfadeSeconds = sec) }
                syncAudioComfortToService()
            }
        }
        viewModelScope.launch {
            preferences.audioBalance.collect { bal ->
                _uiState.update { it.copy(audioBalance = bal) }
                syncAudioComfortToService()
            }
        }
        viewModelScope.launch {
            preferences.hapticsEnabled.collect { enabled ->
                _uiState.update { it.copy(hapticsEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            preferences.dynamicAccentEnabled.collect { enabled ->
                _uiState.update { it.copy(dynamicAccentEnabled = enabled) }
                if (enabled) {
                    extractDynamicAccentFor(_uiState.value.currentSong)
                } else {
                    accentJob?.cancel()
                    _uiState.update { it.copy(dynamicAccentColor = null) }
                }
            }
        }
        viewModelScope.launch {
            preferences.guideCheckedSteps.collect { steps ->
                _uiState.update { it.copy(guideCheckedSteps = steps) }
            }
        }
        viewModelScope.launch {
            preferences.visualizerMode.collect { mode ->
                _uiState.update { it.copy(visualizerMode = mode) }
            }
        }
        viewModelScope.launch {
            preferences.minDurationSeconds
                .distinctUntilChanged()
                .collect { minSec ->
                    _uiState.update { it.copy(minDurationSeconds = minSec) }
                    loadSongs(minSec)
                }
        }
    }

    private fun syncAudioComfortToService() {
        val s = _uiState.value
        PlaybackService.applyAudioComfortSettings(
            skipSilence = s.skipSilenceEnabled,
            smoothFade = s.smoothFadeEnabled,
            crossfadeSec = s.crossfadeSeconds,
            balance = s.audioBalance
        )
    }

    private fun initializeMediaController(context: Application) {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener({
            mediaController = controllerFuture.get()
            setupPlayerListener()
            applyControllerSettings()
            val pending = pendingExternalUris
            val cb = pendingExternalReadyCallback
            if (!pending.isNullOrEmpty()) {
                pendingExternalUris = null
                pendingExternalReadyCallback = null
                handleExternalAudioUris(pending, cb ?: {})
            } else {
                tryRestoreInitialQueue()
            }
        }, MoreExecutors.directExecutor())
    }

    private fun applyControllerSettings() {
        val controller = mediaController ?: return
        val state = _uiState.value
        controller.shuffleModeEnabled = state.isShuffleEnabled
        controller.repeatMode = state.repeatMode
        controller.setPlaybackSpeed(state.playbackSpeed)
    }

    private fun tryRestoreInitialQueue() {
        if (hasRestoredQueue || !hasLoadedSnapshot) return
        val controller = mediaController ?: return
        val songs = _uiState.value.songs
        if (songs.isEmpty()) return

        hasRestoredQueue = true
        if (controller.mediaItemCount > 0) {
            syncQueueFromController()
            updateCurrentSongFromPlayer()
            _uiState.update { it.copy(isPlaying = controller.isPlaying) }
            if (controller.isPlaying) startProgressPolling()
            return
        }

        val sorted = filteredSongs().ifEmpty { songs }
        val savedIndex = if (pendingRestoreSongId != -1L) {
            sorted.indexOfFirst { it.id == pendingRestoreSongId }.takeIf { it >= 0 } ?: 0
        } else 0
        val startSong = sorted[savedIndex]
        val clampedPos = if (startSong.id == pendingRestoreSongId && startSong.duration > 0) {
            pendingRestorePositionMs.coerceIn(0L, (startSong.duration - 1000L).coerceAtLeast(0L))
        } else 0L

        prepareQueue(sorted, savedIndex, startPositionMs = clampedPos, autoPlay = false)
    }

    private fun setupPlayerListener() {
        mediaController?.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    val state = _uiState.value
                    if (!state.smoothFadeEnabled && state.crossfadeSeconds == 0 &&
                        (state.sleepTimerRemainingSec == 0 || state.sleepTimerRemainingSec > 15)
                    ) {
                        mediaController?.volume = 1f
                    }
                    state.currentSong?.let { maybeRecordSongPlayed(it.id) }
                    startProgressPolling()
                } else {
                    stopProgressPolling()
                    persistCurrentPositionNow()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateCurrentSongFromPlayer()
                if (mediaController?.isPlaying == true) {
                    mediaItem?.mediaId?.toLongOrNull()?.let { maybeRecordSongPlayed(it, forceNew = true) }
                }
                persistCurrentPositionNow()
            }
        })
    }

    private fun maybeRecordSongPlayed(songId: Long, forceNew: Boolean = false) {
        if (!forceNew && songId == lastRecordedPlaySongId) return
        lastRecordedPlaySongId = songId
        viewModelScope.launch {
            preferences.recordSongPlayed(songId)
        }
    }

    private fun extractDynamicAccentFor(song: Song?) {
        if (!_uiState.value.dynamicAccentEnabled) return
        accentJob?.cancel()
        val artUri = song?.albumArtUri
        if (artUri == null) {
            _uiState.update { it.copy(dynamicAccentColor = null) }
            return
        }
        accentJob = viewModelScope.launch {
            val extracted = AlbumColorExtractor.extractAccent(getApplication(), artUri)
            if (_uiState.value.dynamicAccentEnabled) {
                _uiState.update { it.copy(dynamicAccentColor = extracted) }
            }
        }
    }

    private fun updateCurrentSongFromPlayer() {
        val controller = mediaController ?: return
        val mediaItem = controller.currentMediaItem ?: return
        val songId = mediaItem.mediaId.toLongOrNull() ?: return
        val state = _uiState.value
        val matchedSong = state.queue.find { it.id == songId }
            ?: state.songs.find { it.id == songId }
            ?: allSongsRaw.find { it.id == songId }
            ?: safFolderSongs.find { it.id == songId }
        val previousSongId = state.currentSong?.id
        val controllerDuration = controller.duration.takeIf { it > 0L }
        val controllerPos = controller.currentPosition.coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                currentSong = matchedSong,
                currentQueueIndex = controller.currentMediaItemIndex,
                currentPosition = controllerPos,
                totalDuration = controllerDuration ?: matchedSong?.duration ?: 0L
            )
        }
        if (matchedSong != null && matchedSong.id != previousSongId) {
            loadLyricsFor(matchedSong)
            extractDynamicAccentFor(matchedSong)
        }
    }

    private fun syncQueueFromController() {
        val controller = mediaController ?: return
        val songById = _uiState.value.songs.associateBy { it.id }
        val rebuilt = (0 until controller.mediaItemCount).mapNotNull { idx ->
            val id = controller.getMediaItemAt(idx).mediaId.toLongOrNull()
            id?.let { songById[it] }
        }
        _uiState.update {
            it.copy(
                queue = rebuilt,
                currentQueueIndex = controller.currentMediaItemIndex
            )
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                mediaController?.let { controller ->
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: _uiState.value.currentSong?.duration
                        ?: 1L
                    _uiState.update {
                        it.copy(
                            currentPosition = pos,
                            totalDuration = dur
                        )
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastSavedPositionTickMs >= 3000L) {
                        lastSavedPositionTickMs = now
                        _uiState.value.currentSong?.let { song ->
                            preferences.setLastPlaybackPosition(song.id, pos)
                        }
                    }
                }
                delay(350L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
    }

    private fun persistCurrentPositionNow() {
        val songId = _uiState.value.currentSong?.id ?: return
        val pos = mediaController?.currentPosition?.coerceAtLeast(0L) ?: _uiState.value.currentPosition
        viewModelScope.launch {
            preferences.setLastPlaybackPosition(songId, pos)
        }
    }

    fun loadLibraryIfPermitted() {
        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
        if (hasPermission) {
            loadSongs()
        }
    }

    fun loadSongs(
        minDurationSeconds: Int = _uiState.value.minDurationSeconds
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingLibrary = true) }
            rawScannedSongs = repository.getLocalSongs(
                minDurationSeconds = minDurationSeconds
            )
            rebuildCatalogWithOverrides(clearRefreshing = true)
            if (_uiState.value.addedFolderUris.isNotEmpty()) {
                refreshAddedFolderTrees(_uiState.value.addedFolderUris)
            }
            val visibleSongs = _uiState.value.songs
            if (!isExternalLaunchActive) {
                if (!hasRestoredQueue) {
                    tryRestoreInitialQueue()
                } else if (_uiState.value.queue.isEmpty() && visibleSongs.isNotEmpty()) {
                    prepareQueue(filteredSongs().ifEmpty { visibleSongs }, 0, autoPlay = false)
                }
            }
            _uiState.value.currentSong?.let { song ->
                if (_uiState.value.currentLyrics == null) {
                    loadLyricsFor(song)
                }
                if (_uiState.value.dynamicAccentEnabled && _uiState.value.dynamicAccentColor == null) {
                    extractDynamicAccentFor(song)
                }
            }
        }
    }

    private fun observeMetadataOverrides() {
        viewModelScope.launch {
            musicDao.getAllMetadataOverrides().collect { rows ->
                metadataOverridesMap = rows.associateBy { it.songId }
                if (rawScannedSongs.isNotEmpty()) {
                    rebuildCatalogWithOverrides()
                }
            }
        }
    }

    private fun rebuildCatalogWithOverrides(clearRefreshing: Boolean = false) {
        val overriddenScanned = rawScannedSongs.map { song ->
            CoverArtStorage.applyOverride(song, metadataOverridesMap[song.id])
        }
        allSongsRaw = overriddenScanned + externalSongs
        applyFolderExclusions(clearRefreshing = clearRefreshing)
        syncQueueMetadataWithCatalog()
    }

    private fun syncQueueMetadataWithCatalog() {
        val byId = allSongsRaw.associateBy { it.id }
        if (byId.isEmpty()) return
        val state = _uiState.value
        val updatedQueue = state.queue.map { byId[it.id] ?: it }
        val updatedCurrent = state.currentSong?.let { byId[it.id] ?: it }
        val changedCurrent = updatedCurrent != null && updatedCurrent != state.currentSong
        if (updatedQueue != state.queue || changedCurrent) {
            _uiState.update {
                it.copy(
                    queue = updatedQueue,
                    currentSong = updatedCurrent
                )
            }
            if (changedCurrent && updatedCurrent != null) {
                extractDynamicAccentFor(updatedCurrent)
                updateWidgetAndControllerForSong(updatedCurrent)
            }
        }
    }

    private fun updateWidgetAndControllerForSong(song: Song) {
        val controller = mediaController
        if (controller != null) {
            for (idx in 0 until controller.mediaItemCount) {
                val item = controller.getMediaItemAt(idx)
                if (item.mediaId.toLongOrNull() == song.id) {
                    val isCurrent = idx == controller.currentMediaItemIndex
                    if (isCurrent) {
                        val pos = controller.currentPosition.coerceAtLeast(0L)
                        val playing = controller.isPlaying
                        controller.replaceMediaItem(idx, toMediaItem(song))
                        controller.seekTo(idx, pos)
                        if (playing) controller.play()
                    } else {
                        controller.replaceMediaItem(idx, toMediaItem(song))
                    }
                    break
                }
            }
        }
        if (_uiState.value.currentSong?.id == song.id) {
            viewModelScope.launch {
                val s = _uiState.value
                MusicWidgetStateStore.savePlaybackAndRefresh(
                    context = getApplication(),
                    songId = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    albumArtUri = song.albumArtUri?.toString(),
                    isPlaying = s.isPlaying,
                    isFavorite = s.favoriteSongIds.contains(song.id),
                    positionMs = s.currentPosition,
                    durationMs = s.totalDuration.takeIf { it > 0L } ?: song.duration
                )
            }
        }
    }

    fun getOriginalSong(songId: Long): Song? = rawScannedSongs.find { it.id == songId }

    fun saveSongTags(
        song: Song,
        title: String,
        artist: String,
        album: String,
        pickedCoverUri: Uri?,
        removeCover: Boolean
    ) {
        val trimmedTitle = title.trim().ifEmpty { song.title }
        val trimmedArtist = artist.trim().ifEmpty { song.artist }
        val trimmedAlbum = album.trim().ifEmpty { song.album }

        viewModelScope.launch {
            val existing = metadataOverridesMap[song.id]
            val artPath = when {
                removeCover -> {
                    CoverArtStorage.deleteCoversForSong(getApplication(), song.id)
                    null
                }
                pickedCoverUri != null -> {
                    CoverArtStorage.saveCustomCover(getApplication(), song.id, pickedCoverUri)
                        ?: existing?.customArtPath
                }
                else -> existing?.customArtPath
            }
            val entity = SongMetadataOverrideEntity(
                songId = song.id,
                customTitle = trimmedTitle,
                customArtist = trimmedArtist,
                customAlbum = trimmedAlbum,
                customArtPath = artPath,
                clearArt = removeCover
            )
            musicDao.upsertMetadataOverride(entity)
        }
    }

    fun resetSongTags(songId: Long) {
        viewModelScope.launch {
            CoverArtStorage.deleteCoversForSong(getApplication(), songId)
            musicDao.deleteMetadataOverride(songId)
        }
    }

    fun toggleVisualizer() {
        val next = when (_uiState.value.visualizerMode) {
            VisualizerMode.WAVE -> VisualizerMode.BARS
            VisualizerMode.BARS -> VisualizerMode.OFF
            VisualizerMode.OFF -> VisualizerMode.WAVE
        }
        _uiState.update { it.copy(visualizerMode = next) }
        viewModelScope.launch { preferences.setVisualizerMode(next) }
    }

    private fun applyFolderExclusions(clearRefreshing: Boolean = false) {
        val excludedFolders = _uiState.value.excludedFolders
        val excludedSongIds = _uiState.value.excludedSongIds
        val visible = allSongsRaw.filterNot { song ->
            (song.folderPath.isNotEmpty() && excludedFolders.contains(song.folderPath)) ||
                excludedSongIds.contains(song.id)
        }
        val folders = allSongsRaw
            .filterNot { excludedSongIds.contains(it.id) }
            .filter { it.folderPath.isNotEmpty() }
            .groupBy { it.folderPath }
            .map { (path, folderSongs) ->
                FolderGroup(
                    name = folderSongs.firstOrNull()?.folderName ?: "Музыка",
                    path = path,
                    songs = folderSongs
                )
            }
            .sortedBy { it.name.lowercase() }

        _uiState.update { state ->
            val activeStillExists = state.currentSong?.let { cur ->
                visible.any { it.id == cur.id } || (state.isPlaying && !excludedSongIds.contains(cur.id))
            } ?: false
            val nextSong = if (activeStillExists) state.currentSong else visible.firstOrNull()
            val nextSelectedFolder = state.selectedFolder?.takeUnless { excludedFolders.contains(it) }
            state.copy(
                songs = visible,
                allFolders = folders,
                selectedFolder = nextSelectedFolder,
                currentSong = nextSong,
                totalDuration = if (activeStillExists) state.totalDuration else (nextSong?.duration ?: 0L),
                isRefreshingLibrary = if (clearRefreshing) false else state.isRefreshingLibrary
            )
        }
    }

    fun handleExternalAudioUris(uris: List<Uri>, onReadyToPlay: () -> Unit = {}) {
        if (uris.isEmpty()) return
        if (mediaController == null) {
            pendingExternalUris = uris
            pendingExternalReadyCallback = onReadyToPlay
            isExternalLaunchActive = true
            return
        }
        isExternalLaunchActive = true
        viewModelScope.launch {
            try {
                val resolvedSongs = repository.resolveSongsFromUris(uris, allSongsRaw)
                if (resolvedSongs.isNotEmpty()) {
                    val newExternal = resolvedSongs.filterNot { s -> allSongsRaw.any { it.id == s.id } }
                    if (newExternal.isNotEmpty()) {
                        externalSongs = externalSongs + newExternal
                        rebuildCatalogWithOverrides()
                    }
                    mediaController?.shuffleModeEnabled = false
                    _uiState.update { it.copy(isShuffleEnabled = false) }
                    prepareQueue(resolvedSongs, startIndex = 0, autoPlay = true)
                    onReadyToPlay()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun excludeSong(song: Song) {
        viewModelScope.launch {
            preferences.excludeSong(song.id)
            val updatedQueue = _uiState.value.queue.filterNot { it.id == song.id }
            val isCurrent = _uiState.value.currentSong?.id == song.id
            if (isCurrent) {
                if (updatedQueue.isNotEmpty()) {
                    val nextSong = updatedQueue.first()
                    val idx = updatedQueue.indexOfFirst { it.id == nextSong.id }.coerceAtLeast(0)
                    prepareQueue(updatedQueue, startIndex = idx, autoPlay = _uiState.value.isPlaying)
                } else {
                    mediaController?.stop()
                    mediaController?.clearMediaItems()
                    _uiState.update {
                        it.copy(
                            queue = emptyList(),
                            currentSong = null,
                            isPlaying = false,
                            currentPosition = 0L,
                            totalDuration = 0L
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(queue = updatedQueue) }
                mediaController?.let { controller ->
                    for (i in controller.mediaItemCount - 1 downTo 0) {
                        if (controller.getMediaItemAt(i).mediaId == song.id.toString()) {
                            controller.removeMediaItem(i)
                        }
                    }
                }
            }
            applyFolderExclusions()
        }
    }

    fun excludeAlbum(albumName: String) {
        val targetSongs = _uiState.value.songs.filter { it.album == albumName }
        val targetIds = targetSongs.map { it.id }.toSet()
        if (targetIds.isEmpty()) {
            _uiState.update { state ->
                if (state.selectedAlbum == albumName) state.copy(selectedAlbum = null) else state
            }
            return
        }

        _uiState.update { state ->
            state.copy(
                excludedSongIds = state.excludedSongIds + targetIds,
                selectedAlbum = if (state.selectedAlbum == albumName) null else state.selectedAlbum
            )
        }
        applyFolderExclusions()

        viewModelScope.launch {
            preferences.excludeSongs(targetIds)
            val updatedQueue = _uiState.value.queue.filterNot { targetIds.contains(it.id) }
            val currentIsTarget = _uiState.value.currentSong?.id?.let { targetIds.contains(it) } == true
            if (currentIsTarget) {
                if (updatedQueue.isNotEmpty()) {
                    prepareQueue(updatedQueue, startIndex = 0, autoPlay = _uiState.value.isPlaying)
                } else {
                    mediaController?.stop()
                    mediaController?.clearMediaItems()
                    _uiState.update {
                        it.copy(
                            queue = emptyList(),
                            currentSong = null,
                            isPlaying = false,
                            currentPosition = 0L,
                            totalDuration = 0L
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(queue = updatedQueue) }
                mediaController?.let { controller ->
                    val strIds = targetIds.map { it.toString() }.toSet()
                    for (i in controller.mediaItemCount - 1 downTo 0) {
                        if (strIds.contains(controller.getMediaItemAt(i).mediaId)) {
                            controller.removeMediaItem(i)
                        }
                    }
                }
            }
        }
    }

    fun restoreSong(songId: Long) {
        viewModelScope.launch {
            preferences.restoreSong(songId)
            applyFolderExclusions()
        }
    }

    fun restoreAllExcludedSongs() {
        viewModelScope.launch {
            preferences.clearExcludedSongs()
            applyFolderExclusions()
        }
    }

    fun getExcludedSongs(): List<Song> {
        val excludedIds = _uiState.value.excludedSongIds
        return allSongsRaw.filter { excludedIds.contains(it.id) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setAccentColor(accent: AppAccentColor) {
        _uiState.update { it.copy(accentColor = accent) }
        viewModelScope.launch { preferences.setAccentColor(accent) }
    }

    fun setMinDurationSeconds(seconds: Int) {
        _uiState.update { it.copy(minDurationSeconds = seconds) }
        viewModelScope.launch { preferences.setMinDurationSeconds(seconds) }
    }

    fun setSortOrder(order: TrackSortOrder) {
        _uiState.update { it.copy(sortOrder = order, useManualPlaylistOrder = false) }
        viewModelScope.launch { preferences.setSortOrder(order) }
        val state = _uiState.value
        if (!(state.selectedFilter == MusicFilter.FOLDERS && state.selectedFolder == null)) {
            syncQueueWithCurrentSort()
        }
    }

    fun toggleSortDirection() {
        val next = !_uiState.value.sortAscending
        _uiState.update { it.copy(sortAscending = next, useManualPlaylistOrder = false) }
        viewModelScope.launch { preferences.setSortAscending(next) }
        val state = _uiState.value
        if (!(state.selectedFilter == MusicFilter.FOLDERS && state.selectedFolder == null)) {
            syncQueueWithCurrentSort()
        }
    }

    fun setUseManualPlaylistOrder() {
        _uiState.update { it.copy(useManualPlaylistOrder = true) }
    }

    fun setPlaylistSortOrder(order: PlaylistSortOrder) {
        val defaultAsc = when (order) {
            PlaylistSortOrder.NAME -> true
            PlaylistSortOrder.RECENT, PlaylistSortOrder.TRACK_COUNT -> false
        }
        _uiState.update {
            it.copy(playlistSortOrder = order, playlistSortAscending = defaultAsc)
        }
    }

    fun togglePlaylistSortDirection() {
        _uiState.update {
            it.copy(playlistSortAscending = !it.playlistSortAscending)
        }
    }

    private fun syncQueueWithCurrentSort() {
        val currentSong = _uiState.value.currentSong ?: return
        val currentQueue = _uiState.value.queue
        if (currentQueue.isEmpty()) return

        val baseQueue = if (currentQueue.size > 1) {
            currentQueue
        } else {
            val fromFiltered = filteredSongs()
            if (fromFiltered.any { it.id == currentSong.id }) fromFiltered else currentQueue
        }

        val sortedQueue = sortSongs(baseQueue, _uiState.value)
        val newIndex = sortedQueue.indexOfFirst { it.id == currentSong.id }
        if (newIndex == -1) return

        val controller = mediaController
        if (controller != null && controller.mediaItemCount > 0) {
            val currentMediaId = currentSong.id.toString()
            var currentIndex = controller.currentMediaItemIndex
            if (currentIndex !in 0 until controller.mediaItemCount ||
                controller.getMediaItemAt(currentIndex).mediaId != currentMediaId
            ) {
                currentIndex = (0 until controller.mediaItemCount).firstOrNull { idx ->
                    controller.getMediaItemAt(idx).mediaId == currentMediaId
                } ?: -1
            }

            _uiState.update {
                it.copy(
                    queue = sortedQueue,
                    currentQueueIndex = newIndex
                )
            }

            if (currentIndex != -1) {
                val alreadyMatches = controller.mediaItemCount == sortedQueue.size &&
                    (0 until controller.mediaItemCount).all { idx ->
                        controller.getMediaItemAt(idx).mediaId == sortedQueue[idx].id.toString()
                    }
                if (!alreadyMatches) {
                    val count = controller.mediaItemCount
                    if (currentIndex + 1 < count) {
                        controller.removeMediaItems(currentIndex + 1, count)
                    }
                    if (currentIndex > 0) {
                        controller.removeMediaItems(0, currentIndex)
                    }
                    val beforeItems = sortedQueue.subList(0, newIndex).map { toMediaItem(it) }
                    val afterItems = sortedQueue.subList(newIndex + 1, sortedQueue.size).map { toMediaItem(it) }
                    if (beforeItems.isNotEmpty()) {
                        controller.addMediaItems(0, beforeItems)
                    }
                    if (afterItems.isNotEmpty()) {
                        controller.addMediaItems(afterItems)
                    }
                }
            } else {
                val currentPos = controller.currentPosition.coerceAtLeast(0L)
                val isPlaying = controller.isPlaying
                val mediaItems = sortedQueue.map { toMediaItem(it) }
                controller.setMediaItems(mediaItems, newIndex, currentPos)
                controller.prepare()
                if (isPlaying && !controller.isPlaying) {
                    controller.play()
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    queue = sortedQueue,
                    currentQueueIndex = newIndex
                )
            }
        }
    }

    fun setMiniPlayerSwipeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(miniPlayerSwipeEnabled = enabled) }
        viewModelScope.launch { preferences.setMiniPlayerSwipeEnabled(enabled) }
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        _uiState.update { it.copy(skipSilenceEnabled = enabled) }
        syncAudioComfortToService()
        viewModelScope.launch { preferences.setSkipSilenceEnabled(enabled) }
    }

    fun setSmoothFadeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(smoothFadeEnabled = enabled) }
        syncAudioComfortToService()
        viewModelScope.launch { preferences.setSmoothFadeEnabled(enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 8)
        _uiState.update { it.copy(crossfadeSeconds = clamped) }
        syncAudioComfortToService()
        viewModelScope.launch { preferences.setCrossfadeSeconds(clamped) }
    }

    fun setAudioBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f).let { if (abs(it) < 0.03f) 0f else it }
        _uiState.update { it.copy(audioBalance = clamped) }
        syncAudioComfortToService()
        viewModelScope.launch { preferences.setAudioBalance(clamped) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        viewModelScope.launch { preferences.setHapticsEnabled(enabled) }
    }

    fun setDynamicAccentEnabled(enabled: Boolean) {
        _uiState.update { it.copy(dynamicAccentEnabled = enabled) }
        if (enabled) {
            extractDynamicAccentFor(_uiState.value.currentSong)
        } else {
            accentJob?.cancel()
            _uiState.update { it.copy(dynamicAccentColor = null) }
        }
        viewModelScope.launch { preferences.setDynamicAccentEnabled(enabled) }
    }

    fun toggleExcludedFolder(folderPath: String) {
        if (folderPath.isBlank()) return
        val next = _uiState.value.excludedFolders.toMutableSet().apply {
            if (!add(folderPath)) {
                remove(folderPath)
                // Also unhide any SAF subfolder IDs whose tracks live inside this restored folder
                val toUnhideSafIds = _uiState.value.userFolderTreeNodes
                    .flatMap { flattenSubfolders(it) }
                    .filter { sub ->
                        contains(sub.id) && sub.collectAllTracks().all { it.folderPath == folderPath }
                    }
                    .map { it.id }
                removeAll(toUnhideSafIds.toSet())
            }
        }
        _uiState.update { it.copy(excludedFolders = next) }
        applyFolderExclusions()
        viewModelScope.launch { preferences.setExcludedFolders(next) }
    }

    fun excludeFolderNode(node: FolderNode) {
        if (node.isUserRoot && !node.uri.isNullOrBlank()) {
            removeRootFolderUri(node.uri)
            return
        }
        val tracks = node.collectAllTracks()
        val trackFolderPaths = tracks.mapNotNull { it.folderPath.takeIf { p -> p.isNotBlank() } }.toSet()
        val additions = LinkedHashSet<String>().apply {
            addAll(trackFolderPaths)
            if (!node.id.startsWith("ms:") || trackFolderPaths.isEmpty()) {
                add(node.id)
            }
        }
        if (additions.isEmpty()) return

        val nextExcluded = _uiState.value.excludedFolders + additions
        val removedIds = flattenSubfolders(node).map { it.id }.toSet() + node.id
        _uiState.update { state ->
            state.copy(
                excludedFolders = nextExcluded,
                expandedFolderIds = state.expandedFolderIds - removedIds
            )
        }
        applyFolderExclusions()
        viewModelScope.launch { preferences.setExcludedFolders(nextExcluded) }
    }

    private fun flattenSubfolders(node: FolderNode): List<FolderNode> {
        if (node.subfolders.isEmpty()) return emptyList()
        val result = mutableListOf<FolderNode>()
        node.subfolders.forEach { child ->
            result.add(child)
            result.addAll(flattenSubfolders(child))
        }
        return result
    }

    fun clearExcludedFolders() {
        _uiState.update { it.copy(excludedFolders = emptySet()) }
        applyFolderExclusions()
        viewModelScope.launch { preferences.setExcludedFolders(emptySet()) }
    }

    fun setHistoryMode(mode: HistoryMode) {
        _uiState.update { it.copy(historyMode = mode) }
    }

    fun clearListeningHistory() {
        lastRecordedPlaySongId = -1L
        _uiState.update { it.copy(recentSongIds = emptyList(), playCounts = emptyMap()) }
        viewModelScope.launch { preferences.clearListeningHistory() }
    }

    fun toggleGuideStep(stepId: String) {
        val next = _uiState.value.guideCheckedSteps.toMutableSet().apply {
            if (!add(stepId)) remove(stepId)
        }
        _uiState.update { it.copy(guideCheckedSteps = next) }
        viewModelScope.launch { preferences.setGuideCheckedSteps(next) }
    }

    fun resetGuideChecklist() {
        _uiState.update { it.copy(guideCheckedSteps = emptySet()) }
        viewModelScope.launch { preferences.setGuideCheckedSteps(emptySet()) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        viewModelScope.launch { preferences.setPlaybackSpeed(clamped) }
    }

    fun setSleepTimerFadeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(sleepTimerFadeEnabled = enabled) }
        if (!enabled) {
            PlaybackService.setSleepTimerFading(false)
            mediaController?.volume = 1f
        }
        viewModelScope.launch { preferences.setSleepFadeEnabled(enabled) }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            musicDao.getFavoriteSongIds().collect { ids ->
                _uiState.update { it.copy(favoriteSongIds = ids.toSet()) }
            }
        }
    }

    private fun observePlaylists() {
        viewModelScope.launch {
            musicDao.getPlaylists().collect { playlists ->
                _uiState.update { state ->
                    val selectedStillExists = state.selectedPlaylistId?.let { id ->
                        playlists.any { it.playlistId == id }
                    } ?: true
                    state.copy(
                        playlists = playlists,
                        selectedPlaylistId = if (selectedStillExists) state.selectedPlaylistId else null
                    )
                }
            }
        }
        viewModelScope.launch {
            musicDao.getAllPlaylistSongs().collect { rows ->
                val orderedMap = rows.groupBy({ it.playlistId }, { it.songId })
                val setMap = orderedMap.mapValues { (_, ids) -> ids.toSet() }
                _uiState.update {
                    it.copy(
                        playlistSongMap = setMap,
                        playlistOrderedSongIds = orderedMap
                    )
                }
            }
        }
    }

    private fun observeCurrentSongPlaylists() {
        viewModelScope.launch {
            _uiState
                .map { it.currentSong?.id }
                .distinctUntilChanged()
                .flatMapLatest { songId ->
                    if (songId == null) flowOf(emptyList())
                    else musicDao.getPlaylistIdsForSong(songId)
                }
                .collect { playlistIds ->
                    _uiState.update { it.copy(currentSongPlaylistIds = playlistIds.toSet()) }
                }
        }
    }

    fun prepareQueue(
        songs: List<Song>,
        startIndex: Int,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val controller = mediaController
        val targetSong = songs[safeIndex]

        _uiState.update {
            it.copy(
                queue = songs,
                currentQueueIndex = safeIndex,
                currentSong = targetSong,
                currentPosition = startPositionMs,
                totalDuration = targetSong.duration
            )
        }
        loadLyricsFor(targetSong)
        extractDynamicAccentFor(targetSong)

        if (controller == null) return
        val mediaItems = songs.map { toMediaItem(it) }
        controller.volume = 1f
        controller.setMediaItems(mediaItems, safeIndex, startPositionMs)
        controller.setPlaybackSpeed(_uiState.value.playbackSpeed)
        controller.prepare()
        if (autoPlay) {
            controller.play()
            maybeRecordSongPlayed(targetSong.id, forceNew = true)
        }
        viewModelScope.launch {
            preferences.setLastPlaybackPosition(targetSong.id, startPositionMs)
            MusicWidgetStateStore.savePlaybackAndRefresh(
                context = getApplication(),
                songId = targetSong.id,
                title = targetSong.title,
                artist = targetSong.artist,
                album = targetSong.album,
                albumArtUri = targetSong.albumArtUri?.toString(),
                isPlaying = autoPlay,
                isFavorite = _uiState.value.favoriteSongIds.contains(targetSong.id),
                positionMs = startPositionMs,
                durationMs = targetSong.duration
            )
        }
    }

    private fun toMediaItem(song: Song): MediaItem {
        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .setArtworkUri(song.albumArtUri)
                    .setDurationMs(song.duration.takeIf { it > 0L })
                    .build()
            )
            .build()
    }

    fun playSong(song: Song, sourceList: List<Song> = filteredSongs()) {
        val index = sourceList.indexOfFirst { it.id == song.id }
        if (index != -1) {
            prepareQueue(sourceList, index, autoPlay = true)
        } else {
            prepareQueue(listOf(song), 0, autoPlay = true)
        }
    }

    fun playNext(song: Song): String {
        val state = _uiState.value
        val currentQueue = state.queue
        if (currentQueue.isEmpty()) {
            prepareQueue(listOf(song), 0, autoPlay = true)
            return "Воспроизводится: ${song.title}"
        }
        val activeIdx = (mediaController?.currentMediaItemIndex ?: state.currentQueueIndex)
            .coerceIn(0, currentQueue.lastIndex)
        val insertIdx = (activeIdx + 1).coerceIn(0, currentQueue.size)
        val updated = currentQueue.toMutableList()
        updated.add(insertIdx, song)
        mediaController?.addMediaItem(insertIdx, toMediaItem(song))
        _uiState.update { it.copy(queue = updated) }
        return "Следующим: ${song.title}"
    }

    fun addToQueueEnd(song: Song): String {
        val currentQueue = _uiState.value.queue
        if (currentQueue.isEmpty()) {
            prepareQueue(listOf(song), 0, autoPlay = false)
            return "Добавлено в очередь: ${song.title}"
        }
        val updated = currentQueue + song
        mediaController?.addMediaItem(toMediaItem(song))
        _uiState.update { it.copy(queue = updated) }
        return "В конец очереди: ${song.title}"
    }

    fun playQueueIndex(index: Int) {
        val queue = _uiState.value.queue
        if (index !in queue.indices) return
        val controller = mediaController ?: return
        controller.volume = 1f
        controller.seekToDefaultPosition(index)
        controller.play()
        updateCurrentSongFromPlayer()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentQueue = _uiState.value.queue
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return
        val updated = currentQueue.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)

        mediaController?.moveMediaItem(fromIndex, toIndex)
        val newActiveIndex = mediaController?.currentMediaItemIndex
            ?: updated.indexOfFirst { it.id == _uiState.value.currentSong?.id }
        _uiState.update {
            it.copy(
                queue = updated,
                currentQueueIndex = newActiveIndex
            )
        }
    }

    fun removeQueueItem(index: Int) {
        val currentQueue = _uiState.value.queue
        if (index !in currentQueue.indices) return
        val updated = currentQueue.toMutableList()
        val removed = updated.removeAt(index)

        val controller = mediaController
        if (controller != null && index < controller.mediaItemCount) {
            controller.removeMediaItem(index)
        }
        val wasCurrent = _uiState.value.currentSong?.id == removed.id
        if (updated.isEmpty()) {
            _uiState.update {
                it.copy(
                    queue = emptyList(),
                    currentQueueIndex = -1,
                    currentSong = null,
                    isPlaying = false,
                    currentPosition = 0L,
                    totalDuration = 0L,
                    currentLyrics = null
                )
            }
        } else {
            val nextIdx = (controller?.currentMediaItemIndex ?: index.coerceAtMost(updated.lastIndex))
                .coerceIn(0, updated.lastIndex)
            val nextSong = if (wasCurrent) updated[nextIdx] else _uiState.value.currentSong
            _uiState.update {
                it.copy(
                    queue = updated,
                    currentQueueIndex = nextIdx,
                    currentSong = nextSong,
                    totalDuration = if (wasCurrent) nextSong?.duration ?: 0L else it.totalDuration
                )
            }
            if (wasCurrent && nextSong != null) {
                loadLyricsFor(nextSong)
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (_uiState.value.smoothFadeEnabled && PlaybackService.togglePlayPauseWithFade()) {
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.volume = 1f
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(clamped)
        _uiState.update { it.copy(currentPosition = clamped) }
        val duration = _uiState.value.totalDuration
        _uiState.value.currentSong?.let { song ->
            viewModelScope.launch {
                preferences.setLastPlaybackPosition(song.id, clamped)
                MusicWidgetStateStore.savePositionOnlyAndRefresh(
                    context = getApplication(),
                    songId = song.id,
                    positionMs = clamped,
                    durationMs = if (duration > 0L) duration else song.duration
                )
            }
        }
    }

    fun skipToNext() {
        mediaController?.seekToNextMediaItem()
        updateCurrentSongFromPlayer()
    }

    fun skipToPrevious() {
        mediaController?.seekToPreviousMediaItem()
        updateCurrentSongFromPlayer()
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            val isFav = _uiState.value.favoriteSongIds.contains(song.id)
            val newFavorite = !isFav
            if (isFav) {
                musicDao.removeFavorite(song.id)
            } else {
                musicDao.addFavorite(FavoriteSongEntity(song.id))
            }
            if (_uiState.value.currentSong?.id == song.id) {
                MusicWidgetStateStore.saveFavoriteOnlyAndRefresh(
                    context = getApplication(),
                    songId = song.id,
                    isFavorite = newFavorite
                )
            }
        }
    }

    fun createPlaylist(name: String, addCurrentSong: Boolean = true, targetSong: Song? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val playlistId = musicDao.insertPlaylist(PlaylistEntity(name = trimmed))
            val songToAdd = targetSong ?: if (addCurrentSong) _uiState.value.currentSong else null
            songToAdd?.let { song ->
                musicDao.addSongToPlaylist(
                    PlaylistSongEntity(playlistId = playlistId, songId = song.id, position = 0)
                )
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            musicDao.renamePlaylist(playlistId, trimmed)
        }
    }

    fun duplicatePlaylist(playlistId: Long) {
        val source = _uiState.value.playlists.firstOrNull { it.playlistId == playlistId } ?: return
        val existingNames = _uiState.value.playlists.map { it.name.lowercase() }.toSet()
        var copyName = "${source.name} (копия)"
        var suffix = 2
        while (existingNames.contains(copyName.lowercase())) {
            copyName = "${source.name} (копия $suffix)"
            suffix++
        }
        viewModelScope.launch {
            val newId = musicDao.insertPlaylist(PlaylistEntity(name = copyName))
            val orderedIds = _uiState.value.playlistOrderedSongIds[playlistId]
                ?: musicDao.getPlaylistSongsOnce(playlistId).map { it.songId }
            if (orderedIds.isNotEmpty()) {
                val entries = orderedIds.mapIndexed { idx, sId ->
                    PlaylistSongEntity(playlistId = newId, songId = sId, position = idx)
                }
                musicDao.addSongsToPlaylist(entries)
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        _uiState.update { state ->
            state.copy(
                playlists = state.playlists.filterNot { it.playlistId == playlistId },
                playlistSongMap = state.playlistSongMap - playlistId,
                playlistOrderedSongIds = state.playlistOrderedSongIds - playlistId,
                selectedPlaylistId = if (state.selectedPlaylistId == playlistId) null else state.selectedPlaylistId,
                currentSongPlaylistIds = state.currentSongPlaylistIds - playlistId
            )
        }
        viewModelScope.launch {
            musicDao.deletePlaylistWithSongs(playlistId)
        }
    }

    fun toggleCurrentSongInPlaylist(playlistId: Long) {
        val songId = _uiState.value.currentSong?.id ?: return
        toggleSongInPlaylist(playlistId, songId)
    }

    fun toggleSongInPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            val exists = _uiState.value.playlistSongMap[playlistId]?.contains(songId) == true
            if (exists) {
                musicDao.removeSongFromPlaylist(playlistId, songId)
            } else {
                val nextPos = musicDao.getNextPlaylistPosition(playlistId)
                musicDao.addSongToPlaylist(
                    PlaylistSongEntity(playlistId = playlistId, songId = songId, position = nextPos)
                )
            }
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            musicDao.removeSongFromPlaylist(playlistId, songId)
            val remaining = _uiState.value.playlistOrderedSongIds[playlistId]
                ?.filter { it != songId }
                ?: return@launch
            musicDao.replacePlaylistSongOrder(playlistId, remaining)
        }
    }

    fun moveSongInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val currentOrder = _uiState.value.playlistOrderedSongIds[playlistId].orEmpty().toMutableList()
        if (fromIndex !in currentOrder.indices || toIndex !in currentOrder.indices || fromIndex == toIndex) return
        val moved = currentOrder.removeAt(fromIndex)
        currentOrder.add(toIndex, moved)
        _uiState.update { state ->
            state.copy(
                playlistOrderedSongIds = state.playlistOrderedSongIds + (playlistId to currentOrder)
            )
        }
        viewModelScope.launch {
            musicDao.replacePlaylistSongOrder(playlistId, currentOrder)
        }
    }

    fun playlistIdsForSong(songId: Long): Set<Long> {
        return _uiState.value.playlistSongMap
            .filterValues { it.contains(songId) }
            .keys
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFilter(filter: MusicFilter) {
        _uiState.update {
            it.copy(
                selectedFilter = filter,
                selectedAlbum = null,
                selectedFolder = null,
                selectedPlaylistId = null,
                selectedSmartPlaylist = null
            )
        }
    }

    fun selectAlbum(albumName: String?) {
        _uiState.update { it.copy(selectedAlbum = albumName) }
    }

    fun selectFolder(folderPath: String?) {
        _uiState.update { it.copy(selectedFolder = folderPath) }
    }

    fun selectPlaylist(playlistId: Long?) {
        _uiState.update {
            it.copy(
                selectedPlaylistId = playlistId,
                selectedSmartPlaylist = null
            )
        }
    }

    fun selectSmartPlaylist(kind: SmartPlaylistKind?) {
        _uiState.update {
            it.copy(
                selectedSmartPlaylist = kind,
                selectedPlaylistId = null
            )
        }
    }

    fun clearGroupSelection(): Boolean {
        val state = _uiState.value
        return when {
            state.selectedAlbum != null -> {
                _uiState.update { it.copy(selectedAlbum = null) }
                true
            }
            state.selectedFolder != null -> {
                _uiState.update { it.copy(selectedFolder = null) }
                true
            }
            state.selectedPlaylistId != null -> {
                _uiState.update { it.copy(selectedPlaylistId = null) }
                true
            }
            state.selectedSmartPlaylist != null -> {
                _uiState.update { it.copy(selectedSmartPlaylist = null) }
                true
            }
            state.selectedFilter == MusicFilter.PLAYLISTS || state.selectedFilter == MusicFilter.RECENT -> {
                _uiState.update { it.copy(selectedFilter = MusicFilter.ALL) }
                true
            }
            else -> false
        }
    }

    fun toggleShuffle() {
        val newShuffle = !_uiState.value.isShuffleEnabled
        mediaController?.shuffleModeEnabled = newShuffle
        _uiState.update { it.copy(isShuffleEnabled = newShuffle) }
        viewModelScope.launch { preferences.setShuffleEnabled(newShuffle) }
    }

    fun toggleRepeat() {
        val currentMode = mediaController?.repeatMode ?: _uiState.value.repeatMode
        val newMode = when (currentMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        mediaController?.repeatMode = newMode
        _uiState.update {
            it.copy(
                repeatMode = newMode,
                isRepeatOne = newMode == Player.REPEAT_MODE_ONE
            )
        }
        viewModelScope.launch { preferences.setRepeatMode(newMode) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        PlaybackService.setSleepTimerFading(false)
        mediaController?.volume = 1f
        val totalSeconds = (minutes * 60).coerceAtLeast(0)
        _uiState.update {
            it.copy(
                sleepTimerMinutes = minutes,
                sleepTimerRemainingSec = totalSeconds
            )
        }
        if (totalSeconds > 0) {
            sleepTimerJob = viewModelScope.launch {
                val endTimeMs = System.currentTimeMillis() + totalSeconds * 1000L
                val fadeWindowMs = 15_000L
                while (isActive) {
                    val remainingMs = (endTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                    _uiState.update { it.copy(sleepTimerRemainingSec = remainingSec) }

                    if (remainingMs == 0L) break

                    if (_uiState.value.sleepTimerFadeEnabled && remainingMs <= fadeWindowMs) {
                        PlaybackService.setSleepTimerFading(true)
                        val fraction = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.03f, 1f)
                        mediaController?.volume = fraction
                        delay(200L)
                    } else {
                        PlaybackService.setSleepTimerFading(false)
                        delay(500L)
                    }
                }
                PlaybackService.setSleepTimerFading(false)
                mediaController?.pause()
                mediaController?.volume = 1f
                _uiState.update {
                    it.copy(
                        sleepTimerMinutes = 0,
                        sleepTimerRemainingSec = 0
                    )
                }
            }
        }
    }

    fun selectEqualizerPreset(preset: EqualizerPreset) {
        val isActive = preset != EqualizerPreset.NORMAL
        _uiState.update {
            it.copy(
                equalizerPreset = preset,
                equalizerBands = preset.bandsDb,
                bassBoostStrength = preset.bassBoost,
                isEqualizerActive = isActive
            )
        }
        PlaybackService.applyEqualizerSettings(preset.bandsDb, preset.bassBoost)
        viewModelScope.launch {
            preferences.setEqualizerState(preset.name, preset.bandsDb, preset.bassBoost)
        }
    }

    fun setEqualizerBand(index: Int, valueDb: Float) {
        val current = _uiState.value.equalizerBands.toMutableList()
        if (index !in current.indices) return
        current[index] = valueDb
        val bass = _uiState.value.bassBoostStrength
        val matched = matchPreset(current, bass)
        val isActive = current.any { abs(it) > 0.05f } || bass > 1f
        _uiState.update {
            it.copy(
                equalizerBands = current,
                equalizerPreset = matched,
                isEqualizerActive = isActive
            )
        }
        PlaybackService.applyEqualizerSettings(current, bass)
        viewModelScope.launch {
            preferences.setEqualizerState(matched.name, current, bass)
        }
    }

    fun setBassBoost(strength: Float) {
        val bands = _uiState.value.equalizerBands
        val matched = matchPreset(bands, strength)
        val isActive = bands.any { abs(it) > 0.05f } || strength > 1f
        _uiState.update {
            it.copy(
                bassBoostStrength = strength,
                equalizerPreset = matched,
                isEqualizerActive = isActive
            )
        }
        PlaybackService.applyEqualizerSettings(bands, strength)
        viewModelScope.launch {
            preferences.setEqualizerState(matched.name, bands, strength)
        }
    }

    private fun matchPreset(bands: List<Float>, bass: Float): EqualizerPreset {
        return listOf(EqualizerPreset.NORMAL, EqualizerPreset.ROCK, EqualizerPreset.POP, EqualizerPreset.JAZZ)
            .firstOrNull { preset ->
                abs(preset.bassBoost - bass) < 1f &&
                    preset.bandsDb.zip(bands).all { (a, b) -> abs(a - b) < 0.05f }
            } ?: EqualizerPreset.CUSTOM
    }

    private fun loadLyricsFor(song: Song) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLyrics = true) }
            val lyrics = lyricsRepository.loadLyrics(song)
            _uiState.update { it.copy(currentLyrics = lyrics, isLoadingLyrics = false) }
        }
    }

    fun saveCustomLyrics(rawText: String) {
        val song = _uiState.value.currentSong ?: return
        viewModelScope.launch {
            val saved = lyricsRepository.saveCustomLyrics(song.id, rawText)
            val resolved = saved ?: lyricsRepository.loadLyrics(song)
            _uiState.update { it.copy(currentLyrics = resolved) }
        }
    }

    private fun sortSongs(list: List<Song>, state: MusicUiState): List<Song> {
        val comparator: Comparator<Song> = when (state.sortOrder) {
            TrackSortOrder.TITLE -> compareBy<Song> { it.title.lowercase() }
                .thenBy { it.artist.lowercase() }
            TrackSortOrder.ARTIST -> compareBy<Song> { it.artist.lowercase() }
                .thenBy { it.title.lowercase() }
            TrackSortOrder.ALBUM -> compareBy<Song> { it.album.lowercase() }
                .thenBy { it.title.lowercase() }
            TrackSortOrder.DURATION -> compareBy<Song> { it.duration }
                .thenBy { it.title.lowercase() }
        }
        return if (state.sortAscending) {
            list.sortedWith(comparator)
        } else {
            list.sortedWith(comparator.reversed())
        }
    }

    fun exportPlaylistsM3u(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(backupBusy = true, backupStatusMessage = null) }
            val state = _uiState.value
            val playlistsData = state.playlists.map { pl ->
                val ids = state.playlistOrderedSongIds[pl.playlistId]
                    ?: state.playlistSongMap[pl.playlistId].orEmpty().toList()
                pl.name to ids
            }
            val msg = runCatching {
                BackupManager.exportPlaylistsM3u(
                    context = getApplication(),
                    uri = uri,
                    playlists = playlistsData,
                    allSongs = allSongsRaw.ifEmpty { state.songs },
                    favoriteIds = state.favoriteSongIds
                )
            }.getOrElse { "Ошибка экспорта M3U: ${it.localizedMessage ?: "неизвестно"}" }
            _uiState.update { it.copy(backupBusy = false, backupStatusMessage = msg) }
        }
    }

    fun importPlaylistsM3u(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(backupBusy = true, backupStatusMessage = null) }
            val msg = runCatching {
                val catalog = allSongsRaw.ifEmpty { _uiState.value.songs }
                val imported = BackupManager.importPlaylistsM3u(getApplication(), uri, catalog)
                if (imported.isEmpty()) {
                    "В файле M3U не найдено записей"
                } else {
                    var matchedTotal = 0
                    var entriesTotal = 0
                    var createdCount = 0
                    val existingByName = _uiState.value.playlists.associateBy { it.name.lowercase() }
                    imported.forEach { section ->
                        entriesTotal += section.totalEntries
                        matchedTotal += section.songIds.size
                        val existing = existingByName[section.name.lowercase()]
                        val plId = existing?.playlistId
                            ?: musicDao.insertPlaylist(PlaylistEntity(name = section.name))
                                .also { createdCount++ }
                        var nextPos = musicDao.getNextPlaylistPosition(plId)
                        section.songIds.forEach { songId ->
                            musicDao.addSongToPlaylist(
                                PlaylistSongEntity(playlistId = plId, songId = songId, position = nextPos++)
                            )
                        }
                    }
                    "Импорт M3U: плейлистов ${imported.size} (новых: $createdCount), найдено треков $matchedTotal из $entriesTotal"
                }
            }.getOrElse { "Ошибка импорта M3U: ${it.localizedMessage ?: "неизвестно"}" }
            _uiState.update { it.copy(backupBusy = false, backupStatusMessage = msg) }
        }
    }

    fun exportFullBackupJson(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(backupBusy = true, backupStatusMessage = null) }
            val state = _uiState.value
            val msg = runCatching {
                val snapshot = preferences.exportSettingsSnapshot()
                val playlistsData = state.playlists.map { pl ->
                    val ids = state.playlistOrderedSongIds[pl.playlistId]
                        ?: state.playlistSongMap[pl.playlistId].orEmpty().toList()
                    pl.name to ids
                }
                BackupManager.exportFullBackupJson(
                    context = getApplication(),
                    uri = uri,
                    settings = snapshot,
                    excludedFolders = state.excludedFolders,
                    favoriteIds = state.favoriteSongIds,
                    playlists = playlistsData,
                    allSongs = allSongsRaw.ifEmpty { state.songs }
                )
            }.getOrElse { "Ошибка сохранения бэкапа: ${it.localizedMessage ?: "неизвестно"}" }
            _uiState.update { it.copy(backupBusy = false, backupStatusMessage = msg) }
        }
    }

    fun importFullBackupJson(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(backupBusy = true, backupStatusMessage = null) }
            val msg = runCatching {
                val catalog = allSongsRaw.ifEmpty { _uiState.value.songs }
                val data = BackupManager.importFullBackupJson(getApplication(), uri, catalog)
                preferences.importSettingsSnapshot(data.settings, data.excludedFolders)

                // Apply EQ & playback speed immediately to live player
                val preset = EqualizerPreset.entries.firstOrNull { it.name == data.settings.eqPresetName }
                    ?: matchPreset(data.settings.eqBands, data.settings.bassBoost)
                val eqActive = data.settings.eqBands.any { abs(it) > 0.05f } || data.settings.bassBoost > 1f
                _uiState.update {
                    it.copy(
                        isShuffleEnabled = data.settings.shuffleEnabled,
                        repeatMode = data.settings.repeatMode,
                        isRepeatOne = data.settings.repeatMode == Player.REPEAT_MODE_ONE,
                        playbackSpeed = data.settings.playbackSpeed,
                        equalizerPreset = preset,
                        equalizerBands = data.settings.eqBands,
                        bassBoostStrength = data.settings.bassBoost,
                        isEqualizerActive = eqActive
                    )
                }
                PlaybackService.applyEqualizerSettings(data.settings.eqBands, data.settings.bassBoost)
                PlaybackService.applyAudioComfortSettings(
                    skipSilence = data.settings.skipSilenceEnabled,
                    smoothFade = data.settings.smoothFadeEnabled,
                    crossfadeSec = data.settings.crossfadeSeconds,
                    balance = data.settings.audioBalance
                )
                applyControllerSettings()

                data.favoriteSongIds.forEach { songId ->
                    musicDao.addFavorite(FavoriteSongEntity(songId))
                }
                val existingByName = _uiState.value.playlists.associateBy { it.name.lowercase() }
                var restoredTracks = 0
                data.playlists.forEach { pl ->
                    val plId = existingByName[pl.name.lowercase()]?.playlistId
                        ?: musicDao.insertPlaylist(PlaylistEntity(name = pl.name))
                    var nextPos = musicDao.getNextPlaylistPosition(plId)
                    pl.songIds.forEach { songId ->
                        musicDao.addSongToPlaylist(
                            PlaylistSongEntity(playlistId = plId, songId = songId, position = nextPos++)
                        )
                        restoredTracks++
                    }
                }
                "Восстановлено: настройки, избранное (${data.favoriteSongIds.size}/${data.totalFavoriteEntries}), плейлисты (${data.playlists.size}, треков: $restoredTracks), скрытых папок (${data.excludedFolders.size})"
            }.getOrElse { "Ошибка восстановления JSON: ${it.localizedMessage ?: "неверный формат"}" }
            _uiState.update { it.copy(backupBusy = false, backupStatusMessage = msg) }
        }
    }

    fun clearBackupStatus() {
        _uiState.update { it.copy(backupStatusMessage = null) }
    }

    fun filteredSongs(): List<Song> {
        val state = _uiState.value
        val query = state.searchQuery.trim().lowercase()

        if (state.selectedFilter == MusicFilter.RECENT) {
            val byId = state.songs.associateBy { it.id }
            val ordered = when (state.historyMode) {
                HistoryMode.RECENT -> state.recentSongIds.mapNotNull { byId[it] }
                HistoryMode.MOST_PLAYED -> state.songs
                    .filter { (state.playCounts[it.id] ?: 0) > 0 }
                    .sortedWith(
                        compareByDescending<Song> { state.playCounts[it.id] ?: 0 }
                            .thenBy { it.title.lowercase() }
                    )
            }
            return if (query.isEmpty()) ordered else ordered.filter {
                it.title.lowercase().contains(query) ||
                    it.artist.lowercase().contains(query) ||
                    it.album.lowercase().contains(query) ||
                    it.folderName.lowercase().contains(query)
            }
        }

        val scoped = when (state.selectedFilter) {
            MusicFilter.ALL -> state.songs
            MusicFilter.FAVORITES -> state.songs.filter { state.favoriteSongIds.contains(it.id) }
            MusicFilter.ALBUMS -> {
                val album = state.selectedAlbum
                if (album != null) state.songs.filter { it.album == album } else state.songs
            }
            MusicFilter.FOLDERS -> {
                val folder = state.selectedFolder
                if (folder != null) state.songs.filter { it.folderPath == folder } else state.songs
            }
            MusicFilter.PLAYLISTS -> {
                val smartKind = state.selectedSmartPlaylist
                if (smartKind != null) {
                    val smartSongs = smartSongsFor(smartKind, state)
                    return if (query.isEmpty()) smartSongs else smartSongs.filter { matchesQuery(it, query) }
                }
                val playlistId = state.selectedPlaylistId
                if (playlistId != null) {
                    val orderedIds = state.playlistOrderedSongIds[playlistId].orEmpty()
                    val byId = state.songs.associateBy { it.id }
                    val orderedSongs = orderedIds.mapNotNull { byId[it] }
                    val arranged = if (state.useManualPlaylistOrder) {
                        orderedSongs
                    } else {
                        sortSongs(orderedSongs, state)
                    }
                    return if (query.isEmpty()) arranged else arranged.filter { matchesQuery(it, query) }
                } else emptyList()
            }
            MusicFilter.RECENT -> emptyList()
        }
        val sorted = sortSongs(scoped, state)
        return if (query.isEmpty()) {
            sorted
        } else {
            sorted.filter { matchesQuery(it, query) }
        }
    }

    private fun matchesQuery(song: Song, query: String): Boolean {
        return song.title.lowercase().contains(query) ||
            song.artist.lowercase().contains(query) ||
            song.album.lowercase().contains(query) ||
            song.folderName.lowercase().contains(query)
    }

    private fun smartSongsFor(kind: SmartPlaylistKind, state: MusicUiState): List<Song> {
        return when (kind) {
            SmartPlaylistKind.RECENTLY_ADDED -> {
                val withDates = state.songs.filter { it.dateAdded > 0L }
                if (withDates.isNotEmpty()) {
                    withDates.sortedByDescending { it.dateAdded }.take(40)
                } else {
                    state.songs.takeLast(20).reversed()
                }
            }
            SmartPlaylistKind.MOST_PLAYED -> {
                state.songs
                    .filter { (state.playCounts[it.id] ?: 0) > 0 }
                    .sortedWith(
                        compareByDescending<Song> { state.playCounts[it.id] ?: 0 }
                            .thenBy { it.title.lowercase() }
                    )
                    .take(40)
            }
            SmartPlaylistKind.FAVORITES -> {
                sortSongs(state.songs.filter { state.favoriteSongIds.contains(it.id) }, state)
            }
            SmartPlaylistKind.UNPLAYED -> {
                state.songs
                    .filter { (state.playCounts[it.id] ?: 0) == 0 }
                    .sortedBy { it.title.lowercase() }
                    .take(50)
            }
        }
    }

    fun smartPlaylistGroups(): List<SmartPlaylistGroup> {
        val state = _uiState.value
        val query = state.searchQuery.trim().lowercase()
        return SmartPlaylistKind.entries
            .map { kind -> SmartPlaylistGroup(kind = kind, songs = smartSongsFor(kind, state)) }
            .filter { group ->
                query.isEmpty() ||
                    group.kind.title.lowercase().contains(query) ||
                    group.kind.subtitle.lowercase().contains(query)
            }
    }

    fun albumGroups(): List<AlbumGroup> {
        val state = _uiState.value
        val query = state.searchQuery.trim().lowercase()
        val groups = state.songs
            .groupBy { it.album }
            .map { (albumName, albumSongs) ->
                val sortedSongs = sortSongs(albumSongs, state)
                val primaryArtist = albumSongs.firstOrNull()?.artist ?: "Разные исполнители"
                val distinctArtists = albumSongs.map { it.artist }.distinct()
                AlbumGroup(
                    name = albumName,
                    artist = if (distinctArtists.size > 1) "Разные исполнители" else primaryArtist,
                    albumArtUri = albumSongs.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                    songs = sortedSongs
                )
            }
            .filter { group ->
                query.isEmpty() ||
                    group.name.lowercase().contains(query) ||
                    group.artist.lowercase().contains(query)
            }
        return if (state.sortAscending) {
            groups.sortedBy { it.name.lowercase() }
        } else {
            groups.sortedByDescending { it.name.lowercase() }
        }
    }

    fun addRootFolderUri(uri: Uri) {
        val uriString = uri.toString()
        val relPath = repository.extractTreeRelativePath(uri)
        val state = _uiState.value
        val foldersToUnhide = computeExcludedFoldersToRemove(
            existingExcluded = state.excludedFolders,
            uriString = uriString,
            relPath = relPath,
            scannedRoot = null
        )
        val songIdsToUnhide = computeExcludedSongIdsToRemove(
            existingExcludedIds = state.excludedSongIds,
            relPath = relPath,
            scannedRoot = null
        )

        synchronized(pendingReaddedFolderUris) {
            pendingReaddedFolderUris.add(uriString)
        }

        if (foldersToUnhide.isNotEmpty() || songIdsToUnhide.isNotEmpty()) {
            _uiState.update { cur ->
                cur.copy(
                    excludedFolders = cur.excludedFolders - foldersToUnhide,
                    excludedSongIds = cur.excludedSongIds - songIdsToUnhide,
                    isScanningFolders = true
                )
            }
            applyFolderExclusions()
        } else {
            _uiState.update { it.copy(isScanningFolders = true) }
        }

        viewModelScope.launch {
            if (foldersToUnhide.isNotEmpty() || songIdsToUnhide.isNotEmpty()) {
                preferences.removeExclusions(foldersToUnhide, songIdsToUnhide)
            }
            if (state.addedFolderUris.contains(uriString)) {
                // Already in DataStore set — trigger immediate rescan cleanly
                refreshAddedFolderTrees(_uiState.value.addedFolderUris)
            } else {
                preferences.addFolderUri(uriString)
            }
        }
    }

    private fun computeExcludedFoldersToRemove(
        existingExcluded: Set<String>,
        uriString: String,
        relPath: String,
        scannedRoot: FolderNode?
    ): Set<String> {
        if (existingExcluded.isEmpty()) return emptySet()
        val relLower = relPath.trim('/').lowercase()
        val toRemove = LinkedHashSet<String>()

        if (existingExcluded.contains(uriString)) toRemove.add(uriString)
        if (existingExcluded.contains("saf_root:$uriString")) toRemove.add("saf_root:$uriString")
        if (existingExcluded.contains("saf:$uriString")) toRemove.add("saf:$uriString")

        if (relLower.isNotEmpty()) {
            for (entry in existingExcluded) {
                val lower = entry.lowercase()
                val strippedPrefix = when {
                    lower.startsWith("ms:") -> lower.removePrefix("ms:")
                    lower.startsWith("saf_root:") -> lower.removePrefix("saf_root:")
                    lower.startsWith("saf:") -> lower.removePrefix("saf:")
                    else -> lower
                }
                val normalized = repository.normalizeStorageRelativePath(strippedPrefix).lowercase()
                if (normalized == relLower || normalized.startsWith("$relLower/")) {
                    toRemove.add(entry)
                }
            }
        }

        if (scannedRoot != null) {
            val allNodes = listOf(scannedRoot) + flattenSubfolders(scannedRoot)
            allNodes.forEach { n ->
                if (existingExcluded.contains(n.id)) toRemove.add(n.id)
                if (n.path.isNotBlank() && existingExcluded.contains(n.path)) toRemove.add(n.path)
                n.directTracks.forEach { s ->
                    if (s.folderPath.isNotBlank() && existingExcluded.contains(s.folderPath)) {
                        toRemove.add(s.folderPath)
                    }
                }
            }
        }
        return toRemove
    }

    private fun computeExcludedSongIdsToRemove(
        existingExcludedIds: Set<Long>,
        relPath: String,
        scannedRoot: FolderNode?
    ): Set<Long> {
        if (existingExcludedIds.isEmpty()) return emptySet()
        val toRemove = LinkedHashSet<Long>()
        val relLower = relPath.trim('/').lowercase()

        if (relLower.isNotEmpty()) {
            allSongsRaw.forEach { song ->
                if (existingExcludedIds.contains(song.id)) {
                    val normDir = repository.normalizeStorageRelativePath(song.folderPath).lowercase()
                    if (normDir == relLower || normDir.startsWith("$relLower/")) {
                        toRemove.add(song.id)
                    }
                }
            }
        }
        scannedRoot?.collectAllTracks()?.forEach { song ->
            if (existingExcludedIds.contains(song.id)) {
                toRemove.add(song.id)
            }
        }
        return toRemove
    }

    fun removeRootFolderUri(uriString: String) {
        val remainingUris = _uiState.value.addedFolderUris - uriString
        if (!remainingUris.contains(uriString)) {
            runCatching {
                getApplication<Application>().contentResolver.releasePersistableUriPermission(
                    Uri.parse(uriString),
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val prefix = "saf_root:$uriString"
        _uiState.update { state ->
            val removedRootIds = state.userFolderTreeNodes
                .filter { it.uri == uriString || it.id == prefix }
                .flatMap { listOf(it.id) + flattenSubfolders(it).map { sub -> sub.id } }
                .toSet()
            val updatedNodes = state.userFolderTreeNodes.filterNot {
                it.uri == uriString || it.id == prefix
            }
            safFolderSongs = updatedNodes.flatMap { it.collectAllTracks() }.distinctBy { it.id }
            state.copy(
                addedFolderUris = remainingUris,
                userFolderTreeNodes = updatedNodes,
                expandedFolderIds = state.expandedFolderIds - (removedRootIds + prefix)
            )
        }
        viewModelScope.launch {
            preferences.removeFolderUri(uriString)
        }
    }

    fun toggleFolderExpanded(folderId: String) {
        _uiState.update { state ->
            val updated = state.expandedFolderIds.toMutableSet()
            if (!updated.add(folderId)) {
                updated.remove(folderId)
            }
            state.copy(expandedFolderIds = updated)
        }
    }

    fun toggleExpandCollapseAllFolders(allExpandableIds: Set<String>) {
        _uiState.update { state ->
            val allCurrentlyExpanded = allExpandableIds.isNotEmpty() &&
                state.expandedFolderIds.containsAll(allExpandableIds)
            state.copy(
                expandedFolderIds = if (allCurrentlyExpanded) emptySet() else allExpandableIds
            )
        }
    }

    private fun refreshAddedFolderTrees(uris: Set<String> = _uiState.value.addedFolderUris) {
        folderScanJob?.cancel()
        if (uris.isEmpty()) {
            safFolderSongs = emptyList()
            _uiState.update { it.copy(userFolderTreeNodes = emptyList(), isScanningFolders = false) }
            return
        }
        folderScanJob = viewModelScope.launch {
            _uiState.update { it.copy(isScanningFolders = true) }
            val scanned = repository.scanAddedFolderTrees(uris, allSongsRaw)
            safFolderSongs = scanned.flatMap { it.collectAllTracks() }.distinctBy { it.id }

            val readdedUris = synchronized(pendingReaddedFolderUris) {
                val matched = pendingReaddedFolderUris.intersect(uris)
                pendingReaddedFolderUris.removeAll(matched)
                matched
            }
            if (readdedUris.isNotEmpty()) {
                val curState = _uiState.value
                val extraFolders = LinkedHashSet<String>()
                val extraSongs = LinkedHashSet<Long>()
                for (uriStr in readdedUris) {
                    val rootNode = scanned.firstOrNull { it.uri == uriStr || it.id == "saf_root:$uriStr" }
                    val relPath = repository.extractTreeRelativePath(Uri.parse(uriStr))
                    extraFolders += computeExcludedFoldersToRemove(
                        existingExcluded = curState.excludedFolders,
                        uriString = uriStr,
                        relPath = relPath,
                        scannedRoot = rootNode
                    )
                    extraSongs += computeExcludedSongIdsToRemove(
                        existingExcludedIds = curState.excludedSongIds,
                        relPath = relPath,
                        scannedRoot = rootNode
                    )
                }
                if (extraFolders.isNotEmpty() || extraSongs.isNotEmpty()) {
                    _uiState.update { cur ->
                        cur.copy(
                            excludedFolders = cur.excludedFolders - extraFolders,
                            excludedSongIds = cur.excludedSongIds - extraSongs,
                            userFolderTreeNodes = scanned,
                            isScanningFolders = false
                        )
                    }
                    applyFolderExclusions()
                    preferences.removeExclusions(extraFolders, extraSongs)
                    return@launch
                }
            }

            _uiState.update {
                it.copy(
                    userFolderTreeNodes = scanned,
                    isScanningFolders = false
                )
            }
        }
    }

    fun folderTree(): List<FolderNode> {
        val state = _uiState.value
        val excludedSongIds = state.excludedSongIds
        val excludedFolders = state.excludedFolders
        val query = state.searchQuery.trim().lowercase()

        // 1. User-added root folders (apply exclusions & metadata overrides)
        val userNodes = state.userFolderTreeNodes.mapNotNull { root ->
            pruneAndOverrideFolderNode(
                node = root,
                excludedSongIds = excludedSongIds,
                excludedFolders = excludedFolders,
                keepEmptySelf = true
            )
        }
        val coveredSongIds = HashSet<Long>()
        userNodes.forEach { node ->
            node.collectAllTracks().forEach { coveredSongIds.add(it.id) }
        }

        // 2. Remaining MediaStore folders organized into a hierarchical tree
        val remainingSongs = state.songs.filterNot { coveredSongIds.contains(it.id) }
        val mediaStoreNodes = buildMediaStoreFolderTree(
            songs = remainingSongs,
            excludedFolders = excludedFolders
        )

        val combined = userNodes + mediaStoreNodes
        val filtered = if (query.isEmpty()) combined else filterFolderTree(combined, query)
        return sortFolderTree(filtered, state)
    }

    private fun pruneAndOverrideFolderNode(
        node: FolderNode,
        excludedSongIds: Set<Long>,
        excludedFolders: Set<String>,
        keepEmptySelf: Boolean
    ): FolderNode? {
        if (!keepEmptySelf && (excludedFolders.contains(node.id) ||
                (node.path.isNotBlank() && excludedFolders.contains(node.path)))
        ) {
            return null
        }
        val validTracks = node.directTracks
            .filterNot { song ->
                excludedSongIds.contains(song.id) ||
                    (song.folderPath.isNotBlank() && excludedFolders.contains(song.folderPath))
            }
            .map { CoverArtStorage.applyOverride(it, metadataOverridesMap[it.id]) }
        val validSubs = node.subfolders
            .mapNotNull {
                pruneAndOverrideFolderNode(
                    node = it,
                    excludedSongIds = excludedSongIds,
                    excludedFolders = excludedFolders,
                    keepEmptySelf = false
                )
            }
            .filter { it.trackCount > 0 }
        val total = validTracks.size + validSubs.sumOf { it.trackCount }
        return node.copy(
            subfolders = validSubs,
            directTracks = validTracks,
            trackCount = total
        )
    }

    private class MutableFolderBucket(
        val id: String,
        val name: String,
        val path: String
    ) {
        val children = LinkedHashMap<String, MutableFolderBucket>()
        val directTracks = mutableListOf<Song>()
    }

    private fun buildMediaStoreFolderTree(
        songs: List<Song>,
        excludedFolders: Set<String>
    ): List<FolderNode> {
        val rootBucket = MutableFolderBucket(id = "root", name = "Root", path = "")
        for (song in songs) {
            if (song.folderPath.isNotEmpty() && excludedFolders.contains(song.folderPath)) continue
            val segments = resolveFolderSegments(song)
            var cursor = rootBucket
            var accPath = ""
            for (segment in segments) {
                accPath = if (accPath.isEmpty()) segment else "$accPath/$segment"
                val key = segment.lowercase()
                cursor = cursor.children.getOrPut(key) {
                    MutableFolderBucket(
                        id = "ms:$accPath",
                        name = segment,
                        path = accPath
                    )
                }
            }
            cursor.directTracks.add(song)
        }

        fun toImmutable(bucket: MutableFolderBucket): FolderNode {
            val subNodes = bucket.children.values
                .map { toImmutable(it) }
                .filter { it.trackCount > 0 }
            val count = bucket.directTracks.size + subNodes.sumOf { it.trackCount }
            return FolderNode(
                id = bucket.id,
                name = bucket.name,
                uri = null,
                isUserRoot = false,
                path = bucket.path,
                subfolders = subNodes,
                directTracks = bucket.directTracks,
                trackCount = count
            )
        }

        return rootBucket.children.values
            .map { toImmutable(it) }
            .filter { it.trackCount > 0 }
    }

    private fun resolveFolderSegments(song: Song): List<String> {
        val path = song.folderPath.replace('\\', '/').trim()
        if (path.isEmpty()) {
            return listOf(song.folderName.ifBlank { "Музыка" })
        }
        if (song.id in setOf(9991L, 9992L, 9993L) || path.contains("/data/")) {
            return listOf(song.folderName.ifBlank { "Демо-треки" })
        }
        val stripped = when {
            path.startsWith("/storage/emulated/0/", ignoreCase = true) ->
                path.substring("/storage/emulated/0/".length)
            path.startsWith("/sdcard/", ignoreCase = true) ->
                path.substring("/sdcard/".length)
            else -> path.replace(Regex("^/storage/[^/]+/"), "")
        }.trim('/')
        val parts = stripped.split('/').filter { it.isNotBlank() }
        return if (parts.isNotEmpty()) parts else listOf(song.folderName.ifBlank { "Музыка" })
    }

    private fun filterFolderTree(nodes: List<FolderNode>, query: String): List<FolderNode> {
        return nodes.mapNotNull { node ->
            val selfMatches = node.name.lowercase().contains(query) || node.path.lowercase().contains(query)
            if (selfMatches) {
                node
            } else {
                val matchedSubs = filterFolderTree(node.subfolders, query)
                val matchedTracks = node.directTracks.filter { matchesQuery(it, query) }
                if (matchedSubs.isEmpty() && matchedTracks.isEmpty()) {
                    null
                } else {
                    val count = matchedTracks.size + matchedSubs.sumOf { it.trackCount }
                    node.copy(
                        subfolders = matchedSubs,
                        directTracks = matchedTracks,
                        trackCount = count
                    )
                }
            }
        }
    }

    private fun sortFolderTree(nodes: List<FolderNode>, state: MusicUiState): List<FolderNode> {
        val sortedNodes = if (state.sortAscending) {
            nodes.sortedBy { it.name.lowercase() }
        } else {
            nodes.sortedByDescending { it.name.lowercase() }
        }
        return sortedNodes.map { node ->
            node.copy(
                subfolders = sortFolderTree(node.subfolders, state),
                directTracks = sortSongs(node.directTracks, state)
            )
        }
    }

    fun folderGroups(): List<FolderGroup> {
        val state = _uiState.value
        val query = state.searchQuery.trim().lowercase()
        val groups = state.songs
            .groupBy { it.folderPath }
            .map { (path, folderSongs) ->
                val sortedSongs = sortSongs(folderSongs, state)
                FolderGroup(
                    name = folderSongs.firstOrNull()?.folderName ?: "Музыка",
                    path = path,
                    songs = sortedSongs
                )
            }
            .filter { group ->
                query.isEmpty() ||
                    group.name.lowercase().contains(query) ||
                    group.path.lowercase().contains(query)
            }
        return if (state.sortAscending) {
            groups.sortedBy { it.name.lowercase() }
        } else {
            groups.sortedByDescending { it.name.lowercase() }
        }
    }

    fun playlistGroups(): List<PlaylistGroup> {
        val state = _uiState.value
        val query = state.searchQuery.trim().lowercase()
        val byId = state.songs.associateBy { it.id }
        val filtered = state.playlists
            .map { playlist ->
                val orderedIds = state.playlistOrderedSongIds[playlist.playlistId].orEmpty()
                val rawSongs = orderedIds.mapNotNull { byId[it] }
                val songs = if (state.useManualPlaylistOrder) rawSongs else sortSongs(rawSongs, state)
                PlaylistGroup(playlist = playlist, songs = songs)
            }
            .filter { group ->
                query.isEmpty() || group.playlist.name.lowercase().contains(query)
            }

        val comparator: Comparator<PlaylistGroup> = when (state.playlistSortOrder) {
            PlaylistSortOrder.RECENT -> compareBy { it.playlist.playlistId }
            PlaylistSortOrder.NAME -> compareBy<PlaylistGroup> { it.playlist.name.lowercase() }
                .thenBy { it.playlist.playlistId }
            PlaylistSortOrder.TRACK_COUNT -> compareBy<PlaylistGroup> { it.songs.size }
                .thenBy { it.playlist.name.lowercase() }
        }
        return if (state.playlistSortAscending) {
            filtered.sortedWith(comparator)
        } else {
            filtered.sortedWith(comparator.reversed())
        }
    }

    override fun onCleared() {
        persistCurrentPositionNow()
        mediaController?.volume = 1f
        mediaController?.release()
        super.onCleared()
    }
}
