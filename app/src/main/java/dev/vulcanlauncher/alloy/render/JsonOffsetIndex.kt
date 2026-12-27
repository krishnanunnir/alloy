package dev.vulcanlauncher.alloy.render

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import org.json.JSONObject

/**
 * Byte-offset index over a large JSON file (the icon pack). Only key hashes and offsets stay in
 * memory (~12 bytes per entry); each value is read and parsed on demand from a local file copy.
 * Pure JVM so it is unit-tested without Android.
 */
internal class JsonOffsetIndex private constructor(
    private val file: File,
    private val hashes: IntArray,
    private val starts: IntArray,
    private val ends: IntArray,
    private val groups: ByteArray,
) {
    val size get() = hashes.size

    /** Value for [key] inside the object [group] (index into the `groups` given to [build]), or null. */
    fun get(group: Int, key: String): Any? {
        val h = key.hashCode()
        var lo = 0
        var hi = hashes.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (hashes[mid] < h) lo = mid + 1 else hi = mid
        }
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                while (lo < hashes.size && hashes[lo] == h) {
                    if (groups[lo].toInt() == group) {
                        raf.seek(starts[lo].toLong())
                        val bytes = ByteArray(ends[lo] - starts[lo])
                        raf.readFully(bytes)
                        // The slice is `"key": value`; JSONObject unescapes the key for an exact compare.
                        val obj = JSONObject("{" + String(bytes, Charsets.UTF_8) + "}")
                        if (obj.has(key)) return@use obj.get(key)
                    }
                    lo++
                }
                null
            }
        }.getOrNull()
    }

    private val keysCache = java.util.concurrent.ConcurrentHashMap<Triple<Int, Int, List<String?>>, List<String>>()

    /** Keys of [group] in file order, cached per (group, depth, groupNames) so repeated calls don't re-stream. */
    fun keys(group: Int, depth: Int, groupNames: List<String?>): List<String> =
        keysCache.getOrPut(Triple(group, depth, groupNames)) {
            val out = ArrayList<String>(size)
            file.inputStream().use { input ->
                scanJsonEntries(input, depth, null) { parent, key, _, _ ->
                    if (groupNames.indexOf(parent) == group) out += key
                }
            }
            out
        }

    companion object {
        private const val MAX_VALUE_BYTES = 1 shl 20

        /**
         * Streams [source] once into [file] while indexing every `key: value` at object [depth]
         * (1 = top level). At depth 2 the enclosing top-level key must be listed in [groupNames].
         */
        fun build(source: InputStream, file: File, depth: Int, groupNames: List<String?>): JsonOffsetIndex {
            require(depth in 1..2 && groupNames.size <= 127)
            file.parentFile?.mkdirs()
            val tmp = File.createTempFile(file.name, ".tmp", file.parentFile)
            var packed = LongArray(1024)
            val startList = IntArrayBuilder()
            val endList = IntArrayBuilder()
            val groupList = ByteArrayOutputStream()
            var count = 0
            try {
                tmp.outputStream().buffered().use { out ->
                    scanJsonEntries(source, depth, out) { parent, key, start, end ->
                        val group = groupNames.indexOf(if (depth == 1) null else parent)
                        if (group < 0) return@scanJsonEntries
                        require(end <= Int.MAX_VALUE && end - start <= MAX_VALUE_BYTES) { "JSON entry too large" }
                        if (count == packed.size) packed = packed.copyOf(count * 2)
                        packed[count] = (key.hashCode().toLong() shl 32) or count.toLong()
                        startList.add(start.toInt())
                        endList.add(end.toInt())
                        groupList.write(group)
                        count++
                    }
                }
                if (!tmp.renameTo(file)) {
                    file.delete()
                    check(tmp.renameTo(file)) { "Cannot cache $file" }
                }
            } finally {
                tmp.delete()
            }
            packed = packed.copyOf(count)
            packed.sort()
            val g = groupList.toByteArray()
            val hashes = IntArray(count)
            val starts = IntArray(count)
            val ends = IntArray(count)
            val groups = ByteArray(count)
            for (i in 0 until count) {
                val e = packed[i].toInt()
                hashes[i] = (packed[i] shr 32).toInt()
                starts[i] = startList[e]
                ends[i] = endList[e]
                groups[i] = g[e]
            }
            return JsonOffsetIndex(file, hashes, starts, ends, groups)
        }
    }
}

private class IntArrayBuilder {
    private var data = IntArray(1024)
    private var n = 0
    fun add(v: Int) {
        if (n == data.size) data = data.copyOf(n * 2)
        data[n++] = v
    }
    operator fun get(i: Int) = data[i]
}

/**
 * Minimal JSON tokenizer: calls [visit] with (enclosing top-level key, key, offset of the key's
 * opening quote, offset just past the value) for each member of an object at [depth].
 * Optionally tees every byte to [copy]. Keys are collected raw (escapes are not decoded).
 */
internal fun scanJsonEntries(
    source: InputStream,
    depth: Int,
    copy: OutputStream?,
    visit: (parent: String?, key: String, start: Long, end: Long) -> Unit,
) {
    val input = if (source is BufferedInputStream) source else BufferedInputStream(source, 1 shl 16)
    val buf = ByteArray(1 shl 16)
    val str = ByteArrayOutputStream()
    var pos = 0L
    var d = 0
    var inString = false
    var escaped = false
    var collecting = false
    var strStart = 0L
    var lastString: String? = null
    var lastStart = 0L
    var parent: String? = null
    var key: String? = null
    var keyStart = 0L
    var end = 0L
    while (true) {
        val read = input.read(buf)
        if (read < 0) break
        copy?.write(buf, 0, read)
        for (i in 0 until read) {
            val b = buf[i].toInt()
            if (inString) {
                end = pos + i + 1
                when {
                    escaped -> escaped = false
                    b == '\\'.code -> escaped = true
                    b == '"'.code -> {
                        inString = false
                        if (collecting) {
                            lastString = str.toString(Charsets.UTF_8.name())
                            lastStart = strStart
                        }
                    }
                }
                if (inString && collecting) {
                    if (str.size() < 4096) str.write(b) else collecting = false
                }
            } else {
                when (b) {
                    '"'.code -> {
                        inString = true
                        collecting = d <= depth
                        strStart = pos + i
                        str.reset()
                        // Clear stale lastString so an over-long key (>4096 bytes, collecting=false)
                        // never silently associates the value with the PREVIOUS key.
                        lastString = null
                    }
                    ':'.code -> if (d == depth) {
                        key = lastString
                        keyStart = lastStart
                    } else if (d == 1) {
                        parent = lastString
                    }
                    ','.code -> if (d == depth && key != null) {
                        visit(parent, key, keyStart, end)
                        key = null
                    }
                    '{'.code, '['.code -> d++
                    '}'.code, ']'.code -> {
                        if (d == depth && key != null) {
                            visit(parent, key, keyStart, end)
                            key = null
                        }
                        d--
                        require(d >= 0) { "Malformed JSON" }
                    }
                }
                // End of the last non-whitespace byte at this depth bounds the current value.
                if (b != ' '.code && b != '\n'.code && b != '\r'.code && b != '\t'.code &&
                    b != ','.code && !(d < depth && (b == '}'.code || b == ']'.code))
                ) {
                    end = pos + i + 1
                }
            }
        }
        pos += read
    }
    require(d == 0 && !inString) { "Truncated JSON" }
}
