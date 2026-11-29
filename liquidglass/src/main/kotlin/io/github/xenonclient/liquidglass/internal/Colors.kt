package io.github.xenonclient.liquidglass.internal

import androidx.annotation.ColorInt
import kotlin.math.cbrt
import io.github.xenonclient.liquidglass.lerpFloat
import kotlin.math.pow

/**
 * [color] with its alpha replaced by [alpha], rounded the way Compose packs an sRGB `Color`
 * (`(alpha * 255 + 0.5).toInt()`), so `colorWithAlpha(WHITE, 0.38f)` equals
 * `Color.White.copy(alpha = 0.38f).toArgb()`.
 */
@ColorInt
internal fun colorWithAlpha(@ColorInt color: Int, alpha: Float): Int =
    (color and 0x00FFFFFF) or (toByte(alpha) shl 24)

private fun toByte(component: Float): Int = (component.coerceIn(0f, 1f) * 255f + 0.5f).toInt()

/**
 * Interpolates two sRGB colors in Oklab, like Compose's `lerp(Color, Color, Float)`.
 *
 * Compose converts through its D50 profile connection space and an approximate cube root; this
 * uses the direct sRGB (D65) to Oklab matrices, which is the same transform up to float
 * rounding. Results are compared with Compose's in the :parity unit tests.
 */
@ColorInt
internal fun lerpColor(@ColorInt start: Int, @ColorInt stop: Int, fraction: Float): Int {
    val t = fraction.coerceIn(0f, 1f)
    val a = toOklab(start)
    val b = toOklab(stop)
    val l = a[0] + (b[0] - a[0]) * t
    val ca = a[1] + (b[1] - a[1]) * t
    val cb = a[2] + (b[2] - a[2]) * t
    val alpha = lerpFloat(alphaOf(start), alphaOf(stop), t)
    return fromOklab(l, ca, cb, alpha)
}

private fun alphaOf(color: Int): Float = ((color ushr 24) and 0xFF) / 255f

private fun toLinear(channel: Int): Double {
    val c = channel / 255.0
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

private fun fromLinear(c: Double): Float {
    val v = if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1.0 / 2.4) - 0.055
    return v.toFloat()
}

private fun toOklab(color: Int): FloatArray {
    val r = toLinear((color shr 16) and 0xFF)
    val g = toLinear((color shr 8) and 0xFF)
    val b = toLinear(color and 0xFF)
    val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
    return floatArrayOf(
        (0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s).toFloat(),
        (1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s).toFloat(),
        (0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s).toFloat()
    )
}

private fun fromOklab(lightness: Float, a: Float, b: Float, alpha: Float): Int {
    val l0 = lightness.toDouble() + 0.3963377774 * a + 0.2158037573 * b
    val m0 = lightness.toDouble() - 0.1055613458 * a - 0.0638541728 * b
    val s0 = lightness.toDouble() - 0.0894841775 * a - 1.2914855480 * b
    val l = l0 * l0 * l0
    val m = m0 * m0 * m0
    val s = s0 * s0 * s0
    val r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
    val g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
    val bl = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    return (toByte(alpha) shl 24) or
            (toByte(fromLinear(r.coerceIn(0.0, 1.0))) shl 16) or
            (toByte(fromLinear(g.coerceIn(0.0, 1.0))) shl 8) or
            toByte(fromLinear(bl.coerceIn(0.0, 1.0)))
}
