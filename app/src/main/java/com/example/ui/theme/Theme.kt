package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class AppThemeMode(val label: String) {
    DARK("Тёмная"),
    LIGHT("Светлая"),
    SYSTEM("Системная")
}

private val NeumorphicDarkColorScheme = darkColorScheme(
    primary = AccentOrange,
    onPrimary = Color.White,
    secondary = AccentCoral,
    background = DarkBackgroundBottom,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCardActive,
    onSurfaceVariant = TextMuted
)

private val NeumorphicLightColorScheme = lightColorScheme(
    primary = LightAccentOrange,
    onPrimary = Color.White,
    secondary = AccentCoral,
    background = LightBackgroundBottom,
    onBackground = LightTextPrimary,
    surface = LightSurfaceCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceDialog,
    onSurfaceVariant = LightTextMuted
)

val LocalNeumorphicColors = staticCompositionLocalOf { DarkNeumorphicColors }
val LocalHapticsEnabled = compositionLocalOf { true }

object NeumorphicTheme {
    val colors: NeumorphicColors
        @Composable
        get() = LocalNeumorphicColors.current
}

@Composable
fun MyApplicationTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentColor: AppAccentColor = AppAccentColor.CORAL,
    dynamicAccentColor: Color? = null,
    hapticsEnabled: Boolean = true,
    darkTheme: Boolean = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    },
    content: @Composable () -> Unit
) {
    val baseNeumorphic = if (darkTheme) DarkNeumorphicColors else LightNeumorphicColors
    val targetNeumorphic = if (dynamicAccentColor != null) {
        baseNeumorphic.withCustomAccent(dynamicAccentColor)
    } else {
        baseNeumorphic.withAccent(accentColor)
    }

    val animatedAccent by animateColorAsState(
        targetValue = targetNeumorphic.accent,
        animationSpec = tween(durationMillis = 420),
        label = "accent_transition"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = targetNeumorphic.accentSecondary,
        animationSpec = tween(durationMillis = 420),
        label = "accent_secondary_transition"
    )
    val animatedProgressEnd by animateColorAsState(
        targetValue = targetNeumorphic.progressEnd,
        animationSpec = tween(durationMillis = 420),
        label = "progress_end_transition"
    )

    val neumorphicColors = targetNeumorphic.copy(
        accent = animatedAccent,
        accentSecondary = animatedSecondary,
        progressEnd = animatedProgressEnd
    )

    val baseMaterial = if (darkTheme) NeumorphicDarkColorScheme else NeumorphicLightColorScheme
    val materialColorScheme = baseMaterial.copy(
        primary = neumorphicColors.accent,
        secondary = neumorphicColors.accentSecondary
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalNeumorphicColors provides neumorphicColors,
        LocalHapticsEnabled provides hapticsEnabled
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = Typography,
            content = content
        )
    }
}
