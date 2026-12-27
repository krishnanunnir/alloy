package dev.vulcanlauncher.alloy.formula

import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaEngineRegressionTest {
    private fun ctx(): FormulaContext = FormulaContext(nowMs = 1735689600000L)

    // --- Recursion depth bound (MAX_PARSE_DEPTH = 128) ---

    @Test
    fun deepPowerExpressionDoesNotStackOverflow() {
        val expr = "1^".repeat(50000) + "1"
        val result = FormulaEngine.evalStandaloneExpr(expr, ctx())
        assertNotNull("Should return an error result, not crash", result.error)
    }

    @Test
    fun deepParenthesesDoNotStackOverflow() {
        val expr = "(".repeat(50000) + "1" + ")".repeat(50000)
        val result = FormulaEngine.evalStandaloneExpr(expr, ctx())
        assertNotNull("Should return an error result, not crash", result.error)
    }

    @Test
    fun deepUnaryMinusDoesNotStackOverflow() {
        val expr = "-".repeat(50000) + "1"
        val result = FormulaEngine.evalStandaloneExpr(expr, ctx())
        assertNotNull("Should return an error result, not crash", result.error)
    }

    @Test
    fun deepNestedCallsDoNotStackOverflow() {
        val expr = "if(".repeat(500) + "1" + ",1,1)".repeat(500)
        val result = FormulaEngine.evalStandaloneExpr(expr, ctx())
        // May succeed or fail gracefully, but must not crash
        assertNotNull(result)
    }

    @Test
    fun reasonableDepthStillParses() {
        // Depth well under 128 should still work
        val expr = "(".repeat(50) + "1+1" + ")".repeat(50)
        val result = FormulaEngine.evalStandaloneExpr(expr, ctx())
        assertNull("Depth 50 should parse fine", result.error)
        assertEquals("2", result.value)
    }

    // --- evalStandaloneExpr catches all error types ---

    @Test
    fun evalStandaloneExprCatchesIllegalArgumentException() {
        // substr with negative length that would throw IllegalArgumentException
        val result = FormulaEngine.evalStandaloneExpr("substr(\"hello\", 0, -1)", ctx())
        assertNotNull(result) // Should not crash
    }

    @Test
    fun evalStandaloneExprReturnsCleanErrorForSyntaxError() {
        val result = FormulaEngine.evalStandaloneExpr("1 + + 2", ctx())
        assertNotNull(result.error)
    }

    // --- clamp with min > max ---

    @Test
    fun clampHandlesMinGreaterThanMax() {
        // clamp(v, min, max) where min > max should swap them
        assertEquals("5", FormulaEngine.evalStandaloneExpr("clamp(5, 10, 0)", ctx()).value)
        assertEquals("0", FormulaEngine.evalStandaloneExpr("clamp(-5, 10, 0)", ctx()).value)
        assertEquals("10", FormulaEngine.evalStandaloneExpr("clamp(15, 10, 0)", ctx()).value)
        // Normal case still works
        assertEquals("5", FormulaEngine.evalStandaloneExpr("clamp(5, 0, 10)", ctx()).value)
        assertEquals("0", FormulaEngine.evalStandaloneExpr("clamp(-5, 0, 10)", ctx()).value)
        assertEquals("10", FormulaEngine.evalStandaloneExpr("clamp(15, 0, 10)", ctx()).value)
    }

    @Test
    fun muClampHandlesMinGreaterThanMax() {
        // mu(clamp, ...) already handles this correctly — verify it still does
        assertEquals("5", FormulaEngine.evalStandaloneExpr("mu(clamp, 5, 10, 0)", ctx()).value)
    }

    // --- substr Int overflow ---

    @Test
    fun substrHandlesLargeStartPlusLen() {
        // start + len would overflow Int if both are large
        val result = FormulaEngine.evalStandaloneExpr("substr(\"hello\", 2, 2147483647)", ctx())
        assertNull(result.error)
        assertEquals("llo", result.value)
    }

    @Test
    fun substrHandlesMaxIntLen() {
        val result = FormulaEngine.evalStandaloneExpr("substr(\"abc\", 1, ${Int.MAX_VALUE})", ctx())
        assertNull(result.error)
        assertEquals("bc", result.value)
    }

    // --- tc(cut) Int overflow ---

    @Test
    fun tcCutHandlesLargeStartPlusLen() {
        val result = FormulaEngine.evalStandaloneExpr("tc(cut, \"hello\", 2, ${Int.MAX_VALUE})", ctx())
        assertNull(result.error)
        assertEquals("llo", result.value)
    }

    // --- mu(rnd) Int overflow on hi + 1 ---

    @Test
    fun muRndHandlesMaxIntHi() {
        // hi = Int.MAX_VALUE would overflow on hi + 1 with Int arithmetic
        val result = FormulaEngine.evalStandaloneExpr("mu(rnd, 0, ${Int.MAX_VALUE})", ctx())
        assertNull(result.error)
        val v = result.value.toLongOrNull()
        assertNotNull("rnd should return a number", v)
        assertTrue("rnd result should be >= 0", v!! >= 0)
    }

    @Test
    fun muRndHandlesNormalRange() {
        val result = FormulaEngine.evalStandaloneExpr("mu(rnd, 5, 10)", ctx())
        assertNull(result.error)
        val v = result.value.toIntOrNull()
        assertNotNull(v)
        assertTrue("rnd(5,10) should be in [5,10], got $v", v!! in 5..10)
    }

    // --- tc(n2w) Int.MIN_VALUE infinite recursion ---

    @Test
    fun n2wHandlesIntMinValue() {
        // Int.MIN_VALUE: -nIn == nIn (overflow), causing infinite recursion before fix
        val result = FormulaEngine.evalStandaloneExpr("tc(n2w, ${Int.MIN_VALUE})", ctx())
        assertNull("n2w(Int.MIN_VALUE) should not hang or crash", result.error)
        assertTrue(result.value.isNotEmpty())
    }

    @Test
    fun n2wHandlesNegativeNumbers() {
        assertEquals("minus five", FormulaEngine.evalStandaloneExpr("tc(n2w, -5)", ctx()).value)
        assertEquals("minus forty two", FormulaEngine.evalStandaloneExpr("tc(n2w, -42)", ctx()).value)
    }

    @Test
    fun n2wHandlesNormalNumbers() {
        assertEquals("zero", FormulaEngine.evalStandaloneExpr("tc(n2w, 0)", ctx()).value)
        assertEquals("forty two", FormulaEngine.evalStandaloneExpr("tc(n2w, 42)", ctx()).value)
        assertEquals("one hundred", FormulaEngine.evalStandaloneExpr("tc(n2w, 100)", ctx()).value)
        assertEquals("one thousand", FormulaEngine.evalStandaloneExpr("tc(n2w, 1000)", ctx()).value)
    }

    // --- evalRssFn no silent wrong-feed fallback ---

    @Test
    fun rssWithUnknownUrlReturnsEmpty() {
        val context = ctx().copy(
            rssFeeds = mapOf(
                "https://example.com/feed.xml" to listOf(
                    RssEntry("Title", "Desc", "Date", "https://example.com/1"),
                ),
            ),
        )
        // Query a different URL — should NOT fall back to the first feed
        val result = FormulaEngine.evalStandaloneExpr("rss(\"https://other.com/feed.xml\", 0, title)", context)
        assertEquals("", result.value)
    }

    @Test
    fun rssWithKnownUrlReturnsData() {
        val context = ctx().copy(
            rssFeeds = mapOf(
                "https://example.com/feed.xml" to listOf(
                    RssEntry("Title", "Desc", "Date", "https://example.com/1"),
                ),
            ),
        )
        val result = FormulaEngine.evalStandaloneExpr("rss(\"https://example.com/feed.xml\", 0, title)", context)
        assertEquals("Title", result.value)
    }

    // --- numberToWords direct tests ---

    @Test
    fun numberToWordsDirectIntMinValue() {
        val result = numberToWords(Int.MIN_VALUE)
        assertTrue(result.isNotEmpty())
        assertTrue(result.startsWith("minus"))
    }

    @Test
    fun numberToWordsDirectNormal() {
        assertEquals("zero", numberToWords(0))
        assertEquals("forty two", numberToWords(42))
        assertEquals("minus five", numberToWords(-5))
    }
}
