package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.ui.theme.AppIcons
import kotlin.math.abs
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.NeumorphicColors
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = NeumorphicTheme.colors.accent,
    barCount: Int = 3,
    modifier: Modifier = Modifier.size(width = 16.dp, height = 14.dp)
) {
    val transition = rememberInfiniteTransition(label = "eq_bars_transition")
    val bar0 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 410, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar_0"
    )
    val bar1 by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 330, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar_1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 490, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar_2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 0.26f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 380, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar_3"
    )

    val activityScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "eq_bars_activity"
    )

    val liveLevels = listOf(bar0, bar1, bar2, bar3)
    val restLevels = listOf(0.32f, 0.52f, 0.28f, 0.42f)

    Canvas(modifier = modifier) {
        val count = barCount.coerceIn(2, 4)
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (count - 1)) / count
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        for (i in 0 until count) {
            val rest = restLevels[i % restLevels.size]
            val live = liveLevels[i % liveLevels.size]
            val frac = (rest + (live - rest) * activityScale).coerceIn(0.18f, 1f)
            val barHeight = size.height * frac
            val left = i * (barWidth + gap)
            val top = size.height - barHeight
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun NeumorphicSeekBar(
    progress: Float, // 0.0 to 1.0
    onProgressChanged: (Float) -> Unit,
    currentTimeFormatted: String,
    totalTimeFormatted: String,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newProgress = (offset.x / size.width).coerceIn(0f, 1f)
                        onProgressChanged(newProgress)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val newProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                        onProgressChanged(newProgress)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .neumorphic(NeumorphicStyle.Inset(cornerRadius = 3.dp, shadowElevation = 2.dp))
            )

            Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                val width = size.width
                val centerY = size.height / 2f
                val activeWidth = width * progress.coerceIn(0f, 1f)

                val gradientBrush = Brush.horizontalGradient(
                    colors = listOf(colors.accent, colors.accentSecondary, colors.progressEnd),
                    startX = 0f,
                    endX = width
                )

                drawLine(
                    brush = gradientBrush,
                    start = Offset(0f, centerY),
                    end = Offset(activeWidth, centerY),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                if (activeWidth > 0f) {
                    drawCircle(
                        color = colors.accent.copy(alpha = 0.28f),
                        radius = 12.dp.toPx(),
                        center = Offset(activeWidth, centerY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 8.dp.toPx(),
                        center = Offset(activeWidth, centerY)
                    )
                    drawCircle(
                        color = colors.accent,
                        radius = 4.dp.toPx(),
                        center = Offset(activeWidth, centerY)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = currentTimeFormatted,
                color = colors.textMuted,
                fontSize = 12.sp
            )
            Text(
                text = totalTimeFormatted,
                color = colors.textMuted,
                fontSize = 12.sp
            )
        }
    }
}

/**
 * Unified 3D tactile pill button matching NowPlayingScreen.kt styling:
 * - Raised 3D tactile surface with directional shadows and beveled edge.
 * - Recessed 3D surface with accent text when active or pressed.
 * - Zero BlurMaskFilter artifacts.
 */
@Composable
fun NeumorphicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    enabled: Boolean = true,
    cornerRadius: Dp = 12.dp,
    shadowElevation: Dp = 4.dp,
    fontSize: TextUnit = 14.sp,
    inactiveTextColor: Color? = null,
    activeTextColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val resolvedInactive = inactiveTextColor ?: colors.textMuted
    val resolvedActive = activeTextColor ?: colors.accent

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDepressed = enabled && (isActive || isPressed)

    val textColor by animateColorAsState(
        targetValue = when {
            !enabled -> resolvedInactive.copy(alpha = 0.4f)
            isDepressed -> resolvedActive
            else -> resolvedInactive
        },
        animationSpec = tween(durationMillis = 120),
        label = "neumorphic_button_text_color"
    )

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "neumorphic_button_scale"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                clip = false
            }
            .tactile3DPillSurface(cornerRadius = cornerRadius, isDepressed = isDepressed)
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = fontSize,
            fontWeight = if (isDepressed) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Explicit 3D pill button component matching NowPlayingScreen.kt styling.
 */
