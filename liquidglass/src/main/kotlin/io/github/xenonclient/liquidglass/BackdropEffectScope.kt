package io.github.xenonclient.liquidglass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.internal.RuntimeShadersApi33
import io.github.xenonclient.liquidglass.shapes.Shape

sealed interface RuntimeShaderCache {

    /**
     * Returns the shader cached under [key], creating it from [shaderString] the first time.
     * The cache lives as long as the glass stays attached.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun obtainRuntimeShader(key: String, shaderString: String): RuntimeShader
}

/**
 * The receiver of a glass's `effects` block. Effects run in call order: each one takes the result
 * of the previous one as its input.
 *
 * The block runs again when the glass's size, density or layout direction changes, when `effects`
 * or `shape` is assigned, and when `invalidateEffects()` is called. It does not track the values it
 * reads; call `invalidateEffects()` after changing them.
 */
sealed interface BackdropEffectScope : RuntimeShaderCache {

    val density: Float

    /** Width of the glass in pixels. */
    val width: Float

    /** Height of the glass in pixels. */
    val height: Float

    /** [View.LAYOUT_DIRECTION_LTR] or [View.LAYOUT_DIRECTION_RTL]. */
    val layoutDirection: Int

    val shape: Shape

    /**
     * How far, in pixels, the effect layer extends past each edge of the glass. Effects that sample
     * outside the glass raise it so that the samples exist.
     */
    var padding: Float

    /** The effect chain built so far, or `null`. Always `null` below API 31. */
    var renderEffect: RenderEffect?

    fun Dp.toPx(): Float
}

internal abstract class BackdropEffectScopeImpl : BackdropEffectScope {

    override var density: Float = 1f
    override var width: Float = 0f
    override var height: Float = 0f
    override var layoutDirection: Int = View.LAYOUT_DIRECTION_LTR
    override var padding: Float = 0f
    override var renderEffect: RenderEffect? = null

    private val runtimeShaders = HashMap<String, Any>()

    override fun Dp.toPx(): Float = value * density

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun obtainRuntimeShader(key: String, shaderString: String): RuntimeShader {
        return RuntimeShadersApi33.obtain(runtimeShaders, key, shaderString)
    }

    /** Returns `true` if any input changed. */
    fun update(density: Float, width: Float, height: Float, layoutDirection: Int): Boolean {
        val changed = density != this.density ||
                width != this.width ||
                height != this.height ||
                layoutDirection != this.layoutDirection

        if (changed) {
            this.density = density
            this.width = width
            this.height = height
            this.layoutDirection = layoutDirection
        }

        return changed
    }

    fun apply(effects: (BackdropEffectScope.() -> Unit)?) {
        padding = 0f
        renderEffect = null
        effects?.invoke(this)
    }

    fun reset() {
        density = 1f
        width = 0f
        height = 0f
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        padding = 0f
        renderEffect = null
        runtimeShaders.clear()
    }
}
