package io.github.xenonclient.liquidglass.parity

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout
import io.github.xenonclient.liquidglass.BackdropEffectScope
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

    val spec = case.glass
    if (spec != null) {
        val glass = LiquidGlassLayout(context)
        glass.backdrop = source.backdrop
        glass.shape = spec.shape.toView()
        glass.effects = { spec.effects.forEach { applyView(it) } }
        spec.surfaceTint?.let { tint -> glass.onDrawSurface = surfaceTintDrawer(tint) }
        root.addView(glass, FrameLayout.LayoutParams(spec.width, spec.height).apply {
            leftMargin = spec.left
            topMargin = spec.top
        })
    }
    return root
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
    val hue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint
        blendMode = BlendMode.HUE
    }
    val translucent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = (tint and 0x00FFFFFF) or (((ParityCases.SurfaceTintAlpha * 255f + 0.5f).toInt()) shl 24)
    }
    return { canvas ->
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        canvas.drawRect(0f, 0f, w, h, hue)
        canvas.drawRect(0f, 0f, w, h, translucent)
    }
}
