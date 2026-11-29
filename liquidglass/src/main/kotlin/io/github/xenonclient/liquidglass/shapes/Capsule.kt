/*
   Originally from io.github.kyant0:shapes:1.2.1 (https://github.com/Kyant0/Shapes),
   Capsule.kt, by Kyant.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.

   Modified: implements this library's Shape instead of the Compose Shape.
 */

package io.github.xenonclient.liquidglass.shapes

import android.graphics.Path

/** A rounded rectangle whose corner radius is half its shorter side. */
class Capsule(
    val style: RoundedCornerStyle = RoundedCornerStyle.Continuous
) : Shape {

    override fun cornerRadii(width: Float, height: Float, density: Float, layoutDirection: Int): FloatArray {
        val radius = minOf(width, height) * 0.5f
        return floatArrayOf(radius, radius, radius, radius)
    }

    override fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: Path) {
        val outline = ShapeOutline()
        resolveOutline(width, height, outline)
        out.set(outline.path)
    }

    internal fun resolveOutline(width: Float, height: Float, out: ShapeOutline) {
        val radius = minOf(width, height) * 0.5f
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
        if (other !is Capsule) return false

        if (style != other.style) return false

        return true
    }

    override fun hashCode(): Int {
        return style.hashCode()
    }

    override fun toString(): String {
        return "Capsule(style=$style)"
    }
}
