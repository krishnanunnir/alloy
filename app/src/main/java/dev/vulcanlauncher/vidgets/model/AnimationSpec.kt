package dev.vulcanlauncher.vidgets.model

import dev.vulcanlauncher.vidgets.formula.FormulaContext
import dev.vulcanlauncher.vidgets.formula.FormulaEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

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
    UNLOCK("unlock");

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
    OVERSHOOT("overshoot");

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
                alphaMult == 1f
}

/** Pure-JVM KLWP animation evaluator (1:1 mirrored in `web/index.html`). */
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
        }
    }

    /** Interpolates a multi-keyframe Complex Animation at normalized progress [progress01] (0..1). */
    fun evaluateKeyframes(keyframes: List<AnimKeyframe>, progress01: Float): AnimDelta {
        if (keyframes.isEmpty()) return AnimDelta()
        val sorted = keyframes.sortedBy { it.pos }
        val pct = (progress01.coerceIn(0f, 1f)) * 100f
        if (pct <= sorted.first().pos) {
            val k = sorted.first()
            return AnimDelta(k.dxDp, k.dyDp, k.scaleX, k.scaleY, k.rotationDeg, k.rotXDeg, k.rotYDeg, k.alpha.coerceIn(0f, 1f))
        }
        if (pct >= sorted.last().pos) {
            val k = sorted.last()
            return AnimDelta(k.dxDp, k.dyDp, k.scaleX, k.scaleY, k.rotationDeg, k.rotXDeg, k.rotYDeg, k.alpha.coerceIn(0f, 1f))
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
        return AnimDelta(
            dxDp = lerp(a.dxDp, b.dxDp),
            dyDp = lerp(a.dyDp, b.dyDp),
            scaleX = lerp(a.scaleX, b.scaleX).coerceIn(0.05f, 8f),
            scaleY = lerp(a.scaleY, b.scaleY).coerceIn(0.05f, 8f),
            rotationDeg = lerp(a.rotationDeg, b.rotationDeg),
            rotXDeg = lerp(a.rotXDeg, b.rotXDeg),
            rotYDeg = lerp(a.rotYDeg, b.rotYDeg),
            alphaMult = lerp(a.alpha, b.alpha).coerceIn(0f, 1f),
        )
    }

    /**
     * Deterministic multi-harmonic audio spectrum fallback (1:1 mirrored in `web/index.html`) used in Web Studio,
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
                    val mag = applyEase(absD.coerceIn(0f, 1f), spec.ease) + (absD - 1f).coerceAtLeast(0f)
                    val signed = sign(delta) * mag
                    val clampedMag = applyEase(absD.coerceIn(0f, 1f), spec.ease)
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
                    val p = applyEase(rawP.coerceIn(0f, 1f), spec.ease)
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
                    val p = applyEase(ctx.unlockProgress.coerceIn(0f, 1f), spec.ease)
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
                    val shifted = ((ctx.nowMs - spec.delayMs.toLong()) % dur + dur) % dur
                    val phase = shifted.toFloat() / dur.toFloat()
                    val p =
                        if (spec.trigger == AnimTrigger.LOOP_RETURN) {
                            ((1.0 - cos(phase * 2.0 * PI)) * 0.5).toFloat()
                        } else {
                            applyEase(phase, spec.ease)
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
        )
    }

    /** Returns true if any layer in [layer] uses continuous 60fps animations (`LOOP`, `LOOP_RETURN`). */
    fun hasContinuousAnimations(layer: WidgetLayer): Boolean {
        if (layer.transform.animations.any { it.trigger == AnimTrigger.LOOP || it.trigger == AnimTrigger.LOOP_RETURN }) return true
        return layer.childrenOf().any { hasContinuousAnimations(it) }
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
