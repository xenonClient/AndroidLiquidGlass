package io.github.xenonclient.liquidglass

import android.graphics.Matrix
import android.graphics.RenderNode
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.internal.LayerBackdropApi29
import io.github.xenonclient.liquidglass.internal.isRenderNodeSupported

/**
 * Where a [LayerBackdrop] gets its display list: a source container, or a glass exporting its own
 * drawing.
 */
internal interface LayerSource {

    /** The view whose coordinates the node is recorded in (unscrolled view coordinates). */
    val owner: View

    /** Incremented whenever the content may have changed. Used by the API 31 workaround. */
    val damageGeneration: Int

    /** The node to draw, recorded if HWUI dropped it, or `null` if there is nothing to draw yet. */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun obtainNode(): RenderNode?

    /** Returns `true` if [glass] drawing this source would make the source contain itself. */
    fun isCycle(glass: View): Boolean

    fun cycleMessage(glass: View): String
}

/**
 * A backdrop that shows a display list recorded by another view: what a source container draws
 * ([BackdropSourceLayout.backdrop], [BackdropSourceDelegate.backdrop]), or what a glass exports
 * ([LiquidGlassLayout.exportedBackdrop], [LiquidGlassDelegate.exportedBackdrop]).
 *
 * The glass draws that display list by reference, so the glass does not re-record when the
 * content changes. It does re-record when the glass or the owner moves.
 *
 * A glass must not create a cycle; see [canServe].
 */
class LayerBackdrop internal constructor(
    internal val source: LayerSource
) : Backdrop {

    internal val owner: View get() = source.owner

    override val isCoordinatesDependent: Boolean = true

    private val matrix = Matrix()

    override fun drawBackdrop(scope: BackdropDrawScope) {
        val canvas = scope.canvas
        if (!isRenderNodeSupported() || !canvas.isHardwareAccelerated) return
        val glass = scope.glass
        check(canServe(glass)) { source.cycleMessage(glass) }
        val owner = owner
        if (!owner.isAttachedToWindow) return
        val node = source.obtainNode() ?: return

        LayerBackdropApi29.sourceToGlass(owner, glass, matrix)
        LayerBackdropApi29.draw(node, canvas, matrix)
    }

    /**
     * For a source container: `false` if [glass] is the container or inside it. For an exported
     * backdrop: `false` if [glass] is the exporting glass itself, or cannot serve that glass's own
     * backdrop. Descendants of the exporting glass are fine: the export does not contain children.
     */
    override fun canServe(glass: View): Boolean = !source.isCycle(glass)

    internal val damageGeneration: Int get() = source.damageGeneration

    override fun toString(): String = "LayerBackdrop(owner=$owner)"
}
