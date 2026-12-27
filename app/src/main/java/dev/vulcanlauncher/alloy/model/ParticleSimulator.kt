package dev.vulcanlauncher.alloy.model

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** Supported particle emitter kinds (wire parity with Web Wave 4B `ParticleLayer`). */
val PARTICLE_EMITTERS =
    setOf("rain", "snow", "stars", "embers", "bubbles", "confetti", "fireflies", "flow_field", "custom")

/** Supported particle shape kinds. */
val PARTICLE_SHAPES = setOf("circle", "line", "star", "square", "ring")

/** Supported touch-reactive modes. */
val PARTICLE_TOUCH_MODES = setOf("none", "attract", "repel", "burst")

/** Maximum colors accepted per particle layer. */
const val VWGT_MAX_PARTICLE_COLORS = 6

/** Returns a sensible default color palette for each emitter kind. */
fun defaultParticlePalette(emitter: String): List<String> =
    when (emitter.trim().lowercase()) {
        "rain" -> listOf("#38BDF8", "#7DD3FC", "#BAE6FD", "#E0F2FE")
        "snow" -> listOf("#FFFFFF", "#F0F9FF", "#E0F2FE", "#DBEAFE")
        "stars" -> listOf("#FDE68A", "#FEF3C7", "#E2E8F0", "#93C5FD")
        "embers" -> listOf("#F97316", "#EF4444", "#F59E0B", "#FBBF24")
        "bubbles" -> listOf("#A5F3FC", "#67E8F9", "#BAE6FD", "#E0F2FE")
        "confetti" -> listOf("#EF4444", "#F59E0B", "#10B981", "#3B82F6", "#8B5CF6", "#EC4899")
        "fireflies" -> listOf("#FDE68A", "#FEF08A", "#A3E635", "#FEF3C7")
        "flow_field" -> listOf("#38BDF8", "#818CF8", "#C084FC", "#F472B6")
        else -> listOf("#38BDF8", "#818CF8", "#F472B6", "#FDE68A")
    }

/** Immutable state of a single particle at evaluation time. */
data class ParticleState(
    val x: Float,
    val y: Float,
    val sizePx: Float,
    val alpha: Float,
    val rotationDeg: Float,
    val colorIndex: Int,
    val vx: Float,
    val vy: Float,
)

/** Live per-frame inputs fed into the particle simulation. */
data class ParticleEvalInputs(
    val timeSec: Float = 0f,
    val speedMult: Float = 1f,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val touchX: Float = 0.5f,
    val touchY: Float = 0.5f,
    val touchAgeSec: Float = 999f,
    val audioLevel: Float = 0f,
    val ecoMode: Boolean = false,
)

/** Returns true if [layer] or any descendant is a [WidgetLayer.ParticleLayer]. */
fun hasParticleLayer(layer: WidgetLayer): Boolean {
    if (layer is WidgetLayer.ParticleLayer) return true
    return layer.childrenOf().any { hasParticleLayer(it) }
}

/** Collects all [WidgetLayer.ParticleLayer] instances in the subtree rooted at [layer]. */
fun collectParticleLayers(layer: WidgetLayer, out: MutableList<WidgetLayer.ParticleLayer> = ArrayList()): List<WidgetLayer.ParticleLayer> {
    if (layer is WidgetLayer.ParticleLayer) out += layer
    for (child in layer.childrenOf()) collectParticleLayers(child, out)
    return out
}

/**
 * Deterministic pure-JVM particle physics engine.
 *
 * Every particle's initial position, phase, velocity, size, rotation rate, and color index are
 * derived from a hash/LCG seeded by `layer.seed + particleIndex`, so the same seed + time always
 * produces identical output. No `android.*` imports — unit-testable on JVM.
 */
object ParticleSimulator {
    private const val LCG_MULT = 1103515245L
    private const val LCG_INC = 12345L
    private const val LCG_MASK = 0x7FFFFFFFL

