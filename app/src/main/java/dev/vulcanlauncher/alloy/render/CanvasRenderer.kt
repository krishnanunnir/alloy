package dev.vulcanlauncher.alloy.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ReplacementSpan
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.alloy.model.AnimationEvaluator
import dev.vulcanlauncher.alloy.model.BlendModeKind
import dev.vulcanlauncher.alloy.model.ChartKind
import dev.vulcanlauncher.alloy.model.ClipMode
import dev.vulcanlauncher.alloy.model.ClockHandShape
import dev.vulcanlauncher.alloy.model.ClockStyle
import dev.vulcanlauncher.alloy.model.CrossAlign
import dev.vulcanlauncher.alloy.model.FillMode
import dev.vulcanlauncher.alloy.model.FillSpec
import dev.vulcanlauncher.alloy.model.ImageMask
import dev.vulcanlauncher.alloy.model.ImageScaleMode
import dev.vulcanlauncher.alloy.model.LIVE_CHRONOMETER_SLOTS
import dev.vulcanlauncher.alloy.model.LIVE_CLOCK_SLOTS
import dev.vulcanlauncher.alloy.model.LIVE_LIST_SLOTS
import dev.vulcanlauncher.alloy.model.LIVE_PAGER_SLOTS
import dev.vulcanlauncher.alloy.model.MIN_LIVE_OVERLAY_API
import dev.vulcanlauncher.alloy.model.PagerTransition
import dev.vulcanlauncher.alloy.model.ProgressKind
import dev.vulcanlauncher.alloy.model.ScaleMode
import dev.vulcanlauncher.alloy.model.ShadowSpec
import dev.vulcanlauncher.alloy.model.ShapeKind
import dev.vulcanlauncher.alloy.model.SideBorders
import dev.vulcanlauncher.alloy.model.SizeSpec
import dev.vulcanlauncher.alloy.model.StackDistribute
import dev.vulcanlauncher.alloy.model.StackOrientation
import dev.vulcanlauncher.alloy.model.StrokeSpec
import dev.vulcanlauncher.alloy.model.SvgOp
import dev.vulcanlauncher.alloy.model.TextAlignMode
import dev.vulcanlauncher.alloy.model.TextCaseMode
import dev.vulcanlauncher.alloy.model.TextDecorationSpec
import dev.vulcanlauncher.alloy.model.TextLayoutSupport
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.ParticleEvalInputs
import dev.vulcanlauncher.alloy.model.ParticleSimulator
import dev.vulcanlauncher.alloy.model.VWGT_MAX_BLUR_LAYERS
import dev.vulcanlauncher.alloy.model.VWGT_MAX_BLUR_RADIUS_DP
import dev.vulcanlauncher.alloy.model.VWGT_MAX_PARTICLE_LAYERS
import dev.vulcanlauncher.alloy.model.VWGT_MAX_PATH_OPS
import dev.vulcanlauncher.alloy.model.VWGT_MAX_RENDER_NODES
import dev.vulcanlauncher.alloy.model.VWGT_MAX_REPEAT_ITEMS
import dev.vulcanlauncher.alloy.model.VWGT_MAX_SHADER_LAYERS
import dev.vulcanlauncher.alloy.model.VWGT_MAX_TOTAL_PATH_OPS
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.model.bindImplicitPagerSlot
import dev.vulcanlauncher.alloy.model.defaultParticlePalette
import dev.vulcanlauncher.alloy.model.parseSvgPathOps
import dev.vulcanlauncher.alloy.model.canUseAutoPager
import dev.vulcanlauncher.alloy.model.canUseLiveAnalogClock
import dev.vulcanlauncher.alloy.model.canUseLiveChronometer
import dev.vulcanlauncher.alloy.model.canUseScrollableRepeat
import dev.vulcanlauncher.alloy.model.capPagerPages
import dev.vulcanlauncher.alloy.model.clampPagerIntervalMs
import dev.vulcanlauncher.alloy.model.computeChronometerState
import dev.vulcanlauncher.alloy.model.isPagerAutoStart
import dev.vulcanlauncher.alloy.model.matchesWhenSizeQuery
import dev.vulcanlauncher.alloy.model.resolveAnalogClockTimeZoneId
import dev.vulcanlauncher.alloy.model.sanitizeId
import dev.vulcanlauncher.alloy.model.lookupEmbeddedFont
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Bounding box of a rendered layer in output widget dp coordinates (used for Editor tap-select AND RemoteViews hotspots). */
data class RenderedLayerRect(
    val layerId: String,
    val name: String,
    val rectDp: RectF,
    val touch: TouchAction,
)

data class LiveClockOverlay(
    val layerId: String,
    val name: String,
    val rectDp: RectF,
    val sidePx: Int,
    val timezoneId: String?,
    val showSeconds: Boolean,
    val handColorInt: Int,
    val accentColorInt: Int,
    val handShape: ClockHandShape = ClockHandShape.ROUND,
    val handWidth: Float = 1f,
    val hourLenPct: Float = 52f,
    val minuteLenPct: Float = 76f,
    val secondLenPct: Float = 80f,
)

data class ClockHandBitmaps(
    val hourHand: Bitmap,
    val minuteHand: Bitmap,
    val secondHand: Bitmap?,
)

data class LiveChronometerOverlay(
    val layerId: String,
    val name: String,
    val rectDp: RectF,
    val timerKey: String,
    val format: String?,
    val remainingMs: Long,
    val running: Boolean,
    val countDown: Boolean,
    val textColorInt: Int,
    val textSizeDp: Float,
    val align: TextAlignMode,
    val letterSpacing: Float,
)

data class LiveListRow(
    val index: Int,
    val widthDp: Float,
    val heightDp: Float,
    val bitmap: Bitmap,
    val touch: TouchAction,
    val label: String,
)

data class LiveListOverlay(
    val layerId: String,
    val name: String,
    val rectDp: RectF,
    val rows: List<LiveListRow>,
)

data class LivePagerPage(
    val index: Int,
    val bitmap: Bitmap,
    val touch: TouchAction,
    val label: String,
)

data class LivePagerOverlay(
    val slotIndex: Int = 0,
    val layerId: String,
    val name: String,
    val rectDp: RectF,
    val intervalMs: Int,
    val autoStart: Boolean = true,
    val transition: PagerTransition = PagerTransition.FADE,
    val currentPage: Int = 0,
    val pages: List<LivePagerPage>,
)

data class RenderResult(
    val bitmap: Bitmap,
    val widthDp: Float,
    val heightDp: Float,
    val layerRects: List<RenderedLayerRect>,
    val liveClocks: List<LiveClockOverlay> = emptyList(),
    val liveChronometers: List<LiveChronometerOverlay> = emptyList(),
    val liveLists: List<LiveListOverlay> = emptyList(),
    val livePagers: List<LivePagerOverlay> = emptyList(),
    /** API 31+: layers painted after a live clock, shown above its AnalogClock hands (null when none). */
    val topBitmap: Bitmap? = null,
) {
    /** Active touch zones in top-most z-order first, capped for RemoteViews hotspot slots. */
    val touchZones: List<RenderedLayerRect>
        get() = layerRects.asReversed().filter { it.touch.type != TouchActionType.NONE && it.rectDp.width() >= 6f && it.rectDp.height() >= 6f }
}

/**
 * Shared native Android `Canvas` scene-graph renderer used identically by BOTH:
 * 1. The Jetpack Compose Visual Editor (live interactive WYSIWYG stage)
 * 2. `VulcanWidgetProvider` (DPI-matched home-screen bitmaps + RemoteViews touch zones)
 */
/** Guards the progress bar fraction against non-finite inputs and zero/negative spans so callers can round safely. */
internal fun safeProgressFraction(minVal: Float, maxVal: Float, curVal: Float): Float {
    if (!minVal.isFinite() || !maxVal.isFinite() || !curVal.isFinite()) return 0f
    val span = maxVal - minVal
    if (!span.isFinite() || span <= 0f) return 0f
    val raw = (curVal - minVal) / span
    return if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
}

object CanvasRenderer {
    fun renderToBitmap(
        doc: WidgetDocument,
        ctx: FormulaContext,
        widthDp: Float,
        heightDp: Float,
        density: Float,
        imageResolver: (String) -> Bitmap? = { null },
        fontResolver: (String) -> Typeface? = { null },
        selectedLayerId: String? = null,
        showGrid: Boolean = false,
        showTouchZones: Boolean = false,
        snapGuideX: Boolean = false,
        snapGuideY: Boolean = false,
        userScale: Float = 1f,
        fillWidth: Boolean = false,
        backdropBitmap: Bitmap? = null,
        extractLiveOverlays: Boolean = false,
        pagerPages: Map<Int, Int> = emptyMap(),
    ): RenderResult {
        val safeW = widthDp.coerceIn(40f, 1200f)
        val safeH = heightDp.coerceIn(40f, 1200f)
        val rawW = (safeW * density).roundToInt().coerceAtLeast(1)
        val rawH = (safeH * density).roundToInt().coerceAtLeast(1)
        // Scale the render density down uniformly when the requested bitmap exceeds 2048px per side
        // so large tablet/4K widgets scale cleanly instead of being clipped by the bitmap cap.
        val capScale = minOf(1f, 2048f / rawW, 2048f / rawH)
        val renderDensity = density * capScale
        val pxW = (safeW * renderDensity).roundToInt().coerceIn(32, 2048)
        val pxH = (safeH * renderDensity).roundToInt().coerceIn(32, 2048)
        val bmp = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val liveClocks = ArrayList<LiveClockOverlay>(LIVE_CLOCK_SLOTS)
        val liveChronometers = ArrayList<LiveChronometerOverlay>(LIVE_CHRONOMETER_SLOTS)
        val liveLists = ArrayList<LiveListOverlay>(LIVE_LIST_SLOTS)
        val livePagers = ArrayList<LivePagerOverlay>(LIVE_PAGER_SLOTS)
        val pass = PaintPass()
        val rects =
            renderOnCanvasInternal(
                pass = pass,
                canvas = canvas,
                doc = doc,
                ctx = ctx,
                widthDp = safeW,
                heightDp = safeH,
                density = renderDensity,
                imageResolver = imageResolver,
                fontResolver = fontResolver,
                selectedLayerId = selectedLayerId,
                showGrid = showGrid,
                showTouchZones = showTouchZones,
                snapGuideX = snapGuideX,
                snapGuideY = snapGuideY,
                backingBitmap = bmp,
                userScale = userScale,
                fillWidth = fillWidth,
                backdropBitmap = backdropBitmap,
                extractLiveOverlays = extractLiveOverlays,
                liveClocks = liveClocks,
                liveChronometers = liveChronometers,
                liveLists = liveLists,
                livePagers = livePagers,
                pagerPages = pagerPages,
            )
        // Live AnalogClock hands are views stacked above the bitmap: repaint what follows the clocks
        // (between two clocks into the base, after the last one into topBitmap) without re-extracting.
        var top: Bitmap? = null
        val firstClock = pass.clockSeqs.minOrNull()
        if (firstClock != null) {
            try {
                val lastClock = pass.clockSeqs.max()
                fun repaint(target: Bitmap, from: Int, to: Int) =
                    renderOnCanvasInternal(
                        pass = PaintPass(from = from, to = to, skipBackground = true, overlaySeqs = pass.overlaySeqs, clockSeqs = pass.clockSeqs),
                        canvas = Canvas(target), doc = doc, ctx = ctx, widthDp = safeW, heightDp = safeH, density = renderDensity,
                        imageResolver = imageResolver, fontResolver = fontResolver, selectedLayerId = null, showGrid = false,
                        showTouchZones = false, snapGuideX = false, snapGuideY = false, backingBitmap = bmp, userScale = userScale,
                        fillWidth = fillWidth, backdropBitmap = null, extractLiveOverlays = false, liveClocks = ArrayList(0),
                        liveChronometers = ArrayList(0), liveLists = ArrayList(0), livePagers = ArrayList(0), pagerPages = pagerPages,
                    )
                if (lastClock > firstClock) repaint(bmp, firstClock, lastClock)
                if (pass.lastLeafSeq > lastClock) {
                    top = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
                    repaint(top, lastClock, Int.MAX_VALUE)
                }
            } catch (e: Throwable) {
                top?.recycle()
                bmp.recycle()
                throw e
            }
        }
        return RenderResult(bmp, safeW, safeH, rects, liveClocks, liveChronometers, liveLists, livePagers, top)
    }

    /** Renders narrow pivot-centered hand bitmaps for an API 31+ RemoteViews [android.widget.AnalogClock]. */
    fun renderClockHandBitmaps(
        overlay: LiveClockOverlay,
        density: Float,
        densityDpi: Int,
    ): ClockHandBitmaps {
        val side = overlay.sidePx.toFloat().coerceAtLeast(24f)
        val g = clockHandGeometry(side, density, overlay.handWidth, overlay.hourLenPct, overlay.minuteLenPct, overlay.secondLenPct)

        fun evenPx(v: Float, minVal: Int): Int {
            val n = kotlin.math.ceil(v.toDouble()).toInt().coerceAtLeast(minVal)
            return if (n % 2 == 0) n else n + 1
        }

        // AnalogClock rotates each drawable about its own centre, so the pivot sits at the bitmap centre.
        fun handBitmap(len: Float, tail: Float, w: Float, color: Int, dotR: Float, dotColor: Int): Bitmap {
            val reach = maxOf(len, tail, w * 0.5f) + w
            // Cap dimensions at 512px to prevent giant multi-MB hand bitmaps on high-density devices.
            val neededW = evenPx(maxOf(w, dotR * 2f) + 4f, 8)
            val neededH = evenPx(reach * 2f + 4f, 16)
            val bmpW = neededW.coerceAtMost(512)
            val bmpH = neededH.coerceAtMost(512)
            val bmp =
                Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    .apply { this.density = densityDpi }
            val c = Canvas(bmp)
            val cx = bmp.width * 0.5f
            val cy = bmp.height * 0.5f
            // Geometry needing more than the 512px cap is scaled down about the pivot so the hand
            // tip is never clipped; scaling about the bitmap centre keeps the pivot where
            // AnalogClock rotates the drawable.
            val fitScale = clockHandBitmapFitScale(neededW, neededH)
            if (fitScale < 1f) c.scale(fitScale, fitScale, cx, cy)
            drawClockHand(c, cx, cy, -90.0, len, tail, w, overlay.handShape, color)
            if (dotR > 0f) c.drawCircle(cx, cy, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = dotColor })
            return bmp
        }

        val dotOnMinute = !overlay.showSeconds
        val hourBmp = handBitmap(g.hourLen, 0f, g.hourW, overlay.handColorInt, 0f, 0)
        val minBmp = handBitmap(g.minuteLen, 0f, g.minuteW, overlay.handColorInt, if (dotOnMinute) g.dotR else 0f, overlay.accentColorInt)
        val secBmp =
            if (overlay.showSeconds) {
                handBitmap(g.secondLen, g.secondTail, g.secondW, overlay.accentColorInt, g.dotR, overlay.accentColorInt)
            } else {
                null
            }

