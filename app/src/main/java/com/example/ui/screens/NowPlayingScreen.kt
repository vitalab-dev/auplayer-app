package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.example.data.audio.AudioFormatReader
import com.example.data.audio.AudioQualityMetadata
import com.example.data.model.Song
import com.example.ui.AudioPlayerViewModel
import com.example.ui.VisualizerMode
import com.example.ui.components.*
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val VISUALIZER_RAY_COUNT = 108
private const val WAVE_CONTROL_POINTS = 60

@Composable
fun NowPlayingScreen(
    viewModel: AudioPlayerViewModel,
    onBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val visualizerBands by viewModel.visualizerBands.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val context = LocalContext.current
    val song = uiState.currentSong
    val isFavorite = song != null && uiState.favoriteSongIds.contains(song.id)

    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showPlaylists by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showTagEditor by remember { mutableStateOf(false) }

    var audioQuality by remember(song?.id, song?.uri) { mutableStateOf<AudioQualityMetadata?>(null) }
    LaunchedEffect(song?.id, song?.uri) {
        audioQuality = if (song != null) AudioFormatReader.read(context, song) else null
    }

    // Continuous vinyl disc rotation that preserves angle on pause
    val discRotation = remember { Animatable(0f) }
    LaunchedEffect(uiState.isPlaying) {
        if (uiState.isPlaying) {
            val start = discRotation.value % 360f
            discRotation.snapTo(start)
            discRotation.animateTo(
                targetValue = start + 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 22_000, easing = LinearEasing)
                )
            )
        } else {
            discRotation.stop()
        }
    }

    // Horizontal swipe-to-skip state on album cover
    var rawDragX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cover_swipe_offset"
    )

    val progress = if (uiState.totalDuration > 0) {
        uiState.currentPosition.toFloat() / uiState.totalDuration.toFloat()
    } else 0f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.backgroundTop, colors.backgroundBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val isWideLayout = availableWidth >= 600.dp || availableWidth > availableHeight
        val isCompactHeight = availableHeight < 460.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isWideLayout) 28.dp else 24.dp,
                    vertical = if (isCompactHeight) 10.dp else 18.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tactile3DCircleButton(
                    onClick = onBack,
                    size = 42.dp,
                    inactiveTint = colors.textPrimary,
                    modifier = Modifier.testTag("now_playing_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tactile3DCircleButton(
                        onClick = { showSleepTimer = true },
                        size = 40.dp,
                        isActive = uiState.sleepTimerRemainingSec > 0 || showSleepTimer,
                        inactiveTint = colors.textPrimary,
                        modifier = Modifier.testTag("now_playing_timer_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Timer,
                            contentDescription = "Таймер сна",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Tactile3DCircleButton(
                        onClick = { showQueue = true },
                        size = 40.dp,
                        isActive = showQueue,
                        inactiveTint = colors.textPrimary,
                        modifier = Modifier.testTag("now_playing_queue_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.QueueMusic,
                            contentDescription = "Очередь",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Tactile3DCircleButton(
                        onClick = { showPlaylists = true },
                        size = 40.dp,
                        isActive = showPlaylists,
                        inactiveTint = if (uiState.currentSongPlaylistIds.isNotEmpty()) colors.accent else colors.textPrimary,
                        modifier = Modifier.testTag("now_playing_playlists_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.PlaylistAdd,
                            contentDescription = "Плейлисты",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Tactile3DCircleButton(
                        onClick = { showEqualizer = true },
                        size = 40.dp,
                        isActive = uiState.isEqualizerActive || showEqualizer,
                        inactiveTint = colors.textPrimary,
                        modifier = Modifier.testTag("now_playing_eq_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Equalizer,
                            contentDescription = "Эквалайзер",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Tactile3DCircleButton(
                        onClick = onNavigateToSettings,
                        size = 40.dp,
                        inactiveTint = colors.textPrimary,
                        modifier = Modifier.testTag("now_playing_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Настройки",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (isWideLayout) {
                // Two-column landscape / tablet layout
                val discSize = minOf(availableHeight - 140.dp, availableWidth * 0.33f).coerceIn(132.dp, 248.dp)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(0.44f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        VinylAlbumArt(
                            song = song,
                            isPlaying = uiState.isPlaying,
                            discSize = discSize,
                            rotationDegrees = discRotation.value,
                            animatedDragX = animatedDragX,
                            visualizerMode = uiState.visualizerMode,
                            visualizerBands = visualizerBands,
                            onDragDelta = { rawDragX = (rawDragX + it).coerceIn(-180f, 180f) },
                            onDragEnd = {
                                when {
                                    rawDragX > 95f -> viewModel.skipToNext()
                                    rawDragX < -95f -> viewModel.skipToPrevious()
                                }
                                rawDragX = 0f
                            },
                            onDragCancel = { rawDragX = 0f }
                        )
                        if (uiState.sleepTimerRemainingSec > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            SleepTimerBadge(
                                remainingSec = uiState.sleepTimerRemainingSec,
                                onClick = { showSleepTimer = true }
                            )
                        } else if (!isCompactHeight) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Свайп по обложке — смена трека",
                                color = colors.textMuted.copy(alpha = if (colors.isDark) 0.65f else 0.85f),
                                fontSize = 10.sp
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .widthIn(max = 520.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        TrackMetadataRow(
                            song = song,
                            isPlaying = uiState.isPlaying,
                            isFavorite = isFavorite,
                            titleFontSize = if (isCompactHeight) 19 else 22,
                            onToggleFavorite = { song?.let { viewModel.toggleFavorite(it) } }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        AudioBadgeAndToolsRow(
                            quality = audioQuality,
                            visualizerMode = uiState.visualizerMode,
                            canEditTags = song != null,
                            onToggleVisualizer = { viewModel.toggleVisualizer() },
                            onEditTags = { if (song != null) showTagEditor = true }
                        )

                        Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val isCustomSpeed = abs(uiState.playbackSpeed - 1.0f) > 0.01f
                            PlayerUtilityPill(
                                icon = AppIcons.Speed,
                                label = "Скорость ${formatSpeedLabel(uiState.playbackSpeed)}",
                                isActive = isCustomSpeed || showSpeedDialog,
                                onClick = { showSpeedDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("now_playing_speed_button")
                            )

                            PlayerUtilityPill(
                                icon = AppIcons.Lyrics,
                                label = if (uiState.currentLyrics != null) "Текст • есть" else "Текст песни",
                                isActive = showLyrics,
                                onClick = { showLyrics = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("now_playing_lyrics_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 20.dp))

                        NeumorphicSeekBar(
                            progress = progress,
                            onProgressChanged = { newProgress ->
                                val targetPos = (newProgress * uiState.totalDuration).toLong()
                                viewModel.seekTo(targetPos)
                            },
                            currentTimeFormatted = formatDurationShort(uiState.currentPosition),
                            totalTimeFormatted = formatDurationShort(uiState.totalDuration)
                        )

                        Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 22.dp))

                        PlaybackControlsRow(
                            isPlaying = uiState.isPlaying,
                            isShuffleEnabled = uiState.isShuffleEnabled,
                            repeatMode = uiState.repeatMode,
                            compact = isCompactHeight,
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            onPrevious = { viewModel.skipToPrevious() },
                            onPlayPause = { viewModel.togglePlayPause() },
                            onNext = { viewModel.skipToNext() },
                            onToggleRepeat = { viewModel.toggleRepeat() }
                        )
                    }
                }
            } else {
                // Classic Portrait layout
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.sleepTimerRemainingSec > 0,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180))
                    ) {
                        SleepTimerBadge(
                            remainingSec = uiState.sleepTimerRemainingSec,
                            onClick = { showSleepTimer = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(0.45f))

                val discSize = minOf(availableWidth - 120.dp, 232.dp).coerceAtLeast(164.dp)
                VinylAlbumArt(
                    song = song,
                    isPlaying = uiState.isPlaying,
                    discSize = discSize,
                    rotationDegrees = discRotation.value,
                    animatedDragX = animatedDragX,
                    visualizerMode = uiState.visualizerMode,
                    visualizerBands = visualizerBands,
                    onDragDelta = { rawDragX = (rawDragX + it).coerceIn(-180f, 180f) },
                    onDragEnd = {
                        when {
                            rawDragX > 95f -> viewModel.skipToNext()
                            rawDragX < -95f -> viewModel.skipToPrevious()
                        }
                        rawDragX = 0f
                    },
                    onDragCancel = { rawDragX = 0f }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Свайп по обложке — смена трека",
                    color = colors.textMuted.copy(alpha = if (colors.isDark) 0.65f else 0.85f),
                    fontSize = 10.sp
                )

                Spacer(modifier = Modifier.weight(0.45f))

                TrackMetadataRow(
                    song = song,
                    isPlaying = uiState.isPlaying,
                    isFavorite = isFavorite,
                    titleFontSize = 21,
                    onToggleFavorite = { song?.let { viewModel.toggleFavorite(it) } }
                )

                Spacer(modifier = Modifier.height(8.dp))

                AudioBadgeAndToolsRow(
                    quality = audioQuality,
                    visualizerMode = uiState.visualizerMode,
                    canEditTags = song != null,
                    onToggleVisualizer = { viewModel.toggleVisualizer() },
                    onEditTags = { if (song != null) showTagEditor = true }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isCustomSpeed = abs(uiState.playbackSpeed - 1.0f) > 0.01f
                    PlayerUtilityPill(
                        icon = AppIcons.Speed,
                        label = "Скорость ${formatSpeedLabel(uiState.playbackSpeed)}",
                        isActive = isCustomSpeed || showSpeedDialog,
                        onClick = { showSpeedDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("now_playing_speed_button")
                    )

                    PlayerUtilityPill(
                        icon = AppIcons.Lyrics,
                        label = if (uiState.currentLyrics != null) "Текст • есть" else "Текст песни",
                        isActive = showLyrics,
                        onClick = { showLyrics = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("now_playing_lyrics_button")
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                NeumorphicSeekBar(
                    progress = progress,
                    onProgressChanged = { newProgress ->
                        val targetPos = (newProgress * uiState.totalDuration).toLong()
                        viewModel.seekTo(targetPos)
                    },
                    currentTimeFormatted = formatDurationShort(uiState.currentPosition),
                    totalTimeFormatted = formatDurationShort(uiState.totalDuration)
                )

                Spacer(modifier = Modifier.height(24.dp))

                PlaybackControlsRow(
                    isPlaying = uiState.isPlaying,
                    isShuffleEnabled = uiState.isShuffleEnabled,
                    repeatMode = uiState.repeatMode,
                    compact = false,
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onPrevious = { viewModel.skipToPrevious() },
                    onPlayPause = { viewModel.togglePlayPause() },
                    onNext = { viewModel.skipToNext() },
                    onToggleRepeat = { viewModel.toggleRepeat() }
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showEqualizer) {
        EqualizerDialog(viewModel = viewModel, onDismiss = { showEqualizer = false })
    }
    if (showSleepTimer) {
        SleepTimerDialog(viewModel = viewModel, onDismiss = { showSleepTimer = false })
    }
    if (showQueue) {
        QueueSheet(viewModel = viewModel, onDismiss = { showQueue = false })
    }
    if (showPlaylists) {
        PlaylistDialog(viewModel = viewModel, onDismiss = { showPlaylists = false })
    }
    if (showSpeedDialog) {
        PlaybackSpeedDialog(viewModel = viewModel, onDismiss = { showSpeedDialog = false })
    }
    if (showLyrics) {
        LyricsSheet(viewModel = viewModel, onDismiss = { showLyrics = false })
    }
    if (showTagEditor && song != null) {
        TagEditorDialog(
            song = song,
            onDismiss = { showTagEditor = false },
            onSave = { title, artist, album, pickedCoverUri, removeCover ->
                viewModel.saveSongTags(
                    song = song,
                    title = title,
                    artist = artist,
                    album = album,
                    pickedCoverUri = pickedCoverUri,
                    removeCover = removeCover
                )
                Toast.makeText(context, "Теги обновлены", Toast.LENGTH_SHORT).show()
            },
            onResetToOriginal = {
                viewModel.resetSongTags(song.id)
                Toast.makeText(context, "Восстановлены исходные теги", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun AudioBadgeAndToolsRow(
    quality: AudioQualityMetadata?,
    visualizerMode: VisualizerMode,
    canEditTags: Boolean,
    onToggleVisualizer: () -> Unit,
    onEditTags: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val isVisualizerActive = visualizerMode != VisualizerMode.OFF
    val modeLabel = when (visualizerMode) {
        VisualizerMode.WAVE -> "Волна"
        VisualizerMode.BARS -> "Лучи"
        VisualizerMode.OFF -> "Спектр"
    }
    val modeIcon = when (visualizerMode) {
        VisualizerMode.WAVE -> AppIcons.Waves
        VisualizerMode.BARS -> AppIcons.GraphicEq
        VisualizerMode.OFF -> AppIcons.GraphicEq
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Audio Quality & Codec Badge — gets full remaining space before action pills
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .neumorphic(NeumorphicStyle.Inset(cornerRadius = 10.dp, shadowElevation = 3.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .testTag("now_playing_audio_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (quality?.isHiRes == true) {
                    Icon(
                        imageVector = AppIcons.HighQuality,
                        contentDescription = "Hi-Res аудио",
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.Audiotrack,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = quality?.compactBadge() ?: "АУДИО",
                    color = if (quality?.isHiRes == true) colors.accent else colors.textMuted,
                    fontSize = 11.sp,
                    fontWeight = if (quality?.isHiRes == true) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Spectrum Visualizer Mode Cycle Pill (Wave -> Bars -> Off)
        val hapticsEnabled = LocalHapticsEnabled.current
        val haptic = LocalHapticFeedback.current
        val visInteraction = remember { MutableInteractionSource() }
        val isVisPressed by visInteraction.collectIsPressedAsState()
        val isVisDepressed = isVisualizerActive || isVisPressed
        val visScale by animateFloatAsState(
            targetValue = if (isVisPressed) 0.95f else 1f,
            animationSpec = tween(durationMillis = 80),
            label = "vis_chip_scale"
        )
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(32.dp)
                .graphicsLayer {
                    scaleX = visScale
                    scaleY = visScale
                    clip = false
                }
                .tactile3DPillSurface(cornerRadius = 10.dp, isDepressed = isVisDepressed)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = visInteraction,
                    indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                    role = Role.Button,
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onToggleVisualizer()
                    }
                )
                .padding(horizontal = 10.dp)
                .testTag("now_playing_visualizer_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = modeIcon,
                contentDescription = "Режим спектра: $modeLabel",
                tint = if (isVisDepressed) colors.accent else colors.textMuted,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = modeLabel,
                color = if (isVisDepressed) colors.accent else colors.textMuted,
                fontSize = 11.sp,
                fontWeight = if (isVisDepressed) FontWeight.SemiBold else FontWeight.Medium
            )
        }

        if (canEditTags) {
            val tagsInteraction = remember { MutableInteractionSource() }
            val isTagsPressed by tagsInteraction.collectIsPressedAsState()
            val tagsScale by animateFloatAsState(
                targetValue = if (isTagsPressed) 0.95f else 1f,
                animationSpec = tween(durationMillis = 80),
                label = "tags_chip_scale"
            )
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(32.dp)
                    .graphicsLayer {
                        scaleX = tagsScale
                        scaleY = tagsScale
                        clip = false
                    }
                    .tactile3DPillSurface(cornerRadius = 10.dp, isDepressed = isTagsPressed)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = tagsInteraction,
                        indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                        role = Role.Button,
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onEditTags()
                        }
                    )
                    .padding(horizontal = 10.dp)
                    .testTag("now_playing_edit_tags_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Редактировать теги",
                    tint = if (isTagsPressed) colors.accent else colors.textMuted,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Теги",
                    color = if (isTagsPressed) colors.accent else colors.textMuted,
                    fontSize = 11.sp,
                    fontWeight = if (isTagsPressed) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun SleepTimerBadge(
    remainingSec: Int,
    onClick: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    Row(
        modifier = Modifier
            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp, shadowElevation = 3.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("now_playing_timer_countdown"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = AppIcons.Timer,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "Таймер: ${formatCountdown(remainingSec)}",
            color = colors.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private class RadialVisualizerBrushCache {
    var width: Float = -1f
    var height: Float = -1f
    var baseRadius: Float = -1f
    var maxOuterRadius: Float = -1f
    var barBrush: Brush? = null
    var haloBrush: Brush? = null
    var outerWaveFillBrush: Brush? = null
    var innerWaveFillBrush: Brush? = null
    var haloRadius: Float = 0f
    var outerWaveStroke: Stroke? = null
    var innerWaveStroke: Stroke? = null
    var bezelStroke: Stroke? = null

    fun ensure(
        centerX: Float,
        centerY: Float,
        width: Float,
        height: Float,
        baseR: Float,
        maxOuterR: Float,
        haloExtraPx: Float,
        outerStrokePx: Float,
        innerStrokePx: Float,
        bezelStrokePx: Float
    ) {
        if (this.width == width &&
            this.height == height &&
            this.baseRadius == baseR &&
            this.maxOuterRadius == maxOuterR &&
            barBrush != null &&
            haloBrush != null
        ) {
            return
        }
        this.width = width
        this.height = height
        this.baseRadius = baseR
        this.maxOuterRadius = maxOuterR

        val center = Offset(centerX, centerY)
        val innerStop = (baseR / maxOuterR).coerceIn(0.45f, 0.88f)
        val midStop = (innerStop + (1f - innerStop) * 0.52f).coerceIn(innerStop + 0.02f, 0.96f)
        barBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color(0xFFFF4B2B),
                innerStop to Color(0xFFFF4B2B),
                midStop to Color(0xFFFF8A50),
                1f to Color.White
            ),
            center = center,
            radius = maxOuterR
        )

        outerWaveFillBrush = Brush.radialGradient(
            colorStops = arrayOf(
                (innerStop * 0.90f).coerceIn(0f, innerStop) to Color(0xFFFF4B2B).copy(alpha = 0.25f),
                innerStop to Color(0xFFFF4B2B).copy(alpha = 0.25f),
                midStop to Color(0xFFFF8A50).copy(alpha = 0.11f),
                1f to Color.Transparent
            ),
            center = center,
            radius = maxOuterR
        )

        innerWaveFillBrush = Brush.radialGradient(
            colorStops = arrayOf(
                (innerStop * 0.92f).coerceIn(0f, innerStop) to Color(0xFFFF4B2B).copy(alpha = 0.19f),
                innerStop to Color(0xFFFF4B2B).copy(alpha = 0.16f),
                midStop to Color(0xFFFF8A50).copy(alpha = 0.06f),
                1f to Color.Transparent
            ),
            center = center,
            radius = maxOuterR
        )

        val haloR = maxOuterR + haloExtraPx
        haloRadius = haloR
        val hInner = (baseR / haloR).coerceIn(0.35f, 0.85f)
        val hMid = (hInner + (1f - hInner) * 0.55f).coerceIn(hInner + 0.02f, 0.92f)
        haloBrush = Brush.radialGradient(
            colorStops = arrayOf(
                (hInner * 0.86f).coerceIn(0f, hInner) to Color.Transparent,
                hInner to Color(0xFFFF4B2B).copy(alpha = 0.26f),
                hMid to Color(0xFFFF8A50).copy(alpha = 0.12f),
                1f to Color.Transparent
            ),
            center = center,
            radius = haloR
        )

        outerWaveStroke = Stroke(width = outerStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        innerWaveStroke = Stroke(width = innerStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        bezelStroke = Stroke(width = bezelStrokePx)
    }
}

private fun buildClosedSmoothWavePath(
    path: Path,
    px: FloatArray,
    py: FloatArray,
    count: Int
) {
    path.reset()
    if (count < 3) return
    path.moveTo(px[0], py[0])
    val tension = 1f / 6f
    for (i in 0 until count) {
        val p0Idx = (i - 1 + count) % count
        val p1Idx = i
        val p2Idx = (i + 1) % count
        val p3Idx = (i + 2) % count

        val x0 = px[p0Idx]
        val y0 = py[p0Idx]
        val x1 = px[p1Idx]
        val y1 = py[p1Idx]
        val x2 = px[p2Idx]
        val y2 = py[p2Idx]
        val x3 = px[p3Idx]
        val y3 = py[p3Idx]

        val c1x = x1 + (x2 - x0) * tension
        val c1y = y1 + (y2 - y0) * tension
        val c2x = x2 - (x3 - x1) * tension
        val c2y = y2 - (y3 - y1) * tension
        path.cubicTo(c1x, c1y, c2x, c2y, x2, y2)
    }
    path.close()
}

@Composable
private fun VinylAlbumArt(
    song: Song?,
    isPlaying: Boolean,
    discSize: Dp,
    rotationDegrees: Float,
    animatedDragX: Float,
    visualizerMode: VisualizerMode,
    visualizerBands: FloatArray,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val dragAlpha = (1f - (abs(animatedDragX) / 520f)).coerceIn(0.62f, 1f)
    val isVisualizerEnabled = visualizerMode != VisualizerMode.OFF
    val ringPad = if (isVisualizerEnabled) 36.dp else 0.dp
    val outerSize = discSize + ringPad * 2

    val latestBands by rememberUpdatedState(visualizerBands)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestMode by rememberUpdatedState(visualizerMode)

    val unitVectors = remember {
        Array(VISUALIZER_RAY_COUNT) { idx ->
            val angleRad = ((idx.toFloat() / VISUALIZER_RAY_COUNT) * 2.0 * PI) - (PI / 2.0)
            cos(angleRad).toFloat() to sin(angleRad).toFloat()
        }
    }
    val waveBaseAngles = remember {
        FloatArray(WAVE_CONTROL_POINTS) { idx ->
            (((idx.toFloat() / WAVE_CONTROL_POINTS) * 2.0 * PI) - (PI / 2.0)).toFloat()
        }
    }
    val maxPoints = maxOf(VISUALIZER_RAY_COUNT, WAVE_CONTROL_POINTS)
    val displayAmps = remember { FloatArray(maxPoints) { 0f } }
    val rawTargets = remember { FloatArray(maxPoints) { 0f } }
    val outerPtsX = remember { FloatArray(WAVE_CONTROL_POINTS) }
    val outerPtsY = remember { FloatArray(WAVE_CONTROL_POINTS) }
    val innerPtsX = remember { FloatArray(WAVE_CONTROL_POINTS) }
    val innerPtsY = remember { FloatArray(WAVE_CONTROL_POINTS) }
    val outerWavePath = remember { Path() }
    val innerWavePath = remember { Path() }
    var wavePhaseRad by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val brushCache = remember { RadialVisualizerBrushCache() }

    LaunchedEffect(visualizerMode) {
        if (visualizerMode == VisualizerMode.OFF) {
            displayAmps.fill(0f)
            rawTargets.fill(0f)
            frameTick = 0L
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { nowNanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNanos = nowNanos
                val frameNorm = dt * 60f
                val bands = latestBands
                val bandCount = bands.size
                val playing = latestIsPlaying
                val activeCount = if (latestMode == VisualizerMode.WAVE) WAVE_CONTROL_POINTS else VISUALIZER_RAY_COUNT

                if (playing && latestMode == VisualizerMode.WAVE) {
                    wavePhaseRad = (wavePhaseRad + 0.22f * dt) % (2f * PI.toFloat())
                }

                if (playing && bandCount > 1) {
                    val quarter = activeCount / 4
                    val cycleLen = quarter * 2
                    for (i in 0 until activeCount) {
                        val posInCycle = i % cycleLen
                        val folded = if (posInCycle < quarter) posInCycle else (cycleLen - 1 - posInCycle)
                        val t = folded.toFloat() / (quarter - 1).coerceAtLeast(1)
                        val fPos = t * (bandCount - 1)
                        val lo = fPos.toInt().coerceIn(0, bandCount - 1)
                        val hi = (lo + 1).coerceAtMost(bandCount - 1)
                        val frac = fPos - lo
                        val cosineFrac = (1f - cos(frac * PI.toFloat())) * 0.5f
                        val interp = (bands[lo] + (bands[hi] - bands[lo]) * cosineFrac).coerceIn(0f, 1f)
                        rawTargets[i] = interp.pow(0.65f)
                    }
                } else {
                    for (i in 0 until activeCount) {
                        rawTargets[i] = 0f
                    }
                }

                val attackK = (1f - (1f - 0.44f).pow(frameNorm)).coerceIn(0.14f, 0.85f)
                val decayK = (1f - (1f - 0.13f).pow(frameNorm)).coerceIn(0.04f, 0.42f)

                for (i in 0 until activeCount) {
                    val target = if (playing) {
                        val l2 = rawTargets[(i - 2 + activeCount) % activeCount]
                        val l1 = rawTargets[(i - 1 + activeCount) % activeCount]
                        val c = rawTargets[i]
                        val r1 = rawTargets[(i + 1) % activeCount]
                        val r2 = rawTargets[(i + 2) % activeCount]
                        (0.12f * l2 + 0.22f * l1 + 0.32f * c + 0.22f * r1 + 0.12f * r2).coerceIn(0f, 1f)
                    } else 0f

                    val cur = displayAmps[i]
                    val k = if (target >= cur) attackK else decayK
                    displayAmps[i] = cur + (target - cur) * k
                }
                frameTick = nowNanos
            }
        }
    }

    Box(
        modifier = Modifier
            .size(outerSize)
            .graphicsLayer {
                translationX = animatedDragX * 0.42f
                clip = false
            },
        contentAlignment = Alignment.Center
    ) {
        if (isVisualizerEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Read frameTick inside draw lambda to drive 60fps Canvas redraws without recomposition
                val currentTick = frameTick
                if (currentTick == Long.MIN_VALUE) return@Canvas

                val centerX = size.width * 0.5f
                val centerY = size.height * 0.5f
                val baseRadius = discSize.toPx() * 0.5f + 2.dp.toPx()
                val minBarLen = 3.dp.toPx()
                val maxDynamicLen = 32.dp.toPx()
                val maxOuterRadius = baseRadius + minBarLen + maxDynamicLen
                val strokeW = 2.6.dp.toPx()
                val glowStrokeW = strokeW * 2.1f

                brushCache.ensure(
                    centerX = centerX,
                    centerY = centerY,
                    width = size.width,
                    height = size.height,
                    baseR = baseRadius,
                    maxOuterR = maxOuterRadius,
                    haloExtraPx = 12.dp.toPx(),
                    outerStrokePx = 2.dp.toPx(),
                    innerStrokePx = 2.5.dp.toPx(),
                    bezelStrokePx = 1.25.dp.toPx()
                )
                val barBrush = brushCache.barBrush ?: return@Canvas
                val haloBrush = brushCache.haloBrush ?: return@Canvas
                val outerFillBrush = brushCache.outerWaveFillBrush ?: return@Canvas
                val innerFillBrush = brushCache.innerWaveFillBrush ?: return@Canvas
                val outerWaveStroke = brushCache.outerWaveStroke ?: return@Canvas
                val innerWaveStroke = brushCache.innerWaveStroke ?: return@Canvas
                val bezelStroke = brushCache.bezelStroke ?: return@Canvas

                val activeCount = if (visualizerMode == VisualizerMode.WAVE) WAVE_CONTROL_POINTS else VISUALIZER_RAY_COUNT
                var sumAmp = 0f
                for (i in 0 until activeCount) {
                    sumAmp += displayAmps[i]
                }
                val avgEnergy = (sumAmp / activeCount).coerceIn(0f, 1f)

                // Soft ambient radial halo behind visualizer (zero saveLayer / BlurMaskFilter artifacts)
                drawCircle(
                    brush = haloBrush,
                    radius = brushCache.haloRadius,
                    center = Offset(centerX, centerY),
                    alpha = (0.28f + avgEnergy * 0.72f).coerceIn(0f, 1f)
                )

                if (visualizerMode == VisualizerMode.WAVE) {
                    val innerBase = baseRadius + 2.5.dp.toPx()
                    val innerMax = 28.dp.toPx()
                    val outerBase = baseRadius + 5.dp.toPx()
                    val outerMax = 33.dp.toPx()
                    val phase = wavePhaseRad

                    for (i in 0 until WAVE_CONTROL_POINTS) {
                        val angle = waveBaseAngles[i] + phase
                        val ux = cos(angle)
                        val uy = sin(angle)
                        val amp = displayAmps[i].coerceIn(0f, 1f)
                        val neighborSwell = (
                            0.65f * amp +
                                0.35f * displayAmps[(i + 2) % WAVE_CONTROL_POINTS].coerceIn(0f, 1f)
                            )
                        val rInner = innerBase + innerMax * amp
                        val rOuter = outerBase + outerMax * neighborSwell

                        innerPtsX[i] = centerX + ux * rInner
                        innerPtsY[i] = centerY + uy * rInner
                        outerPtsX[i] = centerX + ux * rOuter
                        outerPtsY[i] = centerY + uy * rOuter
                    }

                    buildClosedSmoothWavePath(outerWavePath, outerPtsX, outerPtsY, WAVE_CONTROL_POINTS)
                    buildClosedSmoothWavePath(innerWavePath, innerPtsX, innerPtsY, WAVE_CONTROL_POINTS)

                    // Outer soft wave: translucent radial fill (~25% -> Transparent) + soft 2.dp stroke
                    drawPath(
                        path = outerWavePath,
                        brush = outerFillBrush
                    )
                    drawPath(
                        path = outerWavePath,
                        color = Color(0xFFFF4B2B).copy(alpha = 0.40f + 0.25f * avgEnergy),
                        style = outerWaveStroke
                    )

                    // Inner crisp wave: subtle bezel fill + vibrant #FF4B2B -> #FF8A50 -> #FFFFFF gradient stroke
                    drawPath(
                        path = innerWavePath,
                        brush = innerFillBrush
                    )
                    drawPath(
                        path = innerWavePath,
                        brush = barBrush,
                        style = innerWaveStroke
                    )

                    // Luminous base bezel contour hugging the vinyl edge
                    drawCircle(
                        color = Color(0xFFFF4B2B).copy(alpha = 0.28f + 0.34f * avgEnergy),
                        radius = baseRadius,
                        center = Offset(centerX, centerY),
                        style = bezelStroke
                    )
                } else {
                    // Luminous base anchor ring under all rays
                    drawCircle(
                        color = Color(0xFFFF4B2B).copy(alpha = 0.28f + 0.34f * avgEnergy),
                        radius = baseRadius,
                        center = Offset(centerX, centerY),
                        style = bezelStroke
                    )

                    // Outer bloom pass + crisp foreground radial rays
                    for (i in 0 until VISUALIZER_RAY_COUNT) {
                        val (ux, uy) = unitVectors[i]
                        val amp = displayAmps[i].coerceIn(0f, 1f)
                        val len = minBarLen + maxDynamicLen * amp
                        val start = Offset(centerX + ux * baseRadius, centerY + uy * baseRadius)
                        val end = Offset(centerX + ux * (baseRadius + len), centerY + uy * (baseRadius + len))

                        if (amp > 0.08f) {
                            drawLine(
                                brush = barBrush,
                                start = start,
                                end = end,
                                strokeWidth = glowStrokeW,
                                cap = StrokeCap.Round,
                                alpha = (0.14f + 0.16f * amp).coerceIn(0f, 0.32f)
                            )
                        }

                        drawLine(
                            brush = barBrush,
                            start = start,
                            end = end,
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                            alpha = (0.48f + 0.52f * amp).coerceIn(0.42f, 1f)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(discSize)
                .pointerInput(song?.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount -> onDragDelta(dragAmount) },
                        onDragCancel = onDragCancel,
                        onDragEnd = onDragEnd
                    )
                }
                .neumorphic(
                    style = NeumorphicStyle.CircleRaised(shadowElevation = 12.dp),
                    backgroundColor = Color.Transparent
                )
                .padding(if (discSize < 170.dp) 8.dp else 12.dp)
                .testTag("now_playing_album_art"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = rotationDegrees
                        alpha = dragAlpha
                        clip = true
                        shape = CircleShape
                    }
                    .background(colors.insetTopLeft),
                contentAlignment = Alignment.Center
            ) {
                TrackAlbumArtImage(
                    artUri = song?.albumArtUri,
                    contentDescription = "Обложка альбома",
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    coverOverlay = {
                        Box(
                            modifier = Modifier
                                .size((discSize * 0.075f).coerceIn(10.dp, 18.dp))
                                .clip(CircleShape)
                                .background(colors.backgroundBottom.copy(alpha = 0.85f))
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun TrackMetadataRow(
    song: Song?,
    isPlaying: Boolean,
    isFavorite: Boolean,
    titleFontSize: Int,
    onToggleFavorite: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (song != null && isPlaying) {
                    AnimatedEqualizerBars(
                        isPlaying = true,
                        color = colors.accent,
                        barCount = 4,
                        modifier = Modifier.size(width = 18.dp, height = 15.dp)
                    )
                }
                Text(
                    text = song?.title ?: "Нет трека",
                    color = colors.textPrimary,
                    fontSize = titleFontSize.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (song != null) "${song.artist} • ${song.album}" else "Неизвестный исполнитель",
                color = colors.textMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Tactile3DCircleButton(
            onClick = onToggleFavorite,
            size = 46.dp,
            isActive = isFavorite,
            enabled = song != null,
            modifier = Modifier.testTag("now_playing_favorite_button")
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun PlaybackControlsRow(
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    compact: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val smallSize = if (compact) 40.dp else 44.dp
    val skipSize = if (compact) 50.dp else 56.dp
    val playSize = if (compact) 66.dp else 78.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tactile3DCircleButton(
            onClick = onToggleShuffle,
            size = smallSize,
            isActive = isShuffleEnabled,
            modifier = Modifier.testTag("now_playing_shuffle_button")
        ) {
            Icon(
                imageVector = AppIcons.Shuffle,
                contentDescription = "Перемешать",
                modifier = Modifier.size(20.dp)
            )
        }

        Tactile3DCircleButton(
            onClick = onPrevious,
            size = skipSize,
            inactiveTint = colors.textPrimary,
            modifier = Modifier.testTag("now_playing_prev_button")
        ) {
            Icon(
                imageVector = AppIcons.SkipPrevious,
                contentDescription = "Предыдущий",
                modifier = Modifier.size(if (compact) 24.dp else 27.dp)
            )
        }

        MetallicPlayButton(
            isPlaying = isPlaying,
            onClick = onPlayPause,
            size = playSize,
            modifier = Modifier.testTag("now_playing_play_pause_button")
        )

        Tactile3DCircleButton(
            onClick = onNext,
            size = skipSize,
            inactiveTint = colors.textPrimary,
            modifier = Modifier.testTag("now_playing_next_button")
        ) {
            Icon(
                imageVector = AppIcons.SkipNext,
                contentDescription = "Следующий",
                modifier = Modifier.size(if (compact) 24.dp else 27.dp)
            )
        }

        val isRepeatActive = repeatMode != Player.REPEAT_MODE_OFF
        Tactile3DCircleButton(
            onClick = onToggleRepeat,
            size = smallSize,
            isActive = isRepeatActive,
            modifier = Modifier.testTag("now_playing_repeat_button")
        ) {
            Icon(
                imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) {
                    AppIcons.RepeatOne
                } else {
                    AppIcons.Repeat
                },
                contentDescription = "Повтор",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PlayerUtilityPill(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDepressed = isActive || isPressed

    val contentColor by animateColorAsState(
        targetValue = if (isDepressed) colors.accent else colors.textMuted,
        animationSpec = tween(durationMillis = 120),
        label = "utility_pill_color"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "utility_pill_scale"
    )

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                clip = false
            }
            .tactile3DPillSurface(cornerRadius = 12.dp, isDepressed = isDepressed)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = if (isDepressed) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
