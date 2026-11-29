package io.github.xenonclient.liquidglass.parity

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.Rectangle
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle

/**
 * Renders a [ParityCase] with the original Compose library (:backdrop), through `drawBackdrop`.
 * Decorations the case does not use are passed as `null` explicitly.
 */
@Composable
fun ComposeParityScene(case: ParityCase, background: Bitmap) {
    val image = remember(background) { background.asImageBitmap() }
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .drawBehind { drawImage(image) }
        )
        case.glass?.let { ComposeGlass(it, backdrop) }
    }
}

@Composable
private fun ComposeGlass(glass: GlassSpec, source: Backdrop) {
    val shape = remember(glass) { glass.shape.toCompose() }
    val exported: LayerBackdrop? = if (glass.child != null) rememberLayerBackdrop() else null
    val backdrop = glass.combinedRect?.let { rect ->
        rememberCombinedBackdrop(source, rememberCanvasBackdrop { drawRectSpec(rect) })
    } ?: source
    val transform = glass.transform
    val layerBlock: (GraphicsLayerScope.() -> Unit)? = transform?.let { t ->
        {
            scaleX = t.scale
            scaleY = t.scale
            rotationZ = t.rotationZ
            translationX = t.translationX
            translationY = t.translationY
        }
    }
    Box(
        Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints.fixed(glass.width, glass.height))
                layout(glass.width, glass.height) { placeable.place(glass.left, glass.top) }
            }
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = { glass.effects.forEach { applyCompose(it) } },
                highlight = glass.highlight?.let { spec -> { spec.toCompose() } },
                shadow = glass.shadow?.let { spec -> { spec.toCompose() } },
                innerShadow = glass.innerShadow?.let { spec -> { spec.toCompose() } },
                layerBlock = layerBlock,
                exportedBackdrop = exported,
                onDrawBackdrop = glass.backdropOverlay?.let { rect ->
                    { drawBackdrop ->
                        drawBackdrop()
                        drawRectSpec(rect)
                    }
                } ?: { drawBackdrop -> drawBackdrop() },
                onDrawSurface = if (glass.surfaceTint != null || glass.surfaceColor != null) {
                    {
                        glass.surfaceTint?.let { drawSurfaceTint(Color(it)) }
                        glass.surfaceColor?.let { drawRect(Color(it)) }
                    }
                } else {
                    null
                }
            )
    ) {
        if (glass.child != null && exported != null) ComposeGlass(glass.child, exported)
    }
}

private fun DrawScope.drawRectSpec(rect: RectSpec) {
    drawRect(Color(rect.color), topLeft = Offset(rect.left, rect.top), size = Size(rect.width, rect.height))
}

private fun HighlightSpec.toCompose(): Highlight = when (this) {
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

private fun ShadowSpec.toCompose(): Shadow {
    val radius = radiusDp?.dp ?: Shadow.Default.radius
    val default = Shadow(radius = radius)
    return Shadow(
        radius = radius,
        offset = if (offsetXDp != null && offsetYDp != null) DpOffset(offsetXDp.dp, offsetYDp.dp) else default.offset,
        color = colorAlpha?.let { Color.Black.copy(alpha = it) } ?: default.color,
        alpha = alpha ?: default.alpha
    )
}

private fun InnerShadowSpec.toCompose(): InnerShadow {
    val default = radiusDp?.let { InnerShadow(radius = it.dp) } ?: InnerShadow.Default
    return default.copy(alpha = alpha ?: default.alpha)
}

private fun ShapeSpec.toCompose(): Shape {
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

private fun BackdropEffectScope.applyCompose(effect: EffectSpec) {
    when (effect) {
        EffectSpec.Vibrancy -> vibrancy()
        is EffectSpec.Blur -> blur(effect.radiusDp.dp.toPx(), if (effect.decal) TileMode.Decal else TileMode.Clamp)
        is EffectSpec.ColorControls -> colorControls(effect.brightness, effect.contrast, effect.saturation)
        is EffectSpec.Opacity -> opacity(effect.alpha)
        is EffectSpec.Lens -> lens(
            effect.refractionHeightDp.dp.toPx(),
            effect.refractionAmountDp.dp.toPx(),
            effect.depthEffect,
            effect.chromaticAberration
        )
        is EffectSpec.AlphaMask -> runtimeShaderEffect("AlphaMask", ParityCases.AlphaMaskShaderString, "content") {
            setFloatUniform("size", size.width, size.height)
            setColorUniform("tint", Color(effect.tint))
            setFloatUniform("tintIntensity", effect.tintIntensity)
        }
    }
}

// LiquidButton.kt:91~95.
private fun DrawScope.drawSurfaceTint(tint: Color) {
    drawRect(tint, blendMode = BlendMode.Hue)
    drawRect(tint.copy(alpha = ParityCases.SurfaceTintAlpha))
}
