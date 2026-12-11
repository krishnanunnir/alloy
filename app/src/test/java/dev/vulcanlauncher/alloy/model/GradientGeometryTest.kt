package dev.vulcanlauncher.alloy.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradientGeometryTest {
    private fun fill(angle: Float = 0f, geo: List<Float> = emptyList(), mode: FillMode = FillMode.LINEAR_GRADIENT) =
        FillSpec(mode = mode, angleDeg = angle, geo = geo)

    /** Where (x, y) falls on the gradient line, 0 at its start and 1 at its end. */
    private fun t(line: FloatArray, x: Float, y: Float): Float {
        val dx = line[2] - line[0]
        val dy = line[3] - line[1]
        return ((x - line[0]) * dx + (y - line[1]) * dy) / (dx * dx + dy * dy)
    }

    @Test
    fun angledLinearGradientSpansTheBoxLikeCss() {
        assertArrayEquals(floatArrayOf(10f, 70f, 210f, 70f), fill(0f).linearGradientLine(10f, 20f, 200f, 100f), 0.01f)
        assertArrayEquals(floatArrayOf(110f, 20f, 110f, 120f), fill(90f).linearGradientLine(10f, 20f, 200f, 100f), 0.01f)
        // CSS 120deg is vwgt 30: the top-left and bottom-right corners land exactly on 0% and 100%.
        val line = fill(30f).linearGradientLine(0f, 0f, 200f, 100f)
        assertEquals(0f, t(line, 0f, 0f), 0.001f)
        assertEquals(1f, t(line, 200f, 100f), 0.001f)
        assertTrue(t(line, 200f, 0f) in 0f..1f)
    }

    @Test
    fun explicitGeometryPlacesSvgGradientsOnTheShape() {
        // A 0%->100% objectBoundingBox gradient on a rect at y 206..320 of a 320-tall viewBox.
        val line = fill(90f, listOf(0f, 0.6438f, 0f, 1f)).linearGradientLine(0f, 0f, 300f, 320f)
        assertArrayEquals(floatArrayOf(0f, 206.02f, 0f, 320f), line, 0.01f)
        val radial = fill(geo = listOf(0.25f, 0.5f, 0.1f), mode = FillMode.RADIAL_GRADIENT)
        assertArrayEquals(floatArrayOf(50f, 50f, 20f), radial.radialGradientCircle(0f, 0f, 200f, 100f), 0.01f)
        val centred = fill(mode = FillMode.RADIAL_GRADIENT)
        assertArrayEquals(floatArrayOf(100f, 50f, 120f), centred.radialGradientCircle(0f, 0f, 200f, 100f), 0.01f)
    }

    @Test
    fun codecKeepsValidGeometryAndDropsMalformed() {
        fun pathDoc(geo: String) =
            """{"format":"vwgt","v":2,"id":"g","name":"G","root":{"id":"root","type":"overlap","children":[
              {"id":"p","type":"path","d":"M0 0H10V10Z","vbW":10,"vbH":10,
               "fill":{"mode":"linear","angle":90,"color":"#FF0000","endColor":"#0000FF","geo":$geo}}]}}"""

        fun geoOf(json: String): List<Float> {
            val doc = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
            return ((doc.root as WidgetLayer.OverlapGroup).children[0] as WidgetLayer.PathLayer).fill.geo
        }
        val geo = geoOf(pathDoc("[0, 0.64, 0, 1]"))
        assertEquals(listOf(0f, 0.64f, 0f, 1f), geo)
        val reDecoded = WidgetCodec.encodeJson((WidgetCodec.decodeAny(pathDoc("[0, 0.64, 0, 1]")) as CodecResult.Ok).value)
        assertEquals(geo, geoOf(reDecoded))
        assertEquals(emptyList<Float>(), geoOf(pathDoc("[0, 1]")))
        assertEquals(emptyList<Float>(), geoOf(pathDoc("[0, \"x\", 0, 1]")))
        assertEquals(listOf(0f, 0f, 16f, 1f), geoOf(pathDoc("[0, 0, 1e9, 1]")))
    }
}
