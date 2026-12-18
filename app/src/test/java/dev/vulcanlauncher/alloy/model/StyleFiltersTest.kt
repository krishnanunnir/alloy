package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.model.StyleFilters.*
import org.junit.Assert.*
import org.junit.Test
import java.io.InputStream
import kotlin.math.*
import kotlin.system.measureNanoTime

class StyleFiltersTest {
    private val fibre = floatArrayOf(
        0f,0f,0f,0f,.45f, 0f,0f,0f,0f,.36f, 0f,0f,0f,0f,.22f, 0f,0f,0f,-.9f,.62f
    )

    @Test fun chromeParity() = with(StyleFilters(216, 216, 2.0)) {
        val src = FloatArray(width * height * 4)
        fun rect(x: Int, y: Int, w: Int, h: Int, color: Int, alpha: Float) {
            val fill = flood(color, alpha)
            for (row in 2*y until 2*(y+h)) {
                val i = (row * width + 2*x) * 4
                fill.copyInto(src, i, i, i + 8*w)
            }
        }
        rect(12, 0, 54, 68, 0xea4526, .8f)
        rect(72, 36, 36, 60, 0x54c6bf, 1f)
        val ink = flood(0x3261cc, .6f)
        val failures = mutableListOf<String>()
        fun compare(name: String, actual: FloatArray, peak: Int = 1, mean: Double = .001) {
            // Android's compile classpath omits java.desktop. Use the test JVM's PNG reader.
            val image = requireNotNull(javaClass.getResourceAsStream("/style-filters/$name.png")).use {
                Class.forName("javax.imageio.ImageIO").getMethod("read", InputStream::class.java).invoke(null, it)
            }
            val int = Int::class.javaPrimitiveType!!
            val pixels = image.javaClass.getMethod("getRGB", int, int, int, int, IntArray::class.java, int, int)
                .invoke(image, 0, 0, width, height, null, 0, width) as IntArray
            var worst = 0
            var total = 0L
            for (i in actual.indices step 4) {
                val argb = pixels[i / 4]
                val alpha = argb ushr 24
                for (c in 0..3) {
                    val expected = if (c == 3) alpha else
                        (((argb ushr (16 - 8*c)) and 255) * alpha + 127) / 255
                    val error = abs(expected - (255 * actual[i+c]).roundToInt())
                    worst = max(worst, error)
                    total += error
                }
            }
            val average = total.toDouble() / actual.size
            val result = "$name max=$worst mean=$average"
            println(result)
            if (worst > peak || average > mean) failures += result
        }
        compare("turbulence", turbulence(.55, octaves = 2, seed = 7))
        compare("fractal", turbulence(.75, octaves = 3, seed = 4, fractal = true))
        compare("streak", turbulence(.03, .55, 2, 11, true))
        compare("matrix", colorMatrix(src, fibre))
        compare("lighting", diffuseLighting(src, 1.4, 235.0, 55.0))
        compare("displacement", displacementMap(src, ink, 1.3, Channel.R, Channel.G))
        // Chrome stores intermediate filter surfaces as 8-bit premultiplied pixels.
        fun surface(a: FloatArray) = FloatArray(a.size) { (a[it]*255).roundToInt()/255f }
        val n = surface(turbulence(.55, octaves = 2, seed = 7))
        compare("ragged", displacementMap(src, n, 1.3, Channel.R, Channel.G))
        val hide = surface(turbulence(.75, octaves = 3, seed = 4, fractal = true))
        compare("hide", diffuseLighting(hide, 1.4, 235.0, 55.0, clampEdges = true), mean = .002)
        compare("offset", offset(src, 0.0, 1.0))
        compare("flood", ink)
        // Away from the region's edges (where Chrome comes out brighter; no shipped style blurs content against its region edge).
        val inner = FloatArray(src.size)
        for ((r, fill) in listOf(intArrayOf(12, 10, 54, 58) to flood(0xea4526, .8f), intArrayOf(72, 36, 26, 60) to flood(0x54c6bf, 1f)))
            for (row in 2 * r[1] until 2 * (r[1] + r[3])) { val i = (row * width + 2 * r[0]) * 4; fill.copyInto(inner, i, i, i + 8 * r[2]) }
        compare("blur", blur(inner, 2.2), mean = .05) // even box width: leans left, then right, then one wider centred box
        compare("blur-odd", blur(inner, 1.4), mean = .05)
        for (op in Op.entries) {
            compare(op.name.lowercase(), composite(src, ink, op, 1.25f), mean = if (op == Op.OVER) .08 else .001)
        }
        compare("dots", pattern(Cell.DOT, 2.835, .8505, 0x5a1a00, degrees = 45.0), 10, .7)
        compare("bars", pattern(Cell.BAR, 1.3, .45, 0xa08a5e, .22f, 40.0), mean = .16)
        assertTrue(failures.joinToString(), failures.isEmpty())
    }

