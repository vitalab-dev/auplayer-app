package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Dark theme tokens
val DarkBackgroundTop = Color(0xFF252A38)
val DarkBackgroundBottom = Color(0xFF1B1F2A)
val NeumorphicLightShadow = Color(0xFF33394B)
val NeumorphicDarkShadow = Color(0xFF12151D)
val NeumorphicRaisedTopLeft = Color(0xFF2B3142)
val NeumorphicRaisedBottomRight = Color(0xFF202533)
val NeumorphicRaisedHighlight = Color(0xFF3E465E)
val NeumorphicInsetTopLeft = Color(0xFF161A24)
val NeumorphicInsetBottomRight = Color(0xFF202534)
val NeumorphicInsetDarkShadow = Color(0xFF0C0F15)
val NeumorphicInsetLightRim = Color(0xFF3A4156)
val AccentOrange = Color(0xFFFF4B2B)
val AccentCoral = Color(0xFFFF7A45)
val MetallicWhiteStart = Color(0xFFFFFFFF)
val MetallicWhiteEnd = Color(0xFFD4D8E2)
val MetallicPressedStart = Color(0xFFDDE1EA)
val MetallicPressedEnd = Color(0xFFBFC5D4)
val TextPrimary = Color(0xFFF5F7FA)
val TextMuted = Color(0xFF8A92A8)
val SurfaceCard = Color(0xFF1E2330)
val SurfaceCardActive = Color(0xFF232938)

// Light theme tokens
val LightBackgroundTop = Color(0xFFECEFF6)
val LightBackgroundBottom = Color(0xFFDDE3EE)
val LightNeumorphicLightShadow = Color(0xFFFFFFFF)
val LightNeumorphicDarkShadow = Color(0xFFB1BBCF)
val LightNeumorphicRaisedTopLeft = Color(0xFFF5F7FC)
val LightNeumorphicRaisedBottomRight = Color(0xFFDBE1EE)
val LightNeumorphicRaisedHighlight = Color(0xFFFFFFFF)
val LightNeumorphicInsetTopLeft = Color(0xFFC8D0E1)
val LightNeumorphicInsetBottomRight = Color(0xFFE9EDF6)
val LightNeumorphicInsetDarkShadow = Color(0xFFA3AEC4)
val LightNeumorphicInsetLightRim = Color(0xFFFFFFFF)
val LightAccentOrange = Color(0xFFE84122)
val LightProgressEnd = Color(0xFFFFA57A)
val LightMetallicEnd = Color(0xFFDFE5F0)
val LightMetallicPressedStart = Color(0xFFD5DCE9)
val LightMetallicPressedEnd = Color(0xFFECEFF6)
val LightTextPrimary = Color(0xFF1D2330)
val LightTextMuted = Color(0xFF434D62)
val LightSurfaceCard = Color(0xFFE3E8F2)
val LightSurfaceDialog = Color(0xFFE8ECF4)
val LightTrackBackground = Color(0xFFC9D1E1)

@Immutable
data class NeumorphicColors(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val lightShadow: Color,
    val darkShadow: Color,
    val raisedTopLeft: Color,
    val raisedBottomRight: Color,
    val raisedHighlight: Color,
    val insetTopLeft: Color,
    val insetBottomRight: Color,
    val insetDarkShadow: Color,
    val insetLightRim: Color,
    val accent: Color,
    val accentSecondary: Color,
    val progressEnd: Color,
    val ctaStart: Color,
    val ctaEnd: Color,
    val ctaPressedStart: Color,
    val ctaPressedEnd: Color,
    val ctaIconInactive: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val surfaceCard: Color,
    val surfaceDialog: Color,
    val trackBackground: Color,
    val lightShadowAlpha: Float,
    val darkShadowAlpha: Float
)

val DarkNeumorphicColors = NeumorphicColors(
    isDark = true,
    backgroundTop = DarkBackgroundTop,
    backgroundBottom = DarkBackgroundBottom,
    lightShadow = NeumorphicLightShadow,
    darkShadow = NeumorphicDarkShadow,
    raisedTopLeft = NeumorphicRaisedTopLeft,
    raisedBottomRight = NeumorphicRaisedBottomRight,
    raisedHighlight = NeumorphicRaisedHighlight,
    insetTopLeft = NeumorphicInsetTopLeft,
    insetBottomRight = NeumorphicInsetBottomRight,
    insetDarkShadow = NeumorphicInsetDarkShadow,
    insetLightRim = NeumorphicInsetLightRim,
    accent = AccentOrange,
    accentSecondary = AccentCoral,
    progressEnd = Color.White,
    ctaStart = MetallicWhiteStart,
    ctaEnd = MetallicWhiteEnd,
    ctaPressedStart = MetallicPressedStart,
    ctaPressedEnd = MetallicPressedEnd,
    ctaIconInactive = DarkBackgroundBottom,
    textPrimary = TextPrimary,
    textMuted = TextMuted,
    surfaceCard = SurfaceCard,
    surfaceDialog = DarkBackgroundTop,
    trackBackground = NeumorphicInsetTopLeft,
    lightShadowAlpha = 0.65f,
    darkShadowAlpha = 0.85f
)

