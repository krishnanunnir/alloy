package dev.vulcanlauncher.alloy.model

/** Optional cache for source-independent filter node outputs (exact float buffers). */
internal interface StyleFilterCache {
    fun getFloat(key: String): FloatArray?
    fun putFloat(key: String, data: FloatArray)
}

/** Runs a layer's filter graph (docs/ICON-STYLES.md, "Filters") over one region, as Chrome's software renderer does. */
internal object StyleFilterPlan {
    /**
     * The graph's last result for [source] (premultiplied sRGB, 8-bit values), in sRGB. With [linear] the graph runs in
     * linearRGB: the source is converted and rounded to 8 bits (a matrix reading S directly gets the unrounded value,
     * as Skia fuses the two), colours are converted, and the result is converted back without rounding.
     */
    fun run(
        steps: List<StyleStep>,
        f: StyleFilters,
        source: FloatArray,
        linear: Boolean,
        color: (StyleColor) -> Int,
        cache: StyleFilterCache? = null,
        cancelCheck: (() -> Unit)? = null,
    ): FloatArray {
        val last = IconStyle.schedule(steps).last
        // shortcut: a linearRGB flood or light colour is rounded to 8 bits after conversion; carry floats if a style needs dark linear colours.
        fun rgb(c: StyleColor): Int {
            val v = color(c) and 0xffffff
            if (!linear) return v
            return (0..2).fold(0) { acc, k ->
                val ch = (v shr (16 - 8 * k)) and 255
                acc or (((StyleFilters.toLinear(ch / 255f) * 255 + .5f).toInt()) shl (16 - 8 * k))
            }
        }

        val out = arrayOfNulls<FloatArray>(steps.size)
        val keys = if (cache != null) arrayOfNulls<String>(steps.size) else null
        val needed = BooleanArray(steps.size) { true }

        if (cache != null) {
            val independent = BooleanArray(steps.size)
            val desc = arrayOfNulls<String>(steps.size)
            for (k in steps.indices) {
                val t = steps[k]
                val ind = when (t) {
                    is StyleStep.Noise, is StyleStep.Flood -> true
                    is StyleStep.Matrix -> t.input >= 0 && independent[t.input]
                    is StyleStep.Blur -> t.input >= 0 && independent[t.input]
                    is StyleStep.Light -> t.input >= 0 && independent[t.input]
                    is StyleStep.Offset -> t.input >= 0 && independent[t.input]
                    is StyleStep.Warp -> t.input >= 0 && t.map >= 0 && independent[t.input] && independent[t.map]
                    is StyleStep.Comp -> t.a >= 0 && t.b >= 0 && independent[t.a] && independent[t.b]
                    is StyleStep.Math -> t.a >= 0 && t.b >= 0 && independent[t.a] && independent[t.b]
                }
                independent[k] = ind
                if (ind) desc[k] = describeStep(t, desc, ::rgb)
            }
            val boundary = BooleanArray(steps.size)
            if (independent.last()) boundary[steps.lastIndex] = true
            for (k in steps.indices) if (!independent[k]) {
                forEachInput(steps[k]) { inp -> if (inp >= 0 && independent[inp]) boundary[inp] = true }
            }
            val env = "sf|${f.width}|${f.height}|${f.pixelsPerUnit.toBits()}|${f.phaseX.toBits()}|${f.phaseY.toBits()}|$linear|"
            for (k in steps.indices) if (boundary[k] && steps[k] !is StyleStep.Flood) {
                val key = env + desc[k]
                keys!![k] = key
                cache.getFloat(key)?.let { out[k] = it }
            }
            // Only compute steps reachable from the output without crossing a cache hit.
            needed.fill(false)
            if (out[steps.lastIndex] == null) {
                needed[steps.lastIndex] = true
                for (k in steps.lastIndex downTo 0) if (needed[k]) {
                    forEachInput(steps[k]) { inp -> if (inp >= 0 && out[inp] == null) needed[inp] = true }
                }
            }
        }

        var fused: FloatArray? = null
        var s: FloatArray? = null
        var a: FloatArray? = null
        fun sourceImg(): FloatArray = s ?: (if (linear) StyleFilters.convert(source, StyleFilters::toLinear, quantize = true) else source).also { s = it }
        fun fusedImg(): FloatArray = fused ?: (if (linear) StyleFilters.convert(source, StyleFilters::toLinear, quantize = false) else source).also { fused = it }
        fun get(i: Int): FloatArray = when (i) {
            StyleStep.S -> sourceImg()
            StyleStep.A -> a ?: f.alpha(sourceImg()).also { a = it }
            else -> out[i]!!
        }

        steps.forEachIndexed { k, t ->
            if (!needed[k]) return@forEachIndexed
            cancelCheck?.invoke()
            val res = when (t) {
                is StyleStep.Noise -> f.turbulence(t.fx, t.fy, t.octaves, t.seed, t.fractal)
                is StyleStep.Matrix -> f.colorMatrix(if (t.input == StyleStep.S) fusedImg() else get(t.input), FloatArray(20) { t.m[it].toFloat() })
                is StyleStep.Blur -> f.blur(get(t.input), t.sd, alphaOnly = t.input == StyleStep.A)
                is StyleStep.Light -> f.diffuseLighting(get(t.input), t.height, t.azimuth, t.elevation, t.gain, rgb(t.color), clampEdges = true)
                is StyleStep.Warp -> f.displacementMap(get(t.input), get(t.map), t.scale, StyleFilters.Channel.entries[t.x], StyleFilters.Channel.entries[t.y])
                is StyleStep.Offset -> f.offset(get(t.input), t.dx, t.dy)
                is StyleStep.Flood -> f.flood(rgb(t.color), t.opacity.toFloat())
                is StyleStep.Comp -> f.composite(get(t.a), get(t.b), when (t.op) {
                    "over" -> StyleFilters.Op.OVER
                    "in" -> StyleFilters.Op.IN
                    "out" -> StyleFilters.Op.OUT
                    else -> StyleFilters.Op.MULTIPLY
                })
                is StyleStep.Math -> f.composite(get(t.a), get(t.b), StyleFilters.Op.ARITHMETIC,
                    t.k[0].toFloat(), t.k[1].toFloat(), t.k[2].toFloat(), t.k[3].toFloat())
            }
            out[k] = res
            keys?.get(k)?.let { cache!!.putFloat(it, res) }
            for (j in 0 until k) if (last[j] == k) out[j] = null // the schedule's peak bounds what stays alive
        }
        val result = out.last()!!
        return if (linear) StyleFilters.convert(result, StyleFilters::toSrgb, quantize = false) else result
    }

