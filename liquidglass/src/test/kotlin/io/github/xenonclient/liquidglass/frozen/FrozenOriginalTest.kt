package io.github.xenonclient.liquidglass.frozen

import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.highlight.HighlightStyle
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shadow.lerp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier
import java.security.MessageDigest
import kotlin.math.abs

/**
 * Compares against values taken from the original Compose library (`com.kyant.backdrop`, commit
 * eb4a0ea) before it was removed from this repository. The files under `resources/frozen/` were
 * written by :parity's `FreezeOriginalTest`; they replace the comparisons :parity made against
 * the live original.
 */
class FrozenOriginalTest {

    private fun resource(name: String): String =
        checkNotNull(javaClass.classLoader!!.getResource("frozen/$name")) { "missing frozen/$name" }.readText()

    private fun properties(name: String): Map<String, String> =
        resource(name).lines().filter { it.isNotBlank() }.associate { it.substringBefore('=') to it.substringAfter('=') }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** The AGSL strings are character-for-character the original's. */
    @Test
    fun shaderStringsMatchTheOriginal() {
        val expected = properties("shader-strings-sha256.txt")
        val ported = Class.forName("io.github.xenonclient.liquidglass.internal.ShadersKt").declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .associate { field ->
                field.isAccessible = true
                field.name to sha256(field.get(null) as String)
            }
        assertEquals(expected.keys, ported.keys)
        for ((name, hash) in expected) assertEquals(name, hash, ported[name])
    }

    @Test
    fun decorationDefaultsMatchTheOriginal() {
        val expected = properties("decoration-defaults.txt")
        val actual = mapOf(
            "HighlightStyle.Plain.color" to HighlightStyle.Companion.Plain.color.toString(),
            "HighlightStyle.Default.color" to HighlightStyle.Companion.Default.color.toString(),
            "HighlightStyle.Ambient.color" to HighlightStyle.Companion.Ambient.color.toString(),
            "HighlightStyle.Ambient(0.7).color" to HighlightStyle.Ambient(0.7f).color.toString(),
            "Highlight.Default.width" to Highlight.Default.width.value.toString(),
            "Highlight.Default.blurRadius" to Highlight.Default.blurRadius.value.toString(),
            "Shadow.Default.color" to Shadow.Default.color.toString(),
            "Shadow.Default.offset.y" to Shadow.Default.offset.y.value.toString(),
            "InnerShadow.Default.color" to InnerShadow.Default.color.toString(),
            "InnerShadow.Default.offset.y" to InnerShadow.Default.offset.y.value.toString(),
            "HighlightStyle.Default.blendMode" to HighlightStyle.Companion.Default.blendMode.name,
            "HighlightStyle.Ambient.blendMode" to HighlightStyle.Companion.Ambient.blendMode.name,
            "Shadow.Default.blendMode" to Shadow.Default.blendMode.name
        )
        assertEquals(expected, actual)
    }

    private fun channels(argb: Int) = intArrayOf(argb ushr 24, (argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)

    /** `lerp(InnerShadow)`: the color is interpolated in Oklab and rounded like Compose's `Color`. */
    @Test
    fun innerShadowLerpMatchesTheOriginal() {
        val rows = resource("inner-shadow-lerp.csv").lines().drop(1).filter { it.isNotBlank() }
        assertEquals(384, rows.size)
        var worst = 0
        for (row in rows) {
            val c = row.split(',')
            val from = c[0].toInt()
            val to = c[1].toInt()
            val fraction = c[2].toFloat()
            val view = lerp(
                InnerShadow(radius = 4.dp, color = from, alpha = 0.2f),
                InnerShadow(radius = 12.dp, color = to, alpha = 0.9f),
                fraction
            )
            assertEquals(row, c[3].toFloat(), view.radius.value, 0f)
            assertEquals(row, c[4].toFloat(), view.offset.y.value, 0f)
            assertEquals(row, c[5].toFloat(), view.alpha, 0f)
            val expected = channels(c[6].toInt())
            val actual = channels(view.color)
            for (i in 0..3) worst = maxOf(worst, abs(expected[i] - actual[i]))
        }
        assertTrue("worst channel difference $worst", worst <= 1)
    }
}
