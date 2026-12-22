package com.example.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

sealed class NeumorphicStyle {
    data class Raised(
        val cornerRadius: Dp = 16.dp,
        val lightShadowColor: Color? = null,
        val darkShadowColor: Color? = null,
        val shadowElevation: Dp = 6.dp
    ) : NeumorphicStyle()

    data class Inset(
        val cornerRadius: Dp = 16.dp,
        val lightShadowColor: Color? = null,
        val darkShadowColor: Color? = null,
        val shadowElevation: Dp = 5.dp
    ) : NeumorphicStyle()

    data class CircleRaised(
        val lightShadowColor: Color? = null,
        val darkShadowColor: Color? = null,
        val shadowElevation: Dp = 6.dp
    ) : NeumorphicStyle()

    data class CircleInset(
        val lightShadowColor: Color? = null,
        val darkShadowColor: Color? = null,
        val shadowElevation: Dp = 5.dp
    ) : NeumorphicStyle()
}

fun Modifier.neumorphic(
    style: NeumorphicStyle,
    backgroundColor: Color? = null
): Modifier = composed {
    val palette = LocalNeumorphicColors.current
    this.drawBehind {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@drawBehind

        when (style) {
            is NeumorphicStyle.Raised -> drawRaisedRoundRect(style, palette, backgroundColor)
            is NeumorphicStyle.Inset -> drawInsetRoundRect(style, palette)
            is NeumorphicStyle.CircleRaised -> drawRaisedCircle(style, palette, backgroundColor)
            is NeumorphicStyle.CircleInset -> drawInsetCircle(style, palette)
        }
    }
}

