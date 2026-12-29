package io.github.xenonclient.liquidglass.internal

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * The tint of a glass as the catalog's `LiquidButton` draws it: the backdrop takes the hue of the
 * tint, then the tint goes over it at this much of its own alpha.
 */
private const val TINT_OPACITY = 0.75f

/**
 * Draws the tints of a `GlassUnion`'s panes, on a canvas that is already clipped to the panes.
 *
 * From API 33 a shader mixes them where panes merge. Below that, and on software canvases, which
 * reject runtime shaders, each pane is filled with its own tint, without the hue.
 */
internal class PaneTints {

    private val paint = Paint(ComposePaintFlags)
    private var shaderPaints: PaneTintsApi33? = null

    fun draw(canvas: Canvas, field: PaneField, width: Float, height: Float) {
        if (!field.hasTint) return
        if (isRuntimeShaderSupported() && canvas.isHardwareAccelerated) {
            val shaderPaints = shaderPaints ?: PaneTintsApi33().also { shaderPaints = it }
            shaderPaints.draw(canvas, field, width, height)
            return
        }
        for (i in 0 until field.count) {
            val tint = field.tints[i]
            if (tint ushr 24 == 0) continue
            val x = field.rects[i * 4]
            val y = field.rects[i * 4 + 1]
            val halfWidth = field.rects[i * 4 + 2]
            val halfHeight = field.rects[i * 4 + 3]
            val radius = field.corners[i * 2]
            paint.color = colorWithAlpha(tint, (tint ushr 24) / 255f * TINT_OPACITY)
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight, radius, radius, paint)
        }
    }

    fun reset() {
        shaderPaints = null
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class PaneTintsApi33 {

    private val shader = RuntimeShader(UnionTintShaderString)
    private val huePaint = Paint(ComposePaintFlags).also {
        it.shader = shader
        it.blendMode = BlendMode.HUE
    }
    private val fillPaint = Paint(ComposePaintFlags).also {
        it.shader = shader
        it.alpha = (TINT_OPACITY * 255f + 0.5f).toInt()
    }

    fun draw(canvas: Canvas, field: PaneField, width: Float, height: Float) {
        UnionShadersApi33.setPanes(shader, field)
        UnionShadersApi33.setTints(shader, field)
        canvas.drawRect(0f, 0f, width, height, huePaint)
        canvas.drawRect(0f, 0f, width, height, fillPaint)
    }
}
