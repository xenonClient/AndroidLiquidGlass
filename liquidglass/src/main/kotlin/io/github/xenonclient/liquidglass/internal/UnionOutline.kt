package io.github.xenonclient.liquidglass.internal

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What [traceOutline] draws into. An interface so that the tracing runs in JVM tests. */
internal interface OutlineSink {
    fun roundedRectangle(left: Float, top: Float, right: Float, bottom: Float, radius: Float)
    fun moveTo(x: Float, y: Float)
    fun lineTo(x: Float, y: Float)
    fun quadTo(controlX: Float, controlY: Float, x: Float, y: Float)
    fun close()
}

/**
 * Draws the edge of [field] into [sink].
 *
 * A pane that touches no other is a rounded rectangle, so nothing is traced while the panes are
 * apart. Panes that merge are traced: the glass is clipped to the path, and it has to lie where the
 * shaders, which draw the refraction, the highlight and the shadow, see the edge. A pane inside
 * another one has no outline.
 *
 * With [merge] off every pane is drawn as a rounded rectangle, whatever it touches.
 */
internal fun traceOutline(field: PaneField, merge: Boolean, sink: OutlineSink) {
    val count = field.count
    if (!merge) {
        for (i in 0 until count) paneOutline(field, i, sink)
        return
    }

    val hidden = BooleanArray(count) { i -> (0 until count).any { j -> j != i && field.isInside(i, j) } }
    val done = hidden.copyOf()
    // The panes that share an outline with the first one, directly or through others.
    val group = IntArray(count)
    for (first in 0 until count) {
        if (done[first]) continue
        var size = 0
        group[size++] = first
        done[first] = true
        var next = 0
        while (next < size) {
            val i = group[next++]
            for (j in 0 until count) {
                if (!done[j] && field.isJoined(i, j)) {
                    done[j] = true
                    group[size++] = j
                }
            }
        }
        if (size == 1 || !OutlineTracer(field).trace(group, size, sink)) {
            for (k in 0 until size) paneOutline(field, group[k], sink)
        }
    }
}

private fun paneOutline(field: PaneField, i: Int, sink: OutlineSink) {
    val x = field.rects[i * 4]
    val y = field.rects[i * 4 + 1]
    val halfWidth = field.rects[i * 4 + 2]
    val halfHeight = field.rects[i * 4 + 3]
    sink.roundedRectangle(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight, field.corners[i * 2])
}

/**
 * Follows the zero line of a [PaneField] and describes it with quadratic curves that share their
 * tangents, each within [TOLERANCE] of the line at its middle.
 *
 * It walks: step along the tangent, fall back onto the line, and accept the step if one curve can
 * describe it, else halve it. A straight edge takes a few long steps, a corner a few short ones.
 */
internal class OutlineTracer(private val field: PaneField) {

    // Segments of the traced contours: type, control x, control y, x, y.
    private var segments = FloatArray(5 * 128)
    private var segmentCount = 0

    // Points on the traced contours, to recognize one that was already followed.
    private var visited = FloatArray(2 * 512)
    private var visitedCount = 0

    private val sample = FloatArray(3)
    private val point = FloatArray(4)

    /** Traces the panes `group[0 until size]`. Draws nothing and returns `false` if it gets lost. */
    fun trace(group: IntArray, size: Int, sink: OutlineSink): Boolean {
        // Two panes cannot enclose a hole. More can, and its edge may take only a short piece of each.
        val seeds = if (size > 2) 32 else 8
        for (k in 0 until size) {
            for (seed in 0 until seeds) {
                if (!findSeed(group[k], seed, seeds)) continue
                if (isVisited(point[0], point[1])) continue
                if (!follow(point[0], point[1], point[2], point[3])) return false
            }
        }
        if (segmentCount == 0) return false
        flush(sink)
        return true
    }

    /**
     * A point on the merged edge near direction [seed] of pane [i], into [point] with the normal
     * there. `false` if the pane's own edge is inside the glass there. The first four are the
     * middles of the sides: whichever pane reaches furthest to a side is on an outer edge there.
     */
    private fun findSeed(i: Int, seed: Int, seeds: Int): Boolean {
        val angle = if (seed < 4) seed * PI / 2 else (seed - 4 + 0.5) * 2 * PI / (seeds - 4)
        val directionX = cos(angle).toFloat()
        val directionY = sin(angle).toFloat()
        val radius = field.corners[i * 2]
        val coreWidth = field.rects[i * 4 + 2] - radius
        val coreHeight = field.rects[i * 4 + 3] - radius
        val x = field.rects[i * 4] + radius * directionX + if (seed < 4 && abs(directionX) < 0.5f) 0f else signOf(directionX) * coreWidth
        val y = field.rects[i * 4 + 1] + radius * directionY + if (seed < 4 && abs(directionY) < 0.5f) 0f else signOf(directionY) * coreHeight
        // Deeper than any blend can move the edge.
        if (field.distance(x, y) < -max(field.maxBlend, 1f)) return false
        return settle(x, y, reach = max(field.maxBlend, 1f))
    }

