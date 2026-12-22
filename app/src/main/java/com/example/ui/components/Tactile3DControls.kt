package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.NeumorphicColors
import com.example.ui.theme.NeumorphicTheme

private class Tactile3DCircleBrushCache {
    var w: Float = -1f
    var h: Float = -1f
    var isDark: Boolean = false
    var accentValue: ULong = 0UL
    var isDepressed: Boolean = false
    var isActive: Boolean = false

    var darkShadowBrush: Brush? = null
    var lightShadowBrush: Brush? = null
    var socketBrush: Brush? = null
    var domeBrush: Brush? = null
    var bevelBrush: Brush? = null
    var glintBrush: Brush? = null
    var activeAuraBrush: Brush? = null
    var darkShadowCenter: Offset = Offset.Zero
    var lightShadowCenter: Offset = Offset.Zero
    var darkShadowRadius: Float = 0f
    var lightShadowRadius: Float = 0f
    var bevelStroke: Stroke? = null
    var glintStroke: Stroke? = null
    var activeRimStroke: Stroke? = null

    fun ensure(
        width: Float,
        height: Float,
        colors: NeumorphicColors,
        depressed: Boolean,
        active: Boolean,
        bezelPx: Float,
        glintPx: Float,
        activeRimPx: Float
    ) {
        if (w == width &&
            h == height &&
            isDark == colors.isDark &&
            accentValue == colors.accent.value &&
            isDepressed == depressed &&
            isActive == active &&
            domeBrush != null
        ) {
            return
        }
        w = width
        h = height
        isDark = colors.isDark
        accentValue = colors.accent.value
        isDepressed = depressed
        isActive = active

        val cx = width * 0.5f
        val cy = height * 0.5f
        val r = minOf(width, height) * 0.5f

        darkShadowCenter = Offset(cx + r * 0.24f, cy + r * 0.28f)
        lightShadowCenter = Offset(cx - r * 0.22f, cy - r * 0.24f)
        darkShadowRadius = r * 1.38f
        lightShadowRadius = r * 1.28f

        darkShadowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to colors.darkShadow.copy(alpha = if (colors.isDark) 0.90f else 0.65f),
                0.55f to colors.darkShadow.copy(alpha = if (colors.isDark) 0.44f else 0.26f),
                1f to Color.Transparent
            ),
            center = darkShadowCenter,
            radius = darkShadowRadius
        )
        lightShadowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to colors.lightShadow.copy(alpha = if (colors.isDark) 0.54f else 0.92f),
                0.6f to colors.lightShadow.copy(alpha = if (colors.isDark) 0.16f else 0.35f),
                1f to Color.Transparent
            ),
            center = lightShadowCenter,
            radius = lightShadowRadius
        )

        socketBrush = Brush.linearGradient(
            colors = listOf(
                colors.insetDarkShadow.copy(alpha = if (colors.isDark) 0.85f else 0.45f),
                colors.insetLightRim.copy(alpha = if (colors.isDark) 0.45f else 0.85f)
            ),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        )

        domeBrush = if (depressed) {
            Brush.radialGradient(
                colorStops = if (colors.isDark) {
                    arrayOf(
                        0f to colors.insetTopLeft,
                        0.58f to colors.insetBottomRight,
                        0.88f to Color(0xFF252C3D),
                        1f to colors.insetLightRim.copy(alpha = 0.65f)
                    )
                } else {
                    arrayOf(
                        0f to colors.insetTopLeft,
                        0.60f to colors.insetBottomRight,
                        0.90f to Color(0xFFF3F6FC),
                        1f to Color.White
                    )
                },
                center = Offset(cx + r * 0.16f, cy + r * 0.18f),
                radius = r * 1.45f
            )
        } else {
            Brush.radialGradient(
                colorStops = if (colors.isDark) {
                    arrayOf(
                        0f to Color(0xFF454E68),
                        0.32f to Color(0xFF32394D),
                        0.70f to Color(0xFF222737),
                        0.92f to Color(0xFF171B26),
                        1f to Color(0xFF12151E)
                    )
                } else {
                    arrayOf(
                        0f to Color.White,
                        0.34f to Color(0xFFF4F7FD),
                        0.72f to Color(0xFFDCE3F0),
                        0.92f to Color(0xFFC2CCE0),
                        1f to Color(0xFFAAB6CD)
                    )
                },
                center = Offset(cx - r * 0.30f, cy - r * 0.32f),
                radius = r * 1.65f
            )
        }

        bevelBrush = if (depressed) {
            Brush.linearGradient(
                colors = listOf(
                    colors.insetDarkShadow.copy(alpha = if (colors.isDark) 0.92f else 0.72f),
                    Color.Transparent,
                    colors.insetLightRim.copy(alpha = if (colors.isDark) 0.58f else 0.95f)
                ),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (colors.isDark) 0.36f else 0.96f),
                    colors.raisedHighlight.copy(alpha = if (colors.isDark) 0.16f else 0.35f),
                    Color.Transparent,
                    colors.darkShadow.copy(alpha = if (colors.isDark) 0.85f else 0.55f)
                ),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            )
        }

        glintBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.26f else 0.78f),
                Color.Transparent
            ),
            start = Offset(cx - r * 0.75f, cy - r * 0.75f),
            end = Offset(cx + r * 0.15f, cy + r * 0.15f)
        )

        activeAuraBrush = if (active) {
            Brush.radialGradient(
                colorStops = arrayOf(
                    0.55f to colors.accent.copy(alpha = if (colors.isDark) 0.24f else 0.16f),
                    0.82f to colors.accentSecondary.copy(alpha = 0.08f),
                    1f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.38f
            )
        } else null

        bevelStroke = Stroke(width = bezelPx)
        glintStroke = Stroke(width = glintPx, cap = StrokeCap.Round)
        activeRimStroke = Stroke(width = activeRimPx)
    }
}

