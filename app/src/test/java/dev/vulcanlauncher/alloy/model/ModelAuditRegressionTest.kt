package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelAuditRegressionTest {
    @Test
    fun safeUrlAllowsPublic198_20To29AndBlocks198_18To19() {
        assertFalse(isSafeHttpsUrl("https://198.18.0.1/"))
        assertFalse(isSafeHttpsUrl("https://198.19.255.254/"))
        assertTrue("198.20.0.1 is outside RFC 2544 198.18.0.0/15", isSafeHttpsUrl("https://198.20.0.1/"))
        assertTrue("198.29.0.1 is outside RFC 2544 198.18.0.0/15", isSafeHttpsUrl("https://198.29.0.1/"))
    }

    @Test
    fun intentValidatorBlocksContentAuthorityAndFileTraversalBypasses() {
        val cases = listOf(
            "content:////dev.vulcanlauncher.alloy/widget.png" to "own_content_provider",
            "content://user@dev.vulcanlauncher.alloy/widget.png" to "own_content_provider",
            "content://dev.vulcanlauncher.alloy:80/widget.png" to "own_content_provider",
            "content://dev.vulcanlauncher.alloy#frag" to "own_content_provider",
            "file:////data/local/tmp/secret" to "private_file_uri",
            "file://localhost/data/data/other.pkg" to "private_file_uri",
            "file://evil.host/sdcard/photo.jpg" to "private_file_uri",
            "file:///sdcard/../data/user/0/secret" to "private_file_uri",
            "file:///data" to "private_file_uri",
        )
        for ((uri, expectedReason) in cases) {
            val res = GenericIntentValidator.validate(action = "android.intent.action.VIEW", dataUri = uri)
            assertTrue("Expected refusal for $uri, got $res", res is IntentValidationResult.Refused)
            assertEquals("Wrong reason for $uri", expectedReason, (res as IntentValidationResult.Refused).reason)
        }
    }

    @Test
    fun evalSpringIsStableNearCriticalDamping() {
        val nearUnder = AnimationEvaluator.evalSpring(0.5f, 180f, 26.82f) // zeta ~ 0.9995
        val exactCrit = AnimationEvaluator.evalSpring(0.5f, 180f, 26.832815f) // zeta ~ 1.0
        val nearOver = AnimationEvaluator.evalSpring(0.5f, 180f, 26.85f) // zeta ~ 1.0006
        assertTrue(nearUnder.isFinite() && exactCrit.isFinite() && nearOver.isFinite())
        assertTrue("Expected smooth transition near zeta=1: $nearUnder $exactCrit $nearOver",
            kotlin.math.abs(nearUnder - exactCrit) < 0.01f && kotlin.math.abs(nearOver - exactCrit) < 0.01f)
    }

    @Test
    fun loopAlternateHandlesLargeAndNegativeTimestamps() {
        val spec = AnimationSpec(
            trigger = AnimTrigger.LOOP,
            action = AnimAction.SCROLL,
            ease = AnimEase.STRAIGHT,
            amount = 100f,
            durationMs = 1000,
            alternate = true,
            repeatCount = 0,
        )
        val deltaLarge = AnimationEvaluator.evaluate(listOf(spec), FormulaContext(nowMs = 3_000_000_000_250L))
        assertTrue(deltaLarge.dxDp.isFinite())
        val deltaNeg = AnimationEvaluator.evaluate(listOf(spec), FormulaContext(nowMs = -250L))
        assertTrue("Odd negative cycle should reverse direction (dx=75): got ${deltaNeg.dxDp}",
            kotlin.math.abs(deltaNeg.dxDp - 25f) < 0.5f)
    }

    @Test
    fun particleSimulatorSanitizesNaNInputsAndSizeOrder() {
        val layer = WidgetLayer.ParticleLayer(
            emitter = "custom",
            count = 16,
            sizeMinDp = 12f,
            sizeMaxDp = 4f,
            turbulence = Float.NaN,
            gravityX = Float.NaN,
            gravityY = Float.POSITIVE_INFINITY,
            spreadDeg = Float.NaN,
        )
        val particles = ParticleSimulator.evaluate(
            layer = layer,
            widthPx = 300f,
            heightPx = 200f,
            dp = 2f,
            inputs = ParticleEvalInputs(
                timeSec = Float.NaN,
                speedMult = Float.NaN,
                tiltX = Float.NaN,
                tiltY = Float.NaN,
                touchX = Float.NaN,
                touchY = Float.NaN,
                touchAgeSec = Float.NaN,
                audioLevel = Float.NaN,
            ),
        )
        assertEquals(16, particles.size)
        for (p in particles) {
            assertTrue("x must be finite", p.x.isFinite())
            assertTrue("y must be finite", p.y.isFinite())
            assertTrue("alpha must be finite", p.alpha.isFinite())
            assertTrue("sizePx must be finite", p.sizePx.isFinite())
            assertEquals(24f, p.sizePx, 0.01f)
        }
    }

    @Test
    fun computeImagePlacementSanitizesNaNInputs() {
        val p = TextLayoutSupport.computeImagePlacement(
            boxW = Float.NaN,
            boxH = 100f,
            imgW = Float.NaN,
            imgH = Float.NaN,
            scaleMode = ImageScaleMode.COVER,
            posX = Float.NaN,
            posY = Float.NaN,
            tileW = Float.NaN,
            tileH = Float.NaN,
        )
        assertTrue(p.offsetX.isFinite() && p.offsetY.isFinite() && p.drawW.isFinite() && p.drawH.isFinite())
    }

    @Test
    fun lookDecodeFileAndWidgetDecodeAnyRejectDeeplyNestedJson() {
        val deep = "{\"a\":".repeat(500) + "1" + "}".repeat(500)
        assertNull(LookCodec.decodeFile(deep))
        assertTrue(WidgetCodec.decodeAny(deep) is CodecResult.Error)
    }

    @Test
    fun widgetCodecNormalizesParticleSizeMax() {
        val json = """{"v":2,"w":300,"h":200,"root":{"id":"root","type":"overlap","children":[{"id":"p","type":"particles","emitter":"snow","sizeMin":20,"sizeMax":4}]}}"""
        val res = WidgetCodec.decodeAny(json)
        assertTrue(res is CodecResult.Ok)
        val p = (res as CodecResult.Ok).value.root.children.single() as WidgetLayer.ParticleLayer
        assertEquals(20f, p.sizeMinDp, 0.01f)
        assertEquals(20f, p.sizeMaxDp, 0.01f)
    }

    @Test
    fun rainGlassShaderDoesNotShadowRefractBuiltin() {
        val agsl = ShaderRegistry.buildAgslSource("rain-glass")!!
        assertFalse("rain-glass must not declare local variable named 'refract'", agsl.contains("float refract "))
        assertTrue(agsl.contains("float refractAmt "))
    }
}
