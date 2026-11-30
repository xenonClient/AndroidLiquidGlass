package io.github.xenonclient.liquidglass.catalog.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.BackdropSourceLayout
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.utils.DampedDragAnimation
import io.github.xenonclient.liquidglass.catalog.utils.addTouchHandler
import io.github.xenonclient.liquidglass.catalog.utils.color
import io.github.xenonclient.liquidglass.catalog.utils.fastCoerceIn
import io.github.xenonclient.liquidglass.catalog.utils.lerp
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
import kotlin.math.roundToInt

/**
 * The original `components/LiquidSlider.kt`: a full-width 6 dp track (a source container that
 * draws the inactive and the active capsule) and a 40 x 24 dp glass thumb. The track width is the
 * slider's own width.
 *
 * The caller owns the value: call [onValueChanged] after `value()` changes.
 */
class LiquidSlider(
    context: Context,
    private val value: () -> Float,
    private val onValueChange: (Float) -> Unit,
    private val valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    backdrop: Backdrop
) : FrameLayout(context) {

    private val isLightTheme = context.isLightTheme
    private val accentColor = if (isLightTheme) color(0xFF0088FF) else color(0xFF0091FF)
    private val trackColor = if (isLightTheme) color(0xFF787878, 0.2f) else color(0xFF787880, 0.36f)

    private val trackWidth: Int get() = width
    private var didDrag = false

    private val dampedDragAnimation: DampedDragAnimation = DampedDragAnimation(
        initialValue = value(),
        valueRange = valueRange,
        visibilityThreshold = visibilityThreshold,
        initialScale = 1f,
        pressedScale = 1.5f,
        onDragStarted = { _, _ -> },
        onDragStopped = {
            if (didDrag) {
                onValueChange(targetValue)
            }
        },
        onDrag = { _, _, dx, _ ->
            if (!didDrag) {
                didDrag = dx != 0f
            }
            val delta = (valueRange.endInclusive - valueRange.start) * (dx / trackWidth)
            val newValue = (targetValue + delta).coerceIn(valueRange)
            updateValue(newValue)
            onValueChange(newValue)
        },
        onUpdate = { applyAnimation() }
    )

    private val track = object : BackdropSourceLayout(context) {
        private val path = Path()
        private val capsule = Capsule()
        private val trackPaint = Paint(ComposePaintFlags).apply { color = trackColor }
        private val accentPaint = Paint(ComposePaintFlags).apply { color = accentColor }

        init {
            setWillNotDraw(false)
        }

        override fun onDraw(canvas: Canvas) {
            val density = resources.displayMetrics.density
            val h = height.toFloat()
            capsule.buildPath(width.toFloat(), h, density, layoutDirection, path)
            canvas.save()
            canvas.clipPath(path)
            canvas.drawRect(0f, 0f, width.toFloat(), h, trackPaint)
            canvas.restore()

            val activeWidth = (width * dampedDragAnimation.progress).roundToInt()
            if (activeWidth > 0) {
                capsule.buildPath(activeWidth.toFloat(), h, density, layoutDirection, path)
                canvas.save()
                canvas.clipPath(path)
                canvas.drawRect(0f, 0f, activeWidth.toFloat(), h, accentPaint)
                canvas.restore()
            }
        }
    }

    private val thumb = LiquidGlassLayout(context)
    private val surfacePaint = Paint(ComposePaintFlags)

    init {
        clipChildren = false
        addView(track, frameParams(MATCH, dpi(6f), Gravity.CENTER_VERTICAL or Gravity.START))
        addView(thumb, frameParams(dpi(40f), dpi(24f), Gravity.CENTER_VERTICAL or Gravity.START))

        // detectTapGestures on the track.
        track.addTouchHandler { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_UP &&
                event.x in 0f..view.width.toFloat() && event.y in 0f..view.height.toFloat()
            ) {
                val delta = (valueRange.endInclusive - valueRange.start) * (event.x / trackWidth)
                val targetValue = (valueRange.start + delta).coerceIn(valueRange)
                dampedDragAnimation.animateToValue(targetValue)
                onValueChange(targetValue)
            }
        }

        dampedDragAnimation.attachTo(thumb)
        thumb.backdrop = combinedBackdrop(
            backdrop,
            track.backdrop.withDraw { canvas, drawBackdrop ->
                val progress = dampedDragAnimation.pressProgress
                val scaleX = lerp(2f / 3f, 1f, progress)
                val scaleY = lerp(0f, 1f, progress)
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
                10f.dp.toPx() * progress,
                14f.dp.toPx() * progress,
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

    /** `snapshotFlow { value() }`: follows a change of the value. */
    fun onValueChanged() {
        val value = value()
        if (dampedDragAnimation.targetValue != value) {
            dampedDragAnimation.updateValue(value)
        }
    }

    // After the children are laid out: the positions depend on their sizes.
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        applyAnimation()
    }

    private fun applyAnimation() {
        val progress = dampedDragAnimation.pressProgress
        val thumbWidth = thumb.width.toFloat()
        thumb.translationX = (-thumbWidth / 2f + trackWidth * dampedDragAnimation.progress)
            .fastCoerceIn(-thumbWidth / 4f, trackWidth - thumbWidth * 3f / 4f)

        var scaleX = dampedDragAnimation.scaleX
        var scaleY = dampedDragAnimation.scaleY
        val velocity = dampedDragAnimation.velocity / 10f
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
