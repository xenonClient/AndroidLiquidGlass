/*
 * Ported from androidx.compose.ui.input.pointer.util.VelocityTracker (VelocityTracker1D with the
 * Lsq2 strategy and polyFitLeastSquares). Copyright 2020 The Android Open Source Project,
 * licensed under the Apache License, Version 2.0. Modified: reduced to the Lsq2 path.
 */

package io.github.xenonclient.liquidglass.catalog.utils

import kotlin.math.abs
import kotlin.math.sqrt

private const val AssumePointerMoveStoppedMilliseconds: Int = 40
private const val HistorySize: Int = 20
private const val HorizonMilliseconds: Int = 100
private const val MinSampleSize = 3

/** Compose's one-dimensional velocity tracker with the default `Lsq2` strategy. */
class VelocityTracker1D {

    private val times = LongArray(HistorySize)
    private val points = FloatArray(HistorySize)
    private val present = BooleanArray(HistorySize)
    private var index = 0

    private val dataPoints = FloatArray(HistorySize)
    private val time = FloatArray(HistorySize)
    private val coefficients = FloatArray(3)

    fun addDataPoint(timeMillis: Long, dataPoint: Float) {
        index = (index + 1) % HistorySize
        times[index] = timeMillis
        points[index] = dataPoint
        present[index] = true
    }

    fun resetTracking() {
        present.fill(false)
        index = 0
    }

    /** Units per second. */
    fun calculateVelocity(): Float {
        var sampleCount = 0
        var index = index
        if (!present[index]) return 0f
        val newestTime = times[index]
        var previousTime = newestTime
        do {
            if (!present[index]) break
            val sampleTime = times[index]
            val age = (newestTime - sampleTime).toFloat()
            val delta = abs(sampleTime - previousTime).toFloat()
            previousTime = sampleTime
            if (age > HorizonMilliseconds || delta > AssumePointerMoveStoppedMilliseconds) break
            dataPoints[sampleCount] = points[index]
            time[sampleCount] = -age
            index = (if (index == 0) HistorySize else index) - 1
            sampleCount += 1
        } while (sampleCount < HistorySize)

        if (sampleCount >= MinSampleSize) {
            val velocity = try {
                polyFitLeastSquares(time, dataPoints, sampleCount, 2, coefficients)[1]
            } catch (_: IllegalArgumentException) {
                0f
            }
            return velocity * 1000
        }
        return 0f
    }
}

private fun FloatArray.dot(other: FloatArray, size: Int): Float {
    var result = 0f
    for (i in 0 until size) result += this[i] * other[i]
    return result
}

private fun polyFitLeastSquares(
    x: FloatArray,
    y: FloatArray,
    sampleCount: Int,
    degree: Int,
    coefficients: FloatArray
): FloatArray {
    val truncatedDegree = if (degree >= sampleCount) sampleCount - 1 else degree
    val m = sampleCount
    val n = truncatedDegree + 1

    val a = Array(n) { FloatArray(m) }
    for (h in 0 until m) {
        a[0][h] = 1f
        for (i in 1 until n) a[i][h] = a[i - 1][h] * x[h]
    }

    val q = Array(n) { FloatArray(m) }
    val r = Array(n) { FloatArray(n) }
    for (j in 0 until n) {
        val w = q[j]
        a[j].copyInto(w, 0, 0, m)
        for (i in 0 until j) {
            val z = q[i]
            val dot = w.dot(z, m)
            for (h in 0 until m) w[h] -= dot * z[h]
        }
        val norm = sqrt(w.dot(w, m))
        val inverseNorm = 1.0f / (if (norm < 1e-6f) 1e-6f else norm)
        for (h in 0 until m) w[h] *= inverseNorm
        val v = r[j]
        for (i in 0 until n) v[i] = if (i < j) 0.0f else w.dot(a[i], m)
    }

    for (i in n - 1 downTo 0) {
        var c = q[i].dot(y, m)
        val ri = r[i]
        for (j in n - 1 downTo i + 1) c -= ri[j] * coefficients[j]
        coefficients[i] = c / ri[i]
    }
    return coefficients
}
