package io.github.xenonclient.liquidglass.internal

import io.github.xenonclient.liquidglass.shapes.GlassPane
import io.github.xenonclient.liquidglass.shapes.GlassUnion
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The distance function of a [GlassUnion]: negative inside the glass, zero on its edge.
 *
 * The shaders in `UnionShaders.kt` evaluate the same function. This copy decides which panes merge
 * and traces the outline, so a change here has to be made there too; `GlassUnionTest` in the
 * instrumented tests compares the two.
 *
 * Each pane is a rounded rectangle with circular corners. The panes are folded in order with a
 * smooth minimum of two distances `a` and `b`, `t = |a - b| / blend`:
 *
 *     min(a, b) - blend * (1 - t)² * (2 + t) / 6      while t < 1, min(a, b) from there on
 *
 * What makes this one fit, compared with the usual ones:
 * - It is `min` exactly once the distances differ by `blend`. The panes' own area is therefore
 *   untouched when they are `blend` or more apart. An exponential smooth minimum never gets there.
 * - Halfway between two panes it takes off `blend / 3`, so a neck joins them below two thirds of
 *   `blend`. The quadratic one takes off a quarter and joins them at exactly half.
 * - It keeps distances: deep inside the glass its gradient has length 1, so the refraction band is
 *   as wide as in a single pane.
 *
 * No Android class is used here, so the JVM tests cover it.
 */
internal class PaneField(panes: List<GlassPane>, private val spacing: Float) {

    /** Panes with an area. The others are left out of the arrays below. */
    val count: Int

    /** Center x, center y, half the width, half the height of each pane. A uniform. */
    val rects = FloatArray(GlassUnion.MAX_PANES * 4)

    /** Corner radius and blend width of each pane. A uniform. */
    val corners = FloatArray(GlassUnion.MAX_PANES * 2)

    val tints = IntArray(GlassUnion.MAX_PANES)

    val hasTint: Boolean

    /** The widest blend in use; 0 when the distance is the plain minimum. */
    val maxBlend: Float

    init {
        var n = 0
        var tinted = false
        for (pane in panes) {
            val halfWidth = (pane.right - pane.left) / 2f
            val halfHeight = (pane.bottom - pane.top) / 2f
            if (!(halfWidth > 0f && halfHeight > 0f)) continue
            rects[n * 4] = (pane.left + pane.right) / 2f
            rects[n * 4 + 1] = (pane.top + pane.bottom) / 2f
            rects[n * 4 + 2] = halfWidth
            rects[n * 4 + 3] = halfHeight
            corners[n * 2] = min(max(pane.cornerRadius, 0f), min(halfWidth, halfHeight))
            tints[n] = pane.tint
            if (pane.tint ushr 24 != 0) tinted = true
            n++
        }
        count = n
        hasTint = tinted
        maxBlend = resolveBlends()
    }

    /**
     * How wide each pane blends with the ones before it: `spacing`, but no wider than the pane
     * sticks out of one it overlaps. Two panes with a common edge would otherwise swell there by a
     * third of `spacing`, and a pane that starts inside another would make it jump.
     *
     * All blends are 0 when no two panes are close, which is the plain minimum.
     */
    private fun resolveBlends(): Float {
        var near = false
        for (i in 1 until count) {
            for (j in 0 until i) if (isJoined(i, j)) near = true
        }
        if (!near) return 0f
        var widest = 0f
        for (i in 1 until count) {
            var blend = spacing
            for (j in 0 until i) {
                if (gap(i, j) < spacing) blend = min(blend, max(0f, min(protrusion(i, j), protrusion(j, i))))
            }
            corners[i * 2 + 1] = blend
            widest = max(widest, blend)
        }
        return widest
    }

    /**
     * Whether two panes shape each other's outline: nearer than `spacing` or overlapping, and
     * neither inside the other. They may still be apart, reaching out to each other.
     */
    fun isJoined(i: Int, j: Int): Boolean =
        gap(i, j) < spacing && protrusion(i, j) > 0f && protrusion(j, i) > 0f

    /** Whether pane [i] lies inside pane [j]. Of two equal panes, the later lies inside the earlier. */
    fun isInside(i: Int, j: Int): Boolean =
        protrusion(i, j) <= 0f && (protrusion(j, i) > 0f || i > j)

    /** The distance between the edges of two panes; negative where they overlap. */
    fun gap(i: Int, j: Int): Float {
        val x = abs(rects[i * 4] - rects[j * 4]) - (coreWidth(i) + coreWidth(j))
        val y = abs(rects[i * 4 + 1] - rects[j * 4 + 1]) - (coreHeight(i) + coreHeight(j))
        return hypot(max(x, 0f), max(y, 0f)) - corners[i * 2] - corners[j * 2]
    }

