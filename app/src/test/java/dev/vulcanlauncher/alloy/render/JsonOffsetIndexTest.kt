package dev.vulcanlauncher.alloy.render

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonOffsetIndexTest {
    private fun tmp() = File(Files.createTempDirectory("jsonidx").toFile(), "pack.json")

    @Test
    fun truncatedFileDoesNotCrashGet() {
        val json = """{"alpha":"one","beta":"two","gamma":"three"}"""
        val file = tmp()
        val index = JsonOffsetIndex.build(json.byteInputStream(), file, 1, listOf(null))
        assertEquals(3, index.size)
        assertEquals("one", index.get(0, "alpha"))

        // Truncate the backing file to just a few bytes: get() must return null, not throw.
        // readFully will hit EOF and the runCatching wrapper returns null.
        file.writeBytes(json.toByteArray().copyOf(5))
        assertNull(index.get(0, "alpha"))
        assertNull(index.get(0, "beta"))
        assertNull(index.get(0, "gamma"))
    }

    @Test
    fun corruptedFileDoesNotCrashGet() {
        val json = """{"alpha":"one","beta":"two"}"""
        val file = tmp()
        val index = JsonOffsetIndex.build(json.byteInputStream(), file, 1, listOf(null))
        assertEquals("one", index.get(0, "alpha"))

        // Replace with garbage bytes.
        file.writeBytes("not json at all!!!".toByteArray())
        assertNull(index.get(0, "alpha"))
        assertNull(index.get(0, "beta"))
    }

    @Test
    fun deletedFileDoesNotCrashGet() {
        val json = """{"alpha":"one"}"""
        val file = tmp()
        val index = JsonOffsetIndex.build(json.byteInputStream(), file, 1, listOf(null))
        assertEquals("one", index.get(0, "alpha"))

        file.delete()
        assertNull(index.get(0, "alpha"))
    }

    @Test
    fun overLongKeyDoesNotAssociateWithPreviousKey() {
        // Build a JSON where the second key exceeds 4096 bytes. The value for the long key
        // must NOT be silently associated with the previous (short) key.
        val longKey = "K".repeat(5000)
        val json = """{"short":"first","$longKey":"second","after":"third"}"""
        val file = tmp()
        val index = JsonOffsetIndex.build(json.byteInputStream(), file, 1, listOf(null))

        // The short key before the long one must still resolve correctly.
        assertEquals("first", index.get(0, "short"))
        // The long key itself is not indexed (exceeds 4096 byte collection limit).
        assertNull(index.get(0, longKey))
        // The key after the long one must resolve to its own value, not a stale association.
        assertEquals("third", index.get(0, "after"))
        // Critically: "short" must NOT return "second" (the long key's value).
        assertEquals("first", index.get(0, "short"))
    }

    @Test
    fun keysAreCachedPerGroupDepthAndNames() {
        val json = """{"a":1,"b":2,"c":3}"""
        val file = tmp()
        val index = JsonOffsetIndex.build(json.byteInputStream(), file, 1, listOf(null))

        val first = index.keys(0, 1, listOf(null))
        val second = index.keys(0, 1, listOf(null))
        assertEquals(listOf("a", "b", "c"), first)
        assertEquals(first, second)
        // Cached: same list instance returned on subsequent calls.
        assertSame(first, second)
    }

    @Test
    fun keysCacheDistinctPerGroup() {
        val json = """{"components":{"x":[1],"y":[2]},"calendars":{"z":"cal_"}}"""
        val file = tmp()
        val index = JsonOffsetIndex.build(json.byteInputStream(), file, 2, listOf("components", "calendars"))

        val compKeys = index.keys(0, 2, listOf("components", "calendars"))
        val calKeys = index.keys(1, 2, listOf("components", "calendars"))
        assertEquals(listOf("x", "y"), compKeys)
        assertEquals(listOf("z"), calKeys)
        // Different groups produce different cached lists.
        assertTrue(compKeys !== calKeys)
        // Repeated calls return the same cached instance.
        assertSame(compKeys, index.keys(0, 2, listOf("components", "calendars")))
        assertSame(calKeys, index.keys(1, 2, listOf("components", "calendars")))
    }

    @Test
    fun getReturnsNullForMissingKey() {
        val json = """{"a":1}"""
        val index = JsonOffsetIndex.build(json.byteInputStream(), tmp(), 1, listOf(null))
        assertNull(index.get(0, "nonexistent"))
        assertNull(index.get(99, "a"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unbalancedLeadingClosingBraceThrows() {
        // Previously `}{` went 0 -> -1 -> 0 and silently passed the EOF `d == 0` check.
        JsonOffsetIndex.build("}{".byteInputStream(), tmp(), 1, listOf(null))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unbalancedClosingBracketThrows() {
        JsonOffsetIndex.build("]".byteInputStream(), tmp(), 1, listOf(null))
    }
}
