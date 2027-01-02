package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** Whether a `vwgt-2` document targets a Home AppWidget slot or a full-screen Live Wallpaper (`KLWP`-style). */
enum class DocumentKind(val wire: String) {
    WIDGET("widget"),
    WALLPAPER("wallpaper");

    companion object {
        fun parse(raw: String?): DocumentKind =
            if (raw?.trim()?.lowercase() == "wallpaper" || raw?.trim()?.lowercase() == "klwp") WALLPAPER else WIDGET
    }
}

/** KLWP-style animation triggers evaluated identically on Web Studio and Android. */
enum class AnimTrigger(val wire: String) {
    BG_SCROLL("bg_scroll"),
    GYRO("gyro"),
    GLOBAL_SWITCH("global"),
    FORMULA("formula"),
    LOOP("loop"),
    LOOP_RETURN("loop_return"),
    UNLOCK("unlock"),
    AUDIO("audio"),
    TIME("time"),
    EVENT("event");

    companion object {
        fun parse(raw: String?): AnimTrigger =
            when (raw?.trim()?.lowercase()) {
                "bg_scroll", "scroll", "bg" -> BG_SCROLL
                "gyro", "tilt" -> GYRO
                "global", "switch", "global_switch" -> GLOBAL_SWITCH
                "formula", "expr" -> FORMULA
                "loop" -> LOOP
                "loop_return", "pingpong", "breathe" -> LOOP_RETURN
                "unlock" -> UNLOCK
                "audio", "fft", "spectrum" -> AUDIO
                "time", "clock" -> TIME
                "event", "scene_event" -> EVENT
                else -> BG_SCROLL
            }
    }
}

enum class AnimAction(val wire: String) {
    SCROLL("scroll"),
    FADE_IN("fade_in"),
    FADE_OUT("fade_out"),
    SCALE_IN("scale_in"),
    SCALE_OUT("scale_out"),
    ROTATE("rotate"),
    ROTATE_3D_X("rotate_3d_x"),
    ROTATE_3D_Y("rotate_3d_y"),
    COMPLEX("complex");

    companion object {
        fun parse(raw: String?): AnimAction =
            when (raw?.trim()?.lowercase()) {
                "scroll", "move", "translate" -> SCROLL
                "fade_in", "fadein" -> FADE_IN
                "fade_out", "fadeout", "fade" -> FADE_OUT
                "scale_in", "scalein", "grow" -> SCALE_IN
                "scale_out", "scaleout", "shrink" -> SCALE_OUT
                "rotate", "spin" -> ROTATE
                "rotate_3d_x", "rot3dx", "flip_x", "flipx", "tilt_x" -> ROTATE_3D_X
                "rotate_3d_y", "rot3dy", "flip_y", "flipy", "tilt_y" -> ROTATE_3D_Y
                "complex", "keyframes", "kf" -> COMPLEX
                else -> SCROLL
            }
    }
}

enum class AnimEase(val wire: String) {
    STRAIGHT("straight"),
    NORMAL("normal"),
    INVERTED("inverted"),
    OVERSHOOT("overshoot"),
    CUBIC_BEZIER("cubic"),
    SPRING("spring");

    companion object {
        fun parse(raw: String?): AnimEase =
            entries.firstOrNull { it.wire == raw?.trim()?.lowercase() } ?: NORMAL
    }
}

/** Single keyframe stop (0..100%) inside a KLWP-style Complex Animation timeline. */
data class AnimKeyframe(
    val pos: Float = 0f, // 0..100
    val dxDp: Float = 0f,
    val dyDp: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDeg: Float = 0f,
    val rotXDeg: Float = 0f,
    val rotYDeg: Float = 0f,
    val alpha: Float = 1f,
    val ease: AnimEase = AnimEase.STRAIGHT,
    val color: String = "",
    val pathTrim: Float = -1f,
)

