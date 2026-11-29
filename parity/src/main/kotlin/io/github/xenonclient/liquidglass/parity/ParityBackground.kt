package io.github.xenonclient.liquidglass.parity

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface

/**
 * The background both renderers draw at (0, 0), 1:1. Deterministic for a given size: hashed
 * cells (sharp edges), smooth gradients (for blur and color filters), thin lines and text (for
 * refraction).
 */
object ParityBackground {

    private var cached: Bitmap? = null

    fun obtain(width: Int, height: Int): Bitmap {
        cached?.let { if (it.width == width && it.height == height) return it }
        return create(width, height).also { cached = it }
    }

    private fun create(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()

        val cellW = 53
        val cellH = 41
        var iy = 0
        var y = 0
        while (y < height) {
            var ix = 0
            var x = 0
            while (x < width) {
                paint.color = hashColor(ix, iy)
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + cellW).toFloat(), (y + cellH).toFloat(), paint)
                x += cellW
                ix++
            }
            y += cellH
            iy++
        }

        paint.color = Color.WHITE
        paint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(0xCCFF3B30.toInt(), 0x00FFFFFF, 0xCC007AFF.toInt(), 0x0034C759, 0xCCFFCC00.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = RadialGradient(
            width * 0.5f, height * 0.45f, width * 0.6f,
            intArrayOf(0xDDFFFFFF.toInt(), 0x00FFFFFF),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        paint.color = 0xFF101010.toInt()
        var lineY = 3
        while (lineY < height) {
            canvas.drawRect(0f, lineY.toFloat(), width.toFloat(), lineY + 1f, paint)
            lineY += 29
        }
        var lineX = 7
        while (lineX < width) {
            canvas.drawRect(lineX.toFloat(), 0f, lineX + 1f, height.toFloat(), paint)
            lineX += 97
        }

        paint.isAntiAlias = true
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 44f
        var row = 0
        var textY = 60f
        while (textY < height) {
            paint.color = if (row % 2 == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            canvas.drawText("Liquid glass parity ${row * 7 % 100} — The quick brown fox", 12f + (row % 5) * 9f, textY, paint)
            textY += 131f
            row++
        }
        return bitmap
    }

    private fun hashColor(ix: Int, iy: Int): Int {
        var h = ix * 73856093 xor iy * 19349663
        h = h xor (h ushr 13)
        h *= 0x5bd1e995
        h = h xor (h ushr 15)
        return Color.rgb(h and 0xFF, (h ushr 8) and 0xFF, (h ushr 16) and 0xFF)
    }
}
