package dev.vulcanlauncher.alloy.model

/**
 * Geometry bounds of a style's layers for one glyph and theme, for box filter regions. Matches `contentBox`,
 * `placedBox` and `filterRegion` in src/engine/icon-style.ts number for number. Boxes are `[x0, y0, x1, y1]`.
 */
class StyleBounds(private val glyph: StyleGlyph, private val radius: Double, private val weight: Double) {
    private val parts by lazy { analyseGlyph(glyph) }

    /** The glyph shapes a glyph layer draws, each with its piece's path data when it is one piece of a path. */
    fun glyphShapes(g: StyleKind.Glyph): List<Pair<StyleGlyph.Shape, String?>> =
        if (g.parts == "all" && !g.blob) glyph.shapes.map { it to null }
        else parts.filter { g.parts == "all" || it.inner == (g.parts == "inner") }.map { glyph.shapes[it.shape] to it.d }

    /** Bounds of a layer's geometry in its own frame, before its dx/dy: no strokes, clips, masks or effects; erase layers left out. */
    fun contentBox(l: StyleLayer): DoubleArray? = when (val k = l.kind) {
        is StyleKind.Glyph -> {
            val s = k.scale
            val o = 54 - 12 * s
            val u = 24 / glyph.size
            var b: DoubleArray? = null
            for ((sh, d) in glyphShapes(k)) {
                val own = mapBox(parseTransform(sh.attrs["transform"]), shapeBox(sh, d))
                b = unionBox(b, mapBox(doubleArrayOf(s, 0.0, 0.0, s, o, o), mapBox(doubleArrayOf(u, 0.0, 0.0, u, 0.0, 0.0), own)))
            }
            b
        }
        is StyleKind.Pixel -> {
            var b: DoubleArray? = null
            pixelCells(k, glyph, radius, weight).forEachIndexed { j, row ->
                row.forEachIndexed { i, r -> if (r != PixelRole.NONE) b = unionBox(b, doubleArrayOf(i * 3.0, j * 3.0, (i + 1) * 3.0, (j + 1) * 3.0)) }
            }
            b
        }
        is StyleKind.Group -> k.layers.filter { !it.erase }.fold(null as DoubleArray?) { b, c -> unionBox(b, placedBox(c)) }
        is StyleKind.Shape -> when (val s = k.shape) {
            is StyleShape.Rect -> doubleArrayOf(s.x, s.y, s.x + s.w, s.y + s.h)
            is StyleShape.Circle -> doubleArrayOf(s.cx - s.r, s.cy - s.r, s.cx + s.r, s.cy + s.r)
            is StyleShape.Ellipse -> doubleArrayOf(s.cx - s.rx, s.cy - s.ry, s.cx + s.rx, s.cy + s.ry)
                .let { if (s.rotate != 0.0) mapBox(rotation(s.rotate, s.cx, s.cy), it) else it }
            is StyleShape.Path -> pathBox(s.d)
        }
    }

    /** A layer's bounds in its parent's frame: after its dx/dy and turn. */
    fun placedBox(l: StyleLayer): DoubleArray? {
        var b = contentBox(l)
        if (b != null && (l.dx != 0.0 || l.dy != 0.0)) b = doubleArrayOf(b[0] + l.dx, b[1] + l.dy, b[2] + l.dx, b[3] + l.dy)
        return if (l.turn != 0.0) mapBox(rotation(l.turn, 54.0, 54.0), b) else b
    }

    /** The filter region `[x, y, w, h]` of a layer with a filter, blur or shadow, in its frame; null when empty (the layer draws nothing). */
    fun region(l: StyleLayer): DoubleArray? {
        val r = l.region ?: return if (l.filter != null) doubleArrayOf(0.0, 0.0, 108.0, 108.0) else doubleArrayOf(-64.0, -64.0, 236.0, 236.0)
        if (r !is StyleRegion.Box) return doubleArrayOf(0.0, 0.0, 108.0, 108.0)
        val b = contentBox(l) ?: return null
        if (!(b[2] > b[0]) || !(b[3] > b[1])) return null
        val bw = b[2] - b[0]
        val bh = b[3] - b[1]
        // SVG objectBoundingBox arithmetic, then clipped to the working window [-64, 172].
        var x = b[0] + l.dx + r.x * bw
        var y = b[1] + l.dy + r.y * bh
        var w = r.w * bw
        var h = r.h * bh
        if (x < -64) { w -= -64 - x; x = -64.0 }
        if (y < -64) { h -= -64 - y; y = -64.0 }
        w = minOf(w, 172 - x)
        h = minOf(h, 172 - y)
        return if (w > 0 && h > 0) doubleArrayOf(x, y, w, h) else null
    }

    private fun shapeBox(sh: StyleGlyph.Shape, d: String?): DoubleArray? {
        fun n(k: String) = jsNum(sh.attrs[k] ?: "0")
        return when (sh.tag) {
            "path" -> pathBox(d ?: sh.attrs["d"] ?: "")
            "rect" -> doubleArrayOf(n("x"), n("y"), n("x") + n("width"), n("y") + n("height"))
            else -> {
                val rx = if (sh.tag == "circle") n("r") else n("rx")
                val ry = if (sh.tag == "circle") n("r") else n("ry")
                doubleArrayOf(n("cx") - rx, n("cy") - ry, n("cx") + rx, n("cy") + ry)
            }
        }
    }
}
