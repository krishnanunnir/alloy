package dev.vulcanlauncher.alloy.data

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.CalendarContract
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.Display
import dev.vulcanlauncher.alloy.formula.CalendarEventSnapshot
import dev.vulcanlauncher.alloy.formula.CalendarSupport
import dev.vulcanlauncher.alloy.formula.DEP_BLUETOOTH
import dev.vulcanlauncher.alloy.formula.DEP_CALENDAR
import dev.vulcanlauncher.alloy.formula.DEP_HEALTH
import dev.vulcanlauncher.alloy.formula.DEP_SYSTEM
import dev.vulcanlauncher.alloy.formula.DEP_USAGE
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.computeCounterHistory
import dev.vulcanlauncher.alloy.formula.wifiRssiToLevel
import dev.vulcanlauncher.alloy.formula.wifiRssiToPct
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Collects live offline device telemetry (clock, battery+history, RAM/storage+history, Material You
 * colors, alarm, optional calendar, optional media/notifications, and local counters/timers).
 */
object OfflineTelemetry {
    private val batteryHistory = ArrayDeque<Float>(16)
    private val ramHistory = ArrayDeque<Float>(16)
    private val historyLock = Any()
    private var lastSampleMin = -1L

    fun collect(
        context: Context,
        repo: WidgetRepository,
        network: NetworkDataStore,
        depFlags: Int = -1,
    ): FormulaContext {
        val app = context.applicationContext
        val nowMs = System.currentTimeMillis()
        fun needs(flag: Int): Boolean = depFlags < 0 || (depFlags and flag) != 0

        // Battery
        val bat = runCatching { app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        val level = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bat?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
        val batteryPct = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 85
        val status = bat?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING
        val full = status == BatteryManager.BATTERY_STATUS_FULL
        val plugged =
            when (bat?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                else -> "None"
            }
        val tempC = (bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 260) ?: 260) / 10f
        val volts = (bat?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4180) ?: 4180) / 1000f
        val bm = app.getSystemService(BatteryManager::class.java)
        val rawCurrentUa = runCatching { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE }.getOrDefault(Int.MIN_VALUE)
        // Reject unsupported sentinel (Int.MIN_VALUE / Int.MAX_VALUE); normalize µA vs mA safely.
        val currentMa =
            when {
                rawCurrentUa == Int.MIN_VALUE || rawCurrentUa == Int.MAX_VALUE -> 0
                kotlin.math.abs(rawCurrentUa) > 10_000 -> rawCurrentUa / 1000
                else -> rawCurrentUa
            }
        val watts = kotlin.math.abs(currentMa * volts / 1000f)
        val chargeEtaMin =
            if (charging && Build.VERSION.SDK_INT >= 28) {
                val ms = runCatching { bm?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
                if (ms > 0L) ((ms + 59_999L) / 60_000L).toInt().coerceIn(1, 1440) else 0
            } else {
                0
            }
        val batteryCycles =
            if (Build.VERSION.SDK_INT >= 34) {
                bat?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 } ?: -1
            } else {
                -1
            }
        val batteryHealth =
            when (bat?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
                BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
                BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                else -> ""
            }

