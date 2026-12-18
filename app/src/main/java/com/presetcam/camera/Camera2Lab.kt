package com.presetcam.camera

import android.annotation.SuppressLint
import android.graphics.ImageFormat
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.Image
import android.os.Handler
import android.util.Size
import android.view.Surface
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import kotlin.coroutines.resume

/** Raw Camera2 helpers shared by the Camera Lab benches. The viewfinder must not hold the camera. */
internal object Camera2Lab {
    const val OPEN_TIMEOUT_MS: Long = 5_000L
    const val CONFIGURE_TIMEOUT_MS: Long = 5_000L

    /** Opens [cameraId]; `null` when it is in use, refused or did not answer in time. */
    @SuppressLint("MissingPermission")
    suspend fun open(manager: CameraManager, cameraId: String, handler: Handler): CameraDevice? =
        withTimeoutOrNull(OPEN_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                try {
                    manager.openCamera(
                        cameraId,
                        object : CameraDevice.StateCallback() {
                            override fun onOpened(camera: CameraDevice) {
                                if (cont.isActive) cont.resume(camera) else camera.close()
                            }

                            override fun onDisconnected(camera: CameraDevice) {
                                camera.close()
                                if (cont.isActive) cont.resume(null)
                            }

                            override fun onError(camera: CameraDevice, error: Int) {
                                camera.close()
                                if (cont.isActive) cont.resume(null)
                            }
                        },
                        handler,
                    )
                } catch (_: CameraAccessException) {
                    cont.resume(null)
                }
            }
        }

    /** A regular session on [surfaces]; `null` when configuration fails or times out. */
    suspend fun configure(
        device: CameraDevice,
        surfaces: List<Surface>,
        executor: Executor,
        sessionParameters: CaptureRequest? = null,
    ): CameraCaptureSession? = withTimeoutOrNull(CONFIGURE_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            val config = SessionConfiguration(
                SessionConfiguration.SESSION_REGULAR,
                surfaces.map(::OutputConfiguration),
                executor,
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cont.isActive) cont.resume(session) else session.close()
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        session.close()
                        if (cont.isActive) cont.resume(null)
                    }
                },
            )
            sessionParameters?.let { config.sessionParameters = it }
            device.createCaptureSession(config)
        }
    }

    /** Stops the repeating request if the session is still alive, then closes it. */
    fun closeQuietly(session: CameraCaptureSession) {
        try {
            session.stopRepeating()
        } catch (_: CameraAccessException) {
            // Already closed by the camera; close() below is enough.
        } catch (_: IllegalStateException) {
            // Same as above.
        }
        session.close()
    }

    fun largestYuv(chars: CameraCharacteristics): Size? =
        chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.YUV_420_888)
            ?.maxByOrNull { it.width.toLong() * it.height }

    /** The centre [side] × [side] square of the image's luma plane (clamped to the image). */
    fun centreLuma(image: Image, side: Int): Pair<ByteArray, Int> {
        val plane = image.planes[0]
        val crop = minOf(side, image.width, image.height)
        val left = (image.width - crop) / 2
        val top = (image.height - crop) / 2
        val luma = ByteArray(crop * crop)
        val buffer = plane.buffer
        for (row in 0 until crop) {
            val start = (top + row) * plane.rowStride + left * plane.pixelStride
            if (plane.pixelStride == 1) {
                buffer.position(start)
                buffer.get(luma, row * crop, crop)
            } else {
                for (col in 0 until crop) luma[row * crop + col] = buffer.get(start + col * plane.pixelStride)
            }
        }
        return luma to crop
    }

    /**
     * Mean Y, U and V (0..255) of the centre [fraction] of the image, sampled on a grid of at most
     * [SAMPLES] × [SAMPLES] points so it stays fast at full resolution.
     */
    fun centreMeanYuv(image: Image, fraction: Float): Triple<Float, Float, Float> {
        val w = image.width
        val h = image.height
        val cw = (w * fraction).toInt().coerceAtLeast(2)
        val ch = (h * fraction).toInt().coerceAtLeast(2)
        val left = (w - cw) / 2
        val top = (h - ch) / 2
        val step = maxOf(2, maxOf(cw, ch) / SAMPLES) and 0x7FFFFFFE
        val (yPlane, uPlane, vPlane) = Triple(image.planes[0], image.planes[1], image.planes[2])
        var sy = 0.0
        var su = 0.0
        var sv = 0.0
        var count = 0
        var y = top
        while (y < top + ch) {
            var x = left
            while (x < left + cw) {
                sy += yPlane.buffer.get(y * yPlane.rowStride + x * yPlane.pixelStride).toInt() and 0xFF
                val cx = x / 2
                val cy = y / 2
                su += uPlane.buffer.get(cy * uPlane.rowStride + cx * uPlane.pixelStride).toInt() and 0xFF
                sv += vPlane.buffer.get(cy * vPlane.rowStride + cx * vPlane.pixelStride).toInt() and 0xFF
                count++
                x += step
            }
            y += step
        }
        return Triple((sy / count).toFloat(), (su / count).toFloat(), (sv / count).toFloat())
    }

    private const val SAMPLES: Int = 200
}
