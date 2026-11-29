package io.github.xenonclient.liquidglass

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RenderNode
import android.os.SystemClock
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.colorFilter
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** L20 to L26 of Prompts/20-library-decorations.xml. */
@RunWith(AndroidJUnit4::class)
class DecorationsTest {

    private lateinit var scenario: ActivityScenario<TestActivity>
    private lateinit var activity: TestActivity
    private val animators = ArrayList<ValueAnimator>()

    @Before
    fun setUp() {
        scenario = launchTestActivity()
        activity = scenario.activity()
    }

    @After
    fun tearDown() {
        onUi { animators.forEach { it.cancel() } }
        scenario.close()
    }

    private fun glassParams(left: Int = 200, top: Int = 700, width: Int = 680, height: Int = 500) =
        FrameLayout.LayoutParams(width, height).apply {
            leftMargin = left
            topMargin = top
        }

    private fun animate(from: Float, to: Float, durationMillis: Long, update: (Float) -> Unit) = onUi {
        ValueAnimator.ofFloat(from, to).apply {
            duration = durationMillis
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { update(it.animatedValue as Float) }
            animators += this
            start()
        }
    }

    private fun centerPixel(view: View): Int {
        awaitFrames()
        val rect = screenRectOf(view)
        return screenshot().getPixel(rect.centerX(), rect.centerY())
    }

    // L20
    @Test
    fun childGlassShowsTheParentsExportedBackdrop() {
        val surface = Color.rgb(200, 60, 30)
        lateinit var parent: LiquidGlassLayout
        lateinit var child: LiquidGlassLayout
        onUi {
            val root = activity.root
            root.removeAllViews()
            val source = BackdropSourceLayout(activity)
            source.addView(PatternView(activity, true), FrameLayout.LayoutParams(-1, -2))
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            parent = LiquidGlassLayout(activity)
            parent.backdrop = source.backdrop
            parent.effects = { blur(4.dp) }
            parent.onDrawSurface = { it.drawColor(surface) }
            root.addView(parent, glassParams(top = 600, height = 800))
        }
        awaitFrames()
        assertEquals("nothing reads the export yet", 0, onUiGet { parent.delegate.exportRecordCount })

        onUi {
            child = LiquidGlassLayout(activity)
            assertTrue(parent.exportedBackdrop.canServe(child))
            child.backdrop = parent.exportedBackdrop
            child.effects = { colorFilter(channelSwapFilter()) }
            parent.addView(child, glassParams(left = 140, top = 200, width = 400, height = 300))
        }
        val pixel = centerPixel(child)
        assertTrue("L20 child shows ${Integer.toHexString(pixel)}", colorDistance(pixel, swapRedBlue(surface)) <= 1)
        assertTrue("export was never recorded", onUiGet { parent.delegate.exportRecordCount } > 0)
        // Still alive and drawing.
        awaitFrames()
        assertTrue(colorDistance(centerPixel(child), swapRedBlue(surface)) <= 1)
    }

