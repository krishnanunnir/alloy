package dev.vulcanlauncher.alloy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Full-Stage Snap Showcase daylight palette for Alloy
val AlloyCanvas = Color(0xFFF6F8FB)
val AlloyStageTop = Color(0xFFE8EEF7)
val AlloyStageMid = Color(0xFFF7F9FC)
val AlloyStageBot = Color(0xFFEDEFF4)
val AlloySurface = Color(0xFFFFFFFF)
val AlloySurfaceTint = Color(0xFFF2F4F8)
val AlloyWell = Color(0xFFE6E9F0)
val AlloyOutline = Color(0xFFDDE2EC)
val AlloyOutlineSoft = Color(0xFFE9EDF4)
val AlloyInk = Color(0xFF121417)
val AlloyInkMuted = Color(0xFF5A6270)
val AlloyCobalt = Color(0xFF2563EB)
val AlloyCobaltSoft = Color(0xFFEFF6FF)
val AlloyCobaltLine = Color(0xFF93C5FD)
val AlloyGreen = Color(0xFF16A34A)
val AlloyError = Color(0xFFDC2626)

private val AlloyLightScheme =
    lightColorScheme(
        primary = AlloyCobalt,
        onPrimary = Color.White,
        primaryContainer = AlloyCobaltSoft,
        onPrimaryContainer = Color(0xFF1E3A8A),
        secondary = AlloyInk,
        onSecondary = Color.White,
        secondaryContainer = AlloySurfaceTint,
        onSecondaryContainer = AlloyInk,
        background = AlloyCanvas,
        onBackground = AlloyInk,
        surface = AlloySurface,
        onSurface = AlloyInk,
        surfaceVariant = AlloySurfaceTint,
        onSurfaceVariant = AlloyInkMuted,
        outline = AlloyOutline,
        outlineVariant = AlloyOutlineSoft,
        error = AlloyError,
        onError = Color.White,
    )

@Composable
fun AlloyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AlloyLightScheme,
        content = content,
    )
}
