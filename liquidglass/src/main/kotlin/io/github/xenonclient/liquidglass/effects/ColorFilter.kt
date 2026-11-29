package io.github.xenonclient.liquidglass.effects

import android.graphics.ColorFilter
import android.graphics.ColorMatrixColorFilter
import androidx.annotation.FloatRange
import io.github.xenonclient.liquidglass.BackdropEffectScope
import io.github.xenonclient.liquidglass.internal.RenderEffectsApi31
import io.github.xenonclient.liquidglass.internal.isRenderEffectSupported

/** Applies [colorFilter] to the backdrop. Does nothing below API 31. */
fun BackdropEffectScope.colorFilter(colorFilter: ColorFilter) {
    if (!isRenderEffectSupported()) return

    renderEffect = RenderEffectsApi31.colorFilter(renderEffect, colorFilter)
}

/** Multiplies the backdrop's alpha by [alpha]. */
fun BackdropEffectScope.opacity(@FloatRange(from = 0.0, to = 1.0) alpha: Float) {
    val colorMatrix =
        floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, alpha, 0f
        )
    colorFilter(ColorMatrixColorFilter(colorMatrix))
}

/**
 * Adjusts brightness (added, `0` keeps), contrast (scaled around mid-grey, `1` keeps) and
 * saturation (`1` keeps). Does nothing when all three keep the input.
 */
fun BackdropEffectScope.colorControls(
    brightness: Float = 0f,
    contrast: Float = 1f,
    saturation: Float = 1f
) {
    if (brightness == 0f && contrast == 1f && saturation == 1f) {
        return
    }

    colorFilter(ColorMatrixColorFilter(colorControlsMatrix(brightness, contrast, saturation)))
}

private val VibrantColorFilter = ColorMatrixColorFilter(colorControlsMatrix(saturation = 1.5f))

/** Raises saturation by half. */
fun BackdropEffectScope.vibrancy() {
    colorFilter(VibrantColorFilter)
}

/**
 * The 4x5 color matrix of the original `colorControlsColorFilter`, in the row-major layout
 * `android.graphics.ColorMatrix` uses (translation in 0..255).
 */
internal fun colorControlsMatrix(
    brightness: Float = 0f,
    contrast: Float = 1f,
    saturation: Float = 1f
): FloatArray {
    val invSat = 1f - saturation
    val r = 0.213f * invSat
    val g = 0.715f * invSat
    val b = 0.072f * invSat

    val c = contrast
    val t = (0.5f - c * 0.5f + brightness) * 255f
    val s = saturation

    val cr = c * r
    val cg = c * g
    val cb = c * b
    val cs = c * s

    return floatArrayOf(
        cr + cs, cg, cb, 0f, t,
        cr, cg + cs, cb, 0f, t,
        cr, cg, cb + cs, 0f, t,
        0f, 0f, 0f, 1f, 0f
    )
}
