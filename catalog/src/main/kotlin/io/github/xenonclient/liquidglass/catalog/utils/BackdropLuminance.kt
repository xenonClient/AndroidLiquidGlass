package io.github.xenonclient.liquidglass.catalog.utils

import android.annotation.TargetApi
import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.os.Handler
import android.os.Looper

/**
 * Renders [node] with its own hardware renderer and reports the average luminance of a 5 x 5
 * nearest-neighbour thumbnail, as the original does with `GraphicsLayer.toImageBitmap()` and
 * `Bitmap.createScaledBitmap(..., 5, 5, false)` (`AdaptiveLuminanceGlassContent.kt:56~79`).
 * Channels are divided by 255 and weighted 0.2126, 0.7152, 0.0722 without undoing the gamma.
 *
 * The rendering follows Compose's `LayerSnapshot.android.kt`: an [ImageReader] surface, a
 * [HardwareRenderer] drawing a root node that references [node], then a copy of the hardware
 * bitmap. API 29+.
 */
@TargetApi(29)
fun readBackdropLuminance(node: RenderNode, width: Int, height: Int, onResult: (averageLuminance: Float) -> Unit) {
    if (width <= 0 || height <= 0) {
        onResult(0f)
        return
    }
    val reader = ImageReader.newInstance(
        width,
        height,
        PixelFormat.RGBA_8888,
        1,
        HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
    )
    val renderer = HardwareRenderer()
    val root = RenderNode("BackdropLuminance")
    root.setPosition(0, 0, width, height)
    val canvas = root.beginRecording()
    canvas.drawRenderNode(node)
    root.endRecording()
    renderer.setSurface(reader.surface)
    renderer.setContentRoot(root)
    renderer.isOpaque = false

    val handler = Handler(Looper.getMainLooper())
    reader.setOnImageAvailableListener({ imageReader ->
        val image = imageReader.acquireLatestImage()
        val luminance = try {
            val buffer = image?.hardwareBuffer
            val bitmap = buffer?.let { Bitmap.wrapHardwareBuffer(it, null) }?.copy(Bitmap.Config.ARGB_8888, false)
            buffer?.close()
            if (bitmap == null) 0f else averageLuminance(bitmap)
        } finally {
            image?.close()
            renderer.destroy()
            reader.close()
        }
        onResult(luminance)
    }, handler)
    renderer.createRenderRequest()
        .setWaitForPresent(false)
        .syncAndDraw()
}

/** The original's 5 x 5 nearest-neighbour average, in 0..1. */
fun averageLuminance(bitmap: Bitmap): Float {
    val thumbnail = Bitmap.createScaledBitmap(bitmap, 5, 5, false).copy(Bitmap.Config.ARGB_8888, false)
    val buffer = IntArray(25)
    thumbnail.getPixels(buffer, 0, 5, 0, 0, 5, 5)
    val sum = buffer.sumOf { argb ->
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        0.2126 * r + 0.7152 * g + 0.0722 * b
    }
    return (sum / buffer.size).toFloat()
}
