package io.github.xenonclient.liquidglass.catalog

import android.annotation.TargetApi
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.WindowInsets

/** System bar insets (`WindowInsets.systemBars`) and, from API 28, the display cutout. */
fun WindowInsets.systemBarsRect(includeCutout: Boolean = false): Rect {
    val rect = if (Build.VERSION.SDK_INT >= 30) {
        Insets30.systemBars(this)
    } else {
        @Suppress("DEPRECATION")
        Rect(systemWindowInsetLeft, systemWindowInsetTop, systemWindowInsetRight, systemWindowInsetBottom)
    }
    if (includeCutout && Build.VERSION.SDK_INT >= 28) {
        val cutout = Insets28.cutout(this)
        rect.left = maxOf(rect.left, cutout.left)
        rect.top = maxOf(rect.top, cutout.top)
        rect.right = maxOf(rect.right, cutout.right)
        rect.bottom = maxOf(rect.bottom, cutout.bottom)
    }
    return rect
}

/**
 * Calls [block] with the window insets now and whenever they change. Several blocks can be added
 * to the same view; they run in the order they were added.
 */
fun View.onInsets(block: (WindowInsets) -> Unit) {
    @Suppress("UNCHECKED_CAST")
    val blocks = (getTag(InsetsTag) as? MutableList<(WindowInsets) -> Unit>)
        ?: mutableListOf<(WindowInsets) -> Unit>().also { list ->
            setTag(InsetsTag, list)
            // A ViewGroup still dispatches the insets to its children after its listener.
            setOnApplyWindowInsetsListener { _, insets ->
                list.forEach { it(insets) }
                insets
            }
        }
    blocks += block
    if (isAttachedToWindow) requestApplyInsets() else addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            v.removeOnAttachStateChangeListener(this)
            v.requestApplyInsets()
        }

        override fun onViewDetachedFromWindow(v: View) = Unit
    })
}

private val InsetsTag = "liquidglass.catalog.insets".hashCode()

@TargetApi(30)
private object Insets30 {
    fun systemBars(insets: WindowInsets): Rect {
        val i = insets.getInsets(WindowInsets.Type.systemBars())
        return Rect(i.left, i.top, i.right, i.bottom)
    }
}

@TargetApi(28)
private object Insets28 {
    fun cutout(insets: WindowInsets): Rect {
        val cutout = insets.displayCutout ?: return Rect()
        return Rect(cutout.safeInsetLeft, cutout.safeInsetTop, cutout.safeInsetRight, cutout.safeInsetBottom)
    }
}
