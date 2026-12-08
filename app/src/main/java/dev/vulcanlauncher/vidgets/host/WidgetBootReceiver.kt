package dev.vulcanlauncher.vidgets.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restores all placed Vidgets immediately after device boot without needing a persistent notification. */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        WidgetUpdateCoordinator.ensureStarted(context)
        WidgetUpdateCoordinator.refreshAllWidgets(context)
        WidgetUpdateCoordinator.syncWorkSchedule(context)
    }
}
