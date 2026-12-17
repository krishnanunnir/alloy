package dev.vulcanlauncher.alloy.host

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RenderCacheTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun keepsRecentFramesAndIsolatesWidgetSizes() {
        val prefix = "w_6_272x144_"
        val other = temp.newFile("w_6_336x168_other.png")
        val frames = (0..5).map { i ->
            temp.newFile("${prefix}$i.png").apply { setLastModified(100_000L + i * 1000L) }
        }
        prunePreviousFrames(temp.root, prefix, frames.last())
        assertEquals((frames.takeLast(4) + other).toSet(), temp.root.listFiles()!!.toSet())
        val next = temp.newFile("${prefix}next.png").apply { setLastModified(140_000L) }
        prunePreviousFrames(temp.root, prefix, next)
        assertEquals(setOf(next, other), temp.root.listFiles()!!.toSet())
    }
}
