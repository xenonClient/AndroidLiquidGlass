package io.github.xenonclient.liquidglass.effects

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorControlsMatrixTest {

    private val identity4x5 = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    @Test
    fun neutralControlsGiveTheIdentity() {
        assertTrue(colorControlsMatrix(0f, 1f, 1f) contentEquals identity4x5)
    }

    @Test
    fun vibrancyFirstElement() {
        assertTrue(abs(colorControlsMatrix(0f, 1f, 1.5f)[0] - (0.213f * -0.5f + 1.5f)) < 1e-6f)
    }

    @Test
    fun brightnessAndContrastGoToTheTranslationColumn() {
        val m = colorControlsMatrix(brightness = 0.2f, contrast = 1.2f, saturation = 1f)
        val t = (0.5f - 1.2f * 0.5f + 0.2f) * 255f
        assertEquals(t, m[4], 1e-4f)
        assertEquals(t, m[9], 1e-4f)
        assertEquals(t, m[14], 1e-4f)
        assertEquals(0f, m[19], 0f)
        assertArrayEquals(floatArrayOf(1.2f, 0f, 0f), floatArrayOf(m[0], m[1], m[2]), 1e-6f)
    }
}
