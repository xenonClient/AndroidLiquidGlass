package io.github.xenonclient.liquidglass

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

/**
 * A [FrameLayout] whose content glasses can show. Put the glasses outside it, for example as
 * siblings, and set their `backdrop` to [backdrop].
 *
 * All logic lives in [BackdropSourceDelegate]; use the delegate directly to make another view
 * group a source.
 */
open class BackdropSourceLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    internal val delegate = BackdropSourceDelegate(this)

    val backdrop: LayerBackdrop get() = delegate.backdrop

    /** See [BackdropSourceDelegate.onDraw]. */
    var onDrawBackdropSource: ((canvas: Canvas, drawContent: () -> Unit) -> Unit)? by delegate::onDraw

    override fun draw(canvas: Canvas) = delegate.draw(canvas) { super.draw(it) }

    override fun dispatchDraw(canvas: Canvas) = delegate.dispatchDraw(canvas) { super.dispatchDraw(it) }

    override fun onDrawForeground(canvas: Canvas) = delegate.onDrawForeground(canvas) { super.onDrawForeground(it) }

    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        delegate.onDescendantInvalidated()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        delegate.onDetachedFromWindow()
    }
}
