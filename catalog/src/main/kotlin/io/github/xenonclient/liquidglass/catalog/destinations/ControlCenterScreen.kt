package io.github.xenonclient.liquidglass.catalog.destinations

import android.annotation.TargetApi
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.BackdropDemoScaffold
import io.github.xenonclient.liquidglass.catalog.ClippedBox
import io.github.xenonclient.liquidglass.catalog.FlightIconView
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.MainActivity
import io.github.xenonclient.liquidglass.catalog.WRAP
import io.github.xenonclient.liquidglass.catalog.column
import io.github.xenonclient.liquidglass.catalog.components.ComposePaintFlags
import io.github.xenonclient.liquidglass.catalog.dp
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.linearParams
import io.github.xenonclient.liquidglass.catalog.onInsets
import io.github.xenonclient.liquidglass.catalog.row
import io.github.xenonclient.liquidglass.catalog.systemBarsRect
import io.github.xenonclient.liquidglass.catalog.utils.Animatable
import io.github.xenonclient.liquidglass.catalog.utils.CubicBezierEasing
import io.github.xenonclient.liquidglass.catalog.utils.Draggable
import io.github.xenonclient.liquidglass.catalog.utils.ProgressConverter
import io.github.xenonclient.liquidglass.catalog.utils.SpringSpec
import io.github.xenonclient.liquidglass.catalog.utils.UISensor
import io.github.xenonclient.liquidglass.catalog.utils.color
import io.github.xenonclient.liquidglass.catalog.utils.fastCoerceIn
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.highlight.HighlightStyle
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle
import kotlin.math.roundToInt

private val EaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)

/**
 * The original `destinations/ControlCenterContent.kt`: 11 glasses that slide in as the background
 * is dragged down, with highlights lit from the accelerometer's direction.
 */
