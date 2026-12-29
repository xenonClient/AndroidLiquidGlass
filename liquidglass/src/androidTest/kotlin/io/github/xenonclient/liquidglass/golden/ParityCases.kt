package io.github.xenonclient.liquidglass.golden

/**
 * The parity cases of Prompts/10-library-core.xml §8, moved from the removed :parity module.
 * There, each case was drawn with the original Compose library and with this one and compared;
 * the View renderings that passed are the goldens under `assets/goldens/`.
 */
data class ParityCase(
    val id: String,
    val glass: GlassSpec?
) {
    override fun toString(): String = id
}

data class GlassSpec(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val shape: ShapeSpec,
    val effects: List<EffectSpec>,
    /** `LiquidButton.kt:91~99`: a Hue-blended tint and the same tint at 0.75 alpha. */
    val surfaceTint: Int? = null,
    /** A plain fill drawn in `onDrawSurface`. */
    val surfaceColor: Int? = null,
    val highlight: HighlightSpec? = null,
    val shadow: ShadowSpec? = null,
    val innerShadow: InnerShadowSpec? = null,
    /** Compose: `layerBlock`. View: the host's transformation properties. */
    val transform: TransformSpec? = null,
    /** The backdrop is `combinedBackdrop(source, canvasBackdrop { this rectangle })`. */
    val combinedRect: RectSpec? = null,
    /** `onDrawBackdrop` draws the backdrop, then this rectangle. */
    val backdropOverlay: RectSpec? = null,
    /** A glass inside this one, showing this glass's exported backdrop. Coordinates are relative. */
    val child: GlassSpec? = null
)

data class RectSpec(val color: Int, val left: Float, val top: Float, val width: Float, val height: Float)

data class TransformSpec(val scale: Float, val rotationZ: Float, val translationX: Float, val translationY: Float)

sealed interface HighlightSpec {
    data object Default : HighlightSpec
    data object Ambient : HighlightSpec
    data object Plain : HighlightSpec
    data class Custom(
        val widthDp: Float,
        val blurRadiusDp: Float,
        val alpha: Float,
        val angle: Float,
        val falloff: Float
    ) : HighlightSpec
}

/** `null` fields take the original defaults. [colorAlpha] is the alpha of a black color. */
data class ShadowSpec(
    val radiusDp: Float? = null,
    val offsetXDp: Float? = null,
    val offsetYDp: Float? = null,
    val colorAlpha: Float? = null,
    val alpha: Float? = null
)

/** `null` fields take the original defaults. */
data class InnerShadowSpec(val radiusDp: Float? = null, val alpha: Float? = null)

sealed interface ShapeSpec {
    data object Rectangle : ShapeSpec
    data class Capsule(val continuous: Boolean = true) : ShapeSpec
    data class Rounded(val radiusDp: Float, val continuous: Boolean = true) : ShapeSpec
    data class Uneven(
        val topStartDp: Float,
        val topEndDp: Float,
        val bottomEndDp: Float,
        val bottomStartDp: Float,
        val continuous: Boolean = true
    ) : ShapeSpec

    /** Not in the original. Pixels, relative to the glass. */
    data class Union(val panes: List<PaneSpec>, val spacing: Float) : ShapeSpec
}

data class PaneSpec(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val radius: Float,
    val tint: Int = 0
)

sealed interface EffectSpec {
    data object Vibrancy : EffectSpec
    data class Blur(val radiusDp: Float, val decal: Boolean = false) : EffectSpec
    data class ColorControls(val brightness: Float, val contrast: Float, val saturation: Float) : EffectSpec
    data class Opacity(val alpha: Float) : EffectSpec
    data class Lens(
        val refractionHeightDp: Float,
        val refractionAmountDp: Float,
        val depthEffect: Boolean = false,
        val chromaticAberration: Boolean = false
    ) : EffectSpec

    /** The shader of `ProgressiveBlurContent.kt`, with its uniforms. */
    data class AlphaMask(val tint: Int, val tintIntensity: Float) : EffectSpec
}

object ParityCases {

