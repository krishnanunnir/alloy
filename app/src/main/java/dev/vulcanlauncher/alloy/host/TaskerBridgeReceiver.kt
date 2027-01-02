package dev.vulcanlauncher.alloy.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.vulcanlauncher.alloy.AlloyApp
import java.util.concurrent.Executors

/**
 * External automation bridge matching KWGT's `$br(tasker, varName)$` receiver.
 *
 * Tasker / MacroDroid / Automate / Termux can broadcast:
 * `am broadcast -a dev.vulcanlauncher.alloy.ACTION_SET_VAR --es source tasker --es name status --es value "Focusing"`
 * to update any variable and immediately re-render placed widgets.
 */
class TaskerBridgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SET_VAR) return
        val source = intent.getStringExtra(EXTRA_SOURCE)?.takeIf { it.isNotBlank() }?.take(MAX_SOURCE_LEN) ?: "tasker"
        val name = intent.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() }?.take(MAX_NAME_LEN) ?: return
        val value = intent.getStringExtra(EXTRA_VALUE).orEmpty().take(MAX_VALUE_LEN)
        val pending = runCatching { goAsync() }.getOrNull()
        val appCtx = context.applicationContext
        val started =
            runCatching {
                worker.execute {
                    try {
                        val repo = AlloyApp.of(appCtx).repository
                        val prefs = repo.loadPrefs()
                        if (!prefs.taskerBridgeEnabled) return@execute
                        repo.setExternalVar(source, name, value)
                        val now = System.currentTimeMillis()
                        val prev = lastRefreshMs.get()
                        if (now - prev >= 1_000L && lastRefreshMs.compareAndSet(prev, now)) {
                            WidgetUpdateCoordinator.refreshAllWidgets(appCtx)
                        }
                    } catch (t: Throwable) {
                        android.util.Log.e("AlloyTaskerBridge", "set var failed", t)
                    } finally {
                        pending?.finish()
                    }
                }
            }.isSuccess
        if (!started) pending?.finish()
    }

    companion object {
        const val ACTION_SET_VAR = "dev.vulcanlauncher.alloy.ACTION_SET_VAR"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_NAME = "name"
        const val EXTRA_VALUE = "value"
        private const val MAX_SOURCE_LEN = 64
        private const val MAX_NAME_LEN = 128
        private const val MAX_VALUE_LEN = 4096
        private val lastRefreshMs = java.util.concurrent.atomic.AtomicLong(0L)
        private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "vw-tasker-bridge").apply { isDaemon = true } }
    }
}
