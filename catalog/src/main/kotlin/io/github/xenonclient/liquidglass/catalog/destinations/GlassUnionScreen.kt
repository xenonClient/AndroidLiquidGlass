package io.github.xenonclient.liquidglass.catalog.destinations

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.BackdropDemoScaffold
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.MainActivity
import io.github.xenonclient.liquidglass.catalog.WRAP
import io.github.xenonclient.liquidglass.catalog.column
import io.github.xenonclient.liquidglass.catalog.components.ComposePaintFlags
import io.github.xenonclient.liquidglass.catalog.components.LiquidButton
import io.github.xenonclient.liquidglass.catalog.components.LiquidSlider
import io.github.xenonclient.liquidglass.catalog.dp
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.linearParams
import io.github.xenonclient.liquidglass.catalog.onInsets
import io.github.xenonclient.liquidglass.catalog.systemBarsRect
import io.github.xenonclient.liquidglass.catalog.text
import io.github.xenonclient.liquidglass.catalog.utils.DragGestureInspector
import io.github.xenonclient.liquidglass.catalog.utils.addTouchHandler
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.GlassPane
import io.github.xenonclient.liquidglass.shapes.GlassUnion
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle

/**
 * `GlassUnion`, which the original catalog does not have: two circles and a capsule to drag
 * together and apart, with their spacing and the tint of the right circle on sliders.
 *
 * "Three glasses" draws the same panes as three glasses that cannot merge, and "Move background"
 * keeps the backdrop moving; together they are what `catalog-compare.sh --perf` measures. Both can
 * be set from the intent: `--ez separate true`, `--ez moving true`. `--ei height 72` makes the glass
 * that many dp high instead of 200, and `--ez bare true` leaves out the sliders and their glasses.
 */
fun createGlassUnion(activity: MainActivity): View {
    var spacingDp = 6f
    var tintHue = 0f
    var isSeparate = activity.intent.getBooleanExtra("separate", false)
    var isMoving = activity.intent.getBooleanExtra("moving", false)

    return BackdropDemoScaffold(activity) { container, backdrop ->
        val panes = UnionPanes(activity, backdrop)

        fun update() {
            panes.spacing = activity.dp(spacingDp)
            panes.tint = if (tintHue <= 0f) Color.TRANSPARENT else Color.HSVToColor(floatArrayOf(tintHue, 0.85f, 1f))
            panes.isSeparate = isSeparate
            panes.update()
        }

        val panesParams = frameParams(MATCH, activity.dpi(activity.intent.getIntExtra("height", 200).toFloat()), Gravity.TOP)
        container.addView(panes, panesParams)

        val sheet = LiquidGlassLayout(activity)
        sheet.backdrop = backdrop
        sheet.shape = RoundedRectangle(32f.dp)
        sheet.effects = {
            vibrancy()
            blur(4f.dp)
            lens(16f.dp, 32f.dp)
        }
        sheet.highlight = Highlight.Plain
        sheet.shadow = Shadow.Default
        val sheetSurface = Paint(ComposePaintFlags).apply { color = Color.WHITE.withAlpha(0.5f) }
        sheet.onDrawSurface = { it.drawRect(0f, 0f, sheet.width.toFloat(), sheet.height.toFloat(), sheetSurface) }
        sheet.clipChildren = false
        val sheetColumn = activity.column(spacing = 16f, gravity = Gravity.CENTER_HORIZONTAL).apply {
            setPadding(dpi(24f), dpi(24f), dpi(24f), dpi(24f))
        }
        fun addSlider(label: String, range: ClosedFloatingPointRange<Float>, get: () -> Float, set: (Float) -> Unit) {
            val group = activity.column(spacing = 8f)
            group.addView(activity.text(label, Color.BLACK, 14f), linearParams(WRAP, WRAP))
            lateinit var slider: LiquidSlider
            slider = LiquidSlider(
                activity,
                value = get,
                onValueChange = { value ->
                    set(value)
                    slider.onValueChanged()
                    update()
                },
                valueRange = range,
                visibilityThreshold = 0.01f,
                backdrop = sheet.exportedBackdrop
            )
            group.addView(slider, linearParams(MATCH, activity.dpi(24f)))
            sheetColumn.addView(group, linearParams(MATCH, WRAP))
        }
        addSlider("Spacing", 0f..48f, { spacingDp }, { spacingDp = it })
        addSlider("Tint", 0f..360f, { tintHue }, { tintHue = it })
        sheet.addView(sheetColumn, frameParams(MATCH, WRAP))
        val sheetParams = frameParams(MATCH, WRAP, Gravity.BOTTOM)
        if (!activity.intent.getBooleanExtra("bare", false)) container.addView(sheet, sheetParams)

        val image = (container as BackdropDemoScaffold).image
        val movement = ValueAnimator.ofFloat(-1f, 1f).apply {
            duration = 1500
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
            addUpdateListener { image.translationY = it.animatedValue as Float * activity.dp(80f) }
        }
        // The image must not show its edge while it moves.
        image.scaleX = 1.3f
        image.scaleY = 1.3f
        fun updateMovement() {
            if (isMoving && !movement.isStarted) movement.start()
            if (!isMoving && movement.isStarted) movement.cancel()
        }
        container.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = updateMovement()
            override fun onViewDetachedFromWindow(v: View) = movement.cancel()
        })

        fun modeText() = if (isSeparate) "Three glasses" else "One glass"
        val modeLabel = activity.text(modeText(), Color.WHITE, 15f)
        val modeButton = LiquidButton(activity, backdrop, onClick = {
            isSeparate = !isSeparate
            modeLabel.text = modeText()
            update()
        }, tint = 0xFFFF8D28.toInt())
        modeButton.addContent(modeLabel)
        val modeParams = frameParams(WRAP, activity.dpi(48f), Gravity.TOP or Gravity.START)
        container.addView(modeButton, modeParams)

        val movingButton = LiquidButton(activity, backdrop, onClick = {
            isMoving = !isMoving
            updateMovement()
        }, tint = 0xFFFF8D28.toInt())
        movingButton.addContent(activity.text("Move background", Color.WHITE, 15f))
        val movingParams = frameParams(WRAP, activity.dpi(48f), Gravity.TOP or Gravity.END)
        container.addView(movingButton, movingParams)

        container.onInsets { insets ->
            val bars = insets.systemBarsRect()
            modeParams.setMargins(activity.dpi(16f), activity.dpi(16f) + bars.top, activity.dpi(16f), 0)
            movingParams.setMargins(activity.dpi(16f), activity.dpi(16f) + bars.top, activity.dpi(16f), 0)
            panesParams.topMargin = activity.dpi(96f) + bars.top
            sheetParams.setMargins(activity.dpi(16f), activity.dpi(16f), activity.dpi(16f), activity.dpi(16f + 72f) + bars.bottom)
            modeButton.layoutParams = modeParams
            movingButton.layoutParams = movingParams
            panes.layoutParams = panesParams
            sheet.layoutParams = sheetParams
        }
        update()
    }
}