/**
 * 3D sculpted circular control button for NowPlayingScreen:
 * - Raised convex dome with off-center studio key highlight, chamfered bevel, and soft directional cast shadow.
 * - Physically recessed socket with subtle backlit accent rim when active or pressed.
 * - Zero BlurMaskFilter and zero per-frame allocations.
 */
@Composable
fun Tactile3DCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    isActive: Boolean = false,
    enabled: Boolean = true,
    inactiveTint: Color? = null,
    activeTint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val resolvedInactive = inactiveTint ?: colors.textMuted
    val resolvedActive = activeTint ?: colors.accent

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDepressed = enabled && (isActive || isPressed)

    val contentColor by animateColorAsState(
        targetValue = when {
            !enabled -> resolvedInactive.copy(alpha = 0.4f)
            isDepressed -> resolvedActive
            else -> resolvedInactive
        },
        animationSpec = tween(durationMillis = 120),
        label = "tactile3d_icon_color"
    )

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.93f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "tactile3d_icon_scale"
    )

    val cache = remember { Tactile3DCircleBrushCache() }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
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
                    depressed = isDepressed,
                    active = enabled && isActive,
                    bezelPx = 1.4.dp.toPx(),
                    glintPx = 1.3.dp.toPx(),
                    activeRimPx = 1.2.dp.toPx()
                )

                val cx = width * 0.5f
                val cy = height * 0.5f
                val r = minOf(width, height) * 0.5f
                val center = Offset(cx, cy)

                if (!isDepressed) {
                    cache.darkShadowBrush?.let {
                        drawCircle(brush = it, radius = cache.darkShadowRadius, center = cache.darkShadowCenter)
                    }
                    cache.lightShadowBrush?.let {
                        drawCircle(brush = it, radius = cache.lightShadowRadius, center = cache.lightShadowCenter)
                    }
                    // Subtle sculpted outer housing collar
                    cache.socketBrush?.let {
                        drawCircle(brush = it, radius = r + 1.dp.toPx(), center = center)
                    }
                } else {
                    cache.activeAuraBrush?.let {
                        drawCircle(brush = it, radius = r * 1.38f, center = center)
                    }
                    // Outer light rim of the recessed socket
                    cache.lightShadowBrush?.let {
                        drawCircle(brush = it, radius = r * 1.18f, center = cache.lightShadowCenter)
                    }
                }

                // Main 3D spherical/dished body
                cache.domeBrush?.let {
                    drawCircle(brush = it, radius = r, center = center)
                }

                // Machined 3D bevel edge
                val bevel = cache.bevelStroke
                cache.bevelBrush?.let { brush ->
                    if (bevel != null) {
                        drawCircle(
                            brush = brush,
                            radius = (r - bevel.width * 0.5f).coerceAtLeast(0f),
                            center = center,
                            style = bevel
                        )
                    }
                }

                // Specular glint arc or backlit accent rim
                if (!isDepressed) {
                    val glint = cache.glintStroke
                    cache.glintBrush?.let { brush ->
                        if (glint != null) {
                            val inset = 3.2.dp.toPx()
                            val arcSide = (r * 2f - inset * 2f).coerceAtLeast(2f)
                            drawArc(
                                brush = brush,
                                startAngle = 198f,
                                sweepAngle = 88f,
                                useCenter = false,
                                topLeft = Offset(cx - r + inset, cy - r + inset),
                                size = Size(arcSide, arcSide),
                                style = glint
                            )
                        }
                    }
                } else if (enabled && isActive) {
                    cache.activeRimStroke?.let { rimStroke ->
                        drawCircle(
                            color = colors.accent.copy(alpha = if (colors.isDark) 0.48f else 0.38f),
                            radius = (r - 2.2.dp.toPx()).coerceAtLeast(0f),
                            center = center,
                            style = rimStroke
                        )
                    }
                }
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = colors.accent.copy(alpha = 0.22f)),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

