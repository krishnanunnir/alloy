package dev.vulcanlauncher.widgets.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val VulcanOrange = Color(0xFFE8721C)
val VulcanInk = Color(0xFF1A1B1D)
val VulcanInkMuted = Color(0xFF62666D)
val VulcanBg = Color(0xFFFFFFFF)
val VulcanStage = Color(0xFFF4F2EE)
val VulcanSurface = Color(0xFFEDEAE4)
val VulcanOutline = Color(0xFFDCD8D0)

private val VulcanLightScheme =
    lightColorScheme(
        primary = VulcanOrange,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE6D4),
        onPrimaryContainer = Color(0xFF4A1D00),
        secondary = VulcanInk,
        onSecondary = Color.White,
        secondaryContainer = VulcanSurface,
        onSecondaryContainer = VulcanInk,
        background = VulcanBg,
        onBackground = VulcanInk,
        surface = VulcanBg,
        onSurface = VulcanInk,
        surfaceVariant = VulcanStage,
        onSurfaceVariant = VulcanInkMuted,
        outline = VulcanOutline,
        outlineVariant = Color(0xFFE6E2DA),
        error = Color(0xFFB3261E),
        onError = Color.White,
    )

@Composable
fun VulcanWidgetsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VulcanLightScheme,
        content = content,
    )
}
