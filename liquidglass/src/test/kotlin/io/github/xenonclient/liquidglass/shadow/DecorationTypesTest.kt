package io.github.xenonclient.liquidglass.shadow

import io.github.xenonclient.liquidglass.DpOffset
import io.github.xenonclient.liquidglass.GlassBlendMode
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.highlight.HighlightStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class DecorationTypesTest {

    private val a = InnerShadow(radius = 0.dp, blendMode = GlassBlendMode.SrcOver)
    private val b = InnerShadow(radius = 10.dp, blendMode = GlassBlendMode.Multiply)

    @Test
    fun lerpInterpolatesTheRadius() {
        assertEquals(5.dp, lerp(InnerShadow(radius = 0.dp), InnerShadow(radius = 10.dp), 0.5f).radius)
    }

    @Test
    fun lerpSwitchesTheBlendModeAtHalf() {
        assertEquals(a.blendMode, lerp(a, b, 0.49f).blendMode)
        assertEquals(b.blendMode, lerp(a, b, 0.5f).blendMode)
    }

    @Test
    fun lerpInterpolatesOffsetAndAlpha() {
        val start = InnerShadow(offset = DpOffset(0.dp, 0.dp), alpha = 0f)
        val stop = InnerShadow(offset = DpOffset(10.dp, 20.dp), alpha = 1f)
        val mid = lerp(start, stop, 0.25f)
        assertEquals(DpOffset(2.5f.dp, 5.dp), mid.offset)
        assertEquals(0.25f, mid.alpha, 0f)
    }

    @Test
    fun defaultsFollowTheOriginal() {
        assertEquals(0.25f.dp, Highlight().blurRadius)
        assertEquals(4.dp, Shadow().offset.y)
        assertEquals(24.dp, InnerShadow().offset.y)
        assertEquals(0x61FFFFFF, HighlightStyle.Companion.Plain.color)
        assertEquals(0x80FFFFFF.toInt(), HighlightStyle.Companion.Default.color)
        assertEquals(0x61FFFFFF, HighlightStyle.Companion.Ambient.color)
        assertEquals(0x1A000000, Shadow.Default.color)
        assertEquals(0x26000000, InnerShadow.Default.color)
        assertEquals(GlassBlendMode.Plus, HighlightStyle.Companion.Default.blendMode)
        assertEquals(GlassBlendMode.SrcOver, HighlightStyle.Companion.Ambient.blendMode)
    }
}
