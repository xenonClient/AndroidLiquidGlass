/*
   Originally from io.github.kyant0:shapes:1.2.1 (https://github.com/Kyant0/Shapes),
   Rectangle.kt, by Kyant.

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

/** A rectangle without rounded corners. */
data object Rectangle : Shape {

    override fun cornerRadii(width: Float, height: Float, density: Float, layoutDirection: Int): FloatArray {
        return floatArrayOf(0f, 0f, 0f, 0f)
    }

    override fun buildPath(width: Float, height: Float, density: Float, layoutDirection: Int, out: Path) {
        out.reset()
        out.addRect(0f, 0f, width, height, Path.Direction.CCW)
    }

    internal fun resolveOutline(width: Float, height: Float, out: ShapeOutline) {
        out.setRectangle(width, height)
    }
}
