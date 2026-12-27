package dev.vulcanlauncher.alloy.host

import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure-JVM helpers for widget pin request codes and bind guards.
 *
 * [nextRequestCode] returns a process-monotonic request code for `PendingIntent.getBroadcast`,
 * replacing `token.hashCode()` which can collide across tokens and cause PendingIntent
 * extras to be delivered to the wrong pin callback.
 *
 * [shouldBindPin] decides whether a confirmed pin may bind its document to [appWidgetId]:
 * a launcher can re-use an id that already hosts one of our widgets, and silently
 * overwriting the existing binding would destroy the user's current widget.
 */
object WidgetPinGuard {
    private val requestCodeCounter = AtomicInteger(10_000)

    /** Monotonic, collision-free PendingIntent request code for pin callbacks. */
    fun nextRequestCode(): Int = requestCodeCounter.getAndIncrement()

    /**
     * True when the pin may proceed to bind [appWidgetId].
     *
     * @param appWidgetId the id the launcher assigned to the pin
     * @param invalidId the framework's INVALID_APPWIDGET_ID sentinel
     * @param alreadyBound whether [appWidgetId] already hosts an Alloy widget binding
     * @param providerMatches whether the id's current provider package is Alloy's own
     */
    fun shouldBindPin(
        appWidgetId: Int,
        invalidId: Int,
        alreadyBound: Boolean,
        providerMatches: Boolean,
    ): Boolean {
        if (appWidgetId == invalidId) return false
        if (alreadyBound) return false
        if (!providerMatches) return false
        return true
    }

    /**
     * True when the launcher accepted the pin but did not place our widget, so the user
     * should be notified via [WidgetPinReceiver.notPlaced]. This covers the cases where
     * the id was already bound to one of our widgets, or the launcher bound the id to a
     * different provider package. An invalid id means the pin never went through at all.
     */
    fun shouldNotifyNotPlaced(
        appWidgetId: Int,
        invalidId: Int,
        alreadyBound: Boolean,
        providerMatches: Boolean,
    ): Boolean {
        if (appWidgetId == invalidId) return false
        return !providerMatches || alreadyBound
    }
}