/** Declarative KLWP animation rule attached to any layer's [LayerTransform]. */
data class AnimationSpec(
    val trigger: AnimTrigger = AnimTrigger.BG_SCROLL,
    val action: AnimAction = AnimAction.SCROLL,
    val ease: AnimEase = AnimEase.NORMAL,
    val amount: Float = 100f, // dp for scroll, degrees for rotate/3D flip, percent (0..100) for fade/scale
    val speed: Float = 100f, // KLWP speed percentage (100 = 1.0x)
    val angleDeg: Float = 0f, // 0=right, 90=down, 180=left, 270=up
    val centerScreen: Int = 2, // 1-indexed anchor screen for BG_SCROLL (0 displacement here)
    val durationMs: Int = 600,
    val delayMs: Int = 0,
    val globalName: String = "", // global switch name or $formula$ for GLOBAL_SWITCH / FORMULA trigger
    val keyframes: List<AnimKeyframe> = emptyList(), // 0..100% stops for AnimAction.COMPLEX (up to 16)
    val bezier: List<Float> = emptyList(), // [x1, y1, x2, y2] for CUBIC_BEZIER ease
    val springStiffness: Float = 180f,
    val springDamping: Float = 18f,
    val repeatCount: Int = 0, // 0 = infinite for LOOP/LOOP_RETURN
    val alternate: Boolean = false, // reverse direction on alternating repeats
)

/** Combined animated delta applied on top of a layer's base transform. */
data class AnimDelta(
    val dxDp: Float = 0f,
    val dyDp: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDeg: Float = 0f,
    val rotXDeg: Float = 0f,
    val rotYDeg: Float = 0f,
    val alphaMult: Float = 1f,
    val tintColor: Int? = null,
    val pathTrim: Float = -1f,
) {
    val isIdentity: Boolean
        get() =
            dxDp == 0f &&
                dyDp == 0f &&
                scaleX == 1f &&
                scaleY == 1f &&
                rotationDeg == 0f &&
                rotXDeg == 0f &&
                rotYDeg == 0f &&
                alphaMult == 1f &&
                tintColor == null &&
                pathTrim < 0f
}

/** Pure-JVM KLWP animation evaluator (1:1 mirrored in `web/studio.html`). */
object AnimationEvaluator {
    fun applyEase(t: Float, ease: AnimEase): Float {
        val x = t.coerceIn(0f, 1f)
        return when (ease) {
            AnimEase.STRAIGHT -> x
            AnimEase.NORMAL -> if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
            AnimEase.INVERTED -> 1f - x
            AnimEase.OVERSHOOT -> {
                val c1 = 1.70158f
                val c3 = c1 + 1f
                val u = x - 1f
                1f + c3 * u * u * u + c1 * u * u
            }
            AnimEase.CUBIC_BEZIER -> x // fallback; use applyEase(t, spec) for actual bezier
            AnimEase.SPRING -> x // fallback; use applyEase(t, spec) for actual spring
        }
    }

    /**
     * Solves a cubic bezier easing function y(t) where the curve is defined by control points
     * (0,0), (x1,y1), (x2,y2), (1,1). Uses Newton-Raphson with bisection fallback to find the
     * parameter t for a given x, then evaluates y at that t. Accurate to ~1e-4.
     */
    fun solveCubicBezier(t: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val x = t.coerceIn(0f, 1f)
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        // If control points are linear, short-circuit
        if (x1 == y1 && x2 == y2) return x

        fun sampleX(tv: Float): Float {
            val inv = 1f - tv
            return 3f * inv * inv * tv * x1 + 3f * inv * tv * tv * x2 + tv * tv * tv
        }
        fun sampleY(tv: Float): Float {
            val inv = 1f - tv
            return 3f * inv * inv * tv * y1 + 3f * inv * tv * tv * y2 + tv * tv * tv
        }
        fun sampleDX(tv: Float): Float {
            val inv = 1f - tv
            return 3f * inv * inv * x1 + 6f * inv * tv * (x2 - x1) + 3f * tv * tv * (1f - x2)
        }

        // Newton-Raphson with bisection fallback
        var lo = 0f
        var hi = 1f
        var guess = x
        for (iter in 0 until 12) {
            val xErr = sampleX(guess) - x
            if (abs(xErr) < 1e-4f) return sampleY(guess)
            // Update bisection bounds BEFORE mutating guess (CSS overshoot curves need correct bounds).
            if (xErr > 0f) hi = guess else lo = guess
            val dx = sampleDX(guess)
            if (abs(dx) < 1e-6f) break
            guess -= xErr / dx
            if (guess <= lo || guess >= hi) {
                // Fall back to bisection
                guess = (lo + hi) * 0.5f
            }
        }
        // Bisection fallback
        lo = 0f
        hi = 1f
        guess = x
        for (iter in 0 until 24) {
            val cx = sampleX(guess)
            if (abs(cx - x) < 1e-4f) break
            if (cx < x) lo = guess else hi = guess
            guess = (lo + hi) * 0.5f
        }
        return sampleY(guess)
    }

