package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.render.BbSpanStyle
import dev.vulcanlauncher.alloy.render.ImageFx
import dev.vulcanlauncher.alloy.render.parseBbCodeMarkup
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicsAndTypographyCodecTest {

    // ===== Round-trip: StrokeSpec.fill (gradient border fill) =====

    @Test
    fun strokeSpecFillRoundTrip() {
        val doc =
            WidgetDocument(
                id = "stroke_fill",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(
                                    id = "shape1",
                                    stroke =
                                        StrokeSpec(
                                            widthDp = 2f,
                                            color = "#FF0000",
                                            fill =
                                                FillSpec(
                                                    mode = FillMode.LINEAR_GRADIENT,
                                                    color = "#00FF00",
                                                    endColor = "#0000FF",
                                                    angleDeg = 45f,
                                                ),
                                        ),
                                ),
                            ),
                    ),
            )
        val decoded = roundTrip(doc)
        val shape = decoded.root.findById("shape1") as WidgetLayer.ShapeLayer
        assertNotNull(shape.stroke.fill)
        assertEquals(FillMode.LINEAR_GRADIENT, shape.stroke.fill!!.mode)
        assertEquals("#00FF00", shape.stroke.fill!!.color)
        assertEquals("#0000FF", shape.stroke.fill!!.endColor)
    }

    // ===== Round-trip: LayerTransform new fields =====

    @Test
    fun layerTransformNewFieldsRoundTrip() {
        val doc =
            WidgetDocument(
                id = "transform_new",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.TextLayer(
                                    id = "text1",
                                    transform =
                                        LayerTransform(
                                            originX = 0.25f,
                                            originY = 0.75f,
                                            rotXDeg = "15",
                                            rotYDeg = "-30",
                                            perspectiveDp = 1200f,
                                        ),
                                ),
                            ),
                    ),
            )
        val decoded = roundTrip(doc)
        val text = decoded.root.findById("text1") as WidgetLayer.TextLayer
        assertEquals(0.25f, text.transform.originX, 0.001f)
        assertEquals(0.75f, text.transform.originY, 0.001f)
        assertEquals("15", text.transform.rotXDeg)
        assertEquals("-30", text.transform.rotYDeg)
        assertEquals(1200f, text.transform.perspectiveDp, 0.1f)
    }

    @Test
    fun layerTransformDefaultsOmittedFromJson() {
        val doc =
            WidgetDocument(
                id = "transform_defaults",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children = listOf(WidgetLayer.TextLayer(id = "text1")),
                    ),
            )
        val json = WidgetCodec.encodeJson(doc)
        assertTrue(!json.contains("\"ox\""))
        assertTrue(!json.contains("\"oy\""))
        assertTrue(!json.contains("\"rx\""))
        assertTrue(!json.contains("\"ry\""))
        assertTrue(!json.contains("\"persp\""))
    }

    // ===== Round-trip: ShapeLayer new fields =====

    @Test
    fun shapeLayerNewFieldsRoundTrip() {
        val doc =
            WidgetDocument(
                id = "shape_new",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(
                                    id = "shape1",
                                    fills =
                                        listOf(
                                            FillSpec(FillMode.SOLID, "#FF0000"),
                                            FillSpec(FillMode.LINEAR_GRADIENT, "#00FF00", "#0000FF"),
                                        ),
                                    innerRatio = 0.6f,
                                    superellipseExp = 8f,
                                    glowRadiusDp = 12f,
                                    glowColor = "#FF00FF",
                                ),
                            ),
                    ),
            )
        val decoded = roundTrip(doc)
        val shape = decoded.root.findById("shape1") as WidgetLayer.ShapeLayer
        assertEquals(2, shape.fills.size)
        assertEquals("#FF0000", shape.fills[0].color)
        assertEquals(0.6f, shape.innerRatio, 0.001f)
        assertEquals(8f, shape.superellipseExp, 0.001f)
        assertEquals(12f, shape.glowRadiusDp, 0.001f)
        assertEquals("#FF00FF", shape.glowColor)
    }

    // ===== Round-trip: PathLayer new fields =====

    @Test
    fun pathLayerNewFieldsRoundTrip() {
        val doc =
            WidgetDocument(
                id = "path_new",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.PathLayer(
                                    id = "path1",
                                    pathData = "M0,0 L24,24",
                                    booleanOp = "union",
                                    booleanPaths = listOf("M12,0 L24,12", "M0,12 L12,24"),
                                    trimStart = "0.1",
                                    trimEnd = "0.9",
                                    glowRadiusDp = 8f,
                                    glowColor = "#00FFFF",
                                ),
                            ),
                    ),
            )
        val decoded = roundTrip(doc)
        val path = decoded.root.findById("path1") as WidgetLayer.PathLayer
        assertEquals("union", path.booleanOp)
        assertEquals(2, path.booleanPaths.size)
        assertEquals("M12,0 L24,12", path.booleanPaths[0])
        assertEquals("0.1", path.trimStart)
        assertEquals("0.9", path.trimEnd)
        assertEquals(8f, path.glowRadiusDp, 0.001f)
        assertEquals("#00FFFF", path.glowColor)
    }

    // ===== Round-trip: ImageLayer new fields =====

    @Test
    fun imageLayerNewFieldsRoundTrip() {
        val customCm = List(20) { if (it % 6 == 0) 1f else 0f }
        val doc =
            WidgetDocument(
                id = "image_new",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.ImageLayer(
                                    id = "img1",
                                    hueRotateDeg = 90f,
                                    colorMatrix = customCm,
                                    glowRadiusDp = 16f,
                                    glowColor = "#FFFF00",
                                ),
                            ),
                    ),
            )
        val decoded = roundTrip(doc)
        val img = decoded.root.findById("img1") as WidgetLayer.ImageLayer
        assertEquals(90f, img.hueRotateDeg, 0.001f)
        assertEquals(20, img.colorMatrix.size)
        assertEquals(16f, img.glowRadiusDp, 0.001f)
        assertEquals("#FFFF00", img.glowColor)
    }

    // ===== Round-trip: TextLayer new fields =====

    @Test
    fun textLayerNewFieldsRoundTrip() {
        val doc =
            WidgetDocument(
                id = "text_new",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.TextLayer(
                                    id = "text1",
                                    fontAxes = mapOf("wght" to 700f, "wdth" to 85f),
                                    wordSpacingDp = 4f,
                                    shadows =
                                        listOf(
                                            ShadowSpec(radiusDp = 4f, dxDp = 1f, dyDp = 2f, color = "#33000000"),
                                            ShadowSpec(radiusDp = 8f, dxDp = 0f, dyDp = 4f, color = "#66000000"),
                                        ),
                                    textImage = "assets/bg.png",
                                    pathData = "M0,0 Q12,24 24,0",
                                    pathOffsetPct = 25f,
                                    minSizeSp = 10f,
                                    maxSizeSp = 48f,
                                ),
                            ),
                    ),
            )
        val decoded = roundTrip(doc)
        val text = decoded.root.findById("text1") as WidgetLayer.TextLayer
        assertEquals(2, text.fontAxes.size)
        assertEquals(700f, text.fontAxes["wght"]!!, 0.001f)
        assertEquals(85f, text.fontAxes["wdth"]!!, 0.001f)
        assertEquals(4f, text.wordSpacingDp, 0.001f)
        assertEquals(2, text.shadows.size)
        assertEquals(4f, text.shadows[0].radiusDp, 0.001f)
        assertEquals("assets/bg.png", text.textImage)
        assertEquals("M0,0 Q12,24 24,0", text.pathData)
        assertEquals(25f, text.pathOffsetPct, 0.001f)
        assertEquals(10f, text.minSizeSp, 0.001f)
        assertEquals(48f, text.maxSizeSp, 0.001f)
    }

    @Test
    fun textLayerAbsentMinMaxSpStayZero() {
        val json =
            """{
                "v": 2, "id": "default_text_sp",
                "description": "A live wallpaper: an outlined rainbow rising from a plum ground into a cream sky of sparkles that drift as you swipe and fade in when you unlock. Pairs with Groove Clock and Groove Tape.",
                "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "t1", "type": "text", "text": "04:03", "size": 46, "fitWidth": true
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val text = decoded.root.findById("t1") as WidgetLayer.TextLayer
        assertEquals(46f, text.sizeSp, 0.001f)
        assertEquals(0f, text.minSizeSp, 0.001f)
        assertEquals(0f, text.maxSizeSp, 0.001f)
        assertTrue("Long description should not truncate at 160 chars", decoded.description.endsWith("Groove Tape."))
    }

    // ===== Round-trip: SceneConfig fps/battery =====

    @Test
    fun sceneConfigFpsBatteryRoundTrip() {
        val doc =
            WidgetDocument(
                id = "scene_fps",
                scene = SceneConfig(targetFps = 60, batteryMode = "eco"),
                root = WidgetLayer.OverlapGroup(id = "root", name = "Root"),
            )
        val decoded = roundTrip(doc)
        assertEquals(60, decoded.scene.targetFps)
        assertEquals("eco", decoded.scene.batteryMode)
    }

    @Test
    fun sceneConfigDefaultsOmittedFromJson() {
        val doc =
            WidgetDocument(
                id = "scene_defaults",
                root = WidgetLayer.OverlapGroup(id = "root", name = "Root"),
            )
        val json = WidgetCodec.encodeJson(doc)
        assertTrue(!json.contains("\"fps\""))
        assertTrue(!json.contains("\"battery\""))
        assertTrue(!json.contains("\"scene\""))
    }

    @Test
    fun sceneConfigNonDefaultWritesSceneKey() {
        val doc =
            WidgetDocument(
                id = "scene_nondefault",
                scene = SceneConfig(targetFps = 24),
                root = WidgetLayer.OverlapGroup(id = "root", name = "Root"),
            )
        val json = WidgetCodec.encodeJson(doc)
        assertTrue(json.contains("\"scene\""))
        assertTrue(json.contains("\"fps\":24"))
    }

    // ===== Security caps =====

    @Test
    fun shapeFillsCappedAt6() {
        val json =
            """{
                "v": 2, "id": "cap_fills", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "s1", "type": "shape",
                        "fills": ${JSONArray().apply { repeat(10) { put(JSONObject().put("mode", "solid").put("color", "#FF0000")) } }}
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val shape = decoded.root.findById("s1") as WidgetLayer.ShapeLayer
        assertEquals(6, shape.fills.size)
    }

    @Test
    fun pathBoolPathsCappedAt8() {
        val json =
            """{
                "v": 2, "id": "cap_boolpaths", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "p1", "type": "path", "d": "M0,0",
                        "boolPaths": ${JSONArray().apply { repeat(12) { put("M${it},${it}") } }}
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val path = decoded.root.findById("p1") as WidgetLayer.PathLayer
        assertEquals(8, path.booleanPaths.size)
    }

    @Test
    fun textAxesCappedAt8() {
        val axesJson = JSONObject()
        repeat(12) { axesJson.put("ax$it", it.toDouble()) }
        val json =
            """{
                "v": 2, "id": "cap_axes", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "t1", "type": "text", "text": "hi",
                        "axes": $axesJson
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val text = decoded.root.findById("t1") as WidgetLayer.TextLayer
        assertTrue(text.fontAxes.size <= 8)
    }

    @Test
    fun textShadowsCappedAt6() {
        val json =
            """{
                "v": 2, "id": "cap_shadows", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "t1", "type": "text", "text": "hi",
                        "shadows": ${JSONArray().apply { repeat(10) { put(JSONObject().put("r", 4.0)) } }}
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val text = decoded.root.findById("t1") as WidgetLayer.TextLayer
        assertEquals(6, text.shadows.size)
    }

    @Test
    fun glowRadiusCappedAt32() {
        val json =
            """{
                "v": 2, "id": "cap_glow", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "s1", "type": "shape", "glowR": 999.0
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val shape = decoded.root.findById("s1") as WidgetLayer.ShapeLayer
        assertEquals(32f, shape.glowRadiusDp, 0.001f)
    }

    @Test
    fun colorMatrixWrongSizeIgnored() {
        val json =
            """{
                "v": 2, "id": "cap_cm", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "i1", "type": "image", "cm": [1.0, 0.0, 0.0]
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val img = decoded.root.findById("i1") as WidgetLayer.ImageLayer
        assertTrue(img.colorMatrix.isEmpty())
    }

    @Test
    fun colorMatrixNonFiniteIgnored() {
        val json =
            """{
                "v": 2, "id": "cap_cm_nan", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "i1", "type": "image",
                        "cm": [1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, NaN]
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val img = decoded.root.findById("i1") as WidgetLayer.ImageLayer
        assertTrue(img.colorMatrix.isEmpty())
    }

    @Test
    fun innerRatioClamped() {
        val json =
            """{
                "v": 2, "id": "cap_inner", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "s1", "type": "shape", "innerRatio": 5.0
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val shape = decoded.root.findById("s1") as WidgetLayer.ShapeLayer
        assertEquals(0.95f, shape.innerRatio, 0.001f)
    }

    @Test
    fun superellipseExpClamped() {
        val json =
            """{
                "v": 2, "id": "cap_exp", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "s1", "type": "shape", "exp": 999.0
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val shape = decoded.root.findById("s1") as WidgetLayer.ShapeLayer
        assertEquals(12f, shape.superellipseExp, 0.001f)
    }

    @Test
    fun hueRotateClamped() {
        val json =
            """{
                "v": 2, "id": "cap_hue", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "i1", "type": "image", "hue": 9999.0
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val img = decoded.root.findById("i1") as WidgetLayer.ImageLayer
        assertEquals(360f, img.hueRotateDeg, 0.001f)
    }

    @Test
    fun perspectiveClamped() {
        val json =
            """{
                "v": 2, "id": "cap_persp", "root": {
                    "id": "root", "type": "overlap", "children": [{
                        "id": "t1", "type": "text", "text": "hi",
                        "t": { "persp": 99999.0 }
                    }]
                }
            }"""
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val text = decoded.root.findById("t1") as WidgetLayer.TextLayer
        assertEquals(4000f, text.transform.perspectiveDp, 0.1f)
    }

    @Test
    fun clampTargetFpsHelper() {
        assertEquals(10, clampTargetFps(5))
        assertEquals(30, clampTargetFps(30))
        assertEquals(60, clampTargetFps(120))
    }

    @Test
    fun normalizeBatteryModeHelper() {
        assertEquals("auto", normalizeBatteryMode(null))
        assertEquals("auto", normalizeBatteryMode(""))
        assertEquals("auto", normalizeBatteryMode("auto"))
        assertEquals("eco", normalizeBatteryMode("eco"))
        assertEquals("eco", normalizeBatteryMode("ECO"))
        assertEquals("full", normalizeBatteryMode("full"))
        assertEquals("auto", normalizeBatteryMode("invalid"))
    }

    // ===== BlendModeKind new entries =====

    @Test
    fun newBlendModeKindsParse() {
        assertEquals(BlendModeKind.ADD, BlendModeKind.parse("add"))
        assertEquals(BlendModeKind.XOR, BlendModeKind.parse("xor"))
        assertEquals(BlendModeKind.SRC_IN, BlendModeKind.parse("src_in"))
        assertEquals(BlendModeKind.SRC_ATOP, BlendModeKind.parse("src_atop"))
        assertEquals(BlendModeKind.DIFFERENCE, BlendModeKind.parse("difference"))
        assertEquals(BlendModeKind.EXCLUSION, BlendModeKind.parse("exclusion"))
    }

    @Test
    fun newBlendModeKindsRoundTrip() {
        val doc =
            WidgetDocument(
                id = "blend_new",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(id = "s1", blendMode = BlendModeKind.DIFFERENCE),
                                WidgetLayer.ImageLayer(id = "i1", blendMode = BlendModeKind.EXCLUSION),
                                WidgetLayer.PathLayer(id = "p1", blendMode = BlendModeKind.SRC_ATOP),
                            ),
                    ),
            )
        val decoded = roundTrip(doc)
        assertEquals(BlendModeKind.DIFFERENCE, (decoded.root.findById("s1") as WidgetLayer.ShapeLayer).blendMode)
        assertEquals(BlendModeKind.EXCLUSION, (decoded.root.findById("i1") as WidgetLayer.ImageLayer).blendMode)
        assertEquals(BlendModeKind.SRC_ATOP, (decoded.root.findById("p1") as WidgetLayer.PathLayer).blendMode)
    }

    // ===== Shader registry: all 12 shaders =====

    @Test
    fun allTwelveShadersAreKnown() {
        val expected =
            listOf(
                "aurora", "liquid-metal", "mesh-gradient", "glass", "grain", "ripple",
                "starfield", "nebula", "plasma", "dynamic-sky", "rain-glass", "chromatic",
            )
        assertEquals(12, ShaderRegistry.ALL.size)
        for (name in expected) {
            assertTrue("Shader '$name' should be known", ShaderRegistry.isKnown(name))
        }
    }

    @Test
    fun allTwelveShadersBuildAgslSource() {
        for (def in ShaderRegistry.ALL) {
            val source = ShaderRegistry.buildAgslSource(def.id)
            assertNotNull("Shader '${def.id}' should build AGSL source", source)
            assertTrue("Shader '${def.id}' source should contain 'shade('", source!!.contains("shade("))
            assertTrue("Shader '${def.id}' source should contain 'main('", source.contains("main("))
        }
    }

    @Test
    fun allTwelveShadersBuildFallbackFill() {
        for (def in ShaderRegistry.ALL) {
            val fill = buildShaderFallbackFill(def.id, emptyList())
            assertNotNull("Shader '${def.id}' should build fallback fill", fill)
            assertTrue("Shader '${def.id}' fallback should have stops", fill.stops.isNotEmpty())
        }
    }

    @Test
    fun newShaderDefsHaveCorrectMetadata() {
        val starfield = ShaderRegistry.find("starfield")!!
        assertEquals("Starfield", starfield.label)
        assertEquals(false, starfield.translucentOverlay)
        assertEquals(listOf("#030712", "#E2E8F0", "#38BDF8", "#FDE68A"), starfield.defaultColors)

        val nebula = ShaderRegistry.find("nebula")!!
        assertEquals("Cosmic Nebula", nebula.label)
        assertEquals(FillMode.RADIAL_GRADIENT, nebula.fallbackFillMode)

        val plasma = ShaderRegistry.find("plasma")!!
        assertEquals("Chromatic Plasma", plasma.label)

        val dynamicSky = ShaderRegistry.find("dynamic-sky")!!
        assertEquals("Dynamic Sky", dynamicSky.label)
        assertEquals(180f, dynamicSky.fallbackAngleDeg, 0.01f)

        val rainGlass = ShaderRegistry.find("rain-glass")!!
        assertEquals("Rain Glass", rainGlass.label)
        assertEquals(true, rainGlass.translucentOverlay)
        assertEquals(0.22f, rainGlass.fallbackAlpha, 0.001f)

        val chromatic = ShaderRegistry.find("chromatic")!!
        assertEquals("Chromatic Lens", chromatic.label)
        assertEquals(true, chromatic.translucentOverlay)
        assertEquals(0.18f, chromatic.fallbackAlpha, 0.001f)
    }

    // ===== RichTextMarkup: [bg] and [icon] tags =====

    @Test
    fun parseBbCodeBackgroundTag() {
        val parsed = parseBbCodeMarkup("[bg=#FF0000]hi[/bg]")
        assertEquals("hi", parsed.plainText)
        assertEquals(1, parsed.spans.size)
        val span = parsed.spans[0]
        assertEquals(0, span.start)
        assertEquals(2, span.end)
        assertTrue(span.style is BbSpanStyle.Background)
        assertEquals(0xFFFF0000.toInt(), (span.style as BbSpanStyle.Background).argb)
    }

    @Test
    fun parseBbCodeInlineIconNoColor() {
        val parsed = parseBbCodeMarkup("[icon=sun]")
        assertEquals("\uFFFC", parsed.plainText)
        assertEquals(1, parsed.spans.size)
        val span = parsed.spans[0]
        assertEquals(0, span.start)
        assertEquals(1, span.end)
        assertTrue(span.style is BbSpanStyle.InlineIcon)
        val icon = span.style as BbSpanStyle.InlineIcon
        assertEquals("sun", icon.name)
        assertNull(icon.argb)
    }

    @Test
    fun parseBbCodeInlineIconWithColor() {
        val parsed = parseBbCodeMarkup("[icon=heart:#E8721C]")
        assertEquals("\uFFFC", parsed.plainText)
        assertEquals(1, parsed.spans.size)
        val span = parsed.spans[0]
        assertTrue(span.style is BbSpanStyle.InlineIcon)
        val icon = span.style as BbSpanStyle.InlineIcon
        assertEquals("heart", icon.name)
        assertEquals(0xFFE8721C.toInt(), icon.argb)
    }

    @Test
    fun parseBbCodeInlineIconInText() {
        val parsed = parseBbCodeMarkup("Hello [icon=sun] world")
        assertEquals("Hello \uFFFC world", parsed.plainText)
        assertEquals(1, parsed.spans.size)
        val span = parsed.spans[0]
        assertEquals(6, span.start)
        assertEquals(7, span.end)
        assertTrue(span.style is BbSpanStyle.InlineIcon)
    }

    @Test
    fun parseBbCodeBackgroundNestedWithBold() {
        val parsed = parseBbCodeMarkup("[bg=#00FF00][b]bold[/b][/bg]")
        assertEquals("bold", parsed.plainText)
        assertEquals(2, parsed.spans.size)
        assertTrue(parsed.spans.any { it.style is BbSpanStyle.Background })
        assertTrue(parsed.spans.any { it.style == BbSpanStyle.Bold })
    }

    // ===== ImageFx.hueRotationMatrix (pure JVM) =====

    @Test
    fun hueRotationMatrixZeroIsIdentity() {
        val m = ImageFx.hueRotationMatrix(0f)
        assertEquals(20, m.size)
        // At 0 degrees, the matrix should be approximately identity for RGB rows
        assertEquals(1f, m[0], 0.01f)
        assertEquals(1f, m[6], 0.01f)
        assertEquals(1f, m[12], 0.01f)
        assertEquals(1f, m[18], 0.01f)
    }

    @Test
    fun hueRotationMatrixProducesFinite20Floats() {
        for (deg in listOf(0f, 45f, 90f, 120f, 180f, 270f, 360f, -90f)) {
            val m = ImageFx.hueRotationMatrix(deg)
            assertEquals(20, m.size)
            assertTrue("All values finite for $deg deg", m.all { it.isFinite() })
        }
    }

    @Test
    fun hueRotationMatrix120DegreesRotatesChannels() {
        val m = ImageFx.hueRotationMatrix(120f)
        // 20-element layout: row0=[0..4], row1=[5..9], row2=[10..14], row3=[15..19]
        // At 120 degrees the matrix is far from identity (luminance-preserving rotation).
        assertTrue(m[0] < 0.5f) // m00: R->R coefficient reduced
        assertTrue(m[6] > 0.5f) // m11: G->G coefficient still dominant
        assertTrue(m[1] > 0.3f) // m01: R->G cross-channel increased
    }

    @Test
    fun buildColorMatrixReturnsNullForAllDefaults() {
        // All defaults + no hue + no custom → null (early return, no Android ColorMatrix constructed)
        val result = ImageFx.buildColorMatrix(100f, 0f, 100f, false, false, false)
        assertNull(result)
        val result2 = ImageFx.buildColorMatrix(100f, 0f, 100f, false, false, false, hueRotateDeg = 0f, customMatrix = emptyList())
        assertNull(result2)
    }

    // ===== Helpers =====

    private fun roundTrip(doc: WidgetDocument): WidgetDocument {
        val json = WidgetCodec.encodeJson(doc)
        val result = WidgetCodec.decodeAny(json)
        assertTrue("Expected Ok, got $result", result is CodecResult.Ok)
        return (result as CodecResult.Ok).value
    }
}
