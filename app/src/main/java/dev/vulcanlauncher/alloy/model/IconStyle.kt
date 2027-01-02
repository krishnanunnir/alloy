package dev.vulcanlauncher.alloy.model

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** A colour expression of a `vstyle-1` style (docs/ICON-STYLES.md). */
sealed interface StyleColor {
    data class Hex(val rgb: Int) : StyleColor
    /** `accent` or a name from the style's `colors`. */
    data class Ref(val name: String) : StyleColor
    data class Tint(val c: StyleColor, val a: Double) : StyleColor
    data class Mix(val a: StyleColor, val b: StyleColor, val t: Double) : StyleColor
    data class Hsl(val c: StyleColor, val dh: Double, val s: Channel, val l: Channel) : StyleColor
    data class Luma(val c: StyleColor, val t: Double, val above: StyleColor, val below: StyleColor) : StyleColor
    data class Darken(val c: StyleColor, val max: Double, val toward: StyleColor, val step: Double) : StyleColor
    /** [yes] when [c]'s hue is strictly within [tol] degrees of [centre] (shortest way round; greys have hue 0), else [no]. */
    data class HueNear(val c: StyleColor, val centre: Double, val tol: Double, val yes: StyleColor, val no: StyleColor) : StyleColor

    /** `clamp(v × mul + add, lo, hi)`; a plain number n is `Channel(0, n, 0, 1)`. */
    data class Channel(val mul: Double, val add: Double, val lo: Double, val hi: Double)
}

data class StyleStop(val offset: Double, val color: StyleColor, val opacity: Double)

sealed interface StylePaint {
    data class Solid(val color: StyleColor) : StylePaint
    /** [geom] is `[x1, y1, x2, y2]` for a linear gradient, `[cx, cy, r]` for a radial one. */
    data class Gradient(val radial: Boolean, val geom: List<Double>, val stops: List<StyleStop>, val user: Boolean) : StylePaint
    /** A square user-space tile of side [pitch], placed by `translate(x y) rotate(angle)`: a dot of radius [extent] at its
     *  centre, or (when [bar]) an [extent]-wide full-height bar at its left edge. Shape fill and stroke only. */
    data class Pattern(
        val bar: Boolean, val pitch: Double, val extent: Double, val angle: Double, val x: Double, val y: Double,
        val color: StyleColor, val opacity: Double,
    ) : StylePaint
}

/** One step of a layer's filter graph. Inputs are [S] (the layer's pixels), [A] (their alpha) or an earlier step's index. */
sealed interface StyleStep {
    val inputs: List<Int>
    data class Noise(val fractal: Boolean, val fx: Double, val fy: Double, val octaves: Int, val seed: Int) : StyleStep {
        override val inputs get() = emptyList<Int>()
    }
    /** [m] is the 20-number feColorMatrix matrix. */
    data class Matrix(val input: Int, val m: List<Double>) : StyleStep { override val inputs get() = listOf(input) }
    data class Blur(val input: Int, val sd: Double) : StyleStep { override val inputs get() = listOf(input) }
    data class Light(val input: Int, val height: Double, val azimuth: Double, val elevation: Double, val color: StyleColor, val gain: Double) : StyleStep {
        override val inputs get() = listOf(input)
    }
    /** Channels are 0..3 for R, G, B, A. */
    data class Warp(val input: Int, val map: Int, val scale: Double, val x: Int, val y: Int) : StyleStep { override val inputs get() = listOf(input, map) }
    data class Offset(val input: Int, val dx: Double, val dy: Double) : StyleStep { override val inputs get() = listOf(input) }
    data class Flood(val color: StyleColor, val opacity: Double) : StyleStep { override val inputs get() = emptyList<Int>() }
    /** [op] is over, in, out or multiply. */
    data class Comp(val a: Int, val b: Int, val op: String) : StyleStep { override val inputs get() = listOf(a, b) }
    data class Math(val a: Int, val b: Int, val k: List<Double>) : StyleStep { override val inputs get() = listOf(a, b) }

    companion object {
        const val S = -1
        const val A = -2
    }
}

/** Where a layer's filter, blur or shadow runs; null on a layer is the default (the canvas for a filter, the old wide window for blur and shadow). */
sealed interface StyleRegion {
    data object Canvas : StyleRegion
    /** Fractions of the layer's geometry bounds, as SVG objectBoundingBox. */
    data class Box(val x: Double, val y: Double, val w: Double, val h: Double) : StyleRegion
}

sealed interface StyleShape {
    /** Corner radius is `max(0, radius × rxMul + rxAdd)`; a plain number n is `(0, n)`. */
    data class Rect(val x: Double, val y: Double, val w: Double, val h: Double, val rxMul: Double, val rxAdd: Double) : StyleShape
    data class Circle(val cx: Double, val cy: Double, val r: Double) : StyleShape
    data class Ellipse(val cx: Double, val cy: Double, val rx: Double, val ry: Double, val rotate: Double) : StyleShape
    data class Path(val d: String) : StyleShape
}

data class StyleShadow(val dx: Double, val dy: Double, val blur: Double, val color: StyleColor, val opacity: Double)

sealed interface StyleKind {
    data class Shape(val shape: StyleShape, val fill: StylePaint?, val stroke: StylePaint?, val width: Double, val dash: List<Double>?, val roundCap: Boolean) : StyleKind
    data class Glyph(
        val scale: Double, val color: StylePaint, val detail: StylePaint?, val split: Boolean, val parts: String,
        val blob: Boolean, val width: List<Double>, val round: Boolean, val outline: Boolean = false,
    ) : StyleKind
    data class Pixel(
        val mul: Double, val add: Double, val min: Double, val base: StyleColor, val edge: StyleColor, val hi: StyleColor,
        val shade: StyleColor, val spark: StyleColor, val mark: StyleColor, val markShade: StyleColor, val outline: StyleColor,
    ) : StyleKind
    data class Group(val layers: List<StyleLayer>) : StyleKind
}

data class StyleLayer(
    val kind: StyleKind,
    val opacity: Double = 1.0,
    val dx: Double = 0.0,
    val dy: Double = 0.0,
    val blur: Double = 0.0,
    val shadow: StyleShadow? = null,
    val clip: StyleShape? = null,
    val erase: Boolean = false,
    /** Degrees about the canvas centre, groups only; wraps everything else the layer does. */
    val turn: Double = 0.0,
    val mask: StyleLayer? = null,
    val filter: List<StyleStep>? = null,
    /** The filter runs in linearRGB. */
    val linear: Boolean = false,
    val region: StyleRegion? = null,
)

/** What a style spends of the budget (icon-style.ts ICON_STYLE_BUDGET), and each filter's peak live buffers. */
data class StyleBudget(
    val count: Int, val graphs: Int, val steps: Int, val octaves: Int, val lights: Int, val warps: Int, val patterns: Int,
    val masks: Int, val blurs: Int, val cost: Int, val peaks: List<Int>,
)

/** A parsed, validated `vstyle-1` icon style. [json] is its canonical JSON (what links and saved sets carry). */
data class IconStyle(val json: String, val name: String, val colors: List<Pair<String, StyleColor>>, val layers: List<StyleLayer>) {

    /** The colour table for [accent] (0xffrrggbb): `accent` plus every `colors` entry, in order. */
    fun palette(accent: Int): Map<String, Int> {
        val table = linkedMapOf("accent" to (accent or OPAQUE))
        for ((name, c) in colors) table[name] = eval(c, table)
        return table
    }

    companion object {
        const val MAX_JSON = 12000
        /** Arrays and objects nest at most this deep (ICON_STYLE_LIMITS.depth in icon-style.ts). */
        const val MAX_DEPTH = 10
        private const val OPAQUE = 0xff000000.toInt()
        private val nameRe = Regex("[a-z][a-zA-Z0-9]{0,15}")
        private val hexRe = Regex("#[0-9a-fA-F]{6}")
        private val pathRe = Regex("[Mm][MmLlHhVvCcSsQqTtAaZz0-9eE., +\\-\\s]+")
        private val SHAPES = listOf("rect", "circle", "ellipse", "path")
        private val COMMON = setOf("opacity", "dx", "dy", "blur", "shadow", "clip", "erase", "mask", "filter", "space", "region")

        // The last 16 answers by exact text: every icon of a set parses the same style.
        private val parsed = object : LinkedHashMap<String, IconStyle?>(16, .75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, IconStyle?>) = size > 16
        }

