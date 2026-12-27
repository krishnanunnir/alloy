package dev.vulcanlauncher.alloy.host

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.SceneSnapshot
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.FLOW_ACTIONS
import dev.vulcanlauncher.alloy.model.GlobalType
import dev.vulcanlauncher.alloy.model.GlobalVar
import dev.vulcanlauncher.alloy.model.FlowSpec
import dev.vulcanlauncher.alloy.model.MAX_SCENE_VARS
import dev.vulcanlauncher.alloy.model.MAX_SCENE_VAR_KEY_CHARS
import dev.vulcanlauncher.alloy.model.MAX_SCENE_VAR_VALUE_CHARS
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Pure-JVM tests for universal scene state, named events, conditional/math actions, and event flows. */
class StateAndEventsTest {
    @Before
    fun setUp() {
        SceneBus.resetForTest()
    }

    @After
    fun tearDown() {
        SceneBus.resetForTest()
    }

    private fun decodeDoc(json: String): WidgetDocument = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value

    // ---------- Codec round-trips ----------

    @Test
    fun codecRoundTripsConditionAndOmitsWhenBlank() {
        val conditional =
            TouchAction(
                type = TouchActionType.SET_SCENE_VAR,
                target = "mode",
                arg = "home",
                condition = "\$gv(flag)=1\$",
            )
        val doc = WidgetDocument(rootTouch = conditional)
        val json = WidgetCodec.encodeJson(doc)
        assertTrue(json.contains("\"if\""))
        val decoded = decodeDoc(json)
        assertEquals(TouchActionType.SET_SCENE_VAR, decoded.rootTouch.type)
        assertEquals("mode", decoded.rootTouch.target)
        assertEquals("home", decoded.rootTouch.arg)
        assertEquals("\$gv(flag)=1\$", decoded.rootTouch.condition)

        val plainJson = WidgetCodec.encodeJson(WidgetDocument(rootTouch = TouchAction(TouchActionType.REFRESH)))
        val plainTouch = JSONObject(plainJson).optJSONObject("rootTouch")!!
        assertFalse(plainTouch.has("if"))
        assertEquals("", decodeDoc(plainJson).rootTouch.condition)
    }

    @Test
    fun codecRoundTripsGlobalScopeAndPersistWithDefaultsOmitted() {
        val sceneGlobal =
            GlobalVar(name = "mode", type = GlobalType.TEXT, value = "home", scope = "scene", persist = false)
        val widgetGlobal = GlobalVar(name = "accent", type = GlobalType.COLOR, value = "#E8721C")
        val json = WidgetCodec.encodeJson(WidgetDocument(globals = listOf(sceneGlobal, widgetGlobal)))
        val globals = JSONObject(json).optJSONArray("globals")!!
        val first = globals.optJSONObject(0)!!
        val second = globals.optJSONObject(1)!!
        assertEquals("scene", first.optString("scope"))
        assertFalse(first.optBoolean("persist", true))
        assertFalse(second.has("scope"))
        assertFalse(second.has("persist"))

        val decoded = decodeDoc(json)
        assertEquals(2, decoded.globals.size)
        assertEquals("scene", decoded.globals[0].scope)
        assertFalse(decoded.globals[0].persist)
        assertEquals("widget", decoded.globals[1].scope)
        assertTrue(decoded.globals[1].persist)
    }

    @Test
    fun codecRoundTripsAllSixNewActionTypes() {
        val newTypes =
            listOf(
                TouchActionType.SET_SCENE_VAR,
                TouchActionType.TOGGLE_SCENE_VAR,
                TouchActionType.CYCLE_SCENE_VAR,
                TouchActionType.MATH_GLOBAL,
                TouchActionType.MATH_SCENE_VAR,
                TouchActionType.EMIT_EVENT,
            )
        for (type in newTypes) {
            assertEquals(type, TouchActionType.parse(type.wire))
            assertTrue("FLOW_ACTIONS must contain ${type.wire}", type in FLOW_ACTIONS)
            val action = TouchAction(type = type, target = "t", arg = "+1", condition = "1")
            val decoded = decodeDoc(WidgetCodec.encodeJson(WidgetDocument(rootTouch = action)))
            assertEquals(type, decoded.rootTouch.type)
            assertEquals("t", decoded.rootTouch.target)
            assertEquals("+1", decoded.rootTouch.arg)
            assertEquals("1", decoded.rootTouch.condition)
        }
    }

