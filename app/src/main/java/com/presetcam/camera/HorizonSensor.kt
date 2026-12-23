package com.presetcam.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.presetcam.domain.HorizonLock

/**
 * Reads the phone's roll for horizon lock from the gravity sensor (the accelerometer when the
 * phone has no gravity sensor) and hands the smoothed roll to [onRoll], on the sensor thread.
 * Runs only between [start] and [stop], so it costs nothing while horizon lock is off.
 */
class HorizonSensor(context: Context, private val onRoll: (Float) -> Unit) {
    private val manager: SensorManager? = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = manager?.let { it.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: it.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    private var running = false
    private var level = 0f

    val available: Boolean get() = sensor != null

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val roll = HorizonLock.rollFromGravity(event.values[0], event.values[1]) ?: return
            level = HorizonLock.smooth(level, roll)
            onRoll(level)
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    @Synchronized
    fun start() {
        if (running) return
        val m = manager ?: return
        val s = sensor ?: return
        level = 0f
        running = m.registerListener(listener, s, SensorManager.SENSOR_DELAY_GAME)
    }

    @Synchronized
    fun stop() {
        if (!running) return
        manager?.unregisterListener(listener)
        running = false
        level = 0f
        onRoll(0f)
    }
}
