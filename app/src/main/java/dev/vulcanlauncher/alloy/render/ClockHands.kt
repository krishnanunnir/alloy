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
    val r = side * 0.46f
    val mul = widthMul.coerceIn(0.25f, 4f)
    fun len(pct: Float) = r * pct.coerceIn(10f, 100f) / 100f
    return ClockHandGeometry(
        hourLen = len(hourLenPct),
        minuteLen = len(minuteLenPct),
        secondLen = len(secondLenPct),
        secondTail = r * 0.18f,
        hourW = (side * 0.032f).coerceAtLeast(2.4f * dp) * mul,
        minuteW = (side * 0.020f).coerceAtLeast(1.6f * dp) * mul,
        secondW = (side * 0.011f).coerceAtLeast(1f * dp) * mul,
        dotR = (side * 0.036f).coerceAtLeast(2.8f * dp),
    )
}

/**
 * Uniform scale that fits hand geometry needing [neededW]x[neededH] px into a bitmap capped at [cap] px
 * per side, so a high-density or large clock's hand tip is scaled down about the pivot instead of
 * clipped. Returns 1f when the geometry already fits.
 */
internal fun clockHandBitmapFitScale(neededW: Int, neededH: Int, cap: Int = 512): Float =
    minOf(1f, cap / neededW.coerceAtLeast(1).toFloat(), cap / neededH.coerceAtLeast(1).toFloat())
