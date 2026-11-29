package io.github.xenonclient.liquidglass.catalog.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.BackdropSourceLayout
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.dp
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.utils.DampedDragAnimation
import io.github.xenonclient.liquidglass.catalog.utils.color
import io.github.xenonclient.liquidglass.catalog.utils.lerp
import io.github.xenonclient.liquidglass.catalog.utils.lerpColor
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.combinedBackdrop
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.withDraw

/**
 * The original `components/LiquidToggle.kt`: a 64 x 28 dp track (a source container with no
 * children that draws its own color) and a 40 x 24 dp glass thumb that shows the backdrop and,
 * scaled, the track.
 *
 * The caller owns the selection: call [onSelectedChanged] after `selected()` changes.
 */
class LiquidToggle(
    context: Context,
    private val selected: () -> Boolean,
    private val onSelect: (Boolean) -> Unit,
    backdrop: Backdrop
) : FrameLayout(context) {

    private val isLightTheme = context.isLightTheme
    private val accentColor = if (isLightTheme) color(0xFF34C759) else color(0xFF30D158)
    private val trackColor = if (isLightTheme) color(0xFF787878, 0.2f) else color(0xFF787880, 0.36f)

    private val dragWidth = dp(20f)
    private var didDrag = false
    private var fraction = if (selected()) 1f else 0f
        set(value) {
            if (field == value) return
            field = value
            // snapshotFlow { fraction }.collectLatest { updateValue(it) }
            dampedDragAnimation.updateValue(value)
        }

    private val dampedDragAnimation: DampedDragAnimation = DampedDragAnimation(
        initialValue = fraction,
        valueRange = 0f..1f,
        visibilityThreshold = 0.001f,
        initialScale = 1f,
        pressedScale = 1.5f,
        onDragStarted = { _, _ -> },
        onDragStopped = {
            if (didDrag) {
                fraction = if (targetValue >= 0.5f) 1f else 0f
                onSelect(fraction == 1f)
                didDrag = false
            } else {
                fraction = if (selected()) 0f else 1f
                onSelect(fraction == 1f)
            }
        },
        onDrag = { _, _, dx, _ ->
            if (!didDrag) {
                didDrag = dx != 0f
            }
            val delta = dx / dragWidth
            fraction = (fraction + delta).coerceIn(0f, 1f)
        },
        onUpdate = { applyAnimation() }
    )

    private val track = object : BackdropSourceLayout(context) {
        private val path = Path()
        private val capsule = Capsule()
        private val paint = Paint(ComposePaintFlags)

        init {
            setWillNotDraw(false)
        }

        override fun onDraw(canvas: Canvas) {
            capsule.buildPath(width.toFloat(), height.toFloat(), resources.displayMetrics.density, layoutDirection, path)
            canvas.save()
            canvas.clipPath(path)
            paint.color = lerpColor(trackColor, accentColor, dampedDragAnimation.value)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            canvas.restore()
        }
    }

    private val thumb = LiquidGlassLayout(context)
    private val surfacePaint = Paint(ComposePaintFlags)

    init {
        clipChildren = false
        addView(track, frameParams(dpi(64f), dpi(28f), Gravity.CENTER_VERTICAL or Gravity.START))
        addView(thumb, frameParams(dpi(40f), dpi(24f), Gravity.CENTER_VERTICAL or Gravity.START))

        dampedDragAnimation.attachTo(thumb)
        thumb.backdrop = combinedBackdrop(
            backdrop,
            track.backdrop.withDraw { canvas, drawBackdrop ->
                val progress = dampedDragAnimation.pressProgress
                val scaleX = lerp(2f / 3f, 0.75f, progress)
                val scaleY = lerp(0f, 0.75f, progress)
                // DrawScope.scale scales about the center of the drawing area (the thumb).
                val count = canvas.save()
                canvas.scale(scaleX, scaleY, thumb.width / 2f, thumb.height / 2f)
                drawBackdrop(canvas)
                canvas.restoreToCount(count)
            }
        )
        thumb.shape = Capsule()
        thumb.effects = {
            val progress = dampedDragAnimation.pressProgress
            blur(8f.dp.toPx() * (1f - progress))
            lens(
                5f.dp.toPx() * progress,
                10f.dp.toPx() * progress,
                chromaticAberration = true
            )
        }
        thumb.shadow = Shadow(radius = 4f.dp, color = Color.BLACK.withAlpha(0.05f))
        thumb.onDrawSurface = { canvas ->
            val progress = dampedDragAnimation.pressProgress
            surfacePaint.color = Color.WHITE.withAlpha(1f - progress)
            canvas.drawRect(0f, 0f, thumb.width.toFloat(), thumb.height.toFloat(), surfacePaint)
        }
        applyAnimation()
    }

    /** `LaunchedEffect(selected)`: follows an outside change of the selection. */
    fun onSelectedChanged() {
        val target = if (selected()) 1f else 0f
        if (target != fraction) {
            fraction = target
            dampedDragAnimation.animateToValue(target)
        }
    }

    private fun applyAnimation() {
        val progress = dampedDragAnimation.pressProgress
        val padding = dp(2f)
        thumb.translationX = lerp(padding, padding + dragWidth, dampedDragAnimation.value)

        // layerBlock
        var scaleX = dampedDragAnimation.scaleX
        var scaleY = dampedDragAnimation.scaleY
        val velocity = dampedDragAnimation.velocity / 50f
        scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
        scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
        thumb.scaleX = scaleX
        thumb.scaleY = scaleY

        thumb.highlight = Highlight.Ambient.copy(
            width = Highlight.Ambient.width / 1.5f,
            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
            alpha = progress
        )
        thumb.innerShadow = InnerShadow(radius = 4f.dp * progress, alpha = progress)
        thumb.invalidateEffects()
        thumb.invalidate()
        track.invalidate()
    }
}
