package dev.vulcanlauncher.alloy.render

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import dev.vulcanlauncher.alloy.model.FontInspector
import dev.vulcanlauncher.alloy.model.FontTypefaceCache
import dev.vulcanlauncher.alloy.model.SfntFontInfo
import java.io.File

/**
 * Process-wide cache for embedded base64 fonts (`WidgetDocument.fonts`) and local disk fonts.
 *
 * - Writes content-addressed font files once into the app cache dir so `Typeface.Builder(File)` works on API 26+.
 * - Applies OpenType `wght` (and `ital`/`slnt`) variation axes via `Typeface.Builder.setFontVariationSettings` when present.
 * - Never re-decodes base64 or rebuilds `Typeface` on subsequent frames (including negative caching for corrupt fonts).
 */
object EmbeddedFontCache {
    private const val MAX_DISK_FONT_FILES = 32
    private const val MAX_FILE_CACHE_ENTRIES = 32

    @Volatile private var cacheDir: File? = null
    private val diskLock = Any()
    private val fileCacheLock = Any()

    private val embeddedCache =
        FontTypefaceCache<Typeface>(
            maxTypefaceEntries = 64,
            maxDecodedEntries = 32,
            typefaceBuilder = { bytes, sha256, info, weight, italic ->
                buildTypefaceFromBytes(bytes, sha256, info, weight, italic)
            },
        )

    private val fileTypefaceCache =
        object : LinkedHashMap<String, Typeface?>(MAX_FILE_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Typeface?>?): Boolean =
                size > MAX_FILE_CACHE_ENTRIES
        }

    fun init(context: Context) {
        val dir = File(context.applicationContext.cacheDir, "alloy_fonts")
        if (!dir.exists()) dir.mkdirs()
        cacheDir = dir
    }

    /** Clears in-memory decoded font/typeface LRU caches on memory pressure. */
    fun clearCaches() {
        embeddedCache.clear()
        synchronized(fileCacheLock) { fileTypefaceCache.clear() }
    }

    /** Resolves an embedded base64 font with requested [weight] (100..900) and [italic], or `null` if invalid/corrupt. */
    fun resolve(rawBase64: String, weight: Int, italic: Boolean): Typeface? =
        embeddedCache.resolve(rawBase64, weight, italic)

    /** Cached base `Typeface` loader for legacy disk `fonts/<name>` files in `WidgetRepository`. */
    fun loadFromFile(file: File): Typeface? {
        if (!file.isFile) return null
        val key = "${file.absolutePath}:${file.lastModified()}:${file.length()}"
        // Hold the lock across the disk read so concurrent misses for the same key don't thrash disk.
        synchronized(fileCacheLock) {
            if (fileTypefaceCache.containsKey(key)) return fileTypefaceCache[key]
            val loaded =
                runCatching {
                    val bytes = file.readBytes()
                    if (FontInspector.inspect(bytes) == null) return@runCatching null
                    Typeface.Builder(file).build()
                }.getOrNull()
            fileTypefaceCache[key] = loaded
            return loaded
        }
    }

    private fun buildTypefaceFromBytes(
        bytes: ByteArray,
        sha256: String,
        info: SfntFontInfo,
        weight: Int,
        italic: Boolean,
    ): Typeface? {
        val file = ensureDiskFontFile(bytes, sha256, info.format) ?: return null
        val plan = info.buildVariationPlan(weight, italic)
        return runCatching {
            val builder = Typeface.Builder(file)
            if (plan.variationSettings != null) {
                builder.setFontVariationSettings(plan.variationSettings)
                plan.appliedWeight?.let { builder.setWeight(it) }
                if (plan.appliedItalic) builder.setItalic(true)
            }
            val built = builder.build() ?: return@runCatching null
            when {
                plan.appliedWeight != null && (!italic || plan.appliedItalic) -> built
                plan.appliedWeight != null && italic -> applyItalicOnly(built, plan.appliedWeight)
                else -> applyWeightAndItalic(built, weight, italic)
            }
        }.getOrNull()
    }

    private fun applyItalicOnly(base: Typeface, weight: Int): Typeface =
        if (Build.VERSION.SDK_INT >= 28) {
            Typeface.create(base, weight.coerceIn(100, 900), true)
        } else {
            Typeface.create(base, Typeface.ITALIC)
        }

    fun applyWeightAndItalic(base: Typeface, weight: Int, italic: Boolean): Typeface =
        if (Build.VERSION.SDK_INT >= 28) {
            Typeface.create(base, weight.coerceIn(100, 900), italic)
        } else {
            val style =
                when {
                    weight >= 600 && italic -> Typeface.BOLD_ITALIC
                    weight >= 600 -> Typeface.BOLD
                    italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
            Typeface.create(base, style)
        }

    private fun ensureDiskFontFile(bytes: ByteArray, sha256: String, ext: String): File? {
        val dir =
            cacheDir ?: synchronized(diskLock) {
                // Double-checked: only one thread creates the fallback dir when init() wasn't called.
                cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: ".", "alloy_fonts").also {
                    if (!it.exists()) it.mkdirs()
                    cacheDir = it
                }
            }
        val target = File(dir, "$sha256.$ext")
        synchronized(diskLock) {
            if (target.isFile && target.length() == bytes.size.toLong()) {
                target.setLastModified(System.currentTimeMillis())
                return target
            }
            return runCatching {
                if (!dir.exists()) dir.mkdirs()
                val tmp = File(dir, "$sha256.tmp")
                try {
                    tmp.writeBytes(bytes)
                    if (!tmp.renameTo(target)) {
                        target.writeBytes(bytes)
                    }
                } finally {
                    // Also cleans partial files left by a failed write or interrupted process.
                    tmp.delete()
                }
                target.setLastModified(System.currentTimeMillis())
                pruneDiskCache(dir, keep = target)
                target
            }.getOrNull()
        }
    }

    private fun pruneDiskCache(dir: File, keep: File? = null) {
        val all = dir.listFiles { f -> f.isFile } ?: return
        val now = System.currentTimeMillis()
        val tmpCutoff = now - 5 * 60 * 1000L
        for (f in all) {
            if (f.name.endsWith(".tmp") && f != keep && f.lastModified() < tmpCutoff) f.delete()
        }
        val files = all.filter { !it.name.endsWith(".tmp") && it != keep }.sortedBy { it.lastModified() }
        val allowedOthers = MAX_DISK_FONT_FILES - (if (keep != null) 1 else 0)
        if (files.size <= allowedOthers) return
        for (i in 0 until (files.size - allowedOthers)) {
            files[i].delete()
        }
    }
}