        /** A style from its JSON text, or null if it breaks any rule. Recent answers are cached. */
        fun parse(json: String): IconStyle? {
            synchronized(parsed) { if (parsed.containsKey(json)) return parsed[json] }
            val out = runCatching {
                require(json.length in 2..MAX_JSON * 2)
                requireDepth(json, 24)
                val tokener = JSONTokener(json)
                val o = tokener.nextValue() as JSONObject
                require(tokener.nextClean() == 0.toChar())
                read(o)
            }.getOrNull()
            synchronized(parsed) { parsed[json] = out }
            return out
        }

        /** A style from an already parsed object (a look's `icons.style`), or null if it breaks any rule. */
        fun from(o: JSONObject): IconStyle? = runCatching { read(o) }.getOrNull()

        // Bounds nesting before org.json recurses into untrusted text.
        private fun requireDepth(json: String, maxDepth: Int) {
            var quoted = false
            var escaped = false
            var depth = 0
            for (c in json) {
                when {
                    escaped -> escaped = false
                    quoted && c == '\\' -> escaped = true
                    c == '"' -> quoted = !quoted
                    quoted -> continue
                    c == '{' || c == '[' -> require(++depth <= maxDepth)
                    c == '}' || c == ']' -> require(--depth >= 0)
                }
            }
        }

        /** JSON with keys sorted at every level, so the same style always has the same text. */
        private fun canonical(v: Any?): String = when (v) {
            is JSONObject -> v.keys().asSequence().sorted().joinToString(",", "{", "}") { JSONObject.quote(it) + ":" + canonical(v.get(it)) }
            is JSONArray -> (0 until v.length()).joinToString(",", "[", "]") { canonical(v.get(it)) }
            is String -> JSONObject.quote(v)
            is Number -> JSONObject.numberToString(v)
            is Boolean -> v.toString()
            else -> error("Unexpected JSON value")
        }

        /** Whole-style budgets for the texture features (ICON_STYLE_BUDGET in icon-style.ts; docs/ICON-STYLES.md, "Limits"). */
        const val GRAPHS = 4
        const val STEPS = 20
        const val STEPS_PER_GRAPH = 12
        const val OCTAVES = 8
        const val LIGHTS = 2
        const val WARPS = 2
        const val PATTERNS = 3
        const val MASKS = 3
        const val BLURS = 6
        const val COST = 128
        const val BUFFERS = 6
        const val DASH_SEGMENTS = 4096
        const val SCRATCH = 32L * 1024 * 1024
        /** Worst-case filter window side in pixels at the 216 px working size (236 units at 2 px per unit). */
        private const val WINDOW = 472L
        private val COMP_OPS = setOf("over", "in", "out", "multiply")

        private class Walk(val names: Set<String>) {
            var count = 0; var graphs = 0; var steps = 0; var octaves = 0; var lights = 0; var warps = 0
            var patterns = 0; var masks = 0; var blurs = 0; var cost = 0
            val peaks = mutableListOf<Int>()
            fun budget() = StyleBudget(count, graphs, steps, octaves, lights, warps, patterns, masks, blurs, cost, peaks.toList())
        }

        private fun read(o: JSONObject): IconStyle = walk(o).first

        /** What a valid style spends of the budget, or null if it breaks any rule. */
        fun budget(o: JSONObject): StyleBudget? = runCatching { walk(o).second.budget() }.getOrNull()

        private fun walk(o: JSONObject): Pair<IconStyle, Walk> {
            val json = canonical(o)
            require(json.length <= MAX_JSON)
            requireDepth(json, MAX_DEPTH)
            o.only("v", "name", "colors", "layers")
            require(num(o.get("v")) == 1.0)
            val name = o.get("name") as String
            require(name.length in 1..32 && name.none { it.code < 32 })
            val names = mutableSetOf("accent")
            val colors = mutableListOf<Pair<String, StyleColor>>()
            if (o.has("colors")) {
                val list = o.get("colors") as JSONArray
                require(list.length() <= 32)
                for (i in 0 until list.length()) {
                    val pair = list.get(i) as JSONArray
                    require(pair.length() == 2)
                    val n = pair.get(0) as String
                    require(nameRe.matches(n) && n !in names)
                    colors += n to color(pair.get(1), names, 0)
                    names += n
                }
            }
            val w = Walk(names)
            val layers = layers(o.get("layers") as JSONArray, w, 0, false)
            require(w.count in 1..48)
            require(w.steps <= STEPS && w.octaves <= OCTAVES && w.lights <= LIGHTS && w.warps <= WARPS && w.blurs <= BLURS && w.cost <= COST)
            return IconStyle(json, name, colors, layers) to w
        }

        private fun JSONObject.only(vararg keys: String) = require(keys().asSequence().all { it in keys })

        private fun num(v: Any?, lo: Double = -1e9, hi: Double = 1e9): Double {
            require(v is Number)
            return v.toDouble().also { require(it.isFinite() && it >= lo && it <= hi) }
        }

        private fun int(v: Any?, lo: Int, hi: Int): Int = num(v, lo.toDouble(), hi.toDouble()).let { require(it == floor(it)); it.toInt() }

        private fun nums(v: Any?, count: Int, lo: Double = -1e9, hi: Double = 1e9): List<Double> {
            val a = v as JSONArray
            require(a.length() == count)
            return List(count) { num(a.get(it), lo, hi) }
        }

        private fun color(v: Any?, names: Set<String>, depth: Int): StyleColor {
            if (v is String) {
                if (hexRe.matches(v)) return StyleColor.Hex(v.substring(1).toInt(16) or OPAQUE)
                require(v in names)
                return StyleColor.Ref(v)
            }
            val a = v as JSONArray
            require(depth < 6 && a.length() >= 1)
            val d = depth + 1
            fun c(i: Int) = color(a.get(i), names, d)
            fun n(i: Int, lo: Double, hi: Double) = num(a.get(i), lo, hi)
            fun channel(x: Any?): StyleColor.Channel =
                if (x is JSONArray) nums(x, 4, -200.0, 300.0).let { require(it[2] >= 0 && it[3] <= 1 && it[2] <= it[3]); StyleColor.Channel(it[0], it[1], it[2], it[3]) }
                else StyleColor.Channel(0.0, num(x, 0.0, 1.0), 0.0, 1.0)
            return when (a.get(0)) {
                "tint" -> { require(a.length() == 3); StyleColor.Tint(c(1), n(2, -1.0, 1.0)) }
                "mix" -> { require(a.length() == 4); StyleColor.Mix(c(1), c(2), n(3, 0.0, 1.0)) }
                "hsl" -> { require(a.length() == 5); StyleColor.Hsl(c(1), n(2, -360.0, 360.0), channel(a.get(3)), channel(a.get(4))) }
                "luma" -> { require(a.length() == 5); StyleColor.Luma(c(1), n(2, 0.0, 1.0), c(3), c(4)) }
                "darken" -> { require(a.length() == 5); StyleColor.Darken(c(1), n(2, 0.0, 1.0), c(3), n(4, 0.0, 1.0)) }
                "hueNear" -> { require(a.length() == 6); StyleColor.HueNear(c(1), n(2, 0.0, 360.0), n(3, 0.0, 180.0), c(4), c(5)) }
                else -> error("Unknown colour")
            }
        }

        /** [w] set: a pattern is allowed (shape fill and stroke) and counted against the budget. */
        private fun paint(v: Any?, names: Set<String>, colorOnly: Boolean, userOnly: Boolean, w: Walk? = null): StylePaint {
            if (v !is JSONObject) return StylePaint.Solid(color(v, names, 0))
            require(!colorOnly)
            if (w != null && v.has("pattern")) return pattern(v, w)
            val radial = v.has("radial")
            require(radial != v.has("linear"))
            v.only(if (radial) "radial" else "linear", "stops", "units")
            val geom = nums(v.get(if (radial) "radial" else "linear"), if (radial) 3 else 4, -200.0, 300.0)
            if (radial) require(geom[2] > 0)
            val user = when (if (v.has("units")) v.get("units") else "box") {
                "user" -> true
                "box" -> false
                else -> error("Unknown units")
            }
            require(user || !userOnly)
            val list = v.get("stops") as JSONArray
            require(list.length() in 2..8)
            var prev = 0.0
            val stops = List(list.length()) { i ->
                val s = list.get(i) as JSONArray
                require(s.length() in 2..3)
                val offset = num(s.get(0), 0.0, 1.0).also { require(it >= prev) }
                prev = offset
                StyleStop(offset, color(s.get(1), names, 0), if (s.length() == 3) num(s.get(2), 0.0, 1.0) else 1.0)
            }
            return StylePaint.Gradient(radial, geom, stops, user)
        }