private class Tactile3DPillBrushCache {
    var w: Float = -1f
    var h: Float = -1f
    var cornerPx: Float = -1f
    var isDark: Boolean = false
    var accentValue: ULong = 0UL
    var isDepressed: Boolean = false

    var darkShadowBrush: Brush? = null
    var lightShadowBrush: Brush? = null
    var faceBrush: Brush? = null
    var bevelBrush: Brush? = null
    var bevelStroke: Stroke? = null

    fun ensure(
        width: Float,
        height: Float,
        corner: Float,
        colors: NeumorphicColors,
        depressed: Boolean,
        bezelPx: Float
    ) {
        if (w == width &&
            h == height &&
            cornerPx == corner &&
            isDark == colors.isDark &&
            accentValue == colors.accent.value &&
            isDepressed == depressed &&
            faceBrush != null
        ) {
            return
        }
        w = width
        h = height
        cornerPx = corner
        isDark = colors.isDark
        accentValue = colors.accent.value
        isDepressed = depressed

        val pad = 4f
        darkShadowBrush = Brush.verticalGradient(
            colors = listOf(
                colors.darkShadow.copy(alpha = if (colors.isDark) 0.72f else 0.45f),
                Color.Transparent
            ),
            startY = height * 0.45f,
            endY = height + pad * 2.2f
        )
        lightShadowBrush = Brush.verticalGradient(
            colors = listOf(
                colors.lightShadow.copy(alpha = if (colors.isDark) 0.35f else 0.80f),
                Color.Transparent
            ),
            startY = -pad * 1.8f,
            endY = height * 0.5f
        )
        faceBrush = if (depressed) {
            Brush.verticalGradient(
                colors = if (colors.isDark) {
                    listOf(colors.insetTopLeft, colors.insetBottomRight, Color(0xFF262D3F))
                } else {
                    listOf(colors.insetTopLeft, colors.insetBottomRight, Color(0xFFF3F6FC))
                }
            )
        } else {
            Brush.verticalGradient(
                colors = if (colors.isDark) {
                    listOf(Color(0xFF394158), Color(0xFF282E3F), Color(0xFF1B202C))
                } else {
                    listOf(Color.White, Color(0xFFEDF1F8), Color(0xFFD2DAE9))
                }
            )
        }
        bevelBrush = if (depressed) {
            Brush.linearGradient(
                colors = listOf(
                    colors.insetDarkShadow.copy(alpha = 0.8f),
                    colors.accent.copy(alpha = 0.42f),
                    colors.insetLightRim.copy(alpha = 0.7f)
                ),
                start = Offset.Zero,
                end = Offset(width, height)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (colors.isDark) 0.34f else 0.94f),
                    Color.Transparent,
                    colors.darkShadow.copy(alpha = if (colors.isDark) 0.80f else 0.45f)
                ),
                start = Offset.Zero,
                end = Offset(width, height)
            )
        }
        bevelStroke = Stroke(width = bezelPx)
    }
}

/**
 * Shared 3D tactile modifier helper for pill-shaped buttons on NowPlayingScreen.
 */
@Composable
fun Modifier.tactile3DPillSurface(
    cornerRadius: Dp,
    isDepressed: Boolean
): Modifier {
    val colors = NeumorphicTheme.colors
    val cache = remember { Tactile3DPillBrushCache() }
    return this.drawBehind {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawBehind
        val cr = cornerRadius.toPx().coerceAtMost(minOf(w, h) * 0.5f)
        cache.ensure(
            width = w,
            height = h,
            corner = cr,
            colors = colors,
            depressed = isDepressed,
            bezelPx = 1.25.dp.toPx()
        )
        val corner = CornerRadius(cr, cr)

        if (!isDepressed) {
            cache.darkShadowBrush?.let {
                val shift = 3.dp.toPx()
                drawRoundRect(
                    brush = it,
                    topLeft = Offset(shift * 0.45f, shift),
                    size = Size(w, h),
                    cornerRadius = corner
                )
            }
            cache.lightShadowBrush?.let {
                val shift = 2.dp.toPx()
                drawRoundRect(
                    brush = it,
                    topLeft = Offset(-shift * 0.4f, -shift),
                    size = Size(w, h),
                    cornerRadius = corner
                )
            }
        }

        cache.faceBrush?.let {
            drawRoundRect(
                brush = it,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = corner
            )
        }

        val stroke = cache.bevelStroke
        cache.bevelBrush?.let { brush ->
            if (stroke != null) {
                val half = stroke.width * 0.5f
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(half, half),
                    size = Size((w - stroke.width).coerceAtLeast(0f), (h - stroke.width).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius((cr - half).coerceAtLeast(0f)),
                    style = stroke
                )
            }
        }
    }
}