@Composable
fun Neumorphic3DPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    enabled: Boolean = true,
    cornerRadius: Dp = 12.dp,
    shadowElevation: Dp = 4.dp,
    fontSize: TextUnit = 14.sp,
    inactiveTextColor: Color? = null,
    activeTextColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
) {
    NeumorphicButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        isActive = isActive,
        enabled = enabled,
        cornerRadius = cornerRadius,
        shadowElevation = shadowElevation,
        fontSize = fontSize,
        inactiveTextColor = inactiveTextColor,
        activeTextColor = activeTextColor,
        contentPadding = contentPadding
    )
}

/**
 * Unified 3D tactile circular icon button matching NowPlayingScreen.kt:
 * - Raised 3D dome with directional shadows, specular glint arc, and machined chamfered bevel.
 * - Inset recessed dome when active or pressed.
 */
@Composable
fun NeumorphicIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    isActive: Boolean = false,
    isInset: Boolean = false,
    enabled: Boolean = true,
    inactiveTint: Color? = null,
    activeTint: Color? = null,
    shadowElevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Tactile3DCircleButton(
        onClick = onClick,
        modifier = modifier,
        size = size,
        isActive = isActive || isInset,
        enabled = enabled,
        inactiveTint = inactiveTint,
        activeTint = activeTint,
        content = content
    )
}

/**
 * Explicit 3D circular button component matching NowPlayingScreen.kt styling.
 */
@Composable
fun Neumorphic3DCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    isActive: Boolean = false,
    isInset: Boolean = false,
    enabled: Boolean = true,
    inactiveTint: Color? = null,
    activeTint: Color? = null,
    shadowElevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit
) {
    NeumorphicIconButton(
        onClick = onClick,
        modifier = modifier,
        size = size,
        isActive = isActive,
        isInset = isInset,
        enabled = enabled,
        inactiveTint = inactiveTint,
        activeTint = activeTint,
        shadowElevation = shadowElevation,
        content = content
    )
}

private class MetallicPlay3DBrushCache {
    var w: Float = -1f
    var h: Float = -1f
    var isDark: Boolean = false
    var accentValue: ULong = 0UL
    var isPressed: Boolean = false
    var isPlaying: Boolean = false

    var darkShadowBrush: Brush? = null
    var lightShadowBrush: Brush? = null
    var playingAuraBrush: Brush? = null
    var socketRingBrush: Brush? = null
    var domeBrush: Brush? = null
    var innerRimBrush: Brush? = null
    var glintBrush: Brush? = null
    var darkShadowCenter: Offset = Offset.Zero
    var lightShadowCenter: Offset = Offset.Zero
    var darkShadowRadius: Float = 0f
    var lightShadowRadius: Float = 0f
    var auraRadius: Float = 0f
    var rimStroke: Stroke? = null
    var accentRimStroke: Stroke? = null
    var glintStroke: Stroke? = null

