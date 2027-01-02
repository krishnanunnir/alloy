package dev.vulcanlauncher.alloy.host

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.data.UpdateMode
import dev.vulcanlauncher.alloy.formula.DEP_STATE
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * KWGT-inspired, battery-friendly update coordinator:
 * - Chains a non-wakeup `AlarmManager.ELAPSED_REALTIME` tick to the exact `:00` next-minute boundary
 *   via manifest-declared [WidgetActionReceiver], so clocks stay minute-accurate on Android 14+/One UI
 *   even when the app process is cached (`oom_adj=900`) or killed — and NEVER wakes the CPU while screen is off.
 * - Also listens to `ACTION_TIME_TICK`, `ACTION_BATTERY_CHANGED`, `ACTION_USER_PRESENT`, and `ACTION_SCREEN_ON`
 *   when the process is active, deduplicating per-minute renders via [lastRenderedMinute].
 * - Filters refreshes using [FormulaAnalyzer] so only widgets depending on the changed signal re-render.
 */
object WidgetUpdateCoordinator {
    private const val PERIODIC_NET_WORK = "alloy_net_sync"
    private const val CLOCK_ALARM_REQUEST_CODE = 7701
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "vw-render").apply { isDaemon = true } }
    private val clockWorker = Executors.newSingleThreadExecutor { r -> Thread(r, "vw-clock").apply { isDaemon = true } }
    private val clockLock = Any()
    private var clockWorkerScheduled = false
    private var clockSchedulePending = false
    @Volatile private var registered = false
    @Volatile private var lastBatSig = ""
    @Volatile private var lastConfigSig = ""
    @Volatile private var lastRenderedMinute = -1L

    fun canScheduleExactClockTicks(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
    }

    fun ensureStarted(context: Context) {
        if (registered) return
        synchronized(this) {
            if (registered) return
            val app = context.applicationContext
            val filter =
                IntentFilter().apply {
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(Intent.ACTION_CONFIGURATION_CHANGED)
                }
            ContextCompat.registerReceiver(
                app,
                object : BroadcastReceiver() {
                    override fun onReceive(c: Context, intent: Intent) {
                        val pm = c.getSystemService(PowerManager::class.java)
                        val screenOn = pm?.isInteractive != false
                        when (intent.action) {
                            Intent.ACTION_TIME_TICK -> {
                                if (screenOn) {
                                    val nowMin = System.currentTimeMillis() / 60_000L
                                    val conservative =
                                        runCatching {
                                            AlloyApp.of(c.applicationContext).repository.loadPrefs().updateMode == UpdateMode.CONSERVATIVE
                                        }.getOrDefault(false)
                                    if (!conservative || nowMin % 5L == 0L) {
                                        refreshMatchingWidgets(c, timeOnly = true, dedupMinute = true)
                                    }
                                    scheduleNextClockTick(c.applicationContext)
                                }
                            }
                            Intent.ACTION_TIME_CHANGED,
                            Intent.ACTION_TIMEZONE_CHANGED,
                            Intent.ACTION_DATE_CHANGED,
                            Intent.ACTION_USER_PRESENT,
                            Intent.ACTION_SCREEN_ON,
                            -> {
                                lastRenderedMinute = -1L
                                refreshAllWidgets(c)
                                scheduleNextClockTick(c.applicationContext)
                            }
                            Intent.ACTION_BATTERY_CHANGED -> {
                                val lv = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                                val st = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                                val sig = "$lv:$st"
                                if (sig != lastBatSig) {
                                    lastBatSig = sig
                                    if (screenOn) refreshMatchingWidgets(c, batteryOnly = true)
                                }
                            }
                            Intent.ACTION_CONFIGURATION_CHANGED -> {
                                val cfg = c.resources.configuration
                                val sig = "${cfg.orientation}:${cfg.densityDpi}:${cfg.screenWidthDp}x${cfg.screenHeightDp}"
                                if (sig != lastConfigSig) {
                                    lastConfigSig = sig
                                    if (screenOn) refreshAllWidgets(c, suppressFlows = true)
                                }
                            }
                        }
                    }
                },
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            // Bluetooth battery/ACL broadcasts originate from android.uid.bluetooth (not SYSTEM_UID),
            // so Android 13+ requires RECEIVER_EXPORTED to deliver them.
            val btFilter =
                IntentFilter().apply {
                    addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
                    addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
                }
            ContextCompat.registerReceiver(
                app,
                object : BroadcastReceiver() {
                    override fun onReceive(c: Context, intent: Intent) {
                        val pm = c.getSystemService(PowerManager::class.java)
                        val screenOn = pm?.isInteractive != false
                        dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry.onBluetoothBatteryBroadcast(c, intent)
                        if (screenOn) refreshMatchingWidgets(c, batteryOnly = true)
                    }
                },
                btFilter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            registered = true
        }
    }

    /**
     * Pushes specific widget IDs off the main thread. Used by [BaseVulcanWidgetProvider.onUpdate]
     * and [BaseVulcanWidgetProvider.onAppWidgetOptionsChanged] so render + Binder work never
     * runs on the broadcast main thread (ANR prevention).
     */
    fun pushWidgets(context: Context, appWidgetIds: IntArray, onComplete: (() -> Unit)? = null) {
        val app = context.applicationContext
        worker.execute {
            try {
                val awm = android.appwidget.AppWidgetManager.getInstance(app)
                for (id in appWidgetIds) {
                    runCatching { BaseVulcanWidgetProvider.pushWidget(app, id, awm) }
                }
            } catch (t: Throwable) {
                android.util.Log.e("AlloyWidgetUpdate", "vw-render pushWidgets failed", t)
            } finally {
                onComplete?.invoke()
            }
        }
    }

    /**
     * Updates a widget's stored size and re-renders it, all off the main thread.
     * Used by [BaseVulcanWidgetProvider.onAppWidgetOptionsChanged].
     */
    fun updateSizeAndPush(
        context: Context,
        appWidgetId: Int,
        widthDp: Float,
        heightDp: Float,
        onComplete: (() -> Unit)? = null,
    ) {
        val app = context.applicationContext
        worker.execute {
            try {
                val vApp = AlloyApp.of(app)
                if (widthDp > 20f && heightDp > 20f) {
                    vApp.repository.updatePlacedWidgetSize(appWidgetId, widthDp, heightDp)
                }
                val awm = android.appwidget.AppWidgetManager.getInstance(app)
                runCatching { BaseVulcanWidgetProvider.pushWidget(app, appWidgetId, awm) }
            } catch (t: Throwable) {
                android.util.Log.e("AlloyWidgetUpdate", "vw-render updateSizeAndPush failed", t)
            } finally {
                onComplete?.invoke()
            }
        }
    }

    fun refreshAllWidgets(context: Context, suppressFlows: Boolean = false, onComplete: (() -> Unit)? = null) {
        val app = context.applicationContext
        worker.execute {
            try {
                val vApp = AlloyApp.of(app)
                val ids = BaseVulcanWidgetProvider.allActiveWidgetIds(app)
                if (ids.isEmpty()) return@execute
                lastRenderedMinute = System.currentTimeMillis() / 60_000L
                var unionFlags = 0
                for (id in ids) {
                    val b = vApp.repository.loadPlacedWidget(id) ?: continue
                    unionFlags = unionFlags or FormulaAnalyzer.analyze(b.document).flags
                }
                val shared = OfflineTelemetry.collect(app, vApp.repository, vApp.networkStore, depFlags = unionFlags)
                for (id in ids) {
                    runCatching {
                        BaseVulcanWidgetProvider.pushWidget(app, id, sharedCtx = shared, fireFlows = !suppressFlows)
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.e("AlloyWidgetUpdate", "vw-render refreshAll failed", t)
            } finally {
                onComplete?.invoke()
            }
        }
    }

    fun refreshMatchingWidgets(
        context: Context,
        timeOnly: Boolean = false,
        secondsOnly: Boolean = false,
        batteryOnly: Boolean = false,
        systemOnly: Boolean = false,
        mediaOrNotifsOnly: Boolean = false,
        networkOnly: Boolean = false,
        sceneOnly: Boolean = false,
        dedupMinute: Boolean = false,
        suppressFlows: Boolean = false,
        onComplete: (() -> Unit)? = null,
    ) {
        val app = context.applicationContext
        worker.execute {
            try {
                val nowMin = System.currentTimeMillis() / 60_000L
                if (timeOnly && dedupMinute && lastRenderedMinute == nowMin) return@execute
                val vApp = AlloyApp.of(app)
                val repo = vApp.repository
                val ids = BaseVulcanWidgetProvider.allActiveWidgetIds(app)
                if (ids.isEmpty()) return@execute
                val nowMs = System.currentTimeMillis()
                val hasRunningTimer = if (secondsOnly) repo.readTimers(nowMs).values.any { it.running && it.targetMs > nowMs } else false
                val matching = ArrayList<Int>()
                var unionFlags = 0
                for (id in ids) {
                    val b = repo.loadPlacedWidget(id) ?: continue
                    val deps = FormulaAnalyzer.analyze(b.document)
                    val legacyLiveFallback = Build.VERSION.SDK_INT < 31 && (deps.hasLiveClock || deps.hasLiveTimer)
                    val ok =
                        when {
                            secondsOnly -> deps.needsSeconds || (hasRunningTimer && (deps.needsState || (Build.VERSION.SDK_INT < 31 && deps.hasLiveTimer)))
                            timeOnly -> deps.needsTime || (deps.flags and DEP_STATE) != 0 || legacyLiveFallback
                            batteryOnly -> deps.needsBattery
                            systemOnly -> deps.needsSystem || deps.needsTime
                            mediaOrNotifsOnly -> deps.needsMedia || deps.needsNotifs
                            networkOnly -> deps.needsNetwork
                            sceneOnly -> deps.needsScene
                            else -> true
                        }
                    if (ok) {
                        matching += id
                        unionFlags = unionFlags or deps.flags
                    }
                }
                if (matching.isEmpty()) return@execute
                if (timeOnly) lastRenderedMinute = nowMin
                val shared = OfflineTelemetry.collect(app, repo, vApp.networkStore, depFlags = unionFlags)
                for (id in matching) {
                    runCatching {
                        BaseVulcanWidgetProvider.pushWidget(app, id, sharedCtx = shared, fireFlows = !suppressFlows)
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.e("AlloyWidgetUpdate", "vw-render refreshMatching failed", t)
            } finally {
                onComplete?.invoke()
            }
        }
    }

    /** Schedules periodic network sync, exact clock ticks, and optional KWGT Reliable Update Service off the main thread. */
    fun syncWorkSchedule(context: Context, allowStartFgs: Boolean = true) {
        val appCtx = context.applicationContext
        worker.execute {
            runCatching {
                val app = AlloyApp.of(appCtx)
                val prefs = app.repository.loadPrefs()
                val wm = WorkManager.getInstance(appCtx)
                val activeIds = BaseVulcanWidgetProvider.allActiveWidgetIds(appCtx)

                var activeNeedTime = false
                var activeNeedNet = false
                for (id in activeIds) {
                    val b = app.repository.loadPlacedWidget(id) ?: continue
                    val deps = FormulaAnalyzer.analyze(b.document)
                    if (deps.needsTime || (deps.flags and DEP_STATE) != 0 || (Build.VERSION.SDK_INT < 31 && (deps.hasLiveClock || deps.hasLiveTimer))) {
                        activeNeedTime = true
                    }
                    if (deps.needsNetwork) activeNeedNet = true
                }
                app.repository.loadActiveWallpaper()?.let { wp ->
                    if (FormulaAnalyzer.analyze(wp).needsNetwork) activeNeedNet = true
                }
                val shouldRunFgs = prefs.updateMode == UpdateMode.RELIABLE && activeIds.isNotEmpty()
                if (!shouldRunFgs || allowStartFgs) {
                    ReliableUpdateService.sync(appCtx, shouldRun = shouldRunFgs)
                }
                scheduleNextClockTick(appCtx, hasTimeWidgets = activeNeedTime)

                if (prefs.offlineOnly || !activeNeedNet) {
                    wm.cancelUniqueWork(PERIODIC_NET_WORK)
                    return@runCatching
                }
                val req =
                    PeriodicWorkRequestBuilder<NetworkSyncWorker>(prefs.refreshIntervalMin.toLong(), TimeUnit.MINUTES)
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build()
                wm.enqueueUniquePeriodicWork(PERIODIC_NET_WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
            }.onFailure { t ->
                android.util.Log.e("AlloyWidgetUpdate", "syncWorkSchedule failed", t)
            }
        }
    }

    /**
     * Chains a single non-wakeup `ELAPSED_REALTIME` alarm to the exact next `:00` minute boundary
     * (or 5-minute boundary in [UpdateMode.CONSERVATIVE]).
     * - While screen is ON: wakes `WidgetActionReceiver` right at `:00.06` even if cached (`oom_adj=900`) or killed.
     * - While screen is OFF: `ELAPSED_REALTIME` does NOT wake the CPU (0% sleep battery drain); the moment the
     *   screen turns on, Android immediately delivers the overdue alarm and catches the clock up in <1s.
     */
    fun scheduleNextClockTick(appCtx: Context, hasTimeWidgets: Boolean? = null) {
        val app = appCtx.applicationContext
        synchronized(clockLock) {
            if (clockWorkerScheduled) {
                clockSchedulePending = true
                return
            }
            clockWorkerScheduled = true
        }
        runCatching {
            clockWorker.execute {
                try {
                    var htw = hasTimeWidgets
                    var again = true
                    while (again) {
                        scheduleNextClockTickOnWorker(app, htw)
                        again =
                            synchronized(clockLock) {
                                if (clockSchedulePending) {
                                    clockSchedulePending = false
                                    htw = null
                                    true
                                } else {
                                    clockWorkerScheduled = false
                                    false
                                }
                            }
                    }
                } catch (t: Throwable) {
                    synchronized(clockLock) { clockWorkerScheduled = false }
                    android.util.Log.e("AlloyWidgetUpdate", "scheduleNextClockTick failed", t)
                }
            }
        }.onFailure {
            synchronized(clockLock) { clockWorkerScheduled = false }
        }
    }

    private fun scheduleNextClockTickOnWorker(appCtx: Context, hasTimeWidgets: Boolean?) {
        val am = appCtx.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(appCtx, WidgetActionReceiver::class.java).apply { action = WidgetActionReceiver.ACTION_TICK }
        val pi =
            PendingIntent.getBroadcast(
                appCtx,
                CLOCK_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val vApp = AlloyApp.of(appCtx)
        val shouldRun =
            hasTimeWidgets
                ?: BaseVulcanWidgetProvider.allActiveWidgetIds(appCtx).any { id ->
                    val b = vApp.repository.loadPlacedWidget(id) ?: return@any false
                    val deps = FormulaAnalyzer.analyze(b.document)
                    deps.needsTime || (deps.flags and DEP_STATE) != 0 || (Build.VERSION.SDK_INT < 31 && (deps.hasLiveClock || deps.hasLiveTimer))
                }

        if (!shouldRun) {
            am.cancel(pi)
            return
        }

        val mode = vApp.repository.loadPrefs().updateMode
        val stepMs = if (mode == UpdateMode.CONSERVATIVE) 5L * 60_000L else 60_000L
        val nowMs = System.currentTimeMillis()
        val delayMs = (stepMs - (nowMs % stepMs)) + 60L
        val triggerAtElapsed = SystemClock.elapsedRealtime() + delayMs

        if (canScheduleExactClockTicks(appCtx)) {
            runCatching { am.setExact(AlarmManager.ELAPSED_REALTIME, triggerAtElapsed, pi) }
                .onFailure { am.setWindow(AlarmManager.ELAPSED_REALTIME, triggerAtElapsed, 5_000L, pi) }
        } else {
            am.setWindow(AlarmManager.ELAPSED_REALTIME, triggerAtElapsed, 5_000L, pi)
        }
    }
}
