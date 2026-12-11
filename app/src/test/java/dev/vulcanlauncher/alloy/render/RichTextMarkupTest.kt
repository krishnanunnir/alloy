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
}
