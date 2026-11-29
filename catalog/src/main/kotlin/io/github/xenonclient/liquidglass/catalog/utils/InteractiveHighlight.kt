package io.github.xenonclient.liquidglass.catalog.utils

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.PointF
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import android.annotation.TargetApi

/**
 * The original `utils/InteractiveHighlight.kt`: a glow that follows the finger while pressed.
 * [draw] is the original's `modifier` (drawn before the content); [attachGestureTo] its
 * `gestureModifier`. [position] maps the animated touch position to where the glow is drawn.
 */
class InteractiveHighlight(
    private val position: (width: Float, height: Float, x: Float, y: Float) -> PointF = { _, _, x, y -> PointF(x, y) },
    private val onUpdate: () -> Unit
) {

    private val pressProgressAnimationSpec = SpringSpec(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = SpringSpec(0.5f, 300f, 0.5f)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionX = Animatable(0f, 0.5f)
    private val positionY = Animatable(0f, 0.5f)

    private var startX = 0f
    private var startY = 0f

    val pressProgress: Float get() = pressProgressAnimation.value
    val offsetX: Float get() = positionX.value - startX
    val offsetY: Float get() = positionY.value - startY

    private val shader: Any? = if (Build.VERSION.SDK_INT >= 33) Shaders33.create() else null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        setPlus(this)
    }

    init {
        val changed = { onUpdate() }
        pressProgressAnimation.onValueChanged = changed
        positionX.onValueChanged = changed
        positionY.onValueChanged = changed
    }

    fun draw(canvas: Canvas, width: Float, height: Float) {
        val progress = pressProgressAnimation.value
        if (progress <= 0f) return
        paint.shader = null
        if (Build.VERSION.SDK_INT >= 33 && shader != null) {
            paint.color = Color.WHITE.withAlpha(0.08f * progress)
            canvas.drawRect(0f, 0f, width, height, paint)
            val p = position(width, height, positionX.value, positionY.value)
            Shaders33.configure(shader, width, height, Color.WHITE.withAlpha(0.15f * progress), p)
            paint.color = Color.BLACK
            paint.shader = shader as android.graphics.Shader
            canvas.drawRect(0f, 0f, width, height, paint)
            paint.shader = null
        } else {
            paint.color = Color.WHITE.withAlpha(0.25f * progress)
            canvas.drawRect(0f, 0f, width, height, paint)
        }
    }

    fun attachGestureTo(view: View) {
        val inspector = DragGestureInspector(
            inParentSpace = false,
            onDragStart = { x, y ->
                startX = x
                startY = y
                pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec)
                positionX.snapTo(x)
                positionY.snapTo(y)
            },
            onDragEnd = { _, _ -> settle() },
            onDragCancel = { settle() },
            onDrag = { x, y, _, _ ->
                positionX.snapTo(x)
                positionY.snapTo(y)
            }
        )
        view.addTouchHandler { v, event -> inspector.onTouchEvent(v, event) }
    }

    private fun settle() {
        pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec)
        positionX.animateTo(startX, positionAnimationSpec)
        positionY.animateTo(startY, positionAnimationSpec)
    }

    @TargetApi(33)
    private object Shaders33 {
        fun create(): RuntimeShader = RuntimeShader(
            """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""
        )

        fun configure(shader: Any, width: Float, height: Float, color: Int, position: PointF) {
            (shader as RuntimeShader).apply {
                setFloatUniform("size", width, height)
                setColorUniform("color", color)
                setFloatUniform("radius", minOf(width, height) * 1.5f)
                setFloatUniform("position", position.x.coerceIn(0f, width), position.y.coerceIn(0f, height))
            }
        }
    }
}

/** `BlendMode.Plus` as Compose applies it: the platform mode from API 29, `PorterDuff.ADD` before. */
fun setPlus(paint: Paint) {
    if (Build.VERSION.SDK_INT >= 29) {
        BlendModes29.plus(paint)
    } else {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
}

@TargetApi(29)
object BlendModes29 {
    fun plus(paint: Paint) {
        paint.blendMode = BlendMode.PLUS
    }

    fun hue(paint: Paint) {
        paint.blendMode = BlendMode.HUE
    }
}
