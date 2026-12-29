package io.github.xenonclient.liquidglass

import android.graphics.Canvas
import android.graphics.Matrix
import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.internal.Decorations
import io.github.xenonclient.liquidglass.internal.GlassEffectApi31
import io.github.xenonclient.liquidglass.internal.GlassNodes
import io.github.xenonclient.liquidglass.internal.PaneTints
import io.github.xenonclient.liquidglass.internal.clipOutline
import io.github.xenonclient.liquidglass.internal.isRenderEffectSupported
import io.github.xenonclient.liquidglass.internal.isRenderNodeSupported
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.GlassUnion
import io.github.xenonclient.liquidglass.shapes.Rectangle
import io.github.xenonclient.liquidglass.shapes.Shape
import io.github.xenonclient.liquidglass.shapes.ShapeOutline
import io.github.xenonclient.liquidglass.shapes.resolveShapeOutline

/**
 * Draws [host] as a glass: the [backdrop] seen through [effects], clipped to [shape], with the
 * host's own drawing on top.
 *
 * The host forwards these calls and does nothing else:
 *
 * ```
 * override fun draw(canvas: Canvas) = delegate.draw(canvas) { super.draw(it) }
 * override fun onDrawForeground(canvas: Canvas) = delegate.onDrawForeground(canvas) { super.onDrawForeground(it) }
 * override fun onAttachedToWindow() { super.onAttachedToWindow(); delegate.onAttachedToWindow() }
 * override fun onDetachedFromWindow() { super.onDetachedFromWindow(); delegate.onDetachedFromWindow() }
 * ```
 *
 * Drawing order, bottom to top:
 * 1. [shadow], outside the shape.
 * 2. Clipped to [shape]: [onDrawBehind], the backdrop with [effects] applied ([onDrawBackdrop]
 *    wraps it), the tints of a [GlassUnion]'s panes, [onDrawSurface], the host's own drawing
 *    (background, content, children), [onDrawFront].
 * 3. The host's foreground, clipped to [shape].
 * 4. [highlight].
 * 5. [innerShadow].
 *
 * The foreground is drawn outside the clip layer, on the host's own canvas. A `RenderNode`
 * created by an app has no animation host, and Android 12+ ripples recorded into one never
 * animate, so a foreground `RippleDrawable` recorded with the rest would stay invisible. A host
 * that does not forward `onDrawForeground` gets its foreground recorded with the rest, under
 * [onDrawFront].
 *
 * The original `Modifier.drawBackdrop` turns the highlight and the shadow on by default and
 * `drawPlainBackdrop` leaves them off. Here they are off until set: assign `Highlight.Default` and
 * `Shadow.Default` to get what `drawBackdrop` draws by default.
 *
 * What each API level draws:
 * - 33 and up: everything.
 * - 31 and 32: the backdrop with `blur` and color filters; `lens` and `runtimeShaderEffect` are
 *   ignored. The highlight has its flat color, without the shader.
 * - 29 and 30: the backdrop without effects, the shadow, the highlight without the shader. No
 *   inner shadow.
 * - 21 to 28, and on any canvas that is not hardware accelerated: no backdrop and no
 *   decorations. The hooks and the host's drawing are still drawn and clipped.
 *
 * The shadow extends past the host's bounds. A parent with `clipChildren = true` (the default)
 * clips it, as does any ancestor within its reach; turn `clipChildren` off where it should show.
 *
 * Use on the UI thread only.
 */
class LiquidGlassDelegate(private val host: View) {

    /**
     * What the glass shows. Can be changed at any time, including while attached. A glass with
     * [emptyBackdrop] creates no effect layer and does not track its position.
     *
     * @throws IllegalStateException from [draw] if [Backdrop.canServe] returns `false` for the host.
     */
    var backdrop: Backdrop = EmptyBackdrop
        set(value) {
            if (field === value) return
            field = value
            hasRecordedTransform = false
            if (value === EmptyBackdrop && isRenderNodeSupported()) nodes?.discardEffect()
            updatePreDrawListener()
            host.invalidate()
        }