    /** Copied from app/.../destinations/ProgressiveBlurContent.kt. */
    const val AlphaMaskShaderString = """
    uniform shader content;
    
    uniform float2 size;
    layout(color) uniform half4 tint;
    uniform float tintIntensity;
    
    half4 main(float2 coord) {
        float blurAlpha = smoothstep(size.y, size.y * 0.5, coord.y);
        float tintAlpha = smoothstep(size.y, size.y * 0.5, coord.y);
        return mix(content.eval(coord) * blurAlpha, tint * tintAlpha, tintIntensity);
    }"""

    const val SurfaceTintAlpha = 0.75f

    private fun glass(shape: ShapeSpec, vararg effects: EffectSpec, surfaceTint: Int? = null) =
        GlassSpec(
            left = 140,
            top = 900,
            width = 800,
            height = 360,
            shape = shape,
            effects = effects.toList(),
            surfaceTint = surfaceTint
        )

    /** The glass the decoration cases draw on: no effects, so only the decoration differs. */
    private fun decorated(
        highlight: HighlightSpec? = null,
        shadow: ShadowSpec? = null,
        innerShadow: InnerShadowSpec? = null,
        shape: ShapeSpec = ShapeSpec.Rounded(24f)
    ) = glass(shape).copy(highlight = highlight, shadow = shadow, innerShadow = innerShadow)

    private val liquidButton = arrayOf(
        EffectSpec.Vibrancy,
        EffectSpec.Blur(2f),
        EffectSpec.Lens(12f, 24f)
    )

    /** A circle, a capsule and a circle, as in the input row of a chat. */
    private fun row(leftGap: Float, rightGap: Float, leftTint: Int = 0, rightTint: Int = 0) = listOf(
        PaneSpec(0f, 100f, 160f, 260f, 80f, leftTint),
        PaneSpec(160f + leftGap, 100f, 640f - rightGap, 260f, 80f),
        PaneSpec(640f, 100f, 800f, 260f, 80f, rightTint)
    )

    private fun union(panes: List<PaneSpec>) =
        glass(ShapeSpec.Union(panes, spacing = 18f), *liquidButton).copy(highlight = HighlightSpec.Default, shadow = ShadowSpec())

    /**
     * Glasses of several panes. The original has nothing like them, so their goldens are the
     * renderings that were looked at when the shape was added (Prompts/60-glass-union.report.md).
     */
    val unions: List<ParityCase> = listOf(
        ParityCase("U01", union(row(leftGap = 24f, rightGap = 24f))),
        ParityCase("U02", union(row(leftGap = 9f, rightGap = 3f))),
        ParityCase(
            "U03",
            union(listOf(PaneSpec(60f, 40f, 460f, 240f, 60f), PaneSpec(380f, 120f, 740f, 340f, 90f)))
        ),
        ParityCase(
            "U04",
            union(row(leftGap = 6f, rightGap = -60f, leftTint = 0xFFFF8D28.toInt(), rightTint = 0xFF0088FF.toInt()))
        )
    )

