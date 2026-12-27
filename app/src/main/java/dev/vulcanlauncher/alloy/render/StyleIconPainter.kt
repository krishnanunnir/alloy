package dev.vulcanlauncher.alloy.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.vulcanlauncher.alloy.model.IconStyle
import dev.vulcanlauncher.alloy.model.PixelRole
import dev.vulcanlauncher.alloy.model.StyleBounds
import dev.vulcanlauncher.alloy.model.StyleColor
import dev.vulcanlauncher.alloy.model.StyleFilterPlan
import dev.vulcanlauncher.alloy.model.StyleFilters
import dev.vulcanlauncher.alloy.model.StyleGlyph
import dev.vulcanlauncher.alloy.model.StyleKind
import dev.vulcanlauncher.alloy.model.StyleLayer
import dev.vulcanlauncher.alloy.model.StylePaint
import dev.vulcanlauncher.alloy.model.StyleShape
import dev.vulcanlauncher.alloy.model.StyleStep
import dev.vulcanlauncher.alloy.model.analyseGlyph
import dev.vulcanlauncher.alloy.model.pixelCells
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject

/**
 * Draws a `vstyle-1` icon style (docs/ICON-STYLES.md) on a canvas already scaled to the 108 grid, matching
 * `src/engine/icon-style.ts` as software Chrome draws it. Filters, blurs and shadows run on the CPU over their region
 * (cropped to what can reach the visible clip) through [StyleFilterPlan].
 */
