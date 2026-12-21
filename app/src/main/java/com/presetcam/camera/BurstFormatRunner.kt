package com.presetcam.camera

import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import com.presetcam.domain.probe.BurstFormatReport
import com.presetcam.domain.probe.BurstFormatTrial
import com.presetcam.domain.probe.BurstFormats
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Spec B-06 feasibility: captures one full-size burst in each camera-native format (P010,
 * YUV_420_888, RAW_SENSOR) on a raw Camera2 session, with the camera's noise reduction turned
 * down, and times it. The camera must not be in use by the viewfinder while this runs.
 */
class BurstFormatRunner(private val manager: CameraManager) {

    suspend fun run(cameraId: String, onProgress: (String) -> Unit): BurstFormatReport {
        val chars = manager.getCameraCharacteristics(cameraId)
        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: error("Camera $cameraId lists no outputs")
        val nrModes = chars.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES)?.toSet().orEmpty()
        val nr = when {
            CaptureRequest.NOISE_REDUCTION_MODE_MINIMAL in nrModes -> CaptureRequest.NOISE_REDUCTION_MODE_MINIMAL
            CaptureRequest.NOISE_REDUCTION_MODE_OFF in nrModes -> CaptureRequest.NOISE_REDUCTION_MODE_OFF
            else -> null
        }
        val formats = listOf("P010" to ImageFormat.YCBCR_P010, "YUV" to ImageFormat.YUV_420_888, "RAW" to ImageFormat.RAW_SENSOR)
        val thread = HandlerThread("presetcam-burst-probe").apply { start() }
        val handler = Handler(thread.looper)
        val executor = Executor { handler.post(it) }
        val device = Camera2Lab.open(manager, cameraId, handler) ?: run {
            thread.quitSafely()
            error("Camera $cameraId could not be opened (in use?)")
        }
        try {
            val trials = formats.map { (name, format) ->
                val size = runCatching { map.getOutputSizes(format) }.getOrNull()?.maxByOrNull { it.width.toLong() * it.height }
                if (size == null) {
                    BurstFormatTrial(name, 0, 0, BurstFormats.BURST, 0, 0L, false, nr, error = "not listed for apps")
                } else {
                    onProgress("$name ${size.width}×${size.height}")
                    trial(device, executor, handler, name, format, size.width, size.height, nr)
                }
            }
            return BurstFormatReport(cameraId, System.currentTimeMillis(), trials, BurstFormats.findings(trials))
        } finally {
            device.close()
            thread.quitSafely()
        }
    }

    private suspend fun trial(
        device: CameraDevice,
        executor: Executor,
        handler: Handler,
        name: String,
        format: Int,
        width: Int,
        height: Int,
        nr: Int?,
    ): BurstFormatTrial {
        val reader = ImageReader.newInstance(width, height, format, MAX_IMAGES)
        return try {
            val session = Camera2Lab.configure(device, listOf(reader.surface), executor)
                ?: return BurstFormatTrial(name, width, height, BurstFormats.BURST, 0, 0L, false, nr, error = "session refused at ${width}×$height")
            try {
                // Let exposure settle on a short preview, dropping its frames.
                reader.setOnImageAvailableListener({ r -> r.acquireLatestImage()?.close() }, handler)
                val preview = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(reader.surface) }.build()
                session.setRepeatingRequest(preview, null, handler)
                delay(SETTLE_MS)
                session.stopRepeating()
                delay(DRAIN_MS)
                while (true) reader.acquireNextImage()?.close() ?: break

                val received = AtomicInteger(0)
                val lastAt = AtomicLong(0L)
                val done = CompletableDeferred<Unit>()
                val noise = AtomicBoolean(false)
                reader.setOnImageAvailableListener({ r ->
                    r.acquireNextImage()?.close() ?: return@setOnImageAvailableListener
                    lastAt.set(SystemClock.elapsedRealtime())
                    if (received.incrementAndGet() >= BurstFormats.BURST) done.complete(Unit)
                }, handler)
                val request = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                    addTarget(reader.surface)
                    set(CaptureRequest.CONTROL_AE_LOCK, true)
                    set(CaptureRequest.CONTROL_AWB_LOCK, true)
                    nr?.let { set(CaptureRequest.NOISE_REDUCTION_MODE, it) }
                    set(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_OFF)
                }.build()
                val callback = object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) {
                        if (result.get(CaptureResult.SENSOR_NOISE_PROFILE) != null) noise.set(true)
                    }
                }
                val started = SystemClock.elapsedRealtime()
                session.captureBurst(List(BurstFormats.BURST) { request }, callback, handler)
                withTimeoutOrNull(BURST_TIMEOUT_MS) { done.await() }
                val count = received.get()
                val end = if (count > 0) lastAt.get() else SystemClock.elapsedRealtime()
                BurstFormatTrial(
                    name, width, height, BurstFormats.BURST, count, end - started, noise.get(), nr,
                    error = if (count == 0) "no frames arrived" else null,
                )
            } finally {
                reader.setOnImageAvailableListener(null, null)
                Camera2Lab.closeQuietly(session)
            }
        } catch (e: IllegalArgumentException) {
            BurstFormatTrial(name, width, height, BurstFormats.BURST, 0, 0L, false, nr, error = e.message ?: "rejected")
        } catch (e: IllegalStateException) {
            BurstFormatTrial(name, width, height, BurstFormats.BURST, 0, 0L, false, nr, error = e.message ?: "camera error")
        } finally {
            reader.close()
        }
    }

    private companion object {
        const val MAX_IMAGES: Int = BurstFormats.BURST + 2
        const val SETTLE_MS: Long = 1_200L
        const val DRAIN_MS: Long = 300L
        const val BURST_TIMEOUT_MS: Long = 8_000L
    }
}
