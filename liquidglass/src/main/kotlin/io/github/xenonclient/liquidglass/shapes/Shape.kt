package io.github.xenonclient.liquidglass.shapes

import android.graphics.Path

/**
 * The outline of a glass. Used to clip the glass and, for refraction, to describe its corners.
 *
 * The built-in shapes are [Rectangle], [RoundedRectangle], [UnevenRoundedRectangle], [Capsule] and
 * [GlassUnion], which is several rounded rectangles that merge. Any other shape can be expressed
 * through [buildPath] alone. Such a shape cannot be used with `lens`, which needs [cornerRadii] or
 * a [GlassUnion].
 *
 * `layoutDirection` is [android.view.View.LAYOUT_DIRECTION_LTR] or [android.view.View.LAYOUT_DIRECTION_RTL].
 */
interface Shape {

    /**
     * Returns `[topLeft, topRight, bottomRight, bottomLeft]` in pixels, or `null` if this shape is
     * not a rounded rectangle. Start and end are already resolved against [layoutDirection], and
     * no radius exceeds `min(width, height) / 2`.
     */
    fun cornerRadii(width: Float, height: Float, density: Float, layoutDirection: Int): FloatArray? = null

    /** Replaces the contents of [out] with the outline of this shape, in pixels. */
    fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: Path)
}

/**
 * Resolves [shape] into [out] the way Compose resolves the original shapes into an `Outline`.
 */
internal fun resolveShapeOutline(
    shape: Shape,
    width: Float,
    height: Float,
    density: Float,
    layoutDirection: Int,
    out: ShapeOutline
) {
    when (shape) {
        is Rectangle -> shape.resolveOutline(width, height, out)
        is Capsule -> shape.resolveOutline(width, height, out)
        is RoundedRectangle -> shape.resolveOutline(width, height, density, out)
        is UnevenRoundedRectangle -> shape.resolveOutline(width, height, density, layoutDirection, out)
        is GlassUnion -> shape.resolveOutline(width, height, density, layoutDirection, out)
        else -> {
            shape.buildPath(width, height, density, layoutDirection, out.path)
            out.setPath()
        }
    }
}
