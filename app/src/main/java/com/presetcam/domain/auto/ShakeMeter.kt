package com.presetcam.domain.auto

import kotlin.math.exp
import kotlin.math.sqrt

/** How the phone is moving, from the gyroscope. */
data class DeviceMotion(
    /** Smoothed angular speed in rad/s. */
    val shake: Float,
    /** Seconds the phone has stayed below [ShakeMeter.STEADY_RAD_S]. */
    val steadySeconds: Float,
)

/**
 * Turns raw gyroscope samples into a smoothed angular speed and a "held still for" time. Pure and
 * time-driven, so it is unit tested without a sensor.
 */
class ShakeMeter(private val smoothingSeconds: Float = SMOOTHING_SECONDS) {
    private var smoothed: Float = 0f
    private var lastNanos: Long = 0L
    private var steadySinceNanos: Long = -1L

    fun update(x: Float, y: Float, z: Float, nowNanos: Long): DeviceMotion {
        val speed = sqrt(x * x + y * y + z * z)
        smoothed = if (lastNanos == 0L) {
            speed
        } else {
            val dt = ((nowNanos - lastNanos).coerceAtLeast(0L)) / NANOS_PER_SECOND
            val alpha = 1f - exp(-dt / smoothingSeconds)
            smoothed + alpha * (speed - smoothed)
        }
        lastNanos = nowNanos
        if (smoothed < STEADY_RAD_S) {
            if (steadySinceNanos < 0L) steadySinceNanos = nowNanos
        } else {
            steadySinceNanos = -1L
        }
        val steady = if (steadySinceNanos < 0L) 0f else (nowNanos - steadySinceNanos) / NANOS_PER_SECOND
        return DeviceMotion(smoothed, steady)
    }

    fun reset() {
        smoothed = 0f
        lastNanos = 0L
        steadySinceNanos = -1L
    }

    companion object {
        /** Below this the phone is on a tripod or propped up; a careful handheld grip is around 0.03-0.1. */
        const val STEADY_RAD_S: Float = 0.02f
        const val SMOOTHING_SECONDS: Float = 0.3f
        private const val NANOS_PER_SECOND: Float = 1_000_000_000f
    }
}
