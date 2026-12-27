package dev.vulcanlauncher.alloy.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.IconStyle
import dev.vulcanlauncher.alloy.model.SvgOp
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.parseSvgPathOps
import java.io.File
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject

/**
 * Native, deterministic Alloy theme art. Ports `src/engine/wallpapers.ts` (scenes) and
 * `src/engine/icons.ts` + `vector-glyph.ts` (seven icon finishes) to Canvas; same seed and
 * palette give the same geometry as the web. Every function does disk or CPU work: call off main.
 */
object ThemeRenderer {
    private const val GLYPHS = "icons/glyphs.json"
    private const val MAPPINGS = "icons/mappings.json"
    private const val MAX_WALL_PX = 8192
    private const val MAX_ICON_PX = 1024
    const val STYLE_PX = 216
    const val RENDERER_REV = 1
    private val MAPPING_GROUPS = listOf("components", "calendars")
    private val stylePlans = LruCache<String, IconStyle>(16)

    @Volatile private var glyphIndex: JsonOffsetIndex? = null
    @Volatile private var mappingIndex: JsonOffsetIndex? = null

    fun parseStyle(json: String): IconStyle? =
        stylePlans.get(json) ?: IconStyle.parse(json)?.also { stylePlans.put(json, it) }

    fun clearCaches() {
        stylePlans.evictAll()
        StyleSurfaceCache.shared.clear()
    }

    // ---------- public API ----------

