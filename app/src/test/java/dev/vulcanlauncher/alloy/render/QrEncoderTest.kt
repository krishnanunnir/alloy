package dev.vulcanlauncher.alloy.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrEncoderTest {
    @Test
    fun encodesShortTextToVersion1() {
        val matrix = QrEncoder.encode("HELLO")
        assertEquals(21, matrix.size)
        assertEquals(21, matrix[0].size)
    }

    @Test
    fun encodesLongerTextToHigherVersion() {
        val text = "A".repeat(50)
        val matrix = QrEncoder.encode(text)
        // 50 bytes + 2 overhead = 52, needs version 3 (55 data bytes).
        assertEquals(29, matrix.size)
    }

    @Test
    fun encodingIsDeterministic() {
        val text = "https://example.com/alloy"
        val first = QrEncoder.encode(text)
        val second = QrEncoder.encode(text)
        assertEquals(first.size, second.size)
        for (y in first.indices) {
            for (x in first[y].indices) {
                assertEquals("Mismatch at ($x,$y)", first[y][x], second[y][x])
            }
        }
    }

    @Test
    fun repeatedEncodesWithSameEcCountProduceIdenticalResults() {
        // Exercises the rsGenerator cache: same ecCount across calls must produce same polynomials.
        val texts = listOf("A", "BB", "CCC", "DDDD", "EEEEE")
        val results = texts.map { QrEncoder.encode(it) }
        // Re-encode and verify identical output (generator polynomials are cached, not recomputed).
        val reencoded = texts.map { QrEncoder.encode(it) }
        for (i in results.indices) {
            assertEquals(results[i].size, reencoded[i].size)
            for (y in results[i].indices) {
                for (x in results[i][y].indices) {
                    assertEquals(results[i][y][x], reencoded[i][y][x])
                }
            }
        }
    }

    @Test
    fun differentEcCountsProduceDifferentMatrices() {
        // Version 1 (ecCount=7) vs version 5 (ecCount=26) must differ.
        val v1 = QrEncoder.encode("hi")
        val v5 = QrEncoder.encode("X".repeat(100))
        assertFalse(v1.size == v5.size)
    }

    @Test
    fun finderPatternsArePresent() {
        val matrix = QrEncoder.encode("TEST")
        val n = matrix.size
        // Top-left finder: 7x7 pattern starting at (0,0).
        // Row 0: all dark (dist 0 from center 3,3 -> dist=3, which is != 2 && != 4 -> dark)
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        // Center of finder (3,3): dist=0 -> dark
        assertTrue(matrix[3][3])
        // Ring at dist=2 from center: should be light
        assertFalse(matrix[1][1])
    }

    @Test
    fun emptyStringStillEncodes() {
        val matrix = QrEncoder.encode("")
        assertEquals(21, matrix.size)
    }

    @Test
    fun truncatesOverlongInput() {
        // Version 5 max is 106 bytes; 200 bytes should be truncated.
        val matrix = QrEncoder.encode("Z".repeat(200))
        assertEquals(37, matrix.size)
    }

    @Test
    fun truncateUtf8BytesNeverSplitsMultibyteSequence() {
        // 4-byte emoji repeated: 30 * 4 = 120 bytes; cap 106 must drop back to 26 complete emojis (104 bytes).
        val emojis = "😀".repeat(30).toByteArray(Charsets.UTF_8)
        val trimmedEmoji = QrEncoder.truncateUtf8Bytes(emojis, 106)
        assertEquals(104, trimmedEmoji.size)
        assertEquals("😀".repeat(26), String(trimmedEmoji, Charsets.UTF_8))

        // 3-byte CJK char repeated: cap 106 -> 35 chars (105 bytes).
        val cjk = "漢".repeat(40).toByteArray(Charsets.UTF_8)
        val trimmedCjk = QrEncoder.truncateUtf8Bytes(cjk, 106)
        assertEquals(105, trimmedCjk.size)
        assertEquals("漢".repeat(35), String(trimmedCjk, Charsets.UTF_8))

        // Exact boundary (4 bytes with cap 4) keeps the whole character.
        val single = "😀".toByteArray(Charsets.UTF_8)
        assertEquals(4, QrEncoder.truncateUtf8Bytes(single, 4).size)
        assertEquals(0, QrEncoder.truncateUtf8Bytes(single, 3).size)

        // Encoding overlong multi-byte text succeeds cleanly at version 5.
        assertEquals(37, QrEncoder.encode("😀".repeat(40)).size)
    }
}
