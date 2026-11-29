package io.github.xenonclient.liquidglass

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.shapes.Shape

/**
 * A [FrameLayout] drawn as a glass. Its children are drawn on the glass and clipped to [shape].
 *
 * ```
 * glass.backdrop = source.backdrop
 * glass.shape = Capsule()
 * glass.effects = {
 *     vibrancy()
 *     blur(2.dp)
 *     lens(12.dp, 24.dp)
 * }
 * ```
 *
 * All logic lives in [LiquidGlassDelegate]; use the delegate directly to make another view a glass.
 */
open class LiquidGlassLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    internal val delegate = LiquidGlassDelegate(this)

    /** See [LiquidGlassDelegate.backdrop]. */
    var backdrop: Backdrop by delegate::backdrop

    /** See [LiquidGlassDelegate.shape]. */
    var shape: Shape by delegate::shape

    /** See [LiquidGlassDelegate.effects]. */
    var effects: (BackdropEffectScope.() -> Unit)? by delegate::effects

    /** See [LiquidGlassDelegate.onDrawBehind]. */
    var onDrawBehind: ((canvas: Canvas) -> Unit)? by delegate::onDrawBehind

    /** See [LiquidGlassDelegate.onDrawBackdrop]. */
    var onDrawBackdrop: ((canvas: Canvas, drawBackdrop: (Canvas) -> Unit) -> Unit)? by delegate::onDrawBackdrop

    /** See [LiquidGlassDelegate.onDrawSurface]. */
    var onDrawSurface: ((canvas: Canvas) -> Unit)? by delegate::onDrawSurface

    /** See [LiquidGlassDelegate.onDrawFront]. */
    var onDrawFront: ((canvas: Canvas) -> Unit)? by delegate::onDrawFront

    /** See [LiquidGlassDelegate.invalidateEffects]. */
    fun invalidateEffects() = delegate.invalidateEffects()

    override fun draw(canvas: Canvas) = delegate.draw(canvas) { super.draw(it) }

    override fun onDrawForeground(canvas: Canvas) = delegate.onDrawForeground(canvas) { super.onDrawForeground(it) }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        delegate.onAttachedToWindow()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        delegate.onDetachedFromWindow()
    }
}
