package io.github.xenonclient.liquidglass.catalog.utils

/** Frames on demand for unit tests, 4 ms apart unless told otherwise. */
internal class ManualClock : FrameClock {

    val pending = ArrayList<(Long) -> Unit>()
    var time = 0L

    override fun postFrame(callback: (Long) -> Unit) {
        pending += callback
    }

    override fun removeFrame(callback: (Long) -> Unit) {
        pending -= callback
    }

    fun advance(millis: Long = 4) {
        time += millis * 1_000_000L
        val run = ArrayList(pending)
        pending.clear()
        run.forEach { it(time) }
    }
}
