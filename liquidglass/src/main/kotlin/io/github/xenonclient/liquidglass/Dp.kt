package io.github.xenonclient.liquidglass

/**
 * A density-independent length. Convert to pixels with [toPx] or inside a
 * [BackdropEffectScope] with `Dp.toPx()`.
 */
@JvmInline
value class Dp(val value: Float) {

    fun toPx(density: Float): Float = value * density

    override fun toString(): String = "$value.dp"
}

val Int.dp: Dp get() = Dp(this.toFloat())

val Float.dp: Dp get() = Dp(this)