val LightNeumorphicColors = NeumorphicColors(
    isDark = false,
    backgroundTop = LightBackgroundTop,
    backgroundBottom = LightBackgroundBottom,
    lightShadow = LightNeumorphicLightShadow,
    darkShadow = LightNeumorphicDarkShadow,
    raisedTopLeft = LightNeumorphicRaisedTopLeft,
    raisedBottomRight = LightNeumorphicRaisedBottomRight,
    raisedHighlight = LightNeumorphicRaisedHighlight,
    insetTopLeft = LightNeumorphicInsetTopLeft,
    insetBottomRight = LightNeumorphicInsetBottomRight,
    insetDarkShadow = LightNeumorphicInsetDarkShadow,
    insetLightRim = LightNeumorphicInsetLightRim,
    accent = LightAccentOrange,
    accentSecondary = AccentCoral,
    progressEnd = LightProgressEnd,
    ctaStart = MetallicWhiteStart,
    ctaEnd = LightMetallicEnd,
    ctaPressedStart = LightMetallicPressedStart,
    ctaPressedEnd = LightMetallicPressedEnd,
    ctaIconInactive = DarkBackgroundTop,
    textPrimary = LightTextPrimary,
    textMuted = LightTextMuted,
    surfaceCard = LightSurfaceCard,
    surfaceDialog = LightSurfaceDialog,
    trackBackground = LightTrackBackground,
    lightShadowAlpha = 0.92f,
    darkShadowAlpha = 0.72f
)

enum class AppAccentColor(
    val label: String,
    val darkAccent: Color,
    val lightAccent: Color,
    val secondary: Color,
    val lightProgressEnd: Color
) {
    CORAL(
        label = "Коралл",
        darkAccent = Color(0xFFFF4B2B),
        lightAccent = Color(0xFFE84122),
        secondary = Color(0xFFFF7A45),
        lightProgressEnd = Color(0xFFFFA57A)
    ),
    AZURE(
        label = "Синий",
        darkAccent = Color(0xFF4C9AFF),
        lightAccent = Color(0xFF2563EB),
        secondary = Color(0xFF79B8FF),
        lightProgressEnd = Color(0xFF93C5FD)
    ),
    EMERALD(
        label = "Изумруд",
        darkAccent = Color(0xFF10B981),
        lightAccent = Color(0xFF059669),
        secondary = Color(0xFF34D399),
        lightProgressEnd = Color(0xFF6EE7B7)
    ),
    VIOLET(
        label = "Фиолет",
        darkAccent = Color(0xFFB36BFF),
        lightAccent = Color(0xFF7C3AED),
        secondary = Color(0xFFC992FF),
        lightProgressEnd = Color(0xFFD8B4FE)
    ),
    AMBER(
        label = "Янтарь",
        darkAccent = Color(0xFFF59E0B),
        lightAccent = Color(0xFFD97706),
        secondary = Color(0xFFFBBF24),
        lightProgressEnd = Color(0xFFFDE68A)
    )
}

fun NeumorphicColors.withAccent(accentColor: AppAccentColor): NeumorphicColors {
    return copy(
        accent = if (isDark) accentColor.darkAccent else accentColor.lightAccent,
        accentSecondary = accentColor.secondary,
        progressEnd = if (isDark) Color.White else accentColor.lightProgressEnd
    )
}

fun NeumorphicColors.withCustomAccent(rawAccent: Color): NeumorphicColors {
    val hsv = FloatArray(3)
    val argb = android.graphics.Color.rgb(
        (rawAccent.red * 255f).toInt().coerceIn(0, 255),
        (rawAccent.green * 255f).toInt().coerceIn(0, 255),
        (rawAccent.blue * 255f).toInt().coerceIn(0, 255)
    )
    android.graphics.Color.colorToHSV(argb, hsv)
    val hue = hsv[0]
    val baseSat = hsv[1].coerceIn(0.48f, 0.88f)

    val primaryHsv = if (isDark) {
        floatArrayOf(hue, baseSat.coerceIn(0.55f, 0.86f), hsv[2].coerceIn(0.84f, 0.98f))
    } else {
        floatArrayOf(hue, baseSat.coerceIn(0.62f, 0.90f), hsv[2].coerceIn(0.56f, 0.78f))
    }
    val secondaryHsv = floatArrayOf(
        (hue + 14f) % 360f,
        (primaryHsv[1] * 0.82f).coerceIn(0.40f, 0.85f),
        if (isDark) 0.98f else 0.84f
    )
    val lightEndHsv = floatArrayOf(
        hue,
        (primaryHsv[1] * 0.48f).coerceIn(0.28f, 0.60f),
        0.97f
    )

    val primaryColor = Color(android.graphics.Color.HSVToColor(primaryHsv))
    val secondaryColor = Color(android.graphics.Color.HSVToColor(secondaryHsv))
    val lightEndColor = Color(android.graphics.Color.HSVToColor(lightEndHsv))

    return copy(
        accent = primaryColor,
        accentSecondary = secondaryColor,
        progressEnd = if (isDark) Color.White else lightEndColor
    )
}


