/*
   Originally from io.github.kyant0:shapes:1.2.1 (https://github.com/Kyant0/Shapes),
   RoundedRectangleOutline.kt, by Kyant.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.

   Modified: Compose Outline/Path/Size replaced with ShapeOutline and android.graphics.Path.
   The branch conditions and the curve arithmetic are unchanged.
 */

package io.github.xenonclient.liquidglass.shapes

import android.graphics.Path
import io.github.xenonclient.liquidglass.internal.PaneField

/**
 * The outline a [Shape] resolves to for a given size. Mirrors Compose's `Outline` kinds so the
 * clip can be applied the way Compose applies it: rectangles and uniform round rects through
 * `android.graphics.Outline.setRect`/`setRoundRect`, everything else through a path.
 *
 * [path] always holds the outline as a path, whatever the [kind].
 */
internal class ShapeOutline {

    var kind: Int = KIND_RECTANGLE
        private set

    /** Corner radius when [kind] is [KIND_ROUNDED]. */
    var radius: Float = 0f
        private set

    val path: Path = Path()

    /**
     * The panes of a [GlassUnion] that has several, where they can merge (API 33). Its shadow and
     * highlight are drawn from this instead of from [path].
     */
    var mergingField: PaneField? = null
        private set

    fun setRectangle(width: Float, height: Float) {
        kind = KIND_RECTANGLE
        radius = 0f
        mergingField = null
        path.reset()
        path.addRect(0f, 0f, width, height, Path.Direction.CCW)
    }

    fun setRounded(width: Float, height: Float, topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float) {
        val uniform = topLeft == topRight && topRight == bottomRight && bottomRight == bottomLeft
        // Compose sets a uniform round rect directly and turns any other round rect into a path.
        kind = if (uniform) KIND_ROUNDED else KIND_PATH
        radius = if (uniform) topLeft else 0f
        mergingField = null
        path.reset()
        path.addRoundRect(
            0f, 0f, width, height,
            floatArrayOf(
                topLeft, topLeft,
                topRight, topRight,
                bottomRight, bottomRight,
                bottomLeft, bottomLeft
            ),
            Path.Direction.CCW
        )
    }

    /** Marks [path] as the outline. The caller has already filled it. */
    fun setPath() {
        kind = KIND_PATH
        radius = 0f
        mergingField = null
    }

    /** Marks [path], already filled, as the outline of these panes. */
    fun setMerging(field: PaneField) {
        setPath()
        mergingField = field
    }

    companion object {
        const val KIND_RECTANGLE = 0
        const val KIND_ROUNDED = 1
        const val KIND_PATH = 2
    }
}

internal fun roundedRectangleOutline(
    width: Float,
    height: Float,
    radius: Float,
    style: RoundedCornerStyle,
    out: ShapeOutline
) {
    val maxRadius = minOf(width, height) * 0.5f
    when {
        radius == 0f -> {
            out.setRectangle(width, height)
        }

        style == RoundedCornerStyle.Circular || (width == height && radius >= maxRadius) -> {
            out.setRounded(width, height, radius, radius, radius, radius)
        }

        else -> {
            continuousCurvatureRoundedRectanglePath(width, height, radius, out.path)
            out.setPath()
        }
    }
}

internal fun roundedRectangleOutline(
    width: Float,
    height: Float,
    topLeft: Float,
    topRight: Float,
    bottomRight: Float,
    bottomLeft: Float,
    style: RoundedCornerStyle,
    out: ShapeOutline
) {
    val maxRadius = minOf(width, height) * 0.5f
    when {
        topLeft == 0f && topRight == 0f && bottomRight == 0f && bottomLeft == 0f -> {
            out.setRectangle(width, height)
        }

        style == RoundedCornerStyle.Circular ||
                (width == height && topLeft >= maxRadius && topRight >= maxRadius && bottomRight >= maxRadius && bottomLeft >= maxRadius) -> {
            out.setRounded(width, height, topLeft, topRight, bottomRight, bottomLeft)
        }

        else -> {
            continuousCurvatureRoundedRectanglePath(
                width = width,
                height = height,
                topLeft = topLeft,
                topRight = topRight,
                bottomRight = bottomRight,
                bottomLeft = bottomLeft,
                path = out.path
            )
            out.setPath()
        }
    }
}

