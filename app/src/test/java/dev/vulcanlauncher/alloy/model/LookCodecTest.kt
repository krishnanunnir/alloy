package dev.vulcanlauncher.alloy.model

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LookCodecTest {
    private fun repoFile(path: String) = listOf(File(path), File("../$path")).firstOrNull { it.exists() }
        ?: error("Could not find $path from ${File(".").absolutePath}")

    @Test fun sharedFixtureDecodesLikeTheWeb() {
        // docs/look-link-fixture.json: produced by themeLink() in src/engine/theme.ts, also checked by looks.test.ts.
        val fixture = JSONObject(repoFile("docs/look-link-fixture.json").readText())
        val link = fixture.getString("link")
        val expected = fixture.getJSONObject("look").apply { remove("parts") }
        val look = requireNotNull(LookCodec.parseLink(link))
        assertEquals(LookCodec.decode(expected.toString()), look)
        assertEquals(listOf("widgets", "icons"), ThemeCodec.parseLinkParts(link))
        assertEquals("Fixture · 夕暮れ", look.name)
        assertEquals(LookWallpaper.Preset("pop_groove_wallpaper"), look.wallpaper)
        assertEquals(LookWidget.Preset("pop_groove_clock", "4x2"), look.widgets[1])
        assertEquals(IconOverride("Matcha", "ink", 12, 25, "#112233"), look.icons!!.overrides["spotify"])
        assertFalse(LookCodec.fitsTheme(look))
        // The edited widget opens with the #w= decoder and its caps.
        val doc = look.widgets.filterIsInstance<LookWidget.Doc>().single()
        assertTrue(WidgetCodec.decodeAny("#w=" + doc.payload) is CodecResult.Ok)
        assertEquals(look, LookCodec.decode(LookCodec.encode(look)))
    }

    @Test fun v1LinksBecomeLooksAndBack() {
        val themes = ThemeCodec.starters + AlloyTheme(name = "夕暮れ", wall = 2, seed = 0, wallPalette = "Matcha", widget = 2, hours = 1,
            opacity = 50, clockPalette = "Coast", musicHidden = true, // a hidden widget's own settings are not part of a look
            finish = "ink", iconsPalette = "Sepia", appColors = false,
            overrides = mapOf("spotify" to IconOverride(palette = "Matcha", radius = 0)))
        for (t in themes) {
            val look = LookCodec.fromTheme(t)
            assertEquals(look, LookCodec.parseLink(ThemeCodec.link(t)))
            assertTrue(LookCodec.fitsTheme(look))
            assertEquals(t, LookCodec.toTheme(look))
            assertEquals(look, LookCodec.decode(LookCodec.encode(look)))
        }
    }

    @Test fun rejectsBadLooks() {
        val ok = """{"v":2,"name":"A","palette":"Dusk","widgets":[]}"""
        assertNotNull(LookCodec.decode(ok))
        val bad = listOf(
            """{"v":3,"name":"A","palette":"Dusk","widgets":[]}""",
            """{"v":2,"name":"","palette":"Dusk","widgets":[]}""",
            """{"v":2,"name":"${"x".repeat(49)}","palette":"Dusk","widgets":[]}""",
            """{"v":2,"name":"a\nb","palette":"Dusk","widgets":[]}""",
            """{"v":2,"name":"A","palette":"constructor","widgets":[]}""",
            """{"v":2,"name":"A","palette":"Dusk"}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[],"extra":1}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[${List(13) { """{"preset":"horizon"}""" }.joinToString(",")}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{"preset":"../x"}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{"preset":"horizon","size":"9x9"}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{"preset":"horizon","extra":1}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":["horizon"]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{"clock":3,"hours":0,"weather":0,"opacity":92}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{"clock":0,"hours":0,"weather":0}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{"player":0,"opacity":92},{"player":1,"opacity":92}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[{"w":"short"}]}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[],"wallpaper":{"preset":"horizon","scene":0}}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[],"wallpaper":{"scene":0,"seed":0,"horizon":0}}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[],"icons":{"finish":"glitter","radius":0,"weight":10,"variation":0,"appColors":true}}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[],"icons":{"finish":"ink","radius":0,"weight":10,"variation":0}}""",
            """{"v":2,"name":"A","palette":"Dusk","widgets":[[[[[]]]]]}""",
            "$ok garbage",
            "[".repeat(9000),
        )
        for (json in bad) assertNull(json, LookCodec.decode(json))
        assertNull(LookCodec.parseLink("#theme=" + "a".repeat(24577)))
    }

    @Test fun builtInLooksReadAndNameShippedPresets() {
        val ids = JSONArray(repoFile("app/src/main/assets/gallery/index.json").readText()).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        val list = JSONArray(repoFile("app/src/main/assets/gallery/looks.json").readText())
        assertTrue(list.length() >= 12)
        for (i in 0 until list.length()) {
            val look = requireNotNull(LookCodec.decode(list.getJSONObject(i).getJSONObject("look").toString()))
            val presets = look.widgets.filterIsInstance<LookWidget.Preset>().map { it.id } + listOfNotNull((look.wallpaper as? LookWallpaper.Preset)?.id)
            assertTrue(look.name, ids.containsAll(presets))
        }
    }
}
