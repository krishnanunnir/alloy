package dev.vulcanlauncher.alloy.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextMarkupTest {
    @Test
    fun parsesNestedBoldColorAndScaleTags() {
        val parsed = parseBbCodeMarkup("It is [c=#E8721C][b]four[/b][/c] [size=1.4]thirty[/size]")
        assertEquals("It is four thirty", parsed.plainText)
        assertEquals(3, parsed.spans.size)
        assertTrue(parsed.spans.any { it.style == BbSpanStyle.Bold && it.start == 6 && it.end == 10 })
        assertTrue(parsed.spans.any { it.style is BbSpanStyle.Color && it.start == 6 && it.end == 10 })
        assertTrue(parsed.spans.any { it.style is BbSpanStyle.Scale && it.start == 11 && it.end == 17 })
    }

    @Test
    fun supAndSubCarryTheWebRunScale() {
        val parsed = parseBbCodeMarkup("100[sup][size=0.6]%[/size][/sup] H[sub]2")
        assertEquals("100% H2", parsed.plainText)
        assertTrue(parsed.spans.any { it.style == BbSpanStyle.Sup && it.start == 3 && it.end == 4 })
        assertTrue(parsed.spans.any { it.style == BbSpanStyle.Scale(0.68f) && it.start == 3 && it.end == 4 })
        assertTrue(parsed.spans.any { it.style == BbSpanStyle.Scale(0.6f) && it.start == 3 && it.end == 4 })
        assertTrue(parsed.spans.any { it.style == BbSpanStyle.Scale(0.68f) && it.start == 6 && it.end == 7 })
    }

    @Test
    fun handlesUnclosedAndUnknownTagsGracefully() {
        val unclosed = parseBbCodeMarkup("Hello [b]world")
        assertEquals("Hello world", unclosed.plainText)
        assertEquals(1, unclosed.spans.size)
        assertEquals(BbSpanStyle.Bold, unclosed.spans[0].style)

        val unknown = parseBbCodeMarkup("Keep [unknown] literal")
        assertEquals("Keep [unknown] literal", unknown.plainText)
        assertTrue(unknown.spans.isEmpty())
    }

    @Test
    fun tagLengthLimitMatchesWeb40() {
        // Web core.js parseBbCode: `close - i <= 40` (bumped from 28 for `[icon=name:#RRGGBBAA]`).
        val short = parseBbCodeMarkup("[b]x[/b]")
        assertEquals("x", short.plainText)
        assertEquals(1, short.spans.size)

        // "[icon=partly_cloudy:#FFE8721C]" has close - i == 29 (previously rejected at 28).
        val iconWithAlpha = parseBbCodeMarkup("[icon=partly_cloudy:#FFE8721C]!")
        assertEquals("\uFFFC!", iconWithAlpha.plainText)
        assertEquals(1, iconWithAlpha.spans.size)
        assertTrue(iconWithAlpha.spans[0].style is BbSpanStyle.InlineIcon)

        val longTagContent = "x".repeat(42) // close - i = 43 > 40
        val longTag = parseBbCodeMarkup("[$longTagContent]hello")
        assertEquals("[$longTagContent]hello", longTag.plainText)
        assertTrue(longTag.spans.isEmpty())
    }

    @Test
    fun sizeValidationMatchesWebRejectsOutOfRange() {
        // Web core.js: `sc > 0.2 && sc < 4` — out-of-range values are REJECTED (tag treated as literal),
        // not clamped. This differs from the old Kotlin behavior which coerced to 0.3f..4f.

        // Valid sizes within (0.2, 4) are accepted.
        val valid = parseBbCodeMarkup("[size=1.5]big[/size]")
        assertEquals("big", valid.plainText)
        assertTrue(valid.spans.any { it.style == BbSpanStyle.Scale(1.5f) })

        val validLow = parseBbCodeMarkup("[size=0.3]small[/size]")
        assertEquals("small", validLow.plainText)
        assertTrue(validLow.spans.any { it.style == BbSpanStyle.Scale(0.3f) })

        val validHigh = parseBbCodeMarkup("[size=3.9]huge[/size]")
        assertEquals("huge", validHigh.plainText)
        assertTrue(validHigh.spans.any { it.style == BbSpanStyle.Scale(3.9f) })

        // size=0.2 (boundary, not > 0.2) is rejected -> literal text.
        val atLowBoundary = parseBbCodeMarkup("[size=0.2]x[/size]")
        assertEquals("[size=0.2]x[/size]", atLowBoundary.plainText)
        assertTrue(atLowBoundary.spans.isEmpty())

        // size=0.1 (below range) is rejected -> literal text.
        val tooLow = parseBbCodeMarkup("[size=0.1]x[/size]")
        assertEquals("[size=0.1]x[/size]", tooLow.plainText)
        assertTrue(tooLow.spans.isEmpty())

        // size=4.0 (boundary, not < 4) is rejected -> literal text.
        val atHighBoundary = parseBbCodeMarkup("[size=4.0]x[/size]")
        assertEquals("[size=4.0]x[/size]", atHighBoundary.plainText)
        assertTrue(atHighBoundary.spans.isEmpty())

        // size=5.0 (above range) is rejected -> literal text.
        val tooHigh = parseBbCodeMarkup("[size=5.0]x[/size]")
        assertEquals("[size=5.0]x[/size]", tooHigh.plainText)
        assertTrue(tooHigh.spans.isEmpty())

        // Negative size is rejected.
        val negative = parseBbCodeMarkup("[size=-1]x[/size]")
        assertEquals("[size=-1]x[/size]", negative.plainText)
        assertTrue(negative.spans.isEmpty())

        // Non-numeric size is rejected.
        val nonNumeric = parseBbCodeMarkup("[size=abc]x[/size]")
        assertEquals("[size=abc]x[/size]", nonNumeric.plainText)
        assertTrue(nonNumeric.spans.isEmpty())
    }

    @Test
    fun sizeZeroPointOneIsRejectedNotClamped() {
        // Regression: old code clamped 0.1 to 0.3; web rejects it entirely.
        val parsed = parseBbCodeMarkup("A[size=0.1]B[/size]C")
        assertEquals("A[size=0.1]B[/size]C", parsed.plainText)
        assertTrue(parsed.spans.isEmpty())
    }

    @Test
    fun sizeFiveIsRejectedNotClamped() {
        // Regression: old code clamped 5.0 to 4.0; web rejects it entirely.
        val parsed = parseBbCodeMarkup("A[size=5]C[/size]D")
        // Note: [size=5] without decimal — parseFloat("5") = 5.0, which is not < 4, so rejected.
        assertEquals("A[size=5]C[/size]D", parsed.plainText)
        assertTrue(parsed.spans.isEmpty())
    }
}
