package io.github.xenonclient.liquidglass.catalog.utils

import android.view.View
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * The original `utils/DampedDragAnimation.kt`, driven by [FrameClock] frames instead of coroutines.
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
    private val onUpdate: () -> Unit,
    private val frameClock: FrameClock = ChoreographerFrameClock
) {

    private val valueStiffness = 1000f
    private val valueAnimationSpec = SpringSpec(1f, valueStiffness, visibilityThreshold)
    private val velocityAnimationSpec = SpringSpec(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = SpringSpec(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = SpringSpec(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = SpringSpec(0.7f, 250f, 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold, frameClock)
    private val velocityAnimation = Animatable(0f, 5f, frameClock)
    private val pressProgressAnimation = Animatable(0f, 0.001f, frameClock)
    private val scaleXAnimation = Animatable(initialScale, 0.001f, frameClock)
    private val scaleYAnimation = Animatable(initialScale, 0.001f, frameClock)

    private val velocityTracker = VelocityTracker1D()

    /** The frame callback that follows [targetValue]; null while nothing is being tracked. */
    private var tracking: ((Long) -> Unit)? = null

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
    var targetValue: Float = initialValue
        private set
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
        frameClock.postFrame(object : (Long) -> Unit {
            var first = true
            override fun invoke(frameTimeNanos: Long) {
                if (first) {
                    first = false
                    if (value == targetValue) {
                        finishRelease()
                        return
                    }
                }
                val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                if (abs(valueAnimation.value - targetValue) < threshold) {
                    finishRelease()
                } else {
                    frameClock.postFrame(this)
                }
            }
        })
    }

    private fun finishRelease() {
        pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec)
        scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec)
        scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec)
    }

    /**
     * Moves [targetValue] and lets [value] follow it with a critically damped spring.
     *
     * Pointer events arrive at least once per frame. The target is therefore stored synchronously,
     * so that deltas accumulated on [targetValue] are never lost, and a single frame loop follows
     * it: restarting an animation on every event would keep it at play time 0, and the value would
     * not advance while the pointer moves.
     */
    fun updateValue(value: Float) {
        targetValue = value.coerceIn(valueRange)
        if (tracking != null) return

        val angularFrequency = sqrt(valueStiffness)
        val callback = object : (Long) -> Unit {
            var valueVelocity = valueAnimation.velocity
            var lastFrameNanos = -1L

            override fun invoke(frameNanos: Long) {
                if (tracking !== this) return
                if (lastFrameNanos < 0) {
                    lastFrameNanos = frameNanos
                    frameClock.postFrame(this)
                    return
                }
                val dt = (frameNanos - lastFrameNanos) / 1_000_000_000f
                lastFrameNanos = frameNanos

                val target = targetValue
                val displacement = valueAnimation.value - target
                val decay = exp(-angularFrequency * dt)
                val coefficient = valueVelocity + angularFrequency * displacement
                val newDisplacement = (displacement + coefficient * dt) * decay
                valueVelocity = (valueVelocity - coefficient * angularFrequency * dt) * decay

                val isSettled =
                    abs(newDisplacement) < visibilityThreshold &&
                            abs(valueVelocity) < visibilityThreshold * angularFrequency
                valueAnimation.snapTo(if (isSettled) target else target + newDisplacement)
                updateVelocity()
                if (tracking !== this) return
                if (isSettled && target == targetValue) {
                    tracking = null
                } else {
                    frameClock.postFrame(this)
                }
            }
        }
        tracking = callback
        frameClock.postFrame(callback)
    }

    private fun stopTracking() {
        tracking?.let { frameClock.removeFrame(it) }
        tracking = null
    }

    fun animateToValue(value: Float) {
        val targetValue = value.coerceIn(valueRange)
        this.targetValue = targetValue
        stopTracking()
        press()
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
