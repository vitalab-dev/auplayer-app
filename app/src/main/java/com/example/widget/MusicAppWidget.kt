package com.example.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.layout.wrapContentWidth
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.data.audio.HeadsetBatteryMonitor
import com.example.data.playback.PlaybackService
import com.example.ui.theme.AppAccentColor
import java.util.concurrent.TimeUnit

private val ActionTypeKey = ActionParameters.Key<String>("widget_action_type")

class MusicAppWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        HeadsetBatteryMonitor.ensureStarted(appContext)
        HeadsetBatteryMonitor.refreshNow(appContext)
        val initial = MusicWidgetStateStore.ensureInitialized(appContext)
        MusicWidgetStateStore.preloadArt(appContext, initial.albumArtUri)

        provideContent {
            // Read both Glance DataStore state (works across process restarts) AND live in-process StateFlow
            // (re-composes immediately while the Glance session remains open during playback).
            val glancePrefs = currentState<Preferences>()
            val liveSnapshot by MusicWidgetStateStore.observe(appContext).collectAsState()
            val snapshot = resolveLatestSnapshot(liveSnapshot, glancePrefs)
            val artBitmap = MusicWidgetStateStore.getCachedArt(snapshot.albumArtUri)
                ?: MusicWidgetStateStore.getFallbackArt(appContext)

            val size = LocalSize.current
            val openPlayerIntent = Intent(appContext, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, snapshot.songId != -1L)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAction = actionStartActivity(openPlayerIntent)

            when {
                size.height >= 190.dp -> LargeMusicWidget(
                    state = snapshot,
                    artBitmap = artBitmap,
                    openAction = openAction
                )
                size.height >= 110.dp -> MediumMusicWidget(
                    state = snapshot,
                    artBitmap = artBitmap,
                    openAction = openAction,
                    widgetHeight = size.height
                )
                else -> CompactMusicWidget(
                    state = snapshot,
                    artBitmap = artBitmap,
                    showFavorite = size.width >= 275.dp,
                    openAction = openAction
                )
            }
        }
    }
}

private fun resolveLatestSnapshot(
    live: MusicWidgetSnapshot,
    prefs: Preferences
): MusicWidgetSnapshot {
    val prefsVersion = prefs[MusicWidgetStateKeys.VERSION] ?: 0L
    if (live.version >= prefsVersion) return live
    val accentRaw = prefs[MusicWidgetStateKeys.ACCENT_COLOR] ?: live.accentColor.name
    val accent = AppAccentColor.entries.firstOrNull { it.name == accentRaw } ?: AppAccentColor.CORAL
    return MusicWidgetSnapshot(
        songId = prefs[MusicWidgetStateKeys.SONG_ID] ?: live.songId,
        title = prefs[MusicWidgetStateKeys.TITLE]?.takeIf { it.isNotBlank() } ?: live.title,
        artist = prefs[MusicWidgetStateKeys.ARTIST]?.takeIf { it.isNotBlank() } ?: live.artist,
        album = prefs[MusicWidgetStateKeys.ALBUM] ?: live.album,
        albumArtUri = prefs[MusicWidgetStateKeys.ART_URI]?.takeIf { it.isNotBlank() },
        isPlaying = prefs[MusicWidgetStateKeys.IS_PLAYING] ?: live.isPlaying,
        isFavorite = prefs[MusicWidgetStateKeys.IS_FAVORITE] ?: live.isFavorite,
        positionMs = (prefs[MusicWidgetStateKeys.POSITION_MS] ?: live.positionMs).coerceAtLeast(0L),
        durationMs = (prefs[MusicWidgetStateKeys.DURATION_MS] ?: live.durationMs).coerceAtLeast(0L),
        isDark = prefs[MusicWidgetStateKeys.IS_DARK] ?: live.isDark,
        accentColor = accent,
        headsetConnected = prefs[MusicWidgetStateKeys.HEADSET_CONNECTED] ?: live.headsetConnected,
        headsetIsBluetooth = prefs[MusicWidgetStateKeys.HEADSET_IS_BLUETOOTH] ?: live.headsetIsBluetooth,
        headsetBattery = prefs[MusicWidgetStateKeys.HEADSET_BATTERY] ?: live.headsetBattery,
        headsetLeftBattery = prefs[MusicWidgetStateKeys.HEADSET_LEFT_BATTERY] ?: live.headsetLeftBattery,
        headsetRightBattery = prefs[MusicWidgetStateKeys.HEADSET_RIGHT_BATTERY] ?: live.headsetRightBattery,
        headsetCaseBattery = prefs[MusicWidgetStateKeys.HEADSET_CASE_BATTERY] ?: live.headsetCaseBattery,
        version = prefsVersion
    )
}

