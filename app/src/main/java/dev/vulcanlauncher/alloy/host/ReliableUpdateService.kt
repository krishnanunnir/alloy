package dev.vulcanlauncher.alloy.host

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.content.ContextCompat
import dev.vulcanlauncher.alloy.R
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.UpdateMode
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.ui.MainActivity
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * KWGT-inspired optional Reliable Update Service:
 * - Runs a silent `IMPORTANCE_MIN` foreground service ONLY when the user opts into
 *   [UpdateMode.RELIABLE] and at least one widget is placed on Home.
 * - Keeps the process at service priority (`oom_adj ~200`) so Android 14+ / One UI never defers
 *   `ACTION_TIME_TICK`, `ACTION_SCREEN_ON`, `ACTION_USER_PRESENT`, or `ACTION_BATTERY_CHANGED`.
 * - Drives 1-second updates ONLY while the screen is interactive AND an active widget uses
 *   seconds (`DEP_SECONDS`) or has a running countdown timer; pauses immediately on screen-off.
 */
class ReliableUpdateService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var screenReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var screenInteractive = true
    @Volatile private var destroyed = false
    private val inspectionInFlight = AtomicBoolean(false)
    private val inspector =
        Executors.newSingleThreadExecutor { r -> Thread(r, "vw-reliable-check").apply { isDaemon = true } }

    private val secondTickRunnable: Runnable =
        object : Runnable {
            override fun run() {
                if (!screenInteractive || destroyed) return
                if (!inspectionInFlight.compareAndSet(false, true)) {
                    mainHandler.postDelayed(this, 1_000L)
                    return
                }
                val scheduled =
                    runCatching {
                        inspector.execute {
                            val active =
                                try {
                                    hasActiveSecondOrTimerWidgets()
                                } catch (t: Throwable) {
                                    android.util.Log.e("AlloyReliableUpdate", "second tick inspect failed", t)
                                    false
                                }
                            mainHandler.post {
                                try {
                                    if (destroyed || !screenInteractive) return@post
                                    if (active) {
                                        WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, secondsOnly = true)
                                        val nextDelay = (1000L - (System.currentTimeMillis() % 1000L)).coerceIn(150L, 1050L)
                                        mainHandler.postDelayed(secondTickRunnable, nextDelay)
                                    } else {
                                        // No second-precision widgets right now; re-check periodically so the
                                        // ticker restarts cleanly when one appears instead of dying forever.
                                        mainHandler.postDelayed(secondTickRunnable, 5_000L)
                                    }
                                } finally {
                                    inspectionInFlight.set(false)
                                }
                            }
                        }
                    }.isSuccess
                if (!scheduled) inspectionInFlight.set(false)
            }
        }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val notif = buildNotification()
        val started =
            runCatching {
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(NOTIF_ID, notif)
                }
            }
        if (started.isFailure) {
            android.util.Log.w("AlloyReliableUpdate", "startForeground denied; stopping service", started.exceptionOrNull())
            destroyed = true
            stopSelf()
            return
        }
        WidgetUpdateCoordinator.ensureStarted(applicationContext)
        val pm = getSystemService(PowerManager::class.java)
        screenInteractive = pm?.isInteractive != false

        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
        val rec =
            object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    when (intent.action) {
                        Intent.ACTION_SCREEN_OFF -> {
                            screenInteractive = false
                            mainHandler.removeCallbacks(secondTickRunnable)
                        }
                        Intent.ACTION_SCREEN_ON,
                        Intent.ACTION_USER_PRESENT,
                        -> {
                            screenInteractive = true
                            WidgetUpdateCoordinator.refreshAllWidgets(c)
                            scheduleSecondTickerIfNeeded()
                        }
                    }
                }
            }
        ContextCompat.registerReceiver(this, rec, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiver = rec

        val cm = getSystemService(ConnectivityManager::class.java)
        val cb =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (screenInteractive) WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, systemOnly = true)
                }

                override fun onLost(network: Network) {
                    if (screenInteractive) WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, systemOnly = true)
                }
            }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }.onSuccess { networkCallback = cb }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val vApp = AlloyApp.of(applicationContext)
        val prefs = vApp.repository.loadPrefs()
        val hasWidgets = BaseVulcanWidgetProvider.allActiveWidgetIds(applicationContext).isNotEmpty()
        if (prefs.updateMode != UpdateMode.RELIABLE || !hasWidgets) {
            stopSelf()
            return START_NOT_STICKY
        }
        scheduleSecondTickerIfNeeded()
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        mainHandler.removeCallbacks(secondTickRunnable)
        inspector.shutdownNow()
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenReceiver = null
        networkCallback?.let { cb ->
            runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun scheduleSecondTickerIfNeeded() {
        mainHandler.removeCallbacks(secondTickRunnable)
        if (!screenInteractive || destroyed) return
        val nextDelay = (1000L - (System.currentTimeMillis() % 1000L)).coerceIn(150L, 1050L)
        mainHandler.postDelayed(secondTickRunnable, nextDelay)
    }

    private fun hasActiveSecondOrTimerWidgets(): Boolean {
        val vApp = AlloyApp.of(applicationContext)
        val repo = vApp.repository
        val nowMs = System.currentTimeMillis()
        val hasRunningTimer = repo.readTimers(nowMs).values.any { it.running && it.targetMs > nowMs }
        val ids = BaseVulcanWidgetProvider.allActiveWidgetIds(applicationContext)
        for (id in ids) {
            val b = repo.loadPlacedWidget(id) ?: continue
            val deps = FormulaAnalyzer.analyze(b.document)
            if (deps.needsSeconds) return true
            if (hasRunningTimer && (deps.needsState || (Build.VERSION.SDK_INT < 31 && deps.hasLiveTimer))) return true
        }
        return false
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val ch =
            NotificationChannel(CHANNEL_ID, "Live Widget Sync", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Keeps widget clocks, sensors, and timers updating reliably while screen is on"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_SECRET
            }
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(): Notification {
        val openIntent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val pi =
            PendingIntent.getActivity(
                this,
                7702,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val builder = Notification.Builder(this, CHANNEL_ID)
        return builder
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Alloy live sync active")
            .setContentText("Minute-accurate clocks & sensors (pauses on screen off)")
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "alloy_reliable_sync"
        private const val NOTIF_ID = 7702

        fun sync(context: Context, shouldRun: Boolean) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, ReliableUpdateService::class.java)
            if (shouldRun) {
                runCatching { appCtx.startForegroundService(intent) }
                    .onFailure { t -> android.util.Log.w("AlloyReliableUpdate", "Could not start FGS in current state: ${t.message}") }
            } else {
                runCatching { appCtx.stopService(intent) }
            }
        }
    }
}
