package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.ThemeMode

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaEmerald,
    onPrimary = NovaDarkBackground,
    primaryContainer = NovaPrimaryNavy,
    onPrimaryContainer = NovaWhite,
    secondary = NovaEmeraldSoft,
    onSecondary = NovaDarkBackground,
    secondaryContainer = NovaDarkSurfaceElevated,
    onSecondaryContainer = NovaDarkTextPrimary,
    tertiary = NovaWarningAmber,
    background = NovaDarkBackground,
    onBackground = NovaDarkTextPrimary,
    surface = NovaDarkSurface,
    onSurface = NovaDarkTextPrimary,
    surfaceVariant = NovaDarkSurfaceElevated,
    onSurfaceVariant = NovaDarkTextSecondary,
    outline = NovaDarkBorder,
    error = NovaErrorRed,
    onError = NovaWhite
)

private val NovaLightColorScheme = lightColorScheme(
    primary = NovaPrimaryNavy,
    onPrimary = NovaWhite,
    primaryContainer = NovaEmerald,
    onPrimaryContainer = NovaDarkBackground,
    secondary = NovaEmeraldDark,
    onSecondary = NovaWhite,
    secondaryContainer = NovaLightSurfaceElevated,
    onSecondaryContainer = NovaLightTextPrimary,
    tertiary = NovaWarningAmber,
    background = NovaLightBackground,
    onBackground = NovaLightTextPrimary,
    surface = NovaLightSurface,
    onSurface = NovaLightTextPrimary,
    surfaceVariant = NovaLightSurfaceElevated,
    onSurfaceVariant = NovaLightTextSecondary,
    outline = NovaLightBorder,
    error = NovaErrorRed,
    onError = NovaWhite
)

val NovaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NovaTvTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) NovaDarkColorScheme else NovaLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NovaTypography,
        shapes = NovaShapes,
        content = content
    )
}
