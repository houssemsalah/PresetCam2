package com.presetcam.camera

import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.presetcam.domain.auto.DeviceMotion
import com.presetcam.domain.auto.SceneLabel
import com.presetcam.domain.auto.SceneLabels
import com.presetcam.domain.auto.ShakeMeter
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * The phone's own sensors for Smart Auto: the gyroscope (is the phone moving, has it been held
 * still) and ML Kit's bundled on-device image labeller (what the scene is). Nothing leaves the phone.
 */
class SceneSensors(context: Context) {
    private val sensorManager: SensorManager? = context.getSystemService(SensorManager::class.java)
    private val gyroscope: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val labeler: ImageLabeler by lazy {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(SceneLabels.MIN_CONFIDENCE).build())
    }

    val hasGyroscope: Boolean get() = gyroscope != null

    /** Device motion while collected; the gyroscope is released when collection stops. */
    fun motion(): Flow<DeviceMotion> = callbackFlow {
        val manager = sensorManager
        val sensor = gyroscope
        if (manager == null || sensor == null) {
            close()
            return@callbackFlow
        }
        val meter = ShakeMeter()
        var lastSent = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val motion = meter.update(event.values[0], event.values[1], event.values[2], event.timestamp)
                if (event.timestamp - lastSent >= EMIT_EVERY_NANOS) {
                    lastSent = event.timestamp
                    trySend(motion)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { manager.unregisterListener(listener) }
    }.conflate()

    /** The scene type of an upright viewfinder bitmap; NONE when nothing is recognised or labelling fails. */
    suspend fun label(bitmap: Bitmap): SceneLabel {
        // Making the labeler loads ML Kit's model, which held the main thread for 411 ms (R-063).
        val client = withContext(Dispatchers.Default) { labeler }
        return suspendCancellableCoroutine { cont -> labelWith(client, bitmap, cont) }
    }

    private fun labelWith(client: ImageLabeler, bitmap: Bitmap, cont: CancellableContinuation<SceneLabel>) {
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { labels -> cont.resume(SceneLabels.classify(labels.map { it.text to it.confidence })) }
            .addOnFailureListener { cont.resume(SceneLabel.NONE) }
    }

    private companion object {
        const val EMIT_EVERY_NANOS: Long = 100_000_000L
    }
}