@Composable
private fun CompactMusicWidget(
    state: MusicWidgetSnapshot,
    artBitmap: Bitmap?,
    showFavorite: Boolean,
    openAction: Action
) {
    val palette = widgetPalette(state)
    val progress = computeProgress(state)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(palette.cardBgRes))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .clickable(
                            onClick = openAction,
                            rippleOverride = R.drawable.bg_widget_no_ripple
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetAlbumArt(
                        artBitmap = artBitmap,
                        palette = palette,
                        isPlaying = state.isPlaying,
                        size = 38.dp,
                        iconSize = 19.dp,
                        corner = 10.dp
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.title,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(if (state.isPlaying) palette.accent else palette.textPrimary),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.artist,
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(
                                    color = ColorProvider(palette.textMuted),
                                    fontSize = 11.sp
                                )
                            )
                            if (state.headsetConnected) {
                                Spacer(modifier = GlanceModifier.width(4.dp))
                                CompactHeadsetBatteryBadge(state = state, palette = palette)
                            }
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.width(4.dp))

                if (showFavorite && state.songId != -1L) {
                    WidgetCircleButton(
                        iconRes = if (state.isFavorite) R.drawable.ic_widget_fav_filled else R.drawable.ic_widget_fav_outline,
                        contentDescription = "Избранное",
                        isActive = state.isFavorite,
                        palette = palette,
                        size = 30.dp,
                        iconSize = 14.dp,
                        onClick = playbackCallback(PlaybackService.ACTION_TOGGLE_FAVORITE)
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                }

                WidgetCircleButton(
                    iconRes = R.drawable.ic_widget_prev,
                    contentDescription = "Предыдущий",
                    isActive = false,
                    palette = palette,
                    size = 32.dp,
                    iconSize = 16.dp,
                    onClick = playbackCallback(PlaybackService.ACTION_PREVIOUS)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                WidgetCircleButton(
                    iconRes = if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                    contentDescription = if (state.isPlaying) "Пауза" else "Воспроизвести",
                    isActive = state.isPlaying,
                    emphasizeAccent = true,
                    palette = palette,
                    size = 36.dp,
                    iconSize = 18.dp,
                    onClick = playbackCallback(PlaybackService.ACTION_PLAY_PAUSE)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                WidgetCircleButton(
                    iconRes = R.drawable.ic_widget_next,
                    contentDescription = "Следующий",
                    isActive = false,
                    palette = palette,
                    size = 32.dp,
                    iconSize = 16.dp,
                    onClick = playbackCallback(PlaybackService.ACTION_NEXT)
                )
            }

            Spacer(modifier = GlanceModifier.height(3.dp))
            WidgetProgressBar(progress = progress, palette = palette, height = 3.dp)
        }
    }
}

