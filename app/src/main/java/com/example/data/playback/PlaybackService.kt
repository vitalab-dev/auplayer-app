package com.example.data.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.example.MainActivity
import com.example.R
import com.example.data.audio.HeadsetBatteryMonitor
import com.example.data.local.MusicDatabase
import com.example.data.local.entity.FavoriteSongEntity
import com.example.data.preference.PlaybackPreferences
import com.example.data.repository.CoverArtStorage
import com.example.data.repository.LocalAudioRepository
import com.example.widget.MusicWidgetStateStore
import com.google.common.util.concurrent.AsyncFunction
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    lateinit var player: ExoPlayer
        private set
    private var equalizerManager: EqualizerManager? = null
    private val balanceProcessor = StereoBalanceAudioProcessor()
    private val spectrumProcessor = SpectrumAnalyzerProcessor()

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var widgetProgressJob: Job? = null
    private var volumeFadeJob: Job? = null
    private var crossfadeMonitorJob: Job? = null
    private var favoriteSongIds: Set<Long> = emptySet()

    private val musicDao by lazy { MusicDatabase.getDatabase(applicationContext).musicDao() }
    private val preferences by lazy { PlaybackPreferences(applicationContext) }
    private val audioRepository by lazy { LocalAudioRepository(applicationContext) }

    private val toggleFavoriteCommand = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
    private val widgetActionCommand = SessionCommand(CUSTOM_WIDGET_COMMAND, Bundle.EMPTY)

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        HeadsetBatteryMonitor.ensureStarted(applicationContext)

        ensureNotificationChannel()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.media_notification_channel_name)
            .setNotificationId(NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_music)
            }
        setMediaNotificationProvider(notificationProvider)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(balanceProcessor, spectrumProcessor))
                    .build()
            }
        }

        balanceProcessor.setBalance(pendingBalance)

        player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.skipSilenceEnabled = pendingSkipSilence

        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: AnalyticsListener.EventTime,
                audioSessionId: Int
            ) {
                equalizerManager?.release()
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    equalizerManager = EqualizerManager(audioSessionId).also { manager ->
                        manager.applyBandsDb(pendingBandsDb)
                        manager.setBassBoostStrength(pendingBassBoost.toInt().toShort())
                    }
                }
            }
        })

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    startWidgetProgressSync()
                    startCrossfadeMonitor()
                } else {
                    stopWidgetProgressSync()
                    stopCrossfadeMonitor()
                    VisualizerBus.clear()
                }
                updateNotificationFavoriteButton()
                pushWidgetUpdate()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (pendingCrossfadeSeconds > 0 && !sleepTimerFading && player.isPlaying) {
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
                    ) {
                        val fadeInMs = (pendingCrossfadeSeconds * 500L).coerceIn(450L, 2400L)
                        fadeVolume(from = 0.12f, to = 1f, durationMs = fadeInMs)
                    }
                } else if (!sleepTimerFading && volumeFadeJob?.isActive != true) {
                    player.volume = 1f
                }
                updateNotificationFavoriteButton()
                pushWidgetUpdate()
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                pushWidgetUpdate()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                pushWidgetUpdate()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT ||
                    reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                ) {
                    pushWidgetUpdate()
                }
            }
        })

        val openPlayerIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            1001,
            openPlayerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fallbackBitmapLoader = AppIconFallbackBitmapLoader(
            context = applicationContext,
            delegate = CacheBitmapLoader(DataSourceBitmapLoader(applicationContext))
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setBitmapLoader(fallbackBitmapLoader)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(toggleFavoriteCommand)
                        .add(widgetActionCommand)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        ACTION_TOGGLE_FAVORITE -> toggleCurrentSongFavorite()
                        CUSTOM_WIDGET_COMMAND -> {
                            val action = args.getString(EXTRA_WIDGET_ACTION)
                            if (!action.isNullOrBlank()) {
                                handleActionInternal(action)
                            }
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()

        loadInitialAudioSettings()
        observeFavorites()
        observeAppearance()
        updateNotificationFavoriteButton()
    }

    private fun loadInitialAudioSettings() {
        serviceScope.launch {
            val snap = preferences.loadPlaybackSnapshot()
            applyAudioComfortSettings(
                skipSilence = snap.skipSilenceEnabled,
                smoothFade = snap.smoothFadeEnabled,
                crossfadeSec = snap.crossfadeSeconds,
                balance = snap.audioBalance
            )
            applyEqualizerSettings(snap.eqBands, snap.bassBoost)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    getString(R.string.media_notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Управление воспроизведением треков"
                    setShowBadge(false)
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun observeFavorites() {
        serviceScope.launch {
            musicDao.getFavoriteSongIds().collect { ids ->
                favoriteSongIds = ids.toSet()
                updateNotificationFavoriteButton()
                pushWidgetUpdate()
            }
        }
    }

    private fun observeAppearance() {
        serviceScope.launch {
            val theme = preferences.themeMode.first()
            val accent = preferences.accentColor.first()
            MusicWidgetStateStore.saveAppearanceAndRefresh(applicationContext, theme, accent)
        }
    }

    @Suppress("DEPRECATION")
    private fun updateNotificationFavoriteButton() {
        val session = mediaSession ?: return
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val isFav = currentId != null && favoriteSongIds.contains(currentId)
        val favButton = CommandButton.Builder()
            .setDisplayName(if (isFav) "Убрать из избранного" else "В избранное")
            .setIconResId(
                if (isFav) R.drawable.ic_widget_fav_filled else R.drawable.ic_widget_fav_outline
            )
            .setSessionCommand(toggleFavoriteCommand)
            .build()
        session.setCustomLayout(listOf(favButton))
    }

    private fun toggleCurrentSongFavorite() {
        val songId = player.currentMediaItem?.mediaId?.toLongOrNull()
            ?: MusicWidgetStateStore.read(applicationContext).songId.takeIf { it != -1L }
            ?: return
        serviceScope.launch {
            val isNowFavorite = withContext(Dispatchers.IO) {
                val currentFavs = musicDao.getFavoriteSongIds().first().toSet()
                if (currentFavs.contains(songId)) {
                    musicDao.removeFavorite(songId)
                    false
                } else {
                    musicDao.addFavorite(FavoriteSongEntity(songId))
                    true
                }
            }
            favoriteSongIds = if (isNowFavorite) {
                favoriteSongIds + songId
            } else {
                favoriteSongIds - songId
            }
            updateNotificationFavoriteButton()
            if (player.currentMediaItem != null) {
                pushWidgetUpdate()
            } else {
                MusicWidgetStateStore.saveFavoriteOnlyAndRefresh(applicationContext, songId, isNowFavorite)
            }
        }
    }

    private fun fadeVolume(
        from: Float,
        to: Float,
        durationMs: Long,
        onComplete: (() -> Unit)? = null
    ) {
        volumeFadeJob?.cancel()
        if (durationMs <= 0L) {
            player.volume = to.coerceIn(0f, 1f)
            onComplete?.invoke()
            return
        }
        volumeFadeJob = serviceScope.launch {
            val steps = (durationMs / 20L).toInt().coerceIn(4, 120)
            val stepDelay = durationMs / steps
            for (step in 0..steps) {
                if (sleepTimerFading) return@launch
                val fraction = step.toFloat() / steps.toFloat()
                player.volume = (from + (to - from) * fraction).coerceIn(0f, 1f)
                if (step < steps) delay(stepDelay)
            }
            onComplete?.invoke()
        }
    }

    private fun togglePlayPauseSmoothInternal() {
        if (player.isPlaying) {
            if (pendingSmoothFade && !sleepTimerFading) {
                val startVol = player.volume.coerceIn(0.05f, 1f)
                pushWidgetUpdate(overrideIsPlaying = false)
                fadeVolume(from = startVol, to = 0f, durationMs = SMOOTH_FADE_MS) {
                    player.pause()
                    player.volume = 1f
                    pushWidgetUpdate(overrideIsPlaying = false)
                }
            } else {
                player.pause()
                pushWidgetUpdate(overrideIsPlaying = false)
            }
        } else {
            if (pendingSmoothFade && !sleepTimerFading) {
                player.volume = 0f
                player.play()
                pushWidgetUpdate(overrideIsPlaying = true)
                fadeVolume(from = 0f, to = 1f, durationMs = SMOOTH_FADE_MS)
            } else {
                player.volume = 1f
                player.play()
                pushWidgetUpdate(overrideIsPlaying = true)
            }
        }
    }

    private fun startCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
        if (pendingCrossfadeSeconds <= 0) return
        crossfadeMonitorJob = serviceScope.launch {
            while (isActive && player.isPlaying) {
                val cfSec = pendingCrossfadeSeconds
                if (cfSec <= 0) {
                    if (!sleepTimerFading && volumeFadeJob?.isActive != true) {
                        player.volume = 1f
                    }
                    break
                }
                if (!sleepTimerFading && volumeFadeJob?.isActive != true) {
                    val dur = player.duration
                    val pos = player.currentPosition
                    val fadeMs = cfSec * 1000L
                    val hasNext = player.hasNextMediaItem() || player.repeatMode != Player.REPEAT_MODE_OFF
                    if (dur > fadeMs * 2 && pos >= 0L && hasNext) {
                        val remaining = dur - pos
                        if (remaining in 1..fadeMs) {
                            val ratio = (remaining.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
                            player.volume = (0.12f + 0.88f * ratio).coerceIn(0.12f, 1f)
                        } else if (player.volume < 0.99f && pos > fadeMs) {
                            player.volume = 1f
                        }
                    }
                }
                delay(120L)
            }
        }
    }

    private fun stopCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
    }

    private fun handleActionInternal(action: String) {
        serviceScope.launch {
            if (action == ACTION_TOGGLE_FAVORITE) {
                toggleCurrentSongFavorite()
                return@launch
            }
            if (player.mediaItemCount == 0) {
                restoreQueueFromStorage()
            }
            if (player.mediaItemCount == 0) {
                pushWidgetUpdate()
                return@launch
            }
            when (action) {
                ACTION_PLAY_PAUSE -> togglePlayPauseSmoothInternal()
                ACTION_NEXT -> {
                    volumeFadeJob?.cancel()
                    if (!sleepTimerFading) player.volume = 1f
                    if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                    } else {
                        player.seekToDefaultPosition(0)
                    }
                    player.play()
                    pushWidgetUpdate(overrideIsPlaying = true)
                }
                ACTION_PREVIOUS -> {
                    volumeFadeJob?.cancel()
                    if (!sleepTimerFading) player.volume = 1f
                    if (player.currentPosition > 3000L) {
                        player.seekTo(0L)
                    } else if (player.hasPreviousMediaItem()) {
                        player.seekToPreviousMediaItem()
                    } else {
                        player.seekToDefaultPosition(player.mediaItemCount - 1)
                    }
                    player.play()
                    pushWidgetUpdate(overrideIsPlaying = true)
                }
            }
        }
    }

    private suspend fun restoreQueueFromStorage() {
        val minDur = preferences.minDurationSeconds.first()
        val excluded = preferences.excludedFolders.first()
        val snap = preferences.loadPlaybackSnapshot()
        val rawSongs = audioRepository.getLocalSongs(minDurationSeconds = minDur)
        val overrides = withContext(Dispatchers.IO) {
            musicDao.getAllMetadataOverridesOnce().associateBy { it.songId }
        }
        val songs = rawSongs
            .map { CoverArtStorage.applyOverride(it, overrides[it.id]) }
            .filterNot { it.folderPath.isNotEmpty() && excluded.contains(it.folderPath) }
        if (songs.isEmpty()) return

        val startIndex = songs.indexOfFirst { it.id == snap.lastSongId }.takeIf { it >= 0 } ?: 0
        val startSong = songs[startIndex]
        val startPos = if (startSong.id == snap.lastSongId && startSong.duration > 0L) {
            snap.lastPositionMs.coerceIn(0L, (startSong.duration - 1000L).coerceAtLeast(0L))
        } else 0L

        val mediaItems = songs.map { song ->
            MediaItem.Builder()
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
        player.shuffleModeEnabled = snap.shuffleEnabled
        player.repeatMode = snap.repeatMode
        player.setPlaybackSpeed(snap.playbackSpeed)
        applyAudioComfortSettings(
            skipSilence = snap.skipSilenceEnabled,
            smoothFade = snap.smoothFadeEnabled,
            crossfadeSec = snap.crossfadeSeconds,
            balance = snap.audioBalance
        )
        player.setMediaItems(mediaItems, startIndex, startPos)
        player.prepare()
        applyEqualizerSettings(snap.eqBands, snap.bassBoost)
    }

    private fun startWidgetProgressSync() {
        widgetProgressJob?.cancel()
        widgetProgressJob = serviceScope.launch {
            var tickCount = 0
            while (isActive) {
                delay(2000L)
                tickCount++
                if (tickCount % 5 == 0) {
                    HeadsetBatteryMonitor.refreshAsync(applicationContext)
                }
                if (player.isPlaying) {
                    pushWidgetUpdate()
                }
            }
        }
    }

    private fun stopWidgetProgressSync() {
        widgetProgressJob?.cancel()
    }

    private fun pushWidgetUpdate(overrideIsPlaying: Boolean? = null) {
        val item = player.currentMediaItem
        if (item == null) {
            val saved = MusicWidgetStateStore.read(applicationContext)
            if (saved.songId != -1L) {
                val isFav = favoriteSongIds.contains(saved.songId)
                if (isFav != saved.isFavorite) {
                    serviceScope.launch {
                        MusicWidgetStateStore.saveFavoriteOnlyAndRefresh(
                            applicationContext,
                            saved.songId,
                            isFav
                        )
                    }
                }
            }
            return
        }
        val songId = item.mediaId.toLongOrNull() ?: -1L
        val meta = item.mediaMetadata
        val title = meta.title?.toString()
        val artist = meta.artist?.toString()
        val album = meta.albumTitle?.toString()
        val artUri = meta.artworkUri?.toString()
        val isPlaying = overrideIsPlaying ?: player.isPlaying
        val isFav = songId != -1L && favoriteSongIds.contains(songId)
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it > 0L }
            ?: meta.durationMs?.takeIf { it > 0L }
            ?: 0L

        serviceScope.launch {
            MusicWidgetStateStore.savePlaybackAndRefresh(
                context = applicationContext,
                songId = songId,
                title = title,
                artist = artist,
                album = album,
                albumArtUri = artUri,
                isPlaying = isPlaying,
                isFavorite = isFav,
                positionMs = pos,
                durationMs = dur
            )
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        VisualizerBus.clear()
        volumeFadeJob?.cancel()
        stopCrossfadeMonitor()
        stopWidgetProgressSync()
        serviceScope.cancel()
        equalizerManager?.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "auplayer_music_playback"
        const val NOTIFICATION_ID = 101
        private const val SMOOTH_FADE_MS = 260L

        const val ACTION_PLAY_PAUSE = "com.example.action.WIDGET_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.action.WIDGET_NEXT"
        const val ACTION_PREVIOUS = "com.example.action.WIDGET_PREVIOUS"
        const val ACTION_TOGGLE_FAVORITE = "com.example.action.TOGGLE_FAVORITE"
        private const val CUSTOM_WIDGET_COMMAND = "com.example.action.WIDGET_COMMAND"
        private const val EXTRA_WIDGET_ACTION = "extra_widget_action"

        @Volatile
        private var activeInstance: PlaybackService? = null

        @Volatile
        private var pendingBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f)

        @Volatile
        private var pendingBassBoost: Float = 0f

        @Volatile
        private var pendingSkipSilence: Boolean = false

        @Volatile
        private var pendingSmoothFade: Boolean = true

        @Volatile
        private var pendingCrossfadeSeconds: Int = 0

        @Volatile
        private var pendingBalance: Float = 0f

        @Volatile
        private var sleepTimerFading: Boolean = false

        fun applyEqualizerSettings(bandsDb: List<Float>, bassBoost: Float) {
            pendingBandsDb = bandsDb
            pendingBassBoost = bassBoost
            activeInstance?.equalizerManager?.let { manager ->
                manager.applyBandsDb(bandsDb)
                manager.setBassBoostStrength(bassBoost.toInt().toShort())
            }
        }

        fun applyAudioComfortSettings(
            skipSilence: Boolean,
            smoothFade: Boolean,
            crossfadeSec: Int,
            balance: Float
        ) {
            pendingSkipSilence = skipSilence
            pendingSmoothFade = smoothFade
            pendingCrossfadeSeconds = crossfadeSec.coerceIn(0, 8)
            pendingBalance = balance.coerceIn(-1f, 1f)
            activeInstance?.let { service ->
                service.balanceProcessor.setBalance(pendingBalance)
                service.serviceScope.launch {
                    service.player.skipSilenceEnabled = pendingSkipSilence
                    if (pendingCrossfadeSeconds > 0 && service.player.isPlaying) {
                        service.startCrossfadeMonitor()
                    } else {
                        service.stopCrossfadeMonitor()
                        if (!sleepTimerFading && service.volumeFadeJob?.isActive != true) {
                            service.player.volume = 1f
                        }
                    }
                }
            }
        }

        fun setSleepTimerFading(isFading: Boolean) {
            sleepTimerFading = isFading
            if (isFading) {
                activeInstance?.volumeFadeJob?.cancel()
            }
        }

        /**
         * Triggers smooth play/pause fade directly on the live ExoPlayer when active.
         * Returns true if handled by the live service, false if caller should fall back to MediaController.
         */
        fun togglePlayPauseWithFade(): Boolean {
            val service = activeInstance ?: return false
            service.serviceScope.launch {
                service.togglePlayPauseSmoothInternal()
            }
            return true
        }

        suspend fun dispatchWidgetAction(context: Context, action: String) {
            val appContext = context.applicationContext
            val running = activeInstance
            if (running != null) {
                withContext(Dispatchers.Main.immediate) {
                    running.handleActionInternal(action)
                }
                return
            }

            // Cold-start favorite toggle works instantly directly against Room + widget store
            if (action == ACTION_TOGGLE_FAVORITE) {
                val saved = MusicWidgetStateStore.read(appContext)
                if (saved.songId != -1L) {
                    val isNowFavorite = withContext(Dispatchers.IO) {
                        val dao = MusicDatabase.getDatabase(appContext).musicDao()
                        val favs = dao.getFavoriteSongIds().first().toSet()
                        if (favs.contains(saved.songId)) {
                            dao.removeFavorite(saved.songId)
                            false
                        } else {
                            dao.addFavorite(FavoriteSongEntity(saved.songId))
                            true
                        }
                    }
                    MusicWidgetStateStore.saveFavoriteOnlyAndRefresh(appContext, saved.songId, isNowFavorite)
                    return
                }
            }

            runCatching {
                val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
                val future = MediaController.Builder(appContext, token).buildAsync()
                val controller = withContext(Dispatchers.IO) {
                    future.get(5, TimeUnit.SECONDS)
                }
                withContext(Dispatchers.Main.immediate) {
                    val args = Bundle().apply { putString(EXTRA_WIDGET_ACTION, action) }
                    controller.sendCustomCommand(
                        SessionCommand(CUSTOM_WIDGET_COMMAND, Bundle.EMPTY),
                        args
                    )
                }
                delay(650L)
                withContext(Dispatchers.Main.immediate) {
                    MediaController.releaseFuture(future)
                }
            }
        }
    }
}

@UnstableApi
private class AppIconFallbackBitmapLoader(
    private val context: Context,
    private val delegate: BitmapLoader
) : BitmapLoader {

    @Volatile
    private var cachedFallback: Bitmap? = null

    private fun getOrDecodeFallbackBitmap(): Bitmap? {
        val existing = cachedFallback
        if (existing != null && !existing.isRecycled) return existing
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 } // 256x256 from 1024x1024
            BitmapFactory.decodeResource(
                context.resources,
                R.drawable.auplayer_app_icon_1796760876557,
                opts
            )
        }.getOrNull()?.also { cachedFallback = it }
    }

    override fun supportsMimeType(mimeType: String): Boolean = delegate.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = delegate.decodeBitmap(data)
        return Futures.catchingAsync(
            future,
            Throwable::class.java,
            AsyncFunction {
                getOrDecodeFallbackBitmap()?.let { Futures.immediateFuture(it) } ?: future
            },
            MoreExecutors.directExecutor()
        )
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = delegate.loadBitmap(uri)
        return Futures.catchingAsync(
            future,
            Throwable::class.java,
            AsyncFunction {
                getOrDecodeFallbackBitmap()?.let { Futures.immediateFuture(it) } ?: future
            },
            MoreExecutors.directExecutor()
        )
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap>? {
        val baseFuture = super.loadBitmapFromMetadata(metadata)
        if (baseFuture != null) {
            return Futures.catchingAsync(
                baseFuture,
                Throwable::class.java,
                AsyncFunction {
                    getOrDecodeFallbackBitmap()?.let { Futures.immediateFuture(it) } ?: baseFuture
                },
                MoreExecutors.directExecutor()
            )
        }
        return getOrDecodeFallbackBitmap()?.let { Futures.immediateFuture(it) }
    }
}