    val all: List<ParityCase> = listOf(
        ParityCase("P00", null),
        ParityCase("P01", glass(ShapeSpec.Rectangle)),
        ParityCase("P02", glass(ShapeSpec.Rectangle, EffectSpec.Blur(2f))),
        ParityCase("P03", glass(ShapeSpec.Rectangle, EffectSpec.Blur(16f))),
        ParityCase("P04", glass(ShapeSpec.Rectangle, EffectSpec.Vibrancy)),
        ParityCase("P05", glass(ShapeSpec.Rectangle, EffectSpec.ColorControls(0.2f, 1.2f, 1.5f))),
        ParityCase("P06", glass(ShapeSpec.Rectangle, EffectSpec.Opacity(0.5f))),
        ParityCase("P07", glass(ShapeSpec.Capsule(), EffectSpec.Lens(12f, 24f))),
        ParityCase("P08", glass(ShapeSpec.Rounded(32f), EffectSpec.Lens(16f, 32f))),
        ParityCase("P09", glass(ShapeSpec.Rounded(32f), EffectSpec.Lens(16f, 32f, depthEffect = true))),
        ParityCase("P10", glass(ShapeSpec.Capsule(), EffectSpec.Lens(12f, 24f, chromaticAberration = true))),
        ParityCase("P11", glass(ShapeSpec.Capsule(), *liquidButton)),
        ParityCase("P12", glass(ShapeSpec.Rounded(32f, continuous = false), EffectSpec.Blur(8f))),
        ParityCase("P13", glass(ShapeSpec.Uneven(8f, 24f, 48f, 16f), EffectSpec.Lens(8f, 16f))),
        ParityCase(
            "P14",
            glass(ShapeSpec.Rectangle, EffectSpec.Blur(4f), EffectSpec.AlphaMask(tint = 0xFFFFFFFF.toInt(), tintIntensity = 0.8f))
        ),
        ParityCase("P15", glass(ShapeSpec.Capsule(), *liquidButton, surfaceTint = 0xFF0088FF.toInt())),
        ParityCase("P16", glass(ShapeSpec.Rectangle, EffectSpec.Blur(8f, decal = true))),
        ParityCase("P17", glass(ShapeSpec.Capsule(), EffectSpec.Vibrancy, EffectSpec.Blur(8f), EffectSpec.Lens(24f, 24f))),

        ParityCase("P20", decorated(highlight = HighlightSpec.Default)),
        ParityCase("P21", decorated(highlight = HighlightSpec.Ambient)),
        ParityCase("P22", decorated(highlight = HighlightSpec.Plain)),
        ParityCase("P23", decorated(highlight = HighlightSpec.Custom(2f, 1f, 0.6f, angle = 120f, falloff = 2f))),
        ParityCase("P24", decorated(shadow = ShadowSpec())),
        ParityCase("P25", decorated(shadow = ShadowSpec(12f, 4f, 8f, colorAlpha = 0.3f, alpha = 0.8f))),
        ParityCase("P26", decorated(innerShadow = InnerShadowSpec())),
        ParityCase("P27", decorated(innerShadow = InnerShadowSpec(radiusDp = 8f, alpha = 0.6f))),
        ParityCase(
            "P28",
            glass(ShapeSpec.Capsule(), *liquidButton).copy(highlight = HighlightSpec.Default, shadow = ShadowSpec())
        ),
        // GlassPlaygroundContent.kt:125~137: a sheet exporting its backdrop to a control inside it.
        ParityCase(
            "P29",
            GlassSpec(
                left = 90,
                top = 760,
                width = 900,
                height = 640,
                shape = ShapeSpec.Rounded(32f),
                effects = listOf(EffectSpec.Vibrancy, EffectSpec.Blur(4f), EffectSpec.Lens(16f, 32f)),
                surfaceColor = 0x80FFFFFF.toInt(),
                highlight = HighlightSpec.Plain,
                child = GlassSpec(
                    left = 120,
                    top = 220,
                    width = 420,
                    height = 160,
                    shape = ShapeSpec.Capsule(),
                    effects = listOf(EffectSpec.Blur(2f), EffectSpec.Lens(10f, 14f)),
                    highlight = HighlightSpec.Ambient
                )
            )
        ),
        ParityCase(
            "P30",
            glass(ShapeSpec.Rounded(32f), EffectSpec.Vibrancy, EffectSpec.Blur(4f))
                .copy(combinedRect = RectSpec(0x8000C853.toInt(), 120f, 60f, 360f, 200f))
        ),
        ParityCase(
            "P31",
            glass(ShapeSpec.Capsule(), *liquidButton)
                .copy(transform = TransformSpec(scale = 1.2f, rotationZ = 15f, translationX = 40f, translationY = -30f))
        ),
        ParityCase(
            "P32",
            glass(ShapeSpec.Rounded(32f), EffectSpec.Blur(8f), EffectSpec.Lens(16f, 32f))
                .copy(backdropOverlay = RectSpec(0x80FF1744.toInt(), 80f, 80f, 300f, 160f))
        ),
        ParityCase(
            "P33",
            decorated(
                highlight = HighlightSpec.Default,
                shadow = ShadowSpec(),
                innerShadow = InnerShadowSpec(),
                shape = ShapeSpec.Rounded(32f)
            )
        )
    )

    fun byId(id: String): ParityCase = (all + unions).first { it.id == id }
}
