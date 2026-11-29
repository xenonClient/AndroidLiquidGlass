package io.github.xenonclient.liquidglass

import android.graphics.Canvas
import android.view.View

/**
 * What a glass shows behind itself.
 *
 * A glass records [drawBackdrop] into its own effect layer and applies its effects to the result.
 * The canvas passed in [BackdropDrawScope] is in the glass's coordinate space, with the origin at
 * the glass's top-left corner.
 */
interface Backdrop {

    /**
     * Whether [drawBackdrop] depends on where the glass is relative to the backdrop. If `true`, the
     * glass re-records whenever it or the backdrop moves.
     */
    val isCoordinatesDependent: Boolean

    fun drawBackdrop(scope: BackdropDrawScope)

    /**
     * Returns `false` if [glass] cannot draw this backdrop, for example because [glass] is inside
     * the view the backdrop captures and drawing it would create a cycle. Never throws.
     *
     * A glass throws [IllegalStateException] when asked to draw a backdrop it cannot serve, so
     * callers that set backdrops dynamically should ask first and fall back to [emptyBackdrop].
     */
    fun canServe(glass: View): Boolean = true
}

/** A backdrop that draws nothing. A glass with this backdrop does not create an effect layer. */
fun emptyBackdrop(): Backdrop = EmptyBackdrop

internal object EmptyBackdrop : Backdrop {

    override val isCoordinatesDependent: Boolean = false

    override fun drawBackdrop(scope: BackdropDrawScope) {
    }

    override fun toString(): String = "EmptyBackdrop"
}

/**
 * The context a glass passes to [Backdrop.drawBackdrop] while it records its effect layer.
 *
 * [canvas] is always hardware accelerated: a glass does not record its effect layer otherwise.
 */
class BackdropDrawScope internal constructor() {

    private var _canvas: Canvas? = null
    private var _glass: View? = null

    /** The canvas to draw into. */
    val canvas: Canvas get() = checkNotNull(_canvas) { "BackdropDrawScope used outside drawBackdrop" }

    /** The view hosting the glass. */
    val glass: View get() = checkNotNull(_glass) { "BackdropDrawScope used outside drawBackdrop" }

    var density: Float = 1f
        private set

    /** Width of the glass in pixels. */
    var width: Float = 0f
        private set

    /** Height of the glass in pixels. */
    var height: Float = 0f
        private set

    internal fun set(canvas: Canvas, glass: View, density: Float, width: Float, height: Float) {
        _canvas = canvas
        _glass = glass
        this.density = density
        this.width = width
        this.height = height
    }

    /** Runs [block] with [canvas] as the canvas, then restores the previous one. */
    internal inline fun withCanvas(canvas: Canvas, block: () -> Unit) {
        val previous = _canvas
        _canvas = canvas
        try {
            block()
        } finally {
            _canvas = previous
        }
    }

    internal fun clear() {
        _canvas = null
        _glass = null
    }
}
