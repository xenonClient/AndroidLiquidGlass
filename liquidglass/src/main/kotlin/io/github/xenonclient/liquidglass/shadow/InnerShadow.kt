package io.github.xenonclient.liquidglass.shadow

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import io.github.xenonclient.liquidglass.Dp
import io.github.xenonclient.liquidglass.DpOffset
import io.github.xenonclient.liquidglass.GlassBlendMode
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.internal.colorWithAlpha
import io.github.xenonclient.liquidglass.internal.lerpColor
import io.github.xenonclient.liquidglass.lerp
import io.github.xenonclient.liquidglass.lerpFloat

/**
 * A shadow inside the glass edge, as if the glass were recessed. Same fields and defaults as the
 * original `InnerShadow`. Drawn from API 31: it needs a blur `RenderEffect`.
 */
data class InnerShadow(
    val radius: Dp = 24f.dp,
    val offset: DpOffset = DpOffset(0f.dp, radius),
    @param:ColorInt val color: Int = colorWithAlpha(Color.BLACK, 0.15f),
    @param:FloatRange(from = 0.0, to = 1.0) val alpha: Float = 1f,
    val blendMode: GlassBlendMode = GlassBlendMode.SrcOver
) {

    companion object {

        val Default: InnerShadow = InnerShadow()
    }
}

/**
 * Interpolates every field. The color is interpolated in Oklab like Compose's `lerp(Color)`; the
 * blend mode switches from [start]'s to [stop]'s at `fraction = 0.5`.
 */
fun lerp(start: InnerShadow, stop: InnerShadow, fraction: Float): InnerShadow {
    return InnerShadow(
        radius = lerp(start.radius, stop.radius, fraction),
        offset = lerp(start.offset, stop.offset, fraction),
        color = lerpColor(start.color, stop.color, fraction),
        alpha = lerpFloat(start.alpha, stop.alpha, fraction),
        blendMode = if (fraction < 0.5f) start.blendMode else stop.blendMode
    )
}