    /**
     * Moves a point onto the zero line along the gradient, by [reach] at most, and leaves it in
     * [point] with its unit normal.
     */
    private fun settle(startX: Float, startY: Float, reach: Float): Boolean {
        var x = startX
        var y = startY
        for (iteration in 0 until 12) {
            field.distanceAndGradient(x, y, sample)
            val length = hypot(sample[1], sample[2])
            if (length < 0.05f) return false
            val distance = sample[0] / length
            if (abs(distance) < SETTLED) {
                point[0] = x
                point[1] = y
                point[2] = sample[1] / length
                point[3] = sample[2] / length
                return true
            }
            val step = distance.coerceIn(-reach, reach)
            x -= sample[1] / length * step
            y -= sample[2] / length * step
            if (hypot(x - startX, y - startY) > reach * 2f) return false
        }
        return false
    }

    /** Follows the contour through a point until it is back there. */
    private fun follow(startX: Float, startY: Float, startNormalX: Float, startNormalY: Float): Boolean {
        var x = startX
        var y = startY
        var normalX = startNormalX
        var normalY = startNormalY
        var step = 8f
        var travelled = 0f
        addSegment(MOVE, 0f, 0f, x, y)

        repeat(MAX_STEPS) {
            // The normal points out of the glass; walking with it on the same side all along makes
            // holes run the other way round than outer edges.
            val tangentX = -normalY
            val tangentY = normalX
            val clearance = field.clearance(x, y)
            step = min(step, if (clearance > MIN_STEP) clearance else max(field.maxBlend / 2f, MIN_STEP))

            val toStartX = startX - x
            val toStartY = startY - y
            val toStart = hypot(toStartX, toStartY)
            if (travelled > MIN_STEP * 4f && toStart <= step * 1.5f && toStartX * tangentX + toStartY * tangentY > 0f) {
                // No further than a step may go: another pane could begin on the way.
                if (toStart <= step &&
                    connect(x, y, normalX, normalY, startX, startY, startNormalX, startNormalY, toStart <= MIN_STEP)
                ) {
                    addSegment(CLOSE, 0f, 0f, startX, startY)
                    return true
                }
                step = min(step, max(toStart * 0.6f, MIN_STEP))
            }

            var halved = false
            while (true) {
                if (settle(x + tangentX * step, y + tangentY * step, step) &&
                    connect(x, y, normalX, normalY, point[0], point[1], point[2], point[3], force = false)
                ) break
                if (step <= MIN_STEP) {
                    if (!turn(x, y, normalX, normalY)) return false
                    addSegment(LINE, 0f, 0f, point[0], point[1])
                    break
                }
                step = max(step / 2f, MIN_STEP)
                halved = true
            }
            travelled += hypot(point[0] - x, point[1] - y)
            x = point[0]
            y = point[1]
            normalX = point[2]
            normalY = point[3]
            // Straight on, the next piece is likely much longer. Right after a step was too long,
            // twice as far would be too long again.
            step *= if (segments[segmentCount * 5 - 5] == LINE && step > MIN_STEP * 4f) 4f else if (halved) 1f else 2f
        }
        return false
    }

    /**
     * The next point where the edge has a corner, or nearly one, as at the tips of two panes just
     * before they join: looks around at [MIN_STEP], from the outside over the front to the inside,
     * for the place where the glass begins. Leaves it in [point] with the normal there.
     */
    private fun turn(x: Float, y: Float, normalX: Float, normalY: Float): Boolean {
        fun distanceAt(angle: Float): Float {
            // 0 is along the normal, a quarter turn is along the tangent.
            val c = cos(angle) * MIN_STEP
            val s = sin(angle) * MIN_STEP
            point[0] = x + normalX * c - normalY * s
            point[1] = y + normalY * c + normalX * s
            return field.distance(point[0], point[1])
        }

        val sector = (PI / 12).toFloat()
        var outside = Float.NaN
        for (k in -6..14) {
            val angle = k * sector
            if (distanceAt(angle) > 0f) {
                outside = angle
            } else if (!outside.isNaN()) {
                var inside = angle
                repeat(8) {
                    val middle = (outside + inside) / 2f
                    if (distanceAt(middle) > 0f) outside = middle else inside = middle
                }
                distanceAt(inside)
                val directionX = (point[0] - x) / MIN_STEP
                val directionY = (point[1] - y) / MIN_STEP
                field.distanceAndGradient(point[0], point[1], sample)
                val length = hypot(sample[1], sample[2])
                // Outwards is to the same side of the way as before; where the slope is lost or
                // says otherwise, square to the way will do.
                if (length > 0.05f && sample[1] * directionY - sample[2] * directionX > 0f) {
                    point[2] = sample[1] / length
                    point[3] = sample[2] / length
                } else {
                    point[2] = directionY
                    point[3] = -directionX
                }
                return true
            }
        }
        return false
    }

