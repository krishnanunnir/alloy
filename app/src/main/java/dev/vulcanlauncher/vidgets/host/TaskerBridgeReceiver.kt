package dev.vulcanlauncher.vidgets.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.vulcanlauncher.vidgets.VidgetsApp

/**
 * External automation bridge matching KWGT's `$br(tasker, varName)$` receiver.
 *
 * Tasker / MacroDroid / Automate / Termux can broadcast:
 * `am broadcast -a dev.vulcanlauncher.vidgets.ACTION_SET_VAR --es source tasker --es name status --es value "Focusing"`
 * to update any variable and immediately re-render placed widgets.
 */
class TaskerBridgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SET_VAR) return
        val repo = VidgetsApp.of(context).repository
        val prefs = repo.loadPrefs()
        if (!prefs.taskerBridgeEnabled) return
        val source = intent.getStringExtra(EXTRA_SOURCE)?.takeIf { it.isNotBlank() } ?: "tasker"
        val name = intent.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() } ?: return
        val value = intent.getStringExtra(EXTRA_VALUE).orEmpty()
        repo.setExternalVar(source, name, value)
        val now = System.currentTimeMillis()
        if (now - lastRefreshMs >= 1_000L) {
            lastRefreshMs = now
            WidgetUpdateCoordinator.refreshAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_SET_VAR = "dev.vulcanlauncher.vidgets.ACTION_SET_VAR"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_NAME = "name"
        const val EXTRA_VALUE = "value"
        @Volatile private var lastRefreshMs = 0L
    }
}
