package dev.vulcanlauncher.alloy.host

import android.appwidget.AppWidgetManager
import android.content.Context
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.FlowSpec
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.WidgetDocument

/** One pass over a widget's flows: each flow's new `on` value, and the flows that fire. */
internal data class FlowPass(val values: Map<String, String>, val fired: List<FlowSpec>)

/**
 * A flow fires when its `on` value differs from the last one seen and its `if` holds. The first value seen is
 * only a baseline, and a pass with [fire] false (a render caused by a flow's own actions) only moves baselines,
 * so a flow can never trigger itself or a cascade.
 */
internal fun evaluateFlows(doc: WidgetDocument, ctx: FormulaContext, previous: Map<String, String>, fire: Boolean): FlowPass {
    if (doc.flows.isEmpty()) return FlowPass(emptyMap(), emptyList())
    val globals = LinkedHashMap(ctx.globals)
    for (g in doc.globals) globals[g.name] = g.value
    val fctx = ctx.copy(globals = globals)
    val values = LinkedHashMap<String, String>()
    val fired = ArrayList<FlowSpec>()
    for (flow in doc.flows) {
        val onExpr = flow.on.trim()
        val now =
            if (onExpr.startsWith("event:", ignoreCase = true)) {
                // Named-event trigger: the value is the event's timestamp while that event is the
                // last one emitted, so the flow fires exactly once per emission. Any other event
                // (or none) leaves the value at its previous baseline — no change, no fire.
                val eventName = onExpr.substringAfter(':').trim()
                val scene = fctx.scene
                if (scene.lastEvent.equals(eventName, ignoreCase = true) && scene.lastEventMs > 0L) {
                    scene.lastEventMs.toString()
                } else {
                    previous[flow.id] ?: ""
                }
            } else {
                FormulaEngine.evalTemplate(onExpr, fctx)
            }
        values[flow.id] = now
        val before = previous[flow.id] ?: continue
        if (!fire || before == now) continue
        if (flow.condition.isBlank() || FormulaEngine.evalBool(flow.condition, fctx, false)) fired += flow
    }
    return FlowPass(values, fired)
}

/** Runs flows on each widget update (no wakeups of its own) and hands fired actions to [WidgetActionReceiver]. */
object FlowRunner {
    private const val PREFS = "alloy_flows"

    @Synchronized
    fun run(context: Context, widgetId: Int, doc: WidgetDocument, ctx: FormulaContext, fire: Boolean) {
        if (doc.flows.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefix = "$widgetId:"
        val previous = doc.flows.mapNotNull { f -> prefs.getString(prefix + f.id, null)?.let { f.id to it } }.toMap()
        val pass = evaluateFlows(doc, ctx, previous, fire)
        prefs.edit().apply { pass.values.forEach { (id, v) -> putString(prefix + id, v) } }.apply()
        for (flow in pass.fired) {
            context.sendBroadcast(
                BaseVulcanWidgetProvider.actionFillInIntent(flow.action).apply {
                    setClass(context, WidgetActionReceiver::class.java)
                    action = WidgetActionReceiver.ACTION_HOTSPOT
                    putExtra(WidgetActionReceiver.EXTRA_WIDGET_ID, widgetId)
                    putExtra(WidgetActionReceiver.EXTRA_FROM_FLOW, true)
                },
            )
        }
    }

    @Synchronized
    fun forget(context: Context, widgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefixes = widgetIds.filter { it != AppWidgetManager.INVALID_APPWIDGET_ID }.map { "$it:" }
        prefs.edit().apply { prefs.all.keys.filter { k -> prefixes.any { k.startsWith(it) } }.forEach { remove(it) } }.apply()
    }

    /**
     * Runs a live wallpaper's declarative flows without an AppWidget ID. Fired actions are handed to
     * [onAction] instead of a broadcast; baselines persist under a shared "wp:" prefix so a flow
     * fires once per trigger change and never cascades (pass with [fire] false only moves baselines).
     */
    @Synchronized
    fun runForWallpaper(context: Context, doc: WidgetDocument, ctx: FormulaContext, fire: Boolean, onAction: (TouchAction) -> Unit) {
        if (doc.flows.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefix = "wp:${doc.id}:"
        val previous = doc.flows.mapNotNull { f -> prefs.getString(prefix + f.id, null)?.let { f.id to it } }.toMap()
        val pass = evaluateFlows(doc, ctx, previous, fire)
        prefs.edit().apply { pass.values.forEach { (id, v) -> putString(prefix + id, v) } }.apply()
        for (flow in pass.fired) {
            onAction(flow.action)
        }
    }
}