    @Test
    fun codecKeepsNewActionTypesInFlows() {
        val obj =
            JSONObject(
                """{"v":2,"root":{"type":"overlap","id":"root"},"flows":[
                {"id":"f1","on":"event:mode_change","do":{"type":"emit_event","target":"mode_change","arg":"p"}},
                {"id":"f2","on":"${'$'}sv(mode)${'$'}","do":{"type":"math_scene_var","target":"counter","arg":"+1"}},
                {"id":"f3","on":"${'$'}bi(level)${'$'}","do":{"type":"set_scene_var","target":"mode","arg":"low","if":"${'$'}bi(level)<20${'$'}"}}
                ]}""",
            )
        val doc = (WidgetCodec.decodeJsonObject(obj) as CodecResult.Ok).value
        assertEquals(3, doc.flows.size)
        assertEquals(TouchActionType.EMIT_EVENT, doc.flows[0].action.type)
        assertEquals(TouchActionType.MATH_SCENE_VAR, doc.flows[1].action.type)
        assertEquals(TouchActionType.SET_SCENE_VAR, doc.flows[2].action.type)
        assertEquals("\$bi(level)<20\$", doc.flows[2].action.condition)
        // Round-trip keeps them.
        val again = decodeDoc(WidgetCodec.encodeJson(doc))
        assertEquals(doc.flows, again.flows)
    }

    @Test
    fun codecCapsSceneVarValues() {
        val longValue = "x".repeat(MAX_SCENE_VAR_VALUE_CHARS + 100)
        val obj =
            JSONObject(
                """{"v":2,"root":{"type":"overlap","id":"root"},"globals":[{"name":"big","type":"text","value":"$longValue","scope":"scene"}]}""",
            )
        val doc = (WidgetCodec.decodeJsonObject(obj) as CodecResult.Ok).value
        assertEquals(MAX_SCENE_VAR_VALUE_CHARS, doc.globals[0].value.length)
    }

    // ---------- SceneBus vars ----------

    @Test
    fun setVarNotifiesOnlyOnChangeAndSnapshotExposesVars() {
        val changes = ArrayList<Pair<String, String>>()
        val listener: (String, String) -> Unit = { k, v -> changes += k to v }
        SceneBus.addVarListener(listener)

        assertTrue(SceneBus.setVar("mode", "home"))
        assertFalse(SceneBus.setVar("mode", "home"))
        assertTrue(SceneBus.setVar("mode", "work"))
        assertEquals(listOf("mode" to "home", "mode" to "work"), changes)
        assertEquals("work", SceneBus.getVar("mode"))
        assertEquals("fallback", SceneBus.getVar("missing", "fallback"))

        val snap = SceneBus.snapshot()
        assertEquals("work", snap.vars["mode"])

        SceneBus.removeVarListener(listener)
        SceneBus.setVar("mode", "away")
        assertEquals(2, changes.size)
    }

    @Test
    fun sceneVarCapsAreEnforced() {
        // Max entries.
        for (i in 0 until MAX_SCENE_VARS) {
            assertTrue(SceneBus.setVar("k$i", "v$i"))
        }
        assertFalse(SceneBus.setVar("one_too_many", "v"))
        assertEquals("", SceneBus.getVar("one_too_many"))
        // Existing keys still update at the cap.
        assertTrue(SceneBus.setVar("k0", "updated"))

        SceneBus.resetForTest()
        // Key length cap.
        val longKey = "a".repeat(MAX_SCENE_VAR_KEY_CHARS + 12)
        assertTrue(SceneBus.setVar(longKey, "v"))
        assertEquals("v", SceneBus.getVar("a".repeat(MAX_SCENE_VAR_KEY_CHARS)))
        // Value length cap.
        SceneBus.setVar("big", "x".repeat(MAX_SCENE_VAR_VALUE_CHARS + 200))
        assertEquals(MAX_SCENE_VAR_VALUE_CHARS, SceneBus.getVar("big").length)
        // Blank keys rejected.
        assertFalse(SceneBus.setVar("   ", "v"))
    }

    @Test
    fun toggleVarTreatsTruthyValues() {
        // Binary "1"/"0" values toggle between "0"/"1" (Web-aligned).
        assertEquals("true", SceneBus.toggleVar("t")) // "" -> "true"
        assertEquals("false", SceneBus.toggleVar("t")) // "true" -> "false"
        assertEquals("true", SceneBus.toggleVar("t")) // "false" -> "true"
        SceneBus.setVar("t", "1")
        assertEquals("0", SceneBus.toggleVar("t")) // "1" -> "0"
        assertEquals("1", SceneBus.toggleVar("t")) // "0" -> "1"
        SceneBus.setVar("t", "true")
        assertEquals("false", SceneBus.toggleVar("t")) // "true" -> "false"
        SceneBus.setVar("t", "ON")
        assertEquals("false", SceneBus.toggleVar("t")) // "ON" (truthy) -> "false"
        SceneBus.setVar("t", "0")
        assertEquals("1", SceneBus.toggleVar("t")) // "0" -> "1"
        SceneBus.setVar("t", "false")
        assertEquals("true", SceneBus.toggleVar("t")) // "false" -> "true"
        SceneBus.setVar("t", "yes")
        assertEquals("false", SceneBus.toggleVar("t")) // "yes" (truthy) -> "false"
    }

