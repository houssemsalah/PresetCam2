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
import android.util.Size
import com.presetcam.domain.probe.LensConsistency
import com.presetcam.domain.probe.LensConsistencyReport
import com.presetcam.domain.probe.LensSample
import kotlinx.coroutines.delay
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference

/**
 * Runs [LensConsistency] on every rear camera the phone lists on its own (the physical lenses
 * behind the logical camera). Each lens settles auto exposure, focus and white balance on a
 * preview stream, exactly as when zooming onto it, and the centre of its last frame is measured.
 *
 * The viewfinder must not hold the camera while this runs.
 */
class LensConsistencyRunner(private val manager: CameraManager) {

    suspend fun run(onProgress: (String) -> Unit): LensConsistencyReport {
        val started = System.currentTimeMillis()
        val lenses = rearLenses()
        check(lenses.isNotEmpty()) { "The phone lists no rear camera that can be opened on its own" }
        val samples = lenses.mapIndexed { index, (id, focal) ->
            onProgress("${LensConsistency.lensName(focal)} (${index + 1} of ${lenses.size})")
            measure(id, focal)
        }
        return LensConsistency.analyze(samples, started)
    }

    /** Rear, non-logical camera ids with their 35 mm equivalent focal lengths, widest first. */
    private fun rearLenses(): List<Pair<String, Float>> = manager.cameraIdList.mapNotNull { id ->
        val chars = manager.getCameraCharacteristics(id)
        if (chars.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) return@mapNotNull null
        if (chars.physicalCameraIds.isNotEmpty()) return@mapNotNull null
        val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 0f
        val sensor = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        id to if (sensor == null) 0f else LensConsistency.equivalentFocal(focal, sensor.width, sensor.height)
    }.sortedBy { it.second }

    private suspend fun measure(cameraId: String, focal: Float): LensSample {
        val chars = manager.getCameraCharacteristics(cameraId)
        val size = streamSize(chars) ?: return LensSample(cameraId, focal, error = "lists no YUV output")
        val thread = HandlerThread("presetcam-lens-bench").apply { start() }
        val handler = Handler(thread.looper)
        val executor = Executor { handler.post(it) }
        val reader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, MAX_IMAGES)
        val device = Camera2Lab.open(manager, cameraId, handler)
        if (device == null) {
            reader.close()
            thread.quitSafely()
            return LensSample(cameraId, focal, error = "could not be opened on its own")
        }
        try {
            val session = Camera2Lab.configure(device, listOf(reader.surface), executor)
                ?: return LensSample(cameraId, focal, error = "refused a preview stream")
            try {
                val latestYuv = AtomicReference<Triple<Float, Float, Float>?>(null)
                val latestResult = AtomicReference<TotalCaptureResult?>(null)
                reader.setOnImageAvailableListener({ r ->
                    val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                    try {
                        latestYuv.set(Camera2Lab.centreMeanYuv(image, CENTRE_FRACTION))
                    } finally {
                        image.close()
                    }
                }, handler)
                val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                    addTarget(reader.surface)
                    set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                }.build()
                session.setRepeatingRequest(
                    request,
                    object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) {
                            latestResult.set(result)
                        }
                    },
                    handler,
                )
                delay(SETTLE_MS)
                reader.setOnImageAvailableListener(null, null)
                val yuv = latestYuv.get() ?: return LensSample(cameraId, focal, error = "sent no frames")
                val (r, g, b) = LensConsistency.rgb(yuv.first, yuv.second, yuv.third)
                val result = latestResult.get()
                return LensSample(
                    cameraId = cameraId,
                    equivalentFocalMm = focal,
                    red = r,
                    green = g,
                    blue = b,
                    iso = result?.get(CaptureResult.SENSOR_SENSITIVITY) ?: 0,
                    exposureNs = result?.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: 0L,
                )
            } finally {
                Camera2Lab.closeQuietly(session)
            }
        } finally {
            device.close()
            reader.close()
            thread.quitSafely()
        }
    }

    /** A preview-sized YUV stream (about 1080p): enough for a mean, light on the camera. */
    private fun streamSize(chars: CameraCharacteristics): Size? =
        chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.YUV_420_888)
            ?.filter { it.width <= MAX_WIDTH }
            ?.maxByOrNull { it.width.toLong() * it.height }

    companion object {
        private const val MAX_IMAGES: Int = 3
        private const val MAX_WIDTH: Int = 1920
        private const val SETTLE_MS: Long = 2_500L
        private const val CENTRE_FRACTION: Float = 0.2f
    }
}
