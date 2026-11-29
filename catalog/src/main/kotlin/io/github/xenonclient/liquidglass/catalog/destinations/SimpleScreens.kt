package io.github.xenonclient.liquidglass.catalog.destinations

import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.ScrollView
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.BackdropDemoScaffold
import io.github.xenonclient.liquidglass.catalog.ClippedBox
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.MainActivity
import io.github.xenonclient.liquidglass.catalog.R
import io.github.xenonclient.liquidglass.catalog.WRAP
import io.github.xenonclient.liquidglass.catalog.addCentered
import io.github.xenonclient.liquidglass.catalog.column
import io.github.xenonclient.liquidglass.catalog.components.ComposePaintFlags
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.linearParams
import io.github.xenonclient.liquidglass.catalog.onInsets
import io.github.xenonclient.liquidglass.catalog.row
import io.github.xenonclient.liquidglass.catalog.systemBarsRect
import io.github.xenonclient.liquidglass.catalog.text
import io.github.xenonclient.liquidglass.catalog.utils.BlendModes29
import io.github.xenonclient.liquidglass.catalog.utils.Draggable
import io.github.xenonclient.liquidglass.catalog.utils.LoremIpsum
import io.github.xenonclient.liquidglass.catalog.utils.SdfShader
import io.github.xenonclient.liquidglass.catalog.utils.color
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.colorControls
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.runtimeShaderEffect
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.Rectangle
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle

/** A capsule button with a background color and a bounded ripple (`clip(Capsule()).background(c).clickable {}`). */
private fun MainActivity.capsuleButton(background: Int, label: String, textColor: Int): View {
    val box = ClippedBox(this, Capsule(), background)
    box.isClickable = true
    box.setOnClickListener { }
    val rippleColor = if (isLightTheme) Color.BLACK else Color.WHITE
    val mask = GradientDrawable().apply {
        setColor(Color.WHITE)
        cornerRadius = dpi(24f).toFloat()
    }
    box.foreground = RippleDrawable(ColorStateList.valueOf(rippleColor.withAlpha(0.1f)), null, mask)
    box.addView(text(label, textColor, 16f).apply { gravity = Gravity.CENTER }, frameParams(WRAP, WRAP, Gravity.CENTER))
    return box
}

/** The original `destinations/DialogContent.kt`. */
fun createDialog(activity: MainActivity): View {
    val isLightTheme = activity.isLightTheme
    val contentColor = if (isLightTheme) Color.BLACK else Color.WHITE
    val accentColor = if (isLightTheme) color(0xFF0088FF) else color(0xFF0091FF)
    val containerColor = if (isLightTheme) color(0xFFFAFAFA, 0.6f) else color(0xFF121212, 0.4f)
    val dimColor = if (isLightTheme) color(0xFF29293A, 0.23f) else color(0xFF121212, 0.56f)

    return BackdropDemoScaffold(
        activity,
        imageModifier = { source, _ ->
            // drawWithContent { drawContent(); drawRect(dimColor) }
            source.addView(View(activity).apply { setBackgroundColor(dimColor) }, frameParams(MATCH, MATCH))
        }
    ) { container, backdrop ->
        val glass = LiquidGlassLayout(activity)
        glass.backdrop = backdrop
        glass.shape = RoundedRectangle(48f.dp)
        glass.effects = {
            colorControls(
                brightness = if (isLightTheme) 0.2f else 0f,
                saturation = 1.5f
            )
            blur(if (isLightTheme) 16f.dp.toPx() else 8f.dp.toPx())
            lens(24f.dp.toPx(), 48f.dp.toPx(), depthEffect = true)
        }
        glass.highlight = Highlight.Plain
        glass.shadow = Shadow.Default
        val surfacePaint = Paint(ComposePaintFlags).apply { color = containerColor }
        glass.onDrawSurface = { it.drawRect(0f, 0f, glass.width.toFloat(), glass.height.toFloat(), surfacePaint) }

        val column = activity.column()
        column.addView(activity.text("Dialog Title", contentColor, 24f, 500).apply {
            setPadding(dpi(28f), dpi(24f), dpi(28f), dpi(12f))
        }, linearParams(MATCH, WRAP))
        column.addView(activity.text(LoremIpsum, contentColor.withAlpha(0.68f), 15f).apply {
            maxLines = 5
            setPadding(dpi(24f), dpi(12f), dpi(24f), dpi(12f))
            if (!isLightTheme) {
                // graphicsLayer(blendMode = BlendMode.Plus): "plus lighter".
                val paint = Paint()
                if (Build.VERSION.SDK_INT >= 29) BlendModes29.plus(paint) else paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                setLayerType(View.LAYER_TYPE_HARDWARE, paint)
            }
        }, linearParams(MATCH, WRAP))
        val buttons = activity.row(spacing = 16f, gravity = Gravity.CENTER_VERTICAL).apply {
            setPadding(dpi(24f), dpi(12f), dpi(24f), dpi(24f))
        }
        buttons.addView(activity.capsuleButton(containerColor.withAlpha(0.2f), "Cancel", contentColor), linearParams(0, activity.dpi(48f), 1f))
        buttons.addView(activity.capsuleButton(accentColor, "Okay", Color.WHITE), linearParams(0, activity.dpi(48f), 1f))
        column.addView(buttons, linearParams(MATCH, WRAP))
        glass.addView(column, frameParams(MATCH, WRAP))

        container.addView(glass, frameParams(MATCH, WRAP, Gravity.CENTER).apply {
            setMargins(activity.dpi(40f), activity.dpi(40f), activity.dpi(40f), activity.dpi(40f))
        })
    }
}

