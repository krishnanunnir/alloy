package dev.vulcanlauncher.alloy.host

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.GlobalType
import dev.vulcanlauncher.alloy.model.GlobalVar
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowRunnerTest {
    private fun decode(flowsJson: String): WidgetDocument {
        val obj = JSONObject("""{"v":2,"root":{"type":"overlap","id":"root"},"flows":$flowsJson}""")
        return (WidgetCodec.decodeJsonObject(obj) as CodecResult.Ok).value
    }

    @Test
    fun decodeKeepsOnlyBackgroundSafeActionsAndRoundTrips() {
        val doc =
            decode(
                """[
                {"id":"plug","on":"${'$'}bi(charging)${'$'}","if":"${'$'}bi(charging)=1${'$'}",
                 "do":{"type":"set_global","target":"mode","arg":"charge","haptic":true,
                       "chain":[{"type":"launch_app","target":"com.evil"},{"type":"api_call","target":"gh"}]}},
                {"id":"bad","on":"${'$'}df(HH)${'$'}","do":{"type":"open_url","target":"https://x.dev"}},
                {"id":"empty","on":"","do":{"type":"refresh"}}
            ]""",
            )
        assertEquals(1, doc.flows.size)
        val flow = doc.flows.single()
        assertEquals("plug", flow.id)
        assertEquals(TouchActionType.SET_GLOBAL, flow.action.type)
        assertEquals(false, flow.action.haptic)
        assertEquals(listOf(TouchActionType.API_CALL), flow.action.chain.map { it.type })
        val again = (WidgetCodec.decodeJsonObject(JSONObject(WidgetCodec.encodeJson(doc))) as CodecResult.Ok).value
        assertEquals(doc.flows, again.flows)
    }

    @Test
    fun firesOnlyWhenTheValueChangesAndTheConditionHolds() {
        val doc =
            decode(
                """[{"id":"plug","on":"${'$'}bi(charging)${'$'}","if":"${'$'}bi(charging)=1${'$'}","do":{"type":"refresh"}},
                    {"id":"low","on":"${'$'}if(bi(level)<20,1,0)${'$'}","do":{"type":"refresh"}}]""",
            )
        val unplugged = FormulaContext(batteryPct = 50, batteryCharging = false)
        val plugged = unplugged.copy(batteryCharging = true)

        // First sight is only a baseline.
        val first = evaluateFlows(doc, unplugged, emptyMap(), fire = true)
        assertTrue(first.fired.isEmpty())
        // No change, no fire.
        assertTrue(evaluateFlows(doc, unplugged, first.values, fire = true).fired.isEmpty())
        // Plugged in: changed and the condition holds.
        val plug = evaluateFlows(doc, plugged, first.values, fire = true)
        assertEquals(listOf("plug"), plug.fired.map { it.id })
        // Unplugged again: changed, but the condition is false.
        assertTrue(evaluateFlows(doc, unplugged, plug.values, fire = true).fired.isEmpty())
        // A render caused by a flow moves the baseline without firing.
        val quiet = evaluateFlows(doc, plugged, first.values, fire = false)
        assertTrue(quiet.fired.isEmpty())
        assertEquals(plug.values, quiet.values)
        // A flow with no `if` fires on any change.
        val low = evaluateFlows(doc, unplugged.copy(batteryPct = 12), first.values, fire = true)
        assertEquals(listOf("low"), low.fired.map { it.id })
    }

    @Test
    fun flowsSeeTheWidgetsOwnGlobals() {
        val doc =
            decode("""[{"id":"m","on":"${'$'}gv(mode)${'$'}","do":{"type":"refresh"}}]""")
                .copy(globals = listOf(GlobalVar("mode", GlobalType.TEXT, "Mode", "work")))
        val ctx = FormulaContext()
        val base = evaluateFlows(doc, ctx, emptyMap(), fire = true)
        assertEquals("work", base.values["m"])
        val switched = doc.copy(globals = listOf(GlobalVar("mode", GlobalType.TEXT, "Mode", "home")))
        assertEquals(listOf("m"), evaluateFlows(switched, ctx, base.values, fire = true).fired.map { it.id })
    }
}