    fun wallpaper(t: AlloyTheme, width: Int, height: Int): Bitmap {
        require(width in 1..MAX_WALL_PX && height in 1..MAX_WALL_PX) { "Wallpaper size out of range" }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            // shortcut: ratios outside the web's 16:9..20:9 range are clamped and center-cropped (cover).
            val ratio = (height.toDouble() / width).coerceIn(16.0 / 9, 20.0 / 9)
            val h = jsRound(360 * ratio).toInt()
            val s = max(width / 360f, height / h.toFloat())
            canvas.translate((width - 360 * s) / 2, (height - h * s) / 2)
            canvas.scale(s, s)
            val colors = (ThemeCodec.palettes[t.wallPalette ?: t.palette] ?: ThemeCodec.palettes.getValue("Dusk")).map(::rgb)
            Scene(canvas, colors, h, jsRound(h * t.horizon.coerceIn(38, 66) / 100.0).toInt(), t.seed.coerceIn(0, 999999))
                .draw(t.wall.coerceIn(0, 2))
            return bitmap
        } catch (e: Throwable) {
            // Never leak up to 8192*8192*4 = 268 MB if scene drawing throws.
            bitmap.recycle()
            throw e
        }
    }

    /** Themed icon for glyph [id], or null when the pack has no usable glyph by that id. */
    fun icon(
        context: Context,
        t: AlloyTheme,
        id: String,
        size: Int,
        useCache: Boolean = true,
        cancelCheck: (() -> Unit)? = null,
    ): Bitmap? {
        require(size in 1..MAX_ICON_PX) { "Icon size out of range" }
        cancelCheck?.invoke()
        val json = glyphs(context).get(0, id) as? JSONObject ?: return null
        val glyph = runCatching { parseGlyph(json) }.getOrNull() ?: return null
        val o = t.overrides[id]
        // A style from a look draws every icon that has no finish of its own.
        val styleJson = t.iconStyle?.takeIf { o?.finish == null }
        val style = styleJson?.let(::parseStyle)
        // Styles draw at most 216 px and are resized once above it: their textures and scratch memory stay bounded.
        if (style != null && size > STYLE_PX) return icon(context, t, id, STYLE_PX, useCache, cancelCheck)?.let { small ->
            Bitmap.createScaledBitmap(small, size, size, true).also { if (it !== small) small.recycle() }
        }
        val finish = (o?.finish ?: t.finish).takeIf { it in ThemeCodec.finishes } ?: "porcelain"
        val radius = (o?.radius ?: t.iconsRadius).coerceIn(0, 50).toFloat()
        val weight = (o?.weight ?: t.iconsWeight).coerceIn(10, 30) / 10f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(size / 108f, size / 108f)
        val accent = rgb(ThemeCodec.iconColor(t, id))
        if (style == null) {
            try {
                IconPainter(canvas, glyph, radius, weight).draw(finish, accent, species(id))
            } catch (e: Throwable) {
                bitmap.recycle()
                throw e
            }
        } else {
            val cache = if (useCache) StyleSurfaceCache.shared else null
            try {
                StyleIconPainter(style, json, glyph, accent, radius, weight, cache, styleJson, size, cancelCheck).draw(canvas)
            } catch (e: CancellationException) {
                bitmap.recycle()
                throw e
            } catch (_: Throwable) {
                bitmap.recycle()
                return null
            }
        }
        return bitmap
    }

    fun glyphIds(context: Context): List<String> = glyphs(context).keys(0, 1, listOf(null))

    /** Glyph ids for a launcher component, mirroring `lookupIcons` (calendars use today's date). */
    fun matches(context: Context, pkg: String, activity: String): List<String> {
        val key = pkg + "/" + (if (activity.startsWith(".")) pkg else "") + activity
        val index = mappings(context)
        (index.get(1, key) as? String)?.let { return listOf(it + LocalDate.now().dayOfMonth) }
        val ids = index.get(0, key) as? JSONArray ?: return emptyList()
        return List(ids.length()) { ids.getString(it) }
    }

    // ---------- pack access ----------

    private fun glyphs(context: Context) = glyphIndex ?: synchronized(this) {
        glyphIndex ?: openIndex(context, GLYPHS, 1, listOf(null)).also { glyphIndex = it }
    }

    private fun mappings(context: Context) = mappingIndex ?: synchronized(this) {
        mappingIndex ?: openIndex(context, MAPPINGS, 2, MAPPING_GROUPS).also { mappingIndex = it }
    }

    // Re-copied once per process so an app update never serves a stale pack.
    private fun openIndex(context: Context, asset: String, depth: Int, groups: List<String?>): JsonOffsetIndex {
        val app = context.applicationContext ?: context
        return app.assets.open(asset).use {
            JsonOffsetIndex.build(it, File(app.noBackupFilesDir, "theme-pack/" + asset.substringAfter('/')), depth, groups)
        }
    }

    /** Contract: no per-app pal choice; species from the id's char-code sum (cat, bunny, frog). */
    internal fun species(id: String): Int = id.sumOf { it.code } % 3

    // ---------- shared math (mirrors JS exactly) ----------

    /** JS Math.round: halves round toward +infinity. */
    internal fun jsRound(x: Double): Double = floor(x + 0.5)

    internal fun n(x: Double): Float = (jsRound(x * 10) / 10).toFloat()

    internal fun rgb(hex: String): Int {
        require(hex.length == 7 && hex[0] == '#')
        return (0xff000000.toInt()) or hex.substring(1).toInt(16)
    }

    internal fun mix(a: Int, b: Int, t: Double): Int {
        var out = 0xff000000.toInt()
        for (shift in intArrayOf(16, 8, 0)) {
            val v = jsRound(((a shr shift) and 255) * (1 - t) + ((b shr shift) and 255) * t).toInt()
            out = out or (v shl shift)
        }
        return out
    }

    /** Same LCG as the web (`Math.imul(1664525,s)+1013904223>>>0`). */
    internal class Lcg(seed: Int) {
        private var state = seed
        fun next(): Double {
            state = 1664525 * state + 1013904223
            return (state.toLong() and 0xffffffffL) / 4294967296.0
        }
    }

    // ---------- wallpaper ----------

    private class Scene(val c: Canvas, val colors: List<Int>, val h: Int, val y: Int, seed: Int) {
        val rng = Lcg(seed)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val paper = rgb("#fff3d8")
        val white = rgb("#fffced")
        val night = rgb("#19192f")
        val a = colors[0]
        val b = colors[1]
        val cc = colors[2]
        val d = colors[3]
        val deep = mix(a, night, .62)

        fun rand() = rng.next()

        fun draw(wall: Int) = when (wall) {
            0 -> stillwater()
            1 -> petals()
            else -> dunes()
        }

        fun fill(path: Path, color: Int, alpha: Double = 1.0) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = color
            paint.alpha = jsRound(alpha * 255).toInt()
            c.drawPath(path, paint)
        }

        /** SVG objectBoundingBox gradient from (0,0) to (x2,1) over [box]. */
        fun fillGradient(path: Path, box: RectF, stops: IntArray, x2: Float = 0f) {
            if (box.width() <= 0f || box.height() <= 0f) return
            paint.reset()
            paint.isAntiAlias = true
            val shader = LinearGradient(0f, 0f, x2, 1f, stops, FloatArray(stops.size) { it / (stops.size - 1f) }, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(Matrix().apply { setScale(box.width(), box.height()); postTranslate(box.left, box.top) })
            paint.shader = shader
            c.drawPath(path, paint)
        }

        fun rect(top: Float) = Path().apply { addRect(0f, top, 360f, h.toFloat(), Path.Direction.CW) }

        fun dot(x: Double, y: Double, r: Double, color: Int, alpha: Double = 1.0) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = color
            paint.alpha = jsRound(alpha * 255).toInt()
            c.drawCircle(n(x), n(y), n(r), paint)
        }

        fun stroke(path: Path, color: Int, width: Float, alpha: Double = 1.0, round: Boolean = false) {
            paint.reset()
            paint.isAntiAlias = true
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width
            if (round) paint.strokeCap = Paint.Cap.ROUND
            paint.color = color
            paint.alpha = jsRound(alpha * 255).toInt()
            c.drawPath(path, paint)
        }

        fun stillwater() {
            val y = y.toDouble()
            repeat(4) { rand() }
            val x = n(86 + rand() * 188).toDouble()
            val sunY = y - 158 + rand() * 28
            fillGradient(rect(0f), RectF(0f, 0f, 360f, h.toFloat()),
                intArrayOf(mix(cc, paper, .28), mix(b, paper, .53), mix(paper, d, .19), paper, paper))
            repeat(26) {
                val u = n(rand() * 390 - 30)
                val v = n(rand() * (y - 75))
                val w = n(rand() * 84 + 10)
                fill(Path().apply {
                    moveTo(u, v)
                    quadTo(u + w * .4f, v - 4, u + w, v - 1)
                    quadTo(u + w * .6f, v + 1, u, v)
                }, white, .21)
            }
            for (r in intArrayOf(86, 65, 48, 37)) dot(x, sunY, r.toDouble(), white, if (r == 37) .98 else .14)
            for (i in 0 until 5) {
                val u = n((if (x > 180) 65.0 else 243.0) + i * 13)
                val v = n(sunY - 36 + sin(i.toDouble()) * 10)
                stroke(Path().apply {
                    moveTo(u, v)
                    quadTo(u + 4, v - 1, u + 6, v + 3)
                    quadTo(u + 8, v - 2, u + 13, v - 3)
                }, deep, 1.2f, round = true)
            }
            for (k in 0 until 5) {
                val phase = rand() * 6
                val side = if (k % 2 == 1) 1 else -1
                val path = Path()
                var i = 0
                while (i <= 360) {
                    val slope = (i - 180) / 180.0 * side
                    val height = (4 - k) * 16 + 9 + (1 + slope) * 22 + sin(i / 55.0 + phase) * 13 +
                        sin(i / 19.0 + phase) * 3 + rand() * 3
                    if (i == 0) path.moveTo(0f, n(y - height)) else path.lineTo(i.toFloat(), n(y - height))
                    i += 3
                }
                path.lineTo(360f, y.toFloat())
                path.lineTo(0f, y.toFloat())
                path.close()
                val color = intArrayOf(mix(d, paper, .5), mix(b, paper, .24), mix(a, cc, .5), mix(a, night, .19), mix(a, night, .44))[k]
                val box = RectF().also { path.computeBounds(it, true) }
                fillGradient(path, box, intArrayOf(color, mix(color, paper, .34)))
            }
            fillGradient(rect(y.toFloat()), RectF(0f, y.toFloat(), 360f, h.toFloat()),
                intArrayOf(mix(paper, cc, .18), mix(cc, paper, .42), mix(a, night, .12), deep))
            for (i in 0 until 180) {
                val distance = rand().pow(1.65)
                val v = n(y + distance * (h - y))
                val shine = i % 3 == 0
                val u = n(if (shine) x + (rand() - .5) * (28 + distance * 100) else rand() * 360)
                val w = n(2 + rand() * 24)
                fill(Path().apply {
                    moveTo(u, v)
                    lineTo(u + w, v - .7f)
                    lineTo(u + w - w * .7f, v - .7f + n(1 + distance * 2))
                    close()
                }, white, if (shine) .71 else .28)
            }
            for (k in 0 until 3) {
                val flip = k % 2 == 1
                val base = y + 28 + k * 54
                val end = 145 + rand() * 115
                fun bank(u: Double) = base + u * .29 + sin(u / 32) * 6 + sin(u / 12) * 2
                fun pos(u: Double) = n(if (flip) 360 - u else u)
                val color = mix(deep, b, .28 - k * .13)
                val island = Path()
                var u = 0.0
                while (u < end) {
                    val v = n(bank(u))
                    val ht = n((1 - u / end) * (15 + rand() * (22 + k * 25)) + 3)
                    if (u == 0.0) island.moveTo(pos(u), v) else island.lineTo(pos(u), v)
                    if (rand() < .72) {
                        val vd = v.toDouble()
                        val hd = ht.toDouble()
                        val w = hd * .16
                        val tree = Path()
                        tree.moveTo(pos(u), v - ht)
                        for (j in 1..4) {
                            tree.lineTo(pos(u + w * j / 4), n(vd - hd + j * hd / 4))
                            tree.lineTo(pos(u + w * j / 9), n(vd - hd + j * hd / 4))
                        }
                        for (j in 4 downTo 1) {
                            tree.lineTo(pos(u - w * j / 4), n(vd - hd + j * hd / 4))
                            tree.lineTo(pos(u - w * j / 10), n(vd - hd + (j - 1) * hd / 4))
                        }
                        tree.close()
                        fill(tree, color)
                    }
                    u += 2
                }
                for (j in 0..18) {
                    val t = j / 18.0
                    island.lineTo(pos(end * (1 - t)), n(bank(end) + t * 12 + sin(t * 10) * 2 + rand() * 1.5))
                }
                island.close()
                fill(island, color)
                repeat(9) {
                    val ru = pos(rand() * end)
                    val rv = n(bank(end) + 11 + rand() * 11)
                    val len = n(4 + rand() * 24)
                    fill(Path().apply {
                        moveTo(ru, rv)
                        lineTo(ru + len, rv)
                        lineTo(ru + len - 5, rv + .8f)
                        close()
                    }, deep, .33)
                }
            }
            val hf = h.toFloat()
            fill(Path().apply {
                moveTo(0f, hf - 94)
                quadTo(130f, hf - 139, 360f, hf - 42)
                lineTo(360f, hf)
                lineTo(0f, hf)
                close()
            }, deep, .53)
        }

        fun petals() {
            fill(rect(0f), mix(paper, d, .17))
            val y = y.toDouble()
            val blooms = arrayOf(
                doubleArrayOf(40.0, y - 155, 105.0), doubleArrayOf(334.0, y - 95, 127.0), doubleArrayOf(143.0, y + 47, 114.0),
                doubleArrayOf(8.0, y + 180, 95.0), doubleArrayOf(307.0, y + 203, 121.0), doubleArrayOf(123.0, y + 329, 141.0),
                doubleArrayOf(345.0, y + 422, 148.0),
            )
            val oval = RectF()
            blooms.forEachIndexed { i, (cx, cy, r) ->
                val count = 7 + floor(rand() * 6).toInt()
                val angle = rand() * 55
                paint.reset()
                paint.isAntiAlias = true
                paint.color = colors[i % colors.size]
                val rx = r * 2.1 / count
                val ry = r * .55
                val ey = cy - r * .54
                oval.set((cx - rx).toFloat(), (ey - ry).toFloat(), (cx + rx).toFloat(), (ey + ry).toFloat())
                for (j in 0 until count) {
                    c.save()
                    c.rotate(n(angle + j * 360.0 / count), cx.toFloat(), cy.toFloat())
                    c.drawOval(oval, paint)
                    c.restore()
                }
                dot(cx, cy, r * .29, if (i % 2 == 1) deep else white)
                for (j in 0 until 38) {
                    val t = j * 2.4
                    val rad = sqrt(j.toDouble()) * r * .039
                    dot(cx + cos(t) * rad, cy + sin(t) * rad, r * .014, if (i % 2 == 1) paper else deep)
                }
            }
        }

        fun dunes() {
            val y = y.toDouble()
            fillGradient(rect(0f), RectF(0f, 0f, 360f, h.toFloat()), intArrayOf(mix(cc, paper, .23), paper, mix(b, paper, .33)))
            dot(80 + rand() * 200, y - 108, 59.0, white, .9)
            for (i in 0 until 9) {
                val top = n(y - 96 + i * (h - y + 90) / 9).toDouble()
                val s = if (i % 2 == 1) 1 else -1
                val lift = n((70 + rand() * 175) * s).toDouble()
                val y0 = top - lift * .45
                val y1 = top + lift
                val y2 = top - lift
                val y3 = top + lift * .35
                fun curve() = Path().apply {
                    moveTo(-5f, y0.toFloat())
                    cubicTo(120f, y1.toFloat(), 245f, y2.toFloat(), 365f, y3.toFloat())
                }
                // SVG bounding boxes use the curve itself, not its control points.
                var minY = min(y0, y3)
                for (step in 1 until 64) {
                    val t = step / 64.0
                    val m = 1 - t
                    minY = min(minY, m * m * m * y0 + 3 * m * m * t * y1 + 3 * m * t * t * y2 + t * t * t * y3)
                }
                val base = colors[i % colors.size]
                val body = curve().apply {
                    lineTo(365f, h + 150f)
                    lineTo(-5f, h + 150f)
                    close()
                }
                fillGradient(body, RectF(-5f, minY.toFloat(), 365f, h + 150f),
                    intArrayOf(mix(base, paper, .36), mix(base, deep, .38), deep), if (i % 2 == 1) .6f else 0f)
                val line = curve()
                for (j in 0 until 10) {
                    c.save()
                    c.translate(0f, j * 3f)
                    stroke(line, paper, .6f, .55 - j * .05)
                    c.restore()
                }
            }
        }
    }

    // ---------- icons ----------

    internal class Shape(
        val path: Path,
        val matrix: Matrix?,
        val fill: Boolean,
        val stroke: Boolean,
        val width: Float,
        val cap: Paint.Cap,
        val join: Paint.Join,
        val miter: Float,
        val dash: DashPathEffect?,
        val strokeFirst: Boolean,
        val evenOdd: Boolean,
        val detail: Boolean,
        /** True when the glyph sets its own stroke-linecap / stroke-linejoin. */
        val ownCap: Boolean = false,
        val ownJoin: Boolean = false,
    )

    internal class Glyph(val size: Float, val shapes: List<Shape>)

    private fun JSONObject.num(key: String, fallback: Float = 0f): Float {
        val raw = optString(key, "")
        if (raw.isEmpty()) return fallback
        return raw.trim().toFloat().also { require(it.isFinite()) }
    }

    /** SVG path data as a Path, or an error when it doesn't parse. */
    internal fun svgPath(d: String): Path {
        val path = Path()
        for (op in requireNotNull(parseSvgPathOps(d, 8192))) when (op) {
            is SvgOp.Move -> path.moveTo(op.x, op.y)
            is SvgOp.Line -> path.lineTo(op.x, op.y)
            is SvgOp.Cubic -> path.cubicTo(op.x1, op.y1, op.x2, op.y2, op.x, op.y)
            is SvgOp.Quad -> path.quadTo(op.x1, op.y1, op.x, op.y)
            SvgOp.Close -> path.close()
        }
        return path
    }

    internal fun parseGlyph(json: JSONObject): Glyph {
        val size = json.getDouble("size").toFloat()
        val list = json.getJSONArray("shapes")
        require(size > 0 && size <= 10000 && list.length() in 1..512)
        val shapes = List(list.length()) { i ->
            val item = list.getJSONObject(i)
            val a = item.getJSONObject("attrs")
            val tag = item.getString("tag")
            val path = if (tag == "path") svgPath(a.getString("d")) else Path()
            when (tag) {
                "path" -> Unit
                "circle" -> path.addCircle(a.num("cx"), a.num("cy"), a.num("r"), Path.Direction.CW)
                "ellipse" -> {
                    val cx = a.num("cx")
                    val cy = a.num("cy")
                    val rx = a.num("rx")
                    val ry = a.num("ry")
                    path.addOval(cx - rx, cy - ry, cx + rx, cy + ry, Path.Direction.CW)
                }
                "rect" -> {
                    val x = a.num("x")
                    val y = a.num("y")
                    val w = a.num("width")
                    val h = a.num("height")
                    val rx = (if (a.has("rx")) a.num("rx") else a.num("ry")).coerceIn(0f, (w / 2).coerceAtLeast(0f))
                    val ry = (if (a.has("ry")) a.num("ry") else a.num("rx")).coerceIn(0f, (h / 2).coerceAtLeast(0f))
                    path.addRoundRect(x, y, x + w, y + h, rx, ry, Path.Direction.CW)
                }
                else -> error("Invalid primitive")
            }
            val order = a.optString("paint-order")
            val dash = a.optString("stroke-dasharray")
                .takeIf { it.isNotBlank() && it != "none" }
                ?.split(Regex("[\\s,]+"))?.filter { it.isNotEmpty() }?.map { it.toFloat() }
                ?.takeIf { v -> v.all { it >= 0 && it.isFinite() } && v.any { it > 0 } }
                ?.let { v -> DashPathEffect((if (v.size % 2 == 1) v + v else v).toFloatArray(), a.num("stroke-dashoffset")) }
            Shape(
                path = path,
                matrix = a.optString("transform").takeIf { it.isNotEmpty() }?.let(::parseTransform),
                fill = a.optString("fill", "black") != "none",
                stroke = a.optString("stroke", "none") != "none",
                width = a.num("stroke-width", 1f).also { require(it >= 0) },
                cap = when (a.optString("stroke-linecap")) {
                    "round" -> Paint.Cap.ROUND
                    "square" -> Paint.Cap.SQUARE
                    else -> Paint.Cap.BUTT
                },
                join = when (a.optString("stroke-linejoin")) {
                    "round" -> Paint.Join.ROUND
                    "bevel" -> Paint.Join.BEVEL
                    else -> Paint.Join.MITER
                },
                miter = a.num("stroke-miterlimit", 4f),
                dash = dash,
                strokeFirst = order.indexOf("stroke").let { s -> s >= 0 && (order.indexOf("fill") !in 0..s) },
                evenOdd = a.optString("fill-rule") == "evenodd",
                detail = item.optString("role") == "detail",
                ownCap = a.has("stroke-linecap"),
                ownJoin = a.has("stroke-linejoin"),
            ).also { if (it.evenOdd) path.fillType = Path.FillType.EVEN_ODD }
        }
        return Glyph(size, shapes)
    }

    private fun parseTransform(raw: String): Matrix {
        val name = raw.substringBefore('(').trim()
        val v = raw.substringAfter('(').substringBefore(')').split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
            .map { it.toFloat().also { f -> require(f.isFinite()) } }
        val m = Matrix()
        when (name) {
            "matrix" -> {
                require(v.size == 6)
                m.setValues(floatArrayOf(v[0], v[2], v[4], v[1], v[3], v[5], 0f, 0f, 1f))
            }
            "rotate" -> {
                require(v.isNotEmpty())
                if (v.size >= 3) m.setRotate(v[0], v[1], v[2]) else m.setRotate(v[0])
            }
            "translate" -> {
                require(v.isNotEmpty())
                m.setTranslate(v[0], v.getOrElse(1) { 0f })
            }
            "scale" -> {
                require(v.isNotEmpty())
                m.setScale(v[0], v.getOrElse(1) { v[0] })
            }
            else -> error("Invalid transform")
        }
        return m
    }

    private class IconPainter(val c: Canvas, val glyph: Glyph, val radius: Float, val weight: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val ink = rgb("#29231f")
        val paper = rgb("#fff9eb")

        fun solid(color: Int) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = color
        }

        fun outline(color: Int, width: Float) {
            paint.reset()
            paint.isAntiAlias = true
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = color
        }

        /** Port of vectorMark: glyph drawn into a 24-unit box at the current transform. */
        fun mark(body: Int, detail: Int, w: Float, outline: Float? = null) {
            val scale = 24f / glyph.size
            c.save()
            c.scale(scale, scale)
            for (s in glyph.shapes) {
                val color = if (s.detail) detail else body
                val width = if (outline == null) s.width * w / 2 else outline / scale
                if (s.matrix != null) {
                    c.save()
                    c.concat(s.matrix)
                }
                val doFill = outline != null || s.fill
                val doStroke = (outline != null || s.stroke) && width > 0
                if (s.strokeFirst && doStroke) strokeShape(s, color, width)
                if (doFill) {
                    solid(color)
                    c.drawPath(s.path, paint)
                }
                if (!s.strokeFirst && doStroke) strokeShape(s, color, width)
                if (s.matrix != null) c.restore()
            }
            c.restore()
        }

        fun strokeShape(s: Shape, color: Int, width: Float) {
            paint.reset()
            paint.isAntiAlias = true
            paint.style = Paint.Style.STROKE
            paint.color = color
            paint.strokeWidth = width
            paint.strokeCap = s.cap
            paint.strokeJoin = s.join
            paint.strokeMiter = s.miter
            paint.pathEffect = s.dash
            c.drawPath(s.path, paint)
        }

        fun draw(style: String, accent: Int, species: Int) {
            val rgb = intArrayOf((accent shr 16) and 255, (accent shr 8) and 255, accent and 255)
            val brightness = rgb[0] * .299 + rgb[1] * .587 + rgb[2] * .114
            fun tint(amount: Double): Int {
                var out = 0xff000000.toInt()
                for (i in 0..2) {
                    val v = jsRound(rgb[i] * (1 - abs(amount)) + 255 * max(0.0, amount)).toInt()
                    out = out or (v shl (16 - i * 8))
                }
                return out
            }
            val contrast = if (brightness > 150) ink else paper
            fun art(body: Int, detail: Int, outline: Float? = null) {
                val primary = if (style == "ink" || style == "porcelain") detail else body
                mark(primary, detail, if (style == "sticker") weight * .79f else weight, outline)
            }
            when (style) {
                "pals", "sticker" -> {
                    val line = rgb("#302035")
                    val candy = if (brightness < 135) tint(.48) else accent
                    val milk = rgb("#fff9e6")
                    if (style == "sticker") {
                        c.translate(14.4f, 11.4f)
                        c.scale(3.3f, 3.3f)
                        c.rotate(-8f, 12f, 12f)
                        fun layer(color: Int, width: Float, dy: Float = 0f) {
                            c.save()
                            c.translate(0f, dy)
                            art(color, color, width)
                            c.restore()
                        }
                        layer(line, 7.4f, 1.3f)
                        layer(line, 7.4f)
                        layer(milk, 6.4f)
                        layer(candy, 4.6f)
                        art(line, line)
                    } else {
                        pals(species, line, candy, milk)
                    }
                }
                "glaze", "porcelain" -> {
                    val glazed = style == "glaze"
                    val dark = tint(-.45)
                    fun tile(inset: Float, y: Float, color: Int = 0, stops: IntArray? = null) {
                        val size = 108 - inset * 2
                        paint.reset()
                        paint.isAntiAlias = true
                        if (stops != null) {
                            paint.shader = LinearGradient(inset + size * .25f, y, inset + size * .65f, y + size, stops,
                                FloatArray(stops.size) { it / (stops.size - 1f) }, Shader.TileMode.CLAMP)
                        } else {
                            paint.color = color
                        }
                        val r = max(0f, radius + 4 - inset)
                        c.drawRoundRect(inset, y, inset + size, y + size, r, r, paint)
                    }
                    tile(4f, 7f, if (glazed) dark else rgb("#c6bfb5"))
                    if (glazed) tile(4f, 4f, stops = intArrayOf(rgb("#ffffff"), tint(.7), dark, tint(-.18)))
                    else tile(4f, 4f, rgb("#ddd7cf"))
                    tile(5f, 3f, stops = if (glazed) intArrayOf(tint(.52), accent, tint(-.13), tint(.14))
                        else intArrayOf(rgb("#ffffff"), rgb("#faf8f4"), rgb("#eeeae4"), rgb("#fffdf9")))
                    tile(7f, 4f, stops = intArrayOf(0x99ffffff.toInt(), 0x15ffffff, 0x00ffffff, 0x55ffffff))
                    val bright = brightness > 150
                    val fg = if (bright) dark else rgb("#fffef9")
                    val body = if (glazed) fg else rgb("#34312e")
                    val detail = if (glazed) fg else if (bright) dark else accent
                    val shadow = if (glazed) dark else rgb("#ffffff")
                    c.translate(21f, 19f)
                    c.scale(2.75f, 2.75f)
                    c.saveLayerAlpha(null, 89) // group opacity .35
                    c.translate(0f, .65f)
                    art(shadow, shadow)
                    c.restore()
                    art(body, detail)
                }
                else -> {
                    val pressed = style == "press"
                    fun plate(y: Float, color: Int) {
                        solid(color)
                        c.drawRoundRect(4f, y, 104f, y + 100, radius, radius, paint)
                    }
                    if (pressed) {
                        plate(8f, ink)
                        plate(0f, accent)
                    } else {
                        plate(4f, if (style == "solid") accent else paper)
                    }
                    c.translate(18f, if (pressed) 14f else 18f)
                    c.scale(3f, 3f)
                    when (style) {
                        "solid" -> art(contrast, contrast)
                        "press" -> {
                            val under = if (contrast == ink) paper else ink
                            c.save()
                            c.translate(0f, .9f)
                            art(under, under)
                            c.restore()
                            art(contrast, contrast)
                        }
                        else -> art(ink, if (brightness > 155) tint(-.4) else accent)
                    }
                }
            }
        }

        private fun pals(species: Int, line: Int, candy: Int, milk: Int) {
            val frog = species == 2
            val cat = species == 0
            val r = min(34f, radius)
            val ear = when {
                frog -> Path().apply { addCircle(29f, 24f, 18f, Path.Direction.CW) }
                cat -> Path().apply {
                    moveTo(11f, 41f)
                    quadTo(6f, 1f, 16f, 5f)
                    lineTo(45f, 23f)
                }
                else -> Path().apply {
                    moveTo(21f, 34f)
                    cubicTo(-5f, 0f, 32f, -10f, 38f, 29f)
                    close()
                }
            }
            val mirror = Matrix().apply { setScale(-1f, 1f); postTranslate(108f, 0f) }
            val earR = Path(ear).apply { transform(mirror) }
            val head = Path().apply { addRoundRect(6f, 20f, 102f, 100f, r, r, Path.Direction.CW) }
            fun shapes(fill: Int, stroke: Boolean) {
                for (p in arrayOf(ear, earR, head)) {
                    solid(fill)
                    c.drawPath(p, paint)
                    if (stroke) {
                        outline(line, 4f)
                        c.drawPath(p, paint)
                    }
                }
            }
            fun pair(block: () -> Unit) {
                block()
                c.save()
                c.concat(mirror)
                block()
                c.restore()
            }
            c.save()
            c.translate(0f, 4f)
            shapes(line, true)
            c.restore()
            shapes(candy, true)
            shapes(candy, false)
            if (cat) pair {
                solid(rgb("#ffac95"))
                c.drawPath(Path().apply { moveTo(16f, 25f); lineTo(15f, 11f); lineTo(29f, 20f); close() }, paint)
            }
            pair {
                c.save()
                c.translate(29f, if (frog) 23f else 34f)
                if (frog) {
                    solid(rgb("#fffdf1"))
                    c.drawCircle(0f, 0f, 11.5f, paint)
                    outline(line, 2.8f)
                    c.drawCircle(0f, 0f, 11.5f, paint)
                }
                solid(line)
                c.drawOval(-4.6f, -6f, 4.6f, 6f, paint)
                solid(rgb("#ffffff"))
                c.drawCircle(-1f, -2.3f, 1.55f, paint)
                c.restore()
            }
            outline(line, 3f)
            c.drawPath(Path().apply {
                if (cat) {
                    moveTo(46f, 35f); quadTo(49f, 42f, 54f, 35f); quadTo(59f, 42f, 62f, 35f)
                } else {
                    moveTo(47f, 33f); quadTo(54f, 42f, 61f, 33f)
                }
            }, paint)
            pair {
                solid(rgb("#ff857d"))
                c.drawOval(12f, 37.5f, 24f, 44.5f, paint)
            }
            val mr = min(r, 23f)
            solid(milk)
            c.drawRoundRect(17f, 46f, 91f, 93f, mr, mr, paint)
            outline(line, 3f)
            c.drawRoundRect(17f, 46f, 91f, 93f, mr, mr, paint)
            c.translate(33f, 48.5f)
            c.scale(1.75f, 1.75f)
            mark(line, line, weight)
        }
    }
}