        // RAM
        val am = app.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(mi) }
        val totalRam = mi.totalMem.coerceAtLeast(1L)
        val usedRam = (totalRam - mi.availMem).coerceIn(0L, totalRam)
        val ramPct = ((usedRam * 100.0) / totalRam).roundToInt().coerceIn(0, 100)
        val ramUsedGb = (usedRam / 1_073_741_824.0).toFloat()
        val ramTotalGb = (totalRam / 1_073_741_824.0).toFloat()

        // Rolling samples once per minute
        val curMin = nowMs / 60_000L
        synchronized(historyLock) {
            if (curMin != lastSampleMin) {
                lastSampleMin = curMin
                if (batteryHistory.size >= 16) batteryHistory.removeFirst()
                batteryHistory.addLast(batteryPct.toFloat())
                if (ramHistory.size >= 16) ramHistory.removeFirst()
                ramHistory.addLast(ramPct.toFloat())
            }
        }

        // Storage
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalSt = stat?.totalBytes?.coerceAtLeast(1L) ?: 1L
        val freeSt = stat?.availableBytes?.coerceIn(0L, totalSt) ?: 0L
        val stPct = (((totalSt - freeSt) * 100.0) / totalSt).roundToInt().coerceIn(0, 100)
        val stFreeGb = (freeSt / 1_000_000_000.0).toFloat()
        val stTotalGb = (totalSt / 1_000_000_000.0).toFloat()

        // Uptime
        val upSec = SystemClock.elapsedRealtime() / 1000L
        val uDays = upSec / 86_400L
        val uHours = (upSec % 86_400L) / 3600L
        val uMins = (upSec % 3600L) / 60L
        val uptime =
            when {
                uDays > 0 -> "${uDays}d ${uHours}h"
                uHours > 0 -> "${uHours}h ${uMins}m"
                else -> "${uMins}m"
            }

        // Device state & Material You tokens
        val darkMode = (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val nextAlarmMs = runCatching { app.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime ?: 0L }.getOrDefault(0L)
        val audio = app.getSystemService(AudioManager::class.java)
        val volPct =
            runCatching {
                val max = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                val cur = audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8
                ((cur * 100f) / max).roundToInt().coerceIn(0, 100)
            }.getOrDefault(50)
        val ringer =
            when (audio?.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "Silent"
                AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                else -> "Normal"
            }
        val brightPct =
            runCatching {
                val b = Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                ((b * 100f) / 255f).roundToInt().coerceIn(0, 100)
            }.getOrDefault(50)
        val cm = runCatching { app.getSystemService(ConnectivityManager::class.java) }.getOrNull()
        val activeCaps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
        val rawWifi = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val rawMobile = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        // When a VPN is active, activeNetwork carries TRANSPORT_VPN and may omit the underlying Wi-Fi/Cellular transport.
        val underlyingCaps =
            if (!rawWifi && !rawMobile && activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                runCatching {
                    @Suppress("DEPRECATION")
                    cm?.allNetworks?.firstNotNullOfOrNull { net ->
                        val c = cm.getNetworkCapabilities(net)
                        if (c != null && !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
                        ) {
                            c
                        } else {
                            null
                        }
                    }
                }.getOrNull()
            } else {
                null
            }
        val effectiveCaps = underlyingCaps ?: activeCaps
        val wifiConnected = rawWifi || underlyingCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val (accentHex, surfaceHex, onSurfaceHex, surfaceVarHex) = readMaterialYouPalette(app, darkMode)

        // Optional Calendar (only if permission already granted and needed)
        val (todayCount, events) = if (needs(DEP_CALENDAR)) readCalendarEvents(app, nowMs) else (0 to emptyList())

        // Counters & streaks
        val counters = repo.readCounters()
        val counterDays = repo.readCounterDays()
        val streaks = LinkedHashMap<String, Int>()
        val weeks = LinkedHashMap<String, List<Int>>()
        for ((k, dayMap) in counterDays) {
            val (s, w) = computeCounterHistory(dayMap, nowMs)
            streaks[k] = s
            weeks[k] = w
        }

        // Media & Notifications from optional NotificationListenerService
        val media = VulcanNotificationListener.latestMedia
        val notifs = VulcanNotificationListener.latestNotifications

        val airplane =
            runCatching { Settings.Global.getInt(app.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0 }.getOrDefault(false)
        val btOn =
            runCatching { Settings.Global.getInt(app.contentResolver, Settings.Global.BLUETOOTH_ON, 0) != 0 }.getOrDefault(false)
        val mobileConnected = rawMobile || underlyingCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val wifiRssi =
            if (wifiConnected && Build.VERSION.SDK_INT >= 29) {
                val capSig = runCatching { effectiveCaps?.signalStrength ?: NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED }.getOrDefault(NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED)
                if (capSig != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED && capSig in -126..0) {
                    capSig
                } else {
                    val infoRssi = runCatching { (effectiveCaps?.transportInfo as? WifiInfo)?.rssi }.getOrNull()
                    if (infoRssi != null && infoRssi in -126..0) infoRssi else Int.MIN_VALUE
                }
            } else {
                Int.MIN_VALUE
            }
        val wifiLevel = wifiRssiToLevel(wifiRssi)
        val wifiSignalPct = wifiRssiToPct(wifiRssi)
        val cellLevel =
            if (!airplane && Build.VERSION.SDK_INT >= 28) {
                runCatching {
                    val tm = app.getSystemService(TelephonyManager::class.java)
                    tm?.signalStrength?.level?.takeIf { it in 0..4 } ?: -1
                }.getOrDefault(-1)
            } else {
                -1
            }
        val prefs = repo.loadPrefs()

        // DND / interruption filter
        val (dndActive, dndMode) =
            runCatching {
                val nm = app.getSystemService(NotificationManager::class.java)
                when (nm?.currentInterruptionFilter) {
                    NotificationManager.INTERRUPTION_FILTER_ALL -> false to "Off"
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY -> true to "Priority"
                    NotificationManager.INTERRUPTION_FILTER_NONE -> true to "None"
                    NotificationManager.INTERRUPTION_FILTER_ALARMS -> true to "Alarms"
                    else -> false to "Off"
                }
            }.getOrDefault(false to "Off")

        // CPU cores
        val cpuCores = runCatching { Runtime.getRuntime().availableProcessors() }.getOrDefault(8)

        // Audio output device
        val audioOutput =
            runCatching {
                val devices = audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: emptyArray()
                when {
                    devices.any {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    } -> "Bluetooth"
                    devices.any { it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET } -> "USB"
                    devices.any { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES } -> "Headphones"
                    devices.any { it.type == AudioDeviceInfo.TYPE_HDMI } -> "HDMI"
                    else -> "Speaker"
                }
            }.getOrDefault("Speaker")

        // Display metrics
        val displayMetrics = app.resources.displayMetrics
        val displayWidthPx = displayMetrics.widthPixels
        val displayHeightPx = displayMetrics.heightPixels
        val displayDpi = displayMetrics.densityDpi
        val displayRefreshHz =
            runCatching {
                if (Build.VERSION.SDK_INT >= 30) {
                    val dm = app.getSystemService(DisplayManager::class.java)
                    dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f
                } else {
                    @Suppress("DEPRECATION")
                    val wm = app.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
                    @Suppress("DEPRECATION")
                    wm.defaultDisplay.refreshRate
                }
            }.getOrDefault(60f)

        // Battery discharge ETA (minutes remaining when discharging and unplugged)
        val batteryDischargeEtaMin =
            if (!charging && !full && plugged == "None" && currentMa < -20 && Build.VERSION.SDK_INT >= 26) {
                runCatching {
                    val chargeCounterUaH = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: Int.MIN_VALUE
                    if (chargeCounterUaH > 0) {
                        // chargeCounter is in µAh, currentMa is in mA (negative when discharging)
                        // remaining hours = chargeCounterUaH / 1000 / |currentMa|
                        val remainingHours = (chargeCounterUaH / 1000.0) / kotlin.math.abs(currentMa).toDouble()
                        (remainingHours * 60.0).toInt().coerceIn(1, 4320)
                    } else {
                        0
                    }
                }.getOrDefault(0)
            } else {
                0
            }

        // Scene snapshot with vars
        val sceneSnap = dev.vulcanlauncher.alloy.host.SceneBus.snapshot()
        val cachedApis = network.readAllCachedApis()
        val externalVars = repo.readExternalVars()

        return FormulaContext(
            nowMs = nowMs,
            batteryPct = batteryPct,
            batteryCharging = charging,
            batteryFull = full,
            batteryPlugged = plugged,
            batteryTempC = tempC,
            batteryVolts = volts,
            batteryCurrentMa = currentMa,
            batteryWatts = watts,
            batteryChargeEtaMin = chargeEtaMin,
            batteryDischargeEtaMin = batteryDischargeEtaMin,
            batteryCycles = batteryCycles,
            batteryHealth = batteryHealth,
            batteryHistory = synchronized(historyLock) { batteryHistory.toList() },
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            ramPct = ramPct,
            ramHistory = synchronized(historyLock) { ramHistory.toList() },
            storageFreeGb = stFreeGb,
            storageTotalGb = stTotalGb,
            storagePct = stPct,
            uptimeShort = uptime,
            cpuCores = cpuCores,
            deviceModel = Build.MODEL ?: "Android",
            androidRelease = Build.VERSION.RELEASE ?: "",
            darkMode = darkMode,
            dndActive = dndActive,
            dndMode = dndMode,
            audioOutput = audioOutput,
            displayWidthPx = displayWidthPx,
            displayHeightPx = displayHeightPx,
            displayDpi = displayDpi,
            displayRefreshHz = displayRefreshHz,
            nextAlarmMs = nextAlarmMs,
            mediaVolumePct = volPct,
            ringerMode = ringer,
            brightnessPct = brightPct,
            wifiConnected = wifiConnected,
            btEnabled = btOn,
            torchOn = TorchController.isOn(app),
            accentHex = accentHex,
            surfaceHex = surfaceHex,
            onSurfaceHex = onSurfaceHex,
            surfaceVariantHex = surfaceVarHex,
            mediaTitle = media.title,
            mediaArtist = media.artist,
            mediaAlbum = media.album,
            mediaPkg = media.pkg,
            mediaPlaying = media.playing,
            mediaCoverKey = if (VulcanNotificationListener.latestCoverBitmap != null) "media:cover" else "",
            mediaPosMs = media.currentPositionMs(SystemClock.elapsedRealtime()),
            mediaDurMs = media.durationMs,
            paletteColors = VulcanNotificationListener.latestPalette,
            notifCount = notifs.size,
            notifications = notifs,
            eventsTodayCount = todayCount,
            calendarEvents = events,
            counters = counters,
            counterStreaks = streaks,
            counterWeeks = weeks,
            timers = repo.readTimers(),
            weather = network.readCachedWeather(),
            airQuality = network.readCachedAirQuality(),
            location =
                dev.vulcanlauncher.alloy.formula.LocationSnapshot(
                    city = prefs.weatherCity,
                    lat = prefs.weatherLat,
                    lon = prefs.weatherLon,
                ),
            network =
                dev.vulcanlauncher.alloy.formula.NetworkSnapshot(
                    wifiConnected = wifiConnected,
                    wifiSignalPct = wifiSignalPct,
                    wifiLevel = wifiLevel,
                    wifiRssi = wifiRssi,
                    cellLevel = cellLevel,
                    mobileConnected = mobileConnected,
                    mobileType = if (wifiConnected) "WIFI" else if (mobileConnected) "CELL" else "NONE",
                    airplaneMode = airplane,
                    btEnabled = btOn,
                ),
            rssFeeds = network.readAllCachedRss(),
            jsonFeeds = network.readAllCachedJson(),
            apiFeeds = cachedApis.mapValues { it.value.first },
            apiUpdatedMs = cachedApis.mapValues { it.value.second },
            externalVars = externalVars,
            bluetoothDevices = if (needs(DEP_BLUETOOTH)) DeviceExtraTelemetry.collectBluetoothDevices(app) else emptyList(),
            screenTime = if (needs(DEP_USAGE)) DeviceExtraTelemetry.collectScreenTime(app, nowMs) else dev.vulcanlauncher.alloy.formula.ScreenTimeSnapshot(),
            health = if (needs(DEP_HEALTH)) DeviceExtraTelemetry.collectHealth(app, externalVars, nowMs) else dev.vulcanlauncher.alloy.formula.HealthSnapshot(),
            dataUsage = if (needs(DEP_SYSTEM)) DeviceExtraTelemetry.collectDataUsage(app, nowMs) else dev.vulcanlauncher.alloy.formula.DataUsageSnapshot(),
            ambientSensors = if (needs(DEP_SYSTEM)) DeviceExtraTelemetry.collectAmbientSensors(app, nowMs) else dev.vulcanlauncher.alloy.formula.AmbientSensorsSnapshot(),
            scene = sceneSnap,
            sceneVars = sceneSnap.vars,
        )
    }

    private fun readMaterialYouPalette(app: Context, dark: Boolean): List<String> {
        if (Build.VERSION.SDK_INT >= 31) {
            return runCatching {
                val accent = app.getColor(if (dark) android.R.color.system_accent1_300 else android.R.color.system_accent1_600)
                val surface = app.getColor(if (dark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50)
                val onSurf = app.getColor(if (dark) android.R.color.system_neutral1_100 else android.R.color.system_neutral1_900)
                val surfVar = app.getColor(if (dark) android.R.color.system_neutral2_800 else android.R.color.system_neutral2_100)
                listOf(
                    FormulaEngine.formatHexColor(accent),
                    FormulaEngine.formatHexColor(surface),
                    FormulaEngine.formatHexColor(onSurf),
                    FormulaEngine.formatHexColor(surfVar),
                )
            }.getOrElse { defaultPalette(dark) }
        }
        return defaultPalette(dark)
    }

    private fun defaultPalette(dark: Boolean): List<String> =
        if (dark) listOf("#F59247", "#1C1D20", "#F4F2EE", "#2A2C30")
        else listOf("#E8721C", "#F7F5F0", "#1A1B1D", "#EDEAE4")

    private fun readCalendarEvents(app: Context, nowMs: Long): Pair<Int, List<CalendarEventSnapshot>> {
        if (app.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return 0 to emptyList()
        }
        // Pad query bounds by 1 day on both sides because Android stores ALL_DAY events at UTC midnight.
        val uri =
            CalendarContract.Instances.CONTENT_URI.buildUpon()
                .also {
                    ContentUris.appendId(it, nowMs - 86_400_000L)
                    ContentUris.appendId(it, nowMs + 8 * 86_400_000L)
                }
                .build()
        val normalized = ArrayList<CalendarEventSnapshot>(16)
        runCatching {
            app.contentResolver
                .query(
                    uri,
                    arrayOf(
                        CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.END,
                        CalendarContract.Instances.ALL_DAY,
                        CalendarContract.Instances.EVENT_LOCATION,
                    ),
                    "${CalendarContract.Instances.VISIBLE}=1",
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC",
                )
                ?.use { c ->
                    while (c.moveToNext() && normalized.size < 64) {
                        val title = c.getString(0).orEmpty()
                        val begin = c.getLong(1)
                        val end = c.getLong(2)
                        val allDay = c.getInt(3) == 1
                        val loc = c.getString(4).orEmpty()
                        val ev = CalendarSupport.normalizeEvent(title, begin, end, allDay, loc, nowMs) ?: continue
                        normalized += ev
                    }
                }
        }
        normalized.sortWith(compareBy<CalendarEventSnapshot> { it.beginMs }.thenBy { it.endMs })
        val today = normalized.count { CalendarSupport.isEventToday(it, nowMs) }
        return today to normalized.take(6)
    }
}
