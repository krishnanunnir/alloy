package dev.vulcanlauncher.vidgets.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Process
import dev.vulcanlauncher.vidgets.formula.AppUsageSnapshot
import dev.vulcanlauncher.vidgets.formula.BluetoothDeviceSnapshot
import dev.vulcanlauncher.vidgets.formula.HealthSnapshot
import dev.vulcanlauncher.vidgets.formula.ScreenTimeSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Privacy-first, zero-GMS collectors for optional on-device telemetry:
 * - Connected Bluetooth accessory batteries (earbuds, watches, headphones)
 * - Digital Wellbeing / UsageStats screen time & pickups
 * - Offline hardware step counter + Tasker/Gadgetbridge health metrics
 */
object DeviceExtraTelemetry {
    private const val HEALTH_PREFS = "vidgets_health"
    private const val USAGE_CACHE_MS = 60_000L

    private val liveBtBatteries = ConcurrentHashMap<String, Int>()
    private val liveBtNames = ConcurrentHashMap<String, String>()
    private val liveBtTypes = ConcurrentHashMap<String, String>()

    @Volatile private var cachedUsage = ScreenTimeSnapshot()
    @Volatile private var lastUsageQueryMs = 0L

    @Volatile private var stepSensorRegistered = false

    // ----- Permissions checks (safe across API 26..36) -----