        private fun pattern(v: JSONObject, w: Walk): StylePaint.Pattern {
            v.only("pattern")
            val t = v.get("pattern") as JSONArray
            require(t.length() == 8)
            val bar = when (t.get(0)) {
                "dot" -> false
                "bar" -> true
                else -> error("Unknown pattern")
            }
            val pitch = num(t.get(1), .75, 48.0)
            val extent = num(t.get(2), 0.0, if (bar) pitch else pitch / 2).also { require(it > 0) }
            val p = StylePaint.Pattern(bar, pitch, extent, num(t.get(3), -360.0, 360.0), num(t.get(4), -200.0, 300.0), num(t.get(5), -200.0, 300.0),
                color(t.get(6), w.names, 0), num(t.get(7), 0.0, 1.0))
            require(++w.patterns <= PATTERNS)
            w.cost += 1
            return p
        }

        private fun region(r: Any?): StyleRegion {
            if (r == "canvas") return StyleRegion.Canvas
            val t = r as JSONArray
            require(t.length() == 5 && t.get(0) == "box")
            return StyleRegion.Box(num(t.get(1), -.5, 0.0), num(t.get(2), -.5, 0.0), num(t.get(3), 1.0, 2.0), num(t.get(4), 1.0, 2.0))
        }

        /** Cost multiplier for a pass over a region: 1 for the canvas, the box's area in bounding boxes, 5 for the old wide window. */
        private fun regionFactor(r: StyleRegion?) = when (r) {
            null -> 5
            StyleRegion.Canvas -> 1
            // shortcut: prices a box as if its geometry filled the canvas (the painter crops work to the visible clip); price true bounds if big marks appear.
            is StyleRegion.Box -> ceil(r.w * r.h).toInt()
        }

        /** When each step's result is last read ([last], the final step reads at `size`) and the most float buffers alive at once. */
        class Schedule(val last: IntArray, val lastS: Int, val peak: Int)

        /** Backward reachability from the last step (unreachable steps are refused), then the peak of live buffers:
         *  S while anything still reads S or A (A is a view of S), every earlier result still to be read, the step's own output and a blur's temporary. */
        fun schedule(steps: List<StyleStep>): Schedule {
            val n = steps.size
            val reach = BooleanArray(n)
            reach[n - 1] = true
            for (k in n - 1 downTo 0) if (reach[k]) for (i in steps[k].inputs) if (i >= 0) reach[i] = true
            require(reach.all { it })
            val last = IntArray(n) { -1 }
            var lastS = -1
            steps.forEachIndexed { k, s -> for (i in s.inputs) if (i >= 0) last[i] = k else lastS = k }
            last[n - 1] = n
            var peak = 0
            for (k in 0 until n) {
                var live = (if (lastS >= k) 1 else 0) + 1 + (if (steps[k] is StyleStep.Blur) 1 else 0)
                for (j in 0 until k) if (last[j] >= k) live++
                peak = max(peak, live)
            }
            return Schedule(last, lastS, peak)
        }

        private fun filter(v: Any?, w: Walk, factor: Int, nest: Int): List<StyleStep> {
            val a = v as JSONArray
            require(a.length() in 1..STEPS_PER_GRAPH)
            require(++w.graphs <= GRAPHS)
            var units = 0
            val steps = List(a.length()) { k ->
                val t = a.get(k) as JSONArray
                require(t.length() >= 1)
                fun arity(n: Int) = require(t.length() == n)
                fun n(i: Int, lo: Double, hi: Double) = num(t.get(i), lo, hi)
                fun input(i: Int): Int = when (val x = t.get(i)) {
                    "S" -> StyleStep.S
                    "A" -> StyleStep.A
                    else -> int(x, 0, k - 1)
                }
                fun channel(i: Int) = (t.get(i) as String).let { s -> "RGBA".indexOf(s).also { require(s.length == 1 && it >= 0) } }
                units += 1
                when (t.get(0)) {
                    "noise" -> {
                        arity(6)
                        val fractal = when (t.get(1)) {
                            "turbulence" -> false
                            "fractalNoise" -> true
                            else -> error("Unknown noise")
                        }
                        val o = int(t.get(4), 1, 4)
                        w.octaves += o
                        units += o
                        StyleStep.Noise(fractal, n(2, 0.0, 2.0), n(3, 0.0, 2.0), o, int(t.get(5), 0, 65535))
                    }
                    "matrix" -> { arity(22); StyleStep.Matrix(input(1), List(20) { n(it + 2, -32.0, 32.0) }) }
                    "blur" -> { arity(3); w.blurs++; units += 3; StyleStep.Blur(input(1), n(2, 0.0, 8.0)) }
                    "light" -> {
                        arity(7); w.lights++; units += 2
                        StyleStep.Light(input(1), n(2, 0.0, 8.0), n(3, -360.0, 360.0), n(4, 0.0, 90.0), color(t.get(5), w.names, 0), n(6, 0.0, 2.0))
                    }
                    "warp" -> { arity(6); w.warps++; StyleStep.Warp(input(1), input(2), n(3, -12.0, 12.0), channel(4), channel(5)) }
                    "offset" -> { arity(4); StyleStep.Offset(input(1), n(2, -54.0, 54.0), n(3, -54.0, 54.0)) }
                    "flood" -> { arity(3); StyleStep.Flood(color(t.get(1), w.names, 0), n(2, 0.0, 1.0)) }
                    "comp" -> { arity(4); StyleStep.Comp(input(1), input(2), (t.get(3) as String).also { require(it in COMP_OPS) }) }
                    "math" -> { arity(7); StyleStep.Math(input(1), input(2), List(4) { n(it + 3, -8.0, 8.0) }) }
                    else -> error("Unknown filter step")
                }
            }
            w.steps += steps.size
            w.cost += units * factor
            val peak = schedule(steps).peak
            // Float RGBA buffers at the worst window, plus one ARGB offscreen per nesting level and the two around it.
            require(peak <= BUFFERS && peak * WINDOW * WINDOW * 16 + (nest + 2) * WINDOW * WINDOW * 4 <= SCRATCH)
            w.peaks += peak
            return steps
        }

        /** Upper bound on the dash segments one stroked shape draws. */
        private fun dashSegments(shape: StyleShape, dash: List<Double>): Long {
            val len = when (shape) {
                is StyleShape.Rect -> 2 * (shape.w + shape.h)
                is StyleShape.Circle -> 2 * PI * shape.r
                is StyleShape.Ellipse -> 2 * PI * max(shape.rx, shape.ry)
                // shortcut: flattened curves run slightly short of their true length; 25% covers it, measure exactly if a style sits near the cap.
                is StyleShape.Path -> flattenPath(shape.d).sumOf { p -> (1 until p.pts.size).sumOf { k -> hypot(p.pts[k][0] - p.pts[k - 1][0], p.pts[k][1] - p.pts[k - 1][1]) } } * 1.25
            }
            val total = dash.sum()
            if (!len.isFinite() || !(total > 0.0)) return DASH_SEGMENTS + 1L
            val count = ceil(len / total)
            if (!count.isFinite() || count > DASH_SEGMENTS.toDouble()) return DASH_SEGMENTS + 1L
            return count.toLong() * dash.size
        }

        /** Rejects malformed or wildly out-of-range SVG path data at parse time so walkPath never fails during rendering. */
        private fun validatePath(d: String) {
            fun check(v: Double) = require(v.isFinite() && abs(v) <= 1e6)
            walkPath(
                d,
                object : PathSink {
                    override fun move(x: Double, y: Double) { check(x); check(y) }
                    override fun line(x: Double, y: Double) { check(x); check(y) }
                    override fun curve(pts: List<DoubleArray>) { for (p in pts) { check(p[0]); check(p[1]) } }
                    override fun arc(mx: Double, my: Double, rx: Double, ry: Double, cs: Double, sn: Double, t1: Double, dt: Double, px: Double, py: Double) {
                        for (v in doubleArrayOf(mx, my, rx, ry, cs, sn, t1, dt, px, py)) check(v)
                    }
                    override fun close() {}
                },
            )
        }

