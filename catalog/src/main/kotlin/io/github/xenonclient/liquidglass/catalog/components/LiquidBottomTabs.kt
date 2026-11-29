package io.github.xenonclient.liquidglass.catalog.components

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.BackdropSourceLayout
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.column
import io.github.xenonclient.liquidglass.catalog.dp
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.linearParams
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.WRAP
import io.github.xenonclient.liquidglass.catalog.row
import io.github.xenonclient.liquidglass.catalog.utils.Animatable
import io.github.xenonclient.liquidglass.catalog.utils.DampedDragAnimation
import io.github.xenonclient.liquidglass.catalog.utils.EaseOut
import io.github.xenonclient.liquidglass.catalog.utils.InteractiveHighlight
import io.github.xenonclient.liquidglass.catalog.utils.SpringSpec
import io.github.xenonclient.liquidglass.catalog.utils.addTouchHandler
import io.github.xenonclient.liquidglass.catalog.utils.color
import io.github.xenonclient.liquidglass.catalog.utils.fastCoerceIn
import io.github.xenonclient.liquidglass.catalog.utils.lerp
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.combinedBackdrop
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.Capsule
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * The original `components/LiquidBottomTabs.kt`. Three glasses, bottom to top:
 *
 * 1. The visible tab row: a glass over the backdrop.
 * 2. A tinted copy of the row inside an `alpha = 0` source container: never seen directly, but
 *    recorded, so it can be shown elsewhere.
 * 3. The thumb: a glass over the backdrop combined with the tinted row, so the tabs under it
 *    appear tinted.
 *
 * [content] creates the tabs of one row; it is called once per row. Its argument is the scale the
 * tabs of that row should take (the original's `LocalLiquidBottomTabScale`).
 * The caller owns the selection: call [onSelectedTabIndexChanged] after `selectedTabIndex()` changes.
 */
class LiquidBottomTabs(
    context: Context,
    private val selectedTabIndex: () -> Int,
    private val onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    private val tabsCount: Int,
    content: (scale: () -> Float) -> List<View>
) : FrameLayout(context) {

    private val isLightTheme = context.isLightTheme
    private val accentColor = if (isLightTheme) color(0xFF0088FF) else color(0xFF0091FF)
    private val containerColor = if (isLightTheme) color(0xFFFAFAFA, 0.4f) else color(0xFF121212, 0.4f)

    private val tabWidth: Float get() = (width.toFloat() - dp(8f)) / tabsCount

    private val offsetAnimation = Animatable(0f, 0.01f).apply { onValueChanged = { applyAnimation() } }
    private val panelOffset: Float
        get() {
            val fraction = (offsetAnimation.value / width.coerceAtLeast(1)).fastCoerceIn(-1f, 1f)
            return dp(4f) * fraction.sign * EaseOut.transform(abs(fraction))
        }

    private var currentIndex = selectedTabIndex()
        set(value) {
            if (field == value) return
            field = value
            // snapshotFlow { currentIndex }.drop(1).collectLatest { ... }
            dampedDragAnimation.animateToValue(value.toFloat())
            onTabSelected(value)
        }

    private val dampedDragAnimation: DampedDragAnimation = DampedDragAnimation(
        initialValue = selectedTabIndex().toFloat(),
        valueRange = 0f..(tabsCount - 1).toFloat(),
        visibilityThreshold = 0.001f,
        initialScale = 1f,
        pressedScale = 78f / 56f,
        onDragStarted = { _, _ -> },
        onDragStopped = {
            val targetIndex = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
            currentIndex = targetIndex
            animateToValue(targetIndex.toFloat())
            offsetAnimation.animateTo(0f, SpringSpec(1f, 300f, 0.5f))
        },
        onDrag = { _, _, dx, _ ->
            updateValue((targetValue + dx / tabWidth).fastCoerceIn(0f, (tabsCount - 1).toFloat()))
            offsetAnimation.snapTo(offsetAnimation.value + dx)
        },
        onUpdate = { applyAnimation() }
    )

    private val interactiveHighlight = InteractiveHighlight(
        position = { _, height, _, _ ->
            PointF((dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset, height / 2f)
        },
        onUpdate = { applyAnimation() }
    )

    private val surfacePaint = Paint(ComposePaintFlags).apply { color = containerColor }

    private val tabsRow = LiquidGlassLayout(context)
    private val tintedSource = BackdropSourceLayout(context)
    private val tintedRow = LiquidGlassLayout(context)
    private val tintedTabs: List<View>
    private val thumb = LiquidGlassLayout(context)

    private val thumbPaint = Paint(ComposePaintFlags)
    private val thumbPaint2 = Paint(ComposePaintFlags)

    init {
        clipChildren = false

        // 1. The visible row.
        tabsRow.backdrop = backdrop
        tabsRow.shape = Capsule()
        tabsRow.effects = {
            vibrancy()
            blur(8f.dp.toPx())
            lens(24f.dp.toPx(), 24f.dp.toPx())
        }
        // drawBackdrop's defaults: highlight = Highlight.Default, shadow = Shadow.Default.
        tabsRow.highlight = Highlight.Default
        tabsRow.shadow = Shadow.Default
        tabsRow.onDrawSurface = { canvas ->
            canvas.drawRect(0f, 0f, tabsRow.width.toFloat(), tabsRow.height.toFloat(), surfacePaint)
            interactiveHighlight.draw(canvas, tabsRow.width.toFloat(), tabsRow.height.toFloat())
        }
        val rowContent = context.row(gravity = Gravity.CENTER_VERTICAL).apply {
            setPadding(dpi(4f), dpi(4f), dpi(4f), dpi(4f))
        }
        content { 1f }.forEach { rowContent.addView(it, linearParams(0, MATCH, 1f)) }
        tabsRow.addView(rowContent, frameParams(MATCH, MATCH))
        addView(tabsRow, frameParams(MATCH, dpi(64f), Gravity.CENTER_VERTICAL))

        // 2. The tinted row, recorded but transparent.
        tintedSource.alpha = 0f
        tintedSource.clipChildren = false
        tintedRow.backdrop = backdrop
        tintedRow.shape = Capsule()
        tintedRow.effects = {
            val progress = dampedDragAnimation.pressProgress
            vibrancy()
            blur(8f.dp.toPx())
            lens(
                24f.dp.toPx() * progress,
                24f.dp.toPx() * progress
            )
        }
        // drawBackdrop's default shadow; the highlight is set per frame.
        tintedRow.shadow = Shadow.Default
        tintedRow.onDrawSurface = { canvas ->
            canvas.drawRect(0f, 0f, tintedRow.width.toFloat(), tintedRow.height.toFloat(), surfacePaint)
            interactiveHighlight.draw(canvas, tintedRow.width.toFloat(), tintedRow.height.toFloat())
        }
        val tintedContent = context.row(gravity = Gravity.CENTER_VERTICAL).apply {
            setPadding(dpi(4f), 0, dpi(4f), 0)
            // graphicsLayer(colorFilter = ColorFilter.tint(accentColor))
            setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply {
                colorFilter = PorterDuffColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
            })
        }
        tintedTabs = content { lerp(1f, 1.2f, dampedDragAnimation.pressProgress) }
        tintedTabs.forEach { tintedContent.addView(it, linearParams(0, MATCH, 1f)) }
        tintedRow.addView(tintedContent, frameParams(MATCH, MATCH))
        tintedSource.addView(tintedRow, frameParams(MATCH, MATCH))
        addView(tintedSource, frameParams(MATCH, dpi(56f), Gravity.CENTER_VERTICAL))

        // 3. The thumb.
        thumb.backdrop = combinedBackdrop(backdrop, tintedSource.backdrop)
        thumb.shape = Capsule()
        thumb.effects = {
            val progress = dampedDragAnimation.pressProgress
            lens(
                10f.dp.toPx() * progress,
                14f.dp.toPx() * progress,
                chromaticAberration = true
            )
        }
        thumb.onDrawSurface = { canvas ->
            val progress = dampedDragAnimation.pressProgress
            val base = if (isLightTheme) Color.BLACK.withAlpha(0.1f) else Color.WHITE.withAlpha(0.1f)
            thumbPaint.color = base.withAlpha(0.1f * (1f - progress))
            canvas.drawRect(0f, 0f, thumb.width.toFloat(), thumb.height.toFloat(), thumbPaint)
            thumbPaint2.color = Color.BLACK.withAlpha(0.03f * progress)
            canvas.drawRect(0f, 0f, thumb.width.toFloat(), thumb.height.toFloat(), thumbPaint2)
        }
        addView(thumb, frameParams(0, dpi(56f), Gravity.CENTER_VERTICAL or Gravity.START).apply {
            leftMargin = dpi(4f)
        })
        interactiveHighlight.attachGestureTo(thumb)
        dampedDragAnimation.attachTo(thumb)

        applyAnimation()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val params = thumb.layoutParams
        params.width = ((width - dp(8f)) / tabsCount).roundToInt()
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    // After the children are laid out: the positions depend on their sizes.
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        applyAnimation()
    }

    /** `LaunchedEffect(selectedTabIndex)`: follows an outside change of the selection. */
    fun onSelectedTabIndexChanged() {
        currentIndex = selectedTabIndex()
    }

    private fun applyAnimation() {
        val progress = dampedDragAnimation.pressProgress
        val panelOffset = panelOffset

        tabsRow.translationX = panelOffset
        val rowWidth = tabsRow.width.toFloat()
        if (rowWidth > 0f) {
            val scale = lerp(1f, 1f + dp(16f) / rowWidth, progress)
            tabsRow.scaleX = scale
            tabsRow.scaleY = scale
        }

        tintedRow.translationX = panelOffset
        tintedRow.highlight = Highlight.Default.copy(alpha = progress)
        tintedRow.invalidateEffects()
        val tabScale = lerp(1f, 1.2f, progress)
        tintedTabs.forEach {
            it.scaleX = tabScale
            it.scaleY = tabScale
        }

        thumb.translationX = dampedDragAnimation.value * tabWidth + panelOffset
        var scaleX = dampedDragAnimation.scaleX
        var scaleY = dampedDragAnimation.scaleY
        val velocity = dampedDragAnimation.velocity / 10f
        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
        thumb.scaleX = scaleX
        thumb.scaleY = scaleY
        thumb.highlight = Highlight.Default.copy(alpha = progress)
        thumb.shadow = Shadow(alpha = progress)
        thumb.innerShadow = InnerShadow(radius = 8f.dp * progress, alpha = progress)
        thumb.invalidateEffects()

        tabsRow.invalidate()
        tintedRow.invalidate()
        thumb.invalidate()
    }
}

/**
 * The original `LiquidBottomTab`: a vertically centered column (2 dp spacing) that fills its share
 * of the row and scales by [scale].
 */
fun liquidBottomTab(context: Context, onClick: () -> Unit, scale: () -> Float, children: List<View>): View =
    context.column(spacing = 2f, gravity = Gravity.CENTER).apply {
        val s = scale()
        scaleX = s
        scaleY = s
        isClickable = true
        setOnClickListener { onClick() }
        // Column(horizontalAlignment = CenterHorizontally): children keep their own width.
        children.forEach { child ->
            addView(child, child.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(WRAP, WRAP))
        }
    }
