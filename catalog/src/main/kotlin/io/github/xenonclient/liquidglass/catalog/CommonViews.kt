package io.github.xenonclient.liquidglass.catalog

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.BackdropDrawScope
import io.github.xenonclient.liquidglass.catalog.components.ComposePaintFlags
import io.github.xenonclient.liquidglass.shapes.Shape

/** `rememberCanvasBackdrop { drawRect(color) }`: fills exactly the glass bounds. */
fun rectBackdrop(color: Int): Backdrop = object : Backdrop {
    private val paint = Paint(ComposePaintFlags).apply { this.color = color }
    override val isCoordinatesDependent: Boolean = false
    override fun drawBackdrop(scope: BackdropDrawScope) {
        scope.canvas.drawRect(0f, 0f, scope.width, scope.height, paint)
    }
}

/**
 * `Box(Modifier.clip(shape).background(color))`: clips its children to [shape] and fills it with
 * [color] (0 for none).
 */
open class ClippedBox(context: Context, private val shape: Shape, color: Int = 0) : FrameLayout(context) {

    private val path = Path()
    private val paint = Paint(ComposePaintFlags).apply { this.color = color }

    init {
        setWillNotDraw(false)
    }

    override fun dispatchDraw(canvas: Canvas) {
        shape.buildPath(width.toFloat(), height.toFloat(), resources.displayMetrics.density, layoutDirection, path)
        val count = canvas.save()
        canvas.clipPath(path)
        if (paint.color != 0) canvas.drawPaint(paint)
        onDrawClipped(canvas)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(count)
    }

    /** Draws inside the clip, over the background and under the children. */
    open fun onDrawClipped(canvas: Canvas) = Unit
}
