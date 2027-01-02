package dev.vulcanlauncher.alloy.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.dreams.DreamService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.core.content.ContextCompat
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.data.VulcanNotificationListener
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.AnimationEvaluator
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.SHADER_TARGET_FPS
import dev.vulcanlauncher.alloy.model.ScaleMode
import dev.vulcanlauncher.alloy.model.ShaderInputState
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.hasParticleLayer
import dev.vulcanlauncher.alloy.model.shouldDrawThrottledFrame
import dev.vulcanlauncher.alloy.model.withGlobalValue
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.render.RenderedLayerRect
import java.util.concurrent.Executors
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
    private val choreographer: Choreographer = Choreographer.getInstance()
    private var dreamView: DreamCanvasView? = null
    private var receiverRegistered = false
    private var dreaming = false
    private var needsSeconds = false
    private var docHasLiveShaders = false
    private var docHasParticles = false
    private var isPowerSaveMode = false
    private var powerManager: PowerManager? = null
    private var tickScheduled = false
    private var shaderFrameScheduled = false
    private var lastShaderDrawNanos = 0L
    internal val shaderInputState = ShaderInputState(SystemClock.uptimeMillis())

    // Wave 2A: scene-driven frame pacing (targetFps + batteryMode + system Battery Saver).
    @Volatile private var effectiveFps: Int = SHADER_TARGET_FPS
    @Volatile private var heavyEffectsOk: Boolean = true

    private fun updatePacing(doc: WidgetDocument) {
        effectiveFps = effectiveSceneFps(doc.scene.targetFps, doc.scene.batteryMode, isPowerSaveMode)
        heavyEffectsOk = sceneHeavyEffectsEnabled(doc.scene.batteryMode, isPowerSaveMode)
    }

    /** Whether the effect loop (shaders and/or particles) should tick. Particles run in eco mode
     *  at effectiveFps; only system Battery Saver pauses them. Shaders require heavyEffectsOk. */
    private fun effectLoopEnabled(): Boolean =
        (docHasLiveShaders && heavyEffectsOk) || (docHasParticles && !isPowerSaveMode)

    private val shaderFrameCallback =
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                shaderFrameScheduled = false
                if (!dreaming || (!docHasLiveShaders && !docHasParticles) || !effectLoopEnabled()) return
                if (shouldDrawThrottledFrame(frameTimeNanos, lastShaderDrawNanos, effectiveFps)) {
                    lastShaderDrawNanos = frameTimeNanos
                    dreamView?.invalidate()
                }
                scheduleShaderFrameIfNeeded()
            }
        }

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
                if (intent.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                    isPowerSaveMode = powerManager?.isPowerSaveMode == true
                    dreamView?.refreshPacing()
                    syncShaderLoop()
                }
                dreamView?.invalidateTelemetry()
                dreamView?.reloadIfNeeded(intent.action == ACTION_DREAM_UPDATED)
                dreamView?.invalidate()
            }
        }

    // Cross-surface scene bus: redraw when shared vars or events change.
    private val sceneVarListener: (String, String) -> Unit = { _, _ ->
        mainHandler.post { if (dreaming) dreamView?.invalidate() }
    }
    private val sceneEventListener: (SceneNamedEvent) -> Unit = {
        mainHandler.post { if (dreaming) dreamView?.invalidate() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = false
        window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        powerManager = getSystemService(PowerManager::class.java)
        isPowerSaveMode = powerManager?.isPowerSaveMode == true
        SceneBus.initPersistence(applicationContext)
        SceneBus.addVarListener(sceneVarListener)
        SceneBus.addEventListener(sceneEventListener)

        val v = DreamCanvasView(this)
        dreamView = v
        setContentView(v)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        dreaming = true
        isPowerSaveMode = powerManager?.isPowerSaveMode == true
        lastShaderDrawNanos = 0L
        dreamView?.reloadIfNeeded(force = true)
        if (!receiverRegistered) {
            val filter =
                IntentFilter().apply {
                    addAction(ACTION_DREAM_UPDATED)
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                }
            ContextCompat.registerReceiver(applicationContext, timeReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        scheduleNextTick()
        syncShaderLoop()
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        dreaming = false
        stopShaderLoop()
        mainHandler.removeCallbacks(tickRunnable)
        tickScheduled = false
        if (receiverRegistered) {
            runCatching { applicationContext.unregisterReceiver(timeReceiver) }
            receiverRegistered = false
        }
    }

    override fun onDestroy() {
        // Destroy-while-dreaming: onDreamingStopped may never fire, so unregister here too.
        if (receiverRegistered) {
            runCatching { applicationContext.unregisterReceiver(timeReceiver) }
            receiverRegistered = false
        }
        SceneBus.removeVarListener(sceneVarListener)
        SceneBus.removeEventListener(sceneEventListener)
        mainHandler.removeCallbacksAndMessages(null)
        dreamView?.shutdown()
        stopShaderLoop()
        super.onDestroy()
    }

    private fun syncShaderLoop() {
        if (dreaming && (docHasLiveShaders || docHasParticles) && effectLoopEnabled()) {
            scheduleShaderFrameIfNeeded()
        } else {
            stopShaderLoop()
        }
    }

    private fun scheduleShaderFrameIfNeeded() {
        if (shaderFrameScheduled || !dreaming || (!docHasLiveShaders && !docHasParticles) || !effectLoopEnabled()) return
        shaderFrameScheduled = true
        choreographer.postFrameCallback(shaderFrameCallback)
    }

    private fun stopShaderLoop() {
        if (!shaderFrameScheduled) return
        choreographer.removeFrameCallback(shaderFrameCallback)
        shaderFrameScheduled = false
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
        @Volatile private var activeDoc: WidgetDocument = AlloyApp.of(context).repository.loadActiveDreamOrDefault()
        @Volatile private var cachedTelemetry: FormulaContext? = null
        @Volatile private var lastTelemetryMs = 0L
        @Volatile private var telemetryInFlight = false
        @Volatile private var telemetryDestroyed = false
        private var telemetryDepFlags = 0
        private val telemetryExecutor =
            Executors.newSingleThreadExecutor { r -> Thread(r, "vw-dream-telemetry").apply { isDaemon = true } }
        private var lastTouchZones: List<RenderedLayerRect> = emptyList()
        private var lastTranslateX = 0f
        private var lastTranslateY = 0f
        private var downX = 0f
        private var downY = 0f
        private var downTime = 0L
        private val touchSlop by lazy { ViewConfiguration.get(context).scaledTouchSlop.toFloat() }

        fun invalidateTelemetry() {
            cachedTelemetry = null
            lastTelemetryMs = 0L
        }

        fun shutdown() {
            telemetryDestroyed = true
            telemetryExecutor.shutdownNow()
        }

        private fun currentTelemetry(nowMs: Long): FormulaContext {
            val cached = cachedTelemetry
            if (nowMs - lastTelemetryMs >= 1500L && !telemetryInFlight && !telemetryDestroyed) {
                lastTelemetryMs = nowMs
                telemetryInFlight = true
                val appCtx = context.applicationContext
                val app = AlloyApp.of(appCtx)
                val flags = telemetryDepFlags
                runCatching {
                    telemetryExecutor.execute {
                        try {
                            if (!telemetryDestroyed) {
                                val fresh = OfflineTelemetry.collect(appCtx, app.repository, app.networkStore, depFlags = flags)
                                if (!telemetryDestroyed) {
                                    cachedTelemetry = fresh
                                    mainHandler.post { if (dreaming && !telemetryDestroyed) dreamView?.invalidate() }
                                }
                            }
                        } catch (t: Throwable) {
                            android.util.Log.e("AlloyDream", "telemetry collect failed", t)
                        } finally {
                            telemetryInFlight = false
                        }
                    }
                }.onFailure { telemetryInFlight = false }
            }
            return cached ?: FormulaContext()
        }

        fun refreshPacing() {
            updatePacing(activeDoc)
        }

        fun reloadIfNeeded(force: Boolean) {
            if (!force) return
            val repo = AlloyApp.of(context).repository
            activeDoc = repo.loadActiveDreamOrDefault()
            cachedTelemetry = null
            SceneBus.seedSceneVarDefaults(activeDoc.globals, context.applicationContext)
            val deps = FormulaAnalyzer.analyze(activeDoc)
            telemetryDepFlags = deps.flags
            needsSeconds = deps.needsSeconds
            docHasLiveShaders = deps.hasShaders
            docHasParticles = hasParticleLayer(activeDoc.root)
            updatePacing(activeDoc)
            syncShaderLoop()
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

            val nowMs = System.currentTimeMillis()
            val rawTelemetry = currentTelemetry(nowMs)
            val liveMedia = VulcanNotificationListener.latestMedia
            val audioFft =
                if ((docHasLiveShaders || docHasParticles) && liveMedia.playing) {
                    AnimationEvaluator.synthesizeAudioSpectrum(32, nowMs, true)
                } else {
                    emptyList()
                }
            val preCtx = rawTelemetry.copy(nowMs = nowMs, darkMode = true, mediaPlaying = liveMedia.playing, audioFft = audioFft)
            val baseCtx =
                if (docHasLiveShaders || docHasParticles) {
                    preCtx.copy(shaderInputs = shaderInputState.snapshot(preCtx, SystemClock.uptimeMillis()))
                } else {
                    preCtx
                }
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

            fun buildCtx(): FormulaContext {
                val base = OfflineTelemetry.collect(context, repo, app.networkStore).copy(darkMode = true)
                val merged = LinkedHashMap<String, String>(base.globals)
                for (g in activeDoc.globals) merged[g.name] = g.value
                return base.copy(globals = merged)
            }

            val runSteps = {
                var docChanged = false
                var stateChanged = false
                var launchedActivity = false
                for (step in steps) {
                    val common =
                        TouchActionExecutor.executeCommonStep(
                            context = context.applicationContext,
                            step = step,
                            formulaContextProvider = { buildCtx() },
                            onMediaDispatched = {
                                mainHandler.postDelayed({
                                    if (!dreaming) return@postDelayed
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
                                val value =
                                    if (step.arg.contains('$') || step.arg.contains("{{")) {
                                        FormulaEngine.evalTemplate(step.arg, buildCtx())
                                    } else {
                                        step.arg
                                    }
                                activeDoc = activeDoc.withGlobalValue(step.target, value)
                                docChanged = true
                            }
                        }
                        TouchActionType.MATH_GLOBAL -> {
                            val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                            if (g != null) {
                                val argExpr =
                                    if (step.arg.contains('$') || step.arg.contains("{")) {
                                        FormulaEngine.evalTemplate(step.arg, buildCtx())
                                    } else {
                                        step.arg
                                    }
                                val nextVal = SceneBus.applyMathExpression(g.value, argExpr)
                                if (nextVal != g.value) {
                                    activeDoc = activeDoc.withGlobalValue(g.name, nextVal)
                                    docChanged = true
                                }
                            }
                        }
                        TouchActionType.REFRESH -> {
                            NetworkSyncWorker.enqueueOneShot(context)
                            stateChanged = true
                        }
                        else -> Unit
                    }
                }
                if (docChanged) {
                    if (repo.loadActiveDream() != null) {
                        repo.saveActiveDream(activeDoc)
                    } else if (repo.loadActiveWallpaper()?.id == activeDoc.id) {
                        repo.saveActiveWallpaper(activeDoc)
                    }
                }
                if (docChanged || stateChanged) mainHandler.post { invalidate() }
                if (launchedActivity) mainHandler.post { wakeUp() }
            }
            if (needsAsync) {
                Thread(
                    {
                        try {
                            runSteps()
                        } catch (t: Throwable) {
                            android.util.Log.e("AlloyDream", "vw-dream-flow failed", t)
                        }
                    },
                    "vw-dream-flow",
                ).start()
            } else {
                runSteps()
            }
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    downTime = SystemClock.uptimeMillis()
                    if ((docHasLiveShaders || docHasParticles) && width > 0 && height > 0) {
                        shaderInputState.recordTouch(event.x / width.toFloat(), event.y / height.toFloat(), downTime)
                        invalidate()
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val dist = hypot(event.x - downX, event.y - downY)
                    if (dist <= touchSlop && SystemClock.uptimeMillis() - downTime < 500L) {
                        performClick()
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
