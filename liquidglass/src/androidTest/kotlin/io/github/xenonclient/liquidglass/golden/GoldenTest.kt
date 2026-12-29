package io.github.xenonclient.liquidglass.golden

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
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
 * Draws each parity case and compares it with the golden image: the View rendering that matched
 * the original Compose library on the same device (Prompts/50-finalize.xml §1). Same region and
 * the same pass criteria as the parity comparison: mean(d) <= 1.0 and at most 0.5% of the pixels
 * with d > 8. P00 (no glass) must match exactly.
 *
 * Blur and shader rounding differ between GPUs, so goldens are kept per device model and API
 * level. On a device without goldens the test is skipped (an assumption failure), not passed.
 *
 * With the instrumentation argument `recordGoldens=true` nothing is compared: each case is drawn
 * and its region written to the report directory under `goldens/<model>-api<level>/`, to be copied
 * into `assets/`. Record from the commit whose rendering is the reference, before changing it.
 */
@RunWith(Parameterized::class)
class GoldenTest(private val case: ParityCase) {

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<ParityCase> = ParityCases.all + ParityCases.unions

        private const val MARGIN = 64
        const val MEAN_LIMIT = 1.0
        const val OVER_8_LIMIT = 0.005

        /** The region P00 compares; it has no glass of its own. */
        private val referenceGlass = ParityCases.byId("P01").glass!!

        val deviceFolder: String = "goldens/${Build.MODEL}-api${Build.VERSION.SDK_INT}"

        private val isRecording: Boolean
            get() = InstrumentationRegistry.getArguments().getString("recordGoldens") == "true"
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun golden(): Bitmap? {
        val assets = instrumentation.context.assets
        val names = assets.list(deviceFolder).orEmpty()
        assumeTrue("no goldens for $deviceFolder", names.isNotEmpty())
        if (case in ParityCases.unions) {
            // Added later than the parity cases, on another device.
            assumeTrue("$deviceFolder has no ${case.id}.png", "${case.id}.png" in names)
        }
        assertTrue("$deviceFolder has no ${case.id}.png", "${case.id}.png" in names)
        return assets.open("$deviceFolder/${case.id}.png").use { BitmapFactory.decodeStream(it) }
    }

    private class Capture(val screen: Bitmap, val contentLeft: Int, val contentTop: Int, val density: Float)

    private fun capture(): Capture {
        val intent = Intent(instrumentation.targetContext, GoldenActivity::class.java)
            .putExtra(GoldenActivity.EXTRA_CASE, case.id)
        ActivityScenario.launch<GoldenActivity>(intent).use { scenario ->
            awaitFrames(8)
            SystemClock.sleep(700)
            val location = IntArray(2)
            var density = 1f
            scenario.onActivity {
                density = it.resources.displayMetrics.density
                it.findViewById<View>(android.R.id.content).getLocationOnScreen(location)
            }
            val shot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            val screen = if (shot.config == Bitmap.Config.ARGB_8888) shot else shot.copy(Bitmap.Config.ARGB_8888, false)
            return Capture(screen, location[0], location[1], density)
        }
    }

    private fun awaitFrames(count: Int) {
        repeat(count) {
            val latch = CountDownLatch(1)
            instrumentation.runOnMainSync { Choreographer.getInstance().postFrameCallback { latch.countDown() } }
            check(latch.await(5, TimeUnit.SECONDS)) { "no frame" }
        }
    }

    /** The part of the screen that is compared: what the case draws, widened by [MARGIN]. */
    private fun captureRegion(): Bitmap {
        val capture = capture()
        val reach = drawnBounds(case.glass ?: referenceGlass, capture.density)
        val region = Rect(
            capture.contentLeft + floor(reach.left).toInt() - MARGIN,
            capture.contentTop + floor(reach.top).toInt() - MARGIN,
            capture.contentLeft + ceil(reach.right).toInt() + MARGIN,
            capture.contentTop + ceil(reach.bottom).toInt() + MARGIN
        )
        check(region.intersect(0, 0, capture.screen.width, capture.screen.height))
        return Bitmap.createBitmap(capture.screen, region.left, region.top, region.width(), region.height())
    }

    @Test
    fun matchesTheGolden() {
        if (isRecording) {
            GoldenReport.record(case.id, captureRegion())
            return
        }
        val golden = checkNotNull(golden()) { "cannot decode ${case.id}.png" }
        val actual = captureRegion()
        assertEquals("${case.id} region size", golden.width to golden.height, actual.width to actual.height)

        val metrics = Metrics.of(golden, actual)
        GoldenReport.write(case.id, golden, actual, metrics)

        if (case.glass == null) {
            assertEquals("P00 max(d)", 0, metrics.max)
        } else {
            assertTrue("${case.id} mean(d) ${metrics.mean} > $MEAN_LIMIT", metrics.mean <= MEAN_LIMIT)
            assertTrue("${case.id} d>8 ratio ${metrics.over8} > $OVER_8_LIMIT", metrics.over8 <= OVER_8_LIMIT)
        }
    }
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

/** d is the largest channel difference of a pixel (0..255). */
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

        fun of(a: Bitmap, b: Bitmap): Metrics {
            val w = a.width
            val h = a.height
            val rowA = IntArray(w)
            val rowB = IntArray(w)
            val histogram = IntArray(256)
            var sum = 0L
            var max = 0
            var over8 = 0
            for (y in 0 until h) {
                a.getPixels(rowA, 0, w, 0, y, w, 1)
                b.getPixels(rowB, 0, w, 0, y, w, 1)
                for (x in 0 until w) {
                    val d = d(rowA[x], rowB[x])
                    histogram[d]++
                    sum += d
                    if (d > max) max = d
                    if (d > 8) over8++
                }
            }
            val pixels = w * h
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

/** Writes the golden, the capture, an 8x difference image and a metrics line per case. */
object GoldenReport {

    private val directory: File by lazy {
        val additional = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val base = if (additional != null) {
            File(additional)
        } else {
            File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "additional_test_output")
        }
        File(base, "golden").apply { mkdirs() }
    }

    fun write(id: String, golden: Bitmap, actual: Bitmap, metrics: Metrics) {
        val w = golden.width
        val diff = Bitmap.createBitmap(w, golden.height, Bitmap.Config.ARGB_8888)
        val rowA = IntArray(w)
        val rowB = IntArray(w)
        val out = IntArray(w)
        for (y in 0 until golden.height) {
            golden.getPixels(rowA, 0, w, 0, y, w, 1)
            actual.getPixels(rowB, 0, w, 0, y, w, 1)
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
        save("$id-golden.png", golden)
        save("$id-actual.png", actual)
        save("$id-diff8x.png", diff)
        File(directory, "$id.txt").writeText("$id ${GoldenTest.deviceFolder} $metrics\n")
        android.util.Log.i("GoldenTest", "$id $metrics")
    }

    fun record(id: String, actual: Bitmap) {
        File(directory, GoldenTest.deviceFolder).mkdirs()
        save("${GoldenTest.deviceFolder}/$id.png", actual)
    }

    fun writeText(name: String, text: String) {
        File(directory, name).writeText(text)
    }

    private fun save(name: String, bitmap: Bitmap) {
        File(directory, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