    fun ensure(
        width: Float,
        height: Float,
        colors: NeumorphicColors,
        pressed: Boolean,
        playing: Boolean,
        rimPx: Float,
        accentRimPx: Float,
        glintPx: Float
    ) {
        if (w == width &&
            h == height &&
            isDark == colors.isDark &&
            accentValue == colors.accent.value &&
            isPressed == pressed &&
            isPlaying == playing &&
            domeBrush != null
        ) {
            return
        }
        w = width
        h = height
        isDark = colors.isDark
        accentValue = colors.accent.value
        isPressed = pressed
        isPlaying = playing

        val cx = width * 0.5f
        val cy = height * 0.5f
        val r = minOf(width, height) * 0.5f

        darkShadowCenter = Offset(cx + r * 0.28f, cy + r * 0.32f)
        lightShadowCenter = Offset(cx - r * 0.24f, cy - r * 0.26f)
        darkShadowRadius = r * 1.48f
        lightShadowRadius = r * 1.34f
        auraRadius = r * 1.52f

        darkShadowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to colors.darkShadow.copy(alpha = if (colors.isDark) 0.95f else 0.72f),
                0.55f to colors.darkShadow.copy(alpha = if (colors.isDark) 0.50f else 0.28f),
                1f to Color.Transparent
            ),
            center = darkShadowCenter,
            radius = darkShadowRadius
        )
        lightShadowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to colors.lightShadow.copy(alpha = if (colors.isDark) 0.62f else 0.96f),
                0.58f to colors.lightShadow.copy(alpha = if (colors.isDark) 0.18f else 0.36f),
                1f to Color.Transparent
            ),
            center = lightShadowCenter,
            radius = lightShadowRadius
        )

        playingAuraBrush = if (playing) {
            Brush.radialGradient(
                colorStops = arrayOf(
                    0.50f to colors.accent.copy(alpha = if (colors.isDark) 0.32f else 0.20f),
                    0.76f to colors.accentSecondary.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                    1f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = auraRadius
            )
        } else null

        socketRingBrush = Brush.linearGradient(
            colors = listOf(
                colors.insetDarkShadow.copy(alpha = if (colors.isDark) 0.90f else 0.55f),
                colors.insetLightRim.copy(alpha = if (colors.isDark) 0.55f else 0.92f)
            ),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        )

        domeBrush = if (pressed) {
            Brush.radialGradient(
                colorStops = if (colors.isDark) {
                    arrayOf(
                        0f to colors.ctaPressedStart,
                        0.45f to colors.ctaPressedEnd,
                        0.82f to Color(0xFFA7B0C4),
                        1f to Color(0xFF78829C)
                    )
                } else {
                    arrayOf(
                        0f to colors.ctaPressedStart,
                        0.48f to colors.ctaPressedEnd,
                        0.84f to Color(0xFFC2CBE0),
                        1f to Color(0xFF9BA7C0)
                    )
                },
                center = Offset(cx - r * 0.14f, cy - r * 0.14f),
                radius = r * 1.48f
            )
        } else {
            Brush.radialGradient(
                colorStops = if (colors.isDark) {
                    arrayOf(
                        0f to Color.White,
                        0.26f to Color(0xFFF6F8FC),
                        0.58f to Color(0xFFD9DFEC),
                        0.85f to Color(0xFFA6B0C6),
                        1f to Color(0xFF79849E)
                    )
                } else {
                    arrayOf(
                        0f to Color.White,
                        0.28f to Color(0xFFFAFBFD),
                        0.62f to Color(0xFFE3E8F4),
                        0.88f to Color(0xFFBFC9DD),
                        1f to Color(0xFF98A5BF)
                    )
                },
                center = Offset(cx - r * 0.30f, cy - r * 0.32f),
                radius = r * 1.70f
            )
        }

        innerRimBrush = if (pressed) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF69748E).copy(alpha = 0.72f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.85f)
                ),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color.White.copy(alpha = 0.35f),
                    Color.Transparent,
                    Color(0xFF4C566E).copy(alpha = 0.78f)
                ),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            )
        }

        glintBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.86f),
                Color.White.copy(alpha = 0.08f)
            ),
            start = Offset(cx - r * 0.75f, cy - r * 0.75f),
            end = Offset(cx + r * 0.15f, cy + r * 0.15f)
        )

        rimStroke = Stroke(width = rimPx)
        accentRimStroke = Stroke(width = accentRimPx)
        glintStroke = Stroke(width = glintPx, cap = StrokeCap.Round)
    }
}