        return ClockHandBitmaps(hourBmp, minBmp, secBmp)
    }

    fun renderOnCanvas(
        canvas: Canvas,
        doc: WidgetDocument,
        ctx: FormulaContext,
        widthDp: Float,
        heightDp: Float,
        density: Float,
        imageResolver: (String) -> Bitmap? = { null },
        fontResolver: (String) -> Typeface? = { null },
        selectedLayerId: String? = null,
        showGrid: Boolean = false,
        showTouchZones: Boolean = false,
        snapGuideX: Boolean = false,
        snapGuideY: Boolean = false,
        backingBitmap: Bitmap? = null,
        userScale: Float = 1f,
        fillWidth: Boolean = false,
        backdropBitmap: Bitmap? = null,
    ): List<RenderedLayerRect> =
        renderOnCanvasInternal(
            canvas = canvas,
            doc = doc,
            ctx = ctx,
            widthDp = widthDp,
            heightDp = heightDp,
            density = density,
            imageResolver = imageResolver,
            fontResolver = fontResolver,
            selectedLayerId = selectedLayerId,
            showGrid = showGrid,
            showTouchZones = showTouchZones,
            snapGuideX = snapGuideX,
            snapGuideY = snapGuideY,
            backingBitmap = backingBitmap,
            userScale = userScale,
            fillWidth = fillWidth,
            backdropBitmap = backdropBitmap,
            extractLiveOverlays = false,
            liveClocks = ArrayList(0),
            liveChronometers = ArrayList(0),
            liveLists = ArrayList(0),
            livePagers = ArrayList(0),
            pagerPages = emptyMap(),
        )

    private fun renderOnCanvasInternal(
        pass: PaintPass = PaintPass(),
        canvas: Canvas,
        doc: WidgetDocument,
        ctx: FormulaContext,
        widthDp: Float,
        heightDp: Float,
        density: Float,
        imageResolver: (String) -> Bitmap?,
        fontResolver: (String) -> Typeface?,
        selectedLayerId: String?,
        showGrid: Boolean,
        showTouchZones: Boolean,
        snapGuideX: Boolean,
        snapGuideY: Boolean,
        backingBitmap: Bitmap?,
        userScale: Float,
        fillWidth: Boolean,
        backdropBitmap: Bitmap?,
        extractLiveOverlays: Boolean,
        liveClocks: MutableList<LiveClockOverlay>,
        liveChronometers: MutableList<LiveChronometerOverlay>,
        liveLists: MutableList<LiveListOverlay>,
        livePagers: MutableList<LivePagerOverlay>,
        pagerPages: Map<Int, Int>,
    ): List<RenderedLayerRect> {
        val mergedGlobals = LinkedHashMap<String, String>(ctx.globals)
        val mergedSceneVars = LinkedHashMap<String, String>()
        for (g in doc.globals) {
            mergedGlobals[g.name] = g.value
            if (g.scope.equals("scene", ignoreCase = true)) mergedSceneVars[g.name] = g.value
        }
        mergedSceneVars.putAll(ctx.sceneVars)
        val docCtx = ctx.copy(globals = mergedGlobals, sceneVars = mergedSceneVars)
        val safeUserScale = userScale.coerceIn(0.5f, 1.5f)

        val scaleX: Float
        val scaleY: Float
        val logicalW: Float
        val logicalH: Float
        val offsetX: Float
        val offsetY: Float
        when (doc.scaleMode) {
            ScaleMode.RESPONSIVE -> {
                logicalW = widthDp
                logicalH = heightDp
                scaleX = safeUserScale
                scaleY = safeUserScale
                offsetX = (widthDp - logicalW * safeUserScale) * 0.5f
                offsetY = (heightDp - logicalH * safeUserScale) * 0.5f
            }
            ScaleMode.FILL -> {
                logicalW = doc.designWidthDp.coerceAtLeast(40f)
                logicalH = doc.designHeightDp.coerceAtLeast(40f)
                val base = if (fillWidth) widthDp / logicalW else maxOf(widthDp / logicalW, heightDp / logicalH)
                val s = base * safeUserScale
                scaleX = s
                scaleY = s
                offsetX = (widthDp - logicalW * s) * 0.5f
                offsetY = (heightDp - logicalH * s) * 0.5f
            }
            ScaleMode.FIT -> {
                logicalW = doc.designWidthDp.coerceAtLeast(40f)
                logicalH = doc.designHeightDp.coerceAtLeast(40f)
                val base = if (fillWidth) widthDp / logicalW else minOf(widthDp / logicalW, heightDp / logicalH)
                val s = base * safeUserScale
                scaleX = s
                scaleY = s
                offsetX = (widthDp - logicalW * s) * 0.5f
                offsetY = (heightDp - logicalH * s) * 0.5f
            }
        }

        val emitted = ArrayList<RenderedLayerRect>(24)
        val env =
            RenderEnv(
                dp = density,
                imageResolver = imageResolver,
                fontResolver = fontResolver,
                docFonts = doc.fonts,
                emitted = emitted,
                outScaleX = scaleX,
                outScaleY = scaleY,
                outOffsetX = offsetX,
                outOffsetY = offsetY,
                widthDp = widthDp,
                heightDp = heightDp,
                backingBitmap = backingBitmap,
                extractLiveOverlays = extractLiveOverlays,
                liveClocks = liveClocks,
                liveChronometers = liveChronometers,
                liveLists = liveLists,
                livePagers = livePagers,
                pagerPages = pagerPages,
                ecoMode = doc.scene.batteryMode == "eco",
                pass = pass,
            )

        canvas.save()
        canvas.translate(offsetX * density, offsetY * density)
        canvas.scale(scaleX, scaleY)

        // 1. Background card surface & clip (with optional Widgy-style transparent/frosted wallpaper slice)
        val bgRect = RectF(0f, 0f, logicalW * density, logicalH * density)
        val bgRad = doc.background.cornerRadiusDp * density
        val bgPath = Path().apply { addRoundRect(bgRect, bgRad, bgRad, Path.Direction.CW) }
        if (!pass.skipBackground && backdropBitmap != null && !backdropBitmap.isRecycled) {
            val bdSave = canvas.save()
            if (bgRad > 0f) canvas.clipPath(bgPath)
            val bdPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(backdropBitmap, null, bgRect, bdPaint)
            canvas.restoreToCount(bdSave)
        }
        if (!pass.skipBackground) drawFillAndStroke(canvas, bgPath, bgRect, doc.background.fill, doc.background.stroke, docCtx, density)

        val clipSave = canvas.save()
        if (bgRad > 0f) canvas.clipPath(bgPath)

        // 2. Render root scene graph inside background padding
        val padPx = doc.background.paddingDp * density
        val innerRect =
            RectF(
                padPx,
                padPx,
                (logicalW * density - padPx).coerceAtLeast(padPx + 1f),
                (logicalH * density - padPx).coerceAtLeast(padPx + 1f),
            )
        drawLayer(canvas, doc.root, innerRect, docCtx, env, parentAlpha = 1f)
        canvas.restoreToCount(clipSave)

        // 3. Optional Editor overlays (snap grid, touch zone highlights, selected bounding box)
        if (showGrid) drawEditorGrid(canvas, logicalW * density, logicalH * density, density)
        canvas.restore()

        if (showTouchZones) {
            val zStroke =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f * density
                    color = 0xCC1E88E5.toInt()
                    pathEffect = DashPathEffect(floatArrayOf(5f * density, 3f * density), 0f)
                }
            val zFill =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = 0x221E88E5
                }
            for (r in emitted) {
                if (r.touch.type == TouchActionType.NONE) continue
                val px = RectF(r.rectDp.left * density, r.rectDp.top * density, r.rectDp.right * density, r.rectDp.bottom * density)
                canvas.drawRoundRect(px, 6f * density, 6f * density, zFill)
                canvas.drawRoundRect(px, 6f * density, 6f * density, zStroke)
            }
        }

        if (selectedLayerId != null && selectedLayerId != "root") {
            emitted.lastOrNull { it.layerId == selectedLayerId }?.let { sel ->
                val px = RectF(sel.rectDp.left * density, sel.rectDp.top * density, sel.rectDp.right * density, sel.rectDp.bottom * density)
                val outline =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 2f * density
                        color = 0xFF2563EB.toInt()
                    }
                val handle =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = 0xFF2563EB.toInt()
                    }
                val handleRing =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1.5f * density
                        color = 0xFFFFFFFF.toInt()
                    }
                canvas.drawRect(px, outline)
                val hr = 4f * density
                for ((hx, hy) in listOf(px.left to px.top, px.right to px.top, px.left to px.bottom)) {
                    canvas.drawCircle(hx, hy, hr, handle)
                    canvas.drawCircle(hx, hy, hr, handleRing)
                }
                // Emphasized bottom-right resize knob
                val brR = 6f * density
                canvas.drawCircle(px.right, px.bottom, brR, handle)
                canvas.drawCircle(px.right, px.bottom, brR, handleRing)
                val gripPaint =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1.4f * density
                        strokeCap = Paint.Cap.ROUND
                        color = 0xFFFFFFFF.toInt()
                    }
                val d = 2.4f * density
                canvas.drawLine(px.right - d, px.bottom + d * 0.2f, px.right + d * 0.2f, px.bottom - d, gripPaint)
            }
        }

        // Live magnetic center snap guides while dragging
        if (snapGuideX || snapGuideY) {
            val guidePaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f * density
                    color = 0xDD2563EB.toInt()
                    pathEffect = DashPathEffect(floatArrayOf(5f * density, 3f * density), 0f)
                }
            val cx = widthDp * 0.5f * density
            val cy = heightDp * 0.5f * density
            if (snapGuideX) canvas.drawLine(cx, 0f, cx, heightDp * density, guidePaint)
            if (snapGuideY) canvas.drawLine(0f, cy, widthDp * density, cy, guidePaint)
        }

        return emitted
    }

    private class RenderEnv(
        val dp: Float,
        val imageResolver: (String) -> Bitmap?,
        val fontResolver: (String) -> Typeface?,
        val docFonts: Map<String, String> = emptyMap(),
        val emitted: MutableList<RenderedLayerRect>,
        val outScaleX: Float,
        val outScaleY: Float,
        val outOffsetX: Float,
        val outOffsetY: Float,
        val widthDp: Float = 320f,
        val heightDp: Float = 156f,
        val backingBitmap: Bitmap? = null,
        val extractLiveOverlays: Boolean = false,
        val liveClocks: MutableList<LiveClockOverlay> = ArrayList(0),
        val liveChronometers: MutableList<LiveChronometerOverlay> = ArrayList(0),
        val liveLists: MutableList<LiveListOverlay> = ArrayList(0),
        val livePagers: MutableList<LivePagerOverlay> = ArrayList(0),
        val pagerPages: Map<Int, Int> = emptyMap(),
        val ecoMode: Boolean = false,
        var pagerSlotCounter: Int = 0,
        var activePagerSlot: Int = -1,
        var accumRotDeg: Float = 0f,
        var accumScaleX: Float = 1f,
        var accumScaleY: Float = 1f,
        var animTintColor: Int? = null,
        var animPathTrim: Float = -1f,
        val nodeCounter: IntArray = IntArray(1),
        /** Shared measurement budget across nested repeat/stack layout passes. */
        val measureCounter: IntArray = IntArray(1),
        /** Shared pixel budget across all live pager pages / list rows in one render pass. */
        val overlayPixelsUsed: IntArray = IntArray(1),
        var blurCount: Int = 0,
        var shaderCount: Int = 0,
        var particleCount: Int = 0,
        var pathOpsUsed: Int = 0,
        val pass: PaintPass = PaintPass(),
        var layerSeq: Int = 0,
        var curSeq: Int = -1,
    ) {
        /** Shared across pager/repeat child envs so VWGT_MAX_RENDER_NODES is enforced globally. */
        var renderedNodes: Int
            get() = nodeCounter[0]
            set(v) { nodeCounter[0] = v }

        /** Leaves outside [PaintPass]'s range still run (extraction, budgets) but draw here. */
        val sink: Canvas by lazy { Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) }
    }

    /**
     * Which layers one paint pass draws, by traversal order (seq): leaves with from < seq <= to.
     * Every pass walks the same tree in the same order, so seqs line up across passes.
     */
    private class PaintPass(
        val from: Int = Int.MIN_VALUE,
        var to: Int = Int.MAX_VALUE,
        val skipBackground: Boolean = false,
        /** Chronometer/list/pager layers that became live views: later passes skip them. */
        val overlaySeqs: MutableSet<Int> = HashSet(),
        /** Live clocks: later passes draw their dial but not their hands. */
        val clockSeqs: MutableSet<Int> = HashSet(),
        var lastLeafSeq: Int = -1,
    )

    private fun mapLogicalRectToOutDp(r: RectF, env: RenderEnv): RectF =
        RectF(
            (r.left / env.dp) * env.outScaleX + env.outOffsetX,
            (r.top / env.dp) * env.outScaleY + env.outOffsetY,
            (r.right / env.dp) * env.outScaleX + env.outOffsetX,
            (r.bottom / env.dp) * env.outScaleY + env.outOffsetY,
        )

    private fun isUnrotatedUnscaled(env: RenderEnv): Boolean =
        kotlin.math.abs(env.accumRotDeg) < 0.01f &&
            kotlin.math.abs(env.accumScaleX - 1f) < 0.01f &&
            kotlin.math.abs(env.accumScaleY - 1f) < 0.01f

    private fun resolveTouchTemplates(touch: TouchAction, ctx: FormulaContext, depth: Int = 0): TouchAction {
        if (touch.type == TouchActionType.NONE || depth > 2) return touch
        return touch.copy(
            target = if (touch.target.contains('$') || touch.target.contains("{{")) FormulaEngine.evalTemplate(touch.target, ctx) else touch.target,
            arg = if (touch.arg.contains('$') || touch.arg.contains("{{")) FormulaEngine.evalTemplate(touch.arg, ctx) else touch.arg,
            label = if (touch.label.contains('$') || touch.label.contains("{{")) FormulaEngine.evalTemplate(touch.label, ctx) else touch.label,
            chain = touch.chain.map { resolveTouchTemplates(it, ctx, depth + 1) },
        )
    }

    private fun isLayerVisible(layer: WidgetLayer, ctx: FormulaContext, env: RenderEnv): Boolean =
        matchesWhenSizeQuery(layer.transform.whenSize, env.widthDp, env.heightDp) &&
            FormulaEngine.evalBool(layer.transform.visible, ctx, true)

    private fun measureLayerPx(
        layer: WidgetLayer,
        availW: Float,
        availH: Float,
        ctx: FormulaContext,
        env: RenderEnv,
    ): Pair<Float, Float> {
        if (env.measureCounter[0]++ >= MAX_MEASURED_NODES) return 1f to 1f
        val dp = env.dp
        val t = layer.transform
        val explicitW = resolveSizeSpec(t.width, availW, dp)
        val explicitH = resolveSizeSpec(t.height, availH, dp)
        val hasConstraints = t.minWidthDp > 0f || t.maxWidthDp > 0f || t.minHeightDp > 0f || t.maxHeightDp > 0f || t.aspectRatio > 0f

        // Fast path: both explicit and no constraints
        if (explicitW != null && explicitH != null && !hasConstraints) return explicitW to explicitH

        val intrinsic =
            when (layer) {
                is WidgetLayer.TextLayer -> measureTextPx(layer, explicitW ?: availW, ctx, env)
                is WidgetLayer.StackGroup -> measureStackPx(layer, explicitW ?: availW, explicitH ?: availH, ctx, env)
                is WidgetLayer.OverlapGroup -> (explicitW ?: availW) to (explicitH ?: availH)
                is WidgetLayer.KomponentLayer -> {
                    val scoped = mergeKomponentCtx(layer, ctx)
                    var maxW = 0f
                    var maxH = 0f
                    for (c in layer.children) {
                        val (cw, ch) = measureLayerPx(c, explicitW ?: availW, explicitH ?: availH, scoped, env)
                        if (cw > maxW) maxW = cw
                        if (ch > maxH) maxH = ch
                    }
                    maxW.coerceAtLeast(24f * dp) to maxH.coerceAtLeast(24f * dp)
                }
                is WidgetLayer.ShapeLayer -> (80f * dp) to (80f * dp)
                is WidgetLayer.ProgressLayer ->
                    when (layer.kind) {
                        ProgressKind.LINEAR, ProgressKind.SEGMENTED_BAR -> availW to (layer.thicknessDp.coerceAtLeast(6f) * dp)
                        ProgressKind.DOTS -> availW to (if (layer.dotLabels.isNotEmpty()) 28f * dp else 14f * dp)
                        else -> (112f * dp) to (112f * dp)
                    }
                is WidgetLayer.ClockLayer -> (136f * dp) to (136f * dp)
                is WidgetLayer.ChartLayer -> availW to (48f * dp)
                is WidgetLayer.IconLayer -> (24f * dp) to (24f * dp)
                is WidgetLayer.ImageLayer -> (64f * dp) to (64f * dp)
                is WidgetLayer.CalendarLayer -> availW to (172f * dp)
                is WidgetLayer.PathLayer -> (48f * dp) to (48f * dp)
                is WidgetLayer.RepeatLayer -> measureRepeatPx(layer, explicitW ?: availW, explicitH ?: availH, ctx, env)
                is WidgetLayer.HeatmapLayer -> availW to (72f * dp)
                is WidgetLayer.QrLayer -> (96f * dp) to (96f * dp)
                is WidgetLayer.VisualizerLayer -> (220f * dp) to (56f * dp)
                is WidgetLayer.ShaderLayer -> availW to availH
                is WidgetLayer.ParticleLayer -> availW to availH
            }
        val pad = t.paddingDp * 2f * dp

        if (!hasConstraints) {
            return (explicitW ?: (intrinsic.first + pad)).coerceAtLeast(1f) to
                (explicitH ?: (intrinsic.second + pad)).coerceAtLeast(1f)
        }

        // Apply constraints: pass 0 for wrap-content dimensions so aspect ratio can derive them
        val baseW = explicitW ?: 0f
        val baseH = explicitH ?: 0f
        val (cw, ch) = resolveConstrainedSize(
            w = baseW,
            h = baseH,
            minWidthDp = t.minWidthDp,
            maxWidthDp = t.maxWidthDp,
            minHeightDp = t.minHeightDp,
            maxHeightDp = t.maxHeightDp,
            aspectRatio = t.aspectRatio,
            dp = dp,
        )
        // For wrap-content dimensions without aspect ratio derivation, fall back to intrinsic + pad
        val fw = if (explicitW != null || (t.aspectRatio > 0f && explicitH != null)) cw
            else resolveConstrainedSize(intrinsic.first + pad, 0f, t.minWidthDp, t.maxWidthDp, 0f, 0f, 0f, dp).first
        val fh = if (explicitH != null || (t.aspectRatio > 0f && explicitW != null)) ch
            else resolveConstrainedSize(0f, intrinsic.second + pad, 0f, 0f, t.minHeightDp, t.maxHeightDp, 0f, dp).second
        return fw.coerceAtLeast(1f) to fh.coerceAtLeast(1f)
    }

    private fun resolveSizeSpec(spec: SizeSpec, avail: Float, dp: Float): Float? =
        when (spec) {
            is SizeSpec.Fixed -> (spec.dp * dp).coerceAtLeast(1f)
            SizeSpec.MatchParent -> avail.coerceAtLeast(1f)
            is SizeSpec.Percent -> (avail * (spec.pct / 100f)).coerceAtLeast(1f)
            SizeSpec.WrapContent -> null
        }

    private fun measureTextPx(
        layer: WidgetLayer.TextLayer,
        maxW: Float,
        ctx: FormulaContext,
        env: RenderEnv,
    ): Pair<Float, Float> {
        val evaluated = applyTextCase(FormulaEngine.evalTemplate(layer.text, ctx), layer.caseMode)
        if (evaluated.isEmpty()) return (4f * env.dp) to (layer.sizeSp * env.dp)
        val styled = applyWordSpacing(bbCodeWithInlineIcons(evaluated), layer.wordSpacingDp, env.dp)
        val plain = styled.toString()
        val tp = buildTextPaint(layer, ctx, env, alphaMult = 1f)
        if (kotlin.math.abs(layer.arcRadiusDp) >= 12f) {
            val d = kotlin.math.abs(layer.arcRadiusDp) * 2f * env.dp + tp.textSize * 2f
            return d to d
        }
        val desired =
            if (styled !== evaluated) {
                kotlin.math.ceil(android.text.Layout.getDesiredWidth(styled, tp).toDouble()).toFloat() + 4f
            } else {
                kotlin.math.ceil(tp.measureText(plain).toDouble()).toFloat() + 2f
            }
        if (layer.maxLines == 1 && !plain.contains('\n') && styled === evaluated) {
            val w = minOf(desired, maxW.coerceAtLeast(1f))
            val fm = tp.fontMetrics
            val h = (fm.descent - fm.ascent).coerceAtLeast(tp.textSize)
            return w to h
        }
        val layoutW = minOf(desired, maxW).roundToInt().coerceAtLeast(1)
        val sl = buildStaticLayout(styled, tp, layoutW, layer)
        val measuredW =
            if (!TextLayoutSupport.shouldWrapLines(layer.whiteSpace) && !layer.ellipsis) {
                var maxLine = 0f
                for (i in 0 until sl.lineCount) {
                    val lw = sl.getLineWidth(i)
                    if (lw > maxLine) maxLine = lw
                }
                maxLine.coerceAtLeast(1f)
            } else {
                sl.width.toFloat()
            }
        return measuredW to sl.height.toFloat()
    }

    private fun measureStackPx(
        stack: WidgetLayer.StackGroup,
        availW: Float,
        availH: Float,
        ctx: FormulaContext,
        env: RenderEnv,
    ): Pair<Float, Float> {
        val gap = stack.gapDp * env.dp
        val visibleKids = stack.children.filter { isLayerVisible(it, ctx, env) }
        if (visibleKids.isEmpty()) return 1f to 1f
        val dp = env.dp
        val isVert = stack.orientation == StackOrientation.VERTICAL

        // Grid mode: columns > 0 or autoFitMinDp > 0
        if (stack.columns > 0 || stack.autoFitMinDp > 0f) {
            val crossGap = (if (stack.crossGapDp > 0f) stack.crossGapDp else stack.gapDp) * dp
            val effectiveCols = computeAutoFitColumns(availW, stack.autoFitMinDp, gap, stack.columns, stack.autoFitMinDp, dp)
            val colW = ((availW - gap * (effectiveCols - 1)) / effectiveCols).coerceAtLeast(1f)
            var totalH = 0f
            var rowMaxH = 0f
            var itemsInRow = 0
            for ((idx, c) in visibleKids.withIndex()) {
                val (_, ch) = measureLayerPx(c, colW, availH, ctx, env)
                if (ch > rowMaxH) rowMaxH = ch
                itemsInRow++
                if (itemsInRow >= effectiveCols || idx == visibleKids.lastIndex) {
                    totalH += rowMaxH
                    if (idx < visibleKids.lastIndex) totalH += crossGap
                    rowMaxH = 0f
                    itemsInRow = 0
                }
            }
            return availW to totalH.coerceAtLeast(1f)
        }

        // Wrap mode
        if (stack.wrap) {
            val crossGap = (if (stack.crossGapDp > 0f) stack.crossGapDp else stack.gapDp) * dp
            val sizes = visibleKids.map { measureLayerPx(it, availW, availH, ctx, env) }
            if (isVert) {
                // Vertical stack wraps onto subsequent columns: main = height, cross = width.
                val lines = groupWrapLines(sizes.map { it.second to it.first }, availH, gap)
                var totalW = 0f
                var maxColH = 0f
                for ((li, line) in lines.withIndex()) {
                    totalW += line.lineCrossSize
                    if (li < lines.lastIndex) totalW += crossGap
                    if (line.lineMainSize > maxColH) maxColH = line.lineMainSize
                }
                return totalW.coerceAtLeast(1f) to maxColH.coerceAtLeast(1f)
            } else {
                // Horizontal stack wraps onto subsequent rows: main = width, cross = height.
                val lines = groupWrapLines(sizes, availW, gap)
                var totalH = 0f
                var maxRowW = 0f
                for ((li, line) in lines.withIndex()) {
                    totalH += line.lineCrossSize
                    if (li < lines.lastIndex) totalH += crossGap
                    if (line.lineMainSize > maxRowW) maxRowW = line.lineMainSize
                }
                return maxRowW.coerceAtLeast(1f) to totalH.coerceAtLeast(1f)
            }
        }

        // Default non-wrapping/non-grid layout (unchanged)
        var sumW = 0f
        var sumH = 0f
        var maxW = 0f
        var maxH = 0f
        for ((idx, c) in visibleKids.withIndex()) {
            val (cw, ch) = measureLayerPx(c, availW, availH, ctx, env)
            if (isVert) {
                sumH += ch + if (idx > 0) gap else 0f
                if (cw > maxW) maxW = cw
            } else {
                sumW += cw + if (idx > 0) gap else 0f
                if (ch > maxH) maxH = ch
            }
        }
        return if (isVert) maxW to sumH else sumW to maxH
    }

    private fun drawLayer(
        canvas: Canvas,
        layer: WidgetLayer,
        slotRect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        parentAlpha: Float,
    ) {
        if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) return
        if (!isLayerVisible(layer, ctx, env)) return
        val anim = AnimationEvaluator.evaluate(layer.transform.animations, ctx)
        val alphaPct = FormulaEngine.evalNumber(layer.transform.opacity, ctx, 100f).coerceIn(0f, 100f) / 100f
        val effectiveAlpha = (parentAlpha * alphaPct * anim.alphaMult).coerceIn(0f, 1f)
        if (effectiveAlpha <= 0.005f) return
        env.renderedNodes++
        val seq = env.layerSeq++
        if (seq in env.pass.overlaySeqs) return

        val dp = env.dp
        val effectiveSlot =
            if (anim.dxDp != 0f || anim.dyDp != 0f) {
                RectF(
                    slotRect.left + anim.dxDp * dp,
                    slotRect.top + anim.dyDp * dp,
                    slotRect.right + anim.dxDp * dp,
                    slotRect.bottom + anim.dyDp * dp,
                )
            } else {
                slotRect
            }
        val rot = FormulaEngine.evalNumber(layer.transform.rotationDeg, ctx, 0f) + anim.rotationDeg
        val sx = (layer.transform.scaleX * anim.scaleX).coerceIn(0.05f, 8f)
        val sy = (layer.transform.scaleY * anim.scaleY).coerceIn(0.05f, 8f)
        // Wave 2A: transform origin (default 0.5/0.5 = center) + static 3D rotX/rotY combined with anim deltas.
        val t = layer.transform
        val pivotX = effectiveSlot.left + effectiveSlot.width() * t.originX.coerceIn(0f, 1f)
        val pivotY = effectiveSlot.top + effectiveSlot.height() * t.originY.coerceIn(0f, 1f)
        val totalRotX = (FormulaEngine.evalNumber(t.rotXDeg, ctx, 0f) + anim.rotXDeg).coerceIn(-360f, 360f)
        val totalRotY = (FormulaEngine.evalNumber(t.rotYDeg, ctx, 0f) + anim.rotYDeg).coerceIn(-360f, 360f)

        // Record layer hit box in output widget dp coordinates (accounting for widget scale/offset + live KLWP animations)
        val mapped = RectF()
        // Compute local slot in logical widget coords -> map to output dp
        val localTransform =
            Matrix().apply {
                if (rot != 0f) postRotate(rot, pivotX, pivotY)
                if (sx != 1f || sy != 1f) postScale(sx, sy, pivotX, pivotY)
            }
        localTransform.mapRect(mapped, effectiveSlot)
        // Map logical pixels into output dp using the root fit transform
        val outDpRect =
            RectF(
                (mapped.left / dp) * env.outScaleX + env.outOffsetX,
                (mapped.top / dp) * env.outScaleY + env.outOffsetY,
                (mapped.right / dp) * env.outScaleX + env.outOffsetX,
                (mapped.bottom / dp) * env.outScaleY + env.outOffsetY,
            )
        val prevRot = env.accumRotDeg
        val prevSx = env.accumScaleX
        val prevSy = env.accumScaleY
        val prevTint = env.animTintColor
        val prevPathTrim = env.animPathTrim
        env.accumRotDeg = prevRot + rot
        env.accumScaleX = prevSx * sx
        env.accumScaleY = prevSy * sy
        env.animTintColor = anim.tintColor
        env.animPathTrim = anim.pathTrim

        val skipListRootTouch =
            env.extractLiveOverlays &&
                layer is WidgetLayer.RepeatLayer &&
                canUseScrollableRepeat(MIN_LIVE_OVERLAY_API, layer.scrollable, layer.orientation, env.accumRotDeg) &&
                env.liveLists.size < LIVE_LIST_SLOTS &&
                isUnrotatedUnscaled(env)
        if (layer.id != "root" && !skipListRootTouch) {
            val implicitSlot =
                when {
                    env.activePagerSlot >= 0 -> env.activePagerSlot
                    layer is WidgetLayer.OverlapGroup && layer.pager -> env.pagerSlotCounter
                    else -> -1
                }
            // Resolve $gv(app1)$-style targets here so every surface's tap zone gets a real package/URL.
            val effectiveTouch = bindImplicitPagerSlot(resolveTouchTemplates(layer.touch, ctx), implicitSlot)
            env.emitted += RenderedLayerRect(layer.id, layer.name, outDpRect, effectiveTouch)
        }

        val save = canvas.save()
        try {
            if (totalRotX != 0f || totalRotY != 0f) {
                val cam = Camera()
                // Camera z is in logical units of ~72px each; perspectiveDp/72 maps CSS-style
                // perspective dp to a clean camera distance (default 600dp -> -8.33).
                cam.setLocation(0f, 0f, -t.perspectiveDp.coerceIn(72f, 7200f) / 72f)
                if (totalRotX != 0f) cam.rotateX(totalRotX)
                if (totalRotY != 0f) cam.rotateY(totalRotY)
                val m3d = Matrix()
                cam.getMatrix(m3d)
                m3d.preTranslate(-pivotX, -pivotY)
                m3d.postTranslate(pivotX, pivotY)
                canvas.concat(m3d)
            }
            if (rot != 0f) canvas.rotate(rot, pivotX, pivotY)
            if (sx != 1f || sy != 1f) canvas.scale(sx, sy, pivotX, pivotY)

            val pad = layer.transform.paddingDp * dp
            val innerBounds =
                paddedInnerRectBounds(effectiveSlot.left, effectiveSlot.top, effectiveSlot.right, effectiveSlot.bottom, pad)
            val inner = RectF(innerBounds[0], innerBounds[1], innerBounds[2], innerBounds[3])

            // Containers only clip/transform and recurse; leaves paint, so only leaves are gated by the pass.
            val isContainer =
                layer is WidgetLayer.OverlapGroup || layer is WidgetLayer.StackGroup || layer is WidgetLayer.KomponentLayer || layer is WidgetLayer.RepeatLayer
            val target = if (isContainer || (seq > env.pass.from && seq <= env.pass.to)) canvas else env.sink
            env.curSeq = seq
            when (layer) {
                is WidgetLayer.OverlapGroup -> drawOverlapGroup(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.StackGroup -> drawStackGroup(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.KomponentLayer -> {
                    val scoped = mergeKomponentCtx(layer, ctx)
                    drawOverlapChildren(target, layer.children, inner, scoped, env, effectiveAlpha)
                }
                is WidgetLayer.TextLayer -> drawTextLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.ShapeLayer -> drawShapeLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.ProgressLayer -> drawProgressLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.ClockLayer -> drawClockLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.ChartLayer -> drawChartLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.IconLayer -> drawIconLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.ImageLayer -> drawImageLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.CalendarLayer -> drawCalendarLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.PathLayer -> drawPathLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.RepeatLayer -> drawRepeatLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.HeatmapLayer -> drawHeatmapLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.QrLayer -> drawQrLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.VisualizerLayer -> drawVisualizerLayer(target, layer, inner, ctx, env, effectiveAlpha)
                is WidgetLayer.ShaderLayer -> {
                    if (env.shaderCount < VWGT_MAX_SHADER_LAYERS && dev.vulcanlauncher.alloy.model.ShaderRegistry.isKnown(layer.shader)) {
                        env.shaderCount++
                        ShaderLayers.drawShaderLayer(target, layer, inner, ctx, env.dp, effectiveAlpha)
                    }
                }
                is WidgetLayer.ParticleLayer -> {
                    drawParticleLayer(target, layer, inner, ctx, env, effectiveAlpha)
                }
            }

            if (!isContainer && seq !in env.pass.overlaySeqs) env.pass.lastLeafSeq = seq
        } finally {
            env.accumRotDeg = prevRot
            env.accumScaleX = prevSx
            env.accumScaleY = prevSy
            env.animTintColor = prevTint
            env.animPathTrim = prevPathTrim
            // Exceptions must never corrupt the canvas save stack.
            canvas.restoreToCount(save)
        }
    }

    private fun mergeKomponentCtx(kp: WidgetLayer.KomponentLayer, ctx: FormulaContext): FormulaContext {
        if (kp.globals.isEmpty()) return ctx
        val merged = LinkedHashMap<String, String>(ctx.globals)
        for (g in kp.globals) merged[g.name] = g.value
        return ctx.copy(globals = merged)
    }

    private fun drawOverlapGroup(
        canvas: Canvas,
        group: WidgetLayer.OverlapGroup,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        if (group.pager) {
            val visiblePages = capPagerPages(group.children.filter { isLayerVisible(it, ctx, env) })
            if (visiblePages.isEmpty()) return
            val slotIdx = env.pagerSlotCounter++
            val savedPage =
                (env.pagerPages[slotIdx] ?: 0).let { p ->
                    ((p % visiblePages.size) + visiblePages.size) % visiblePages.size
                }
            val intervalMs = clampPagerIntervalMs(group.pagerIntervalMs)
            if (env.extractLiveOverlays &&
                canUseAutoPager(MIN_LIVE_OVERLAY_API, group.pager, visiblePages.size, env.accumRotDeg) &&
                env.livePagers.size < LIVE_PAGER_SLOTS &&
                isUnrotatedUnscaled(env)
            ) {
                val outRect = mapLogicalRectToOutDp(rect, env)
                val remainingOverlayPixels = MAX_LIVE_OVERLAY_PIXELS - env.overlayPixelsUsed[0]
                if (outRect.width() >= 12f && outRect.height() >= 12f && remainingOverlayPixels >= 64 * visiblePages.size) {
                    val desiredPageW = (outRect.width() * env.dp).roundToInt().coerceIn(8, 1600)
                    val desiredPageH = (outRect.height() * env.dp).roundToInt().coerceIn(8, 1600)
                    val localRect = RectF(0f, 0f, rect.width(), rect.height())
                    val fullPageW = rect.width() * env.outScaleX
                    val fullPageH = rect.height() * env.outScaleY
                    val renderedPages = ArrayList<LivePagerPage>(visiblePages.size)
                    for ((idx, pageChild) in visiblePages.withIndex()) {
                        val remainingPages = visiblePages.size - idx
                        val perPageBudget = ((MAX_LIVE_OVERLAY_PIXELS - env.overlayPixelsUsed[0]) / remainingPages).coerceAtLeast(1)
                        val fit = if (desiredPageW.toLong() * desiredPageH > perPageBudget) {
                            kotlin.math.sqrt(perPageBudget.toDouble() / (desiredPageW.toDouble() * desiredPageH.toDouble())).toFloat()
                        } else {
                            1f
                        }
                        val pagePxW = (desiredPageW * fit).roundToInt().coerceIn(1, desiredPageW)
                        val pagePxH = (desiredPageH * fit).roundToInt().coerceIn(1, desiredPageH)
                        env.overlayPixelsUsed[0] += pagePxW * pagePxH
                        val pageBmp = Bitmap.createBitmap(pagePxW, pagePxH, Bitmap.Config.ARGB_8888)
                        val pageTouch: TouchAction
                        try {
                            val pageCanvas = Canvas(pageBmp)
                            val pageEmitted = ArrayList<RenderedLayerRect>(12)
                            val pageEnv =
                                RenderEnv(
                                    dp = env.dp,
                                    imageResolver = env.imageResolver,
                                    fontResolver = env.fontResolver,
                                    docFonts = env.docFonts,
                                    emitted = pageEmitted,
                                    outScaleX = env.outScaleX,
                                    outScaleY = env.outScaleY,
                                    outOffsetX = 0f,
                                    outOffsetY = 0f,
                                    widthDp = outRect.width(),
                                    heightDp = outRect.height(),
                                    backingBitmap = pageBmp,
                                    extractLiveOverlays = false,
                                    activePagerSlot = slotIdx,
                                    nodeCounter = env.nodeCounter,
                                    measureCounter = env.measureCounter,
                                    overlayPixelsUsed = env.overlayPixelsUsed,
                                    ecoMode = env.ecoMode,
                                )
                            pageCanvas.save()
                            try {
                                val fitX = if (fullPageW > 0f) pagePxW / fullPageW else 1f
                                val fitY = if (fullPageH > 0f) pagePxH / fullPageH else 1f
                                pageCanvas.scale(env.outScaleX * fitX, env.outScaleY * fitY)
                                if (group.clipToBounds || group.clipRadiusDp > 0f) {
                                    val r = group.clipRadiusDp * env.dp
                                    val p = Path().apply { addRoundRect(localRect, r, r, Path.Direction.CW) }
                                    pageCanvas.clipPath(p)
                                }
                                drawOverlapChildren(pageCanvas, listOf(pageChild), localRect, ctx, pageEnv, alpha)
                            } finally {
                                pageCanvas.restore()
                            }
                            val rawTouch = pageEmitted.asReversed().firstOrNull { it.touch.type != TouchActionType.NONE }?.touch ?: TouchAction()
                            pageTouch = bindImplicitPagerSlot(resolveTouchTemplates(rawTouch, ctx), slotIdx)
                        } catch (e: Throwable) {
                            pageBmp.recycle()
                            for (prev in renderedPages) prev.bitmap.recycle()
                            throw e
                        }
                        renderedPages += LivePagerPage(idx, pageBmp, pageTouch, pageTouch.label.ifEmpty { pageChild.name })
                    }
                    env.livePagers +=
                        LivePagerOverlay(
                            slotIndex = slotIdx,
                            layerId = group.id,
                            name = group.name,
                            rectDp = outRect,
                            intervalMs = intervalMs,
                            autoStart = isPagerAutoStart(intervalMs),
                            transition = group.pagerTransition,
                            currentPage = savedPage,
                            pages = renderedPages,
                        )
                    env.pass.overlaySeqs += env.curSeq
                    return
                }
            }
            val clipSave = canvas.save()
            if (group.clipToBounds || group.clipRadiusDp > 0f) {
                val r = group.clipRadiusDp * env.dp
                val p = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
                canvas.clipPath(p)
            }
            val prevPagerSlot = env.activePagerSlot
            env.activePagerSlot = slotIdx
            drawOverlapChildren(canvas, listOf(visiblePages[savedPage]), rect, ctx, env, alpha)
            env.activePagerSlot = prevPagerSlot
            canvas.restoreToCount(clipSave)
            return
        }
        val clipSave = canvas.save()
        if (group.clipToBounds || group.clipRadiusDp > 0f) {
            val r = group.clipRadiusDp * env.dp
            val p = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
            canvas.clipPath(p)
        }
        drawOverlapChildren(canvas, group.children, rect, ctx, env, alpha)
        canvas.restoreToCount(clipSave)
    }

    /** Supports KWGT-style ShapeLayer AND vwgt-2 PathLayer `CLIP_NEXT`, `CLIP_ALL`, and `CLEAR` masking inside OverlapGroups! */
    private fun drawOverlapChildren(
        canvas: Canvas,
        children: List<WidgetLayer>,
        parentRect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val groupSave = canvas.save()
        var pendingClipNext: Path? = null
        try {
            for (child in children) {
                if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) break
                if (!isLayerVisible(child, ctx, env)) continue
                val (cw, ch) = measureLayerPx(child, parentRect.width(), parentRect.height(), ctx, env)
                val dx = FormulaEngine.evalNumber(child.transform.xDp, ctx, 0f) * env.dp
                val dy = FormulaEngine.evalNumber(child.transform.yDp, ctx, 0f) * env.dp
                val a = child.transform.anchor
                val left = parentRect.left + (parentRect.width() - cw) * a.fx + dx
                val top = parentRect.top + (parentRect.height() - ch) * a.fy + dy
                val childRect = RectF(left, top, left + cw, top + ch)

                if (child is WidgetLayer.ShapeLayer && (child.clipMode == ClipMode.CLIP_NEXT || child.clipMode == ClipMode.CLIP_ALL)) {
                    val maskPath = buildShapePath(child, childRect, ctx, env.dp)
                    if (child.clipMode == ClipMode.CLIP_ALL) {
                        canvas.clipPath(maskPath)
                    } else {
                        // Consecutive CLIP_NEXT paths intersect rather than silently overwriting the first clip.
                        pendingClipNext =
                            if (pendingClipNext != null) {
                                Path(pendingClipNext).apply { op(maskPath, Path.Op.INTERSECT) }
                            } else maskPath
                    }
                    continue
                }
                if (child is WidgetLayer.PathLayer && (child.clipMode == ClipMode.CLIP_NEXT || child.clipMode == ClipMode.CLIP_ALL)) {
                    val remOps = (VWGT_MAX_TOTAL_PATH_OPS - env.pathOpsUsed).coerceAtLeast(0)
                    if (remOps > 0) {
                        val maskPath =
                            VectorIcons.buildScaledPath(
                                child.pathData,
                                child.viewBoxW,
                                child.viewBoxH,
                                childRect,
                                child.fillRule.equals("evenodd", true),
                                minOf(VWGT_MAX_PATH_OPS, remOps),
                            )
                        if (maskPath != null) {
                            if (child.clipMode == ClipMode.CLIP_ALL) {
                                canvas.clipPath(maskPath)
                            } else {
                                pendingClipNext =
                                    if (pendingClipNext != null) {
                                        Path(pendingClipNext).apply { op(maskPath, Path.Op.INTERSECT) }
                                    } else maskPath
                            }
                        }
                    }
                    continue
                }

                if (pendingClipNext != null) {
                    val s = canvas.save()
                    try {
                        canvas.clipPath(pendingClipNext)
                        drawLayer(canvas, child, childRect, ctx, env, alpha)
                    } finally {
                        canvas.restoreToCount(s)
                    }
                    pendingClipNext = null
                } else {
                    drawLayer(canvas, child, childRect, ctx, env, alpha)
                }
            }
        } finally {
            canvas.restoreToCount(groupSave)
        }
    }

    private fun drawStackGroup(
        canvas: Canvas,
        stack: WidgetLayer.StackGroup,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val visible = stack.children.filter { isLayerVisible(it, ctx, env) }
        if (visible.isEmpty()) return
        val gap = stack.gapDp * env.dp
        val isVert = stack.orientation == StackOrientation.VERTICAL
        val n = visible.size
        val dp = env.dp

        // Grid mode: columns > 0 or autoFitMinDp > 0
        if (stack.columns > 0 || stack.autoFitMinDp > 0f) {
            val crossGap = (if (stack.crossGapDp > 0f) stack.crossGapDp else stack.gapDp) * dp
            val effectiveCols = computeAutoFitColumns(rect.width(), stack.autoFitMinDp, gap, stack.columns, stack.autoFitMinDp, dp)
            val colW = ((rect.width() - gap * (effectiveCols - 1)) / effectiveCols).coerceAtLeast(1f)
            var rowIdx = 0
            var colIdx = 0
            var cursorY = rect.top
            var rowMaxH = 0f
            // First pass: compute row heights
            val rowHeights = ArrayList<Float>()
            var currentRowMaxH = 0f
            var itemsInRow = 0
            val childSizes = ArrayList<Pair<Float, Float>>(visible.size)
            for (child in visible) {
                val (cw, ch) = measureLayerPx(child, colW, rect.height(), ctx, env)
                childSizes += cw to ch
                if (ch > currentRowMaxH) currentRowMaxH = ch
                itemsInRow++
                if (itemsInRow >= effectiveCols) {
                    rowHeights += currentRowMaxH
                    currentRowMaxH = 0f
                    itemsInRow = 0
                }
            }
            if (itemsInRow > 0) rowHeights += currentRowMaxH

            // Second pass: draw
            for (i in visible.indices) {
                if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) break
                val child = visible[i]
                val (cw, ch) = childSizes[i]
                val row = i / effectiveCols
                val col = i % effectiveCols
                val x = rect.left + col * (colW + gap)
                val y = rect.top + rowHeights.take(row).sum() + crossGap * row
                val dx = FormulaEngine.evalNumber(child.transform.xDp, ctx, 0f) * dp
                val dy = FormulaEngine.evalNumber(child.transform.yDp, ctx, 0f) * dp
                // Center child within its grid cell
                val cellX = x + (colW - cw) * 0.5f
                drawLayer(canvas, child, RectF(cellX + dx, y + dy, cellX + dx + cw, y + dy + ch), ctx, env, alpha)
            }
            return
        }

        // Wrap mode
        if (stack.wrap) {
            val crossGap = (if (stack.crossGapDp > 0f) stack.crossGapDp else stack.gapDp) * dp
            // Two-pass wrap: measure every child and group into lines first (recording each
            // line's true max cross size), then position and cross-align every child against
            // its own line's finalized lineCrossSize.
            val sizes = ArrayList<Pair<Float, Float>>(visible.size)
            for (child in visible) {
                sizes += measureLayerPx(child, rect.width(), rect.height(), ctx, env)
            }
            if (isVert) {
                // Vertical stack wraps onto subsequent columns: main = height, cross = width.
                val lines = groupWrapLines(sizes.map { it.second to it.first }, rect.height(), gap)
                var cursorX = rect.left
                for (line in lines) {
                    var cursorY = rect.top
                    for (j in 0 until line.count) {
                        if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) return
                        val i = line.startIndex + j
                        val child = visible[i]
                        val cw = sizes[i].first
                        val ch = sizes[i].second
                        val dx = FormulaEngine.evalNumber(child.transform.xDp, ctx, 0f) * dp
                        val dy = FormulaEngine.evalNumber(child.transform.yDp, ctx, 0f) * dp
                        val x =
                            when (stack.align) {
                                CrossAlign.START -> cursorX
                                CrossAlign.CENTER -> cursorX + (line.lineCrossSize - cw) * 0.5f
                                CrossAlign.END -> cursorX + line.lineCrossSize - cw
                            }
                        drawLayer(canvas, child, RectF(x + dx, cursorY + dy, x + dx + cw, cursorY + dy + ch), ctx, env, alpha)
                        cursorY += ch + if (j < line.count - 1) gap else 0f
                    }
                    cursorX += line.lineCrossSize + crossGap
                }
            } else {
                // Horizontal stack wraps onto subsequent rows: main = width, cross = height.
                val lines = groupWrapLines(sizes, rect.width(), gap)
                var cursorY = rect.top
                for (line in lines) {
                    var cursorX = rect.left
                    for (j in 0 until line.count) {
                        if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) return
                        val i = line.startIndex + j
                        val child = visible[i]
                        val cw = sizes[i].first
                        val ch = sizes[i].second
                        val dx = FormulaEngine.evalNumber(child.transform.xDp, ctx, 0f) * dp
                        val dy = FormulaEngine.evalNumber(child.transform.yDp, ctx, 0f) * dp
                        val y =
                            when (stack.align) {
                                CrossAlign.START -> cursorY
                                CrossAlign.CENTER -> cursorY + (line.lineCrossSize - ch) * 0.5f
                                CrossAlign.END -> cursorY + line.lineCrossSize - ch
                            }
                        drawLayer(canvas, child, RectF(cursorX + dx, y + dy, cursorX + dx + cw, y + dy + ch), ctx, env, alpha)
                        cursorX += cw + if (j < line.count - 1) gap else 0f
                    }
                    cursorY += line.lineCrossSize + crossGap
                }
            }
            return
        }

        // Default non-wrapping/non-grid layout (unchanged)
        val totalGrow = visible.sumOf { it.transform.flexGrow.coerceAtLeast(0f).toDouble() }.toFloat()
        val sizes =
            if (totalGrow > 0f && stack.distribute != StackDistribute.EQUAL) {
                val fixedSizes =
                    visible.map { child ->
                        if (child.transform.flexGrow > 0f) 0f to 0f
                        else measureLayerPx(child, rect.width(), rect.height(), ctx, env)
                    }
                val usedPrimary =
                    fixedSizes.sumOf { (if (isVert) it.second else it.first).toDouble() }.toFloat() + gap * (n - 1).coerceAtLeast(0)
                val availPrimary = ((if (isVert) rect.height() else rect.width()) - usedPrimary).coerceAtLeast(0f)
                visible.mapIndexed { i, child ->
                    val g = child.transform.flexGrow
                    if (g > 0f) {
                        val share = (availPrimary * (g / totalGrow)).coerceAtLeast(1f)
                        if (isVert) {
                            val (cw, _) = measureLayerPx(child, rect.width(), share, ctx, env)
                            cw to share
                        } else {
                            val (_, ch) = measureLayerPx(child, share, rect.height(), ctx, env)
                            share to ch
                        }
                    } else fixedSizes[i]
                }
            } else {
                visible.map { child ->
                    if (!isVert && stack.distribute == StackDistribute.EQUAL) {
                        val slotW = ((rect.width() - gap * (n - 1)) / n).coerceAtLeast(1f)
                        val (_, ch) = measureLayerPx(child, slotW, rect.height(), ctx, env)
                        slotW to ch
                    } else if (isVert && stack.distribute == StackDistribute.EQUAL) {
                        val slotH = ((rect.height() - gap * (n - 1)) / n).coerceAtLeast(1f)
                        val (cw, _) = measureLayerPx(child, rect.width(), slotH, ctx, env)
                        cw to slotH
                    } else {
                        measureLayerPx(child, rect.width(), rect.height(), ctx, env)
                    }
                }
            }

        val totalPrimary = sizes.sumOf { (if (isVert) it.second else it.first).toDouble() }.toFloat()
        val effGap =
            if (stack.distribute == StackDistribute.SPACE_BETWEEN && n > 1) {
                val avail = if (isVert) rect.height() else rect.width()
                ((avail - totalPrimary) / (n - 1)).coerceAtLeast(0f)
            } else gap

        var cursor = if (isVert) rect.top else rect.left
        for (i in visible.indices) {
            if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) break
            val child = visible[i]
            val (cw, ch) = sizes[i]
            val dx = FormulaEngine.evalNumber(child.transform.xDp, ctx, 0f) * env.dp
            val dy = FormulaEngine.evalNumber(child.transform.yDp, ctx, 0f) * env.dp
            val childRect =
                if (isVert) {
                    val x =
                        when (stack.align) {
                            CrossAlign.START -> rect.left
                            CrossAlign.CENTER -> rect.left + (rect.width() - cw) * 0.5f
                            CrossAlign.END -> rect.right - cw
                        }
                    RectF(x + dx, cursor + dy, x + dx + cw, cursor + dy + ch).also { cursor += ch + effGap }
                } else {
                    val y =
                        when (stack.align) {
                            CrossAlign.START -> rect.top
                            CrossAlign.CENTER -> rect.top + (rect.height() - ch) * 0.5f
                            CrossAlign.END -> rect.bottom - ch
                        }
                    RectF(cursor + dx, y + dy, cursor + dx + cw, y + dy + ch).also { cursor += cw + effGap }
                }
            drawLayer(canvas, child, childRect, ctx, env, alpha)
        }
    }

    private fun buildTextPaint(
        layer: WidgetLayer.TextLayer,
        ctx: FormulaContext,
        env: RenderEnv,
        alphaMult: Float,
    ): TextPaint {
        val baseColor = FormulaEngine.evalColorInt(layer.color, ctx, 0xFF1A1B1D.toInt())
        val tintedColor = env.animTintColor ?: baseColor
        val finalColor = multiplyAlpha(tintedColor, alphaMult)
        val rawFamily =
            if (layer.fontFamily.contains('$') || layer.fontFamily.contains("{{")) {
                FormulaEngine.evalTemplate(layer.fontFamily, ctx).trim().ifEmpty { "sans" }
            } else {
                layer.fontFamily
            }
        val tf = resolveTypeface(rawFamily, layer.weight, layer.italic, env.docFonts, env.fontResolver)
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = finalColor
            textSize = layer.sizeSp * env.dp
            typeface = tf
            letterSpacing = layer.letterSpacing
            // Wave 2A: variable font axes (CSS-style "'wght' 700, 'wdth' 115" settings, API 26+).
            buildFontVariationSettings(layer.fontAxes, layer.weight)?.let { settings ->
                runCatching { setFontVariationSettings(settings) }
            }
            if (layer.shadow.radiusDp > 0f) {
                val shCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.shadow.color, ctx, 0x55000000), alphaMult)
                setShadowLayer(layer.shadow.radiusDp * env.dp, layer.shadow.dxDp * env.dp, layer.shadow.dyDp * env.dp, shCol)
            }
        }
    }

    private fun resolveTypeface(
        family: String,
        weight: Int,
        italic: Boolean,
        docFonts: Map<String, String>,
        resolver: (String) -> Typeface?,
    ): Typeface {
        val embeddedB64 = lookupEmbeddedFont(docFonts, family)
        if (embeddedB64 != null) {
            EmbeddedFontCache.resolve(embeddedB64, weight, italic)?.let { return it }
        }
        val custom = resolver(family)
        val base =
            custom ?: when (family.lowercase(Locale.US)) {
                "serif" -> Typeface.SERIF
                "mono", "monospace" -> Typeface.MONOSPACE
                "condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                else -> Typeface.SANS_SERIF
            }
        return EmbeddedFontCache.applyWeightAndItalic(base, weight, italic)
    }

    private fun applyTextCase(s: String, mode: TextCaseMode): String =
        when (mode) {
            TextCaseMode.NONE -> s
            TextCaseMode.UPPER -> s.uppercase(Locale.US)
            TextCaseMode.LOWER -> s.lowercase(Locale.US)
            TextCaseMode.CAPITALIZE ->
                s.split(' ').joinToString(" ") { w ->
                    w.lowercase(Locale.US).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                }
        }

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        widthPx: Int,
        layer: WidgetLayer.TextLayer,
    ): StaticLayout {
        val alignment =
            when (layer.align) {
                TextAlignMode.LEFT -> Layout.Alignment.ALIGN_NORMAL
                TextAlignMode.CENTER -> Layout.Alignment.ALIGN_CENTER
                TextAlignMode.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            }
        val effMaxLines = TextLayoutSupport.effectiveMaxLines(layer.maxLines, layer.whiteSpace)
        val layoutW =
            if (!TextLayoutSupport.shouldWrapLines(layer.whiteSpace) && !layer.ellipsis) {
                maxOf(widthPx, 10_000)
            } else {
                widthPx.coerceAtLeast(1)
            }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, layoutW)
            .setAlignment(alignment)
            .setTextDirection(android.text.TextDirectionHeuristics.LTR)
            .setIncludePad(false)
            .setLineSpacing(0f, layer.lineHeightMult)
            .setMaxLines(effMaxLines)
            .apply { if (layer.ellipsis) setEllipsize(TextUtils.TruncateAt.END) }
            .build()
    }

    /**
     * Wave 2A: BBCode text with `[icon=name[:color]]` rendered as a real inline vector icon
     * ([InlineVectorIconSpan]) instead of the placeholder highlight span.
     */
    private fun bbCodeWithInlineIcons(input: String): CharSequence {
        val base = bbCodeToCharSequence(input)
        if (!input.contains("[icon=", ignoreCase = true)) return base
        val parsed = parseBbCodeMarkup(input)
        val icons =
            parsed.spans.mapNotNull { r ->
                (r.style as? BbSpanStyle.InlineIcon)?.let { r to it }
            }
        if (icons.isEmpty()) return base
        val sp = base as? Spannable ?: SpannableString(base)
        for ((range, icon) in icons) {
            for (old in sp.getSpans(0, sp.length, BackgroundColorSpan::class.java)) {
                if (sp.getSpanStart(old) == range.start && sp.getSpanEnd(old) == range.end) sp.removeSpan(old)
            }
            sp.setSpan(InlineVectorIconSpan(icon.name, icon.argb), range.start, range.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sp
    }

    /** Wave 2A: widens/narrows the advance of every space character by [wordSpacingDp] dp. */
    private fun applyWordSpacing(styled: CharSequence, wordSpacingDp: Float, dp: Float): CharSequence {
        if (kotlin.math.abs(wordSpacingDp) <= 0.01f) return styled
        val extra = wordSpacingDp * dp
        val sp = styled as? Spannable ?: SpannableString(styled)
        val s = sp.toString()
        for (i in s.indices) {
            if (s[i] == ' ') sp.setSpan(WordSpacingSpan(extra), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sp
    }

    /**
     * Wave 2A: draws every non-empty shadow in [layer.shadows] (up to 6, plus the legacy
     * [WidgetLayer.TextLayer.shadow] first) as its own pass via [draw]. When `shadows` is empty
     * this is a no-op and the single paint-level shadow set by [buildTextPaint] applies.
     */
    private fun drawTextShadowPasses(
        layer: WidgetLayer.TextLayer,
        tp: TextPaint,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
        draw: (TextPaint) -> Unit,
    ) {
        val extras = layer.shadows.filter { it.radiusDp > 0f }.take(6)
        if (extras.isEmpty()) return
        // Multi-shadow mode: replay the paint's own shadow (layer.shadow) as an explicit pass.
        tp.clearShadowLayer()
        val all =
            buildList {
                if (layer.shadow.radiusDp > 0f) add(layer.shadow)
                addAll(extras)
            }
        for (sh in all) {
            val sp =
                TextPaint(tp).apply {
                    clearShadowLayer()
                    setShadowLayer(
                        sh.radiusDp.coerceAtLeast(0.5f) * env.dp,
                        sh.dxDp * env.dp,
                        sh.dyDp * env.dp,
                        multiplyAlpha(FormulaEngine.evalColorInt(sh.color, ctx, 0x33000000), alpha),
                    )
                }
            draw(sp)
        }
    }

    /** Wave 2A: binary-searches the text size in [minSizeSp..maxSizeSp] that fits [boxWidthPx]. */
    private fun autoFitTextSize(
        styled: CharSequence,
        tp: TextPaint,
        boxWidthPx: Float,
        layer: WidgetLayer.TextLayer,
        dp: Float,
    ) {
        if (boxWidthPx <= 1f) return
        val minSp = (if (layer.minSizeSp > 0f) layer.minSizeSp else 6f).coerceAtLeast(1f)
        val maxSp = (if (layer.maxSizeSp > 0f) layer.maxSizeSp else layer.sizeSp).coerceAtLeast(minSp)
        val fitted =
            autoFitTextSizeSp(
                measureWidthPx = { sp ->
                    tp.textSize = sp * dp
                    Layout.getDesiredWidth(styled, tp)
                },
                boxWidthPx = boxWidthPx,
                minSp = minSp,
                maxSp = maxSp,
                startSp = layer.sizeSp,
            )
        tp.textSize = fitted * dp
    }

    /** Wave 2A: scales a TextLayer's SVG [pathData] into [rect] for drawTextOnPath. */
    private fun buildTextOnPath(layer: WidgetLayer.TextLayer, rect: RectF): Path? {
        val ops = parseSvgPathOps(layer.pathData) ?: return null
        val raw = Path()
        for (op in ops) {
            when (op) {
                is SvgOp.Move -> raw.moveTo(op.x, op.y)
                is SvgOp.Line -> raw.lineTo(op.x, op.y)
                is SvgOp.Cubic -> raw.cubicTo(op.x1, op.y1, op.x2, op.y2, op.x, op.y)
                is SvgOp.Quad -> raw.quadTo(op.x1, op.y1, op.x, op.y)
                SvgOp.Close -> raw.close()
            }
        }
        val bounds = RectF()
        raw.computeBounds(bounds, true)
        val t =
            computeTextOnPathTransform(
                boundsLeft = bounds.left,
                boundsTop = bounds.top,
                boundsW = bounds.width(),
                boundsH = bounds.height(),
                rectLeft = rect.left,
                rectTop = rect.top,
                rectW = rect.width(),
                rectH = rect.height(),
            ) ?: return null
        // Translate origin to (0,0), scale to fit, then place into the target rect.
        val m =
            Matrix().apply {
                setTranslate(t[0], t[1])
                postScale(t[2], t[3])
                postTranslate(t[4], t[5])
            }
        raw.transform(m)
        return raw
    }

    /** Wave 2A: advance-widening span for word spacing; spaces stay invisible. */
    private class WordSpacingSpan(private val extraPx: Float) : ReplacementSpan() {
        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
            (paint.measureText(text, start, end) + extraPx).coerceAtLeast(0f).roundToInt()

        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            // A space has no glyph; the span only adjusts the advance width.
        }
    }

    /** No-op replacement span matching [InlineVectorIconSpan] width so stroke passes never draw tofu boxes. */
    private class InlineIconSpacerSpan : ReplacementSpan() {
        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
            kotlin.math.ceil(paint.textSize.toDouble()).toInt().coerceAtLeast(1)

        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            // Intentionally blank: the fill pass draws the actual vector icon.
        }
    }

    private fun buildStrokeTextCharSequence(styled: CharSequence, plain: String): CharSequence {
        val sp = styled as? Spanned ?: return plain
        val icons = sp.getSpans(0, sp.length, InlineVectorIconSpan::class.java)
        if (icons.isEmpty()) return plain
        val out = SpannableString(plain)
        for (icon in icons) {
            out.setSpan(InlineIconSpacerSpan(), sp.getSpanStart(icon), sp.getSpanEnd(icon), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return out
    }

    /** Wave 2A: inline `[icon=name[:color]]` span drawing a VectorIcons icon at line height. */
    private class InlineVectorIconSpan(private val iconName: String, private val explicitColor: Int?) : ReplacementSpan() {
        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
            kotlin.math.ceil(paint.textSize.toDouble()).toInt().coerceAtLeast(1)

        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            val side = paint.textSize.coerceAtLeast(1f)
            val iconRect = RectF(x, y + paint.ascent(), x + side, y + paint.ascent() + side)
            VectorIcons.drawIcon(canvas, iconName, iconRect, explicitColor ?: paint.color, side * 0.08f)
        }
    }

    private fun drawTextLayer(
        canvas: Canvas,
        layer: WidgetLayer.TextLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        if (env.extractLiveOverlays &&
            canUseLiveChronometer(MIN_LIVE_OVERLAY_API, layer.liveTimer, env.accumRotDeg) &&
            env.liveChronometers.size < LIVE_CHRONOMETER_SLOTS &&
            isUnrotatedUnscaled(env)
        ) {
            val resolvedKey = sanitizeId(FormulaEngine.evalTemplate(layer.liveTimer, ctx))
            val chronoState = computeChronometerState(ctx.timers[resolvedKey], ctx.nowMs, elapsedRealtimeMs = 0L)
            if (chronoState.useChronometer) {
                val baseColor = FormulaEngine.evalColorInt(layer.color, ctx, 0xFF1A1B1D.toInt())
                val finalColor = multiplyAlpha(baseColor, alpha)
                val outRect = mapLogicalRectToOutDp(rect, env)
                val scale = min(env.outScaleX, env.outScaleY)
                val fmt = FormulaEngine.evalTemplate(layer.liveTimerFormat, ctx).trim().takeIf { it.isNotEmpty() }
                env.liveChronometers +=
                    LiveChronometerOverlay(
                        layerId = layer.id,
                        name = layer.name,
                        rectDp = outRect,
                        timerKey = resolvedKey,
                        format = fmt,
                        remainingMs = chronoState.remainingMs,
                        running = chronoState.running,
                        countDown = chronoState.countDown,
                        textColorInt = finalColor,
                        textSizeDp = (layer.sizeSp * scale).coerceIn(6f, 160f),
                        align = layer.align,
                        letterSpacing = layer.letterSpacing,
                    )
                env.pass.overlaySeqs += env.curSeq
                return
            }
        }
        val raw =
            TextLayoutSupport.normalizeWhiteSpace(
                applyTextCase(FormulaEngine.evalTemplate(layer.text, ctx), layer.caseMode),
                layer.whiteSpace,
            )
        if (raw.isEmpty()) return
        val styled = applyWordSpacing(bbCodeWithInlineIcons(raw), layer.wordSpacingDp, env.dp)
        val plain = styled.toString()
        val tp = buildTextPaint(layer, ctx, env, alpha)

        // Curved arc text (centered around arcStartDeg so Web Studio and Android match 1:1)
        if (kotlin.math.abs(layer.arcRadiusDp) >= 12f) {
            val r = kotlin.math.abs(layer.arcRadiusDp) * env.dp
            val cx = rect.centerX()
            val cy = rect.centerY() + if (layer.arcRadiusDp > 0f) r else -r
            val oval = RectF(cx - r, cy - r, cx + r, cy + r)
            val arcPath =
                Path().apply {
                    val sweep = if (layer.arcRadiusDp > 0f) 359f else -359f
                    val start = layer.arcStartDeg - sweep / 2f
                    addArc(oval, start, sweep)
                }
            tp.textAlign = Paint.Align.CENTER
            applyTextFill(tp, layer.textFill, rect, ctx, alpha)
            canvas.drawTextOnPath(plain, arcPath, 0f, 0f, tp)
            return
        }

        // Wave 2A: text along an arbitrary SVG path (drawTextOnPath with stroke & shadows).
        if (layer.pathData.isNotBlank()) {
            val textPath = buildTextOnPath(layer, rect)
            if (textPath != null) {
                val hOffset = PathMeasure(textPath, false).length * (layer.pathOffsetPct / 100f)
                tp.textAlign = Paint.Align.LEFT
                applyTextFill(tp, layer.textFill, rect, ctx, alpha)
                drawTextShadowPasses(layer, tp, ctx, env, alpha) { p ->
                    canvas.drawTextOnPath(plain, textPath, hOffset, 0f, p)
                }
                if (layer.stroke.widthDp > 0f) {
                    val sp =
                        TextPaint(tp).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = layer.stroke.widthDp * 2f * env.dp
                            strokeJoin = Paint.Join.ROUND
                            val strokeFill = layer.stroke.fill
                            if (strokeFill != null && strokeFill.mode != FillMode.NONE) {
                                shader = buildFillShader(strokeFill, rect, ctx, alpha)
                                if (strokeFill.mode == FillMode.SOLID) {
                                    // buildFillShader returns null for SOLID: take the fill color.
                                    color = multiplyAlpha(FormulaEngine.evalColorInt(strokeFill.color, ctx, 0xFF000000.toInt()), alpha)
                                }
                            } else {
                                shader = null
                                color = multiplyAlpha(FormulaEngine.evalColorInt(layer.stroke.color, ctx, 0xFF000000.toInt()), alpha)
                            }
                            clearShadowLayer()
                        }
                    canvas.drawTextOnPath(plain, textPath, hOffset, 0f, sp)
                }
                canvas.drawTextOnPath(plain, textPath, hOffset, 0f, tp)
                return
            }
        }

        // Wave 2A: auto-fit text size into [minSizeSp..maxSizeSp] so it fits the box width.
        if ((layer.fitWidth || layer.minSizeSp > 0f || layer.maxSizeSp > 0f) && layer.maxLines == 1) {
            autoFitTextSize(styled, tp, rect.width(), layer, env.dp)
        }

        val sl = buildStaticLayout(styled, tp, rect.width().roundToInt().coerceAtLeast(1), layer)
        if (layer.textFill != null && layer.textFill.mode != FillMode.NONE) {
            val textBounds = RectF(0f, 0f, sl.width.toFloat().coerceAtLeast(1f), sl.height.toFloat().coerceAtLeast(1f))
            applyTextFill(tp, layer.textFill, textBounds, ctx, alpha)
        }
        // Wave 2A: image-filled text via a cover-scaled BitmapShader over the text bounds.
        if (layer.textImage.isNotBlank()) {
            val key = FormulaEngine.evalTemplate(layer.textImage, ctx).trim()
            val bmp =
                if (key.isEmpty()) null
                else env.imageResolver(key) ?: if (key.startsWith("data:image/")) decodeDataImageBitmap(key) else null
            if (bmp != null && !bmp.isRecycled) {
                val textBounds = RectF(0f, 0f, sl.width.toFloat().coerceAtLeast(1f), sl.height.toFloat().coerceAtLeast(1f))
                val bw = bmp.width.toFloat().coerceAtLeast(1f)
                val bh = bmp.height.toFloat().coerceAtLeast(1f)
                val cover = maxOf(textBounds.width() / bw, textBounds.height() / bh)
                val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                shader.setLocalMatrix(
                    Matrix().apply {
                        setScale(cover, cover)
                        postTranslate(
                            (textBounds.width() - bw * cover) * 0.5f,
                            (textBounds.height() - bh * cover) * 0.5f,
                        )
                    },
                )
                tp.shader = shader
            }
        }
        val rectW = rect.width().coerceAtLeast(1f)
        val rectH = rect.height().coerceAtLeast(1f)
        val alignOffsetX = nowrapAlignOffsetX(rectW, sl.width.toFloat(), layer.align)
        val strokeText = buildStrokeTextCharSequence(styled, plain)
        canvas.save()
        try {
            canvas.translate(rect.left, rect.top)
            if (!layer.ellipsis || !TextLayoutSupport.shouldWrapLines(layer.whiteSpace)) {
                canvas.clipRect(0f, 0f, rectW, rectH)
            }
            if (alignOffsetX != 0f) canvas.translate(alignOffsetX, 0f)
            // Wave 2A: multiple text shadows drawn in order before the final crisp pass.
            drawTextShadowPasses(layer, tp, ctx, env, alpha) { p ->
                buildStaticLayout(styled, p, rect.width().roundToInt().coerceAtLeast(1), layer).draw(canvas)
            }
            if (layer.stroke.widthDp > 0f) {
                val sp =
                    TextPaint(tp).apply {
                        style = Paint.Style.STROKE
                        // The fill covers the inner half, so the visible outline is widthDp, as in Studio.
                        strokeWidth = layer.stroke.widthDp * 2f * env.dp
                        strokeJoin = Paint.Join.ROUND
                        val strokeFill = layer.stroke.fill
                        if (strokeFill != null && strokeFill.mode != FillMode.NONE) {
                            shader = buildFillShader(strokeFill, rect, ctx, alpha)
                            if (strokeFill.mode == FillMode.SOLID) {
                                // buildFillShader returns null for SOLID: take the fill color.
                                color = multiplyAlpha(FormulaEngine.evalColorInt(strokeFill.color, ctx, 0xFF000000.toInt()), alpha)
                            }
                        } else {
                            shader = null
                            color = multiplyAlpha(FormulaEngine.evalColorInt(layer.stroke.color, ctx, 0xFF000000.toInt()), alpha)
                        }
                        clearShadowLayer()
                    }
                buildStaticLayout(strokeText, sp, rect.width().roundToInt().coerceAtLeast(1), layer).draw(canvas)
            }
            sl.draw(canvas)
            layer.decoration?.takeUnless { it.isEmpty() }?.let { dec ->
                drawTextDecoration(canvas, sl, dec, tp, ctx, env.dp, alpha)
            }
        } finally {
            canvas.restore()
        }
    }

    private fun applyTextFill(tp: TextPaint, fill: FillSpec?, bounds: RectF, ctx: FormulaContext, alpha: Float) {
        if (fill == null || fill.mode == FillMode.NONE) return
        if (fill.mode == FillMode.SOLID) {
            tp.color = multiplyAlpha(FormulaEngine.evalColorInt(fill.color, ctx, tp.color), alpha)
        } else {
            buildFillShader(fill, bounds, ctx, alpha)?.let { tp.shader = it }
        }
    }

    private fun buildShapePath(layer: WidgetLayer.ShapeLayer, rect: RectF, ctx: FormulaContext, dp: Float): Path {
        val path = Path()
        when (layer.kind) {
            ShapeKind.RECT -> path.addRect(rect, Path.Direction.CW)
            ShapeKind.ROUND_RECT -> {
                if (layer.superellipseExp != 4f) {
                    // Explicit superellipse exponent override: draw via superellipsePoints so
                    // `exp` works on round_rect too, matching Web (default 4f keeps round rects).
                    addSuperellipsePath(path, rect, layer.superellipseExp)
                } else if (layer.cornerRadiiDp.size == 4) {
                    val tl = layer.cornerRadiiDp[0] * dp
                    val tr = layer.cornerRadiiDp[1] * dp
                    val br = layer.cornerRadiiDp[2] * dp
                    val bl = layer.cornerRadiiDp[3] * dp
                    path.addRoundRect(rect, floatArrayOf(tl, tl, tr, tr, br, br, bl, bl), Path.Direction.CW)
                } else {
                    val r = layer.cornerRadiusDp * dp
                    path.addRoundRect(rect, r, r, Path.Direction.CW)
                }
            }
            ShapeKind.CIRCLE -> {
                val rad = min(rect.width(), rect.height()) * 0.5f
                path.addCircle(rect.centerX(), rect.centerY(), rad, Path.Direction.CW)
            }
            ShapeKind.OVAL -> path.addOval(rect, Path.Direction.CW)
            ShapeKind.ARC -> {
                val start = FormulaEngine.evalNumber(layer.startAngleDeg, ctx, -90f)
                val sweep = FormulaEngine.evalNumber(layer.sweepAngleDeg, ctx, 270f)
                path.addArc(rect, start, sweep)
            }
            ShapeKind.PIE -> {
                val start = FormulaEngine.evalNumber(layer.startAngleDeg, ctx, -90f)
                val sweep = FormulaEngine.evalNumber(layer.sweepAngleDeg, ctx, 270f)
                path.moveTo(rect.centerX(), rect.centerY())
                path.arcTo(rect, start, sweep)
                path.close()
            }
            ShapeKind.TRIANGLE -> {
                path.moveTo(rect.centerX(), rect.top)
                path.lineTo(rect.right, rect.bottom)
                path.lineTo(rect.left, rect.bottom)
                path.close()
            }
            ShapeKind.POLYGON -> {
                val n = layer.sides.coerceIn(3, 16)
                val rx = rect.width() * 0.5f
                val ry = rect.height() * 0.5f
                val cx = rect.centerX()
                val cy = rect.centerY()
                for (i in 0 until n) {
                    val a = -PI / 2.0 + (2.0 * PI * i / n)
                    val x = cx + (rx * cos(a)).toFloat()
                    val y = cy + (ry * sin(a)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            ShapeKind.STAR -> {
                val n = layer.sides.coerceIn(3, 12)
                val outerRx = rect.width() * 0.5f
                val outerRy = rect.height() * 0.5f
                val innerRatio = layer.innerRatio.coerceIn(0.1f, 0.95f)
                val innerRx = outerRx * innerRatio
                val innerRy = outerRy * innerRatio
                val cx = rect.centerX()
                val cy = rect.centerY()
                for (i in 0 until n * 2) {
                    val a = -PI / 2.0 + (PI * i / n)
                    val rx = if (i % 2 == 0) outerRx else innerRx
                    val ry = if (i % 2 == 0) outerRy else innerRy
                    val x = cx + (rx * cos(a)).toFloat()
                    val y = cy + (ry * sin(a)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            ShapeKind.SQUIRCLE -> {
                // Wave 2A: parametric superellipse |x/a|^n + |y/b|^n = 1 (n=2 ellipse, higher = squarer).
                addSuperellipsePath(path, rect, layer.superellipseExp)
            }
            ShapeKind.RHOMBUS -> {
                path.moveTo(rect.centerX(), rect.top)
                path.lineTo(rect.right, rect.centerY())
                path.lineTo(rect.centerX(), rect.bottom)
                path.lineTo(rect.left, rect.centerY())
                path.close()
            }
            ShapeKind.CAPSULE -> {
                val r = min(rect.width(), rect.height()) * 0.5f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            ShapeKind.LINE -> {
                path.moveTo(rect.left, rect.centerY())
                path.lineTo(rect.right, rect.centerY())
            }
        }
        return path
    }

    /** Appends a parametric superellipse `|x/a|^n + |y/b|^n = 1` inscribed in [rect] to [path]. */
    private fun addSuperellipsePath(path: Path, rect: RectF, exp: Float) {
        val pts = superellipsePoints(rect.width() * 0.5f, rect.height() * 0.5f, exp, 64)
        val cx = rect.centerX()
        val cy = rect.centerY()
        path.moveTo(cx + pts[0], cy + pts[1])
        var i = 2
        while (i < pts.size) {
            path.lineTo(cx + pts[i], cy + pts[i + 1])
            i += 2
        }
        path.close()
    }

    private fun drawShapeLayer(
        canvas: Canvas,
        layer: WidgetLayer.ShapeLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val path = buildShapePath(layer, rect, ctx, env.dp)
        if (layer.clipMode == ClipMode.CLEAR) {
            val clearPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                }
            canvas.drawPath(path, clearPaint)
            return
        }
        if (layer.blurBehindDp > 0.5f && env.blurCount < VWGT_MAX_BLUR_LAYERS) {
            env.blurCount++
            drawIntraWidgetBlur(canvas, path, rect, layer.blurBehindDp.coerceAtMost(VWGT_MAX_BLUR_RADIUS_DP), env, alpha)
        }
        val fillToUse = if (layer.kind == ShapeKind.LINE || layer.kind == ShapeKind.ARC) layer.fill.copy(mode = FillMode.NONE) else layer.fill
        // Wave 2A: outer bloom glow pass behind the shape.
        if (layer.glowRadiusDp > 0f) {
            val fallback =
                FormulaEngine.evalColorInt(
                    if (fillToUse.mode != FillMode.NONE) fillToUse.color else layer.stroke.color,
                    ctx,
                    0xFF38BDF8.toInt(),
                )
            drawGlowPass(canvas, path, layer.glowRadiusDp, layer.glowColor, fallback, ctx, env.dp, alpha)
        }
        val allShadows =
            buildList {
                if (layer.shadow.radiusDp > 0f) add(layer.shadow)
                addAll(layer.shadows.filter { it.radiusDp > 0f })
            }
        drawFillAndStroke(
            canvas = canvas,
            path = path,
            rect = rect,
            fill = fillToUse,
            stroke = layer.stroke,
            ctx = ctx,
            dp = env.dp,
            alpha = alpha,
            shadow = null,
            blendMode = layer.blendMode,
            shadows = allShadows,
            sideBorders = layer.sideBorders,
            tintColor = env.animTintColor,
        )
        // Wave 2A: up to 6 extra stacked fills painted over the shape path.
        for (extra in layer.fills.take(6)) {
            if (extra.mode == FillMode.NONE) continue
            drawExtraFill(canvas, path, rect, extra, ctx, env.dp, alpha)
        }
        if (layer.outline.widthDp > 0f) {
            drawShapeOutline(canvas, layer, rect, ctx, env.dp, alpha)
        }
    }

    /** Wave 2A: outer bloom pass drawn behind a shape/path/image before its main draw. */
    private fun drawGlowPass(
        canvas: Canvas,
        path: Path,
        glowRadiusDp: Float,
        glowColor: String,
        fallbackColor: Int,
        ctx: FormulaContext,
        dp: Float,
        alpha: Float,
    ) {
        val r = glowRadiusDp * dp
        if (!r.isFinite() || r <= 0f) return
        val col = if (glowColor.isNotBlank()) FormulaEngine.evalColorInt(glowColor, ctx, fallbackColor) else fallbackColor
        if (Build.VERSION.SDK_INT < 28 && canvas.isHardwareAccelerated) {
            // API 26–27 hardware canvases silently drop BlurMaskFilter: emulate the outer bloom
            // with 3 soft concentric strokes expanding outward at decreasing alpha.
            val alphas = floatArrayOf(0.22f, 0.12f, 0.06f)
            val expands = floatArrayOf(r * 0.35f, r * 0.7f, r)
            for (i in 0 until 3) {
                val gp =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        // A stroke centred on the path edge extends half its width outward, so
                        // double the expansion to bloom exactly `expands[i]` px past the shape.
                        strokeWidth = expands[i] * 2f
                        strokeJoin = Paint.Join.ROUND
                        color = multiplyAlpha(col, alpha * alphas[i])
                    }
                canvas.drawPath(path, gp)
            }
            return
        }
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = multiplyAlpha(col, alpha)
                maskFilter = BlurMaskFilter(r, BlurMaskFilter.Blur.OUTER)
            }
        canvas.drawPath(path, p)
    }

    /** Wave 2A: one extra stacked `ShapeLayer.fills` entry painted over the shape path. */
    private fun drawExtraFill(
        canvas: Canvas,
        path: Path,
        rect: RectF,
        fill: FillSpec,
        ctx: FormulaContext,
        dp: Float,
        alpha: Float,
    ) {
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                if (fill.mode == FillMode.SOLID) {
                    color = multiplyAlpha(FormulaEngine.evalColorInt(fill.color, ctx, 0xFFEDEAE4.toInt()), alpha)
                } else {
                    shader = buildFillShader(fill, rect, ctx, alpha)
                }
            }
        canvas.drawPath(path, p)
        if (fill.texture.isNotBlank()) {
            getTextureShader(fill.texture, dp)?.let { texShader ->
                val tp =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        shader = texShader
                        this.alpha = (fill.textureAlpha.coerceIn(0.01f, 0.5f) * alpha * 255f).roundToInt().coerceIn(1, 255)
                    }
                canvas.drawPath(path, tp)
            }
        }
    }

    private fun drawIntraWidgetBlur(
        canvas: Canvas,
        clipPath: Path,
        rect: RectF,
        radiusDp: Float,
        env: RenderEnv,
        alpha: Float,
    ) {
        val bmp = env.backingBitmap ?: return
        val m = Matrix()
        @Suppress("DEPRECATION")
        canvas.getMatrix(m)
        val devRect = RectF()
        m.mapRect(devRect, rect)
        val left = devRect.left.roundToInt().coerceIn(0, bmp.width - 1)
        val top = devRect.top.roundToInt().coerceIn(0, bmp.height - 1)
        val right = devRect.right.roundToInt().coerceIn(left + 1, bmp.width)
        val bottom = devRect.bottom.roundToInt().coerceIn(top + 1, bmp.height)
        val cw = right - left
        val ch = bottom - top
        if (cw < 4 || ch < 4) return
        val crop = runCatching { Bitmap.createBitmap(bmp, left, top, cw, ch) }.getOrNull() ?: return
        val blurred = ImageFx.stackBlur(crop, (radiusDp * env.dp * 0.6f).roundToInt().coerceIn(1, 24))
        // stackBlur may return the same bitmap (when copy() fails) or a new one; recycle the intermediate.
        if (blurred !== crop) crop.recycle()
        val save = canvas.save()
        try {
            canvas.clipPath(clipPath)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(blurred, null, rect, p)
        } finally {
            canvas.restoreToCount(save)
            if (!canvas.isHardwareAccelerated) blurred.recycle()
        }
    }

    private fun buildFillShader(fill: FillSpec, rect: RectF, ctx: FormulaContext, alpha: Float): Shader? {
        if (fill.mode == FillMode.NONE || fill.mode == FillMode.SOLID) return null
        val colors: IntArray
        val positions: FloatArray?
        if (fill.stops.size >= 2) {
            colors = IntArray(fill.stops.size) { idx ->
                multiplyAlpha(FormulaEngine.evalColorInt(fill.stops[idx].color, ctx, 0xFFEDEAE4.toInt()), alpha)
            }
            val anyPos = fill.stops.any { it.pos >= 0f }
            positions =
                if (anyPos) {
                    FloatArray(fill.stops.size) { idx ->
                        val p = fill.stops[idx].pos
                        if (p >= 0f) p.coerceIn(0f, 1f) else idx.toFloat() / (fill.stops.size - 1).coerceAtLeast(1)
                    }
                } else null
        } else {
            val c1 = multiplyAlpha(FormulaEngine.evalColorInt(fill.color, ctx, 0xFFEDEAE4.toInt()), alpha)
            val c2 = multiplyAlpha(FormulaEngine.evalColorInt(fill.endColor, ctx, 0xFFE8721C.toInt()), alpha)
            val hasMid = fill.midColor.isNotBlank()
            val cMid = if (hasMid) multiplyAlpha(FormulaEngine.evalColorInt(fill.midColor, ctx, c1), alpha) else c1
            colors = if (hasMid) intArrayOf(c1, cMid, c2) else intArrayOf(c1, c2)
            positions = null
        }
        return when (fill.mode) {
            FillMode.LINEAR_GRADIENT -> {
                val l = fill.linearGradientLine(rect.left, rect.top, rect.width(), rect.height())
                LinearGradient(l[0], l[1], l[2], l[3], colors, positions, Shader.TileMode.CLAMP)
            }
            FillMode.RADIAL_GRADIENT -> {
                val c = fill.radialGradientCircle(rect.left, rect.top, rect.width(), rect.height())
                RadialGradient(c[0], c[1], c[2], colors, positions, Shader.TileMode.CLAMP)
            }
            FillMode.SWEEP_GRADIENT ->
                SweepGradient(rect.centerX(), rect.centerY(), colors, positions).apply {
                    if (fill.angleDeg != 0f) {
                        setLocalMatrix(Matrix().apply { postRotate(fill.angleDeg, rect.centerX(), rect.centerY()) })
                    }
                }
            else -> null
        }
    }

    // Thread-safe bounded LRU cache (max 16 entries). Evicted shaders are NOT recycled since a
    // render thread may still be drawing with them; bounding prevents unbounded growth safely.
    private val textureCache =
        object : LinkedHashMap<String, BitmapShader>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BitmapShader>?): Boolean = size > 16
        }
    private val textureCacheLock = Any()

    private fun getTextureShader(kind: String, dp: Float): BitmapShader? {
        val key = kind.trim().lowercase(Locale.US)
        if (key.isEmpty()) return null
        val cacheKey = "$key@${dp.roundToInt()}"
        synchronized(textureCacheLock) { textureCache[cacheKey] }?.let { return it }
        val tilePx = (16f * dp).roundToInt().coerceIn(12, 48)
        val bmp = Bitmap.createBitmap(tilePx, tilePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        when (key) {
            "grain" -> {
                var seed = 0x517CC1B7
                val p = Paint()
                for (y in 0 until tilePx) {
                    for (x in 0 until tilePx) {
                        seed = seed * 1664525 + 1013904223
                        val v = (seed ushr 24) and 0xFF
                        p.color = if (v > 128) (0xFFFFFF or (((v - 128) * 2) shl 24)) else (((128 - v) * 2) shl 24)
                        c.drawPoint(x.toFloat(), y.toFloat(), p)
                    }
                }
            }
            "dots" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() }
                c.drawCircle(tilePx * 0.25f, tilePx * 0.25f, (1.1f * dp).coerceAtLeast(1f), p)
                c.drawCircle(tilePx * 0.75f, tilePx * 0.75f, (1.1f * dp).coerceAtLeast(1f), p)
            }
            "grid" -> {
                val p = Paint().apply {
                    color = 0xFF000000.toInt()
                    strokeWidth = (1f * dp).coerceAtLeast(1f)
                }
                c.drawLine(0f, 0f, tilePx.toFloat(), 0f, p)
                c.drawLine(0f, 0f, 0f, tilePx.toFloat(), p)
            }
            "hatch" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF000000.toInt()
                    strokeWidth = (1f * dp).coerceAtLeast(1f)
                }
                c.drawLine(0f, tilePx.toFloat(), tilePx.toFloat(), 0f, p)
            }
            "waves" -> {
                // One full sine period across the tile so REPEAT tiling stays seamless.
                val p =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF000000.toInt()
                        style = Paint.Style.STROKE
                        strokeWidth = (1f * dp).coerceAtLeast(1f)
                    }
                val wave = Path()
                val midY = tilePx * 0.5f
                val amp = tilePx * 0.22f
                val steps = 16
                for (i in 0..steps) {
                    val x = tilePx * i.toFloat() / steps
                    val y = midY + (sin(2.0 * PI * i / steps) * amp).toFloat()
                    if (i == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
                }
                c.drawPath(wave, p)
            }
            "crosshatch" -> {
                val p =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF000000.toInt()
                        strokeWidth = (1f * dp).coerceAtLeast(1f)
                    }
                c.drawLine(0f, tilePx.toFloat(), tilePx.toFloat(), 0f, p)
                c.drawLine(0f, 0f, tilePx.toFloat(), tilePx.toFloat(), p)
            }
            "checker" -> {
                val p = Paint().apply { color = 0xFF000000.toInt() }
                val half = tilePx * 0.5f
                c.drawRect(0f, 0f, half, half, p)
                c.drawRect(half, half, tilePx.toFloat(), tilePx.toFloat(), p)
            }
            "scanlines" -> {
                val p =
                    Paint().apply {
                        color = 0xFF000000.toInt()
                        strokeWidth = (1f * dp).coerceAtLeast(1f)
                    }
                c.drawLine(0f, 0f, tilePx.toFloat(), 0f, p)
                c.drawLine(0f, tilePx * 0.5f, tilePx.toFloat(), tilePx * 0.5f, p)
            }
            "noise-color" -> {
                var seed = 0x2F6E2B1
                val p = Paint()
                for (y in 0 until tilePx) {
                    for (x in 0 until tilePx) {
                        seed = seed * 1664525 + 1013904223
                        val r = (seed ushr 16) and 0xFF
                        seed = seed * 1664525 + 1013904223
                        val g = (seed ushr 16) and 0xFF
                        seed = seed * 1664525 + 1013904223
                        val b = (seed ushr 16) and 0xFF
                        p.color = (0xCC000000.toInt() or (r shl 16) or (g shl 8) or b)
                        c.drawPoint(x.toFloat(), y.toFloat(), p)
                    }
                }
            }
            else -> return null
        }
        val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        synchronized(textureCacheLock) { textureCache[cacheKey] = shader }
        return shader
    }

    private fun drawFillAndStroke(
        canvas: Canvas,
        path: Path,
        rect: RectF,
        fill: FillSpec,
        stroke: StrokeSpec,
        ctx: FormulaContext,
        dp: Float,
        alpha: Float = 1f,
        shadow: ShadowSpec? = null,
        blendMode: BlendModeKind = BlendModeKind.NORMAL,
        shadows: List<ShadowSpec> = emptyList(),
        sideBorders: SideBorders? = null,
        tintColor: Int? = null,
    ) {
        val outerShadows =
            buildList {
                if (shadow != null && !shadow.inset && shadow.radiusDp > 0f) add(shadow)
                shadows.filterTo(this) { !it.inset && it.radiusDp > 0f }
            }
        val insetShadows =
            buildList {
                if (shadow != null && shadow.inset && shadow.radiusDp > 0f) add(shadow)
                shadows.filterTo(this) { it.inset && it.radiusDp > 0f }
            }

        // Extra outer shadows (beyond the primary one applied directly on the fill paint)
        if (outerShadows.size > 1 && fill.mode != FillMode.NONE) {
            for (i in 1 until outerShadows.size) {
                val sh = outerShadows[i]
                val sp =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = 0x01000000
                        val shCol = multiplyAlpha(FormulaEngine.evalColorInt(sh.color, ctx, 0x33000000), alpha)
                        setShadowLayer(sh.radiusDp.coerceAtLeast(0.5f) * dp, sh.dxDp * dp, sh.dyDp * dp, shCol)
                    }
                canvas.drawPath(path, sp)
            }
        }

        if (fill.mode != FillMode.NONE) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                ImageFx.applyBlendMode(this, blendMode)
                if (tintColor != null) colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_ATOP)
            }
            if (fill.mode == FillMode.SOLID) {
                p.color = multiplyAlpha(FormulaEngine.evalColorInt(fill.color, ctx, 0xFFEDEAE4.toInt()), alpha)
            } else {
                p.shader = buildFillShader(fill, rect, ctx, alpha)
            }
            outerShadows.firstOrNull()?.let { sh ->
                val shCol = multiplyAlpha(FormulaEngine.evalColorInt(sh.color, ctx, 0x33000000), alpha)
                p.setShadowLayer(sh.radiusDp.coerceAtLeast(0.5f) * dp, sh.dxDp * dp, sh.dyDp * dp, shCol)
            }
            canvas.drawPath(path, p)

            if (fill.texture.isNotBlank()) {
                getTextureShader(fill.texture, dp)?.let { texShader ->
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        shader = texShader
                        this.alpha = (fill.textureAlpha.coerceIn(0.01f, 0.5f) * alpha * 255f).roundToInt().coerceIn(1, 255)
                    }
                    canvas.drawPath(path, tp)
                }
            }
        }

        // Inset shadows clipped cleanly inside the shape path
        if (insetShadows.isNotEmpty()) {
            val save = canvas.save()
            try {
                canvas.clipPath(path)
                for (sh in insetShadows) {
                    val shCol = multiplyAlpha(FormulaEngine.evalColorInt(sh.color, ctx, 0x33000000), alpha)
                    val sw = (sh.radiusDp.coerceAtLeast(1f) * 1.4f * dp).coerceAtLeast(1.5f * dp)
                    val ip =
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = sw
                            color = multiplyAlpha(shCol, 0.55f)
                            if (sh.radiusDp > 0.5f) {
                                setShadowLayer(sh.radiusDp * dp, sh.dxDp * dp, sh.dyDp * dp, shCol)
                            }
                        }
                    val innerSave = canvas.save()
                    try {
                        canvas.translate(sh.dxDp * dp, sh.dyDp * dp)
                        canvas.drawPath(path, ip)
                    } finally {
                        canvas.restoreToCount(innerSave)
                    }
                }
            } finally {
                canvas.restoreToCount(save)
            }
        }

        if (stroke.widthDp > 0f) {
            val sp =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke.widthDp * dp
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = multiplyAlpha(FormulaEngine.evalColorInt(stroke.color, ctx, 0x26000000), alpha)
                    if (tintColor != null) colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_ATOP)
                    if (stroke.dashDp > 0f) {
                        val g = stroke.gapDp.coerceAtLeast(2f)
                        pathEffect = DashPathEffect(floatArrayOf(stroke.dashDp * dp, g * dp), 0f)
                    }
                }
            // Wave 2A: gradient/texture border fills on the stroke paint.
            val strokeFill = stroke.fill
            if (strokeFill != null && strokeFill.mode != FillMode.NONE) {
                if (strokeFill.mode == FillMode.SOLID) {
                    sp.color = multiplyAlpha(FormulaEngine.evalColorInt(strokeFill.color, ctx, 0xFFEDEAE4.toInt()), alpha)
                } else {
                    sp.shader = buildFillShader(strokeFill, rect, ctx, alpha)
                }
            }
            canvas.drawPath(path, sp)
            // Texture overlays the stroke: drawn AFTER the stroke paint so an opaque stroke
            // doesn't paint over the texture.
            if (strokeFill != null && strokeFill.mode != FillMode.NONE && strokeFill.texture.isNotBlank()) {
                getTextureShader(strokeFill.texture, dp)?.let { texShader ->
                    val tp =
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = stroke.widthDp * dp
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                            shader = texShader
                            if (stroke.dashDp > 0f) {
                                val g = stroke.gapDp.coerceAtLeast(2f)
                                pathEffect = DashPathEffect(floatArrayOf(stroke.dashDp * dp, g * dp), 0f)
                            }
                            this.alpha = (strokeFill.textureAlpha.coerceIn(0.01f, 0.5f) * alpha * 255f).roundToInt().coerceIn(1, 255)
                        }
                    canvas.drawPath(path, tp)
                }
            }
        }

        if (sideBorders != null && !sideBorders.isEmpty()) {
            val sbSave = canvas.save()
            try {
                canvas.clipPath(path)
                fun drawSide(spec: StrokeSpec?, x1: Float, y1: Float, x2: Float, y2: Float) {
                    if (spec == null || spec.widthDp <= 0f) return
                    val sp =
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = spec.widthDp * dp
                            strokeCap = Paint.Cap.BUTT
                            color = multiplyAlpha(FormulaEngine.evalColorInt(spec.color, ctx, 0x26000000), alpha)
                            if (spec.dashDp > 0f) {
                                val g = spec.gapDp.coerceAtLeast(2f)
                                pathEffect = DashPathEffect(floatArrayOf(spec.dashDp * dp, g * dp), 0f)
                            }
                        }
                    canvas.drawLine(x1, y1, x2, y2, sp)
                }
                drawSide(sideBorders.top, rect.left, rect.top + (sideBorders.top?.widthDp ?: 0f) * dp * 0.5f, rect.right, rect.top + (sideBorders.top?.widthDp ?: 0f) * dp * 0.5f)
                drawSide(sideBorders.bottom, rect.left, rect.bottom - (sideBorders.bottom?.widthDp ?: 0f) * dp * 0.5f, rect.right, rect.bottom - (sideBorders.bottom?.widthDp ?: 0f) * dp * 0.5f)
                drawSide(sideBorders.left, rect.left + (sideBorders.left?.widthDp ?: 0f) * dp * 0.5f, rect.top, rect.left + (sideBorders.left?.widthDp ?: 0f) * dp * 0.5f, rect.bottom)
                drawSide(sideBorders.right, rect.right - (sideBorders.right?.widthDp ?: 0f) * dp * 0.5f, rect.top, rect.right - (sideBorders.right?.widthDp ?: 0f) * dp * 0.5f, rect.bottom)
            } finally {
                canvas.restoreToCount(sbSave)
            }
        }
    }

    private fun drawProgressLayer(
        canvas: Canvas,
        layer: WidgetLayer.ProgressLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val dp = env.dp
        val minVal = FormulaEngine.evalNumber(layer.min, ctx, 0f)
        val maxVal = FormulaEngine.evalNumber(layer.max, ctx, 100f).let { if (!it.isFinite() || it <= minVal) minVal + 100f else it }
        val curVal = FormulaEngine.evalNumber(layer.value, ctx, 50f)
        val frac = safeProgressFraction(minVal, maxVal, curVal)

        val trackCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.trackColor, ctx, 0x261A1B1D), alpha)
        val fillCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.fillColor, ctx, 0xFFE8721C.toInt()), alpha)
        val strokePx = layer.thicknessDp * dp

        when (layer.kind) {
            ProgressKind.LINEAR -> {
                val r = rect.height() * 0.5f
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackCol }
                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillCol }
                canvas.drawRoundRect(rect, r, r, tp)
                if (frac > 0.005f) {
                    val fw = (rect.width() * frac).coerceAtLeast(rect.height())
                    canvas.drawRoundRect(RectF(rect.left, rect.top, minOf(rect.right, rect.left + fw), rect.bottom), r, r, fp)
                }
            }
            ProgressKind.SEGMENTED_BAR -> {
                val n = layer.segments.coerceIn(2, 32)
                val gap = layer.gapDp * dp
                val segW = ((rect.width() - gap * (n - 1)) / n).coerceAtLeast(2f)
                val r = min(segW, rect.height()) * 0.45f
                val filledCount = (frac * n).roundToInt()
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until n) {
                    val x = rect.left + i * (segW + gap)
                    p.color = if (i < filledCount) fillCol else trackCol
                    canvas.drawRoundRect(RectF(x, rect.top, x + segW, rect.bottom), r, r, p)
                }
            }
            ProgressKind.RING, ProgressKind.ARC -> {
                val side = min(rect.width(), rect.height())
                val rad = (side * 0.5f - strokePx * 0.5f).coerceAtLeast(4f)
                val arcRect = RectF(rect.centerX() - rad, rect.centerY() - rad, rect.centerX() + rad, rect.centerY() + rad)
                val totalSweep = if (layer.kind == ProgressKind.RING) 360f else layer.sweepAngleDeg
                val tp =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx
                        strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                        color = trackCol
                    }
                val fp =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx
                        strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                        color = fillCol
                    }
                if (layer.kind == ProgressKind.RING) {
                    canvas.drawCircle(rect.centerX(), rect.centerY(), rad, tp)
                } else {
                    canvas.drawArc(arcRect, layer.startAngleDeg, totalSweep, false, tp)
                }
                if (frac > 0.002f) {
                    canvas.drawArc(arcRect, layer.startAngleDeg, totalSweep * frac, false, fp)
                }
            }
            ProgressKind.SEGMENTED_RING -> {
                val side = min(rect.width(), rect.height())
                val rad = (side * 0.5f - strokePx * 0.5f).coerceAtLeast(4f)
                val arcRect = RectF(rect.centerX() - rad, rect.centerY() - rad, rect.centerX() + rad, rect.centerY() + rad)
                val n = layer.segments.coerceIn(4, 32)
                val step = layer.sweepAngleDeg / n
                val gapDeg = (abs(step) * 0.24f).coerceAtMost(8f)
                val segSweep = if (step >= 0f) (step - gapDeg).coerceAtLeast(2f) else (step + gapDeg).coerceAtMost(-2f)
                val filledCount = (frac * n).roundToInt()
                val p =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx
                        strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                    }
                for (i in 0 until n) {
                    p.color = if (i < filledCount) fillCol else trackCol
                    canvas.drawArc(arcRect, layer.startAngleDeg + i * step, segSweep, false, p)
                }
            }
            ProgressKind.DOTS -> {
                val levels = resolveDotLevels(layer, frac, ctx)
                if (levels.isEmpty()) return
                val hasLabels = layer.dotLabels.isNotEmpty()
                val slotW = rect.width() / levels.size
                val dotR = minOf(slotW * 0.34f, (if (hasLabels) rect.height() * 0.28f else rect.height() * 0.44f)).coerceIn(3f * dp, 9f * dp)
                val dotY = if (hasLabels) rect.top + dotR + 1f * dp else rect.centerY()
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                val lp =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        textSize = 9f * dp
                        color = multiplyAlpha(0xFF62666D.toInt(), alpha)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    }
                for (i in levels.indices) {
                    val cx = rect.left + slotW * (i + 0.5f)
                    val lv = levels[i].coerceIn(0, 3)
                    p.color =
                        when (lv) {
                            0 -> trackCol
                            1 -> multiplyAlpha(fillCol, 0.45f)
                            2 -> multiplyAlpha(fillCol, 0.78f)
                            else -> fillCol
                        }
                    canvas.drawCircle(cx, dotY, dotR, p)
                    if (hasLabels && i < layer.dotLabels.size) {
                        canvas.drawText(layer.dotLabels[i], cx, rect.bottom - 1f * dp, lp)
                    }
                }
            }
            ProgressKind.ACTIVITY_RINGS -> {
                // Up to 5 concentric nested rings from outermost inward
                val ringCount = minOf(layer.values.size.coerceAtLeast(1), 5)
                val ringGap = layer.ringGapDp * dp
                val side = min(rect.width(), rect.height())
                val cx = rect.centerX()
                val cy = rect.centerY()
                val maxRadius = side * 0.5f - strokePx * 0.5f
                val step = strokePx + ringGap

                // Fallback palette
                val fallbackColors = listOf(0xFFE8721C.toInt(), 0xFF38BDF8.toInt(), 0xFF15803D.toInt(), 0xFFEF4444.toInt(), 0xFF8B5CF6.toInt())

                // Reused across all rings instead of allocating 2-3 Paints per ring per frame.
                val ringTrackPaint =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx
                        strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                        color = trackCol
                    }
                val ringFillPaint =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx
                        strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                    }
                val ringCapPaint = Paint(Paint.ANTI_ALIAS_FLAG)

                for (i in 0 until ringCount) {
                    val radius = maxRadius - i * step
                    if (radius <= strokePx * 0.5f) break
                    val ringValue = FormulaEngine.evalNumber(layer.values.getOrNull(i) ?: layer.value, ctx, 0f)
                    val ringMax = FormulaEngine.evalNumber(layer.maxValues.getOrNull(i) ?: "100", ctx, 100f).let { if (it <= 0f) 100f else it }
                    val ringFrac = (ringValue / ringMax).coerceIn(0f, 1f)
                    val ringColor = if (i < layer.colors.size) {
                        multiplyAlpha(FormulaEngine.evalColorInt(layer.colors[i], ctx, fallbackColors[i % fallbackColors.size]), alpha)
                    } else {
                        multiplyAlpha(fallbackColors[i % fallbackColors.size], alpha)
                    }
                    val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

                    // Track circle
                    canvas.drawArc(arcRect, layer.startAngleDeg, layer.sweepAngleDeg, false, ringTrackPaint)

                    // Progress arc
                    if (ringFrac > 0.002f) {
                        ringFillPaint.color = ringColor
                        canvas.drawArc(arcRect, layer.startAngleDeg, layer.sweepAngleDeg * ringFrac, false, ringFillPaint)
                        // Start-cap highlight
                        val startRad = Math.toRadians(layer.startAngleDeg.toDouble())
                        val sx = cx + (cos(startRad) * radius).toFloat()
                        val sy = cy + (sin(startRad) * radius).toFloat()
                        ringCapPaint.color = multiplyAlpha(ringColor, 0.9f)
                        canvas.drawCircle(sx, sy, strokePx * 0.5f, ringCapPaint)
                    }
                }
            }
            ProgressKind.GAUGE -> {
                val side = min(rect.width(), rect.height())
                val cx = rect.centerX()
                val cy = rect.centerY()
                val rad = (side * 0.5f - strokePx * 0.5f).coerceAtLeast(4f)
                val arcRect = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
                // Default gauge: 135f start, 270f sweep
                val startAngle = if (layer.startAngleDeg == -90f && layer.sweepAngleDeg == 360f) 135f else layer.startAngleDeg
                val totalSweep = if (layer.startAngleDeg == -90f && layer.sweepAngleDeg == 360f) 270f else layer.sweepAngleDeg

                // Track arc
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx
                    strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                    color = trackCol
                }
                canvas.drawArc(arcRect, startAngle, totalSweep, false, tp)

                // Multi-zone color stops or single fill
                if (layer.colors.size >= 2) {
                    val zoneCount = layer.colors.size
                    for (z in 0 until zoneCount) {
                        val zoneStart = startAngle + totalSweep * z / zoneCount
                        val zoneSweep = totalSweep / zoneCount
                        val zoneEnd = startAngle + totalSweep * (z + 1) / zoneCount
                        val zoneFrac = ((frac * totalSweep - zoneSweep * z) / zoneSweep).coerceIn(0f, 1f)
                        if (zoneFrac > 0.002f) {
                            val zp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.STROKE
                                strokeWidth = strokePx
                                strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                                color = multiplyAlpha(FormulaEngine.evalColorInt(layer.colors[z], ctx, 0xFFE8721C.toInt()), alpha)
                            }
                            canvas.drawArc(arcRect, zoneStart, zoneSweep * zoneFrac, false, zp)
                        }
                    }
                } else if (frac > 0.002f) {
                    val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx
                        strokeCap = if (layer.roundedCap) Paint.Cap.ROUND else Paint.Cap.BUTT
                        color = fillCol
                    }
                    canvas.drawArc(arcRect, startAngle, totalSweep * frac, false, fp)
                }

                // Tick marks
                if (layer.showTicks) {
                    val tickCount = 11
                    val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1.5f * dp
                        strokeCap = Paint.Cap.ROUND
                        color = multiplyAlpha(trackCol, 0.6f)
                    }
                    for (t in 0 until tickCount) {
                        val angle = startAngle + totalSweep * t / (tickCount - 1)
                        val rad2 = Math.toRadians(angle.toDouble())
                        val cosA = cos(rad2).toFloat()
                        val sinA = sin(rad2).toFloat()
                        val r1 = rad - strokePx * 0.5f - 2f * dp
                        val r2 = rad - strokePx * 0.5f - 6f * dp
                        canvas.drawLine(cx + cosA * r1, cy + sinA * r1, cx + cosA * r2, cy + sinA * r2, tickPaint)
                    }
                }

                // Needle
                val needleColor = if (layer.needleColor.isNotBlank()) {
                    multiplyAlpha(FormulaEngine.evalColorInt(layer.needleColor, ctx, 0xFFE8721C.toInt()), alpha)
                } else {
                    fillCol
                }
                val needleAngle = startAngle + totalSweep * frac
                val needleRad = Math.toRadians(needleAngle.toDouble())
                val cosN = cos(needleRad).toFloat()
                val sinN = sin(needleRad).toFloat()
                val needleLen = (rad - strokePx * 0.5f - 4f * dp).coerceAtLeast(0f)
                val needleWidth = strokePx * 0.3f
                // Tapered needle
                val needlePath = Path().apply {
                    moveTo(cx - sinN * needleWidth, cy + cosN * needleWidth)
                    lineTo(cx + cosN * needleLen, cy + sinN * needleLen)
                    lineTo(cx + sinN * needleWidth, cy - cosN * needleWidth)
                    close()
                }
                canvas.drawPath(needlePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = needleColor })
                // Center hub
                canvas.drawCircle(cx, cy, strokePx * 0.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = needleColor })
                canvas.drawCircle(cx, cy, strokePx * 0.3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackCol })
            }
        }
    }

    private fun resolveDotLevels(layer: WidgetLayer.ProgressLayer, frac: Float, ctx: FormulaContext): List<Int> {
        val src = FormulaEngine.evalTemplate(layer.dotSeries, ctx).trim().lowercase(Locale.US)
        val cal = Calendar.getInstance().apply { timeInMillis = ctx.nowMs }
        return when {
            src == "year.months" -> {
                val m = cal.get(Calendar.MONTH)
                List(12) { idx -> if (idx < m) 3 else if (idx == m) 2 else 0 }
            }
            src == "week.days" -> {
                val mon = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
                List(7) { idx -> if (idx < mon) 3 else if (idx == mon) 2 else 0 }
            }
            src.startsWith("counter.week:") -> {
                val key = src.removePrefix("counter.week:")
                ctx.counterWeeks[key] ?: List(7) { 0 }
            }
            src.startsWith("counter.") && src.endsWith(".week") -> {
                val key = src.removePrefix("counter.").removeSuffix(".week")
                ctx.counterWeeks[key] ?: List(7) { 0 }
            }
            else -> {
                val n = layer.segments.coerceIn(3, 16)
                val filled = (frac * n).roundToInt()
                List(n) { idx -> if (idx < filled) 3 else 0 }
            }
        }
    }

    private fun drawClockLayer(
        canvas: Canvas,
        layer: WidgetLayer.ClockLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val dp = env.dp
        val tzRaw = FormulaEngine.evalTemplate(layer.timezone, ctx).trim()
        val presetTz = WORLD_TIMEZONES.firstOrNull { it.code.equals(tzRaw, true) || it.tzId.equals(tzRaw, true) }
        val tz = if (tzRaw.isEmpty()) TimeZone.getDefault() else TimeZone.getTimeZone(presetTz?.tzId ?: tzRaw)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = ctx.nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val side = min(rect.width(), rect.height())
        if (side <= 8f) return
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = side * 0.46f

        val dialCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.dialColor, ctx, 0x00000000), alpha)
        val tickCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.tickColor, ctx, 0xFF1A1B1D.toInt()), alpha)
        val handCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.handColor, ctx, 0xFF1A1B1D.toInt()), alpha)
        val accentCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.accentColor, ctx, 0xFFE8721C.toInt()), alpha)

        if ((dialCol ushr 24) > 0) {
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dialCol })
        }

        val ringPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (side * 0.013f).coerceAtLeast(1f * dp)
                color = multiplyAlpha(tickCol, 0.20f)
            }
        canvas.drawCircle(cx, cy, r, ringPaint)

        // Ticks / markers based on ClockStyle
        val majorP =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                color = tickCol
                strokeWidth = (side * if (layer.style == ClockStyle.SWISS) 0.026f else 0.017f).coerceAtLeast(1.3f * dp)
            }
        val minorP =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                color = multiplyAlpha(tickCol, 0.42f)
                strokeWidth = (side * 0.008f).coerceAtLeast(0.7f * dp)
            }
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tickCol }

        val outerR = r * 0.94f
        when (layer.style) {
            ClockStyle.DOTS -> {
                for (i in 0 until 12) {
                    val rad = Math.toRadians(i * 30.0 - 90.0)
                    val dr = if (i % 3 == 0) side * 0.024f else side * 0.014f
                    canvas.drawCircle(cx + cos(rad).toFloat() * (r * 0.84f), cy + sin(rad).toFloat() * (r * 0.84f), dr, dotP)
                }
            }
            ClockStyle.MINIMAL -> {
                for (i in 0 until 4) {
                    val rad = Math.toRadians(i * 90.0 - 90.0)
                    val c = cos(rad).toFloat()
                    val s = sin(rad).toFloat()
                    canvas.drawLine(cx + c * (r * 0.80f), cy + s * (r * 0.80f), cx + c * outerR, cy + s * outerR, majorP)
                }
            }
            ClockStyle.BRAUN, ClockStyle.SWISS -> {
                val majorR = r * (if (layer.style == ClockStyle.SWISS) 0.77f else 0.81f)
                val minorR = r * 0.89f
                for (i in 0 until 60) {
                    val major = i % 5 == 0
                    val rad = Math.toRadians(i * 6.0 - 90.0)
                    val c = cos(rad).toFloat()
                    val s = sin(rad).toFloat()
                    val r1 = if (major) majorR else minorR
                    canvas.drawLine(cx + c * r1, cy + s * r1, cx + c * outerR, cy + s * outerR, if (major) majorP else minorP)
                }
            }
        }

        // Brand label
        val brand = FormulaEngine.evalTemplate(layer.brandLabel, ctx).uppercase(Locale.US)
        if (brand.isNotEmpty()) {
            val bp =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER
                    color = multiplyAlpha(tickCol, 0.55f)
                    textSize = (side * 0.066f).coerceIn(6.5f * dp, 11f * dp)
                    letterSpacing = 0.16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
            canvas.drawText(brand, cx, cy - r * 0.34f, bp)
        }

        // Optional date window
        if (layer.showDate) {
            val bw = r * 0.34f
            val bh = r * 0.25f
            val bx = cx + r * 0.45f
            val dateRect = RectF(bx - bw * 0.5f, cy - bh * 0.5f, bx + bw * 0.5f, cy + bh * 0.5f)
            canvas.drawRoundRect(dateRect, bh * 0.22f, bh * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = multiplyAlpha(tickCol, 0.12f) })
            val dpText =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER
                    color = tickCol
                    textSize = (side * 0.078f).coerceIn(7.5f * dp, 12f * dp)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                }
            val off = (dpText.descent() + dpText.ascent()) * 0.5f
            canvas.drawText(day.toString(), bx, cy - off, dpText)
        }

        // Hands (either extracted for API 31+ launcher-ticked AnalogClock, or baked into bitmap)
        if (env.extractLiveOverlays &&
            canUseLiveAnalogClock(MIN_LIVE_OVERLAY_API, layer.live, env.accumRotDeg) &&
            env.liveClocks.size < LIVE_CLOCK_SLOTS &&
            isUnrotatedUnscaled(env)
        ) {
            val outRect = mapLogicalRectToOutDp(rect, env)
            val sidePx = (min(outRect.width(), outRect.height()) * dp).roundToInt().coerceIn(24, 1024)
            env.liveClocks +=
                LiveClockOverlay(
                    layerId = layer.id,
                    name = layer.name,
                    rectDp = outRect,
                    sidePx = sidePx,
                    timezoneId = resolveAnalogClockTimeZoneId(tzRaw),
                    showSeconds = layer.showSeconds,
                    handColorInt = handCol,
                    accentColorInt = accentCol,
                    handShape = layer.handShape,
                    handWidth = layer.handWidth,
                    hourLenPct = layer.hourLenPct,
                    minuteLenPct = layer.minuteLenPct,
                    secondLenPct = layer.secondLenPct,
                )
            // Layers painted after this clock go to RenderResult.topBitmap, above the live hands.
            if (env.pass.clockSeqs.isEmpty()) env.pass.to = env.curSeq
            env.pass.clockSeqs += env.curSeq
            return
        }
        if (env.curSeq in env.pass.clockSeqs) return // a later paint pass: the hands are a live AnalogClock
        val g = clockHandGeometry(side, dp, layer.handWidth, layer.hourLenPct, layer.minuteLenPct, layer.secondLenPct)
        drawClockHand(canvas, cx, cy, (hour % 12) * 30.0 + minute * 0.5 - 90.0, g.hourLen, 0f, g.hourW, layer.handShape, handCol)
        drawClockHand(canvas, cx, cy, minute * 6.0 - 90.0, g.minuteLen, 0f, g.minuteW, layer.handShape, handCol)
        if (layer.showSeconds) {
            drawClockHand(canvas, cx, cy, second * 6.0 - 90.0, g.secondLen, g.secondTail, g.secondW, layer.handShape, accentCol)
        }
        canvas.drawCircle(cx, cy, g.dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
    }

    /** One hand from the pivot; shapes: ROUND/SQUARE stroke caps, TAPER a needle. Twin of core.js drawClockHand. */
    private fun drawClockHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        angleDeg: Double,
        len: Float,
        tail: Float,
        width: Float,
        shape: ClockHandShape,
        color: Int,
    ) {
        val c = cos(Math.toRadians(angleDeg)).toFloat()
        val s = sin(Math.toRadians(angleDeg)).toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        if (shape == ClockHandShape.TAPER) {
            val hw = width * 0.5f
            val back = maxOf(tail, hw)
            val bx = cx - c * back
            val by = cy - s * back
            val tx = cx + c * len
            val ty = cy + s * len
            val path =
                Path().apply {
                    moveTo(bx - s * hw, by + c * hw)
                    lineTo(tx - s * hw * 0.2f, ty + c * hw * 0.2f)
                    lineTo(tx + s * hw * 0.2f, ty - c * hw * 0.2f)
                    lineTo(bx + s * hw, by - c * hw)
                    close()
                }
            canvas.drawPath(path, p)
        } else {
            p.style = Paint.Style.STROKE
            p.strokeWidth = width
            p.strokeCap = if (shape == ClockHandShape.SQUARE) Paint.Cap.BUTT else Paint.Cap.ROUND
            canvas.drawLine(cx - c * tail, cy - s * tail, cx + c * len, cy + s * len, p)
        }
    }

    private fun drawChartLayer(
        canvas: Canvas,
        layer: WidgetLayer.ChartLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val dp = env.dp
        val values = resolveChartSeries(layer.source, ctx)
        if (values.isEmpty()) return

        val strokeCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.strokeColor, ctx, 0xFF1A1B1D.toInt()), alpha)
        val accentCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.accentColor, ctx, 0xFFE8721C.toInt()), alpha)

        when (layer.kind) {
            ChartKind.PIE, ChartKind.DONUT -> drawPieDonutChart(canvas, layer, rect, ctx, env, alpha, values, accentCol, strokeCol)
            ChartKind.RADAR -> drawRadarChart(canvas, layer, rect, ctx, env, alpha, values, accentCol, strokeCol)
            ChartKind.STACKED_BARS -> drawStackedBarsChart(canvas, layer, rect, ctx, env, alpha, values, accentCol, strokeCol)
            ChartKind.SPARKLINE -> drawSparklineChart(canvas, layer, rect, ctx, env, alpha, values, accentCol, strokeCol)
            else -> drawLinearChart(canvas, layer, rect, ctx, env, alpha, values, accentCol, strokeCol)
        }
    }

    /** Fallback 6-color palette derived from accent/stroke colors. */
    private fun chartPalette(layer: WidgetLayer.ChartLayer, ctx: FormulaContext, alpha: Float, accentCol: Int, strokeCol: Int): List<Int> {
        if (layer.colors.isNotEmpty()) {
            return layer.colors.take(12).map { FormulaEngine.evalColorInt(it, ctx, accentCol).let { c -> multiplyAlpha(c, alpha) } }
        }
        // Derive a clean 6-color palette by rotating hue from accentColor
        val base = FormulaEngine.evalColorInt(layer.accentColor, ctx, 0xFFE8721C.toInt())
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(base, hsv)
        return List(6) { i ->
            val h = (hsv[0] + i * 60f) % 360f
            multiplyAlpha(android.graphics.Color.HSVToColor(255, floatArrayOf(h, hsv[1], hsv[2])), alpha)
        }
    }

    private fun drawPieDonutChart(
        canvas: Canvas,
        layer: WidgetLayer.ChartLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
        values: List<Float>,
        accentCol: Int,
        strokeCol: Int,
    ) {
        val dp = env.dp
        val sweeps = computePieSliceSweeps(values)
        if (sweeps.all { it <= 0f }) return
        val palette = chartPalette(layer, ctx, alpha, accentCol, strokeCol)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val radius = min(rect.width(), rect.height()) * 0.5f - 4f * dp
        if (radius <= 0f) return
        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val isDonut = layer.kind == ChartKind.DONUT
        val donutRatio = layer.donutRatio.coerceIn(0.15f, 0.88f)

        var startAngle = -90f
        // Reused across all slices instead of allocating a Paint per slice per frame.
        val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        for (i in values.indices) {
            val sweep = sweeps[i]
            if (sweep <= 0f) continue
            slicePaint.color = palette[i % palette.size]
            if (isDonut) {
                // Draw donut ring segment using stroke
                val ringRadius = radius * (1f + donutRatio) * 0.5f
                val ringWidth = radius * (1f - donutRatio)
                val ringOval = RectF(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)
                slicePaint.style = Paint.Style.STROKE
                slicePaint.strokeWidth = ringWidth
                canvas.drawArc(ringOval, startAngle, sweep, false, slicePaint)
                slicePaint.style = Paint.Style.FILL
            } else {
                canvas.drawArc(oval, startAngle, sweep, true, slicePaint)
            }
            startAngle += sweep
        }

        // Labels
        if (layer.showLabels) {
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 9f * dp
                color = multiplyAlpha(strokeCol, 0.8f)
                textAlign = Paint.Align.CENTER
            }
            val total = values.filter { it > 0f }.sum()
            var angle = -90f
            for (i in values.indices) {
                val sweep = sweeps[i]
                if (sweep <= 0f) continue
                val midAngle = angle + sweep * 0.5f
                val rad = Math.toRadians(midAngle.toDouble())
                val labelR = if (isDonut) radius * (1f + donutRatio) * 0.5f else radius * 0.65f
                val lx = cx + (cos(rad) * labelR).toFloat()
                val ly = cy + (sin(rad) * labelR).toFloat()
                val label = layer.labels.getOrNull(i) ?: if (total > 0f) "${((values[i] / total) * 100).roundToInt()}%" else ""
                if (label.isNotEmpty()) {
                    canvas.drawText(label, lx, ly - (lp.descent() + lp.ascent()) * 0.5f, lp)
                }
                angle += sweep
            }
        }
    }

    private fun drawRadarChart(
        canvas: Canvas,
        layer: WidgetLayer.ChartLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
        values: List<Float>,
        accentCol: Int,
        strokeCol: Int,
    ) {
        val dp = env.dp
        val n = values.size
        if (n < 3) return
        val cx = rect.centerX()
        val cy = rect.centerY()
        val radius = min(rect.width(), rect.height()) * 0.5f - 8f * dp
        if (radius <= 0f) return

        val maxVal = if (layer.maxVal.isFinite()) layer.maxVal else (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val vertices = computeRadarVertices(values, maxVal, cx, cy, radius)

        // Draw concentric spider-web rings (3 rings)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * dp
            color = multiplyAlpha(strokeCol, 0.15f)
        }
        for (ring in 1..3) {
            val r = radius * ring / 3f
            val path = Path()
            for (i in 0 until n) {
                val angle = -PI / 2.0 + (2.0 * PI * i / n)
                val x = cx + (cos(angle) * r).toFloat()
                val y = cy + (sin(angle) * r).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            canvas.drawPath(path, ringPaint)
        }

        // Draw spokes
        for (i in 0 until n) {
            val angle = -PI / 2.0 + (2.0 * PI * i / n)
            val x = cx + (cos(angle) * radius).toFloat()
            val y = cy + (sin(angle) * radius).toFloat()
            canvas.drawLine(cx, cy, x, y, ringPaint)
        }

        // Draw data polygon (translucent fill + crisp stroke)
        if (vertices.isNotEmpty()) {
            val dataPath = Path()
            dataPath.moveTo(vertices[0], vertices[1])
            for (i in 2 until vertices.size step 2) {
                dataPath.lineTo(vertices[i], vertices[i + 1])
            }
            dataPath.close()

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = multiplyAlpha(accentCol, 0.30f)
            }
            canvas.drawPath(dataPath, fillPaint)

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f * dp
                strokeJoin = Paint.Join.ROUND
                color = accentCol
            }
            canvas.drawPath(dataPath, strokePaint)

            // Point markers
            if (layer.showMarkers) {
                val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol }
                for (i in 0 until n) {
                    canvas.drawCircle(vertices[i * 2], vertices[i * 2 + 1], 3f * dp, markerPaint)
                }
            }
        }

        // Vertex labels
        if (layer.showLabels && layer.labels.isNotEmpty()) {
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 9f * dp
                color = multiplyAlpha(strokeCol, 0.7f)
                textAlign = Paint.Align.CENTER
            }
            for (i in 0 until min(n, layer.labels.size)) {
                val angle = -PI / 2.0 + (2.0 * PI * i / n)
                val lx = cx + (cos(angle) * (radius + 10f * dp)).toFloat()
                val ly = cy + (sin(angle) * (radius + 10f * dp)).toFloat()
                canvas.drawText(layer.labels[i], lx, ly - (lp.descent() + lp.ascent()) * 0.5f, lp)
            }
        }
    }

    private fun drawStackedBarsChart(
        canvas: Canvas,
        layer: WidgetLayer.ChartLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
        values: List<Float>,
        accentCol: Int,
        strokeCol: Int,
    ) {
        val dp = env.dp
        if (values.isEmpty()) return
        val palette = chartPalette(layer, ctx, alpha, accentCol, strokeCol)
        val padX = 4f * dp
        val padY = 4f * dp
        val w = (rect.width() - padX * 2).coerceAtLeast(1f)
        val h = (rect.height() - padY * 2).coerceAtLeast(1f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        val segCount = layer.colors.size.coerceAtMost(4)
        if (layer.colors.size >= 2 && values.size >= layer.colors.size * 2 && segCount >= 2) {
            // Multi-series stacked bars (Web parity): the flat series is partitioned into bars of
            // `segCount` consecutive values; each bar is normalized by the sum of its own segments
            // and every segment is stacked proportionally using colors[s].
            val barCount = values.size / segCount
            val segColors =
                layer.colors.take(segCount).map { c ->
                    multiplyAlpha(FormulaEngine.evalColorInt(c, ctx, accentCol), alpha)
                }
            val barSums =
                FloatArray(barCount) { b ->
                    var sum = 0f
                    for (s in 0 until segCount) sum += values[b * segCount + s].takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
                    if (sum.isFinite()) sum else 0f
                }
            val maxSum =
                if (layer.maxVal.isFinite() && layer.maxVal > 0f) {
                    layer.maxVal
                } else {
                    (barSums.maxOrNull() ?: 1f).takeIf { it.isFinite() }?.coerceAtLeast(1e-4f) ?: 1f
                }
            val slot = w / barCount.coerceAtLeast(1)
            val barW = (slot * 0.6f).coerceIn(3f * dp, 16f * dp)
            for (b in 0 until barCount) {
                val barSum = barSums[b]
                if (barSum <= 0f) continue
                val cx = rect.left + padX + slot * (b + 0.5f)
                val barH = h * normalizedChartFraction(barSum, 0f, maxSum.toDouble())
                var segY = rect.bottom - padY
                for (s in 0 until segCount) {
                    val v = values[b * segCount + s].takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
                    if (v <= 0f) continue
                    val segH = barH * normalizedChartFraction(v, 0f, barSum.toDouble())
                    p.color = segColors[s]
                    val top = segY - segH
                    canvas.drawRect(RectF(cx - barW * 0.5f, top, cx + barW * 0.5f, segY), p)
                    segY = top
                }
            }
            return
        }

        // Single-series fallback: treat values as bars; split each bar proportionally across palette colors
        val numSegments = minOf(palette.size, 4)
        val slot = w / values.size
        val barW = (slot * 0.6f).coerceIn(3f * dp, 16f * dp)
        val maxV =
            if (layer.maxVal.isFinite() && layer.maxVal > 0f) {
                layer.maxVal
            } else {
                (values.maxOrNull() ?: 1f).takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
            }

        for (i in values.indices) {
            val cx = rect.left + padX + slot * (i + 0.5f)
            val totalH = h * normalizedChartFraction(values[i], 0f, maxV.toDouble())
            var segY = rect.bottom - padY
            val segH = totalH / numSegments
            for (s in 0 until numSegments) {
                p.color = palette[s % palette.size]
                val top = segY - segH
                canvas.drawRect(RectF(cx - barW * 0.5f, top, cx + barW * 0.5f, segY), p)
                segY = top
            }
        }
    }

    private fun normalizedChartFraction(value: Float, minV: Float, span: Double): Float =
        ((value.toDouble() - minV.toDouble()) / span).let { if (it.isFinite()) it.toFloat() else 0f }.coerceIn(0f, 1f)

    private fun drawSparklineChart(
        canvas: Canvas,
        layer: WidgetLayer.ChartLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
        values: List<Float>,
        accentCol: Int,
        strokeCol: Int,
    ) {
        val dp = env.dp
        if (values.size < 2) return
        var minV = if (layer.minVal.isFinite()) layer.minVal else Float.POSITIVE_INFINITY
        var maxV = if (layer.maxVal.isFinite()) layer.maxVal else Float.NEGATIVE_INFINITY
        if (!layer.minVal.isFinite() || !layer.maxVal.isFinite()) {
            for (v in values) {
                if (v < minV) minV = v
                if (v > maxV) maxV = v
            }
        }
        val rawSpan = maxV.toDouble() - minV.toDouble()
        val span = if (rawSpan.isFinite() && rawSpan > 1e-4) rawSpan else 1.0
        val w = rect.width().coerceAtLeast(1f)
        val h = rect.height().coerceAtLeast(1f)
        val step = w / (values.size - 1)

        // Smooth curve path
        val linePath = Path()
        val fillPath = Path()
        var prevX = 0f
        var prevY = 0f
        for (i in values.indices) {
            val x = rect.left + step * i
            val y = rect.top + h * (1f - normalizedChartFraction(values[i], minV, span))
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, rect.bottom)
                fillPath.lineTo(x, y)
            } else {
                val mx = (prevX + x) * 0.5f
                linePath.cubicTo(mx, prevY, mx, y, x, y)
                fillPath.cubicTo(mx, prevY, mx, y, x, y)
            }
            prevX = x
            prevY = y
        }

        // Subtle area fade
        fillPath.lineTo(prevX, rect.bottom)
        fillPath.close()
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, rect.top, 0f, rect.bottom,
                multiplyAlpha(accentCol, 0.20f), multiplyAlpha(accentCol, 0.0f), Shader.TileMode.CLAMP)
        }
        canvas.drawPath(fillPath, fillPaint)

        // Crisp line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f * dp
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = accentCol
        }
        canvas.drawPath(linePath, linePaint)

        // Glowing end-point dot
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol }
        canvas.drawCircle(prevX, prevY, 3f * dp, dotPaint)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = multiplyAlpha(accentCol, 0.3f)
            val blurR = (4f * dp).coerceAtLeast(1f)
            if (blurR.isFinite()) {
                maskFilter = BlurMaskFilter(blurR, BlurMaskFilter.Blur.OUTER)
            }
        }
        canvas.drawCircle(prevX, prevY, 5f * dp, glowPaint)

        // Optional dashed threshold line
        if (layer.thresholdValue.isFinite()) {
            val ty = rect.top + h * (1f - normalizedChartFraction(layer.thresholdValue, minV, span))
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f * dp
                color = multiplyAlpha(FormulaEngine.evalColorInt(layer.thresholdColor, ctx, 0xFFEF4444.toInt()), alpha)
                pathEffect = DashPathEffect(floatArrayOf(4f * dp, 3f * dp), 0f)
            }
            canvas.drawLine(rect.left, ty, rect.right, ty, tp)
        }
    }

    private fun drawLinearChart(
        canvas: Canvas,
        layer: WidgetLayer.ChartLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
        values: List<Float>,
        accentCol: Int,
        strokeCol: Int,
    ) {
        val dp = env.dp
        if (values.size < 2) return
        val hasLabels = layer.minLabel.isNotEmpty() || layer.maxLabel.isNotEmpty() || layer.showLabels
        val labelH = if (hasLabels) 14f * dp else 0f
        val chartRect = RectF(rect.left, rect.top, rect.right, (rect.bottom - labelH).coerceAtLeast(rect.top + 8f))

        var minV = if (layer.minVal.isFinite()) layer.minVal else Float.POSITIVE_INFINITY
        var maxV = if (layer.maxVal.isFinite()) layer.maxVal else Float.NEGATIVE_INFINITY
        if (!layer.minVal.isFinite() || !layer.maxVal.isFinite()) {
            for (v in values) {
                if (v < minV) minV = v
                if (v > maxV) maxV = v
            }
        }
        val rawSpan = maxV.toDouble() - minV.toDouble()
        val span = if (rawSpan.isFinite() && rawSpan > 1e-4) rawSpan else 1.0
        val padX = 4f * dp
        val padY = 4f * dp
        val w = (chartRect.width() - padX * 2).coerceAtLeast(1f)
        val h = (chartRect.height() - padY * 2).coerceAtLeast(1f)

        // Grid lines
        if (layer.showGrid) {
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.5f * dp
                color = multiplyAlpha(strokeCol, 0.15f)
            }
            for (i in 1..3) {
                val gy = chartRect.top + padY + h * i / 4f
                canvas.drawLine(chartRect.left + padX, gy, chartRect.right - padX, gy, gp)
            }
        }

        // Threshold line
        if (layer.thresholdValue.isFinite()) {
            val ty = chartRect.top + padY + h * (1f - normalizedChartFraction(layer.thresholdValue, minV, span))
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f * dp
                color = multiplyAlpha(FormulaEngine.evalColorInt(layer.thresholdColor, ctx, 0xFFEF4444.toInt()), alpha)
                pathEffect = DashPathEffect(floatArrayOf(4f * dp, 3f * dp), 0f)
            }
            canvas.drawLine(chartRect.left + padX, ty, chartRect.right - padX, ty, tp)
        }

        if (layer.kind == ChartKind.BARS) {
            val slot = w / values.size
            val barW = (slot * 0.56f).coerceIn(3f * dp, 12f * dp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in values.indices) {
                val frac = normalizedChartFraction(values[i], minV, span).coerceIn(0.16f, 1f)
                val cx = chartRect.left + padX + slot * (i + 0.5f)
                val top = chartRect.bottom - padY - h * frac
                p.color = if (i == values.lastIndex) accentCol else multiplyAlpha(strokeCol, 0.45f + 0.4f * (i.toFloat() / values.lastIndex))
                canvas.drawRoundRect(RectF(cx - barW * 0.5f, top, cx + barW * 0.5f, chartRect.bottom - padY), barW * 0.5f, barW * 0.5f, p)
                // Bar value labels
                if (layer.showLabels) {
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 8f * dp
                        color = multiplyAlpha(strokeCol, 0.7f)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText((values[i].takeIf { it.isFinite() }?.roundToInt() ?: 0).toString(), cx, top - 2f * dp, lp)
                }
            }
        } else {
            val step = w / (values.size - 1)
            val linePath = Path()
            val fillPath = Path()
            var prevX = 0f
            var prevY = 0f
            val pointXs = ArrayList<Float>(values.size)
            val pointYs = ArrayList<Float>(values.size)
            for (i in values.indices) {
                val x = chartRect.left + padX + step * i
                val y = chartRect.top + padY + h * (1f - normalizedChartFraction(values[i], minV, span))
                pointXs += x
                pointYs += y
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, chartRect.bottom - padY)
                    fillPath.lineTo(x, y)
                } else {
                    when {
                        layer.kind == ChartKind.STEP -> {
                            linePath.lineTo(x, prevY)
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, prevY)
                            fillPath.lineTo(x, y)
                        }
                        layer.smooth -> {
                            val mx = (prevX + x) * 0.5f
                            linePath.cubicTo(mx, prevY, mx, y, x, y)
                            fillPath.cubicTo(mx, prevY, mx, y, x, y)
                        }
                        else -> {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                }
                prevX = x
                prevY = y
            }
            if (layer.kind == ChartKind.AREA) {
                fillPath.lineTo(prevX, chartRect.bottom - padY)
                fillPath.close()
                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, chartRect.top, 0f, chartRect.bottom,
                        multiplyAlpha(strokeCol, 0.24f), multiplyAlpha(strokeCol, 0.0f), Shader.TileMode.CLAMP)
                }
                canvas.drawPath(fillPath, fp)
            }
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f * dp
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = strokeCol
            }
            canvas.drawPath(linePath, lp)

            // Markers at each point
            if (layer.showMarkers) {
                val mp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol }
                for (i in values.indices) {
                    canvas.drawCircle(pointXs[i], pointYs[i], 3f * dp, mp)
                }
            } else {
                canvas.drawCircle(prevX, prevY, 3.5f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
            }
        }

        if (hasLabels) {
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10f * dp
                color = multiplyAlpha(strokeCol, 0.65f)
            }
            if (layer.minLabel.isNotEmpty()) {
                lp.textAlign = Paint.Align.LEFT
                canvas.drawText(FormulaEngine.evalTemplate(layer.minLabel, ctx), rect.left, rect.bottom - 1f * dp, lp)
            }
            if (layer.maxLabel.isNotEmpty()) {
                lp.textAlign = Paint.Align.RIGHT
                canvas.drawText(FormulaEngine.evalTemplate(layer.maxLabel, ctx), rect.right, rect.bottom - 1f * dp, lp)
            }
        }
    }

    private fun resolveChartSeries(sourceRaw: String, ctx: FormulaContext): List<Float> {
        val src = FormulaEngine.evalTemplate(sourceRaw, ctx).trim()
        val lower = src.lowercase(Locale.US)
        return when {
            lower == "battery.history" -> ctx.batteryHistory.filter { it.isFinite() }.ifEmpty { listOf(90f, 88f, 85f, ctx.batteryPct.toFloat()) }
            lower == "ram.history" || lower == "system.ram" -> ctx.ramHistory.filter { it.isFinite() }.ifEmpty { listOf(48f, 52f, 50f, ctx.ramPct.toFloat()) }
            lower == "weather.hourly_temp" || lower == "weather.hourly" -> ctx.weather?.hourly?.take(12)?.map { it.tempC }?.filter { it.isFinite() } ?: listOf(20f, 22f, 24f, 25f, 23f, 21f)
            lower == "weather.hourly_rain" || lower == "weather.rain" -> ctx.weather?.hourly?.take(12)?.map { it.rainPct.toFloat() } ?: listOf(10f, 15f, 40f, 60f, 20f, 5f)
            lower == "weather.daily_max" -> ctx.weather?.daily?.map { it.maxC }?.filter { it.isFinite() } ?: listOf(24f, 26f, 25f, 23f, 27f)
            lower == "health.steps_week" || lower == "health.steps" ->
                ctx.health.stepsWeek.map { it.toFloat() }.takeIf { it.size >= 2 }
                    ?: listOf(5400f, 7800f, 6200f, 9100f, 8400f, 10200f, ctx.health.stepsToday.toFloat().coerceAtLeast(1200f))
            lower.startsWith("api.") -> {
                resolveApiJsonNode(src.substring(4), ctx)?.let { node ->
                    val arr = node as? JSONArray ?: return@let null
                    val nums = ArrayList<Float>(arr.length())
                    for (i in 0 until arr.length()) {
                        val el = arr.opt(i)
                        val v =
                            when (el) {
                                is Number -> el.toFloat()
                                is String -> el.toFloatOrNull()
                                is JSONObject -> el.optDouble("value", el.optDouble("y", Double.NaN)).toFloat()
                                else -> null
                            }
                        if (v != null && v.isFinite()) nums += v
                    }
                    nums.takeIf { it.size >= 2 }
                } ?: listOf(25f, 40f, 35f, 55f, 48f, 62f)
            }
            else ->
                src.split(',').mapNotNull { it.trim().toFloatOrNull()?.takeIf { f -> f.isFinite() } }
                    .takeIf { it.size >= 2 } ?: listOf(25f, 40f, 35f, 55f, 48f, 62f)
        }
    }

    /** Resolves `<connId>.<dot.path>` against `ctx.apiFeeds`, returning the raw JSON value (JSONArray/JSONObject/scalar). */
    private fun resolveApiJsonNode(spec: String, ctx: FormulaContext): Any? {
        val dot = spec.indexOf('.')
        val connId = if (dot >= 0) spec.substring(0, dot).trim() else spec.trim()
        val path = if (dot >= 0) spec.substring(dot + 1).trim() else ""
        val raw = ctx.apiFeeds[connId] ?: return null
        val cur: Any? =
            runCatching {
                val t = raw.trim()
                if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
            }.getOrNull() ?: return null
        return walkJsonPath(cur, path.split('.').map { it.trim() }.filter { it.isNotEmpty() })
    }

    /** Dot path into API JSON; a `*` segment maps the rest over an array and flattens one level (weeks.*.days). Mirrors web walkApiPath. */
    private fun walkJsonPath(start: Any?, segs: List<String>): Any? {
        var cur = start
        for ((i, key) in segs.withIndex()) {
            if (key == "*") {
                val arr = cur as? JSONArray ?: return null
                val rest = segs.drop(i + 1)
                val out = JSONArray()
                for (j in 0 until arr.length()) {
                    when (val v = walkJsonPath(arr.opt(j), rest)) {
                        null -> Unit
                        is JSONArray -> for (k in 0 until v.length()) out.put(v.opt(k))
                        else -> out.put(v)
                    }
                }
                return out
            }
            cur =
                when (cur) {
                    is JSONObject -> if (cur.has(key)) cur.opt(key) else return null
                    is JSONArray -> key.toIntOrNull()?.let { idx -> if (idx in 0 until cur.length()) cur.opt(idx) else null }
                    else -> return null
                } ?: return null
        }
        return cur
    }

    /** Values of 0..4 are levels as given; raw counts (any value above 4) become levels by quartiles of the non-zero days, like GitHub's graph. Mirrors web heatLevels. */
    private fun heatLevels(values: List<Int>): List<Int> {
        if (values.all { it <= 4 }) return values
        val nz = values.filter { it > 0 }.sorted()
        val q = listOf(1, 2, 3).map { nz[nz.size * it / 4] }
        return values.map { v -> if (v <= 0) 0 else 1 + q.count { v > it } }
    }

    private fun drawIconLayer(
        canvas: Canvas,
        layer: WidgetLayer.IconLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val iconName = FormulaEngine.evalTemplate(layer.icon, ctx).trim()
        if (iconName.isEmpty()) return
        val col = multiplyAlpha(FormulaEngine.evalColorInt(layer.color, ctx, 0xFF1A1B1D.toInt()), alpha)
        VectorIcons.drawIcon(canvas, iconName, rect, col, layer.strokeWidthDp * env.dp)
    }

    private fun drawImageLayer(
        canvas: Canvas,
        layer: WidgetLayer.ImageLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val key = FormulaEngine.evalTemplate(layer.source, ctx).trim()
        val bmp =
            if (key.isEmpty()) null
            else env.imageResolver(key) ?: if (key.startsWith("data:image/")) decodeDataImageBitmap(key) else null

        val save = canvas.save()
        var drawBmp: Bitmap? = null
        try {
            val clipPath =
                when (layer.mask) {
                    ImageMask.NONE -> null
                    ImageMask.CIRCLE -> Path().apply { addCircle(rect.centerX(), rect.centerY(), min(rect.width(), rect.height()) * 0.5f, Path.Direction.CW) }
                    ImageMask.ROUND_RECT ->
                        Path().apply {
                            if (layer.cornerRadiiDp.size == 4) {
                                val tl = layer.cornerRadiiDp[0] * env.dp
                                val tr = layer.cornerRadiiDp[1] * env.dp
                                val br = layer.cornerRadiiDp[2] * env.dp
                                val bl = layer.cornerRadiiDp[3] * env.dp
                                addRoundRect(rect, floatArrayOf(tl, tl, tr, tr, br, br, bl, bl), Path.Direction.CW)
                            } else {
                                addRoundRect(rect, layer.cornerRadiusDp * env.dp, layer.cornerRadiusDp * env.dp, Path.Direction.CW)
                            }
                        }
                    ImageMask.SQUIRCLE -> {
                        val r = min(rect.width(), rect.height()) * 0.32f
                        Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
                    }
                }
            // Wave 2A: outer bloom glow behind the image bounds (drawn before clipping so it can bloom outward).
            if (layer.glowRadiusDp > 0f) {
                val glowPath = clipPath ?: Path().apply { addRect(rect, Path.Direction.CW) }
                val fallback =
                    if (layer.tintColor.isNotBlank()) {
                        FormulaEngine.evalColorInt(layer.tintColor, ctx, 0xFF38BDF8.toInt())
                    } else {
                        0xFF38BDF8.toInt()
                    }
                drawGlowPass(canvas, glowPath, layer.glowRadiusDp, layer.glowColor, fallback, ctx, env.dp, alpha)
            }
            if (clipPath != null) canvas.clipPath(clipPath)

            if (bmp == null || bmp.isRecycled) {
                // Subtle placeholder tile when no album art / local image is bound yet
                val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = multiplyAlpha(0xFFDDD8CF.toInt(), alpha) }
                canvas.drawRect(rect, ph)
                val iconRect = RectF(rect.centerX() - rect.width() * 0.22f, rect.centerY() - rect.height() * 0.22f, rect.centerX() + rect.width() * 0.22f, rect.centerY() + rect.height() * 0.22f)
                VectorIcons.drawIcon(canvas, "music", iconRect, multiplyAlpha(0xFF7B7D82.toInt(), alpha), 1.8f * env.dp)
                return
            }

            val placement =
                TextLayoutSupport.computeImagePlacement(
                    boxW = rect.width(),
                    boxH = rect.height(),
                    imgW = bmp.width.toFloat().coerceAtLeast(1f),
                    imgH = bmp.height.toFloat().coerceAtLeast(1f),
                    scaleMode = layer.scaleMode,
                    posX = layer.posX,
                    posY = layer.posY,
                    tileW = layer.tileWidthDp * env.dp,
                    tileH = layer.tileHeightDp * env.dp,
                )
            val resolvedBmp =
                if (layer.blurRadiusDp >= 1f) {
                    // blurRadiusDp is in dp; convert to source-pixel radius for the placed bitmap.
                    val sourcePxPerDrawPx = bmp.width / placement.drawW.coerceAtLeast(1f)
                    val radiusPx = (layer.blurRadiusDp * env.dp * sourcePxPerDrawPx).roundToInt().coerceIn(1, 32)
                    ImageFx.stackBlur(bmp, radiusPx)
                } else {
                    bmp
                }
            drawBmp = resolvedBmp
            val m = Matrix()
            val bw = resolvedBmp.width.toFloat().coerceAtLeast(1f)
            val bh = resolvedBmp.height.toFloat().coerceAtLeast(1f)
            m.setScale(placement.drawW / bw, placement.drawH / bh)
            m.postTranslate(rect.left + placement.offsetX, rect.top + placement.offsetY)
            val cm =
                ImageFx.buildColorMatrix(
                    saturationPct = layer.saturation,
                    brightness = layer.brightness,
                    contrastPct = layer.contrast,
                    grayscale = layer.grayscale,
                    sepia = layer.sepia,
                    invert = layer.invert,
                    hueRotateDeg = layer.hueRotateDeg,
                    customMatrix = layer.colorMatrix,
                )
            val paint =
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    this.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
                    if (cm != null) {
                        colorFilter = ColorMatrixColorFilter(cm)
                    } else if (layer.tintColor.isNotBlank()) {
                        val tc = FormulaEngine.evalColorInt(layer.tintColor, ctx, 0)
                        if (tc != 0) colorFilter = PorterDuffColorFilter(tc, PorterDuff.Mode.SRC_ATOP)
                    }
                    ImageFx.applyBlendMode(this, layer.blendMode)
                }
            val rep = TextLayoutSupport.sanitizeBgRepeat(layer.repeat)
            if (rep == "no-repeat") {
                canvas.clipRect(rect)
                canvas.drawBitmap(resolvedBmp, m, paint)
            } else {
                val tileX = if (rep == "repeat" || rep == "repeat-x") Shader.TileMode.REPEAT else Shader.TileMode.CLAMP
                val tileY = if (rep == "repeat" || rep == "repeat-y") Shader.TileMode.REPEAT else Shader.TileMode.CLAMP
                val shader = BitmapShader(resolvedBmp, tileX, tileY).apply { setLocalMatrix(m) }
                paint.shader = shader
                val drawRect =
                    RectF(
                        if (rep == "repeat-y") rect.left + placement.offsetX else rect.left,
                        if (rep == "repeat-x") rect.top + placement.offsetY else rect.top,
                        if (rep == "repeat-y") rect.left + placement.offsetX + placement.drawW else rect.right,
                        if (rep == "repeat-x") rect.top + placement.offsetY + placement.drawH else rect.bottom,
                    )
                canvas.clipRect(rect)
                canvas.drawRect(drawRect, paint)
            }
        } finally {
            canvas.restoreToCount(save)
            // Hardware canvases consume the draw on RenderThread after this returns; recycling
            // now can crash native Skia. Let GC reclaim the blurred copy instead.
            if (drawBmp != null && drawBmp !== bmp && !canvas.isHardwareAccelerated) drawBmp.recycle()
        }
    }

    private fun drawCalendarLayer(
        canvas: Canvas,
        layer: WidgetLayer.CalendarLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val dp = env.dp
        val cal = java.util.GregorianCalendar(java.util.TimeZone.getDefault(), Locale.US).apply { timeInMillis = ctx.nowMs }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val firstOfMonth = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val firstDow = firstOfMonth.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
        val leadBlanks = if (layer.startOnMonday) (firstDow + 5) % 7 else (firstDow - 1)

        // Collect day-of-month numbers that have calendar events in the current month
        val eventDays = HashSet<Int>()
        val evCal = java.util.GregorianCalendar(java.util.TimeZone.getDefault(), Locale.US)
        for (ev in ctx.calendarEvents) {
            evCal.timeInMillis = ev.beginMs
            if (evCal.get(Calendar.YEAR) == year && evCal.get(Calendar.MONTH) == month) {
                eventDays += evCal.get(Calendar.DAY_OF_MONTH)
            }
        }

        val textCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.textColor, ctx, 0xFF1A1B1D.toInt()), alpha)
        val mutedCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.mutedColor, ctx, 0x8862666D.toInt()), alpha)
        val accentCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.accentColor, ctx, 0xFFE8721C.toInt()), alpha)
        val todayFgCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.todayTextColor, ctx, 0xFFFFFFFF.toInt()), alpha)
        val weekendCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.weekendColor, ctx, 0xFF62666D.toInt()), alpha)

        val g = calendarGrid(rect.width(), rect.height(), leadBlanks, daysInMonth, layer.showHeader)
        // Baseline that centres a Paint's font box on cy (same metric the web twin uses).
        fun Paint.centeredBaseline(cy: Float) = cy - (descent() + ascent()) * 0.5f
        if (layer.showHeader) {
            val headerTxt =
                runCatching { java.text.SimpleDateFormat(layer.headerFormat, Locale.US).format(cal.time) }
                    .getOrElse { "" }
                    .uppercase(Locale.US)
            val hp =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textCol
                    textSize = g.dayText
                    letterSpacing = 0.1f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                }
            canvas.drawText(headerTxt, rect.left + 2f * dp, hp.centeredBaseline(rect.top + g.headerH * 0.5f), hp)
        }

        val colW = g.colW
        val dowLabels = if (layer.startOnMonday) arrayOf("M", "T", "W", "T", "F", "S", "S") else arrayOf("S", "M", "T", "W", "T", "F", "S")
        val dowP =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = g.dowText
                color = mutedCol
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
        val dowBaseline = dowP.centeredBaseline(rect.top + g.headerH + g.dowH * 0.5f)
        for (c in 0 until 7) {
            canvas.drawText(dowLabels[c], rect.left + colW * (c + 0.5f), dowBaseline, dowP)
        }
        val y = rect.top + g.headerH + g.dowH
        val rowH = g.rowH
        val dayP =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = g.dayText
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
        val accentP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol }

        for (day in 1..daysInMonth) {
            val cell = leadBlanks + (day - 1)
            val row = cell / 7
            val col = cell % 7
            val cx = rect.left + colW * (col + 0.5f)
            val cy = y + rowH * (row + 0.5f)
            val isWeekend = if (layer.startOnMonday) col >= 5 else (col == 0 || col == 6)

            if (day == today) {
                val pillR = min(colW, rowH) * 0.42f
                canvas.drawCircle(cx, cy, pillR, accentP)
                dayP.color = todayFgCol
                dayP.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            } else {
                dayP.color = if (isWeekend) weekendCol else textCol
                dayP.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            canvas.drawText(day.toString(), cx, dayP.centeredBaseline(cy), dayP)

            if (day in eventDays && day != today) {
                canvas.drawCircle(cx, cy + rowH * 0.34f, 1.8f * dp, accentP)
            }
        }
    }

    private fun drawPathLayer(
        canvas: Canvas,
        layer: WidgetLayer.PathLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        if (layer.pathData.isBlank()) return
        val remOps = (VWGT_MAX_TOTAL_PATH_OPS - env.pathOpsUsed).coerceAtLeast(0)
        if (remOps <= 0) return
        val maxAllowed = minOf(VWGT_MAX_PATH_OPS, remOps)
        var path =
            VectorIcons.buildScaledPath(
                rawPath = layer.pathData,
                viewBoxW = layer.viewBoxW,
                viewBoxH = layer.viewBoxH,
                bounds = rect,
                evenOdd = layer.fillRule.equals("evenodd", true),
                maxOps = maxAllowed,
            ) ?: return
        // Approximate op accounting for total-ops budget safety
        env.pathOpsUsed += (parseSvgPathOps(layer.pathData)?.size ?: 0).coerceAtMost(maxAllowed)
        // Wave 2A: boolean path ops (union/difference/intersect/xor) with up to 8 extra paths.
        val boolOp = normalizeBooleanOp(layer.booleanOp)
        if (boolOp.isNotEmpty() && layer.booleanPaths.isNotEmpty()) {
            val pathOp =
                when (boolOp) {
                    "union" -> Path.Op.UNION
                    "difference" -> Path.Op.DIFFERENCE
                    "intersect" -> Path.Op.INTERSECT
                    "xor" -> Path.Op.XOR
                    else -> null
                }
            if (pathOp != null) {
                for (bp in layer.booleanPaths.take(8)) {
                    val rem = (VWGT_MAX_TOTAL_PATH_OPS - env.pathOpsUsed).coerceAtLeast(0)
                    if (rem <= 0) break
                    val allowed = minOf(VWGT_MAX_PATH_OPS, rem)
                    val other =
                        VectorIcons.buildScaledPath(
                            rawPath = bp,
                            viewBoxW = layer.viewBoxW,
                            viewBoxH = layer.viewBoxH,
                            bounds = rect,
                            evenOdd = layer.fillRule.equals("evenodd", true),
                            maxOps = allowed,
                        ) ?: continue
                    env.pathOpsUsed += (parseSvgPathOps(bp)?.size ?: 0).coerceAtMost(allowed)
                    val combined = Path(path)
                    if (combined.op(other, pathOp)) path = combined
                }
            }
        }
        // Wave 2A: trimStart/trimEnd path trimming across all contours via PathMeasure.
        val trimStart = FormulaEngine.evalNumber(layer.trimStart, ctx, 0f).coerceIn(0f, 1f)
        var trimEnd = FormulaEngine.evalNumber(layer.trimEnd, ctx, 1f).coerceIn(0f, 1f)
        // Wave 3B: keyframed pathTrim animation overrides/multiplies trimEnd
        if (env.animPathTrim >= 0f) {
            trimEnd = (trimEnd * env.animPathTrim.coerceIn(0f, 1f)).coerceIn(0f, 1f)
        }
        if (trimStart > 0f || trimEnd < 1f) {
            path = trimPathRange(path, trimStart, maxOf(trimStart, trimEnd))
        }
        if (layer.clipMode == ClipMode.CLEAR) {
            val clearPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                }
            canvas.drawPath(path, clearPaint)
            return
        }
        // Wave 2A: outer bloom glow pass behind the path.
        if (layer.glowRadiusDp > 0f) {
            val fallback = FormulaEngine.evalColorInt(layer.fill.color, ctx, 0xFF38BDF8.toInt())
            drawGlowPass(canvas, path, layer.glowRadiusDp, layer.glowColor, fallback, ctx, env.dp, alpha)
        }
        drawFillAndStroke(
            canvas = canvas,
            path = path,
            rect = rect,
            fill = layer.fill,
            stroke = layer.stroke,
            ctx = ctx,
            dp = env.dp,
            alpha = alpha,
            shadow = layer.shadow,
            blendMode = layer.blendMode,
            tintColor = env.animTintColor,
        )
    }

    /**
     * Wave 2A: extracts the [startFrac]..[endFrac] fraction of [path]'s total length (summed across
     * all contours) into a new path, spanning contour boundaries when the range crosses them.
     */
    private fun trimPathRange(path: Path, startFrac: Float, endFrac: Float): Path {
        if (startFrac <= 0f && endFrac >= 1f) return path
        val out = Path().apply { fillType = path.fillType }
        val measurer = PathMeasure(path, false)
        var total = 0f
        do {
            total += measurer.length
        } while (measurer.nextContour())
        if (total <= 0f) return path
        val startD = total * startFrac
        val endD = total * endFrac
        if (endD <= startD) return out
        val pm = PathMeasure(path, false)
        var contourStart = 0f
        do {
            val len = pm.length
            val cStart = contourStart
            contourStart += len
            if (len <= 0f || contourStart <= startD || cStart >= endD) continue
            val segStart = (maxOf(startD, cStart) - cStart).coerceIn(0f, len)
            val segEnd = (minOf(endD, contourStart) - cStart).coerceIn(0f, len)
            if (segEnd > segStart) {
                val seg = Path()
                if (pm.getSegment(segStart, segEnd, seg, true)) out.addPath(seg)
            }
        } while (pm.nextContour())
        return out
    }

    /** Safe raw source bound for RepeatLayer items: filter/sort run before the layer limit. */
    private const val REPEAT_RAW_SOURCE_CAP = 256

    /** Measurement budget across nested repeat/stack layout passes in one render. */
    private const val MAX_MEASURED_NODES = 1024

    /** Aggregate ARGB pixel budget (~16 MB) shared across live pager pages and live list rows. */
    private const val MAX_LIVE_OVERLAY_PIXELS = 4_000_000

    private fun resolveRepeatItems(layer: WidgetLayer.RepeatLayer, ctx: FormulaContext): List<Map<String, String>> {
        // Fetch wide (not just layer.limit): filtering and sorting run BEFORE the limit is
        // applied, so a high-ranked item past the raw limit index must still be in the pool.
        val cap = REPEAT_RAW_SOURCE_CAP
        val src = FormulaEngine.evalTemplate(layer.source, ctx).trim()
        val lower = src.lowercase(Locale.US)
        val out = ArrayList<Map<String, String>>(cap)
        when {
            lower.startsWith("api.") -> {
                val node = resolveApiJsonNode(src.substring(4), ctx)
                val arr = node as? JSONArray ?: return emptyList()
                val n = minOf(arr.length(), cap)
                for (i in 0 until n) {
                    val el = arr.opt(i) ?: continue
                    val m = LinkedHashMap<String, String>()
                    if (el is JSONObject) {
                        val keys = el.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = el.opt(k)
                            if (v != null && v !== JSONObject.NULL) {
                                if (v is JSONObject || v is JSONArray) {
                                    // Flatten one level for nested fields like item.author.name
                                    if (v is JSONObject) {
                                        val sub = v.keys()
                                        while (sub.hasNext()) {
                                            val sk = sub.next()
                                            val sv = v.opt(sk)
                                            if (sv != null && sv !== JSONObject.NULL) m["$k.$sk"] = sv.toString()
                                        }
                                    }
                                    m[k] = v.toString()
                                } else {
                                    m[k] = v.toString()
                                }
                            }
                        }
                    } else {
                        m["value"] = el.toString()
                    }
                    out += m
                }
            }
            lower == "calendar.events" -> {
                val tf = java.text.SimpleDateFormat("HH:mm", Locale.US)
                for (ev in ctx.calendarEvents.take(cap)) {
                    out +=
                        mapOf(
                            "title" to ev.title,
                            "time" to dev.vulcanlauncher.alloy.formula.CalendarSupport.formatEventStartLabel(ev, ctx.nowMs),
                            "location" to ev.location,
                        )
                }
            }
            lower == "weather.daily" -> {
                for (d in ctx.weather?.daily.orEmpty().take(cap)) {
                    out +=
                        mapOf(
                            "day" to d.dayName,
                            "max" to (d.maxC.takeIf { it.isFinite() }?.roundToInt() ?: 0).toString(),
                            "min" to (d.minC.takeIf { it.isFinite() }?.roundToInt() ?: 0).toString(),
                            "condition" to d.condition,
                            "icon" to d.icon,
                            "rain" to d.rainPct.toString(),
                        )
                }
            }
            lower == "weather.hourly" -> {
                for (h in ctx.weather?.hourly.orEmpty().take(cap)) {
                    out +=
                        mapOf(
                            "hour" to h.hourLabel,
                            "temp" to (h.tempC.takeIf { it.isFinite() }?.roundToInt() ?: 0).toString(),
                            "rain" to h.rainPct.toString(),
                            "icon" to h.icon,
                        )
                }
            }
            lower == "bluetooth.devices" -> {
                for (d in ctx.bluetoothDevices.take(cap)) {
                    out +=
                        mapOf(
                            "name" to d.name,
                            "battery" to if (d.batteryPct in 0..100) "${d.batteryPct}%" else "—",
                            "level" to if (d.batteryPct in 0..100) d.batteryPct.toString() else "0",
                            "type" to d.deviceType,
                            "connected" to if (d.connected) "1" else "0",
                        )
                }
            }
            lower == "usage.topapps" -> {
                for (a in ctx.screenTime.topApps.take(cap)) {
                    out +=
                        mapOf(
                            "name" to a.label,
                            "pkg" to a.pkg,
                            "minutes" to a.minutesToday.toString(),
                            "time" to if (a.minutesToday <= 0) "0m" else FormulaEngine.formatEtaMin(a.minutesToday),
                            "pct" to a.pct.toString(),
                        )
                }
            }
            lower.startsWith("rss.") -> {
                val url = src.substring(4).trim()
                val feed = ctx.rssFeeds[url] ?: ctx.rssFeeds.values.firstOrNull().orEmpty()
                for (r in feed.take(cap)) {
                    out += mapOf("title" to r.title, "description" to r.description, "date" to r.date, "link" to r.link)
                }
            }
        }
        return out
    }

    private fun buildRepeatItemCtx(base: FormulaContext, itemVar: String, idx: Int, fields: Map<String, String>): FormulaContext {
        val merged = LinkedHashMap<String, String>(base.globals)
        val prefix = itemVar.ifBlank { "item" }
        merged["index"] = idx.toString()
        merged["index1"] = (idx + 1).toString()
        fields["value"]?.let { merged[prefix] = it }
        for ((k, v) in fields) merged["$prefix.$k"] = v
        return base.copy(globals = merged)
    }

    /** Resolves repeat items with filtering and sorting applied, then the layer limit. */
    private fun resolveFilteredRepeatItems(layer: WidgetLayer.RepeatLayer, ctx: FormulaContext): List<Map<String, String>> {
        val raw = resolveRepeatItems(layer, ctx)
        return sortAndFilterRepeatItems(
            items = raw,
            filterExpr = layer.filterExpr,
            sortBy = layer.sortBy,
            sortDir = layer.sortDir,
            itemVar = layer.itemVar,
            baseCtx = ctx,
            evalBool = { expr, itemCtx -> FormulaEngine.evalBool(expr, itemCtx, false) },
            buildItemCtx = { base, itemVar, idx, fields -> buildRepeatItemCtx(base, itemVar, idx, fields) },
            limit = layer.limit.coerceIn(1, VWGT_MAX_REPEAT_ITEMS),
        )
    }

    private fun measureRepeatPx(
        layer: WidgetLayer.RepeatLayer,
        availW: Float,
        availH: Float,
        ctx: FormulaContext,
        env: RenderEnv,
    ): Pair<Float, Float> {
        val items = resolveFilteredRepeatItems(layer, ctx)
        if (items.isEmpty() || layer.children.isEmpty()) return 1f to 1f
        val gap = layer.gapDp * env.dp
        val isVert = layer.orientation == StackOrientation.VERTICAL
        val dp = env.dp

        // Grid mode: columns > 1
        if (layer.columns > 1) {
            val cols = layer.columns.coerceIn(1, 6)
            val colW = ((availW - gap * (cols - 1)) / cols).coerceAtLeast(1f)
            var totalH = 0f
            var rowMaxH = 0f
            var itemsInRow = 0
            val template =
                if (layer.children.size == 1) layer.children[0]
                else WidgetLayer.StackGroup(orientation = StackOrientation.HORIZONTAL, children = layer.children)
            for ((idx, item) in items.withIndex()) {
                val itemCtx = buildRepeatItemCtx(ctx, layer.itemVar, idx, item)
                val (_, ch) = measureLayerPx(template, colW, availH, itemCtx, env)
                if (ch > rowMaxH) rowMaxH = ch
                itemsInRow++
                if (itemsInRow >= cols || idx == items.lastIndex) {
                    totalH += rowMaxH
                    if (idx < items.lastIndex) totalH += gap
                    rowMaxH = 0f
                    itemsInRow = 0
                }
            }
            return availW to totalH.coerceAtLeast(1f)
        }

        var sumW = 0f
        var sumH = 0f
        var maxW = 0f
        var maxH = 0f
        val template =
            if (layer.children.size == 1) layer.children[0]
            else WidgetLayer.StackGroup(orientation = StackOrientation.HORIZONTAL, children = layer.children)
        for ((idx, item) in items.withIndex()) {
            val itemCtx = buildRepeatItemCtx(ctx, layer.itemVar, idx, item)
            val (cw, ch) = measureLayerPx(template, availW, availH, itemCtx, env)
            if (isVert) {
                sumH += ch + if (idx > 0) gap else 0f
                if (cw > maxW) maxW = cw
            } else {
                sumW += cw + if (idx > 0) gap else 0f
                if (ch > maxH) maxH = ch
            }
        }
        return if (isVert) maxW to sumH else sumW to maxH
    }

    private fun drawRepeatLayer(
        canvas: Canvas,
        layer: WidgetLayer.RepeatLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val items = resolveFilteredRepeatItems(layer, ctx)
        if (items.isEmpty()) {
            // Empty fallback: draw centered muted emptyText as a leaf gated by the paint pass.
            val seq = env.curSeq
            val inPass = seq > env.pass.from && seq <= env.pass.to
            if (layer.emptyText.isNotBlank()) {
                val text = FormulaEngine.evalTemplate(layer.emptyText, ctx)
                if (text.isNotEmpty()) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = multiplyAlpha(0xFF62666D.toInt(), alpha)
                        textSize = 12f * env.dp
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    }
                    val cx = rect.centerX()
                    val cy = rect.centerY() - (tp.descent() + tp.ascent()) * 0.5f
                    val target = if (inPass) canvas else env.sink
                    target.drawText(text, cx, cy, tp)
                    if (inPass && seq !in env.pass.overlaySeqs) env.pass.lastLeafSeq = seq
                }
            }
            return
        }
        if (layer.children.isEmpty()) return
        val gap = layer.gapDp * env.dp
        val isVert = layer.orientation == StackOrientation.VERTICAL
        val dp = env.dp
        val template =
            if (layer.children.size == 1) layer.children[0]
            else WidgetLayer.StackGroup(orientation = StackOrientation.HORIZONTAL, align = layer.align, children = layer.children)

        // Grid mode: columns > 1
        if (layer.columns > 1) {
            val cols = layer.columns.coerceIn(1, 6)
            val colW = ((rect.width() - gap * (cols - 1)) / cols).coerceAtLeast(1f)
            // First pass: compute row heights
            val rowHeights = ArrayList<Float>()
            var currentRowMaxH = 0f
            var itemsInRow = 0
            val childSizes = ArrayList<Pair<Float, Float>>(items.size)
            for ((idx, item) in items.withIndex()) {
                val itemCtx = buildRepeatItemCtx(ctx, layer.itemVar, idx, item)
                val (cw, ch) = measureLayerPx(template, colW, rect.height(), itemCtx, env)
                childSizes += cw to ch
                if (ch > currentRowMaxH) currentRowMaxH = ch
                itemsInRow++
                if (itemsInRow >= cols) {
                    rowHeights += currentRowMaxH
                    currentRowMaxH = 0f
                    itemsInRow = 0
                }
            }
            if (itemsInRow > 0) rowHeights += currentRowMaxH

            // Second pass: draw
            for (i in items.indices) {
                if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) break
                val item = items[i]
                val itemCtx = buildRepeatItemCtx(ctx, layer.itemVar, i, item)
                val (cw, ch) = childSizes[i]
                val row = i / cols
                val col = i % cols
                val x = rect.left + col * (colW + gap)
                val y = rect.top + rowHeights.take(row).sum() + gap * row
                val cellX = x + (colW - cw) * 0.5f
                drawLayer(canvas, template, RectF(cellX, y, cellX + cw, y + ch), itemCtx, env, alpha)
            }
            return
        }

        if (env.extractLiveOverlays &&
            canUseScrollableRepeat(MIN_LIVE_OVERLAY_API, layer.scrollable, layer.orientation, env.accumRotDeg) &&
            env.liveLists.size < LIVE_LIST_SLOTS &&
            isUnrotatedUnscaled(env)
        ) {
            val outRect = mapLogicalRectToOutDp(rect, env)
            val remainingOverlayPixels = MAX_LIVE_OVERLAY_PIXELS - env.overlayPixelsUsed[0]
            if (outRect.width() >= 16f && outRect.height() >= 16f && remainingOverlayPixels >= 64 * items.size) {
                val rows = ArrayList<LiveListRow>(items.size)
                val rowOutW = outRect.width()
                val desiredRowW = (rowOutW * env.dp).roundToInt().coerceIn(8, 1600)
                val fullRowW = rect.width() * env.outScaleX
                for ((idx, item) in items.withIndex()) {
                    val itemCtx = buildRepeatItemCtx(ctx, layer.itemVar, idx, item)
                    val (cw, ch) = measureLayerPx(template, rect.width(), rect.height(), itemCtx, env)
                    val rowGapPx = if (idx < items.lastIndex) gap else 0f
                    val totalLogicalH = (ch + rowGapPx).coerceAtLeast(1f)
                    val rowOutH = (totalLogicalH / env.dp) * env.outScaleY
                    val desiredRowH = (rowOutH * env.dp).roundToInt().coerceIn(8, 800)
                    val remainingRows = items.size - idx
                    val perRowBudget = ((MAX_LIVE_OVERLAY_PIXELS - env.overlayPixelsUsed[0]) / remainingRows).coerceAtLeast(1)
                    val fit = if (desiredRowW.toLong() * desiredRowH > perRowBudget) {
                        kotlin.math.sqrt(perRowBudget.toDouble() / (desiredRowW.toDouble() * desiredRowH.toDouble())).toFloat()
                    } else {
                        1f
                    }
                    val rowPxW = (desiredRowW * fit).roundToInt().coerceIn(1, desiredRowW)
                    val rowPxH = (desiredRowH * fit).roundToInt().coerceIn(1, desiredRowH)
                    env.overlayPixelsUsed[0] += rowPxW * rowPxH
                    val rowBmp = Bitmap.createBitmap(rowPxW, rowPxH, Bitmap.Config.ARGB_8888)
                    val resolvedTouch: TouchAction
                    val rowLabel: String
                    try {
                        val rowCanvas = Canvas(rowBmp)
                        val rowEmitted = ArrayList<RenderedLayerRect>(8)
                        val rowEnv =
                            RenderEnv(
                                dp = env.dp,
                                imageResolver = env.imageResolver,
                                fontResolver = env.fontResolver,
                                docFonts = env.docFonts,
                                emitted = rowEmitted,
                                outScaleX = env.outScaleX,
                                outScaleY = env.outScaleY,
                                outOffsetX = 0f,
                                outOffsetY = 0f,
                                widthDp = rowOutW,
                                heightDp = rowOutH,
                                backingBitmap = rowBmp,
                                extractLiveOverlays = false,
                                nodeCounter = env.nodeCounter,
                                measureCounter = env.measureCounter,
                                overlayPixelsUsed = env.overlayPixelsUsed,
                                ecoMode = env.ecoMode,
                            )
                        val x =
                            when (layer.align) {
                                CrossAlign.START -> 0f
                                CrossAlign.CENTER -> (rect.width() - cw) * 0.5f
                                CrossAlign.END -> rect.width() - cw
                            }
                        rowCanvas.save()
                        try {
                            val fullRowH = totalLogicalH * env.outScaleY
                            val fitX = if (fullRowW > 0f) rowPxW / fullRowW else 1f
                            val fitY = if (fullRowH > 0f) rowPxH / fullRowH else 1f
                            rowCanvas.scale(env.outScaleX * fitX, env.outScaleY * fitY)
                            drawLayer(rowCanvas, template, RectF(x, 0f, x + cw, ch), itemCtx, rowEnv, alpha)
                        } finally {
                            rowCanvas.restore()
                        }
                        val rawTouch = rowEmitted.asReversed().firstOrNull { it.touch.type != TouchActionType.NONE }?.touch ?: layer.touch
                        resolvedTouch = resolveTouchTemplates(rawTouch, itemCtx)
                        rowLabel = resolvedTouch.label.ifEmpty { item["title"] ?: item["name"] ?: "${layer.name} ${idx + 1}" }
                    } catch (e: Throwable) {
                        rowBmp.recycle()
                        for (prev in rows) prev.bitmap.recycle()
                        throw e
                    }
                    rows += LiveListRow(idx, rowOutW, rowOutH, rowBmp, resolvedTouch, rowLabel)
                }
                env.liveLists += LiveListOverlay(layer.id, layer.name, outRect, rows)
                env.pass.overlaySeqs += env.curSeq
                return
            }
        }
        var cursor = if (isVert) rect.top else rect.left
        for ((idx, item) in items.withIndex()) {
            if (env.renderedNodes >= VWGT_MAX_RENDER_NODES) break
            val itemCtx = buildRepeatItemCtx(ctx, layer.itemVar, idx, item)
            val (cw, ch) = measureLayerPx(template, rect.width(), rect.height(), itemCtx, env)
            val childRect =
                if (isVert) {
                    val x =
                        when (layer.align) {
                            CrossAlign.START -> rect.left
                            CrossAlign.CENTER -> rect.left + (rect.width() - cw) * 0.5f
                            CrossAlign.END -> rect.right - cw
                        }
                    RectF(x, cursor, x + cw, cursor + ch).also { cursor += ch + gap }
                } else {
                    val y =
                        when (layer.align) {
                            CrossAlign.START -> rect.top
                            CrossAlign.CENTER -> rect.top + (rect.height() - ch) * 0.5f
                            CrossAlign.END -> rect.bottom - ch
                        }
                    RectF(cursor, y, cursor + cw, y + ch).also { cursor += cw + gap }
                }
            drawLayer(canvas, template, childRect, itemCtx, env, alpha)
        }
    }

    private fun drawHeatmapLayer(
        canvas: Canvas,
        layer: WidgetLayer.HeatmapLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val cols = layer.cols.coerceIn(2, 26)
        val rows = layer.rows.coerceIn(1, 7)
        val total = cols * rows
        val src = FormulaEngine.evalTemplate(layer.source, ctx).trim()
        val apiBound = src.lowercase(Locale.US).startsWith("api.")
        val rawValues: List<Int> =
            when {
                apiBound -> {
                    val arr = resolveApiJsonNode(src.substring(4), ctx) as? JSONArray
                    if (arr != null && arr.length() > 0) {
                        List(arr.length()) { i -> arr.optInt(i, 0).coerceAtLeast(0) }
                    } else emptyList()
                }
                src.equals("health.steps", true) || src.equals("health.steps_week", true) -> {
                    val goal = ctx.health.stepGoal.coerceAtLeast(1)
                    ctx.health.stepsWeek.map { s ->
                        when {
                            s <= 0 -> 0
                            s < goal / 4 -> 1
                            s < goal / 2 -> 2
                            s < (goal * 3) / 4 -> 3
                            else -> 4
                        }
                    }
                }
                ctx.counterWeeks.containsKey(src) -> ctx.counterWeeks[src].orEmpty()
                src.contains(',') -> src.split(',').mapNotNull { it.trim().toIntOrNull()?.coerceAtLeast(0) }
                else -> emptyList()
            }
        // Time series run oldest -> newest, so a longer series keeps its latest values.
        val values = heatLevels(if (rawValues.size > total) rawValues.takeLast(total) else rawValues)
        val levels =
            if (values.isNotEmpty()) {
                List(total) { i -> values[i % values.size].coerceIn(0, 4) }
            } else if (apiBound) {
                // An API with no data yet (not connected, or GitHub still computing stats) stays empty, never invented.
                List(total) { 0 }
            } else {
                // Deterministic subtle activity pattern when no history is bound yet
                List(total) { i ->
                    val h = ((i * 37 + 11) xor (i * 13)) and 0xFF
                    when {
                        h < 85 -> 0
                        h < 145 -> 1
                        h < 195 -> 2
                        h < 232 -> 3
                        else -> 4
                    }
                }
            }

        val gap = layer.gapDp * env.dp
        val cellW = ((rect.width() - gap * (cols - 1)) / cols).coerceAtLeast(2f)
        val cellH = ((rect.height() - gap * (rows - 1)) / rows).coerceAtLeast(2f)
        val cellSize = min(cellW, cellH)
        val gridW = cellSize * cols + gap * (cols - 1)
        val gridH = cellSize * rows + gap * (rows - 1)
        val startX = rect.left + (rect.width() - gridW) * 0.5f
        val startY = rect.top + (rect.height() - gridH) * 0.5f
        val rad = (layer.radiusDp * env.dp).coerceAtMost(cellSize * 0.48f)

        val emptyCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.emptyColor, ctx, 0xFFE5EAF2.toInt()), alpha)
        val accentCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.accentColor, ctx, 0xFF15803D.toInt()), alpha)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                val lv = levels[c * rows + r]
                paint.color =
                    when (lv) {
                        0 -> emptyCol
                        1 -> multiplyAlpha(accentCol, 0.28f)
                        2 -> multiplyAlpha(accentCol, 0.52f)
                        3 -> multiplyAlpha(accentCol, 0.78f)
                        else -> accentCol
                    }
                val x = startX + c * (cellSize + gap)
                val y = startY + r * (cellSize + gap)
                canvas.drawRoundRect(RectF(x, y, x + cellSize, y + cellSize), rad, rad, paint)
            }
        }
    }

    private fun drawQrLayer(
        canvas: Canvas,
        layer: WidgetLayer.QrLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val payload = FormulaEngine.evalTemplate(layer.value, ctx).ifBlank { "https://vulcanlauncher.dev" }
        val matrix = QrEncoder.encode(payload)
        val n = matrix.size
        val qz = layer.quietZone.coerceIn(0, 4)
        val totalModules = n + qz * 2
        val side = min(rect.width(), rect.height()).coerceAtLeast(8f)
        val left = rect.left + (rect.width() - side) * 0.5f
        val top = rect.top + (rect.height() - side) * 0.5f

        val bgCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.bgColor, ctx, 0xFFFFFFFF.toInt()), alpha)
        val fgCol = multiplyAlpha(FormulaEngine.evalColorInt(layer.fgColor, ctx, 0xFF14171D.toInt()), alpha)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgCol }
        val rad = 6f * env.dp
        canvas.drawRoundRect(RectF(left, top, left + side, top + side), rad, rad, bgPaint)

        val cell = side / totalModules.toFloat()
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgCol }
        for (y in 0 until n) {
            val row = matrix[y]
            for (x in 0 until n) {
                if (row[x]) {
                    val mx = left + (x + qz) * cell
                    val my = top + (y + qz) * cell
                    canvas.drawRect(mx, my, mx + cell + 0.35f, my + cell + 0.35f, fgPaint)
                }
            }
        }
    }

    private fun drawVisualizerLayer(
        canvas: Canvas,
        layer: WidgetLayer.VisualizerLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val n = layer.bars.coerceIn(4, 48)
        val floor = layer.minHeightPct.coerceIn(0.02f, 0.5f)
        val bins: List<Float> =
            if (ctx.audioFft.isNotEmpty()) {
                List(n) { idx ->
                    val srcIdx = ((idx.toFloat() / (n - 1).coerceAtLeast(1)) * (ctx.audioFft.size - 1)).toInt().coerceIn(0, ctx.audioFft.lastIndex)
                    ctx.audioFft[srcIdx].coerceIn(floor, 1f)
                }
            } else {
                AnimationEvaluator.synthesizeAudioSpectrum(n, ctx.nowMs, ctx.mediaPlaying, floor)
            }

        val dp = env.dp
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val shader = buildFillShader(layer.fill, rect, ctx, alpha)
        if (shader != null) {
            paint.shader = shader
        } else {
            paint.color = multiplyAlpha(FormulaEngine.evalColorInt(layer.fill.color, ctx, 0xFF38BDF8.toInt()), alpha)
        }

        val w = rect.width().coerceAtLeast(4f)
        val h = rect.height().coerceAtLeast(4f)
        val gap = (layer.gapDp * dp).coerceIn(0f, w / (n * 2f))
        val rad = (layer.radiusDp * dp).coerceAtLeast(0f)

        when (layer.style.lowercase()) {
            "radial" -> {
                val cx = rect.centerX()
                val cy = rect.centerY()
                val maxR = min(w, h) * 0.48f
                val innerR = maxR * 0.48f
                val barSpan = (maxR - innerR).coerceAtLeast(4f)
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = (((2.0 * PI * innerR) / n) * 0.52).toFloat().coerceIn(2f * dp, 12f * dp)
                for (i in 0 until n) {
                    val angle = -PI / 2.0 + (i.toDouble() / n) * 2.0 * PI
                    val len = bins[i] * barSpan
                    val x0 = cx + (cos(angle) * innerR).toFloat()
                    val y0 = cy + (sin(angle) * innerR).toFloat()
                    val x1 = cx + (cos(angle) * (innerR + len)).toFloat()
                    val y1 = cy + (sin(angle) * (innerR + len)).toFloat()
                    canvas.drawLine(x0, y0, x1, y1, paint)
                }
            }

            "wave" -> {
                val path = Path()
                val step = w / (n - 1).coerceAtLeast(1)
                val firstY = rect.bottom - bins[0] * h
                path.moveTo(rect.left, rect.bottom)
                path.lineTo(rect.left, firstY)
                var prevX = rect.left
                var prevY = firstY
                for (i in 1 until n) {
                    val x = rect.left + i * step
                    val y = rect.bottom - bins[i] * h
                    val midX = (prevX + x) * 0.5f
                    path.cubicTo(midX, prevY, midX, y, x, y)
                    prevX = x
                    prevY = y
                }
                path.lineTo(rect.right, rect.bottom)
                path.close()
                canvas.drawPath(path, paint)
            }

            "mirror" -> {
                val barW = ((w - gap * (n - 1)) / n).coerceAtLeast(1.5f)
                val midY = rect.centerY()
                for (i in 0 until n) {
                    val bh = (bins[i] * h).coerceAtLeast(2f * dp)
                    val x = rect.left + i * (barW + gap)
                    canvas.drawRoundRect(RectF(x, midY - bh * 0.5f, x + barW, midY + bh * 0.5f), rad, rad, paint)
                }
            }

            else -> {
                // Default: bottom-aligned equalizer bars
                val barW = ((w - gap * (n - 1)) / n).coerceAtLeast(1.5f)
                for (i in 0 until n) {
                    val bh = (bins[i] * h).coerceAtLeast(2f * dp)
                    val x = rect.left + i * (barW + gap)
                    canvas.drawRoundRect(RectF(x, rect.bottom - bh, x + barW, rect.bottom), rad, rad, paint)
                }
            }
        }
    }

    /**
     * Draws a native CPU particle layer. On live hosts (Live Wallpaper / StandBy) `ctx.shaderInputs`
     * carries real-time time/tilt/touch/audio; on home-screen widgets (shaderInputs == null) a clean
     * deterministic snapshot at timeSec=1.5f is evaluated so widgets show a crisp composition with
     * ZERO background wakeups.
     */
    private fun drawParticleLayer(
        canvas: Canvas,
        layer: WidgetLayer.ParticleLayer,
        rect: RectF,
        ctx: FormulaContext,
        env: RenderEnv,
        alpha: Float,
    ) {
        val dp = env.dp
        val w = rect.width().coerceAtLeast(1f)
        val h = rect.height().coerceAtLeast(1f)

        // Render-time budget: strictly enforce the particle-layer cap here so every call path
        // (primary traversal and repaint passes alike) is gated, not just the caller.
        if (env.particleCount >= VWGT_MAX_PARTICLE_LAYERS) return
        env.particleCount++

        // Resolve speed formula -> multiplier
        val speedMult = FormulaEngine.evalNumber(layer.speed, ctx, 1f).coerceIn(0.1f, 8f)

        val inputs =
            if (ctx.shaderInputs != null) {
                val si = ctx.shaderInputs
                ParticleEvalInputs(
                    timeSec = si.timeSec,
                    speedMult = speedMult,
                    tiltX = si.tiltX,
                    tiltY = si.tiltY,
                    touchX = si.touchX,
                    touchY = si.touchY,
                    touchAgeSec = si.touchAgeSec,
                    audioLevel = si.audioLevel,
                    ecoMode = env.ecoMode,
                )
            } else {
                // Home-screen widget: deterministic static snapshot, zero wakeups
                ParticleEvalInputs(timeSec = 1.5f, speedMult = speedMult, ecoMode = env.ecoMode)
            }

        val particles = ParticleSimulator.evaluate(layer, w, h, dp, inputs)
        if (particles.isEmpty()) return

        val palette =
            if (layer.colors.isNotEmpty()) {
                layer.colors.take(dev.vulcanlauncher.alloy.model.VWGT_MAX_PARTICLE_COLORS)
            } else {
                defaultParticlePalette(layer.emitter)
            }
        val resolvedColors =
            palette.map { c -> FormulaEngine.evalColorInt(c, ctx, 0xFF38BDF8.toInt()) }

        val shape = layer.shape.trim().lowercase().let {
            if (it in dev.vulcanlauncher.alloy.model.PARTICLE_SHAPES) it else "circle"
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        ImageFx.applyBlendMode(paint, layer.blendMode)

        val save = canvas.save()
        canvas.translate(rect.left, rect.top)
        // Reused across all particles: rewind() per iteration instead of allocating up to
        // 120 Path objects per frame at 60fps.
        val starPath = Path()
        try {
            for (p in particles) {
                val colorInt = resolvedColors.getOrElse(p.colorIndex) { resolvedColors.firstOrNull() ?: 0xFF38BDF8.toInt() }
                paint.color = multiplyAlpha(colorInt, alpha * p.alpha)
                val half = p.sizePx * 0.5f

                when (shape) {
                    "line" -> {
                        // Oriented along velocity (vx, vy), stretched streak
                        val len = p.sizePx * 3f
                        val angle = kotlin.math.atan2(p.vy.toDouble(), p.vx.toDouble())
                        val dx = kotlin.math.cos(angle).toFloat() * len * 0.5f
                        val dy = kotlin.math.sin(angle).toFloat() * len * 0.5f
                        paint.strokeWidth = p.sizePx.coerceAtLeast(1f)
                        paint.strokeCap = Paint.Cap.ROUND
                        paint.style = Paint.Style.STROKE
                        canvas.drawLine(p.x - dx, p.y - dy, p.x + dx, p.y + dy, paint)
                        paint.style = Paint.Style.FILL
                    }
                    "star" -> {
                        // 5-point star
                        starPath.rewind()
                        val outerR = p.sizePx
                        val innerR = p.sizePx * 0.42f
                        for (k in 0 until 10) {
                            val r = if (k % 2 == 0) outerR else innerR
                            val a = Math.toRadians((p.rotationDeg + k * 36.0 - 90.0))
                            val px = p.x + (cos(a) * r).toFloat()
                            val py = p.y + (sin(a) * r).toFloat()
                            if (k == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                        }
                        starPath.close()
                        canvas.drawPath(starPath, paint)
                    }
                    "square" -> {
                        val s = canvas.save()
                        canvas.rotate(p.rotationDeg, p.x, p.y)
                        canvas.drawRect(p.x - half, p.y - half, p.x + half, p.y + half, paint)
                        canvas.restoreToCount(s)
                    }
                    "ring" -> {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = (p.sizePx * 0.25f).coerceAtLeast(1f)
                        canvas.drawCircle(p.x, p.y, half, paint)
                        paint.style = Paint.Style.FILL
                    }
                    else -> {
                        // circle
                        canvas.drawCircle(p.x, p.y, half, paint)
                    }
                }
            }
        } finally {
            canvas.restoreToCount(save)
        }
    }

    private fun drawEditorGrid(canvas: Canvas, w: Float, h: Float, dp: Float) {
        val step = 16f * dp
        val gridP =
            Paint().apply {
                color = 0x22000000
                strokeWidth = 1f
            }
        var x = step
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridP)
            x += step
        }
        var y = step
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridP)
            y += step
        }
        val centerP =
            Paint().apply {
                color = 0x55E8721C
                strokeWidth = 1.2f * dp
                pathEffect = DashPathEffect(floatArrayOf(4f * dp, 4f * dp), 0f)
            }
        canvas.drawLine(w * 0.5f, 0f, w * 0.5f, h, centerP)
        canvas.drawLine(0f, h * 0.5f, w, h * 0.5f, centerP)
    }

    private fun multiplyAlpha(argb: Int, mult: Float): Int {
        val baseA = (argb ushr 24) and 0xFF
        val outA = (baseA * mult).roundToInt().coerceIn(0, 255)
        return (outA shl 24) or (argb and 0x00FFFFFF)
    }

    private fun drawTextDecoration(
        canvas: Canvas,
        sl: StaticLayout,
        dec: TextDecorationSpec,
        tp: TextPaint,
        ctx: FormulaContext,
        dp: Float,
        alpha: Float,
    ) {
        val tokens = dec.line.split(' ')
        val hasUnder = "underline" in tokens
        val hasStrike = "line-through" in tokens
        val hasOver = "overline" in tokens
        if (!hasUnder && !hasStrike && !hasOver) return
        val thick = if (dec.thicknessDp > 0f) dec.thicknessDp * dp else maxOf(1f * dp, tp.textSize * 0.075f)
        val col =
            if (dec.color.isNotBlank()) multiplyAlpha(FormulaEngine.evalColorInt(dec.color, ctx, tp.color), alpha)
            else tp.color
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = thick
                color = col
                strokeCap = if (dec.style == "dotted") Paint.Cap.ROUND else Paint.Cap.BUTT
                when (dec.style) {
                    "dashed" -> pathEffect = DashPathEffect(floatArrayOf(thick * 3f, thick * 2f), 0f)
                    "dotted" -> pathEffect = DashPathEffect(floatArrayOf(thick * 0.5f, thick * 2f), 0f)
                }
            }
        fun drawLineAt(x1: Float, x2: Float, y: Float) {
            if (x2 <= x1 + 0.5f) return
            when (dec.style) {
                "double" -> {
                    val off = maxOf(thick * 0.85f, 1.2f * dp)
                    canvas.drawLine(x1, y - off * 0.5f, x2, y - off * 0.5f, p)
                    canvas.drawLine(x1, y + off * 0.5f, x2, y + off * 0.5f, p)
                }
                "wavy" -> {
                    val step = maxOf(thick * 2.6f, 4f * dp)
                    val amp = maxOf(thick * 0.9f, 1.4f * dp)
                    val path = Path().apply { moveTo(x1, y) }
                    var cur = x1
                    var up = true
                    while (cur < x2) {
                        val next = min(cur + step, x2)
                        val mid = (cur + next) * 0.5f
                        path.quadTo(mid, if (up) y - amp else y + amp, next, y)
                        cur = next
                        up = !up
                    }
                    canvas.drawPath(path, p)
                }
                else -> canvas.drawLine(x1, y, x2, y, p)
            }
        }
        for (i in 0 until sl.lineCount) {
            val x1 = sl.getLineLeft(i)
            val x2 = sl.getLineRight(i)
            val base = sl.getLineBaseline(i).toFloat()
            if (hasUnder) drawLineAt(x1, x2, base + tp.textSize * 0.14f)
            if (hasStrike) drawLineAt(x1, x2, base - tp.textSize * 0.30f)
            if (hasOver) drawLineAt(x1, x2, sl.getLineTop(i).toFloat() + thick * 0.5f)
        }
    }

    private fun drawShapeOutline(
        canvas: Canvas,
        layer: WidgetLayer.ShapeLayer,
        rect: RectF,
        ctx: FormulaContext,
        dp: Float,
        alpha: Float,
    ) {
        val ol = layer.outline
        val sw = ol.widthDp * dp
        val inflate = layer.outlineOffsetDp * dp + sw * 0.5f
        val outRect = RectF(rect.left - inflate, rect.top - inflate, rect.right + inflate, rect.bottom + inflate)
        if (outRect.width() <= 0.5f || outRect.height() <= 0.5f) return
        val outPath = Path()
        when (layer.kind) {
            ShapeKind.CIRCLE -> outPath.addCircle(outRect.centerX(), outRect.centerY(), min(outRect.width(), outRect.height()) * 0.5f, Path.Direction.CW)
            ShapeKind.OVAL -> outPath.addOval(outRect, Path.Direction.CW)
            ShapeKind.CAPSULE -> {
                val r = min(outRect.width(), outRect.height()) * 0.5f
                outPath.addRoundRect(outRect, r, r, Path.Direction.CW)
            }
            ShapeKind.ROUND_RECT -> {
                if (layer.cornerRadiiDp.size == 4) {
                    val tl = (layer.cornerRadiiDp[0] * dp + inflate).coerceAtLeast(0f)
                    val tr = (layer.cornerRadiiDp[1] * dp + inflate).coerceAtLeast(0f)
                    val br = (layer.cornerRadiiDp[2] * dp + inflate).coerceAtLeast(0f)
                    val bl = (layer.cornerRadiiDp[3] * dp + inflate).coerceAtLeast(0f)
                    outPath.addRoundRect(outRect, floatArrayOf(tl, tl, tr, tr, br, br, bl, bl), Path.Direction.CW)
                } else {
                    val r = (layer.cornerRadiusDp * dp + inflate).coerceAtLeast(0f)
                    outPath.addRoundRect(outRect, r, r, Path.Direction.CW)
                }
            }
            else -> outPath.addRect(outRect, Path.Direction.CW)
        }
        val op =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = sw
                strokeJoin = Paint.Join.ROUND
                color = multiplyAlpha(FormulaEngine.evalColorInt(ol.color, ctx, 0xFF2563EB.toInt()), alpha)
                if (ol.dashDp > 0f) {
                    val g = ol.gapDp.coerceAtLeast(2f)
                    pathEffect = DashPathEffect(floatArrayOf(ol.dashDp * dp, g * dp), 0f)
                }
            }
        canvas.drawPath(outPath, op)
    }

    private val dataImageCache =
        object : android.util.LruCache<String, Bitmap>(16 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
        }

    private fun decodeDataImageBitmap(uri: String): Bitmap? {
        if (!TextLayoutSupport.isSafeDataImageUri(uri)) return null
        val key = "${uri.length}:${uri.hashCode()}:${uri.takeLast(24)}"
        dataImageCache.get(key)?.let { if (!it.isRecycled) return it }
        val comma = uri.indexOf(',')
        if (comma < 0) return null
        val b64 = uri.substring(comma + 1).replace("\n", "").replace("\r", "")
        val bytes = runCatching { java.util.Base64.getDecoder().decode(b64) }.getOrNull() ?: return null
        if (bytes.isEmpty() || bytes.size > 256 * 1024) return null
        // Decode bounds first, then sample down so inline data-URI bitmaps never exceed 2048px/side.
        // This closes the 180KB -> 100MP PNG OOM bomb (decompression bomb).
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return null
        val opts = BitmapFactory.Options().apply { inSampleSize = dataImageSampleSize(maxSide) }
        val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull() ?: return null
        if (bmp.allocationByteCount <= 8 * 1024 * 1024) dataImageCache.put(key, bmp)
        return bmp
    }
}

