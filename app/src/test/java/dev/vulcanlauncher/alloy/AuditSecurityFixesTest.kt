package dev.vulcanlauncher.alloy

import dev.vulcanlauncher.alloy.data.ThemeStore
import dev.vulcanlauncher.alloy.data.isDisallowedLanIp
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.IconStyle
import dev.vulcanlauncher.alloy.model.PathSink
import dev.vulcanlauncher.alloy.model.WidgetBackupPack
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.model.walkPath
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditSecurityFixesTest {
    private val noopSink = object : PathSink {
        override fun move(x: Double, y: Double) {}
        override fun line(x: Double, y: Double) {}
        override fun curve(pts: List<DoubleArray>) {}
        override fun arc(mx: Double, my: Double, rx: Double, ry: Double, cs: Double, sn: Double, t1: Double, dt: Double, px: Double, py: Double) {}
        override fun close() {}
    }

    @Test
    fun walkPathDoesNotHangOnZFollowedByNumber() {
        val direct = runCatching { walkPath("M0 0Z5", noopSink) }
        assertTrue("walkPath should reject trailing digits after Z", direct.isFailure)
        val style = """{"v":1,"name":"x","layers":[{"path":"M0 0Z5","stroke":"#000000","dash":[2,2]}]}"""
        assertNull("malformed path should fail at parse time", IconStyle.parse(style))
    }

    @Test
    fun nestedRepeatIsCapped() {
        val formula =
            "\$tc(repeat, tc(repeat, tc(repeat, tc(repeat, tc(repeat, tc(repeat, \"aa\", 32), 32), 32), 32), 32), 32)\$"
        val out = FormulaEngine.evalTemplate(formula, FormulaContext())
        assertTrue("repeat output should be capped at 4096 chars, got ${out.length}", out.length in 1..4096)
    }

    @Test
    fun regexSequentialQuantifiersAreRejected() {
        val input = "a".repeat(512)
        val out = FormulaEngine.evalTemplate("\$tc(reg, \"$input\", \".*.*.*.*.*x\", \"\")\$", FormulaContext())
        assertEquals(input, out)
    }

    @Test
    fun analyzerDetectsSecondsInDatePatternWithComma() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                children = listOf(WidgetLayer.TextLayer(text = "\$df(\"EEE, HH:mm:ss\")\$")),
            ),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsTime)
        assertTrue(deps.needsSeconds)
    }

    @Test
    fun parsePrefsJsonLeavesMissingOfflineOnlyNull() {
        val parsed = WidgetBackupPack.parsePrefsJson("""{"weatherCity":"X"}""")
        assertNotNull(parsed)
        assertNull(parsed!!.offlineOnly)
        val explicit = WidgetBackupPack.parsePrefsJson("""{"offlineOnly":false}""")
        assertEquals(false, explicit!!.offlineOnly)
    }

    @Test
    fun lanGuardBlocksNat64LocalUsePrefix() {
        assertTrue(isDisallowedLanIp(InetAddress.getByName("64:ff9b:1::7f00:1")))
        assertTrue(isDisallowedLanIp(InetAddress.getByName("64:ff9b:1::a9fe:a9fe")))
        assertTrue(!isDisallowedLanIp(InetAddress.getByName("192.168.1.50")))
    }

    @Test
    fun themeStoreDeduplicatesTrimmedNames() {
        val list = ThemeStore.upsert(
            ThemeStore.upsert(emptyList(), AlloyTheme(name = "X")),
            AlloyTheme(name = "X "),
        )
        assertEquals(1, list.size)
        assertEquals("X", list.first().name)
    }
}