    @Test
    fun toggleVarBinary01TogglesBetween01() {
        SceneBus.setVar("b", "1")
        assertEquals("0", SceneBus.toggleVar("b"))
        assertEquals("1", SceneBus.toggleVar("b"))
        assertEquals("0", SceneBus.toggleVar("b"))
    }

    @Test
    fun toggleVarNonBinaryTogglesTrueFalse() {
        // Non-binary values use "true"/"false" (Web-aligned).
        SceneBus.setVar("s", "hello")
        assertEquals("true", SceneBus.toggleVar("s")) // non-truthy -> "true"
        assertEquals("false", SceneBus.toggleVar("s")) // "true" -> "false"
        assertEquals("true", SceneBus.toggleVar("s")) // "false" -> "true"
    }

    @Test
    fun seedSceneVarDefaultsTracksNonPersistentKeys() {
        SceneBus.seedSceneVarDefaults(
            listOf(
                GlobalVar(name = "ephemeral", type = GlobalType.TEXT, value = "x", scope = "scene", persist = false),
                GlobalVar(name = "persisted", type = GlobalType.TEXT, value = "y", scope = "scene", persist = true),
                GlobalVar(name = "widget_scoped", type = GlobalType.TEXT, value = "z"),
            ),
        )
        // Values are seeded.
        assertEquals("x", SceneBus.getVar("ephemeral"))
        assertEquals("y", SceneBus.getVar("persisted"))
        assertEquals("", SceneBus.getVar("widget_scoped"))
        // Toggling still works for both.
        SceneBus.toggleVar("ephemeral")
        SceneBus.toggleVar("persisted")
    }

    @Test
    fun cycleVarWrapsOptions() {
        val options = listOf("a", "b", "c")
        assertEquals("a", SceneBus.cycleVar("c", options))
        assertEquals("b", SceneBus.cycleVar("c", options))
        assertEquals("c", SceneBus.cycleVar("c", options))
        assertEquals("a", SceneBus.cycleVar("c", options))
        // Unknown current value starts at the first option.
        SceneBus.setVar("c", "zzz")
        assertEquals("a", SceneBus.cycleVar("c", options))
        // Empty options leave the value alone.
        assertEquals("a", SceneBus.cycleVar("c", emptyList()))
    }

    @Test
    fun mathVarAppliesExpressionsAndClamps() {
        SceneBus.setVar("n", "10")
        assertEquals("11", SceneBus.mathVar("n", "+1"))
        assertEquals("6", SceneBus.mathVar("n", "-5"))
        assertEquals("12", SceneBus.mathVar("n", "*2"))
        assertEquals("6", SceneBus.mathVar("n", "/2"))
        assertEquals("1", SceneBus.mathVar("n", "%5"))

        SceneBus.setVar("c", "95")
        assertEquals("100", SceneBus.mathVar("c", "add:10:0:100"))
        SceneBus.setVar("c", "5")
        assertEquals("0", SceneBus.mathVar("c", "sub:10:0:100"))
        SceneBus.setVar("c", "50")
        assertEquals("42", SceneBus.mathVar("c", "set:42"))
        // Non-numeric current value starts from 0.
        SceneBus.setVar("s", "abc")
        assertEquals("1", SceneBus.mathVar("s", "+1"))
    }

    @Test
    fun applyMathExpressionFormatsCleanlyAndRejectsJunk() {
        assertEquals("2", SceneBus.applyMathExpression("4", "/2"))
        assertEquals("1.5", SceneBus.applyMathExpression("3", "/2"))
        assertEquals("0.3", SceneBus.applyMathExpression("0.1", "+0.2"))
        assertEquals("7", SceneBus.applyMathExpression("7", "bogus"))
        assertEquals("7", SceneBus.applyMathExpression("7", "/0"))
        assertEquals("7", SceneBus.applyMathExpression("7", "%0"))
        assertEquals("7", SceneBus.applyMathExpression("7", ""))
        assertEquals("7", SceneBus.applyMathExpression("7", "+abc"))
        assertEquals("1", SceneBus.applyMathExpression("", "+1"))
        assertEquals("-3", SceneBus.applyMathExpression("5", "-8"))
        assertEquals("100", SceneBus.applyMathExpression("0", "add:150:0:100"))
    }

    @Test
    fun seedSceneVarDefaultsNeverClobbers() {
        SceneBus.setVar("existing", "keep")
        SceneBus.seedSceneVarDefaults(
            listOf(
                GlobalVar(name = "existing", type = GlobalType.TEXT, value = "default", scope = "scene"),
                GlobalVar(name = "fresh", type = GlobalType.TEXT, value = "seed", scope = "scene"),
                GlobalVar(name = "widget_scoped", type = GlobalType.TEXT, value = "w"),
                GlobalVar(name = "empty_default", type = GlobalType.TEXT, value = "", scope = "scene"),
            ),
        )
        assertEquals("keep", SceneBus.getVar("existing"))
        assertEquals("seed", SceneBus.getVar("fresh"))
        assertEquals("", SceneBus.getVar("widget_scoped"))
        assertEquals("", SceneBus.getVar("empty_default"))
    }

