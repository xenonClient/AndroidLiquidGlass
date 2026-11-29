package io.github.xenonclient.liquidglass.parity

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import io.github.xenonclient.liquidglass.dp as viewDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import androidx.compose.ui.graphics.Color as ComposeColor
import com.kyant.backdrop.highlight.Highlight as ComposeHighlight
import com.kyant.backdrop.highlight.HighlightStyle as ComposeHighlightStyle
import com.kyant.backdrop.shadow.InnerShadow as ComposeInnerShadow
import com.kyant.backdrop.shadow.Shadow as ComposeShadow
import com.kyant.backdrop.shadow.lerp as composeLerp
import io.github.xenonclient.liquidglass.highlight.Highlight as ViewHighlight
import io.github.xenonclient.liquidglass.highlight.HighlightStyle as ViewHighlightStyle
import io.github.xenonclient.liquidglass.shadow.InnerShadow as ViewInnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow as ViewShadow
import io.github.xenonclient.liquidglass.shadow.lerp as viewLerp

/** Defaults and `lerp(InnerShadow)` against the original objects. */
class DecorationTypesParityTest {

    @Test
    fun defaultsMatchTheOriginal() {
        assertEquals(ComposeHighlightStyle.Companion.Plain.color.toArgb(), ViewHighlightStyle.Companion.Plain.color)
        assertEquals(ComposeHighlightStyle.Companion.Default.color.toArgb(), ViewHighlightStyle.Companion.Default.color)
        assertEquals(ComposeHighlightStyle.Companion.Ambient.color.toArgb(), ViewHighlightStyle.Companion.Ambient.color)
        assertEquals(ComposeHighlightStyle.Ambient(0.7f).color.toArgb(), ViewHighlightStyle.Ambient(0.7f).color)
        assertEquals(ComposeHighlight.Default.width.value, ViewHighlight.Default.width.value, 0f)
        assertEquals(ComposeHighlight.Default.blurRadius.value, ViewHighlight.Default.blurRadius.value, 0f)
        assertEquals(ComposeShadow.Default.color.toArgb(), ViewShadow.Default.color)
        assertEquals(ComposeShadow.Default.offset.y.value, ViewShadow.Default.offset.y.value, 0f)
        assertEquals(ComposeInnerShadow.Default.color.toArgb(), ViewInnerShadow.Default.color)
        assertEquals(ComposeInnerShadow.Default.offset.y.value, ViewInnerShadow.Default.offset.y.value, 0f)
        assertEquals(ComposeHighlightStyle.Companion.Default.blendMode.toString(), ViewHighlightStyle.Companion.Default.blendMode.name)
        assertEquals(ComposeHighlightStyle.Companion.Ambient.blendMode.toString(), ViewHighlightStyle.Companion.Ambient.blendMode.name)
        assertEquals(ComposeShadow.Default.blendMode.toString(), ViewShadow.Default.blendMode.name)
    }

    private fun channels(argb: Int) = intArrayOf(argb ushr 24, (argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)

    @Test
    fun innerShadowLerpMatchesTheOriginal() {
        val colors = listOf(
            0x26000000, 0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0x800000FF.toInt(),
            0xFFFFFFFF.toInt(), 0x33FFCC00, 0xFF123456.toInt(), 0xCC7F7F7F.toInt()
        )
        var worst = 0
        for (from in colors) for (to in colors) for (fraction in listOf(0f, 0.1f, 0.25f, 0.5f, 0.73f, 1f)) {
            val compose = composeLerp(
                ComposeInnerShadow(radius = 4.dp, color = ComposeColor(from), alpha = 0.2f),
                ComposeInnerShadow(radius = 12.dp, color = ComposeColor(to), alpha = 0.9f),
                fraction
            )
            val view = viewLerp(
                ViewInnerShadow(radius = 4.viewDp, color = from, alpha = 0.2f),
                ViewInnerShadow(radius = 12.viewDp, color = to, alpha = 0.9f),
                fraction
            )
            assertEquals(compose.radius.value, view.radius.value, 0f)
            assertEquals(compose.offset.y.value, view.offset.y.value, 0f)
            assertEquals(compose.alpha, view.alpha, 0f)
            val c = channels(compose.color.toArgb())
            val v = channels(view.color)
            for (i in 0..3) worst = maxOf(worst, abs(c[i] - v[i]))
        }
        println("lerp color worst channel difference: $worst")
        assertTrue("worst channel difference $worst", worst <= 1)
    }
}
