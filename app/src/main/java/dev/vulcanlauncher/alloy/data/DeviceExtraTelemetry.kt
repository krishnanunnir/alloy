package dev.vulcanlauncher.alloy.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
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
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import dev.vulcanlauncher.alloy.formula.AmbientSensorsSnapshot
import dev.vulcanlauncher.alloy.formula.AppUsageSnapshot
import dev.vulcanlauncher.alloy.formula.BluetoothDeviceSnapshot
import dev.vulcanlauncher.alloy.formula.DataUsageSnapshot
import dev.vulcanlauncher.alloy.formula.HealthSnapshot
import dev.vulcanlauncher.alloy.formula.ScreenTimeSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Privacy-first, zero-GMS collectors for optional on-device telemetry:
 * - Connected Bluetooth accessory batteries (earbuds, watches, headphones)
 * - Digital Wellbeing / UsageStats screen time & pickups
 * - Offline hardware step counter + Tasker/Gadgetbridge health metrics
 */
object DeviceExtraTelemetry {
    private const val HEALTH_PREFS = "alloy_health"
    private const val SENSOR_PREFS = "alloy_sensors"
    private const val USAGE_CACHE_MS = 60_000L
    private const val DATA_USAGE_CACHE_MS = 60_000L
    private const val AMBIENT_CACHE_MS = 60_000L
    private const val AMBIENT_TIMEOUT_MS = 1_500L
    private const val AMBIENT_BG_AWAIT_MS = 250L

    private val liveBtBatteries = ConcurrentHashMap<String, Int>()
    private val liveBtNames = ConcurrentHashMap<String, String>()
    private val liveBtTypes = ConcurrentHashMap<String, String>()

    @Volatile private var cachedUsage = ScreenTimeSnapshot()
    @Volatile private var lastUsageQueryMs = 0L

    @Volatile private var cachedDataUsage = DataUsageSnapshot()
    @Volatile private var lastDataUsageQueryMs = 0L

