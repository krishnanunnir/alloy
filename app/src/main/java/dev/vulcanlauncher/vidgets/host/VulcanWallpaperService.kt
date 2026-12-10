package dev.vulcanlauncher.vidgets.host

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.ViewConfiguration
import android.widget.Toast
import androidx.core.content.ContextCompat
import dev.vulcanlauncher.vidgets.VidgetsApp
import dev.vulcanlauncher.vidgets.data.OfflineTelemetry
import dev.vulcanlauncher.vidgets.data.VulcanNotificationListener
import dev.vulcanlauncher.vidgets.data.isSafeHttpsUrl
import dev.vulcanlauncher.vidgets.formula.FormulaAnalyzer
import dev.vulcanlauncher.vidgets.formula.FormulaContext
import dev.vulcanlauncher.vidgets.formula.FormulaEngine
import dev.vulcanlauncher.vidgets.model.AnimationEvaluator
import dev.vulcanlauncher.vidgets.model.DocumentKind
import dev.vulcanlauncher.vidgets.model.ScaleMode
import dev.vulcanlauncher.vidgets.model.TouchAction
import dev.vulcanlauncher.vidgets.model.TouchActionType
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.model.withGlobalValue
import dev.vulcanlauncher.vidgets.render.CanvasRenderer
import dev.vulcanlauncher.vidgets.render.RenderedLayerRect
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Native KLWP-style Live Wallpaper Engine powered by the exact same `vwgt-2` scene graph,
 * `FormulaEngine`, and `CanvasRenderer` as Vidgets home-screen widgets.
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
        private var visible = false
        private var destroyed = false
        private var frameScheduled = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0

        private var activeDoc: WidgetDocument = VidgetsApp.of(applicationContext).repository.loadActiveWallpaperOrDefault()
        private var cachedTelemetry: FormulaContext? = null
        private var lastTelemetryMs = 0L
        private var lastTouchZones: List<RenderedLayerRect> = emptyList()

        // Multi-screen launcher scroll (smoothly settled for silky parallax)
        private var targetScrollX = 0.5f
        private var smoothScrollX = 0.5f
        private var scrollY = 0f
        private var detectedScreenCount = 3

        // Gyroscope tilt (-1..1, low-pass filtered)
        private var gyroX = 0f
        private var gyroY = 0f
        private var gyroRegistered = false
        private var sensorManager: SensorManager? = null

        // Real-time audio FFT sampler for KLWP music visualizers (only active when visible & needed)
        private val audioSampler by lazy { AudioVisualizerSampler(applicationContext) }
        private var docNeedsAudioFft = false

        // Smooth KLWP animations (unlock + global switch + formula transitions)
        private var unlockStartMs = 0L
        private var unlockProgress = 1f
        private var animatedGlobalDurations: Map<String, Int> = emptyMap()
        private val globalAnimCurrent = HashMap<String, Float>()
        private val globalAnimTarget = HashMap<String, Float>()
        private var animatedFormulaDurations: Map<String, Int> = emptyMap()
        private val formulaAnimCurrent = HashMap<String, Float>()
        private val formulaAnimTarget = HashMap<String, Float>()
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
                        ACTION_MEDIA_CHANGED -> {
                            syncAudioVisualizer()
                            invalidateTelemetryAndDraw(startAnimLoop = true)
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
            reloadDocument(resetAnim = true)
            registerReceivers()
        }

        private fun registerReceivers() {
            if (receiverRegistered) return
            val filter =
                IntentFilter().apply {
                    addAction(ACTION_WALLPAPER_UPDATED)
                    addAction(ACTION_MEDIA_CHANGED)
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                }
            ContextCompat.registerReceiver(applicationContext, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }

        private fun reloadDocument(resetAnim: Boolean) {
            val repo = VidgetsApp.of(applicationContext).repository
            val loaded = repo.loadActiveWallpaperOrDefault()
            // Wallpapers default to FILL full-screen unless explicitly RESPONSIVE
            activeDoc =
                if (loaded.kind == DocumentKind.WALLPAPER && loaded.scaleMode == ScaleMode.FIT) {
                    loaded.copy(scaleMode = ScaleMode.FILL)
                } else {
                    loaded
                }
            detectedScreenCount = activeDoc.screenCount.coerceAtLeast(1)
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
            docNeedsAudioFft =
                AnimationEvaluator.hasAudioVisualizer(activeDoc.root) ||
                    FormulaAnalyzer.analyze(activeDoc).needsAudioFft
            syncGyroSubscription()
            syncAudioVisualizer()
            invalidateTelemetryAndDraw(startAnimLoop = true)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            invalidateTelemetryAndDraw(startAnimLoop = false)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                lastFrameNanos = 0L
                syncGyroSubscription()
                syncAudioVisualizer()
                invalidateTelemetryAndDraw(startAnimLoop = needsContinuousLoop())
            } else {
                stopFrameLoop()
                unregisterGyro()
                audioSampler.stop()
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

        private fun handleTap(px: Float, py: Float) {
            val density = resources.displayMetrics.density.coerceAtLeast(1f)
            val dpX = px / density
            val dpY = py / density
            val hit = lastTouchZones.firstOrNull { it.rectDp.contains(dpX, dpY) } ?: return
            executeTouchAction(hit.touch)
        }

        private fun executeTouchAction(action: TouchAction) {
            val steps = buildList {
                add(action)
                addAll(action.chain.take(4))
            }
            val app = VidgetsApp.of(applicationContext)
            val repo = app.repository
            var docChanged = false
            var stateChanged = false
            for (step in steps) {
                when (step.type) {
                    TouchActionType.NONE, TouchActionType.OPEN_EDITOR -> Unit
                    TouchActionType.TOGGLE_GLOBAL -> {
                        val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                        if (g != null) {
                            val isOn = g.value.equals("true", true) || g.value == "1"
                            val nextVal = if (isOn) "false" else "true"
                            activeDoc = activeDoc.withGlobalValue(g.name, nextVal)
                            globalAnimTarget[g.name] = if (isOn) 0f else 1f
                            if (!globalAnimCurrent.containsKey(g.name)) globalAnimCurrent[g.name] = if (isOn) 1f else 0f
                            docChanged = true
                        }
                    }
                    TouchActionType.CYCLE_GLOBAL -> {
                        val g = activeDoc.globals.firstOrNull { it.name.equals(step.target, true) }
                        if (g != null && g.options.isNotEmpty()) {
                            val idx = g.options.indexOfFirst { it.equals(g.value, true) }
                            val nextVal = g.options[(idx + 1) % g.options.size]
                            activeDoc = activeDoc.withGlobalValue(g.name, nextVal)
                            docChanged = true
                        }
                    }
                    TouchActionType.SET_GLOBAL -> {
                        if (step.target.isNotBlank()) {
                            activeDoc = activeDoc.withGlobalValue(step.target, step.arg)
                            globalAnimTarget[step.target] = if (step.arg.equals("true", true) || step.arg == "1") 1f else 0f
                            docChanged = true
                        }
                    }
                    TouchActionType.COUNTER_STEP -> {
                        repo.stepCounter(step.target, step.arg.toIntOrNull() ?: 1)
                        stateChanged = true
                    }
                    TouchActionType.COUNTER_RESET -> {
                        repo.resetCounter(step.target)
                        stateChanged = true
                    }
                    TouchActionType.TIMER_TOGGLE -> {
                        repo.toggleTimer(step.target, step.arg.toIntOrNull() ?: 25)
                        stateChanged = true
                    }
                    TouchActionType.TIMER_RESET -> {
                        repo.resetTimer(step.target)
                        stateChanged = true
                    }
                    TouchActionType.MEDIA -> {
                        VulcanNotificationListener.sendMediaCommand(applicationContext, step.target.ifEmpty { "toggle" })
                        // Reconcile authoritative MediaSession state shortly after transport dispatch
                        mainHandler.postDelayed({
                            VulcanNotificationListener.refreshMediaSnapshot(applicationContext)
                            invalidateTelemetryAndDraw(startAnimLoop = true)
                        }, 180L)
                        mainHandler.postDelayed({
                            VulcanNotificationListener.refreshMediaSnapshot(applicationContext)
                            invalidateTelemetryAndDraw(startAnimLoop = true)
                        }, 550L)
                        stateChanged = true
                    }
                    TouchActionType.VOLUME_STEP -> {
                        val am = getSystemService(AudioManager::class.java)
                        val dir =
                            when (step.target.lowercase()) {
                                "up", "+" -> AudioManager.ADJUST_RAISE
                                "down", "-" -> AudioManager.ADJUST_LOWER
                                else -> AudioManager.ADJUST_TOGGLE_MUTE
                            }
                        am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
                        stateChanged = true
                    }
                    TouchActionType.REFRESH -> {
                        Thread {
                            val deps = FormulaAnalyzer.analyze(activeDoc)
                            val prefs = repo.loadPrefs()
                            if (!prefs.offlineOnly) {
                                if (deps.needsWeather) app.networkStore.fetchWeatherNow(prefs)
                                if (deps.needsAqi) app.networkStore.fetchAirQualityNow(prefs)
                            }
                            mainHandler.post { invalidateTelemetryAndDraw(false) }
                        }.start()
                    }
                    TouchActionType.COPY_TEXT -> {
                        val ctx = buildFormulaContext()
                        val resolved = FormulaEngine.evalTemplate(step.target, ctx)
                        if (resolved.isNotEmpty()) {
                            getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("Vidgets", resolved))
                            Toast.makeText(applicationContext, "Copied", Toast.LENGTH_SHORT).show()
                        }
                    }
                    TouchActionType.OPEN_URL -> {
                        if (isSafeHttpsUrl(step.target)) {
                            runCatching {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(step.target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                    TouchActionType.OPEN_CLOCK -> {
                        runCatching {
                            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                    TouchActionType.OPEN_CALENDAR -> {
                        runCatching {
                            val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
                            startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                    TouchActionType.LAUNCH_APP -> {
                        if (step.target.isNotBlank()) {
                            packageManager.getLaunchIntentForPackage(step.target)?.let { launch ->
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { startActivity(launch) }
                            }
                        }
                    }
                    else -> Unit
                }
            }
            if (docChanged) repo.saveActiveWallpaper(activeDoc)
            if (docChanged || stateChanged) invalidateTelemetryAndDraw(startAnimLoop = true)
        }

        private fun syncGyroSubscription() {
            val needsGyro =
                visible &&
                    (AnimationEvaluator.hasGyroAnimations(activeDoc.root) ||
                        FormulaAnalyzer.analyze(activeDoc).needsGyro)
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
            if (visible && docNeedsAudioFft) {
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
            cachedTelemetry = null
            if (!visible || destroyed) return
            drawFrame()
            if (startAnimLoop || needsContinuousLoop()) scheduleNextFrame()
        }

        private fun needsContinuousLoop(): Boolean {
            if (AnimationEvaluator.hasContinuousAnimations(activeDoc.root)) return true
            if (docNeedsAudioFft && (cachedTelemetry?.mediaPlaying == true || audioSampler.hasLiveSignal || audioSampler.isSettling)) return true
            if (cachedTelemetry?.mediaPlaying == true && (cachedTelemetry?.mediaDurMs ?: 0L) > 0L) return true
            if (abs(targetScrollX - smoothScrollX) > 0.001f) return true
            if (unlockProgress < 0.999f) return true
            for ((k, t) in globalAnimTarget) {
                if (abs((globalAnimCurrent[k] ?: 0f) - t) > 0.002f) return true
            }
            for ((k, t) in formulaAnimTarget) {
                if (abs((formulaAnimCurrent[k] ?: t) - t) > 0.002f) return true
            }
            return false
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

            drawFrame()
            if (needsContinuousLoop()) scheduleNextFrame()
        }

        private fun buildFormulaContext(): FormulaContext {
            val nowMs = System.currentTimeMillis()
            val base =
                cachedTelemetry?.takeIf { nowMs - lastTelemetryMs < 1500L }
                    ?: run {
                        val app = VidgetsApp.of(applicationContext)
                        lastTelemetryMs = nowMs
                        OfflineTelemetry.collect(applicationContext, app.repository, app.networkStore).also { cachedTelemetry = it }
                    }
            val screens = detectedScreenCount.coerceAtLeast(1)
            val curIdx = (1 + (smoothScrollX * (screens - 1)).roundToInt()).coerceIn(1, screens)
            val liveMedia = VulcanNotificationListener.latestMedia
            val livePosMs = liveMedia.currentPositionMs(SystemClock.elapsedRealtime())
            val preCtx =
                base.copy(
                    nowMs = nowMs,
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
                )
            if (animatedFormulaDurations.isNotEmpty()) {
                val mergedGlobals = LinkedHashMap<String, String>(preCtx.globals)
                for (g in activeDoc.globals) mergedGlobals[g.name] = g.value
                val evalCtx = preCtx.copy(globals = mergedGlobals)
                for (expr in animatedFormulaDurations.keys) {
                    val target = AnimationEvaluator.evalFormulaTarget(expr, evalCtx)
                    if (!formulaAnimCurrent.containsKey(expr)) {
                        formulaAnimCurrent[expr] = target
                    }
                    formulaAnimTarget[expr] = target
                }
            }
            return preCtx.copy(formulaAnimProgress = HashMap(formulaAnimCurrent))
        }

        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            val canvas: Canvas =
                runCatching {
                    if (Build.VERSION.SDK_INT >= 26) holder.lockHardwareCanvas() else holder.lockCanvas()
                }.getOrNull() ?: runCatching { holder.lockCanvas() }.getOrNull() ?: return
            try {
                canvas.drawColor(Color.BLACK, PorterDuff.Mode.SRC)
                val density = resources.displayMetrics.density.coerceIn(1f, 4f)
                val widthDp = surfaceWidth / density
                val heightDp = surfaceHeight / density
                val app = VidgetsApp.of(applicationContext)
                val repo = app.repository
                val ctx = buildFormulaContext()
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
                    )
                lastTouchZones = rects.asReversed().filter { it.touch.type != TouchActionType.NONE && it.rectDp.width() >= 6f && it.rectDp.height() >= 6f }
            } finally {
                runCatching { holder.unlockCanvasAndPost(canvas) }
            }
        }

        override fun onDestroy() {
            destroyed = true
            visible = false
            stopFrameLoop()
            unregisterGyro()
            audioSampler.stop()
            if (receiverRegistered) {
                runCatching { applicationContext.unregisterReceiver(systemReceiver) }
                receiverRegistered = false
            }
            super.onDestroy()
        }
    }

    companion object {
        const val ACTION_WALLPAPER_UPDATED = "dev.vulcanlauncher.vidgets.ACTION_WALLPAPER_UPDATED"
        const val ACTION_MEDIA_CHANGED = "dev.vulcanlauncher.vidgets.ACTION_MEDIA_CHANGED"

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
    }
}
