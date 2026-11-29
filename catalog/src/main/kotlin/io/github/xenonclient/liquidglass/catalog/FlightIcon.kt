package io.github.xenonclient.liquidglass.catalog

import android.graphics.Path

/**
 * The original `FlightIcon` (`FlightIcon.kt`, a 960 x 960 `ImageVector`) as an
 * `android.graphics.Path`. Quadratic segments and their reflections are translated command by
 * command.
 */
object FlightIcon {

    const val ViewportSize = 960f

    val path: Path by lazy { build() }

    private fun build(): Path = PathBuilder().apply {
        moveTo(400f, 552f)
        lineTo(147f, 653f)
        quadToRelative(-24f, 10f, -45.5f, -4.5f)
        reflectiveQuadTo(80f, 608f)
        verticalLineToRelative(-22f)
        quadToRelative(0f, -12f, 5.5f, -23f)
        reflectiveQuadToRelative(15.5f, -18f)
        lineToRelative(299f, -209f)
        verticalLineToRelative(-176f)
        quadToRelative(0f, -33f, 23.5f, -56.5f)
        reflectiveQuadTo(480f, 80f)
        quadToRelative(33f, 0f, 56.5f, 23.5f)
        reflectiveQuadTo(560f, 160f)
        verticalLineToRelative(176f)
        lineToRelative(299f, 209f)
        quadToRelative(10f, 7f, 15.5f, 18f)
        reflectiveQuadToRelative(5.5f, 23f)
        verticalLineToRelative(22f)
        quadToRelative(0f, 26f, -21.5f, 40.5f)
        reflectiveQuadTo(813f, 653f)
        lineTo(560f, 552f)
        verticalLineToRelative(144f)
        lineToRelative(103f, 72f)
        quadToRelative(8f, 6f, 12.5f, 14.5f)
        reflectiveQuadTo(680f, 801f)
        verticalLineToRelative(24f)
        quadToRelative(0f, 20f, -16.5f, 32.5f)
        reflectiveQuadTo(627f, 864f)
        lineToRelative(-147f, -44f)
        lineToRelative(-147f, 44f)
        quadToRelative(-20f, 6f, -36.5f, -6.5f)
        reflectiveQuadTo(280f, 825f)
        verticalLineToRelative(-24f)
        quadToRelative(0f, -10f, 4.5f, -18.5f)
        reflectiveQuadTo(297f, 768f)
        lineToRelative(103f, -72f)
        verticalLineToRelative(-144f)
        close()
    }.path

    /** The subset of Compose's `PathBuilder` the icon uses, with SVG semantics for reflections. */
    private class PathBuilder {
        val path = Path()
        private var x = 0f
        private var y = 0f
        private var controlX = 0f
        private var controlY = 0f
        private var lastWasQuad = false

        private fun point(nx: Float, ny: Float, quad: Boolean, cx: Float = nx, cy: Float = ny) {
            x = nx
            y = ny
            controlX = cx
            controlY = cy
            lastWasQuad = quad
        }

        fun moveTo(ax: Float, ay: Float) {
            path.moveTo(ax, ay)
            point(ax, ay, false)
        }

        fun lineTo(ax: Float, ay: Float) {
            path.lineTo(ax, ay)
            point(ax, ay, false)
        }

        fun lineToRelative(dx: Float, dy: Float) = lineTo(x + dx, y + dy)

        fun verticalLineToRelative(dy: Float) = lineTo(x, y + dy)

        fun quadToRelative(dx1: Float, dy1: Float, dx2: Float, dy2: Float) {
            val cx = x + dx1
            val cy = y + dy1
            val ex = x + dx2
            val ey = y + dy2
            path.quadTo(cx, cy, ex, ey)
            point(ex, ey, true, cx, cy)
        }

        fun reflectiveQuadTo(ax: Float, ay: Float) {
            val cx = if (lastWasQuad) 2 * x - controlX else x
            val cy = if (lastWasQuad) 2 * y - controlY else y
            path.quadTo(cx, cy, ax, ay)
            point(ax, ay, true, cx, cy)
        }

        fun reflectiveQuadToRelative(dx: Float, dy: Float) = reflectiveQuadTo(x + dx, y + dy)

        fun close() {
            path.close()
        }
    }
}

/**
 * `Box(Modifier.size(...).paint(rememberVectorPainter(FlightIcon), colorFilter = tint(color)))`.
 * The painter keeps its intrinsic 24 dp size (`ContentScale.Inside`) and is centered.
 */
class FlightIconView(context: android.content.Context, color: Int) : android.view.View(context) {

    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val iconSize = minOf(dp(24f), width.toFloat(), height.toFloat())
        val scale = iconSize / FlightIcon.ViewportSize
        canvas.save()
        canvas.translate((width - iconSize) / 2f, (height - iconSize) / 2f)
        canvas.scale(scale, scale)
        canvas.drawPath(FlightIcon.path, paint)
        canvas.restore()
    }
}