/**
 * The [BitmapFactory.Options.inSampleSize] that keeps a decoded data-URI image at or under [cap] px
 * per side. Powers of two only, as BitmapFactory rounds the sample size down to a power of two.
 * The loop must compare `maxSide / s` (not `maxSide / (s * 2)`), which stopped one doubling early
 * and let images up to 2x [cap] px per side through.
 */
internal fun dataImageSampleSize(maxSide: Int, cap: Int = 2048): Int {
    if (maxSide <= cap) return 1
    var s = 1
    while (maxSide / s > cap) s *= 2
    return s
}

/**
 * Padded inner rect for a layer. When [pad] exceeds half the slot, clamps right/bottom to at
 * least `left + 1` / `top + 1` so the rect is never inverted (negative width/height).
 * Returns `[left, top, right, bottom]`.
 */
internal fun paddedInnerRectBounds(
    slotLeft: Float,
    slotTop: Float,
    slotRight: Float,
    slotBottom: Float,
    pad: Float,
): FloatArray {
    val left = slotLeft + pad
    val top = slotTop + pad
    val right = (slotRight - pad).coerceAtLeast(left + 1f)
    val bottom = (slotBottom - pad).coerceAtLeast(top + 1f)
    return floatArrayOf(left, top, right, bottom)
}