    /**
     * Adds a line or a curve between two points of the edge, given with their normals. `false` if
     * neither is close enough to the edge; with [force] a line is taken anyway, as long as it goes
     * forward.
     */
    private fun connect(
        x: Float, y: Float, normalX: Float, normalY: Float,
        nextX: Float, nextY: Float, nextNormalX: Float, nextNormalY: Float,
        force: Boolean
    ): Boolean {
        val dx = nextX - x
        val dy = nextY - y
        val forward = -normalY * dx + normalX * dy
        if (forward <= 0f) return false

        val cosine = normalX * nextNormalX + normalY * nextNormalY
        if (cosine >= COS_STRAIGHT && isOnEdge(x + dx / 2f, y + dy / 2f)) {
            addSegment(LINE, 0f, 0f, nextX, nextY)
            return true
        }
        if (cosine >= COS_MAX_TURN) {
            // Where the two tangents cross. Not between the points where the edge changes the side
            // it bends to; the step is halved there until a line will do.
            val sine = normalX * nextNormalY - normalY * nextNormalX
            val along = (dx * nextNormalX + dy * nextNormalY) / sine
            val length = hypot(dx, dy)
            if (along > 0f && along < length) {
                val controlX = x - normalY * along
                val controlY = y + normalX * along
                if (isOnEdge((x + 2f * controlX + nextX) / 4f, (y + 2f * controlY + nextY) / 4f)) {
                    addSegment(QUAD, controlX, controlY, nextX, nextY)
                    return true
                }
            }
        }
        if (force) addSegment(LINE, 0f, 0f, nextX, nextY)
        return force
    }

    private fun isOnEdge(x: Float, y: Float): Boolean {
        field.distanceAndGradient(x, y, sample)
        // Between two panes the distance changes slowly; divided by its slope it is a length again.
        return abs(sample[0]) <= TOLERANCE * max(hypot(sample[1], sample[2]), 0.1f)
    }

    private fun addSegment(type: Float, controlX: Float, controlY: Float, x: Float, y: Float) {
        val at = segmentCount * 5
        if (at + 5 > segments.size) segments = segments.copyOf(segments.size * 2)
        if (type == LINE || type == CLOSE || type == QUAD) {
            val fromX = segments[at - 2]
            val fromY = segments[at - 1]
            val viaX = if (type == QUAD) controlX else (fromX + x) / 2f
            val viaY = if (type == QUAD) controlY else (fromY + y) / 2f
            for (part in 1..4) {
                val t = part / 4f
                val u = 1f - t
                addVisited(u * u * fromX + 2f * u * t * viaX + t * t * x, u * u * fromY + 2f * u * t * viaY + t * t * y)
            }
        } else {
            addVisited(Float.NaN, Float.NaN)
            addVisited(x, y)
        }
        segments[at] = type
        segments[at + 1] = controlX
        segments[at + 2] = controlY
        segments[at + 3] = x
        segments[at + 4] = y
        segmentCount++
    }

    private fun addVisited(x: Float, y: Float) {
        if (visitedCount * 2 + 2 > visited.size) visited = visited.copyOf(visited.size * 2)
        visited[visitedCount * 2] = x
        visited[visitedCount * 2 + 1] = y
        visitedCount++
    }

    private fun isVisited(x: Float, y: Float): Boolean {
        for (k in 1 until visitedCount) {
            val fromX = visited[k * 2 - 2]
            val fromY = visited[k * 2 - 1]
            val dx = visited[k * 2] - fromX
            val dy = visited[k * 2 + 1] - fromY
            val lengthSquared = dx * dx + dy * dy
            // NaN, between two contours, fails this comparison.
            if (!(lengthSquared > 0f)) continue
            val t = (((x - fromX) * dx + (y - fromY) * dy) / lengthSquared).coerceIn(0f, 1f)
            if (hypot(fromX + dx * t - x, fromY + dy * t - y) < 1f) return true
        }
        return false
    }

    private fun flush(sink: OutlineSink) {
        for (k in 0 until segmentCount) {
            val at = k * 5
            when (segments[at]) {
                MOVE -> sink.moveTo(segments[at + 3], segments[at + 4])
                LINE -> sink.lineTo(segments[at + 3], segments[at + 4])
                QUAD -> sink.quadTo(segments[at + 1], segments[at + 2], segments[at + 3], segments[at + 4])
                else -> sink.close()
            }
        }
    }

    private fun signOf(value: Float): Float = if (value < 0f) -1f else 1f

    private companion object {
        const val MOVE = 0f
        const val LINE = 1f
        const val QUAD = 2f
        const val CLOSE = 3f

        /** How far a segment's middle may be from the edge, in pixels. */
        const val TOLERANCE = 0.1f

        /** How close to the edge its points are. */
        const val SETTLED = 0.02f

        const val MIN_STEP = 0.5f
        const val MAX_STEPS = 1000

        /** 2 degrees: a line instead of a curve. */
        const val COS_STRAIGHT = 0.99939f

        /** 40 degrees: the most one curve turns. */
        const val COS_MAX_TURN = 0.766f
    }
}
