package dev.vulcanlauncher.vidgets.host

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast
import dev.vulcanlauncher.vidgets.VidgetsApp
import dev.vulcanlauncher.vidgets.data.OfflineTelemetry
import dev.vulcanlauncher.vidgets.data.VulcanNotificationListener
import dev.vulcanlauncher.vidgets.data.isSafeHttpsUrl
import dev.vulcanlauncher.vidgets.formula.FormulaEngine
import dev.vulcanlauncher.vidgets.model.TouchActionType
import dev.vulcanlauncher.vidgets.model.withGlobalValue
import dev.vulcanlauncher.vidgets.ui.MainActivity
import org.json.JSONArray

/** Handles per-layer widget tap actions (app launch, global toggle/cycle, counter, timer, media, refresh, copy, editor). */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TICK -> {
                WidgetUpdateCoordinator.ensureStarted(context)
                val pm = context.getSystemService(PowerManager::class.java)
                val screenOn = pm?.isInteractive != false
                // Always chain the next non-wakeup ELAPSED_REALTIME alarm so it never breaks.
                WidgetUpdateCoordinator.scheduleNextClockTick(context.applicationContext)
                if (screenOn) {
                    val pending = runCatching { goAsync() }.getOrNull()
                    WidgetUpdateCoordinator.refreshMatchingWidgets(
                        context = context,
                        timeOnly = true,
                        dedupMinute = true,
                        onComplete = { pending?.finish() },
                    )
                }
            }
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            -> {
                WidgetUpdateCoordinator.ensureStarted(context)
                val pending = runCatching { goAsync() }.getOrNull()
                WidgetUpdateCoordinator.refreshMatchingWidgets(
                    context = context,
                    batteryOnly = true,
                    onComplete = { pending?.finish() },
                )
            }
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> {
                WidgetUpdateCoordinator.ensureStarted(context)
                val pending = runCatching { goAsync() }.getOrNull()
                WidgetUpdateCoordinator.refreshMatchingWidgets(
                    context = context,
                    timeOnly = true,
                    onComplete = { pending?.finish() },
                )
            }
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> {
                WidgetUpdateCoordinator.ensureStarted(context)
                WidgetUpdateCoordinator.syncWorkSchedule(context)
                val pending = runCatching { goAsync() }.getOrNull()
                WidgetUpdateCoordinator.refreshAllWidgets(context, onComplete = { pending?.finish() })
            }
            ACTION_HOTSPOT -> handleHotspot(context, intent)
        }
    }

    private data class ActionStep(
        val type: TouchActionType,
        val target: String,
        val arg: String,
    )

    private fun handleHotspot(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val steps = ArrayList<ActionStep>(5)
        steps +=
            ActionStep(
                type = TouchActionType.parse(intent.getStringExtra(EXTRA_ACTION_TYPE)),
                target = intent.getStringExtra(EXTRA_ACTION_TARGET).orEmpty(),
                arg = intent.getStringExtra(EXTRA_ACTION_ARG).orEmpty(),
            )
        val chainRaw = intent.getStringExtra(EXTRA_ACTION_CHAIN)
        if (!chainRaw.isNullOrBlank()) {
            val arr = runCatching { JSONArray(chainRaw) }.getOrNull()
            if (arr != null) {
                for (i in 0 until minOf(arr.length(), 4)) {
                    val o = arr.optJSONObject(i) ?: continue
                    steps += ActionStep(TouchActionType.parse(o.optString("type")), o.optString("target"), o.optString("arg"))
                }
            }
        }

        // KWGT-style sequential flow: if any step does network/media I/O, run the full chain
        // sequentially inside one goAsync() background thread (e.g. POST webhook -> GET refresh -> re-render).
        val needsAsync = steps.any { it.type == TouchActionType.API_CALL || it.type == TouchActionType.MEDIA }
        if (!needsAsync) {
            var needsPush = false
            for (s in steps) {
                if (executeOneSync(context, widgetId, s.type, s.target, s.arg)) needsPush = true
            }
            if (needsPush) BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            return
        }

        val pending = runCatching { goAsync() }.getOrNull()
        val appCtx = context.applicationContext
        Thread(
            {
                try {
                    var needsPush = false
                    for (s in steps) {
                        if (executeOneSync(appCtx, widgetId, s.type, s.target, s.arg)) needsPush = true
                    }
                    if (needsPush) BaseVulcanWidgetProvider.pushWidget(appCtx, widgetId)
                } finally {
                    pending?.finish()
                }
            },
            "vw-flow",
        ).start()
    }

    /** Executes one action step synchronously on the caller's thread; returns true if widget should re-render. */
    private fun executeOneSync(context: Context, widgetId: Int, type: TouchActionType, target: String, arg: String): Boolean {
        val app = VidgetsApp.of(context)
        val repo = app.repository
        val main = Handler(Looper.getMainLooper())

        when (type) {
            TouchActionType.NONE -> return false
            TouchActionType.OPEN_EDITOR -> {
                val i =
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    }
                runCatching { context.startActivity(i) }
                return false
            }
            TouchActionType.LAUNCH_APP -> {
                if (target.isEmpty()) return false
                val launch = context.packageManager.getLaunchIntentForPackage(target)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(launch) }
                }
                return false
            }
            TouchActionType.TOGGLE_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val cur = binding.document.globals.firstOrNull { it.name.equals(target, true) } ?: return false
                val isOn = cur.value.equals("true", true) || cur.value == "1"
                val updated = binding.document.withGlobalValue(cur.name, if (isOn) "false" else "true")
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                return true
            }
            TouchActionType.CYCLE_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val cur = binding.document.globals.firstOrNull { it.name.equals(target, true) } ?: return false
                if (cur.options.isEmpty()) return false
                val idx = cur.options.indexOfFirst { it.equals(cur.value, true) }
                val nextVal = cur.options[(idx + 1) % cur.options.size]
                val updated = binding.document.withGlobalValue(cur.name, nextVal)
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                return true
            }
            TouchActionType.SET_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val cur = binding.document.globals.firstOrNull { it.name.equals(target, true) } ?: return false
                val updated = binding.document.withGlobalValue(cur.name, arg)
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                return true
            }
            TouchActionType.COUNTER_STEP -> {
                val delta = arg.toIntOrNull() ?: 1
                repo.stepCounter(target, delta)
                return true
            }
            TouchActionType.COUNTER_RESET -> {
                repo.resetCounter(target)
                return true
            }
            TouchActionType.TIMER_TOGGLE -> {
                val mins = arg.toIntOrNull() ?: 25
                repo.toggleTimer(target, mins)
                WidgetUpdateCoordinator.syncWorkSchedule(context)
                return true
            }
            TouchActionType.TIMER_RESET -> {
                repo.resetTimer(target)
                WidgetUpdateCoordinator.syncWorkSchedule(context)
                return true
            }
            TouchActionType.MEDIA -> {
                VulcanNotificationListener.sendMediaCommand(context, target.ifEmpty { "toggle" })
                runCatching { Thread.sleep(260L) }
                VulcanNotificationListener.refreshMediaSnapshot(context)
                return true
            }
            TouchActionType.VOLUME_STEP -> {
                val am = context.getSystemService(AudioManager::class.java)
                val dir =
                    when (target.lowercase()) {
                        "up", "+" -> AudioManager.ADJUST_RAISE
                        "down", "-" -> AudioManager.ADJUST_LOWER
                        "mute" -> AudioManager.ADJUST_TOGGLE_MUTE
                        else -> AudioManager.ADJUST_SAME
                    }
                runCatching { am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI) }
                return true
            }
            TouchActionType.REFRESH -> {
                NetworkSyncWorker.enqueueOneShot(context)
                return true
            }
            TouchActionType.COPY_TEXT -> {
                val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                val resolved = FormulaEngine.evalTemplate(target, ctx)
                main.post {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("Vidgets", resolved))
                    Toast.makeText(context, "Copied: ${resolved.take(36)}", Toast.LENGTH_SHORT).show()
                }
                return false
            }
            TouchActionType.OPEN_URL -> {
                val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                val resolved = FormulaEngine.evalTemplate(target, ctx).trim()
                if (isSafeHttpsUrl(resolved)) {
                    val i = Intent(Intent.ACTION_VIEW, Uri.parse(resolved)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(i) }
                }
                return false
            }
            TouchActionType.OPEN_CLOCK -> {
                val i = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(i) }
                return false
            }
            TouchActionType.OPEN_CALENDAR -> {
                val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()
                val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(i) }
                return false
            }
            TouchActionType.SEND_BROADCAST -> {
                if (target.isNotEmpty()) {
                    val i = Intent(target).putExtra("arg", arg)
                    runCatching { context.sendBroadcast(i) }
                }
                return false
            }
            TouchActionType.API_CALL -> {
                val conn = repo.listApiConnections().firstOrNull { it.id.equals(target.trim(), true) } ?: return false
                val prefs = repo.loadPrefs()
                val payload =
                    if (arg.isNotBlank()) {
                        val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                        FormulaEngine.evalTemplate(arg, ctx)
                    } else null
                val res = app.networkStore.fetchApiConnection(conn, prefs.offlineOnly, payload)
                main.post {
                    Toast.makeText(
                        context,
                        if (res.ok) "${conn.name} synced" else "${conn.name}: ${res.error ?: "Failed"}",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                return true
            }
        }
    }

    companion object {
        const val ACTION_HOTSPOT = "dev.vulcanlauncher.vidgets.ACTION_HOTSPOT"
        const val ACTION_TICK = "dev.vulcanlauncher.vidgets.ACTION_TICK"
        const val EXTRA_WIDGET_ID = "widget_id"
        const val EXTRA_ACTION_TYPE = "action_type"
        const val EXTRA_ACTION_TARGET = "action_target"
        const val EXTRA_ACTION_ARG = "action_arg"
        const val EXTRA_ACTION_CHAIN = "action_chain"
    }
}
