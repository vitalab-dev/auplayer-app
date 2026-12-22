package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Song
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@Composable
fun MiniPlayerBar(
    song: Song,
    isPlaying: Boolean,
    progress: Float,
    swipeEnabled: Boolean = true,
    onOpenPlayer: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var dragDelta by remember(swipeEnabled) { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(
        targetValue = if (swipeEnabled) dragDelta * 0.28f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mini_player_swipe_offset"
    )

    val titleColor by animateColorAsState(
        targetValue = if (isPressed || isPlaying) colors.accent else colors.textPrimary,
        animationSpec = tween(durationMillis = 120),
        label = "mini_player_title_color"
    )

    val swipeModifier = if (swipeEnabled) {
        Modifier.pointerInput(song.id, swipeEnabled) {
            detectHorizontalDragGestures(
                onDragStart = { dragDelta = 0f },
                onHorizontalDrag = { _, dragAmount ->
                    dragDelta = (dragDelta + dragAmount).coerceIn(-140f, 140f)
                },
                onDragCancel = { dragDelta = 0f },
                onDragEnd = {
                    if (dragDelta < -70f) onPrevious()
                    else if (dragDelta > 70f) onNext()
                    dragDelta = 0f
                }
            )
        }
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .graphicsLayer { translationX = animatedOffset }
            .neumorphic(
                if (isPressed) NeumorphicStyle.Inset(cornerRadius = 20.dp, shadowElevation = 6.dp)
                else NeumorphicStyle.Raised(cornerRadius = 20.dp, shadowElevation = 8.dp)
            )
            .clip(RoundedCornerShape(20.dp))
            .then(swipeModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.accent.copy(alpha = 0.14f)),
                onClick = onOpenPlayer
            )
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)
            .testTag("mini_player_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .neumorphic(NeumorphicStyle.CircleInset(shadowElevation = 3.dp))
                    .padding(3.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                TrackAlbumArtImage(
                    artUri = song.albumArtUri,
                    contentDescription = "Обложка трека",
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isPlaying) {
                        AnimatedEqualizerBars(
                            isPlaying = true,
                            color = colors.accent,
                            barCount = 3,
                            modifier = Modifier.size(width = 13.dp, height = 11.dp)
                        )
                    }
                    Text(
                        text = song.title,
                        color = titleColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Text(
                    text = song.artist,
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            NeumorphicIconButton(
                onClick = onPlayPause,
                size = 40.dp,
                isActive = isPlaying,
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("mini_player_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) AppIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Пауза" else "Воспроизвести",
                    modifier = Modifier.size(20.dp)
                )
            }

            NeumorphicIconButton(
                onClick = onNext,
                size = 38.dp,
                inactiveTint = colors.textPrimary,
                shadowElevation = 3.dp,
                modifier = Modifier.testTag("mini_player_next")
            ) {
                Icon(
                    imageVector = AppIcons.SkipNext,
                    contentDescription = "Следующий трек",
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(colors.trackBackground)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(colors.accent, colors.accentSecondary, colors.progressEnd)
                        )
                    )
            )
        }
    }
}