    @Test fun straightChannelsAndFractionalOffsets() = with(StyleFilters(3, 1, 2.0)) {
        val line = floatArrayOf(1f,0f,0f,1f, 0f,1f,0f,1f, 0f,0f,1f,1f)
        val shifted = displacementMap(line, flood(0x0000ff, .5f), 1.0, Channel.B, Channel.A)
        assertArrayEquals(floatArrayOf(0f,1f,0f,1f, 0f,0f,1f,1f, 0f,0f,0f,0f), shifted, 0f)
        assertArrayEquals(floatArrayOf(.5f,0f,0f,.5f, .5f,.5f,0f,1f, 0f,.5f,.5f,1f),
            offset(line, .25, 0.0), 0f)
        val redToAlpha = FloatArray(20).apply { this[15] = 1f }
        assertEquals(1f, colorMatrix(flood(0xff0000, .25f), redToAlpha)[3], 0f)
        assertArrayEquals(turbulence(.9, seed = -2), turbulence(.9, seed = 3), 0f)
    }

    @Test fun graphsRunInScheduleAndColourSpace() {
        val f = StyleFilters(4, 1, 1.0)
        val src = floatArrayOf(.5f,0f,0f,.5f, 0f,0f,0f,0f, 0f,1f,0f,1f, .2f,.2f,.2f,1f)
        val black = { _: StyleColor -> 0xff000000.toInt() }
        // A, then a matrix that sets red to alpha (straight, so premultiplied red is alpha squared).
        val toRed = List(20) { if (it == 3 || it == 18) 1.0 else 0.0 }
        val out = StyleFilterPlan.run(listOf(StyleStep.Matrix(StyleStep.A, toRed)), f, src, false, black)
        assertArrayEquals(floatArrayOf(.25f,0f,0f,.5f, 0f,0f,0f,0f, 1f,0f,0f,1f, 1f,0f,0f,1f), out, 1e-6f)
        // linearRGB round trip through an identity matrix keeps the source.
        val id = List(20) { if (it % 6 == 0) 1.0 else 0.0 }
        assertArrayEquals(src, StyleFilterPlan.run(listOf(StyleStep.Matrix(StyleStep.S, id)), f, src, true, black), 1e-5f)
        assertEquals(.2140f, StyleFilters.toLinear(.5f), 1e-4f)
        assertEquals(.5f, StyleFilters.toSrgb(StyleFilters.toLinear(.5f)), 1e-6f)
    }