    /**
     * Analytical spring response from 0 to 1 over t in 0..1.
     * Uses damping ratio zeta = damping / (2 * sqrt(stiffness)) and natural frequency omega0 = sqrt(stiffness).
     * Handles underdamped (zeta < 1), critically damped (zeta == 1), and overdamped (zeta > 1) cases.
     */
    fun evalSpring(t: Float, stiffness: Float, damping: Float): Float {
        val x = t.coerceIn(0f, 1f)
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        val omega0 = sqrt(stiffness.coerceAtLeast(1f))
        val zeta = damping.coerceAtLeast(0f) / (2f * omega0)
        val timeSec = x * 1.0f // normalized time: full animation over 1 second
        val omega0t = omega0 * timeSec
        return when {
            abs(zeta - 1f) < 1e-3f -> {
                // Critically damped (and narrow guard band to avoid division by ~0): fastest non-oscillating return
                val env = exp(-omega0t)
                (1f - env * (1f + omega0t)).coerceIn(0f, 1f)
            }
            zeta < 1f -> {
                // Underdamped: overshoots and oscillates
                val omegaD = omega0 * sqrt(1f - zeta * zeta)
                val env = exp(-zeta * omega0t)
                val osc = cos(omegaD * timeSec) + (zeta * omega0 / omegaD) * sin(omegaD * timeSec)
                (1f - env * osc).coerceIn(0f, 2f)
            }
            else -> {
                // Overdamped: slow return without overshoot
                val s = sqrt(zeta * zeta - 1f)
                val term1 = exp(-omega0t * (zeta - s))
                val term2 = exp(-omega0t * (zeta + s))
                val r1 = zeta + s
                val r2 = zeta - s
                val result = 1f - (r1 * term1 - r2 * term2) / (r1 - r2)
                result.coerceIn(0f, 1f)
            }
        }
    }

    /** Applies easing using the full AnimationSpec (supports CUBIC_BEZIER and SPRING with custom params). */
    fun applyEase(t: Float, spec: AnimationSpec): Float {
        return when (spec.ease) {
            AnimEase.CUBIC_BEZIER -> {
                if (spec.bezier.size >= 4) {
                    solveCubicBezier(t, spec.bezier[0], spec.bezier[1], spec.bezier[2], spec.bezier[3])
                } else {
                    applyEase(t, AnimEase.NORMAL)
                }
            }
            AnimEase.SPRING -> evalSpring(t, spec.springStiffness, spec.springDamping)
            else -> applyEase(t, spec.ease)
        }
    }

