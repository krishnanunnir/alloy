package dev.vulcanlauncher.vidgets.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.vulcanlauncher.vidgets.VidgetsApp
import dev.vulcanlauncher.vidgets.data.OfflineTelemetry
import dev.vulcanlauncher.vidgets.formula.FormulaAnalyzer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Battery-friendly update coordinator:
 * - Listens to `ACTION_TIME_TICK`, `ACTION_BATTERY_CHANGED`, `ACTION_USER_PRESENT`, and `ACTION_SCREEN_OFF`.
 * - Never wakes the CPU while screen is off; pauses updates on screen-off and refreshes immediately on unlock.
 * - Filters refreshes using `FormulaAnalyzer` so only widgets depending on the changed signal re-render.
 */
object WidgetUpdateCoordinator {
    private const val PERIODIC_NET_WORK = "vidgets_net_sync"
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "vw-render").apply { isDaemon = true } }
    @Volatile private var registered = false
    @Volatile private var lastBatSig = ""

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
                }
            app.registerReceiver(
                object : BroadcastReceiver() {
                    override fun onReceive(c: Context, intent: Intent) {
                        val pm = c.getSystemService(PowerManager::class.java)
                        val screenOn = pm?.isInteractive != false
                        when (intent.action) {
                            Intent.ACTION_TIME_TICK -> if (screenOn) refreshMatchingWidgets(c, timeOnly = true)
                            Intent.ACTION_TIME_CHANGED,
                            Intent.ACTION_TIMEZONE_CHANGED,
                            Intent.ACTION_DATE_CHANGED,
                            Intent.ACTION_USER_PRESENT,
                            Intent.ACTION_SCREEN_ON,
                            -> refreshAllWidgets(c)
                            Intent.ACTION_BATTERY_CHANGED -> {
                                val lv = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                                val st = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                                val sig = "$lv:$st"
                                if (sig != lastBatSig) {
                                    lastBatSig = sig
                                    if (screenOn) refreshMatchingWidgets(c, batteryOnly = true)
                                }
                            }
                        }
                    }
                },
                filter,
            )
            registered = true
        }
    }

    fun refreshAllWidgets(context: Context) {
        val app = context.applicationContext
        worker.execute {
            val vApp = VidgetsApp.of(app)
            val ids = BaseVulcanWidgetProvider.allActiveWidgetIds(app)
            if (ids.isEmpty()) return@execute
            val shared = OfflineTelemetry.collect(app, vApp.repository, vApp.networkStore)
            for (id in ids) {
                runCatching { BaseVulcanWidgetProvider.pushWidget(app, id, sharedCtx = shared) }
            }
        }
    }

    fun refreshMatchingWidgets(
        context: Context,
        timeOnly: Boolean = false,
        batteryOnly: Boolean = false,
        mediaOrNotifsOnly: Boolean = false,
        networkOnly: Boolean = false,
    ) {
        val app = context.applicationContext
        worker.execute {
            val vApp = VidgetsApp.of(app)
            val repo = vApp.repository
            val ids = BaseVulcanWidgetProvider.allActiveWidgetIds(app)
            if (ids.isEmpty()) return@execute
            val matching = ArrayList<Int>()
            for (id in ids) {
                val b = repo.loadPlacedWidget(id) ?: continue
                val deps = FormulaAnalyzer.analyze(b.document)
                val ok =
                    when {
                        timeOnly -> deps.needsTime || (deps.flags and dev.vulcanlauncher.vidgets.formula.DEP_STATE) != 0
                        batteryOnly -> deps.needsBattery
                        mediaOrNotifsOnly -> deps.needsMedia || deps.needsNotifs
                        networkOnly -> deps.needsNetwork
                        else -> true
                    }
                if (ok) matching += id
            }
            if (matching.isEmpty()) return@execute
            val shared = OfflineTelemetry.collect(app, repo, vApp.networkStore)
            for (id in matching) {
                runCatching { BaseVulcanWidgetProvider.pushWidget(app, id, sharedCtx = shared) }
            }
        }
    }

    /** Schedules periodic network sync & a non-wakeup clock watchdog so clocks recover after process death. */
    fun syncWorkSchedule(context: Context) {
        val app = VidgetsApp.of(context)
        val prefs = app.repository.loadPrefs()
        val wm = WorkManager.getInstance(context.applicationContext)
        val activeIds = BaseVulcanWidgetProvider.allActiveWidgetIds(context)
        syncClockWatchdog(context.applicationContext, activeIds.isNotEmpty())

        if (prefs.offlineOnly) {
            wm.cancelUniqueWork(PERIODIC_NET_WORK)
            return
        }
        val activeNeedNet =
            activeIds.any { id ->
                val b = app.repository.loadPlacedWidget(id) ?: return@any false
                FormulaAnalyzer.analyze(b.document).needsNetwork
            }
        if (!activeNeedNet) {
            wm.cancelUniqueWork(PERIODIC_NET_WORK)
            return
        }
        val req =
            PeriodicWorkRequestBuilder<NetworkSyncWorker>(prefs.refreshIntervalMin.toLong(), TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        wm.enqueueUniquePeriodicWork(PERIODIC_NET_WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    /** Non-wakeup ELAPSED_REALTIME watchdog alarm ensures `ACTION_TIME_TICK` re-registers even if Android reclaims the process. */
    private fun syncClockWatchdog(appCtx: Context, hasActiveWidgets: Boolean) {
        val am = appCtx.getSystemService(android.app.AlarmManager::class.java) ?: return
        val intent = Intent(appCtx, WidgetActionReceiver::class.java).apply { action = WidgetActionReceiver.ACTION_TICK }
        val pi =
            android.app.PendingIntent.getBroadcast(
                appCtx,
                7701,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            )
        if (!hasActiveWidgets) {
            am.cancel(pi)
            return
        }
        val intervalMs = 15L * 60_000L
        am.setInexactRepeating(
            android.app.AlarmManager.ELAPSED_REALTIME,
            android.os.SystemClock.elapsedRealtime() + intervalMs,
            intervalMs,
            pi,
        )
    }
}
