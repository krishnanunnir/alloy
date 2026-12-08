package dev.vulcanlauncher.vidgets.formula

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/** Pure-JVM offline solar & lunar calculations matching KWGT's `$ai(...)$` namespace (zero network needed). */
data class AstronomySnapshot(
    val sunrise: String,
    val sunset: String,
    val dawn: String,
    val dusk: String,
    val daylight: String,
    val isDay: Boolean,
    val moonPhaseName: String,
    val moonIllumPct: Int,
    val moonAgeDays: Float,
    val moonIcon: String,
    val season: String,
)

object AstronomyCalculator {
    private const val SYNODIC_MONTH = 29.53058867

    fun compute(nowMs: Long, latDeg: Double, lonDeg: Double, tz: TimeZone = TimeZone.getDefault()): AstronomySnapshot {
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val tzOffsetHours = tz.getOffset(nowMs) / 3_600_000.0
        val nowHourLocal = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0

        val riseHr = solarEventLocalHour(dayOfYear, latDeg, lonDeg, tzOffsetHours, zenithDeg = 90.833, rising = true)
        val setHr = solarEventLocalHour(dayOfYear, latDeg, lonDeg, tzOffsetHours, zenithDeg = 90.833, rising = false)
        val dawnHr = solarEventLocalHour(dayOfYear, latDeg, lonDeg, tzOffsetHours, zenithDeg = 96.0, rising = true)
        val duskHr = solarEventLocalHour(dayOfYear, latDeg, lonDeg, tzOffsetHours, zenithDeg = 96.0, rising = false)

        val daylightMins =
            if (riseHr != null && setHr != null) ((setHr - riseHr).coerceAtLeast(0.0) * 60.0).roundToInt() else 720
        val isDay = if (riseHr != null && setHr != null) nowHourLocal in riseHr..setHr else cal.get(Calendar.HOUR_OF_DAY) in 6..18

        // Lunar age from known New Moon reference epoch: 2000-01-06 18:14 UTC (JD 2451550.26)
        val daysSinceRef = (nowMs / 86_400_000.0) - 10962.7597
        val phaseFrac = ((daysSinceRef % SYNODIC_MONTH) + SYNODIC_MONTH) % SYNODIC_MONTH / SYNODIC_MONTH
        val ageDays = (phaseFrac * SYNODIC_MONTH).toFloat()
        val illumPct = (((1.0 - cos(phaseFrac * 2.0 * Math.PI)) * 0.5) * 100.0).roundToInt().coerceIn(0, 100)
        val phaseName =
            when {
                phaseFrac < 0.03 || phaseFrac >= 0.97 -> "New Moon"
                phaseFrac < 0.22 -> "Waxing Crescent"
                phaseFrac < 0.28 -> "First Quarter"
                phaseFrac < 0.47 -> "Waxing Gibbous"
                phaseFrac < 0.53 -> "Full Moon"
                phaseFrac < 0.72 -> "Waning Gibbous"
                phaseFrac < 0.78 -> "Last Quarter"
                else -> "Waning Crescent"
            }
        val month = cal.get(Calendar.MONTH) + 1
        val northern = latDeg >= 0.0
        val season =
            when (month) {
                3, 4, 5 -> if (northern) "Spring" else "Autumn"
                6, 7, 8 -> if (northern) "Summer" else "Winter"
                9, 10, 11 -> if (northern) "Autumn" else "Spring"
                else -> if (northern) "Winter" else "Summer"
            }

        return AstronomySnapshot(
            sunrise = formatHour(riseHr ?: 6.0),
            sunset = formatHour(setHr ?: 18.0),
            dawn = formatHour(dawnHr ?: 5.5),
            dusk = formatHour(duskHr ?: 18.5),
            daylight = "${daylightMins / 60}h ${daylightMins % 60}m",
            isDay = isDay,
            moonPhaseName = phaseName,
            moonIllumPct = illumPct,
            moonAgeDays = ageDays,
            moonIcon = if (phaseFrac in 0.45..0.55) "sun" else "moon",
            season = season,
        )
    }

    /** Standard NOAA / USNO solar rise/set approximation in local hours (0..24). */
    private fun solarEventLocalHour(
        dayOfYear: Int,
        latDeg: Double,
        lonDeg: Double,
        tzOffsetHours: Double,
        zenithDeg: Double,
        rising: Boolean,
    ): Double? {
        val lngHour = lonDeg / 15.0
        val t = dayOfYear + ((if (rising) 6.0 else 18.0) - lngHour) / 24.0
        val m = (0.9856 * t) - 3.289
        var l = m + (1.916 * sin(Math.toRadians(m))) + (0.020 * sin(Math.toRadians(2 * m))) + 282.634
        l = ((l % 360.0) + 360.0) % 360.0
        var ra = Math.toDegrees(atan2(0.91764 * sin(Math.toRadians(l)), cos(Math.toRadians(l))))
        ra = ((ra % 360.0) + 360.0) % 360.0
        val lQuad = floor(l / 90.0) * 90.0
        val raQuad = floor(ra / 90.0) * 90.0
        ra = (ra + (lQuad - raQuad)) / 15.0
        val sinDec = 0.39782 * sin(Math.toRadians(l))
        val cosDec = cos(asin(sinDec.coerceIn(-1.0, 1.0)))
        val cosH = (cos(Math.toRadians(zenithDeg)) - (sinDec * sin(Math.toRadians(latDeg)))) /
            (cosDec * cos(Math.toRadians(latDeg))).let { if (kotlin.math.abs(it) < 1e-6) 1e-6 else it }
        if (cosH > 1.0 || cosH < -1.0) return null
        val hDeg = if (rising) 360.0 - Math.toDegrees(acos(cosH)) else Math.toDegrees(acos(cosH))
        val h = hDeg / 15.0
        val localMean = h + ra - (0.06571 * t) - 6.622
        val ut = ((localMean - lngHour) % 24.0 + 24.0) % 24.0
        return ((ut + tzOffsetHours) % 24.0 + 24.0) % 24.0
    }

    private fun formatHour(hr: Double): String {
        val totalMin = (hr * 60.0).roundToInt().mod(1440)
        return String.format(Locale.US, "%02d:%02d", totalMin / 60, totalMin % 60)
    }
}
