package io.github.xenonclient.liquidglass

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * L30: a RippleDrawable set as the foreground of the source container and of the glass host.
 * Both hosts record their own draw() into nodes this library creates (F46).
 */
@RunWith(AndroidJUnit4::class)
class RippleForegroundTest {

    private lateinit var scenario: ActivityScenario<TestActivity>
    private lateinit var activity: TestActivity

    @Before
    fun setUp() {
        scenario = launchTestActivity()
        activity = scenario.activity()
    }

    @After
    fun tearDown() {
        scenario.close()
    }

    // Bounded by the mask, so the ripple is drawn by the view itself and not projected.
    private fun ripple() = RippleDrawable(
        ColorStateList.valueOf(Color.argb(160, 0, 0, 0)),
        null,
        android.graphics.drawable.ColorDrawable(Color.WHITE)
    )

    // Control: the same ripple on a plain FrameLayout, to check that pressing and capturing work.
    @Test
    fun controlRippleIsVisible() {
        lateinit var plain: FrameLayout
        onUi {
            val root = activity.root
            root.removeAllViews()
            root.addView(PatternView(activity, true), FrameLayout.LayoutParams(-1, -2))
            plain = FrameLayout(activity)
            plain.foreground = ripple()
            plain.isClickable = true
            plain.setOnClickListener { }
            root.addView(plain, FrameLayout.LayoutParams(680, 500).apply {
                leftMargin = 200
                topMargin = 700
            })
        }
        val (before, pressed) = press(plain)
        val changed = differentPixels(before, pressed, screenRectOf(plain))
        assertTrue("control ripple not visible ($changed pixels changed)", changed > 1000)
    }

    private fun press(view: View): Pair<android.graphics.Bitmap, android.graphics.Bitmap> {
        val rect = screenRectOf(view)
        awaitFrames()
        val before = screenshot()
        val downTime = SystemClock.uptimeMillis()
        val x = rect.centerX().toFloat()
        val y = rect.centerY().toFloat()
        instrumentation.sendPointerSync(MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0))
        SystemClock.sleep(350)
        val pressed = screenshot()
        instrumentation.sendPointerSync(MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0))
        awaitFrames()
        return before to pressed
    }

    @Test
    fun foregroundRipplesDoNotThrowAndAreVisible() {
        lateinit var source: BackdropSourceLayout
        lateinit var glass: LiquidGlassLayout
        onUi {
            val root = activity.root
            root.removeAllViews()
            source = BackdropSourceLayout(activity)
            source.addView(PatternView(activity, true), FrameLayout.LayoutParams(-1, -2))
            source.foreground = ripple()
            source.isClickable = true
            source.setOnClickListener { }
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.foreground = ripple()
            glass.isClickable = true
            glass.setOnClickListener { }
            root.addView(glass, FrameLayout.LayoutParams(680, 500).apply {
                leftMargin = 200
                topMargin = 700
            })
        }

        val (glassBefore, glassPressed) = press(glass)
        val glassRect = screenRectOf(glass)
        val glassChanged = differentPixels(glassBefore, glassPressed, glassRect)

        val sourceArea = Rect(0, 1400, 1080, 2000)
        val (sourceBefore, sourcePressed) = pressAt(sourceArea)
        val sourceChanged = differentPixels(sourceBefore, sourcePressed, sourceArea)
        android.util.Log.i("RippleForegroundTest", "L30 changed pixels: glass=$glassChanged source=$sourceChanged")
        assertTrue(
            "L30 ripple not visible (glass $glassChanged, source $sourceChanged pixels changed)",
            glassChanged > 1000 && sourceChanged > 1000
        )
    }

    private fun pressAt(area: Rect): Pair<android.graphics.Bitmap, android.graphics.Bitmap> {
        awaitFrames()
        val before = screenshot()
        val downTime = SystemClock.uptimeMillis()
        val x = area.centerX().toFloat()
        val y = area.centerY().toFloat()
        instrumentation.sendPointerSync(MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0))
        SystemClock.sleep(350)
        val pressed = screenshot()
        instrumentation.sendPointerSync(MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0))
        awaitFrames()
        return before to pressed
    }
}
