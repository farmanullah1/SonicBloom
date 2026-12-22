package com.example.playback

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Monitors accelerometer double-impulse gestures while playback is active to trigger track skip.
 */
class ShakeSkipDetector(
    context: Context,
    private val isEnabledAndPlaying: () -> Boolean,
    private val onShakeSkipTriggered: () -> Unit
) {
    private var sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var registered = false
    private var lastShakePeakElapsedMs: Long = 0L
    private var lastShakeSkipElapsedMs: Long = 0L

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null || !isEnabledAndPlaying()) return
            val x = event.values.getOrElse(0) { 0f }
            val y = event.values.getOrElse(1) { 0f }
            val z = event.values.getOrElse(2) { 0f }
            val magnitude = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            val netAccel = abs(magnitude - SensorManager.GRAVITY_EARTH)
            if (netAccel > 14.5f) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastShakeSkipElapsedMs < 1800L) return
                if (now - lastShakePeakElapsedMs in 80L..450L) {
                    lastShakeSkipElapsedMs = now
                    lastShakePeakElapsedMs = 0L
                    onShakeSkipTriggered()
                } else {
                    lastShakePeakElapsedMs = now
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun updateRegistration() {
        val manager = sensorManager ?: return
        val sensor = accelerometer ?: return
        val shouldListen = isEnabledAndPlaying()
        if (shouldListen && !registered) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            registered = true
        } else if (!shouldListen && registered) {
            manager.unregisterListener(listener)
            registered = false
        }
    }

    fun release() {
        if (registered) {
            runCatching { sensorManager?.unregisterListener(listener) }
            registered = false
        }
        sensorManager = null
        accelerometer = null
    }
}
