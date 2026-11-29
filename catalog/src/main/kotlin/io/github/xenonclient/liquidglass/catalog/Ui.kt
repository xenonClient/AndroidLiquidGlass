package io.github.xenonclient.liquidglass.catalog

import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Layout helpers that stand in for Compose's `Box`, `Row`, `Column`, `padding` and `size`. */

fun Context.dp(value: Float): Float = value * resources.displayMetrics.density

fun Context.dpi(value: Float): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

fun View.dp(value: Float): Float = context.dp(value)

fun View.dpi(value: Float): Int = context.dpi(value)

/** `isSystemInDarkTheme()` negated. */
val Context.isLightTheme: Boolean
    get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun frameParams(width: Int, height: Int, gravity: Int = Gravity.NO_GRAVITY) =
    FrameLayout.LayoutParams(width, height, gravity)

fun linearParams(width: Int, height: Int, weight: Float = 0f) =
    LinearLayout.LayoutParams(width, height, weight)

fun Context.column(spacing: Float = 0f, gravity: Int = Gravity.NO_GRAVITY): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        this.gravity = gravity
        clipChildren = false
        clipToPadding = false
        if (spacing > 0f) {
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
            dividerDrawable = SpaceDrawable(0, dpi(spacing))
        }
    }

fun Context.row(spacing: Float = 0f, gravity: Int = Gravity.NO_GRAVITY): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
        clipChildren = false
        clipToPadding = false
        if (spacing > 0f) {
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
            dividerDrawable = SpaceDrawable(dpi(spacing), 0)
        }
    }

/** `BasicText` with a `TextStyle(color, size.sp, weight)`. */
// WrongConstant: lint expects LineBreaker's constants (API 29). Layout's (API 23) have the same values.
@android.annotation.SuppressLint("WrongConstant")
fun Context.text(value: String, color: Int, sizeSp: Float, weight: Int = 400): TextView =
    TextView(this).apply {
        text = value
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        includeFontPadding = false
        // BasicText breaks lines greedily and does not hyphenate (LineBreak.Simple, Hyphens.None);
        // TextView balances the paragraph by default and wraps some lines earlier.
        breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE
        hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
        typeface = if (Build.VERSION.SDK_INT >= 28) {
            Typefaces28.create(weight)
        } else if (weight >= 500) {
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        } else {
            Typeface.DEFAULT
        }
    }

@android.annotation.TargetApi(28)
private object Typefaces28 {
    fun create(weight: Int): Typeface = Typeface.create(Typeface.DEFAULT, weight, false)
}

/** An empty drawable with an intrinsic size, used as the spacing of `Arrangement.spacedBy`. */
class SpaceDrawable(private val width: Int, private val height: Int) : android.graphics.drawable.Drawable() {
    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height
    override fun draw(canvas: android.graphics.Canvas) = Unit
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSPARENT
}
