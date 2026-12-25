package com.eventos.banana.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// 1. SUNSET (Synthwave/Sunset - matches app icon)
private val SunsetScheme = darkColorScheme(
    primary = SunsetPrimary,
    onPrimary = Color.Black,
    primaryContainer = SunsetPrimaryDim,
    onPrimaryContainer = Color.Black,
    secondary = SunsetSecondary,
    onSecondary = Color.Black,
    tertiary = SunsetTertiary,
    background = SunsetBackground,
    surface = SunsetSurface,
    onBackground = SunsetOnBackground,
    onSurface = SunsetOnBackground,
    surfaceVariant = SunsetSurfaceVariant,
    onSurfaceVariant = SunsetOnSurfaceVariant,
    error = ErrorSoft
)

// 2. DARK (Pure OLED)
private val DarkScheme = darkColorScheme(
    primary = DarkGold,
    onPrimary = Color.Black,
    primaryContainer = DarkGold,
    onPrimaryContainer = Color.Black,
    secondary = DarkGold,
    onSecondary = Color.Black,
    tertiary = DarkGold,
    background = DarkBackground,
    surface = DarkSurface,
    onBackground = DarkOnBackground,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB0B0B0),
    error = ErrorSoft
)

// 3. LIGHT (Clean white with accessible sunset accents — WCAG AA+)
private val LightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = SunsetPrimaryDim,
    onPrimaryContainer = Color.Black,
    secondary = LightSecondary,
    onSecondary = Color.White,
    tertiary = LightTertiary,
    onTertiary = Color.White,
    background = Color.White,
    surface = Color.White,
    onBackground = LightOnBackground,
    onSurface = LightOnBackground,
    surfaceVariant = Color(0xFFE0E0E0),
    onSurfaceVariant = Color(0xFF666666),
    error = LightError,
    onError = Color.White
)

@Composable
fun PanoramasTheme(
    themeMode: String = "SUNSET",
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        "LIGHT" -> LightScheme
        "DARK" -> DarkScheme
        else -> SunsetScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PanoramasTypography,
        content = content
    )
}