    /**
     * The outline of the glass. Reassign to change it. Assigning a [GlassUnion] that equals the
     * current one does nothing, so it can be assigned every frame.
     */
    var shape: Shape = Rectangle
        set(value) {
            val previous = field
            if (value is GlassUnion && value == previous) return
            field = value
            // New tints on the same panes keep the outline, and with it the recorded shadows.
            if (value !is GlassUnion || previous !is GlassUnion || !value.field.hasSameOutline(previous.field)) {
                outlineDirty = true
            }
            effectsDirty = true
            host.invalidate()
        }

    /** See [BackdropEffectScope]. Runs again on the next frame after [invalidateEffects]. */
    var effects: (BackdropEffectScope.() -> Unit)? = null
        set(value) {
            field = value
            invalidateEffects()
        }

    /** The rim along the outline. `null` (the default) draws none. Reassign to animate. */
    var highlight: Highlight? = null
        set(value) {
            field = value
            host.invalidate()
        }

    /** The shadow outside the outline. `null` (the default) draws none. Reassign to animate. */
    var shadow: Shadow? = null
        set(value) {
            field = value
            host.invalidate()
        }

    /** The shadow inside the outline, from API 31. `null` (the default) draws none. */
    var innerShadow: InnerShadow? = null
        set(value) {
            field = value
            host.invalidate()
        }

    /** Draws under the backdrop. */
    var onDrawBehind: ((canvas: Canvas) -> Unit)? = null
        set(value) {
            field = value
            host.invalidate()
        }

    /**
     * Wraps the backdrop while the effect layer records, so what it draws also goes through the
     * effects. Call `drawBackdrop` with the canvas to draw the backdrop into; it can be called more
     * than once and with other canvases, such as another `RenderNode`'s.
     */
    var onDrawBackdrop: ((canvas: Canvas, drawBackdrop: (Canvas) -> Unit) -> Unit)? = null
        set(value) {
            field = value
            host.invalidate()
        }

    /** Draws over the backdrop and under the host's own drawing. */
    var onDrawSurface: ((canvas: Canvas) -> Unit)? = null
        set(value) {
            field = value
            host.invalidate()
        }

    /** Draws over everything else. */
    var onDrawFront: ((canvas: Canvas) -> Unit)? = null
        set(value) {
            field = value
            host.invalidate()
        }

    // Created on first use from API 31 only: below that the effects never run, and this class
    // (whose renderEffect field has an API 31 type) is never loaded.
    private var effectScope: BackdropEffectScopeImpl? = null

    private fun obtainEffectScope(): BackdropEffectScopeImpl =
        effectScope ?: object : BackdropEffectScopeImpl() {
            override val shape: Shape get() = this@LiquidGlassDelegate.shape
        }.also { effectScope = it }
    private val drawScope = BackdropDrawScope()
    private val drawBackdropBlock: (Canvas) -> Unit = { canvas ->
        val scope = drawScope
        scope.set(canvas, host, density, host.width.toFloat(), host.height.toFloat())
        backdrop.drawBackdrop(scope)
    }

    private val nodes: GlassNodes? = if (isRenderNodeSupported()) GlassNodes() else null
    private var decorations: Decorations? = null
    private var paneTints: PaneTints? = null

    private val outline = ShapeOutline()
    private var outlineDirty = true
    private var outlineWidth = -1
    private var outlineHeight = -1
    private var outlineDensity = 0f
    private var outlineLayoutDirection = -1
    private var outlineGeneration = 0

    private var effectsDirty = true
    private var padding = 0f

    private val trackedLayers = ArrayList<LayerBackdrop>()
    private val trackingMatrix = Matrix()
    private val matrixValues = FloatArray(9)
    private var recordedState = FloatArray(0)
    private var currentState = FloatArray(0)
    private var hasRecordedTransform = false