    private val ambientLock = Any()
    @Volatile private var cachedAmbient = AmbientSensorsSnapshot()
    @Volatile private var lastAmbientSampleMs = 0L
    private val ambientSamplingInFlight = AtomicBoolean(false)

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
        if (lastUsageQueryMs > 0L && nowMs >= lastUsageQueryMs && nowMs - lastUsageQueryMs < USAGE_CACHE_MS) return cachedUsage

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
        synchronized(this) {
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

    // ----- Mobile & Wi-Fi Data Usage (NetworkStatsManager + TrafficStats fallback) -----

    @Suppress("DEPRECATION")
    fun collectDataUsage(context: Context, nowMs: Long): DataUsageSnapshot {
        if (lastDataUsageQueryMs > 0L && nowMs >= lastDataUsageQueryMs && nowMs - lastDataUsageQueryMs < DATA_USAGE_CACHE_MS) {
            return cachedDataUsage
        }
        val snap =
            if (hasUsageAccess(context)) {
                val nsm = context.getSystemService(NetworkStatsManager::class.java)
                if (nsm != null) {
                    val dayStart =
                        Calendar.getInstance().apply {
                            timeInMillis = nowMs
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    val monthStart =
                        Calendar.getInstance().apply {
                            timeInMillis = nowMs
                            set(Calendar.DAY_OF_MONTH, 1)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    val mobToday = queryDeviceBytes(nsm, ConnectivityManager.TYPE_MOBILE, dayStart, nowMs)
                    val mobMonth = queryDeviceBytes(nsm, ConnectivityManager.TYPE_MOBILE, monthStart, nowMs)
                    val wifiToday = queryDeviceBytes(nsm, ConnectivityManager.TYPE_WIFI, dayStart, nowMs)
                    val wifiMonth = queryDeviceBytes(nsm, ConnectivityManager.TYPE_WIFI, monthStart, nowMs)
                    if (mobToday != null || mobMonth != null || wifiToday != null || wifiMonth != null) {
                        DataUsageSnapshot(
                            mobileTodayBytes = mobToday ?: -1L,
                            mobileMonthBytes = mobMonth ?: -1L,
                            wifiTodayBytes = wifiToday ?: -1L,
                            wifiMonthBytes = wifiMonth ?: -1L,
                            source = "usage",
                        )
                    } else {
                        collectTrafficStatsSinceBoot()
                    }
                } else {
                    collectTrafficStatsSinceBoot()
                }
            } else {
                collectTrafficStatsSinceBoot()
            }
        cachedDataUsage = snap
        lastDataUsageQueryMs = nowMs
        return snap
    }

    private fun queryDeviceBytes(
        nsm: NetworkStatsManager,
        networkType: Int,
        startMs: Long,
        endMs: Long,
    ): Long? =
        runCatching {
            val bucket = nsm.querySummaryForDevice(networkType, null, startMs, endMs) ?: return@runCatching null
            bucket.rxBytes.coerceAtLeast(0L) + bucket.txBytes.coerceAtLeast(0L)
        }.getOrNull()

    private fun collectTrafficStatsSinceBoot(): DataUsageSnapshot {
        val mobRx = TrafficStats.getMobileRxBytes()
        val mobTx = TrafficStats.getMobileTxBytes()
        val totRx = TrafficStats.getTotalRxBytes()
        val totTx = TrafficStats.getTotalTxBytes()
        val mobile = if (mobRx >= 0L && mobTx >= 0L) mobRx + mobTx else -1L
        val total = if (totRx >= 0L && totTx >= 0L) totRx + totTx else -1L
        val wifi =
            when {
                total >= 0L && mobile >= 0L -> (total - mobile).coerceAtLeast(0L)
                total >= 0L -> total
                else -> -1L
            }
        return DataUsageSnapshot(
            mobileTodayBytes = mobile,
            mobileMonthBytes = mobile,
            wifiTodayBytes = wifi,
            wifiMonthBytes = wifi,
            source = "boot",
        )
    }

    // ----- On-Demand Ambient Sensors (Light + Pressure + Offline Altitude) -----

    fun collectAmbientSensors(context: Context, nowMs: Long): AmbientSensorsSnapshot {
        val sm = context.getSystemService(SensorManager::class.java) ?: return AmbientSensorsSnapshot()
        val lightSensor = sm.getDefaultSensor(Sensor.TYPE_LIGHT)
        val pressureSensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)
        if (lightSensor == null && pressureSensor == null) return AmbientSensorsSnapshot()

        if (lastAmbientSampleMs > 0L && nowMs >= lastAmbientSampleMs && nowMs - lastAmbientSampleMs < AMBIENT_CACHE_MS) {
            return cachedAmbient
        }

        val app = context.applicationContext
        synchronized(ambientLock) {
            if (lastAmbientSampleMs == 0L && !cachedAmbient.lux.isFinite() && !cachedAmbient.pressureHpa.isFinite()) {
                val sp = app.getSharedPreferences(SENSOR_PREFS, Context.MODE_PRIVATE)
                val savedLux = if (lightSensor != null && sp.contains("lux")) sp.getFloat("lux", Float.NaN) else Float.NaN
                val savedPressure = if (pressureSensor != null && sp.contains("pressure")) sp.getFloat("pressure", Float.NaN) else Float.NaN
                val savedAlt =
                    if (savedPressure.isFinite() && savedPressure > 0f) {
                        SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, savedPressure)
                    } else {
                        Float.NaN
                    }
                cachedAmbient = AmbientSensorsSnapshot(lux = savedLux, pressureHpa = savedPressure, altitudeM = savedAlt)
            }
        }

        val needInitialAwait =
            (lightSensor != null && !cachedAmbient.lux.isFinite()) ||
                (pressureSensor != null && !cachedAmbient.pressureHpa.isFinite())

        if (ambientSamplingInFlight.compareAndSet(false, true)) {
            val needLight = lightSensor != null
            val needPressure = pressureSensor != null
            val doneLight = AtomicBoolean(!needLight)
            val donePressure = AtomicBoolean(!needPressure)
            val latch = CountDownLatch((if (needLight) 1 else 0) + (if (needPressure) 1 else 0))
            val handler = Handler(Looper.getMainLooper())
            var timeoutRunnable: Runnable? = null

            val listener =
                object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val v = event.values.firstOrNull()?.takeIf { it.isFinite() } ?: return
                        when (event.sensor.type) {
                            Sensor.TYPE_LIGHT -> {
                                if (!doneLight.compareAndSet(false, true)) return
                                runCatching { sm.unregisterListener(this, event.sensor) }
                                val luxVal = v.coerceAtLeast(0f)
                                synchronized(ambientLock) {
                                    cachedAmbient = cachedAmbient.copy(lux = luxVal)
                                }
                                app.getSharedPreferences(SENSOR_PREFS, Context.MODE_PRIVATE).edit().putFloat("lux", luxVal).apply()
                                latch.countDown()
                            }
                            Sensor.TYPE_PRESSURE -> {
                                if (!donePressure.compareAndSet(false, true)) return
                                runCatching { sm.unregisterListener(this, event.sensor) }
                                if (v > 0f) {
                                    val altVal = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, v)
                                    synchronized(ambientLock) {
                                        cachedAmbient = cachedAmbient.copy(pressureHpa = v, altitudeM = altVal)
                                    }
                                    app.getSharedPreferences(SENSOR_PREFS, Context.MODE_PRIVATE).edit().putFloat("pressure", v).apply()
                                }
                                latch.countDown()
                            }
                        }
                        if (doneLight.get() && donePressure.get()) {
                            timeoutRunnable?.let { handler.removeCallbacks(it) }
                            lastAmbientSampleMs = System.currentTimeMillis()
                            ambientSamplingInFlight.set(false)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

            val cleanup =
                Runnable {
                    runCatching { sm.unregisterListener(listener) }
                    lastAmbientSampleMs = System.currentTimeMillis()
                    ambientSamplingInFlight.set(false)
                    while (latch.count > 0L) latch.countDown()
                }
            timeoutRunnable = cleanup

            var anyRegistered = false
            if (lightSensor != null) {
                val ok = runCatching { sm.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL, handler) }.getOrDefault(false)
                if (ok) anyRegistered = true
                else if (doneLight.compareAndSet(false, true)) latch.countDown()
            }
            if (pressureSensor != null) {
                val ok = runCatching { sm.registerListener(listener, pressureSensor, SensorManager.SENSOR_DELAY_NORMAL, handler) }.getOrDefault(false)
                if (ok) anyRegistered = true
                else if (donePressure.compareAndSet(false, true)) latch.countDown()
            }

            if (!anyRegistered) {
                cleanup.run()
            } else {
                handler.postDelayed(cleanup, AMBIENT_TIMEOUT_MS)
                if (needInitialAwait && Looper.myLooper() != Looper.getMainLooper()) {
                    runCatching { latch.await(AMBIENT_BG_AWAIT_MS, TimeUnit.MILLISECONDS) }
                }
            }
        }

        return cachedAmbient
    }

    private fun isoDay(ms: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
}
