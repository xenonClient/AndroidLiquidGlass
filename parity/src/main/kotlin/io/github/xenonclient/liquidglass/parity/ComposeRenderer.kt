package io.github.xenonclient.liquidglass.parity

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import com.kyant.shapes.Rectangle
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle

/** Renders a [ParityCase] with the original Compose library (:backdrop). */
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
        val glass = case.glass
        if (glass != null) {
            val shape = remember(glass) { glass.shape.toCompose() }
            Box(
                Modifier
                    .layout { measurable, _ ->
                        val placeable = measurable.measure(Constraints.fixed(glass.width, glass.height))
                        layout(glass.width, glass.height) { placeable.place(glass.left, glass.top) }
                    }
                    .drawPlainBackdrop(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = { glass.effects.forEach { applyCompose(it) } },
                        onDrawSurface = glass.surfaceTint?.let { tint -> { drawSurfaceTint(Color(tint)) } }
                    )
            )
        }
    }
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
