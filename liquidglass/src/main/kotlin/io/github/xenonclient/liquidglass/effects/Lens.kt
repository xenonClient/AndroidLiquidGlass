package io.github.xenonclient.liquidglass.effects

import android.graphics.RenderEffect
import android.os.Build
import androidx.annotation.FloatRange
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.BackdropEffectScope
import io.github.xenonclient.liquidglass.Dp
import io.github.xenonclient.liquidglass.internal.PaneField
import io.github.xenonclient.liquidglass.internal.RoundedRectRefractionShaderString
import io.github.xenonclient.liquidglass.internal.RoundedRectRefractionWithDispersionShaderString
import io.github.xenonclient.liquidglass.internal.RuntimeShadersApi33
import io.github.xenonclient.liquidglass.internal.UnionRefractionShaderString
import io.github.xenonclient.liquidglass.internal.UnionShadersApi33
import io.github.xenonclient.liquidglass.internal.isRuntimeShaderSupported
import io.github.xenonclient.liquidglass.shapes.GlassUnion

/**
 * Bends the backdrop near the glass edge, like the rim of a lens. [refractionHeight] is how far in
 * from the edge the bending reaches and [refractionAmount] how far it displaces, both in pixels.
 * Does nothing below API 33 or when either value is not positive.
 *
 * The bending follows the corners from `shape.cornerRadii(...)` with circular corners, even when
 * the clip uses continuous corners. In a [GlassUnion] it follows the merged edge.
 *
 * @throws UnsupportedOperationException if the shape has no corner radii (a path-only shape).
 */
fun BackdropEffectScope.lens(
    @FloatRange(from = 0.0) refractionHeight: Float,
    @FloatRange(from = 0.0) refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Boolean = false
) {
    if (!isRuntimeShaderSupported()) return
    if (refractionHeight <= 0f || refractionAmount <= 0f) return

    if (padding > 0f) {
        padding = (padding - refractionHeight).coerceAtLeastFast(0f)
    }

    val shape = shape
    if (shape is GlassUnion) {
        effect(
            LensApi33.unionRefractionEffect(
                scope = this,
                field = shape.field,
                refractionHeight = refractionHeight,
                refractionAmount = refractionAmount,
                depthEffect = depthEffect,
                chromaticAberration = chromaticAberration
            )
        )
        return
    }

    val cornerRadii = shape.cornerRadii(width, height, density, layoutDirection)
    val effect =
        if (cornerRadii != null) {
            LensApi33.refractionEffect(
                scope = this,
                cornerRadii = cornerRadii,
                refractionHeight = refractionHeight,
                refractionAmount = refractionAmount,
                depthEffect = depthEffect,
                chromaticAberration = chromaticAberration
            )
        } else {
            throwUnsupportedSDFException()
        }
    effect(effect)
}

/** [lens] with the distances in dp. */
fun BackdropEffectScope.lens(
    refractionHeight: Dp,
    refractionAmount: Dp,
    depthEffect: Boolean = false,
    chromaticAberration: Boolean = false
) {
    lens(refractionHeight.toPx(), refractionAmount.toPx(), depthEffect, chromaticAberration)
}

// RuntimeShader is API 33; keep its calls out of the class every API level loads.
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object LensApi33 {

    fun refractionEffect(
        scope: BackdropEffectScope,
        cornerRadii: FloatArray,
        refractionHeight: Float,
        refractionAmount: Float,
        depthEffect: Boolean,
        chromaticAberration: Boolean
    ): RenderEffect = with(scope) {
        val shader =
            if (!chromaticAberration) {
                obtainRuntimeShader(
                    "Refraction",
                    RoundedRectRefractionShaderString
                )
            } else {
                obtainRuntimeShader(
                    "RefractionWithDispersion",
                    RoundedRectRefractionWithDispersionShaderString
                )
            }
        shader.apply {
            setFloatUniform("size", width, height)
            setFloatUniform("offset", -padding, -padding)
            setFloatUniform("cornerRadii", cornerRadii)
            setFloatUniform("refractionHeight", refractionHeight)
            setFloatUniform("refractionAmount", -refractionAmount)
            setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
            if (chromaticAberration) {
                setFloatUniform("chromaticAberration", 1f)
            }
        }
        RuntimeShadersApi33.effect(shader, "content")
    }

    fun unionRefractionEffect(
        scope: BackdropEffectScope,
        field: PaneField,
        refractionHeight: Float,
        refractionAmount: Float,
        depthEffect: Boolean,
        chromaticAberration: Boolean
    ): RenderEffect = with(scope) {
        val shader = obtainRuntimeShader("UnionRefraction", UnionRefractionShaderString)
        shader.apply {
            UnionShadersApi33.setPanes(this, field)
            setFloatUniform("offset", -padding, -padding)
            setFloatUniform("refractionHeight", refractionHeight)
            setFloatUniform("refractionAmount", -refractionAmount)
            setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
            setFloatUniform("chromaticAberration", if (chromaticAberration) 1f else 0f)
        }
        RuntimeShadersApi33.effect(shader, "content")
    }
}

// Same semantics as fastCoerceAtLeast in Compose ui-util.
private fun Float.coerceAtLeastFast(minimumValue: Float): Float =
    if (this < minimumValue) minimumValue else this

private fun throwUnsupportedSDFException(): Nothing {
    throw UnsupportedOperationException(
        "Only RoundedRectangularShape or CornerBasedShape is supported in lens effects."
    )
}
