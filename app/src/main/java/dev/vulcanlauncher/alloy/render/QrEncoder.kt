package dev.vulcanlauncher.alloy.render

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level L, Versions 1..5,
 * up to 106 UTF-8 bytes). Zero external dependencies so Alloy stays lightweight and offline-first.
 */
object QrEncoder {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataBytes: Int,
        val ecBytes: Int,
        val alignCenter: Int, // 0 for v1
    )

    private val VERSIONS =
        listOf(
            VersionSpec(1, 21, 19, 7, 0),
            VersionSpec(2, 25, 34, 10, 18),
            VersionSpec(3, 29, 55, 15, 22),
            VersionSpec(4, 33, 80, 20, 26),
            VersionSpec(5, 37, 108, 26, 30),
        )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) GF_EXP[i] = GF_EXP[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else GF_EXP[GF_LOG[a] + GF_LOG[b]]

    private val rsGeneratorCache = java.util.concurrent.ConcurrentHashMap<Int, IntArray>()

    private fun rsGenerator(ecCount: Int): IntArray =
        rsGeneratorCache.getOrPut(ecCount) {
            var poly = intArrayOf(1)
            for (i in 0 until ecCount) {
                val next = IntArray(poly.size + 1)
                val factor = GF_EXP[i]
                for (j in poly.indices) {
                    next[j] = next[j] xor poly[j]
                    next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
                }
                poly = next
            }
            poly
        }

    private fun rsRemainder(data: IntArray, ecCount: Int): IntArray {
        val gen = rsGenerator(ecCount)
        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecCount - 1)
            rem[ecCount - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecCount) {
                    rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return rem
    }

    /** Trims [raw] to at most [maxBytes] without splitting a multi-byte UTF-8 sequence. */
    internal fun truncateUtf8Bytes(raw: ByteArray, maxBytes: Int): ByteArray {
        if (raw.size <= maxBytes) return raw
        if (maxBytes <= 0) return ByteArray(0)
        var end = maxBytes
        // Back up past any UTF-8 continuation bytes (10xxxxxx) at the cut boundary.
        if ((raw[end].toInt() and 0xC0) == 0x80) {
            while (end > 0 && (raw[end - 1].toInt() and 0xC0) == 0x80) end--
            // Drop the orphaned lead byte of the split sequence as well.
            if (end > 0 && (raw[end - 1].toInt() and 0xC0) == 0xC0) end--
        }
        return raw.copyOf(end)
    }

    /** Encodes [text] into a square Boolean matrix (`true` = dark module). */
    fun encode(text: String): Array<BooleanArray> {
        val raw = text.toByteArray(Charsets.UTF_8)
        val spec = VERSIONS.firstOrNull { raw.size + 2 <= it.dataBytes } ?: VERSIONS.last()
        val payload = truncateUtf8Bytes(raw, spec.dataBytes - 2)

        // 1. Build bit stream: Mode 0100 (Byte) + 8-bit length + bytes + terminator + pad bytes
        val bits = ArrayList<Int>(spec.dataBytes * 8)
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits += (value ushr i) and 1
        }
        pushBits(0b0100, 4)
        pushBits(payload.size, 8)
        for (b in payload) pushBits(b.toInt() and 0xFF, 8)
        val maxBits = spec.dataBytes * 8
        val term = minOf(4, maxBits - bits.size)
        repeat(term) { bits += 0 }
        while (bits.size % 8 != 0) bits += 0

        val dataCodewords = IntArray(spec.dataBytes)
        var byteIdx = 0
        var i = 0
        while (i < bits.size && byteIdx < spec.dataBytes) {
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i + b]
            dataCodewords[byteIdx++] = v
            i += 8
        }
        var padToggle = true
        while (byteIdx < spec.dataBytes) {
            dataCodewords[byteIdx++] = if (padToggle) 0xEC else 0x11
            padToggle = !padToggle
        }

        val ecCodewords = rsRemainder(dataCodewords, spec.ecBytes)
        val allCodewords = IntArray(spec.dataBytes + spec.ecBytes)
        System.arraycopy(dataCodewords, 0, allCodewords, 0, spec.dataBytes)
        System.arraycopy(ecCodewords, 0, allCodewords, spec.dataBytes, spec.ecBytes)

        // 2. Place function patterns (finders, separators, timing, dark module, alignment)
        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunction = Array(n) { BooleanArray(n) }

        fun setFn(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until n && y in 0 until n) {
                modules[y][x] = dark
                isFunction[y][x] = true
            }
        }

        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val x = cx + dx
                    val y = cy + dy
                    if (x !in 0 until n || y !in 0 until n) continue
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFn(x, y, dist != 2 && dist != 4)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(n - 4, 3)
        drawFinder(3, n - 4)

        // Timing patterns
        for (t in 8 until n - 8) {
            setFn(t, 6, t % 2 == 0)
            setFn(6, t, t % 2 == 0)
        }

        // Alignment pattern (v2..v5 have a single bottom-right center)
        if (spec.alignCenter > 0) {
            val c = spec.alignCenter
            for (dy in -2..2) {
                for (dx in -2..2) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFn(c + dx, c + dy, dist != 1)
                }
            }
        }

        // Reserve format info cells & set fixed dark module
        for (k in 0..8) {
            if (k != 6) {
                isFunction[8][k] = true
                isFunction[k][8] = true
            }
        }
        for (k in n - 8 until n) {
            isFunction[8][k] = true
            isFunction[k][8] = true
        }
        setFn(8, n - 8, true)

        // 3. Place data & EC bits in upward/downward 2-column zig-zag with Mask 0: (x + y) % 2 == 0
        var bitIdx = 0
        val totalBits = allCodewords.size * 8
        var right = n - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right-- // skip vertical timing column
            for (step in 0 until n) {
                val y = if (upward) n - 1 - step else step
                for (dx in 0..1) {
                    val x = right - dx
                    if (!isFunction[y][x]) {
                        val bit =
                            if (bitIdx < totalBits) {
                                ((allCodewords[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) == 1
                            } else false
                        bitIdx++
                        val masked = if ((x + y) % 2 == 0) !bit else bit
                        modules[y][x] = masked
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        // 4. Write format info bits (EC Level L = 01, Mask 0 = 000 -> 5-bit data = 0b01000)
        val fmtData = 0b01000
        var rem = fmtData shl 10
        for (shift in 14 downTo 10) {
            if (((rem ushr shift) and 1) != 0) rem = rem xor (0x537 shl (shift - 10))
        }
        val formatBits = ((fmtData shl 10) or rem) xor 0x5412

        fun fmtBit(idx: Int): Boolean = ((formatBits ushr idx) and 1) != 0
        // Around top-left finder
        for (k in 0..5) modules[8][k] = fmtBit(14 - k)
        modules[8][7] = fmtBit(8)
        modules[8][8] = fmtBit(7)
        modules[7][8] = fmtBit(6)
        for (k in 0..5) modules[5 - k][8] = fmtBit(5 - k)
        // Bottom-left and top-right copies
        for (k in 0..6) modules[n - 1 - k][8] = fmtBit(14 - k)
        for (k in 0..7) modules[8][n - 8 + k] = fmtBit(7 - k)

        return modules
    }
}
