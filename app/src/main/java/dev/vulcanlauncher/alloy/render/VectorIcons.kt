package dev.vulcanlauncher.alloy.render

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.vulcanlauncher.alloy.model.SvgOp
import dev.vulcanlauncher.alloy.model.parseSvgPathOps

/**
 * Crisp 24x24 pure-Canvas vector icon library + custom `svg:` / `svgf:` path renderer.
 * Works identically inside the Compose Editor preview and home-screen widget bitmaps.
 */
object VectorIcons {
    /** Built-in stroke SVG paths on a 24x24 viewBox (clean minimal Lucide/Material geometry). */
    val BUILTIN_STROKE_PATHS: Map<String, String> =
        linkedMapOf(
            "sun" to "M12 7 A5 5 0 1 0 12 17 A5 5 0 1 0 12 7 M12 2 V4 M12 20 V22 M4.93 4.93 L6.34 6.34 M17.66 17.66 L19.07 19.07 M2 12 H4 M20 12 H22 M4.93 19.07 L6.34 17.66 M17.66 6.34 L19.07 4.93",
            "moon" to "M20 14.5 A8 8 0 1 1 9.5 4 A6.5 6.5 0 0 0 20 14.5 Z",
            "cloud" to "M6.5 19 H17.5 A4.5 4.5 0 0 0 18.2 10.1 A6 6 0 0 0 6.8 8.6 A4.5 4.5 0 0 0 6.5 19 Z",
            "partly_cloudy" to "M12 3 V4.5 M5.6 5.6 L6.7 6.7 M18.4 5.6 L17.3 6.7 M8 11 A4 4 0 0 1 15.5 9.2 M7 19 H17.5 A4 4 0 0 0 18 11.1 A5.2 5.2 0 0 0 8.2 10.5 A3.8 3.8 0 0 0 7 19 Z",
            "rain" to "M6.5 15 H17.5 A4 4 0 0 0 18 7.1 A5.5 5.5 0 0 0 7.2 6.2 A4 4 0 0 0 6.5 15 Z M8 18 L7 21 M12 18 L11 21 M16 18 L15 21",
            "storm" to "M6.5 14 H17.5 A4 4 0 0 0 18 6.1 A5.5 5.5 0 0 0 7.2 5.2 A4 4 0 0 0 6.5 14 Z M13 14 L10 18.5 H13.5 L11 22",
            "snow" to "M6.5 15 H17.5 A4 4 0 0 0 18 7.1 A5.5 5.5 0 0 0 7.2 6.2 A4 4 0 0 0 6.5 15 Z M8 18.5 H8.1 M12 19.5 H12.1 M16 18.5 H16.1",
            "wind" to "M3 8 H15 A2.5 2.5 0 1 0 15 3 M3 13 H19 A2.5 2.5 0 1 1 19 18 M3 18 H11",
            "droplet" to "M12 2.5 C12 2.5 5.5 10 5.5 14.5 A6.5 6.5 0 0 0 18.5 14.5 C18.5 10 12 2.5 12 2.5 Z",
            "flame" to "M12 2.5 C14.5 6 18 9 18 14 A6 6 0 0 1 6 14 C6 11 7.5 8.5 9.5 6.5 C9.5 9 11 10 12 8.5 C12.5 6.5 12 2.5 12 2.5 Z",
            "bolt" to "M13 2 L4.5 13.5 H11.5 L10.5 22 L19.5 10.5 H12.5 Z",
            "battery" to "M3 7 H18 A1.5 1.5 0 0 1 19.5 8.5 V15.5 A1.5 1.5 0 0 1 18 17 H3 A1.5 1.5 0 0 1 1.5 15.5 V8.5 A1.5 1.5 0 0 1 3 7 Z M22 10.5 V13.5",
            "clock" to "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M12 7 V12 L15.5 14",
            "alarm" to "M12 5 A7.5 7.5 0 1 0 12 20 A7.5 7.5 0 1 0 12 5 M12 9 V12.5 L14.5 14 M5 3 L3 5 M19 3 L21 5",
            "calendar" to "M4 5 H20 A1.5 1.5 0 0 1 21.5 6.5 V19.5 A1.5 1.5 0 0 1 20 21 H4 A1.5 1.5 0 0 1 2.5 19.5 V6.5 A1.5 1.5 0 0 1 4 5 Z M16 2.5 V6 M8 2.5 V6 M2.5 10 H21.5",
            "play" to "M7 4.5 L19.5 12 L7 19.5 Z",
            "pause" to "M7 5 H10 V19 H7 Z M14 5 H17 V19 H14 Z",
            "prev" to "M18 5 L9 12 L18 19 Z M6 5 V19",
            "next" to "M6 5 L15 12 L6 19 Z M18 5 V19",
            "music" to "M9 18 A2.5 2.5 0 1 1 9 13 A2.5 2.5 0 1 1 9 18 M18 16 A2.5 2.5 0 1 1 18 11 A2.5 2.5 0 1 1 18 16 M11.5 15.5 V5 L20.5 3.5 V13.5",
            "bell" to "M18 8 A6 6 0 0 0 6 8 C6 15 3 17 3 17 H21 C21 17 18 15 18 8 M10.3 20.5 A2 2 0 0 0 13.7 20.5",
            "wifi" to "M2.5 8.5 A14 14 0 0 1 21.5 8.5 M6 12 A9 9 0 0 1 18 12 M9.5 15.5 A4.5 4.5 0 0 1 14.5 15.5 M12 19 H12.1",
            "bluetooth" to "M7 7 L17 17 L12 21 V3 L17 7 L7 17",
            "cpu" to "M7 7 H17 V17 H7 Z M9 2 V5 M15 2 V5 M9 19 V22 M15 19 V22 M2 9 H5 M2 15 H5 M19 9 H22 M19 15 H22",
            "hard_drive" to "M3 13 H21 L19 5 H5 Z M3 13 V18 A1.5 1.5 0 0 0 4.5 19.5 H19.5 A1.5 1.5 0 0 0 21 18 V13 M7 16 H7.1 M11 16 H11.1",
            "globe" to "M12 2.5 A9.5 9.5 0 1 0 12 21.5 A9.5 9.5 0 1 0 12 2.5 M2.5 12 H21.5 M12 2.5 A14 14 0 0 1 12 21.5 M12 2.5 A14 14 0 0 0 12 21.5",
            "pin" to "M12 21 C12 21 18.5 14.5 18.5 9.5 A6.5 6.5 0 1 0 5.5 9.5 C5.5 14.5 12 21 12 21 Z M12 7 A2.5 2.5 0 1 0 12 12 A2.5 2.5 0 1 0 12 7",
            "refresh" to "M20 12 A8 8 0 1 1 17.6 6.3 M20 4 V9 H15",
            "plus" to "M12 5 V19 M5 12 H19",
            "minus" to "M5 12 H19",
            "check" to "M4.5 12.5 L9.5 17.5 L19.5 6.5",
            "close" to "M6 6 L18 18 M18 6 L6 18",
            "star" to "M12 3 L14.8 8.8 L21 9.7 L16.5 14.1 L17.6 20.4 L12 17.4 L6.4 20.4 L7.5 14.1 L3 9.7 L9.2 8.8 Z",
            "heart" to "M12 20.5 C12 20.5 3.5 14.8 3.5 9 A4.5 4.5 0 0 1 12 6.8 A4.5 4.5 0 0 1 20.5 9 C20.5 14.8 12 20.5 12 20.5 Z",
            "sparkle" to "M12 2 L14.5 9.5 L22 12 L14.5 14.5 L12 22 L9.5 14.5 L2 12 L9.5 9.5 Z",
            "rss" to "M5 19 A1 1 0 1 0 5 17 A1 1 0 1 0 5 19 M4 11 A9 9 0 0 1 13 20 M4 4 A16 16 0 0 1 20 20",
            "search" to "M10.5 4 A6.5 6.5 0 1 0 10.5 17 A6.5 6.5 0 1 0 10.5 4 M15.5 15.5 L20.5 20.5",
            "home" to "M3.5 10.5 L12 3.5 L20.5 10.5 V20 H14.5 V14 H9.5 V20 H3.5 Z",
            "settings" to "M12 8.5 A3.5 3.5 0 1 0 12 15.5 A3.5 3.5 0 1 0 12 8.5 M12 2.5 V5 M12 19 V21.5 M4.8 4.8 L6.6 6.6 M17.4 17.4 L19.2 19.2 M2.5 12 H5 M19 12 H21.5 M4.8 19.2 L6.6 17.4 M17.4 6.6 L19.2 4.8",
            "edit" to "M4 20 H8 L19 9 L15 5 L4 16 Z M13.5 6.5 L17.5 10.5",
            "link" to "M10 14 L14 10 M8.5 16.5 L6.5 18.5 A3.5 3.5 0 0 1 1.5 13.5 L4.5 10.5 A3.5 3.5 0 0 1 9.5 10.5 M15.5 7.5 L17.5 5.5 A3.5 3.5 0 0 1 22.5 10.5 L19.5 13.5 A3.5 3.5 0 0 1 14.5 13.5",
            "arrow_up" to "M12 19 V5 M6 11 L12 5 L18 11",
            "arrow_right" to "M5 12 H19 M13 6 L19 12 L13 18",
            "timer" to "M9 2 H15 M12 6 A7.5 7.5 0 1 0 12 21 A7.5 7.5 0 1 0 12 6 M12 10 V13.5 L14.5 15",
            "coffee" to "M4 8 H16 V15 A4 4 0 0 1 12 19 H8 A4 4 0 0 1 4 15 Z M16 9.5 H18.5 A2.5 2.5 0 0 1 18.5 14.5 H16 M7 4 V6 M11 4 V6",
            "book" to "M4 4.5 A2.5 2.5 0 0 1 6.5 2 H20 V21 H6.5 A2.5 2.5 0 0 1 4 18.5 Z M4 18.5 A2.5 2.5 0 0 1 6.5 16 H20",
            "apps" to "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z",
            "lock" to "M5 11 H19 V20 H5 Z M8 11 V7.5 A4 4 0 0 1 16 7.5 V11",
            "thermometer" to "M14 14.76 V5 A2 2 0 0 0 10 5 V14.76 A4 4 0 1 0 14 14.76 Z",
        )