@Composable
private fun MediumMusicWidget(
    state: MusicWidgetSnapshot,
    artBitmap: Bitmap?,
    openAction: Action,
    widgetHeight: Dp = 130.dp
) {
    val palette = widgetPalette(state)
    val progress = computeProgress(state)
    val subtitle = if (state.album.isNotBlank()) "${state.artist} • ${state.album}" else state.artist
    val isCompactHeight = widgetHeight < 136.dp
    val artSize = (widgetHeight - if (isCompactHeight) 20.dp else 24.dp).coerceIn(82.dp, 112.dp)
    val artCorner = if (artSize >= 100.dp) 18.dp else 14.dp
    val iconSize = if (artSize >= 100.dp) 40.dp else 32.dp
    val verticalGap = if (isCompactHeight) 3.dp else 5.dp

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(palette.cardBgRes))
            .padding(horizontal = 14.dp, vertical = if (isCompactHeight) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left side: Square album art thumbnail sized to fit padded height with rounded corners
        Box(
            modifier = GlanceModifier.clickable(
                onClick = openAction,
                rippleOverride = R.drawable.bg_widget_no_ripple
            ),
            contentAlignment = Alignment.Center
        ) {
            WidgetAlbumArt(
                artBitmap = artBitmap,
                palette = palette,
                isPlaying = state.isPlaying,
                size = artSize,
                iconSize = iconSize,
                corner = artCorner
            )
        }

        Spacer(modifier = GlanceModifier.width(12.dp))

        // Right side: Column containing title, artist, headset battery, progress info, and playback controls
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Track title & artist row (+ favorite toggle)
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(
                            onClick = openAction,
                            rippleOverride = R.drawable.bg_widget_no_ripple
                        )
                ) {
                    Text(
                        text = state.title,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(if (state.isPlaying) palette.accent else palette.textPrimary),
                            fontSize = if (artSize >= 100.dp) 15.sp else 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(1.dp))
                    Text(
                        text = subtitle,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(palette.textMuted),
                            fontSize = if (artSize >= 100.dp) 12.sp else 11.sp
                        )
                    )
                }

                if (state.songId != -1L) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    WidgetCircleButton(
                        iconRes = if (state.isFavorite) R.drawable.ic_widget_fav_filled else R.drawable.ic_widget_fav_outline,
                        contentDescription = "Избранное",
                        isActive = state.isFavorite,
                        palette = palette,
                        size = 32.dp,
                        iconSize = 15.dp,
                        onClick = playbackCallback(PlaybackService.ACTION_TOGGLE_FAVORITE)
                    )
                }
            }

            if (state.headsetConnected) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                DetailedHeadsetBatteryBadge(state = state, palette = palette)
            }

            Spacer(modifier = GlanceModifier.height(verticalGap))

            // Progress / status info
            WidgetProgressBar(progress = progress, palette = palette, height = 3.5.dp)

            if (state.durationMs > 0L) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        text = formatTime(state.positionMs),
                        style = TextStyle(color = ColorProvider(palette.textMuted), fontSize = 10.sp)
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = formatTime(state.durationMs),
                        style = TextStyle(color = ColorProvider(palette.textMuted), fontSize = 10.sp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(verticalGap))

            // Playback controls row (Previous, Play/Pause, Next)
            val smallBtn = if (isCompactHeight) 30.dp else if (artSize >= 100.dp) 36.dp else 32.dp
            val smallIcon = if (isCompactHeight) 15.dp else if (artSize >= 100.dp) 18.dp else 16.dp
            val playBtn = if (isCompactHeight) 35.dp else if (artSize >= 100.dp) 42.dp else 36.dp
            val playIcon = if (isCompactHeight) 18.dp else if (artSize >= 100.dp) 21.dp else 18.dp
            val btnGap = if (artSize >= 100.dp) 14.dp else 10.dp

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetCircleButton(
                    iconRes = R.drawable.ic_widget_prev,
                    contentDescription = "Предыдущий",
                    isActive = false,
                    palette = palette,
                    size = smallBtn,
                    iconSize = smallIcon,
                    onClick = playbackCallback(PlaybackService.ACTION_PREVIOUS)
                )
                Spacer(modifier = GlanceModifier.width(btnGap))
                WidgetCircleButton(
                    iconRes = if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                    contentDescription = if (state.isPlaying) "Пауза" else "Воспроизвести",
                    isActive = state.isPlaying,
                    emphasizeAccent = true,
                    palette = palette,
                    size = playBtn,
                    iconSize = playIcon,
                    onClick = playbackCallback(PlaybackService.ACTION_PLAY_PAUSE)
                )
                Spacer(modifier = GlanceModifier.width(btnGap))
                WidgetCircleButton(
                    iconRes = R.drawable.ic_widget_next,
                    contentDescription = "Следующий",
                    isActive = false,
                    palette = palette,
                    size = smallBtn,
                    iconSize = smallIcon,
                    onClick = playbackCallback(PlaybackService.ACTION_NEXT)
                )
            }
        }
    }
}

