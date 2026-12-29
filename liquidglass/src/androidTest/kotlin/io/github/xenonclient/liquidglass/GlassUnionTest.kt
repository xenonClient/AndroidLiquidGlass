package io.github.xenonclient.liquidglass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.golden.GoldenReport
import io.github.xenonclient.liquidglass.golden.GoldenTest
import io.github.xenonclient.liquidglass.golden.Metrics
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.internal.PaneField
import io.github.xenonclient.liquidglass.internal.PaneSDF
import io.github.xenonclient.liquidglass.internal.UnionShadersApi33
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.GlassPane
import io.github.xenonclient.liquidglass.shapes.GlassUnion
import io.github.xenonclient.liquidglass.shapes.RoundedCornerStyle
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** `GlassUnion` on a device: against the shapes it generalizes, and against its Kotlin distance function. */
@RunWith(AndroidJUnit4::class)
class GlassUnionTest {

    private lateinit var scenario: ActivityScenario<TestActivity>
    private lateinit var activity: TestActivity
    private lateinit var source: BackdropSourceLayout

    private val hostLeft = 100
    private val hostTop = 500
    private val hostWidth = 900
    private val hostHeight = 300

    @Before
    fun setUp() {
        assumeTrue(android.os.Build.VERSION.SDK_INT >= 33)
        scenario = launchTestActivity()
        activity = scenario.activity()
        onUi {
            source = BackdropSourceLayout(activity)
            source.addView(PatternView(activity, cells = true, patternHeight = 3000), FrameLayout.LayoutParams(-1, -1))
            activity.root.clipChildren = false
            activity.root.addView(source, FrameLayout.LayoutParams(-1, -1))
        }
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    private fun params(left: Int, top: Int, width: Int, height: Int) = FrameLayout.LayoutParams(width, height).apply {
        leftMargin = left
        topMargin = top
    }

    private fun glass(configure: LiquidGlassLayout.() -> Unit) = LiquidGlassLayout(activity).apply {
        backdrop = source.backdrop
        configure()
    }

    /** Shows [views] over the source and returns the screen around the host's place. */
    private fun shoot(views: List<Pair<View, FrameLayout.LayoutParams>>): Bitmap {
        onUi { views.forEach { (view, params) -> activity.root.addView(view, params) } }
        awaitFrames(6)
        val shot = screenshot()
        val root = screenRectOfRoot(activity)
        onUi { views.forEach { (view, _) -> activity.root.removeView(view) } }
        return Bitmap.createBitmap(shot, root.left, root.top + hostTop - SHOT_MARGIN, minOf(shot.width - root.left, hostLeft + hostWidth + SHOT_MARGIN), hostHeight + 2 * SHOT_MARGIN)
    }

    private fun assertSame(label: String, expected: Bitmap, actual: Bitmap, max: Int) {
        val metrics = Metrics.of(expected, actual)
        android.util.Log.i("GlassUnionTest", "$label $metrics")
        GoldenReport.write("GlassUnionTest-" + label.replace(Regex("[^a-z0-9]+"), "-"), expected, actual, metrics)
        assertTrue("$label: $metrics", metrics.max <= max)
    }

    private fun hostParams() = params(hostLeft, hostTop, hostWidth, hostHeight)

    @Test
    fun onePaneIsARoundedRectangle() {
        val radius = 90f
        val density = activity.resources.displayMetrics.density
        for (depth in listOf(false, true)) for (dispersion in listOf(false, true)) {
            fun LiquidGlassLayout.decorate() {
                effects = {
                    vibrancy()
                    lens(36f, 72f, depth, dispersion)
                }
                highlight = if (dispersion) Highlight.Ambient else Highlight.Default
                shadow = Shadow.Default
                innerShadow = InnerShadow.Default
            }
            val expected = shoot(listOf(onUiGet {
                glass {
                    shape = RoundedRectangle((radius / density).dp, RoundedCornerStyle.Circular)
                    decorate()
                }
            } to hostParams()))
            val actual = shoot(listOf(onUiGet {
                glass {
                    shape = GlassUnion(listOf(GlassPane(0f, 0f, hostWidth.toFloat(), hostHeight.toFloat(), radius)), 18f)
                    decorate()
                }
            } to hostParams()))
            assertSame("one pane, depth=$depth dispersion=$dispersion", expected, actual, max = 2)
        }
    }

    /** The row at rest: 24 px apart with a spacing of 18 is three glasses, not one. */
    @Test
    fun panesApartAreSeparateGlasses() {
        val density = activity.resources.displayMetrics.density
        val panes = listOf(Rect(0, 80, 140, 220), Rect(164, 80, 736, 220), Rect(760, 80, 900, 220))
        fun LiquidGlassLayout.decorate() {
            effects = {
                vibrancy()
                lens(36f, 72f)
            }
            highlight = Highlight.Default
        }
        val expected = shoot(panes.map { pane ->
            onUiGet {
                glass {
                    shape = RoundedRectangle((70f / density).dp, RoundedCornerStyle.Circular)
                    decorate()
                }
            } to params(hostLeft + pane.left, hostTop + pane.top, pane.width(), pane.height())
        })
        val union = GlassUnion(panes.map { GlassPane(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat(), 70f) }, 18f)
        val actual = shoot(listOf(onUiGet {
            glass {
                shape = union
                decorate()
            }
        } to hostParams()))
        // The GPU covers the edge pixels of a path a little differently from those of a round
        // rect. Everywhere else the two are the same.
        val metrics = Metrics.of(expected, actual)
        android.util.Log.i("GlassUnionTest", "three panes apart $metrics")
        GoldenReport.write("GlassUnionTest-three-panes-apart", expected, actual, metrics)
        assertTrue("$metrics", metrics.mean <= GoldenTest.MEAN_LIMIT && metrics.over8 <= GoldenTest.OVER_8_LIMIT)
        for (y in 0 until actual.height) for (x in 0 until actual.width) {
            if (Metrics.d(expected.getPixel(x, y), actual.getPixel(x, y)) <= 2) continue
            val distance = union.field.distance(x - hostLeft + 0.5f, y - SHOT_MARGIN + 0.5f)
            // The rim is 2 px wide with a blur of 1.
            assertTrue("($x, $y) is $distance px from the edge", distance > -6f && distance < 1.5f)
        }
    }

    @Test
    fun aUnionWithoutPanesDrawsNothing() {
        val expected = shoot(emptyList())
        val actual = shoot(listOf(onUiGet {
            glass {
                shape = GlassUnion(emptyList(), 18f)
                effects = { lens(36f, 72f) }
                highlight = Highlight.Default
                shadow = Shadow.Default
                onDrawSurface = { it.drawColor(Color.RED) }
                addView(View(activity).apply { setBackgroundColor(Color.GREEN) }, FrameLayout.LayoutParams(-1, -1))
            }
        } to hostParams()))
        assertSame("no panes", expected, actual, max = 0)
    }

    /** Draws the distance and the first pane's weight as colors, a quarter of a pixel per step. */
    private class FieldView(context: Context, private val field: PaneField) : View(context) {
        private val shader = RuntimeShader(
            """
$PaneSDF

half4 main(float2 coord) {
    float sd = 1000000.0;
    float first = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i >= paneCount) break;
        float2 merged = mergePane(sd, sdPane(coord - paneRects[i].xy, paneRects[i].zw, paneCorners[i].x), paneCorners[i].y);
        sd = merged.x;
        first = mix(first, i == 0 ? 1.0 : 0.0, merged.y);
    }
    return half4(half(clamp((sd * 4.0 + 128.0) / 255.0, 0.0, 1.0)), half(first), 0.0, 1.0);
}"""
        )
        private val paint = Paint().also { it.shader = shader }

        override fun onDraw(canvas: Canvas) {
            UnionShadersApi33.setPanes(shader, field)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
    }

    /** The outline is traced with the Kotlin function and the refraction drawn with the shader's. */
    @Test
    fun theShaderComputesTheSameDistance() {
        val layouts = listOf(
            listOf(GlassPane(10f, 80f, 150f, 220f, 70f), GlassPane(159f, 80f, 700f, 220f, 70f), GlassPane(690f, 60f, 860f, 230f, 40f)),
            listOf(GlassPane(100f, 40f, 500f, 200f, 60f), GlassPane(420f, 120f, 800f, 280f, 20f), GlassPane(440f, 180f, 480f, 220f, 20f))
        )
        for (panes in layouts) {
            val field = GlassUnion(panes, 18f).field
            val view = onUiGet { FieldView(activity, field) }
            onUi { activity.root.addView(view, hostParams()) }
            awaitFrames(6)
            val shot = screenshot()
            val rect = screenRectOf(view)
            onUi { activity.root.removeView(view) }
            val weights = FloatArray(8)
            var worstDistance = 0f
            var worstWeight = 0f
            for (y in 0 until hostHeight step 3) for (x in 0 until hostWidth step 3) {
                val sd = field.distance(x + 0.5f, y + 0.5f)
                if (sd * 4f !in -126f..126f) continue
                val pixel = shot.getPixel(rect.left + x, rect.top + y)
                worstDistance = maxOf(worstDistance, kotlin.math.abs((Color.red(pixel) - 128f) / 4f - sd))
                field.weights(x + 0.5f, y + 0.5f, weights)
                worstWeight = maxOf(worstWeight, kotlin.math.abs(Color.green(pixel) / 255f - weights[0]))
            }
            android.util.Log.i("GlassUnionTest", "field: distance off by $worstDistance px, weight by $worstWeight")
            assertTrue("distance off by $worstDistance px", worstDistance <= 0.3f)
            assertTrue("weight off by $worstWeight", worstWeight <= 0.02f)
        }
    }

    @Test
    fun onlyChangesAreRecorded() {
        fun union(left: Float, tint: Int) = GlassUnion(
            listOf(GlassPane(0f, 80f, 140f, 220f, 70f), GlassPane(left, 80f, 736f, 220f, 70f, tint)), 18f
        )
        val glass = onUiGet {
            glass {
                shape = union(149f, Color.TRANSPARENT)
                effects = { lens(36f, 72f) }
                highlight = Highlight.Default
                shadow = Shadow.Default
            }
        }
        onUi { activity.root.addView(glass, hostParams()) }
        awaitFrames(6)
        fun counts() = onUiGet { glass.delegate.backdropRecordCount to glass.delegate.decorationRecordCount }

        val before = counts()
        repeat(5) {
            onUi { glass.shape = union(149f, Color.TRANSPARENT) }
            awaitFrames(1, 0)
        }
        awaitFrames()
        assertEquals("an equal union records nothing", before, counts())

        onUi { glass.shape = union(149f, Color.RED) }
        awaitFrames()
        val tinted = counts()
        assertTrue("a tint is drawn", tinted.first > before.first)
        assertEquals("a tint leaves the shadow and the highlight", before.second, tinted.second)

        onUi { glass.shape = union(152f, Color.RED) }
        awaitFrames()
        assertTrue("a moved pane has a new outline", counts().second > tinted.second)
    }

    private companion object {
        /** How much of the screen around the host is compared. */
        const val SHOT_MARGIN = 90
    }
}