    fun hasBluetoothPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31) {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode =
            if (Build.VERSION.SDK_INT >= 29) {
                appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasActivityRecognition(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 29) {
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    // ----- Bluetooth Accessory Battery -----

    @SuppressLint("MissingPermission")
    fun onBluetoothBatteryBroadcast(context: Context, intent: Intent) {
        if (!hasBluetoothPermission(context)) return
        val device: BluetoothDevice? =
            if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
        val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
        val addr = device?.address ?: return
        val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "BT Device"
        if (level in 0..100) {
            liveBtBatteries[addr] = level
            liveBtNames[addr] = name
            liveBtTypes[addr] = classifyBluetoothDevice(device, name)
        } else {
            liveBtBatteries.remove(addr)
        }
    }

    @SuppressLint("MissingPermission")
    fun collectBluetoothDevices(context: Context): List<BluetoothDeviceSnapshot> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val bm = context.getSystemService(BluetoothManager::class.java) ?: return emptyList()
        val adapter = bm.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()

        val out = ArrayList<BluetoothDeviceSnapshot>(6)
        val seen = HashSet<String>()
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        for (dev in bonded) {
            val addr = dev.address ?: continue
            val isConnected = queryIsConnected(dev)
            val bat = queryBatteryLevel(dev).takeIf { it in 0..100 } ?: liveBtBatteries[addr] ?: -1
            if (!isConnected && bat < 0) continue
            val name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: liveBtNames[addr] ?: "BT Device"
            val type = classifyBluetoothDevice(dev, name)
            seen += addr
            out += BluetoothDeviceSnapshot(name = name.take(32), address = addr, batteryPct = bat, deviceType = type, connected = isConnected || bat >= 0)
        }
        // Include any transient BLE devices seen via broadcasts
        for ((addr, bat) in liveBtBatteries) {
            if (addr in seen || bat !in 0..100) continue
            out +=
                BluetoothDeviceSnapshot(
                    name = (liveBtNames[addr] ?: "BT Device").take(32),
                    address = addr,
                    batteryPct = bat,
                    deviceType = liveBtTypes[addr] ?: "audio",
                    connected = true,
                )
        }
        return out.sortedByDescending { if (it.batteryPct in 0..100) 1 else 0 }.take(8)
    }

    private fun queryIsConnected(dev: BluetoothDevice): Boolean =
        runCatching {
            val m = dev.javaClass.getMethod("isConnected")
            (m.invoke(dev) as? Boolean) == true
        }.getOrDefault(false)

    private fun queryBatteryLevel(dev: BluetoothDevice): Int =
        runCatching {
            val m = dev.javaClass.getMethod("getBatteryLevel")
            (m.invoke(dev) as? Int) ?: -1
        }.getOrDefault(-1)

    @SuppressLint("MissingPermission")
    private fun classifyBluetoothDevice(dev: BluetoothDevice, name: String): String {
        val lower = name.lowercase(Locale.US)
        if (lower.contains("bud") || lower.contains("pod") || lower.contains("ear")) return "earbuds"
        if (lower.contains("watch") || lower.contains("band") || lower.contains("fit") || lower.contains("garmin")) return "watch"
        if (lower.contains("headphone") || lower.contains("wh-") || lower.contains("qc") || lower.contains("xm")) return "headphones"
        if (lower.contains("speaker") || lower.contains("jbl") || lower.contains("bose")) return "speaker"
        val major = runCatching { dev.bluetoothClass?.majorDeviceClass }.getOrNull()
        return when (major) {
            BluetoothClass.Device.Major.WEARABLE -> "watch"
            BluetoothClass.Device.Major.AUDIO_VIDEO -> "audio"
            else -> "device"
        }
    }

    // ----- Digital Wellbeing / Screen Time (UsageStatsManager) -----

    fun collectScreenTime(context: Context, nowMs: Long): ScreenTimeSnapshot {
        if (!hasUsageAccess(context)) return ScreenTimeSnapshot()
        if (nowMs - lastUsageQueryMs < USAGE_CACHE_MS && lastUsageQueryMs > 0L) return cachedUsage

        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return ScreenTimeSnapshot()
        val cal =
            Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        val startMs = cal.timeInMillis

        val pm = context.packageManager
        val launcherPkg =
            runCatching {
                val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            }.getOrNull()

        val perAppMs = LinkedHashMap<String, Long>()
        var pickups = 0
        runCatching {
            val events = usm.queryEvents(startMs, nowMs)
            val ev = UsageEvents.Event()
            val activeStart = HashMap<String, Long>()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                val pkg = ev.packageName.orEmpty()
                when (ev.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> pickups++
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (pkg.isNotEmpty()) activeStart[pkg] = ev.timeStamp
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED,
                    -> {
                        val started = activeStart.remove(pkg)
                        if (started != null && ev.timeStamp > started) {
                            val delta = (ev.timeStamp - started).coerceAtMost(4 * 3_600_000L)
                            perAppMs[pkg] = (perAppMs[pkg] ?: 0L) + delta
                        }
                    }
                }
            }
            // Close any currently foreground app up to nowMs
            for ((pkg, started) in activeStart) {
                if (nowMs > started) {
                    val delta = (nowMs - started).coerceAtMost(4 * 3_600_000L)
                    perAppMs[pkg] = (perAppMs[pkg] ?: 0L) + delta
                }
            }
        }

        // Fallback to aggregated daily stats if event log was empty
        if (perAppMs.isEmpty()) {
            runCatching {
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, nowMs).orEmpty()
                for (s in stats) {
                    if (s.totalTimeInForeground > 0L) {
                        perAppMs[s.packageName] = (perAppMs[s.packageName] ?: 0L) + s.totalTimeInForeground
                    }
                }
            }
        }

        val filtered =
            perAppMs.entries
                .filter { (pkg, ms) ->
                    ms >= 60_000L &&
                        pkg != launcherPkg &&
                        pkg != "com.android.systemui" &&
                        pkg != context.packageName
                }
                .sortedByDescending { it.value }

        val totalMs = filtered.sumOf { it.value }
        val totalMin = (totalMs / 60_000L).toInt().coerceAtLeast(0)
        val top =
            filtered.take(8).map { (pkg, ms) ->
                val mins = (ms / 60_000L).toInt().coerceAtLeast(1)
                val pct = if (totalMs > 0L) ((ms * 100.0) / totalMs).roundToInt().coerceIn(0, 100) else 0
                val label =
                    runCatching {
                        val info = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(info).toString()
                    }.getOrElse { pkg.substringAfterLast('.') }
                AppUsageSnapshot(pkg = pkg, label = label.take(28), minutesToday = mins, pct = pct)
            }

        val snap = ScreenTimeSnapshot(totalMinutes = totalMin, pickups = pickups, topApps = top)
        cachedUsage = snap
        lastUsageQueryMs = nowMs
        return snap
    }

    // ----- Offline Step Counter & Health Telemetry -----

    fun ensureStepSensorRegistered(context: Context) {
        if (stepSensorRegistered || !hasActivityRecognition(context)) return
        val sm = context.getSystemService(SensorManager::class.java) ?: return
        val stepSensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        val app = context.applicationContext
        val ok =
            runCatching {
                sm.registerListener(
                    object : SensorEventListener {
                        override fun onSensorChanged(event: SensorEvent) {
                            val totalSinceBoot = event.values.firstOrNull()?.toInt() ?: return
                            recordRawStepCounter(app, totalSinceBoot, System.currentTimeMillis())
                        }

                        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                    },
                    stepSensor,
                    SensorManager.SENSOR_DELAY_NORMAL,
                )
            }.getOrDefault(false)
        if (ok) stepSensorRegistered = true
    }

    private fun recordRawStepCounter(context: Context, totalSinceBoot: Int, nowMs: Long) {
        val sp = context.getSharedPreferences(HEALTH_PREFS, Context.MODE_PRIVATE)
        val today = isoDay(nowMs)
        val storedDay = sp.getString("step_day", "")
        var baseline = sp.getInt("step_base", -1)
        if (storedDay != today || baseline < 0 || totalSinceBoot < baseline) {
            baseline = totalSinceBoot
            sp.edit().putString("step_day", today).putInt("step_base", baseline).apply()
        }
        val stepsToday = (totalSinceBoot - baseline).coerceAtLeast(0)
        sp.edit()
            .putInt("steps_$today", stepsToday)
            .putInt("steps_latest", stepsToday)
            .apply()
    }

    fun collectHealth(context: Context, externalVars: Map<String, String>, nowMs: Long): HealthSnapshot {
        ensureStepSensorRegistered(context)
        val sp = context.getSharedPreferences(HEALTH_PREFS, Context.MODE_PRIVATE)
        val today = isoDay(nowMs)
        val sensorSteps = sp.getInt("steps_$today", 0)

        // Allow Tasker / Gadgetbridge / Health Sync bridges to supply steps/HR/sleep/calories seamlessly
        val extSteps = externalVars["health:steps"]?.toIntOrNull() ?: externalVars["gadgetbridge:steps"]?.toIntOrNull()
        val extGoal = externalVars["health:goal"]?.toIntOrNull()
        val extHr = externalVars["health:hr"]?.toIntOrNull() ?: externalVars["gadgetbridge:hr"]?.toIntOrNull()
        val extSleep = externalVars["health:sleep"]?.toIntOrNull() ?: externalVars["gadgetbridge:sleep"]?.toIntOrNull()
        val extCal = externalVars["health:cal"]?.toIntOrNull() ?: externalVars["gadgetbridge:cal"]?.toIntOrNull()

        val stepsToday = maxOf(sensorSteps, extSteps ?: 0)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val week = ArrayList<Int>(7)
        for (offset in 6 downTo 0) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val dKey = isoDay(c.timeInMillis)
            week += if (offset == 0) stepsToday else sp.getInt("steps_$dKey", 0)
        }

        return HealthSnapshot(
            stepsToday = stepsToday,
            stepGoal = (extGoal ?: sp.getInt("step_goal", 10_000)).coerceIn(100, 100_000),
            heartRateBpm = (extHr ?: sp.getInt("last_hr", 0)).coerceIn(0, 260),
            sleepMinutes = (extSleep ?: sp.getInt("last_sleep_min", 0)).coerceIn(0, 1440),
            activeCalories = (extCal ?: (stepsToday * 0.04f).roundToInt()).coerceAtLeast(0),
            stepsWeek = week,
        )
    }

    private fun isoDay(ms: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
}