    private var recordedWidth = -1
    private var recordedHeight = -1
    private var exportRequested = false
    private var isCheckingCycle = false

    /** Number of times the exported backdrop was recorded. For tests. */
    internal var exportRecordCount: Int = 0
        private set

    private val exportSource = object : LayerSource {

        override val owner: View get() = host

        override val damageGeneration: Int get() = exportRecordCount + layersDamageGeneration()

        override fun draw(canvas: Canvas, matrix: Matrix) {
            if (!isRenderNodeSupported()) return
            val nodes = nodes ?: return
            if (!exportRequested) {
                exportRequested = true
                host.invalidate()
            }
            // Only readers reference the export, so HWUI drops it when none is drawn (F22).
            if (!nodes.hasExport() && recordedWidth >= 0) recordExport(nodes)
            nodes.drawExport(canvas, matrix)
        }

        override fun isCycle(glass: View): Boolean {
            if (glass === host) return true
            // Reached again while checking: exports that show each other.
            if (isCheckingCycle) return true
            isCheckingCycle = true
            try {
                return !backdrop.canServe(glass)
            } finally {
                isCheckingCycle = false
            }
        }

        override fun cycleMessage(glass: View): String =
            if (glass === host) {
                "Glass $host cannot show its own exportedBackdrop: the export contains what the " +
                        "glass shows. Use another backdrop for this glass."
            } else {
                "Glass $glass cannot show the backdrop exported by $host: that backdrop contains " +
                        "$host's own backdrop, which $glass cannot show without a cycle."
            }
    }

    /**
     * What this glass draws, without the host's own drawing: [onDrawBehind], the backdrop with
     * effects, a [GlassUnion]'s tints, [onDrawSurface] and [onDrawFront], unclipped. Use it as another glass's [backdrop]
     * to stack glass on glass. The original's `exportedBackdrop`.
     *
     * The glass records it from the first time a glass draws it. Because it does not contain the
     * host's children, a glass inside this host can use it. This glass itself cannot.
     */
    val exportedBackdrop: LayerBackdrop by lazy(LazyThreadSafetyMode.NONE) { LayerBackdrop(exportSource) }

