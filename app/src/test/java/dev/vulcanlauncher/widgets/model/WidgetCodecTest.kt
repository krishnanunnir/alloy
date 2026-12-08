package dev.vulcanlauncher.widgets.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCodecTest {
    @Test
    fun roundTripJsonAndShareLinkAndVwgtZip() {
        val doc =
            WidgetDocument(
                id = "test_widget",
                name = "Test Bento",
                designWidthDp = 320f,
                designHeightDp = 160f,
                globals =
                    listOf(
                        GlobalVar("accent", GlobalType.COLOR, "Accent", "#E8721C"),
                        GlobalVar("show_sec", GlobalType.SWITCH, "Show seconds", "false"),
                    ),
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(
                                    name = "Pill",
                                    kind = ShapeKind.ROUND_RECT,
                                    fill = FillSpec(FillMode.LINEAR_GRADIENT, "#F7F5F0", "#EDEAE4", angleDeg = 90f),
                                    clipMode = ClipMode.CLIP_NEXT,
                                ),
                                WidgetLayer.StackGroup(
                                    name = "Body",
                                    orientation = StackOrientation.HORIZONTAL,
                                    children =
                                        listOf(
                                            WidgetLayer.ClockLayer(name = "Dial", style = ClockStyle.BRAUN),
                                            WidgetLayer.TextLayer(name = "Time", text = "\$df(HH:mm)\$", sizeSp = 28f),
                                        ),
                                ),
                            ),
                    ),
            )

        val json = WidgetCodec.encodeJson(doc)
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        assertEquals(doc.id, decoded.id)
        assertEquals(doc.name, decoded.name)
        assertEquals(2, decoded.globals.size)
        assertEquals(2, decoded.root.children.size)

        val link = WidgetCodec.encodeShareLink(doc)
        assertNotNull(link)
        val fromLink = (WidgetCodec.decodeAny(link) as CodecResult.Ok).value
        assertEquals(doc.name, fromLink.name)

        val zipBytes = WidgetCodec.encodeVwgtZip(WidgetPackage(doc, mapOf("assets/bg.png" to byteArrayOf(1, 2, 3, 4))))
        val fromZip = (WidgetCodec.decodeVwgtZip(zipBytes) as CodecResult.Ok).value
        assertEquals(doc.id, fromZip.document.id)
        assertEquals(4, fromZip.assets["assets/bg.png"]?.size)
    }

    @Test
    fun rejectsOversizedAndMalformedInputs() {
        assertTrue(WidgetCodec.decodeAny("") is CodecResult.Error)
        assertTrue(WidgetCodec.decodeAny("<div>bad</div>") is CodecResult.Error)
        assertTrue(WidgetCodec.decodeAny("{\"v\":99,\"root\":{}}") is CodecResult.Error)
        assertTrue(WidgetCodec.decodeAny("{${"a".repeat(VWGT_MAX_JSON_BYTES + 16)}}") is CodecResult.Error)
    }

    @Test
    fun importsLegacyVulcanCard1Cleanly() {
        val legacy =
            """{
              "v": 1,
              "id": "battery-ring",
              "name": "Battery Ring",
              "size": "2x2",
              "refresh": "battery",
              "params": {
                "label": { "type": "text", "label": "Label", "default": "POWER" }
              },
              "blocks": [
                {
                  "type": "ring",
                  "value": "{battery.pct}",
                  "label": "{param.label}",
                  "text": "{battery.pct}%",
                  "subtext": "{battery.temp}"
                }
              ]
            }"""
        val res = WidgetCodec.decodeAny(legacy)
        assertTrue(res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value
        assertEquals("battery-ring", doc.id)
        assertEquals("Battery Ring", doc.name)
        assertEquals(1, doc.globals.size)
        assertEquals("label", doc.globals[0].name)
        assertTrue(doc.root.countLayers() >= 4)
    }

    @Test
    fun svgPathParserHandlesStandardCommandsAndRejectsOversized() {
        val ops = parseSvgPathOps("M 4 12 L 10 18 L 20 6 Z")
        assertNotNull(ops)
        assertEquals(4, ops!!.size)
        assertTrue(parseSvgPathOps("M 0 0 " + "L 1 1 ".repeat(MAX_SVG_PATH_OPS + 5)) == null)
    }

    @Test
    fun decodesAiMarkdownFencedJsonWithFriendlyAliases() {
        val aiOutput =
            """
            Sure! Here is your Swiss minimalist clock widget:
            ```json
            {
              "v": 1,
              "name": "AI Swiss Clock",
              "width": 328,
              "height": 160,
              "bg": "1A1B1D",
              "children": [
                {
                  "type": "stack",
                  "direction": "horizontal",
                  "spacing": 12,
                  "children": [
                    { "type": "text", "text": "${'$'}df(HH:mm)${'$'}", "fontSize": 36, "color": "F7F5F0" },
                    { "type": "shape", "shape": "circle", "fill": "E8721C" }
                  ]
                }
              ]
            }
            ```
            Import this file into Vulcan Widgets!
            """.trimIndent()
        val res = WidgetCodec.decodeAny(aiOutput)
        assertTrue(res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value
        assertEquals("AI Swiss Clock", doc.name)
        assertEquals("#1A1B1D", doc.background.fill.color)
        assertEquals(1, doc.root.children.size)
        val stack = doc.root.children[0] as WidgetLayer.StackGroup
        assertEquals(StackOrientation.HORIZONTAL, stack.orientation)
        assertEquals(12f, stack.gapDp, 0.01f)
        val txt = stack.children[0] as WidgetLayer.TextLayer
        assertEquals(36f, txt.sizeSp, 0.01f)
        assertEquals("#F7F5F0", txt.color)
        val shape = stack.children[1] as WidgetLayer.ShapeLayer
        assertEquals(ShapeKind.CIRCLE, shape.kind)
        assertEquals("#E8721C", shape.fill.color)
    }

    @Test
    fun aiPromptContainsSchemaAndFormulas() {
        val p = AiWidgetPrompt.buildNewWidgetPrompt("Minimal battery widget")
        assertTrue(p.contains("Minimal battery widget"))
        assertTrue(p.contains("\"format\": \"vwgt\""))
        assertTrue(p.contains("${'$'}bi(level)${'$'}"))
    }
}
