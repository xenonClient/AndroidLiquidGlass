package io.github.xenonclient.liquidglass.golden

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.Backdrop
import io.github.xenonclient.liquidglass.BackdropEffectScope
import io.github.xenonclient.liquidglass.DpOffset
import io.github.xenonclient.liquidglass.canvasBackdrop
import io.github.xenonclient.liquidglass.combinedBackdrop
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.highlight.HighlightStyle
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.BackdropSourceLayout
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.blur
import io.github.xenonclient.liquidglass.effects.colorControls
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.effects.opacity
import io.github.xenonclient.liquidglass.effects.runtimeShaderEffect
import io.github.xenonclient.liquidglass.effects.vibrancy
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.GlassPane
import io.github.xenonclient.liquidglass.shapes.GlassUnion
import io.github.xenonclient.liquidglass.shapes.Rectangle
import io.github.xenonclient.liquidglass.shapes.RoundedCornerStyle
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle
import io.github.xenonclient.liquidglass.shapes.Shape
import io.github.xenonclient.liquidglass.shapes.UnevenRoundedRectangle

/** Renders a [ParityCase] with the View library (:liquidglass). */
fun createViewParityScene(context: Context, case: ParityCase, background: Bitmap): View {
    val root = FrameLayout(context)
    val source = BackdropSourceLayout(context)
    source.addView(BitmapView(context, background), FrameLayout.LayoutParams(-1, -1))
    root.addView(source, FrameLayout.LayoutParams(-1, -1))

    // Shadows extend past the glass; the Compose side does not clip them either.
    root.clipChildren = false
    case.glass?.let { root.addView(createGlass(context, it, source.backdrop), layoutParams(it)) }
    return root
}

private fun layoutParams(spec: GlassSpec) = FrameLayout.LayoutParams(spec.width, spec.height).apply {
    leftMargin = spec.left
    topMargin = spec.top
}

private fun createGlass(context: Context, spec: GlassSpec, source: Backdrop): LiquidGlassLayout {
    val glass = LiquidGlassLayout(context)
    glass.backdrop = spec.combinedRect?.let { rect ->
        combinedBackdrop(source, canvasBackdrop { canvas -> drawRectSpec(canvas, rect) })
    } ?: source
    glass.shape = spec.shape.toView()
    glass.effects = { spec.effects.forEach { applyView(it) } }
    glass.highlight = spec.highlight?.toView()
    glass.shadow = spec.shadow?.toView()
    glass.innerShadow = spec.innerShadow?.toView()
    spec.backdropOverlay?.let { rect ->
        glass.onDrawBackdrop = { canvas, drawBackdrop ->
            drawBackdrop(canvas)
            drawRectSpec(canvas, rect)
        }
    }
    val tint = spec.surfaceTint?.let { surfaceTintDrawer(it) }
    val fill = spec.surfaceColor?.let { color -> Paint(ComposePaintFlags).apply { this.color = color } }
    if (tint != null || fill != null) {
        glass.onDrawSurface = { canvas ->
            tint?.invoke(canvas)
            fill?.let { canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), it) }
        }
    }
    spec.transform?.let {
        glass.scaleX = it.scale
        glass.scaleY = it.scale
        glass.rotation = it.rotationZ
        glass.translationX = it.translationX
        glass.translationY = it.translationY
    }
    spec.child?.let { child ->
        glass.addView(createGlass(context, child, glass.exportedBackdrop), layoutParams(child))
    }
    return glass
}

/** The flags of Compose's `Paint()` on Android. */
private const val ComposePaintFlags = Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG

private fun drawRectSpec(canvas: Canvas, rect: RectSpec) {
    val paint = Paint(ComposePaintFlags).apply { color = rect.color }
    canvas.drawRect(rect.left, rect.top, rect.left + rect.width, rect.top + rect.height, paint)
}

