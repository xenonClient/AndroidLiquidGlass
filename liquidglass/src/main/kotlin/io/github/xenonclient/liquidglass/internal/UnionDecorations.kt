package io.github.xenonclient.liquidglass.internal

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.highlight.HighlightStyle
import io.github.xenonclient.liquidglass.shadow.Shadow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil

/**
 * The shadow and the highlight of a `GlassUnion`, drawn from its distance function instead of its
 * path.
 *
 * HWUI rasterizes a concave path on the CPU and uploads it as a mask. The path decorations need
 * four of those, and while a pane moves every frame has new ones: on the test phone that alone
 * dropped frames. From the distance function they need none. The blurs are the ones the path
 * decorations have, so the two look the same.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class UnionDecorations {

    private val fill = RuntimeShader(UnionFillShaderString)
    private val fillPaint = Paint(ComposePaintFlags)
    private val cutPaint = Paint(ComposePaintFlags).also { it.blendMode = BlendMode.DST_OUT }

    private val blurred = RenderNode("LiquidGlassUnionShadow").apply { clipToBounds = false }
    private var blurRadius = Float.NaN

    private val highlightShader = RuntimeShader(UnionHighlightShaderString)
    private val highlightPaint = Paint(ComposePaintFlags)

    /**
     * Draws the blurred panes and cuts the panes themselves out. [canvas] starts [radius] times two
     * left of and above the glass, which is [width] by [height].
     *
     * The blur runs on a smaller picture that is drawn enlarged: a shadow has no detail a blur this
     * wide would leave, and blurring it at full size every frame costs more than the glass itself.
     */
    fun drawShadow(canvas: Canvas, shadow: Shadow, field: PaneField, radius: Float, offsetX: Float, offsetY: Float, width: Float, height: Float) {
        val sigma = if (radius > 0f) blurSigma(radius) else 0f
        var scale = 1
        while (sigma / (scale * 2) >= MIN_SCALED_SIGMA) scale *= 2
        if (blurRadius != radius) {
            blurRadius = radius
            val scaledRadius = (sigma / scale - 0.5f) / 0.57735f
            blurred.setRenderEffect(
                if (radius > 0f) RenderEffect.createBlurEffect(scaledRadius, scaledRadius, Shader.TileMode.DECAL) else null
            )
        }
        val origin = radius * 2f

        UnionShadersApi33.setPanes(fill, field)
        fill.setColorUniform("color", shadow.color)
        fillPaint.shader = fill
        val scaledWidth = ceil((width + origin * 2f + abs(offsetX)) / scale).toInt()
        val scaledHeight = ceil((height + origin * 2f + abs(offsetY)) / scale).toInt()
        blurred.setPosition(0, 0, scaledWidth, scaledHeight)
        val recording = blurred.beginRecording(scaledWidth, scaledHeight)
        try {
            recording.scale(1f / scale, 1f / scale)
            recording.translate(origin + offsetX, origin + offsetY)
            recording.drawRect(0f, 0f, width, height, fillPaint)
        } finally {
            blurred.endRecording()
        }
        canvas.scale(scale.toFloat(), scale.toFloat())
        canvas.drawRenderNode(blurred)
        canvas.scale(1f / scale, 1f / scale)

        fill.setColorUniform("color", Color.BLACK)
        cutPaint.shader = fill
        canvas.translate(origin, origin)
        canvas.drawRect(0f, 0f, width, height, cutPaint)
        canvas.translate(-origin, -origin)
    }

    /** Draws the rim. [canvas] has the glass's coordinates. */
    fun drawHighlight(canvas: Canvas, highlight: Highlight, field: PaneField, width: Float, height: Float, density: Float) {
        val style = highlight.style
        val shader = highlightShader
        UnionShadersApi33.setPanes(shader, field)
        shader.setColorUniform("color", style.color or (0xFF shl 24))
        shader.setFloatUniform("rimWidth", ceil(minOf(highlight.width.toPx(density), minOf(width, height) / 2f)))
        shader.setFloatUniform("rimSigma", blurSigma(highlight.blurRadius.toPx(density)))
        shader.setFloatUniform("angle", (if (style is HighlightStyle.Default) style.angle else 45f) * (PI / 180f).toFloat())
        shader.setFloatUniform("falloff", if (style is HighlightStyle.Default) style.falloff else 1f)
        shader.setFloatUniform(
            "lit",
            when (style) {
                is HighlightStyle.Default -> 1f
                is HighlightStyle.Ambient -> 2f
                else -> 0f
            }
        )
        highlightPaint.shader = shader
        // The shader carries the color without its alpha, like the shaders of the other shapes.
        highlightPaint.color = style.color
        canvas.drawRect(0f, 0f, width, height, highlightPaint)
    }

    fun discard() {
        blurred.discardDisplayList()
    }

    /**
     * The standard deviation HWUI gives a blur radius, for mask filters and render effects alike.
     * Without a blur, about what anti-aliasing does to an edge.
     */
    private fun blurSigma(radius: Float): Float = if (radius > 0f) 0.57735f * radius + 0.5f else 0.35f

    private companion object {
        /** How wide the blur stays on the smaller picture, in its pixels: enough to hide its size. */
        const val MIN_SCALED_SIGMA = 4f
    }
}
