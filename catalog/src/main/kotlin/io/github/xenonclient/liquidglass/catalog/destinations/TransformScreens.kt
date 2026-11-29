package io.github.xenonclient.liquidglass.catalog.destinations

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RenderNode
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.BackdropDemoScaffold
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.MainActivity
import io.github.xenonclient.liquidglass.catalog.WRAP
import io.github.xenonclient.liquidglass.catalog.addCentered
import io.github.xenonclient.liquidglass.catalog.column
import io.github.xenonclient.liquidglass.catalog.components.ComposePaintFlags
import io.github.xenonclient.liquidglass.catalog.components.LiquidButton
import io.github.xenonclient.liquidglass.catalog.components.LiquidSlider
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.linearParams
import io.github.xenonclient.liquidglass.catalog.onInsets
import io.github.xenonclient.liquidglass.catalog.systemBarsRect
import io.github.xenonclient.liquidglass.catalog.text
import io.github.xenonclient.liquidglass.catalog.utils.Animatable
import io.github.xenonclient.liquidglass.catalog.utils.SpringSpec
import io.github.xenonclient.liquidglass.catalog.utils.TransformGestureDetector
import io.github.xenonclient.liquidglass.catalog.utils.lerp
import io.github.xenonclient.liquidglass.catalog.utils.lerpColor
import io.github.xenonclient.liquidglass.catalog.utils.readBackdropLuminance
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.colorControls
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Offset, zoom and rotation of a glass moved by transform gestures, as the original's three
 * `Animatable`s and `detectTransformGestures` callback. [apply] writes them to the view.
 */
private class TransformState(private val view: View) {

    // Animatable(Offset.Zero, Offset.VectorConverter) and Animatable(1f), Animatable(0f).
    val offsetX = Animatable(0f, 0.5f)
    val offsetY = Animatable(0f, 0.5f)
    val zoom = Animatable(1f, 0.01f)
    val rotation = Animatable(0f, 0.01f)

    init {
        val changed = { apply() }
        offsetX.onValueChanged = changed
        offsetY.onValueChanged = changed
        zoom.onValueChanged = changed
        rotation.onValueChanged = changed
        TransformGestureDetector(view) { _, _, panX, panY, gestureZoom, gestureRotate ->
            val targetZoom = zoom.value * gestureZoom
            val targetRotation = rotation.value + gestureRotate
            // pan.rotateBy(targetRotation) * targetZoom
            val angle = targetRotation * (PI / 180)
            val rotatedX = (panX * cos(angle) - panY * sin(angle)).toFloat()
            val rotatedY = (panX * sin(angle) + panY * cos(angle)).toFloat()
            offsetX.snapTo(offsetX.value + rotatedX * targetZoom)
            offsetY.snapTo(offsetY.value + rotatedY * targetZoom)
            zoom.snapTo(targetZoom)
            rotation.snapTo(targetRotation)
        }
    }

    /** `layerBlock`: translation, scale and Z rotation about the center. */
    fun apply() {
        view.translationX = offsetX.value
        view.translationY = offsetY.value
        view.scaleX = zoom.value
        view.scaleY = zoom.value
        view.rotation = rotation.value
    }

    /** The Reset button: `animateTo` with the default spring (no bounce, medium stiffness). */
    fun reset() {
        val spring = SpringSpec(1f, 1500f, 0.01f)
        offsetX.animateTo(0f, SpringSpec(1f, 1500f, 0.5f))
        offsetY.animateTo(0f, SpringSpec(1f, 1500f, 0.5f))
        zoom.animateTo(1f, spring)
        rotation.animateTo(0f, spring)
    }
}