    private var observer: ViewTreeObserver? = null
    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        onPreDraw()
        true
    }

    private var seenDamageGeneration = 0

    private var isRecordingHost = false
    private var pendingForeground: ((Canvas) -> Unit)? = null

    /** Number of times the effect layer was recorded. For tests. */
    internal var backdropRecordCount: Int = 0
        private set

    /** Number of times a decoration node was recorded. For tests. */
    internal val decorationRecordCount: Int
        get() = if (isRenderNodeSupported()) decorations?.recordCount ?: 0 else 0

    /** Number of times the effects block ran. For tests. */
    internal var effectsRunCount: Int = 0
        private set

    private val density: Float get() = host.resources.displayMetrics.density

    init {
        // A ViewGroup does not draw by default, so draw() would never be called.
        host.setWillNotDraw(false)
    }

    /**
     * Runs [effects] again on the next frame. Call it after changing a value the block reads.
     */
    fun invalidateEffects() {
        effectsDirty = true
        host.invalidate()
    }

    fun onAttachedToWindow() {
        host.setWillNotDraw(false)
        updatePreDrawListener()
    }

    fun onDetachedFromWindow() {
        removePreDrawListener()
        if (isRenderNodeSupported()) {
            nodes?.discard()
            decorations?.discard()
            decorations?.reset()
        }
        paneTints?.reset()
        effectScope?.reset()
        effectsDirty = true
        hasRecordedTransform = false
        recordedWidth = -1
        recordedHeight = -1
    }

    fun draw(canvas: Canvas, superDraw: (Canvas) -> Unit) {
        hasRecordedTransform = computeTrackingState(recordedState)?.also { recordedState = it } != null

        // An empty outline does not clip a node, so nothing may be drawn into it.
        if ((shape as? GlassUnion)?.field?.count == 0) return

        val nodes = nodes
        if (nodes == null || !isRenderNodeSupported() || !canvas.isHardwareAccelerated) {
            drawWithoutLayers(canvas, superDraw)
            return
        }

        val backdrop = backdrop
        val hasBackdrop = backdrop !== EmptyBackdrop
        if (hasBackdrop) {
            check(backdrop.canServe(host)) { cycleMessage(backdrop) }
        }

        val width = host.width
        val height = host.height
        val density = density
        if (hasBackdrop && isRenderEffectSupported()) {
            val scope = obtainEffectScope()
            if (scope.update(density, width.toFloat(), height.toFloat(), host.layoutDirection) || effectsDirty) {
                updateEffects(nodes, scope)
            }
        }
        updateOutline(width, height, density)
        nodes.applyOutline(outline, width, height)

        val scrollX = host.scrollX.toFloat()
        val scrollY = host.scrollY.toFloat()
        nodes.recordClip(width, height, outline.path) { clipCanvas ->
            onDrawBehind?.invoke(clipCanvas)
            if (hasBackdrop) drawBackdropLayer(nodes, clipCanvas, width, height)
            drawPaneTints(clipCanvas, width, height)
            onDrawSurface?.invoke(clipCanvas)
            isRecordingHost = true
            try {
                drawHost(clipCanvas, scrollX, scrollY, superDraw)
            } finally {
                isRecordingHost = false
            }
            onDrawFront?.invoke(clipCanvas)
        }
        recordedWidth = width
        recordedHeight = height
        if (exportRequested) recordExport(nodes)

        // The view system translated the canvas by the host's scroll; the nodes are recorded in
        // unscrolled view coordinates.
        val count = canvas.save()
        canvas.translate(scrollX, scrollY)
        val shadow = shadow
        val highlight = highlight
        val innerShadow = innerShadow
        val decorations = if (shadow != null || highlight != null || innerShadow != null) {
            decorations ?: Decorations().also { this.decorations = it }
        } else {
            null
        }
        val w = width.toFloat()
        val h = height.toFloat()
        if (decorations != null && shadow != null) {
            decorations.drawShadow(canvas, shadow, outline, w, h, density, outlineGeneration)
        }
        nodes.drawClip(canvas)
        drawPendingForeground(canvas, width, height, scrollX, scrollY)
        if (decorations != null && highlight != null) {
            decorations.drawHighlight(canvas, highlight, outline, w, h, density, outlineGeneration)
        }
        if (decorations != null && innerShadow != null && isRenderEffectSupported()) {
            decorations.drawInnerShadow(canvas, innerShadow, outline, w, h, density, outlineGeneration)
        }
        canvas.restoreToCount(count)
    }

    // DrawBackdropModifier.kt:327~334: onDrawBehind, the backdrop layer, onDrawSurface and
    // onDrawFront, without the content and without the clip.
    private fun recordExport(nodes: GlassNodes) {
        if (!isRenderNodeSupported()) return
        nodes.recordExport(recordedWidth, recordedHeight) { canvas ->
            onDrawBehind?.invoke(canvas)
            if (backdrop !== EmptyBackdrop && nodes.hasEffect()) {
                nodes.drawEffect(canvas)
            }
            drawPaneTints(canvas, recordedWidth, recordedHeight)
            onDrawSurface?.invoke(canvas)
            onDrawFront?.invoke(canvas)
        }
        exportRecordCount++
    }

    /**
     * Defers the host's foreground while [draw] records the host into the clip layer, then draws
     * it on the canvas the view system passed to [draw], clipped to [shape].
     */
    fun onDrawForeground(canvas: Canvas, superOnDrawForeground: (Canvas) -> Unit) {
        if (isRecordingHost) {
            pendingForeground = superOnDrawForeground
        } else {
            superOnDrawForeground(canvas)
        }
    }

    /** [canvas] is in unscrolled coordinates; the foreground expects the scrolled ones. */
    private fun drawPendingForeground(canvas: Canvas, width: Int, height: Int, scrollX: Float, scrollY: Float) {
        val foreground = pendingForeground ?: return
        pendingForeground = null
        val count = canvas.save()
        clipOutline(canvas, outline, width.toFloat(), height.toFloat())
        canvas.translate(-scrollX, -scrollY)
        foreground(canvas)
        canvas.restoreToCount(count)
    }

    private fun drawBackdropLayer(nodes: GlassNodes, canvas: Canvas, width: Int, height: Int) {
        if (!isRenderNodeSupported()) return
        try {
            nodes.recordEffect(width, height, padding) { effectCanvas ->
                val onDrawBackdrop = onDrawBackdrop
                if (onDrawBackdrop != null) {
                    onDrawBackdrop(effectCanvas, drawBackdropBlock)
                } else {
                    drawBackdropBlock(effectCanvas)
                }
            }
        } finally {
            drawScope.clear()
        }
        nodes.drawEffect(canvas)
        backdropRecordCount++
    }

    private fun drawPaneTints(canvas: Canvas, width: Int, height: Int) {
        val field = (shape as? GlassUnion)?.field ?: return
        if (!field.hasTint) return
        val paneTints = paneTints ?: PaneTints().also { paneTints = it }
        paneTints.draw(canvas, field, width.toFloat(), height.toFloat())
    }

    private fun drawHost(canvas: Canvas, scrollX: Float, scrollY: Float, superDraw: (Canvas) -> Unit) {
        if (scrollX != 0f || scrollY != 0f) {
            val count = canvas.save()
            canvas.translate(-scrollX, -scrollY)
            superDraw(canvas)
            canvas.restoreToCount(count)
        } else {
            superDraw(canvas)
        }
    }

    /** Below API 29 and on software canvases: hooks and the host's drawing, clipped. No backdrop. */
    private fun drawWithoutLayers(canvas: Canvas, superDraw: (Canvas) -> Unit) {
        val width = host.width
        val height = host.height
        updateOutline(width, height, density)

        val scrollX = host.scrollX.toFloat()
        val scrollY = host.scrollY.toFloat()
        val count = canvas.save()
        canvas.translate(scrollX, scrollY)
        if (outline.kind == ShapeOutline.KIND_RECTANGLE) {
            canvas.clipRect(0, 0, width, height)
        } else {
            canvas.clipPath(outline.path)
        }
        onDrawBehind?.invoke(canvas)
        drawPaneTints(canvas, width, height)
        onDrawSurface?.invoke(canvas)
        drawHost(canvas, scrollX, scrollY, superDraw)
        onDrawFront?.invoke(canvas)
        canvas.restoreToCount(count)
    }

    private fun updateOutline(width: Int, height: Int, density: Float) {
        val layoutDirection = host.layoutDirection
        if (outlineDirty ||
            width != outlineWidth ||
            height != outlineHeight ||
            density != outlineDensity ||
            layoutDirection != outlineLayoutDirection
        ) {
            resolveShapeOutline(shape, width.toFloat(), height.toFloat(), density, layoutDirection, outline)
            outlineGeneration++
            outlineDirty = false
            outlineWidth = width
            outlineHeight = height
            outlineDensity = density
            outlineLayoutDirection = layoutDirection
        }
    }

    // DrawBackdropModifier.updateEffects. Only called from API 31.
    private fun updateEffects(nodes: GlassNodes, scope: BackdropEffectScopeImpl) {
        if (!isRenderEffectSupported()) return

        scope.apply(effects)
        effectsDirty = false
        effectsRunCount++
        GlassEffectApi31.apply(nodes, scope)
        padding = scope.padding
    }

    /**
     * What decides where the backdrop lands in the glass: the glass's global matrix and, for each
     * [LayerBackdrop] in the backdrop, whether its owner is attached and the owner's global matrix
     * (F17). Returns `null` if there is nothing to track; otherwise [buffer] or a new array.
     */
    private fun computeTrackingState(buffer: FloatArray): FloatArray? {
        val backdrop = backdrop
        if (!backdrop.isCoordinatesDependent || !isRenderNodeSupported()) return null
        val layers = trackedLayers
        layers.clear()
        collectLayers(backdrop, layers)
        val size = 9 + layers.size * 10
        val out = if (buffer.size == size) buffer else FloatArray(size)
        GlassNodes.transformToGlobal(host, trackingMatrix)
        trackingMatrix.getValues(matrixValues)
        matrixValues.copyInto(out, 0)
        var index = 9
        for (layer in layers) {
            val owner = layer.owner
            if (owner.isAttachedToWindow) {
                out[index] = 1f
                GlassNodes.transformToGlobal(owner, trackingMatrix)
                trackingMatrix.getValues(matrixValues)
                matrixValues.copyInto(out, index + 1)
            } else {
                out.fill(0f, index, index + 10)
            }
            index += 10
        }
        layers.clear()
        return out
    }

    private fun layersDamageGeneration(): Int {
        val layers = trackedLayers
        layers.clear()
        collectLayers(backdrop, layers)
        var sum = 0
        for (layer in layers) sum += layer.damageGeneration
        layers.clear()
        return sum
    }

    private fun hasLayers(): Boolean {
        val layers = trackedLayers
        layers.clear()
        collectLayers(backdrop, layers)
        return layers.isNotEmpty().also { layers.clear() }
    }

    private fun onPreDraw() {
        val backdrop = backdrop

        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.S && hasLayers()) {
            // API 31 workaround (F21): the effect layer can keep showing stale content because
            // the filter cache ignores changes inside the layer. Fixed by HWUI commit f49068f09485
            // ("Fix aggressive caching of RenderNode snapshot"), shipped from android12-qpr1 and
            // API 32. Like Dimezis/BlurView 3.2.0, rebuild the RenderEffect object after the source
            // changes so the cache is dropped. Not verified on a device: only API 33 was available.
            val generation = layersDamageGeneration()
            if (generation != seenDamageGeneration) {
                seenDamageGeneration = generation
                val scope = effectScope
                val nodes = nodes
                if (scope != null && nodes != null && scope.width > 0f) updateEffects(nodes, scope)
            }
        }

        if (backdrop.isCoordinatesDependent) {
            val current = computeTrackingState(currentState)
            if (current != null) currentState = current
            if ((current != null) != hasRecordedTransform ||
                (current != null && !current.contentEquals(recordedState))
            ) {
                host.invalidate()
            }
        }
    }

    private fun updatePreDrawListener() {
        val backdrop = backdrop
        val needed = host.isAttachedToWindow && (
                backdrop.isCoordinatesDependent ||
                        (Build.VERSION.SDK_INT == Build.VERSION_CODES.S && hasLayers())
                )
        if (needed) {
            if (observer == null) {
                val observer = host.viewTreeObserver
                observer.addOnPreDrawListener(preDrawListener)
                this.observer = observer
            }
        } else {
            removePreDrawListener()
        }
    }

    private fun removePreDrawListener() {
        val observer = observer ?: return
        if (observer.isAlive) {
            observer.removeOnPreDrawListener(preDrawListener)
        } else {
            host.viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        }
        this.observer = null
    }

    private fun cycleMessage(backdrop: Backdrop): String =
        if (backdrop is LayerBackdrop) {
            backdrop.source.cycleMessage(host)
        } else {
            "$backdrop cannot be drawn by glass $host (Backdrop.canServe returned false). " +
                    "Use emptyBackdrop() for this glass instead."
        }
}