/** The original `destinations/LockScreenContent.kt`. */
fun createLockScreen(activity: MainActivity): View = BackdropDemoScaffold(activity) { container, backdrop ->
    val sdfBitmap = BitmapFactory.decodeResource(activity.resources, R.drawable.clock_sdf)
    val sdfShader = SdfShader(sdfBitmap)

    val column = activity.column().apply { setBackgroundColor(Color.BLACK.withAlpha(0.3f)) }
    // padding(horizontal = 48.dp).widthIn(max = 400.dp).aspectRatio(sdf).fillMaxWidth(), centered.
    val top = object : FrameLayout(activity) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val available = MeasureSpec.getSize(widthMeasureSpec)
            val width = minOf(available - activity.dpi(96f), activity.dpi(400f)).coerceAtLeast(0)
            val params = getChildAt(0)?.layoutParams
            if (params != null) {
                params.width = width
                params.height = (width * sdfShader.height.toFloat() / sdfShader.width).toInt()
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }.apply { clipChildren = false }
    column.addView(top, linearParams(MATCH, 0, 1f))
    column.addView(View(activity), linearParams(MATCH, 0, 1f))

    val glass = LiquidGlassLayout(activity)
    glass.backdrop = backdrop
    glass.shape = Rectangle
    glass.effects = {
        colorControls(brightness = -0.1f, contrast = 0.75f, saturation = 1.5f)
        blur(2f.dp.toPx())
        with(sdfShader) { apply() }
    }
    glass.onDrawBackdrop = { canvas, drawBackdrop ->
        drawBackdrop(canvas)
        canvas.drawColor(Color.WHITE.withAlpha(0.25f))
    }
    Draggable(glass, onDelta = { dx, dy ->
        glass.translationX += dx
        glass.translationY += dy
    })
    top.addView(glass, frameParams(0, 0, Gravity.CENTER))
    container.addView(column, frameParams(MATCH, MATCH))
}

/** The original `destinations/ProgressiveBlurContent.kt`. */
fun createProgressiveBlur(activity: MainActivity): View {
    val isLightTheme = activity.isLightTheme
    val contentColor = if (isLightTheme) Color.BLACK else Color.WHITE
    val tintColor = if (isLightTheme) Color.WHITE else color(0xFF808080)
    return BackdropDemoScaffold(activity) { container, backdrop ->
        val glass = LiquidGlassLayout(activity)
        glass.backdrop = backdrop
        glass.shape = Rectangle
        glass.effects = {
            blur(4f.dp.toPx())
            runtimeShaderEffect(
                "AlphaMask",
                """
    uniform shader content;
    
    uniform float2 size;
    layout(color) uniform half4 tint;
    uniform float tintIntensity;
    
    half4 main(float2 coord) {
        float blurAlpha = smoothstep(size.y, size.y * 0.5, coord.y);
        float tintAlpha = smoothstep(size.y, size.y * 0.5, coord.y);
        return mix(content.eval(coord) * blurAlpha, tint * tintAlpha, tintIntensity);
    }""",
                "content"
            ) {
                // The block only runs on API 33+ (runtimeShaderEffect returns early below it).
                AlphaMask33.setUniforms(this, width, height, tintColor)
            }
        }
        glass.addView(activity.text("alpha-masked progressive blur", contentColor, 16f), frameParams(WRAP, WRAP, Gravity.CENTER))
        container.addCentered(glass, MATCH, activity.dpi(128f))
    }
}

