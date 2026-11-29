package io.github.xenonclient.liquidglass.catalog.utils

/** Compose's `CubicBezierEasing`, solved by bisection. */
class CubicBezierEasing(private val a: Float, private val b: Float, private val c: Float, private val d: Float) {

    private fun bezier(p1: Float, p2: Float, t: Float): Float {
        val u = 1f - t
        return 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t
    }

    fun transform(fraction: Float): Float {
        if (fraction <= 0f || fraction >= 1f) return fraction
        var low = 0f
        var high = 1f
        var t = fraction
        repeat(40) {
            t = (low + high) / 2f
            val x = bezier(a, c, t)
            if (x < fraction) low = t else high = t
        }
        return bezier(b, d, t)
    }
}

val FastOutSlowInEasing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
