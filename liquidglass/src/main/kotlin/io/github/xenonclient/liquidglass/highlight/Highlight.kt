package io.github.xenonclient.liquidglass.highlight

import androidx.annotation.FloatRange
import io.github.xenonclient.liquidglass.Dp
import io.github.xenonclient.liquidglass.dp

/**
 * A bright rim along the glass outline: the outline stroked with [width] on each side of the edge,
 * clipped to the inside, blurred by [blurRadius], and blended onto the glass with the style's
 * blend mode. Same fields and defaults as the original `Highlight`.
 *
 * Drawn from API 29. The style's shader is applied from API 33; below that the rim has the
 * style's flat color.
 */
data class Highlight(
    val width: Dp = 0.5f.dp,
    val blurRadius: Dp = width / 2f,
    @param:FloatRange(from = 0.0, to = 1.0) val alpha: Float = 1f,
    val style: HighlightStyle = HighlightStyle.Default
) {

    companion object {

        val Default: Highlight = Highlight()

        val Ambient: Highlight = Highlight(style = HighlightStyle.Ambient)

        val Plain: Highlight = Highlight(style = HighlightStyle.Plain)
    }
}