        private fun shapeKind(o: JSONObject): String {
            val kinds = (SHAPES + listOf("glyph", "pixel", "group")).filter { o.has(it) }
            require(kinds.size == 1)
            return kinds[0]
        }

        /** A shape's geometry; [o] may also hold other keys (checked by the caller). */
        private fun shape(o: JSONObject, kind: String): StyleShape {
            fun g(count: Int) = nums(o.get(kind), count, -200.0, 300.0)
            return when (kind) {
                "rect" -> {
                    val (x, y, w, h) = g(4)
                    require(w >= 0 && h >= 0)
                    val rx = if (!o.has("rx")) listOf(0.0, 0.0) else o.get("rx").let { r ->
                        if (r is JSONArray) nums(r, 2, -200.0, 300.0) else listOf(0.0, num(r, 0.0, 300.0))
                    }
                    StyleShape.Rect(x, y, w, h, rx[0], rx[1])
                }
                "circle" -> g(3).let { require(it[2] >= 0); StyleShape.Circle(it[0], it[1], it[2]) }
                "ellipse" -> g(4).let {
                    require(it[2] >= 0 && it[3] >= 0)
                    StyleShape.Ellipse(it[0], it[1], it[2], it[3], if (o.has("rotate")) num(o.get("rotate"), -360.0, 360.0) else 0.0)
                }
                else -> {
                    val d = o.get("path") as String
                    require(d.length <= 600 && pathRe.matches(d))
                    validatePath(d)
                    StyleShape.Path(d)
                }
            }
        }

        private fun geometryKeys(kind: String) = when (kind) {
            "rect" -> setOf("rect", "rx")
            "ellipse" -> setOf("ellipse", "rotate")
            else -> setOf(kind)
        }

        private fun layers(list: JSONArray, w: Walk, groupDepth: Int, inMask: Boolean): List<StyleLayer> {
            require(list.length() >= 1)
            return List(list.length()) { layer(list.get(it) as JSONObject, w, groupDepth, inMask) }
        }

        // Checks run in icon-style.ts checkLayer's order, so filters land in StyleBudget.peaks in the same order.
        private fun layer(o: JSONObject, w: Walk, groupDepth: Int, inMask: Boolean): StyleLayer {
            require(++w.count <= 48)
            val names = w.names
            val kind = shapeKind(o)
            val own = when (kind) {
                "glyph", "pixel" -> setOf(kind)
                "group" -> setOf(kind, "turn")
                else -> geometryKeys(kind) + setOf("fill", "stroke", "width", "dash", "cap")
            }
            require(o.keys().asSequence().all { it in own || it in COMMON })
            val shadow = if (!o.has("shadow")) null else (o.get("shadow") as JSONObject).let { s ->
                require(!o.has("blur"))
                s.only("dx", "dy", "blur", "color", "opacity")
                StyleShadow(
                    if (s.has("dx")) num(s.get("dx"), -54.0, 54.0) else 0.0,
                    if (s.has("dy")) num(s.get("dy"), -54.0, 54.0) else 0.0,
                    if (s.has("blur")) num(s.get("blur"), 0.0, 20.0) else 0.0,
                    color(s.get("color"), names, 0),
                    if (s.has("opacity")) num(s.get("opacity"), 0.0, 1.0) else 1.0,
                )
            }
            val hasFilter = o.has("filter")
            require(!(hasFilter && (o.has("blur") || shadow != null)))
            val effect = hasFilter || o.has("blur") || shadow != null
            require(!o.has("region") || effect)
            val linear = if (!o.has("space")) false else {
                require(hasFilter)
                when (o.get("space")) {
                    "sRGB" -> false
                    "linearRGB" -> true
                    else -> error("Unknown space")
                }
            }
            val region = if (o.has("region")) region(o.get("region")) else null
            var filter: List<StyleStep>? = null
            if (effect) {
                val factor = if (region == null && hasFilter) 1 else regionFactor(region)
                if (hasFilter) filter = filter(o.get("filter"), w, factor, groupDepth + if (inMask) 1 else 0)
                else {
                    require(++w.blurs <= BLURS)
                    w.cost += 4 * factor
                }
            }
            val clip = if (!o.has("clip")) null else (o.get("clip") as JSONObject).let { c ->
                val ck = shapeKind(c)
                require(ck in SHAPES)
                c.only(*geometryKeys(ck).toTypedArray())
                shape(c, ck)
            }
            val erase = o.has("erase")
            if (erase) {
                require(o.get("erase") == true && groupDepth > 0 && !o.has("blur") && shadow == null && clip == null && kind != "pixel" && kind != "group")
                require(!hasFilter && !o.has("mask") && !o.has("region") && !o.has("space"))
            }
            val mask = if (!o.has("mask")) null else {
                require(!inMask && ++w.masks <= MASKS)
                w.cost += 1
                val m = o.get("mask") as JSONObject
                require(!m.has("erase"))
                layer(m, w, groupDepth, true)
            }
            val k: StyleKind = when (kind) {
                "glyph" -> glyph(o.get("glyph") as JSONObject, names)
                "pixel" -> pixel(o.get("pixel") as JSONObject, names)
                "group" -> {
                    require(groupDepth < 3)
                    StyleKind.Group(layers(o.get("group") as JSONArray, w, groupDepth + 1, inMask))
                }
                else -> {
                    val geometry = shape(o, kind)
                    require(o.has("fill") || o.has("stroke"))
                    require(o.has("stroke") || !(o.has("width") || o.has("dash") || o.has("cap")))
                    val fill = if (o.has("fill")) paint(o.get("fill"), names, colorOnly = false, userOnly = false, w = w) else null
                    val stroke = if (o.has("stroke")) paint(o.get("stroke"), names, colorOnly = false, userOnly = false, w = w) else null
                    val dash = if (o.has("dash")) (o.get("dash") as JSONArray).let { a ->
                        require(a.length() in 1..4)
                        List(a.length()) { num(a.get(it), 0.0, 300.0).also { v -> require(v >= .25) } }
                    } else null
                    if (dash != null) require(dashSegments(geometry, dash) <= DASH_SEGMENTS)
                    StyleKind.Shape(
                        geometry, fill, stroke,
                        if (o.has("width")) num(o.get("width"), 0.0, 30.0) else 1.0,
                        dash,
                        when (if (o.has("cap")) o.get("cap") else "butt") {
                            "round" -> true
                            "butt" -> false
                            else -> error("Unknown cap")
                        },
                    )
                }
            }
            return StyleLayer(
                k,
                opacity = if (o.has("opacity")) num(o.get("opacity"), 0.0, 1.0) else 1.0,
                dx = if (o.has("dx")) num(o.get("dx"), -54.0, 54.0) else 0.0,
                dy = if (o.has("dy")) num(o.get("dy"), -54.0, 54.0) else 0.0,
                blur = if (o.has("blur")) num(o.get("blur"), 0.0, 20.0) else 0.0,
                shadow = shadow, clip = clip, erase = erase,
                turn = if (o.has("turn")) num(o.get("turn"), -360.0, 360.0) else 0.0,
                mask = mask, filter = filter, linear = linear, region = region,
            )
        }

        private fun glyph(o: JSONObject, names: Set<String>): StyleKind.Glyph {
            o.only("scale", "color", "detail", "split", "parts", "mode", "width", "round")
            val mode = if (o.has("mode")) o.get("mode") else "stroke"
            require(mode == "stroke" || mode == "blob" || mode == "outline")
            val blob = mode == "blob"
            val outline = mode == "outline"
            val width = if (o.has("width")) nums(o.get("width"), 3, -200.0, 300.0) else listOf(1.0, 0.0, 0.0)
            if (blob || outline) require(width[2] == 0.0 && !o.has("detail") && !o.has("split"))
            if (outline) require(width[0] in 0.0..8.0 && width[1] in 0.0..8.0)
            return StyleKind.Glyph(
                scale = num(o.get("scale"), 1.0, 4.0),
                color = paint(o.get("color"), names, colorOnly = blob || outline, userOnly = true),
                detail = if (o.has("detail")) paint(o.get("detail"), names, colorOnly = false, userOnly = true) else null,
                split = o.has("split") && o.get("split") as Boolean,
                parts = (if (o.has("parts")) o.get("parts") as String else "all").also { require(it in listOf("all", "outer", "inner")) },
                blob = blob,
                width = width,
                round = o.has("round") && o.get("round") as Boolean,
                outline = outline,
            )
        }

