package io.github.xenonclient.liquidglass.shapes

import android.graphics.Color
import android.graphics.Path
import androidx.annotation.ColorInt
import io.github.xenonclient.liquidglass.internal.OutlineSink
import io.github.xenonclient.liquidglass.internal.PaneField
import io.github.xenonclient.liquidglass.internal.isRuntimeShaderSupported
import io.github.xenonclient.liquidglass.internal.traceOutline

/**
 * One pane of a [GlassUnion]: a rounded rectangle in pixels, in the coordinates of the glass's
 * host view. [cornerRadius] is limited to half the shorter side.
 *
 * [tint] is a color infused into this pane, the way the catalog's `LiquidButton` tints a glass:
 * the backdrop takes the tint's hue and the tint is laid over it at 0.75 of its own alpha.
 * Transparent (the default) is clear glass. Where two panes flow into one another their tints mix.
 */
class GlassPane(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cornerRadius: Float,
    @param:ColorInt val tint: Int = Color.TRANSPARENT
) {

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GlassPane) return false

        return left == other.left &&
                top == other.top &&
                right == other.right &&
                bottom == other.bottom &&
                cornerRadius == other.cornerRadius &&
                tint == other.tint
    }

    override fun hashCode(): Int {
        var result = left.hashCode()
        result = 31 * result + top.hashCode()
        result = 31 * result + right.hashCode()
        result = 31 * result + bottom.hashCode()
        result = 31 * result + cornerRadius.hashCode()
        result = 31 * result + tint
        return result
    }

    override fun toString(): String =
        "GlassPane($left, $top, $right, $bottom, cornerRadius=$cornerRadius, tint=${"#%08x".format(tint)})"
}

/**
 * Several panes drawn as one glass, which flow into one another when they are close: one host, one
 * effect layer, one outline.
 *
 * Two panes that are [spacing] pixels apart or further are separate rounded rectangles, exactly.
 * Nearer than that their edges reach out to each other, below two thirds of [spacing] a neck joins
 * them, and panes that touch are one body. A pane that lies inside another adds nothing to the
 * outline, so a pane can start inside the one it pulls out of without a jump.
 *
 * Set it as a glass's `shape`; `effects`, `lens` included, work as with any other shape. To move
 * the panes, assign a new union every frame: assigning one that is equal to the current one does
 * nothing, and assigning a different one updates the uniforms of the shaders the glass already
 * has. The panes have to stay inside the host's bounds, and the host's content is clipped to them.
 * A union without panes draws nothing at all.
 *
 * Differences from the other shapes:
 * - Corners are circular ([RoundedCornerStyle.Circular]), because the refraction, the highlight
 *   and the outline all come from one distance function and that function has circular corners.
 * - Dimensions are pixels, not [io.github.xenonclient.liquidglass.Dp], and absolute: the panes do
 *   not follow the size of the host or its layout direction.
 *
 * Below API 33 the panes do not merge; each one is drawn as its own rounded rectangle.
 *
 * @throws IllegalArgumentException if there are more than [MAX_PANES] panes or [spacing] is negative.
 */
class GlassUnion(panes: List<GlassPane>, val spacing: Float) : Shape {

    val panes: List<GlassPane> = panes.toList()

    /** The merged distance function, with the numbers the shaders take as uniforms. */
    internal val field: PaneField

    init {
        require(this.panes.size <= MAX_PANES) { "A GlassUnion has at most $MAX_PANES panes, got ${this.panes.size}." }
        require(spacing >= 0f) { "spacing must not be negative, got $spacing." }
        field = PaneField(this.panes, spacing)
    }

    /** Always `null`: the outline is not one rounded rectangle. */
    override fun cornerRadii(width: Float, height: Float, density: Float, layoutDirection: Int): FloatArray? = null

    override fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: Path) {
        out.reset()
        traceOutline(field, merge = isRuntimeShaderSupported(), PathOutlineSink(out))
    }

    internal fun resolveOutline(width: Float, height: Float, density: Float, layoutDirection: Int, out: ShapeOutline) {
        val pane = panes.singleOrNull()
        if (pane != null && pane.left == 0f && pane.top == 0f && pane.right == width && pane.bottom == height) {
            // The whole host, as one of the other shapes would be: it can use their cheaper clip.
            roundedRectangleOutline(width, height, field.corners[0], RoundedCornerStyle.Circular, out)
        } else {
            buildPath(width, height, density, layoutDirection, out.path)
            if (field.count > 1 && isRuntimeShaderSupported()) out.setMerging(field) else out.setPath()
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GlassUnion) return false

        return spacing == other.spacing && panes == other.panes
    }

    override fun hashCode(): Int = 31 * spacing.hashCode() + panes.hashCode()

    override fun toString(): String = "GlassUnion(panes=$panes, spacing=$spacing)"

    companion object {

        /** The size of the uniform arrays in the shaders. */
        const val MAX_PANES: Int = 8
    }
}

private class PathOutlineSink(private val path: Path) : OutlineSink {

    // Every pane has the same direction, so panes that overlap without merging fill as one.
    override fun roundedRectangle(left: Float, top: Float, right: Float, bottom: Float, radius: Float) =
        path.addRoundRect(left, top, right, bottom, radius, radius, Path.Direction.CCW)

    override fun moveTo(x: Float, y: Float) = path.moveTo(x, y)

    override fun lineTo(x: Float, y: Float) = path.lineTo(x, y)

    override fun quadTo(controlX: Float, controlY: Float, x: Float, y: Float) = path.quadTo(controlX, controlY, x, y)

    override fun close() = path.close()
}
