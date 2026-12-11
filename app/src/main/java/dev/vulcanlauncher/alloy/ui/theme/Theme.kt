package dev.vulcanlauncher.alloy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Ingot Foundry palette for Alloy: bone paper, matte card hairlines, slag ink, and foundry copper
val AlloyCanvas = Color(0xFFF5EFE4)
val AlloyStageTop = Color(0xFFF0E6D5)
val AlloyStageMid = Color(0xFFFAF6EE)
val AlloyStageBot = Color(0xFFEBE2D1)
val AlloySurface = Color(0xFFFCF9F2)
val AlloySurfaceTint = Color(0xFFEFE8DA)
val AlloyWell = Color(0xFFE5DBC9)
val AlloyOutline = Color(0xFFDDD2C0)
val AlloyOutlineSoft = Color(0xFFEBE3D4)
val AlloyInk = Color(0xFF1D1814)
val AlloyInkMuted = Color(0xFF655A4E)
val AlloyCopper = Color(0xFFB8501A)
val AlloyCopperSoft = Color(0xFFFBF0E6)
val AlloyCopperLine = Color(0xFFE0A47A)
val AlloyAmber = Color(0xFFF0A030)
val AlloySlag = Color(0xFF2A211B)
val AlloyGreen = Color(0xFF2F7D4F)
val AlloyError = Color(0xFFC4321D)

private val AlloyLightScheme =
    lightColorScheme(
        primary = AlloyCopper,
        onPrimary = Color(0xFFFFF3E2),
        primaryContainer = AlloyCopperSoft,
        onPrimaryContainer = Color(0xFF6B2A0C),
        secondary = AlloyInk,
        onSecondary = Color(0xFFF5EFE4),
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
