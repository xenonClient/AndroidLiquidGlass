package io.github.xenonclient.liquidglass

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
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
 * glass.highlight = Highlight.Default
 * glass.shadow = Shadow.Default
 * ```
 *
 * The shadow is drawn outside the layout's bounds; turn off `clipChildren` on the parents it
 * should extend over.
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

    /** See [LiquidGlassDelegate.highlight]. */
    var highlight: Highlight? by delegate::highlight

    /** See [LiquidGlassDelegate.shadow]. */
    var shadow: Shadow? by delegate::shadow

    /** See [LiquidGlassDelegate.innerShadow]. */
    var innerShadow: InnerShadow? by delegate::innerShadow

    /** See [LiquidGlassDelegate.exportedBackdrop]. */
    val exportedBackdrop: LayerBackdrop get() = delegate.exportedBackdrop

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
