package io.github.xenonclient.liquidglass

/**
 * A density-independent length. Convert to pixels with [toPx] or inside a
 * [BackdropEffectScope] with `Dp.toPx()`.
 */
@JvmInline
value class Dp(val value: Float) {

    fun toPx(density: Float): Float = value * density

    operator fun plus(other: Dp): Dp = Dp(value + other.value)

    operator fun minus(other: Dp): Dp = Dp(value - other.value)

    operator fun unaryMinus(): Dp = Dp(-value)

    operator fun times(other: Float): Dp = Dp(value * other)

    operator fun div(other: Float): Dp = Dp(value / other)

    override fun toString(): String = "$value.dp"
}

val Int.dp: Dp get() = Dp(this.toFloat())

val Float.dp: Dp get() = Dp(this)

/** Linear interpolation, the same arithmetic as Compose's `lerp(Dp, Dp, Float)`. */
fun lerp(start: Dp, stop: Dp, fraction: Float): Dp = Dp(lerpFloat(start.value, stop.value, fraction))

/** A two-dimensional offset in dp. */
data class DpOffset(val x: Dp, val y: Dp)

/** Linear interpolation of both components. */
fun lerp(start: DpOffset, stop: DpOffset, fraction: Float): DpOffset =
    DpOffset(lerp(start.x, stop.x, fraction), lerp(start.y, stop.y, fraction))

// Same formula as lerp(Float, Float, Float) in Compose ui-util.
internal fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    (1 - fraction) * start + fraction * stop
