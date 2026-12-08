package dev.vulcanlauncher.vidgets.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Full-Stage Snap Showcase daylight palette for Vidgets
val VidgetsCanvas = Color(0xFFF6F8FB)
val VidgetsStageTop = Color(0xFFE8EEF7)
val VidgetsStageMid = Color(0xFFF7F9FC)
val VidgetsStageBot = Color(0xFFEDEFF4)
val VidgetsSurface = Color(0xFFFFFFFF)
val VidgetsSurfaceTint = Color(0xFFF2F4F8)
val VidgetsWell = Color(0xFFE6E9F0)
val VidgetsOutline = Color(0xFFDDE2EC)
val VidgetsOutlineSoft = Color(0xFFE9EDF4)
val VidgetsInk = Color(0xFF121417)
val VidgetsInkMuted = Color(0xFF5A6270)
val VidgetsCobalt = Color(0xFF2563EB)
val VidgetsCobaltSoft = Color(0xFFEFF6FF)
val VidgetsCobaltLine = Color(0xFF93C5FD)
val VidgetsGreen = Color(0xFF16A34A)
val VidgetsError = Color(0xFFDC2626)

private val VidgetsLightScheme =
    lightColorScheme(
        primary = VidgetsCobalt,
        onPrimary = Color.White,
        primaryContainer = VidgetsCobaltSoft,
        onPrimaryContainer = Color(0xFF1E3A8A),
        secondary = VidgetsInk,
        onSecondary = Color.White,
        secondaryContainer = VidgetsSurfaceTint,
        onSecondaryContainer = VidgetsInk,
        background = VidgetsCanvas,
        onBackground = VidgetsInk,
        surface = VidgetsSurface,
        onSurface = VidgetsInk,
        surfaceVariant = VidgetsSurfaceTint,
        onSurfaceVariant = VidgetsInkMuted,
        outline = VidgetsOutline,
        outlineVariant = VidgetsOutlineSoft,
        error = VidgetsError,
        onError = Color.White,
    )

@Composable
fun VidgetsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VidgetsLightScheme,
        content = content,
    )
}