/** Two circles and a capsule in a row. A finger drags the one it lands on. */
private class UnionPanes(private val activity: MainActivity, private val backdrop: Backdrop) : FrameLayout(activity) {

    var spacing = 0f
    var tint = Color.TRANSPARENT
    var isSeparate = false

    private val union = LiquidGlassLayout(activity)
    private var separate: List<LiquidGlassLayout> = emptyList()

    private val rects = List(3) { RectF() }
    private var dragged: RectF? = null

    init {
        clipChildren = false
        union.decorate()
        addView(union, frameParams(MATCH, MATCH))
        val drag = DragGestureInspector(
            inParentSpace = false,
            onDragStart = { x, y -> dragged = rects.lastOrNull { it.contains(x, y) } },
            onDragEnd = { _, _ -> dragged = null },
            onDragCancel = { dragged = null },
            onDrag = { _, _, dx, dy ->
                dragged?.let { rect ->
                    rect.offset(
                        dx.coerceIn(-rect.left, width - rect.right),
                        dy.coerceIn(-rect.top, height - rect.bottom)
                    )
                    update()
                }
            }
        )
        addTouchHandler(drag::onTouchEvent)
    }

    private fun LiquidGlassLayout.decorate() {
        backdrop = this@UnionPanes.backdrop
        effects = {
            vibrancy()
            blur(2f.dp)
            lens(12f.dp, 24f.dp)
        }
        highlight = Highlight.Default
        shadow = Shadow.Default
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val size = dp(56f)
        val margin = dp(16f)
        val gap = dp(8f)
        val top = (h - size) / 2f
        rects[0].set(margin, top, margin + size, top + size)
        rects[1].set(margin + size + gap, top, w - margin - size - gap, top + size)
        rects[2].set(w - margin - size, top, w - margin, top + size)
        // Not inside the layout pass: the separate glasses are children.
        post { update() }
    }

    fun update() {
        if (width == 0) return
        union.visibility = if (isSeparate) GONE else VISIBLE
        if (isSeparate && separate.isEmpty()) {
            separate = rects.map { rect ->
                LiquidGlassLayout(activity).apply {
                    decorate()
                    shape = Capsule()
                    this@UnionPanes.addView(this, frameParams(Math.round(rect.width()), Math.round(rect.height())))
                }
            }
        }
        separate.forEachIndexed { i, glass ->
            glass.visibility = if (isSeparate) VISIBLE else GONE
            glass.translationX = rects[i].left
            glass.translationY = rects[i].top
        }
        if (!isSeparate) {
            union.shape = GlassUnion(
                rects.mapIndexed { i, rect ->
                    GlassPane(rect.left, rect.top, rect.right, rect.bottom, rect.height() / 2f, if (i == 2) tint else Color.TRANSPARENT)
                },
                spacing
            )
        }
    }
}