private fun HighlightSpec.toView(): Highlight = when (this) {
    HighlightSpec.Default -> Highlight.Default
    HighlightSpec.Ambient -> Highlight.Ambient
    HighlightSpec.Plain -> Highlight.Plain
    is HighlightSpec.Custom -> Highlight(
        width = widthDp.dp,
        blurRadius = blurRadiusDp.dp,
        alpha = alpha,
        style = HighlightStyle.Default(angle = angle, falloff = falloff)
    )
}

private fun ShadowSpec.toView(): Shadow {
    val radius = radiusDp?.dp ?: Shadow.Default.radius
    val default = Shadow(radius = radius)
    return Shadow(
        radius = radius,
        offset = if (offsetXDp != null && offsetYDp != null) DpOffset(offsetXDp.dp, offsetYDp.dp) else default.offset,
        color = colorAlpha?.let { (((it * 255f + 0.5f).toInt()) shl 24) } ?: default.color,
        alpha = alpha ?: default.alpha
    )
}

private fun InnerShadowSpec.toView(): InnerShadow {
    val default = radiusDp?.let { InnerShadow(radius = it.dp) } ?: InnerShadow.Default
    return default.copy(alpha = alpha ?: default.alpha)
}

private class BitmapView(context: Context, private val bitmap: Bitmap) : View(context) {
    override fun onDraw(canvas: Canvas) {
        canvas.drawBitmap(bitmap, 0f, 0f, null)
    }
}

private fun ShapeSpec.toView(): Shape {
    fun style(continuous: Boolean) = if (continuous) RoundedCornerStyle.Continuous else RoundedCornerStyle.Circular
    return when (this) {
        ShapeSpec.Rectangle -> Rectangle
        is ShapeSpec.Capsule -> Capsule(style(continuous))
        is ShapeSpec.Rounded -> RoundedRectangle(radiusDp.dp, style(continuous))
        is ShapeSpec.Uneven -> UnevenRoundedRectangle(
            topStart = topStartDp.dp,
            topEnd = topEndDp.dp,
            bottomEnd = bottomEndDp.dp,
            bottomStart = bottomStartDp.dp,
            style = style(continuous)
        )
        is ShapeSpec.Union -> GlassUnion(
            panes.map { GlassPane(it.left, it.top, it.right, it.bottom, it.radius, it.tint) },
            spacing
        )
    }
}

private fun BackdropEffectScope.applyView(effect: EffectSpec) {
    when (effect) {
        EffectSpec.Vibrancy -> vibrancy()
        is EffectSpec.Blur -> blur(effect.radiusDp.dp, if (effect.decal) Shader.TileMode.DECAL else Shader.TileMode.CLAMP)
        is EffectSpec.ColorControls -> colorControls(effect.brightness, effect.contrast, effect.saturation)
        is EffectSpec.Opacity -> opacity(effect.alpha)
        is EffectSpec.Lens -> lens(
            effect.refractionHeightDp.dp,
            effect.refractionAmountDp.dp,
            effect.depthEffect,
            effect.chromaticAberration
        )
        is EffectSpec.AlphaMask -> runtimeShaderEffect("AlphaMask", ParityCases.AlphaMaskShaderString, "content") {
            setFloatUniform("size", width, height)
            setColorUniform("tint", effect.tint)
            setFloatUniform("tintIntensity", effect.tintIntensity)
        }
    }
}

// LiquidButton.kt:91~95. Compose fills with an anti-aliased paint and stores alpha as
// (alpha * 255 + 0.5).toInt().
private fun surfaceTintDrawer(tint: Int): (Canvas) -> Unit {
    val hue = Paint(ComposePaintFlags).apply {
        color = tint
        blendMode = BlendMode.HUE
    }
    val translucent = Paint(ComposePaintFlags).apply {
        color = (tint and 0x00FFFFFF) or (((ParityCases.SurfaceTintAlpha * 255f + 0.5f).toInt()) shl 24)
    }
    return { canvas ->
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        canvas.drawRect(0f, 0f, w, h, hue)
        canvas.drawRect(0f, 0f, w, h, translucent)
    }
}
