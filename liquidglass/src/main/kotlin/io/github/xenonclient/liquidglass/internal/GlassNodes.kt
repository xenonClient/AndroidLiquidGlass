package io.github.xenonclient.liquidglass.internal

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.shapes.ShapeOutline

/**
 * The two nodes a glass draws through. They mirror the original's layers (F6, F7):
 *
 * - [clip]: the `placeWithLayer` layer of `DrawBackdropModifier` (`clip = true`, the shape as the
 *   outline, `CompositingStrategy.Offscreen`). Everything the glass draws goes in here.
 * - [effect]: the backdrop layer. Holds the backdrop and carries the render effect.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class GlassNodes {

    val clip: RenderNode = RenderNode("LiquidGlassClip").apply {
        // CompositingStrategy.Offscreen in GraphicsLayerV29.
        setUseCompositingLayer(true, null)
        setHasOverlappingRendering(true)
    }

    val effect: RenderNode = RenderNode("LiquidGlassEffect").apply {
        // The defaults of GraphicsLayerV29.
        clipToBounds = false
        setUseCompositingLayer(false, null)
        setHasOverlappingRendering(true)
    }

    private val androidOutline = Outline()

    /** True when the outline cannot clip (a path below API 33) and the canvas clips instead. */
    var clipWithCanvas: Boolean = false
        private set

    /** Applies [outline] to [clip] the way Compose's `GraphicsLayer.setOutline` does. */
    fun applyOutline(outline: ShapeOutline, width: Int, height: Int) {
        val androidOutline = androidOutline
        var usable = true
        when (outline.kind) {
            ShapeOutline.KIND_RECTANGLE -> androidOutline.setRect(0, 0, width, height)
            ShapeOutline.KIND_ROUNDED -> androidOutline.setRoundRect(0, 0, width, height, outline.radius)
            else -> {
                val path = outline.path
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    androidOutline.setPath(path)
                } else if (path.isConvex) {
                    @Suppress("DEPRECATION")
                    androidOutline.setConvexPath(path)
                } else {
                    // Concave outlines are not supported before API 30.
                    androidOutline.setEmpty()
                    usable = false
                }
            }
        }
        clipWithCanvas = !usable || !androidOutline.canClip()
        clip.setOutline(if (usable) androidOutline else null)
        clip.clipToOutline = !clipWithCanvas
    }

    fun discard() {
        clip.discardDisplayList()
        effect.discardDisplayList()
    }

    fun discardEffect() {
        effect.discardDisplayList()
    }

    companion object {

        fun drawNode(canvas: Canvas, node: RenderNode, dx: Float, dy: Float) {
            if (dx != 0f || dy != 0f) {
                val count = canvas.save()
                canvas.translate(dx, dy)
                canvas.drawRenderNode(node)
                canvas.restoreToCount(count)
            } else {
                canvas.drawRenderNode(node)
            }
        }

        fun transformToGlobal(view: View, out: Matrix) {
            out.reset()
            view.transformMatrixToGlobal(out)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
internal object GlassEffectApi31 {

    fun setRenderEffect(node: RenderNode, renderEffect: RenderEffect?) {
        node.setRenderEffect(renderEffect)
    }
}
