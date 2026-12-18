package com.presetcam.camera

import android.annotation.SuppressLint
import android.graphics.ImageFormat
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import com.presetcam.domain.probe.LabFrame
import com.presetcam.domain.probe.VendorLab
import com.presetcam.domain.probe.VendorLabReport
import com.presetcam.domain.probe.VendorTrial
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

/**
 * Runs [VendorLab] on a camera with raw Camera2: one session per trial, the key set both as a
 * session parameter and on every request, a YUV stream at the largest YUV size, and the last
 * frame after auto-exposure settles measured on its centre. Baselines (no key) are taken at the
 * start, middle and end so scene drift is visible in the report.
 *
 * The camera must not be in use by the viewfinder while this runs.
 */
class VendorLabRunner(private val manager: CameraManager) {

    private class Captured(val frame: LabFrame, val result: TotalCaptureResult?)

    @SuppressLint("MissingPermission")
    suspend fun run(cameraId: String, onProgress: (String) -> Unit): VendorLabReport {
        val chars = manager.getCameraCharacteristics(cameraId)
        val available = chars.availableCaptureRequestKeys.map { it.name }
        val candidates = VendorLab.candidates(available)
        val skipped = available.filterNot { it.startsWith("android.") }.filterNot { it in candidates }
        val size = largestYuv(chars) ?: error("Camera $cameraId lists no YUV output")

        val thread = HandlerThread("presetcam-vendor-lab").apply { start() }
        val handler = Handler(thread.looper)
        val executor = Executor { handler.post(it) }
        val reader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, MAX_IMAGES)
        var device: CameraDevice = open(cameraId, handler) ?: run {
            reader.close()
            thread.quitSafely()
            error("Camera $cameraId could not be opened (in use?)")
        }
        try {
            val baselines = mutableListOf<LabFrame>()
            val trials = mutableListOf<VendorTrial>()
            onProgress("Baseline 1 of 3")
            stream(device, reader, executor, handler, null)?.let { baselines += it.frame }
            candidates.forEachIndexed { index, name ->
                onProgress("Testing ${name.substringAfterLast('.')} (${index + 1} of ${candidates.size})")
                val result = trial(device, reader, executor, handler, name)
                trials += result
                if (!result.streamed) {
                    // A refused key can leave the device in an error state: start the next trial fresh.
                    device.close()
                    device = open(cameraId, handler) ?: error("Camera $cameraId stopped answering after ${name.substringAfterLast('.')}")
                }
                if (index == candidates.size / 2) {
                    onProgress("Baseline 2 of 3")
                    stream(device, reader, executor, handler, null)?.let { baselines += it.frame }
                }
            }
            onProgress("Baseline 3 of 3")
            stream(device, reader, executor, handler, null)?.let { baselines += it.frame }
            val metrics = baselines.map { it.metrics }
            return VendorLabReport(
                cameraId = cameraId,
                startedAtEpochMs = System.currentTimeMillis(),
                baselines = baselines,
                trials = trials.map { t -> t.frame?.let { f -> t.copy(findings = VendorLab.verdict(f.metrics, metrics)) } ?: t },
                skippedKeys = skipped,
                note = "Same scene for every frame: phone on a tripod or flat surface, steady light. " +
                    "Changes smaller than the spread between baselines are reported as no measurable change.",
            )
        } finally {
            device.close()
            reader.close()
            thread.quitSafely()
        }
    }

    private suspend fun trial(
        device: CameraDevice,
        reader: ImageReader,
        executor: Executor,
        handler: Handler,
        name: String,
    ): VendorTrial {
        val setters: List<Pair<String, (CaptureRequest.Builder) -> CaptureRequest.Key<*>>> = listOf(
            "int32" to { b -> CaptureRequest.Key(name, Int::class.javaObjectType).also { b.set(it, TRIAL_VALUE) } },
            "byte" to { b -> CaptureRequest.Key(name, Byte::class.javaObjectType).also { b.set(it, TRIAL_VALUE.toByte()) } },
        )
        // Find the type the camera accepts; a mismatch is refused when the value is set, before anything streams.
        val probe = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
        val accepted = setters.firstOrNull { (_, set) ->
            try {
                set(probe)
                true
            } catch (_: IllegalArgumentException) {
                false
            }
        } ?: return VendorTrial(key = name, error = "Camera accepted neither an int32 nor a byte value")
        val (type, set) = accepted
        return try {
            val captured = stream(device, reader, executor, handler) { builder -> set(builder) }
                ?: return VendorTrial(key = name, type = type, error = "Session with this key did not stream")
            VendorTrial(
                key = name,
                type = type,
                streamed = true,
                echoed = captured.result?.let { echo(it, name, type) },
                frame = captured.frame,
            )
        } catch (e: CameraAccessException) {
            VendorTrial(key = name, type = type, error = "Camera refused: ${e.reason}")
        } catch (e: IllegalArgumentException) {
            VendorTrial(key = name, type = type, error = "Refused: ${e.message.orEmpty()}")
        } catch (e: IllegalStateException) {
            VendorTrial(key = name, type = type, error = "Session failed: ${e.message.orEmpty()}")
        }
    }

    private fun echo(result: TotalCaptureResult, name: String, type: String): String? = try {
        if (type == "int32") {
            result.get(CaptureResult.Key(name, Int::class.javaObjectType))?.toString()
        } else {
            result.get(CaptureResult.Key(name, Byte::class.javaObjectType))?.toString()
        }
    } catch (_: IllegalArgumentException) {
        null
    }

    /**
     * Configures a session (with [configure] applied to the session parameters and the repeating
     * request), streams until auto-exposure settles, and measures the last frame.
     */
    private suspend fun stream(
        device: CameraDevice,
        reader: ImageReader,
        executor: Executor,
        handler: Handler,
        configure: ((CaptureRequest.Builder) -> Unit)?,
    ): Captured? {
        val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
            addTarget(reader.surface)
            configure?.invoke(this)
        }
        val latestResult = AtomicReference<TotalCaptureResult?>(null)
        val session = configureSession(device, reader, executor, builder.build()) ?: return null
        try {
            reader.setOnImageAvailableListener({ r -> r.acquireLatestImage()?.close() }, handler)
            session.setRepeatingRequest(
                builder.build(),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(s: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                        latestResult.set(result)
                    }
                },
                handler,
            )
            delay(SETTLE_MS)
            val image = CompletableDeferred<Captured?>()
            reader.setOnImageAvailableListener({ r ->
                val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                if (image.isCompleted) {
                    img.close()
                } else {
                    image.complete(measure(img, latestResult.get()))
                }
            }, handler)
            return withTimeoutOrNull(FRAME_TIMEOUT_MS) { image.await() }
        } finally {
            reader.setOnImageAvailableListener(null, null)
            try {
                session.stopRepeating()
            } catch (_: CameraAccessException) {
                // The session may already be closed by the camera; closing below is enough.
            } catch (_: IllegalStateException) {
                // Same as above.
            }
            session.close()
            delay(CLOSE_GAP_MS)
        }
    }

    private fun measure(image: Image, result: TotalCaptureResult?): Captured {
        try {
            val plane = image.planes[0]
            val side = minOf(CROP_SIDE, image.width, image.height)
            val left = (image.width - side) / 2
            val top = (image.height - side) / 2
            val luma = ByteArray(side * side)
            val buffer = plane.buffer
            for (row in 0 until side) {
                val start = (top + row) * plane.rowStride + left * plane.pixelStride
                if (plane.pixelStride == 1) {
                    buffer.position(start)
                    buffer.get(luma, row * side, side)
                } else {
                    for (col in 0 until side) luma[row * side + col] = buffer.get(start + col * plane.pixelStride)
                }
            }
            val zoom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) result?.get(CaptureResult.CONTROL_ZOOM_RATIO) else null
            return Captured(
                LabFrame(
                    metrics = VendorLab.measure(luma, side, side),
                    width = image.width,
                    height = image.height,
                    iso = result?.get(CaptureResult.SENSOR_SENSITIVITY),
                    exposureNs = result?.get(CaptureResult.SENSOR_EXPOSURE_TIME),
                    zoomRatio = zoom,
                    cropRegion = result?.get(CaptureResult.SCALER_CROP_REGION)?.toShortString(),
                ),
                result,
            )
        } finally {
            image.close()
        }
    }

    private suspend fun configureSession(
        device: CameraDevice,
        reader: ImageReader,
        executor: Executor,
        sessionParameters: CaptureRequest,
    ): CameraCaptureSession? = withTimeoutOrNull(CONFIGURE_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            val config = SessionConfiguration(
                SessionConfiguration.SESSION_REGULAR,
                listOf(OutputConfiguration(reader.surface)),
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
            config.sessionParameters = sessionParameters
            device.createCaptureSession(config)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun open(cameraId: String, handler: Handler): CameraDevice? = withTimeoutOrNull(OPEN_TIMEOUT_MS) {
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

    private fun largestYuv(chars: CameraCharacteristics): Size? =
        chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.YUV_420_888)
            ?.maxByOrNull { it.width.toLong() * it.height }

    companion object {
        private const val TRIAL_VALUE: Int = 1
        private const val MAX_IMAGES: Int = 3
        private const val CROP_SIDE: Int = 1024
        private const val SETTLE_MS: Long = 1_500L
        private const val FRAME_TIMEOUT_MS: Long = 3_000L
        private const val CONFIGURE_TIMEOUT_MS: Long = 5_000L
        private const val OPEN_TIMEOUT_MS: Long = 5_000L
        private const val CLOSE_GAP_MS: Long = 300L
    }
}
