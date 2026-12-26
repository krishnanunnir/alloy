package dev.vulcanlauncher.alloy.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

// The white system for browsing, Settings and trays. Light only.
val Ground = Color(0xFFFFFFFF)
val Ink = Color(0xFF17151A)
val Muted = Color(0xFF625E69)
val Line = Color(0xFFE4E1E8)
val Soft = Color(0xFFF1EFF4)
val Good = Color(0xFF1C7142)
val Bad = Color(0xFFB3261E)
val Dock = Color(0xFF141216)

/** ease-out-expo: every move in the app settles with this curve. */
val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** The current look's flat field color and the deep ink drawn on it. */
@Immutable
data class FieldColors(val field: Color, val ink: Color)

val LocalField = compositionLocalOf { FieldColors(Color(0xFFB9A4FF), Color(0xFF1D0B55)) }

/** Provides [field] and [ink], blending to new values over about 450 ms, with text following the ink. */
@Composable
fun ProvideField(field: Color, ink: Color, instant: Boolean = false, content: @Composable () -> Unit) {
    val spec = tween<Color>(if (instant) 0 else 450, easing = EaseOutExpo)
    val f by animateColorAsState(field, spec, label = "field")
    val i by animateColorAsState(ink, spec, label = "ink")
    CompositionLocalProvider(LocalField provides FieldColors(f, i), LocalContentColor provides i, content = content)
}

/** For white screens: the ground and Alloy's own ink. */
@Composable
fun ProvideWhite(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Ink, content = content)
}

private val AlloyLightScheme =
    lightColorScheme(
        primary = Ink,
        onPrimary = Ground,
        primaryContainer = Soft,
        onPrimaryContainer = Ink,
        secondary = Ink,
        onSecondary = Ground,
        secondaryContainer = Soft,
        onSecondaryContainer = Ink,
        background = Ground,
        onBackground = Ink,
        surface = Ground,
        onSurface = Ink,
        surfaceVariant = Soft,
        onSurfaceVariant = Muted,
        surfaceContainer = Ground,
        surfaceContainerLow = Ground,
        surfaceContainerHigh = Ground,
        surfaceContainerHighest = Soft,
        outline = Muted,
        outlineVariant = Line,
        error = Bad,
        onError = Ground,
    )

@Composable
fun AlloyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AlloyLightScheme, content = content)
}
