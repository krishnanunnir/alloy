package dev.vulcanlauncher.alloy.formula

import dev.vulcanlauncher.alloy.model.ShaderRuntimeInputs
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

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
    val pressureHpa: Float = Float.NaN,
    val windDirDeg: Int = -1,
    val precipMm: Float = 0f,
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
    val wifiLevel: Int = -1,
    val wifiRssi: Int = Int.MIN_VALUE,
    val cellLevel: Int = -1,
    val mobileConnected: Boolean = false,
    val mobileType: String = "",
    val operatorName: String = "",
    val airplaneMode: Boolean = false,
    val btEnabled: Boolean = false,
)

data class DataUsageSnapshot(
    val mobileTodayBytes: Long = -1L,
    val mobileMonthBytes: Long = -1L,
    val wifiTodayBytes: Long = -1L,
    val wifiMonthBytes: Long = -1L,
    val source: String = "boot",
)

data class AmbientSensorsSnapshot(
    val lux: Float = Float.NaN,
    val pressureHpa: Float = Float.NaN,
    val altitudeM: Float = Float.NaN,
)

/** Shared in-process scene state connecting Alloy widgets, live wallpaper, and StandBy. */
data class SceneSnapshot(
    val lastTapMs: Long = 0L,
    val tapWidgetId: Int = -1,
    val tapX: Float = Float.NaN,
    val tapY: Float = Float.NaN,
    val audioLevel: Float = 0f,
    val wallPrimaryHex: String = "",
    val wallSecondaryHex: String = "",
    val wallTertiaryHex: String = "",
    val accentHex: String = "",
    val wallpaperActive: Boolean = false,
    val lastEvent: String = "",
    val lastEventPayload: String = "",
    val lastEventMs: Long = 0L,
    val vars: Map<String, String> = emptyMap(),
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
    val batteryDischargeEtaMin: Int = 0,
    val batteryCycles: Int = -1,
    val batteryHealth: String = "",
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
    val cpuCores: Int = 8,
    val deviceModel: String = "Android",
    val androidRelease: String = "15",
    // Device & Material You
    val darkMode: Boolean = false,
    val dndActive: Boolean = false,
    val dndMode: String = "Off",
    val audioOutput: String = "Speaker",
    val displayWidthPx: Int = 1080,
    val displayHeightPx: Int = 2340,
    val displayDpi: Int = 420,
    val displayRefreshHz: Float = 60f,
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
    // Mobile & Wi-Fi data usage ($ts(...)$)
    val dataUsage: DataUsageSnapshot = DataUsageSnapshot(),
    // On-demand ambient light & barometric pressure sensors ($si(lux|pressure|altitude)$)
    val ambientSensors: AmbientSensorsSnapshot = AmbientSensorsSnapshot(),
    // Shared cross-surface scene bus state ($sc(...)$) and persistent scene variables ($sv(...)$)
    val scene: SceneSnapshot = SceneSnapshot(),
    val sceneVars: Map<String, String> = emptyMap(),
    // Live GPU shader inputs (time, tilt, touch, audio, day phase) supplied by Wallpaper/StandBy hosts
    val shaderInputs: ShaderRuntimeInputs? = null,
)

/**
 * Fills the live data a widget preview would otherwise show as "--" or "Offline" (weather, air quality,
 * music, sample API feeds) with plausible sample values. Previews only; widgets on Home keep real data.
 */