        private fun pixel(o: JSONObject, names: Set<String>): StyleKind.Pixel {
            o.only("width", "min", "base", "edge", "hi", "shade", "spark", "mark", "markShade", "outline")
            val w = nums(o.get("width"), 2, -200.0, 300.0)
            fun c(k: String) = color(o.get(k), names, 0)
            return StyleKind.Pixel(
                w[0], w[1], num(o.get("min"), 0.0, 4.0),
                c("base"), c("edge"), c("hi"), c("shade"), c("spark"), c("mark"), c("markShade"), c("outline"),
            )
        }

        // ---------- colour maths (JS semantics) ----------

        /** JS Math.round: halves toward +infinity. */
        private fun round(x: Double) = floor(x + 0.5)

        private fun ch(c: Int, shift: Int) = (c shr shift) and 255

        private fun rgb(r: Double, g: Double, b: Double) =
            OPAQUE or (round(r).toInt().coerceIn(0, 255) shl 16) or (round(g).toInt().coerceIn(0, 255) shl 8) or round(b).toInt().coerceIn(0, 255)

        private fun luma(c: Int) = (0.299 * ch(c, 16) + 0.587 * ch(c, 8) + 0.114 * ch(c, 0)) / 255

        private fun mix(a: Int, b: Int, t: Double): Int {
            fun m(s: Int) = ch(a, s) + (ch(b, s) - ch(a, s)) * t
            return rgb(m(16), m(8), m(0))
        }

        /** anvil b.ts `hslOf`. */
        internal fun hslOf(c: Int): DoubleArray {
            val r = ch(c, 16) / 255.0
            val g = ch(c, 8) / 255.0
            val b = ch(c, 0) / 255.0
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val l = (mx + mn) / 2
            val d = mx - mn
            if (d == 0.0) return doubleArrayOf(0.0, 0.0, l)
            val s = d / (1 - abs(2 * l - 1))
            val h = when (mx) {
                r -> ((g - b) / d + 6) % 6
                g -> (b - r) / d + 2
                else -> (r - g) / d + 4
            }
            return doubleArrayOf(h * 60, s, l)
        }

        /** anvil b.ts `hsl`. */
        internal fun hsl(h0: Double, s0: Double, l0: Double): Int {
            val h = ((h0 % 360) + 360) % 360
            val s = min(1.0, max(0.0, s0))
            val l = min(1.0, max(0.0, l0))
            val c = (1 - abs(2 * l - 1)) * s
            val x = c * (1 - abs((h / 60) % 2 - 1))
            val m = l - c / 2
            val (r, g, b) = when {
                h < 60 -> Triple(c, x, 0.0)
                h < 120 -> Triple(x, c, 0.0)
                h < 180 -> Triple(0.0, c, x)
                h < 240 -> Triple(0.0, x, c)
                h < 300 -> Triple(x, 0.0, c)
                else -> Triple(c, 0.0, x)
            }
            fun v(u: Double) = min(1.0, max(0.0, u)) * 255
            return rgb(v(r + m), v(g + m), v(b + m))
        }

        private fun StyleColor.Channel.of(v: Double) = min(max(v * mul + add, lo), hi)

        /** Evaluates [c] against a colour table that already holds `accent` and every earlier name. */
        fun eval(c: StyleColor, table: Map<String, Int>): Int = when (c) {
            is StyleColor.Hex -> c.rgb
            is StyleColor.Ref -> table.getValue(c.name)
            is StyleColor.Tint -> eval(c.c, table).let { v ->
                fun t(s: Int) = ch(v, s) * (1 - abs(c.a)) + 255 * max(0.0, c.a)
                rgb(t(16), t(8), t(0))
            }
            is StyleColor.Mix -> mix(eval(c.a, table), eval(c.b, table), c.t)
            is StyleColor.Hsl -> hslOf(eval(c.c, table)).let { (h, s, l) -> hsl(h + c.dh, c.s.of(s), c.l.of(l)) }
            is StyleColor.HueNear -> {
                val d = abs(hslOf(eval(c.c, table))[0] - c.centre) % 360
                if (min(d, 360 - d) < c.tol) eval(c.yes, table) else eval(c.no, table)
            }
            is StyleColor.Luma -> if (luma(eval(c.c, table)) > c.t) eval(c.above, table) else eval(c.below, table)
            is StyleColor.Darken -> {
                var v = eval(c.c, table)
                val toward = eval(c.toward, table)
                var n = 0
                while (luma(v) > c.max && n++ < 40) v = mix(v, toward, c.step)
                v
            }
        }
    }
}

// ---------- glyphs: part analysis (anvil b.ts) and pixel cells (anvil a.ts) ----------

/** A glyph from `icons/glyphs.json`, as plain data. */
class StyleGlyph(val size: Double, val shapes: List<Shape>) {
    class Shape(val tag: String, val attrs: Map<String, String>)

    companion object {
        fun from(o: JSONObject): StyleGlyph {
            val list = o.getJSONArray("shapes")
            return StyleGlyph(o.getDouble("size"), List(list.length()) { i ->
                val item = list.getJSONObject(i)
                val a = item.getJSONObject("attrs")
                Shape(item.getString("tag"), a.keys().asSequence().associateWith { a.get(it).toString() })
            })
        }
    }
}

/** One piece of a glyph: shape [shape], with path data [d] when it came from a `path`. */
data class GlyphPart(val shape: Int, val d: String?, val closed: Boolean, val inner: Boolean)

/** JS `Number(s)` for the strings glyph data holds. */
internal fun jsNum(s: String?): Double {
    if (s == null) return Double.NaN
    val t = s.trim()
    if (t.isEmpty()) return 0.0
    if (t.any { it.isLetter() && it != 'e' && it != 'E' }) return Double.NaN
    return t.toDoubleOrNull() ?: Double.NaN
}

/** Plain decimal text for a path number (no exponent, so parseSvgPathOps reads it). */
private fun fmt(v: Double): String = if (v == floor(v) && abs(v) < 1e15) v.toLong().toString() else v.toBigDecimal().stripTrailingZeros().toPlainString()

private val TOKEN = Regex("[a-zA-Z]|[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?")
private val FLAGS = Regex("^[01]\\d")
private val COUNTS = mapOf("m" to 2, "l" to 2, "h" to 1, "v" to 1, "c" to 6, "s" to 4, "q" to 4, "t" to 2, "a" to 7, "z" to 0)

internal class PathPiece(val d: String, val pts: List<DoubleArray>, val closed: Boolean)