    val ICON_NAMES: List<String> = BUILTIN_STROKE_PATHS.keys.toList()

    fun drawIcon(
        canvas: Canvas,
        iconSpec: String,
        bounds: RectF,
        color: Int,
        strokeWidthPx: Float,
    ) {
        val trimmed = iconSpec.trim()
        val filled: Boolean
        val rawPath: String
        when {
            trimmed.startsWith("svgf:") -> {
                filled = true
                rawPath = trimmed.removePrefix("svgf:").trim()
            }
            trimmed.startsWith("svg:") -> {
                filled = false
                rawPath = trimmed.removePrefix("svg:").trim()
            }
            (trimmed.startsWith("M") || trimmed.startsWith("m")) && trimmed.contains(' ') -> {
                filled = false
                rawPath = trimmed
            }
            else -> {
                filled = false
                rawPath = BUILTIN_STROKE_PATHS[trimmed.lowercase()] ?: BUILTIN_STROKE_PATHS["sparkle"]!!
            }
        }
        val ops = parseSvgPathOps(rawPath) ?: return
        val path = Path()
        for (op in ops) {
            when (op) {
                is SvgOp.Move -> path.moveTo(op.x, op.y)
                is SvgOp.Line -> path.lineTo(op.x, op.y)
                is SvgOp.Cubic -> path.cubicTo(op.x1, op.y1, op.x2, op.y2, op.x, op.y)
                is SvgOp.Quad -> path.quadTo(op.x1, op.y1, op.x, op.y)
                SvgOp.Close -> path.close()
            }
        }
        val side = minOf(bounds.width(), bounds.height()).coerceAtLeast(1f)
        val scale = side / 24f
        val dx = bounds.left + (bounds.width() - side) * 0.5f
        val dy = bounds.top + (bounds.height() - side) * 0.5f
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        path.transform(m)

        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                if (filled) {
                    style = Paint.Style.FILL
                } else {
                    style = Paint.Style.STROKE
                    strokeWidth = strokeWidthPx
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
            }
        canvas.drawPath(path, paint)
    }

