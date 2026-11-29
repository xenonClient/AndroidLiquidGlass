package io.github.xenonclient.liquidglass

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Rect
import android.graphics.RenderNode
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.colorFilter
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.Shape
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.sin

/**
 * L01 to L19 and L31 of Prompts/10-library-core.xml. The judgement follows the spike
 * (Prompts/extras/spike-rendernode-capture/README.md): screenshots compared pixel for pixel.
 */
@RunWith(AndroidJUnit4::class)
class GlassRenderingTest {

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

    private class Scene(
        val source: BackdropSourceLayout,
        val pattern: PatternView,
        val scroll: ScrollView?,
        val glass: LiquidGlassLayout
    )

    private val glassLeft = 200
    private val glassTop = 700
    private val glassWidth = 680
    private val glassHeight = 500

    /** Source (pattern, optionally inside a ScrollView) filling the window, glass as a sibling. */
    private fun buildScene(
        cells: Boolean = true,
        inScrollView: Boolean = false,
        configure: LiquidGlassLayout.() -> Unit = {}
    ): Scene = onUiGet {
        val root = activity.root
        root.removeAllViews()
        val source = BackdropSourceLayout(activity)
        val pattern = PatternView(activity, cells)
        var scroll: ScrollView? = null
        if (inScrollView) {
            scroll = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                addView(pattern)
            }
            source.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        } else {
            source.addView(pattern, FrameLayout.LayoutParams(-1, -2))
        }
        root.addView(source, FrameLayout.LayoutParams(-1, -1))

