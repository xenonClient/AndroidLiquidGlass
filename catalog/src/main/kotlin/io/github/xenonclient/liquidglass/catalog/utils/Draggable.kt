package io.github.xenonclient.liquidglass.catalog.utils

import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Compose's `draggable` / `draggable2D` on a view: deltas start after the touch slop, in screen
 * coordinates (unaffected by the view moving), and the release reports the velocity in px/s.
 * With [vertical] only the vertical axis counts, as `Orientation.Vertical`.
 */
class Draggable(
    view: View,
    private val vertical: Boolean = false,
    private val onDelta: (dx: Float, dy: Float) -> Unit,
    private val onStopped: (velocityX: Float, velocityY: Float) -> Unit = { _, _ -> }
) {

    private val touchSlop = ViewConfiguration.get(view.context).scaledTouchSlop.toFloat()
    private var tracker: VelocityTracker? = null
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    init {
        view.addTouchHandler { _, event -> onTouchEvent(event) }
    }

    private fun onTouchEvent(event: MotionEvent) {
        val x = event.rawX
        val y = event.rawY
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracker?.recycle()
                tracker = VelocityTracker.obtain()
                startX = x
                startY = y
                lastX = x
                lastY = y
                dragging = false
                tracker?.addMovement(rawEvent(event))
            }

            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(rawEvent(event))
                if (!dragging) {
                    val distance = if (vertical) abs(y - startY) else hypot(x - startX, y - startY)
                    if (distance > touchSlop) {
                        dragging = true
                        // The part beyond the slop is the first delta, as in Compose.
                        val scale = (distance - touchSlop) / distance
                        lastX = x - (x - startX) * scale
                        lastY = y - (y - startY) * scale
                    } else {
                        return
                    }
                }
                val dx = if (vertical) 0f else x - lastX
                val dy = y - lastY
                lastX = x
                lastY = y
                if (dx != 0f || dy != 0f) onDelta(dx, dy)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val tracker = tracker
                if (dragging && tracker != null) {
                    tracker.addMovement(rawEvent(event))
                    tracker.computeCurrentVelocity(1000)
                    onStopped(if (vertical) 0f else tracker.xVelocity, tracker.yVelocity)
                }
                tracker?.recycle()
                this.tracker = null
                dragging = false
            }
        }
    }

    private fun rawEvent(event: MotionEvent): MotionEvent {
        val copy = MotionEvent.obtain(event)
        copy.setLocation(event.rawX, event.rawY)
        return copy
    }
}
