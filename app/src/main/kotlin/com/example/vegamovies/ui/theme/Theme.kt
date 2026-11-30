package com.example.vegamovies.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VegaDarkColorScheme =
  darkColorScheme(
    primary = VegaBlue,
    onPrimary = Color.White,
    primaryContainer = VegaSurfaceHighlight,
    onPrimaryContainer = VegaTextPrimary,
    secondary = VegaCyan,
    onSecondary = Color.Black,
    secondaryContainer = VegaSurfaceElevated,
    onSecondaryContainer = VegaTextPrimary,
    tertiary = VegaGold,
    onTertiary = Color.Black,
    background = VegaBg,
    onBackground = VegaTextPrimary,
    surface = VegaSurface,
    onSurface = VegaTextPrimary,
    surfaceVariant = VegaSurfaceElevated,
    onSurfaceVariant = VegaTextSecondary,
    outline = VegaOutline,
    error = VegaRed,
    onError = Color.White,
  )

@Composable
fun VegaMoviesTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = VegaDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
