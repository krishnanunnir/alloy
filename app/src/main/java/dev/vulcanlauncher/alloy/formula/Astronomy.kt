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

    private val TIMEZONE_COORDS: Map<String, Pair<Double, Double>> =
        mapOf(
            "America/New_York" to (40.71 to -74.01),
            "America/Toronto" to (43.65 to -79.38),
            "America/Chicago" to (41.88 to -87.63),
            "America/Denver" to (39.74 to -104.99),
            "America/Phoenix" to (33.45 to -112.07),
            "America/Los_Angeles" to (34.05 to -118.24),
            "America/Vancouver" to (49.28 to -123.12),
            "America/Anchorage" to (61.22 to -149.90),
            "Pacific/Honolulu" to (21.31 to -157.86),
            "America/Mexico_City" to (19.43 to -99.13),
            "America/Bogota" to (4.71 to -74.07),
            "America/Lima" to (-12.05 to -77.04),
            "America/Guayaquil" to (-2.17 to -79.92),
            "America/La_Paz" to (-16.50 to -68.15),
            "America/Caracas" to (10.48 to -66.90),
            "America/Sao_Paulo" to (-23.55 to -46.63),
            "America/Argentina/Buenos_Aires" to (-34.60 to -58.38),
            "America/Montevideo" to (-34.90 to -56.16),
            "America/Santiago" to (-33.45 to -70.67),
            "Atlantic/Reykjavik" to (64.15 to -21.94),
            "Europe/London" to (51.51 to -0.13),
            "Europe/Dublin" to (53.35 to -6.26),
            "Europe/Lisbon" to (38.72 to -9.14),
            "Europe/Paris" to (48.86 to 2.35),
            "Europe/Berlin" to (52.52 to 13.41),
            "Europe/Amsterdam" to (52.37 to 4.90),
            "Europe/Madrid" to (40.42 to -3.70),
            "Europe/Rome" to (41.90 to 12.50),
            "Europe/Zurich" to (47.37 to 8.54),
            "Europe/Warsaw" to (52.23 to 21.01),
            "Europe/Oslo" to (59.91 to 10.75),
            "Europe/Stockholm" to (59.33 to 18.07),
            "Europe/Helsinki" to (60.17 to 24.94),
            "Europe/Bucharest" to (44.43 to 26.10),
            "Europe/Kyiv" to (50.45 to 30.52),
            "Europe/Athens" to (37.98 to 23.73),
            "Europe/Istanbul" to (41.01 to 28.98),
            "Europe/Moscow" to (55.76 to 37.62),
            "Africa/Casablanca" to (33.57 to -7.59),
            "Africa/Algiers" to (36.75 to 3.06),
            "Africa/Cairo" to (30.04 to 31.24),
            "Africa/Nairobi" to (-1.29 to 36.82),
            "Africa/Johannesburg" to (-26.20 to 28.05),
            "Africa/Lagos" to (6.52 to 3.38),
            "Asia/Riyadh" to (24.71 to 46.68),
            "Asia/Tehran" to (35.69 to 51.39),
            "Asia/Dubai" to (25.20 to 55.27),
            "Asia/Karachi" to (24.86 to 67.01),
            "Asia/Kolkata" to (22.57 to 82.50),
            "Asia/Calcutta" to (22.57 to 82.50),
            "Asia/Kathmandu" to (27.72 to 85.32),
            "Asia/Dhaka" to (23.81 to 90.41),
            "Asia/Yangon" to (16.87 to 96.20),
            "Asia/Bangkok" to (13.76 to 100.50),
            "Asia/Ho_Chi_Minh" to (10.82 to 106.63),
            "Asia/Kuala_Lumpur" to (3.14 to 101.69),
            "Asia/Singapore" to (1.35 to 103.82),
            "Asia/Jakarta" to (-6.21 to 106.85),
            "Asia/Manila" to (14.60 to 120.98),
            "Asia/Shanghai" to (31.23 to 121.47),
            "Asia/Hong_Kong" to (22.32 to 114.17),
            "Asia/Taipei" to (25.03 to 121.57),
            "Asia/Seoul" to (37.57 to 126.98),
            "Asia/Tokyo" to (35.68 to 139.65),
            "Australia/Perth" to (-31.95 to 115.86),
            "Australia/Sydney" to (-33.87 to 151.21),
            "Australia/Melbourne" to (-37.81 to 144.96),
            "Pacific/Guam" to (13.44 to 144.79),
            "Pacific/Auckland" to (-36.85 to 174.76),
            "Pacific/Fiji" to (-18.14 to 178.44),
            "Pacific/Apia" to (-13.83 to -171.76),
            "Pacific/Chatham" to (-43.95 to -176.55),
        )

    /**
     * Estimates reasonable local coordinates from [tz] when the user has not chosen a city yet,
     * so offline sunrise/sunset never falls back to another hemisphere or time zone.
     */
    fun estimateCoordsForTimeZone(tz: TimeZone = TimeZone.getDefault()): Pair<Double, Double> {
        TIMEZONE_COORDS[tz.id]?.let { return it }
        // Wrap UTC+13/+14 longitudes cleanly across the antimeridian into [-180, 180].
        val rawLon = (tz.rawOffset / 3_600_000.0) * 15.0
        val lon = ((rawLon + 180.0).mod(360.0)) - 180.0
        val id = tz.id
        val lat =
            when {
                id.startsWith("Europe/") -> 48.0
                id.startsWith("Australia/") -> -32.0
                id.startsWith("Antarctica/") -> -65.0
                id.startsWith("America/Argentina") || id.startsWith("America/Sao_Paulo") || id.startsWith("America/Santiago") ||
                    id.startsWith("America/Lima") || id.startsWith("America/La_Paz") || id.startsWith("America/Montevideo") ||
                    id.startsWith("America/Asuncion") -> -25.0
                id.startsWith("America/") -> 38.0
                id.startsWith("Asia/") -> 30.0
                id.startsWith("Africa/") -> 5.0
                id.startsWith("Pacific/") -> -15.0
                else -> 25.0
            }
        return lat to lon
    }

    fun compute(nowMs: Long, latDeg: Double, lonDeg: Double, tz: TimeZone = TimeZone.getDefault()): AstronomySnapshot {
        val (effectiveLat, effectiveLon) =
            if (latDeg.isFinite() && lonDeg.isFinite()) latDeg to lonDeg else estimateCoordsForTimeZone(tz)
        val cal = java.util.GregorianCalendar(tz, Locale.US).apply { timeInMillis = nowMs }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        // Use local noon's offset for the day's sunrise/sunset so DST transition days stay accurate.
        val noonCal = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        val dayTzOffsetHours = tz.getOffset(noonCal.timeInMillis) / 3_600_000.0
        val nowHourLocal = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0

        val riseResult = solarEventLocalHour(dayOfYear, effectiveLat, effectiveLon, dayTzOffsetHours, zenithDeg = 90.833, rising = true)
        val setResult = solarEventLocalHour(dayOfYear, effectiveLat, effectiveLon, dayTzOffsetHours, zenithDeg = 90.833, rising = false)
        val dawnResult = solarEventLocalHour(dayOfYear, effectiveLat, effectiveLon, dayTzOffsetHours, zenithDeg = 96.0, rising = true)
        val duskResult = solarEventLocalHour(dayOfYear, effectiveLat, effectiveLon, dayTzOffsetHours, zenithDeg = 96.0, rising = false)

        // Golden hour: sun crossing +6 deg elevation (zenith = 84 deg)
        val goldenAmResult = solarEventLocalHour(dayOfYear, effectiveLat, effectiveLon, dayTzOffsetHours, zenithDeg = 84.0, rising = true)
        val goldenPmResult = solarEventLocalHour(dayOfYear, effectiveLat, effectiveLon, dayTzOffsetHours, zenithDeg = 84.0, rising = false)

        val riseHr = riseResult.hour
        val setHr = setResult.hour
        val polarDay = riseResult.polarDay || setResult.polarDay
        val polarNight = riseResult.polarNight || setResult.polarNight

        val daylightSpan =
            when {
                polarDay -> 24.0
                polarNight -> 0.0
                riseHr != null && setHr != null -> if (setHr >= riseHr) setHr - riseHr else (setHr + 24.0) - riseHr
                else -> null
            }
        val daylightMins = if (daylightSpan != null) (daylightSpan * 60.0).roundToInt() else 720
        val isDay =
            when {
                polarDay -> true
                polarNight -> false
                riseHr != null && setHr != null ->
                    if (setHr >= riseHr) nowHourLocal in riseHr..setHr
                    else nowHourLocal >= riseHr || nowHourLocal <= setHr
                else -> cal.get(Calendar.HOUR_OF_DAY) in 6..18
            }

        // Daylight progress percentage (0 before sunrise, 100 after sunset), handling midnight wrap & polar extremes.
        val daylightPct =
            when {
                polarDay -> 100
                polarNight -> 0
                riseHr != null && daylightSpan != null && daylightSpan > 0.0 -> {
                    val sinceRise = ((nowHourLocal - riseHr) % 24.0 + 24.0) % 24.0
                    if (isDay) (sinceRise / daylightSpan * 100.0).roundToInt().coerceIn(0, 100)
                    else if (sinceRise > daylightSpan && sinceRise < daylightSpan + (24.0 - daylightSpan) * 0.5) 100
                    else 0
                }
                else -> if (isDay) 50 else 0
            }

        // NOAA solar position for current time
        val solarPos = computeSolarPosition(nowMs, effectiveLat, effectiveLon, tz)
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
        val northern = effectiveLat >= 0.0
        val season =
            when (month) {
                3, 4, 5 -> if (northern) "Spring" else "Autumn"
                6, 7, 8 -> if (northern) "Summer" else "Winter"
                9, 10, 11 -> if (northern) "Autumn" else "Spring"
                else -> if (northern) "Winter" else "Summer"
            }

        return AstronomySnapshot(
            sunrise = riseHr?.let(::formatHour) ?: "--:--",
            sunset = setHr?.let(::formatHour) ?: "--:--",
            dawn = dawnResult.hour?.let(::formatHour) ?: "--:--",
            dusk = duskResult.hour?.let(::formatHour) ?: "--:--",
            daylight = "${daylightMins / 60}h ${daylightMins % 60}m",
            isDay = isDay,
            moonPhaseName = phaseName,
            moonIllumPct = illumPct,
            moonAgeDays = ageDays,
            moonIcon = "moon",
            season = season,
            solarAltitudeDeg = solarAltitude,
            solarAzimuthDeg = solarAzimuth,
            solarNoon = solarNoonStr,
            goldenHourAm = (goldenAmResult.hour ?: riseHr)?.let(::formatHour) ?: "--:--",
            goldenHourPm = (goldenPmResult.hour ?: setHr)?.let(::formatHour) ?: "--:--",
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

    private data class SolarEventResult(val hour: Double? = null, val polarDay: Boolean = false, val polarNight: Boolean = false)

    /** Standard NOAA / USNO solar rise/set approximation in local hours (0..24), preserving polar day/night distinction. */
    private fun solarEventLocalHour(
        dayOfYear: Int,
        latDeg: Double,
        lonDeg: Double,
        tzOffsetHours: Double,
        zenithDeg: Double,
        rising: Boolean,
    ): SolarEventResult {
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
        if (cosH > 1.0) return SolarEventResult(polarNight = true)
        if (cosH < -1.0) return SolarEventResult(polarDay = true)
        val hDeg = if (rising) 360.0 - Math.toDegrees(acos(cosH)) else Math.toDegrees(acos(cosH))
        val h = hDeg / 15.0
        val localMean = h + ra - (0.06571 * t) - 6.622
        val ut = ((localMean - lngHour) % 24.0 + 24.0) % 24.0
        return SolarEventResult(hour = ((ut + tzOffsetHours) % 24.0 + 24.0) % 24.0)
    }

    private fun formatHour(hr: Double): String {
        val totalMin = (hr * 60.0).roundToInt().mod(1440)
        return String.format(Locale.US, "%02d:%02d", totalMin / 60, totalMin % 60)
    }
}
