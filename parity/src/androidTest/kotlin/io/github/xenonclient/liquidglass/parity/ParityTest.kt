package io.github.xenonclient.liquidglass.parity

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.view.WindowInsets
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Draws each case with the Compose library and with the View library, captures the screen, and
 * compares the glass bounds widened by 64 px (Prompts/00-base.xml `<verification>`).
 *
 * Pass: mean(d) <= 1.0 and at most 0.5% of the pixels with d > 8, where d is the largest channel
 * difference of a pixel. P00 has no glass and must match exactly.
 */
@RunWith(Parameterized::class)
class ParityTest(private val case: ParityCase) {

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<ParityCase> = ParityCases.all

        private const val MARGIN = 64
        const val MEAN_LIMIT = 1.0
        const val OVER_8_LIMIT = 0.005

        /** The region P00 compares; it has no glass of its own. */
        private val referenceGlass = ParityCases.byId("P01").glass!!
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private class Capture(
        val screen: Bitmap,
        val contentLeft: Int,
        val contentTop: Int,
        val bottomInset: Int,
        val density: Float
    )

    private fun capture(impl: String): Capture {
        val intent = Intent(instrumentation.targetContext, ParityActivity::class.java)
            .putExtra(ParityActivity.EXTRA_IMPL, impl)
            .putExtra(ParityActivity.EXTRA_CASE, case.id)
        ActivityScenario.launch<ParityActivity>(intent).use { scenario ->
            awaitFrames(8)
            SystemClock.sleep(700)
            val location = IntArray(2)
            var bottomInset = 0
            var density = 1f
            scenario.onActivity {
                density = it.resources.displayMetrics.density
                val content = it.findViewById<View>(android.R.id.content)
                content.getLocationOnScreen(location)
                bottomInset = content.rootWindowInsets.getInsets(WindowInsets.Type.systemBars()).bottom
            }
            val shot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            val screen = if (shot.config == Bitmap.Config.ARGB_8888) shot else shot.copy(Bitmap.Config.ARGB_8888, false)
            return Capture(screen, location[0], location[1], bottomInset, density)
        }
    }

    private fun awaitFrames(count: Int) {
        repeat(count) {
            val latch = CountDownLatch(1)
            instrumentation.runOnMainSync { Choreographer.getInstance().postFrameCallback { latch.countDown() } }
            check(latch.await(5, TimeUnit.SECONDS)) { "no frame" }
        }
    }

    @Test
    fun composeAndViewMatch() {
        val compose = capture(ParityActivity.IMPL_COMPOSE)
        val view = capture(ParityActivity.IMPL_VIEW)
        assertEquals("content origin differs", compose.contentLeft to compose.contentTop, view.contentLeft to view.contentTop)

        val glass = case.glass ?: referenceGlass
        val reach = drawnBounds(glass, compose.density)
        val region = Rect(
            compose.contentLeft + floor(reach.left).toInt() - MARGIN,
            compose.contentTop + floor(reach.top).toInt() - MARGIN,
            compose.contentLeft + ceil(reach.right).toInt() + MARGIN,
            compose.contentTop + ceil(reach.bottom).toInt() + MARGIN
        )
        check(region.intersect(0, 0, compose.screen.width, compose.screen.height))

        val metrics = Metrics.of(compose.screen, view.screen, region)
        ParityReport.write(case.id, compose.screen, view.screen, region, metrics)

        if (case.glass == null) {
            // P00 checks the harness itself: the whole content area must be identical. The
            // navigation bar is system UI drawn over the content, so it is left out.
            val content = Rect(
                compose.contentLeft,
                compose.contentTop,
                compose.screen.width,
                compose.screen.height - maxOf(compose.bottomInset, view.bottomInset)
            )
            val whole = Metrics.of(compose.screen, view.screen, content)
            android.util.Log.i("ParityTest", "P00 whole content $content $whole differing ${differingBounds(compose.screen, view.screen, content)}")
            assertEquals("P00 whole content max(d)", 0, whole.max)
            assertEquals("P00 region max(d)", 0, metrics.max)
        } else {
            assertTrue("${case.id} mean(d) ${metrics.mean} > $MEAN_LIMIT", metrics.mean <= MEAN_LIMIT)
            assertTrue("${case.id} d>8 ratio ${metrics.over8} > $OVER_8_LIMIT", metrics.over8 <= OVER_8_LIMIT)
        }
    }
}

private fun differingBounds(a: Bitmap, b: Bitmap, rect: Rect): Rect? {
    var bounds: Rect? = null
    for (y in rect.top until rect.bottom) for (x in rect.left until rect.right) {
        if (a.getPixel(x, y) != b.getPixel(x, y)) {
            if (bounds == null) bounds = Rect(x, y, x + 1, y + 1) else bounds.union(x, y)
        }
    }
    return bounds
}

