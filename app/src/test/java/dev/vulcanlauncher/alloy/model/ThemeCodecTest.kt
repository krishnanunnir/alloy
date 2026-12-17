package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import org.junit.Assert.*
import org.junit.Test

class ThemeCodecTest {
    @Test fun starterRecipesRoundTrip() {
        for (theme in ThemeCodec.starters) {
            assertEquals(theme, ThemeCodec.decode(ThemeCodec.encode(theme)))
            assertEquals(theme, ThemeCodec.parseLink(ThemeCodec.link(theme)))
        }
        assertEquals(AlloyTheme(), ThemeCodec.decode("""{"v":1}"""))
        assertTrue(ThemeCodec.starters.all { it.appColors })
        val palette = AlloyTheme(appColors = false)
        assertEquals(palette, ThemeCodec.decode(ThemeCodec.encode(palette)))
        assertEquals(palette, ThemeCodec.decode("""{"v":1,"variation":100}"""))
        assertEquals(24, ThemeCodec.palettes.size)
    }

    @Test fun webFixturePreservesIndependentOverrides() {
        // Produced by themeLink() in src/engine/theme.ts.
        val url = "https://alloy.vulcanlauncher.dev/open#theme=eyJ2IjoxLCJuYW1lIjoi5aSV5pqu44KMIPCfjIUiLCJwYWxldHRlIjoiRHVzayIsIndhbGwiOjIsInNlZWQiOjAsImhvcml6b24iOjUzLCJ3aWRnZXQiOjAsImhvdXJzIjowLCJ3ZWF0aGVyIjowLCJwbGF5ZXIiOjAsIm9wYWNpdHkiOjkyLCJjbG9ja0hpZGRlbiI6dHJ1ZSwibXVzaWNIaWRkZW4iOmZhbHNlLCJmaW5pc2giOiJwb3JjZWxhaW4iLCJpY29uc1JhZGl1cyI6MzAsImljb25zV2VpZ2h0IjoyMCwidmFyaWF0aW9uIjo0Miwib3ZlcnJpZGVzIjp7InNwb3RpZnkiOnsicGFsZXR0ZSI6Ik1hdGNoYSIsImZpbmlzaCI6ImluayIsInJhZGl1cyI6MCwid2VpZ2h0IjoxNX19LCJpY29uc1BhbGV0dGUiOiJEdXNrIn0"
        val theme = requireNotNull(ThemeCodec.parseLink(url))
        assertEquals("夕暮れ 🌅", theme.name)
        assertEquals(0, theme.seed)
        assertTrue(theme.clockHidden)
        assertEquals(IconOverride("Matcha", "ink", 0, 15), theme.overrides["spotify"])
        assertEquals("#90b173", ThemeCodec.iconColor(theme, "spotify"))
        assertEquals(theme, ThemeCodec.parseLink(url.replace("https://alloy.vulcanlauncher.dev/open", "alloy://import")))
        assertEquals("#9addff", ThemeCodec.iconColor(AlloyTheme(palette = "Pop", appColors = false), "instagram"))
        assertEquals("#8d969e", ThemeCodec.iconColor(AlloyTheme(palette = "Graphite", appColors = false), "github"))
    }

    @Test fun malformedImportsDoNotBecomeDefaultThemes() {
        for (json in listOf("{}", """{"v":2}""", """{"v":1,"horizon":0}""",
            """{"v":1,"seed":"23"}""", """{"v":1,"clockHidden":1}""", """{"v":1,"palette":"unknown"}""",
            """{"v":1,"overrides":{"../":{"radius":5}}}""", """{"v":1,"overrides":{"app":{"weight":50}}}""",
            """{"v":1}garbage""", "{".repeat(9000),
            ThemeCodec.encode(AlloyTheme(overrides = (0..64).associate { "app$it" to IconOverride(radius = 0) })))) {
            assertNull(ThemeCodec.decode(json))
        }
        assertNull(ThemeCodec.parseLink("#theme=" + "a".repeat(25000)))
        assertNull(ThemeCodec.parseLink("alloy://import#w=bad"))
    }

    @Test fun themeWidgetsUseTheExistingWidgetCodecAndOnlyDeclaredData() {
        for (t in ThemeCodec.starters) {
            val clock = ThemeWidgets.clock(t)
            val music = ThemeWidgets.music(t)
            for (doc in listOf(clock, music)) {
                val decoded = WidgetCodec.decodeAny(WidgetCodec.encodeJson(doc))
                assertTrue(decoded.toString(), decoded is CodecResult.Ok)
            }
            assertTrue(FormulaAnalyzer.analyze(clock).needsTime)
            assertTrue(FormulaAnalyzer.analyze(clock).needsWeather)
            assertFalse(FormulaAnalyzer.analyze(ThemeWidgets.clock(t.copy(weather = 1))).needsWeather)
            assertTrue(FormulaAnalyzer.analyze(music).needsMedia)
            assertFalse(FormulaAnalyzer.analyze(music).needsWeather)
        }
    }

    @Test fun appDefaultsAndExplicitColorsRoundTrip() {
        val t = AlloyTheme(appColors = true, overrides = mapOf("spotify" to IconOverride(color = "#010203")))
        assertEquals("#010203", ThemeCodec.iconColor(t, "spotify"))
        assertEquals("#ea4335", ThemeCodec.iconColor(t, "gmail"))
        assertEquals(ThemeCodec.iconColor(t, "other"), ThemeCodec.iconColor(t.copy(palette = "Matcha", variation = 0), "other"))
        assertEquals(t, ThemeCodec.parseLink(ThemeCodec.link(t)))
        assertNull(ThemeCodec.decode("""{"v":1,"overrides":{"bad":{"color":"unknown"}}}"""))
    }
}