    private inline fun forEachInput(t: StyleStep, fn: (Int) -> Unit) {
        when (t) {
            is StyleStep.Noise, is StyleStep.Flood -> Unit
            is StyleStep.Matrix -> fn(t.input)
            is StyleStep.Blur -> fn(t.input)
            is StyleStep.Light -> fn(t.input)
            is StyleStep.Offset -> fn(t.input)
            is StyleStep.Warp -> { fn(t.input); fn(t.map) }
            is StyleStep.Comp -> { fn(t.a); fn(t.b) }
            is StyleStep.Math -> { fn(t.a); fn(t.b) }
        }
    }

    private fun describeStep(t: StyleStep, desc: Array<String?>, rgb: (StyleColor) -> Int): String = when (t) {
        is StyleStep.Noise -> "N(${t.fractal},${t.fx.toBits()},${t.fy.toBits()},${t.octaves},${t.seed})"
        is StyleStep.Flood -> "F(${rgb(t.color)},${t.opacity.toBits()})"
        is StyleStep.Matrix -> "M(${desc[t.input]},${t.m.joinToString(",") { it.toBits().toString() }})"
        is StyleStep.Blur -> "B(${desc[t.input]},${t.sd.toBits()})"
        is StyleStep.Light -> "L(${desc[t.input]},${t.height.toBits()},${t.azimuth.toBits()},${t.elevation.toBits()},${rgb(t.color)},${t.gain.toBits()})"
        is StyleStep.Offset -> "O(${desc[t.input]},${t.dx.toBits()},${t.dy.toBits()})"
        is StyleStep.Warp -> "W(${desc[t.input]},${desc[t.map]},${t.scale.toBits()},${t.x},${t.y})"
        is StyleStep.Comp -> "C(${desc[t.a]},${desc[t.b]},${t.op})"
        is StyleStep.Math -> "A(${desc[t.a]},${desc[t.b]},${t.k.joinToString(",") { it.toBits().toString() }})"
    }
}