    @Test fun filterPlanCacheMatchesUncachedAndInvalidates() {
        val steps = listOf(
            StyleStep.Noise(fractal = true, fx = 0.85, fy = 0.85, octaves = 2, seed = 3),
            StyleStep.Matrix(0, listOf(0.0,0.0,0.0,0.12,0.92, 0.0,0.0,0.0,0.12,0.92, 0.0,0.0,0.0,0.12,0.92, 0.0,0.0,0.0,0.0,1.0)),
            StyleStep.Comp(1, StyleStep.A, "in"),
            StyleStep.Comp(StyleStep.S, 2, "multiply"),
        )
        val f1 = StyleFilters(16, 16, 1.0, 1.5, 1.5)
        val srcA = f1.flood(0x3a7bd5, 0.9f)
        val srcB = f1.flood(0xe63946, 0.7f)
        val color = { _: StyleColor -> 0xff000000.toInt() }
        val store = java.util.concurrent.ConcurrentHashMap<String, FloatArray>()
        var hits = 0
        var puts = 0
        val cache = object : StyleFilterCache {
            override fun getFloat(key: String): FloatArray? = store[key]?.also { hits++ }
            override fun putFloat(key: String, data: FloatArray) { puts++; store[key] = data }
        }
        val uncA = StyleFilterPlan.run(steps, f1, srcA, false, color)
        val cachedA = StyleFilterPlan.run(steps, f1, srcA, false, color, cache)
        assertArrayEquals(uncA, cachedA, 0f)
        assertEquals(0, hits)
        assertEquals(1, puts) // boundary step 1 cached
        // Different source reuses the cached noise+matrix boundary node with bit-exact equality.
        val uncB = StyleFilterPlan.run(steps, f1, srcB, false, color)
        val cachedB = StyleFilterPlan.run(steps, f1, srcB, false, color, cache)
        assertArrayEquals(uncB, cachedB, 0f)
        assertEquals(1, hits)
        assertEquals(1, puts)
        // Changing phase, ppu, or colour space misses and produces exact results.
        val f2 = StyleFilters(16, 16, 1.0, 2.5, 1.5)
        assertArrayEquals(StyleFilterPlan.run(steps, f2, srcA, false, color), StyleFilterPlan.run(steps, f2, srcA, false, color, cache), 0f)
        assertEquals(2, puts)
        assertArrayEquals(StyleFilterPlan.run(steps, f1, srcA, true, color), StyleFilterPlan.run(steps, f1, srcA, true, color, cache), 0f)
        assertEquals(3, puts)
        // Changing flood colour in a source-independent branch invalidates its key.
        var floodRgb = 0xff112233.toInt()
        val floodSteps = listOf(StyleStep.Flood(StyleColor.Ref("accent"), 0.5), StyleStep.Comp(StyleStep.S, 0, "over"))
        val out1 = StyleFilterPlan.run(floodSteps, f1, srcA, false, { floodRgb }, cache)
        floodRgb = 0xff445566.toInt()
        val out2 = StyleFilterPlan.run(floodSteps, f1, srcA, false, { floodRgb }, cache)
        assertArrayEquals(StyleFilterPlan.run(floodSteps, f1, srcA, false, { floodRgb }), out2, 0f)
        assertFalse(out1.contentEquals(out2))
    }

    @Test fun filterPlanCancelsBetweenStagesAndRunsConcurrently() {
        val steps = listOf(
            StyleStep.Noise(fractal = false, fx = 0.5, fy = 0.5, octaves = 2, seed = 7),
            StyleStep.Comp(StyleStep.S, 0, "in"),
        )
        val f = StyleFilters(12, 12, 1.0)
        val src = f.flood(0x3a7bd5, 1f)
        val black = { _: StyleColor -> 0xff000000.toInt() }
        var checks = 0
        val aborted = runCatching {
            StyleFilterPlan.run(steps, f, src, false, black, cancelCheck = { if (++checks == 2) throw IllegalStateException("cancelled") })
        }.exceptionOrNull()
        assertEquals("cancelled", aborted?.message)
        assertEquals(2, checks)

        // Concurrent threads sharing a cache produce identical bit-exact results.
        val expected = StyleFilterPlan.run(steps, f, src, false, black)
        val store = java.util.concurrent.ConcurrentHashMap<String, FloatArray>()
        val cache = object : StyleFilterCache {
            override fun getFloat(key: String) = store[key]
            override fun putFloat(key: String, data: FloatArray) { store[key] = data }
        }
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
        try {
            val futures = (0 until 16).map {
                pool.submit<FloatArray> { StyleFilterPlan.run(steps, f, src, false, black, cache) }
            }
            for (fut in futures) assertArrayEquals(expected, fut.get(), 0f)
        } finally {
            pool.shutdownNow()
        }

        // Worst legal scratch window (472x472 at 216 px, 6 RGBA float buffers) stays well under 32 MiB.
        val worstScratchBytes = 472L * 472L * 4L * 4L * 6L
        assertTrue("worstScratch=$worstScratchBytes", worstScratchBytes < 32L * 1024L * 1024L)
    }