@Composable
fun MetallicPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "metallic_play_scale"
    )

    val iconTint by animateColorAsState(
        targetValue = if (isPressed || isPlaying) colors.accent else colors.ctaIconInactive,
        animationSpec = tween(durationMillis = 120),
        label = "metallic_play_tint"
    )

    val cache = remember { MetallicPlay3DBrushCache() }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                clip = false
            }
            .drawBehind {
                val width = this.size.width
                val height = this.size.height
                if (width <= 0f || height <= 0f) return@drawBehind

                cache.ensure(
                    width = width,
                    height = height,
                    colors = colors,
                    pressed = isPressed,
                    playing = isPlaying,
                    rimPx = 2.dp.toPx(),
                    accentRimPx = 1.6.dp.toPx(),
                    glintPx = 1.8.dp.toPx()
                )

                val cx = width * 0.5f
                val cy = height * 0.5f
                val r = minOf(width, height) * 0.5f
                val center = Offset(cx, cy)

                if (!isPressed) {
                    cache.darkShadowBrush?.let {
                        drawCircle(brush = it, radius = cache.darkShadowRadius, center = cache.darkShadowCenter)
                    }
                    cache.lightShadowBrush?.let {
                        drawCircle(brush = it, radius = cache.lightShadowRadius, center = cache.lightShadowCenter)
                    }
                    cache.playingAuraBrush?.let {
                        drawCircle(brush = it, radius = cache.auraRadius, center = center)
                    }
                }

                // Sculpted recessed collar seat around the 3D sphere
                cache.socketRingBrush?.let {
                    drawCircle(brush = it, radius = r + 2.dp.toPx(), center = center)
                }

                // Main 3D spherical pearl dome
                cache.domeBrush?.let {
                    drawCircle(brush = it, radius = r, center = center)
                }

                // Machined 3D chamfered bevel
                val rim = cache.rimStroke
                cache.innerRimBrush?.let { brush ->
                    if (rim != null) {
                        drawCircle(
                            brush = brush,
                            radius = (r - rim.width * 0.5f).coerceAtLeast(0f),
                            center = center,
                            style = rim
                        )
                    }
                }

                // Top-left studio specular crescent arc
                if (!isPressed) {
                    val glint = cache.glintStroke
                    cache.glintBrush?.let { brush ->
                        if (glint != null) {
                            val inset = 5.dp.toPx()
                            val arcSide = (r * 2f - inset * 2f).coerceAtLeast(2f)
                            drawArc(
                                brush = brush,
                                startAngle = 196f,
                                sweepAngle = 92f,
                                useCenter = false,
                                topLeft = Offset(cx - r + inset, cy - r + inset),
                                size = Size(arcSide, arcSide),
                                style = glint
                            )
                        }
                    }
                }

                // Subtle glowing inner accent ring while actively playing
                if (isPlaying) {
                    cache.accentRimStroke?.let { accentStroke ->
                        drawCircle(
                            color = colors.accent.copy(alpha = if (colors.isDark) 0.46f else 0.36f),
                            radius = (r - 3.6.dp.toPx()).coerceAtLeast(0f),
                            center = center,
                            style = accentStroke
                        )
                    }
                }
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = colors.accent.copy(alpha = 0.22f)),
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val glyph = if (isPlaying) AppIcons.Pause else Icons.Default.PlayArrow
        val iconSize = (size * 0.44f).coerceIn(28.dp, 36.dp)
        // Subtle 1dp carved letterpress highlight underneath the glyph
        Icon(
            imageVector = glyph,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    translationX = 0.8.dp.toPx()
                    translationY = 0.9.dp.toPx()
                }
        )
        Icon(
            imageVector = glyph,
            contentDescription = if (isPlaying) "Пауза" else "Воспроизвести",
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Compact 3D tactile circular Play/Pause button (34.dp visual circle with 48.dp touch target),
 * sharing the sculpted convex 3D dome and active aura from NowPlayingScreen across Folders, Tracks, Favorites, Albums, and Playlists.
 */
@Composable
fun NeumorphicCompactPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = if (isPlaying) "Пауза" else "Воспроизвести"
) {
    val colors = NeumorphicTheme.colors
    Tactile3DCircleButton(
        onClick = onClick,
        size = 34.dp,
        isActive = isPlaying,
        activeTint = colors.accent,
        inactiveTint = colors.accent,
        modifier = modifier
    ) {
        Icon(
            imageVector = if (isPlaying) AppIcons.Pause else Icons.Default.PlayArrow,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp)
        )
    }
}

private val AppIconBackdropColor = Color(0xFF1E202C)

/**
 * Adaptive-icon-safe AuPlayer app icon artwork fallback used wherever album cover metadata is missing.
 * Loads the rasterized foreground drawable (never an `<adaptive-icon>` XML) and crops it cleanly to [shape].
 */
@Composable
fun AppIconFallbackArt(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    contentDescription: String? = "AuPlayer"
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(AppIconBackdropColor),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.auplayer_app_icon_1796760876557),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.24f
                    scaleY = 1.24f
                }
        )
    }
}

/**
 * Loads [artUri] with Coil and cleanly falls back to [AppIconFallbackArt] when [artUri] is null,
 * while loading, or whenever image decoding fails.
 */
