package dev.vulcanlauncher.alloy.model

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconStyleTest {
    private val base = """
        {"v":1,"name":"Neon","colors":[
          ["tube",["hsl","accent",0,[1,0,0.8,1],0.58]],["tube2",["hsl","accent",48,[1,0,0.8,1],0.6]],
          ["core",["tint","tube",0.62]],["dark",["tint","accent",-0.45]],["m",["mix","accent","#ffffff",0.25]],
          ["l",["luma","accent",0.5,"#000000","#ffffff"]],["d",["darken","#f0e060",0.42,"#1a1206",0.12]]],
        "layers":[
          {"rect":[4,4,100,100],"rx":[1,0],"fill":{"linear":[0,0,0.4,1],"stops":[[0,"#13233a"],[1,"#070f1b"]]},
           "shadow":{"dx":0,"dy":2,"blur":2.4,"color":"#000000","opacity":0.4}},
          {"group":[{"glyph":{"scale":2.75,"width":[1,0,0],"color":"tube","detail":"tube2","split":true}},
                    {"circle":[54,54,10],"fill":"#000000","erase":true}],"blur":4},
          {"glyph":{"scale":2.75,"width":[0.38,0,0],"color":{"linear":[0,0,108,108],"stops":[[0,"core"],[1,"tube2",0.5]],"units":"user"},"round":true}},
          {"glyph":{"scale":3,"mode":"blob","parts":"inner","width":[0,3,0],"color":"dark"},"clip":{"ellipse":[54,54,40,30],"rotate":10},"opacity":0.5,"dx":1,"dy":-1},
          {"path":"M10 10L20 20","stroke":"#ffffff","width":2,"dash":[2,1],"cap":"round"},
          {"pixel":{"width":[1.15,0],"min":1.9,"base":"accent","edge":"dark","hi":"m","shade":"dark","spark":"m","mark":"#ffffff","markShade":"core","outline":"dark"}}]}
    """.trimIndent()

    private fun obj() = JSONObject(base)
    private fun valid(o: JSONObject) = IconStyle.parse(o.toString())
    private fun refused(why: String, change: (JSONObject) -> Unit) = assertNull(why, valid(obj().also(change)))
    private fun accepted(why: String, change: (JSONObject) -> Unit) = assertNotNull(why, valid(obj().also(change)))
    private fun JSONObject.layer(i: Int) = getJSONArray("layers").getJSONObject(i)
    private fun hex(c: Int) = "#%06x".format(c and 0xffffff)

    @Test fun parsesAndEvaluatesColoursLikeJs() {
        val style = requireNotNull(IconStyle.parse(base))
        assertEquals("Neon", style.name)
        assertEquals(6, style.layers.size)
        // Reference values from anvil b.ts hslOf/hsl and the doc's tint/mix/luma/darken (node).
        val p = style.palette(ThemeCodecRgb("#3d7be0")).mapValues { hex(it.value) }
        assertEquals(
            mapOf("accent" to "#3d7be0", "tube" to "#3e7fea", "tube2" to "#8c47eb", "core" to "#b6cef7", "dark" to "#22447b",
                "m" to "#6e9ce8", "l" to "#ffffff", "d" to "#71662b"),
            p,
        )
        // Canonical JSON is stable and parses back to the same style.
        assertEquals(style, IconStyle.parse(style.json))
        assertEquals(style, IconStyle.from(JSONObject(base)))
    }

    private fun ThemeCodecRgb(h: String) = h.substring(1).toInt(16) or 0xff000000.toInt()

    @Test fun refusesEveryBrokenRule() {
        refused("v") { it.put("v", 2) }
        refused("unknown top key") { it.put("extra", 1) }
        refused("empty name") { it.put("name", "") }
        refused("long name") { it.put("name", "x".repeat(33)) }
        accepted("32-char name") { it.put("name", "x".repeat(32)) }
        refused("control char") { it.put("name", "a\nb") }
        refused("33 colours") { o -> o.put("colors", JSONArray((0 until 33).map { JSONArray().put("c$it").put("#000000") })); o.put("layers", JSONArray().put(JSONObject("""{"circle":[1,1,1],"fill":"c0"}"""))) }
        accepted("32 colours") { o -> o.put("colors", JSONArray((0 until 32).map { JSONArray().put("c$it").put("#000000") })); o.put("layers", JSONArray().put(JSONObject("""{"circle":[1,1,1],"fill":"c0"}"""))) }
        refused("bad colour name") { it.getJSONArray("colors").getJSONArray(0).put(0, "Tube") }
        refused("17-char name") { it.getJSONArray("colors").getJSONArray(0).put(0, "a" + "b".repeat(16)) }
        refused("accent name") { it.getJSONArray("colors").getJSONArray(0).put(0, "accent") }
        refused("forward reference") { it.getJSONArray("colors").getJSONArray(0).put(1, "dark") }
        refused("unknown name") { it.layer(2).getJSONObject("glyph").put("color", "nope") }
        refused("short hex") { it.layer(2).getJSONObject("glyph").put("color", "#fff") }
        refused("tint out of range") { it.getJSONArray("colors").getJSONArray(3).getJSONArray(1).put(2, -1.5) }
        refused("mix out of range") { it.getJSONArray("colors").getJSONArray(4).getJSONArray(1).put(3, 1.5) }
        refused("hsl hue") { it.getJSONArray("colors").getJSONArray(0).getJSONArray(1).put(2, 361) }
        refused("hsl channel") { it.getJSONArray("colors").getJSONArray(0).getJSONArray(1).put(4, 1.5) }
        refused("unknown op") { it.getJSONArray("colors").getJSONArray(0).getJSONArray(1).put(0, "spin") }
        refused("darken step") { it.getJSONArray("colors").getJSONArray(6).getJSONArray(1).put(4, 2) }
        var deep: Any = "accent"
        repeat(6) { deep = JSONArray().put("tint").put(deep).put(0.1) }
        accepted("6 deep") { it.getJSONArray("colors").getJSONArray(0).put(1, deep) }
        refused("7 deep") { it.getJSONArray("colors").getJSONArray(0).put(1, JSONArray().put("tint").put(deep).put(0.1)) }
        refused("no layers") { it.put("layers", JSONArray()) }
        refused("49 layers") { o -> o.put("layers", JSONArray((0 until 49).map { JSONObject("""{"circle":[1,1,1],"fill":"#000000"}""") })) }
        accepted("48 layers") { o -> o.put("layers", JSONArray((0 until 48).map { JSONObject("""{"circle":[1,1,1],"fill":"#000000"}""") })) }
        refused("49 with children") { o -> o.put("layers", JSONArray((0 until 47).map { JSONObject("""{"circle":[1,1,1],"fill":"#000000"}""") }).put(JSONObject("""{"group":[{"circle":[1,1,1],"fill":"#000000"}]}"""))) }
        val leaf = """{"circle":[1,1,1],"fill":"#000000"}"""
        accepted("3 deep groups") { it.put("layers", JSONArray("""[{"group":[{"group":[{"group":[$leaf]}]}]}]""")) }
        refused("4 deep groups") { it.put("layers", JSONArray("""[{"group":[{"group":[{"group":[{"group":[$leaf]}]}]}]}]""")) }
        refused("empty group") { it.put("layers", JSONArray("""[{"group":[]}]""")) }
        refused("two kinds") { it.layer(4).put("circle", JSONArray("[1,1,1]")) }
        refused("unknown layer key") { it.layer(4).put("blend", "multiply") }
        refused("rx on circle") { it.put("layers", JSONArray("""[{"circle":[1,1,1],"fill":"#000000","rx":2}]""")) }
        refused("opacity") { it.layer(0).put("opacity", 1.5) }
        refused("dx") { it.layer(0).put("dx", 55) }
        refused("blur") { it.layer(1).put("blur", 21) }
        refused("blur and shadow") { it.layer(0).put("blur", 1) }
        refused("shadow key") { it.layer(0).getJSONObject("shadow").put("spread", 1) }
        refused("shadow gradient") { it.layer(0).getJSONObject("shadow").put("color", JSONObject("""{"linear":[0,0,1,1],"stops":[[0,"#000000"],[1,"#ffffff"]]}""")) }
        refused("clip with paint") { it.layer(3).getJSONObject("clip").put("fill", "#000000") }
        refused("clip glyph") { it.layer(3).put("clip", JSONObject("""{"glyph":{}}""")) }
        refused("erase outside group") { it.layer(4).put("erase", true) }
        refused("erase with blur") { it.layer(1).getJSONArray("group").getJSONObject(1).put("blur", 1) }
        refused("erase with clip") { it.layer(1).getJSONArray("group").getJSONObject(1).put("clip", JSONObject("""{"circle":[1,1,1]}""")) }
        refused("coordinate") { it.layer(0).put("rect", JSONArray("[4,4,100,301]")) }
        refused("negative coordinate") { it.layer(0).put("rect", JSONArray("[-201,4,100,100]")) }
        refused("rect arity") { it.layer(0).put("rect", JSONArray("[4,4,100]")) }
        refused("width") { it.layer(4).put("width", 31) }
        refused("5 dashes") { it.layer(4).put("dash", JSONArray("[1,1,1,1,1]")) }
        refused("zero dash") { it.layer(4).put("dash", JSONArray("[0,1]")) }
        refused("cap") { it.layer(4).put("cap", "square") }
        refused("shape without paint") { it.layer(4).remove("stroke") }
        refused("path chars") { it.layer(4).put("path", "M10 10L20 20;") }
        refused("path start") { it.layer(4).put("path", "L10 10") }
        refused("long path") { it.layer(4).put("path", "M0 0" + "L1 1".repeat(150)) }
        accepted("600-char path") { it.layer(4).put("path", "M0 0" + "L1 1".repeat(149)) }
        refused("one stop") { it.layer(0).getJSONObject("fill").put("stops", JSONArray("""[[0,"#000000"]]""")) }
        refused("nine stops") { it.layer(0).getJSONObject("fill").put("stops", JSONArray((0 until 9).map { JSONArray().put(it / 8.0).put("#000000") })) }
        refused("decreasing stops") { it.layer(0).getJSONObject("fill").put("stops", JSONArray("""[[0.5,"#000000"],[0.2,"#ffffff"]]""")) }
        refused("stop opacity") { it.layer(0).getJSONObject("fill").put("stops", JSONArray("""[[0,"#000000",2],[1,"#ffffff"]]""")) }
        refused("units") { it.layer(0).getJSONObject("fill").put("units", "page") }
        refused("linear and radial") { it.layer(0).getJSONObject("fill").put("radial", JSONArray("[0,0,1]")) }
        refused("box gradient on glyph") { it.layer(2).getJSONObject("glyph").getJSONObject("color").remove("units") }
        refused("gradient in blob") { it.layer(3).getJSONObject("glyph").put("color", JSONObject("""{"linear":[0,0,1,1],"stops":[[0,"#000000"],[1,"#ffffff"]],"units":"user"}""")) }
        refused("blob extra") { it.layer(3).getJSONObject("glyph").put("width", JSONArray("[0,3,1]")) }
        refused("glyph scale low") { it.layer(2).getJSONObject("glyph").put("scale", 0.9) }
        refused("glyph scale high") { it.layer(2).getJSONObject("glyph").put("scale", 4.1) }
        refused("glyph parts") { it.layer(2).getJSONObject("glyph").put("parts", "middle") }
        refused("glyph mode") { it.layer(2).getJSONObject("glyph").put("mode", "fill") }
        refused("glyph key") { it.layer(2).getJSONObject("glyph").put("weight", 2) }
        refused("pixel key") { it.layer(5).getJSONObject("pixel").put("size", 3) }
        refused("pixel gradient") { it.layer(5).getJSONObject("pixel").put("base", JSONObject("""{"linear":[0,0,1,1],"stops":[[0,"#000000"],[1,"#ffffff"]]}""")) }
        refused("number as string") { it.layer(0).put("opacity", "0.5") }
        refused("too long") { it.put("colors", JSONArray((0 until 32).map { JSONArray().put("c$it").put(JSONArray().put("mix").put("accent").put("#000000").put(0.123456789012345)) })).put("name", "x".repeat(32)).getJSONArray("layers").apply { repeat(40) { put(JSONObject("""{"path":"M0 0${"L1 1".repeat(60)}","stroke":"#000000"}""")) } } }
        assertNull(IconStyle.parse("[1]"))
        assertNull(IconStyle.parse("$base x"))
        assertNull(IconStyle.parse("[".repeat(10000)))
    }

    @Test fun analysesGlyphPartsLikeAnvil() {
        val messages = StyleGlyph.from(glyphs.getJSONObject("messages"))
        val parts = analyseGlyph(messages)
        assertEquals(listOf(true, false, false), parts.map { it.closed })
        assertEquals(listOf(false, true, true), parts.map { it.inner })
        assertEquals("M146 84m-76 24h44", parts[2].d) // a relative m keeps its anchor
        val youtube = analyseGlyph(StyleGlyph.from(glyphs.getJSONObject("youtube")))
        assertEquals(listOf(true, true), youtube.map { it.closed })
        assertEquals(listOf(false, true), youtube.map { it.inner })
        // Every pack glyph analyses and its pieces parse as path data.
        for (id in glyphs.keys().asSequence().take(400)) {
            for (p in analyseGlyph(StyleGlyph.from(glyphs.getJSONObject(id)))) if (p.d != null) assertNotNull(id, parseSvgPathOps(p.d, 8192))
        }
    }

    @Test fun pixelCellsCoverTheGlyphInsideTheTile() {
        val style = requireNotNull(IconStyle.parse(base))
        val pixel = style.layers[5].kind as StyleKind.Pixel
        val cells = pixelCells(pixel, StyleGlyph.from(glyphs.getJSONObject("youtube")), 30.0, 2.0)
        assertEquals(36, cells.size)
        assertEquals(PixelRole.NONE, cells[0][0])
        assertEquals(PixelRole.EDGE, cells[18][1])
        assertTrue(cells.sumOf { row -> row.count { it == PixelRole.MARK || it == PixelRole.MARK_SHADE } } > 50)
        assertTrue(cells.any { row -> row.any { it == PixelRole.OUTLINE } })
        // As in anvil a.ts, the sparkle cells sit on the rim's hi/shade cells, so they never replace base cells.
        assertFalse(cells.any { row -> row.any { it == PixelRole.SPARK } })
    }

    @Test fun looksCarryTheStyleAndOldLinksStayTheSame() {
        val style = requireNotNull(IconStyle.parse(base))
        val look = AlloyLook("Night", "Dusk", icons = LookIcons("porcelain", 30, 20, 100, null, true, style = style))
        val json = LookCodec.encode(look)
        assertTrue(json.length < LookCodec.MAX_JSON)
        assertEquals(look, LookCodec.decode(json))
        // A broken style refuses the whole look.
        val broken = JSONObject(json).apply { getJSONObject("icons").getJSONObject("style").put("v", 2) }
        assertNull(LookCodec.decode(broken.toString()))
        // Looks without a style encode exactly as before.
        val plain = look.copy(icons = look.icons!!.copy(style = null))
        assertFalse(JSONObject(LookCodec.encode(plain)).getJSONObject("icons").has("style"))
        assertEquals(plain, LookCodec.decode(LookCodec.encode(plain)))
        // A v1 theme keeps the style as a string, and looks and themes convert both ways.
        val t = LookCodec.toTheme(look)
        assertEquals(style.json, t.iconStyle)
        assertEquals(t, ThemeCodec.decode(ThemeCodec.encode(t)))
        assertEquals(t, ThemeCodec.parseLink(ThemeCodec.link(t)))
        assertEquals(style, LookCodec.fromTheme(t).icons!!.style)
        assertEquals(look.icons, LookCodec.parseLink(ThemeCodec.link(t))!!.icons)
        // An invalid saved style is dropped, the rest of the set loads.
        val bad = JSONObject(ThemeCodec.encode(t)).put("iconStyle", "{\"v\":2}").toString()
        assertEquals(t.copy(iconStyle = null), ThemeCodec.decode(bad))
        assertEquals(t.copy(iconStyle = null), ThemeCodec.decode(JSONObject(ThemeCodec.encode(t)).put("iconStyle", 5).toString()))
        // Sets without a style encode without the field, so older apps read them unchanged.
        assertFalse(JSONObject(ThemeCodec.encode(AlloyTheme())).has("iconStyle"))
        // Picking icons from a link copies the style; other parts leave it alone.
        val other = AlloyTheme(name = "Other")
        assertEquals(style.json, ThemeCodec.mergeParts(other, t, listOf("icons")).iconStyle)
        assertNull(ThemeCodec.mergeParts(other, t, listOf("wallpaper")).iconStyle)
    }

    @Test fun matchesTheTypeScriptParityFixture() {
        // Written by the TS side (src/engine/icon-style.ts tests); see docs/ICON-STYLES.md.
        val file = listOf(File("src/test/resources/icon-style-parity.json"), File("app/src/test/resources/icon-style-parity.json")).firstOrNull { it.exists() }
            ?: error("Missing app/src/test/resources/icon-style-parity.json: generate it from the TypeScript icon-style tests")
        val fixture = JSONObject(file.readText())
        val style = requireNotNull(IconStyle.from(fixture.getJSONObject("style"))) { "fixture style refused" }
        val colors = fixture.getJSONArray("colors")
        for (i in 0 until colors.length()) {
            val entry = colors.getJSONObject(i)
            val accent = entry.getString("accent")
            val table = style.palette(ThemeCodecRgb(accent))
            val values = entry.getJSONObject("values")
            for (name in values.keys()) assertEquals("$name for $accent", values.getString(name).lowercase(), hex(table.getValue(name)))
        }
        val list = fixture.getJSONArray("glyphs")
        val pixel = StyleKind.Pixel(1.15, 0.0, 1.9, StyleColor.Ref("accent"), StyleColor.Ref("accent"), StyleColor.Ref("accent"),
            StyleColor.Ref("accent"), StyleColor.Ref("accent"), StyleColor.Ref("accent"), StyleColor.Ref("accent"), StyleColor.Ref("accent"))
        for (i in 0 until list.length()) {
            val g = list.getJSONObject(i)
            val id = g.getString("id")
            val glyph = StyleGlyph.from(glyphs.getJSONObject(id))
            val parts = analyseGlyph(glyph)
            assertEquals("$id closed", g.getJSONArray("closed").toList(), parts.map { it.closed })
            assertEquals("$id inner", g.getJSONArray("inner").toList(), parts.map { it.inner })
            val cells = glyphCells(glyph, maxOf(2 * pixel.mul + pixel.add, pixel.min))
            assertEquals("$id cells", g.getJSONArray("cells").toList(), cells.map { row -> row.joinToString("") { if (it) "1" else "0" } })
        }
        fun spec(v: Any?) = if (v is String) IconStyle.parse(v) else IconStyle.parse(v.toString())
        val invalid = fixture.getJSONArray("invalid")
        for (i in 0 until invalid.length()) assertNull("invalid[$i] accepted: ${invalid.get(i)}", spec(invalid.get(i)))
        val valid = fixture.getJSONArray("valid")
        for (i in 0 until valid.length()) assertNotNull("valid[$i] refused: ${valid.get(i)}", spec(valid.get(i)))
        val edge = fixture.getJSONArray("edge")
        for (i in 0 until edge.length()) assertNotNull("edge[$i] refused: ${edge.get(i)}", spec(edge.get(i)))
        // Same spend and the same filter schedules (peaks) for every style.
        val all = listOf(fixture.getJSONObject("style")) + (0 until valid.length()).map { valid.getJSONObject(it) } + (0 until edge.length()).map { edge.getJSONObject(it) }
        val budgets = fixture.getJSONArray("budgets")
        all.forEachIndexed { i, o ->
            val b = requireNotNull(IconStyle.budget(o))
            val want = budgets.getJSONObject(i)
            val got = mapOf("count" to b.count, "graphs" to b.graphs, "steps" to b.steps, "octaves" to b.octaves, "lights" to b.lights, "warps" to b.warps,
                "patterns" to b.patterns, "masks" to b.masks, "blurs" to b.blurs, "cost" to b.cost)
            for ((k, v) in got) assertEquals("budget[$i].$k", want.getInt(k), v)
            assertEquals("budget[$i].peaks", want.getJSONArray("peaks").toList(), b.peaks)
        }
        // Same filter regions, glyph by glyph and theme by theme (anvil specs only).
        val themes = listOf(Triple(24.0, 2.0, 0), Triple(0.0, .5, 1), Triple(50.0, 4.0, 2))
        val regions = fixture.getJSONArray("regions")
        for (i in 0 until valid.length()) {
            val style = requireNotNull(IconStyle.from(valid.getJSONObject(i)))
            val perStyle = regions.getJSONArray(i)
            var n = 0
            for (g in 0 until list.length()) {
                val glyph = StyleGlyph.from(glyphs.getJSONObject(list.getJSONObject(g).getString("id")))
                for ((radius, weight, _) in themes) {
                    val bounds = StyleBounds(glyph, radius, weight)
                    val got = mutableListOf<DoubleArray?>()
                    fun visit(l: StyleLayer) {
                        if (l.filter != null || l.blur > 0 || l.shadow != null) got += bounds.region(l)
                        l.mask?.let(::visit)
                        (l.kind as? StyleKind.Group)?.layers?.forEach(::visit)
                    }
                    style.layers.forEach(::visit)
                    val want = perStyle.getJSONArray(n++)
                    assertEquals("regions[$i][$g]", want.length(), got.size)
                    for (k in got.indices) {
                        val w = want.opt(k)
                        if (w == null || w == JSONObject.NULL) { assertNull("regions[$i][$g][$k]", got[k]); continue }
                        val r = requireNotNull(got[k]) { "regions[$i][$g][$k] empty" }
                        for (c in 0..3) assertEquals("regions[$i][$g][$k][$c]", (w as JSONArray).getDouble(c), r[c], 1e-9)
                    }
                }
            }
        }
    }

    private fun JSONArray.toList(): List<Any?> = (0 until length()).map { get(it) }

    companion object {
        private val glyphs by lazy {
            val f = listOf(File("src/main/assets/icons/glyphs.json"), File("app/src/main/assets/icons/glyphs.json")).first { it.exists() }
            JSONObject(f.readText())
        }
    }
}
