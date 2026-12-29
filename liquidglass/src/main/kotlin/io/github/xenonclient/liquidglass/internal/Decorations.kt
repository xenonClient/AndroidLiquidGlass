package io.github.xenonclient.liquidglass.internal

import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.GlassBlendMode
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.highlight.HighlightStyle
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.ShapeOutline
import kotlin.math.PI
import kotlin.math.ceil

/** The flags of Compose's `Paint()` on Android (`makeNativePaint`). */
internal const val ComposePaintFlags = Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG

/** `Canvas.drawOutline` of Compose, for an outline resolved by this library. */
internal fun drawOutline(canvas: Canvas, outline: ShapeOutline, width: Float, height: Float, paint: Paint) {
    when (outline.kind) {
        ShapeOutline.KIND_RECTANGLE -> canvas.drawRect(0f, 0f, width, height, paint)
        ShapeOutline.KIND_ROUNDED -> canvas.drawRoundRect(0f, 0f, width, height, outline.radius, outline.radius, paint)
        else -> canvas.drawPath(outline.path, paint)
    }
}

/** `Canvas.clipOutline` of the original (`internal/Outline.kt`). */
internal fun clipOutline(canvas: Canvas, outline: ShapeOutline, width: Float, height: Float) {
    if (outline.kind == ShapeOutline.KIND_RECTANGLE) {
        canvas.clipRect(0f, 0f, width, height)
    } else {
        canvas.clipPath(outline.path)
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
internal object BlendModesApi29 {

    fun toPlatform(mode: GlassBlendMode): BlendMode = when (mode) {
        GlassBlendMode.Clear -> BlendMode.CLEAR
        GlassBlendMode.Src -> BlendMode.SRC
        GlassBlendMode.Dst -> BlendMode.DST
        GlassBlendMode.SrcOver -> BlendMode.SRC_OVER
        GlassBlendMode.DstOver -> BlendMode.DST_OVER
        GlassBlendMode.SrcIn -> BlendMode.SRC_IN
        GlassBlendMode.DstIn -> BlendMode.DST_IN
        GlassBlendMode.SrcOut -> BlendMode.SRC_OUT
        GlassBlendMode.DstOut -> BlendMode.DST_OUT
        GlassBlendMode.SrcAtop -> BlendMode.SRC_ATOP
        GlassBlendMode.DstAtop -> BlendMode.DST_ATOP
        GlassBlendMode.Xor -> BlendMode.XOR
        GlassBlendMode.Plus -> BlendMode.PLUS
        GlassBlendMode.Modulate -> BlendMode.MODULATE
        GlassBlendMode.Screen -> BlendMode.SCREEN
        GlassBlendMode.Overlay -> BlendMode.OVERLAY
        GlassBlendMode.Darken -> BlendMode.DARKEN
        GlassBlendMode.Lighten -> BlendMode.LIGHTEN
        GlassBlendMode.ColorDodge -> BlendMode.COLOR_DODGE
        GlassBlendMode.ColorBurn -> BlendMode.COLOR_BURN
        GlassBlendMode.HardLight -> BlendMode.HARD_LIGHT
        GlassBlendMode.SoftLight -> BlendMode.SOFT_LIGHT
        GlassBlendMode.Difference -> BlendMode.DIFFERENCE
        GlassBlendMode.Exclusion -> BlendMode.EXCLUSION
        GlassBlendMode.Multiply -> BlendMode.MULTIPLY
        GlassBlendMode.Hue -> BlendMode.HUE
        GlassBlendMode.Saturation -> BlendMode.SATURATION
        GlassBlendMode.Color -> BlendMode.COLOR
        GlassBlendMode.Luminosity -> BlendMode.LUMINOSITY
    }
}

/**
 * A `RenderNode` configured the way Compose's `GraphicsLayerV29` configures its node, for the
 * properties the decorations use: alpha on the node, blend mode on the layer paint, and a
 * compositing layer when the strategy is `Offscreen`, the blend mode is not `SrcOver`, or a render
 * effect is set.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class DecorationLayer(name: String, private val offscreen: Boolean) {

    val node: RenderNode = RenderNode(name).apply {
        clipToBounds = false
        setUseCompositingLayer(offscreen, null)
        setHasOverlappingRendering(true)
    }

    private val layerPaint = Paint()
    var hasRenderEffect = false

    fun configure(alpha: Float, blendMode: GlassBlendMode) {
        node.alpha = alpha
        layerPaint.blendMode = BlendModesApi29.toPlatform(blendMode)
        val needsLayer = offscreen || blendMode != GlassBlendMode.SrcOver || hasRenderEffect
        node.setUseCompositingLayer(needsLayer, layerPaint)
        node.setHasOverlappingRendering(true)
    }
}

/**
 * Shadow, highlight and inner shadow, following `ShadowModifier.kt`, `HighlightModifier.kt` and
 * `InnerShadowModifier.kt` of the original. All methods draw in the glass's unscrolled coordinates.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class Decorations {

    private val shadowLayer = DecorationLayer("LiquidGlassShadow", offscreen = true)
    private val highlightLayer = DecorationLayer("LiquidGlassHighlight", offscreen = false)
    private val innerShadowLayer = DecorationLayer("LiquidGlassInnerShadow", offscreen = true)

    private val shadowPaint = Paint(ComposePaintFlags)
    private val highlightPaint = Paint(ComposePaintFlags).apply { style = Paint.Style.STROKE }
    private val innerShadowPaint = Paint(ComposePaintFlags)
    private val maskPaint = Paint(ComposePaintFlags).apply {
        color = Color.BLACK
        blendMode = BlendMode.CLEAR
    }

    private val shaders = HashMap<String, Any>()
    private var innerShadowRadius = Float.NaN

    /** A [UnionDecorations], once a union was drawn. Untyped: its class needs API 33. */
    private var union: Any? = null

    // What each node was last recorded from. The original's decoration nodes only redraw when
    // their own inputs change (shouldAutoInvalidate = false); re-recording them whenever the glass
    // moves would make HWUI re-render their layers (blurred shadows) every frame.
    private val shadowKey = RecordKey()
    private val highlightKey = RecordKey()
    private val innerShadowKey = RecordKey()

    /** Number of times a decoration node was recorded. For tests. */
    var recordCount: Int = 0
        private set

    private class RecordKey {
        private var decoration: Any? = null
        private var width = Float.NaN
        private var height = Float.NaN
        private var density = Float.NaN
        private var outlineGeneration = -1

        /** Returns true if the node must be recorded again, and remembers the new inputs. */
        fun update(node: RenderNode, decoration: Any, width: Float, height: Float, density: Float, outlineGeneration: Int): Boolean {
            if (node.hasDisplayList() &&
                decoration == this.decoration &&
                width == this.width &&
                height == this.height &&
                density == this.density &&
                outlineGeneration == this.outlineGeneration
            ) {
                return false
            }
            this.decoration = decoration
            this.width = width
            this.height = height
            this.density = density
            this.outlineGeneration = outlineGeneration
            return true
        }

        fun clear() {
            decoration = null
        }
    }

    // ShadowModifier.kt:73~111, 129~137.
    fun drawShadow(
        canvas: Canvas,
        shadow: Shadow,
        outline: ShapeOutline,
        width: Float,
        height: Float,
        density: Float,
        outlineGeneration: Int
    ) {
        val radius = shadow.radius.toPx(density)
        shadowLayer.configure(shadow.alpha, shadow.blendMode)
        val node = shadowLayer.node
        if (shadowKey.update(node, shadow, width, height, density, outlineGeneration)) {
            recordShadow(node, shadow, outline, width, height, density)
        }

        canvas.translate(-radius * 2f, -radius * 2f)
        canvas.drawRenderNode(node)
        canvas.translate(radius * 2f, radius * 2f)
    }

    private fun recordShadow(node: RenderNode, shadow: Shadow, outline: ShapeOutline, width: Float, height: Float, density: Float) {
        val radius = shadow.radius.toPx(density)
        val offsetX = shadow.offset.x.toPx(density)
        val offsetY = shadow.offset.y.toPx(density)
        val shadowWidth = ceil(width + radius * 4f + offsetX).toInt()
        val shadowHeight = ceil(height + radius * 4f + offsetY).toInt()

        val field = outline.mergingField
        if (field != null && isRuntimeShaderSupported()) {
            recordCount++
            node.setPosition(0, 0, shadowWidth, shadowHeight)
            val recording = node.beginRecording(shadowWidth, shadowHeight)
            try {
                obtainUnion().drawShadow(recording, shadow, field, radius, offsetX, offsetY, width, height)
            } finally {
                node.endRecording()
            }
            return
        }

        shadowPaint.color = shadow.color
        shadowPaint.maskFilter = if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) else null

        recordCount++
        node.setPosition(0, 0, shadowWidth, shadowHeight)
        val recording = node.beginRecording(shadowWidth, shadowHeight)
        try {
            recording.translate(radius * 2f + offsetX, radius * 2f + offsetY)
            drawOutline(recording, outline, width, height, shadowPaint)
            recording.translate(-offsetX, -offsetY)
            drawOutline(recording, outline, width, height, maskPaint)
            recording.translate(offsetX, offsetY)
            recording.translate(-(radius * 2f + offsetX), -(radius * 2f + offsetY))
        } finally {
            node.endRecording()
        }
    }

    // HighlightModifier.kt:87~133, 151~165.
    fun drawHighlight(
        canvas: Canvas,
        highlight: Highlight,
        outline: ShapeOutline,
        width: Float,
        height: Float,
        density: Float,
        outlineGeneration: Int
    ) {
        if (highlight.width.value <= 0f) return

        highlightLayer.configure(highlight.alpha, highlight.style.blendMode)
        val node = highlightLayer.node
        // Alpha and blend mode are node properties; the recording depends on the rest.
        val recorded = highlight.copy(alpha = 1f)
        if (highlightKey.update(node, recorded, width, height, density, outlineGeneration)) {
            recordHighlight(node, highlight, outline, width, height, density)
        }

        canvas.translate(-1f, -1f)
        canvas.drawRenderNode(node)
        canvas.translate(1f, 1f)
    }

    private fun recordHighlight(node: RenderNode, highlight: Highlight, outline: ShapeOutline, width: Float, height: Float, density: Float) {
        val safeWidth = ceil(width).toInt() + 2
        val safeHeight = ceil(height).toInt() + 2

        val field = outline.mergingField
        if (field == null) configureHighlightPaint(highlight, width, height, density)

        recordCount++
        node.setPosition(0, 0, safeWidth, safeHeight)
        val recording = node.beginRecording(safeWidth, safeHeight)
        try {
            recording.translate(1f, 1f)
            if (field != null && isRuntimeShaderSupported()) {
                obtainUnion().drawHighlight(recording, highlight, field, width, height, density)
            } else {
                recording.save()
                clipOutline(recording, outline, width, height)
                drawOutline(recording, outline, width, height, highlightPaint)
                recording.restore()
            }
            recording.translate(-1f, -1f)
        } finally {
            node.endRecording()
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun obtainUnion(): UnionDecorations = union as UnionDecorations? ?: UnionDecorations().also { union = it }

    private fun configureHighlightPaint(highlight: Highlight, width: Float, height: Float, density: Float) {
        val paint = highlightPaint
        paint.color = highlight.style.color
        paint.strokeWidth = ceil(minOf(highlight.width.toPx(density), minOf(width, height) / 2f)) * 2f
        val blurRadius = highlight.blurRadius.toPx(density)
        paint.maskFilter = if (blurRadius > 0f) BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL) else null
        if (isRuntimeShaderSupported()) {
            paint.shader = HighlightShadersApi33.create(highlight.style, width, height, shaders)
        }
    }

    // InnerShadowModifier.kt:78~133. Needs RenderEffect (API 31).
    @RequiresApi(Build.VERSION_CODES.S)
    fun drawInnerShadow(
        canvas: Canvas,
        shadow: InnerShadow,
        outline: ShapeOutline,
        width: Float,
        height: Float,
        density: Float,
        outlineGeneration: Int
    ) {
        val radius = shadow.radius.toPx(density)
        val offsetX = shadow.offset.x.toPx(density)
        val offsetY = shadow.offset.y.toPx(density)

        innerShadowPaint.color = shadow.color

        val node = innerShadowLayer.node
        innerShadowLayer.configure(shadow.alpha, shadow.blendMode)
        if (innerShadowRadius != radius) {
            val effect = if (radius > 0f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL) else null
            node.setRenderEffect(effect)
            innerShadowLayer.hasRenderEffect = effect != null
            innerShadowRadius = radius
        }

        if (innerShadowKey.update(node, shadow.copy(alpha = 1f), width, height, density, outlineGeneration)) {
            recordCount++
            // DrawScope.record() records at the draw scope's size.
            val recordWidth = width.toInt()
            val recordHeight = height.toInt()
            node.setPosition(0, 0, recordWidth, recordHeight)
            val recording = node.beginRecording(recordWidth, recordHeight)
            try {
                recording.save()
                clipOutline(recording, outline, width, height)
                drawOutline(recording, outline, width, height, innerShadowPaint)
                recording.translate(offsetX, offsetY)
                drawOutline(recording, outline, width, height, maskPaint)
                recording.translate(-offsetX, -offsetY)
                recording.restore()
            } finally {
                node.endRecording()
            }
        }

        val count = canvas.save()
        clipOutline(canvas, outline, width, height)
        canvas.drawRenderNode(node)
        canvas.restoreToCount(count)
    }

    fun discard() {
        shadowKey.clear()
        highlightKey.clear()
        innerShadowKey.clear()
        shadowLayer.node.discardDisplayList()
        highlightLayer.node.discardDisplayList()
        innerShadowLayer.node.discardDisplayList()
        if (isRuntimeShaderSupported()) (union as UnionDecorations?)?.discard()
    }

    fun reset() {
        shaders.clear()
        union = null
    }
}

/** `HighlightStyle.createShader` of the original, for the built-in styles. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object HighlightShadersApi33 {

    fun create(style: HighlightStyle, width: Float, height: Float, cache: HashMap<String, Any>): Shader? {
        return when (style) {
            is HighlightStyle.Default ->
                obtain(cache, "Default", DefaultHighlightShaderString).apply {
                    setFloatUniform("size", width, height)
                    setFloatUniform("cornerRadii", cornerRadii(width, height))
                    setColorUniform("color", style.color or (0xFF shl 24))
                    setFloatUniform("angle", style.angle * (PI / 180f).toFloat())
                    setFloatUniform("falloff", style.falloff)
                }

            is HighlightStyle.Ambient ->
                obtain(cache, "Ambient", AmbientHighlightShaderString).apply {
                    setFloatUniform("size", width, height)
                    setFloatUniform("cornerRadii", cornerRadii(width, height))
                    setFloatUniform("angle", 45f * (PI / 180f).toFloat())
                    setFloatUniform("falloff", 1f)
                }

            else -> null
        }
    }

    private fun obtain(cache: HashMap<String, Any>, key: String, shaderString: String): RuntimeShader =
        cache.getOrPut(key) { RuntimeShader(shaderString) } as RuntimeShader

    // Kept as in the original: HighlightNode passes its caching wrapper shape, which is never a
    // CornerBasedShape, so getCornerRadii always returns half the shorter side for every corner
    // (HighlightModifier.kt:156~161, HighlightStyle.kt:115~118). The real corner radii are not used.
    private fun cornerRadii(width: Float, height: Float): FloatArray {
        val maxRadius = minOf(width, height) / 2f
        return FloatArray(4) { maxRadius }
    }
}
