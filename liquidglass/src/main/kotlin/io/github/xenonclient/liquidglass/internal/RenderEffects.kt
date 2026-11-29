package io.github.xenonclient.liquidglass.internal

import android.graphics.ColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.RuntimeShaderCache

/** Mirrors the original `androidMain/.../internal/RenderEffect.kt` and Compose's `BlurEffect`. */
@RequiresApi(Build.VERSION_CODES.S)
internal object RenderEffectsApi31 {

    /**
     * `this.chain(other)` in the original: [other] takes [current] as its input
     * (`createChainEffect(outer = other, inner = current)`).
     */
    fun chain(current: RenderEffect?, other: RenderEffect): RenderEffect {
        return if (current != null) {
            RenderEffect.createChainEffect(other, current)
        } else {
            other
        }
    }

    fun blur(input: RenderEffect?, radius: Float, edgeTreatment: Shader.TileMode): RenderEffect {
        return if (input == null) {
            RenderEffect.createBlurEffect(radius, radius, edgeTreatment)
        } else {
            RenderEffect.createBlurEffect(radius, radius, input, edgeTreatment)
        }
    }

    fun colorFilter(input: RenderEffect?, colorFilter: ColorFilter): RenderEffect {
        return if (input != null) {
            RenderEffect.createColorFilterEffect(colorFilter, input)
        } else {
            RenderEffect.createColorFilterEffect(colorFilter)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object RuntimeShadersApi33 {

    fun obtain(cache: HashMap<String, Any>, key: String, shaderString: String): RuntimeShader =
        cache.getOrPut(key) { RuntimeShader(shaderString) } as RuntimeShader

    fun obtain(
        cache: RuntimeShaderCache,
        key: String,
        shaderString: String,
        block: RuntimeShader.() -> Unit
    ): RuntimeShader = cache.obtainRuntimeShader(key, shaderString).apply(block)

    fun effect(runtimeShader: RuntimeShader, uniformShaderName: String): RenderEffect =
        RenderEffect.createRuntimeShaderEffect(runtimeShader, uniformShaderName)
}
