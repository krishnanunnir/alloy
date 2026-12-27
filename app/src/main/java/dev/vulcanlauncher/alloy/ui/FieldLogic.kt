package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.model.ThemeCodec
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The flat color a screen takes from a look ([field]) and the deep ink drawn on it ([ink]), as ARGB ints. */
internal data class Field(val field: Int, val ink: Int)

/** Hand-picked fields for the palettes in the approved mock; every other palette is derived by [fieldFromLead]. */
private val PALETTE_FIELDS = mapOf(
    "Candy Shop" to Field(0xFFFF9CC4.toInt(), 0xFF3B0F2C.toInt()),
    "Sakura" to Field(0xFFFFC9BC.toInt(), 0xFF4A1A26.toInt()),
    "Desert" to Field(0xFFF0A96B.toInt(), 0xFF3D1A0B.toInt()),
    "Lagoon" to Field(0xFF4CD3C4.toInt(), 0xFF03302F.toInt()),
    "Graphite" to Field(0xFFC9D1D9.toInt(), 0xFF161C22.toInt()),
    "Sunny Side" to Field(0xFFFFC93C.toInt(), 0xFF3A2100.toInt()),
    "Arcade" to Field(0xFFB9A4FF.toInt(), 0xFF1D0B55.toInt()),
    "Monsoon" to Field(0xFF9CC3CC.toInt(), 0xFF0E2C38.toInt()),
    "Dusk" to Field(0xFFFF9D80.toInt(), 0xFF41142F.toInt()),
    "Coast" to Field(0xFF8FC4EE.toInt(), 0xFF0C2A45.toInt()),
)

/** Lead color for names Alloy does not know (App colors, a palette from a newer version). */
private const val FALLBACK_LEAD = 0xFF7660B0.toInt()

internal fun fieldOf(palette: String?): Field {
    PALETTE_FIELDS[palette]?.let { return enforce(it) }
    val lead = palette?.let { ThemeCodec.palettes[it]?.firstOrNull() }?.let(::parseHex) ?: FALLBACK_LEAD
    return fieldFromLead(lead)
}

/** A light, saturated tone of [lead] for the field and the same hue, very dark, for the ink; contrast enforced. */
internal fun fieldFromLead(lead: Int): Field {
    val (h, s, _) = toHsl(lead)
    val grey = s < 0.12f
    val field = fromHsl(h, if (grey) s else s.coerceIn(0.62f, 0.92f), 0.76f)
    val ink = fromHsl(h, if (grey) s else min(s, 0.7f), 0.13f)
    return enforce(Field(field, ink))
}

/** Darken the ink, then lighten the field, until ink on field reads at 7:1 (which also gives field on ink 7:1). */
private fun enforce(f: Field): Field {
    var (fh, fs, fl) = toHsl(f.field)
    var (ih, isat, il) = toHsl(f.ink)
    var field = f.field
    var ink = f.ink
    while (contrast(ink, field) < 7.0 && (il > 0.02f || fl < 0.97f)) {
        if (il > 0.02f) il -= 0.01f else fl += 0.01f
        ink = fromHsl(ih, isat, il)
        field = fromHsl(fh, fs, fl)
    }
    return Field(field, ink)
}

internal fun contrast(a: Int, b: Int): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

private fun luminance(c: Int): Double {
    fun ch(v: Int): Double = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    return 0.2126 * ch((c shr 16) and 255) + 0.7152 * ch((c shr 8) and 255) + 0.0722 * ch(c and 255)
}

/** Whether the status bar needs dark icons on this field. */
internal fun isLight(c: Int): Boolean = luminance(c) > 0.18

private fun parseHex(s: String): Int? = s.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { (0xFF000000 or it).toInt() }

private fun toHsl(c: Int): Triple<Float, Float, Float> {
    val r = ((c shr 16) and 255) / 255f
    val g = ((c shr 8) and 255) / 255f
    val b = (c and 255) / 255f
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val l = (mx + mn) / 2f
    if (mx == mn) return Triple(0f, 0f, l)
    val d = mx - mn
    val s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
    val h = when (mx) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f))
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    return Triple(h, s, l)
}

private fun fromHsl(h: Float, s: Float, l: Float): Int {
    val ll = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * ll - 1f)) * s.coerceIn(0f, 1f)
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = ll - c / 2f
    val (r, g, b) = when ((h / 60f).toInt().coerceIn(0, 5)) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

/** What the person's wallpaper is right now, as far as Alloy can tell. */
internal enum class WallNow { STILL, LIVE, PICTURE, OTHER }

/**
 * The dock's fitted font scale on a narrow screen: the text stops growing so nothing is cut off.
 * [maxWidthDp] is the available width in dp, [fontScale] is the system font scale.
 * Narrow widths (< 156dp) can never produce a negative or zero font scale.
 */
internal fun dockFitFontScale(maxWidthDp: Float, fontScale: Float, tight: Boolean): Float {
    if (!tight) return fontScale
    val fit = (maxWidthDp - 156f) / 152f
    // The system font scale can go below 0.5; coerceIn throws IllegalArgumentException when
    // min > max, so the floor never exceeds the system scale.
    val minScale = minOf(0.5f, fontScale)
    return fit.coerceIn(minScale, fontScale)
}

/** The one line on Colors that says exactly what a palette change touches. */
internal fun colorsLine(wall: WallNow, clockPlaced: Boolean, playerPlaced: Boolean): String {
    val follow = listOfNotNull("clock".takeIf { clockPlaced }, "music player".takeIf { playerPlaced })
    val followPart = when (follow.size) {
        0 -> ""
        1 -> ", and the look's ${follow[0]}"
        else -> ", and the look's ${follow[0]} and ${follow[1]}"
    }
    val others = if (follow.isEmpty()) "Widgets keep" else "Other widgets keep"
    return when (wall) {
        WallNow.STILL -> if (follow.isEmpty()) "Changes your wallpaper and icons. $others their own colors."
        else "Changes your wallpaper, icons$followPart. $others their own colors."
        WallNow.LIVE, WallNow.PICTURE -> {
            val what = if (wall == WallNow.LIVE) "This live wallpaper" else "Your picture wallpaper"
            val keep = if (follow.isEmpty()) "$what and the widgets keep" else "$what and other widgets keep"
            "Changes your icons$followPart. $keep their own colors."
        }
        WallNow.OTHER -> {
            val keep = if (follow.isEmpty()) "Your wallpaper and the widgets keep" else "Your wallpaper and other widgets keep"
            "Changes your icons$followPart. $keep their own colors."
        }
    }
}