/** One glass of the scroll containers: `drawBackdrop` (default highlight and shadow), 160 dp tall. */
private fun MainActivity.scrollGlass(backdrop: Backdrop): LiquidGlassLayout =
    LiquidGlassLayout(this).apply {
        this.backdrop = backdrop
        shape = RoundedRectangle(32f.dp)
        effects = {
            vibrancy()
            lens(16f.dp.toPx(), 32f.dp.toPx())
        }
        highlight = Highlight.Default
        shadow = Shadow.Default
    }

/**
 * The original `destinations/ScrollContainerContent.kt`. The glasses are inside the scrolling
 * content; the backdrop is the scaffold's image, outside it.
 */
fun createScrollContainer(activity: MainActivity): View = BackdropDemoScaffold(activity) { container, backdrop ->
    val scroll = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        clipChildren = false
    }
    val column = activity.column(spacing = 16f)
    repeat(20) {
        column.addView(activity.scrollGlass(backdrop), linearParams(MATCH, activity.dpi(160f)))
    }
    scroll.addView(column, FrameLayout.LayoutParams(MATCH, WRAP))
    scroll.onInsets { insets ->
        // padding(16.dp).systemBarsPadding().displayCutoutPadding()
        val bars = insets.systemBarsRect(includeCutout = true)
        val p = activity.dpi(16f)
        column.setPadding(p + bars.left, p + bars.top, p + bars.right, p + bars.bottom)
    }
    container.addView(scroll, frameParams(MATCH, MATCH))
}

/**
 * The original `destinations/LazyScrollContainerContent.kt` with a recycling [ListView]: a
 * system-bar spacer, 100 glasses and another spacer, 16 dp apart with 16 dp content padding.
 */
fun createLazyScrollContainer(activity: MainActivity): View = BackdropDemoScaffold(activity) { container, backdrop ->
    var topInset = 0
    var bottomInset = 0
    val list = ListView(activity).apply {
        isVerticalScrollBarEnabled = false
        clipChildren = false
        clipToPadding = false
        divider = null
        dividerHeight = activity.dpi(16f)
        selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        val p = activity.dpi(16f)
        setPadding(p, p, p, p)
    }
    val adapter = object : BaseAdapter() {
        override fun getCount(): Int = 102
        override fun getItem(position: Int): Any = position
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getViewTypeCount(): Int = 2
        override fun getItemViewType(position: Int): Int = if (position == 0 || position == count - 1) 0 else 1
        override fun isEnabled(position: Int): Boolean = false

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            if (getItemViewType(position) == 0) {
                val spacer = convertView ?: View(activity)
                val height = if (position == 0) topInset else bottomInset
                if (spacer.layoutParams?.height != height) {
                    spacer.layoutParams = android.widget.AbsListView.LayoutParams(MATCH, height)
                }
                return spacer
            }
            // A recycled glass keeps its backdrop and its size; it re-records when it moves (F25).
            return convertView as? LiquidGlassLayout ?: activity.scrollGlass(backdrop).apply {
                layoutParams = android.widget.AbsListView.LayoutParams(MATCH, activity.dpi(160f))
            }
        }
    }
    list.adapter = adapter
    list.onInsets { insets ->
        val bars = insets.systemBarsRect()
        if (bars.top != topInset || bars.bottom != bottomInset) {
            topInset = bars.top
            bottomInset = bars.bottom
            adapter.notifyDataSetChanged()
        }
    }
    container.addView(list, frameParams(MATCH, MATCH))
}

@android.annotation.TargetApi(33)
private object AlphaMask33 {
    fun setUniforms(shader: android.graphics.RuntimeShader, width: Float, height: Float, tint: Int) {
        shader.setFloatUniform("size", width, height)
        shader.setColorUniform("tint", tint)
        shader.setFloatUniform("tintIntensity", 0.8f)
    }
}
