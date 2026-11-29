package io.github.xenonclient.liquidglass.highlight

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import io.github.xenonclient.liquidglass.GlassBlendMode
import io.github.xenonclient.liquidglass.internal.colorWithAlpha

/**
 * How a [Highlight] is colored. [Default] and [Ambient] shade the rim with a directional shader
 * from API 33; [Plain] and styles defined outside this library use the flat [color].
 *
 * The original interface also lets a style supply its own runtime shader. That is not available
 * here, so that these types never reference API 33 classes and can be created on any API level.
 */
interface HighlightStyle {

    @get:ColorInt
    val color: Int

    val blendMode: GlassBlendMode

    data class Plain(
        @param:ColorInt override val color: Int = colorWithAlpha(Color.WHITE, 0.38f),
        override val blendMode: GlassBlendMode = GlassBlendMode.Plus
    ) : HighlightStyle

    /** Lit from [angle] degrees; [falloff] sharpens the transition from lit to unlit. */
    data class Default(
        @param:ColorInt override val color: Int = colorWithAlpha(Color.WHITE, 0.5f),
        override val blendMode: GlassBlendMode = GlassBlendMode.Plus,
        val angle: Float = 45f,
        @param:FloatRange(from = 0.0) val falloff: Float = 1f
    ) : HighlightStyle

    data class Ambient(
        @param:FloatRange(from = 0.0, to = 1.0) val intensity: Float = 0.38f
    ) : HighlightStyle {

        override val color: Int = colorWithAlpha(Color.WHITE, intensity)

        override val blendMode: GlassBlendMode = GlassBlendMode.SrcOver
    }

    companion object {

        val Default: Default = Default()

        val Ambient: Ambient = Ambient()

        val Plain: Plain = Plain()
    }
}
