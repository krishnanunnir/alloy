package dev.vulcanlauncher.alloy.model

import kotlin.math.*

/**
 * One filter region. Images are row-major premultiplied RGBA in [0,1]. Every operation returns a fresh image.
 * Distances are in user units. Noise at pixel x samples user point `(x + phaseX) / pixelsPerUnit`: Chrome/Skia adds
 * half a user unit to the pixel centre, so a region starting at device pixel X0 has phase `X0 + 0.5 + 0.5 * pixelsPerUnit`.
 */
internal class StyleFilters(
    val width: Int,
    val height: Int,
    val pixelsPerUnit: Double,
    val phaseX: Double = 0.5 + 0.5 * pixelsPerUnit,
    val phaseY: Double = 0.5 + 0.5 * pixelsPerUnit,
) {
    init {
        require(width in 1..4096 && height in 1..4096 && pixelsPerUnit.isFinite() && pixelsPerUnit > 0)
    }

    private val size = width * height * 4
    private fun checkImage(image: FloatArray) = require(image.size == size)
    private fun Float.unit() = coerceIn(0f, 1f)
    private fun FloatArray.straight(i: Int, c: Int): Float =
        if (c == 3) this[i + 3] else if (this[i + 3] == 0f) 0f else this[i + c] / this[i + 3]

    // SVG 1.1 feTurbulence reference algorithm, no stitching. One shared
    // permutation shuffled AFTER generating all four sets of gradients.
    private class Perlin(seed: Int) {
        private val lattice = IntArray(256) { it }
        private val gx = DoubleArray(1024)
        private val gy = DoubleArray(1024)

        init {
            val modulus = 2147483647L
            var state = if (seed <= 0) 1 - seed.toLong() % (modulus - 1) else min(seed.toLong(), modulus - 1)
            fun random(): Int {
                state = state * 16807 % modulus
                return state.toInt()
            }
            for (i in gx.indices) {
                val x = (random() % 512 - 256) / 256.0
                val y = (random() % 512 - 256) / 256.0
                val length = sqrt(x * x + y * y)
                if (length > 0) {
                    gx[i] = x / length
                    gy[i] = y / length
                }
            }
            for (i in 255 downTo 1) {
                val j = random() % 256
                val tmp = lattice[j]
                lattice[j] = lattice[i]
                lattice[i] = tmp
            }
        }

        private fun dot(index: Int, x: Double, y: Double) = gx[index] * x + gy[index] * y
        private fun mix(a: Double, b: Double, t: Double) = a + t * (b - a)
        private fun curve(t: Double) = t * t * (3 - 2 * t)

        fun accumulate(out: FloatArray, i: Int, x: Double, y: Double, fractal: Boolean, weight: Double) {
            val ix = floor(x).toInt()
            val iy = floor(y).toInt()
            val u = x - ix
            val v = y - iy
            val left = lattice[ix and 255] + iy
            val right = lattice[(ix + 1) and 255] + iy
            val a = lattice[left and 255]
            val b = lattice[right and 255]
            val c = lattice[(left + 1) and 255]
            val d = lattice[(right + 1) and 255]
            for (channel in 0..3) {
                val k = channel * 256
                val top = mix(dot(k + a, u, v), dot(k + b, u - 1, v), curve(u))
                val bottom = mix(dot(k + c, u, v - 1), dot(k + d, u - 1, v - 1), curve(u))
                val n = mix(top, bottom, curve(v))
                out[i + channel] += (weight * if (fractal) n else abs(n)).toFloat()
            }
        }
    }

    fun turbulence(fx: Double, fy: Double = fx, octaves: Int = 1, seed: Int = 0, fractal: Boolean = false): FloatArray {
        require(fx in 0.0..16.0 && fy in 0.0..16.0 && octaves in 1..8)
        val noise = Perlin(seed)
        val out = FloatArray(size)
        for (y in 0 until height) for (x in 0 until width) {
            val i = (y * width + x) * 4
            // Chrome/Skia adds one device pixel to the pixel centre before
            // applying the base frequency. This phase matters even at 2x.
            var u = (x + phaseX) * fx / pixelsPerUnit
            var v = (y + phaseY) * fy / pixelsPerUnit
            var weight = 1.0
            repeat(octaves) {
                noise.accumulate(out, i, u, v, fractal, weight)
                u *= 2
                v *= 2
                weight *= .5
            }
            for (j in i..i + 3) out[j] = (if (fractal) .5f + .5f * out[j] else out[j]).unit()
            for (j in i..i + 2) out[j] *= out[i + 3]
        }
        return out
    }

    fun colorMatrix(src: FloatArray, m: FloatArray): FloatArray {
        checkImage(src)
        require(m.size == 20)
        val out = FloatArray(size)
        for (i in src.indices step 4) {
            val r = src.straight(i, 0)
            val g = src.straight(i, 1)
            val b = src.straight(i, 2)
            for (c in 3 downTo 0) {
                val j = 5 * c
                val value = (r*m[j] + g*m[j+1] + b*m[j+2] + src[i+3]*m[j+3] + m[j+4]).unit()
                out[i+c] = if (c == 3) value else value * out[i+3]
            }
        }
        return out
    }

    /** SourceAlpha: [src]'s alpha with black colour. */
    fun alpha(src: FloatArray): FloatArray {
        checkImage(src)
        return FloatArray(size).also { for (i in 3 until size step 4) it[i] = src[i] }
    }

    /** feGaussianBlur as Chrome draws it: the SVG spec's three box passes per axis, transparent outside the region.
     *  shortcut: where content touches the region's edge Chrome comes out brighter than this; match its edge mode if a style blurs against its region edge. */
    fun blur(src: FloatArray, sd: Double, alphaOnly: Boolean = false): FloatArray {
        checkImage(src)
        val d = floor(sd * pixelsPerUnit * 3 * sqrt(2 * PI) / 4 + .5).toInt()
        if (d <= 1) return src.copyOf()
        // (box width, pixels left of centre): odd d is three centred boxes; even d leans left, then right, then d + 1 centred.
        val boxes = if (d % 2 == 1) List(3) { d to (d - 1) / 2 } else listOf(d to d / 2, d to d / 2 - 1, d + 1 to d / 2)
        var a = src.copyOf()
        var b = FloatArray(size)
        for ((w, lo) in boxes) {
            if (alphaOnly) {
                boxAlpha(a, b, w, lo, width, height, 4, width * 4)
                boxAlpha(b, a, w, lo, height, width, width * 4, 4)
            } else {
                boxRgba(a, b, w, lo, width, height, 4, width * 4)
                boxRgba(b, a, w, lo, height, width, width * 4, 4)
            }
        }
        return a
    }

    /** One box pass on alpha only (for SourceAlpha blurs where R=G=B=0). */
    private fun boxAlpha(src: FloatArray, dst: FloatArray, w: Int, lo: Int, len: Int, lines: Int, step: Int, lineStep: Int) {
        val hi = w - 1 - lo
        val inv = 1f / w
        val initEnd = min(hi, len - 1)
        for (line in 0 until lines) {
            val start = line * lineStep + 3
            var sum = 0f
            for (k in 0..initEnd) sum += src[start + k * step]
            var idx = start
            for (i in 0 until len) {
                dst[idx] = sum * inv
                val add = i + hi + 1
                if (add < len) sum += src[start + add * step]
                val sub = i - lo
                if (sub >= 0) sum -= src[start + sub * step]
                idx += step
            }
        }
    }

    /** One box pass across all four RGBA channels together. */
    private fun boxRgba(src: FloatArray, dst: FloatArray, w: Int, lo: Int, len: Int, lines: Int, step: Int, lineStep: Int) {
        val hi = w - 1 - lo
        val inv = 1f / w
        val initEnd = min(hi, len - 1)
        for (line in 0 until lines) {
            val start = line * lineStep
            var s0 = 0f; var s1 = 0f; var s2 = 0f; var s3 = 0f
            for (k in 0..initEnd) {
                val p = start + k * step
                s0 += src[p]; s1 += src[p + 1]; s2 += src[p + 2]; s3 += src[p + 3]
            }
            var idx = start
            for (i in 0 until len) {
                dst[idx] = s0 * inv
                dst[idx + 1] = s1 * inv
                dst[idx + 2] = s2 * inv
                dst[idx + 3] = s3 * inv
                val add = i + hi + 1
                if (add < len) {
                    val p = start + add * step
                    s0 += src[p]; s1 += src[p + 1]; s2 += src[p + 2]; s3 += src[p + 3]
                }
                val sub = i - lo
                if (sub >= 0) {
                    val p = start + sub * step
                    s0 -= src[p]; s1 -= src[p + 1]; s2 -= src[p + 2]; s3 -= src[p + 3]
                }
                idx += step
            }
        }
    }

    enum class Op { OVER, IN, OUT, ARITHMETIC, MULTIPLY }

    fun composite(a: FloatArray, b: FloatArray, op: Op, k1: Float = 0f, k2: Float = 0f,
                  k3: Float = 0f, k4: Float = 0f): FloatArray {
        checkImage(a)
        checkImage(b)
        val out = FloatArray(size)
        when (op) {
            Op.OVER -> for (i in 0 until size step 4) {
                val inv = 1f - a[i + 3]
                out[i] = a[i] + b[i] * inv
                out[i + 1] = a[i + 1] + b[i + 1] * inv
                out[i + 2] = a[i + 2] + b[i + 2] * inv
                out[i + 3] = a[i + 3] + b[i + 3] * inv
            }
            Op.IN -> for (i in 0 until size step 4) {
                val ba = b[i + 3]
                out[i] = a[i] * ba
                out[i + 1] = a[i + 1] * ba
                out[i + 2] = a[i + 2] * ba
                out[i + 3] = a[i + 3] * ba
            }
            Op.OUT -> for (i in 0 until size step 4) {
                val inv = 1f - b[i + 3]
                out[i] = a[i] * inv
                out[i + 1] = a[i + 1] * inv
                out[i + 2] = a[i + 2] * inv
                out[i + 3] = a[i + 3] * inv
            }
            Op.MULTIPLY -> for (i in 0 until size step 4) {
                val invB = 1f - b[i + 3]
                val invA = 1f - a[i + 3]
                out[i] = a[i] * b[i] + a[i] * invB + b[i] * invA
                out[i + 1] = a[i + 1] * b[i + 1] + a[i + 1] * invB + b[i + 1] * invA
                out[i + 2] = a[i + 2] * b[i + 2] + a[i + 2] * invB + b[i + 2] * invA
                out[i + 3] = a[i + 3] * b[i + 3] + a[i + 3] * invB + b[i + 3] * invA
            }
            Op.ARITHMETIC -> for (i in 0 until size step 4) {
                val oa = (k1 * a[i + 3] * b[i + 3] + k2 * a[i + 3] + k3 * b[i + 3] + k4).coerceIn(0f, 1f)
                out[i + 3] = oa
                out[i] = (k1 * a[i] * b[i] + k2 * a[i] + k3 * b[i] + k4).coerceIn(0f, oa)
                out[i + 1] = (k1 * a[i + 1] * b[i + 1] + k2 * a[i + 1] + k3 * b[i + 1] + k4).coerceIn(0f, oa)
                out[i + 2] = (k1 * a[i + 2] * b[i + 2] + k2 * a[i + 2] + k3 * b[i + 2] + k4).coerceIn(0f, oa)
            }
        }
        return out
    }

    enum class Channel { R, G, B, A }

    fun displacementMap(src: FloatArray, map: FloatArray, scale: Double,
                        xChannel: Channel = Channel.A, yChannel: Channel = Channel.A): FloatArray {
        checkImage(src)
        checkImage(map)
        val out = FloatArray(size)
        val distance = (scale * pixelsPerUnit).toFloat()
        for (y in 0 until height) for (x in 0 until width) {
            val i = (y * width + x) * 4
            // Nearest texel (ties to lower index as in Skia), transparent black outside.
            val xx = ceil(x + .5f + distance * (map.straight(i, xChannel.ordinal) - .5f)).toInt() - 1
            val yy = ceil(y + .5f + distance * (map.straight(i, yChannel.ordinal) - .5f)).toInt() - 1
            if (xx in 0 until width && yy in 0 until height) {
                val j = (yy * width + xx) * 4
                src.copyInto(out, i, j, j + 4)
            }
        }
        return out
    }

    fun offset(src: FloatArray, dx: Double, dy: Double): FloatArray {
        checkImage(src)
        val out = FloatArray(size)
        val tx = dx * pixelsPerUnit
        val ty = dy * pixelsPerUnit
        for (y in 0 until height) for (x in 0 until width) {
            val u = x - tx
            val v = y - ty
            val i = (y * width + x) * 4
            val left = floor(u).toInt()
            val top = floor(v).toInt()
            for (yy in top..top + 1) for (xx in left..left + 1) {
                if (xx !in 0 until width || yy !in 0 until height) continue
                val weight = ((1 - abs(xx - u)) * (1 - abs(yy - v))).toFloat()
                val j = (yy * width + xx) * 4
                for (c in 0..3) out[i+c] += weight * src[j+c]
            }
        }
        return out
    }

    private fun FloatArray.paint(i: Int, rgb: Int, alpha: Float, intensity: Float = 1f) {
        for (c in 0..2) this[i+c] = (((rgb ushr (16 - 8*c)) and 255) * intensity / 255f).unit() * alpha
        this[i+3] = alpha
    }

    fun flood(rgb: Int, opacity: Float = 1f) = FloatArray(size).also {
        for (i in it.indices step 4) it.paint(i, rgb, opacity.unit())
    }

    fun diffuseLighting(src: FloatArray, surfaceScale: Double, azimuth: Double, elevation: Double,
                        diffuseConstant: Double = 1.0, rgb: Int = 0xffffff,
                        clampEdges: Boolean = false): FloatArray {
        checkImage(src)
        val az = Math.toRadians(azimuth)
        val el = Math.toRadians(elevation)
        val lx = cos(az) * cos(el)
        val ly = sin(az) * cos(el)
        val lz = sin(el)
        val out = FloatArray(size)
        val stride = width * 4
        for (y in 0 until height) for (x in 0 until width) {
            val i = (y * width + x) * 4 + 3
            val left = if (x == 0) 0 else 4
            val right = if (x == width - 1) 0 else 4
            val up = if (y == 0) 0 else stride
            val down = if (y == height - 1) 0 else stride
            // Truncate the smoothing kernel [1,2,1] at edges (sum 3 instead
            // of 4). One-sided differences need twice the central factor.
            // The SVG kernels are the default. Chrome's software backend
            // instead extends the edge texels and applies the interior kernel.
            val sx = if (clampEdges) 4 else 2 + (if (left != 0) 1 else 0) + (if (right != 0) 1 else 0)
            val sy = if (clampEdges) 4 else 2 + (if (up != 0) 1 else 0) + (if (down != 0) 1 else 0)
            var dx = 2 * (src[i+right] - src[i-left])
            var dy = 2 * (src[i+down] - src[i-up])
            if (clampEdges || up != 0) dx += src[i-up+right] - src[i-up-left]
            if (clampEdges || down != 0) dx += src[i+down+right] - src[i+down-left]
            if (clampEdges || left != 0) dy += src[i+down-left] - src[i-up-left]
            if (clampEdges || right != 0) dy += src[i+down+right] - src[i-up+right]
            val nx = -surfaceScale * pixelsPerUnit * dx * (if (sx == 4) 1 else 2) / sy
            val ny = -surfaceScale * pixelsPerUnit * dy * (if (sy == 4) 1 else 2) / sx
            val dot = (nx*lx + ny*ly + lz) / sqrt(nx*nx + ny*ny + 1)
            out.paint(i - 3, rgb, 1f, (diffuseConstant * max(0.0, dot)).toFloat())
        }
        return out
    }

    enum class Cell { DOT, BAR }

    /** Square tile at the origin. A centred dot (radius) or left-aligned full-height bar (width). */
    fun pattern(cell: Cell, pitch: Double, extent: Double, rgb: Int, opacity: Float = 1f,
                degrees: Double = 0.0): FloatArray {
        require(pitch > 0 && extent in 0.0..pitch)
        // Rasterize one cell at device resolution, then bilinearly repeat it
        // across the exact (fractional) period, as a browser pattern shader does.
        val period = pitch * pixelsPerUnit
        val side = ceil(period).toInt().coerceIn(1, 256)
        val radius = extent * side / pitch
        val tile = FloatArray(side * side)
        for (y in 0 until side) for (x in 0 until side) {
            val coverage = if (cell == Cell.BAR) (radius - x).toFloat().unit() else {
                var hits = 0
                for (row in 0..7) for (col in 0..7) {
                    val dx = abs(x + (col + .5) / 8 - side * .5)
                    val dy = abs(y + (row + .5) / 8 - side * .5)
                    // Approximate tiny circles with eight chords (under .16 px sagitta).
                    if (if (radius <= 2) max(dx, dy) + (sqrt(2.0)-1)*min(dx, dy) <= radius
                        else dx*dx + dy*dy <= radius*radius) hits++
                }
                hits / 64f
            }
            tile[y*side+x] = opacity.unit() * coverage
        }
        val angle = Math.toRadians(degrees)
        val cos = cos(angle) * side / period
        val sin = sin(angle) * side / period
        val out = FloatArray(size)
        for (y in 0 until height) for (x in 0 until width) {
            val u = (x + .5)*cos + (y + .5)*sin - .5
            val v = (y + .5)*cos - (x + .5)*sin - .5
            val tx = (u - floor(u)).toFloat()
            val ty = (v - floor(v)).toFloat()
            val x0 = Math.floorMod(floor(u).toInt(), side)
            val y0 = Math.floorMod(floor(v).toInt(), side)
            val x1 = (x0 + 1) % side
            val y1 = (y0 + 1) % side
            val top = tile[y0*side+x0]*(1-tx) + tile[y0*side+x1]*tx
            val bottom = tile[y1*side+x0]*(1-tx) + tile[y1*side+x1]*tx
            out.paint((y * width + x) * 4, rgb, top*(1-ty) + bottom*ty)
        }
        return out
    }

    companion object {
        fun toLinear(v: Float): Float = if (v <= .04045f) v / 12.92f else ((v + .055f) / 1.055f).pow(2.4f)
        fun toSrgb(v: Float): Float = if (v <= .0031308f) v * 12.92f else 1.055f * v.pow(1 / 2.4f) - .055f

        /** [img] with [f] applied to each straight colour channel; [quantize] rounds the result to 8-bit premultiplied. */
        fun convert(img: FloatArray, f: (Float) -> Float, quantize: Boolean): FloatArray {
            val out = FloatArray(img.size)
            for (i in img.indices step 4) {
                val a = img[i + 3]
                out[i + 3] = a
                if (a == 0f) continue
                for (c in 0..2) {
                    val v = f((img[i + c] / a).coerceIn(0f, 1f)) * a
                    out[i + c] = if (quantize) (v * 255 + .5f).toInt() / 255f else v
                }
            }
            return out
        }
    }
}
