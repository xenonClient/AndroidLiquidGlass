package io.github.xenonclient.liquidglass

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sqrt

class TestActivity : Activity() {

    lateinit var root: FrameLayout
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        root = FrameLayout(this)
        root.setBackgroundColor(Color.WHITE)
        setContentView(root)
    }
}

/** Deterministic test pattern: horizontal stripes, or cells. Same hash as the spike. */
class PatternView(
    context: Context,
    private val cells: Boolean,
    private val patternHeight: Int = 30000,
    private val seed: Int = 0
) : View(context) {

    private val paint = Paint()

    fun colorOf(ix: Int, iy: Int): Int {
        var h = (ix + seed * 7919) * 73856093 xor (iy + seed * 104729) * 19349663
        h = h xor (h ushr 13)
        h *= 0x5bd1e995
        h = h xor (h ushr 15)
        return Color.rgb(h and 0xFF, (h ushr 8) and 0xFF, (h ushr 16) and 0xFF)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), patternHeight)
    }

    override fun onDraw(canvas: Canvas) {
        val cellH = 41
        val cellW = 53
        var iy = 0
        var y = 0
        while (y < height) {
            if (cells) {
                var ix = 0
                var x = 0
                while (x < width) {
                    paint.color = colorOf(ix, iy)
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + cellW).toFloat(), (y + cellH).toFloat(), paint)
                    x += cellW
                    ix++
                }
            } else {
                paint.color = colorOf(0, iy)
                canvas.drawRect(0f, y.toFloat(), width.toFloat(), (y + cellH).toFloat(), paint)
            }
            y += cellH
            iy++
        }
    }
}

val instrumentation get() = InstrumentationRegistry.getInstrumentation()

fun onUi(block: () -> Unit) {
    var error: Throwable? = null
    instrumentation.runOnMainSync {
        try {
            block()
        } catch (t: Throwable) {
            error = t
        }
    }
    error?.let { throw it }
}

fun <T> onUiGet(block: () -> T): T {
    var result: Result<T>? = null
    instrumentation.runOnMainSync { result = runCatching(block) }
    return result!!.getOrThrow()
}

/** Waits for [count] frames to be drawn, then gives the render thread and the compositor time. */
fun awaitFrames(count: Int = 4, settleMillis: Long = 250) {
    repeat(count) {
        val latch = CountDownLatch(1)
        instrumentation.runOnMainSync {
            Choreographer.getInstance().postFrameCallback { latch.countDown() }
        }
        check(latch.await(5, TimeUnit.SECONDS)) { "no frame" }
    }
    SystemClock.sleep(settleMillis)
}

fun launchTestActivity(): ActivityScenario<TestActivity> {
    val scenario = ActivityScenario.launch(TestActivity::class.java)
    awaitFrames()
    return scenario
}

fun ActivityScenario<TestActivity>.activity(): TestActivity {
    var activity: TestActivity? = null
    onActivity { activity = it }
    return activity!!
}

/** A screenshot of the display, as a software bitmap. */
fun screenshot(): Bitmap {
    val shot = checkNotNull(instrumentation.uiAutomation.takeScreenshot()) { "screenshot failed" }
    return if (shot.config == Bitmap.Config.ARGB_8888) shot else shot.copy(Bitmap.Config.ARGB_8888, false)
}

/** The rectangle [view] occupies on screen, before its own transformation. */
fun screenRectOf(view: View): Rect = onUiGet {
    val location = IntArray(2)
    (view.parent as View).getLocationOnScreen(location)
    Rect(
        location[0] + view.left,
        location[1] + view.top,
        location[0] + view.right,
        location[1] + view.bottom
    )
}

fun screenRectOfRoot(activity: Activity): Rect = onUiGet {
    val view = activity.findViewById<View>(android.R.id.content)
    val location = IntArray(2)
    view.getLocationOnScreen(location)
    Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
}

/** Number of pixels inside [rect] whose ARGB values differ. */
fun differentPixels(a: Bitmap, b: Bitmap, rect: Rect): Int {
    val w = rect.width()
    val rowA = IntArray(w)
    val rowB = IntArray(w)
    var count = 0
    for (y in rect.top until rect.bottom) {
        a.getPixels(rowA, 0, w, rect.left, y, w, 1)
        b.getPixels(rowB, 0, w, rect.left, y, w, 1)
        for (x in 0 until w) if (rowA[x] != rowB[x]) count++
    }
    return count
}

/** Root mean square of the RGB channel differences inside [rect], normalized to 0..1. */
fun rmse(a: Bitmap, b: Bitmap, rect: Rect): Double {
    val w = rect.width()
    val rowA = IntArray(w)
    val rowB = IntArray(w)
    var sum = 0.0
    for (y in rect.top until rect.bottom) {
        a.getPixels(rowA, 0, w, rect.left, y, w, 1)
        b.getPixels(rowB, 0, w, rect.left, y, w, 1)
        for (x in 0 until w) {
            val pa = rowA[x]
            val pb = rowB[x]
            val dr = (Color.red(pa) - Color.red(pb)) / 255.0
            val dg = (Color.green(pa) - Color.green(pb)) / 255.0
            val db = (Color.blue(pa) - Color.blue(pb)) / 255.0
            sum += dr * dr + dg * dg + db * db
        }
    }
    return sqrt(sum / (3.0 * w * rect.height()))
}

/** Largest channel difference between two colors. */
fun colorDistance(a: Int, b: Int): Int = maxOf(
    abs(Color.red(a) - Color.red(b)),
    abs(Color.green(a) - Color.green(b)),
    abs(Color.blue(a) - Color.blue(b)),
    abs(Color.alpha(a) - Color.alpha(b))
)

fun Rect.inset(by: Int): Rect = Rect(left + by, top + by, right - by, bottom - by)

fun Rect.leftHalf(): Rect = Rect(left, top, (left + right) / 2, bottom)

fun Rect.rightHalf(): Rect = Rect((left + right) / 2, top, right, bottom)

/** Swaps red and blue. Maps a transparent input to a transparent output. */
fun channelSwapFilter(): ColorMatrixColorFilter = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            0f, 0f, 1f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            1f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

fun swapRedBlue(color: Int): Int = Color.argb(Color.alpha(color), Color.blue(color), Color.green(color), Color.red(color))

fun identityFilter(): ColorMatrixColorFilter = ColorMatrixColorFilter(ColorMatrix())