/**
 * Wave 2A: builds a CSS-style font variation settings string (`"'wght' 700, 'wdth' 115"`) from
 * [fontAxes], merging the layer [weight] as `wght` when not explicitly present. Pure JVM.
 * Returns null when [fontAxes] is empty.
 */
internal fun buildFontVariationSettings(fontAxes: Map<String, Float>, weight: Int): String? {
    if (fontAxes.isEmpty()) return null
    val merged = LinkedHashMap<String, Float>()
    if (!fontAxes.containsKey("wght")) merged["wght"] = weight.coerceIn(100, 900).toFloat()
    for ((rawKey, value) in fontAxes) {
        val key = rawKey.trim()
        if (key.isEmpty() || key.length > 4 || !value.isFinite()) continue
        merged[key] = value
    }
    return merged.entries.joinToString(", ") { (k, v) -> "'$k' ${formatAxisValue(v)}" }
}

/** Formats a variation axis value without a trailing ".0" for integral floats. Pure JVM. */
internal fun formatAxisValue(v: Float): String =
    if (v == kotlin.math.floor(v.toDouble()).toFloat() && kotlin.math.abs(v) < 1_000_000f) {
        v.toInt().toString()
    } else {
        v.toString()
    }

/**
 * Wave 2A: samples a parametric superellipse `|x/a|^n + |y/b|^n = 1` into a flat [x0,y0,x1,y1,...]
 * array centered on (0,0), starting at angle -PI/2 (top), matching the Web Studio twin.
 * [n] is clamped to 1..12 (2 = ellipse, higher = squarer). Pure JVM.
 */
