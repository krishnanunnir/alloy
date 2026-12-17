package dev.vulcanlauncher.alloy.render

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeRendererTest {
    private fun tmp() = File(Files.createTempDirectory("theme").toFile(), "pack.json")

    @Test
    fun randomAndColorMathMatchJs() {
        // Reference values printed by the web's LCG, mix() and n() (node).
        val rng = ThemeRenderer.Lcg(812)
        assertEquals(0.5507605436723679, rng.next(), 0.0)
        assertEquals(0.9300242210738361, rng.next(), 0.0)
        assertEquals(0.8026508998591453, rng.next(), 0.0)
        val big = ThemeRenderer.Lcg(999999)
        repeat(1000) { big.next() }
        assertEquals(0.19462149450555444, big.next(), 0.0)
        assertEquals(ThemeRenderer.rgb("#3c3460"), ThemeRenderer.mix(ThemeRenderer.rgb("#7660b0"), ThemeRenderer.rgb("#19192f"), .62))
        assertEquals(ThemeRenderer.rgb("#f7a684"), ThemeRenderer.mix(ThemeRenderer.rgb("#f48863"), ThemeRenderer.rgb("#fff3d8"), .28))
        assertEquals(-2.2f, ThemeRenderer.n(-2.25))
        assertEquals(2.3f, ThemeRenderer.n(2.25))
        assertEquals(listOf(0, 1, 2), listOf("c", "a", "b").map(ThemeRenderer::species)) // 99,97,98 % 3
    }

    @Test
    fun indexFindsTopLevelAndNestedEntries() {
        val json = """{"a\"b":{"x":[1,{"y":"}"}]}, "plain" : "v,1" ,"n":12}"""
        val top = JsonOffsetIndex.build(json.byteInputStream(), tmp(), 1, listOf(null))
        assertEquals(3, top.size)
        assertEquals("v,1", top.get(0, "plain"))
        assertEquals(12, top.get(0, "n"))
        assertNull(top.get(0, "missing"))
        assertEquals(listOf("a\\\"b", "plain", "n"), top.keys(0, 1, listOf(null)))

        val nested = """{"components":{"p/a":["one","two"],"p/b":["x"]},"calendars":{"p/a":"cal_"},"rejected":{"p/c":["no"]}}"""
        val idx = JsonOffsetIndex.build(nested.byteInputStream(), tmp(), 2, listOf("components", "calendars"))
        assertEquals(3, idx.size)
        assertEquals(listOf("one", "two"), (idx.get(0, "p/a") as JSONArray).let { a -> List(a.length()) { a.getString(it) } })
        assertEquals("cal_", idx.get(1, "p/a"))
        assertNull(idx.get(0, "p/c"))
    }

    @Test
    fun indexMatchesRealIconPack() {
        val asset = File("src/main/assets/icons/glyphs.json").takeIf { it.exists() } ?: return
        val index = asset.inputStream().use { JsonOffsetIndex.build(it, tmp(), 1, listOf(null)) }
        val full = JSONObject(asset.readText())
        assertEquals(full.length(), index.size)
        val ids = index.keys(0, 1, listOf(null))
        assertEquals(full.length(), ids.size)
        for (id in ids.filterIndexed { i, _ -> i % 997 == 0 }) {
            assertEquals(full.getJSONObject(id).toString(), (index.get(0, id) as JSONObject).toString())
        }
        val mappings = File("src/main/assets/icons/mappings.json")
        val m = mappings.inputStream().use { JsonOffsetIndex.build(it, tmp(), 2, listOf("components", "calendars")) }
        val raw = JSONObject(mappings.readText())
        assertEquals(raw.getJSONObject("components").length() + raw.getJSONObject("calendars").length(), m.size)
        val key = "com.android.calendar/com.android.calendar.AllInOneActivity"
        assertEquals(raw.getJSONObject("calendars").getString(key), m.get(1, key))
        assertTrue(raw.getJSONObject("components").keys().asSequence().take(50).all { m.get(0, it) is JSONArray })
    }
}
