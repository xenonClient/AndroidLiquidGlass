package io.github.xenonclient.liquidglass.catalog.components

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.dp
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.row
import io.github.xenonclient.liquidglass.catalog.utils.BlendModes29
import io.github.xenonclient.liquidglass.catalog.utils.InteractiveHighlight
import io.github.xenonclient.liquidglass.catalog.utils.addTouchHandler
import io.github.xenonclient.liquidglass.catalog.utils.lerp
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.Capsule
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/**
 * The original `components/LiquidButton.kt`. The view itself is the glass (`drawBackdrop` with
 * the default highlight and shadow); its content is a centered row with 16 dp side padding and
 * 8 dp spacing. Default height is 48 dp: give it `LayoutParams(WRAP, 48 dp)` unless the caller
 * sets another height, as the original's outer `height` modifier does.
 */
class LiquidButton(
    context: Context,
    backdrop: Backdrop,
    private val onClick: () -> Unit,
    private val isInteractive: Boolean = true,
    private val tint: Int? = null,
    private val surfaceColor: Int? = null
) : LiquidGlassLayout(context) {

    private val content: LinearLayout = context.row(spacing = 8f, gravity = Gravity.CENTER).apply {
        setPadding(dpi(16f), 0, dpi(16f), 0)
    }

    private val interactiveHighlight = InteractiveHighlight(onUpdate = { applyInteraction() })

    private val hueTintPaint = Paint(ComposePaintFlags).apply {
        if (tint != null) {
            color = tint
            if (Build.VERSION.SDK_INT >= 29) BlendModes29.hue(this)
        }
    }
    private val tintPaint = Paint(ComposePaintFlags).apply { if (tint != null) color = tint.withAlpha(0.75f) }
    private val surfacePaint = Paint(ComposePaintFlags).apply { if (surfaceColor != null) color = surfaceColor }

    init {
        clipChildren = false
        addView(content, frameParams(MATCH, MATCH))
        this.backdrop = backdrop
        shape = Capsule()
        effects = {
            vibrancy()
            blur(2f.dp.toPx())
            lens(12f.dp.toPx(), 24f.dp.toPx())
        }
        highlight = Highlight.Default
        shadow = Shadow.Default
        onDrawSurface = { canvas -> drawSurface(canvas) }

        if (isInteractive) {
            interactiveHighlight.attachGestureTo(this)
        } else {
            val rippleColor = if (context.isLightTheme) Color.BLACK else Color.WHITE
            foreground = RippleDrawable(ColorStateList.valueOf(rippleColor.withAlpha(0.1f)), null, ColorDrawable(Color.WHITE))
        }
        addTouchHandler { view, event -> handleClick(view, event) }
    }

    fun addContent(view: View) {
        content.addView(view)
    }

    private fun drawSurface(canvas: Canvas) {
        val width = width.toFloat()
        val height = height.toFloat()
        if (tint != null) {
            canvas.drawRect(0f, 0f, width, height, hueTintPaint)
            canvas.drawRect(0f, 0f, width, height, tintPaint)
        }
        if (surfaceColor != null) {
            canvas.drawRect(0f, 0f, width, height, surfacePaint)
        }
        // interactiveHighlight.modifier: drawn before the content.
        if (isInteractive) interactiveHighlight.draw(canvas, width, height)
    }

    // `clickable`: a press released inside the bounds clicks.
    private fun handleClick(view: View, event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view.isPressed = true
                if (!isInteractive) foreground?.setHotspot(event.x, event.y)
            }
            MotionEvent.ACTION_UP -> {
                view.isPressed = false
                if (event.x in 0f..view.width.toFloat() && event.y in 0f..view.height.toFloat()) onClick()
            }
            MotionEvent.ACTION_CANCEL -> view.isPressed = false
        }
    }

    // layerBlock of the original, applied to the view's transformation properties.
    private fun applyInteraction() {
        if (!isInteractive) return
        val width = width.toFloat()
        val height = height.toFloat()
        if (width <= 0f || height <= 0f) return

        val progress = interactiveHighlight.pressProgress
        val scale = lerp(1f, 1f + dp(4f) / height, progress)

        val maxOffset = minOf(width, height)
        val initialDerivative = 0.05f
        val offsetX = interactiveHighlight.offsetX
        val offsetY = interactiveHighlight.offsetY
        translationX = maxOffset * tanh(initialDerivative * offsetX / maxOffset)
        translationY = maxOffset * tanh(initialDerivative * offsetY / maxOffset)

        val maxDragScale = dp(4f) / height
        val offsetAngle = atan2(offsetY, offsetX)
        val maxDimension = maxOf(width, height)
        scaleX = scale + maxDragScale * abs(cos(offsetAngle) * offsetX / maxDimension) * (width / height).coerceAtMost(1f)
        scaleY = scale + maxDragScale * abs(sin(offsetAngle) * offsetY / maxDimension) * (height / width).coerceAtMost(1f)
        invalidate()
    }
}

/** The flags of Compose's `Paint()` on Android. */
const val ComposePaintFlags = Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG
