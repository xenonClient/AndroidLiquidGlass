package io.github.xenonclient.liquidglass.parity

/**
 * The parity cases of Prompts/10-library-core.xml §8. Both renderers read these definitions;
 * no number of a case is written anywhere else.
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
    val surfaceTint: Int? = null
)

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
}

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

    private val liquidButton = arrayOf(
        EffectSpec.Vibrancy,
        EffectSpec.Blur(2f),
        EffectSpec.Lens(12f, 24f)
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
        ParityCase("P17", glass(ShapeSpec.Capsule(), EffectSpec.Vibrancy, EffectSpec.Blur(8f), EffectSpec.Lens(24f, 24f)))
    )

    fun byId(id: String): ParityCase = all.first { it.id == id }
}
