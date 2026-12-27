package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticleSimulatorTest {

    private val W = 400f
    private val H = 800f
    private val DP = 2f

    private fun layer(emitter: String, count: Int = 48, seed: Int = 1337): WidgetLayer.ParticleLayer =
        WidgetLayer.ParticleLayer(emitter = emitter, count = count, seed = seed)

    // --- All 9 emitters produce finite in-bounds particles ---

    @Test
    fun allEmittersProduceFiniteInBoundsParticles() {
        for (emitter in PARTICLE_EMITTERS) {
            val l = layer(emitter)
            val particles = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 2.5f))
            assertTrue("[$emitter] expected particles", particles.isNotEmpty())
            for (p in particles) {
                assertTrue("[$emitter] x=$p.x finite", p.x.isFinite())
                assertTrue("[$emitter] y=${p.y} finite", p.y.isFinite())
                assertTrue("[$emitter] x=${p.x} in 0..$W", p.x >= 0f && p.x <= W)
                assertTrue("[$emitter] y=${p.y} in 0..$H", p.y >= 0f && p.y <= H)
                assertTrue("[$emitter] alpha=${p.alpha} in 0..1", p.alpha >= 0f && p.alpha <= 1f)
                assertTrue("[$emitter] sizePx=${p.sizePx} > 0", p.sizePx > 0f)
                assertTrue("[$emitter] sizePx=${p.sizePx} finite", p.sizePx.isFinite())
                assertTrue("[$emitter] rotation=${p.rotationDeg} finite", p.rotationDeg.isFinite())
                assertTrue("[$emitter] vx=${p.vx} finite", p.vx.isFinite())
                assertTrue("[$emitter] vy=${p.vy} finite", p.vy.isFinite())
                assertTrue("[$emitter] colorIndex=${p.colorIndex} >= 0", p.colorIndex >= 0)
            }
        }
    }

    @Test
    fun allShapesProduceValidParticles() {
        for (shape in PARTICLE_SHAPES) {
            val l = WidgetLayer.ParticleLayer(emitter = "snow", shape = shape)
            val particles = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 1f))
            assertTrue("[$shape] expected particles", particles.isNotEmpty())
            for (p in particles) {
                assertTrue("[$shape] finite x", p.x.isFinite())
                assertTrue("[$shape] finite y", p.y.isFinite())
            }
        }
    }

    // --- Determinism ---

    @Test
    fun sameSeedSameTimeProducesIdenticalOutput() {
        val l = layer("snow", seed = 42)
        val inputs = ParticleEvalInputs(timeSec = 3.0f)
        val a = ParticleSimulator.evaluate(l, W, H, DP, inputs)
        val b = ParticleSimulator.evaluate(l, W, H, DP, inputs)
        assertEquals(a.size, b.size)
        for (i in a.indices) {
            assertEquals("x[$i]", a[i].x, b[i].x, 0.0001f)
            assertEquals("y[$i]", a[i].y, b[i].y, 0.0001f)
            assertEquals("alpha[$i]", a[i].alpha, b[i].alpha, 0.0001f)
            assertEquals("size[$i]", a[i].sizePx, b[i].sizePx, 0.0001f)
            assertEquals("rot[$i]", a[i].rotationDeg, b[i].rotationDeg, 0.0001f)
            assertEquals("color[$i]", a[i].colorIndex, b[i].colorIndex)
        }
    }

    @Test
    fun differentTimeProducesMotion() {
        val l = layer("rain")
        val a = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 1.0f))
        val b = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 2.0f))
        assertEquals(a.size, b.size)
        var moved = 0
        for (i in a.indices) {
            if (kotlin.math.abs(a[i].x - b[i].x) > 0.01f || kotlin.math.abs(a[i].y - b[i].y) > 0.01f) moved++
        }
        assertTrue("Expected most particles to move between t=1 and t=2, moved=$moved/${a.size}", moved > a.size / 2)
    }

    @Test
    fun differentSeedProducesDifferentLayout() {
        val a = ParticleSimulator.evaluate(layer("stars", seed = 1), W, H, DP, ParticleEvalInputs(timeSec = 0f))
        val b = ParticleSimulator.evaluate(layer("stars", seed = 2), W, H, DP, ParticleEvalInputs(timeSec = 0f))
        var different = 0
        for (i in a.indices) {
            if (kotlin.math.abs(a[i].x - b[i].x) > 0.01f || kotlin.math.abs(a[i].y - b[i].y) > 0.01f) different++
        }
        assertTrue("Expected different seeds to produce different layouts", different > a.size / 2)
    }

    // --- Count clamping ---

    @Test
    fun countClampedToMaxParticles() {
        val l = layer("snow", count = 9999)
        val particles = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs())
        assertEquals(VWGT_MAX_PARTICLES, particles.size)
    }

    @Test
    fun countClampedToMinParticles() {
        val l = layer("snow", count = 0)
        val particles = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs())
        assertEquals(4, particles.size)
    }

    @Test
    fun ecoModeCapsAtEcoMaxParticles() {
        val l = layer("snow", count = 120)
        val normal = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(ecoMode = false))
        val eco = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(ecoMode = true))
        assertEquals(VWGT_MAX_PARTICLES, normal.size)
        assertEquals(VWGT_ECO_MAX_PARTICLES, eco.size)
        assertTrue(eco.size <= VWGT_ECO_MAX_PARTICLES)
    }

    // --- Gyro tilt shift ---

    @Test
    fun gyroTiltShiftsParticles() {
        val l = WidgetLayer.ParticleLayer(emitter = "snow", gyroReact = true, seed = 7)
        val noTilt = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 2f, tiltX = 0f, tiltY = 0f))
        val tilted = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 2f, tiltX = 0.8f, tiltY = 0.5f))
        var shifted = 0
        for (i in noTilt.indices) {
            if (kotlin.math.abs(noTilt[i].x - tilted[i].x) > 0.01f || kotlin.math.abs(noTilt[i].y - tilted[i].y) > 0.01f) shifted++
        }
        assertTrue("Expected gyro tilt to shift particles, shifted=$shifted/${noTilt.size}", shifted > 0)
    }

    @Test
    fun gyroReactFalseIgnoresTilt() {
        val l = WidgetLayer.ParticleLayer(emitter = "stars", gyroReact = false, seed = 7)
        val noTilt = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 2f, tiltX = 0f, tiltY = 0f))
        val tilted = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 2f, tiltX = 0.8f, tiltY = 0.5f))
        for (i in noTilt.indices) {
            assertEquals("x[$i] should not shift", noTilt[i].x, tilted[i].x, 0.001f)
            assertEquals("y[$i] should not shift", noTilt[i].y, tilted[i].y, 0.001f)
        }
    }

    // --- Touch react: attract / repel / burst ---

    @Test
    fun touchAttractPullsParticlesTowardTouch() {
        val l = WidgetLayer.ParticleLayer(emitter = "stars", touchReact = "attract", seed = 3, gyroReact = false)
        val noTouch = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchAgeSec = 999f))
        val touching = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchX = 0.5f, touchY = 0.5f, touchAgeSec = 0.1f))
        val cx = W * 0.5f
        val cy = H * 0.5f
        var totalBefore = 0.0
        var totalAfter = 0.0
        var displaced = 0
        for (i in noTouch.indices) {
            val dBefore = kotlin.math.hypot(noTouch[i].x - cx, noTouch[i].y - cy)
            val dAfter = kotlin.math.hypot(touching[i].x - cx, touching[i].y - cy)
            totalBefore += dBefore
            totalAfter += dAfter
            if (kotlin.math.abs(noTouch[i].x - touching[i].x) > 0.01f || kotlin.math.abs(noTouch[i].y - touching[i].y) > 0.01f) displaced++
        }
        assertTrue("Expected attract to displace particles, displaced=$displaced/${noTouch.size}", displaced > 0)
        assertTrue("Expected attract to decrease average distance from touch (before=$totalBefore after=$totalAfter)", totalAfter < totalBefore)
    }

    @Test
    fun touchRepelPushesParticlesAway() {
        val l = WidgetLayer.ParticleLayer(emitter = "stars", touchReact = "repel", seed = 3, gyroReact = false)
        val noTouch = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchAgeSec = 999f))
        val touching = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchX = 0.5f, touchY = 0.5f, touchAgeSec = 0.1f))
        val cx = W * 0.5f
        val cy = H * 0.5f
        var totalBefore = 0.0
        var totalAfter = 0.0
        var displaced = 0
        for (i in noTouch.indices) {
            val dBefore = kotlin.math.hypot(noTouch[i].x - cx, noTouch[i].y - cy)
            val dAfter = kotlin.math.hypot(touching[i].x - cx, touching[i].y - cy)
            totalBefore += dBefore
            totalAfter += dAfter
            if (kotlin.math.abs(noTouch[i].x - touching[i].x) > 0.01f || kotlin.math.abs(noTouch[i].y - touching[i].y) > 0.01f) displaced++
        }
        assertTrue("Expected repel to displace particles, displaced=$displaced/${noTouch.size}", displaced > 0)
        assertTrue("Expected repel to increase average distance from touch (before=$totalBefore after=$totalAfter)", totalAfter > totalBefore)
    }

    @Test
    fun touchBurstDisplacesParticles() {
        val l = WidgetLayer.ParticleLayer(emitter = "stars", touchReact = "burst", seed = 3, gyroReact = false)
        val noTouch = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchAgeSec = 999f))
        val burst = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchX = 0.5f, touchY = 0.5f, touchAgeSec = 0.05f))
        var displaced = 0
        for (i in noTouch.indices) {
            if (kotlin.math.abs(noTouch[i].x - burst[i].x) > 0.01f || kotlin.math.abs(noTouch[i].y - burst[i].y) > 0.01f) displaced++
        }
        assertTrue("Expected burst to displace particles, displaced=$displaced/${noTouch.size}", displaced > 0)
    }

    @Test
    fun touchNoneHasNoEffect() {
        val l = WidgetLayer.ParticleLayer(emitter = "stars", touchReact = "none", seed = 3, gyroReact = false)
        val noTouch = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchAgeSec = 999f))
        val touching = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 0f, touchX = 0.1f, touchY = 0.1f, touchAgeSec = 0.01f))
        for (i in noTouch.indices) {
            assertEquals(noTouch[i].x, touching[i].x, 0.001f)
            assertEquals(noTouch[i].y, touching[i].y, 0.001f)
        }
    }

    // --- Audio reactivity ---

    @Test
    fun audioReactBoostsSize() {
        val l = WidgetLayer.ParticleLayer(emitter = "snow", audioReact = true, seed = 5)
        val quiet = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 1f, audioLevel = 0f))
        val loud = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 1f, audioLevel = 1f))
        var bigger = 0
        for (i in quiet.indices) {
            if (loud[i].sizePx > quiet[i].sizePx) bigger++
        }
        assertTrue("Expected audio to boost particle sizes, bigger=$bigger/${quiet.size}", bigger > quiet.size / 2)
    }

    @Test
    fun audioReactFalseIgnoresAudio() {
        val l = WidgetLayer.ParticleLayer(emitter = "snow", audioReact = false, seed = 5)
        val quiet = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 1f, audioLevel = 0f))
        val loud = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 1f, audioLevel = 1f))
        for (i in quiet.indices) {
            assertEquals(quiet[i].sizePx, loud[i].sizePx, 0.001f)
        }
    }

    // --- Bounce vs wrap ---

    @Test
    fun bounceKeepsParticlesInBounds() {
        val l = WidgetLayer.ParticleLayer(emitter = "custom", bounce = true, gravityY = 200f, seed = 9)
        val particles = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 5f))
        for (p in particles) {
            assertTrue("bounce x=${p.x} in bounds", p.x >= 0f && p.x <= W)
            assertTrue("bounce y=${p.y} in bounds", p.y >= 0f && p.y <= H)
        }
    }

    @Test
    fun wrapKeepsParticlesInBounds() {
        val l = WidgetLayer.ParticleLayer(emitter = "custom", bounce = false, gravityY = 200f, seed = 9)
        val particles = ParticleSimulator.evaluate(l, W, H, DP, ParticleEvalInputs(timeSec = 5f))
        for (p in particles) {
            assertTrue("wrap x=${p.x} in bounds", p.x >= 0f && p.x <= W)
            assertTrue("wrap y=${p.y} in bounds", p.y >= 0f && p.y <= H)
        }
    }

    // --- Default palettes ---

    @Test
    fun defaultPalettesAreNonEmptyForAllEmitters() {
        for (emitter in PARTICLE_EMITTERS) {
            val palette = defaultParticlePalette(emitter)
            assertTrue("[$emitter] palette should be non-empty", palette.isNotEmpty())
            for (c in palette) {
                assertTrue("[$emitter] color '$c' should be hex", c.startsWith("#"))
            }
        }
    }

    // --- hasParticleLayer helper ---

    @Test
    fun hasParticleLayerDetectsParticleLayers() {
        val root = WidgetLayer.OverlapGroup(
            children = listOf(
                WidgetLayer.TextLayer(),
                WidgetLayer.OverlapGroup(children = listOf(WidgetLayer.ParticleLayer())),
            ),
        )
        assertTrue(hasParticleLayer(root))
        assertFalse(hasParticleLayer(WidgetLayer.TextLayer()))
        assertFalse(hasParticleLayer(WidgetLayer.OverlapGroup(children = listOf(WidgetLayer.TextLayer()))))
    }

    @Test
    fun collectParticleLayersFindsAll() {
        val root = WidgetLayer.OverlapGroup(
            children = listOf(
                WidgetLayer.ParticleLayer(emitter = "rain"),
                WidgetLayer.OverlapGroup(children = listOf(WidgetLayer.ParticleLayer(emitter = "snow"))),
                WidgetLayer.TextLayer(),
            ),
        )
        val found = collectParticleLayers(root)
        assertEquals(2, found.size)
        assertEquals("rain", found[0].emitter)
        assertEquals("snow", found[1].emitter)
    }

    // --- Codec round-trip ---

    @Test
    fun codecRoundTripPreservesParticleLayer() {
        val original = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.ParticleLayer(
                        id = "ptc_test",
                        emitter = "embers",
                        count = 72,
                        speed = "1.5",
                        gravityX = 10f,
                        gravityY = -20f,
                        spreadDeg = 180f,
                        sizeMinDp = 3f,
                        sizeMaxDp = 9f,
                        shape = "star",
                        colors = listOf("#F97316", "#EF4444"),
                        turbulence = 1.2f,
                        gyroReact = false,
                        touchReact = "burst",
                        audioReact = true,
                        bounce = true,
                        fadeEdges = false,
                        seed = 9999,
                        blendMode = BlendModeKind.ADD,
                    ),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(original)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue("Expected Ok, got $decoded", decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        val layer = doc.root.findById("ptc_test") as? WidgetLayer.ParticleLayer
        assertNotNull("ParticleLayer should survive round-trip", layer)
        layer!!
        assertEquals("embers", layer.emitter)
        assertEquals(72, layer.count)
        assertEquals("1.5", layer.speed)
        assertEquals(10f, layer.gravityX, 0.001f)
        assertEquals(-20f, layer.gravityY, 0.001f)
        assertEquals(180f, layer.spreadDeg, 0.001f)
        assertEquals(3f, layer.sizeMinDp, 0.001f)
        assertEquals(9f, layer.sizeMaxDp, 0.001f)
        assertEquals("star", layer.shape)
        assertEquals(2, layer.colors.size)
        assertEquals("#F97316", layer.colors[0])
        assertEquals(1.2f, layer.turbulence, 0.001f)
        assertFalse(layer.gyroReact)
        assertEquals("burst", layer.touchReact)
        assertTrue(layer.audioReact)
        assertTrue(layer.bounce)
        assertFalse(layer.fadeEdges)
        assertEquals(9999, layer.seed)
        assertEquals(BlendModeKind.ADD, layer.blendMode)
    }

    @Test
    fun codecOmitsDefaultsForParticleLayer() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(WidgetLayer.ParticleLayer(id = "ptc_min")),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        // Default values should be omitted from the wire
        assertFalse("count=48 should be omitted", json.contains("\"count\""))
        assertFalse("speed=1 should be omitted", json.contains("\"speed\""))
        assertFalse("gx=0 should be omitted", json.contains("\"gx\""))
        assertFalse("gy=0 should be omitted", json.contains("\"gy\""))
        assertFalse("spread=360 should be omitted", json.contains("\"spread\""))
        assertTrue("emitter should always be present", json.contains("\"emitter\""))
        assertTrue("type=particles should be present", json.contains("\"particles\""))
    }

    @Test
    fun codecEnforcesMaxParticleLayersCap() {
        val json =
            """
            {
              "format": "vwgt",
              "v": 2,
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  { "id": "p1", "type": "particles", "emitter": "rain" },
                  { "id": "p2", "type": "particles", "emitter": "snow" },
                  { "id": "p3", "type": "particles", "emitter": "stars" },
                  { "id": "p4", "type": "particles", "emitter": "embers" }
                ]
              }
            }
            """.trimIndent()
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        val particleLayers = collectParticleLayers(doc.root)
        assertEquals("Should cap at $VWGT_MAX_PARTICLE_LAYERS particle layers", VWGT_MAX_PARTICLE_LAYERS, particleLayers.size)
    }

    @Test
    fun codecClampsParticleCountOnDecode() {
        val json =
            """
            {
              "format": "vwgt",
              "v": 2,
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  { "id": "p1", "type": "particles", "count": 99999 },
                  { "id": "p2", "type": "particles", "count": 1 }
                ]
              }
            }
            """.trimIndent()
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        val p1 = doc.root.findById("p1") as? WidgetLayer.ParticleLayer
        val p2 = doc.root.findById("p2") as? WidgetLayer.ParticleLayer
        assertNotNull(p1)
        assertNotNull(p2)
        assertEquals(VWGT_MAX_PARTICLES, p1!!.count)
        assertEquals(4, p2!!.count)
    }

    @Test
    fun codecRoundTripPreservesBothTouchActionAndTouchReact() {
        // P0-1: ParticleLayer.touchReact must NOT collide with WidgetLayer.touch on the wire.
        val original = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.ParticleLayer(
                        id = "ptc_dual",
                        emitter = "stars",
                        touch = TouchAction(TouchActionType.EMIT_EVENT, target = "spark"),
                        touchReact = "attract",
                    ),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(original)
        // The wire key for touchReact must be "touchReact", never "touch".
        assertTrue("touchReact should use \"touchReact\" wire key", json.contains("\"touchReact\""))
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue("Expected Ok, got $decoded", decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        val layer = doc.root.findById("ptc_dual") as? WidgetLayer.ParticleLayer
        assertNotNull("ParticleLayer should survive round-trip", layer)
        layer!!
        // Both fields must round-trip cleanly.
        assertEquals("attract", layer.touchReact)
        assertEquals(TouchActionType.EMIT_EVENT, layer.touch.type)
        assertEquals("spark", layer.touch.target)
    }

    @Test
    fun codecDecodesLegacyTouchStringAsTouchReact() {
        // Legacy documents used "touch" as a string for touchReact. When "touch" is a plain
        // string (not a TouchAction JSONObject), it should still decode as touchReact.
        val json =
            """
            {
              "format": "vwgt",
              "v": 2,
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  { "id": "p1", "type": "particles", "emitter": "snow", "touch": "burst" }
                ]
              }
            }
            """.trimIndent()
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        val layer = doc.root.findById("p1") as? WidgetLayer.ParticleLayer
        assertNotNull(layer)
        assertEquals("burst", layer!!.touchReact)
        // The TouchAction should NOT have been populated from the legacy string.
        assertEquals(TouchActionType.NONE, layer.touch.type)
    }

    @Test
    fun codecSanitizesInvalidEmitterShapeTouch() {
        val json =
            """
            {
              "format": "vwgt",
              "v": 2,
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  { "id": "p1", "type": "particles", "emitter": "hacker", "shape": "evil", "touch": "explode" }
                ]
              }
            }
            """.trimIndent()
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        val layer = doc.root.findById("p1") as? WidgetLayer.ParticleLayer
        assertNotNull(layer)
        assertEquals("snow", layer!!.emitter) // falls back to default
        assertEquals("circle", layer.shape)    // falls back to default
        assertEquals("repel", layer.touchReact) // falls back to default
    }

    // --- FormulaAnalyzer dependencies ---

    @Test
    fun formulaAnalyzerDetectsParticleAudioReact() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(WidgetLayer.ParticleLayer(audioReact = true)),
            ),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue("audioReact should set DEP_AUDIO_FFT", deps.needsAudioFft)
        assertTrue("audioReact should set DEP_MEDIA", deps.needsMedia)
    }

    @Test
    fun formulaAnalyzerDetectsParticleTouchReact() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(WidgetLayer.ParticleLayer(touchReact = "repel")),
            ),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue("touchReact != none should set DEP_SCENE", deps.needsScene)
    }

    @Test
    fun formulaAnalyzerDetectsParticleGyroReact() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(WidgetLayer.ParticleLayer(gyroReact = true)),
            ),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue("gyroReact should set DEP_GYRO", deps.needsGyro)
    }

    @Test
    fun formulaAnalyzerScansParticleSpeedAndColors() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.ParticleLayer(
                        speed = "\$bi(level)\$",
                        colors = listOf("\$if(mi(state)='PLAYING', '#EF4444', '#38BDF8')\$"),
                        audioReact = false,
                        touchReact = "none",
                        gyroReact = false,
                    ),
                ),
            ),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue("speed formula with bi() should set DEP_BATTERY", deps.needsBattery)
        assertTrue("color formula with mi() should set DEP_MEDIA", deps.needsMedia)
    }

    @Test
    fun formulaAnalyzerWarnsOnTooManyParticleLayers() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.ParticleLayer(),
                    WidgetLayer.ParticleLayer(),
                    WidgetLayer.ParticleLayer(),
                ),
            ),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue("Should warn about exceeding particle layer budget", deps.warnings.any { it.contains("particle", ignoreCase = true) })
    }

    // --- withBase / deepCloneWithNewIds ---

    @Test
    fun withBaseWorksForParticleLayer() {
        val original = WidgetLayer.ParticleLayer(emitter = "rain")
        val updated = original.withBase(name = "Renamed") as WidgetLayer.ParticleLayer
        assertEquals("Renamed", updated.name)
        assertEquals("rain", updated.emitter)
    }

    @Test
    fun deepCloneWithNewIdsWorksForParticleLayer() {
        val original = WidgetLayer.ParticleLayer(id = "ptc_orig", emitter = "snow")
        val cloned = original.deepCloneWithNewIds() as WidgetLayer.ParticleLayer
        assertTrue("Cloned id should differ", cloned.id != original.id)
        assertTrue("Cloned id should have ptc prefix", cloned.id.startsWith("ptc_"))
        assertEquals("snow", cloned.emitter)
        assertTrue(cloned.name.endsWith("Copy"))
    }
}
