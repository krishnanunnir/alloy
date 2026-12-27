package dev.vulcanlauncher.alloy.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageFxTest {
    @Test
    fun hueRotationMatrixReturnsFiniteIdentityForNonFiniteDegrees() {
        val expected = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            val m = ImageFx.hueRotationMatrix(bad)
            assertEquals(20, m.size)
            for (i in m.indices) {
                assertTrue("index $i not finite for degrees=$bad", m[i].isFinite())
                assertEquals(expected[i], m[i], 1e-5f)
            }
        }
    }

    @Test
    fun hueRotationMatrixZeroAndFullTurnAreIdentity() {
        val z = ImageFx.hueRotationMatrix(0f)
        val full = ImageFx.hueRotationMatrix(360f)
        for (i in z.indices) {
            assertEquals(z[i], full[i], 1e-4f)
        }
        assertEquals(1f, z[0], 1e-5f)
        assertEquals(1f, z[6], 1e-5f)
        assertEquals(1f, z[12], 1e-5f)
        assertEquals(1f, z[18], 1e-5f)
    }
}