fun FormulaContext.withPreviewSamples(): FormulaContext {
    val hours = (0 until 24).map { i ->
        val t = 18f + 7f * kotlin.math.sin((i - 3) / 24.0 * 2 * Math.PI).toFloat()
        ForecastHour(String.format(Locale.US, "%02d", (i + 9) % 24), t, if (i in 7..9) 40 else 5, if (i in 7..9) 61 else 1, if (i in 7..9) "rain" else "sun")
    }
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").mapIndexed { i, d ->
        ForecastDay(d, 14f + i % 3, 23f + i % 4, if (i == 2) 61 else 1, if (i == 2) "Rain" else "Clear", if (i == 2) "rain" else "sun", if (i == 2) 60 else 5, "06:12", "18:34")
    }
    val commitWeeks = (0 until 26).joinToString(",", "[", "]") { w -> (0 until 7).joinToString(",", "{\"days\":[", "]}") { d -> ((w * 7 + d * 3) % 9 / 2).toString() } }
    val sampleApis =
        mapOf(
            "github" to """{"full_name":"krishnanunnir/vulcan-launcher","stargazers_count":1248,"forks_count":94,"open_issues_count":7,"language":"Kotlin"}""",
            "commits" to commitWeeks,
            "hn" to """{"items":[{"title":"Show HN: Alloy, native Android widgets from HTML","points":1420,"domain":"vulcanlauncher.dev"},{"title":"Designing a Skia renderer without a WebView","points":618,"domain":"skia.org"},{"title":"Why offline-first launchers win","points":392,"domain":"github.com"}]}""",
        )
    return copy(
        weather = weather ?: WeatherSnapshot(city = location.city, tempC = 24f, feelsLikeC = 25f, weatherCode = 1, condition = "Clear", icon = "sun", daily = days, hourly = hours),
        airQuality = airQuality ?: AirQualitySnapshot(usAqi = 42, euAqi = 28, pm25 = 9f, pm10 = 18f, ozone = 60f, label = "Good"),
        mediaTitle = mediaTitle.ifEmpty { "Golden Hour" },
        mediaArtist = mediaArtist.ifEmpty { "The Foundry" },
        mediaPlaying = mediaPlaying || mediaTitle.isEmpty(),
        mediaPosMs = if (mediaTitle.isEmpty()) 84_000L else mediaPosMs,
        mediaDurMs = if (mediaTitle.isEmpty()) 212_000L else mediaDurMs,
        apiFeeds = sampleApis + apiFeeds,
    )
}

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

/** Maps Wi-Fi RSSI in dBm to a 0..4 signal bar level (AOSP standard thresholds). */
fun wifiRssiToLevel(rssi: Int): Int =
    when {
        rssi <= -127 || rssi > 0 -> -1
        rssi >= -55 -> 4
        rssi >= -66 -> 3
        rssi >= -77 -> 2
        rssi >= -88 -> 1
        else -> 0
    }

/** Maps Wi-Fi RSSI in dBm to a 0..100 percentage (-100 dBm -> 0%, -50 dBm -> 100%). */
fun wifiRssiToPct(rssi: Int): Int =
    if (rssi <= -127 || rssi > 0) 0
    else kotlin.math.floor(((rssi + 100) * 100.0 / 50.0) + 0.5).toInt().coerceIn(0, 100)

/** Standard ISA barometric altitude in meters from sea-level standard pressure (1013.25 hPa). */
fun pressureToAltitudeMeters(pressureHpa: Float, seaLevelHpa: Float = 1013.25f): Float =
    if (!pressureHpa.isFinite() || pressureHpa <= 0f || !seaLevelHpa.isFinite() || seaLevelHpa <= 0f) {
        Float.NaN
    } else {
        (44330.0 * (1.0 - Math.pow((pressureHpa / seaLevelHpa).toDouble(), 1.0 / 5.255))).toFloat()
    }

/**
 * Android stores an all-day calendar instance as UTC midnights, so west of UTC it would start and end hours early
 * (in Chicago a Dec 30 all-day event ended at 18:00 on Dec 30). Moves [utcMs] to local midnight of the same date.
 */
fun allDayUtcToLocal(utcMs: Long, tz: TimeZone = TimeZone.getDefault()): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMs }
    return Calendar.getInstance(tz).apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
    }.timeInMillis
}

/**
 * What `ci(start)` shows for an all-day event: "All day" when it is on today, else "Tomorrow" or the weekday
 * (the calendar reads a week ahead), so a later event never reads as today's.
 */
fun allDayStartLabel(
    beginMs: Long,
    nowMs: Long,
    tz: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    fun midnight(ms: Long) = Calendar.getInstance(tz).apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    // Rounded, so a 23 or 25 hour day around a clock change still counts as one day.
    val days = ((midnight(beginMs) - midnight(nowMs)) / 86_400_000.0).roundToLong()
    return when {
        days <= 0L -> "All day"
        days == 1L -> "Tomorrow"
        else -> SimpleDateFormat("EEE", locale).apply { timeZone = tz }.format(Date(beginMs))
    }
}