internal class StyleIconPainter(
    private val style: IconStyle,
    private val glyphJson: JSONObject,
    private val glyph: ThemeRenderer.Glyph,
    accent: Int,
    private val radius: Float,
    private val weight: Float,
    private val cache: StyleSurfaceCache? = StyleSurfaceCache.shared,
    private val styleKey: String? = null,
    private val renderSize: Int = 0,
    private val cancelCheck: (() -> Unit)? = null,
) {
    private val table = style.palette(accent)
    private val paint = Paint()
    /** While drawing an erase layer: every paint is opaque black, as in the web's mask. */
    private var black = false
    private val model by lazy { StyleGlyph.from(glyphJson) }
    private val parts by lazy { analyseGlyph(model) }
    private val bounds by lazy { StyleBounds(model, radius.toDouble(), weight.toDouble()) }

    /** Every piece of the glyph as its own shape, in [parts] order. */
    private val pieces by lazy {
        val shapes = glyphJson.getJSONArray("shapes")
        val list = JSONArray()
        for (p in parts) list.put(JSONObject(shapes.getJSONObject(p.shape).toString()).apply { if (p.d != null) getJSONObject("attrs").put("d", p.d) })
        ThemeRenderer.parseGlyph(JSONObject().put("size", glyphJson.getDouble("size")).put("shapes", list))
    }

    fun draw(c: Canvas) {
        val prefixEnd = style.layers.indexOfFirst(::isDynamic).let { if (it < 0) style.layers.size else it }
        val start = if (cache != null && styleKey != null && renderSize > 0 && prefixEnd > 0) {
            drawCachedPrefix(c, prefixEnd)
            prefixEnd
        } else 0
        for (i in start until style.layers.size) {
            cancelCheck?.invoke()
            layer(c, style.layers[i])
        }
    }

    private fun drawCachedPrefix(c: Canvas, prefixEnd: Int) {
        val colors = ArrayList<Int>()
        val usesRadius = booleanArrayOf(false)
        for (i in 0 until prefixEnd) collectDeps(style.layers[i], colors, usesRadius)
        val key = buildString {
            append("pfx|").append(ThemeRenderer.RENDERER_REV).append('|').append(renderSize).append('|').append(styleKey)
            append('|').append(prefixEnd).append('|').append(if (usesRadius[0]) radius.toBits() else 0)
            for (rgb in colors) append('|').append(rgb)
        }
        val bmp = cache!!.getBitmap(key) ?: Bitmap.createBitmap(renderSize, renderSize, Bitmap.Config.ARGB_8888).also { off ->
            try {
                val offCanvas = Canvas(off)
                offCanvas.scale(renderSize / 108f, renderSize / 108f)
                for (i in 0 until prefixEnd) {
                    cancelCheck?.invoke()
                    layer(offCanvas, style.layers[i])
                }
                cache.putBitmap(key, off)
            } catch (e: Throwable) {
                off.recycle()
                throw e
            }
        }
        c.save()
        c.setMatrix(Matrix())
        c.drawBitmap(bmp, 0f, 0f, null)
        c.restore()
    }

    private fun isDynamic(l: StyleLayer): Boolean {
        if (l.mask != null && isDynamic(l.mask)) return true
        return when (val k = l.kind) {
            is StyleKind.Glyph, is StyleKind.Pixel -> true
            is StyleKind.Shape -> false
            is StyleKind.Group -> k.layers.any(::isDynamic)
        }
    }

    private fun collectDeps(l: StyleLayer, colors: MutableList<Int>, usesRadius: BooleanArray) {
        l.clip?.let { if (it is StyleShape.Rect && it.rxMul != 0.0) usesRadius[0] = true }
        l.shadow?.let { colors += rgbOf(it.color) }
        l.filter?.forEach { step ->
            when (step) {
                is StyleStep.Light -> colors += rgbOf(step.color)
                is StyleStep.Flood -> colors += rgbOf(step.color)
                else -> Unit
            }
        }
        l.mask?.let { collectDeps(it, colors, usesRadius) }
        when (val k = l.kind) {
            is StyleKind.Shape -> {
                if (k.shape is StyleShape.Rect && k.shape.rxMul != 0.0) usesRadius[0] = true
                k.fill?.let { collectPaintColors(it, colors) }
                k.stroke?.let { collectPaintColors(it, colors) }
            }
            is StyleKind.Group -> k.layers.forEach { collectDeps(it, colors, usesRadius) }
            is StyleKind.Glyph, is StyleKind.Pixel -> Unit
        }
    }

    private fun collectPaintColors(p: StylePaint, colors: MutableList<Int>) {
        when (p) {
            is StylePaint.Solid -> colors += rgbOf(p.color)
            is StylePaint.Gradient -> p.stops.forEach { colors += rgbOf(it.color) }
            is StylePaint.Pattern -> colors += rgbOf(p.color)
        }
    }

    private fun rgbOf(c: StyleColor) = IconStyle.eval(c, table)

    // ---------- layers and effects ----------

    // Order inside a layer, as the web's markup: content (with group cuts) -> dx/dy -> filter, blur or shadow -> clip -> mask -> opacity, all inside its turn.
    private fun layer(c: Canvas, l: StyleLayer) {
        val count = c.save()
        // Restore, not reset: an eraser layer calls this with black = true, and the flag must
        // survive the call so the group's next eraser cuts in black too.
        val prevBlack = black
        try {
            if (l.turn != 0.0) c.rotate(l.turn.toFloat(), 54f, 54f)
            l.clip?.let { c.clipPath(shapePath(it)) }
            if (l.opacity < 1) c.saveLayerAlpha(null, ThemeRenderer.jsRound(l.opacity * 255).toInt())
            if (l.mask != null) c.saveLayer(null, null)
            if (l.filter != null || l.blur > 0 || l.shadow != null) effect(c, l) else content(c, l)
            l.mask?.let { m ->
                // shortcut: the web's mask window is -64..172; mask content beyond it is not cut here (no style draws that far out).
                c.saveLayer(null, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
                layer(c, m)
                c.restore()
                c.restore()
            }
        } finally {
            black = prevBlack
            c.restoreToCount(count)
        }
    }

    private fun content(c: Canvas, l: StyleLayer) {
        val count = c.save()
        val prevBlack = black
        try {
            c.translate(l.dx.toFloat(), l.dy.toFloat())
            when (val k = l.kind) {
                is StyleKind.Shape -> shapeLayer(c, k)
                is StyleKind.Glyph -> glyphLayer(c, k)
                is StyleKind.Pixel -> pixelLayer(c, k)
                is StyleKind.Group -> {
                    val (erasers, rest) = k.layers.partition { it.erase }
                    if (erasers.isEmpty()) {
                        rest.forEach { layer(c, it) }
                    } else {
                        // Erase layers cut through the group's other layers only, wherever they sit in the list.
                        c.saveLayer(null, null)
                        rest.forEach { layer(c, it) }
                        val cut = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
                        // Every eraser cuts in opaque black; layer()/content() restore the flag after
                        // each eraser, so erasers #2..n keep black = true as well.
                        black = true
                        try {
                            for (e in erasers) {
                                c.saveLayer(null, cut)
                                layer(c, e)
                                c.restore()
                            }
                        } finally {
                            black = prevBlack
                        }
                        c.restore()
                    }
                }
            }
        } finally {
            black = prevBlack
            c.restoreToCount(count)
        }
    }

    /**
     * Draws [l]'s content through its filter (or its old blur or shadow, as the same graph). Like Skia, the filter runs
     * on device pixels when the canvas is only scaled and moved, and otherwise on a grid aligned to the layer's own
     * origin at the same scale, drawn back with bilinear sampling.
     */
    private fun effect(c: Canvas, l: StyleLayer) {
        val r = bounds.region(l) ?: return
        val steps = l.filter ?: legacy(l)
        @Suppress("DEPRECATION") val m = c.matrix
        val v = FloatArray(9).also(m::getValues)
        val ppu = sqrt(abs(v[Matrix.MSCALE_X] * v[Matrix.MSCALE_Y] - v[Matrix.MSKEW_X] * v[Matrix.MSKEW_Y]))
        if (!ppu.isFinite() || ppu <= 0f) return
        val device = v[Matrix.MSKEW_X] == 0f && v[Matrix.MSKEW_Y] == 0f && v[Matrix.MSCALE_X] > 0 && v[Matrix.MSCALE_Y] > 0
        val toLayer = if (device) m else Matrix().apply { setScale(ppu, ppu) }
        val area = RectF(r[0].toFloat(), r[1].toFloat(), (r[0] + r[2]).toFloat(), (r[1] + r[3]).toFloat()).also(toLayer::mapRect)
        // Only pixels that can reach the visible clip matter.
        val seen = RectF(c.clipBounds).also(toLayer::mapRect)
        val reach = (reach(steps) * ppu + 2).toFloat()
        seen.inset(-reach, -reach)
        if (!area.intersect(seen)) return
        val x0 = floor(area.left).toInt()
        val y0 = floor(area.top).toInt()
        val w = ceil(area.right).toInt() - x0
        val h = ceil(area.bottom).toInt() - y0
        if (w <= 0 || h <= 0 || w > 4096 || h > 4096) return
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        try {
            content(Canvas(bmp).apply { translate(-x0.toFloat(), -y0.toFloat()); concat(toLayer) }, l)
            val bytes = ByteArray(bmp.byteCount)
            val buf = ByteBuffer.wrap(bytes)
            bmp.copyPixelsToBuffer(buf)
            val src = FloatArray(bytes.size) { (bytes[it].toInt() and 255) * (1f / 255f) }
            val tx = if (device) v[Matrix.MTRANS_X] else 0f
            val ty = if (device) v[Matrix.MTRANS_Y] else 0f
            val f = StyleFilters(w, h, ppu.toDouble(), x0 + 0.5 + 0.5 * ppu - tx, y0 + 0.5 + 0.5 * ppu - ty)
            val out = StyleFilterPlan.run(steps, f, src, l.linear, ::rgbOf, cache, cancelCheck)
            for (i in out.indices) bytes[i] = (out[i].coerceIn(0f, 1f) * 255f + .5f).toInt().toByte()
            buf.rewind()
            bmp.copyPixelsFromBuffer(buf)
            val save = c.save()
            try {
                c.concat(Matrix().also(toLayer::invert))
                c.drawBitmap(bmp, x0.toFloat(), y0.toFloat(), Paint().apply { isFilterBitmap = !device })
            } finally {
                c.restoreToCount(save)
            }
        } finally {
            // CancellationException must never leak the scratch bitmap (up to 4096*4096*4 = 67 MB).
            bmp.recycle()
        }
    }

    /** The old `blur` and `shadow` keys as filter graphs (feGaussianBlur; feDropShadow is the source over its tinted, blurred, moved alpha). */
    private fun legacy(l: StyleLayer): List<StyleStep> {
        val s = l.shadow ?: return listOf(StyleStep.Blur(StyleStep.S, l.blur))
        return listOf(
            StyleStep.Blur(StyleStep.A, s.blur), StyleStep.Flood(s.color, s.opacity), StyleStep.Comp(1, 0, "in"),
            StyleStep.Offset(2, s.dx, s.dy), StyleStep.Comp(StyleStep.S, 3, "over"),
        )
    }

    /** How far (in units) a pixel's value can travel through [steps]. */
    private fun reach(steps: List<StyleStep>): Double = steps.sumOf { t ->
        when (t) {
            is StyleStep.Blur -> 3 * t.sd
            is StyleStep.Offset -> max(abs(t.dx), abs(t.dy))
            is StyleStep.Warp -> abs(t.scale) / 2
            is StyleStep.Light -> 1.0
            else -> 0.0
        }
    }

    // ---------- paint ----------

    /** Sets [paint] for [p]; false when there is nothing to draw (a box gradient on an empty box). */
    private fun use(p: StylePaint, box: RectF?, local: Matrix? = null, ppu: Float = 1f): Boolean {
        paint.reset()
        paint.isAntiAlias = true
        if (black) {
            paint.color = 0xff000000.toInt()
            return true
        }
        when (p) {
            is StylePaint.Solid -> paint.color = rgbOf(p.color)
            is StylePaint.Gradient -> {
                val colors = IntArray(p.stops.size) { i ->
                    val s = p.stops[i]
                    (ThemeRenderer.jsRound(s.opacity * 255).toInt() shl 24) or (rgbOf(s.color) and 0xffffff)
                }
                val g = p.geom.map { it.toFloat() }
                if (p.radial && g[2] == 0f) {
                    paint.color = colors.last() // SVG: a zero radius paints the last stop
                    return true
                }
                val m = Matrix()
                if (!p.user) {
                    if (box == null || box.width() <= 0f || box.height() <= 0f) return false
                    m.setScale(box.width(), box.height())
                    m.postTranslate(box.left, box.top)
                }
                local?.let { m.postConcat(it) }
                val pos = FloatArray(p.stops.size) { p.stops[it].offset.toFloat() }
                val shader = if (p.radial) RadialGradient(g[0], g[1], g[2], colors, pos, android.graphics.Shader.TileMode.CLAMP)
                    else LinearGradient(g[0], g[1], g[2], g[3], colors, pos, android.graphics.Shader.TileMode.CLAMP)
                shader.setLocalMatrix(m)
                paint.shader = shader
            }
            is StylePaint.Pattern -> {
                // One tile drawn at device resolution, repeated bilinearly over the exact period, as Chrome's pattern shader does.
                val side = ceil(p.pitch * ppu).toInt().coerceIn(1, 256)
                val k = side / p.pitch.toFloat()
                val rgb = rgbOf(p.color)
                val tileKey = "pat|${p.bar}|${p.pitch.toBits()}|${p.extent.toBits()}|$rgb|${p.opacity.toBits()}|$side"
                val tile = cache?.getBitmap(tileKey) ?: Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also { off ->
                    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = rgb
                        alpha = ThemeRenderer.jsRound(p.opacity * 255).toInt()
                    }
                    Canvas(off).apply {
                        scale(k, k)
                        if (p.bar) drawRect(0f, 0f, p.extent.toFloat(), p.pitch.toFloat(), ink)
                        else drawCircle(p.pitch.toFloat() / 2, p.pitch.toFloat() / 2, p.extent.toFloat(), ink)
                    }
                    cache?.putBitmap(tileKey, off)
                }
                paint.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                    setLocalMatrix(Matrix().apply {
                        setScale(1 / k, 1 / k)
                        postRotate(p.angle.toFloat())
                        postTranslate(p.x.toFloat(), p.y.toFloat())
                    })
                }
                paint.isFilterBitmap = true
            }
        }
        return true
    }

    /** [s] as a path; an ellipse's rotation is left to the caller when [rotate] is false. */
    private fun shapePath(s: StyleShape, rotate: Boolean = true): Path = when (s) {
        is StyleShape.Rect -> Path().apply {
            val x = s.x.toFloat()
            val y = s.y.toFloat()
            val w = s.w.toFloat()
            val h = s.h.toFloat()
            val rx = min(max(0.0, radius * s.rxMul + s.rxAdd).toFloat(), min(w / 2, h / 2))
            if (rx <= 0f) {
                addRect(x, y, x + w, y + h, Path.Direction.CW)
            } else {
                // SVG <rect> path starts at (x + rx, y) clockwise; matching this aligns dashed borders with Chrome.
                val d = rx * 2f
                moveTo(x + rx, y)
                lineTo(x + w - rx, y)
                arcTo(x + w - d, y, x + w, y + d, -90f, 90f, false)
                lineTo(x + w, y + h - rx)
                arcTo(x + w - d, y + h - d, x + w, y + h, 0f, 90f, false)
                lineTo(x + rx, y + h)
                arcTo(x, y + h - d, x + d, y + h, 90f, 90f, false)
                lineTo(x, y + rx)
                arcTo(x, y, x + d, y + d, 180f, 90f, false)
                close()
            }
        }
        is StyleShape.Circle -> Path().apply { addCircle(s.cx.toFloat(), s.cy.toFloat(), s.r.toFloat(), Path.Direction.CW) }
        is StyleShape.Ellipse -> Path().apply {
            addOval((s.cx - s.rx).toFloat(), (s.cy - s.ry).toFloat(), (s.cx + s.rx).toFloat(), (s.cy + s.ry).toFloat(), Path.Direction.CW)
            if (rotate && s.rotate != 0.0) transform(Matrix().apply { setRotate(s.rotate.toFloat(), s.cx.toFloat(), s.cy.toFloat()) })
        }
        is StyleShape.Path -> ThemeRenderer.svgPath(s.d)
    }

    private fun shapeLayer(c: Canvas, k: StyleKind.Shape) {
        // A rotated ellipse turns its box gradient with it, as SVG's transform attribute does.
        val turn = (k.shape as? StyleShape.Ellipse)?.takeIf { it.rotate != 0.0 }
        turn?.let { c.save(); c.rotate(it.rotate.toFloat(), it.cx.toFloat(), it.cy.toFloat()) }
        val path = shapePath(k.shape, rotate = false)
        val box = RectF().also { path.computeBounds(it, true) }
        @Suppress("DEPRECATION") val ppu = c.matrix.let { m -> FloatArray(9).also(m::getValues) }.let { v ->
            sqrt(abs(v[Matrix.MSCALE_X] * v[Matrix.MSCALE_Y] - v[Matrix.MSKEW_X] * v[Matrix.MSKEW_Y]))
        }
        if (k.fill != null && use(k.fill, box, ppu = ppu)) c.drawPath(path, paint)
        if (k.stroke != null && k.width > 0 && use(k.stroke, box, ppu = ppu)) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = k.width.toFloat()
            paint.strokeCap = if (k.roundCap) Paint.Cap.ROUND else Paint.Cap.BUTT
            paint.strokeJoin = Paint.Join.MITER
            paint.strokeMiter = 4f
            k.dash?.let { d -> paint.pathEffect = DashPathEffect((if (d.size % 2 == 1) d + d else d).map { it.toFloat() }.toFloatArray(), 0f) }
            c.drawPath(path, paint)
        }
        if (turn != null) c.restore()
    }

    // ---------- glyph ----------

    private fun glyphLayer(c: Canvas, g: StyleKind.Glyph) {
        val s = g.scale.toFloat()
        val unit = 24f / glyph.size
        val base = Matrix().apply {
            setTranslate(54 - 12 * s, 54 - 12 * s)
            preScale(s, s)
            preScale(unit, unit)
        }
        // (shape, closed)
        val items = if (!g.blob && g.parts == "all") {
            glyph.shapes.map { it to true }
        } else {
            parts.indices.filter { g.parts == "all" || parts[it].inner == (g.parts == "inner") }.map { pieces.shapes[it] to parts[it].closed }
        }
        val (mul, add, extra) = g.width
        // As icon-style.ts: the first stroked shape's width, 1 when none; 0.75 only if that comes out 0.
        val k = ((glyph.shapes.firstOrNull { it.stroke }?.width ?: 1f) * 12 / glyph.size).takeIf { it != 0f } ?: .75f
        val weightArg = (weight * mul + add + if (extra != 0.0) extra / k else 0.0).toFloat()
        val outline = (weight * mul + add).toFloat() / unit
        c.save()
        c.concat(base)
        items.forEachIndexed { index, (sh, closed) ->
            // With split, the first shape drawn is the body and the rest are detail.
            val p = if (g.split && index > 0) g.detail ?: g.color else g.color
            val local = Matrix(base).apply { sh.matrix?.let { preConcat(it) } }.let { m -> Matrix().also { m.invert(it) } }
            c.save()
            sh.matrix?.let(c::concat)
            val round = g.blob || g.round
            val fat = g.blob || g.outline // vectorMark's outline: filled and stroked at one width
            val width = if (fat) outline else sh.width * weightArg / 2
            val doFill = if (g.blob) closed else g.outline || sh.fill
            val doStroke = (fat || sh.stroke) && width > 0
            fun stroke() {
                if (!use(p, null, local)) return
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = width
                paint.strokeCap = if (round && !sh.ownCap) Paint.Cap.ROUND else sh.cap
                paint.strokeJoin = if (round && !sh.ownJoin) Paint.Join.ROUND else sh.join
                paint.strokeMiter = sh.miter
                paint.pathEffect = sh.dash
                c.drawPath(sh.path, paint)
            }
            if (sh.strokeFirst && doStroke) stroke()
            if (doFill && use(p, null, local)) c.drawPath(sh.path, paint)
            if (!sh.strokeFirst && doStroke) stroke()
            c.restore()
        }
        c.restore()
    }

    // ---------- pixel ----------

    private fun pixelLayer(c: Canvas, k: StyleKind.Pixel) {
        val colors = mapOf(
            PixelRole.BASE to k.base, PixelRole.EDGE to k.edge, PixelRole.HI to k.hi, PixelRole.SHADE to k.shade,
            PixelRole.SPARK to k.spark, PixelRole.MARK to k.mark, PixelRole.MARK_SHADE to k.markShade, PixelRole.OUTLINE to k.outline,
        ).mapValues { rgbOf(it.value) }
        val cells = pixelCells(k, model, radius.toDouble(), weight.toDouble())
        paint.reset()
        paint.isAntiAlias = false
        cells.forEachIndexed { j, row ->
            var i = 0
            while (i < row.size) {
                var e = i
                while (e < row.size && row[e] == row[i]) e++
                colors[row[i]]?.let {
                    paint.color = it
                    c.drawRect(i * 3f, j * 3f, e * 3f, j * 3f + 3f, paint)
                }
                i = e
            }
        }
    }
}