/** anvil b.ts `pathPieces`: a path's subpaths, each with its points and control points. */
internal fun pathPieces(d: String): List<PathPiece> {
    val tokens = TOKEN.findAll(d).map { it.value }.toMutableList()
    class Piece(val parts: MutableList<String>, val pts: MutableList<DoubleArray>, var closed: Boolean)
    val pieces = mutableListOf<Piece>()
    var i = 0
    var cmd = ""
    var cx = 0.0
    var cy = 0.0
    var sx = 0.0
    var sy = 0.0
    var cur: Piece? = null
    fun num() = jsNum(tokens.getOrNull(i++))
    fun isCmd(t: String) = t.any { it in 'a'..'z' || it in 'A'..'Z' }
    while (i < tokens.size) {
        if (isCmd(tokens[i])) cmd = tokens[i++]
        else if (cmd.isEmpty()) break
        val lower = cmd.lowercase()
        val rel = cmd != cmd.uppercase()
        if (lower == "m") {
            val anchor = "M${fmt(BigDecimal(cx).setScale(3, RoundingMode.HALF_UP).toDouble())} ${fmt(BigDecimal(cy).setScale(3, RoundingMode.HALF_UP).toDouble())}m"
            val x = num()
            val y = num()
            val head = if (rel && pieces.isNotEmpty()) "$anchor${fmt(x)} ${fmt(y)}" else "M${fmt(if (rel) cx + x else x)} ${fmt(if (rel) cy + y else y)}"
            cx = if (rel) cx + x else x
            cy = if (rel) cy + y else y
            sx = cx
            sy = cy
            cur = Piece(mutableListOf(head), mutableListOf(doubleArrayOf(cx, cy)), false).also { pieces += it }
            cmd = if (rel) "l" else "L"
            continue
        }
        val p = cur ?: break
        if (lower == "z") {
            p.parts += "Z"
            p.closed = true
            cx = sx
            cy = sy
            cmd = ""
            continue
        }
        if (lower == "a") {
            for (k in intArrayOf(3, 4)) {
                val t = tokens.getOrNull(i + k)
                if (t != null && FLAGS.containsMatchIn(t)) {
                    tokens[i + k] = t.substring(1)
                    tokens.add(i + k, t.substring(0, 1))
                }
            }
        }
        val n = COUNTS[lower] ?: break
        val args = DoubleArray(n) { num() }
        if (args.any { !it.isFinite() }) break
        p.parts += cmd + args.joinToString(" ") { fmt(it) }
        fun pt(x: Double, y: Double) = if (rel) doubleArrayOf(cx + x, cy + y) else doubleArrayOf(x, y)
        when (lower) {
            "h" -> cx = if (rel) cx + args[0] else args[0]
            "v" -> cy = if (rel) cy + args[0] else args[0]
            "a" -> pt(args[5], args[6]).let { cx = it[0]; cy = it[1] }
            else -> {
                var k = 0
                while (k < n - 2) {
                    p.pts += pt(args[k], args[k + 1])
                    k += 2
                }
                pt(args[n - 2], args[n - 1]).let { cx = it[0]; cy = it[1] }
            }
        }
        p.pts += doubleArrayOf(cx, cy)
    }
    return pieces.map { PathPiece(it.parts.joinToString(""), it.pts, it.closed) }
}

/** anvil b.ts `analyse`: every piece of [g], whether it is closed, and whether it is an inner part. */
fun analyseGlyph(g: StyleGlyph): List<GlyphPart> {
    val tol = g.size * .035
    class P(val shape: Int, val d: String?, val box: DoubleArray, val closed: Boolean)
    val parts = mutableListOf<P>()
    g.shapes.forEachIndexed { index, shape ->
        fun n(k: String) = jsNum(shape.attrs[k] ?: "0")
        when (shape.tag) {
            "path" -> for (p in pathPieces(shape.attrs["d"] ?: "")) {
                val f = p.pts.first()
                val l = p.pts.last()
                parts += P(index, p.d, doubleArrayOf(p.pts.minOf { it[0] }, p.pts.minOf { it[1] }, p.pts.maxOf { it[0] }, p.pts.maxOf { it[1] }),
                    p.closed || hypot(f[0] - l[0], f[1] - l[1]) < tol)
            }
            "rect" -> parts += P(index, null, doubleArrayOf(n("x"), n("y"), n("x") + n("width"), n("y") + n("height")), true)
            else -> {
                val rx = if (shape.tag == "circle") n("r") else n("rx")
                val ry = if (shape.tag == "circle") n("r") else n("ry")
                parts += P(index, null, doubleArrayOf(n("cx") - rx, n("cy") - ry, n("cx") + rx, n("cy") + ry), true)
            }
        }
    }
    fun area(b: DoubleArray) = (b[2] - b[0]) * (b[3] - b[1])
    fun inside(b: DoubleArray, o: DoubleArray) = b[0] >= o[0] - tol && b[1] >= o[1] - tol && b[2] <= o[2] + tol && b[3] <= o[3] + tol
    val held = parts.map { p -> parts.any { o -> o !== p && o.closed && area(o.box) > area(p.box) * 1.3 && inside(p.box, o.box) } }
    if (held.any { it }) return parts.mapIndexed { i, p -> GlyphPart(p.shape, p.d, p.closed, held[i]) }
    val all = DoubleArray(4) { k ->
        val v = parts.map { it.box[k] }
        if (k < 2) v.minOrNull() ?: Double.POSITIVE_INFINITY else v.maxOrNull() ?: Double.NEGATIVE_INFINITY
    }
    val edge = g.size * .1
    val inner = parts.map { p -> p.box[0] - all[0] > edge && p.box[1] - all[1] > edge && all[2] - p.box[2] > edge && all[3] - p.box[3] > edge }
    val none = inner.all { it }
    return parts.mapIndexed { i, p -> GlyphPart(p.shape, p.d, p.closed, inner[i] && !none) }
}

private class Poly(val pts: List<DoubleArray>, val closed: Boolean)

/** anvil a.ts `parseTransform`: SVG matrix(a b c d e f). */
internal fun parseTransform(value: String?): DoubleArray {
    if (value.isNullOrEmpty()) return doubleArrayOf(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
    val paren = value.indexOf('(')
    val name = if (paren >= 0) value.substring(0, paren) else value.dropLast(1)
    val n = Regex("[+-]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][+-]?\\d+)?").findAll(value).map { it.value.toDouble() }.toList()
    return when (name) {
        "matrix" -> { require(n.size == 6); n.toDoubleArray() }
        "translate" -> doubleArrayOf(1.0, 0.0, 0.0, 1.0, n.getOrElse(0) { 0.0 }, n.getOrElse(1) { 0.0 })
        "scale" -> doubleArrayOf(n.getOrElse(0) { 1.0 }, 0.0, 0.0, n.getOrElse(1) { n.getOrElse(0) { 1.0 } }, 0.0, 0.0)
        "rotate" -> rotation(n.getOrElse(0) { 0.0 }, n.getOrElse(1) { 0.0 }, n.getOrElse(2) { 0.0 })
        else -> error("Invalid transform")
    }
}

/** SVG `rotate(deg cx cy)` as matrix(a b c d e f). */
internal fun rotation(deg: Double, cx: Double, cy: Double): DoubleArray {
    val a = deg * PI / 180
    val c = cos(a)
    val sn = sin(a)
    return doubleArrayOf(c, sn, -sn, c, cx - c * cx + sn * cy, cy - sn * cx - c * cy)
}

private val NUM_AT = Regex("[+-]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][+-]?\\d+)?")

/** One SVG path's segments, absolute, with arcs already in centre form (SVG spec F.6.5). icon-style.ts `PathSink`. */
internal interface PathSink {
    fun move(x: Double, y: Double)
    fun line(x: Double, y: Double)
    /** Cubic or quadratic Bezier: `pts[0]` is the current point. */
    fun curve(pts: List<DoubleArray>)
    /** Ellipse centre, radii, rotation cos/sin, start angle and sweep, then the end point. */
    fun arc(mx: Double, my: Double, rx: Double, ry: Double, cs: Double, sn: Double, t1: Double, dt: Double, px: Double, py: Double)
    fun close()
}

/** icon-style.ts `walkPath`: every command of [d], relative forms, implicit repeats and packed arc flags. Throws on a malformed path. */
internal fun walkPath(d: String, sink: PathSink) {
    var i = 0
    var cmd = ' '
    var x = 0.0
    var y = 0.0
    var sx = 0.0
    var sy = 0.0
    var cx = 0.0
    var cy = 0.0
    var prev = ' '
    fun skip() { while (i < d.length && (d[i].isWhitespace() || d[i] == ',')) i++ }
    fun num(): Double {
        skip()
        val m = NUM_AT.find(d, i)?.takeIf { it.range.first == i } ?: error("Invalid path")
        i = m.range.last + 1
        return m.value.toDouble()
    }
    fun flag(): Boolean {
        skip()
        val f = d.getOrNull(i++)
        require(f == '0' || f == '1')
        return f == '1'
    }
    fun to(px: Double, py: Double) {
        sink.line(px, py)
        x = px
        y = py
    }
    while (true) {
        skip()
        if (i >= d.length) break
        if (d[i] in 'A'..'Z' || d[i] in 'a'..'z') cmd = d[i++]
        else require(cmd != ' ')
        val rel = cmd.isLowerCase()
        val c = cmd.uppercaseChar()
        val ox = if (rel) x else 0.0
        val oy = if (rel) y else 0.0
        when (c) {
            'M' -> {
                x = num() + ox; sx = x
                y = num() + oy; sy = y
                sink.move(x, y)
                cmd = if (rel) 'l' else 'L'
            }
            'L' -> { val px = num() + ox; to(px, num() + oy) }
            'H' -> to(num() + ox, y)
            'V' -> to(x, num() + oy)
            'Z' -> { sink.close(); x = sx; y = sy; cmd = ' ' }
            'C', 'S' -> {
                val c1 = if (c == 'S') (if (prev == 'C' || prev == 'S') doubleArrayOf(2 * x - cx, 2 * y - cy) else doubleArrayOf(x, y))
                    else doubleArrayOf(num() + ox, num() + oy)
                val c2 = doubleArrayOf(num() + ox, num() + oy)
                val p = doubleArrayOf(num() + ox, num() + oy)
                sink.curve(listOf(doubleArrayOf(x, y), c1, c2, p))
                x = p[0]; y = p[1]
                cx = c2[0]; cy = c2[1]
            }
            'Q', 'T' -> {
                val c1 = if (c == 'T') (if (prev == 'Q' || prev == 'T') doubleArrayOf(2 * x - cx, 2 * y - cy) else doubleArrayOf(x, y))
                    else doubleArrayOf(num() + ox, num() + oy)
                val p = doubleArrayOf(num() + ox, num() + oy)
                sink.curve(listOf(doubleArrayOf(x, y), c1, p))
                x = p[0]; y = p[1]
                cx = c1[0]; cy = c1[1]
            }
            'A' -> {
                var rx = abs(num())
                var ry = abs(num())
                val phi = num() * PI / 180
                val large = flag()
                val sweep = flag()
                val px = num() + ox
                val py = num() + oy
                if (rx == 0.0 || ry == 0.0) to(px, py)
                else if (px != x || py != y) { // SVG spec F.6.5: endpoint to centre parameterisation
                    val cs = cos(phi)
                    val sn = sin(phi)
                    val dx = (x - px) / 2
                    val dy = (y - py) / 2
                    val x1 = cs * dx + sn * dy
                    val y1 = -sn * dx + cs * dy
                    val lam = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry)
                    if (lam > 1) { rx *= sqrt(lam); ry *= sqrt(lam) }
                    val sq = max(0.0, (rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1) / (rx * rx * y1 * y1 + ry * ry * x1 * x1))
                    val co = (if (large == sweep) -1 else 1) * sqrt(sq)
                    val ccx = co * rx * y1 / ry
                    val ccy = -co * ry * x1 / rx
                    val mx = cs * ccx - sn * ccy + (x + px) / 2
                    val my = sn * ccx + cs * ccy + (y + py) / 2
                    val t1 = atan2((y1 - ccy) / ry, (x1 - ccx) / rx)
                    var dt = atan2((-y1 - ccy) / ry, (-x1 - ccx) / rx) - t1
                    if (sweep && dt < 0) dt += 2 * PI
                    if (!sweep && dt > 0) dt -= 2 * PI
                    sink.arc(mx, my, rx, ry, cs, sn, t1, dt, px, py)
                    x = px
                    y = py
                }
            }
            else -> error("Invalid path")
        }
        if (c != 'C' && c != 'S' && c != 'Q' && c != 'T') { cx = x; cy = y }
        prev = c
    }
}

