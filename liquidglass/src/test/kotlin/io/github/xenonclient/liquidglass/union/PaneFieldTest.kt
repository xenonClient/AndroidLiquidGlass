package io.github.xenonclient.liquidglass.union

import io.github.xenonclient.liquidglass.internal.PaneField
import io.github.xenonclient.liquidglass.shapes.GlassPane
import io.github.xenonclient.liquidglass.shapes.GlassUnion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

class PaneFieldTest {

    private fun circle(x: Float, y: Float, radius: Float, tint: Int = 0) =
        GlassPane(x - radius, y - radius, x + radius, y + radius, radius, tint)

    /** Two circles of radius 22 on y = 50, [gap] apart. */
    private fun pair(gap: Float, spacing: Float) =
        PaneField(listOf(circle(50f, 50f, 22f), circle(94f + gap, 50f, 22f)), spacing)

    private fun PaneField.forEachPoint(block: (x: Float, y: Float) -> Unit) {
        var y = 0.5f
        while (y < 110f) {
            var x = 0.5f
            while (x < 200f) {
                block(x, y)
                x += 1f
            }
            y += 1f
        }
    }

    @Test
    fun onePaneIsItsRoundedRectangle() {
        val field = PaneField(listOf(GlassPane(10f, 20f, 110f, 80f, 24f)), 6f)
        assertEquals(-30f, field.distance(60f, 50f), 1e-4f)
        assertEquals(0f, field.distance(10f, 50f), 1e-4f)
        assertEquals(5f, field.distance(60f, 15f), 1e-4f)
        // The corner's circle is centered at (34, 44).
        assertEquals(hypot(24f, 24f) - 24f, field.distance(10f, 20f), 1e-4f)
    }

    @Test
    fun panesFurtherApartThanSpacingAreUntouched() {
        val field = pair(gap = 8f, spacing = 6f)
        assertEquals(0f, field.maxBlend, 0f)
        field.forEachPoint { x, y ->
            assertEquals(minOf(field.paneDistance(0, x, y), field.paneDistance(1, x, y)), field.distance(x, y), 0f)
        }
    }

    /** At the very distance where the blend sets in it has no effect yet, so nothing jumps. */
    @Test
    fun theGlassIsUnchangedWhenTheGapReachesSpacing() {
        val field = pair(gap = 5.999f, spacing = 6f)
        assertTrue(field.maxBlend > 0f)
        field.forEachPoint { x, y ->
            val plain = minOf(field.paneDistance(0, x, y), field.paneDistance(1, x, y))
            if (plain <= 0f) assertEquals(plain, field.distance(x, y), 1e-3f)
            if (plain > 0.01f) assertTrue("($x, $y)", field.distance(x, y) > 0f)
        }
    }

    @Test
    fun aNeckJoinsPanesThatAreNear() {
        assertTrue(pair(gap = 3f, spacing = 6f).distance(73.5f, 50f) < 0f)
        // Two thirds of the spacing.
        assertTrue(pair(gap = 3.9f, spacing = 6f).distance(73.95f, 50f) < 0f)
        assertTrue(pair(gap = 4.1f, spacing = 6f).distance(74.05f, 50f) > 0f)
    }

    @Test
    fun panesThatTouchLeaveNoGap() {
        val field = pair(gap = 0f, spacing = 6f)
        for (x in 50..94) assertTrue("x=$x", field.distance(x.toFloat(), 50f) < 0f)
        // The neck is thicker than the point where the circles meet.
        assertTrue(field.distance(72f, 53f) < 0f)
    }

    @Test
    fun aPaneInsideAnotherAddsNothing() {
        val capsule = GlassPane(20f, 28f, 160f, 72f, 22f)
        val alone = PaneField(listOf(capsule), 6f)
        // At its end, as a pane rests before it pulls out: the two share a half circle.
        for (inside in listOf(circle(138f, 50f, 22f), circle(100f, 50f, 10f), capsule)) {
            for (field in listOf(PaneField(listOf(capsule, inside), 6f), PaneField(listOf(inside, capsule), 6f))) {
                field.forEachPoint { x, y -> assertEquals(alone.distance(x, y), field.distance(x, y), 2e-3f) }
            }
        }
    }

    @Test
    fun aPanePullsOutOfAnotherWithoutAJump() {
        val capsule = GlassPane(20f, 28f, 160f, 72f, 22f)
        var previous = PaneField(listOf(capsule, circle(138f, 50f, 22f)), 6f)
        for (step in 1..120) {
            val next = PaneField(listOf(capsule, circle(138f + step * 0.5f, 50f, 22f)), 6f)
            next.forEachPoint { x, y ->
                val now = next.distance(x, y)
                val before = previous.distance(x, y)
                // Only what is glass counts; outside, the blend may set in at once.
                if (minOf(now, before) <= 0f) {
                    // The pane itself moves half a pixel.
                    assertTrue("step $step ($x, $y): $before to $now", abs(now - before) <= 0.75f)
                }
            }
            previous = next
        }
    }

