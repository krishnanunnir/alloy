package dev.vulcanlauncher.widgets.host

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import dev.vulcanlauncher.widgets.VulcanWidgetsApp
import dev.vulcanlauncher.widgets.data.OfflineTelemetry
import dev.vulcanlauncher.widgets.data.VulcanNotificationListener
import dev.vulcanlauncher.widgets.data.isSafeHttpsUrl
import dev.vulcanlauncher.widgets.formula.FormulaEngine
import dev.vulcanlauncher.widgets.model.TouchActionType
import dev.vulcanlauncher.widgets.model.withGlobalValue
import dev.vulcanlauncher.widgets.ui.MainActivity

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
        val app = VulcanWidgetsApp.of(context)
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
                Handler(Looper.getMainLooper()).postDelayed(
                    {
                        VulcanNotificationListener.refreshMediaSnapshot(context)
                        BaseVulcanWidgetProvider.pushWidget(context, widgetId)
                    },
                    260L,
                )
            }
            TouchActionType.REFRESH -> {
                NetworkSyncWorker.enqueueOneShot(context)
                BaseVulcanWidgetProvider.pushWidget(context, widgetId)
            }
            TouchActionType.COPY_TEXT -> {
                val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                val resolved = FormulaEngine.evalTemplate(target, ctx)
                val cm = context.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("Vulcan Widget", resolved))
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
        }
    }

    companion object {
        const val ACTION_HOTSPOT = "dev.vulcanlauncher.widgets.ACTION_HOTSPOT"
        const val ACTION_TICK = "dev.vulcanlauncher.widgets.ACTION_TICK"
        const val EXTRA_WIDGET_ID = "widget_id"
        const val EXTRA_ACTION_TYPE = "action_type"
        const val EXTRA_ACTION_TARGET = "action_target"
        const val EXTRA_ACTION_ARG = "action_arg"
    }
}