/** The original `destinations/GlassPlaygroundContent.kt`. */
fun createGlassPlayground(activity: MainActivity): View {
    var isSheetExpanded = true
    var cornerRadiusFrac = 0.5f
    var blurRadiusDp = 0f
    var refractionHeightFrac = 0.2f
    var refractionAmountFrac = 0.2f
    var chromaticAberration = 0f

    return BackdropDemoScaffold(activity) { container, backdrop ->
        val glass = LiquidGlassLayout(activity)
        glass.backdrop = backdrop
        glass.shape = RoundedRectangle(256f.dp / 2f * cornerRadiusFrac)
        glass.effects = {
            val minDimension = minOf(width, height)
            vibrancy()
            blur(blurRadiusDp.dp.toPx())
            lens(
                refractionHeight = refractionHeightFrac * minDimension * 0.5f,
                refractionAmount = refractionAmountFrac * minDimension,
                depthEffect = true,
                chromaticAberration = chromaticAberration > 0f
            )
        }
        glass.highlight = Highlight.Plain
        glass.shadow = Shadow.Default
        val transform = TransformState(glass)
        val glassParams = frameParams(activity.dpi(256f), activity.dpi(256f), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        container.addView(glass, glassParams)

        fun onParametersChanged() {
            glass.shape = RoundedRectangle(256f.dp / 2f * cornerRadiusFrac)
            glass.invalidateEffects()
        }

        // The sheet: a glass exporting its backdrop to the sliders inside it.
        val sheet = LiquidGlassLayout(activity)
        sheet.backdrop = backdrop
        sheet.shape = RoundedRectangle(32f.dp)
        sheet.effects = {
            vibrancy()
            blur(4f.dp.toPx())
            lens(16f.dp.toPx(), 32f.dp.toPx())
        }
        sheet.highlight = Highlight.Plain
        sheet.shadow = Shadow.Default
        val sheetSurface = Paint(ComposePaintFlags).apply { color = Color.WHITE.withAlpha(0.5f) }
        sheet.onDrawSurface = { it.drawRect(0f, 0f, sheet.width.toFloat(), sheet.height.toFloat(), sheetSurface) }
        sheet.clipChildren = false
        val sheetColumn = activity.column(spacing = 16f, gravity = Gravity.CENTER_HORIZONTAL).apply {
            setPadding(dpi(24f), dpi(24f), dpi(24f), dpi(24f))
        }
        val sliders = ArrayList<LiquidSlider>()
        fun addSlider(label: String, range: ClosedFloatingPointRange<Float>, threshold: Float, get: () -> Float, set: (Float) -> Unit) {
            val group = activity.column(spacing = 8f)
            // BasicText(label) with the default style: black, 14 sp.
            group.addView(activity.text(label, Color.BLACK, 14f), linearParams(WRAP, WRAP))
            val slider = LiquidSlider(
                activity,
                value = get,
                onValueChange = { value ->
                    set(value)
                    sliders.forEach { it.onValueChanged() }
                    onParametersChanged()
                },
                valueRange = range,
                visibilityThreshold = threshold,
                backdrop = sheet.exportedBackdrop
            )
            sliders += slider
            group.addView(slider, linearParams(MATCH, activity.dpi(24f)))
            sheetColumn.addView(group, linearParams(MATCH, WRAP))
        }
        addSlider("Corner radius", 0f..1f, 0.001f, { cornerRadiusFrac }, { cornerRadiusFrac = it })
        addSlider("Blur radius", 0f..32f, 0.01f, { blurRadiusDp }, { blurRadiusDp = it })
        addSlider("Refraction height", 0f..1f, 0.001f, { refractionHeightFrac }, { refractionHeightFrac = it })
        addSlider("Refraction amount", 0f..1f, 0.001f, { refractionAmountFrac }, { refractionAmountFrac = it })
        addSlider("Chromatic aberration", 0f..1f, 0.001f, { chromaticAberration }, { chromaticAberration = it })
        sheet.addView(sheetColumn, frameParams(MATCH, WRAP))
        val sheetParams = frameParams(MATCH, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        container.addView(sheet, sheetParams)

        val toggleLabel = activity.text("🔽", Color.WHITE, 15f)
        val toggleButton = LiquidButton(activity, backdrop, onClick = {
            isSheetExpanded = !isSheetExpanded
            sheet.visibility = if (isSheetExpanded) View.VISIBLE else View.GONE
            toggleLabel.text = if (isSheetExpanded) "🔽" else "🔼"
        }, tint = 0xFFFF8D28.toInt())
        toggleButton.addContent(toggleLabel)
        val toggleParams = frameParams(WRAP, activity.dpi(48f), Gravity.BOTTOM or Gravity.START)
        container.addView(toggleButton, toggleParams)

        val resetButton = LiquidButton(activity, backdrop, onClick = {
            transform.reset()
            cornerRadiusFrac = 0.5f
            blurRadiusDp = 0f
            refractionHeightFrac = 0.2f
            refractionAmountFrac = 0.2f
            chromaticAberration = 0f
            sliders.forEach { it.onValueChanged() }
            onParametersChanged()
        }, tint = 0xFFFF8D28.toInt())
        resetButton.addContent(activity.text("Reset", Color.WHITE, 15f))
        val resetParams = frameParams(WRAP, activity.dpi(48f), Gravity.BOTTOM or Gravity.END)
        container.addView(resetButton, resetParams)

        container.onInsets { insets ->
            val bars = insets.systemBarsRect()
            glassParams.topMargin = activity.dpi(48f) + bars.top
            sheetParams.setMargins(activity.dpi(16f), activity.dpi(16f), activity.dpi(16f), activity.dpi(16f + 72f) + bars.bottom)
            toggleParams.setMargins(activity.dpi(20f), activity.dpi(20f), activity.dpi(20f), activity.dpi(20f) + bars.bottom)
            resetParams.setMargins(activity.dpi(20f), activity.dpi(20f), activity.dpi(20f), activity.dpi(20f) + bars.bottom)
            glass.layoutParams = glassParams
            sheet.layoutParams = sheetParams
            toggleButton.layoutParams = toggleParams
            resetButton.layoutParams = resetParams
        }
    }
}

/**
 * The original `destinations/AdaptiveLuminanceGlassContent.kt`. The glass records its backdrop a
 * second time into a separate node, reads it back, and moves its effects and text color towards
 * the average luminance over one second; then reads again.
 */
fun createAdaptiveLuminanceGlass(activity: MainActivity): View {
    val isLightTheme = activity.isLightTheme
    val luminanceAnimation = Animatable(if (isLightTheme) 1f else 0f, 0.001f)
    val colorProgress = Animatable(0f, 0.001f)
    var colorFrom = if (isLightTheme) Color.BLACK else Color.WHITE
    var colorTo = colorFrom
    val node: Any? = if (Build.VERSION.SDK_INT >= 29) RenderNode("AdaptiveLuminance") else null

    return BackdropDemoScaffold(activity) { container, backdrop ->
        val glass = LiquidGlassLayout(activity)
        glass.backdrop = backdrop
        glass.shape = RoundedRectangle(24f.dp)
        glass.effects = {
            val l = (luminanceAnimation.value * 2f - 1f).let { sign(it) * it * it }
            colorControls(
                brightness =
                    if (l > 0f) lerp(0.1f, 0.5f, l)
                    else lerp(0.1f, -0.2f, -l),
                contrast =
                    if (l > 0f) lerp(1f, 0f, l)
                    else 1f,
                saturation = 1.5f
            )
            blur(
                if (l > 0f) lerp(8f.dp.toPx(), 16f.dp.toPx(), l)
                else lerp(8f.dp.toPx(), 2f.dp.toPx(), -l)
            )
            lens(24f.dp.toPx(), minOf(width, height) / 2f, depthEffect = true)
        }
        glass.highlight = Highlight.Plain
        glass.shadow = Shadow.Default
        glass.onDrawBackdrop = { canvas, drawBackdrop ->
            drawBackdrop(canvas)
            // layer.record { drawBackdrop() }: the effect layer's size, without its padding offset.
            if (Build.VERSION.SDK_INT >= 29 && node is RenderNode) {
                node.setPosition(0, 0, canvas.width, canvas.height)
                val recording = node.beginRecording(canvas.width, canvas.height)
                try {
                    drawBackdrop(recording)
                } finally {
                    node.endRecording()
                }
            }
        }
        TransformState(glass)

        val label = TextView(activity).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            includeFontPadding = false
        }
        fun updateLabel() {
            label.text = "luminance:\n${(luminanceAnimation.value * 100f).roundToInt() / 100.0}"
            label.setTextColor(lerpColor(colorFrom, colorTo, colorProgress.value))
        }
        updateLabel()
        glass.addView(label, frameParams(WRAP, WRAP, Gravity.CENTER))
        container.addCentered(glass, activity.dpi(160f), activity.dpi(160f))

        luminanceAnimation.onValueChanged = {
            updateLabel()
            glass.invalidateEffects()
        }
        colorProgress.onValueChanged = { updateLabel() }

        // while (isActive) { read; animate color; animateTo(luminance, tween(1000)) }
        fun readLoop() {
            if (!glass.isAttachedToWindow || Build.VERSION.SDK_INT < 29 || node !is RenderNode) return
            if (node.width <= 0 || node.height <= 0) {
                // Not recorded yet: wait for the glass to draw once.
                glass.postDelayed({ readLoop() }, 16)
                return
            }
            readBackdropLuminance(node, node.width, node.height) { averageLuminance ->
                if (!glass.isAttachedToWindow) return@readBackdropLuminance
                val current = lerpColor(colorFrom, colorTo, colorProgress.value)
                colorFrom = current
                colorTo = if (averageLuminance > 0.5f) Color.BLACK else Color.WHITE
                colorProgress.snapTo(0f)
                colorProgress.animateTo(1f, 1000)
                luminanceAnimation.animateTo(averageLuminance, 1000, onEnd = { readLoop() })
            }
        }
        glass.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.post { readLoop() }
            }

            override fun onViewDetachedFromWindow(v: View) {
                luminanceAnimation.stop()
                colorProgress.stop()
            }
        })
    }
}
