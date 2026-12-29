package io.github.xenonclient.liquidglass.union

import io.github.xenonclient.liquidglass.internal.OutlineSink
import io.github.xenonclient.liquidglass.internal.PaneField
import io.github.xenonclient.liquidglass.internal.traceOutline
import io.github.xenonclient.liquidglass.shapes.GlassPane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.geom.Area
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The outline has to lie where the shaders see the edge: within a fraction of a pixel everywhere. */
class UnionOutlineTest {

    private class Recorder : OutlineSink {
        val path = Path2D.Float(Path2D.WIND_NON_ZERO)
        var roundedRectangles = 0
        var contours = 0
        var segments = 0

        override fun roundedRectangle(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
            roundedRectangles++
            path.append(
                RoundRectangle2D.Float(left, top, right - left, bottom - top, radius * 2f, radius * 2f), false
            )
        }

        override fun moveTo(x: Float, y: Float) {
            contours++
            path.moveTo(x, y)
        }

        override fun lineTo(x: Float, y: Float) {
            segments++
            path.lineTo(x, y)
        }

        override fun quadTo(controlX: Float, controlY: Float, x: Float, y: Float) {
            segments++
            path.quadTo(controlX, controlY, x, y)
        }

        override fun close() = path.closePath()
    }

    private fun circle(x: Float, y: Float, radius: Float) = GlassPane(x - radius, y - radius, x + radius, y + radius, radius)

    private fun trace(field: PaneField, merge: Boolean = true) = Recorder().also { traceOutline(field, merge, it) }

    /** Fills the path and the distance function over the panes and compares them away from the edge. */
    private fun assertMatchesField(label: String, field: PaneField, recorder: Recorder, tolerance: Float = 0.2f, step: Float = 1.9f) {
        val sample = FloatArray(3)
        val bounds = recorder.path.bounds2D
        var y = bounds.minY.toFloat() - 6f
        while (y < bounds.maxY + 6f) {
            var x = bounds.minX.toFloat() - 6f
            while (x < bounds.maxX + 6f) {
                field.distanceAndGradient(x, y, sample)
                val slope = maxOf(kotlin.math.hypot(sample[1], sample[2]), 0.1f)
                if (kotlin.math.abs(sample[0]) / slope > tolerance) {
                    assertEquals("$label at ($x, $y), distance ${sample[0]}", sample[0] < 0f, recorder.path.contains(x.toDouble(), y.toDouble()))
                }
                x += step
            }
            y += step
        }
    }

    /** The input row of a chat at density 3: a circle, a capsule, a circle. */
    private fun inputRow(leftGap: Float, rightGap: Float) = listOf(
        circle(66f, 78f, 66f),
        GlassPane(132f + leftGap, 12f, 882f, 144f, 66f),
        circle(882f + rightGap + 66f, 78f, 66f)
    )

    @Test
    fun panesApartKeepTheirRoundedRectangles() {
        val recorder = trace(PaneField(inputRow(24f, 24f), 18f))
        assertEquals(3, recorder.roundedRectangles)
        assertEquals(0, recorder.contours)
    }

    @Test
    fun noPanesDrawNothing() {
        val recorder = trace(PaneField(emptyList(), 18f))
        assertEquals(0, recorder.roundedRectangles + recorder.contours)
    }

    @Test
    fun onlyThePanesThatMergeAreTraced() {
        val field = PaneField(inputRow(9f, 24f), 18f)
        val recorder = trace(field)
        assertEquals(1, recorder.roundedRectangles)
        assertEquals(1, recorder.contours)
        assertTrue("${recorder.segments} segments", recorder.segments < 120)
        assertMatchesField("row", field, recorder)
    }

    @Test
    fun theOutlineFollowsTheDistanceAtEveryGap() {
        var gap = 17.9f
        while (gap > -131f) {
            val field = PaneField(inputRow(gap, gap), 18f)
            val recorder = trace(field)
            assertEquals("gap $gap is traced", 0, recorder.roundedRectangles)
            // Apart until the necks form at two thirds of the spacing, then one body.
            if (gap > 12.1f) assertEquals("gap $gap", 3, recorder.contours)
            if (gap < 11.9f) assertEquals("gap $gap", 1, recorder.contours)
            assertMatchesField("gap $gap", field, recorder)
            gap -= 3.3f
        }
    }

