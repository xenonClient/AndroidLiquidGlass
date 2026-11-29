package io.github.xenonclient.liquidglass.catalog.utils

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** G01, G02: the transform gesture computation against hand-made pointer paths. */
class TransformGestureTest {

    // 8 dp at density 2.75, the slop of the verification device.
    private val touchSlop = 22f

    private class Totals {
        var rotation = 0f
        var zoom = 1f
        var pan = 0f
    }

    private fun run(steps: List<FloatArray>): Totals {
        val totals = Totals()
        val calculator = TransformGestureCalculator(touchSlop) { _, _, panX, panY, zoom, rotation ->
            totals.rotation += rotation
            totals.zoom *= zoom
            totals.pan += abs(panX) + abs(panY)
        }
        for (i in 1 until steps.size) calculator.onEvent(steps[i - 1], steps[i])
        return totals
    }

    private fun twoPoints(cx: Float, cy: Float, radius: Float, angleDegrees: Float): FloatArray {
        val a = angleDegrees * PI.toFloat() / 180f
        return floatArrayOf(
            cx + radius * cos(a), cy + radius * sin(a),
            cx - radius * cos(a), cy - radius * sin(a)
        )
    }

    @Test
    fun g01RotationIsInDegrees() {
        val steps = (0..90).map { twoPoints(500f, 500f, 300f, it.toFloat()) }
        val totals = run(steps)
        println("G01 rotation ${totals.rotation} zoom ${totals.zoom}")
        assertTrue("G01 rotation ${totals.rotation}", totals.rotation in 80f..90f)
        assertTrue("G01 zoom ${totals.zoom}", totals.zoom in 0.95f..1.05f)
    }

    @Test
    fun g02SpreadingDoublesTheZoom() {
        val steps = (0..100).map { twoPoints(540f, 1200f, 300f * (1f + it / 100f), 20f) }
        val totals = run(steps)
        println("G02 zoom ${totals.zoom} rotation ${totals.rotation}")
        assertTrue("G02 zoom ${totals.zoom}", totals.zoom in 1.8f..2.0f)
        assertTrue("G02 rotation ${totals.rotation}", abs(totals.rotation) <= 2f)
    }
}
