package com.presetcam.processing

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.ProxyRender
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RetouchResult
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RgbImage
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Finds faces with ML Kit's bundled on-device face contour model and runs [RetouchEngine] on
 * each, at the photo's full resolution. Nothing leaves the phone.
 */
class PhotoRetoucher(private val diagnostics: DiagnosticsLog) {
    private val detector: FaceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .setMinFaceSize(MIN_FACE_FRACTION)
                .build(),
        )
    }

    /** How many faces were found and retouched; [note] explains a photo saved without retouch. */
    data class Outcome(val faces: Int, val retouched: Int, val note: String?)

    /**
     * Retouches [bitmap] in place. [bitmap] must be mutable ARGB_8888 in its stored orientation;
     * [exifOrientation] is its EXIF orientation, used only to find upright faces.
     */
    suspend fun retouch(bitmap: Bitmap, exifOrientation: Int, settings: RetouchSettings): Outcome {
        val upright = uprightTransform(bitmap.width, bitmap.height, exifOrientation)
        val detection = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, upright, true)
        val faces = try {
            detect(detection)
        } finally {
            detection.recycle()
        }
        if (faces.isEmpty()) return Outcome(0, 0, "No face found: saved without retouch")
        val toPhoto = Matrix().also { upright.invert(it) }
        val landmarks = faces
            .map { toLandmarks(it, toPhoto) }
            .sortedByDescending { it.bounds.width * it.bounds.height }
            .take(MAX_FACES)
        var retouched = 0
        landmarks.forEach { face ->
            val result = retouchFace(bitmap, face, settings)
            diagnostics.event(TAG, "Face ${face.bounds.width.roundToInt()} px contours=${face.contours != null}: " + (result.reason ?: result.steps.joinToString()))
            if (result.applied) retouched++
        }
        val note = if (retouched == 0) "Faces too small to retouch: saved without retouch" else null
        return Outcome(faces.size, retouched, note)
    }

    private fun retouchFace(bitmap: Bitmap, face: FaceLandmarks, settings: RetouchSettings): RetouchResult {
        val b = face.bounds
        val marginX = b.width * CROP_MARGIN
        val marginY = b.height * CROP_MARGIN
        val left = max(0, (b.left - marginX).roundToInt())
        val top = max(0, (b.top - marginY).roundToInt())
        val right = min(bitmap.width, (b.right + marginX).roundToInt())
        val bottom = min(bitmap.height, (b.bottom + marginY).roundToInt())
        val w = right - left
        val h = bottom - top
        if (w < 2 || h < 2) return RetouchResult(false, emptyList(), "Face outside the photo")
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, left, top, w, h)
        val image = RgbImage(
            Plane(w, h, FloatArray(w * h) { ((pixels[it] shr 16) and 0xFF) / 255f }),
            Plane(w, h, FloatArray(w * h) { ((pixels[it] shr 8) and 0xFF) / 255f }),
            Plane(w, h, FloatArray(w * h) { (pixels[it] and 0xFF) / 255f }),
        )
        val local = face.translated(-left.toFloat(), -top.toFloat())
        val result = retouchCrop(image, local, settings)
        if (!result.applied) return result
        for (i in pixels.indices) {
            val r = (image.r.values[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
            val g = (image.g.values[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
            val bl = (image.b.values[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
            pixels[i] = (pixels[i] and ALPHA_MASK) or (r shl 16) or (g shl 8) or bl
        }
        bitmap.setPixels(pixels, 0, w, left, top, w, h)
        return result
    }

    /**
     * The colour tools on a crop reduced to a [ProxyRender.WORK_FACE_PX] face (their change is added
     * back at full resolution, so pores stay the photo's own), then the shape warps at full size.
     * A warp that does not fit in memory is skipped and said so; the colour retouch is kept.
     */
    private fun retouchCrop(image: RgbImage, face: FaceLandmarks, settings: RetouchSettings): RetouchResult {
        val started = android.os.SystemClock.elapsedRealtime()
        val contours = face.contours?.takeIf { it.isComplete }
        val faceWidth = contours?.faceWidth ?: face.bounds.width
        val factor = ProxyRender.factorFor(faceWidth)
        val colour = ProxyRender.run(image, factor) { small ->
            RetouchEngine.retouch(small, if (factor > 1) face.scaled(1f / factor) else face, settings, shape = false)
        }
        if (!colour.applied || contours == null) return colour.also { logTime(started, factor, image) }
        val shaped = try {
            if (RetouchEngine.reshapeFace(image, contours, settings)) listOf("shape") else emptyList()
        } catch (e: OutOfMemoryError) {
            diagnostics.error(TAG, "Face shape skipped: not enough memory for a ${image.width}x${image.height} warp", e)
            listOf("shape skipped (not enough memory)")
        }
        logTime(started, factor, image)
        return colour.copy(steps = colour.steps + shaped)
    }

    private fun logTime(started: Long, factor: Int, image: RgbImage) {
        diagnostics.event(
            TAG,
            "Face retouched in ${android.os.SystemClock.elapsedRealtime() - started} ms (crop ${image.width}x${image.height}, tools at 1/$factor)",
        )
    }

    private suspend fun detect(bitmap: Bitmap): List<Face> = suspendCancellableCoroutine { cont ->
        detector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { faces -> cont.resume(faces) }
            .addOnFailureListener { e -> cont.resumeWithException(e) }
    }

    private fun toLandmarks(face: Face, toPhoto: Matrix): FaceLandmarks {
        val box = RectF(face.boundingBox).also { toPhoto.mapRect(it) }
        fun points(type: Int): List<Pt> = face.getContour(type)?.points.orEmpty().map { p ->
            val array = floatArrayOf(p.x, p.y)
            toPhoto.mapPoints(array)
            Pt(array[0], array[1])
        }
        val contours = FaceContours(
            oval = points(FaceContour.FACE),
            leftEye = points(FaceContour.LEFT_EYE),
            rightEye = points(FaceContour.RIGHT_EYE),
            leftBrowTop = points(FaceContour.LEFT_EYEBROW_TOP),
            leftBrowBottom = points(FaceContour.LEFT_EYEBROW_BOTTOM),
            rightBrowTop = points(FaceContour.RIGHT_EYEBROW_TOP),
            rightBrowBottom = points(FaceContour.RIGHT_EYEBROW_BOTTOM),
            upperLipTop = points(FaceContour.UPPER_LIP_TOP),
            upperLipBottom = points(FaceContour.UPPER_LIP_BOTTOM),
            lowerLipTop = points(FaceContour.LOWER_LIP_TOP),
            lowerLipBottom = points(FaceContour.LOWER_LIP_BOTTOM),
            noseBridge = points(FaceContour.NOSE_BRIDGE),
            noseBottom = points(FaceContour.NOSE_BOTTOM),
        )
        return FaceLandmarks(Box(box.left, box.top, box.right, box.bottom), contours.takeIf { it.isComplete })
    }

    private companion object {
        const val TAG = "Retouch"
        const val MIN_FACE_FRACTION = 0.05f
        const val MAX_FACES = 6
        const val CROP_MARGIN = 0.35f
        const val DETECT_LONG_SIDE = 1600f
        const val ALPHA_MASK = -0x1000000

        /** Scale to detection size, then the EXIF rotation/flip; translated so the result starts at 0,0. */
        fun uprightTransform(width: Int, height: Int, orientation: Int): Matrix {
            val scale = min(1f, DETECT_LONG_SIDE / max(width, height))
            val m = Matrix().apply { setScale(scale, scale) }
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(-90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                else -> Unit
            }
            val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat()).also { m.mapRect(it) }
            m.postTranslate(-bounds.left, -bounds.top)
            return m
        }
    }
}
