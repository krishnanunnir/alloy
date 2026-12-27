package dev.vulcanlauncher.alloy.host

/**
 * Pure-JVM Binder transaction budget calculator for widget RemoteViews.
 *
 * Android's Binder transaction buffer is 1 MB shared across the entire `updateAppWidget` call.
 * When multiple size variants are pushed as a `RemoteViews(map)`, every variant's inline
 * bitmaps land in the same transaction, so the per-variant budget must be divided by the
 * number of variants. Clock-hand and top-overlay bitmaps share the same budget as the main
 * widget bitmap because they ride in the same transaction.
 */
object WidgetBinderBudget {
    /** Total inline bitmap bytes allowed across one `updateAppWidget` Binder transaction. */
    const val TOTAL_INLINE_BYTES: Int = 420_000

    /**
     * Returns the inline bitmap budget for a single size variant when [sizeCount] variants
     * are bundled into one `RemoteViews(map)` transaction. Never returns less than 1 so a
     * single huge bitmap still falls back to the URI path rather than overflowing Binder.
     */
    fun perSizeBudget(totalBytes: Int = TOTAL_INLINE_BYTES, sizeCount: Int): Int {
        if (sizeCount <= 1) return totalBytes
        return (totalBytes / sizeCount).coerceAtLeast(1)
    }

    /** True when [totalBytes] fits within [budgetBytes] for inline Binder delivery. */
    fun fitsInline(totalBytes: Long, budgetBytes: Int): Boolean = totalBytes >= 0 && totalBytes <= budgetBytes

    /**
     * Aggregates the byte cost of every bitmap that would ride inline in one transaction:
     * the main render, the optional top overlay, and any analog-clock hand bitmaps.
     */
    fun aggregateBytes(vararg bitmapByteCounts: Long): Long {
        var sum = 0L
        for (c in bitmapByteCounts) {
            if (c > 0) sum += c
        }
        return sum
    }
}