internal fun bezierAt(all: List<DoubleArray>, t: Double): DoubleArray {
    var p = all
    while (p.size > 1) p = p.drop(1).mapIndexed { j, q -> doubleArrayOf(p[j][0] + (q[0] - p[j][0]) * t, p[j][1] + (q[1] - p[j][1]) * t) }
    return p[0]
}

/** anvil a.ts `flattenPath`: path data as polylines (curves in 16 steps, arcs in π/16 steps). */
private fun flattenPath(d: String): List<Poly> {
    val out = mutableListOf<Poly>()
    var cur = mutableListOf<DoubleArray>()
    var x = 0.0
    var y = 0.0
    var sx = 0.0
    var sy = 0.0
    fun end() {
        if (cur.isNotEmpty()) out += Poly(cur, false)
        cur = mutableListOf()
    }
    fun to(px: Double, py: Double) {
        if (cur.isEmpty()) cur += doubleArrayOf(x, y)
        cur += doubleArrayOf(px, py)
        x = px
        y = py
    }
    walkPath(d, object : PathSink {
        override fun move(x0: Double, y0: Double) { end(); x = x0; sx = x0; y = y0; sy = y0 }
        override fun line(x: Double, y: Double) = to(x, y)
        override fun curve(pts: List<DoubleArray>) { for (k in 1..16) bezierAt(pts, k / 16.0).let { to(it[0], it[1]) } }
        override fun arc(mx: Double, my: Double, rx: Double, ry: Double, cs: Double, sn: Double, t1: Double, dt: Double, px: Double, py: Double) {
            val steps = max(2.0, ceil(abs(dt) / (PI / 16))).toInt()
            for (k in 1..steps) {
                val a = t1 + dt * k / steps
                if (k == steps) to(px, py)
                else to(mx + rx * cos(a) * cs - ry * sin(a) * sn, my + rx * cos(a) * sn + ry * sin(a) * cs)
            }
        }
        override fun close() {
            if (cur.isNotEmpty()) {
                to(sx, sy)
                out += Poly(cur, true)
                cur = mutableListOf()
            }
            x = sx
            y = sy
        }
    })
    end()
    return out
}

/** Tight bounds `[x0, y0, x1, y1]` of a path's geometry, as Skia's computeTightBounds gives them (icon-style.ts `pathBox`). */
internal fun pathBox(d: String): DoubleArray? {
    var b: DoubleArray? = null
    fun add(x: Double, y: Double) { b = growBox(b, x, y) }
    walkPath(d, object : PathSink {
        override fun move(x: Double, y: Double) = add(x, y)
        override fun line(x: Double, y: Double) = add(x, y)
        override fun curve(pts: List<DoubleArray>) {
            pts.last().let { add(it[0], it[1]) }
            for (k in 0..1) { // roots of the derivative on each axis
                val p = pts.map { it[k] }
                val ts = mutableListOf<Double>()
                if (p.size == 3) {
                    val den = p[0] - 2 * p[1] + p[2]
                    if (den != 0.0) ts += (p[0] - p[1]) / den
                } else {
                    val a = -p[0] + 3 * p[1] - 3 * p[2] + p[3]
                    val bb = 2 * (p[0] - 2 * p[1] + p[2])
                    val c = p[1] - p[0]
                    if (abs(a) < 1e-12) { if (bb != 0.0) ts += -c / bb }
                    else {
                        val disc = bb * bb - 4 * a * c
                        if (disc >= 0) { val r = sqrt(disc); ts += (-bb + r) / (2 * a); ts += (-bb - r) / (2 * a) }
                    }
                }
                for (t in ts) if (t > 0 && t < 1) bezierAt(pts, t).let { add(it[0], it[1]) }
            }
        }
        override fun arc(mx: Double, my: Double, rx: Double, ry: Double, cs: Double, sn: Double, t1: Double, dt: Double, px: Double, py: Double) {
            add(px, py)
            val a0 = atan2(-ry * sn, rx * cs)
            val a1 = atan2(ry * cs, rx * sn)
            for (a in doubleArrayOf(a0, a0 + PI, a1, a1 + PI)) {
                val along = (((if (dt > 0) a - t1 else t1 - a) % (2 * PI)) + 2 * PI) % (2 * PI)
                if (along <= abs(dt)) add(mx + rx * cos(a) * cs - ry * sin(a) * sn, my + rx * cos(a) * sn + ry * sin(a) * cs)
            }
        }
        override fun close() {}
    })
    return b
}

internal fun growBox(b: DoubleArray?, x: Double, y: Double): DoubleArray =
    if (b == null) doubleArrayOf(x, y, x, y) else doubleArrayOf(min(b[0], x), min(b[1], y), max(b[2], x), max(b[3], y))

internal fun unionBox(a: DoubleArray?, b: DoubleArray?): DoubleArray? = if (a == null) b else if (b == null) a else growBox(growBox(a, b[0], b[1]), b[2], b[3])