    // L21
    @Test
    fun glassCannotShowItsOwnExportedBackdrop() {
        onUi {
            val glass = LiquidGlassLayout(activity)
            assertFalse(glass.exportedBackdrop.canServe(glass))
            glass.backdrop = glass.exportedBackdrop
            glass.measure(
                View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY)
            )
            glass.layout(0, 0, 300, 200)
            val node = RenderNode("test")
            node.setPosition(0, 0, 300, 200)
            val canvas = node.beginRecording()
            try {
                glass.draw(canvas)
                fail("expected IllegalStateException")
            } catch (e: IllegalStateException) {
                assertTrue(e.message!!, e.message!!.contains("own exportedBackdrop"))
            } finally {
                node.endRecording()
            }
        }
    }

    // L22
    @Test
    fun combinedBackdropDrawsLaterOnesOnTop() {
        val first = Color.rgb(255, 0, 0)
        val second = Color.rgb(0, 0, 255)
        val glass = onUiGet {
            val root = activity.root
            root.removeAllViews()
            val glass = LiquidGlassLayout(activity)
            glass.backdrop = combinedBackdrop(
                canvasBackdrop { it.drawColor(first) },
                canvasBackdrop { it.drawColor(second) }
            )
            root.addView(glass, glassParams())
            glass
        }
        assertEquals("L22", second, centerPixel(glass))
        onUi {
            glass.backdrop = combinedBackdrop(
                canvasBackdrop { it.drawColor(second) },
                canvasBackdrop { it.drawColor(first) }
            )
        }
        assertEquals("L22 reversed", first, centerPixel(glass))
    }

    // L23
    @Test
    fun movingGlassWithCanvasBackdropDoesNotRecord() {
        val glass = onUiGet {
            val root = activity.root
            root.removeAllViews()
            val glass = LiquidGlassLayout(activity)
            glass.backdrop = canvasBackdrop { it.drawColor(Color.rgb(10, 120, 200)) }
            glass.effects = { blur(4.dp) }
            root.addView(glass, glassParams())
            glass
        }
        awaitFrames()
        animate(0f, 300f, 1000) {
            glass.translationX = it
            glass.translationY = it / 2f
        }
        SystemClock.sleep(400)
        val before = onUiGet { glass.delegate.backdropRecordCount }
        val translationBefore = onUiGet { glass.translationX }
        SystemClock.sleep(800)
        val after = onUiGet { glass.delegate.backdropRecordCount }
        assertTrue("glass did not move", translationBefore != onUiGet { glass.translationX })
        assertEquals("L23 recorded while moving", before, after)
    }

    // L24
    @Test
    fun shadowDarkensOutsideOnly() {
        lateinit var glass: LiquidGlassLayout
        onUi {
            val root = activity.root
            root.removeAllViews()
            root.clipChildren = false
            root.setBackgroundColor(Color.WHITE)
            glass = LiquidGlassLayout(activity)
            glass.shape = RoundedRectangle(24.dp)
            root.addView(glass, glassParams())
        }
        awaitFrames()
        val without = screenshot()
        onUi { glass.shadow = Shadow.Default }
        awaitFrames()
        val with = screenshot()
        val rect = screenRectOf(glass)

        val below = rect.centerX() to rect.bottom + 12
        val withBelow = with.getPixel(below.first, below.second)
        val withoutBelow = without.getPixel(below.first, below.second)
        assertTrue(
            "L24 not darker below the glass: ${Integer.toHexString(withBelow)} vs ${Integer.toHexString(withoutBelow)}",
            Color.red(withBelow) < Color.red(withoutBelow)
        )
        val inside = Rect(rect.left + 30, rect.top + 30, rect.right - 30, rect.bottom - 30)
        assertEquals("L24 inside the shape", 0, differentPixels(with, without, inside))
    }

    // L25
    @Test
    fun nullDecorationsMatchNoGlass() {
        lateinit var glass: LiquidGlassLayout
        onUi {
            val root = activity.root
            root.removeAllViews()
            val source = BackdropSourceLayout(activity)
            source.addView(PatternView(activity, true), FrameLayout.LayoutParams(-1, -2))
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.highlight = Highlight.Default
            glass.shadow = Shadow.Default
            glass.innerShadow = InnerShadow.Default
            root.addView(glass, glassParams())
        }
        awaitFrames()
        onUi {
            glass.highlight = null
            glass.shadow = null
            glass.innerShadow = null
        }
        awaitFrames()
        val with = screenshot()
        onUi { glass.visibility = View.INVISIBLE }
        awaitFrames()
        val without = screenshot()
        assertEquals("L25", 0, differentPixels(with, without, screenRectOfRoot(activity)))
    }

    // Not in the L list: a moving glass re-records its backdrop but not its decorations. The
    // original redraws its decoration layers only when their inputs change; re-recording them on
    // every move made the catalog's scroll containers re-render blurred shadows every frame.
    @Test
    fun movingGlassDoesNotRecordItsDecorationsAgain() {
        lateinit var glass: LiquidGlassLayout
        onUi {
            val root = activity.root
            root.removeAllViews()
            root.clipChildren = false
            val source = BackdropSourceLayout(activity)
            source.addView(PatternView(activity, true), FrameLayout.LayoutParams(-1, -2))
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.shape = RoundedRectangle(32.dp)
            glass.highlight = Highlight.Default
            glass.shadow = Shadow.Default
            glass.innerShadow = InnerShadow.Default
            root.addView(glass, glassParams())
        }
        awaitFrames()
        animate(0f, 300f, 1000) { glass.translationY = it }
        SystemClock.sleep(300)
        val decorationsBefore = onUiGet { glass.delegate.decorationRecordCount }
        val backdropBefore = onUiGet { glass.delegate.backdropRecordCount }
        SystemClock.sleep(700)
        val decorationsAfter = onUiGet { glass.delegate.decorationRecordCount }
        val backdropAfter = onUiGet { glass.delegate.backdropRecordCount }
        assertTrue("the glass did not re-record while moving", backdropAfter > backdropBefore + 10)
        assertEquals("decorations re-recorded while moving", decorationsBefore, decorationsAfter)

        // A change of a decoration is recorded again.
        onUi { glass.shadow = Shadow(radius = 12.dp) }
        awaitFrames()
        assertTrue(onUiGet { glass.delegate.decorationRecordCount } > decorationsAfter)
    }

    // L26
    @Test
    fun decorationsDoNotMakeTheGlassRecordWhileTheBackdropScrolls() {
        lateinit var glass: LiquidGlassLayout
        lateinit var scroll: ScrollView
        onUi {
            val root = activity.root
            root.removeAllViews()
            root.clipChildren = false
            val source = BackdropSourceLayout(activity)
            scroll = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                addView(PatternView(activity, false))
            }
            source.addView(scroll, FrameLayout.LayoutParams(-1, -1))
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.shape = Capsule()
            glass.effects = { vibrancy(); blur(2.dp); lens(12.dp, 24.dp) }
            glass.highlight = Highlight.Default
            glass.shadow = Shadow.Default
            glass.innerShadow = InnerShadow.Default
            root.addView(glass, glassParams())
        }
        awaitFrames()
        animate(0f, 20000f, 20000) { scroll.scrollTo(0, it.toInt()) }
        SystemClock.sleep(800)
        val before = onUiGet { glass.delegate.backdropRecordCount }
        SystemClock.sleep(1000)
        val scrolled = onUiGet { scroll.scrollY }
        val after = onUiGet { glass.delegate.backdropRecordCount }
        assertTrue("backdrop did not scroll", scrolled > 0)
        assertEquals("L26 recorded while the backdrop scrolled", before, after)
    }
}