    /** Deterministic hash -> [0,1) for (seed, index, salt). */
    private fun hash01(seed: Int, index: Int, salt: Int): Float {
        var h = (seed.toLong() * 31L + index.toLong() * 7L + salt.toLong() * 131L) and LCG_MASK
        h = (h * LCG_MULT + LCG_INC) and LCG_MASK
        h = (h * LCG_MULT + LCG_INC) and LCG_MASK
        h = (h * LCG_MULT + LCG_INC) and LCG_MASK
        return (h and 0xFFFFFFL).toFloat() / 0x1000000L
    }

    /** Smooth edge-fade multiplier within an 8% margin of each boundary. */
    private fun edgeFade(v: Float, max: Float): Float {
        if (max <= 0f) return 1f
        val margin = max * 0.08f
        val d = minOf(v, max - v)
        if (d >= margin) return 1f
        return (d / margin).coerceIn(0f, 1f)
    }

    /** Triangle-wave fold at [0, max] for bounce mode. */
    private fun triangleFold(v: Float, max: Float): Float {
        if (!v.isFinite() || max <= 0f) return 0f
        val period = max * 2f
        var t = v % period
        if (t < 0f) t += period
        return if (t <= max) t else period - t
    }

    /** Seamless wrap into [0, max]. */
    private fun wrap(v: Float, max: Float): Float {
        if (!v.isFinite() || max <= 0f) return 0f
        var t = v % max
        if (t < 0f) t += max
        return t
    }

