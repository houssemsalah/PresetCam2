package com.presetcam.processing

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.quality.CaptureDenoise
import com.presetcam.domain.quality.CaptureFinish
import com.presetcam.domain.quality.FinishSettings
import com.presetcam.domain.quality.PixelRows
import com.presetcam.domain.quality.Region
import com.presetcam.domain.quality.UprightBox
import java.io.Closeable
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Runs [CaptureFinish] (detail, natural skin, highlight roll-off) on a decoded photo, in place.
 * Faces for the skin step come from ML Kit's fast detector on a small upright copy, only when the
 * camera saw faces at capture, so photos without people pay nothing for it.
 */
class CaptureFinisher(private val diagnostics: DiagnosticsLog) : Closeable {
    private val detector: FaceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(MIN_FACE_FRACTION)
                .build(),
        )
    }

    private val threads: Int = min(MAX_THREADS, max(1, Runtime.getRuntime().availableProcessors() / 2))
    private val pool: ExecutorService by lazy { Executors.newFixedThreadPool(threads) }

    /** [Bitmap] rows for [CaptureFinish]; [bitmap] must be mutable. */
    private class BitmapRows(private val bitmap: Bitmap) : PixelRows {
        override val width: Int = bitmap.width
        override val height: Int = bitmap.height
        override fun read(y0: Int, rows: Int, dst: IntArray) = bitmap.getPixels(dst, 0, width, 0, y0, width, rows)
        override fun write(y0: Int, rows: Int, src: IntArray) = bitmap.setPixels(src, 0, width, 0, y0, width, rows)
    }

    /**
     * Finishes [bitmap] (mutable, stored orientation) in place. [rotationDegrees] is the EXIF
     * turn to upright, used only to find faces. Returns true when pixels changed.
     */
    suspend fun finish(bitmap: Bitmap, rotationDegrees: Int, settings: FinishSettings): Boolean {
        if (settings.isNoOp || !bitmap.isMutable) return false
        val runtime = Runtime.getRuntime()
        val free = runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory())
        val inFlight = (threads downTo 1).firstOrNull {
            val needed = if (settings.lumaNoise) {
                max(CaptureFinish.workingBytes(bitmap.width, bitmap.height, it), CaptureDenoise.workingBytes(bitmap.width, bitmap.height, it))
            } else {
                CaptureFinish.workingBytes(bitmap.width, bitmap.height, it)
            }
            needed < free - HEAP_RESERVE
        } ?: run {
            diagnostics.warn(TAG, "Finishing skipped: not enough memory for ${bitmap.width}x${bitmap.height}")
            return false
        }
        val faces = if (settings.skinTone) facesIn(bitmap, rotationDegrees) else emptyList()
        val rows = BitmapRows(bitmap)
        val started = System.nanoTime()
        val plan = CaptureFinish.run(rows, settings, faces) { count, task -> runStrips(count, inFlight, task) } ?: return false
        diagnostics.event(
            TAG,
            "Finished ${bitmap.width}x${bitmap.height}: noise=${"%.1f".format(plan.noiseBefore)}" +
                (if (plan.lumaAmount > 0f) " luma NR ${"%.2f".format(plan.lumaAmount)} to ${"%.1f".format(plan.noise)}" else "") +
                " detail=${"%.2f".format(plan.detail)} " +
                "skin=${plan.skin?.let { "hue ${"%.1f".format(it.hueShiftDegrees)} chroma ${"%.2f".format(it.chromaScale)}" } ?: "none"} " +
                "chroma=${"%.1f".format(plan.chromaNoise)} faces=${faces.size} threads=$inFlight in ${(System.nanoTime() - started) / 1_000_000} ms",
        )
        return true
    }

    private fun runStrips(count: Int, inFlight: Int, task: (Int) -> Unit) {
        if (inFlight <= 1 || count <= 1) {
            for (i in 0 until count) task(i)
            return
        }
        // Strips are handed out in turn, so no more than [inFlight] strip buffers exist at once.
        val next = java.util.concurrent.atomic.AtomicInteger(0)
        val workers = (0 until min(inFlight, count)).map {
            Callable {
                while (true) {
                    val i = next.getAndIncrement()
                    if (i >= count) break
                    task(i)
                }
            }
        }
        pool.invokeAll(workers).forEach { it.get() }
    }

    /** Face boxes in [bitmap]'s stored pixels; empty when detection fails or finds none. */
    private suspend fun facesIn(bitmap: Bitmap, rotationDegrees: Int): List<Region> {
        val scale = min(1f, DETECT_LONG_SIDE / max(bitmap.width, bitmap.height))
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, max(1, (bitmap.width * scale).toInt()), max(1, (bitmap.height * scale).toInt()), true)
        } else {
            bitmap
        }
        return try {
            val found = detect(InputImage.fromBitmap(small, rotationDegrees))
            val inv = 1f / scale
            found.mapNotNull { face ->
                val b = face.boundingBox
                val box = Region(b.left, b.top, max(b.left + 1, b.right), max(b.top + 1, b.bottom))
                UprightBox.toStored(box, rotationDegrees, small.width, small.height)?.let { r ->
                    val x0 = (r.x0 * inv).toInt()
                    val y0 = (r.y0 * inv).toInt()
                    val x1 = min(bitmap.width, max(x0 + 1, (r.x1 * inv).toInt()))
                    val y1 = min(bitmap.height, max(y0 + 1, (r.y1 * inv).toInt()))
                    if (x1 > x0 && y1 > y0) Region(x0, y0, x1, y1) else null
                }
            }
        } catch (e: com.google.mlkit.common.MlKitException) {
            diagnostics.event(TAG, "Face detection for skin tones failed", e)
            emptyList()
        } finally {
            if (small !== bitmap) small.recycle()
        }
    }

    private suspend fun detect(image: InputImage): List<Face> = suspendCancellableCoroutine { cont ->
        detector.process(image)
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    override fun close() {
        if (pool.isShutdown.not()) pool.shutdown()
        detector.close()
    }

    private companion object {
        const val TAG = "CaptureFinisher"
        const val MAX_THREADS = 4
        const val DETECT_LONG_SIDE = 960f
        const val MIN_FACE_FRACTION = 0.08f
        const val HEAP_RESERVE = 48L * 1024 * 1024
    }
}
