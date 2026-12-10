package io.github.xenonclient.liquidglass.internal

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RenderNode
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi

/**
 * The nodes a source container records into.
 *
 * - [content] holds what the host draws, exactly as it appears on screen.
 * - [backdrop] holds what glasses see: [content], optionally wrapped by the `onDraw` hook.
 * - [ground] holds what the host paints under its children, for glasses inside the source.
 *
 * Glasses reference [backdrop], so its identity never changes. The screen shows [content], which
 * matches the original, where `layerBackdrop` draws plain content on screen and records the
 * `onDraw` version into the backdrop layer.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class SourceNodes {

    val content: RenderNode = RenderNode("LiquidGlassSourceContent").apply { clipToBounds = false }
    val backdrop: RenderNode = RenderNode("LiquidGlassSource").apply { clipToBounds = false }
    val ground: RenderNode = RenderNode("LiquidGlassSourceGround").apply { clipToBounds = false }

    /**
     * Records [block] (the host's own `draw` or `dispatchDraw`) and draws the result into [canvas].
     *
     * The view system translates [canvas] by `-scrollX, -scrollY` before calling `draw` or
     * `dispatchDraw` (`View.updateDisplayListIfDirty`). The nodes are recorded in the host's
     * unscrolled view coordinates instead, so that the matrix from `transformMatrixToGlobal`,
     * which does not include the host's own scroll, maps them correctly.
     */
    fun record(
        host: View,
        canvas: Canvas,
        onDraw: ((canvas: Canvas, drawContent: () -> Unit) -> Unit)?,
        block: (Canvas) -> Unit
    ) {
        val width = host.width
        val height = host.height
        val scrollX = host.scrollX.toFloat()
        val scrollY = host.scrollY.toFloat()

        content.setPosition(0, 0, width, height)
        val contentCanvas = content.beginRecording(width, height)
        try {
            contentCanvas.translate(-scrollX, -scrollY)
            block(contentCanvas)
        } finally {
            content.endRecording()
        }

        recordBackdrop(width, height, onDraw)

        if (scrollX != 0f || scrollY != 0f) {
            val count = canvas.save()
            canvas.translate(scrollX, scrollY)
            canvas.drawRenderNode(content)
            canvas.restoreToCount(count)
        } else {
            canvas.drawRenderNode(content)
        }
    }

    /**
     * Records [backdrop] from [content]. Called after every recording of [content], and when a
     * glass finds [backdrop] without a display list: only glasses reference [backdrop], so HWUI
     * drops its display list whenever no glass is drawn (F22). Compose's `GraphicsLayer` handles
     * the same case in `recreateDisplayListIfNeeded`.
     */
    fun recordBackdrop(
        width: Int,
        height: Int,
        onDraw: ((canvas: Canvas, drawContent: () -> Unit) -> Unit)?
    ) {
        backdrop.setPosition(0, 0, width, height)
        val backdropCanvas = backdrop.beginRecording(width, height)
        try {
            if (onDraw != null) {
                onDraw(backdropCanvas) { backdropCanvas.drawRenderNode(content) }
            } else {
                backdropCanvas.drawRenderNode(content)
            }
        } finally {
            backdrop.endRecording()
        }
    }

    /**
     * Records [ground] from [draw], in the host's unscrolled view coordinates. Called after every
     * recording of [content], and when a glass finds [ground] without a display list, for the
     * same reason as [recordBackdrop].
     */
    fun recordGround(width: Int, height: Int, draw: (Canvas) -> Unit) {
        ground.setPosition(0, 0, width, height)
        val groundCanvas = ground.beginRecording(width, height)
        try {
            draw(groundCanvas)
        } finally {
            ground.endRecording()
        }
    }

    fun ensureBackdropRecorded(
        width: Int,
        height: Int,
        onDraw: ((canvas: Canvas, drawContent: () -> Unit) -> Unit)?
    ) {
        if (!backdrop.hasDisplayList() && content.hasDisplayList()) {
            recordBackdrop(width, height, onDraw)
        }
    }

    /** Draws [backdrop] into [canvas] through [matrix], recording it first if HWUI dropped it. */
    fun drawBackdrop(
        host: View,
        onDraw: ((canvas: Canvas, drawContent: () -> Unit) -> Unit)?,
        canvas: Canvas,
        matrix: Matrix
    ) {
        ensureBackdropRecorded(host.width, host.height, onDraw)
        LayerBackdropApi29.draw(backdrop, canvas, matrix)
    }

    fun discard() {
        ground.discardDisplayList()
        backdrop.discardDisplayList()
        content.discardDisplayList()
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
internal object LayerBackdropApi29 {

    /** Fills [out] with the matrix that maps [source] coordinates to [glass] coordinates. */
    fun sourceToGlass(source: View, glass: View, out: Matrix) {
        out.reset()
        source.transformMatrixToGlobal(out)
        glass.transformMatrixToLocal(out)
    }

    fun draw(node: RenderNode, canvas: Canvas, matrix: Matrix) {
        val count = canvas.save()
        canvas.concat(matrix)
        canvas.drawRenderNode(node)
        canvas.restoreToCount(count)
    }
}
