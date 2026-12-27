package dev.vulcanlauncher.alloy.host

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetBinderBudgetTest {
    @Test
    fun singleSizeGetsFullBudget() {
        assertEquals(WidgetBinderBudget.TOTAL_INLINE_BYTES, WidgetBinderBudget.perSizeBudget(sizeCount = 1))
        assertEquals(WidgetBinderBudget.TOTAL_INLINE_BYTES, WidgetBinderBudget.perSizeBudget(sizeCount = 0))
    }

    @Test
    fun multiSizeDividesBudgetEvenly() {
        assertEquals(210_000, WidgetBinderBudget.perSizeBudget(sizeCount = 2))
        assertEquals(140_000, WidgetBinderBudget.perSizeBudget(sizeCount = 3))
        assertEquals(105_000, WidgetBinderBudget.perSizeBudget(sizeCount = 4))
        assertEquals(84_000, WidgetBinderBudget.perSizeBudget(sizeCount = 5))
    }

    @Test
    fun manySizesNeverDropBelowOne() {
        // Even with an absurd number of size variants the budget stays positive so the
        // comparison logic still works (everything falls back to URI).
        assertEquals(1, WidgetBinderBudget.perSizeBudget(sizeCount = 500_000))
        assertEquals(1, WidgetBinderBudget.perSizeBudget(sizeCount = Int.MAX_VALUE))
    }

    @Test
    fun customTotalBudgetIsRespected() {
        assertEquals(500, WidgetBinderBudget.perSizeBudget(totalBytes = 1000, sizeCount = 2))
        assertEquals(333, WidgetBinderBudget.perSizeBudget(totalBytes = 1000, sizeCount = 3))
        assertEquals(1000, WidgetBinderBudget.perSizeBudget(totalBytes = 1000, sizeCount = 1))
    }

    @Test
    fun fitsInlineRespectsBudget() {
        assertTrue(WidgetBinderBudget.fitsInline(0L, 420_000))
        assertTrue(WidgetBinderBudget.fitsInline(419_999L, 420_000))
        assertTrue(WidgetBinderBudget.fitsInline(420_000L, 420_000))
        assertFalse(WidgetBinderBudget.fitsInline(420_001L, 420_000))
        assertFalse(WidgetBinderBudget.fitsInline(1_048_576L, 420_000))
        assertFalse(WidgetBinderBudget.fitsInline(-1L, 420_000))
    }

    @Test
    fun aggregateSumsPositiveByteCounts() {
        assertEquals(0L, WidgetBinderBudget.aggregateBytes())
        assertEquals(100L, WidgetBinderBudget.aggregateBytes(100L))
        assertEquals(300L, WidgetBinderBudget.aggregateBytes(100L, 200L))
        assertEquals(600L, WidgetBinderBudget.aggregateBytes(100L, 200L, 300L))
        // Zero and negative counts are ignored.
        assertEquals(100L, WidgetBinderBudget.aggregateBytes(100L, 0L, -5L))
    }

    @Test
    fun multiSizeScenarioNeverExceedsTotalBudget() {
        // Simulates the RemoteViews(map) path: N variants each getting perSizeBudget bytes.
        // The sum across all variants must never exceed TOTAL_INLINE_BYTES.
        for (sizeCount in listOf(1, 2, 3, 4, 5, 8)) {
            val perSize = WidgetBinderBudget.perSizeBudget(sizeCount = sizeCount)
            val totalUsed = perSize.toLong() * sizeCount
            assertTrue(
                "sizeCount=$sizeCount perSize=$perSize total=$totalUsed exceeds ${WidgetBinderBudget.TOTAL_INLINE_BYTES}",
                totalUsed <= WidgetBinderBudget.TOTAL_INLINE_BYTES,
            )
        }
    }
}
