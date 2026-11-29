package io.github.xenonclient.liquidglass.catalog.utils

import android.graphics.Matrix
import android.view.MotionEvent
import android.view.View

/**
 * `inspectDragGestures` of the original (`utils/DragGestureInspector.kt`): the drag starts on the
 * down event, with no touch slop. `onDrag` is called once with a zero delta right after
 * `onDragStart`, then for every move that changes the position. When the tracked pointer goes up
 * while another is down, tracking continues with that one.
 *
 * Positions are in the view's own coordinates when [inParentSpace] is false (a gesture handler
 * inside the original's `graphicsLayer`), and in the parent's coordinates, before the view's own
 * transformation, when it is true (a handler outside it).
 */
class DragGestureInspector(
    private val inParentSpace: Boolean,
    private val onDragStart: (x: Float, y: Float) -> Unit = { _, _ -> },
    private val onDragEnd: (x: Float, y: Float) -> Unit = { _, _ -> },
    private val onDragCancel: () -> Unit = {},
    private val onDrag: (x: Float, y: Float, dx: Float, dy: Float) -> Unit
) {

    private var pointerId = -1
    private var lastX = 0f
    private var lastY = 0f
    private val point = FloatArray(2)

    private fun position(view: View, event: MotionEvent, index: Int) {
        point[0] = event.getX(index)
        point[1] = event.getY(index)
        if (inParentSpace) {
            val matrix: Matrix = view.matrix
            if (!matrix.isIdentity) matrix.mapPoints(point)
            point[0] += view.left
            point[1] += view.top
        }
    }

    fun onTouchEvent(view: View, event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointerId = event.getPointerId(0)
                position(view, event, 0)
                lastX = point[0]
                lastY = point[1]
                onDragStart(lastX, lastY)
                onDrag(lastX, lastY, 0f, 0f)
            }

            MotionEvent.ACTION_MOVE -> {
                if (pointerId < 0) return
                val index = event.findPointerIndex(pointerId)
                if (index < 0) return
                position(view, event, index)
                if (point[0] != lastX || point[1] != lastY) {
                    val dx = point[0] - lastX
                    val dy = point[1] - lastY
                    lastX = point[0]
                    lastY = point[1]
                    onDrag(lastX, lastY, dx, dy)
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val upIndex = event.actionIndex
                if (event.getPointerId(upIndex) == pointerId) {
                    val other = if (upIndex == 0) 1 else 0
                    pointerId = event.getPointerId(other)
                    position(view, event, other)
                    lastX = point[0]
                    lastY = point[1]
                }
            }

            MotionEvent.ACTION_UP -> {
                if (pointerId < 0) return
                pointerId = -1
                position(view, event, 0)
                onDragEnd(point[0], point[1])
            }

            MotionEvent.ACTION_CANCEL -> {
                if (pointerId < 0) return
                pointerId = -1
                onDragCancel()
            }
        }
    }
}

/** Dispatches touch events to every handler added, like stacked `pointerInput` modifiers. */
fun View.addTouchHandler(handler: (View, MotionEvent) -> Unit) {
    @Suppress("UNCHECKED_CAST")
    val handlers = (getTag(TouchHandlersTag) as? MutableList<(View, MotionEvent) -> Unit>)
        ?: mutableListOf<(View, MotionEvent) -> Unit>().also { list ->
            setTag(TouchHandlersTag, list)
            setOnTouchListener { view, event ->
                list.forEach { it(view, event) }
                true
            }
        }
    handlers += handler
}

private val TouchHandlersTag = "liquidglass.catalog.touchHandlers".hashCode()
