package dev.vulcanlauncher.alloy.render

/**
 * Analog clock hand geometry, shared by baked hands, the live AnalogClock hand bitmaps and the
 * web twin (core.js `clockHandGeometry`). [side] and [dp] are in the caller's pixel units.
 */
internal data class ClockHandGeometry(
    val hourLen: Float,
    val minuteLen: Float,
    val secondLen: Float,
    val secondTail: Float,
    val hourW: Float,
    val minuteW: Float,
    val secondW: Float,
    val dotR: Float,
)

internal fun clockHandGeometry(
    side: Float,
    dp: Float,
    widthMul: Float = 1f,
    hourLenPct: Float = 52f,
    minuteLenPct: Float = 76f,
    secondLenPct: Float = 80f,
): ClockHandGeometry {
    val safeSide = if (side.isFinite()) side.coerceAtLeast(0f) else 0f
    val safeDp = if (dp.isFinite()) dp.coerceAtLeast(0f) else 1f
    val r = safeSide * 0.46f
    val mul = if (widthMul.isFinite()) widthMul.coerceIn(0.25f, 4f) else 1f
    fun len(pct: Float, fallback: Float) = r * (if (pct.isFinite()) pct.coerceIn(10f, 100f) else fallback) / 100f
    return ClockHandGeometry(
        hourLen = len(hourLenPct, 52f),
        minuteLen = len(minuteLenPct, 76f),
        secondLen = len(secondLenPct, 80f),
        secondTail = r * 0.18f,
        hourW = (safeSide * 0.032f).coerceAtLeast(2.4f * safeDp) * mul,
        minuteW = (safeSide * 0.020f).coerceAtLeast(1.6f * safeDp) * mul,
        secondW = (safeSide * 0.011f).coerceAtLeast(1f * safeDp) * mul,
        dotR = (safeSide * 0.036f).coerceAtLeast(2.8f * safeDp),
    )
}

/**
 * Uniform scale that fits hand geometry needing [neededW]x[neededH] px into a bitmap capped at [cap] px
 * per side, so a high-density or large clock's hand tip is scaled down about the pivot instead of
 * clipped. Returns 1f when the geometry already fits.
 */
internal fun clockHandBitmapFitScale(neededW: Int, neededH: Int, cap: Int = 512): Float =
    minOf(1f, cap / neededW.coerceAtLeast(1).toFloat(), cap / neededH.coerceAtLeast(1).toFloat())