    @Test
    fun weightsAddUpToOneAndAreThePanesOwnAwayFromTheNeck() {
        val field = PaneField(listOf(circle(40f, 50f, 22f), circle(87f, 50f, 22f), circle(134f, 50f, 22f)), 6f)
        val weights = FloatArray(8)
        field.forEachPoint { x, y ->
            field.weights(x, y, weights)
            assertEquals(1f, weights[0] + weights[1] + weights[2], 1e-5f)
        }
        field.weights(30f, 50f, weights)
        assertEquals(1f, weights[0], 0f)
        field.weights(87f, 50f, weights)
        assertEquals(1f, weights[1], 0f)
        field.weights(63.5f, 50f, weights)
        assertEquals(0.5f, weights[0], 1e-3f)
        assertEquals(0.5f, weights[1], 1e-3f)
    }

    /** The refraction band is as wide as in a single pane only if the distance keeps its slope. */
    @Test
    fun gradientMatchesTheDistance() {
        val field = PaneField(listOf(circle(50f, 50f, 22f), GlassPane(75f, 20f, 180f, 80f, 16f)), 12f)
        val sample = FloatArray(3)
        val h = 0.02f
        field.forEachPoint { x, y ->
            field.distanceAndGradient(x, y, sample)
            assertEquals(field.distance(x, y), sample[0], 0f)
            // The middle line of a pane has no gradient; skip the points next to it.
            if (sample[0] > -14f) {
                val dx = (field.distance(x + h, y) - field.distance(x - h, y)) / (2 * h)
                val dy = (field.distance(x, y + h) - field.distance(x, y - h)) / (2 * h)
                assertEquals("dx at ($x, $y)", dx, sample[1], 0.03f)
                assertEquals("dy at ($x, $y)", dy, sample[2], 0.03f)
            }
        }
    }

    @Test
    fun emptyPanesAreLeftOut() {
        val field = PaneField(listOf(GlassPane(0f, 0f, 0f, 20f, 4f), circle(50f, 50f, 22f), GlassPane(30f, 0f, 10f, 20f, 4f)), 6f)
        assertEquals(1, field.count)
        assertEquals(-22f, field.distance(50f, 50f), 1e-4f)
        assertTrue(PaneField(emptyList(), 6f).distance(0f, 0f) > 1000f)
    }

    @Test
    fun cornerRadiusIsAtMostHalfTheShorterSide() {
        val field = PaneField(listOf(GlassPane(0f, 0f, 100f, 40f, 999f)), 6f)
        assertEquals(20f, field.corners[0], 0f)
    }

    @Test
    fun gapAndProtrusionOfRoundedRectangles() {
        val field = pair(gap = 3f, spacing = 6f)
        assertEquals(3f, field.gap(0, 1), 1e-4f)
        assertEquals(47f, field.protrusion(1, 0), 1e-4f)
        val inside = PaneField(listOf(GlassPane(0f, 0f, 100f, 60f, 20f), circle(50f, 30f, 10f)), 6f)
        assertTrue(inside.protrusion(1, 0) < 0f)
        assertTrue(inside.protrusion(0, 1) > 0f)
        assertFalse(inside.isJoined(0, 1))
    }

    @Test
    fun equalValuesAreEqualShapes() {
        fun union(x: Float, tint: Int = 0) = GlassUnion(listOf(circle(x, 50f, 22f, tint)), 6f)
        assertEquals(union(50f), union(50f))
        assertEquals(union(50f).hashCode(), union(50f).hashCode())
        assertNotEquals(union(50f), union(51f))
        assertNotEquals(union(50f), union(50f, tint = -1))
        assertNotEquals(union(50f), GlassUnion(listOf(circle(50f, 50f, 22f)), 7f))
        assertTrue(union(50f).field.hasSameOutline(union(50f, tint = -1).field))
        assertFalse(union(50f).field.hasSameOutline(union(51f).field))
    }

    @Test
    fun theListIsCopied() {
        val panes = mutableListOf(circle(50f, 50f, 22f))
        val union = GlassUnion(panes, 6f)
        panes.clear()
        assertEquals(1, union.panes.size)
    }

    @Test
    fun tooManyPanesAreRejected() {
        val panes = List(GlassUnion.MAX_PANES) { circle(it * 50f, 50f, 22f) }
        assertEquals(GlassUnion.MAX_PANES, GlassUnion(panes, 6f).field.count)
        assertThrows(IllegalArgumentException::class.java) { GlassUnion(panes + circle(0f, 0f, 1f), 6f) }
        assertThrows(IllegalArgumentException::class.java) { GlassUnion(panes, -1f) }
    }

    @Test
    fun aUnionHasNoCornerRadii() {
        assertEquals(null, GlassUnion(listOf(circle(50f, 50f, 22f)), 6f).cornerRadii(max(100f, 1f), 100f, 1f, 0))
    }
}
