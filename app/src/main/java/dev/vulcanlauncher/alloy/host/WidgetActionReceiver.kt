package dev.vulcanlauncher.alloy.host

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.FLOW_ACTIONS
import dev.vulcanlauncher.alloy.model.PagerCommand
import dev.vulcanlauncher.alloy.model.PagerPartialUpdate
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.collectWidgetPagers
import dev.vulcanlauncher.alloy.model.computeNextPagerPage
import dev.vulcanlauncher.alloy.model.parsePagerAction
import dev.vulcanlauncher.alloy.model.resolvePagerTarget
import dev.vulcanlauncher.alloy.model.withGlobalValue
import dev.vulcanlauncher.alloy.ui.MainActivity
import org.json.JSONArray
import org.json.JSONObject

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

    private fun parseExtrasJson(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext() && out.size < 16) {
            val k = keys.next()
            out[k] = obj.optString(k)
        }
        return out
    }

    private fun handleHotspot(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // A flow is not a tap: no scene ripple, no haptic, and its re-render must not fire flows again.
        val fromFlow = intent.getBooleanExtra(EXTRA_FROM_FLOW, false)
        if (!fromFlow) SceneBridge.publishWidgetTap(context, widgetId, intent)
        val steps = ArrayList<TouchAction>(5)
        steps +=
            TouchAction(
                type = TouchActionType.parse(intent.getStringExtra(EXTRA_ACTION_TYPE)),
                target = intent.getStringExtra(EXTRA_ACTION_TARGET).orEmpty(),
                arg = intent.getStringExtra(EXTRA_ACTION_ARG).orEmpty(),
                haptic = intent.getBooleanExtra(EXTRA_ACTION_HAPTIC, false),
                intentData = intent.getStringExtra(EXTRA_ACTION_DATA).orEmpty(),
                intentPackage = intent.getStringExtra(EXTRA_ACTION_PKG).orEmpty(),
                intentClass = intent.getStringExtra(EXTRA_ACTION_CLS).orEmpty(),
                intentExtras = parseExtrasJson(intent.getStringExtra(EXTRA_ACTION_EXTRAS)),
                condition = intent.getStringExtra(EXTRA_ACTION_IF).orEmpty(),
            )
        val chainRaw = intent.getStringExtra(EXTRA_ACTION_CHAIN)
        if (!chainRaw.isNullOrBlank()) {
            val arr = runCatching { JSONArray(chainRaw) }.getOrNull()
            if (arr != null) {
                for (i in 0 until minOf(arr.length(), 4)) {
                    val o = arr.optJSONObject(i) ?: continue
                    steps += WidgetCodec.decodeTouch(o)
                }
            }
        }

        if (fromFlow && steps.any { it.type !in FLOW_ACTIONS }) return
        if (!fromFlow && steps.any { it.haptic }) {
            TouchActionExecutor.performTapHaptic(context)
        }
        val sceneMutated = steps.any { it.type in TouchActionExecutor.SCENE_STATE_ACTIONS }

        // Always run hotspot execution, disk/Binder I/O, and push off the broadcast main thread
        // inside one goAsync() worker to prevent ANRs.
        val pending = runCatching { goAsync() }.getOrNull()
        val appCtx = context.applicationContext
        val started =
            runCatching {
                Thread(
                    {
                        try {
                            var needsPush = false
                            val partialPagers = ArrayList<PagerPartialUpdate>(2)
                            for (s in steps) {
                                if (executeOneSync(appCtx, widgetId, s, partialPagers)) needsPush = true
                            }
                            if (needsPush) {
                                BaseVulcanWidgetProvider.pushWidget(appCtx, widgetId, fireFlows = !fromFlow)
                            } else if (partialPagers.isNotEmpty() && Build.VERSION.SDK_INT >= 31) {
                                BaseVulcanWidgetProvider.pushPartialPagerUpdates(appCtx, widgetId, partialPagers)
                            }
                            if (sceneMutated && !fromFlow) {
                                // Shared scene state changed: re-render every widget so $sv()/event formulas update.
                                // Flow-caused mutations skip this broadened refresh (their own render already moved
                                // flow baselines) so a flow can never cascade into itself across widgets.
                                WidgetUpdateCoordinator.refreshAllWidgets(appCtx)
                            }
                        } catch (t: Throwable) {
                            android.util.Log.e("AlloyWidgetAction", "vw-flow failed for widget $widgetId", t)
                        } finally {
                            pending?.finish()
                        }
                    },
                    "vw-flow",
                ).start()
            }.isSuccess
        if (!started) pending?.finish()
    }

    /** Executes one action step synchronously on the caller's thread; returns true if widget should re-render. */
    private fun executeOneSync(
        context: Context,
        widgetId: Int,
        step: TouchAction,
        partialPagers: MutableList<PagerPartialUpdate>,
    ): Boolean {
        val app = AlloyApp.of(context)
        val repo = app.repository
        val common =
            TouchActionExecutor.executeCommonStep(
                context = context,
                step = step,
                formulaContextProvider = {
                    val base = OfflineTelemetry.collect(context, repo, app.networkStore)
                    val binding = repo.loadPlacedWidget(widgetId)
                    if (binding != null) {
                        base.copy(globals = base.globals + binding.document.globals.associate { it.name to it.value })
                    } else {
                        base
                    }
                },
                synchronousMediaDelay = true,
            )
        if (common.handled) return common.stateChanged

        return when (step.type) {
            TouchActionType.OPEN_EDITOR -> {
                val i =
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    }
                runCatching { context.startActivity(i) }
                false
            }
            TouchActionType.TOGGLE_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val cur = binding.document.globals.firstOrNull { it.name.equals(step.target, true) } ?: return false
                val isOn = cur.value.equals("true", true) || cur.value == "1"
                val updated = binding.document.withGlobalValue(cur.name, if (isOn) "false" else "true")
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                true
            }
            TouchActionType.CYCLE_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val cur = binding.document.globals.firstOrNull { it.name.equals(step.target, true) } ?: return false
                if (cur.options.isEmpty()) return false
                val idx = cur.options.indexOfFirst { it.equals(cur.value, true) }
                val nextVal = cur.options[(idx + 1) % cur.options.size]
                val updated = binding.document.withGlobalValue(cur.name, nextVal)
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                true
            }
            TouchActionType.SET_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val cur = binding.document.globals.firstOrNull { it.name.equals(step.target, true) } ?: return false
                // Formula values (set_global:last_plug:$df(HH:mm)$) store their result, as Studio's preview does.
                val value =
                    if (step.arg.contains('$') || step.arg.contains("{{")) {
                        val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                        FormulaEngine.evalTemplate(step.arg, ctx.copy(globals = ctx.globals + binding.document.globals.associate { it.name to it.value }))
                    } else {
                        step.arg
                    }
                val updated = binding.document.withGlobalValue(cur.name, value)
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                true
            }
            TouchActionType.MATH_GLOBAL -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val cur = binding.document.globals.firstOrNull { it.name.equals(step.target, true) } ?: return false
                val argExpr =
                    if (step.arg.contains('$') || step.arg.contains("{")) {
                        val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                        FormulaEngine.evalTemplate(step.arg, ctx.copy(globals = ctx.globals + binding.document.globals.associate { it.name to it.value }))
                    } else {
                        step.arg
                    }
                val nextVal = SceneBus.applyMathExpression(cur.value, argExpr)
                if (nextVal == cur.value) return false
                val updated = binding.document.withGlobalValue(cur.name, nextVal)
                repo.savePlacedWidget(widgetId, updated, binding.widthDp, binding.heightDp)
                true
            }
            TouchActionType.REFRESH -> {
                NetworkSyncWorker.enqueueOneShot(context)
                true
            }
            TouchActionType.PAGER -> {
                val binding = repo.loadPlacedWidget(widgetId) ?: return false
                val ctx = OfflineTelemetry.collect(context, repo, app.networkStore)
                val awm = AppWidgetManager.getInstance(context)
                val options = runCatching { awm.getAppWidgetOptions(widgetId) }.getOrNull()
                val resolved =
                    BaseVulcanWidgetProvider.resolveOptionsCurrentSize(
                        context,
                        options,
                        binding.widthDp,
                        binding.heightDp,
                    )
                val pagers =
                    collectWidgetPagers(
                        doc = binding.document,
                        ctx = ctx,
                        apiLevel = Build.VERSION.SDK_INT,
                        widthDp = resolved?.widthDp ?: binding.widthDp,
                        heightDp = resolved?.heightDp ?: binding.heightDp,
                    )
                val parsed = parsePagerAction(step.target, step.arg)
                val targetPager = resolvePagerTarget(pagers, parsed.slotQuery) ?: return false
                if (targetPager.pageCount <= 1) return false
                val prevPage = repo.getPagerPage(widgetId, targetPager.slot)
                val nextPage = computeNextPagerPage(prevPage, targetPager.pageCount, parsed.command)
                repo.setPagerPage(widgetId, targetPager.slot, nextPage)
                if (Build.VERSION.SDK_INT >= 31 && targetPager.canUseLiveFlipper) {
                    if (!targetPager.autoStart && parsed.command is PagerCommand.SetPage && nextPage == prevPage) {
                        return false
                    }
                    partialPagers +=
                        PagerPartialUpdate(
                            slot = targetPager.slot,
                            autoStart = targetPager.autoStart,
                            transition = targetPager.transition,
                            command = parsed.command,
                            targetPage = nextPage,
                            fromPage = prevPage,
                        )
                    false
                } else {
                    true
                }
            }
            else -> false
        }
    }

    companion object {
        const val ACTION_HOTSPOT = "dev.vulcanlauncher.alloy.ACTION_HOTSPOT"
        const val ACTION_TICK = "dev.vulcanlauncher.alloy.ACTION_TICK"
        const val EXTRA_WIDGET_ID = "widget_id"
        const val EXTRA_ACTION_TYPE = "action_type"
        const val EXTRA_ACTION_TARGET = "action_target"
        const val EXTRA_ACTION_ARG = "action_arg"
        const val EXTRA_ACTION_CHAIN = "action_chain"
        const val EXTRA_FROM_FLOW = "from_flow"
        const val EXTRA_ACTION_HAPTIC = "action_haptic"
        const val EXTRA_ACTION_DATA = "action_data"
        const val EXTRA_ACTION_PKG = "action_pkg"
        const val EXTRA_ACTION_CLS = "action_cls"
        const val EXTRA_ACTION_EXTRAS = "action_extras"
        const val EXTRA_ACTION_IF = "action_if"
    }
}
