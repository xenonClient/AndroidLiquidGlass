package io.github.xenonclient.liquidglass

import android.graphics.Matrix
import android.view.View
import io.github.xenonclient.liquidglass.internal.LayerBackdropApi29
import io.github.xenonclient.liquidglass.internal.isRenderNodeSupported
import io.github.xenonclient.liquidglass.internal.isSelfOrDescendant

/**
 * A backdrop that shows what a source container draws. Obtain it from
 * [BackdropSourceLayout.backdrop] or [BackdropSourceDelegate.backdrop].
 *
 * The glass draws the source's display list by reference, so the glass does not re-record when the
 * source's content changes. It does re-record when the glass or the source moves.
 *
 * A glass must not be inside the source it shows; see [canServe].
 */
class LayerBackdrop internal constructor(
    internal val owner: View,
    private val source: BackdropSourceDelegate
) : Backdrop {

    override val isCoordinatesDependent: Boolean = true

    private val matrix = Matrix()

    override fun drawBackdrop(scope: BackdropDrawScope) {
        val canvas = scope.canvas
        if (!isRenderNodeSupported() || !canvas.isHardwareAccelerated) return
        val glass = scope.glass
        check(canServe(glass)) { cycleMessage(glass) }
        val nodes = source.nodes ?: return
        if (!owner.isAttachedToWindow) return

        nodes.ensureBackdropRecorded(owner.width, owner.height, source.onDraw)
        LayerBackdropApi29.sourceToGlass(owner, glass, matrix)
        LayerBackdropApi29.draw(nodes, canvas, matrix)
    }

    /** Returns `false` if [glass] is the source container itself or inside it. */
    override fun canServe(glass: View): Boolean = !isSelfOrDescendant(glass, owner)

    /**
     * Fills [out] with the matrix [drawBackdrop] would use for [glass] now. Returns `false` (and
     * leaves [out] untouched) when the backdrop would not be drawn.
     */
    internal fun computeTransform(glass: View, out: Matrix): Boolean {
        if (!isRenderNodeSupported() || !owner.isAttachedToWindow) return false
        LayerBackdropApi29.sourceToGlass(owner, glass, out)
        return true
    }

    /** Incremented whenever the source content may have changed. Used by the API 31 workaround. */
    internal val damageGeneration: Int get() = source.damageGeneration

    internal fun cycleMessage(glass: View): String =
        "Glass $glass is $owner or inside it, so it cannot show this backdrop: drawing it would make " +
                "the source record itself. Put the glass outside the source container, or check " +
                "Backdrop.canServe(glass) and use emptyBackdrop() instead."

    override fun toString(): String = "LayerBackdrop(owner=$owner)"
}
