package io.github.xenonclient.liquidglass.catalog.utils

import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Compose's `detectTransformGestures(panZoomLock = false)`, computed from pointer positions.
 * One pointer gives pan only; two or more give the centroid's pan, the ratio of the average
 * distance to the centroid (zoom) and the weighted average angle change (rotation, in degrees).
 * Nothing is reported until the accumulated motion passes [touchSlop].
 */
class TransformGestureCalculator(
    private val touchSlop: Float,
    private val onGesture: (centroidX: Float, centroidY: Float, panX: Float, panY: Float, zoom: Float, rotation: Float) -> Unit
) {

    private var pastTouchSlop = false
    private var zoom = 1f
    private var rotation = 0f
    private var panX = 0f
    private var panY = 0f

    fun reset() {
        pastTouchSlop = false
        zoom = 1f
        rotation = 0f
        panX = 0f
        panY = 0f
    }

    /**
     * One pointer event. [previous] and [current] hold the positions (x, y pairs) of the pointers
     * that were down both before and after it, in the same order.
     */
    fun onEvent(previous: FloatArray, current: FloatArray) {
        val count = minOf(previous.size, current.size) / 2
        if (count == 0) return
        val pcx = centroid(previous, count, 0)
        val pcy = centroid(previous, count, 1)
        val ccx = centroid(current, count, 0)
        val ccy = centroid(current, count, 1)

        val zoomChange = calculateZoom(previous, current, count, pcx, pcy, ccx, ccy)
        val rotationChange = calculateRotation(previous, current, count, pcx, pcy, ccx, ccy)
        val panChangeX = ccx - pcx
        val panChangeY = ccy - pcy

        if (!pastTouchSlop) {
            zoom *= zoomChange
            rotation += rotationChange
            panX += panChangeX
            panY += panChangeY

            val centroidSize = centroidSize(previous, count, pcx, pcy)
            val zoomMotion = abs(1 - zoom) * centroidSize
            val rotationMotion = abs(rotation * PI.toFloat() * centroidSize / 180f)
            val panMotion = hypot(panX, panY)

            if (zoomMotion > touchSlop || rotationMotion > touchSlop || panMotion > touchSlop) {
                pastTouchSlop = true
            }
        }

        if (pastTouchSlop) {
            if (rotationChange != 0f || zoomChange != 1f || panChangeX != 0f || panChangeY != 0f) {
                onGesture(pcx, pcy, panChangeX, panChangeY, zoomChange, rotationChange)
            }
        }
    }

    private fun centroid(points: FloatArray, count: Int, axis: Int): Float {
        var sum = 0f
        for (i in 0 until count) sum += points[i * 2 + axis]
        return sum / count
    }

    private fun centroidSize(points: FloatArray, count: Int, cx: Float, cy: Float): Float {
        var sum = 0f
        for (i in 0 until count) sum += hypot(points[i * 2] - cx, points[i * 2 + 1] - cy)
        return sum / count
    }

    private fun calculateZoom(previous: FloatArray, current: FloatArray, count: Int, pcx: Float, pcy: Float, ccx: Float, ccy: Float): Float {
        val currentSize = centroidSize(current, count, ccx, ccy)
        val previousSize = centroidSize(previous, count, pcx, pcy)
        if (currentSize == 0f || previousSize == 0f) return 1f
        return currentSize / previousSize
    }

    private fun calculateRotation(previous: FloatArray, current: FloatArray, count: Int, pcx: Float, pcy: Float, ccx: Float, ccy: Float): Float {
        if (count < 2) return 0f
        var rotation = 0f
        var weightSum = 0f
        for (i in 0 until count) {
            val px = previous[i * 2] - pcx
            val py = previous[i * 2 + 1] - pcy
            val cx = current[i * 2] - ccx
            val cy = current[i * 2 + 1] - ccy
            val previousAngle = atan2(py, px) * 180f / PI.toFloat()
            val currentAngle = atan2(cy, cx) * 180f / PI.toFloat()
            var angleDiff = currentAngle - previousAngle
            if (angleDiff > 180f) angleDiff -= 360f else if (angleDiff < -180f) angleDiff += 360f
            val weight = hypot(cx + px, cy + py) / 2f
            rotation += angleDiff * weight
            weightSum += weight
        }
        return if (weightSum == 0f) 0f else rotation / weightSum
    }
}

/**
 * Feeds a view's touch events to a [TransformGestureCalculator], in the view's own coordinates:
 * the original's `pointerInput` sits inside the glass's `layerBlock`, and the callers convert the
 * pan back with `pan.rotateBy(rotation) * zoom`. As in Compose, the previous position of each
 * pointer is expressed in the view's current transformation, so moving the view during the
 * gesture does not feed back into the deltas.
 */
class TransformGestureDetector(
    view: View,
    onGesture: (centroidX: Float, centroidY: Float, panX: Float, panY: Float, zoom: Float, rotation: Float) -> Unit
) {

    private val calculator = TransformGestureCalculator(
        ViewConfiguration.get(view.context).scaledTouchSlop.toFloat(),
        onGesture
    )

    /** Last positions in the parent's coordinates, which do not depend on the view's transformation. */
    private val lastPositions = HashMap<Int, FloatArray>()
    private val inverse = android.graphics.Matrix()

    init {
        view.addTouchHandler { v, event -> onTouchEvent(v, event) }
    }

    private fun toParent(view: View, x: Float, y: Float): FloatArray {
        val point = floatArrayOf(x, y)
        view.matrix.mapPoints(point)
        point[0] += view.left
        point[1] += view.top
        return point
    }

    private fun toLocal(view: View, parent: FloatArray): FloatArray {
        val point = floatArrayOf(parent[0] - view.left, parent[1] - view.top)
        view.matrix.invert(inverse)
        inverse.mapPoints(point)
        return point
    }

    private fun onTouchEvent(view: View, event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                calculator.reset()
                lastPositions.clear()
                lastPositions[event.getPointerId(0)] = toParent(view, event.getX(0), event.getY(0))
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                lastPositions[event.getPointerId(index)] = toParent(view, event.getX(index), event.getY(index))
            }

            MotionEvent.ACTION_MOVE -> {
                val ids = (0 until event.pointerCount).map { event.getPointerId(it) }.filter { it in lastPositions }
                val previous = FloatArray(ids.size * 2)
                val current = FloatArray(ids.size * 2)
                val parents = ArrayList<FloatArray>(ids.size)
                ids.forEachIndexed { i, id ->
                    val index = event.findPointerIndex(id)
                    val previousLocal = toLocal(view, lastPositions.getValue(id))
                    previous[i * 2] = previousLocal[0]
                    previous[i * 2 + 1] = previousLocal[1]
                    current[i * 2] = event.getX(index)
                    current[i * 2 + 1] = event.getY(index)
                    parents += toParent(view, event.getX(index), event.getY(index))
                }
                ids.forEachIndexed { i, id -> lastPositions[id] = parents[i] }
                calculator.onEvent(previous, current)
            }

            MotionEvent.ACTION_POINTER_UP -> lastPositions.remove(event.getPointerId(event.actionIndex))

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> lastPositions.clear()
        }
    }
}
