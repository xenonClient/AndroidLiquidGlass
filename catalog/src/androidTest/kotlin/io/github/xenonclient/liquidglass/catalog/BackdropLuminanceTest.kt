package io.github.xenonclient.liquidglass.catalog

import android.graphics.Color
import android.graphics.RenderNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.xenonclient.liquidglass.catalog.utils.readBackdropLuminance
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** C01: reading a RenderNode back through a separate hardware renderer. */
@RunWith(AndroidJUnit4::class)
class BackdropLuminanceTest {

    private fun luminanceOf(color: Int): Float {
        val latch = CountDownLatch(1)
        var result = Float.NaN
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val node = RenderNode("C01")
            node.setPosition(0, 0, 200, 120)
            val canvas = node.beginRecording()
            canvas.drawColor(color)
            node.endRecording()
            readBackdropLuminance(node, 200, 120) {
                result = it
                latch.countDown()
            }
        }
        assertTrue("no result", latch.await(5, TimeUnit.SECONDS))
        return result
    }

    @Test
    fun whiteIsBright() {
        val l = luminanceOf(Color.WHITE)
        assertTrue("white $l", l >= 0.99f)
    }

    @Test
    fun blackIsDark() {
        val l = luminanceOf(Color.BLACK)
        assertTrue("black $l", l <= 0.01f)
    }

    @Test
    fun greyIsHalfWithoutGammaDecoding() {
        val l = luminanceOf(0xFF808080.toInt())
        assertTrue("#808080 $l", l in 0.49f..0.51f)
    }
}
