package dev.vulcanlauncher.alloy.formula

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
    val solarAltitudeDeg: Float = 0f,
    val solarAzimuthDeg: Float = 0f,
    val solarNoon: String = "",
    val goldenHourAm: String = "",
    val goldenHourPm: String = "",
    val daylightPct: Int = 0,
    val daysToFullMoon: Float = 0f,
    val daysToNewMoon: Float = 0f,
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

        // Golden hour: sun crossing +6 deg elevation (zenith = 84 deg)
        val goldenAmHr = solarEventLocalHour(dayOfYear, latDeg, lonDeg, tzOffsetHours, zenithDeg = 84.0, rising = true)
        val goldenPmHr = solarEventLocalHour(dayOfYear, latDeg, lonDeg, tzOffsetHours, zenithDeg = 84.0, rising = false)

        val daylightSpan =
            if (riseHr != null && setHr != null) {
                if (setHr >= riseHr) setHr - riseHr else (setHr + 24.0) - riseHr
            } else {
                null
            }
        val daylightMins = if (daylightSpan != null) (daylightSpan * 60.0).roundToInt() else 720
        val isDay =
            if (riseHr != null && setHr != null) {
                if (setHr >= riseHr) nowHourLocal in riseHr..setHr
                else nowHourLocal >= riseHr || nowHourLocal <= setHr
            } else {
                cal.get(Calendar.HOUR_OF_DAY) in 6..18
            }

        // Daylight progress percentage (0 before sunrise, 100 after sunset), handling midnight wrap.
        val daylightPct =
            if (riseHr != null && daylightSpan != null && daylightSpan > 0.0) {
                val sinceRise = ((nowHourLocal - riseHr) % 24.0 + 24.0) % 24.0
                if (isDay) (sinceRise / daylightSpan * 100.0).roundToInt().coerceIn(0, 100)
                else if (sinceRise > daylightSpan && sinceRise < daylightSpan + (24.0 - daylightSpan) * 0.5) 100
                else 0
            } else {
                if (isDay) 50 else 0
            }

        // NOAA solar position for current time
        val solarPos = computeSolarPosition(nowMs, latDeg, lonDeg, tz)
        val solarAltitude = solarPos.altitudeDeg.toFloat()
        val solarAzimuth = solarPos.azimuthDeg.toFloat()
        val solarNoonStr = formatHour(solarPos.solarNoonLocalHour)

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

        // Days until next full moon and next new moon
        val daysToFull =
            if (phaseFrac <= 0.5) ((0.5 - phaseFrac) * SYNODIC_MONTH).toFloat()
            else ((1.0 - phaseFrac + 0.5) * SYNODIC_MONTH).toFloat()
        val daysToNew =
            if (phaseFrac <= 0.0) 0f
            else ((1.0 - phaseFrac) * SYNODIC_MONTH).toFloat()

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
            solarAltitudeDeg = solarAltitude,
            solarAzimuthDeg = solarAzimuth,
            solarNoon = solarNoonStr,
            goldenHourAm = formatHour(goldenAmHr ?: riseHr ?: 6.0),
            goldenHourPm = formatHour(goldenPmHr ?: setHr ?: 18.0),
            daylightPct = daylightPct,
            daysToFullMoon = daysToFull.coerceIn(0f, SYNODIC_MONTH.toFloat()),
            daysToNewMoon = daysToNew.coerceIn(0f, SYNODIC_MONTH.toFloat()),
        )
    }

    /** NOAA solar position algorithm — returns altitude, azimuth, and solar noon for the given instant. */
    private data class SolarPosition(val altitudeDeg: Double, val azimuthDeg: Double, val solarNoonLocalHour: Double)

    private fun computeSolarPosition(nowMs: Long, latDeg: Double, lonDeg: Double, tz: TimeZone): SolarPosition {
        // Julian day and century
        val jd = (nowMs / 86_400_000.0) + 2_440_587.5
        val t = (jd - 2_451_545.0) / 36_525.0

        // Geometric mean longitude of sun (deg)
        val l0 = ((280.46646 + t * (36_000.76983 + t * 0.0003032)) % 360.0 + 360.0) % 360.0
        // Geometric mean anomaly of sun (deg)
        val m = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        val mRad = Math.toRadians(m)
        // Eccentricity of earth orbit
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        // Sun equation of center
        val c =
            sin(mRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
                sin(2 * mRad) * (0.019993 - 0.000101 * t) +
                sin(3 * mRad) * 0.000289
        // Sun true longitude (deg)
        val trueLong = l0 + c
        // Sun apparent longitude (deg)
        val omega = 125.04 - 1934.136 * t
        val lambda = trueLong - 0.00569 - 0.00478 * sin(Math.toRadians(omega))
        val lambdaRad = Math.toRadians(lambda)
        // Mean obliquity of ecliptic (deg)
        val epsilon0 =
            23.0 + (26.0 + ((21.448 - t * (46.815 + t * (0.00059 - t * 0.001813)))) / 60.0) / 60.0
        // Obliquity correction (deg)
        val epsilon = epsilon0 + 0.00256 * cos(Math.toRadians(omega))
        val epsilonRad = Math.toRadians(epsilon)
        // Sun declination (deg)
        val declination = Math.toDegrees(asin(sin(epsilonRad) * sin(lambdaRad)))
        val declRad = Math.toRadians(declination)
        // Equation of time (minutes)
        val y = tan(epsilonRad / 2.0).let { it * it }
        val l0Rad = Math.toRadians(l0)
        val eqTime =
            4.0 * Math.toDegrees(
                y * sin(2 * l0Rad) - 2 * e * sin(mRad) + 4 * e * y * sin(mRad) * cos(2 * l0Rad) -
                    0.5 * y * y * sin(4 * l0Rad) - 1.25 * e * e * sin(2 * mRad),
            )

        val tzOffsetHours = tz.getOffset(nowMs) / 3_600_000.0
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val localMinutes =
            cal.get(Calendar.HOUR_OF_DAY) * 60.0 + cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60.0

        // True solar time (minutes)
        val timeOffset = eqTime + 4.0 * lonDeg - 60.0 * tzOffsetHours
        val tst = ((localMinutes + timeOffset) % 1440.0 + 1440.0) % 1440.0
        // Hour angle (deg)
        val ha = if (tst / 4.0 < 0.0) tst / 4.0 + 180.0 else tst / 4.0 - 180.0
        val haRad = Math.toRadians(ha)
        val latRad = Math.toRadians(latDeg)

        // Solar zenith angle (deg)
        val cosZenith =
            sin(latRad) * sin(declRad) + cos(latRad) * cos(declRad) * cos(haRad)
        val zenith = Math.toDegrees(acos(cosZenith.coerceIn(-1.0, 1.0)))
        // Solar altitude (deg): 90 - zenith
        val altitude = 90.0 - zenith

        // Solar azimuth (deg, clockwise from north)
        val cosAzimuth =
            (sin(latRad) * cos(Math.toRadians(zenith)) - sin(declRad)) /
                (cos(latRad) * sin(Math.toRadians(zenith))).let { if (kotlin.math.abs(it) < 1e-6) 1e-6 else it }
        val azimuthRaw = Math.toDegrees(acos(cosAzimuth.coerceIn(-1.0, 1.0)))
        val azimuth = if (ha > 0.0) (azimuthRaw + 180.0) % 360.0 else (540.0 - azimuthRaw) % 360.0

        // Solar noon local hour: when hour angle = 0
        val solarNoonMinutes = 720.0 - 4.0 * lonDeg - eqTime + tzOffsetHours * 60.0
        val solarNoonLocalHour = ((solarNoonMinutes / 60.0) % 24.0 + 24.0) % 24.0

        return SolarPosition(altitude, azimuth, solarNoonLocalHour)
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
