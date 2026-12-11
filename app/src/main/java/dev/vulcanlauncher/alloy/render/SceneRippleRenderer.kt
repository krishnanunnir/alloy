package dev.vulcanlauncher.alloy.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.host.SceneBus
import dev.vulcanlauncher.alloy.host.SceneTapEvent
import dev.vulcanlauncher.alloy.model.SceneConfig
import dev.vulcanlauncher.alloy.model.SceneRippleMath
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Draws the opt-in wallpaper ripple/pulse reaction when an Alloy widget is tapped.
 * - Positioned tap (from cutout / sourceBounds): concentric luminous glow + expanding ring + echo ring.
 * - Unpositioned tap: subtle full-screen ambient radial pulse + edge glow.
 */
object SceneRippleRenderer {
    /**
     * Draws the active ripple onto [canvas]. Returns `true` while the ripple is still animating,
     * or `false` once expired so the caller can stop extra frames cleanly.
     */
    fun draw(
        canvas: Canvas,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        config: SceneConfig,
        tap: SceneTapEvent?,
        ctx: FormulaContext,
        nowMs: Long = ctx.nowMs,
    ): Boolean {
        if (!config.ripple || tap == null || widthPx <= 0 || heightPx <= 0) return false
        val frame =
            SceneRippleMath.evaluate(
                tapTimestampMs = tap.timestampMs,
                xNorm = tap.xNorm,
                yNorm = tap.yNorm,
                nowMs = nowMs,
                durationMs = config.rippleDurationMs,
            ) ?: return false

        val fallbackColor =
            FormulaEngine.parseHexColor(SceneBus.sharedAccentHex.ifEmpty { ctx.accentHex })
                ?: Color.WHITE
        val baseColor =
            if (config.rippleColor.isNotBlank()) {
                FormulaEngine.evalColorInt(config.rippleColor, ctx, fallbackColor)
            } else {
                fallbackColor
            }
        val rgb = baseColor and 0x00FFFFFF

        if (frame.positioned) {
            drawPositionedRipple(canvas, widthPx.toFloat(), heightPx.toFloat(), density, rgb, frame)
        } else {
            drawFullScreenPulse(canvas, widthPx.toFloat(), heightPx.toFloat(), rgb, frame)
        }
        return true
    }

    private fun drawPositionedRipple(
        canvas: Canvas,
        w: Float,
        h: Float,
        density: Float,
        rgb: Int,
        frame: dev.vulcanlauncher.alloy.model.SceneRippleFrame,
    ) {
        val cx = frame.xNorm * w
        val cy = frame.yNorm * h
        val maxDist = hypot(maxOf(cx, w - cx), maxOf(cy, h - cy)).coerceAtLeast(64f * density)
        val minR = 14f * density
        val maxR = maxDist * 0.58f
        val r = minR + (maxR - minR) * frame.radiusFraction

        val glowAlpha = (frame.alpha * 0.22f * 255f).roundToInt().coerceIn(0, 255)
        if (glowAlpha > 0 && r > 1f) {
            val glowPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    shader =
                        RadialGradient(
                            cx,
                            cy,
                            r,
                            intArrayOf(
                                (glowAlpha shl 24) or rgb,
                                ((glowAlpha / 2) shl 24) or rgb,
                                0x00000000 or rgb,
                            ),
                            floatArrayOf(0f, 0.58f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                }
            canvas.drawCircle(cx, cy, r, glowPaint)
        }

        val ringAlpha = (frame.alpha * 0.62f * 255f).roundToInt().coerceIn(0, 255)
        if (ringAlpha > 0) {
            val ringPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (3.4f - 2.0f * frame.progress).coerceAtLeast(1.1f) * density
                    color = (ringAlpha shl 24) or rgb
                }
            canvas.drawCircle(cx, cy, r, ringPaint)
        }

        if (frame.echoRadiusFraction > 0.01f) {
            val echoR = minR * 0.7f + (maxR * 0.72f - minR * 0.7f) * frame.echoRadiusFraction
            val echoAlpha = (frame.alpha * 0.34f * 255f).roundToInt().coerceIn(0, 255)
            if (echoAlpha > 0) {
                val echoPaint =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1.4f * density
                        color = (echoAlpha shl 24) or rgb
                    }
                canvas.drawCircle(cx, cy, echoR, echoPaint)
            }
        }
    }

    private fun drawFullScreenPulse(
        canvas: Canvas,
        w: Float,
        h: Float,
        rgb: Int,
        frame: dev.vulcanlauncher.alloy.model.SceneRippleFrame,
    ) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val diag = hypot(cx, cy).coerceAtLeast(64f)
        val r = diag * (0.35f + 0.85f * frame.radiusFraction)
        val centerAlpha = (frame.alpha * 0.16f * 255f).roundToInt().coerceIn(0, 255)
        val edgeAlpha = (frame.alpha * 0.24f * 255f).roundToInt().coerceIn(0, 255)
        if (centerAlpha <= 0 && edgeAlpha <= 0) return

        val pulsePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader =
                    RadialGradient(
                        cx,
                        cy,
                        r,
                        intArrayOf(
                            (centerAlpha shl 24) or rgb,
                            ((centerAlpha / 2) shl 24) or rgb,
                            (edgeAlpha shl 24) or rgb,
                            0x00000000 or rgb,
                        ),
                        floatArrayOf(0f, 0.55f, 0.88f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRect(0f, 0f, w, h, pulsePaint)
    }
}
