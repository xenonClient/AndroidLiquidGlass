/*
   Originally from io.github.kyant0:shapes:1.2.1 (https://github.com/Kyant0/Shapes),
   UnevenRoundedRectangle.kt, by Kyant.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.

   Modified: implements this library's Shape instead of the Compose Shape; copy is not ported.
 */

package io.github.xenonclient.liquidglass.shapes

import android.graphics.Path
import android.view.View
import io.github.xenonclient.liquidglass.Dp
import io.github.xenonclient.liquidglass.dp

/** A rectangle with a separate radius on each corner. Start and end follow the layout direction. */
class UnevenRoundedRectangle(
    val cornerRadii: RectangleCornerRadii,
    val style: RoundedCornerStyle = RoundedCornerStyle.Continuous
) : Shape {

    constructor(
        topStart: Dp = 0f.dp,
        topEnd: Dp = 0f.dp,
        bottomEnd: Dp = 0f.dp,
        bottomStart: Dp = 0f.dp,
        style: RoundedCornerStyle = RoundedCornerStyle.Continuous
    ) : this(
        cornerRadii = RectangleCornerRadii(
            topStart = topStart,
            topEnd = topEnd,
            bottomEnd = bottomEnd,
            bottomStart = bottomStart
        ),
        style = style
    )

    override fun cornerRadii(width: Float, height: Float, density: Float, layoutDirection: Int): FloatArray {
        val maxRadius = minOf(width, height) * 0.5f
        val topStart = cornerRadii.topStart.toPx(density).fastCoerceIn(0f, maxRadius)
        val topEnd = cornerRadii.topEnd.toPx(density).fastCoerceIn(0f, maxRadius)
        val bottomEnd = cornerRadii.bottomEnd.toPx(density).fastCoerceIn(0f, maxRadius)
        val bottomStart = cornerRadii.bottomStart.toPx(density).fastCoerceIn(0f, maxRadius)

        return if (layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            floatArrayOf(topEnd, topStart, bottomStart, bottomEnd)
        } else {
            floatArrayOf(topStart, topEnd, bottomEnd, bottomStart)
        }
    }

    override fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: Path) {
        val outline = ShapeOutline()
        resolveOutline(width, height, density, layoutDirection, outline)
        out.set(outline.path)
    }

    internal fun resolveOutline(width: Float, height: Float, density: Float, layoutDirection: Int, out: ShapeOutline) {
        val corners = cornerRadii(width, height, density, layoutDirection)
        roundedRectangleOutline(
            width = width,
            height = height,
            topLeft = corners[0],
            topRight = corners[1],
            bottomRight = corners[2],
            bottomLeft = corners[3],
            style = style,
            out = out
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UnevenRoundedRectangle) return false

        if (cornerRadii != other.cornerRadii) return false
        if (style != other.style) return false

        return true
    }

    override fun hashCode(): Int {
        var result = cornerRadii.hashCode()
        result = 31 * result + style.hashCode()
        return result
    }

    override fun toString(): String {
        return "RoundedRectangle(cornerRadii=$cornerRadii, style=$style)"
    }
}
