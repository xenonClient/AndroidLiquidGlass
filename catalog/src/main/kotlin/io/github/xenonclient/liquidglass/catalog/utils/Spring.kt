package io.github.xenonclient.liquidglass.catalog.utils

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** Compose's `spring(dampingRatio, stiffness, visibilityThreshold)`, mass 1. */
class SpringSpec(
    val dampingRatio: Float,
    val stiffness: Float,
    val visibilityThreshold: Float
)

/**
 * Position and velocity of a spring released from [initialValue] with [initialVelocity] towards
 * [targetValue], [playTimeNanos] later. The closed-form solution of Compose's `SpringSimulation`
 * (animation-core `SpringSimulation.updateValues`), so the trajectory does not depend on the frame
 * rate. Time is truncated to whole milliseconds, as Compose does.
 */
private fun springMotion(
    spec: SpringSpec,
    initialValue: Float,
    targetValue: Float,
    initialVelocity: Float,
    playTimeNanos: Long,
    out: FloatArray
) {
    val timeElapsed = playTimeNanos / 1_000_000L
    val naturalFreq = sqrt(spec.stiffness.toDouble())
    val dampingRatio = spec.dampingRatio
    val adjustedDisplacement = initialValue - targetValue
    val deltaT = timeElapsed / 1000.0
    val dampingRatioSquared = dampingRatio * dampingRatio.toDouble()
    val r = -dampingRatio * naturalFreq

    val displacement: Double
    val currentVelocity: Double

    if (dampingRatio > 1) {
        val s = naturalFreq * sqrt(dampingRatioSquared - 1)
        val gammaPlus = r + s
        val gammaMinus = r - s
        val coeffB = (gammaMinus * adjustedDisplacement - initialVelocity) / (gammaMinus - gammaPlus)
        val coeffA = adjustedDisplacement - coeffB
        displacement = coeffA * exp(gammaMinus * deltaT) + coeffB * exp(gammaPlus * deltaT)
        currentVelocity = coeffA * gammaMinus * exp(gammaMinus * deltaT) + coeffB * gammaPlus * exp(gammaPlus * deltaT)
    } else if (dampingRatio == 1.0f) {
        val coeffA = adjustedDisplacement.toDouble()
        val coeffB = initialVelocity + naturalFreq * adjustedDisplacement
        val nFdT = -naturalFreq * deltaT
        displacement = (coeffA + coeffB * deltaT) * exp(nFdT)
        currentVelocity = ((coeffA + coeffB * deltaT) * exp(nFdT) * (-naturalFreq)) + coeffB * exp(nFdT)
    } else {
        val dampedFreq = naturalFreq * sqrt(1 - dampingRatioSquared)
        val cosCoeff = adjustedDisplacement.toDouble()
        val sinCoeff = (1 / dampedFreq) * ((-r * adjustedDisplacement) + initialVelocity)
        val dFdT = dampedFreq * deltaT
        displacement = exp(r * deltaT) * (cosCoeff * cos(dFdT) + sinCoeff * sin(dFdT))
        currentVelocity = displacement * r +
                exp(r * deltaT) * (-dampedFreq * cosCoeff * sin(dFdT) + dampedFreq * sinCoeff * cos(dFdT))
    }

    out[0] = (displacement + targetValue).toFloat()
    out[1] = currentVelocity.toFloat()
}

private val scratch = FloatArray(2)

fun springValueAt(spec: SpringSpec, initialValue: Float, targetValue: Float, initialVelocity: Float, playTimeNanos: Long): Float {
    springMotion(spec, initialValue, targetValue, initialVelocity, playTimeNanos, scratch)
    return scratch[0]
}

fun springVelocityAt(spec: SpringSpec, initialValue: Float, targetValue: Float, initialVelocity: Float, playTimeNanos: Long): Float {
    springMotion(spec, initialValue, targetValue, initialVelocity, playTimeNanos, scratch)
    return scratch[1]
}

/** Both at once, into [out] (`[value, velocity]`). */
fun springMotionAt(
    spec: SpringSpec,
    initialValue: Float,
    targetValue: Float,
    initialVelocity: Float,
    playTimeNanos: Long,
    out: FloatArray
) = springMotion(spec, initialValue, targetValue, initialVelocity, playTimeNanos, out)