    /**
     * Evaluates all particles for [layer] at the given canvas size and live inputs.
     * Returns a list of [ParticleState] with positions in pixels, ready for the renderer.
     */
    fun evaluate(
        layer: WidgetLayer.ParticleLayer,
        widthPx: Float,
        heightPx: Float,
        dp: Float,
        inputs: ParticleEvalInputs,
    ): List<ParticleState> {
        val w = widthPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
        val h = heightPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
        val safeDp = dp.takeIf { it.isFinite() }?.coerceAtLeast(0.5f) ?: 1f

        val emitter = layer.emitter.trim().lowercase().let { if (it in PARTICLE_EMITTERS) it else "snow" }
        val shape = layer.shape.trim().lowercase().let { if (it in PARTICLE_SHAPES) it else "circle" }
        val touchMode = layer.touchReact.trim().lowercase().let { if (it in PARTICLE_TOUCH_MODES) it else "none" }

        val maxCount = if (inputs.ecoMode) VWGT_ECO_MAX_PARTICLES else VWGT_MAX_PARTICLES
        val count = layer.count.coerceIn(4, maxCount)

        // Resolve speed multiplier: formula-evaluated by caller, falls back to 1.
        val speedMult = inputs.speedMult.takeIf { it.isFinite() && it > 0f }?.coerceIn(0.1f, 8f) ?: 1f
        val safeTime = inputs.timeSec.takeIf { it.isFinite() } ?: 0f
        val t = safeTime * speedMult
        val turb = layer.turbulence.takeIf { it.isFinite() }?.coerceIn(0f, 4f) ?: 0.4f
        val sizeMinPx = (layer.sizeMinDp.takeIf { it.isFinite() }?.coerceIn(1f, 32f) ?: 2f) * safeDp
        val sizeMaxPx = maxOf(sizeMinPx, (layer.sizeMaxDp.takeIf { it.isFinite() }?.coerceIn(1f, 48f) ?: 6f) * safeDp)
        val palette = if (layer.colors.isNotEmpty()) layer.colors.take(VWGT_MAX_PARTICLE_COLORS) else defaultParticlePalette(emitter)
        val colorCount = palette.size.coerceAtLeast(1)
        val audioLevel = inputs.audioLevel.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        val audioBoost = if (layer.audioReact) 1f + audioLevel * 0.8f else 1f
        val gyroX = if (layer.gyroReact) inputs.tiltX.takeIf { it.isFinite() }?.coerceIn(-1f, 1f) ?: 0f else 0f
        val gyroY = if (layer.gyroReact) inputs.tiltY.takeIf { it.isFinite() }?.coerceIn(-1f, 1f) ?: 0f else 0f
        val touchPx = (inputs.touchX.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f) * w
        val touchPy = (inputs.touchY.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f) * h
        val touchAge = inputs.touchAgeSec.takeIf { it.isFinite() }?.coerceIn(0f, 999f) ?: 999f
        val spreadRad = Math.toRadians((layer.spreadDeg.takeIf { it.isFinite() }?.coerceIn(0f, 360f) ?: 360f).toDouble())
        val gx = layer.gravityX.takeIf { it.isFinite() }?.coerceIn(-400f, 400f) ?: 0f
        val gy = layer.gravityY.takeIf { it.isFinite() }?.coerceIn(-400f, 400f) ?: 0f

        // Inside the emitter switch, wrap positions only when NOT in bounce mode — bounce mode
        // relies on the raw (unwrapped) position so triangleFold can fold smoothly at boundaries.
        fun posMod(v: Float, max: Float): Float = if (layer.bounce) v else wrap(v, max)

        val out = ArrayList<ParticleState>(count)
        for (i in 0 until count) {
            val r0 = hash01(layer.seed, i, 0)
            val r1 = hash01(layer.seed, i, 1)
            val r2 = hash01(layer.seed, i, 2)
            val r3 = hash01(layer.seed, i, 3)
            val r4 = hash01(layer.seed, i, 4)
            val r5 = hash01(layer.seed, i, 5)
            val r6 = hash01(layer.seed, i, 6)
            val r7 = hash01(layer.seed, i, 7)

            val sizePx = (sizeMinPx + (sizeMaxPx - sizeMinPx) * r0) * audioBoost
            val colorIndex = (r1 * colorCount).toInt().coerceIn(0, colorCount - 1)
            val phase = r2 * 2f * Math.PI.toFloat()
            val rotRate = (r3 - 0.5f) * 720f // deg/sec
            val baseRot = r4 * 360f

            var x = 0f
            var y = 0f
            var vx = 0f
            var vy = 0f
            var alpha = 1f
            var rotationDeg = baseRot + rotRate * t

            when (emitter) {
                "rain" -> {
                    val speed = h * (0.8f + r5 * 0.6f)
                    val wind = (r6 - 0.5f) * w * 0.15f + gyroX * w * 0.1f
                    x = posMod(r0 * w + wind * t + gyroX * w * 0.05f * t, w)
                    y = posMod(r1 * h + speed * t, h)
                    vx = wind
                    vy = speed
                    alpha = 0.5f + r7 * 0.4f
                    // Stretched line orientation along velocity
                    rotationDeg = Math.toDegrees(atan2(vy.toDouble(), vx.toDouble())).toFloat()
                }
                "snow" -> {
                    val fall = h * (0.08f + r5 * 0.12f)
                    val swayAmp = w * 0.04f * turb
                    val swayFreq = 0.5f + r6 * 1.5f
                    x = posMod(r0 * w + sin(t * swayFreq + phase) * swayAmp + gyroX * w * 0.08f * t, w)
                    y = posMod(r1 * h + fall * t + gyroY * h * 0.05f * t, h)
                    vx = cos(t * swayFreq + phase) * swayAmp * swayFreq
                    vy = fall
                    alpha = 0.6f + r7 * 0.4f
                    rotationDeg = baseRot + rotRate * t * 0.3f
                }
                "stars" -> {
                    val drift = h * 0.01f * (0.5f + r5)
                    x = posMod(r0 * w + gyroX * w * 0.03f * (0.3f + r6), w)
                    y = posMod(r1 * h + drift * t + gyroY * h * 0.02f * (0.3f + r6), h)
                    vx = 0f
                    vy = drift
                    val twinkle = 0.5f + 0.5f * sin(t * (1.5f + r5 * 3f) + phase * 6f)
                    alpha = (0.3f + r7 * 0.5f) * (0.4f + 0.6f * twinkle)
                    rotationDeg = baseRot
                }
                "embers" -> {
                    val rise = h * (0.15f + r5 * 0.25f)
                    val curlAmp = w * 0.06f * turb
                    val curlFreq = 0.8f + r6 * 1.2f
                    x = posMod(r0 * w + sin(t * curlFreq + phase) * curlAmp + sin(t * curlFreq * 2.3f + phase * 1.7f) * curlAmp * 0.5f + gyroX * w * 0.06f * t, w)
                    y = posMod(r1 * h - rise * t + gyroY * h * 0.04f * t, h)
                    vx = cos(t * curlFreq + phase) * curlAmp * curlFreq
                    vy = -rise
                    val flicker = 0.6f + 0.4f * sin(t * (4f + r5 * 6f) + phase * 8f)
                    alpha = (0.5f + r7 * 0.5f) * flicker
                    rotationDeg = baseRot + rotRate * t * 0.5f
                }
                "bubbles" -> {
                    val buoy = h * (0.1f + r5 * 0.15f)
                    val wobbleAmp = w * 0.03f * (0.5f + turb)
                    val wobbleFreq = 0.6f + r6 * 1.0f
                    x = posMod(r0 * w + sin(t * wobbleFreq + phase) * wobbleAmp + gyroX * w * 0.05f * t, w)
                    y = posMod(r1 * h - buoy * t + gyroY * h * 0.03f * t, h)
                    vx = cos(t * wobbleFreq + phase) * wobbleAmp * wobbleFreq
                    vy = -buoy
                    alpha = 0.4f + r7 * 0.4f
                    rotationDeg = baseRot
                }
                "confetti" -> {
                    val fall = h * (0.12f + r5 * 0.2f)
                    val flutterAmp = w * 0.08f * turb
                    val flutterFreq = 1.5f + r6 * 2.5f
                    x = posMod(r0 * w + sin(t * flutterFreq + phase) * flutterAmp + gyroX * w * 0.1f * t, w)
                    y = posMod(r1 * h + fall * t + abs(sin(t * flutterFreq * 0.7f + phase)) * h * 0.02f + gyroY * h * 0.06f * t, h)
                    vx = cos(t * flutterFreq + phase) * flutterAmp * flutterFreq
                    vy = fall
                    alpha = 0.7f + r7 * 0.3f
                    rotationDeg = baseRot + rotRate * t * 2f // rapid tumbling
                }
                "fireflies" -> {
                    // Slow Lissajous/curl wandering
                    val lx = w * (0.1f + r5 * 0.15f)
                    val ly = h * (0.1f + r6 * 0.15f)
                    val fx = 0.2f + r3 * 0.4f
                    val fy = 0.15f + r4 * 0.35f
                    val cx = w * (0.2f + r0 * 0.6f)
                    val cy = h * (0.2f + r1 * 0.6f)
                    val rawX = cx + sin(t * fx + phase) * lx + gyroX * w * 0.04f
                    val rawY = cy + cos(t * fy + phase * 1.3f) * ly + gyroY * h * 0.04f
                    x = if (layer.bounce) rawX else rawX.coerceIn(0f, w)
                    y = if (layer.bounce) rawY else rawY.coerceIn(0f, h)
                    vx = cos(t * fx + phase) * lx * fx
                    vy = -sin(t * fy + phase * 1.3f) * ly * fy
                    val pulse = 0.5f + 0.5f * sin(t * (0.8f + r5 * 1.5f) + phase * 4f)
                    alpha = (0.2f + r7 * 0.3f) + pulse * 0.5f
                    rotationDeg = baseRot
                }
                "flow_field" -> {
                    // Smooth 2D trigonometric curl-noise streamline motion
                    val scale = 2.5f + r5 * 2f
                    val nx = r0 * scale
                    val ny = r1 * scale
                    val angle = sin(nx + t * 0.3f) * cos(ny - t * 0.2f) * Math.PI.toFloat() * 2f +
                        cos(nx * 1.7f - t * 0.15f) * sin(ny * 1.3f + t * 0.25f) * Math.PI.toFloat()
                    val speed = h * (0.05f + r6 * 0.1f) * (0.5f + turb * 0.5f)
                    vx = cos(angle) * speed + gyroX * w * 0.05f
                    vy = sin(angle) * speed + gyroY * h * 0.05f
                    x = posMod(r0 * w + vx * t, w)
                    y = posMod(r1 * h + vy * t, h)
                    alpha = 0.5f + r7 * 0.4f
                    rotationDeg = Math.toDegrees(angle.toDouble()).toFloat()
                }
                else -> {
                    // custom: explicit radial spread + gravity ballistic integration.
                    // Period-wrap t per particle so `0.5 * gy * lt * lt` never loses Float precision
                    // over long uptime (t*t overflows Float mantissa after ~2^12 seconds).
                    val period = 4f + r6 * 6f
                    val lt = wrap(t + phase * period, period)
                    val angle = if (spreadRad >= Math.PI * 2.0 - 0.001) {
                        r0 * 2f * Math.PI.toFloat()
                    } else {
                        (r0 - 0.5f).toDouble() * spreadRad + -Math.PI / 2.0
                    }.toFloat()
                    val speed = h * (0.1f + r5 * 0.3f)
                    val originX = w * 0.5f
                    val originY = h * 0.5f
                    vx = cos(angle) * speed + gx * safeDp
                    vy = sin(angle) * speed + gy * safeDp
                    x = posMod(originX + vx * lt + gyroX * w * 0.05f * lt, w)
                    y = posMod(originY + vy * lt + 0.5f * gy * safeDp * lt * lt + gyroY * h * 0.05f * lt, h)
                    alpha = 0.6f + r7 * 0.4f
                    rotationDeg = baseRot + rotRate * lt
                }
            }

            // Apply touch interaction
            if (touchMode != "none" && touchAge < 5f) {
                val dx = x - touchPx
                val dy = y - touchPy
                val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                val falloff = exp(-touchAge * 1.5f)
                when (touchMode) {
                    "attract" -> {
                        val pull = (1f - (dist / (maxOf(w, h) * 0.5f)).coerceIn(0f, 1f)) * falloff * 0.3f
                        x -= dx * pull
                        y -= dy * pull
                    }
                    "repel" -> {
                        val push = (1f - (dist / (maxOf(w, h) * 0.4f)).coerceIn(0f, 1f)) * falloff * 0.5f
                        x += dx / dist * push * maxOf(w, h) * 0.1f
                        y += dy / dist * push * maxOf(w, h) * 0.1f
                    }
                    "burst" -> {
                        val impulse = falloff * (1f - (dist / (maxOf(w, h) * 0.6f)).coerceIn(0f, 1f))
                        x += dx / dist * impulse * maxOf(w, h) * 0.25f
                        y += dy / dist * impulse * maxOf(w, h) * 0.25f
                    }
                }
            }

            // Boundary handling: bounce (triangle fold) vs seamless wrap
            if (layer.bounce) {
                x = triangleFold(x, w)
                y = triangleFold(y, h)
            } else {
                x = wrap(x, w)
                y = wrap(y, h)
            }

            // Edge fade within 8% margin
            if (layer.fadeEdges) {
                alpha *= edgeFade(x, w) * edgeFade(y, h)
            }

            out += ParticleState(
                x = x.coerceIn(0f, w),
                y = y.coerceIn(0f, h),
                sizePx = sizePx.coerceAtLeast(0.5f),
                alpha = alpha.coerceIn(0f, 1f),
                rotationDeg = rotationDeg,
                colorIndex = colorIndex,
                vx = vx,
                vy = vy,
            )
        }
        return out
    }
}
