package dev.vulcanlauncher.vidgets.host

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
            ACTION_TICK,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                WidgetUpdateCoordinator.ensureStarted(context)
                WidgetUpdateCoordinator.refreshAllWidgets(context)
                WidgetUpdateCoordinator.syncWorkSchedule(context)
            }
            ACTION_HOTSPOT -> handleHotspot(context, intent)
        }
    }

    private fun handleHotspot(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val type = TouchActionType.parse(intent.getStringExtra(EXTRA_ACTION_TYPE))
        val target = intent.getStringExtra(EXTRA_ACTION_TARGET).orEmpty()
        val arg = intent.getStringExtra(EXTRA_ACTION_ARG).orEmpty()
        executeOne(context, widgetId, type, target, arg)

        val chainRaw = intent.getStringExtra(EXTRA_ACTION_CHAIN)
        if (!chainRaw.isNullOrBlank()) {
            val arr = runCatching { JSONArray(chainRaw) }.getOrNull()
            if (arr != null) {
                for (i in 0 until minOf(arr.length(), 4)) {
                    val o = arr.optJSONObject(i) ?: continue
                    executeOne(context, widgetId, TouchActionType.parse(o.optString("type")), o.optString("target"), o.optString("arg"))
                }
            }
        }
    }

    private fun executeOne(context: Context, widgetId: Int, type: TouchActionType, target: String, arg: String) {
        val app = VidgetsApp.of(context)
        val repo = app.repository

        when (type) {
            TouchActionType.NONE -> return
            TouchActionType.OPEN_EDITOR -> {
                val i =
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    }
                runCatching { context.startActivity(i) }
            }
            TouchActionType.LAUNCH_APP -> {
                if (target.isEmpty()) return
                val launch = context.packageManager.getLaunchIntentForPackage(target)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(launch) }
                }
            }
            TouchActionType.TOGGLE_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return
                val cur = binding.document.globals.firstOrNull { it.name.equals(target, true) } ?: return
                val isOn = cur.value.equals("true", true) || cur.value == "1"
                val updated = binding.document.withGlobalValue(cur.name, if (isOn) "false" else "true")
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.CYCLE_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return
                val cur = binding.document.globals.firstOrNull { it.name.equals(target, true) } ?: return
                if (cur.options.isEmpty()) return
                val idx = cur.options.indexOfFirst { it.equals(cur.value, true) }
                val nextVal = cur.options[(idx + 1) % cur.options.size]
                val updated = binding.document.withGlobalValue(cur.name, nextVal)
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.SET_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return
                val cur = binding.document.globals.firstOrNull { it.name.equals(target, true) } ?: return
                val updated = binding.document.withGlobalValue(cur.name, arg)
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.COUNTER_STEP -> {
                val delta = arg.toIntOrNull() ?: 1
                repo.stepCounter(target, delta)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.COUNTER_RESET -> {
                repo.resetCounter(target)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.TIMER_TOGGLE -> {
                val mins = arg.toIntOrNull() ?: 25
                repo.toggleTimer(target, mins)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.TIMER_RESET -> {
                repo.resetTimer(target)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.MEDIA -> {
                VulcanNotificationListener.sendMediaCommand(context, target.ifEmpty { "toggle" })
                val pending = runCatching { goAsync() }.getOrNull()
                Handler(Looper.getMainLooper()).postDelayed(
                    {
                        try {
                            VulcanNotificationListener.refreshMediaSnapshot(context)
                            BaseVulcanWidgetProvider.pushWidget(context, widgetId)
                        } finally {
                            pending?.finish()
                        }
                    },
                    260L,
                )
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
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.REFRESH -> {
                NetworkSyncWorker.enqueueOneShot(context)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.COPY_TEXT -> {
                val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                val resolved = FormulaEngine.evalTemplate(target, ctx)
                val cm = context.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("Vidgets", resolved))
                Toast.makeText(context, "Copied: ${resolved.take(36)}", Toast.LENGTH_SHORT).show()
            }
            TouchActionType.OPEN_URL -> {
                val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                val resolved = FormulaEngine.evalTemplate(target, ctx).trim()
                if (isSafeHttpsUrl(resolved)) {
                    val i = Intent(Intent.ACTION_VIEW, Uri.parse(resolved)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(i) }
                }
            }
            TouchActionType.OPEN_CLOCK -> {
                val i = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(i) }
            }
            TouchActionType.OPEN_CALENDAR -> {
                val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()
                val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(i) }
            }
            TouchActionType.SEND_BROADCAST -> {
                if (target.isNotEmpty()) {
                    val i = Intent(target).putExtra("arg", arg)
                    runCatching { context.sendBroadcast(i) }
                }
            }
            TouchActionType.API_CALL -> {
                val conn = repo.listApiConnections().firstOrNull { it.id.equals(target.trim(), true) }
                if (conn != null) {
                    val prefs = repo.loadPrefs()
                    val payload =
                        if (arg.isNotBlank()) {
                            val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                            FormulaEngine.evalTemplate(arg, ctx)
                        } else null
                    val pending = runCatching { goAsync() }.getOrNull()
                    Thread {
                        try {
                            val res = app.networkStore.fetchApiConnection(conn, prefs.offlineOnly, payload)
                            Handler(Looper.getMainLooper()).post {
                                Toast.makeText(
                                    context,
                                    if (res.ok) "${conn.name} synced" else "${conn.name}: ${res.error ?: "Failed"}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            BaseVulcanWidgetProvider.pushWidget(context, widgetId)
                        } finally {
                            pending?.finish()
                        }
                    }.start()
                }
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
