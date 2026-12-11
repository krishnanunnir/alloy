package dev.vulcanlauncher.alloy.formula

import java.util.Calendar
import java.util.Locale

data class TimerSnapshot(
    val targetMs: Long = 0L,
    val remainingMs: Long = 0L,
    val running: Boolean = false,
)

data class CalendarEventSnapshot(
    val title: String,
    val beginMs: Long,
    val endMs: Long,
    val allDay: Boolean = false,
    val location: String = "",
)

data class NotifSnapshot(
    val pkg: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long = 0L,
)

data class ForecastDay(
    val dayName: String,
    val minC: Float,
    val maxC: Float,
    val weatherCode: Int,
    val condition: String,
    val icon: String,
    val rainPct: Int,
    val sunrise: String = "",
    val sunset: String = "",
)

data class ForecastHour(
    val hourLabel: String,
    val tempC: Float,
    val rainPct: Int,
    val weatherCode: Int,
    val icon: String,
)

data class WeatherSnapshot(
    val city: String = "",
    val tempC: Float = 22f,
    val feelsLikeC: Float = 22f,
    val weatherCode: Int = 0,
    val condition: String = "Clear",
    val icon: String = "sun",
    val humidityPct: Int = 50,
    val windKmh: Float = 8f,
    val uvIndex: Float = 3f,
    val rainPct: Int = 0,
    val isDay: Boolean = true,
    val sunrise: String = "06:15",
    val sunset: String = "18:30",
    val updatedMs: Long = 0L,
    val daily: List<ForecastDay> = emptyList(),
    val hourly: List<ForecastHour> = emptyList(),
)

data class RssEntry(
    val title: String,
    val description: String = "",
    val date: String = "",
    val link: String = "",
)

data class AirQualitySnapshot(
    val usAqi: Int = 0,
    val euAqi: Int = 0,
    val pm25: Float = 0f,
    val pm10: Float = 0f,
    val ozone: Float = 0f,
    val label: String = "Good",
    val updatedMs: Long = 0L,
)

data class LocationSnapshot(
    val city: String = "Bengaluru",
    val admin: String = "",
    val country: String = "",
    val lat: Double = 12.9716,
    val lon: Double = 77.5946,
)

data class NetworkSnapshot(
    val wifiConnected: Boolean = false,
    val wifiSsid: String = "",
    val wifiSignalPct: Int = 0,
    val mobileConnected: Boolean = false,
    val mobileType: String = "",
    val operatorName: String = "",
    val airplaneMode: Boolean = false,
    val btEnabled: Boolean = false,
)

data class BluetoothDeviceSnapshot(
    val name: String,
    val address: String = "",
    val batteryPct: Int = -1,
    val deviceType: String = "audio",
    val connected: Boolean = true,
)

data class AppUsageSnapshot(
    val pkg: String,
    val label: String,
    val minutesToday: Int,
    val pct: Int = 0,
)

data class ScreenTimeSnapshot(
    val totalMinutes: Int = 0,
    val pickups: Int = 0,
    val topApps: List<AppUsageSnapshot> = emptyList(),
)

data class HealthSnapshot(
    val stepsToday: Int = 0,
    val stepGoal: Int = 10_000,
    val heartRateBpm: Int = 0,
    val sleepMinutes: Int = 0,
    val activeCalories: Int = 0,
    val stepsWeek: List<Int> = emptyList(),
)

/**
 * Pure JVM snapshot of all offline telemetry, persistent local state, dynamic palette colors,
 * widget globals, and cached optional network data fed into [FormulaEngine].
 */
