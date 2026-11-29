package io.github.xenonclient.liquidglass.parity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * Checks that the AGSL strings in :liquidglass are character-for-character the strings in the
 * Compose library they were copied from. Compares the compiled constants, so string templates
 * are already expanded.
 */
class ShaderStringsTest {

    private fun shaderConstants(className: String): Map<String, String> =
        Class.forName(className).declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .associate { field ->
                field.isAccessible = true
                field.name to field.get(null) as String
            }

    @Test
    fun shadersMatchTheOriginal() {
        val original = shaderConstants("com.kyant.backdrop.internal.ShadersKt")
        val ported = shaderConstants("io.github.xenonclient.liquidglass.internal.ShadersKt")

        assertEquals(
            setOf(
                "RoundedRectSDF",
                "RoundedRectRefractionShaderString",
                "RoundedRectRefractionWithDispersionShaderString",
                "DefaultHighlightShaderString",
                "AmbientHighlightShaderString"
            ),
            original.keys
        )
        assertEquals(original.keys, ported.keys)
        for ((name, value) in original) {
            assertTrue("$name is empty", value.isNotEmpty())
            assertEquals(name, value, ported[name])
            println("$name: ${value.length} chars, identical")
        }
    }
}