    /** Interpolates a multi-keyframe Complex Animation at normalized progress [progress01] (0..1). */
    fun evaluateKeyframes(keyframes: List<AnimKeyframe>, progress01: Float): AnimDelta {
        if (keyframes.isEmpty()) return AnimDelta()
        val sorted = keyframes.sortedBy { it.pos }
        val pct = (progress01.coerceIn(0f, 1f)) * 100f
        if (pct <= sorted.first().pos) {
            val k = sorted.first()
            return AnimDelta(
                k.dxDp, k.dyDp, k.scaleX, k.scaleY, k.rotationDeg, k.rotXDeg, k.rotYDeg,
                k.alpha.coerceIn(0f, 1f),
                tintColor = FormulaEngine.parseHexColor(k.color),
                pathTrim = k.pathTrim,
            )
        }
        if (pct >= sorted.last().pos) {
            val k = sorted.last()
            return AnimDelta(
                k.dxDp, k.dyDp, k.scaleX, k.scaleY, k.rotationDeg, k.rotXDeg, k.rotYDeg,
                k.alpha.coerceIn(0f, 1f),
                tintColor = FormulaEngine.parseHexColor(k.color),
                pathTrim = k.pathTrim,
            )
        }
        var a = sorted.first()
        var b = sorted.last()
        for (i in 0 until sorted.lastIndex) {
            if (pct >= sorted[i].pos && pct <= sorted[i + 1].pos) {
                a = sorted[i]
                b = sorted[i + 1]
                break
            }
        }
        val span = (b.pos - a.pos).coerceAtLeast(0.0001f)
        val localT = applyEase(((pct - a.pos) / span).coerceIn(0f, 1f), b.ease)
        fun lerp(v0: Float, v1: Float) = v0 + (v1 - v0) * localT

        // Interpolate color when both stops have parseable colors
        val tintColor: Int? = run {
            val ca = FormulaEngine.parseHexColor(a.color)
            val cb = FormulaEngine.parseHexColor(b.color)
            if (ca != null && cb != null) {
                val aA = (ca ushr 24) and 0xFF
                val aR = (ca ushr 16) and 0xFF
                val aG = (ca ushr 8) and 0xFF
                val aB = ca and 0xFF
                val bA = (cb ushr 24) and 0xFF
                val bR = (cb ushr 16) and 0xFF
                val bG = (cb ushr 8) and 0xFF
                val bB = cb and 0xFF
                val rA = (aA + (bA - aA) * localT).toInt().coerceIn(0, 255)
                val rR = (aR + (bR - aR) * localT).toInt().coerceIn(0, 255)
                val rG = (aG + (bG - aG) * localT).toInt().coerceIn(0, 255)
                val rB = (aB + (bB - aB) * localT).toInt().coerceIn(0, 255)
                (rA shl 24) or (rR shl 16) or (rG shl 8) or rB
            } else {
                ca ?: cb
            }
        }

        // Interpolate pathTrim when both stops have valid values (>= 0)
        val pathTrim: Float = if (a.pathTrim >= 0f && b.pathTrim >= 0f) {
            lerp(a.pathTrim, b.pathTrim).coerceIn(0f, 1f)
        } else if (a.pathTrim >= 0f) a.pathTrim else if (b.pathTrim >= 0f) b.pathTrim else -1f

        return AnimDelta(
            dxDp = lerp(a.dxDp, b.dxDp),
            dyDp = lerp(a.dyDp, b.dyDp),
            scaleX = lerp(a.scaleX, b.scaleX).coerceIn(0.05f, 8f),
            scaleY = lerp(a.scaleY, b.scaleY).coerceIn(0.05f, 8f),
            rotationDeg = lerp(a.rotationDeg, b.rotationDeg),
            rotXDeg = lerp(a.rotXDeg, b.rotXDeg),
            rotYDeg = lerp(a.rotYDeg, b.rotYDeg),
            alphaMult = lerp(a.alpha, b.alpha).coerceIn(0f, 1f),
            tintColor = tintColor,
            pathTrim = pathTrim,
        )
    }

    /**
     * Deterministic multi-harmonic audio spectrum fallback (1:1 mirrored in `web/studio.html`) used in Web Studio,
     * Compose previews, or Android devices where `RECORD_AUDIO` isn't granted.
     */
    fun synthesizeAudioSpectrum(bars: Int, nowMs: Long, playing: Boolean, minHeight: Float = 0.08f): List<Float> {
        val count = bars.coerceIn(4, 48)
        val floor = minHeight.coerceIn(0.02f, 0.5f)
        if (!playing) return List(count) { floor }
        val t = (nowMs % 600_000L) / 1000.0
        val out = ArrayList<Float>(count)
        for (i in 0 until count) {
            val norm = i.toDouble() / (count - 1).coerceAtLeast(1)
            // Bass-weighted envelope peaking around lower-mid bands
            val env = 0.55 + 0.45 * sin((0.15 + norm * 0.85) * PI)
            val w1 = 0.5 + 0.5 * sin(t * (3.4 + (i % 5) * 0.65) + i * 0.72)
            val w2 = 0.5 + 0.5 * sin(t * (6.1 + (i % 3) * 1.15) - i * 1.18)
            val beat = 0.5 + 0.5 * sin(t * 4.2 + norm * 1.4)
            val raw = (w1 * 0.46 + w2 * 0.32 + beat * 0.22) * env
            val level = (floor + raw.toFloat() * (1f - floor)).coerceIn(floor, 1f)
            out += level
        }
        return out
    }

