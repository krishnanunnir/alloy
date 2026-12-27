package dev.vulcanlauncher.alloy.model

const val SCENE_RIPPLE_DEFAULT_DURATION_MS = 750
const val SCENE_RIPPLE_MIN_DURATION_MS = 250
const val SCENE_RIPPLE_MAX_DURATION_MS = 2000

/**
 * Opt-in cross-surface scene reactivity settings on a [WidgetDocument] (wallpaper documents).
 * Defaults to disabled so existing wallpapers behave identically.
 */
data class SceneConfig(
    val ripple: Boolean = false,
    val rippleColor: String = "",
    val rippleDurationMs: Int = SCENE_RIPPLE_DEFAULT_DURATION_MS,
    val targetFps: Int = 30,
    val batteryMode: String = "auto", // "auto", "eco", "full"
)

/** Clamps a raw target FPS into the safe `10..60` range. */
fun clampTargetFps(raw: Int): Int = raw.coerceIn(10, 60)

/** Normalizes a raw battery mode string into `"auto"`, `"eco"`, or `"full"`. */
fun normalizeBatteryMode(raw: String?): String =
    when (raw?.trim()?.lowercase()) {
        "eco" -> "eco"
        "full" -> "full"
        else -> "auto"
    }

/** Evaluated ripple/pulse frame parameters at a single instant in time. */
data class SceneRippleFrame(
    val progress: Float,
    val radiusFraction: Float,
    val echoRadiusFraction: Float,
    val alpha: Float,
    val positioned: Boolean,
    val xNorm: Float,
    val yNorm: Float,
)

/** Pure-JVM timing and easing math for cross-surface widget-tap ripples on the live wallpaper. */
object SceneRippleMath {
    fun clampDurationMs(raw: Int): Int =
        raw.coerceIn(SCENE_RIPPLE_MIN_DURATION_MS, SCENE_RIPPLE_MAX_DURATION_MS)

    fun isActive(tapTimestampMs: Long, nowMs: Long, durationMs: Int): Boolean {
        if (tapTimestampMs <= 0L) return false
        val dur = clampDurationMs(durationMs).toLong()
        val ageMs = nowMs - tapTimestampMs
        return ageMs in 0L until dur
    }

    /** Returns frame parameters while the ripple is alive, or `null` once expired or invalid. */
    fun evaluate(
        tapTimestampMs: Long,
        xNorm: Float,
        yNorm: Float,
        nowMs: Long,
        durationMs: Int,
    ): SceneRippleFrame? {
        if (tapTimestampMs <= 0L) return null
        val dur = clampDurationMs(durationMs).toFloat()
        val ageMs = nowMs - tapTimestampMs
        if (ageMs < 0L || ageMs >= dur) return null
        val t = (ageMs / dur).coerceIn(0f, 1f)
        val inv = 1f - t
        // Cubic ease-out expansion for crisp initial impulse
        val radiusFrac = 1f - inv * inv * inv
        val lagT = ((t - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val lagInv = 1f - lagT
        val echoRadiusFrac = 1f - lagInv * lagInv * lagInv
        // Fast 8% attack, smooth quadratic decay to 0 at t = 1
        val attack = (t / 0.08f).coerceIn(0f, 1f)
        val alpha = (attack * inv * inv).coerceIn(0f, 1f)
        val positioned = xNorm.isFinite() && yNorm.isFinite()
        return SceneRippleFrame(
            progress = t,
            radiusFraction = radiusFrac,
            echoRadiusFraction = echoRadiusFrac,
            alpha = alpha,
            positioned = positioned,
            xNorm = if (positioned) xNorm.coerceIn(0f, 1f) else Float.NaN,
            yNorm = if (positioned) yNorm.coerceIn(0f, 1f) else Float.NaN,
        )
    }
}
