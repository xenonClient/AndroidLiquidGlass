package io.github.xenonclient.liquidglass.catalog.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * D01..D03: [DampedDragAnimation] keeps following its target while pointer events arrive every
 * frame. The trajectory of D01 goes to `catalog/build/reports/spring/` as CSV.
 */
class DampedDragAnimationTest {

    private val reportDir = File(System.getProperty("user.dir"), "build/reports/spring").apply { mkdirs() }

    private fun animation(clock: ManualClock) = DampedDragAnimation(
        initialValue = 0f,
        valueRange = 0f..1f,
        visibilityThreshold = 0.001f,
        initialScale = 1f,
        pressedScale = 1.5f,
        onDragStarted = { _, _ -> },
        onDragStopped = {},
        onDrag = { _, _, _, _ -> },
        onUpdate = {},
        frameClock = clock
    )

    /** One pointer event per 8 ms frame, moving the target from 0 to 1 in 400 ms. */
    @Test
    fun d01ValueAdvancesWhileTheTargetKeepsMoving() {
        val clock = ManualClock()
        val animation = animation(clock)
        val csv = StringBuilder("time_ms,target,value\n")
        var valueAtHalf = 0f
        for (frame in 1..50) {
            animation.updateValue(frame / 50f)
            clock.advance(8)
            csv.append("${frame * 8},${animation.targetValue},${animation.value}\n")
            if (frame == 25) valueAtHalf = animation.value
        }
        File(reportDir, "drag-tracking.csv").writeText(csv.toString())
        println("D01 value at 200 ms $valueAtHalf, at 400 ms ${animation.value}")

        // A critically damped spring with stiffness 1000 trails a ramp of 2.5/s by about 0.16.
        assertTrue("D01 stalled at $valueAtHalf while the target was 0.5", valueAtHalf > 0.25f)
        assertTrue("D01 trails by ${1f - animation.value} at the end", 1f - animation.value < 0.2f)

        repeat(200) { clock.advance(8) }
        assertEquals("D01 settles on the target", 1f, animation.value, 1e-6f)
    }

    /** Ten events between two frames: every delta counts. */
    @Test
    fun d02NoDeltaIsLostWhenEventsOutpaceFrames() {
        val clock = ManualClock()
        val animation = animation(clock)
        repeat(10) { animation.updateValue(animation.targetValue + 0.01f) }
        assertEquals("D02 target", 0.1f, animation.targetValue, 1e-6f)

        repeat(200) { clock.advance(8) }
        assertEquals("D02 value", 0.1f, animation.value, 1e-6f)

        val settled = animation.value
        repeat(10) { clock.advance(8) }
        assertEquals("D02 keeps still once settled", settled, animation.value, 0f)
    }

    /** `animateToValue` takes over from the tracking loop instead of fighting it. */
    @Test
    fun d03AnimateToValueTakesOverFromTracking() {
        val clock = ManualClock()
        val animation = animation(clock)
        animation.updateValue(0.5f)
        repeat(5) { clock.advance(8) }
        val before = animation.value
        assertTrue("D03 not tracking yet: $before", before > 0f && before < 0.5f)

        animation.animateToValue(1f)
        assertEquals("D03 target", 1f, animation.targetValue, 0f)
        var previous = animation.value
        repeat(300) {
            clock.advance(8)
            assertTrue("D03 moved back from $previous to ${animation.value}", animation.value >= previous - 1e-4f)
            previous = animation.value
        }
        assertTrue("D03 ended at ${animation.value}", abs(animation.value - 1f) < 1e-3f)
    }
}
