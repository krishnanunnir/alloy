package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.TimerSnapshot
import dev.vulcanlauncher.alloy.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.alloy.formula.WorldTzInfo
import java.util.Locale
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
    if (rawMs <= 0) 0 else rawMs.coerceIn(VWGT_MIN_PAGER_INTERVAL_MS, VWGT_MAX_PAGER_INTERVAL_MS)

fun isPagerAutoStart(intervalMs: Int): Boolean = clampPagerIntervalMs(intervalMs) > 0

sealed class PagerCommand {
    data object Next : PagerCommand()

    data object Previous : PagerCommand()

    data class SetPage(val index: Int) : PagerCommand()
}

data class ParsedPagerAction(
    val command: PagerCommand,
    val slotQuery: String = "",
)

data class WidgetPagerDescriptor(
    val slot: Int,
    val layerId: String,
    val name: String,
    val pageCount: Int,
    val intervalMs: Int,
    val autoStart: Boolean,
    val transition: PagerTransition,
    val canUseLiveFlipper: Boolean,
)

data class PagerPartialUpdate(
    val slot: Int,
    val autoStart: Boolean,
    val transition: PagerTransition,
    val command: PagerCommand,
    val targetPage: Int,
    val fromPage: Int = -1,
)

fun parsePagerAction(target: String, arg: String = ""): ParsedPagerAction {
    val cmdRaw = target.trim().lowercase(Locale.US)
    val cmd =
        when (cmdRaw) {
            "", "next", "+1", "+" -> PagerCommand.Next
            "prev", "previous", "-1", "-" -> PagerCommand.Previous
            else -> {
                val idx = cmdRaw.toIntOrNull()
                if (idx != null) {
                    PagerCommand.SetPage(idx.coerceIn(0, VWGT_MAX_PAGER_PAGES - 1))
                } else {
                    PagerCommand.Next
                }
            }
        }
    return ParsedPagerAction(command = cmd, slotQuery = arg.trim())
}

fun computeNextPagerPage(currentPage: Int, pageCount: Int, command: PagerCommand): Int {
    if (pageCount <= 1) return 0
    val cur = ((currentPage % pageCount) + pageCount) % pageCount
    return when (command) {
        PagerCommand.Next -> (cur + 1) % pageCount
        PagerCommand.Previous -> (cur - 1 + pageCount) % pageCount
        is PagerCommand.SetPage -> command.index.coerceIn(0, pageCount - 1)
    }
}

fun bindImplicitPagerSlot(touch: TouchAction, slotIndex: Int): TouchAction {
    if (slotIndex < 0) return touch
    val nextArg = if (touch.type == TouchActionType.PAGER && touch.arg.isEmpty()) slotIndex.toString() else touch.arg
    val nextChain =
        if (touch.chain.isEmpty()) {
            touch.chain
        } else {
            touch.chain.map { bindImplicitPagerSlot(it, slotIndex) }
        }
    return if (nextArg == touch.arg && nextChain === touch.chain) touch else touch.copy(arg = nextArg, chain = nextChain)
}

fun matchesWidgetSizeClass(whenSize: String, widthDp: Float, heightDp: Float): Boolean {
    val raw = whenSize.trim().lowercase(Locale.US)
    if (raw.isEmpty()) return true
    val isCompact = widthDp < 210f
    val isTall = heightDp >= 220f
    val isLarge = widthDp >= 260f && heightDp >= 220f
    val isWide = widthDp >= 210f
    val tokens = raw.split(',', '|', ' ').map { it.trim() }.filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return true
    for (tok in tokens) {
        val neg = tok.startsWith("!")
        val key = if (neg) tok.substring(1) else tok
        val matched =
            when (key) {
                "compact", "small" -> isCompact
                "wide", "medium" -> isWide && !isLarge
                "tall" -> isTall
                "large" -> isLarge
                else -> true
            }
        if (if (neg) !matched else matched) return true
    }
    return false
}

