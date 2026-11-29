package io.github.xenonclient.liquidglass.catalog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import io.github.xenonclient.liquidglass.BackdropSourceLayout
import io.github.xenonclient.liquidglass.LayerBackdrop
import io.github.xenonclient.liquidglass.catalog.components.LiquidButton

/**
 * The original `BackdropDemoScaffold` (androidMain): the background image is the backdrop source,
 * [content] goes on top, centered, and a "Pick an image" button sits at the bottom center.
 *
 * [content] adds its views to the container it is given, as children of a `Box` with
 * `contentAlignment = Alignment.Center`. [imageModifier] stands for the original's `modifier`
 * argument: whatever it adds to the source is part of the backdrop.
 */
class BackdropDemoScaffold(
    context: Context,
    imageModifier: ((source: BackdropSourceLayout, image: ImageView) -> Unit)? = null,
    content: (container: FrameLayout, backdrop: LayerBackdrop) -> Unit
) : FrameLayout(context) {

    val source = BackdropSourceLayout(context)
    val image = ImageView(context)

    init {
        clipChildren = false
        image.scaleType = ImageView.ScaleType.CENTER_CROP
        image.setImageBitmap(defaultWallpaper(context))
        source.addView(image, frameParams(MATCH, MATCH))
        addView(source, frameParams(MATCH, MATCH))
        // The original's `modifier` argument, applied to the image inside `layerBackdrop`.
        imageModifier?.invoke(source, image)

        content(this, source.backdrop)

        val button = LiquidButton(
            context,
            backdrop = source.backdrop,
            onClick = { (context as? MainActivity)?.pickImage { image.setImageBitmap(it) } },
            tint = 0xFF0088FF.toInt()
        )
        button.addContent(
            context.text("Pick an image", android.graphics.Color.WHITE, 16f).apply {
                setPadding(dpi(8f), 0, dpi(8f), 0)
            }
        )
        val buttonParams = frameParams(WRAP, dpi(56f), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        addView(button, buttonParams)
        onInsets { insets ->
            val bars = insets.systemBarsRect()
            buttonParams.setMargins(dpi(16f), dpi(16f), dpi(16f), dpi(16f) + bars.bottom)
            button.layoutParams = buttonParams
        }
    }

    companion object {
        private var wallpaper: Bitmap? = null

        fun defaultWallpaper(context: Context): Bitmap =
            wallpaper ?: BitmapFactory.decodeResource(context.resources, R.drawable.wallpaper_light).also { wallpaper = it }
    }
}

/** Adds [view] to a `Box(contentAlignment = Center)` container. */
fun FrameLayout.addCentered(view: android.view.View, width: Int = WRAP, height: Int = WRAP) {
    addView(view, frameParams(width, height, Gravity.CENTER))
}
