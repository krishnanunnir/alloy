package dev.vulcanlauncher.alloy.render

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.util.LruCache
import dev.vulcanlauncher.alloy.model.StyleFilterCache
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared 8 MiB byte-limited LRU cache for reusable icon-style surfaces:
 * - glyph-free top-level layer prefixes ([Bitmap]),
 * - pattern paint tiles ([Bitmap]),
 * - source-independent filter graph boundary outputs ([FloatArray], full float precision).
 *
 * Cached bitmaps are never manually recycled (they may still be referenced by a drawing pass or shader).
 */
internal class StyleSurfaceCache(maxBytes: Int = MAX_BYTES) : StyleFilterCache {
    private val maxEntryBytes = maxBytes / 2
    private val cache = object : LruCache<String, Any>(maxBytes) {
        override fun sizeOf(key: String, value: Any): Int = when (value) {
            is Bitmap -> value.allocationByteCount.coerceAtLeast(1)
            is FloatArray -> (value.size * 4).coerceAtLeast(1)
            else -> 1
        }
    }

    private val hitCount = AtomicLong()
    private val missCount = AtomicLong()

    fun getBitmap(key: String): Bitmap? = (cache.get(key) as? Bitmap)?.also { hitCount.incrementAndGet() }
        ?: run { missCount.incrementAndGet(); null }

    fun putBitmap(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled && bitmap.allocationByteCount in 1..maxEntryBytes) cache.put(key, bitmap)
    }

    override fun getFloat(key: String): FloatArray? = (cache.get(key) as? FloatArray)?.also { hitCount.incrementAndGet() }
        ?: run { missCount.incrementAndGet(); null }

    override fun putFloat(key: String, data: FloatArray) {
        val bytes = data.size.toLong() * 4L
        if (bytes in 1L..maxEntryBytes.toLong()) cache.put(key, data)
    }

    fun clear() = cache.evictAll()

    fun trimTo(bytes: Int) = cache.trimToSize(bytes.coerceAtLeast(0))

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        // Order branches from highest constant to lowest so UI_HIDDEN (20) is not shadowed by RUNNING_LOW (10).
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> cache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> cache.trimToSize(cache.maxSize() / 4)
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> cache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> cache.trimToSize(cache.maxSize() / 2)
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> cache.trimToSize(cache.maxSize() / 2)
        }
    }

    fun sizeBytes(): Int = cache.size()
    fun hits(): Long = hitCount.get()
    fun misses(): Long = missCount.get()

    companion object {
        const val MAX_BYTES = 8 * 1024 * 1024
        val shared = StyleSurfaceCache()
    }
}
