package io.github.xenonclient.liquidglass.catalog.utils

import android.view.Choreographer
import kotlin.math.abs

/**
 * The part of Compose's `Animatable` this app uses. Driven by [Choreographer] frames.
 *
 * Calling [animateTo] while an animation runs stops it and starts from the current value with the
 * current velocity, as Compose does. As in Compose, the first frame of an animation is at play
 * time 0, so values start changing on the second frame.
 */
class Animatable(
    initialValue: Float,
    private val visibilityThreshold: Float = 0.01f,
    private val frameClock: FrameClock = ChoreographerFrameClock
) {

    var value: Float = initialValue
        private set

    var targetValue: Float = initialValue
        private set

    var velocity: Float = 0f
        private set

    val isRunning: Boolean get() = run != null

    /** Called after every change of [value]. */
    var onValueChanged: (() -> Unit)? = null

    private var run: Run? = null
    private val motion = FloatArray(2)

    private abstract inner class Run(
        val onFrame: (() -> Unit)?,
        val onEnd: (() -> Unit)?,
        val initialVelocity: Float = velocity
    ) : (Long) -> Unit {
        var startNanos = -1L
        val initialValue = value

        fun start() {
            frameClock.postFrame(this)
        }

        fun cancel() {
            frameClock.removeFrame(this)
        }

        override fun invoke(frameTimeNanos: Long) {
            if (run !== this) return
            if (startNanos < 0) startNanos = frameTimeNanos
            val finished = step(frameTimeNanos - startNanos)
            onFrame?.invoke()
            onValueChanged?.invoke()
            if (finished) {
                run = null
                onEnd?.invoke()
            } else if (run === this) {
                frameClock.postFrame(this)
            }
        }

        /** Updates value and velocity; returns true when done. */
        abstract fun step(playTimeNanos: Long): Boolean
    }

    /** A spring from the current value; [initialVelocity] defaults to the current velocity. */
    fun animateTo(
        target: Float,
        spec: SpringSpec,
        initialVelocity: Float = velocity,
        onFrame: (() -> Unit)? = null,
        onEnd: (() -> Unit)? = null
    ) {
        run?.cancel()
        targetValue = target
        val newRun = object : Run(onFrame, onEnd, initialVelocity) {
            override fun step(playTimeNanos: Long): Boolean {
                springMotionAt(spec, initialValue, target, initialVelocity, playTimeNanos, motion)
                value = motion[0]
                velocity = motion[1]
                if (abs(value - target) < visibilityThreshold && abs(velocity) < visibilityThreshold * 60f) {
                    value = target
                    velocity = 0f
                    return true
                }
                return false
            }
        }
        run = newRun
        newRun.start()
    }

    /** `tween(durationMillis)` with `FastOutSlowInEasing`. */
    fun animateTo(target: Float, durationMillis: Int, onFrame: (() -> Unit)? = null, onEnd: (() -> Unit)? = null) {
        run?.cancel()
        targetValue = target
        val newRun = object : Run(onFrame, onEnd) {
            override fun step(playTimeNanos: Long): Boolean {
                val duration = durationMillis * 1_000_000L
                val fraction = if (duration == 0L) 1f else (playTimeNanos.toFloat() / duration).coerceAtMost(1f)
                val eased = FastOutSlowInEasing.transform(fraction)
                value = initialValue + (target - initialValue) * eased
                velocity = 0f
                if (playTimeNanos >= duration) {
                    value = target
                    return true
                }
                return false
            }
        }
        run = newRun
        newRun.start()
    }

    fun snapTo(newValue: Float) {
        run?.cancel()
        run = null
        value = newValue
        targetValue = newValue
        velocity = 0f
        onValueChanged?.invoke()
    }

    fun stop() {
        run?.cancel()
        run = null
        velocity = 0f
    }
}

/** Where animation frames come from. [ChoreographerFrameClock] in the app; a manual clock in tests. */
interface FrameClock {
    fun postFrame(callback: (frameTimeNanos: Long) -> Unit)
    fun removeFrame(callback: (frameTimeNanos: Long) -> Unit)
}

object ChoreographerFrameClock : FrameClock {

    private val callbacks = HashMap<(Long) -> Unit, Choreographer.FrameCallback>()

    override fun postFrame(callback: (frameTimeNanos: Long) -> Unit) {
        val frameCallback = Choreographer.FrameCallback { time ->
            callbacks.remove(callback)
            callback(time)
        }
        callbacks[callback] = frameCallback
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun removeFrame(callback: (frameTimeNanos: Long) -> Unit) {
        callbacks.remove(callback)?.let { Choreographer.getInstance().removeFrameCallback(it) }
    }
}
