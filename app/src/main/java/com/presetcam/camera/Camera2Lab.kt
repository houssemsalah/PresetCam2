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
}
