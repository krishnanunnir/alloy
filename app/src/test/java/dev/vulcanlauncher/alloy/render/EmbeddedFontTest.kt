package dev.vulcanlauncher.alloy.render

import dev.vulcanlauncher.alloy.model.FontInspector
import dev.vulcanlauncher.alloy.model.FontTypefaceCache
import dev.vulcanlauncher.alloy.model.lookupEmbeddedFont
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddedFontTest {
    private data class AxisDef(val tag: String, val min: Float, val def: Float, val max: Float)

    private fun buildSfnt(magic: Int = 0x00010000, axes: List<AxisDef> = emptyList()): ByteArray {
        val hasFvar = axes.isNotEmpty()
        val numTables = if (hasFvar) 1 else 0
        val headerSize = 12 + numTables * 16
        val fvarSize = if (hasFvar) 16 + axes.size * 20 else 0
        val buf = ByteBuffer.allocate(headerSize + fvarSize).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(magic)
        buf.putShort(numTables.toShort())
        buf.putShort(0)
        buf.putShort(0)
        buf.putShort(0)
        if (hasFvar) {
            buf.put("fvar".toByteArray(Charsets.US_ASCII))
            buf.putInt(0) // checkSum
            buf.putInt(headerSize) // offset
            buf.putInt(fvarSize) // length
            // fvar header
            buf.putShort(1) // majorVersion
            buf.putShort(0) // minorVersion
            buf.putShort(16) // axesArrayOffset
            buf.putShort(2) // reserved
            buf.putShort(axes.size.toShort()) // axisCount
            buf.putShort(20) // axisSize
            buf.putShort(0) // instanceCount
            buf.putShort(0) // instanceSize
            for (ax in axes) {
                buf.put(ax.tag.toByteArray(Charsets.US_ASCII))
                buf.putInt((ax.min * 65536f).toInt())
                buf.putInt((ax.def * 65536f).toInt())
                buf.putInt((ax.max * 65536f).toInt())
                buf.putShort(0) // flags
                buf.putShort(256) // axisNameID
            }
        }
        return buf.array()
    }

    @Test
    fun inspectsStaticTtfOtfAndVariableWghtItalSlntAxes() {
        val staticTtf = FontInspector.inspect(buildSfnt(0x00010000))
        assertNotNull(staticTtf)
        assertEquals("ttf", staticTtf!!.format)
        assertFalse(staticTtf.hasWghtAxis)
        assertNull(staticTtf.buildVariationPlan(700, true).variationSettings)

        val staticOtf = FontInspector.inspect(buildSfnt(0x4F54544F))
        assertNotNull(staticOtf)
        assertEquals("otf", staticOtf!!.format)

        val varFont =
            FontInspector.inspect(
                buildSfnt(
                    0x00010000,
                    listOf(
                        AxisDef("wght", 200f, 400f, 800f),
                        AxisDef("ital", 0f, 0f, 1f),
                    ),
                ),
            )
        assertNotNull(varFont)
        assertTrue(varFont!!.hasWghtAxis)
        assertEquals(200f, varFont.wghtMin!!, 0.01f)
        assertEquals(800f, varFont.wghtMax!!, 0.01f)

        val planBold = varFont.buildVariationPlan(900, italic = false)
        assertEquals("'wght' 800", planBold.variationSettings) // clamped to axis max 800
        assertEquals(800, planBold.appliedWeight)
        assertFalse(planBold.appliedItalic)

        val planLightItalic = varFont.buildVariationPlan(100, italic = true)
        assertEquals("'wght' 200, 'ital' 1", planLightItalic.variationSettings) // clamped to axis min 200
        assertEquals(200, planLightItalic.appliedWeight)
        assertTrue(planLightItalic.appliedItalic)

        val slantFont =
            FontInspector.inspect(
                buildSfnt(
                    0x00010000,
                    listOf(
                        AxisDef("wght", 100f, 400f, 900f),
                        AxisDef("slnt", -12f, 0f, 0f),
                    ),
                ),
            )!!
        val slantPlan = slantFont.buildVariationPlan(600, italic = true)
        assertEquals("'wght' 600, 'slnt' -10", slantPlan.variationSettings)
        assertTrue(slantPlan.appliedItalic)
    }

    @Test
    fun rejectsCorruptAndWoffBinariesSafely() {
        assertNull(FontInspector.inspect(ByteArray(0)))
        assertNull(FontInspector.inspect("not a font file at all".toByteArray()))
        assertNull(FontInspector.inspect("wOFF\u0000\u0001\u0000\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.ISO_8859_1)))
        assertNull(FontInspector.inspect("wOF2\u0000\u0001\u0000\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.ISO_8859_1)))
    }

    @Test
    fun cachesBuiltTypefacesPerWeightItalicAndNegativeCachesCorruptFonts() {
        var buildCalls = 0
        val cache =
            FontTypefaceCache<String>(
                typefaceBuilder = { _, sha, info, weight, italic ->
                    buildCalls++
                    val plan = info.buildVariationPlan(weight, italic)
                    "$sha:${plan.variationSettings ?: "static"}:$weight:$italic"
                },
            )

        val varB64 = Base64.getEncoder().encodeToString(buildSfnt(axes = listOf(AxisDef("wght", 100f, 400f, 900f))))

        // First call builds and caches; repeated frames MUST reuse cached instance without rebuilding
        val tf1 = cache.resolve(varB64, 700, false)
        val tf2 = cache.resolve(varB64, 700, false)
        assertNotNull(tf1)
        assertSame(tf1, tf2)
        assertEquals(1, buildCalls)
        assertTrue(tf1!!.contains("'wght' 700"))

        // Different weight/italic builds a separate cached variant
        val tfItalic = cache.resolve(varB64, 400, true)
        assertNotNull(tfItalic)
        assertEquals(2, buildCalls)
        assertTrue(tfItalic!!.contains("'wght' 400"))

        // Corrupt font bytes (valid base64, invalid SFNT) returns null without throwing and never calls builder
        val corruptB64 = Base64.getEncoder().encodeToString("corrupt-font-payload".toByteArray())
        assertNull(cache.resolve(corruptB64, 400, false))
        assertNull(cache.resolve(corruptB64, 700, true))
        assertEquals(2, buildCalls)

        // Malformed base64 returns null safely
        assertNull(cache.resolve("!!!not-base64!!!", 400, false))
        assertEquals(2, buildCalls)

        // Builder failure (e.g. Android Typeface.Builder returns null on broken table) is also negative-cached
        var failCalls = 0
        val failingCache =
            FontTypefaceCache<String>(
                typefaceBuilder = { _, _, _, _, _ ->
                    failCalls++
                    null
                },
            )
        val validHeaderB64 = Base64.getEncoder().encodeToString(buildSfnt())
        assertNull(failingCache.resolve(validHeaderB64, 400, false))
        assertNull(failingCache.resolve(validHeaderB64, 400, false))
        assertEquals(1, failCalls)
    }

    @Test
    fun lookupEmbeddedFontMatchesCaseInsensitivelyAndReturnsNullForMissing() {
        val fonts = mapOf("Fraunces Display" to "AAEAAA==")
        assertEquals("AAEAAA==", lookupEmbeddedFont(fonts, "Fraunces Display"))
        assertEquals("AAEAAA==", lookupEmbeddedFont(fonts, "fraunces display"))
        assertNull(lookupEmbeddedFont(fonts, "MissingFont"))
        assertNull(lookupEmbeddedFont(emptyMap(), "sans"))
    }
}