@Composable
fun TrackAlbumArtImage(
    artUri: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    coverOverlay: (@Composable BoxScope.() -> Unit)? = null
) {
    Box(
        modifier = modifier.clip(shape),
        contentAlignment = Alignment.Center
    ) {
        if (artUri == null) {
            AppIconFallbackArt(
                modifier = Modifier.fillMaxSize(),
                shape = shape,
                contentDescription = contentDescription
            )
        } else {
            val painter = rememberAsyncImagePainter(model = artUri)
            val state = painter.state
            if (state !is AsyncImagePainter.State.Success) {
                AppIconFallbackArt(
                    modifier = Modifier.fillMaxSize(),
                    shape = shape,
                    contentDescription = contentDescription
                )
            }
            if (state !is AsyncImagePainter.State.Error && state !is AsyncImagePainter.State.Empty) {
                Image(
                    painter = painter,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (state is AsyncImagePainter.State.Success && coverOverlay != null) {
                    coverOverlay()
                }
            }
        }
    }
}

/**
 * Bipolar center-origin slider:
 * - At 0 (within [centerSnapThreshold]): neutral dark track + center tick + center thumb (NO orange fill).
 * - When shifted left (< 0): fills orange from center outward to the left up to the thumb.
 * - When shifted right (> 0): fills orange from center outward to the right up to the thumb.
 */
@Composable
fun BipolarCenterSlider(
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    centerSnapThreshold: Float = 0.05f,
    sliderTestTag: String = ""
) {
    val colors = NeumorphicTheme.colors
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val fillBrush = remember(colors.accent, colors.accentSecondary) {
        Brush.horizontalGradient(colors = listOf(colors.accent, colors.accentSecondary))
    }
    val isShifted = abs(value) >= centerSnapThreshold

    Box(
        modifier = modifier
            .height(48.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, min..max)
            }
            .then(
                if (sliderTestTag.isNotEmpty()) Modifier.testTag(sliderTestTag) else Modifier
            )
            .pointerInput(min, max, centerSnapThreshold) {
                val thumbRadiusPx = 9.dp.toPx()
                fun mapXToValue(x: Float): Float {
                    val trackStart = thumbRadiusPx
                    val trackEnd = (size.width - thumbRadiusPx).coerceAtLeast(trackStart + 1f)
                    val fraction = ((x - trackStart) / (trackEnd - trackStart)).coerceIn(0f, 1f)
                    val mapped = min + fraction * (max - min)
                    return if (abs(mapped) < centerSnapThreshold) 0f else mapped
                }
                detectTapGestures { offset ->
                    latestOnValueChange(mapXToValue(offset.x))
                }
            }
            .pointerInput(min, max, centerSnapThreshold) {
                val thumbRadiusPx = 9.dp.toPx()
                fun mapXToValue(x: Float): Float {
                    val trackStart = thumbRadiusPx
                    val trackEnd = (size.width - thumbRadiusPx).coerceAtLeast(trackStart + 1f)
                    val fraction = ((x - trackStart) / (trackEnd - trackStart)).coerceIn(0f, 1f)
                    val mapped = min + fraction * (max - min)
                    return if (abs(mapped) < centerSnapThreshold) 0f else mapped
                }
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    latestOnValueChange(mapXToValue(change.position.x))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            val thumbRadius = 9.dp.toPx()
            val trackHeight = 4.5.dp.toPx()
            val centerY = size.height * 0.5f
            val trackStart = thumbRadius
            val trackEnd = (size.width - thumbRadius).coerceAtLeast(trackStart + 1f)
            val usableWidth = trackEnd - trackStart
            val range = (max - min).coerceAtLeast(0.001f)
            val zeroFraction = ((0f - min) / range).coerceIn(0f, 1f)
            val clampedValue = if (isShifted) value.coerceIn(min, max) else 0f
            val valueFraction = ((clampedValue - min) / range).coerceIn(0f, 1f)
            val zeroX = trackStart + zeroFraction * usableWidth
            val thumbX = trackStart + valueFraction * usableWidth

            // Neutral full-width background track
            drawLine(
                color = colors.trackBackground,
                start = Offset(trackStart, centerY),
                end = Offset(trackEnd, centerY),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round
            )

            // Subtle 0% / 0.0 dB center reference tick
            drawLine(
                color = colors.textMuted.copy(alpha = 0.45f),
                start = Offset(zeroX, centerY - 5.dp.toPx()),
                end = Offset(zeroX, centerY + 5.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Bipolar fill strictly between center and thumb (zero fill when centered)
            if (isShifted) {
                drawLine(
                    brush = fillBrush,
                    start = Offset(zeroX, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round
                )
            }

            // Thumb indicator (active glow only when shifted away from center)
            if (isShifted) {
                drawCircle(
                    color = colors.accent.copy(alpha = 0.24f),
                    radius = 12.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }
            drawCircle(
                color = colors.surfaceDialog,
                radius = thumbRadius + 1.5.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = colors.accent,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}