        val glass = LiquidGlassLayout(activity)
        glass.backdrop = source.backdrop
        glass.configure()
        root.addView(glass, glassLayoutParams())
        Scene(source, pattern, scroll, glass)
    }

    private fun glassLayoutParams() = FrameLayout.LayoutParams(glassWidth, glassHeight).apply {
        leftMargin = glassLeft
        topMargin = glassTop
    }

    private fun contentRect(): Rect = screenRectOfRoot(activity)

    private fun shotWithAndWithoutGlass(glass: View): Pair<Bitmap, Bitmap> {
        awaitFrames()
        val with = screenshot()
        onUi { glass.visibility = View.INVISIBLE }
        awaitFrames()
        val without = screenshot()
        onUi { glass.visibility = View.VISIBLE }
        awaitFrames()
        return with to without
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

    private fun assertSameAsWithoutGlass(glass: View, message: String) {
        val (with, without) = shotWithAndWithoutGlass(glass)
        assertEquals(message, 0, differentPixels(with, without, contentRect()))
    }

    // L01
    @Test
    fun rectangleGlassWithoutEffectsMatchesNoGlass() {
        val scene = buildScene()
        assertSameAsWithoutGlass(scene.glass, "L01 different pixels")
    }

    // L02
    @Test
    fun identityColorFilterMatchesNoGlass() {
        val scene = buildScene { effects = { colorFilter(identityFilter()) } }
        assertSameAsWithoutGlass(scene.glass, "L02 different pixels")
    }

    // L03
    @Test
    fun movingGlassKeepsTheBackdropInPlace() {
        val scene = buildScene { effects = { colorFilter(identityFilter()) } }
        onUi { scene.glass.visibility = View.INVISIBLE }
        awaitFrames()
        val without = screenshot()
        onUi { scene.glass.visibility = View.VISIBLE }
        animate(0f, (2 * Math.PI).toFloat(), 3000) { t ->
            scene.glass.translationX = (150f * sin(t)).toInt().toFloat()
            scene.glass.translationY = (300f * sin(t * 2f)).toInt().toFloat()
        }
        SystemClock.sleep(1300)
        val first = screenshot()
        val firstTranslation = onUiGet { scene.glass.translationX to scene.glass.translationY }
        SystemClock.sleep(800)
        val second = screenshot()
        val secondTranslation = onUiGet { scene.glass.translationX to scene.glass.translationY }
        assertNotEquals("glass did not move", firstTranslation, secondTranslation)
        assertEquals("L03 first", 0, differentPixels(first, without, contentRect()))
        assertEquals("L03 second", 0, differentPixels(second, without, contentRect()))
    }

    private fun assertGlassFollowsMovingStripes(scene: Scene, startMoving: () -> Unit) {
        awaitFrames()
        startMoving()
        SystemClock.sleep(1000)
        val recordsBefore = onUiGet { scene.glass.delegate.backdropRecordCount }
        val sourceRecordsBefore = onUiGet { scene.source.delegateForTest.recordCount }
        val shots = listOf(screenshot().also { SystemClock.sleep(700) }, screenshot())
        val recordsAfter = onUiGet { scene.glass.delegate.backdropRecordCount }
        val sourceRecordsAfter = onUiGet { scene.source.delegateForTest.recordCount }

        val glassRect = screenRectOf(scene.glass)
        val rows = glassRect.inset(2)
        for ((index, shot) in shots.withIndex()) {
            val inside = Rect(glassRect.centerX(), rows.top, glassRect.centerX() + 1, rows.bottom)
            val outside = Rect(100, rows.top, 101, rows.bottom)
            val insideColumn = Bitmap.createBitmap(shot, inside.left, inside.top, 1, inside.height())
            val outsideColumn = Bitmap.createBitmap(shot, outside.left, outside.top, 1, outside.height())
            assertEquals(
                "shot $index: inside column differs from outside column",
                0,
                differentPixels(insideColumn, outsideColumn, Rect(0, 0, 1, inside.height()))
            )
        }
        assertEquals("glass re-recorded while the backdrop moved", recordsBefore, recordsAfter)
        android.util.Log.i("GlassRenderingTest", "source records $sourceRecordsBefore -> $sourceRecordsAfter")
    }

    // L04
    @Test
    fun scrollingBackdropNeedsNoGlassRecording() {
        val scene = buildScene(cells = false, inScrollView = true) { effects = { colorFilter(identityFilter()) } }
        assertGlassFollowsMovingStripes(scene) {
            animate(0f, 20000f, 20000) { scene.scroll!!.scrollTo(0, it.toInt()) }
        }
    }

    // L05
    @Test
    fun translatedBackdropNeedsNoGlassRecording() {
        val scene = buildScene(cells = false) { effects = { colorFilter(identityFilter()) } }
        assertGlassFollowsMovingStripes(scene) {
            animate(0f, -20000f, 20000) { scene.pattern.translationY = it }
        }
    }

    // L06
    @Test
    fun softwareCanvasDoesNotThrow() {
        buildScene {
            shape = Capsule()
            effects = { vibrancy(); blur(2.dp); lens(12.dp, 24.dp) }
        }
        awaitFrames()
        onUi {
            val root = activity.root
            val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
        }
    }

    // L07, drawn directly into a hardware canvas while detached.
    @Test
    fun glassInsideItsSourceThrowsBeforeRecording() {
        onUi {
            val source = BackdropSourceLayout(activity)
            val glass = LiquidGlassLayout(activity)
            source.addView(glass, FrameLayout.LayoutParams(100, 100))
            glass.backdrop = source.backdrop
            source.measure(
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY)
            )
            source.layout(0, 0, 400, 400)
            val node = RenderNode("test")
            node.setPosition(0, 0, 400, 400)
            val canvas = node.beginRecording()
            try {
                glass.draw(canvas)
                fail("expected IllegalStateException")
            } catch (e: IllegalStateException) {
                assertTrue(e.message!!, e.message!!.contains("LiquidGlassLayout"))
                assertTrue(e.message!!, e.message!!.contains("BackdropSourceLayout"))
            } finally {
                node.endRecording()
            }
        }
    }

    /** Catches what a child throws while drawing, so a window keeps running. */
    private class CatchingLayout(context: android.content.Context) : FrameLayout(context) {
        var caught: Throwable? = null
        override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean = try {
            super.drawChild(canvas, child, drawingTime)
        } catch (e: IllegalStateException) {
            caught = e
            false
        }
    }

    // L07, inside a window: the exception surfaces and the process keeps running.
    @Test
    fun glassInsideItsSourceThrowsInAWindow() {
        val catching = onUiGet {
            val root = activity.root
            root.removeAllViews()
            val catching = CatchingLayout(activity)
            val source = BackdropSourceLayout(activity)
            source.addView(PatternView(activity, true), FrameLayout.LayoutParams(-1, -2))
            val glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            source.addView(glass, glassLayoutParams())
            catching.addView(source, FrameLayout.LayoutParams(-1, -1))
            root.addView(catching, FrameLayout.LayoutParams(-1, -1))
            catching
        }
        awaitFrames()
        val caught = onUiGet { catching.caught }
        assertTrue("expected IllegalStateException, got $caught", caught is IllegalStateException)
        // Still alive: replace the scene and draw normally.
        val scene = buildScene()
        assertSameAsWithoutGlass(scene.glass, "after L07")
    }

    private fun glassCenterPixel(glass: View): Int {
        awaitFrames()
        val rect = screenRectOf(glass)
        return screenshot().getPixel(rect.centerX(), rect.centerY())
    }

    // L08
    @Test
    fun sourceBackgroundIsSeenThroughTheGlass() {
        val color = android.graphics.Color.rgb(200, 50, 20)
        val glass = onUiGet {
            val root = activity.root
            root.removeAllViews()
            val source = BackdropSourceLayout(activity)
            source.background = ColorDrawable(color)
            source.addView(View(activity), FrameLayout.LayoutParams(-1, -1))
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            val glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.effects = { colorFilter(channelSwapFilter()) }
            root.addView(glass, glassLayoutParams())
            glass
        }
        val pixel = glassCenterPixel(glass)
        assertTrue("L08 glass shows ${Integer.toHexString(pixel)}", colorDistance(pixel, swapRedBlue(color)) <= 1)
    }

    // L09
    @Test
    fun onDrawBackgroundIsSeenThroughTheGlass() {
        val color = android.graphics.Color.rgb(200, 50, 20)
        val glass = onUiGet {
            val root = activity.root
            root.removeAllViews()
            val source = BackdropSourceLayout(activity)
            source.onDrawBackdropSource = { canvas, drawContent ->
                canvas.drawColor(color)
                drawContent()
            }
            source.addView(View(activity), FrameLayout.LayoutParams(-1, -1))
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            val glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.effects = { colorFilter(channelSwapFilter()) }
            root.addView(glass, glassLayoutParams())
            glass
        }
        val pixel = glassCenterPixel(glass)
        assertTrue("L09 glass shows ${Integer.toHexString(pixel)}", colorDistance(pixel, swapRedBlue(color)) <= 1)
        val outside = screenshot().getPixel(100, screenRectOf(glass).centerY())
        assertEquals("onDraw must not change what the source shows on screen", android.graphics.Color.WHITE, outside)
    }

    // L10
    @Test
    fun transparentSourceIsStillSeenThroughTheGlass() {
        val scene = buildScene()
        onUi { scene.glass.visibility = View.INVISIBLE }
        awaitFrames()
        val reference = screenshot()
        onUi {
            scene.glass.visibility = View.VISIBLE
            scene.source.alpha = 0f
        }
        awaitFrames()
        val shot = screenshot()
        val glassRect = screenRectOf(scene.glass)
        assertEquals("L10 glass region", 0, differentPixels(shot, reference, glassRect))
        assertEquals("source must be invisible on screen", android.graphics.Color.WHITE, shot.getPixel(100, glassRect.centerY()))
    }

    // L11
    @Test
    fun sourceCanBeDetachedAndReattached() {
        val scene = buildScene()
        awaitFrames()
        onUi { activity.root.removeView(scene.source) }
        awaitFrames()
        onUi { activity.root.addView(scene.source, 0, FrameLayout.LayoutParams(-1, -1)) }
        assertSameAsWithoutGlass(scene.glass, "L11 after reattaching")
    }

    // L12
    @Test
    fun invalidateEffectsRunsTheBlockAgain() {
        var filter: ColorMatrixColorFilter = identityFilter()
        var runs = 0
        val scene = buildScene {
            effects = {
                runs++
                colorFilter(filter)
            }
        }
        val (before, without) = shotWithAndWithoutGlass(scene.glass)
        val glassRect = screenRectOf(scene.glass)
        assertEquals(0, differentPixels(before, without, glassRect))
        val runsBefore = onUiGet { runs }

        onUi {
            filter = channelSwapFilter()
            scene.glass.invalidateEffects()
        }
        awaitFrames()
        val after = screenshot()
        val runsAfter = onUiGet { runs }
        assertTrue("L12 block did not run again ($runsBefore -> $runsAfter)", runsAfter > runsBefore)
        assertTrue("L12 screen did not change", differentPixels(after, without, glassRect) > glassRect.width() * glassRect.height() / 2)
    }

    // L13
    @Test
    fun hooksAreDrawnInOrder() {
        val behind = android.graphics.Color.rgb(255, 0, 0)
        val backdropOverlay = android.graphics.Color.rgb(0, 255, 0)
        val surface = android.graphics.Color.rgb(0, 0, 255)
        val content = android.graphics.Color.rgb(255, 255, 0)
        val front = android.graphics.Color.rgb(255, 0, 255)

        lateinit var child: View
        val scene = buildScene {
            onDrawBehind = { it.drawColor(behind) }
            onDrawBackdrop = { canvas, drawBackdrop ->
                drawBackdrop(canvas)
                canvas.drawColor(backdropOverlay)
            }
            onDrawSurface = { it.drawColor(surface) }
            onDrawFront = { it.drawColor(front) }
            child = View(context).apply { setBackgroundColor(content) }
            addView(child, FrameLayout.LayoutParams(glassWidth / 2, -1))
        }
        val glass = scene.glass

        fun halves(): Pair<Int, Int> {
            awaitFrames()
            val shot = screenshot()
            val rect = screenRectOf(glass)
            val left = rect.leftHalf()
            val right = rect.rightHalf()
            return shot.getPixel(left.centerX(), left.centerY()) to shot.getPixel(right.centerX(), right.centerY())
        }

        assertEquals("all hooks", front to front, halves())
        onUi { glass.onDrawFront = null }
        assertEquals("without onDrawFront", content to surface, halves())
        onUi { glass.removeView(child) }
        assertEquals("without content", surface to surface, halves())
        onUi { glass.onDrawSurface = null }
        assertEquals("without onDrawSurface", backdropOverlay to backdropOverlay, halves())
        onUi { glass.onDrawBackdrop = null }
        val (with, without) = shotWithAndWithoutGlass(glass)
        assertEquals("without onDrawBackdrop the backdrop shows", 0, differentPixels(with, without, screenRectOf(glass)))
        onUi { glass.backdrop = emptyBackdrop() }
        assertEquals("empty backdrop shows onDrawBehind", behind to behind, halves())
    }

    // L14
    @Test
    fun scaledGlassStaysAligned() {
        val scene = buildScene {
            effects = { colorFilter(identityFilter()) }
            scaleX = 1.25f
            scaleY = 1.25f
        }
        val (with, without) = shotWithAndWithoutGlass(scene.glass)
        val content = contentRect()
        val unscaled = screenRectOf(scene.glass)
        val dx = (unscaled.width() * 0.125f).toInt() + 1
        val dy = (unscaled.height() * 0.125f).toInt() + 1
        val scaled = Rect(unscaled.left - dx, unscaled.top - dy, unscaled.right + dx, unscaled.bottom + dy)
        val contentRmse = rmse(with, without, content)
        val glassRmse = rmse(with, without, scaled)
        android.util.Log.i(
            "GlassRenderingTest",
            "L14 rmse content=$contentRmse glass=$glassRmse different=${differentPixels(with, without, content)}"
        )
        // F31 measured the RMSE over the whole compared screen area; the same area is used here.
        assertTrue("L14 rmse $contentRmse", contentRmse <= 0.02)
    }

    // L15
    @Test
    fun glassInsideAScrollingParentKeepsTheBackdropInPlace() {
        lateinit var glass: LiquidGlassLayout
        lateinit var scroll: ScrollView
        onUi {
            val root = activity.root
            root.removeAllViews()
            val source = BackdropSourceLayout(activity)
            source.addView(PatternView(activity, true), FrameLayout.LayoutParams(-1, -2))
            root.addView(source, FrameLayout.LayoutParams(-1, -1))
            scroll = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
            }
            val column = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            column.addView(View(activity), LinearLayout.LayoutParams(-1, 1200))
            glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.effects = { colorFilter(identityFilter()) }
            column.addView(glass, LinearLayout.LayoutParams(glassWidth, glassHeight).apply { leftMargin = glassLeft })
            column.addView(View(activity), LinearLayout.LayoutParams(-1, 4000))
            scroll.addView(column)
            root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        }
        onUi { glass.visibility = View.INVISIBLE }
        awaitFrames()
        val without = screenshot()
        onUi { glass.visibility = View.VISIBLE }
        animate(0f, 1000f, 2000) { scroll.scrollTo(0, it.toInt()) }
        SystemClock.sleep(700)
        val first = screenshot()
        val firstScroll = onUiGet { scroll.scrollY }
        SystemClock.sleep(600)
        val second = screenshot()
        val secondScroll = onUiGet { scroll.scrollY }
        assertNotEquals("parent did not scroll", firstScroll, secondScroll)
        assertEquals("L15 first", 0, differentPixels(first, without, contentRect()))
        assertEquals("L15 second", 0, differentPixels(second, without, contentRect()))
    }

    // L16
    @Test
    fun lensOnAPathOnlyShapeThrows() {
        onUi {
            val source = BackdropSourceLayout(activity)
            val glass = LiquidGlassLayout(activity)
            glass.backdrop = source.backdrop
            glass.shape = object : Shape {
                override fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: android.graphics.Path) {
                    out.reset()
                    out.addOval(0f, 0f, width, height, android.graphics.Path.Direction.CW)
                }
            }
            glass.effects = { lens(12.dp, 24.dp) }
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
                fail("expected UnsupportedOperationException")
            } catch (e: UnsupportedOperationException) {
                assertEquals("Only RoundedRectangularShape or CornerBasedShape is supported in lens effects.", e.message)
            } finally {
                node.endRecording()
            }
        }
    }

    // L17
    @Test
    fun canServeRejectsDescendantsOnly() {
        onUi {
            val parent = FrameLayout(activity)
            val source = BackdropSourceLayout(activity)
            val inner = FrameLayout(activity)
            val descendant = LiquidGlassLayout(activity)
            val sibling = LiquidGlassLayout(activity)
            inner.addView(descendant)
            source.addView(inner)
            parent.addView(source)
            parent.addView(sibling)
            assertFalse("descendant", source.backdrop.canServe(descendant))
            assertFalse("the source itself", source.backdrop.canServe(source))
            assertTrue("sibling", source.backdrop.canServe(sibling))
            assertTrue("detached view", source.backdrop.canServe(LiquidGlassLayout(activity)))
            assertTrue("empty backdrop", emptyBackdrop().canServe(descendant))
        }
    }

    // L18
    @Test
    fun backdropCanBeSwappedAndClearedWhileAttached() {
        lateinit var sourceA: BackdropSourceLayout
        lateinit var sourceB: BackdropSourceLayout
        lateinit var glass: LiquidGlassLayout
        onUi {
            val root = activity.root
            root.removeAllViews()
            sourceA = BackdropSourceLayout(activity).apply {
                addView(PatternView(activity, true, seed = 1), FrameLayout.LayoutParams(-1, -2))
            }
            sourceB = BackdropSourceLayout(activity).apply {
                addView(PatternView(activity, true, seed = 2), FrameLayout.LayoutParams(-1, -2))
            }
            root.addView(sourceA, FrameLayout.LayoutParams(-1, -1))
            root.addView(sourceB, FrameLayout.LayoutParams(-1, -1))
            glass = LiquidGlassLayout(activity)
            glass.effects = { colorFilter(channelSwapFilter()) }
            root.addView(glass, glassLayoutParams())
        }
        // References: A alone and B on screen, without the glass.
        onUi {
            glass.visibility = View.INVISIBLE
            sourceB.visibility = View.INVISIBLE
        }
        awaitFrames()
        val onlyA = screenshot()
        onUi { sourceB.visibility = View.VISIBLE }
        awaitFrames()
        val onlyB = screenshot()
        onUi { glass.visibility = View.VISIBLE }
        val rect = screenRectOf(glass)
        val swappedA = swapped(onlyA, rect)
        val swappedB = swapped(onlyB, rect)
        val rawB = Bitmap.createBitmap(onlyB, rect.left, rect.top, rect.width(), rect.height())
        val local = Rect(0, 0, rect.width(), rect.height())

        fun glassRegion(): Bitmap {
            awaitFrames()
            val shot = screenshot()
            return Bitmap.createBitmap(shot, rect.left, rect.top, rect.width(), rect.height())
        }

        onUi { glass.backdrop = sourceA.backdrop }
        assertEquals("backdrop A", 0, differentPixels(glassRegion(), swappedA, local))
        onUi { glass.backdrop = sourceB.backdrop }
        assertEquals("backdrop B", 0, differentPixels(glassRegion(), swappedB, local))
        onUi { glass.backdrop = emptyBackdrop() }
        assertEquals("empty backdrop", 0, differentPixels(glassRegion(), rawB, local))

        val recordsBefore = onUiGet { glass.delegate.backdropRecordCount }
        onUi { glass.invalidate() }
        awaitFrames()
        onUi { glass.invalidate() }
        awaitFrames()
        assertEquals("empty backdrop must not record", recordsBefore, onUiGet { glass.delegate.backdropRecordCount })
    }

    private fun swapped(shot: Bitmap, rect: Rect): Bitmap {
        val region = Bitmap.createBitmap(shot, rect.left, rect.top, rect.width(), rect.height())
            .copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(region.width * region.height)
        region.getPixels(pixels, 0, region.width, 0, 0, region.width, region.height)
        for (i in pixels.indices) pixels[i] = swapRedBlue(pixels[i])
        region.setPixels(pixels, 0, region.width, 0, 0, region.width, region.height)
        return region
    }

    // L19
    @Test
    fun scrolledSourceMatchesNoGlass() {
        val scene = buildScene()
        onUi { scene.source.scrollTo(0, 300) }
        awaitFrames()
        assertEquals(300, onUiGet { scene.source.scrollY })
        assertSameAsWithoutGlass(scene.glass, "L19 different pixels")
    }

    // L31
    @Test
    fun glassSurvivesGoingToTheBackground() {
        // The channel swap makes a glass with a lost backdrop (transparent) distinguishable from a
        // working one.
        val scene = buildScene { effects = { colorFilter(channelSwapFilter()) } }
        val rect = screenRectOf(scene.glass)
        val local = Rect(0, 0, rect.width(), rect.height())
        val (before, without) = shotWithAndWithoutGlass(scene.glass)
        val expected = swapped(without, rect)
        assertEquals("L31 before", 0, differentPixels(region(before, rect), expected, local))

        scenario.moveToState(Lifecycle.State.CREATED)
        SystemClock.sleep(1500)
        scenario.moveToState(Lifecycle.State.RESUMED)
        awaitFrames(count = 6, settleMillis = 500)
        val after = screenshot()
        assertEquals("L31 after", 0, differentPixels(region(after, rect), expected, local))
    }

    // Not in the L list. A glass that is hidden and shown again must not show an empty backdrop:
    // HWUI drops the display list of a node no drawn parent references (F22). L01-style checks
    // cannot see this, because a transparent glass also matches the screen without glass.
    @Test
    fun glassShowsTheBackdropAfterBeingHidden() {
        val scene = buildScene { effects = { colorFilter(channelSwapFilter()) } }
        val rect = screenRectOf(scene.glass)
        val local = Rect(0, 0, rect.width(), rect.height())
        val (before, without) = shotWithAndWithoutGlass(scene.glass)
        val expected = swapped(without, rect)
        assertEquals("before hiding", 0, differentPixels(region(before, rect), expected, local))
        // shotWithAndWithoutGlass hid the glass and showed it again.
        awaitFrames()
        assertEquals("after showing again", 0, differentPixels(region(screenshot(), rect), expected, local))
        onUi { scene.glass.visibility = View.GONE }
        awaitFrames()
        onUi { scene.glass.visibility = View.VISIBLE }
        awaitFrames()
        assertEquals("after GONE and VISIBLE", 0, differentPixels(region(screenshot(), rect), expected, local))
    }

    private fun region(shot: Bitmap, rect: Rect): Bitmap =
        Bitmap.createBitmap(shot, rect.left, rect.top, rect.width(), rect.height())
}

private val ViewGroup.delegateForTest: BackdropSourceDelegate
    get() = (this as BackdropSourceLayout).delegate
