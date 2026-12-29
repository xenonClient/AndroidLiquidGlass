/*
   Copyright 2025 Kyant

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.

   Modified: derived from Shaders.kt. The shape is several rounded rectangles merged by a smooth
   minimum instead of one, and divisions by a zero length are guarded.
   For one pane the results are the ones of the shaders in Shaders.kt.
 */

package io.github.xenonclient.liquidglass.internal

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.shapes.GlassUnion

private const val MAX_PANES = GlassUnion.MAX_PANES

/**
 * The distance function of [PaneField]. Each shader below folds the panes in a loop of its own:
 * `merged.x` is the distance so far and `merged.y` the weight of the pane, with which whatever
 * belongs to that pane is mixed in.
 */
internal const val PaneSDF = """
uniform int paneCount;
uniform float4 paneRects[$MAX_PANES];
uniform float2 paneCorners[$MAX_PANES];

float2 unit(float2 v) {
    return v / max(length(v), 0.00001);
}

float sdPane(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradPane(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x > 0.0 || cornerCoord.y > 0.0) {
        return sign(coord) * unit(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float2 mergePane(float sd, float paneSd, float blend) {
    float t = clamp((paneSd - sd) / max(blend, 0.01), -1.0, 1.0);
    float near = 1.0 - abs(t);
    return float2(
        min(sd, paneSd) - blend * near * near * (2.0 + abs(t)) / 6.0,
        0.5 - 0.5 * t * abs(t)
    );
}"""

private const val UnionRefractionUniforms = """
uniform shader content;

uniform float2 offset;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;
"""

private const val UnionRefractionLoop = """
    float2 point = coord + offset;
    float sd = 1000000.0;
    float2 grad = float2(0.0);
    float dispersion = 0.0;
    for (int i = 0; i < $MAX_PANES; i++) {
        if (i >= paneCount) break;
        float2 halfSize = paneRects[i].zw;
        float2 centeredCoord = point - paneRects[i].xy;
        float radius = paneCorners[i].x;
        float2 merged = mergePane(sd, sdPane(centeredCoord, halfSize, radius), paneCorners[i].y);
        sd = merged.x;
        if (merged.y > 0.0) {
            float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
            float2 paneGrad = unit(gradPane(centeredCoord, halfSize, gradRadius) + depthEffect * unit(centeredCoord));
            grad = mix(grad, paneGrad, merged.y);
            dispersion = mix(dispersion, (centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y), merged.y);
        }
    }
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float2 refractedCoord = coord + d * grad;
"""

/**
 * `grad` is not normalized after the loop. In the middle of a neck the directions of its two panes
 * cancel out, so the displacement fades to nothing there; normalized, it would flip from one side
 * to the other along a visible line.
 */
internal const val UnionRefractionShaderString = """
$UnionRefractionUniforms
$PaneSDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
$UnionRefractionLoop
    if (chromaticAberration == 0.0) {
        return content.eval(refractedCoord);
    }

    float2 dispersedCoord = d * grad * (chromaticAberration * dispersion);

    half4 color = half4(0.0);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object UnionShadersApi33 {

    /** Sets the uniforms of [PaneSDF]. The arrays are always sent whole. */
    fun setPanes(shader: RuntimeShader, field: PaneField) {
        shader.setIntUniform("paneCount", field.count)
        shader.setFloatUniform("paneRects", field.rects)
        shader.setFloatUniform("paneCorners", field.corners)
    }
}