@Composable
private fun LargeMusicWidget(
    state: MusicWidgetSnapshot,
    artBitmap: Bitmap?,
    openAction: Action
) {
    val palette = widgetPalette(state)
    val progress = computeProgress(state)
    val subtitle = if (state.album.isNotBlank()) "${state.artist} • ${state.album}" else state.artist

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(palette.cardBgRes))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Top: Album art thumbnail (centered)
        Box(
            modifier = GlanceModifier
                .size(92.dp)
                .clickable(
                    onClick = openAction,
                    rippleOverride = R.drawable.bg_widget_no_ripple
                ),
            contentAlignment = Alignment.Center
        ) {
            WidgetAlbumArt(
                artBitmap = artBitmap,
                palette = palette,
                isPlaying = state.isPlaying,
                size = 92.dp,
                iconSize = 38.dp,
                corner = 18.dp
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Title and Artist (+ favorite button)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(
                        onClick = openAction,
                        rippleOverride = R.drawable.bg_widget_no_ripple
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(if (state.isPlaying) palette.accent else palette.textPrimary),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = subtitle,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(palette.textMuted),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                )
            }

            if (state.songId != -1L) {
                Spacer(modifier = GlanceModifier.width(8.dp))
                WidgetCircleButton(
                    iconRes = if (state.isFavorite) R.drawable.ic_widget_fav_filled else R.drawable.ic_widget_fav_outline,
                    contentDescription = "Избранное",
                    isActive = state.isFavorite,
                    palette = palette,
                    size = 36.dp,
                    iconSize = 16.dp,
                    onClick = playbackCallback(PlaybackService.ACTION_TOGGLE_FAVORITE)
                )
            }
        }

        if (state.headsetConnected) {
            Spacer(modifier = GlanceModifier.height(5.dp))
            DetailedHeadsetBatteryBadge(state = state, palette = palette)
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Progress bar and times
        WidgetProgressBar(progress = progress, palette = palette, height = 4.dp)

        if (state.durationMs > 0L) {
            Spacer(modifier = GlanceModifier.height(3.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Text(
                    text = formatTime(state.positionMs),
                    style = TextStyle(color = ColorProvider(palette.textMuted), fontSize = 10.sp)
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = formatTime(state.durationMs),
                    style = TextStyle(color = ColorProvider(palette.textMuted), fontSize = 10.sp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Bottom playback controls row (Previous, Play/Pause, Next)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetCircleButton(
                iconRes = R.drawable.ic_widget_prev,
                contentDescription = "Предыдущий",
                isActive = false,
                palette = palette,
                size = 44.dp,
                iconSize = 22.dp,
                onClick = playbackCallback(PlaybackService.ACTION_PREVIOUS)
            )
            Spacer(modifier = GlanceModifier.width(20.dp))
            WidgetCircleButton(
                iconRes = if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                contentDescription = if (state.isPlaying) "Пауза" else "Воспроизвести",
                isActive = state.isPlaying,
                emphasizeAccent = true,
                palette = palette,
                size = 52.dp,
                iconSize = 26.dp,
                onClick = playbackCallback(PlaybackService.ACTION_PLAY_PAUSE)
            )
            Spacer(modifier = GlanceModifier.width(20.dp))
            WidgetCircleButton(
                iconRes = R.drawable.ic_widget_next,
                contentDescription = "Следующий",
                isActive = false,
                palette = palette,
                size = 44.dp,
                iconSize = 22.dp,
                onClick = playbackCallback(PlaybackService.ACTION_NEXT)
            )
        }
    }
}

@Composable
private fun WidgetAlbumArt(
    artBitmap: Bitmap?,
    palette: WidgetPalette,
    isPlaying: Boolean,
    size: Dp,
    iconSize: Dp,
    corner: Dp
) {
    Box(
        modifier = GlanceModifier
            .size(size)
            .background(ImageProvider(palette.artBgRes))
            .cornerRadius(corner),
        contentAlignment = Alignment.Center
    ) {
        if (artBitmap != null && !artBitmap.isRecycled) {
            Image(
                provider = ImageProvider(artBitmap),
                contentDescription = "Обложка",
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(corner)
            )
        } else {
            Image(
                provider = ImageProvider(R.drawable.auplayer_app_icon_1796760876557),
                contentDescription = "AuPlayer",
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(corner)
            )
        }
    }
}

@Composable
private fun WidgetCircleButton(
    iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    palette: WidgetPalette,
    size: Dp,
    iconSize: Dp,
    onClick: Action,
    emphasizeAccent: Boolean = false
) {
    val bgRes = if (isActive) palette.btnInsetBgRes else palette.btnRaisedBgRes
    val iconColor = when {
        isActive || emphasizeAccent -> palette.accent
        else -> palette.textPrimary
    }

    Box(
        modifier = GlanceModifier
            .size(size)
            .background(ImageProvider(bgRes))
            .clickable(
                onClick = onClick,
                rippleOverride = R.drawable.bg_widget_no_ripple
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(ColorProvider(iconColor)),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

@Composable
private fun WidgetProgressBar(
    progress: Float,
    palette: WidgetPalette,
    height: Dp
) {
    // Native Android ProgressBar via Glance: single RemoteView (avoids Glance Row's 10-child cap)
    // and provides smooth continuous progress updates.
    LinearProgressIndicator(
        progress = progress.coerceIn(0f, 1f),
        color = ColorProvider(palette.accent),
        backgroundColor = ColorProvider(palette.trackBg),
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(height)
            .cornerRadius(height)
    )
}

private fun playbackCallback(action: String): Action {
    return actionRunCallback<WidgetPlaybackAction>(
        actionParametersOf(ActionTypeKey to action)
    )
}

private data class WidgetPalette(
    val cardBgRes: Int,
    val artBgRes: Int,
    val btnRaisedBgRes: Int,
    val btnInsetBgRes: Int,
    val textPrimary: Color,
    val textMuted: Color,
    val accent: Color,
    val trackBg: Color
)

private fun widgetPalette(state: MusicWidgetSnapshot): WidgetPalette {
    val accent = if (state.isDark) state.accentColor.darkAccent else state.accentColor.lightAccent
    return if (state.isDark) {
        WidgetPalette(
            cardBgRes = R.drawable.bg_widget_dark,
            artBgRes = R.drawable.bg_widget_art_dark,
            btnRaisedBgRes = R.drawable.bg_widget_btn_dark,
            btnInsetBgRes = R.drawable.bg_widget_btn_dark_inset,
            textPrimary = Color(0xFFF5F7FA),
            textMuted = Color(0xFF8A92A8),
            accent = accent,
            trackBg = Color(0xFF141821)
        )
    } else {
        WidgetPalette(
            cardBgRes = R.drawable.bg_widget_light,
            artBgRes = R.drawable.bg_widget_art_light,
            btnRaisedBgRes = R.drawable.bg_widget_btn_light,
            btnInsetBgRes = R.drawable.bg_widget_btn_light_inset,
            textPrimary = Color(0xFF1D2330),
            textMuted = Color(0xFF434D62),
            accent = accent,
            trackBg = Color(0xFFC3CCE0)
        )
    }
}

@Composable
private fun CompactHeadsetBatteryBadge(
    state: MusicWidgetSnapshot,
    palette: WidgetPalette
) {
    val badgeColor = headsetBadgeColor(state, palette)
    val hasL = state.headsetLeftBattery in 0..100
    val hasR = state.headsetRightBattery in 0..100
    val label = when {
        hasL && hasR -> "L${state.headsetLeftBattery} R${state.headsetRightBattery}"
        hasL -> "L${state.headsetLeftBattery}%"
        hasR -> "R${state.headsetRightBattery}%"
        state.headsetBattery in 0..100 -> "${state.headsetBattery}%"
        else -> ""
    }

    Row(
        modifier = GlanceModifier.wrapContentWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_headphones),
            contentDescription = "Наушники",
            colorFilter = ColorFilter.tint(ColorProvider(badgeColor)),
            modifier = GlanceModifier.size(12.dp)
        )
        if (label.isNotEmpty()) {
            Spacer(modifier = GlanceModifier.width(3.dp))
            Text(
                text = label,
                maxLines = 1,
                modifier = GlanceModifier.wrapContentWidth(),
                style = TextStyle(
                    color = ColorProvider(badgeColor),
                    fontSize = 11.sp
                )
            )
        }
    }
}

@Composable
private fun DetailedHeadsetBatteryBadge(
    state: MusicWidgetSnapshot,
    palette: WidgetPalette
) {
    val badgeColor = headsetBadgeColor(state, palette)
    val parts = buildList {
        if (state.headsetLeftBattery in 0..100) add("L ${state.headsetLeftBattery}%")
        if (state.headsetRightBattery in 0..100) add("R ${state.headsetRightBattery}%")
        if (state.headsetCaseBattery in 0..100) add("Кейс ${state.headsetCaseBattery}%")
    }
    val label = when {
        parts.isNotEmpty() -> parts.joinToString(" • ")
        state.headsetBattery in 0..100 -> "${state.headsetBattery}%"
        state.headsetIsBluetooth -> "Bluetooth"
        else -> "Проводные"
    }

    Row(
        modifier = GlanceModifier.wrapContentWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_headphones),
            contentDescription = "Наушники",
            colorFilter = ColorFilter.tint(ColorProvider(badgeColor)),
            modifier = GlanceModifier.size(13.dp)
        )
        Spacer(modifier = GlanceModifier.width(4.dp))
        Text(
            text = label,
            maxLines = 1,
            modifier = GlanceModifier.wrapContentWidth(),
            style = TextStyle(
                color = ColorProvider(badgeColor),
                fontSize = 11.sp
            )
        )
    }
}

private fun headsetBadgeColor(state: MusicWidgetSnapshot, palette: WidgetPalette): Color {
    val minBatt = listOf(
        state.headsetBattery,
        state.headsetLeftBattery,
        state.headsetRightBattery
    ).filter { it in 0..100 }.minOrNull()
    return if (minBatt != null && minBatt <= 20) {
        Color(0xFFFF4B2B)
    } else {
        palette.textMuted
    }
}

private fun computeProgress(state: MusicWidgetSnapshot): Float {
    if (state.durationMs <= 0L) return 0f
    return (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
}

private fun formatTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(safe)
    val secs = TimeUnit.MILLISECONDS.toSeconds(safe) - TimeUnit.MINUTES.toSeconds(mins)
    return String.format("%d:%02d", mins, secs)
}

class WidgetPlaybackAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val action = parameters[ActionTypeKey] ?: return
        PlaybackService.dispatchWidgetAction(context.applicationContext, action)
    }
}

class MusicAppWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusicAppWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        HeadsetBatteryMonitor.ensureStarted(context.applicationContext)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        HeadsetBatteryMonitor.ensureStarted(context.applicationContext)
    }
}