    /** How far pane [i] reaches out of pane [j]: 0 or less when it lies inside. */
    fun protrusion(i: Int, j: Int): Float {
        val x = abs(rects[i * 4] - rects[j * 4]) + coreWidth(i) - coreWidth(j)
        val y = abs(rects[i * 4 + 1] - rects[j * 4 + 1]) + coreHeight(i) - coreHeight(j)
        return hypot(max(x, 0f), max(y, 0f)) + min(max(x, y), 0f) + corners[i * 2] - corners[j * 2]
    }

    // A rounded rectangle is its core, the rectangle without the corners' radius, grown by that radius.
    private fun coreWidth(i: Int): Float = rects[i * 4 + 2] - corners[i * 2]

    private fun coreHeight(i: Int): Float = rects[i * 4 + 3] - corners[i * 2]

    /** `sdRoundedRect` of pane [i]. */
    fun paneDistance(i: Int, x: Float, y: Float): Float {
        val cornerX = abs(x - rects[i * 4]) - coreWidth(i)
        val cornerY = abs(y - rects[i * 4 + 1]) - coreHeight(i)
        return hypot(max(cornerX, 0f), max(cornerY, 0f)) - corners[i * 2] + min(max(cornerX, cornerY), 0f)
    }

    /** The merged distance at a point. Far outside when there are no panes. */
    fun distance(x: Float, y: Float): Float {
        var sd = FAR
        for (i in 0 until count) {
            val paneSd = paneDistance(i, x, y)
            sd = merge(sd, paneSd, corners[i * 2 + 1])
        }
        return sd
    }

    /** Writes the merged distance and its gradient (x, y) at a point into [out]. */
    fun distanceAndGradient(x: Float, y: Float, out: FloatArray) {
        var sd = FAR
        var gradX = 0f
        var gradY = 0f
        for (i in 0 until count) {
            val paneSd = paneDistance(i, x, y)
            val blend = corners[i * 2 + 1]
            val weight = weight(sd, paneSd, blend)
            sd = merge(sd, paneSd, blend)
            if (weight <= 0f) continue

            val centeredX = x - rects[i * 4]
            val centeredY = y - rects[i * 4 + 1]
            val cornerX = abs(centeredX) - coreWidth(i)
            val cornerY = abs(centeredY) - coreHeight(i)
            var paneX = max(cornerX, 0f)
            var paneY = max(cornerY, 0f)
            val length = hypot(paneX, paneY)
            if (length > 0f) {
                paneX /= length
                paneY /= length
            } else if (cornerX > cornerY) {
                paneX = 1f
            } else {
                paneY = 1f
            }
            gradX += ((if (centeredX < 0f) -paneX else paneX) - gradX) * weight
            gradY += ((if (centeredY < 0f) -paneY else paneY) - gradY) * weight
        }
        out[0] = sd
        out[1] = gradX
        out[2] = gradY
    }

    /** Writes how much each pane counts at a point into [out]. The weights add up to 1. */
    fun weights(x: Float, y: Float, out: FloatArray) {
        var sd = FAR
        for (i in 0 until count) {
            val paneSd = paneDistance(i, x, y)
            val blend = corners[i * 2 + 1]
            val weight = weight(sd, paneSd, blend)
            for (j in 0 until i) out[j] *= 1f - weight
            out[i] = weight
            sd = merge(sd, paneSd, blend)
        }
    }

    /**
     * How far an edge point can move before any pane but the nearest has a say in the distance
     * there; 0 or less where one already has.
     */
    fun clearance(x: Float, y: Float): Float {
        var nearest = FAR
        var second = FAR
        for (i in 0 until count) {
            val paneSd = paneDistance(i, x, y)
            if (paneSd < nearest) {
                second = nearest
                nearest = paneSd
            } else if (paneSd < second) {
                second = paneSd
            }
        }
        return second - maxBlend
    }

    /** The same rounded rectangles merged the same way; the tints may differ. */
    fun hasSameOutline(other: PaneField): Boolean =
        count == other.count && rects.contentEquals(other.rects) && corners.contentEquals(other.corners)

    companion object {

        private const val FAR = 1e6f

        /** Keeps the weights steady where two panes are the same distance away and do not blend. */
        private const val MIN_WEIGHT_BLEND = 0.01f

        fun merge(sd: Float, paneSd: Float, blend: Float): Float {
            if (blend <= 0f) return min(sd, paneSd)
            val t = min(abs(paneSd - sd) / blend, 1f)
            return min(sd, paneSd) - blend * (1f - t) * (1f - t) * (2f + t) / 6f
        }

        /** The derivative of [merge] by `paneSd`: 1 where the pane decides, 0 where it does not. */
        fun weight(sd: Float, paneSd: Float, blend: Float): Float {
            val t = ((paneSd - sd) / max(blend, MIN_WEIGHT_BLEND)).coerceIn(-1f, 1f)
            return 0.5f - 0.5f * t * abs(t)
        }
    }
}
