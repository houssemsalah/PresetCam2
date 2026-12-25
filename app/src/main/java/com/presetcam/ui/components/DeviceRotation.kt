package com.presetcam.ui.components

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.OrientationEventListener
import android.view.Surface
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import com.presetcam.domain.PhoneTurn

/**
 * How the phone is held, for a screen locked to portrait (like the stock camera): the layout
 * stays put and the icons turn to stay upright, while photos and videos are saved the right
 * way up through [onSurfaceRotation].
 */
object DeviceRotation {
    /**
     * The quarter the phone is turned to, in degrees clockwise (0, 90, 180, 270), from an
     * OrientationEventListener angle; within [HYSTERESIS] of a boundary the [previous] quarter holds.
     */
    fun quarter(orientation: Int, previous: Int, hysteresis: Int = HYSTERESIS): Int = PhoneTurn.quarter(orientation, previous, hysteresis)

    /** See [PhoneTurn.quarterFromGravity]: holds the quarter while the phone points at the floor. */
    fun quarterFromGravity(x: Float, y: Float, z: Float, previous: Int): Int = PhoneTurn.quarterFromGravity(x, y, z, previous)

    /** The Surface.ROTATION_* the camera wants for a phone turned [quarter] degrees clockwise. */
    fun surfaceRotation(quarter: Int): Int = when (quarter) {
        90 -> Surface.ROTATION_270
        180 -> Surface.ROTATION_180
        270 -> Surface.ROTATION_90
        else -> Surface.ROTATION_0
    }

    /**
     * Icon angle for a phone turned [quarter] degrees: the opposite turn, so the icon stays
     * upright. Upside down keeps the portrait angle, as the stock camera does.
     */
    fun iconAngle(quarter: Int): Float = when (quarter) {
        90 -> -90f
        270 -> 90f
        else -> 0f
    }

    /** The angle to animate to from [current] that lands on [target] (mod 360) by the short way. */
    fun shortestTo(current: Float, target: Float): Float {
        var delta = (target - current) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return current + delta
    }

    const val HYSTERESIS = PhoneTurn.HYSTERESIS
}

/** The icons' current angle (animated); read in a graphics layer so turning never recomposes. */
val LocalIconRotation = staticCompositionLocalOf<State<Float>> { mutableStateOf(0f) }

/** Turns this element with the phone (see [DeviceRotation]). */
fun Modifier.rotateWithPhone(angle: State<Float>): Modifier = graphicsLayer { rotationZ = angle.value }

/**
 * Listens to the phone's orientation while composed. Returns the icon angle as animated state;
 * [onSurfaceRotation] hears each new Surface.ROTATION_* value (for the capture streams).
 */
@Composable
fun rememberIconRotation(onSurfaceRotation: (Int) -> Unit): State<Float> {
    val context = LocalContext.current
    var quarter by remember { mutableIntStateOf(0) }
    val report by rememberUpdatedState(onSurfaceRotation)
    DisposableEffect(context) {
        // Gravity (accelerometer as a fallback) with a hold while the phone points down; see quarterFromGravity.
        val sensors = context.getSystemService(android.content.Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensors != null && sensor != null) {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val v = event.values
                    val next = DeviceRotation.quarterFromGravity(v[0], v[1], v[2], quarter)
                    if (next != quarter) quarter = next
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensors.unregisterListener(listener) }
        } else {
            val listener = object : OrientationEventListener(context) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN) return
                    val next = DeviceRotation.quarter(orientation, quarter)
                    if (next != quarter) quarter = next
                }
            }
            if (listener.canDetectOrientation()) listener.enable()
            onDispose { listener.disable() }
        }
    }
    val angle = remember { Animatable(0f) }
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(quarter) {
        report(DeviceRotation.surfaceRotation(quarter))
        angle.animateTo(DeviceRotation.shortestTo(angle.value, DeviceRotation.iconAngle(quarter)), motionTween(reduceMotion, Motion.MEDIUM_MS))
    }
    return angle.asState()
}