/**
 * Walks [doc] in the same render order as `CanvasRenderer` to enumerate visible pager groups,
 * assigning deterministic slot indices (`0`, `1`, ...) and resolving whether each pager can run
 * as a launcher-animated `ViewFlipper` overlay at [apiLevel].
 */
fun collectWidgetPagers(
    doc: WidgetDocument,
    ctx: FormulaContext,
    apiLevel: Int,
    widthDp: Float = doc.designWidthDp,
    heightDp: Float = doc.designHeightDp,
): List<WidgetPagerDescriptor> {
    val mergedGlobals = LinkedHashMap<String, String>(ctx.globals)
    for (g in doc.globals) mergedGlobals[g.name] = g.value
    val docCtx = ctx.copy(globals = mergedGlobals)
    val out = ArrayList<WidgetPagerDescriptor>(LIVE_PAGER_SLOTS)

    fun isVisible(layer: WidgetLayer, layerCtx: FormulaContext): Boolean =
        matchesWidgetSizeClass(layer.transform.whenSize, widthDp, heightDp) &&
            FormulaEngine.evalBool(layer.transform.visible, layerCtx, true)

    fun walk(layer: WidgetLayer, layerCtx: FormulaContext, accumRot: Float, accumSx: Float, accumSy: Float) {
        if (layer.id != "root" && !isVisible(layer, layerCtx)) return
        val rot = accumRot + FormulaEngine.evalNumber(layer.transform.rotationDeg, layerCtx, 0f)
        val sx = accumSx * layer.transform.scaleX.coerceIn(0.05f, 8f)
        val sy = accumSy * layer.transform.scaleY.coerceIn(0.05f, 8f)
        when (layer) {
            is WidgetLayer.OverlapGroup -> {
                if (layer.pager) {
                    val visiblePages = capPagerPages(layer.children.filter { isVisible(it, layerCtx) })
                    if (visiblePages.isEmpty()) return
                    val slot = out.size
                    val interval = clampPagerIntervalMs(layer.pagerIntervalMs)
                    val unscaled = abs(sx - 1f) < 0.01f && abs(sy - 1f) < 0.01f
                    val liveOk =
                        slot < LIVE_PAGER_SLOTS &&
                            unscaled &&
                            canUseAutoPager(apiLevel, true, visiblePages.size, rot)
                    out +=
                        WidgetPagerDescriptor(
                            slot = slot,
                            layerId = layer.id,
                            name = layer.name,
                            pageCount = visiblePages.size,
                            intervalMs = interval,
                            autoStart = isPagerAutoStart(interval),
                            transition = layer.pagerTransition,
                            canUseLiveFlipper = liveOk,
                        )
                    return
                }
                for (child in layer.children) walk(child, layerCtx, rot, sx, sy)
            }
            is WidgetLayer.StackGroup -> {
                for (child in layer.children) walk(child, layerCtx, rot, sx, sy)
            }
            is WidgetLayer.KomponentLayer -> {
                val scoped =
                    if (layer.globals.isEmpty()) {
                        layerCtx
                    } else {
                        val m = LinkedHashMap<String, String>(layerCtx.globals)
                        for (g in layer.globals) m[g.name] = g.value
                        layerCtx.copy(globals = m)
                    }
                for (child in layer.children) walk(child, scoped, rot, sx, sy)
            }
            else -> Unit
        }
    }

    walk(doc.root, docCtx, 0f, 1f, 1f)
    return out
}

fun resolvePagerTarget(
    pagers: List<WidgetPagerDescriptor>,
    slotQuery: String,
): WidgetPagerDescriptor? {
    if (pagers.isEmpty()) return null
    val q = slotQuery.trim()
    if (q.isEmpty()) return pagers[0]
    val idx = q.toIntOrNull()
    if (idx != null) return pagers.firstOrNull { it.slot == idx }
    return pagers.firstOrNull { it.layerId.equals(q, true) || it.name.equals(q, true) }
}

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
