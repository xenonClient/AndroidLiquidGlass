package io.github.xenonclient.liquidglass.effects

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import io.github.xenonclient.liquidglass.BackdropEffectScope
import io.github.xenonclient.liquidglass.internal.RenderEffectsApi31
import io.github.xenonclient.liquidglass.internal.RuntimeShadersApi33
import io.github.xenonclient.liquidglass.internal.isRenderEffectSupported
import io.github.xenonclient.liquidglass.internal.isRuntimeShaderSupported

/**
 * Appends [effect] to the chain; it takes the previous result as its input. Does nothing below
 * API 31. Build [effect] only behind an API 31 check.
 */
fun BackdropEffectScope.effect(effect: RenderEffect) {
    if (!isRenderEffectSupported()) return

    renderEffect = RenderEffectsApi31.chain(renderEffect, effect)
}

/**
 * Appends a runtime shader effect. The previous result is bound to the uniform shader named
 * [uniformShaderName]. The shader is created once per [key] and [block] sets its uniforms each
 * time the effects run. Does nothing below API 33.
 */
fun BackdropEffectScope.runtimeShaderEffect(
    key: String,
    shaderString: String,
    uniformShaderName: String,
    block: RuntimeShader.() -> Unit
) {
    if (!isRuntimeShaderSupported()) return

    val effect =
        RuntimeShadersApi33.effect(
            runtimeShader = RuntimeShadersApi33.obtain(this, key, shaderString, block),
            uniformShaderName = uniformShaderName
        )
    renderEffect = RenderEffectsApi31.chain(renderEffect, effect)
}
