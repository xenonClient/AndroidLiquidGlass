/*
   Originally from io.github.kyant0:shapes:1.2.1 (https://github.com/Kyant0/Shapes),
   RoundedRectangle.kt, by Kyant.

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
import io.github.xenonclient.liquidglass.Dp

/** A rectangle with the same [cornerRadius] on every corner. */
class RoundedRectangle(
    val cornerRadius: Dp,
    val style: RoundedCornerStyle = RoundedCornerStyle.Continuous
) : Shape {

    override fun cornerRadii(width: Float, height: Float, density: Float, layoutDirection: Int): FloatArray {
        val radius = cornerRadius.toPx(density).fastCoerceIn(0f, minOf(width, height) * 0.5f)
        return floatArrayOf(radius, radius, radius, radius)
    }

    override fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: Path) {
        val outline = ShapeOutline()
        resolveOutline(width, height, density, outline)
        out.set(outline.path)
    }

    internal fun resolveOutline(width: Float, height: Float, density: Float, out: ShapeOutline) {
        val radius = cornerRadius.toPx(density).fastCoerceIn(0f, minOf(width, height) * 0.5f)
        roundedRectangleOutline(
            width = width,
            height = height,
            radius = radius,
            style = style,
            out = out
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RoundedRectangle) return false

        if (cornerRadius != other.cornerRadius) return false
        if (style != other.style) return false

        return true
    }

    override fun hashCode(): Int {
        var result = cornerRadius.hashCode()
        result = 31 * result + style.hashCode()
        return result
    }

    override fun toString(): String {
        return "RoundedRectangle(cornerRadius=$cornerRadius, style=$style)"
    }
}
