package io.github.xenonclient.liquidglass.golden

import android.graphics.Path
import android.graphics.PathMeasure
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.Rectangle
import io.github.xenonclient.liquidglass.shapes.RoundedCornerStyle
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle
import io.github.xenonclient.liquidglass.shapes.Shape
import io.github.xenonclient.liquidglass.shapes.UnevenRoundedRectangle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.hypot

/**
 * S01: the outline of each shape against the original's (`com.kyant.shapes` 1.2.1
 * `createOutline`), sampled at 256 points along the path. The original's samples were written to
 * `assets/frozen/S01-compose-outlines.txt` by :parity before it was removed. The largest distance
 * must be at most 0.01 px, and the path lengths must agree within 0.01 px.
 */
@RunWith(AndroidJUnit4::class)
class ShapeOutlineTest {

    private val density = 2.75f

    private val shapes: Map<String, Shape> = mapOf(
        "Rectangle" to Rectangle,
        "Capsule" to Capsule(),
        "Capsule(Circular)" to Capsule(RoundedCornerStyle.Circular),
        "RoundedRectangle(32, Continuous)" to RoundedRectangle(32.dp),
        "RoundedRectangle(32, Circular)" to RoundedRectangle(32.dp, RoundedCornerStyle.Circular),
        "UnevenRoundedRectangle(8, 24, 48, 16)" to UnevenRoundedRectangle(8.dp, 24.dp, 48.dp, 16.dp),
        "UnevenRoundedRectangle(8, 24, 48, 16, Circular)" to
            UnevenRoundedRectangle(8.dp, 24.dp, 48.dp, 16.dp, RoundedCornerStyle.Circular)
    )

    private fun samples(path: Path, count: Int): FloatArray {
        val measure = PathMeasure(path, false)
        val length = measure.length
        assertTrue("empty path", length > 0f)
        assertTrue("more than one contour", !measure.nextContour())
        val measureAgain = PathMeasure(path, false)
        val out = FloatArray(count * 2)
        val position = FloatArray(2)
        for (i in 0 until count) {
            measureAgain.getPosTan(length * i / count, position, null)
            out[i * 2] = position[0]
            out[i * 2 + 1] = position[1]
        }
        return out
    }

    @Test
    fun outlinesMatchTheOriginal() {
        val lines = InstrumentationRegistry.getInstrumentation().context.assets
            .open("frozen/S01-compose-outlines.txt").bufferedReader().readLines().filter { it.isNotBlank() }
        assertEquals("cases", shapes.size * 3 * 2, lines.size)
        val report = StringBuilder()
        var worst = 0.0
        for (line in lines) {
            val (name, w, h, rtl, length, points) = line.split(';')
            val shape = checkNotNull(shapes[name]) { "unknown shape $name" }
            val expected = points.split(',').map { it.toFloat() }.toFloatArray()
            val path = Path().also {
                shape.buildPath(
                    w.toFloat(), h.toFloat(), density,
                    if (rtl.toBoolean()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR,
                    it
                )
            }
            assertEquals("$name ${w}x$h length", length.toFloat(), PathMeasure(path, false).length, 0.01f)
            val actual = samples(path, expected.size / 2)
            var max = 0.0
            for (i in 0 until expected.size / 2) {
                max = maxOf(
                    max,
                    hypot((expected[i * 2] - actual[i * 2]).toDouble(), (expected[i * 2 + 1] - actual[i * 2 + 1]).toDouble())
                )
            }
            worst = maxOf(worst, max)
            report.append("S01 $name $w x $h rtl=$rtl max=$max\n")
            assertTrue("$name ${w}x$h rtl=$rtl max distance $max", max <= 0.01)
        }
        report.append("S01 worst=$worst\n")
        GoldenReport.writeText("S01.txt", report.toString())
    }
}

private operator fun <T> List<T>.component6(): T = get(5)
