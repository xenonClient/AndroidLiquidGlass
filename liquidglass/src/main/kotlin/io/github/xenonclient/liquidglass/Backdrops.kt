package io.github.xenonclient.liquidglass

import android.graphics.Canvas
import android.view.View

/**
 * A backdrop drawn by [onDraw] in the glass's coordinates, with the origin at the glass's top-left
 * corner. Does not depend on where the glass is, so a moving glass does not re-record for it.
 * The original's `rememberCanvasBackdrop`.
 */
fun canvasBackdrop(onDraw: (canvas: Canvas) -> Unit): Backdrop = CanvasBackdrop(onDraw)

/**
 * Draws [backdrops] in order, later ones on top. The original's `rememberCombinedBackdrop`.
 * Coordinate-dependent if any of them is; a glass can serve it only if it can serve all of them.
 */
fun combinedBackdrop(vararg backdrops: Backdrop): Backdrop = CombinedBackdrop(backdrops.copyOf())

/**
 * Wraps this backdrop: [onDraw] draws around it and calls `drawBackdrop` with the canvas to draw
 * it into. The original's `rememberBackdrop(backdrop, onDraw)`.
 */
fun Backdrop.withDraw(onDraw: (canvas: Canvas, drawBackdrop: (Canvas) -> Unit) -> Unit): Backdrop =
    DrawingBackdrop(this, onDraw)

/** Backdrops that contain [LayerBackdrop]s, so a glass can track where their owners are. */
internal interface LayerContainer {
    fun collectLayers(out: MutableList<LayerBackdrop>)
}

internal fun collectLayers(backdrop: Backdrop, out: MutableList<LayerBackdrop>) {
    when (backdrop) {
        is LayerBackdrop -> out += backdrop
        is LayerContainer -> backdrop.collectLayers(out)
    }
}

private class CanvasBackdrop(private val onDraw: (canvas: Canvas) -> Unit) : Backdrop {

    override val isCoordinatesDependent: Boolean = false

    override fun drawBackdrop(scope: BackdropDrawScope) {
        onDraw(scope.canvas)
    }
}

private class CombinedBackdrop(private val backdrops: Array<out Backdrop>) : Backdrop, LayerContainer {

    override val isCoordinatesDependent: Boolean = backdrops.any { it.isCoordinatesDependent }

    override fun drawBackdrop(scope: BackdropDrawScope) {
        backdrops.forEach { it.drawBackdrop(scope) }
    }

    override fun canServe(glass: View): Boolean = backdrops.all { it.canServe(glass) }

    override fun collectLayers(out: MutableList<LayerBackdrop>) {
        backdrops.forEach { collectLayers(it, out) }
    }

    override fun toString(): String = "CombinedBackdrop(${backdrops.joinToString()})"
}

private class DrawingBackdrop(
    private val backdrop: Backdrop,
    private val onDraw: (canvas: Canvas, drawBackdrop: (Canvas) -> Unit) -> Unit
) : Backdrop, LayerContainer {

    override val isCoordinatesDependent: Boolean get() = backdrop.isCoordinatesDependent

    override fun drawBackdrop(scope: BackdropDrawScope) {
        onDraw(scope.canvas) { canvas ->
            scope.withCanvas(canvas) { backdrop.drawBackdrop(scope) }
        }
    }

    override fun canServe(glass: View): Boolean = backdrop.canServe(glass)

    override fun collectLayers(out: MutableList<LayerBackdrop>) {
        collectLayers(backdrop, out)
    }

    override fun toString(): String = "DrawingBackdrop($backdrop)"
}
