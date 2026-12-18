package com.presetcam.camera

import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import com.presetcam.domain.probe.NrBenchmark
import com.presetcam.domain.probe.NrBenchmarkReport
import com.presetcam.domain.probe.NrTrial
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference

/**
 * Runs [NrBenchmark] on a camera with raw Camera2. Auto-exposure, focus and white balance settle
 * on a preview stream first; then every step is a burst of identical manual still captures
 * (focus, white balance and brightness fixed), whose last two frames are measured as a pair.
 *
 * The camera must not be in use by the viewfinder while this runs, and the phone must not move.
 */
class NrBenchmarkRunner(private val manager: CameraManager) {

    private class Settled(val iso: Int, val exposureNs: Long, val focusDistance: Float?)

    suspend fun run(cameraId: String, onProgress: (String) -> Unit): NrBenchmarkReport {
        val chars = manager.getCameraCharacteristics(cameraId)
        val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
        check(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in capabilities) {
            "Camera $cameraId has no manual exposure, so the noise benchmark cannot hold the brightness"
        }
        val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            ?.let { it.lower..it.upper } ?: error("Camera $cameraId lists no ISO range")
        val exposureRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            ?.let { it.lower..minOf(it.upper, MAX_EXPOSURE_NS) } ?: error("Camera $cameraId lists no shutter range")
        val nrModes = chars.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES)?.toSet().orEmpty()
        val edgeModes = chars.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES)?.toSet().orEmpty()
        check(nrModes.size > 1) { "Camera $cameraId lists only one noise reduction mode" }
        val size = Camera2Lab.largestYuv(chars) ?: error("Camera $cameraId lists no YUV output")

        val thread = HandlerThread("presetcam-nr-bench").apply { start() }
        val handler = Handler(thread.looper)
        val executor = Executor { handler.post(it) }
        val reader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, MAX_IMAGES)
        val device = Camera2Lab.open(manager, cameraId, handler) ?: run {
            reader.close()
            thread.quitSafely()
            error("Camera $cameraId could not be opened (in use?)")
        }
        val frames = Channel<Pair<ByteArray, Int>>(Channel.UNLIMITED)
        try {
            val session = Camera2Lab.configure(device, listOf(reader.surface), executor)
                ?: error("Camera $cameraId refused a YUV session at ${size.width}×${size.height}")
            try {
                onProgress("Settling exposure and focus")
                val settled = settle(device, session, reader, handler)
                val steps = NrBenchmark.plan(settled.iso, settled.exposureNs, isoRange, exposureRange, nrModes, edgeModes)
                reader.setOnImageAvailableListener({ r ->
                    val image = r.acquireNextImage() ?: return@setOnImageAvailableListener
                    try {
                        frames.trySend(Camera2Lab.centreLuma(image, CROP_SIDE))
                    } finally {
                        image.close()
                    }
                }, handler)
                val trials = steps.mapIndexed { index, step ->
                    onProgress("ISO ${step.iso}: ${step.label} (${index + 1} of ${steps.size})")
                    capturePair(device, session, reader, handler, frames, step, settled)
                }
                return NrBenchmarkReport(
                    cameraId = cameraId,
                    startedAtEpochMs = System.currentTimeMillis(),
                    width = size.width,
                    height = size.height,
                    trials = trials,
                    findings = NrBenchmark.findings(trials),
                    note = "Phone on a tripod or a flat surface, steady light, a scene with both fine texture and a plain area. " +
                        "Noise is measured from two identical captures, so it does not depend on what the scene shows.",
                )
            } finally {
                reader.setOnImageAvailableListener(null, null)
                Camera2Lab.closeQuietly(session)
            }
        } finally {
            frames.close()
            device.close()
            reader.close()
            thread.quitSafely()
        }
    }

    private suspend fun settle(
        device: CameraDevice,
        session: CameraCaptureSession,
        reader: ImageReader,
        handler: Handler,
    ): Settled {
        val latest = AtomicReference<TotalCaptureResult?>(null)
        reader.setOnImageAvailableListener({ r -> r.acquireLatestImage()?.close() }, handler)
        val preview = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
            addTarget(reader.surface)
            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
        }.build()
        session.setRepeatingRequest(
            preview,
            object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(s: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                    latest.set(result)
                }
            },
            handler,
        )
        delay(SETTLE_MS)
        session.stopRepeating()
        delay(DRAIN_MS)
        reader.setOnImageAvailableListener(null, null)
        drain(reader)
        val result = latest.get() ?: error("The camera sent no frames while settling")
        return Settled(
            iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: error("The camera did not report its ISO"),
            exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: error("The camera did not report its shutter"),
            focusDistance = result.get(CaptureResult.LENS_FOCUS_DISTANCE),
        )
    }

    private suspend fun capturePair(
        device: CameraDevice,
        session: CameraCaptureSession,
        reader: ImageReader,
        handler: Handler,
        frames: Channel<Pair<ByteArray, Int>>,
        step: NrBenchmark.Step,
        settled: Settled,
    ): NrTrial {
        val trial = NrTrial(
            label = step.label,
            band = step.band.name,
            iso = step.iso,
            exposureNs = step.exposureNs,
            noiseReductionMode = step.noiseReduction,
            edgeMode = step.edge,
            adaptivePick = step.adaptivePick,
        )
        while (frames.tryReceive().isSuccess) Unit
        val request = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
            addTarget(reader.surface)
            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            set(CaptureRequest.SENSOR_SENSITIVITY, step.iso)
            set(CaptureRequest.SENSOR_EXPOSURE_TIME, step.exposureNs)
            set(CaptureRequest.SENSOR_FRAME_DURATION, step.exposureNs)
            set(CaptureRequest.CONTROL_AWB_LOCK, true)
            settled.focusDistance?.let {
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                set(CaptureRequest.LENS_FOCUS_DISTANCE, it)
            }
            set(CaptureRequest.NOISE_REDUCTION_MODE, step.noiseReduction)
            set(CaptureRequest.EDGE_MODE, step.edge)
        }.build()
        val captured = withTimeoutOrNull(BURST_TIMEOUT_MS + step.exposureNs / NANOS_PER_MS * BURST) {
            session.captureBurst(List(BURST) { request }, null, handler)
            List(BURST) { frames.receive() }
        } ?: return trial.copy(error = "The camera did not return the captures in time")
        // The first frame can still carry the previous step's settings; measure the last two.
        val (first, side) = captured[BURST - 2]
        val (second, _) = captured[BURST - 1]
        return trial.copy(measurement = NrBenchmark.measure(first, second, side, side))
    }

    private fun drain(reader: ImageReader) {
        while (true) {
            val image = reader.acquireNextImage() ?: return
            image.close()
        }
    }

    companion object {
        private const val MAX_IMAGES: Int = 4
        private const val BURST: Int = 3
        private const val CROP_SIDE: Int = 1536
        private const val SETTLE_MS: Long = 2_000L
        private const val DRAIN_MS: Long = 300L
        private const val BURST_TIMEOUT_MS: Long = 6_000L
        private const val NANOS_PER_MS: Long = 1_000_000L
        private const val MAX_EXPOSURE_NS: Long = 250_000_000L
    }
}
