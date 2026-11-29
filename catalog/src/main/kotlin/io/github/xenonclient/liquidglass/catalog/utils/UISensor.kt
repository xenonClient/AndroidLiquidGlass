package io.github.xenonclient.liquidglass.catalog.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * The original `UISensor.android.kt`: the accelerometer at `SENSOR_DELAY_UI` with a 0.5 low-pass
 * filter. Call [start] when the screen is shown and [stop] when it goes away.
 */
class UISensor(context: Context) {

    var gravityAngle: Float = 45f
        private set
    var gravityX: Float = 0f
        private set
    var gravityY: Float = 0f
        private set

    var onChanged: (() -> Unit)? = null

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var started = false

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null) return
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                val x = event.values[0]
                val y = event.values[1]
                val norm = sqrt(x * x + y * y + 9.81f * 9.81f)

                val alpha = 0.5f
                gravityAngle = gravityAngle * (1f - alpha) + atan2(y, x) * (180f / PI).toFloat() * alpha
                gravityX = gravityX * (1f - alpha) + (x / norm) * alpha
                gravityY = gravityY * (1f - alpha) + (y / norm) * alpha
                onChanged?.invoke()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start() {
        if (started || accelerometer == null) return
        started = true
        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        if (!started) return
        started = false
        sensorManager.unregisterListener(listener)
    }
}
