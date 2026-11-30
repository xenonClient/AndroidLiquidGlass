package io.github.xenonclient.liquidglass.parity

import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier
import java.security.MessageDigest
import androidx.compose.ui.graphics.Color as ComposeColor
import com.kyant.backdrop.highlight.Highlight as ComposeHighlight
import com.kyant.backdrop.highlight.HighlightStyle as ComposeHighlightStyle
import com.kyant.backdrop.shadow.InnerShadow as ComposeInnerShadow
import com.kyant.backdrop.shadow.Shadow as ComposeShadow
import com.kyant.backdrop.shadow.lerp as composeLerp

/**
 * Writes reference values taken from the original Compose code into the test resources of
 * :liquidglass and :catalog, so that the tests comparing against them keep working once the
 * Compose modules are removed (Prompts/50-finalize.xml §1). Runs as part of :parity's unit tests
 * and overwrites the files each time.
 */
class FreezeOriginalTest {

    private val root = File(System.getProperty("user.dir")).parentFile

    private fun write(path: String, text: String) {
        val file = File(root, path)
        file.parentFile.mkdirs()
        file.writeText(text)
        println("wrote ${file.relativeTo(root)}")
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    @Test
    fun freezeShaderStrings() {
        val constants = Class.forName("com.kyant.backdrop.internal.ShadersKt").declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .sortedBy { it.name }
            .joinToString("") { field ->
                field.isAccessible = true
                "${field.name}=${sha256(field.get(null) as String)}\n"
            }
        write("liquidglass/src/test/resources/frozen/shader-strings-sha256.txt", constants)
    }

    @Test
    fun freezeDecorationDefaults() {
        val text = buildString {
            fun line(key: String, value: Any) = append("$key=$value\n")
            line("HighlightStyle.Plain.color", ComposeHighlightStyle.Companion.Plain.color.toArgb())
            line("HighlightStyle.Default.color", ComposeHighlightStyle.Companion.Default.color.toArgb())
            line("HighlightStyle.Ambient.color", ComposeHighlightStyle.Companion.Ambient.color.toArgb())
            line("HighlightStyle.Ambient(0.7).color", ComposeHighlightStyle.Ambient(0.7f).color.toArgb())
            line("Highlight.Default.width", ComposeHighlight.Default.width.value)
            line("Highlight.Default.blurRadius", ComposeHighlight.Default.blurRadius.value)
            line("Shadow.Default.color", ComposeShadow.Default.color.toArgb())
            line("Shadow.Default.offset.y", ComposeShadow.Default.offset.y.value)
            line("InnerShadow.Default.color", ComposeInnerShadow.Default.color.toArgb())
            line("InnerShadow.Default.offset.y", ComposeInnerShadow.Default.offset.y.value)
            line("HighlightStyle.Default.blendMode", ComposeHighlightStyle.Companion.Default.blendMode)
            line("HighlightStyle.Ambient.blendMode", ComposeHighlightStyle.Companion.Ambient.blendMode)
            line("Shadow.Default.blendMode", ComposeShadow.Default.blendMode)
        }
        write("liquidglass/src/test/resources/frozen/decoration-defaults.txt", text)
    }

    @Test
    fun freezeInnerShadowLerp() {
        val colors = listOf(
            0x26000000, 0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0x800000FF.toInt(),
            0xFFFFFFFF.toInt(), 0x33FFCC00, 0xFF123456.toInt(), 0xCC7F7F7F.toInt()
        )
        val csv = StringBuilder("from,to,fraction,radius,offset_y,alpha,color\n")
        for (from in colors) for (to in colors) for (fraction in listOf(0f, 0.1f, 0.25f, 0.5f, 0.73f, 1f)) {
            val compose = composeLerp(
                ComposeInnerShadow(radius = 4.dp, color = ComposeColor(from), alpha = 0.2f),
                ComposeInnerShadow(radius = 12.dp, color = ComposeColor(to), alpha = 0.9f),
                fraction
            )
            csv.append("$from,$to,$fraction,${compose.radius.value},${compose.offset.y.value},${compose.alpha},${compose.color.toArgb()}\n")
        }
        write("liquidglass/src/test/resources/frozen/inner-shadow-lerp.csv", csv.toString())
    }

    /** The springs of catalog's SpringTest (A01), from Compose's `FloatSpringSpec`. */
    @Test
    fun freezeSpringTrajectories() {
        val specs = listOf(1f to 300f, 1f to 1000f, 0.7f to 250f, 0.6f to 250f, 0.5f to 300f)
        val csv = StringBuilder("damping_ratio,stiffness,initial_velocity,time_ms,value,velocity\n")
        for ((dampingRatio, stiffness) in specs) for (initialVelocity in listOf(0f, 5f)) {
            val spec = FloatSpringSpec(dampingRatio, stiffness, 0.001f)
            for (ms in 0..1000 step 4) {
                val nanos = ms * 1_000_000L
                val value = spec.getValueFromNanos(nanos, 0f, 1f, initialVelocity)
                val velocity = spec.getVelocityFromNanos(nanos, 0f, 1f, initialVelocity)
                csv.append("$dampingRatio,$stiffness,$initialVelocity,$ms,$value,$velocity\n")
            }
        }
        write("catalog/src/test/resources/frozen/spring-compose.csv", csv.toString())
    }
}
