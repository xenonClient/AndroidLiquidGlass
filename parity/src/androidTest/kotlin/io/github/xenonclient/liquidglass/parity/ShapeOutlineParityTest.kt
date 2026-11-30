package io.github.xenonclient.liquidglass.parity

import android.graphics.Path
import android.graphics.PathMeasure
import android.view.View
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.xenonclient.liquidglass.dp as viewDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.hypot
import androidx.compose.ui.graphics.Path as ComposePath
import com.kyant.shapes.Capsule as ComposeCapsule
import com.kyant.shapes.Rectangle as ComposeRectangle
import com.kyant.shapes.RoundedCornerStyle as ComposeStyle
import com.kyant.shapes.RoundedRectangle as ComposeRoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle as ComposeUneven
import io.github.xenonclient.liquidglass.shapes.Capsule as ViewCapsule
import io.github.xenonclient.liquidglass.shapes.Rectangle as ViewRectangle
import io.github.xenonclient.liquidglass.shapes.RoundedCornerStyle as ViewStyle
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle as ViewRoundedRectangle
import io.github.xenonclient.liquidglass.shapes.Shape as ViewShape
import io.github.xenonclient.liquidglass.shapes.UnevenRoundedRectangle as ViewUneven

/**
 * S01: the outline of each shape, from the original `createOutline` and from `buildPath`,
 * sampled at 256 points along the path. The largest distance must be at most 0.01 px.
 */
@RunWith(AndroidJUnit4::class)
class ShapeOutlineParityTest {

    private val density = 2.75f
    private val sizes = listOf(800f to 360f, 300f to 300f, 117f to 513f)

    private class Pair2(val name: String, val compose: androidx.compose.ui.graphics.Shape, val view: ViewShape)

    private val shapes = listOf(
        Pair2("Rectangle", ComposeRectangle, ViewRectangle),
        Pair2("Capsule", ComposeCapsule(), ViewCapsule()),
        Pair2("Capsule(Circular)", ComposeCapsule(ComposeStyle.Circular), ViewCapsule(ViewStyle.Circular)),
        Pair2("RoundedRectangle(32, Continuous)", ComposeRoundedRectangle(32.dp), ViewRoundedRectangle(32.viewDp)),
        Pair2(
            "RoundedRectangle(32, Circular)",
            ComposeRoundedRectangle(32.dp, ComposeStyle.Circular),
            ViewRoundedRectangle(32.viewDp, ViewStyle.Circular)
        ),
        Pair2(
            "UnevenRoundedRectangle(8, 24, 48, 16)",
            ComposeUneven(8.dp, 24.dp, 48.dp, 16.dp),
            ViewUneven(8.viewDp, 24.viewDp, 48.viewDp, 16.viewDp)
        ),
        Pair2(
            "UnevenRoundedRectangle(8, 24, 48, 16, Circular)",
            ComposeUneven(8.dp, 24.dp, 48.dp, 16.dp, ComposeStyle.Circular),
            ViewUneven(8.viewDp, 24.viewDp, 48.viewDp, 16.viewDp, ViewStyle.Circular)
        )
    )

    private fun samples(path: Path, count: Int = 256): FloatArray {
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
        val report = StringBuilder()
        // The original's samples, frozen for :liquidglass's ShapeOutlineTest (Prompts/50 §1.6).
        // One line per case: name;width;height;rtl;length;x0,y0,x1,y1,...
        val frozen = StringBuilder()
        var worst = 0.0
        for (shape in shapes) for ((w, h) in sizes) for (rtl in listOf(false, true)) {
            val composePath = ComposePath().apply {
                addOutline(
                    shape.compose.createOutline(
                        Size(w, h),
                        if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                        Density(density)
                    )
                )
            }.asAndroidPath()
            val viewPath = Path().also {
                shape.view.buildPath(w, h, density, if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR, it)
            }
            assertEquals(
                "${shape.name} ${w}x$h length",
                PathMeasure(composePath, false).length,
                PathMeasure(viewPath, false).length,
                0.01f
            )
            val a = samples(composePath)
            val b = samples(viewPath)
            frozen.append("${shape.name};$w;$h;$rtl;${PathMeasure(composePath, false).length};${a.joinToString(",")}\n")
            var max = 0.0
            for (i in 0 until a.size / 2) {
                max = maxOf(max, hypot((a[i * 2] - b[i * 2]).toDouble(), (a[i * 2 + 1] - b[i * 2 + 1]).toDouble()))
            }
            worst = maxOf(worst, max)
            report.append("S01 ${shape.name} ${w.toInt()}x${h.toInt()} ${if (rtl) "rtl" else "ltr"} max=$max\n")
            assertTrue("${shape.name} ${w}x$h rtl=$rtl max distance $max", max <= 0.01)
        }
        report.append("S01 worst=$worst\n")
        android.util.Log.i("ShapeOutlineParityTest", report.toString())
        ParityReport.writeText("S01.txt", report.toString())
        ParityReport.writeText("S01-compose-outlines.txt", frozen.toString())
    }
}
