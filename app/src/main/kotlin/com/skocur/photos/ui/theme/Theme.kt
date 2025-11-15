package com.skocur.photos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BluePrimary,
    onPrimary = BlueOnPrimary,
    secondary = BlueSecondary,
    onSecondary = BlueOnSecondary,
    surface = Color(0xFFF7FBFF),
    onSurface = Color(0xFF0C1B2A),
    background = Color(0xFFF7FBFF),
    onBackground = Color(0xFF0C1B2A),
    surfaceVariant = BlueContainer,
    onSurfaceVariant = BlueOnContainer,
    outline = Color(0xFF90A4AE)
)

private val DarkColors = darkColorScheme(
    primary = BluePrimary,
    onPrimary = BlueOnPrimary,
    secondary = BlueSecondary,
    onSecondary = BlueOnSecondary,
    surface = Color(0xFF0C1B2A),
    onSurface = Color(0xFFE3F2FD),
    background = Color(0xFF0C1B2A),
    onBackground = Color(0xFFE3F2FD),
    surfaceVariant = Color(0xFF1B2C3D),
    onSurfaceVariant = Color(0xFFE3F2FD),
    outline = Color(0xFF5F7083)
)

@Composable
fun PhotosTheme(
    useDarkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = if (useDarkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = MaterialTheme.typography,
        content = content
    )
}
