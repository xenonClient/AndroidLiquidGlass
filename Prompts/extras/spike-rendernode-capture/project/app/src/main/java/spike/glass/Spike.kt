package spike.glass

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ScrollView
import kotlin.math.sin

const val TAG = "SPIKE"

// Throwaway feasibility spike. Refraction shader copied from
// backdrop/src/commonMain/kotlin/com/kyant/backdrop/internal/Shaders.kt (Apache-2.0, Copyright 2025 Kyant).
const val RefractionShader = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;

float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));

    float2 refractedCoord = coord + d * grad;
    return content.eval(refractedCoord);
}"""

/** Records its children into its own RenderNode, then draws that node. */
class SourceLayout(context: Context) : FrameLayout(context) {

    val node = RenderNode("spike-source")
    var dispatchCount = 0

    override fun dispatchDraw(canvas: Canvas) {
        dispatchCount++
        if (canvas.isHardwareAccelerated) {
            node.setPosition(0, 0, width, height)
            val rc = node.beginRecording()
            try {
                super.dispatchDraw(rc)
            } finally {
                node.endRecording()
            }
            canvas.drawRenderNode(node)
        } else {
            super.dispatchDraw(canvas)
        }
    }
}

/** Draws the source node (by reference) through an effect node. */
class GlassView(context: Context, private val source: SourceLayout) : View(context) {

    private val effectNode = RenderNode("spike-glass-effect")
    private val current = Matrix()
    private val recorded = Matrix()
    var drawCount = 0
    var softwareDrawCount = 0
    var effect: RenderEffect? = null
    var forceLayer = false
    var track = true
    var tint = Color.TRANSPARENT
    var canvasClipPath: Path? = null

    private val preDraw = ViewTreeObserver.OnPreDrawListener {
        if (track) {
            computeSourceToLocal(current)
            if (current != recorded) invalidate()
        }
        true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(preDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDraw)
        super.onDetachedFromWindow()
    }

    private fun computeSourceToLocal(out: Matrix) {
        out.reset()
        source.transformMatrixToGlobal(out)
        transformMatrixToLocal(out)
    }

    override fun onDraw(canvas: Canvas) {
        if (!canvas.isHardwareAccelerated) {
            softwareDrawCount++
            canvas.drawColor(0x80FF00FF.toInt())
            return
        }
        drawCount++
        effectNode.setPosition(0, 0, width, height)
        effectNode.setRenderEffect(effect)
        effectNode.setUseCompositingLayer(forceLayer, null)
        computeSourceToLocal(recorded)
        val rc = effectNode.beginRecording()
        try {
            rc.concat(recorded)
            rc.drawRenderNode(source.node)
        } finally {
            effectNode.endRecording()
        }
        val clipPath = canvasClipPath
        if (clipPath != null) {
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawRenderNode(effectNode)
            if (tint != Color.TRANSPARENT) canvas.drawColor(tint)
            canvas.restore()
        } else {
            canvas.drawRenderNode(effectNode)
            if (tint != Color.TRANSPARENT) canvas.drawColor(tint)
        }
    }
}

/** Deterministic pattern: horizontal stripes, or 2D cells. */
class PatternView(context: Context, private val cells: Boolean) : View(context) {

    private val paint = Paint()
    var drawCount = 0

    private fun colorOf(ix: Int, iy: Int): Int {
        var h = ix * 73856093 xor iy * 19349663
        h = h xor (h ushr 13)
        h *= 0x5bd1e995
        h = h xor (h ushr 15)
        return Color.rgb(h and 0xFF, (h ushr 8) and 0xFF, (h ushr 16) and 0xFF)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), 30000)
    }

    override fun onDraw(canvas: Canvas) {
        drawCount++
        val cellH = 41
        val cellW = 53
        var iy = 0
        var y = 0
        while (y < height) {
            if (cells) {
                var ix = 0
                var x = 0
                while (x < width) {
                    paint.color = colorOf(ix, iy)
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + cellW).toFloat(), (y + cellH).toFloat(), paint)
                    x += cellW
                    ix++
                }
            } else {
                paint.color = colorOf(0, iy)
                canvas.drawRect(0f, y.toFloat(), width.toFloat(), (y + cellH).toFloat(), paint)
            }
            y += cellH
            iy++
        }
    }
}

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val effectName = intent.getStringExtra("effect") ?: "none"   // none|identity|blur|lens|hidden
        val clip = intent.getStringExtra("clip") ?: "rect"           // rect|round|path
        val anim = intent.getStringExtra("anim") ?: "none"           // none|scroll|prop
        val pattern = intent.getStringExtra("pattern") ?: "cells"    // cells|stripes
        val move = intent.getIntExtra("move", 0) == 1
        val scale = intent.getFloatExtra("scale", 1f)
        val track = intent.getIntExtra("track", 1) == 1
        val count = intent.getIntExtra("count", 1)
        val inside = intent.getIntExtra("inside", 0) == 1
        val software = intent.getIntExtra("sw", 0) == 1
        val layer = intent.getIntExtra("layer", 0) == 1
        val viewLayer = intent.getIntExtra("viewlayer", 0) == 1
        Log.i(TAG, "config sdk=${Build.VERSION.SDK_INT} effect=$effectName clip=$clip anim=$anim pattern=$pattern " +
                "move=$move scale=$scale track=$track count=$count inside=$inside sw=$software layer=$layer")

        val root = FrameLayout(this)
        val source = SourceLayout(this)
        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        val patternView = PatternView(this, pattern == "cells")
        scroll.addView(patternView)
        source.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        root.addView(source, FrameLayout.LayoutParams(-1, -1))

        val glasses = ArrayList<GlassView>()
        val glassParent: FrameLayout = if (inside) source else root
        if (effectName != "hidden") {
            for (i in 0 until count) {
                val w = if (count == 1) 680 else 300
                val h = if (count == 1) 500 else 220
                val g = GlassView(this, source)
                g.track = track
                g.forceLayer = layer
                val lp = FrameLayout.LayoutParams(w, h)
                if (count == 1) {
                    lp.leftMargin = 200
                    lp.topMargin = 700
                } else {
                    lp.leftMargin = 60 + (i % 3) * 330
                    lp.topMargin = 400 + (i / 3) * 260
                }
                val radius = 80f
                when (clip) {
                    "canvas" -> {
                        g.canvasClipPath = Path().apply {
                            addRoundRect(0f, 0f, w.toFloat(), h.toFloat(),
                                floatArrayOf(radius, radius, radius * 2f, radius * 2f, radius, radius, 0f, 0f),
                                Path.Direction.CW)
                        }
                    }
                    "round" -> {
                        g.outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: Outline) {
                                outline.setRoundRect(0, 0, view.width, view.height, radius)
                            }
                        }
                        g.clipToOutline = true
                    }
                    "path" -> {
                        g.outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: Outline) {
                                val p = Path()
                                val ww = view.width.toFloat()
                                val hh = view.height.toFloat()
                                val r = radius * 1.6f
                                p.moveTo(r, 0f)
                                p.lineTo(ww - r, 0f)
                                p.cubicTo(ww - r * 0.2f, 0f, ww, r * 0.2f, ww, r)
                                p.lineTo(ww, hh - r)
                                p.cubicTo(ww, hh - r * 0.2f, ww - r * 0.2f, hh, ww - r, hh)
                                p.lineTo(r, hh)
                                p.cubicTo(r * 0.2f, hh, 0f, hh - r * 0.2f, 0f, hh - r)
                                p.lineTo(0f, r)
                                p.cubicTo(0f, r * 0.2f, r * 0.2f, 0f, r, 0f)
                                p.close()
                                outline.setPath(p)
                                Log.i(TAG, "pathOutline canClip=${outline.canClip()}")
                            }
                        }
                        g.clipToOutline = true
                    }
                }
                g.effect = buildEffect(effectName, w.toFloat(), h.toFloat(), if (clip == "rect") 0f else radius)
                if (effectName == "lens" || effectName == "blur") g.tint = 0x22FFFFFF
                if (scale != 1f) {
                    g.scaleX = scale
                    g.scaleY = scale
                }
                if (viewLayer) g.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                glassParent.addView(g, lp)
                glasses += g
            }
        }
        setContentView(root)

        when (anim) {
            "scroll" -> ValueAnimator.ofInt(0, 20000).apply {
                duration = 20000
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener { scroll.scrollTo(0, it.animatedValue as Int) }
                start()
            }
            "prop" -> ValueAnimator.ofFloat(0f, -20000f).apply {
                duration = 20000
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener { patternView.translationY = it.animatedValue as Float }
                start()
            }
        }
        if (move) {
            ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
                duration = 3000
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener {
                    val t = it.animatedValue as Float
                    for (g in glasses) {
                        g.translationX = (150f * sin(t)).toInt().toFloat()
                        g.translationY = (300f * sin(t * 2f)).toInt().toFloat()
                    }
                }
                start()
            }
        }

        val tick = object : Runnable {
            var n = 0
            override fun run() {
                n++
                Log.i(TAG, "counters tick=$n glassDraw=${glasses.sumOf { it.drawCount }} " +
                        "sourceDispatch=${source.dispatchCount} patternDraw=${patternView.drawCount}")
                if (software && n == 3) {
                    try {
                        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                        root.draw(Canvas(bmp))
                        Log.i(TAG, "softwareDraw ok center=${Integer.toHexString(bmp.getPixel(540, 950))} " +
                                "outside=${Integer.toHexString(bmp.getPixel(100, 950))} " +
                                "glassSoftwareDraws=${glasses.sumOf { it.softwareDrawCount }}")
                    } catch (t: Throwable) {
                        Log.e(TAG, "softwareDraw failed", t)
                    }
                }
                handler.postDelayed(this, 500)
            }
        }
        handler.postDelayed(tick, 500)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun buildEffect(name: String, w: Float, h: Float, radius: Float): RenderEffect? {
        return when (name) {
            "identity" -> RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix()))
            "blur" -> RenderEffect.createBlurEffect(24f, 24f, Shader.TileMode.CLAMP)
            "lens" -> {
                val vibrancy = ColorMatrix().apply { setSaturation(1.5f) }
                var e = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(vibrancy))
                e = RenderEffect.createBlurEffect(6f, 6f, e, Shader.TileMode.CLAMP)
                if (Build.VERSION.SDK_INT >= 33) {
                    val shader = RuntimeShader(RefractionShader)
                    shader.setFloatUniform("size", w, h)
                    shader.setFloatUniform("offset", 0f, 0f)
                    shader.setFloatUniform("cornerRadii", floatArrayOf(radius, radius, radius, radius))
                    shader.setFloatUniform("refractionHeight", 66f)
                    shader.setFloatUniform("refractionAmount", -132f)
                    shader.setFloatUniform("depthEffect", 0f)
                    e = RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), e)
                }
                e
            }
            else -> null
        }
    }
}