internal fun superellipsePoints(a: Float, b: Float, n: Float, samples: Int): FloatArray {
    // NaN/infinite exponents would emit NaN coords that crash native Skia; fall back to the default 4.
    val safeN = if (n.isFinite()) n.coerceIn(1f, 12f) else 4f
    val count = samples.coerceIn(8, 256)
    val out = FloatArray(count * 2)
    val exp = 2f / safeN
    for (i in 0 until count) {
        val angle = (i.toDouble() / count) * 2.0 * PI - PI / 2.0
        val cosA = cos(angle).toFloat()
        val sinA = sin(angle).toFloat()
        val px = (if (cosA < 0f) -1f else 1f) * kotlin.math.abs(cosA).pow(exp) * a
        val py = (if (sinA < 0f) -1f else 1f) * kotlin.math.abs(sinA).pow(exp) * b
        out[i * 2] = px
        out[i * 2 + 1] = py
    }
    return out
}

/**
 * Wave 2A: binary-searches the largest text size (sp) in [minSp..maxSp] whose measured width fits
 * [boxWidthPx], starting from [startSp]. Grows toward [maxSp] when the start size already fits,
 * shrinks toward [minSp] when it does not, and falls back to [minSp] when nothing fits. Pure JVM.
 */
internal fun autoFitTextSizeSp(
    measureWidthPx: (Float) -> Float,
    boxWidthPx: Float,
    minSp: Float,
    maxSp: Float,
    startSp: Float,
    iterations: Int = 10,
): Float {
    val lo = minSp.coerceAtLeast(1f)
    val hi = maxSp.coerceAtLeast(lo)
    val start = startSp.coerceIn(lo, hi)
    if (boxWidthPx <= 0f) return start
    fun fits(sp: Float): Boolean = measureWidthPx(sp) <= boxWidthPx
    var low: Float
    var high: Float
    when {
        fits(start) && fits(hi) -> return hi
        fits(start) -> {
            low = start
            high = hi
        }
        fits(lo) -> {
            low = lo
            high = start
        }
        else -> return lo
    }
    repeat(iterations.coerceIn(1, 32)) {
        val mid = (low + high) * 0.5f
        if (fits(mid)) low = mid else high = mid
    }
    return low
}

