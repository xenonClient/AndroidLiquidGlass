package io.github.xenonclient.liquidglass.internal

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.BackdropEffectScopeImpl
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

    private val clip: RenderNode = RenderNode("LiquidGlassClip").apply {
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

    /** The exported backdrop; created when a glass first reads it. */
    private val export: RenderNode by lazy(LazyThreadSafetyMode.NONE) {
        RenderNode("LiquidGlassExport").apply { clipToBounds = false }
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

    // The methods below keep every RenderNode and RecordingCanvas call inside this class, so that
    // LiquidGlassDelegate, which every API level loads, never references them.

    fun recordClip(width: Int, height: Int, clipPath: android.graphics.Path, block: (Canvas) -> Unit) {
        clip.setPosition(0, 0, width, height)
        val canvas = clip.beginRecording(width, height)
        try {
            if (clipWithCanvas) canvas.clipPath(clipPath)
            block(canvas)
        } finally {
            clip.endRecording()
        }
    }

    fun drawClip(canvas: Canvas) {
        canvas.drawRenderNode(clip)
    }

    /**
     * DrawBackdropModifier.drawBackdropLayer: record `size + 2 * padding`, translate by padding,
     * place at `-padding`. Size and position use `padding.toInt()` as the original does.
     */
    fun recordEffect(width: Int, height: Int, padding: Float, block: (Canvas) -> Unit) {
        val intPadding = padding.toInt()
        effect.setPosition(
            -intPadding,
            -intPadding,
            -intPadding + width + intPadding * 2,
            -intPadding + height + intPadding * 2
        )
        val canvas = effect.beginRecording()
        try {
            if (padding != 0f) {
                canvas.translate(padding, padding)
            }
            block(canvas)
        } finally {
            effect.endRecording()
        }
    }

    fun drawEffect(canvas: Canvas) {
        canvas.drawRenderNode(effect)
    }

    fun hasEffect(): Boolean = effect.hasDisplayList()

    fun recordExport(width: Int, height: Int, block: (Canvas) -> Unit) {
        export.setPosition(0, 0, width, height)
        val canvas = export.beginRecording(width, height)
        try {
            block(canvas)
        } finally {
            export.endRecording()
        }
    }

    fun hasExport(): Boolean = export.hasDisplayList()

    fun drawExport(canvas: Canvas, matrix: Matrix) {
        val count = canvas.save()
        canvas.concat(matrix)
        canvas.drawRenderNode(export)
        canvas.restoreToCount(count)
    }

    fun discard() {
        clip.discardDisplayList()
        effect.discardDisplayList()
        export.discardDisplayList()
    }

    fun discardEffect() {
        effect.discardDisplayList()
    }

    companion object {

        fun transformToGlobal(view: View, out: Matrix) {
            out.reset()
            view.transformMatrixToGlobal(out)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
internal object GlassEffectApi31 {

    /** Applies the effect chain [scope] built to the effect layer. */
    fun apply(nodes: GlassNodes, scope: BackdropEffectScopeImpl) {
        val renderEffect: RenderEffect? = scope.renderEffect
        nodes.effect.setRenderEffect(renderEffect)
    }
}
