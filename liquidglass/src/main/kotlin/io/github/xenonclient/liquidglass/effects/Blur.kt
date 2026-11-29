package io.github.xenonclient.liquidglass.effects

import android.graphics.Shader
import androidx.annotation.FloatRange
import io.github.xenonclient.liquidglass.BackdropEffectScope
import io.github.xenonclient.liquidglass.Dp
import io.github.xenonclient.liquidglass.internal.RenderEffectsApi31
import io.github.xenonclient.liquidglass.internal.isRenderEffectSupported

/**
 * Blurs the backdrop by [radius] pixels. Does nothing below API 31 or when [radius] is not
 * positive.
 *
 * With [Shader.TileMode.CLAMP] and no earlier effect, the blur reads the edge pixels repeatedly
 * past the glass edge. Otherwise the effect layer grows by [radius] on each side so that the blur
 * sees the real backdrop there.
 */
fun BackdropEffectScope.blur(
    @FloatRange(from = 0.0) radius: Float,
    edgeTreatment: Shader.TileMode = Shader.TileMode.CLAMP
) {
    if (!isRenderEffectSupported()) return
    if (radius <= 0f) return

    if (edgeTreatment != Shader.TileMode.CLAMP || renderEffect != null) {
        if (radius > padding) {
            padding = radius
        }
    }

    renderEffect =
        RenderEffectsApi31.blur(
            renderEffect,
            radius,
            edgeTreatment
        )
}

/** [blur] with the radius in dp. */
fun BackdropEffectScope.blur(
    radius: Dp,
    edgeTreatment: Shader.TileMode = Shader.TileMode.CLAMP
) {
    blur(radius.toPx(), edgeTreatment)
}
