package dev.vulcanlauncher.vidgets.host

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
import androidx.core.content.ContextCompat
import dev.vulcanlauncher.vidgets.VidgetsApp
import dev.vulcanlauncher.vidgets.data.OfflineTelemetry
import dev.vulcanlauncher.vidgets.formula.FormulaAnalyzer
import dev.vulcanlauncher.vidgets.model.DocumentKind
import dev.vulcanlauncher.vidgets.model.ScaleMode
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.render.CanvasRenderer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Android StandBy / Docked Desk Clock Screensaver (`DreamService`).
 *
 * Hosts any Vidgets `vwgt-2` widget or wallpaper scene on a pure-black OLED backdrop while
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
        private var activeDoc: WidgetDocument = VidgetsApp.of(context).repository.loadActiveDreamOrDefault()
        private var downTime = 0L

        fun reloadIfNeeded(force: Boolean) {
            if (!force) return
            val repo = VidgetsApp.of(context).repository
            activeDoc = repo.loadActiveDreamOrDefault()
            val deps = FormulaAnalyzer.analyze(activeDoc)
            needsSeconds = deps.needsSeconds
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.BLACK)
            if (width <= 0 || height <= 0) return

            val vApp = VidgetsApp.of(context)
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

            canvas.save()
            canvas.translate(pad * density + driftX, pad * density + driftY)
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
            canvas.restore()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downTime = SystemClock.uptimeMillis()
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (SystemClock.uptimeMillis() - downTime < 500L) {
                        wakeUp()
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    companion object {
        const val ACTION_DREAM_UPDATED = "dev.vulcanlauncher.vidgets.ACTION_DREAM_UPDATED"

        fun notifyDreamUpdated(context: Context) {
            val i = Intent(ACTION_DREAM_UPDATED).setPackage(context.packageName)
            context.applicationContext.sendBroadcast(i)
        }
    }
}
