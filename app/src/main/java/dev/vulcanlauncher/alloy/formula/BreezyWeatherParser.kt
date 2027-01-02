package dev.vulcanlauncher.alloy.formula

import dev.vulcanlauncher.alloy.model.optFiniteDouble
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

data class BreezyWeatherResult(
    val weather: WeatherSnapshot,
    val airQuality: AirQualitySnapshot? = null,
)

/**
 * Pure-JVM parser for Breezy Weather / Gadgetbridge `ACTION_GENERIC_WEATHER` JSON broadcasts.
 *
 * Allows Alloy to receive rich local forecasts from Breezy Weather's 50+ providers while
 * remaining 100% `Offline-only` with zero network requests.
 */
object BreezyWeatherParser {
    private const val MAX_PAYLOAD_BYTES = 256 * 1024
    private const val MAX_EPOCH_SEC = 253_402_300_799L // 9999-12-31T23:59:59Z

    fun parse(rawJson: String?, nowMs: Long = System.currentTimeMillis()): BreezyWeatherResult? {
        if (rawJson.isNullOrBlank()) return null
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_PAYLOAD_BYTES) return null
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null

        val city = (if (root.has("location") && !root.isNull("location")) root.optString("location", "") else "").trim().take(48)
        val tempC = normalizeTempC(optFiniteDouble(root, "currentTemp", Double.NaN)) ?: return null
        val feelsC = normalizeTempC(optFiniteDouble(root, "feelsLikeTemp", Double.NaN)) ?: tempC
        val owmCode = root.optInt("currentConditionCode", 800)
        val wmoCode = owmCodeToWmo(owmCode)
        val tsSec = root.optLong("timestamp", 0L).takeIf { it in 1L..MAX_EPOCH_SEC } ?: (nowMs / 1000L)
        val sunriseSec = root.optLong("sunRise", 0L)
        val sunsetSec = root.optLong("sunSet", 0L)
        val isDay =
            if (sunriseSec > 0L && sunsetSec > sunriseSec) {
                tsSec in sunriseSec..sunsetSec
            } else {
                val hr = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
                hr in 6..18
            }
        val (defaultCond, icon) = wmoWeatherInfo(wmoCode, isDay)
        val cond = (if (root.has("currentCondition") && !root.isNull("currentCondition")) root.optString("currentCondition", "") else "")
            .trim().ifEmpty { defaultCond }.take(40)
        val humidity =
            (if (root.has("currentHumidity") && !root.isNull("currentHumidity")) root.optInt("currentHumidity", 50) else root.optInt("humidity", 50))
                .coerceIn(0, 100)
        val windKmh = optFiniteDouble(root, "windSpeed", 0.0).toFloat().coerceAtLeast(0f)
        val windDir = if (root.has("windDirection") && !root.isNull("windDirection")) root.optInt("windDirection", -1) else -1
        val pressure = if (root.has("pressure") && !root.isNull("pressure")) optFiniteDouble(root, "pressure", Double.NaN).toFloat() else Float.NaN
        val precip = if (root.has("precip") && !root.isNull("precip")) optFiniteDouble(root, "precip", 0.0).toFloat().coerceAtLeast(0f) else 0f
        val uv = optFiniteDouble(root, "uvIndex", 0.0).toFloat().coerceAtLeast(0f)
        val rainPct = root.optInt("precipProbability", 0).coerceIn(0, 100)
        val sunrise = formatEpochClock(sunriseSec, "06:15")
        val sunset = formatEpochClock(sunsetSec, "18:30")

        val todayMin = normalizeTempC(optFiniteDouble(root, "todayMinTemp", Double.NaN))
        val todayMax = normalizeTempC(optFiniteDouble(root, "todayMaxTemp", Double.NaN))
        val daily =
            if (todayMin != null || todayMax != null) {
                val todayRow =
                    ForecastDay(
                        dayName = "Today",
                        minC = todayMin ?: tempC,
                        maxC = todayMax ?: tempC,
                        weatherCode = wmoCode,
                        condition = cond,
                        icon = icon,
                        rainPct = rainPct,
                        sunrise = sunrise,
                        sunset = sunset,
                    )
                listOf(todayRow) + parseDailyForecasts(root.optJSONArray("forecasts"), nowMs, startDayOffset = 1)
            } else {
                parseDailyForecasts(root.optJSONArray("forecasts"), nowMs, startDayOffset = 0)
            }
        val hourly = parseHourlyForecasts(root.optJSONArray("hourly"), nowMs)

        val weather =
            WeatherSnapshot(
                city = city,
                tempC = tempC,
                feelsLikeC = feelsC,
                weatherCode = wmoCode,
                condition = cond,
                icon = icon,
                humidityPct = humidity,
                windKmh = windKmh,
                uvIndex = uv,
                rainPct = rainPct,
                isDay = isDay,
                sunrise = sunrise,
                sunset = sunset,
                pressureHpa = pressure,
                windDirDeg = windDir,
                precipMm = precip,
                updatedMs = nowMs,
                daily = daily,
                hourly = hourly,
            )