/** Wave 2A: normalizes a PathLayer boolean op string to "union"/"difference"/"intersect"/"xor" or "". Pure JVM. */
internal fun normalizeBooleanOp(raw: String): String =
    when (raw.trim().lowercase(Locale.US)) {
        "union" -> "union"
        "difference", "diff", "subtract" -> "difference"
        "intersect", "intersection" -> "intersect"
        "xor", "exclude" -> "xor"
        else -> ""
    }

/**
 * Wave 3B: computes the effective column count for a StackGroup grid/auto-fit layout.
 * When [autoFitMinDp] > 0, fits as many columns of at least [autoFitMinDp] dp as possible.
 * Otherwise uses [columns] clamped to 1..12. Pure JVM.
 */
/**
 * Computes `[tx1, ty1, sx, sy, tx2, ty2]` for a `Matrix` sequence:
 * `setTranslate(tx1, ty1); postScale(sx, sy); postTranslate(tx2, ty2)` so path bounds normalize
 * to `(0, 0)` BEFORE scaling into `rect`. Pure JVM. Returns null for degenerate point bounds.
 */
internal fun computeTextOnPathTransform(
    boundsLeft: Float,
    boundsTop: Float,
    boundsW: Float,
    boundsH: Float,
    rectLeft: Float,
    rectTop: Float,
    rectW: Float,
    rectH: Float,
): FloatArray? {
    if (!boundsLeft.isFinite() || !boundsTop.isFinite() || !boundsW.isFinite() || !boundsH.isFinite()) return null
    if (boundsW <= 0f && boundsH <= 0f) return null
    val sx = if (boundsW > 0.001f) rectW / boundsW else 1f
    val sy = if (boundsH > 0.001f) rectH / boundsH else 1f
    // A zero-height (horizontal) path keeps scale 1 and centres vertically in the rect.
    val ty = if (boundsH > 0.001f) rectTop else rectTop + rectH * 0.5f
    return floatArrayOf(-boundsLeft, -boundsTop, sx, sy, rectLeft, ty)
}