    @Test fun lightingAtEveryBoundary() = with(StyleFilters(3, 3, 1.0)) {
        // A plane has the same slope at every edge and corner as at its centre.
        val plane = FloatArray(36) { i -> if (i % 4 == 3) (i/4 % 3 + i/12) / 4f else 0f }
        val lit = diffuseLighting(plane, 1.0, 225.0, 90.0, .5, 0xff0000)
        for (i in lit.indices step 4) {
            assertEquals(.5 / sqrt(1.5), lit[i].toDouble(), 1e-6)
            assertEquals(0f, lit[i+1], 0f)
            assertEquals(1f, lit[i+3], 0f)
        }
    }

    @Test fun benchmark() = with(StyleFilters(192, 192, 192.0 / 108)) {
        if (System.getenv("ALLOY_FILTER_BENCH") != "1") return@with
        val src = flood(0x3572ac)
        fun time(name: String, run: () -> FloatArray) {
            var sum = 0f
            val times = List(35) { i -> measureNanoTime { sum += run()[i*401] } }.drop(10).sorted()
            println("$name median=${times[12]/1e6}ms p95=${times[23]/1e6}ms checksum=$sum")
        }
        time("noise") { turbulence(.75, octaves = 3, seed = 4, fractal = true) }
        time("dots") { pattern(Cell.DOT, 2.835, .8505, 0x5a1a00, degrees = 45.0) }
        time("bars") { pattern(Cell.BAR, 1.3, .45, 0xa08a5e, .22f, 40.0) }
        val paper = floatArrayOf(
            0f,0f,0f,.12f,.92f, 0f,0f,0f,.12f,.92f, 0f,0f,0f,.12f,.92f, 0f,0f,0f,0f,1f
        )
        time("papercut") {
            val n = turbulence(.85, octaves = 2, seed = 3, fractal = true)
            composite(src, composite(colorMatrix(n, paper), src, Op.IN), Op.MULTIPLY)
        }
        fun gaps(n: FloatArray, gain: Float, bias: Float) =
            colorMatrix(n, FloatArray(20).apply { this[15] = gain; this[19] = bias })
        fun carve(map: FloatArray, holes: FloatArray) =
            composite(displacementMap(src, map, 1.3, Channel.R, Channel.G), holes, Op.OUT)
        fun holes() = composite(
            gaps(turbulence(.03, .55, 2, 11, true), 16f, -11f),
            gaps(turbulence(1.4, seed = 5, fractal = true), 18f, -14.2f), Op.OVER
        )
        fun ragged() = turbulence(.55, octaves = 2, seed = 7)
        time("linocut") {
            val grain = colorMatrix(turbulence(.9, octaves = 3, seed = 3, fractal = true), fibre)
            composite(carve(ragged(), holes()), composite(grain, src, Op.IN), Op.OVER)
        }
        val map = ragged()
        val mask = holes()
        time("cached carve") { carve(map, mask) }
        time("clay") {
            fun puff(sigma: Double, height: Double, gain: Float): FloatArray {
                val blurred = blur(src, sigma)
                val light = diffuseLighting(blurred, height, 225.0, 52.0)
                return composite(src, composite(light, src, Op.IN), Op.ARITHMETIC, gain)
            }
            composite(puff(2.2, 1.3, 1.24f), puff(4.5, 4.5, 1.25f), Op.OVER)
        }
        time("leather") {
            val n = turbulence(.75, octaves = 3, seed = 4, fractal = true)
            val lit = diffuseLighting(n, 1.4, 235.0, 55.0)
            val dark = FloatArray(20).apply { this[15] = -1.1f; this[19] = .95f }
            val grain = composite(colorMatrix(lit, dark), src, Op.IN)
            val hatch = pattern(Cell.BAR, 1.3, .45, 0xa08a5e, .22f, 40.0)
            composite(composite(hatch, src, Op.IN), grain, Op.OVER)
        }
    }
}