/**
 * The area a glass draws into, in content coordinates: its bounds after its transformation
 * (pivot at the center), widened by how far its shadow reaches.
 */
fun drawnBounds(glass: GlassSpec, density: Float): RectF {
    val bounds = RectF(
        glass.left.toFloat(),
        glass.top.toFloat(),
        (glass.left + glass.width).toFloat(),
        (glass.top + glass.height).toFloat()
    )
    glass.transform?.let { t ->
        val matrix = Matrix()
        matrix.postScale(t.scale, t.scale, bounds.centerX(), bounds.centerY())
        matrix.postRotate(t.rotationZ, bounds.centerX(), bounds.centerY())
        matrix.postTranslate(t.translationX, t.translationY)
        matrix.mapRect(bounds)
    }
    glass.shadow?.let { s ->
        val radius = (s.radiusDp ?: 24f) * density
        val offsetX = (s.offsetXDp ?: 0f) * density
        val offsetY = (s.offsetYDp ?: ((s.radiusDp ?: 24f) / 6f)) * density
        val reach = radius * 2f + maxOf(abs(offsetX), abs(offsetY))
        bounds.inset(-reach, -reach)
    }
    return bounds
}

class Metrics(val mean: Double, val p99: Int, val max: Int, val over8: Double, val pixels: Int) {

    override fun toString(): String = String.format(
        Locale.ROOT, "mean=%.4f p99=%d max=%d over8=%.5f pixels=%d", mean, p99, max, over8, pixels
    )

    companion object {
        fun d(a: Int, b: Int): Int = maxOf(
            abs(Color.red(a) - Color.red(b)),
            abs(Color.green(a) - Color.green(b)),
            abs(Color.blue(a) - Color.blue(b))
        )

        fun of(a: Bitmap, b: Bitmap, rect: Rect): Metrics {
            val w = rect.width()
            val rowA = IntArray(w)
            val rowB = IntArray(w)
            val histogram = IntArray(256)
            var sum = 0L
            var max = 0
            var over8 = 0
            for (y in rect.top until rect.bottom) {
                a.getPixels(rowA, 0, w, rect.left, y, w, 1)
                b.getPixels(rowB, 0, w, rect.left, y, w, 1)
                for (x in 0 until w) {
                    val d = d(rowA[x], rowB[x])
                    histogram[d]++
                    sum += d
                    if (d > max) max = d
                    if (d > 8) over8++
                }
            }
            val pixels = w * rect.height()
            val p99Rank = ceil(pixels * 0.99).toLong()
            var cumulative = 0L
            var p99 = 0
            for (value in 0..255) {
                cumulative += histogram[value]
                if (cumulative >= p99Rank) {
                    p99 = value
                    break
                }
            }
            return Metrics(sum.toDouble() / pixels, p99, max, over8.toDouble() / pixels, pixels)
        }
    }
}

/** Writes the compared region of both captures, an 8x difference image and a metrics line. */
object ParityReport {

    private val directory: File by lazy {
        val arguments = InstrumentationRegistry.getArguments()
        val additional = arguments.getString("additionalTestOutputDir")
        val base = if (additional != null) {
            File(additional)
        } else {
            File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "additional_test_output")
        }
        File(base, "parity").apply { mkdirs() }
    }

    fun write(id: String, compose: Bitmap, view: Bitmap, region: Rect, metrics: Metrics) {
        val composeRegion = Bitmap.createBitmap(compose, region.left, region.top, region.width(), region.height())
        val viewRegion = Bitmap.createBitmap(view, region.left, region.top, region.width(), region.height())
        val diff = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        val w = region.width()
        val rowA = IntArray(w)
        val rowB = IntArray(w)
        val out = IntArray(w)
        for (y in 0 until region.height()) {
            composeRegion.getPixels(rowA, 0, w, 0, y, w, 1)
            viewRegion.getPixels(rowB, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val a = rowA[x]
                val b = rowB[x]
                out[x] = Color.rgb(
                    minOf(255, abs(Color.red(a) - Color.red(b)) * 8),
                    minOf(255, abs(Color.green(a) - Color.green(b)) * 8),
                    minOf(255, abs(Color.blue(a) - Color.blue(b)) * 8)
                )
            }
            diff.setPixels(out, 0, w, 0, y, w, 1)
        }
        save("$id-compose.png", composeRegion)
        save("$id-view.png", viewRegion)
        save("$id-diff8x.png", diff)
        File(directory, "$id.txt").writeText("$id ${region.flattenToString()} $metrics\n")
        android.util.Log.i("ParityTest", "$id $metrics -> ${directory.absolutePath}")
    }

    fun writeText(name: String, text: String) {
        File(directory, name).writeText(text)
    }

    private fun save(name: String, bitmap: Bitmap) {
        File(directory, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
