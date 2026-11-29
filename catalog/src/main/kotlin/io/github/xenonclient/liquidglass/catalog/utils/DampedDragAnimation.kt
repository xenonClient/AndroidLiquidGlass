package io.github.xenonclient.liquidglass.catalog.utils

import android.view.Choreographer
import android.view.View
import kotlin.math.abs

/**
 * The original `utils/DampedDragAnimation.kt`, driven by [Choreographer] instead of coroutines.
 * Every value change calls [onUpdate] once; the owner applies it to its views there.
 */
class DampedDragAnimation(
    val initialValue: Float,
    val valueRange: ClosedFloatingPointRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float,
    val onDragStarted: DampedDragAnimation.(x: Float, y: Float) -> Unit,
    val onDragStopped: DampedDragAnimation.() -> Unit,
    val onDrag: DampedDragAnimation.(width: Int, height: Int, dx: Float, dy: Float) -> Unit,
    private val onUpdate: () -> Unit
) {

    private val valueAnimationSpec = SpringSpec(1f, 1000f, visibilityThreshold)
    private val velocityAnimationSpec = SpringSpec(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = SpringSpec(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = SpringSpec(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = SpringSpec(0.7f, 250f, 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private val velocityTracker = VelocityTracker1D()


    init {
        val changed = { onUpdate() }
        valueAnimation.onValueChanged = changed
        velocityAnimation.onValueChanged = changed
        pressProgressAnimation.onValueChanged = changed
        scaleXAnimation.onValueChanged = changed
        scaleYAnimation.onValueChanged = changed
    }

    val value: Float get() = valueAnimation.value
    val progress: Float get() = (value - valueRange.start) / (valueRange.endInclusive - valueRange.start)
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    /** The original's `modifier`: drag handling on [view], in the parent's coordinates. */
    fun attachTo(view: View) {
        val inspector = DragGestureInspector(
            inParentSpace = true,
            onDragStart = { x, y ->
                onDragStarted(x, y)
                press()
            },
            onDragEnd = { _, _ ->
                onDragStopped()
                release()
            },
            onDragCancel = {
                onDragStopped()
                release()
            },
            onDrag = { _, _, dx, dy -> onDrag(view.width, view.height, dx, dy) }
        )
        view.addTouchHandler { v, event -> inspector.onTouchEvent(v, event) }
    }

    fun press() {
        velocityTracker.resetTracking()
        pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec)
        scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec)
        scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec)
    }

    // As in the original, a release launched earlier is not cancelled by a later press: it was
    // launched in the animation scope, outside the MutatorMutex.
    fun release() {
        // awaitFrame(), then wait until the value is within 2.5% of the range from its target.
        Choreographer.getInstance().postFrameCallback(object : Choreographer.FrameCallback {
            var first = true
            override fun doFrame(frameTimeNanos: Long) {
                if (first) {
                    first = false
                    if (value == targetValue) {
                        finishRelease()
                        return
                    }
                }
                val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                if (abs(valueAnimation.value - valueAnimation.targetValue) < threshold) {
                    finishRelease()
                } else {
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
        })
    }

    private fun finishRelease() {
        pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec)
        scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec)
        scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec)
    }

    fun updateValue(value: Float) {
        val targetValue = value.coerceIn(valueRange)
        valueAnimation.animateTo(targetValue, valueAnimationSpec, onFrame = { updateVelocity() })
    }

    fun animateToValue(value: Float) {
        press()
        val targetValue = value.coerceIn(valueRange)
        valueAnimation.animateTo(targetValue, valueAnimationSpec)
        if (velocity != 0f) {
            velocityAnimation.animateTo(0f, velocityAnimationSpec)
        }
        release()
    }

    private fun updateVelocity() {
        velocityTracker.addDataPoint(System.currentTimeMillis(), value)
        val targetVelocity = velocityTracker.calculateVelocity() / (valueRange.endInclusive - valueRange.start)
        velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec)
    }
}
