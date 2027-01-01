package com.gympr.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val GymprColorScheme = darkColorScheme(
    primary = AccentLime,
    onPrimary = Background,
    background = Background,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle
)

@Composable
fun GymprTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GymprColorScheme,
        typography = GymprTypography,
        content = content
    )
}