fun createControlCenter(activity: MainActivity): View {
    val accentColor = if (activity.isLightTheme) color(0xFF0088FF) else color(0xFF0091FF)
    val containerColor = Color.BLACK.withAlpha(0.05f)
    val dimColor = Color.BLACK.withAlpha(0.4f)

    val itemSpacing = 16f
    val itemSize = 68f
    val itemTwoSpanSize = itemSize * 2 + itemSpacing
    val itemShape = RoundedRectangle((itemSize / 2f).dp)
    val innerItemSize = 56f
    val innerItemIconScale = 0.8f
    val inactiveItemColor = Color.WHITE.withAlpha(0.2f)
    val activeItemColor = accentColor
    val maxDragHeight = 1000f

    val enterProgressAnimation = Animatable(1f, 0.01f)
    val safeEnterProgressAnimation = Animatable(1f, 0.01f)
    fun progress(): Float {
        val progress = enterProgressAnimation.value
        return when {
            progress < 0f -> ProgressConverter.Default.convert(progress)
            progress <= 1f -> progress
            else -> 1f + ProgressConverter.Default.convert(progress - 1f)
        }
    }

    val uiSensor = UISensor(activity)
    val glasses = ArrayList<LiquidGlassLayout>()
    val spacers = ArrayList<Pair<View, Float>>()
    lateinit var dim: View
    lateinit var image: ImageView

    fun glassHighlight() = Highlight(style = HighlightStyle.Default(angle = uiSensor.gravityAngle, falloff = 2f))

    fun glass(withSurface: Boolean = true): LiquidGlassLayout {
        val glass = LiquidGlassLayout(activity)
        glass.shape = itemShape
        glass.effects = {
            val progress = safeEnterProgressAnimation.value
            vibrancy()
            lens(
                24f.dp.toPx() * progress,
                48f.dp.toPx() * progress,
                depthEffect = true
            )
        }
        glass.highlight = glassHighlight()
        glass.shadow = null
        if (withSurface) {
            val paint = Paint(ComposePaintFlags).apply { color = containerColor }
            glass.onDrawSurface = { it.drawRect(0f, 0f, glass.width.toFloat(), glass.height.toFloat(), paint) }
        }
        glasses += glass
        return glass
    }

    fun icon(scale: Float = 1f): View = FlightIconView(activity, Color.WHITE).apply {
        scaleX = scale
        scaleY = scale
    }

    fun applyProgress() {
        val progress = progress()
        val safeProgress = safeEnterProgressAnimation.value
        for (glass in glasses) {
            // glassLayer
            glass.translationY = -activity.dp(48f) * (1f - progress)
            glass.alpha = EaseIn.transform(safeProgress)
            val stretch = 0.1f * (progress - 1f).coerceAtLeast(0f)
            glass.scaleX = 1f / (1f + stretch)
            glass.scaleY = 1f + stretch
            glass.invalidateEffects()
        }
        for ((spacer, extra) in spacers) {
            val height = activity.dpi(itemSpacing) + (activity.dp(extra) * (progress - 1f).coerceAtLeast(0f)).roundToInt()
            if (spacer.layoutParams.height != height) {
                spacer.layoutParams.height = height
                spacer.requestLayout()
            }
        }
        // The background: drawWithContent { dim } and graphicsLayer { blur }.
        dim.setBackgroundColor(dimColor.withAlpha(0.4f * safeProgress))
        if (Build.VERSION.SDK_INT >= 31) {
            Blur31.set(image, activity.dp(4f) * safeProgress)
        }
    }
    enterProgressAnimation.onValueChanged = { applyProgress() }
    safeEnterProgressAnimation.onValueChanged = { applyProgress() }
    uiSensor.onChanged = { glasses.forEach { it.highlight = glassHighlight() } }

    return BackdropDemoScaffold(
        activity,
        imageModifier = { source, sourceImage ->
            image = sourceImage
            dim = View(activity)
            source.addView(dim, frameParams(MATCH, MATCH))
            Draggable(source, vertical = true, onDelta = { _, delta ->
                val targetProgress = enterProgressAnimation.value + delta / maxDragHeight
                enterProgressAnimation.snapTo(targetProgress)
                safeEnterProgressAnimation.snapTo(targetProgress.fastCoerceIn(0f, 1f))
            }, onStopped = { _, velocity ->
                val targetProgress = when {
                    velocity < 0f -> 0f
                    velocity > 0f -> 1f
                    else -> if (enterProgressAnimation.value < 0.5f) 0f else 1f
                }
                enterProgressAnimation.animateTo(
                    targetProgress,
                    if (targetProgress > 0.5f) SpringSpec(0.5f, 300f, 0.5f / maxDragHeight)
                    else SpringSpec(1f, 300f, 0.01f),
                    initialVelocity = velocity / maxDragHeight
                )
                safeEnterProgressAnimation.animateTo(targetProgress, SpringSpec(1f, 300f, 0.01f))
            })
        }
    ) { container, backdrop ->
        fun spacer(extra: Float): View = View(activity).apply {
            layoutParams = linearParams(MATCH, activity.dpi(itemSpacing))
            spacers += this to extra
        }

        fun rowOf(vararg views: Pair<View, Pair<Float, Float>>): LinearLayout =
            activity.row(spacing = itemSpacing, gravity = Gravity.CENTER_VERTICAL).apply {
                views.forEach { (view, size) -> addView(view, linearParams(activity.dpi(size.first), activity.dpi(size.second))) }
            }

        fun item(withIcon: Boolean): View = glass().apply { if (withIcon) addView(icon(), frameParams(MATCH, MATCH)) }

        val column = activity.column(gravity = Gravity.CENTER_HORIZONTAL)

        // Row 1: the tile with three inner items, and an empty tile.
        val bigTile = glass()
        val inner = FrameLayout(activity)
        fun innerItem(color: Int, gravity: Int) {
            val circle = ClippedBox(activity, Capsule(), color)
            circle.addView(icon(innerItemIconScale), frameParams(MATCH, MATCH))
            inner.addView(circle, frameParams(activity.dpi(innerItemSize), activity.dpi(innerItemSize), gravity))
        }
        innerItem(inactiveItemColor, Gravity.TOP or Gravity.START)
        innerItem(activeItemColor, Gravity.TOP or Gravity.END)
        innerItem(activeItemColor, Gravity.BOTTOM or Gravity.START)
        bigTile.addView(inner, frameParams(MATCH, MATCH).apply {
            setMargins(activity.dpi(itemSpacing), activity.dpi(itemSpacing), activity.dpi(itemSpacing), activity.dpi(itemSpacing))
        })
        // Rows are as wide as their content, so that the column centers them.
        column.addView(
            rowOf(bigTile to (itemTwoSpanSize to itemTwoSpanSize), glass() to (itemTwoSpanSize to itemTwoSpanSize)),
            linearParams(WRAP, WRAP)
        )
        column.addView(spacer(32f))

        // Row 2.
        val leftColumn = activity.column()
        leftColumn.addView(rowOf(item(true) to (itemSize to itemSize), item(true) to (itemSize to itemSize)), linearParams(WRAP, WRAP))
        leftColumn.addView(spacer(16f))
        leftColumn.addView(glass(withSurface = false), linearParams(activity.dpi(itemTwoSpanSize), activity.dpi(itemSize)))
        val rightRow = rowOf(glass() to (itemSize to itemTwoSpanSize), glass() to (itemSize to itemTwoSpanSize))
        column.addView(activity.row(spacing = itemSpacing, gravity = Gravity.CENTER).apply {
            addView(leftColumn, linearParams(WRAP, WRAP))
            addView(rightRow, linearParams(WRAP, WRAP))
        }, linearParams(WRAP, WRAP))
        column.addView(spacer(32f))

        // Row 3.
        val rightColumn = activity.column()
        rightColumn.addView(rowOf(item(true) to (itemSize to itemSize), item(true) to (itemSize to itemSize)), linearParams(WRAP, WRAP))
        rightColumn.addView(spacer(16f))
        rightColumn.addView(rowOf(item(true) to (itemSize to itemSize)), linearParams(WRAP, WRAP))
        column.addView(activity.row(spacing = itemSpacing, gravity = Gravity.CENTER_VERTICAL).apply {
            addView(glass(), linearParams(activity.dpi(itemTwoSpanSize), activity.dpi(itemTwoSpanSize)))
            addView(rightColumn, linearParams(WRAP, WRAP))
        }, linearParams(WRAP, WRAP))

        glasses.forEach { it.backdrop = backdrop }
        container.addView(column, frameParams(MATCH, MATCH))
        column.onInsets { insets ->
            // padding(top = 80.dp).systemBarsPadding().displayCutoutPadding()
            val bars = insets.systemBarsRect(includeCutout = true)
            column.setPadding(bars.left, activity.dpi(80f) + bars.top, bars.right, bars.bottom)
        }
        column.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = uiSensor.start()
            override fun onViewDetachedFromWindow(v: View) = uiSensor.stop()
        })
        applyProgress()
    }
}

@TargetApi(31)
private object Blur31 {
    fun set(view: View, radius: Float) {
        // graphicsLayer { if (blurRadius > 0f) renderEffect = BlurEffect(r, r) }, Clamp edges.
        view.setRenderEffect(if (radius > 0f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP) else null)
    }
}
