package com.inventsolutions.audiobox.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AudioBoxColorScheme = darkColorScheme(
    primary = Emerald,
    onPrimary = Background,
    secondary = EmeraldDark,
    background = Background,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = DividerColor
)

@Composable
fun AudioBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AudioBoxColorScheme,
        content = content
    )
}