private fun DrawScope.drawRaisedRoundRect(
    style: NeumorphicStyle.Raised,
    palette: NeumorphicColors,
    backgroundColor: Color?
) {
    val radius = style.cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    val elevation = style.shadowElevation.toPx().coerceAtLeast(1f)
    val blur = (elevation * 1.4f).coerceAtLeast(1f)
    val rect = RectF(0f, 0f, size.width, size.height)
    val darkShadow = style.darkShadowColor ?: palette.darkShadow
    val lightShadow = style.lightShadowColor ?: palette.lightShadow

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val paint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }

        paint.color = darkShadow.copy(alpha = palette.darkShadowAlpha).toArgb()
        native.save()
        native.translate(elevation * 0.65f, elevation * 0.65f)
        native.drawRoundRect(rect, radius, radius, paint)
        native.restore()

        paint.color = lightShadow.copy(alpha = palette.lightShadowAlpha).toArgb()
        native.save()
        native.translate(-elevation * 0.5f, -elevation * 0.5f)
        native.drawRoundRect(rect, radius, radius, paint)
        native.restore()
    }

    val fillBrush = if (backgroundColor == null) {
        Brush.linearGradient(
            colors = listOf(palette.raisedTopLeft, palette.raisedBottomRight),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
    } else {
        Brush.linearGradient(colors = listOf(backgroundColor, backgroundColor))
    }

    drawRoundRect(
        brush = fillBrush,
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(radius, radius)
    )

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                palette.raisedHighlight.copy(alpha = if (palette.isDark) 0.45f else 0.85f),
                Color.Transparent,
                darkShadow.copy(alpha = if (palette.isDark) 0.45f else 0.35f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        topLeft = Offset(0.5f, 0.5f),
        size = Size((size.width - 1f).coerceAtLeast(0f), (size.height - 1f).coerceAtLeast(0f)),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawInsetRoundRect(
    style: NeumorphicStyle.Inset,
    palette: NeumorphicColors
) {
    val radius = style.cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    val depth = style.shadowElevation.toPx().coerceAtLeast(1f)
    val blur = (depth * 1.25f).coerceAtLeast(1f)
    val strokeW = (depth * 1.15f).coerceAtLeast(2f)
    val innerDark = style.lightShadowColor ?: palette.insetDarkShadow
    val innerLight = style.darkShadowColor ?: palette.insetLightRim

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(palette.insetTopLeft, palette.insetBottomRight),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(radius, radius)
    )

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val clipPath = AndroidPath().apply {
            addRoundRect(RectF(0f, 0f, size.width, size.height), radius, radius, AndroidPath.Direction.CW)
        }
        val paint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            this.style = android.graphics.Paint.Style.STROKE
            strokeWidth = strokeW
            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }

        native.save()
        native.clipPath(clipPath)

        val darkRect = RectF(
            -strokeW * 0.25f,
            -strokeW * 0.25f,
            size.width + strokeW * 0.9f,
            size.height + strokeW * 0.9f
        )
        paint.color = innerDark.copy(alpha = if (palette.isDark) 0.95f else 0.85f).toArgb()
        native.drawRoundRect(darkRect, radius, radius, paint)

        val lightRect = RectF(
            -strokeW * 0.9f,
            -strokeW * 0.9f,
            size.width + strokeW * 0.25f,
            size.height + strokeW * 0.25f
        )
        paint.color = innerLight.copy(alpha = if (palette.isDark) 0.65f else 0.92f).toArgb()
        native.drawRoundRect(lightRect, radius, radius, paint)

        native.restore()
    }

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                innerDark.copy(alpha = if (palette.isDark) 0.9f else 0.7f),
                Color.Transparent,
                innerLight.copy(alpha = if (palette.isDark) 0.55f else 0.9f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        topLeft = Offset(0.5f, 0.5f),
        size = Size((size.width - 1f).coerceAtLeast(0f), (size.height - 1f).coerceAtLeast(0f)),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawRaisedCircle(
    style: NeumorphicStyle.CircleRaised,
    palette: NeumorphicColors,
    backgroundColor: Color?
) {
    val radius = minOf(size.width, size.height) / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val elevation = style.shadowElevation.toPx().coerceAtLeast(1f)
    val blur = (elevation * 1.4f).coerceAtLeast(1f)
    val darkShadow = style.darkShadowColor ?: palette.darkShadow
    val lightShadow = style.lightShadowColor ?: palette.lightShadow

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val paint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }

        paint.color = darkShadow.copy(alpha = palette.darkShadowAlpha).toArgb()
        native.drawCircle(
            center.x + elevation * 0.6f,
            center.y + elevation * 0.6f,
            radius,
            paint
        )

        paint.color = lightShadow.copy(alpha = palette.lightShadowAlpha).toArgb()
        native.drawCircle(
            center.x - elevation * 0.45f,
            center.y - elevation * 0.45f,
            radius,
            paint
        )
    }

    val fillBrush = if (backgroundColor == null) {
        Brush.linearGradient(
            colors = listOf(palette.raisedTopLeft, palette.raisedBottomRight),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        )
    } else {
        Brush.linearGradient(colors = listOf(backgroundColor, backgroundColor))
    }

    drawCircle(brush = fillBrush, radius = radius, center = center)

    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                palette.raisedHighlight.copy(alpha = if (palette.isDark) 0.45f else 0.85f),
                Color.Transparent,
                darkShadow.copy(alpha = if (palette.isDark) 0.45f else 0.35f)
            ),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        ),
        radius = (radius - 0.5f).coerceAtLeast(0f),
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawInsetCircle(
    style: NeumorphicStyle.CircleInset,
    palette: NeumorphicColors
) {
    val radius = minOf(size.width, size.height) / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val depth = style.shadowElevation.toPx().coerceAtLeast(1f)
    val blur = (depth * 1.25f).coerceAtLeast(1f)
    val strokeW = (depth * 1.15f).coerceAtLeast(2f)
    val innerDark = style.lightShadowColor ?: palette.insetDarkShadow
    val innerLight = style.darkShadowColor ?: palette.insetLightRim

    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(palette.insetTopLeft, palette.insetBottomRight),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        ),
        radius = radius,
        center = center
    )

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val clipPath = AndroidPath().apply {
            addCircle(center.x, center.y, radius, AndroidPath.Direction.CW)
        }
        val paint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            this.style = android.graphics.Paint.Style.STROKE
            strokeWidth = strokeW
            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }

        native.save()
        native.clipPath(clipPath)

        paint.color = innerDark.copy(alpha = if (palette.isDark) 0.95f else 0.85f).toArgb()
        native.drawCircle(
            center.x + strokeW * 0.35f,
            center.y + strokeW * 0.35f,
            radius + strokeW * 0.25f,
            paint
        )

        paint.color = innerLight.copy(alpha = if (palette.isDark) 0.65f else 0.92f).toArgb()
        native.drawCircle(
            center.x - strokeW * 0.35f,
            center.y - strokeW * 0.35f,
            radius + strokeW * 0.25f,
            paint
        )

        native.restore()
    }

    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                innerDark.copy(alpha = if (palette.isDark) 0.9f else 0.7f),
                Color.Transparent,
                innerLight.copy(alpha = if (palette.isDark) 0.55f else 0.9f)
            ),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        ),
        radius = (radius - 0.5f).coerceAtLeast(0f),
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
}