/**
 * Horizontal translation keeping `CENTER` / `RIGHT`-aligned text anchored inside [rectWidth]
 * when `StaticLayout` uses a wider non-wrapping layout width (e.g. `10_000px` for `nowrap`/`pre`).
 * Pure JVM.
 */
internal fun nowrapAlignOffsetX(rectWidth: Float, layoutWidth: Float, align: TextAlignMode): Float {
    val extra = layoutWidth - rectWidth
    if (!extra.isFinite() || extra <= 0.5f) return 0f
    return when (align) {
        TextAlignMode.LEFT -> 0f
        TextAlignMode.CENTER -> -extra * 0.5f
        TextAlignMode.RIGHT -> -extra
    }
}

internal fun computeAutoFitColumns(availW: Float, minColW: Float, gap: Float, columns: Int, autoFitMinDp: Float, dp: Float): Int {
    if (autoFitMinDp.isFinite() && autoFitMinDp > 0f && availW.isFinite() && dp.isFinite() && dp > 0f) {
        val safeGap = if (gap.isFinite()) gap.coerceAtLeast(0f) else 0f
        val minColPx = autoFitMinDp * dp
        val denom = minColPx + safeGap
        if (!denom.isFinite() || denom <= 0f) return 1
        val effective = kotlin.math.floor((availW + safeGap) / denom).toInt()
        return effective.coerceIn(1, 12)
    }
    return columns.coerceIn(1, 12)
}

