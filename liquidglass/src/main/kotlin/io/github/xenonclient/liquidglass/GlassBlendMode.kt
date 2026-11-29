package io.github.xenonclient.liquidglass

/**
 * Blend modes for decorations. Mirrors `android.graphics.BlendMode` (API 29) and Compose's
 * `BlendMode`, but is a plain enum so that decorations can be created on any API level.
 * Decorations are only drawn from API 29, where each value maps to the platform mode of the
 * same name.
 */
enum class GlassBlendMode {
    Clear,
    Src,
    Dst,
    SrcOver,
    DstOver,
    SrcIn,
    DstIn,
    SrcOut,
    DstOut,
    SrcAtop,
    DstAtop,
    Xor,
    Plus,
    Modulate,
    Screen,
    Overlay,
    Darken,
    Lighten,
    ColorDodge,
    ColorBurn,
    HardLight,
    SoftLight,
    Difference,
    Exclusion,
    Multiply,
    Hue,
    Saturation,
    Color,
    Luminosity
}
