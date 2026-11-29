package io.github.xenonclient.liquidglass.shadow

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import io.github.xenonclient.liquidglass.Dp
import io.github.xenonclient.liquidglass.DpOffset
import io.github.xenonclient.liquidglass.GlassBlendMode
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.internal.colorWithAlpha

/**
 * A soft shadow under the glass, cast outside its outline only. Same fields and defaults as the
 * original `Shadow`. Drawn from API 29.
 *
 * The shadow extends past the glass bounds by about `2 * radius` plus [offset]. A parent with
 * `clipChildren = true` (the default for view groups) clips it, as does any ancestor within that
 * reach. The library does not change those flags; turn `clipChildren` off where the shadow should
 * show.
 */
data class Shadow(
    val radius: Dp = 24f.dp,
    val offset: DpOffset = DpOffset(0f.dp, radius / 6f),
    @param:ColorInt val color: Int = colorWithAlpha(Color.BLACK, 0.1f),
    @param:FloatRange(from = 0.0, to = 1.0) val alpha: Float = 1f,
    val blendMode: GlassBlendMode = GlassBlendMode.SrcOver
) {

    companion object {

        val Default: Shadow = Shadow()
    }
}
