package dev.vulcanlauncher.alloy.host

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPinGuardTest {
    private val INVALID_ID = 0 // AppWidgetManager.INVALID_APPWIDGET_ID

    @Test
    fun requestCodesAreMonotonicAndUnique() {
        val codes = (0 until 100).map { WidgetPinGuard.nextRequestCode() }
        // All distinct.
        assertEquals(codes.size, codes.toSet().size)
        // Strictly increasing.
        for (i in 1 until codes.size) {
            assertTrue("code[$i=${codes[i]}] must be > code[$i-1=${codes[i - 1]}]", codes[i] > codes[i - 1])
        }
    }

    @Test
    fun requestCodesDoNotCollideWithHashCodes() {
        // The old code used token.hashCode() which can collide. Verify our codes are
        // in a dedicated range that increments by 1 each call.
        val a = WidgetPinGuard.nextRequestCode()
        val b = WidgetPinGuard.nextRequestCode()
        assertEquals(a + 1, b)
        assertNotEquals(a, b)
    }

    @Test
    fun rejectsInvalidAppWidgetId() {
        assertFalse(
            WidgetPinGuard.shouldBindPin(
                appWidgetId = INVALID_ID,
                invalidId = INVALID_ID,
                alreadyBound = false,
                providerMatches = true,
            ),
        )
    }

    @Test
    fun rejectsAlreadyBoundWidgetId() {
        // A launcher re-using an id that already hosts an Alloy widget must not overwrite it.
        assertFalse(
            WidgetPinGuard.shouldBindPin(
                appWidgetId = 42,
                invalidId = INVALID_ID,
                alreadyBound = true,
                providerMatches = true,
            ),
        )
    }

    @Test
    fun rejectsNonAlloyProvider() {
        // Launcher accepted the pin but bound it to a different provider package.
        assertFalse(
            WidgetPinGuard.shouldBindPin(
                appWidgetId = 42,
                invalidId = INVALID_ID,
                alreadyBound = false,
                providerMatches = false,
            ),
        )
    }

    @Test
    fun allowsFreshAlloyBoundId() {
        assertTrue(
            WidgetPinGuard.shouldBindPin(
                appWidgetId = 42,
                invalidId = INVALID_ID,
                alreadyBound = false,
                providerMatches = true,
            ),
        )
    }

    @Test
    fun rejectsAllInvalidCombinations() {
        // Every combination except the single valid one must be rejected.
        assertFalse(WidgetPinGuard.shouldBindPin(INVALID_ID, INVALID_ID, alreadyBound = false, providerMatches = false))
        assertFalse(WidgetPinGuard.shouldBindPin(INVALID_ID, INVALID_ID, alreadyBound = true, providerMatches = true))
        assertFalse(WidgetPinGuard.shouldBindPin(42, INVALID_ID, alreadyBound = true, providerMatches = false))
        assertFalse(WidgetPinGuard.shouldBindPin(42, INVALID_ID, alreadyBound = true, providerMatches = true))
        assertFalse(WidgetPinGuard.shouldBindPin(42, INVALID_ID, alreadyBound = false, providerMatches = false))
    }

    // --- shouldNotifyNotPlaced: unplaced pins give user feedback ---

    @Test
    fun notPlacedNotifiedWhenProviderMismatch() {
        // Launcher accepted the pin but bound it to a different provider package.
        assertTrue(
            WidgetPinGuard.shouldNotifyNotPlaced(
                appWidgetId = 42,
                invalidId = INVALID_ID,
                alreadyBound = false,
                providerMatches = false,
            ),
        )
    }

    @Test
    fun notPlacedNotifiedWhenAlreadyBound() {
        // Launcher re-used an id that already hosts one of our widgets.
        assertTrue(
            WidgetPinGuard.shouldNotifyNotPlaced(
                appWidgetId = 42,
                invalidId = INVALID_ID,
                alreadyBound = true,
                providerMatches = true,
            ),
        )
    }

    @Test
    fun notPlacedNotifiedWhenBothMismatchAndBound() {
        assertTrue(
            WidgetPinGuard.shouldNotifyNotPlaced(
                appWidgetId = 42,
                invalidId = INVALID_ID,
                alreadyBound = true,
                providerMatches = false,
            ),
        )
    }

    @Test
    fun notPlacedNotNotifiedForInvalidId() {
        // Pin never went through at all — no "not placed" feedback needed.
        assertFalse(
            WidgetPinGuard.shouldNotifyNotPlaced(
                appWidgetId = INVALID_ID,
                invalidId = INVALID_ID,
                alreadyBound = false,
                providerMatches = false,
            ),
        )
        assertFalse(
            WidgetPinGuard.shouldNotifyNotPlaced(
                appWidgetId = INVALID_ID,
                invalidId = INVALID_ID,
                alreadyBound = true,
                providerMatches = true,
            ),
        )
    }

    @Test
    fun notPlacedNotNotifiedForSuccessfulBind() {
        // When shouldBindPin returns true, shouldNotifyNotPlaced must return false.
        assertFalse(
            WidgetPinGuard.shouldNotifyNotPlaced(
                appWidgetId = 42,
                invalidId = INVALID_ID,
                alreadyBound = false,
                providerMatches = true,
            ),
        )
    }
}