    /**
     * Builds a scaled Android [Path] from any SVG `d` string with exact `viewBoxW x viewBoxH` mapping,
     * `EVEN_ODD` support, and hard `maxOps` enforcement (`vwgt-2` [WidgetLayer.PathLayer]).
     */
    fun buildScaledPath(
        rawPath: String,
        viewBoxW: Float,
        viewBoxH: Float,
        bounds: RectF,
        evenOdd: Boolean = false,
        maxOps: Int = dev.vulcanlauncher.alloy.model.VWGT_MAX_PATH_OPS,
    ): Path? {
        val ops = parseSvgPathOps(rawPath.trim(), maxOps) ?: return null
        val path = Path()
        if (evenOdd) path.fillType = Path.FillType.EVEN_ODD
        var count = 0
        for (op in ops) {
            if (++count > maxOps) break
            when (op) {
                is SvgOp.Move -> path.moveTo(op.x, op.y)
                is SvgOp.Line -> path.lineTo(op.x, op.y)
                is SvgOp.Cubic -> path.cubicTo(op.x1, op.y1, op.x2, op.y2, op.x, op.y)
                is SvgOp.Quad -> path.quadTo(op.x1, op.y1, op.x, op.y)
                SvgOp.Close -> path.close()
            }
        }
        val safeVw = if (viewBoxW.isFinite()) viewBoxW.coerceAtLeast(1f) else 24f
        val safeVh = if (viewBoxH.isFinite()) viewBoxH.coerceAtLeast(1f) else 24f
        val sx = bounds.width() / safeVw
        val sy = bounds.height() / safeVh
        val m = Matrix().apply {
            setScale(sx, sy)
            postTranslate(bounds.left, bounds.top)
        }
        path.transform(m)
        return path
    }
}
