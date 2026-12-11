package dev.vulcanlauncher.alloy.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.dreams.DreamService
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.ContextCompat
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.data.VulcanNotificationListener
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.ScaleMode
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.withGlobalValue
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.render.RenderedLayerRect
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Android StandBy / Docked Desk Clock Screensaver (`DreamService`).
 *
 * Hosts any Alloy `vwgt-2` widget or wallpaper scene on a pure-black OLED backdrop while
 * charging/docked, with subtle sinusoidal anti-burn-in pixel drift (±8 dp over 10 minutes),
 * minute-aligned (or 1s when needed) clock ticks, and tap-to-wake.
 */
class VulcanDreamService : DreamService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var dreamView: DreamCanvasView? = null
    private var receiverRegistered = false
    private var needsSeconds = false
    private var tickScheduled = false

    private val tickRunnable =
        object : Runnable {
            override fun run() {
                tickScheduled = false
                dreamView?.invalidate()
                scheduleNextTick()
            }
        }

    private val timeReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                dreamView?.reloadIfNeeded(intent.action == ACTION_DREAM_UPDATED)
                dreamView?.invalidate()
            }
        }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = false

        val v = DreamCanvasView(this)
        dreamView = v
        setContentView(v)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        dreamView?.reloadIfNeeded(force = true)
        if (!receiverRegistered) {
            val filter =
                IntentFilter().apply {
                    addAction(ACTION_DREAM_UPDATED)
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                }
            ContextCompat.registerReceiver(applicationContext, timeReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        scheduleNextTick()
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        mainHandler.removeCallbacks(tickRunnable)
        tickScheduled = false
        if (receiverRegistered) {
            runCatching { applicationContext.unregisterReceiver(timeReceiver) }
            receiverRegistered = false
        }
    }

    private fun scheduleNextTick() {
        if (tickScheduled) return
        val now = System.currentTimeMillis()
        val delayMs =
            if (needsSeconds) {
                1000L - (now % 1000L)
            } else {
                60_000L - (now % 60_000L) + 40L
            }
        tickScheduled = true
        mainHandler.postDelayed(tickRunnable, delayMs.coerceIn(250L, 60_100L))
    }

    private inner class DreamCanvasView(context: Context) : View(context) {
        private var activeDoc: WidgetDocument = AlloyApp.of(context).repository.loadActiveDreamOrDefault()
        private var lastTouchZones: List<RenderedLayerRect> = emptyList()
        private var lastTranslateX = 0f
        private var lastTranslateY = 0f
        private var downX = 0f
        private var downY = 0f
        private var downTime = 0L
        private val touchSlop by lazy { ViewConfiguration.get(context).scaledTouchSlop.toFloat() }

        fun reloadIfNeeded(force: Boolean) {
            if (!force) return
            val repo = AlloyApp.of(context).repository
            activeDoc = repo.loadActiveDreamOrDefault()
            val deps = FormulaAnalyzer.analyze(activeDoc)
            needsSeconds = deps.needsSeconds
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.BLACK)
            if (width <= 0 || height <= 0) return

            val vApp = AlloyApp.of(context)
            val repo = vApp.repository
            val density = resources.displayMetrics.density.coerceIn(1f, 4f)
            val viewW = width / density
            val viewH = height / density

            // Subtle OLED burn-in protection drift (±8 dp over ~10-minute Lissajous cycle)
            val phase = (SystemClock.uptimeMillis() % 600_000L) / 600_000.0 * Math.PI * 2.0
            val driftX = (sin(phase) * 8.0 * density).toFloat()
            val driftY = (cos(phase * 0.5) * 6.0 * density).toFloat()

            val baseCtx = OfflineTelemetry.collect(context, repo, vApp.networkStore).copy(darkMode = true)
            val doc =
                if (activeDoc.kind == DocumentKind.WALLPAPER) {
                    activeDoc.copy(scaleMode = ScaleMode.FIT)
                } else {
                    activeDoc
                }

            val pad = if (doc.kind == DocumentKind.WALLPAPER) 0f else 24f
            val availW = (viewW - pad * 2f).coerceAtLeast(120f)
            val availH = (viewH - pad * 2f).coerceAtLeast(120f)

            lastTranslateX = pad * density + driftX
            lastTranslateY = pad * density + driftY
            canvas.save()
            canvas.translate(lastTranslateX, lastTranslateY)
            val rects =
                CanvasRenderer.renderOnCanvas(
                    canvas = canvas,
                    doc = doc,
                    ctx = baseCtx,
                    widthDp = availW,
                    heightDp = availH,
                    density = density,
                    imageResolver = { key -> repo.loadAssetBitmap(key, net = vApp.networkStore) },
                    fontResolver = { key -> repo.loadCustomFont(key) },
                )
            lastTouchZones =
                rects.asReversed().filter { it.touch.type != TouchActionType.NONE && it.rectDp.width() >= 6f && it.rectDp.height() >= 6f }
            canvas.restore()
        }

        private fun dispatchTouchAction(action: TouchAction) {
            val steps =
                buildList {
                    add(action)
                    addAll(action.chain.take(4))
                }
            if (steps.any { it.haptic }) {
                TouchActionExecutor.performTapHaptic(context)
            }
            val app = AlloyApp.of(context)
            val repo = app.repository
            val needsAsync = steps.any { it.type == TouchActionType.API_CALL }
            val runSteps = {
                var docChanged = false
                var stateChanged = false
                var launchedActivity = false
                for (step in steps) {
                    val common =
                        TouchActionExecutor.executeCommonStep(
                            context = context.applicationContext,
                            step = step,
                            formulaContextProvider = { OfflineTelemetry.collect(context, repo, app.networkStore).copy(darkMode = true) },
                            onMediaDispatched = {
                                mainHandler.postDelayed({
                                    VulcanNotificationListener.refreshMediaSnapshot(context)
                                    invalidate()
                                }, 220L)
                            },
                        )
                    if (common.handled) {
                        if (common.stateChanged) stateChanged = true
                        if (common.launchedActivity) launchedActivity = true
                        continue
                    }
                    when (step.type) {
                        TouchActionType.TOGGLE_GLOBAL -> {
                            val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                            if (g != null) {
                                val isOn = g.value.equals("true", true) || g.value == "1"
                                activeDoc = activeDoc.withGlobalValue(g.name, if (isOn) "false" else "true")
                                docChanged = true
                            }
                        }
                        TouchActionType.CYCLE_GLOBAL -> {
                            val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                            if (g != null && g.options.isNotEmpty()) {
                                val idx = g.options.indexOfFirst { it.equals(g.value, true) }
                                activeDoc = activeDoc.withGlobalValue(g.name, g.options[(idx + 1) % g.options.size])
                                docChanged = true
                            }
                        }
                        TouchActionType.SET_GLOBAL -> {
                            if (step.target.isNotBlank()) {
                                activeDoc = activeDoc.withGlobalValue(step.target, step.arg)
                                docChanged = true
                            }
                        }
                        TouchActionType.REFRESH -> {
                            NetworkSyncWorker.enqueueOneShot(context)
                            stateChanged = true
                        }
                        else -> Unit
                    }
                }
                if (docChanged) repo.saveActiveDream(activeDoc)
                if (docChanged || stateChanged) mainHandler.post { invalidate() }
                if (launchedActivity) mainHandler.post { wakeUp() }
            }
            if (needsAsync) {
                Thread(runSteps, "vw-dream-flow").start()
            } else {
                runSteps()
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    downTime = SystemClock.uptimeMillis()
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val dist = hypot(event.x - downX, event.y - downY)
                    if (dist <= touchSlop && SystemClock.uptimeMillis() - downTime < 500L) {
                        val density = resources.displayMetrics.density.coerceIn(1f, 4f)
                        val dpX = (event.x - lastTranslateX) / density
                        val dpY = (event.y - lastTranslateY) / density
                        val hit = lastTouchZones.firstOrNull { it.rectDp.contains(dpX, dpY) }
                        if (hit != null) {
                            dispatchTouchAction(hit.touch)
                        } else {
                            wakeUp()
                        }
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    companion object {
        const val ACTION_DREAM_UPDATED = "dev.vulcanlauncher.alloy.ACTION_DREAM_UPDATED"

        fun notifyDreamUpdated(context: Context) {
            val i = Intent(ACTION_DREAM_UPDATED).setPackage(context.packageName)
            context.applicationContext.sendBroadcast(i)
        }
    }
}