    // ---------- Named events ----------

    @Test
    fun publishEventUpdatesSnapshotAndNotifiesListeners() {
        val events = ArrayList<SceneNamedEvent>()
        val listener: (SceneNamedEvent) -> Unit = { events += it }
        SceneBus.addEventListener(listener)

        val ev = SceneBus.publishEvent("mode_change", "payload-1", source = "widget", nowMs = 5_000L)
        assertEquals("mode_change", ev.name)
        assertEquals(1, events.size)
        assertEquals(ev, events[0])

        val snap = SceneBus.snapshot()
        assertEquals("mode_change", snap.lastEvent)
        assertEquals("payload-1", snap.lastEventPayload)
        assertEquals(5_000L, snap.lastEventMs)

        SceneBus.removeEventListener(listener)
        SceneBus.publishEvent("other", nowMs = 6_000L)
        assertEquals(1, events.size)
        assertEquals("other", SceneBus.snapshot().lastEvent)
        assertEquals(6_000L, SceneBus.snapshot().lastEventMs)
    }

    @Test
    fun resetForTestClearsSceneState() {
        SceneBus.setVar("k", "v")
        SceneBus.publishEvent("e", nowMs = 1_000L)
        SceneBus.resetForTest()
        assertEquals("", SceneBus.getVar("k"))
        val snap = SceneBus.snapshot()
        assertEquals("", snap.lastEvent)
        assertEquals(0L, snap.lastEventMs)
        assertTrue(snap.vars.isEmpty())
    }

    // ---------- Event flows ----------

    private fun eventFlowDoc(): WidgetDocument =
        WidgetDocument(
            flows =
                listOf(
                    FlowSpec(id = "f", on = "event:mode_change", action = TouchAction(TouchActionType.REFRESH)),
                ),
        )

    private fun ctxForEvent(name: String, ms: Long): FormulaContext =
        FormulaContext(scene = SceneSnapshot(lastEvent = name, lastEventMs = ms))

    @Test
    fun eventFlowFiresOncePerEmissionAndNotForOtherEvents() {
        val doc = eventFlowDoc()

        // First sight is only a baseline.
        val first = evaluateFlows(doc, ctxForEvent("mode_change", 1_000L), emptyMap(), fire = true)
        assertTrue(first.fired.isEmpty())
        assertEquals("1000", first.values["f"])

        // Same timestamp: no change, no fire.
        assertTrue(evaluateFlows(doc, ctxForEvent("mode_change", 1_000L), first.values, fire = true).fired.isEmpty())

        // A new emission of the same event fires exactly once.
        val second = evaluateFlows(doc, ctxForEvent("mode_change", 2_000L), first.values, fire = true)
        assertEquals(listOf("f"), second.fired.map { it.id })
        assertEquals("2000", second.values["f"])
        assertTrue(evaluateFlows(doc, ctxForEvent("mode_change", 2_000L), second.values, fire = true).fired.isEmpty())

        // A different event leaves the trigger at its baseline: no fire.
        val other = evaluateFlows(doc, ctxForEvent("something_else", 3_000L), second.values, fire = true)
        assertTrue(other.fired.isEmpty())
        assertEquals("2000", other.values["f"])

        // Event name matching is case-insensitive.
        val mixed = evaluateFlows(doc, ctxForEvent("Mode_Change", 4_000L), other.values, fire = true)
        assertEquals(listOf("f"), mixed.fired.map { it.id })
    }

    @Test
    fun eventFlowDoesNotCascadeWhenFireIsFalse() {
        val doc = eventFlowDoc()
        val baseline = evaluateFlows(doc, ctxForEvent("mode_change", 1_000L), emptyMap(), fire = true)

        // A render caused by a flow's own actions moves the baseline without firing.
        val quiet = evaluateFlows(doc, ctxForEvent("mode_change", 2_000L), baseline.values, fire = false)
        assertTrue(quiet.fired.isEmpty())
        assertEquals("2000", quiet.values["f"])

        // After the quiet pass the new timestamp is already the baseline: still no fire.
        assertTrue(evaluateFlows(doc, ctxForEvent("mode_change", 2_000L), quiet.values, fire = true).fired.isEmpty())

        // But the next genuine emission fires again.
        val third = evaluateFlows(doc, ctxForEvent("mode_change", 3_000L), quiet.values, fire = true)
        assertEquals(listOf("f"), third.fired.map { it.id })
    }
}
