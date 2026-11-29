package io.github.xenonclient.liquidglass.shapes

import android.view.View
import io.github.xenonclient.liquidglass.dp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShapeCornerRadiiTest {

    private val ltr = View.LAYOUT_DIRECTION_LTR
    private val rtl = View.LAYOUT_DIRECTION_RTL

    @Test
    fun capsuleUsesHalfOfTheShorterSide() {
        assertArrayEquals(floatArrayOf(50f, 50f, 50f, 50f), Capsule().cornerRadii(200f, 100f, 1f, ltr), 0f)
    }

    @Test
    fun roundedRectangleIsClampedToHalfOfTheShorterSide() {
        assertArrayEquals(floatArrayOf(20f, 20f, 20f, 20f), RoundedRectangle(32.dp).cornerRadii(40f, 40f, 1f, ltr), 0f)
    }

    @Test
    fun rectangleHasNoRadius() {
        assertArrayEquals(floatArrayOf(0f, 0f, 0f, 0f), Rectangle.cornerRadii(40f, 40f, 1f, ltr), 0f)
    }

    @Test
    fun roundedRectangleScalesWithDensity() {
        assertArrayEquals(floatArrayOf(27.5f, 27.5f, 27.5f, 27.5f), RoundedRectangle(10.dp).cornerRadii(200f, 100f, 2.75f, ltr), 0f)
    }

    @Test
    fun unevenRoundedRectangleOrderIsTopLeftTopRightBottomRightBottomLeft() {
        val shape = UnevenRoundedRectangle(topStart = 1.dp, topEnd = 2.dp, bottomEnd = 3.dp, bottomStart = 4.dp)
        assertArrayEquals(floatArrayOf(1f, 2f, 3f, 4f), shape.cornerRadii(100f, 100f, 1f, ltr), 0f)
    }

    @Test
    fun unevenRoundedRectangleSwapsStartAndEndInRtl() {
        val shape = UnevenRoundedRectangle(topStart = 1.dp, topEnd = 2.dp, bottomEnd = 3.dp, bottomStart = 4.dp)
        assertArrayEquals(floatArrayOf(2f, 1f, 4f, 3f), shape.cornerRadii(100f, 100f, 1f, rtl), 0f)
    }

    @Test
    fun unevenRoundedRectangleIsClamped() {
        val shape = UnevenRoundedRectangle(topStart = 100.dp, topEnd = 2.dp, bottomEnd = (-3).dp, bottomStart = 4.dp)
        assertArrayEquals(floatArrayOf(30f, 2f, 0f, 4f), shape.cornerRadii(60f, 100f, 1f, ltr), 0f)
    }

    @Test
    fun pathOnlyShapeHasNoCornerRadii() {
        val shape = object : Shape {
            override fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: android.graphics.Path) = Unit
        }
        assertNull(shape.cornerRadii(10f, 10f, 1f, ltr))
    }
}