/** The box around [b]'s four corners mapped through SVG matrix [m]. */
internal fun mapBox(m: DoubleArray, b: DoubleArray?): DoubleArray? {
    if (b == null) return null
    var o: DoubleArray? = null
    for ((x, y) in listOf(b[0] to b[1], b[2] to b[1], b[0] to b[3], b[2] to b[3])) o = growBox(o, m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5])
    return o
}

private fun ellipsePts(cx: Double, cy: Double, rx: Double, ry: Double) =
    List(49) { k -> doubleArrayOf(cx + rx * cos(k * PI / 24), cy + ry * sin(k * PI / 24)) }

/** anvil a.ts `shapePolys`: one glyph shape as polylines in glyph units, after its own transform. */
private fun shapePolys(s: StyleGlyph.Shape, m: DoubleArray): List<Poly> {
    val a = s.attrs
    fun n(k: String, dflt: Double = 0.0) = if (a[k] == null) dflt else jsNum(a[k])
    val polys = when (s.tag) {
        "path" -> flattenPath(a["d"] ?: "")
        "circle" -> listOf(Poly(ellipsePts(n("cx"), n("cy"), n("r"), n("r")), true))
        "ellipse" -> listOf(Poly(ellipsePts(n("cx"), n("cy"), n("rx"), n("ry")), true))
        "rect" -> {
            val x = n("x")
            val y = n("y")
            val w = n("width")
            val h = n("height")
            val rx = min(w / 2, n("rx", n("ry")))
            val ry = min(h / 2, n("ry", n("rx")))
            val pts = mutableListOf<DoubleArray>()
            fun corner(ccx: Double, ccy: Double, from: Int) {
                for (k in 0..8) {
                    val t = (from + k / 8.0) * PI / 2
                    pts += doubleArrayOf(ccx + rx * cos(t), ccy + ry * sin(t))
                }
            }
            corner(x + w - rx, y + ry, 3)
            corner(x + w - rx, y + h - ry, 0)
            corner(x + rx, y + h - ry, 1)
            corner(x + rx, y + ry, 2)
            pts += pts[0]
            listOf(Poly(pts, true))
        }
        else -> error("Invalid primitive")
    }
    return polys.map { p -> Poly(p.pts.map { (px, py) -> doubleArrayOf(m[0] * px + m[2] * py + m[4], m[1] * px + m[3] * py + m[5]) }, p.closed) }
}

/** anvil a.ts `glyphCells`: which cells of a [size]² grid of [cell]-unit cells the glyph (placed at scale 2.6) covers; `[row][column]`. */
fun glyphCells(g: StyleGlyph, weight: Double, size: Int = 36, cell: Double = 3.0): Array<BooleanArray> {
    val unit = 2.6 * 24 / g.size
    val off = 54 - 12 * 2.6
    class S(val polys: List<Poly>, val hw: Double, val cap: String, val fill: Boolean, val evenOdd: Boolean)
    val shapes = g.shapes.map { s ->
        val m = parseTransform(s.attrs["transform"])
        val sw = jsNum(s.attrs["stroke-width"] ?: "1") * weight / 2 * sqrt(abs(m[0] * m[3] - m[1] * m[2]))
        require(sw.isFinite())
        S(shapePolys(s, m), if ((s.attrs["stroke"] ?: "none") != "none") sw / 2 else 0.0, s.attrs["stroke-linecap"] ?: "butt",
            s.attrs["fill"] != "none", s.attrs["fill-rule"] == "evenodd")
    }
    fun onStroke(px: Double, py: Double, s: S): Boolean {
        for (poly in s.polys) {
            val pts = poly.pts
            for (k in 1 until pts.size) {
                val (ax, ay) = pts[k - 1]
                val (bx, by) = pts[k]
                val dx = bx - ax
                val dy = by - ay
                val len2 = dx * dx + dy * dy
                val t = if (len2 != 0.0) ((px - ax) * dx + (py - ay) * dy) / len2 else 0.0
                val capped = !poly.closed && ((t < 0 && k == 1) || (t > 1 && k == pts.size - 1))
                if ((capped || len2 == 0.0) && s.cap == "butt") continue
                val tc = max(0.0, min(1.0, t))
                val qx = ax + dx * tc - px
                val qy = ay + dy * tc - py
                if (capped && s.cap == "square") {
                    val len = sqrt(len2).takeIf { it != 0.0 } ?: 1.0
                    val along = abs(t - tc) * len
                    val perp = abs((px - ax) * dy - (py - ay) * dx) / len
                    if (along <= s.hw && (if (len2 != 0.0) perp else hypot(qx, qy)) <= s.hw) return true
                } else if (qx * qx + qy * qy <= s.hw * s.hw) return true
            }
        }
        return false
    }
    fun inFill(px: Double, py: Double, s: S): Boolean {
        var wind = 0
        for (poly in s.polys) {
            val pts = poly.pts
            val ring = if (pts.size == 1) pts else pts + listOf(pts[0]) // fills close open subpaths
            for (k in 1 until ring.size) {
                val (ax, ay) = ring[k - 1]
                val (bx, by) = ring[k]
                if ((ay <= py) != (by <= py)) {
                    val xh = ax + (py - ay) * (bx - ax) / (by - ay)
                    if (xh > px) wind += if (by > ay) 1 else -1
                }
            }
        }
        return if (s.evenOdd) wind % 2 != 0 else wind != 0
    }
    return Array(size) { j ->
        BooleanArray(size) { i ->
            val px = ((i + .5) * cell - off) / unit
            val py = ((j + .5) * cell - off) / unit
            shapes.any { s -> (s.hw > 0 && onStroke(px, py, s)) || (s.fill && inFill(px, py, s)) }
        }
    }
}

/** Cell roles of a pixel layer, `[row][column]`. */
enum class PixelRole { NONE, BASE, EDGE, HI, SHADE, SPARK, MARK, MARK_SHADE, OUTLINE }

/** anvil a.ts `pixel`: the 36 × 36 cells of a pixel layer for a set's [radius] and [weight]. */
fun pixelCells(p: StyleKind.Pixel, g: StyleGlyph, radius: Double, weight: Double): Array<Array<PixelRole>> {
    val n = 36
    val r = floor(radius / 6 + 0.5).toInt()
    fun inside(i: Int, j: Int, inset: Int): Boolean {
        val lo = 1.0 + inset
        val hi = n - 1.0 - inset
        val rr = max(0, r - inset).toDouble()
        val x = i + .5
        val y = j + .5
        if (x < lo || x > hi || y < lo || y > hi) return false
        val dx = max(max(lo + rr - x, 0.0), x - (hi - rr))
        val dy = max(max(lo + rr - y, 0.0), y - (hi - rr))
        return dx * dx + dy * dy <= rr * rr + .01
    }
    val cells = Array(n) { j ->
        Array(n) { i ->
            when {
                !inside(i, j, 0) -> PixelRole.NONE
                !inside(i, j, 1) -> PixelRole.EDGE
                !inside(i - 1, j, 1) || !inside(i, j - 1, 1) -> PixelRole.HI
                !inside(i + 1, j, 1) || !inside(i, j + 1, 1) -> PixelRole.SHADE
                else -> PixelRole.BASE
            }
        }
    }
    val o = 2 + max(0, r - 1)
    fun spark(points: List<Pair<Int, Int>>, role: PixelRole) {
        for ((i, j) in points) if (cells.getOrNull(j)?.getOrNull(i) == PixelRole.BASE) cells[j][i] = role
    }
    spark(listOf(o + 1 to 2, o + 2 to 2, 2 to o + 1, 2 to o + 2), PixelRole.HI)
    spark(listOf(n - 3 to n - o - 3, n - 3 to n - o - 2, n - o - 3 to n - 3, n - o - 2 to n - 3), PixelRole.SPARK)
    val mark = glyphCells(g, max(weight * p.mul + p.add, p.min), n, 3.0)
    fun on(i: Int, j: Int) = mark.getOrNull(j)?.getOrNull(i) == true
    for (j in 0 until n) for (i in 0 until n) {
        if (on(i, j)) cells[j][i] = if (on(i + 1, j + 1)) PixelRole.MARK else PixelRole.MARK_SHADE
        else if ((-1..1).any { dj -> (-1..1).any { di -> on(i + di, j + dj) } }) cells[j][i] = PixelRole.OUTLINE
    }
    return cells
}
