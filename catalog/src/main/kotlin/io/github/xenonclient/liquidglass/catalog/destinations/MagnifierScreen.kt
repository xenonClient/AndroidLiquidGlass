package io.github.xenonclient.liquidglass.catalog.destinations

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import io.github.xenonclient.liquidglass.BackdropSourceLayout
import io.github.xenonclient.liquidglass.LiquidGlassLayout
import io.github.xenonclient.liquidglass.catalog.BackdropDemoScaffold
import io.github.xenonclient.liquidglass.catalog.ClippedBox
import io.github.xenonclient.liquidglass.catalog.MATCH
import io.github.xenonclient.liquidglass.catalog.MainActivity
import io.github.xenonclient.liquidglass.catalog.WRAP
import io.github.xenonclient.liquidglass.catalog.addCentered
import io.github.xenonclient.liquidglass.catalog.components.ComposePaintFlags
import io.github.xenonclient.liquidglass.catalog.dp
import io.github.xenonclient.liquidglass.catalog.dpi
import io.github.xenonclient.liquidglass.catalog.frameParams
import io.github.xenonclient.liquidglass.catalog.isLightTheme
import io.github.xenonclient.liquidglass.catalog.text
import io.github.xenonclient.liquidglass.catalog.utils.Draggable
import io.github.xenonclient.liquidglass.catalog.utils.LoremIpsum
import io.github.xenonclient.liquidglass.catalog.utils.color
import io.github.xenonclient.liquidglass.catalog.utils.withAlpha
import io.github.xenonclient.liquidglass.combinedBackdrop
import io.github.xenonclient.liquidglass.dp
import io.github.xenonclient.liquidglass.effects.lens
import io.github.xenonclient.liquidglass.highlight.Highlight
import io.github.xenonclient.liquidglass.shadow.InnerShadow
import io.github.xenonclient.liquidglass.shadow.Shadow
import io.github.xenonclient.liquidglass.shapes.Capsule
import io.github.xenonclient.liquidglass.shapes.RoundedRectangle

/**
 * The original `destinations/MagnifierContent.kt`: two more sources (the text card and the
 * cursor) and a magnifier glass 80 dp above the cursor that shows all three, scaled 1.5x.
 */
fun createMagnifier(activity: MainActivity): View {
    val isLightTheme = activity.isLightTheme
    val contentColor = if (isLightTheme) Color.BLACK else Color.WHITE
    val accentColor = if (isLightTheme) color(0xFF0088FF) else color(0xFF0091FF)
    val backgroundColor = if (isLightTheme) color(0xFFFFFFFF) else color(0xFF121212)

    return BackdropDemoScaffold(activity) { container, backdrop ->
        // BasicText(LoremIpsum, Modifier.layerBackdrop(content).padding(24).clip(...).background(...).padding(24))
        val contentSource = BackdropSourceLayout(activity).apply {
            setPadding(dpi(24f), dpi(24f), dpi(24f), dpi(24f))
        }
        val card = ClippedBox(activity, RoundedRectangle(32f.dp), backgroundColor.withAlpha(0.9f)).apply {
            setPadding(dpi(24f), dpi(24f), dpi(24f), dpi(24f))
            addView(activity.text(LoremIpsum, contentColor, 16f), frameParams(MATCH, WRAP))
        }
        contentSource.addView(card, frameParams(MATCH, WRAP))
        container.addCentered(contentSource, MATCH, WRAP)

        // The cursor: a 4 x 24 dp accent capsule, itself a source, moved by dragging.
        val cursor = object : BackdropSourceLayout(activity) {
            private val path = Path()
            private val paint = Paint(ComposePaintFlags).apply { color = accentColor }
            private val capsule = Capsule()

            init {
                setWillNotDraw(false)
            }

            override fun onDraw(canvas: Canvas) {
                capsule.buildPath(width.toFloat(), height.toFloat(), resources.displayMetrics.density, layoutDirection, path)
                canvas.drawPath(path, paint)
            }
        }
        container.addCentered(cursor, activity.dpi(4f), activity.dpi(24f))

        val magnifier = LiquidGlassLayout(activity)
        magnifier.backdrop = combinedBackdrop(backdrop, contentSource.backdrop, cursor.backdrop)
        magnifier.shape = Capsule()
        magnifier.effects = {
            lens(
                8f.dp.toPx(),
                24f.dp.toPx(),
                depthEffect = true,
                chromaticAberration = true
            )
        }
        magnifier.innerShadow = InnerShadow(radius = 16f.dp)
        magnifier.highlight = Highlight.Default
        magnifier.shadow = Shadow.Default
        magnifier.onDrawBackdrop = { canvas, drawBackdrop ->
            // withTransform({ scale(1.5f, 1.5f); translate(top = -80.dp) }, drawBackdrop):
            // DrawScope.scale pivots on the center of the drawing area.
            val count = canvas.save()
            canvas.scale(1.5f, 1.5f, magnifier.width / 2f, magnifier.height / 2f)
            canvas.translate(0f, -magnifier.dp(80f))
            drawBackdrop(canvas)
            canvas.restoreToCount(count)
        }
        container.addCentered(magnifier, activity.dpi(128f), activity.dpi(96f))

        fun place() {
            magnifier.translationX = cursor.translationX
            magnifier.translationY = cursor.translationY - activity.dp(80f)
        }
        place()
        Draggable(cursor, onDelta = { dx, dy ->
            cursor.translationX += dx
            cursor.translationY += dy
            place()
        })
    }
}