private fun continuousCurvatureRoundedRectanglePath(
    width: Float,
    height: Float,
    radius: Float,
    path: Path
) {
    path.reset()
    path.apply {
        val cornerBuilder = ContinuousCurvatureRoundedRectangleCornerBuilder.Default
        val w = width.toDouble()
        val h = height.toDouble()

        val r = radius.toDouble()
        val tW = ((width * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        val tH = ((height * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        val p = cornerBuilder.getCornerBezierPoints(tW, tH)
        if (p.size < 20) return@apply

        var x = w - r
        var y = 0.0
        moveTo((x + p[0] * r).toFloat(), (y + p[1] * r).toFloat())
        cubicTo(
            (x + p[2] * r).toFloat(), (y + p[3] * r).toFloat(),
            (x + p[4] * r).toFloat(), (y + p[5] * r).toFloat(),
            (x + p[6] * r).toFloat(), (y + p[7] * r).toFloat()
        )
        cubicTo(
            (x + p[8] * r).toFloat(), (y + p[9] * r).toFloat(),
            (x + p[10] * r).toFloat(), (y + p[11] * r).toFloat(),
            (x + p[12] * r).toFloat(), (y + p[13] * r).toFloat()
        )
        cubicTo(
            (x + p[14] * r).toFloat(), (y + p[15] * r).toFloat(),
            (x + p[16] * r).toFloat(), (y + p[17] * r).toFloat(),
            (x + p[18] * r).toFloat(), (y + p[19] * r).toFloat()
        )

        x = w - r
        y = h
        lineTo((x + p[18] * r).toFloat(), (y - p[19] * r).toFloat())
        cubicTo(
            (x + p[16] * r).toFloat(), (y - p[17] * r).toFloat(),
            (x + p[14] * r).toFloat(), (y - p[15] * r).toFloat(),
            (x + p[12] * r).toFloat(), (y - p[13] * r).toFloat()
        )
        cubicTo(
            (x + p[10] * r).toFloat(), (y - p[11] * r).toFloat(),
            (x + p[8] * r).toFloat(), (y - p[9] * r).toFloat(),
            (x + p[6] * r).toFloat(), (y - p[7] * r).toFloat()
        )
        cubicTo(
            (x + p[4] * r).toFloat(), (y - p[5] * r).toFloat(),
            (x + p[2] * r).toFloat(), (y - p[3] * r).toFloat(),
            (x + p[0] * r).toFloat(), (y - p[1] * r).toFloat()
        )

        x = r
        y = h
        lineTo((x - p[0] * r).toFloat(), (y - p[1] * r).toFloat())
        cubicTo(
            (x - p[2] * r).toFloat(), (y - p[3] * r).toFloat(),
            (x - p[4] * r).toFloat(), (y - p[5] * r).toFloat(),
            (x - p[6] * r).toFloat(), (y - p[7] * r).toFloat()
        )
        cubicTo(
            (x - p[8] * r).toFloat(), (y - p[9] * r).toFloat(),
            (x - p[10] * r).toFloat(), (y - p[11] * r).toFloat(),
            (x - p[12] * r).toFloat(), (y - p[13] * r).toFloat()
        )
        cubicTo(
            (x - p[14] * r).toFloat(), (y - p[15] * r).toFloat(),
            (x - p[16] * r).toFloat(), (y - p[17] * r).toFloat(),
            (x - p[18] * r).toFloat(), (y - p[19] * r).toFloat()
        )

        x = r
        y = 0.0
        lineTo((x - p[18] * r).toFloat(), (y + p[19] * r).toFloat())
        cubicTo(
            (x - p[16] * r).toFloat(), (y + p[17] * r).toFloat(),
            (x - p[14] * r).toFloat(), (y + p[15] * r).toFloat(),
            (x - p[12] * r).toFloat(), (y + p[13] * r).toFloat()
        )
        cubicTo(
            (x - p[10] * r).toFloat(), (y + p[11] * r).toFloat(),
            (x - p[8] * r).toFloat(), (y + p[9] * r).toFloat(),
            (x - p[6] * r).toFloat(), (y + p[7] * r).toFloat()
        )
        cubicTo(
            (x - p[4] * r).toFloat(), (y + p[5] * r).toFloat(),
            (x - p[2] * r).toFloat(), (y + p[3] * r).toFloat(),
            (x - p[0] * r).toFloat(), (y + p[1] * r).toFloat()
        )

        close()
    }
}

private fun continuousCurvatureRoundedRectanglePath(
    width: Float,
    height: Float,
    topLeft: Float,
    topRight: Float,
    bottomRight: Float,
    bottomLeft: Float,
    path: Path
) {
    path.reset()
    path.apply {
        val cornerBuilder = ContinuousCurvatureRoundedRectangleCornerBuilder.Default
        val w = width.toDouble()
        val h = height.toDouble()

        var r = topRight.toDouble()
        var tW = ((width * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        var tH = ((height * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        var p = cornerBuilder.getCornerBezierPoints(tW, tH)
        if (p.size < 20) return@apply

        var x = w - r
        var y = 0.0
        moveTo((x + p[0] * r).toFloat(), (y + p[1] * r).toFloat())
        cubicTo(
            (x + p[2] * r).toFloat(), (y + p[3] * r).toFloat(),
            (x + p[4] * r).toFloat(), (y + p[5] * r).toFloat(),
            (x + p[6] * r).toFloat(), (y + p[7] * r).toFloat()
        )
        cubicTo(
            (x + p[8] * r).toFloat(), (y + p[9] * r).toFloat(),
            (x + p[10] * r).toFloat(), (y + p[11] * r).toFloat(),
            (x + p[12] * r).toFloat(), (y + p[13] * r).toFloat()
        )
        cubicTo(
            (x + p[14] * r).toFloat(), (y + p[15] * r).toFloat(),
            (x + p[16] * r).toFloat(), (y + p[17] * r).toFloat(),
            (x + p[18] * r).toFloat(), (y + p[19] * r).toFloat()
        )

        r = bottomRight.toDouble()
        tW = ((width * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        tH = ((height * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        p = cornerBuilder.getCornerBezierPoints(tW, tH)
        if (p.size < 20) return@apply

        x = w - r
        y = h
        lineTo((x + p[18] * r).toFloat(), (y - p[19] * r).toFloat())
        cubicTo(
            (x + p[16] * r).toFloat(), (y - p[17] * r).toFloat(),
            (x + p[14] * r).toFloat(), (y - p[15] * r).toFloat(),
            (x + p[12] * r).toFloat(), (y - p[13] * r).toFloat()
        )
        cubicTo(
            (x + p[10] * r).toFloat(), (y - p[11] * r).toFloat(),
            (x + p[8] * r).toFloat(), (y - p[9] * r).toFloat(),
            (x + p[6] * r).toFloat(), (y - p[7] * r).toFloat()
        )
        cubicTo(
            (x + p[4] * r).toFloat(), (y - p[5] * r).toFloat(),
            (x + p[2] * r).toFloat(), (y - p[3] * r).toFloat(),
            (x + p[0] * r).toFloat(), (y - p[1] * r).toFloat()
        )

        r = bottomLeft.toDouble()
        tW = ((width * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        tH = ((height * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        p = cornerBuilder.getCornerBezierPoints(tW, tH)
        if (p.size < 20) return@apply

        x = r
        y = h
        lineTo((x - p[0] * r).toFloat(), (y - p[1] * r).toFloat())
        cubicTo(
            (x - p[2] * r).toFloat(), (y - p[3] * r).toFloat(),
            (x - p[4] * r).toFloat(), (y - p[5] * r).toFloat(),
            (x - p[6] * r).toFloat(), (y - p[7] * r).toFloat()
        )
        cubicTo(
            (x - p[8] * r).toFloat(), (y - p[9] * r).toFloat(),
            (x - p[10] * r).toFloat(), (y - p[11] * r).toFloat(),
            (x - p[12] * r).toFloat(), (y - p[13] * r).toFloat()
        )
        cubicTo(
            (x - p[14] * r).toFloat(), (y - p[15] * r).toFloat(),
            (x - p[16] * r).toFloat(), (y - p[17] * r).toFloat(),
            (x - p[18] * r).toFloat(), (y - p[19] * r).toFloat()
        )

        r = topLeft.toDouble()
        tW = ((width * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        tH = ((height * 0.5 - r) / r).fastCoerceIn(0.0, 1.0)
        p = cornerBuilder.getCornerBezierPoints(tW, tH)
        if (p.size < 20) return@apply

        x = r
        y = 0.0
        lineTo((x - p[18] * r).toFloat(), (y + p[19] * r).toFloat())
        cubicTo(
            (x - p[16] * r).toFloat(), (y + p[17] * r).toFloat(),
            (x - p[14] * r).toFloat(), (y + p[15] * r).toFloat(),
            (x - p[12] * r).toFloat(), (y + p[13] * r).toFloat()
        )
        cubicTo(
            (x - p[10] * r).toFloat(), (y + p[11] * r).toFloat(),
            (x - p[8] * r).toFloat(), (y + p[9] * r).toFloat(),
            (x - p[6] * r).toFloat(), (y + p[7] * r).toFloat()
        )
        cubicTo(
            (x - p[4] * r).toFloat(), (y + p[5] * r).toFloat(),
            (x - p[2] * r).toFloat(), (y + p[3] * r).toFloat(),
            (x - p[0] * r).toFloat(), (y + p[1] * r).toFloat()
        )

        close()
    }
}

// Same semantics as fastCoerceIn for Double in Compose ui-util.
private fun Double.fastCoerceIn(minimumValue: Double, maximumValue: Double): Double {
    var value = this
    if (value < minimumValue) value = minimumValue
    if (value > maximumValue) value = maximumValue
    return value
}

// Same semantics as fastCoerceIn for Float in Compose ui-util.
internal fun Float.fastCoerceIn(minimumValue: Float, maximumValue: Float): Float {
    var value = this
    if (value < minimumValue) value = minimumValue
    if (value > maximumValue) value = maximumValue
    return value
}
