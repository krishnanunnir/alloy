package dev.vulcanlauncher.vidgets.model

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

const val MAX_SVG_PATH_CHARS = 16384
const val MAX_SVG_PATH_OPS = 256

/** Pure JVM drawing op inside an SVG path (`24x24` icon or arbitrary `vwgt-2` viewBox). */
sealed class SvgOp {
    data class Move(val x: Float, val y: Float) : SvgOp()

    data class Line(val x: Float, val y: Float) : SvgOp()

    data class Cubic(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : SvgOp()

    data class Quad(val x1: Float, val y1: Float, val x: Float, val y: Float) : SvgOp()

    data object Close : SvgOp()
}

/** Parses a bounded SVG path `d` string (`M/L/H/V/C/S/Q/T/A/Z`, absolute or relative). */
fun parseSvgPathOps(raw: String?, maxOps: Int = MAX_SVG_PATH_OPS): List<SvgOp>? {
    val d = raw?.trim() ?: return null
    if (d.isEmpty() || d.length > MAX_SVG_PATH_CHARS) return null
    val ops = ArrayList<SvgOp>(16)
    var i = 0
    val n = d.length
    var cmd = '\u0000'
    var cx = 0f
    var cy = 0f
    var sx = 0f
    var sy = 0f
    var lastCtrlX = 0f
    var lastCtrlY = 0f
    var lastCmd = '\u0000'

    fun skipSep() {
        while (i < n && (d[i] == ' ' || d[i] == ',' || d[i] == '\t' || d[i] == '\n' || d[i] == '\r')) i++
    }
    fun clamp(v: Float): Float = v.coerceIn(-10000f, 10000f)
    fun hasNumber(): Boolean {
        skipSep()
        if (i >= n) return false
        val ch = d[i]
        return ch in '0'..'9' || ch == '-' || ch == '+' || ch == '.'
    }
    fun nextFloat(): Float? {
        skipSep()
        val start = i
        if (i < n && (d[i] == '-' || d[i] == '+')) i++
        var digits = false
        while (i < n && d[i] in '0'..'9') {
            digits = true
            i++
        }
        if (i < n && d[i] == '.') {
            i++
            while (i < n && d[i] in '0'..'9') {
                digits = true
                i++
            }
        }
        if (!digits) return null
        if (i < n && (d[i] == 'e' || d[i] == 'E')) {
            val expPos = i
            i++
            if (i < n && (d[i] == '-' || d[i] == '+')) i++
            val dStart = i
            while (i < n && d[i] in '0'..'9') i++
            if (i == dStart) i = expPos
        }
        val v = d.substring(start, i).toFloatOrNull() ?: return null
        return if (v.isFinite()) v else null
    }
    fun nextFlag(): Int? {
        skipSep()
        if (i >= n) return null
        val ch = d[i]
        if (ch != '0' && ch != '1') return null
        i++
        return ch - '0'
    }
    fun addOp(op: SvgOp): Boolean {
        if (ops.size >= maxOps) return false
        ops += op
        return true
    }

    while (true) {
        skipSep()
        if (i >= n) break
        val ch = d[i]
        if (ch in 'A'..'Z' || ch in 'a'..'z') {
            cmd = ch
            i++
        } else if (cmd == '\u0000') {
            return null
        }
        when (cmd) {
            'Z', 'z' -> {
                if (!addOp(SvgOp.Close)) return null
                cx = sx
                cy = sy
                lastCmd = cmd
                cmd = '\u0000'
            }
            'M', 'm' -> {
                val x = nextFloat() ?: return null
                val y = nextFloat() ?: return null
                cx = clamp(if (cmd == 'm') cx + x else x)
                cy = clamp(if (cmd == 'm') cy + y else y)
                sx = cx
                sy = cy
                if (!addOp(SvgOp.Move(cx, cy))) return null
                lastCmd = cmd
                cmd = if (cmd == 'm') 'l' else 'L'
            }
            'L', 'l' -> {
                val x = nextFloat() ?: return null
                val y = nextFloat() ?: return null
                cx = clamp(if (cmd == 'l') cx + x else x)
                cy = clamp(if (cmd == 'l') cy + y else y)
                if (!addOp(SvgOp.Line(cx, cy))) return null
                lastCmd = cmd
            }
            'H', 'h' -> {
                val x = nextFloat() ?: return null
                cx = clamp(if (cmd == 'h') cx + x else x)
                if (!addOp(SvgOp.Line(cx, cy))) return null
                lastCmd = cmd
            }
            'V', 'v' -> {
                val y = nextFloat() ?: return null
                cy = clamp(if (cmd == 'v') cy + y else y)
                if (!addOp(SvgOp.Line(cx, cy))) return null
                lastCmd = cmd
            }
            'C', 'c' -> {
                val x1 = nextFloat() ?: return null
                val y1 = nextFloat() ?: return null
                val x2 = nextFloat() ?: return null
                val y2 = nextFloat() ?: return null
                val x = nextFloat() ?: return null
                val y = nextFloat() ?: return null
                val rel = cmd == 'c'
                val ax1 = clamp(if (rel) cx + x1 else x1)
                val ay1 = clamp(if (rel) cy + y1 else y1)
                val ax2 = clamp(if (rel) cx + x2 else x2)
                val ay2 = clamp(if (rel) cy + y2 else y2)
                val ax = clamp(if (rel) cx + x else x)
                val ay = clamp(if (rel) cy + y else y)
                if (!addOp(SvgOp.Cubic(ax1, ay1, ax2, ay2, ax, ay))) return null
                lastCtrlX = ax2
                lastCtrlY = ay2
                cx = ax
                cy = ay
                lastCmd = cmd
            }
            'S', 's' -> {
                val x2 = nextFloat() ?: return null
                val y2 = nextFloat() ?: return null
                val x = nextFloat() ?: return null
                val y = nextFloat() ?: return null
                val rel = cmd == 's'
                val hasPrev = lastCmd == 'C' || lastCmd == 'c' || lastCmd == 'S' || lastCmd == 's'
                val ax1 = if (hasPrev) clamp(2f * cx - lastCtrlX) else cx
                val ay1 = if (hasPrev) clamp(2f * cy - lastCtrlY) else cy
                val ax2 = clamp(if (rel) cx + x2 else x2)
                val ay2 = clamp(if (rel) cy + y2 else y2)
                val ax = clamp(if (rel) cx + x else x)
                val ay = clamp(if (rel) cy + y else y)
                if (!addOp(SvgOp.Cubic(ax1, ay1, ax2, ay2, ax, ay))) return null
                lastCtrlX = ax2
                lastCtrlY = ay2
                cx = ax
                cy = ay
                lastCmd = cmd
            }
            'Q', 'q' -> {
                val x1 = nextFloat() ?: return null
                val y1 = nextFloat() ?: return null
                val x = nextFloat() ?: return null
                val y = nextFloat() ?: return null
                val rel = cmd == 'q'
                val ax1 = clamp(if (rel) cx + x1 else x1)
                val ay1 = clamp(if (rel) cy + y1 else y1)
                val ax = clamp(if (rel) cx + x else x)
                val ay = clamp(if (rel) cy + y else y)
                if (!addOp(SvgOp.Quad(ax1, ay1, ax, ay))) return null
                lastCtrlX = ax1
                lastCtrlY = ay1
                cx = ax
                cy = ay
                lastCmd = cmd
            }
            'T', 't' -> {
                val x = nextFloat() ?: return null
                val y = nextFloat() ?: return null
                val rel = cmd == 't'
                val hasPrev = lastCmd == 'Q' || lastCmd == 'q' || lastCmd == 'T' || lastCmd == 't'
                val ax1 = if (hasPrev) clamp(2f * cx - lastCtrlX) else cx
                val ay1 = if (hasPrev) clamp(2f * cy - lastCtrlY) else cy
                val ax = clamp(if (rel) cx + x else x)
                val ay = clamp(if (rel) cy + y else y)
                if (!addOp(SvgOp.Quad(ax1, ay1, ax, ay))) return null
                lastCtrlX = ax1
                lastCtrlY = ay1
                cx = ax
                cy = ay
                lastCmd = cmd
            }
            'A', 'a' -> {
                val rxIn = nextFloat() ?: return null
                val ryIn = nextFloat() ?: return null
                val rotDeg = nextFloat() ?: return null
                val largeArc = nextFlag() ?: return null
                val sweep = nextFlag() ?: return null
                val x = nextFloat() ?: return null
                val y = nextFloat() ?: return null
                val ax = clamp(if (cmd == 'a') cx + x else x)
                val ay = clamp(if (cmd == 'a') cy + y else y)
                if (!appendSvgArc(ops, cx, cy, ax, ay, rxIn, ryIn, rotDeg, largeArc == 1, sweep == 1, maxOps)) return null
                cx = ax
                cy = ay
                lastCmd = cmd
            }
            else -> return null
        }
        if (cmd != '\u0000' && !hasNumber()) cmd = '\u0000'
    }
    return ops.takeIf { it.isNotEmpty() }
}

private fun appendSvgArc(
    ops: MutableList<SvgOp>,
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    rxIn: Float,
    ryIn: Float,
    rotDeg: Float,
    largeArc: Boolean,
    sweep: Boolean,
    maxOps: Int = MAX_SVG_PATH_OPS,
): Boolean {
    var rx = abs(rxIn.toDouble()).coerceAtMost(1000.0)
    var ry = abs(ryIn.toDouble()).coerceAtMost(1000.0)
    if (!rx.isFinite() || !ry.isFinite() || !rotDeg.isFinite()) return false
    if (rx < 1e-4 || ry < 1e-4 || (abs(x1 - x0) < 1e-4f && abs(y1 - y0) < 1e-4f)) {
        if (ops.size >= maxOps) return false
        ops += SvgOp.Line(x1, y1)
        return true
    }
    val phi = Math.toRadians(rotDeg.toDouble())
    val cosP = cos(phi)
    val sinP = sin(phi)
    val dx2 = (x0 - x1) / 2.0
    val dy2 = (y0 - y1) / 2.0
    val x1p = cosP * dx2 + sinP * dy2
    val y1p = -sinP * dx2 + cosP * dy2
    val lam = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry)
    if (lam > 1.0) {
        val s = sqrt(lam)
        rx *= s
        ry *= s
    }
    val rx2 = rx * rx
    val ry2 = ry * ry
    val num = (rx2 * ry2 - rx2 * y1p * y1p - ry2 * x1p * x1p).coerceAtLeast(0.0)
    val den = (rx2 * y1p * y1p + ry2 * x1p * x1p).coerceAtLeast(1e-9)
    val coef = (if (largeArc == sweep) -1.0 else 1.0) * sqrt(num / den)
    val cxp = coef * (rx * y1p / ry)
    val cyp = coef * (-ry * x1p / rx)
    val cx = cosP * cxp - sinP * cyp + (x0 + x1) / 2.0
    val cy = sinP * cxp + cosP * cyp + (y0 + y1) / 2.0