data class FormulaContext(
    val nowMs: Long = System.currentTimeMillis(),
    // Battery
    val batteryPct: Int = 85,
    val batteryCharging: Boolean = false,
    val batteryFull: Boolean = false,
    val batteryPlugged: String = "None",
    val batteryTempC: Float = 27.5f,
    val batteryVolts: Float = 4.18f,
    val batteryCurrentMa: Int = 0,
    val batteryWatts: Float = 0f,
    val batteryChargeEtaMin: Int = 0,
    val batteryHistory: List<Float> = listOf(92f, 90f, 89f, 87f, 86f, 85f),
    // System & Storage
    val ramUsedGb: Float = 4.2f,
    val ramTotalGb: Float = 8.0f,
    val ramPct: Int = 52,
    val ramHistory: List<Float> = listOf(48f, 51f, 55f, 50f, 53f, 52f),
    val storageFreeGb: Float = 48.0f,
    val storageTotalGb: Float = 128.0f,
    val storagePct: Int = 62,
    val uptimeShort: String = "14h 20m",
    val deviceModel: String = "Android",
    val androidRelease: String = "15",
    // Device & Material You
    val darkMode: Boolean = false,
    val nextAlarmMs: Long = 0L,
    val mediaVolumePct: Int = 60,
    val ringerMode: String = "Normal",
    val brightnessPct: Int = 50,
    val wifiConnected: Boolean = true,
    val btEnabled: Boolean = false,
    val torchOn: Boolean = false,
    val accentHex: String = "#E8721C",
    val surfaceHex: String = "#F7F5F0",
    val onSurfaceHex: String = "#1A1B1D",
    val surfaceVariantHex: String = "#EDEAE4",
    // Media & Palette
    val mediaTitle: String = "",
    val mediaArtist: String = "",
    val mediaAlbum: String = "",
    val mediaPkg: String = "",
    val mediaPlaying: Boolean = false,
    val mediaCoverKey: String = "",
    val mediaPosMs: Long = 0L,
    val mediaDurMs: Long = 0L,
    val paletteColors: Map<String, String> = emptyMap(),
    // Notifications
    val notifCount: Int = 0,
    val notifications: List<NotifSnapshot> = emptyList(),
    // Calendar
    val eventsTodayCount: Int = 0,
    val calendarEvents: List<CalendarEventSnapshot> = emptyList(),
    // Local persistent state
    val counters: Map<String, Int> = emptyMap(),
    val counterStreaks: Map<String, Int> = emptyMap(),
    val counterWeeks: Map<String, List<Int>> = emptyMap(),
    val timers: Map<String, TimerSnapshot> = emptyMap(),
    // Optional network caches
    val weather: WeatherSnapshot? = null,
    val airQuality: AirQualitySnapshot? = null,
    val location: LocationSnapshot = LocationSnapshot(),
    val network: NetworkSnapshot = NetworkSnapshot(),
    val rssFeeds: Map<String, List<RssEntry>> = emptyMap(),
    val jsonFeeds: Map<String, String> = emptyMap(),
    // Named 3rd-party API caches ("connId" -> raw JSON, "connId" -> updatedMs)
    val apiFeeds: Map<String, String> = emptyMap(),
    val apiUpdatedMs: Map<String, Long> = emptyMap(),
    // External automation variables (Tasker / MacroDroid / Termux via ACTION_SET_VAR: "$source:$key" -> value)
    val externalVars: Map<String, String> = emptyMap(),
    // Active widget / komponent globals
    val globals: Map<String, String> = emptyMap(),
    // KLWP Live Wallpaper runtime state (screen scroll, gyro tilt, unlock & global transitions)
    val isWallpaper: Boolean = false,
    val screenIndex: Int = 1,
    val screenCount: Int = 1,
    val scrollX: Float = 0.5f,
    val scrollY: Float = 0f,
    val gyroX: Float = 0f,
    val gyroY: Float = 0f,
    val unlockProgress: Float = 1f,
    val globalAnimProgress: Map<String, Float> = emptyMap(),
    val formulaAnimProgress: Map<String, Float> = emptyMap(),
    // Live audio FFT spectrum bins (0f..1f) for KLWP music visualizers & mi(fft, i) / mi(peak)
    val audioFft: List<Float> = emptyList(),
    // Connected Bluetooth accessories with battery levels ($bt(...)$ / bluetooth.devices)
    val bluetoothDevices: List<BluetoothDeviceSnapshot> = emptyList(),
    // Digital Wellbeing / UsageStats screen time ($ut(...)$ / usage.topApps)
    val screenTime: ScreenTimeSnapshot = ScreenTimeSnapshot(),
    // Offline step counter / Health Connect / Gadgetbridge activity ($hc(...)$ / health.steps_week)
    val health: HealthSnapshot = HealthSnapshot(),
)

/** Computes consecutive-day streak and 7-day intensity levels (0..3, oldest to today). */
fun computeCounterHistory(dailyCounts: Map<String, Int>, nowMs: Long): Pair<Int, List<Int>> {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    fun iso(c: Calendar) =
        String.format(
            Locale.US,
            "%04d-%02d-%02d",
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH),
        )
    val week = ArrayList<Int>(7)
    for (offset in 6 downTo 0) {
        val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
        val v = dailyCounts[iso(c)] ?: 0
        week += when {
            v <= 0 -> 0
            v == 1 -> 1
            v <= 3 -> 2
            else -> 3
        }
    }
    var streak = 0
    val cur = cal.clone() as Calendar
    if ((dailyCounts[iso(cur)] ?: 0) <= 0) cur.add(Calendar.DAY_OF_YEAR, -1)
    for (i in 0 until 365) {
        if ((dailyCounts[iso(cur)] ?: 0) > 0) {
            streak++
            cur.add(Calendar.DAY_OF_YEAR, -1)
        } else break
    }
    return streak to week
}

/** Maps Open-Meteo WMO weather interpretation codes to human labels and built-in icon keys. */
fun wmoWeatherInfo(code: Int, isDay: Boolean = true): Pair<String, String> =
    when (code) {
        0 -> "Clear" to if (isDay) "sun" else "moon"
        1 -> "Mostly clear" to if (isDay) "sun" else "moon"
        2 -> "Partly cloudy" to if (isDay) "partly_cloudy" else "cloud"
        3 -> "Overcast" to "cloud"
        45, 48 -> "Fog" to "cloud"
        51, 53, 55 -> "Drizzle" to "rain"
        56, 57 -> "Freezing drizzle" to "snow"
        61, 63, 65 -> "Rain" to "rain"
        66, 67 -> "Freezing rain" to "snow"
        71, 73, 75, 77 -> "Snow" to "snow"
        80, 81, 82 -> "Showers" to "rain"
        85, 86 -> "Snow showers" to "snow"
        95, 96, 99 -> "Thunderstorm" to "storm"
        else -> "Cloudy" to "cloud"
    }