        val aqiObj = root.optJSONObject("airQuality")
        val aqiVal = aqiObj?.optInt("aqi", -1) ?: root.optInt("aqi", -1)
        val aqi =
            if (aqiVal > 0) {
                AirQualitySnapshot(
                    usAqi = aqiVal,
                    euAqi = aqiVal,
                    pm25 = aqiObj?.let { optFiniteDouble(it, "pm25", 0.0) }?.toFloat()?.coerceAtLeast(0f) ?: 0f,
                    pm10 = aqiObj?.let { optFiniteDouble(it, "pm10", 0.0) }?.toFloat()?.coerceAtLeast(0f) ?: 0f,
                    ozone = aqiObj?.let { optFiniteDouble(it, "o3", 0.0) }?.toFloat()?.coerceAtLeast(0f) ?: 0f,
                    label = aqiLabel(aqiVal),
                    updatedMs = nowMs,
                )
            } else {
                null
            }
        return BreezyWeatherResult(weather, aqi)
    }

    /** Gadgetbridge weather spec sends Kelvin (e.g., 298 K), while some variants send Celsius. */
    internal fun normalizeTempC(raw: Double): Float? {
        if (!raw.isFinite()) return null
        val c = if (raw > 170.0) raw - 273.15 else raw
        if (c < -95.0 || c > 70.0) return null
        return (c * 10.0).roundToInt() / 10f
    }

    /** Maps OpenWeatherMap condition codes (used by Gadgetbridge/Breezy) to WMO codes. */
    internal fun owmCodeToWmo(owm: Int): Int =
        when (owm) {
            in 200..232 -> 95 // Thunderstorm
            in 300..321 -> 53 // Drizzle
            in 500..504 -> 63 // Rain
            511 -> 66 // Freezing rain
            in 520..531 -> 81 // Rain showers
            in 600..622 -> 73 // Snow
            in 701..781 -> 45 // Fog / Mist / Haze
            800 -> 0 // Clear
            801 -> 1 // Few clouds
            802 -> 2 // Scattered clouds
            803, 804 -> 3 // Overcast / Broken clouds
            else -> 2
        }

    private fun parseDailyForecasts(arr: JSONArray?, nowMs: Long, startDayOffset: Int = 0): List<ForecastDay> {
        if (arr == null) return emptyList()
        val limit = minOf(arr.length(), 7 - startDayOffset).coerceAtLeast(0)
        val out = ArrayList<ForecastDay>(limit)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        for (i in 0 until limit) {
            val o = arr.optJSONObject(i) ?: continue
            val minC = normalizeTempC(optFiniteDouble(o, "minTemp", Double.NaN)) ?: continue
            val maxC = normalizeTempC(optFiniteDouble(o, "maxTemp", Double.NaN)) ?: minC
            val wmo = owmCodeToWmo(o.optInt("conditionCode", 800))
            val (cond, icon) = wmoWeatherInfo(wmo, isDay = true)
            val rain = o.optInt("precipProbability", 0).coerceIn(0, 100)
            val dayOffset = i + startDayOffset
            val cal = java.util.GregorianCalendar(java.util.TimeZone.getDefault(), Locale.US).apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val label = if (dayOffset == 0) "Today" else dayFmt.format(cal.time)
            out +=
                ForecastDay(
                    dayName = label,
                    minC = minC,
                    maxC = maxC,
                    weatherCode = wmo,
                    condition = cond,
                    icon = icon,
                    rainPct = rain,
                    sunrise = formatEpochClock(o.optLong("sunRise", 0L), ""),
                    sunset = formatEpochClock(o.optLong("sunSet", 0L), ""),
                )
        }
        return out
    }

    private fun parseHourlyForecasts(arr: JSONArray?, nowMs: Long): List<ForecastHour> {
        if (arr == null) return emptyList()
        val out = ArrayList<ForecastHour>(minOf(arr.length(), 12))
        val hrFmt = SimpleDateFormat("HH:00", Locale.US)
        for (i in 0 until minOf(arr.length(), 12)) {
            val o = arr.optJSONObject(i) ?: continue
            val tempC = normalizeTempC(optFiniteDouble(o, "temp", Double.NaN)) ?: continue
            val wmo = owmCodeToWmo(o.optInt("conditionCode", 800))
            val tsSec = o.optLong("timestamp", 0L)
            val ms = if (tsSec in 1L..MAX_EPOCH_SEC) tsSec * 1000L else nowMs + i * 3_600_000L
            val hr = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.HOUR_OF_DAY)
            val (_, icon) = wmoWeatherInfo(wmo, isDay = hr in 6..18)
            val rain = o.optInt("precipProbability", 0).coerceIn(0, 100)
            out +=
                ForecastHour(
                    hourLabel = hrFmt.format(Date(ms)),
                    tempC = tempC,
                    rainPct = rain,
                    weatherCode = wmo,
                    icon = icon,
                )
        }
        return out
    }

    private fun formatEpochClock(epochSec: Long, fallback: String): String {
        if (epochSec !in 1L..MAX_EPOCH_SEC) return fallback
        return SimpleDateFormat("HH:mm", Locale.US).format(Date(epochSec * 1000L))
    }

    private fun aqiLabel(aqi: Int): String =
        when {
            aqi <= 50 -> "Good"
            aqi <= 100 -> "Moderate"
            aqi <= 150 -> "Sensitive"
            aqi <= 200 -> "Unhealthy"
            aqi <= 300 -> "Very Unhealthy"
            else -> "Hazardous"
        }
}