    fun angle(ux: Double, uy: Double, vx: Double, vy: Double): Double {
        val dot = ux * vx + uy * vy
        val len = sqrt((ux * ux + uy * uy) * (vx * vx + vy * vy)).coerceAtLeast(1e-9)
        val a = acos((dot / len).coerceIn(-1.0, 1.0))
        return if (ux * vy - uy * vx < 0.0) -a else a
    }
    val ux = (x1p - cxp) / rx
    val uy = (y1p - cyp) / ry
    val vx = (-x1p - cxp) / rx
    val vy = (-y1p - cyp) / ry
    val theta1 = angle(1.0, 0.0, ux, uy)
    var dTheta = angle(ux, uy, vx, vy)
    if (!sweep && dTheta > 0.0) dTheta -= 2.0 * Math.PI
    if (sweep && dTheta < 0.0) dTheta += 2.0 * Math.PI
    val segs = ceil(abs(dTheta) / (Math.PI / 2.0)).toInt().coerceIn(1, 4)
    val step = dTheta / segs
    val alpha = (4.0 / 3.0) * tan(step / 4.0)
    var t1 = theta1
    for (s in 0 until segs) {
        if (ops.size >= maxOps) return false
        val t2 = t1 + step
        val c1 = cos(t1)
        val s1 = sin(t1)
        val c2 = cos(t2)
        val s2 = sin(t2)
        val ep1x = c1 - alpha * s1
        val ep1y = s1 + alpha * c1
        val ep2x = c2 + alpha * s2
        val ep2y = s2 - alpha * c2
        fun mapX(ex: Double, ey: Double) = (cx + rx * cosP * ex - ry * sinP * ey).toFloat().coerceIn(-10000f, 10000f)
        fun mapY(ex: Double, ey: Double) = (cy + rx * sinP * ex + ry * cosP * ey).toFloat().coerceIn(-10000f, 10000f)
        val cx1 = mapX(ep1x, ep1y)
        val cy1 = mapY(ep1x, ep1y)
        val cx2 = mapX(ep2x, ep2y)
        val cy2 = mapY(ep2x, ep2y)
        val ex = mapX(c2, s2)
        val ey = mapY(c2, s2)
        if (!cx1.isFinite() || !cy1.isFinite() || !cx2.isFinite() || !cy2.isFinite() || !ex.isFinite() || !ey.isFinite()) {
            return false
        }
        ops += SvgOp.Cubic(cx1, cy1, cx2, cy2, ex, ey)
        t1 = t2
    }
    return true
}