    fun evaluate(animations: List<AnimationSpec>, ctx: FormulaContext): AnimDelta {
        if (animations.isEmpty()) return AnimDelta()
        var dx = 0f
        var dy = 0f
        var sx = 1f
        var sy = 1f
        var rot = 0f
        var rotX = 0f
        var rotY = 0f
        var alpha = 1f
        var tintColor: Int? = null
        var pathTrim: Float = -1f

        val screens = ctx.screenCount.coerceAtLeast(1)
        val curScreen = 1f + ctx.scrollX.coerceIn(0f, 1f) * (screens - 1)

        fun applyComplex(spec: AnimationSpec, progress01: Float) {
            val kd = evaluateKeyframes(spec.keyframes, progress01)
            dx += kd.dxDp
            dy += kd.dyDp
            sx *= kd.scaleX
            sy *= kd.scaleY
            rot += kd.rotationDeg
            rotX += kd.rotXDeg
            rotY += kd.rotYDeg
            alpha *= kd.alphaMult
            if (kd.tintColor != null) tintColor = kd.tintColor
            if (kd.pathTrim >= 0f) pathTrim = kd.pathTrim
        }

        for (spec in animations) {
            val speedFactor = (spec.speed / 100f).coerceIn(0f, 10f)
            val amt = spec.amount * speedFactor
            val rad = Math.toRadians(spec.angleDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()

            when (spec.trigger) {
                AnimTrigger.BG_SCROLL -> {
                    val delta = curScreen - spec.centerScreen.coerceAtLeast(1)
                    val absD = abs(delta)
                    val mag = applyEase(absD.coerceIn(0f, 1f), spec) + (absD - 1f).coerceAtLeast(0f)
                    val signed = sign(delta) * mag
                    val clampedMag = applyEase(absD.coerceIn(0f, 1f), spec)
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += signed * amt * cosA
                            dy += signed * amt * sinA
                        }
                        AnimAction.ROTATE -> rot += signed * amt
                        AnimAction.ROTATE_3D_X -> rotX += signed * amt
                        AnimAction.ROTATE_3D_Y -> rotY += signed * amt
                        AnimAction.COMPLEX -> applyComplex(spec, clampedMag)
                        AnimAction.FADE_OUT -> alpha *= (1f - clampedMag * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_IN -> alpha *= (1f - (1f - clampedMag) * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_OUT -> {
                            val s = (1f - clampedMag * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s
                            sy *= s
                        }
                        AnimAction.SCALE_IN -> {
                            val s = (1f + clampedMag * (spec.amount.coerceIn(0f, 300f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s
                            sy *= s
                        }
                    }
                }

                AnimTrigger.GYRO -> {
                    val gx = ctx.gyroX.coerceIn(-1f, 1f)
                    val gy = ctx.gyroY.coerceIn(-1f, 1f)
                    val m = hypot(gx, gy).coerceIn(0f, 1f)
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += gx * amt
                            dy += gy * amt
                        }
                        AnimAction.ROTATE -> rot += gx * amt
                        AnimAction.ROTATE_3D_X -> rotX += gy * amt
                        AnimAction.ROTATE_3D_Y -> rotY += gx * amt
                        AnimAction.COMPLEX -> applyComplex(spec, ((gx + 1f) * 0.5f).coerceIn(0f, 1f))
                        AnimAction.FADE_OUT -> alpha *= (1f - m * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_IN -> alpha *= (1f - (1f - m) * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_OUT -> {
                            val s = (1f - m * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                        AnimAction.SCALE_IN -> {
                            val s = (1f + m * (spec.amount.coerceIn(0f, 300f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                    }
                }

                AnimTrigger.GLOBAL_SWITCH, AnimTrigger.FORMULA -> {
                    val key = spec.globalName.trim()
                    val rawP =
                        if (spec.trigger == AnimTrigger.FORMULA) {
                            ctx.formulaAnimProgress[key] ?: evalFormulaTarget(key, ctx)
                        } else {
                            ctx.globalAnimProgress[key]
                                ?: ctx.globalAnimProgress[key.lowercase()]
                                ?: run {
                                    val expr =
                                        if (key.contains('$') || key.contains('{')) key
                                        else "\$gv($key)\$"
                                    if (FormulaEngine.evalBool(expr, ctx, false)) 1f else 0f
                                }
                        }
                    val p = applyEase(rawP.coerceIn(0f, 1f), spec)
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += p * amt * cosA
                            dy += p * amt * sinA
                        }
                        AnimAction.ROTATE -> rot += p * amt
                        AnimAction.ROTATE_3D_X -> rotX += p * amt
                        AnimAction.ROTATE_3D_Y -> rotY += p * amt
                        AnimAction.COMPLEX -> applyComplex(spec, p)
                        AnimAction.FADE_IN -> alpha *= (1f - (1f - p) * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_OUT -> alpha *= (1f - p * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_IN -> {
                            val frac = spec.amount.coerceIn(0f, 100f) / 100f
                            val s = ((1f - frac) + p * frac).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                        AnimAction.SCALE_OUT -> {
                            val s = (1f - p * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                    }
                }

                AnimTrigger.UNLOCK -> {
                    val p = applyEase(ctx.unlockProgress.coerceIn(0f, 1f), spec)
                    val inv = 1f - p
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += inv * amt * cosA
                            dy += inv * amt * sinA
                        }
                        AnimAction.ROTATE -> rot += inv * amt
                        AnimAction.ROTATE_3D_X -> rotX += inv * amt
                        AnimAction.ROTATE_3D_Y -> rotY += inv * amt
                        AnimAction.COMPLEX -> applyComplex(spec, p)
                        AnimAction.FADE_IN -> alpha *= (1f - inv * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_OUT -> alpha *= (1f - p * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_IN -> {
                            val s = (1f - inv * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                        AnimAction.SCALE_OUT -> {
                            val s = (1f + inv * (spec.amount.coerceIn(0f, 300f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                    }
                }

                AnimTrigger.LOOP, AnimTrigger.LOOP_RETURN -> {
                    val dur = spec.durationMs.coerceAtLeast(250).toLong()
                    val totalDur = if (spec.repeatCount > 0) dur * (spec.repeatCount + 1) else Long.MAX_VALUE
                    val elapsed = ctx.nowMs - spec.delayMs.toLong()
                    val shifted = if (totalDur == Long.MAX_VALUE) {
                        ((elapsed % dur) + dur) % dur
                    } else {
                        val e = elapsed.coerceIn(0L, totalDur - 1)
                        e % dur
                    }
                    var phase = shifted.toFloat() / dur.toFloat()
                    // Handle alternate: reverse direction on odd repeats (works for infinite LOOP too)
                    if (spec.alternate) {
                        val cycleBase = if (totalDur == Long.MAX_VALUE) elapsed else elapsed.coerceIn(0L, totalDur - 1)
                        if (Math.floorMod(Math.floorDiv(cycleBase, dur), 2L) == 1L) phase = 1f - phase
                    }
                    val p =
                        if (spec.trigger == AnimTrigger.LOOP_RETURN) {
                            ((1.0 - cos(phase * 2.0 * PI)) * 0.5).toFloat()
                        } else {
                            applyEase(phase, spec)
                        }
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += p * amt * cosA
                            dy += p * amt * sinA
                        }
                        AnimAction.ROTATE -> rot += p * amt
                        AnimAction.ROTATE_3D_X -> rotX += p * amt
                        AnimAction.ROTATE_3D_Y -> rotY += p * amt
                        AnimAction.COMPLEX -> applyComplex(spec, p)
                        AnimAction.FADE_IN -> alpha *= (1f - (1f - p) * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_OUT -> alpha *= (1f - p * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_IN -> {
                            val s = (1f + p * (spec.amount.coerceIn(0f, 300f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                        AnimAction.SCALE_OUT -> {
                            val s = (1f - p * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                    }
                }

                AnimTrigger.AUDIO -> {
                    val bands = summarizeAudioSpectrum(ctx.audioFft)
                    val key = spec.globalName.trim().lowercase()
                    val rawP = when (key) {
                        "peak" -> bands.level
                        "bass" -> bands.bass
                        "low_mid", "lowmid" -> bands.lowMid
                        "high_mid", "highmid" -> bands.highMid
                        "treble" -> bands.treble
                        else -> ctx.scene.audioLevel.coerceIn(0f, 1f)
                    }
                    val p = applyEase(rawP.coerceIn(0f, 1f), spec)
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += p * amt * cosA
                            dy += p * amt * sinA
                        }
                        AnimAction.ROTATE -> rot += p * amt
                        AnimAction.ROTATE_3D_X -> rotX += p * amt
                        AnimAction.ROTATE_3D_Y -> rotY += p * amt
                        AnimAction.COMPLEX -> applyComplex(spec, p)
                        AnimAction.FADE_IN -> alpha *= (1f - (1f - p) * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_OUT -> alpha *= (1f - p * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_IN -> {
                            val s = (1f + p * (spec.amount.coerceIn(0f, 300f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                        AnimAction.SCALE_OUT -> {
                            val s = (1f - p * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                    }
                }

                AnimTrigger.TIME -> {
                    val key = spec.globalName.trim().lowercase()
                    val rawP = when (key) {
                        "second" -> (ctx.nowMs % 60_000L) / 60_000f
                        "minute" -> (ctx.nowMs % 3_600_000L) / 3_600_000f
                        "hour" -> {
                            val cal = Calendar.getInstance().apply { timeInMillis = ctx.nowMs }
                            val msInHalfDay =
                                (cal.get(Calendar.HOUR) * 3600L + cal.get(Calendar.MINUTE) * 60L + cal.get(Calendar.SECOND)) * 1000L +
                                    cal.get(Calendar.MILLISECOND)
                            msInHalfDay / 43_200_000f
                        }
                        "day" -> computeDayPhase(ctx.nowMs)
                        else -> (ctx.nowMs % 60_000L) / 60_000f
                    }
                    val p = applyEase(rawP.coerceIn(0f, 1f), spec)
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += p * amt * cosA
                            dy += p * amt * sinA
                        }
                        AnimAction.ROTATE -> rot += p * amt
                        AnimAction.ROTATE_3D_X -> rotX += p * amt
                        AnimAction.ROTATE_3D_Y -> rotY += p * amt
                        AnimAction.COMPLEX -> applyComplex(spec, p)
                        AnimAction.FADE_IN -> alpha *= (1f - (1f - p) * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_OUT -> alpha *= (1f - p * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_IN -> {
                            val s = (1f + p * (spec.amount.coerceIn(0f, 300f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                        AnimAction.SCALE_OUT -> {
                            val s = (1f - p * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                    }
                }

                AnimTrigger.EVENT -> {
                    val eventName = spec.globalName.trim()
                    val matches = ctx.scene.lastEvent.equals(eventName, ignoreCase = true) && ctx.scene.lastEventMs > 0L
                    val dur = spec.durationMs.coerceAtLeast(1).toLong()
                    val elapsed = ctx.nowMs - ctx.scene.lastEventMs
                    val rawP = if (matches && elapsed in 0L..dur) {
                        (elapsed.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val p = applyEase(rawP, spec)
                    when (spec.action) {
                        AnimAction.SCROLL -> {
                            dx += p * amt * cosA
                            dy += p * amt * sinA
                        }
                        AnimAction.ROTATE -> rot += p * amt
                        AnimAction.ROTATE_3D_X -> rotX += p * amt
                        AnimAction.ROTATE_3D_Y -> rotY += p * amt
                        AnimAction.COMPLEX -> applyComplex(spec, p)
                        AnimAction.FADE_IN -> alpha *= (1f - (1f - p) * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.FADE_OUT -> alpha *= (1f - p * (spec.amount.coerceIn(0f, 100f) / 100f)).coerceIn(0f, 1f)
                        AnimAction.SCALE_IN -> {
                            val s = (1f + p * (spec.amount.coerceIn(0f, 300f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                        AnimAction.SCALE_OUT -> {
                            val s = (1f - p * (spec.amount.coerceIn(0f, 95f) / 100f)).coerceAtLeast(0.05f)
                            sx *= s; sy *= s
                        }
                    }
                }
            }
        }

        return AnimDelta(
            dxDp = dx,
            dyDp = dy,
            scaleX = sx.coerceIn(0.05f, 8f),
            scaleY = sy.coerceIn(0.05f, 8f),
            rotationDeg = rot,
            rotXDeg = rotX,
            rotYDeg = rotY,
            alphaMult = alpha.coerceIn(0f, 1f),
            tintColor = tintColor,
            pathTrim = pathTrim,
        )
    }

    /** Returns true if any layer in [layer] uses continuous 60fps animations (`LOOP`, `LOOP_RETURN`, `TIME` second, `AUDIO`). */
    fun hasContinuousAnimations(layer: WidgetLayer): Boolean {
        if (layer.transform.animations.any {
            it.trigger == AnimTrigger.LOOP ||
            it.trigger == AnimTrigger.LOOP_RETURN ||
            it.trigger == AnimTrigger.AUDIO ||
            (it.trigger == AnimTrigger.TIME && it.globalName.trim().lowercase() == "second")
        }) return true
        return layer.childrenOf().any { hasContinuousAnimations(it) }
    }

    /** Returns true if any layer in [layer] uses event-triggered animations (`EVENT`). */
    fun hasEventAnimations(layer: WidgetLayer): Boolean {
        if (layer.transform.animations.any { it.trigger == AnimTrigger.EVENT }) return true
        return layer.childrenOf().any { hasEventAnimations(it) }
    }

    /** Returns true if any layer in [layer] uses gyroscope animations (`GYRO`). */
    fun hasGyroAnimations(layer: WidgetLayer): Boolean {
        if (layer.transform.animations.any { it.trigger == AnimTrigger.GYRO }) return true
        return layer.childrenOf().any { hasGyroAnimations(it) }
    }

    /** Returns true if any layer in [layer] is an audio spectrum [WidgetLayer.VisualizerLayer]. */
    fun hasAudioVisualizer(layer: WidgetLayer): Boolean {
        if (layer is WidgetLayer.VisualizerLayer) return true
        return layer.childrenOf().any { hasAudioVisualizer(it) }
    }

    /** Evaluates a `FORMULA` animation expression into a normalized 0f..1f target progress. */
    fun evalFormulaTarget(key: String, ctx: FormulaContext): Float {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return 0f
        val expr = if (trimmed.contains('$') || trimmed.contains('{')) trimmed else "\$$trimmed\$"
        val num = FormulaEngine.evalNumber(expr, ctx, Float.NaN)
        return when {
            !num.isNaN() -> (if (num > 1f) num / 100f else num).coerceIn(0f, 1f)
            FormulaEngine.evalBool(expr, ctx, false) -> 1f
            else -> 0f
        }
    }

    /** Collects all global switch names animated via `GLOBAL_SWITCH` triggers in [layer]. */
    fun collectAnimatedGlobals(layer: WidgetLayer, out: MutableMap<String, Int> = LinkedHashMap()): Map<String, Int> {
        for (a in layer.transform.animations) {
            if (a.trigger == AnimTrigger.GLOBAL_SWITCH && a.globalName.isNotBlank()) {
                val prev = out[a.globalName] ?: 0
                if (a.durationMs > prev) out[a.globalName] = a.durationMs.coerceIn(80, 4000)
            }
        }
        for (c in layer.childrenOf()) collectAnimatedGlobals(c, out)
        return out
    }

    /** Collects all `FORMULA` animation expressions and their transition durations in [layer]. */
    fun collectAnimatedFormulas(layer: WidgetLayer, out: MutableMap<String, Int> = LinkedHashMap()): Map<String, Int> {
        for (a in layer.transform.animations) {
            val key = a.globalName.trim()
            if (a.trigger == AnimTrigger.FORMULA && key.isNotEmpty()) {
                val prev = out[key] ?: 0
                if (a.durationMs > prev) out[key] = a.durationMs.coerceIn(80, 4000)
            }
        }
        for (c in layer.childrenOf()) collectAnimatedFormulas(c, out)
        return out
    }
}
