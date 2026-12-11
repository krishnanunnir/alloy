package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.TimerSnapshot
import dev.vulcanlauncher.alloy.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.alloy.formula.WorldTzInfo
import kotlin.math.abs

/** Hard caps and slot limits for launcher-driven RemoteViews motion (API 31+, zero app wakeups). */
const val VWGT_MAX_PAGER_PAGES = 8
const val VWGT_MIN_PAGER_INTERVAL_MS = 1_500
const val VWGT_MAX_PAGER_INTERVAL_MS = 60_000
const val VWGT_DEFAULT_PAGER_INTERVAL_MS = 4_000

const val LIVE_CLOCK_SLOTS = 2
const val LIVE_CHRONOMETER_SLOTS = 2
const val LIVE_LIST_SLOTS = 2
const val LIVE_PAGER_SLOTS = 2

const val MIN_LIVE_OVERLAY_API = 31

/** Pure-JVM computed state for driving a RemoteViews [android.widget.Chronometer] from a [TimerSnapshot]. */
data class ChronometerState(
    val useChronometer: Boolean,
    val running: Boolean = false,
    val countDown: Boolean = true,
    val remainingMs: Long = 0L,
    val baseElapsedMs: Long = 0L,
)

fun clampPagerIntervalMs(rawMs: Int): Int =
    rawMs.coerceIn(VWGT_MIN_PAGER_INTERVAL_MS, VWGT_MAX_PAGER_INTERVAL_MS)

fun <T> capPagerPages(pages: List<T>): List<T> =
    if (pages.size <= VWGT_MAX_PAGER_PAGES) pages else pages.subList(0, VWGT_MAX_PAGER_PAGES)

fun canUseLiveAnalogClock(apiLevel: Int, live: Boolean, rotationDeg: Float = 0f): Boolean =
    live && apiLevel >= MIN_LIVE_OVERLAY_API && abs(rotationDeg) < 0.01f

fun canUseLiveChronometer(apiLevel: Int, liveTimerKey: String, rotationDeg: Float = 0f): Boolean =
    liveTimerKey.isNotBlank() && apiLevel >= MIN_LIVE_OVERLAY_API && abs(rotationDeg) < 0.01f

fun canUseScrollableRepeat(
    apiLevel: Int,
    scrollable: Boolean,
    orientation: StackOrientation,
    rotationDeg: Float = 0f,
): Boolean =
    scrollable &&
        apiLevel >= MIN_LIVE_OVERLAY_API &&
        orientation == StackOrientation.VERTICAL &&
        abs(rotationDeg) < 0.01f

fun canUseAutoPager(
    apiLevel: Int,
    pager: Boolean,
    visiblePageCount: Int,
    rotationDeg: Float = 0f,
): Boolean =
    pager &&
        apiLevel >= MIN_LIVE_OVERLAY_API &&
        visiblePageCount >= 2 &&
        abs(rotationDeg) < 0.01f

/**
 * Resolves a [TimerSnapshot] into a RemoteViews Chronometer configuration.
 * - Running with remaining time > 0: ticking countdown Chronometer (`started = true`).
 * - Paused with remaining time > 0: frozen countdown Chronometer (`started = false`) so pause/resume has no visual jump.
 * - Idle or expired (`targetMs <= nowWallMs`): returns `useChronometer = false` so static Skia text renders cleanly
 *   instead of counting into negative values.
 */
fun computeChronometerState(
    timer: TimerSnapshot?,
    nowWallMs: Long,
    elapsedRealtimeMs: Long,
): ChronometerState {
    if (timer == null) return ChronometerState(useChronometer = false)
    if (timer.running) {
        val rem = timer.targetMs - nowWallMs
        if (rem <= 0L) return ChronometerState(useChronometer = false)
        return ChronometerState(
            useChronometer = true,
            running = true,
            countDown = true,
            remainingMs = rem,
            baseElapsedMs = elapsedRealtimeMs + rem,
        )
    }
    if (timer.remainingMs > 0L) {
        return ChronometerState(
            useChronometer = true,
            running = false,
            countDown = true,
            remainingMs = timer.remainingMs,
            baseElapsedMs = elapsedRealtimeMs + timer.remainingMs,
        )
    }
    return ChronometerState(useChronometer = false)
}

/** Resolves an Alloy timezone code (e.g. "NYC") or IANA ID into a string accepted by `AnalogClock.setTimeZone`, or null for system default. */
fun resolveAnalogClockTimeZoneId(
    rawTz: String,
    presets: List<WorldTzInfo> = WORLD_TIMEZONES,
): String? {
    val trimmed = rawTz.trim()
    if (trimmed.isEmpty()) return null
    val preset = presets.firstOrNull { it.code.equals(trimmed, true) || it.tzId.equals(trimmed, true) }
    return preset?.tzId ?: trimmed
}
