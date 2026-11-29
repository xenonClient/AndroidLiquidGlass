package io.github.xenonclient.liquidglass

import android.graphics.Canvas
import android.graphics.RenderNode
import android.os.Build
import android.view.View
import android.view.ViewGroup
import io.github.xenonclient.liquidglass.internal.SourceNodes
import androidx.annotation.RequiresApi
import io.github.xenonclient.liquidglass.internal.isRenderNodeSupported
import io.github.xenonclient.liquidglass.internal.isSelfOrDescendant

/**
 * Makes [host] record what it draws so that glasses outside it can show it through [backdrop].
 *
 * The host forwards these calls and does nothing else:
 *
 * ```
 * override fun draw(canvas: Canvas) = delegate.draw(canvas) { super.draw(it) }
 * override fun dispatchDraw(canvas: Canvas) = delegate.dispatchDraw(canvas) { super.dispatchDraw(it) }
 * override fun onDrawForeground(canvas: Canvas) = delegate.onDrawForeground(canvas) { super.onDrawForeground(it) }
 * override fun onDetachedFromWindow() { super.onDetachedFromWindow(); delegate.onDetachedFromWindow() }
 * ```
 *
 * Both `draw` and `dispatchDraw` are needed. A view group without a background skips `draw` and
 * the view system calls `dispatchDraw` directly; with a background, `draw` runs and calls
 * `dispatchDraw` itself. Intercepting only `dispatchDraw` loses the host's background.
 *
 * `onDrawForeground` keeps the host's foreground (and scroll bars) out of the recorded node and
 * draws it on the host's own canvas instead. A `RenderNode` created by an app has no animation
 * host, and Android 12+ ripples recorded into one never animate: a foreground `RippleDrawable`
 * would stay invisible. As a consequence the foreground is not part of the backdrop glasses see.
 *
 * On API 31 the host should also forward [ViewGroup.onDescendantInvalidated] to
 * [onDescendantInvalidated]; see that method.
 *
 * Limitations:
 * - Nothing is recorded below API 29, or when the canvas is not hardware accelerated; the host
 *   then draws normally and glasses show nothing.
 * - A host that is [View.INVISIBLE] or [View.GONE] is not drawn, so it is not recorded either.
 *   A host with `alpha = 0` is still recorded.
 * - Use on the UI thread only.
 */
class BackdropSourceDelegate(private val host: ViewGroup) {

    internal val nodes: SourceNodes? = if (isRenderNodeSupported()) SourceNodes() else null

    val backdrop: LayerBackdrop = LayerBackdrop(object : LayerSource {
        override val owner: View get() = host

        override val damageGeneration: Int get() = this@BackdropSourceDelegate.damageGeneration

        @RequiresApi(Build.VERSION_CODES.Q)
        override fun obtainNode(): RenderNode? {
            val nodes = nodes ?: return null
            nodes.ensureBackdropRecorded(host.width, host.height, onDraw)
            return nodes.backdrop
        }

        override fun isCycle(glass: View): Boolean = isSelfOrDescendant(glass, host)

        override fun cycleMessage(glass: View): String =
            "Glass $glass is $host or inside it, so it cannot show this backdrop: drawing it would " +
                    "make the source record itself. Put the glass outside the source container, or " +
                    "check Backdrop.canServe(glass) and use emptyBackdrop() instead."
    })

    /**
     * Wraps what glasses see. Call `drawContent` to draw the host's content. Corresponds to
     * `rememberLayerBackdrop(onDraw = { drawRect(color); drawContent() })` in the original; use it
     * to give a transparent source an opaque background behind glasses. It does not change what
     * the host shows on screen.
     */
    var onDraw: ((canvas: Canvas, drawContent: () -> Unit) -> Unit)? = null
        set(value) {
            field = value
            host.invalidate()
        }

    private var isRecording = false
    private var pendingForeground: ((Canvas) -> Unit)? = null

    /** Number of times the host was recorded. For tests. */
    internal var recordCount: Int = 0
        private set

    internal var damageGeneration: Int = 0
        private set

    fun draw(canvas: Canvas, superDraw: (Canvas) -> Unit) {
        drawThrough(canvas, superDraw)
    }

    fun dispatchDraw(canvas: Canvas, superDispatchDraw: (Canvas) -> Unit) {
        drawThrough(canvas, superDispatchDraw)
    }

    private fun drawThrough(canvas: Canvas, block: (Canvas) -> Unit) {
        val nodes = nodes
        // dispatchDraw re-enters while draw records; beginRecording on a node that is already
        // recording throws, so the nested call draws straight into the recording canvas.
        if (isRecording || nodes == null || !isRenderNodeSupported() || !canvas.isHardwareAccelerated) {
            block(canvas)
            return
        }
        isRecording = true
        try {
            nodes.record(host, canvas, onDraw, block)
        } finally {
            isRecording = false
        }
        recordCount++
        damageGeneration++

        val foreground = pendingForeground
        if (foreground != null) {
            pendingForeground = null
            foreground(canvas)
        }
    }

    /**
     * Defers the host's foreground while [draw] records, then draws it on the canvas the view
     * system passed to [draw], which belongs to the host's own node.
     */
    fun onDrawForeground(canvas: Canvas, superOnDrawForeground: (Canvas) -> Unit) {
        if (isRecording) {
            pendingForeground = superOnDrawForeground
        } else {
            superOnDrawForeground(canvas)
        }
    }

    /**
     * Notes that something inside the host was invalidated. Only API 31 needs it: glasses there
     * rebuild their render effect after the source changes, to avoid a platform bug where the
     * effect layer keeps showing stale content.
     */
    fun onDescendantInvalidated() {
        damageGeneration++
    }

    fun onDetachedFromWindow() {
        if (isRenderNodeSupported()) nodes?.discard()
    }
}