    @Test
    fun aPaneInsideAnotherHasNoOutline() {
        val capsule = GlassPane(100f, 12f, 600f, 144f, 66f)
        for (panes in listOf(listOf(capsule, circle(534f, 78f, 66f)), listOf(circle(300f, 78f, 20f), capsule), listOf(capsule, capsule))) {
            val recorder = trace(PaneField(panes, 18f))
            assertEquals(1, recorder.roundedRectangles)
            assertEquals(0, recorder.contours)
        }
    }

    @Test
    fun aPaneThatPullsOutIsTraced() {
        val capsule = GlassPane(100f, 12f, 600f, 144f, 66f)
        for (out in listOf(0.5f, 2f, 10f, 40f, 90f, 131f)) {
            val field = PaneField(listOf(capsule, circle(534f + out, 78f, 66f)), 18f)
            val recorder = trace(field)
            assertEquals("out $out", 1, recorder.contours)
            assertMatchesField("out $out", field, recorder)
        }
    }

    @Test
    fun aRingOfPanesKeepsItsHole() {
        val ring = List(6) {
            val angle = it * PI / 3
            circle(300f + (104f * cos(angle)).toFloat(), 300f + (104f * sin(angle)).toFloat(), 50f)
        }
        val field = PaneField(ring, 18f)
        val recorder = trace(field)
        assertEquals("an outer edge and the hole", 2, recorder.contours)
        assertTrue(!recorder.path.contains(300.0, 300.0))
        assertMatchesField("ring", field, recorder)
    }

    @Test
    fun overlappingPanesWithoutSpacingHaveOneOutline() {
        val field = PaneField(listOf(GlassPane(0f, 0f, 200f, 100f, 20f), GlassPane(150f, 40f, 300f, 160f, 30f)), 0f)
        val recorder = trace(field)
        assertEquals(1, recorder.contours)
        assertMatchesField("no spacing", field, recorder, tolerance = 0.5f)
    }

    @Test
    fun squareCornersAreTraced() {
        val field = PaneField(listOf(GlassPane(0f, 0f, 200f, 100f, 0f), GlassPane(208f, 0f, 300f, 100f, 0f)), 18f)
        val recorder = trace(field)
        assertEquals(1, recorder.contours)
        assertMatchesField("square", field, recorder, tolerance = 0.5f)
    }

    @Test
    fun withoutMergingEveryPaneIsDrawn() {
        val recorder = trace(PaneField(inputRow(3f, -20f), 18f), merge = false)
        assertEquals(3, recorder.roundedRectangles)
        assertEquals(0, recorder.contours)
    }

    /** Random layouts: whatever the panes do, the path is complete and where the distance is zero. */
    @Test
    fun randomLayoutsAreTracedCompletely() {
        val random = java.util.Random(6)
        repeat(300) { round ->
            val panes = List(2 + random.nextInt(4)) {
                val width = 30f + random.nextFloat() * 200f
                val height = 30f + random.nextFloat() * 120f
                val left = random.nextFloat() * 400f
                val top = random.nextFloat() * 300f
                GlassPane(left, top, left + width, top + height, 4f + random.nextFloat() * 70f)
            }
            val field = PaneField(panes, 6f + random.nextFloat() * 30f)
            val recorder = trace(field)
            assertTrue("round $round: no outline", !Area(recorder.path).isEmpty)
            assertMatchesField("round $round", field, recorder, tolerance = 0.5f, step = 4.3f)
        }
    }

    /** Runs every frame while a pane moves. A generous limit; the measured time is in the report. */
    @Test
    fun tracingIsFast() {
        val fields = List(50) { PaneField(inputRow(12f - it, 11f - it), 18f) }
        repeat(20) { for (field in fields) trace(field) }
        val start = System.nanoTime()
        for (field in fields) trace(field)
        val micros = (System.nanoTime() - start) / 1000.0 / fields.size
        println("traceOutline: %.0f us, segments %s".format(micros, List(5) { trace(fields[it * 10]).segments }))
        assertTrue("$micros us", micros < 2000)
    }
}