/**
 * Wave 3B: resolves a layer's final size applying min/max constraints and aspect ratio.
 * [w] and [h] are the initially resolved dimensions in px. Pass 0 for a wrap-content dimension.
 * Min/max values are in dp and multiplied by [dp] internally when > 0.
 * When [aspectRatio] > 0 and exactly one dimension is wrap-content (0), the other is derived.
 * When both are explicit, the size is clamped within the box preserving aspect ratio.
 * Pure JVM.
 */
internal fun resolveConstrainedSize(
    w: Float,
    h: Float,
    minWidthDp: Float,
    maxWidthDp: Float,
    minHeightDp: Float,
    maxHeightDp: Float,
    aspectRatio: Float,
    dp: Float,
): Pair<Float, Float> {
    val safeDp = if (dp.isFinite() && dp > 0f) dp else 1f
    val minW = if (minWidthDp.isFinite() && minWidthDp > 0f) minWidthDp * safeDp else 1f
    val maxW = if (maxWidthDp.isFinite() && maxWidthDp > 0f) maxWidthDp * safeDp else Float.POSITIVE_INFINITY
    val minH = if (minHeightDp.isFinite() && minHeightDp > 0f) minHeightDp * safeDp else 1f
    val maxH = if (maxHeightDp.isFinite() && maxHeightDp > 0f) maxHeightDp * safeDp else Float.POSITIVE_INFINITY
    val safeAr = if (aspectRatio.isFinite() && aspectRatio > 0f) aspectRatio else 0f
    val wWrap = !w.isFinite() || w <= 0f
    val hWrap = !h.isFinite() || h <= 0f

    var rw = if (wWrap) 0f else w
    var rh = if (hWrap) 0f else h

    // Derive missing dimension from aspect ratio
    if (safeAr > 0f) {
        if (wWrap && !hWrap) {
            rw = rh * safeAr
        } else if (!wWrap && hWrap) {
            rh = rw / safeAr
        }
    }

    // Apply min/max clamps
    if (!wWrap || rw > 0f) rw = rw.coerceIn(minW, maxW.coerceAtLeast(minW))
    if (!hWrap || rh > 0f) rh = rh.coerceIn(minH, maxH.coerceAtLeast(minH))

    // Both explicit + aspect ratio: clamp within box preserving ratio
    if (safeAr > 0f && !wWrap && !hWrap) {
        val targetH = rw / safeAr
        rh = targetH.coerceIn(minH, maxH.coerceAtLeast(minH))
        rw = (rh * safeAr).coerceIn(minW, maxW.coerceAtLeast(minW))
        // If width clamp changed, re-derive height
        val finalH = rw / safeAr
        rh = finalH.coerceIn(minH, maxH.coerceAtLeast(minH))
    }

    return rw.coerceAtLeast(1f) to rh.coerceAtLeast(1f)
}

/**
 * Wave 3B: filters and sorts repeat items. Filtering evaluates [filterExpr] against each item's
 * context. Sorting compares numerically when both values parse as Double, else case-insensitive
 * string comparison. The [limit] is applied LAST — after filtering and sorting — so a high-ranked
 * item past the raw limit index still surfaces into the top [limit]. Pure JVM — the caller
 * provides the per-item formula context evaluator.
 */
internal fun sortAndFilterRepeatItems(
    items: List<Map<String, String>>,
    filterExpr: String,
    sortBy: String,
    sortDir: String,
    itemVar: String,
    baseCtx: dev.vulcanlauncher.alloy.formula.FormulaContext,
    evalBool: (String, dev.vulcanlauncher.alloy.formula.FormulaContext) -> Boolean,
    buildItemCtx: (dev.vulcanlauncher.alloy.formula.FormulaContext, String, Int, Map<String, String>) -> dev.vulcanlauncher.alloy.formula.FormulaContext,
    limit: Int = Int.MAX_VALUE,
): List<Map<String, String>> {
    var result = items
    // Filter
    if (filterExpr.isNotBlank()) {
        result = result.filterIndexed { idx, item ->
            val itemCtx = buildItemCtx(baseCtx, itemVar, idx, item)
            evalBool(filterExpr, itemCtx)
        }
    }
    // Sort
    if (sortBy.isNotBlank() && result.size > 1) {
        val desc = sortDir.equals("desc", ignoreCase = true)
        val key = sortBy.trim()
        result = result.sortedWith { a, b ->
            val va = a[key] ?: ""
            val vb = b[key] ?: ""
            val na = va.toDoubleOrNull()
            val nb = vb.toDoubleOrNull()
            val cmp = if (na != null && nb != null) {
                na.compareTo(nb)
            } else {
            va.compareTo(vb, ignoreCase = true)
            }
            if (desc) -cmp else cmp
        }
    }
    // Limit last: only now, after filtering and sorting, is the list truncated.
    return result.take(limit.coerceAtLeast(0))
}

/**
 * Wave 3B: computes proportional sweep angles (in degrees) for pie/donut chart slices.
 * Only positive values contribute. Returns a list of sweeps summing to 360 (or 0 if no positive values).
 * Pure JVM.
 */
internal fun computePieSliceSweeps(values: List<Float>): List<Float> {
    val positive = values.map { if (it > 0f && it.isFinite()) it else 0f }
    val total = positive.sum()
    if (total <= 0f) return List(values.size) { 0f }
    return positive.map { (it / total) * 360f }
}

/**
 * Wave 3B: computes radar chart vertex positions for [values] scaled against [maxVal].
 * Returns a flat array [x0, y0, x1, y1, ...] of N vertices around the circle centered at ([cx], [cy]).
 * Pure JVM.
 */
internal fun computeRadarVertices(values: List<Float>, maxVal: Float, cx: Float, cy: Float, radius: Float): FloatArray {
    val n = values.size
    if (n < 3) return FloatArray(0)
    val safeMax = if (maxVal > 0f && maxVal.isFinite()) maxVal else 1f
    val out = FloatArray(n * 2)
    for (i in 0 until n) {
        val angle = -PI / 2.0 + (2.0 * PI * i / n)
        val frac = (values[i] / safeMax).coerceIn(0f, 1f)
        out[i * 2] = cx + (cos(angle) * radius * frac).toFloat()
        out[i * 2 + 1] = cy + (sin(angle) * radius * frac).toFloat()
    }
    return out
}

/** One wrapped line of a StackGroup `wrap=true` layout, with its finalized extents. Pure JVM. */
internal data class WrapLineInfo(
    val startIndex: Int,
    val count: Int,
    val mainSizes: List<Float>,
    val crossSizes: List<Float>,
    /** Sum of member main sizes plus inter-item gaps — never a leading gap on a wrapped line. */
    val lineMainSize: Float,
    /** True maximum cross size across the line's members (finalized before positioning). */
    val lineCrossSize: Float,
)

/**
 * Groups child sizes into wrap lines for a StackGroup with `wrap=true` (two-pass wrap layout).
 * [sizes] are (mainAxisSize, crossAxisSize) per child in traversal order, [availMain] the available
 * main-axis px, and [gap] the inter-item gap added ONLY between items of the same line — never
 * before the first item of a wrapped line. An item wider than [availMain] gets its own line.
 * Both measureStackPx and drawStackGroup consume these lines so measurement and placement agree.
 * Pure JVM.
 */
internal fun groupWrapLines(sizes: List<Pair<Float, Float>>, availMain: Float, gap: Float): List<WrapLineInfo> {
    val lines = ArrayList<WrapLineInfo>()
    var start = 0
    var mains = ArrayList<Float>()
    var crosses = ArrayList<Float>()
    var lineMain = 0f
    var lineCross = 0f
    fun flush() {
        if (mains.isNotEmpty()) {
            lines += WrapLineInfo(start, mains.size, mains, crosses, lineMain, lineCross)
            mains = ArrayList()
            crosses = ArrayList()
        }
    }
    for ((i, s) in sizes.withIndex()) {
        val main = s.first
        val cross = s.second
        if (mains.isNotEmpty() && lineMain + gap + main > availMain) {
            flush()
            start = i
            lineMain = 0f
            lineCross = 0f
        }
        lineMain = if (mains.isEmpty()) main else lineMain + gap + main
        if (cross > lineCross) lineCross = cross
        mains += main
        crosses += cross
    }
    flush()
    return lines
}
