package dev.vulcanlauncher.alloy.host

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.SurfaceHolder
import android.view.ViewConfiguration
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.data.VulcanNotificationListener
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.AnimationEvaluator
import dev.vulcanlauncher.alloy.model.AnimTrigger
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.model.childrenOf
import dev.vulcanlauncher.alloy.model.ScaleMode
import dev.vulcanlauncher.alloy.model.SceneRippleMath
import dev.vulcanlauncher.alloy.model.ShaderInputState
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.collectParticleLayers
import dev.vulcanlauncher.alloy.model.hasParticleLayer
import dev.vulcanlauncher.alloy.model.normalizeBatteryMode
import dev.vulcanlauncher.alloy.model.shouldDrawThrottledFrame
import dev.vulcanlauncher.alloy.model.withGlobalValue
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.render.RenderedLayerRect
import dev.vulcanlauncher.alloy.render.SceneRippleRenderer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Wave 2A: effective wallpaper/dream frame rate from the scene's [targetFps] (clamped 10..60),
 * [batteryMode] ("eco" caps at 15; "auto"/"full" drop to 15 under system Battery Saver) and
 * [isPowerSaveMode]. Pure JVM — shared by VulcanWallpaperService and VulcanDreamService.
 */
internal fun effectiveSceneFps(targetFps: Int, batteryMode: String, isPowerSaveMode: Boolean): Int {
    val clamped = targetFps.coerceIn(10, 60)
    return when {
        normalizeBatteryMode(batteryMode) == "eco" -> minOf(clamped, 15)
        isPowerSaveMode -> minOf(clamped, 15)
        else -> clamped
    }
}

/**
 * Wave 2A: whether heavy continuous effects (live GPU shaders, gyro tilt) may run under the
 * scene's [batteryMode] — "eco" always disables them; "auto"/"full" disable them in Battery Saver.
 * Pure JVM.
 */
internal fun sceneHeavyEffectsEnabled(batteryMode: String, isPowerSaveMode: Boolean): Boolean =
    normalizeBatteryMode(batteryMode) != "eco" && !isPowerSaveMode

/**
 * Native KLWP-style Live Wallpaper Engine powered by the exact same `vwgt-2` scene graph,
 * `FormulaEngine`, and `CanvasRenderer` as Alloy home-screen widgets.
 *
 * Battery & privacy rules:
 * - Renders at 0 fps when invisible (screen off or covered by an app) and unregisters gyro immediately.
 * - Runs 60fps `Choreographer` frames ONLY while actively animating (scroll settling, global/unlock
 *   transitions, continuous `loop` animations, or gyro tilt). Otherwise draws purely on demand.
 * - Zero background network calls unless `offlineOnly == false` and the active wallpaper declares
 *   weather/API/RSS formulas.
 */
class VulcanWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VulcanWallpaperEngine()

    inner class VulcanWallpaperEngine : Engine(), Choreographer.FrameCallback, SensorEventListener {
        private val mainHandler = Handler(Looper.getMainLooper())
        private val choreographer: Choreographer = Choreographer.getInstance()
        private val flowExecutor =
            Executors.newSingleThreadExecutor { r -> Thread(r, "vw-wp-flow").apply { isDaemon = true } }
        private val telemetryExecutor =
            Executors.newSingleThreadExecutor { r -> Thread(r, "vw-wp-telemetry").apply { isDaemon = true } }
        private val telemetryInFlight = AtomicBoolean(false)
        private var flowPassInFlight = false
        private var flowPassGeneration = 0L
        private var visible = false
        private var destroyed = false
        private var frameScheduled = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0

        @Volatile private var activeDoc: WidgetDocument = AlloyApp.of(applicationContext).repository.loadActiveWallpaperOrDefault()
        @Volatile private var cachedTelemetry: FormulaContext? = null
        @Volatile private var hasTelemetry = false
        @Volatile private var lastTelemetryMs = 0L
        private var lastTouchZones: List<RenderedLayerRect> = emptyList()

        // Multi-screen launcher scroll & shade zoom (smoothly settled for silky parallax)
        private var targetScrollX = 0.5f
        private var smoothScrollX = 0.5f
        private var scrollY = 0f
        private var targetZoom = 0f
        private var smoothZoom = 0f
        private var detectedScreenCount = 3

        // Off-draw-path WallpaperColors extraction (API 27+ Material You & light/dark launcher text)
        private var colorThread: HandlerThread? = null
        private var colorHandler: Handler? = null
        @Volatile private var cachedWallpaperColors: Any? = null
        @Volatile private var lastNotifiedColors: Any? = null
        @Volatile private var docVersion = 0L
        @Volatile private var lastNotifiedDocVersion = -1L
        @Volatile private var hasRenderedFrame = false
        @Volatile private var lastRenderedContext: FormulaContext? = null
        @Volatile private var lastColorSampleMs = 0L
        @Volatile private var colorSampleDueAfterDraw = false
        private val colorSampleRunnable =
            Runnable {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    computeWallpaperColorsOffThread()
                }
            }

        // Gyroscope tilt (-1..1, low-pass filtered)
        private var gyroX = 0f
        private var gyroY = 0f
        private var gyroRegistered = false
        private var sensorManager: SensorManager? = null

        // Real-time audio FFT sampler for KLWP music visualizers (only active when visible & needed)
        private val audioSampler by lazy { AudioVisualizerSampler(applicationContext) }
        private var docNeedsAudioFft = false
        private var docNeedsMedia = false
        private var docDepFlags = 0
        private var docHasLiveShaders = false
        private var docHasParticles = false
        private var docParticlesNeedGyro = false
        private var docParticlesNeedAudio = false
        private var isPowerSaveMode = false
        private var powerManager: PowerManager? = null
        private var lastShaderDrawNanos = 0L
        internal val shaderInputState = ShaderInputState(SystemClock.uptimeMillis())

        // Cross-surface scene bus (opt-in widget tap ripple & shared scene formulas)
        private var docNeedsSceneTap = false
        @Volatile private var activeRippleTap: SceneTapEvent? = null
        private var drewRippleOnLastFrame = false
        private val sceneTapListener: (SceneTapEvent) -> Unit = { ev ->
            // A widget tap also drives the shaders' touch input (recordTouch centres unknown positions).
            shaderInputState.recordTouch(ev.xNorm, ev.yNorm, SystemClock.uptimeMillis())
            if (!destroyed && visible && (activeDoc.scene.ripple || docNeedsSceneTap)) {
                activeRippleTap = ev
                mainHandler.post { if (!destroyed && visible) scheduleNextFrame() }
            }
        }

        // Shared scene vars & named events: any surface mutating them invalidates and redraws us.
        private val sceneVarListener: (String, String) -> Unit = { _, _ -> onSceneStateChanged() }
        private val sceneEventListener: (SceneNamedEvent) -> Unit = {
            onSceneStateChanged()
            // Wave 3B: wake the Choreographer loop for event-triggered animations
            if (!destroyed && visible && AnimationEvaluator.hasEventAnimations(activeDoc.root)) {
                mainHandler.post { if (!destroyed && visible) scheduleNextFrame() }
            }
        }

        // Wave 3B: tracks whether an event animation is currently within its active duration.
        private var eventAnimActiveUntilMs = 0L

        private fun onSceneStateChanged() {
            if (destroyed) return
            mainHandler.post {
                if (destroyed || !visible) return@post
                // If the doc has event animations, keep the loop running for their duration
                val hasEvents = AnimationEvaluator.hasEventAnimations(activeDoc.root)
                if (hasEvents) {
                    val snapshot = SceneBus.snapshot()
                    if (snapshot.lastEventMs > 0L) {
                        val maxDur = collectMaxEventDuration(activeDoc.root)
                        eventAnimActiveUntilMs = snapshot.lastEventMs + maxDur
                    }
                }
                invalidateTelemetryAndDraw(startAnimLoop = hasEvents)
                runWallpaperFlows()
            }
        }

        /** Returns the maximum durationMs across all EVENT-triggered animations in the tree. */
        private fun collectMaxEventDuration(layer: WidgetLayer): Long {
            var maxDur = 0L
            for (a in layer.transform.animations) {
                if (a.trigger == AnimTrigger.EVENT) {
                    val d = a.durationMs.coerceAtLeast(1).toLong()
                    if (d > maxDur) maxDur = d
                }
            }
            for (c in layer.childrenOf()) {
                val childMax = collectMaxEventDuration(c)
                if (childMax > maxDur) maxDur = childMax
            }
            return maxDur
        }

        /** Runs the wallpaper's declarative flows; a fire=false pass then moves baselines past any
         * state our own flow actions just changed so flows can never cascade into themselves. */
        private fun runWallpaperFlows() {
            if (isPreview || destroyed) return
            if (!hasTelemetry) return
            val doc = activeDoc
            if (doc.flows.isEmpty()) return
            if (flowPassInFlight) return
            flowPassInFlight = true
            val passGen = ++flowPassGeneration
            val appCtx = applicationContext
            val actions = ArrayList<TouchAction>()
            FlowRunner.runForWallpaper(appCtx, doc, buildFormulaContext(), fire = true) { actions += it }
            if (actions.isEmpty()) {
                FlowRunner.runForWallpaper(appCtx, activeDoc, buildFormulaContext(), fire = false) { }
                flowPassInFlight = false
                return
            }
            val pending = AtomicInteger(actions.size)
            var dispatchDone = false
            fun finishPass() {
                if (passGen != flowPassGeneration) return
                if (destroyed) {
                    flowPassInFlight = false
                    return
                }
                FlowRunner.runForWallpaper(appCtx, activeDoc, buildFormulaContext(), fire = false) { }
                flowPassInFlight = false
            }
            fun actionDone() {
                if (pending.decrementAndGet() == 0 && dispatchDone) finishPass()
            }
            for (action in actions) {
                if (destroyed) break
                executeTouchAction(action) { actionDone() }
            }
            dispatchDone = true
            if (pending.get() == 0) finishPass()
        }

        // Smooth KLWP animations (unlock + global switch + formula transitions)
        private var unlockStartMs = 0L
        private var unlockProgress = 1f
        private var animatedGlobalDurations: Map<String, Int> = emptyMap()
        private val globalAnimCurrent = ConcurrentHashMap<String, Float>()
        private val globalAnimTarget = ConcurrentHashMap<String, Float>()
        private var animatedFormulaDurations: Map<String, Int> = emptyMap()
        private val formulaAnimCurrent = ConcurrentHashMap<String, Float>()
        private val formulaAnimTarget = ConcurrentHashMap<String, Float>()
        private var lastFrameNanos = 0L

        // Tap detection on live wallpaper surface (deduped between onTouchEvent and COMMAND_TAP)
        private var downX = 0f
        private var downY = 0f
        private var downTime = 0L
        private var lastTapHandledMs = 0L
        private val touchSlop by lazy { ViewConfiguration.get(applicationContext).scaledTouchSlop.toFloat() }

        private var receiverRegistered = false
        private val systemReceiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        ACTION_WALLPAPER_UPDATED -> reloadDocument(resetAnim = false)
                        ACTION_TORCH_CHANGED -> invalidateTelemetryAndDraw(startAnimLoop = false)
                        ACTION_MEDIA_CHANGED -> {
                            syncAudioVisualizer()
                            invalidateTelemetryAndDraw(startAnimLoop = true)
                        }
                        PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                            isPowerSaveMode = powerManager?.isPowerSaveMode == true
                            syncGyroSubscription()
                            syncAudioVisualizer()
                            if (!needsContinuousLoop()) stopFrameLoop()
                            invalidateTelemetryAndDraw(startAnimLoop = needsContinuousLoop())
                        }
                        Intent.ACTION_USER_PRESENT -> {
                            unlockStartMs = SystemClock.uptimeMillis()
                            unlockProgress = 0f
                            invalidateTelemetryAndDraw(startAnimLoop = true)
                        }
                        Intent.ACTION_TIME_TICK,
                        Intent.ACTION_TIME_CHANGED,
                        Intent.ACTION_TIMEZONE_CHANGED,
                        Intent.ACTION_BATTERY_CHANGED,
                        -> invalidateTelemetryAndDraw(startAnimLoop = false)
                    }
                }
            }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            setOffsetNotificationsEnabled(true)
            sensorManager = getSystemService(SensorManager::class.java)
            if (!isPreview) SceneBus.onWallpaperEngineCreated()
            SceneBus.initPersistence(applicationContext)
            SceneBus.addTapListener(sceneTapListener)
            SceneBus.addEventListener(sceneEventListener)
            SceneBus.addVarListener(sceneVarListener)
            powerManager = getSystemService(PowerManager::class.java)
            isPowerSaveMode = powerManager?.isPowerSaveMode == true
            reloadDocument(resetAnim = true)
            registerReceivers()
        }

        private fun registerReceivers() {
            if (receiverRegistered) return
            val filter =
                IntentFilter().apply {
                    addAction(ACTION_WALLPAPER_UPDATED)
                    addAction(ACTION_TORCH_CHANGED)
                    addAction(ACTION_MEDIA_CHANGED)
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                }
            ContextCompat.registerReceiver(applicationContext, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }

        private fun reloadDocument(resetAnim: Boolean) {
            val repo = AlloyApp.of(applicationContext).repository
            val loaded = repo.loadActiveWallpaperOrDefault()
            // Wallpapers default to FILL full-screen unless explicitly RESPONSIVE
            activeDoc =
                if (loaded.kind == DocumentKind.WALLPAPER && loaded.scaleMode == ScaleMode.FIT) {
                    loaded.copy(scaleMode = ScaleMode.FILL)
                } else {
                    loaded
                }
            detectedScreenCount = activeDoc.screenCount.coerceAtLeast(1)
            SceneBus.seedSceneVarDefaults(activeDoc.globals, applicationContext)
            if (resetAnim) {
                val defScroll =
                    if (detectedScreenCount > 1) {
                        ((activeDoc.defaultScreen - 1).coerceIn(0, detectedScreenCount - 1)).toFloat() / (detectedScreenCount - 1).toFloat()
                    } else 0.5f
                targetScrollX = defScroll
                smoothScrollX = defScroll
            }
            animatedGlobalDurations = AnimationEvaluator.collectAnimatedGlobals(activeDoc.root)
            for (g in activeDoc.globals) {
                val target = if (g.value.equals("true", true) || g.value == "1") 1f else 0f
                if (resetAnim || !globalAnimCurrent.containsKey(g.name)) {
                    globalAnimCurrent[g.name] = target
                }
                globalAnimTarget[g.name] = target
            }
            animatedFormulaDurations = AnimationEvaluator.collectAnimatedFormulas(activeDoc.root)
            if (resetAnim) {
                formulaAnimCurrent.clear()
                formulaAnimTarget.clear()
            } else {
                formulaAnimCurrent.keys.retainAll(animatedFormulaDurations.keys)
                formulaAnimTarget.keys.retainAll(animatedFormulaDurations.keys)
            }
            val docDeps = FormulaAnalyzer.analyze(activeDoc)
            docDepFlags = docDeps.flags
            docNeedsMedia = docDeps.needsMedia
            docHasLiveShaders = docDeps.hasShaders
            docHasParticles = hasParticleLayer(activeDoc.root)
            val particleLayers = if (docHasParticles) collectParticleLayers(activeDoc.root) else emptyList()
            docParticlesNeedGyro = particleLayers.any { it.gyroReact }
            docParticlesNeedAudio = particleLayers.any { it.audioReact }
            docNeedsAudioFft =
                AnimationEvaluator.hasAudioVisualizer(activeDoc.root) ||
                    docDeps.needsAudioFft ||
                    docHasLiveShaders ||
                    docParticlesNeedAudio
            docNeedsSceneTap = docDeps.needsSceneTap
            if (!isPreview && Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
                val bgArgb = FormulaEngine.evalColorInt(activeDoc.background.fill.color, lastRenderedContext ?: FormulaContext(), Color.BLACK)
                SceneBridge.publishWallpaperColors(applicationContext, bgArgb)
            }
            syncGyroSubscription()
            syncAudioVisualizer()
            docVersion++
            colorSampleDueAfterDraw = true
            invalidateTelemetryAndDraw(startAnimLoop = true)
            scheduleColorSample(delayMs = 220L)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            if (cachedWallpaperColors == null) colorSampleDueAfterDraw = true
            invalidateTelemetryAndDraw(startAnimLoop = false)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                isPowerSaveMode = powerManager?.isPowerSaveMode == true
                lastFrameNanos = 0L
                lastShaderDrawNanos = 0L
                syncGyroSubscription()
                syncAudioVisualizer()
                invalidateTelemetryAndDraw(startAnimLoop = needsContinuousLoop())
                runWallpaperFlows()
            } else {
                stopFrameLoop()
                unregisterGyro()
                audioSampler.stop()
                activeRippleTap = null
                drewRippleOnLastFrame = false
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int,
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            targetScrollX = xOffset.coerceIn(0f, 1f)
            scrollY = yOffset.coerceIn(0f, 1f)
            if (xOffsetStep > 0.01f && xOffsetStep <= 1f) {
                val inferred = (1f / xOffsetStep).roundToInt() + 1
                if (inferred in 1..9) detectedScreenCount = maxOf(inferred, activeDoc.screenCount)
            }
            if (visible) scheduleNextFrame()
        }

        override fun onZoomChanged(zoom: Float) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                super.onZoomChanged(zoom)
            }
            targetZoom = zoom.coerceIn(0f, 1f)
            if (visible) scheduleNextFrame()
        }

        @RequiresApi(Build.VERSION_CODES.O_MR1)
        override fun onComputeColors(): WallpaperColors? {
            (cachedWallpaperColors as? WallpaperColors)?.let { return it }
            scheduleColorSample(delayMs = 80L)
            val bgArgb = FormulaEngine.evalColorInt(activeDoc.background.fill.color, lastRenderedContext ?: FormulaContext(), Color.BLACK)
            return WallpaperColors(Color.valueOf(bgArgb), null, null)
        }

        private fun ensureColorHandler(): Handler? {
            if (destroyed || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
            colorHandler?.let { return it }
            val thread = HandlerThread("alloy-wp-colors").apply { start() }
            colorThread = thread
            return Handler(thread.looper).also { colorHandler = it }
        }

        private fun scheduleColorSample(delayMs: Long) {
            if (destroyed || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
            val h = ensureColorHandler() ?: return
            h.removeCallbacks(colorSampleRunnable)
            h.postDelayed(colorSampleRunnable, delayMs)
        }

        private fun computeWallpaperColorsOffThread() {
            if (destroyed || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
            val h = colorHandler ?: return
            val doc = activeDoc
            val sampledVersion = docVersion
            val wPx = surfaceWidth
            val hPx = surfaceHeight
            val aspectW = if (wPx > 0 && hPx > 0) wPx.toFloat() else doc.designWidthDp
            val aspectH = if (wPx > 0 && hPx > 0) hPx.toFloat() else doc.designHeightDp
            val maxSide = maxOf(aspectW, aspectH).coerceAtLeast(1f)
            val sampleW = ((aspectW / maxSide) * COLOR_SAMPLE_MAX_PX).roundToInt().coerceIn(32, COLOR_SAMPLE_MAX_PX)
            val sampleH = ((aspectH / maxSide) * COLOR_SAMPLE_MAX_PX).roundToInt().coerceIn(32, COLOR_SAMPLE_MAX_PX)
            lastColorSampleMs = SystemClock.uptimeMillis()

            val surface = surfaceHolder?.surface
            if (hasRenderedFrame && surface != null && surface.isValid) {
                val copyBmp = Bitmap.createBitmap(sampleW, sampleH, Bitmap.Config.ARGB_8888)
                val requested =
                    runCatching {
                        PixelCopy.request(
                            surface,
                            copyBmp,
                            { result ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                    if (result == PixelCopy.SUCCESS && !destroyed) {
                                        val colors = runCatching { WallpaperColors.fromBitmap(copyBmp) }.getOrNull()
                                        copyBmp.recycle()
                                        if (colors != null) applyComputedColors(colors, sampledVersion)
                                    } else {
                                        copyBmp.recycle()
                                        if (!destroyed) renderFallbackColorsOffThread(doc, sampledVersion, wPx, hPx)
                                    }
                                } else {
                                    copyBmp.recycle()
                                }
                            },
                            h,
                        )
                        true
                    }.getOrDefault(false)
                if (requested) return
                copyBmp.recycle()
            }
            renderFallbackColorsOffThread(doc, sampledVersion, wPx, hPx)
        }

        private fun renderFallbackColorsOffThread(
            doc: WidgetDocument,
            sampledVersion: Long,
            wPx: Int,
            hPx: Int,
        ) {
            if (destroyed || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
            val app = AlloyApp.of(applicationContext)
            val repo = app.repository
            val density = resources.displayMetrics.density.coerceIn(1f, 4f)
            val wDp = if (wPx > 0) wPx / density else doc.designWidthDp
            val hDp = if (hPx > 0) hPx / density else doc.designHeightDp
            val sampleDensity = (COLOR_SAMPLE_MAX_PX.toFloat() / maxOf(wDp, hDp).coerceAtLeast(1f)).coerceIn(0.12f, 1f)
            val ctx = lastRenderedContext ?: FormulaContext(isWallpaper = true)
            val rendered =
                runCatching {
                    CanvasRenderer.renderToBitmap(
                        doc = doc,
                        ctx = ctx,
                        widthDp = wDp,
                        heightDp = hDp,
                        density = sampleDensity,
                        imageResolver = { key -> repo.loadAssetBitmap(key) },
                        fontResolver = { key -> repo.loadCustomFont(key) },
                    )
                }.getOrNull() ?: return
            val colors = runCatching { WallpaperColors.fromBitmap(rendered.bitmap) }.getOrNull()
            rendered.bitmap.recycle()
            if (colors != null && !destroyed) {
                applyComputedColors(colors, sampledVersion)
            }
        }

        @RequiresApi(Build.VERSION_CODES.O_MR1)
        private fun applyComputedColors(next: WallpaperColors, sampledVersion: Long) {
            cachedWallpaperColors = next
            val prev = lastNotifiedColors as? WallpaperColors
            val docChanged = sampledVersion != lastNotifiedDocVersion
            if (!docChanged && !wallpaperColorsDiffer(prev, next)) return
            lastNotifiedColors = next
            lastNotifiedDocVersion = sampledVersion
            if (!isPreview) {
                SceneBridge.publishWallpaperColors(
                    context = applicationContext,
                    primaryArgb = next.primaryColor.toArgb(),
                    secondaryArgb = next.secondaryColor?.toArgb(),
                    tertiaryArgb = next.tertiaryColor?.toArgb(),
                )
            }
            mainHandler.post {
                if (!destroyed) {
                    runCatching { notifyColorsChanged() }
                }
            }
        }

        @RequiresApi(Build.VERSION_CODES.O_MR1)
        private fun wallpaperColorsDiffer(prev: WallpaperColors?, next: WallpaperColors): Boolean {
            if (prev == null) return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && prev.colorHints != next.colorHints) return true
            if (colorChannelDiff(prev.primaryColor, next.primaryColor) > COLOR_DIFF_THRESHOLD) return true
            if (colorChannelDiff(prev.secondaryColor, next.secondaryColor) > COLOR_DIFF_THRESHOLD) return true
            if (colorChannelDiff(prev.tertiaryColor, next.tertiaryColor) > COLOR_DIFF_THRESHOLD) return true
            return false
        }

        private fun colorChannelDiff(a: Color?, b: Color?): Int {
            if (a == null && b == null) return 0
            if (a == null || b == null) return 255
            val ai = a.toArgb()
            val bi = b.toArgb()
            val dr = abs(Color.red(ai) - Color.red(bi))
            val dg = abs(Color.green(ai) - Color.green(bi))
            val db = abs(Color.blue(ai) - Color.blue(bi))
            return maxOf(dr, maxOf(dg, db))
        }

        override fun onCommand(
            action: String?,
            x: Int,
            y: Int,
            z: Int,
            extras: Bundle?,
            resultRequested: Boolean,
        ): Bundle? {
            if (action == WallpaperManager.COMMAND_TAP) {
                val now = SystemClock.uptimeMillis()
                recordShaderTouch(x.toFloat(), y.toFloat(), now)
                if (now - lastTapHandledMs > 160L) {
                    lastTapHandledMs = now
                    handleTap(x.toFloat(), y.toFloat())
                }
            }
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        override fun onTouchEvent(event: MotionEvent) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    downTime = SystemClock.uptimeMillis()
                    recordShaderTouch(event.x, event.y, downTime)
                }
                MotionEvent.ACTION_UP -> {
                    val dist = hypot(event.x - downX, event.y - downY)
                    val dur = SystemClock.uptimeMillis() - downTime
                    if (dist <= touchSlop && dur < 500L) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastTapHandledMs > 160L) {
                            lastTapHandledMs = now
                            handleTap(event.x, event.y)
                        }
                    }
                }
            }
            super.onTouchEvent(event)
        }

        private fun recordShaderTouch(px: Float, py: Float, nowMs: Long) {
            if ((!docHasLiveShaders && !docHasParticles) || surfaceWidth <= 0 || surfaceHeight <= 0) return
            shaderInputState.recordTouch(px / surfaceWidth.toFloat(), py / surfaceHeight.toFloat(), nowMs)
            if (visible && isPowerSaveMode) drawFrame()
        }

        private fun handleTap(px: Float, py: Float) {
            val density = resources.displayMetrics.density.coerceAtLeast(1f)
            val dpX = px / density
            val dpY = py / density
            val hit = lastTouchZones.firstOrNull { it.rectDp.contains(dpX, dpY) } ?: return
            executeTouchAction(hit.touch)
        }

        private fun executeTouchAction(action: TouchAction, onComplete: (() -> Unit)? = null): Boolean {
            if (isPreview) {
                onComplete?.invoke()
                return false
            }
            val steps =
                buildList {
                    add(action)
                    addAll(action.chain.take(4))
                }
            if (steps.any { it.haptic }) {
                TouchActionExecutor.performTapHaptic(applicationContext)
            }
            val app = AlloyApp.of(applicationContext)
            val repo = app.repository
            val needsAsync = steps.any { it.type == TouchActionType.API_CALL }
            val docChanged = AtomicBoolean(false)
            val stateChanged = AtomicBoolean(false)

            // Engine state (activeDoc, animation maps) may only be mutated on the main thread.
            fun applyStep(step: TouchAction) {
                val common =
                    TouchActionExecutor.executeCommonStep(
                        context = applicationContext,
                        step = step,
                        formulaContextProvider = { buildFormulaContext() },
                        onMediaDispatched = {
                            // Reconcile authoritative MediaSession state shortly after transport dispatch
                            mainHandler.postDelayed({
                                if (destroyed) return@postDelayed
                                VulcanNotificationListener.refreshMediaSnapshot(applicationContext)
                                invalidateTelemetryAndDraw(startAnimLoop = true)
                            }, 180L)
                            mainHandler.postDelayed({
                                if (destroyed) return@postDelayed
                                VulcanNotificationListener.refreshMediaSnapshot(applicationContext)
                                invalidateTelemetryAndDraw(startAnimLoop = true)
                            }, 550L)
                        },
                    )
                if (common.handled) {
                    if (common.stateChanged) stateChanged.set(true)
                    return
                }
                when (step.type) {
                    TouchActionType.OPEN_EDITOR -> Unit
                    TouchActionType.TOGGLE_GLOBAL -> {
                        val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                        if (g != null) {
                            val isOn = g.value.equals("true", true) || g.value == "1"
                            val nextVal = if (isOn) "false" else "true"
                            activeDoc = activeDoc.withGlobalValue(g.name, nextVal)
                            globalAnimTarget[g.name] = if (isOn) 0f else 1f
                            if (!globalAnimCurrent.containsKey(g.name)) globalAnimCurrent[g.name] = if (isOn) 1f else 0f
                            docChanged.set(true)
                        }
                    }
                    TouchActionType.CYCLE_GLOBAL -> {
                        val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                        if (g != null && g.options.isNotEmpty()) {
                            val idx = g.options.indexOfFirst { it.equals(g.value, true) }
                            val nextVal = g.options[(idx + 1) % g.options.size]
                            activeDoc = activeDoc.withGlobalValue(g.name, nextVal)
                            docChanged.set(true)
                        }
                    }
                    TouchActionType.SET_GLOBAL -> {
                        if (step.target.isNotBlank()) {
                            val value =
                                if (step.arg.contains('$') || step.arg.contains("{{")) {
                                    FormulaEngine.evalTemplate(step.arg, buildFormulaContext())
                                } else {
                                    step.arg
                                }
                            activeDoc = activeDoc.withGlobalValue(step.target, value)
                            globalAnimTarget[step.target] = if (value.equals("true", true) || value == "1") 1f else 0f
                            docChanged.set(true)
                        }
                    }
                    TouchActionType.MATH_GLOBAL -> {
                        val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                        if (g != null) {
                            val argExpr =
                                if (step.arg.contains('$') || step.arg.contains("{")) {
                                    FormulaEngine.evalTemplate(step.arg, buildFormulaContext())
                                } else {
                                    step.arg
                                }
                            val nextVal = SceneBus.applyMathExpression(g.value, argExpr)
                            if (nextVal != g.value) {
                                activeDoc = activeDoc.withGlobalValue(g.name, nextVal)
                                docChanged.set(true)
                            }
                        }
                    }
                    TouchActionType.REFRESH -> {
                        val prefs = repo.loadPrefs()
                        if (!prefs.offlineOnly) {
                            NetworkSyncWorker.enqueueOneShot(applicationContext)
                        }
                        stateChanged.set(true)
                    }
                    else -> Unit
                }
            }

            fun finish() {
                if (docChanged.get()) {
                    repo.saveActiveWallpaper(activeDoc)
                    colorSampleDueAfterDraw = true
                }
                if (docChanged.get() || stateChanged.get()) {
                    mainHandler.post { if (!destroyed) invalidateTelemetryAndDraw(startAnimLoop = true) }
                }
                onComplete?.invoke()
            }

            if (needsAsync) {
                val scheduled =
                    runCatching {
                        flowExecutor.execute {
                            try {
                                for (step in steps) {
                                    if (destroyed) break
                                    if (step.type == TouchActionType.API_CALL) {
                                        val common =
                                            TouchActionExecutor.executeCommonStep(
                                                context = applicationContext,
                                                step = step,
                                                formulaContextProvider = { buildFormulaContext() },
                                            )
                                        if (common.handled && common.stateChanged) stateChanged.set(true)
                                    } else {
                                        val latch = CountDownLatch(1)
                                        mainHandler.post {
                                            try {
                                                if (!destroyed) applyStep(step)
                                            } catch (t: Throwable) {
                                                android.util.Log.e("AlloyWallpaper", "flow step failed", t)
                                            } finally {
                                                latch.countDown()
                                            }
                                        }
                                        latch.await(3, TimeUnit.SECONDS)
                                    }
                                }
                            } catch (t: Throwable) {
                                android.util.Log.e("AlloyWallpaper", "vw-wp-flow failed", t)
                            } finally {
                                mainHandler.post {
                                    if (!destroyed) finish() else onComplete?.invoke()
                                }
                            }
                        }
                    }.isSuccess
                if (!scheduled) onComplete?.invoke()
                return scheduled
            } else {
                for (step in steps) applyStep(step)
                finish()
                return false
            }
        }

        private fun syncGyroSubscription() {
            val batteryMode = normalizeBatteryMode(activeDoc.scene.batteryMode)
            val heavyOk = sceneHeavyEffectsEnabled(batteryMode, isPowerSaveMode)
            val needsGyro =
                visible && batteryMode != "eco" &&
                    (AnimationEvaluator.hasGyroAnimations(activeDoc.root) ||
                        FormulaAnalyzer.analyze(activeDoc).needsGyro ||
                        (docHasLiveShaders && heavyOk) ||
                        (docHasParticles && docParticlesNeedGyro && heavyOk))
            if (needsGyro && !gyroRegistered) {
                val sm = sensorManager ?: return
                val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                if (sensor != null) {
                    sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
                    gyroRegistered = true
                }
            } else if (!needsGyro && gyroRegistered) {
                unregisterGyro()
            }
        }

        private fun unregisterGyro() {
            if (!gyroRegistered) return
            runCatching { sensorManager?.unregisterListener(this) }
            gyroRegistered = false
        }

        private fun syncAudioVisualizer() {
            val shaderOnlyAudio = (docHasLiveShaders || docParticlesNeedAudio) && !AnimationEvaluator.hasAudioVisualizer(activeDoc.root) && !FormulaAnalyzer.analyze(activeDoc).needsAudioFft
            if (visible && docNeedsAudioFft && !(shaderOnlyAudio && isPowerSaveMode)) {
                audioSampler.start()
            } else {
                audioSampler.stop()
            }
        }

        override fun onSensorChanged(event: SensorEvent) {
            val (nx, ny) =
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        val rx = (event.values.getOrNull(1) ?: 0f) * 2.2f
                        val ry = (event.values.getOrNull(0) ?: 0f) * 2.2f
                        rx.coerceIn(-1f, 1f) to ry.coerceIn(-1f, 1f)
                    }
                    else -> {
                        val ax = -(event.values.getOrNull(0) ?: 0f) / 6f
                        val ay = ((event.values.getOrNull(1) ?: 0f) - 4.5f) / 6f
                        ax.coerceIn(-1f, 1f) to ay.coerceIn(-1f, 1f)
                    }
                }
            gyroX += (nx - gyroX) * 0.18f
            gyroY += (ny - gyroY) * 0.18f
            if (visible && (abs(nx - gyroX) > 0.005f || abs(ny - gyroY) > 0.005f)) {
                scheduleNextFrame()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        private fun invalidateTelemetryAndDraw(startAnimLoop: Boolean) {
            lastTelemetryMs = 0L
            val now = SystemClock.uptimeMillis()
            if (docVersion != lastNotifiedDocVersion || now - lastColorSampleMs >= COLOR_MIN_INTERVAL_MS) {
                colorSampleDueAfterDraw = true
            }
            if (!visible || destroyed) return
            drawFrame()
            if (startAnimLoop || needsContinuousLoop()) scheduleNextFrame()
        }

        private fun isSceneRippleActive(nowMs: Long): Boolean {
            val tap = activeRippleTap ?: return false
            if (!activeDoc.scene.ripple && !docNeedsSceneTap) return false
            val durMs = if (docNeedsSceneTap) maxOf(activeDoc.scene.rippleDurationMs, 1050) else activeDoc.scene.rippleDurationMs
            return SceneRippleMath.isActive(tap.timestampMs, nowMs, durMs)
        }

        private fun needsFastContinuousLoop(): Boolean {
            if (drewRippleOnLastFrame || isSceneRippleActive(System.currentTimeMillis())) return true
            // Wave 3B: keep looping while an event animation is within its active duration
            if (System.currentTimeMillis() < eventAnimActiveUntilMs) return true
            if (AnimationEvaluator.hasContinuousAnimations(activeDoc.root)) return true
            if (docNeedsAudioFft && !docHasLiveShaders && (cachedTelemetry?.mediaPlaying == true || audioSampler.hasLiveSignal || audioSampler.isSettling)) return true
            if (AnimationEvaluator.hasAudioVisualizer(activeDoc.root) && (cachedTelemetry?.mediaPlaying == true || audioSampler.hasLiveSignal || audioSampler.isSettling)) return true
            if (docNeedsMedia && cachedTelemetry?.mediaPlaying == true && (cachedTelemetry?.mediaDurMs ?: 0L) > 0L) return true
            if (abs(targetScrollX - smoothScrollX) > 0.001f) return true
            if (abs(targetZoom - smoothZoom) > 0.001f) return true
            if (unlockProgress < 0.999f) return true
            for ((k, t) in globalAnimTarget) {
                if (abs((globalAnimCurrent[k] ?: 0f) - t) > 0.002f) return true
            }
            for ((k, t) in formulaAnimTarget) {
                if (abs((formulaAnimCurrent[k] ?: t) - t) > 0.002f) return true
            }
            return false
        }

        private fun needsContinuousLoop(): Boolean {
            val heavyOk = sceneHeavyEffectsEnabled(activeDoc.scene.batteryMode, isPowerSaveMode)
            // Particles tick at effectiveSceneFps even in eco mode (15fps); only system Battery
            // Saver (isPowerSaveMode) fully pauses them. Shaders still require heavyOk.
            val particlesOk = !isPowerSaveMode
            return needsFastContinuousLoop() || (docHasLiveShaders && heavyOk) || (docHasParticles && particlesOk)
        }

        private fun scheduleNextFrame() {
            if (frameScheduled || !visible || destroyed) return
            frameScheduled = true
            choreographer.postFrameCallback(this)
        }

        private fun stopFrameLoop() {
            if (!frameScheduled) return
            choreographer.removeFrameCallback(this)
            frameScheduled = false
        }

        override fun doFrame(frameTimeNanos: Long) {
            frameScheduled = false
            if (!visible || destroyed) return
            val scene = activeDoc.scene
            val batteryMode = normalizeBatteryMode(scene.batteryMode)
            val heavyOk = sceneHeavyEffectsEnabled(batteryMode, isPowerSaveMode)
            val effectiveFps = effectiveSceneFps(scene.targetFps, batteryMode, isPowerSaveMode)
            val fastLoop = needsFastContinuousLoop()
            val shaderLoop = docHasLiveShaders && heavyOk
            // Particles tick at effectiveSceneFps even in eco mode; only system Battery Saver pauses them.
            val particleLoop = docHasParticles && !isPowerSaveMode
            val effectLoop = shaderLoop || particleLoop
            // Frame pacing: shader-driven loops keep their throttle at the scene's effective FPS;
            // eco mode additionally caps every continuous frame (scroll settling, ripples) at it.
            val throttled = !shouldDrawThrottledFrame(frameTimeNanos, lastShaderDrawNanos, effectiveFps)
            if (throttled && (fastLoop || effectLoop) && ((!fastLoop && effectLoop) || batteryMode == "eco")) {
                scheduleNextFrame()
                return
            }
            val dtSec =
                if (lastFrameNanos == 0L) 1f / 60f
                else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.1f)
            lastFrameNanos = frameTimeNanos

            // Smooth scroll settling
            val scrollDiff = targetScrollX - smoothScrollX
            if (abs(scrollDiff) > 0.0008f) {
                smoothScrollX += scrollDiff * (1f - kotlin.math.exp(-dtSec * 14f))
            } else {
                smoothScrollX = targetScrollX
            }

            // Smooth notification-shade zoom settling (matches scroll parallax)
            val zoomDiff = targetZoom - smoothZoom
            if (abs(zoomDiff) > 0.0008f) {
                smoothZoom += zoomDiff * (1f - kotlin.math.exp(-dtSec * 14f))
            } else {
                smoothZoom = targetZoom
            }

            // Unlock progress (650ms)
            if (unlockProgress < 1f) {
                val elapsed = (SystemClock.uptimeMillis() - unlockStartMs).coerceAtLeast(0L)
                unlockProgress = (elapsed / 650f).coerceIn(0f, 1f)
            }

            // Smooth global switch transitions
            for ((k, target) in globalAnimTarget) {
                val cur = globalAnimCurrent[k] ?: target
                if (abs(target - cur) > 0.001f) {
                    val durSec = (animatedGlobalDurations[k] ?: 450).coerceIn(80, 4000) / 1000f
                    val step = dtSec / durSec
                    globalAnimCurrent[k] = if (target > cur) (cur + step).coerceAtMost(target) else (cur - step).coerceAtLeast(target)
                } else {
                    globalAnimCurrent[k] = target
                }
            }

            // Smooth formula-triggered transitions (e.g. play <-> pause icon crossfades)
            for ((k, target) in formulaAnimTarget) {
                val cur = formulaAnimCurrent[k] ?: target
                if (abs(target - cur) > 0.001f) {
                    val durSec = (animatedFormulaDurations[k] ?: 260).coerceIn(80, 4000) / 1000f
                    val step = dtSec / durSec
                    formulaAnimCurrent[k] = if (target > cur) (cur + step).coerceAtMost(target) else (cur - step).coerceAtLeast(target)
                } else {
                    formulaAnimCurrent[k] = target
                }
            }

            lastShaderDrawNanos = frameTimeNanos
            drawFrame()
            if (needsContinuousLoop()) scheduleNextFrame()
        }

        private fun scheduleTelemetryRefreshIfNeeded(nowMs: Long) {
            if (cachedTelemetry != null && nowMs - lastTelemetryMs < 1500L) return
            if (!telemetryInFlight.compareAndSet(false, true)) return
            val app = AlloyApp.of(applicationContext)
            val flags = FormulaAnalyzer.analyze(activeDoc).flags
            val scheduled =
                runCatching {
                    telemetryExecutor.execute {
                        try {
                            if (destroyed) return@execute
                            val collected = OfflineTelemetry.collect(applicationContext, app.repository, app.networkStore, depFlags = flags)
                            if (destroyed) return@execute
                            cachedTelemetry = collected
                            lastTelemetryMs = System.currentTimeMillis()
                            hasTelemetry = true
                            mainHandler.post {
                                if (!destroyed && visible) {
                                    drawFrame()
                                    if (needsContinuousLoop()) scheduleNextFrame()
                                    runWallpaperFlows()
                                }
                            }
                        } catch (t: Throwable) {
                            lastTelemetryMs = System.currentTimeMillis()
                            android.util.Log.e("AlloyWallpaper", "telemetry collect failed", t)
                        } finally {
                            telemetryInFlight.set(false)
                        }
                    }
                }.isSuccess
            if (!scheduled) telemetryInFlight.set(false)
        }

        private fun buildFormulaContext(): FormulaContext {
            val nowMs = System.currentTimeMillis()
            if (nowMs - lastTelemetryMs >= 1500L) scheduleTelemetryRefreshIfNeeded(nowMs)
            val base = cachedTelemetry ?: FormulaContext()
            val screens = detectedScreenCount.coerceAtLeast(1)
            val curIdx = (1 + (smoothScrollX * (screens - 1)).roundToInt()).coerceIn(1, screens)
            val liveMedia = VulcanNotificationListener.latestMedia
            val livePosMs = liveMedia.currentPositionMs(SystemClock.elapsedRealtime())
            val sceneSnap = SceneBus.snapshot()
            val mergedGlobals = LinkedHashMap<String, String>(base.globals)
            for (g in activeDoc.globals) mergedGlobals[g.name] = g.value
            val preCtx =
                base.copy(
                    nowMs = nowMs,
                    globals = mergedGlobals,
                    mediaTitle = liveMedia.title,
                    mediaArtist = liveMedia.artist,
                    mediaAlbum = liveMedia.album,
                    mediaPkg = liveMedia.pkg,
                    mediaPlaying = liveMedia.playing,
                    mediaPosMs = livePosMs,
                    mediaDurMs = liveMedia.durationMs,
                    isWallpaper = true,
                    screenIndex = curIdx,
                    screenCount = screens,
                    scrollX = smoothScrollX,
                    scrollY = scrollY,
                    gyroX = gyroX,
                    gyroY = gyroY,
                    unlockProgress = unlockProgress,
                    globalAnimProgress = HashMap(globalAnimCurrent),
                    audioFft = if (docNeedsAudioFft) audioSampler.sampleBins(32, nowMs, liveMedia.playing) else emptyList(),
                    scene = sceneSnap,
                    sceneVars = sceneSnap.vars,
                )
            if (animatedFormulaDurations.isNotEmpty() && Looper.myLooper() == Looper.getMainLooper()) {
                for (expr in animatedFormulaDurations.keys) {
                    val target = AnimationEvaluator.evalFormulaTarget(expr, preCtx)
                    if (!formulaAnimCurrent.containsKey(expr)) {
                        formulaAnimCurrent[expr] = target
                    }
                    formulaAnimTarget[expr] = target
                }
            }
            return preCtx.copy(
                formulaAnimProgress = HashMap(formulaAnimCurrent),
                shaderInputs = if (docHasLiveShaders || docHasParticles) shaderInputState.snapshot(preCtx, SystemClock.uptimeMillis()) else null,
            )
        }

        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            val canvas: Canvas =
                runCatching { holder.lockHardwareCanvas() }
                    .getOrNull() ?: runCatching { holder.lockCanvas() }.getOrNull() ?: return
            try {
                canvas.drawColor(Color.BLACK, PorterDuff.Mode.SRC)
                val density = resources.displayMetrics.density.coerceIn(1f, 4f)
                val widthDp = surfaceWidth / density
                val heightDp = surfaceHeight / density
                val app = AlloyApp.of(applicationContext)
                val repo = app.repository
                val ctx = buildFormulaContext()
                lastRenderedContext = ctx
                val zoomScale = 1f + smoothZoom * MAX_ZOOM_SCALE_DELTA
                val rects =
                    CanvasRenderer.renderOnCanvas(
                        canvas = canvas,
                        doc = activeDoc,
                        ctx = ctx,
                        widthDp = widthDp,
                        heightDp = heightDp,
                        density = density,
                        imageResolver = { key -> repo.loadAssetBitmap(key) },
                        fontResolver = { key -> repo.loadCustomFont(key) },
                        userScale = zoomScale,
                    )
                lastTouchZones = rects.asReversed().filter { it.touch.type != TouchActionType.NONE && it.rectDp.width() >= 6f && it.rectDp.height() >= 6f }
                val tap = activeRippleTap
                val rippleDrawn =
                    if (activeDoc.scene.ripple && tap != null) {
                        SceneRippleRenderer.draw(canvas, surfaceWidth, surfaceHeight, density, activeDoc.scene, tap, ctx, ctx.nowMs)
                    } else {
                        false
                    }
                drewRippleOnLastFrame = rippleDrawn
                if (!rippleDrawn && tap != null && !isSceneRippleActive(ctx.nowMs)) {
                    activeRippleTap = null
                }
                hasRenderedFrame = true
            } finally {
                runCatching { holder.unlockCanvasAndPost(canvas) }
            }
            if (colorSampleDueAfterDraw) {
                colorSampleDueAfterDraw = false
                scheduleColorSample(delayMs = 250L)
            }
        }

        override fun onDestroy() {
            destroyed = true
            visible = false
            SceneBus.removeTapListener(sceneTapListener)
            SceneBus.removeEventListener(sceneEventListener)
            SceneBus.removeVarListener(sceneVarListener)
            if (!isPreview) SceneBus.onWallpaperEngineDestroyed()
            stopFrameLoop()
            unregisterGyro()
            audioSampler.stop()
            colorHandler?.removeCallbacks(colorSampleRunnable)
            mainHandler.removeCallbacksAndMessages(null)
            flowExecutor.shutdownNow()
            telemetryExecutor.shutdownNow()
            colorThread?.quitSafely()
            colorHandler = null
            colorThread = null
            if (receiverRegistered) {
                runCatching { applicationContext.unregisterReceiver(systemReceiver) }
                receiverRegistered = false
            }
            super.onDestroy()
        }
    }

    companion object {
        const val ACTION_WALLPAPER_UPDATED = "dev.vulcanlauncher.alloy.ACTION_WALLPAPER_UPDATED"
        const val ACTION_MEDIA_CHANGED = "dev.vulcanlauncher.alloy.ACTION_MEDIA_CHANGED"
        const val ACTION_TORCH_CHANGED = "dev.vulcanlauncher.alloy.ACTION_TORCH_CHANGED"

        private const val MAX_ZOOM_SCALE_DELTA = 0.06f
        private const val COLOR_SAMPLE_MAX_PX = 96
        private const val COLOR_DIFF_THRESHOLD = 12
        private const val COLOR_MIN_INTERVAL_MS = 15_000L

        fun notifyWallpaperUpdated(context: Context) {
            context.sendBroadcast(
                Intent(ACTION_WALLPAPER_UPDATED).setPackage(context.packageName),
            )
        }

        fun notifyMediaChanged(context: Context) {
            context.sendBroadcast(
                Intent(ACTION_MEDIA_CHANGED).setPackage(context.packageName),
            )
        }

        fun notifyTorchChanged(context: Context) {
            context.sendBroadcast(
                Intent(ACTION_TORCH_CHANGED).setPackage(context.packageName),
            )
        }
    }
}
