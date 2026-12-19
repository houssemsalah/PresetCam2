package com.presetcam.processing

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.Pt
import java.io.Closeable
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.suspendCancellableCoroutine

/** Finds faces and their outlines in an upright bitmap with ML Kit's bundled on-device model. */
class FaceFinder : Closeable {
    private val detector: FaceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setMinFaceSize(MIN_FACE_FRACTION)
            .build(),
    )

    /** Faces in [bitmap] pixels, largest first. */
    suspend fun find(bitmap: Bitmap): List<FaceLandmarks> {
        val scale = min(1f, DETECT_LONG_SIDE / max(bitmap.width, bitmap.height))
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, max(1, (bitmap.width * scale).toInt()), max(1, (bitmap.height * scale).toInt()), true)
        } else {
            bitmap
        }
        val faces = try {
            detect(small)
        } finally {
            if (small !== bitmap) small.recycle()
        }
        val inv = 1f / scale
        val found = faces.map { toLandmarks(it, inv) }.sortedByDescending { it.bounds.width * it.bounds.height }.take(MAX_FACES)
        // ML Kit draws outlines for only the most prominent face in a photo, so in a group photo
        // the other faces had no eyes, mouth or jaw line and the outline tools did nothing to
        // them. Each such face is looked at again on its own, cropped and enlarged.
        return found.map { face -> if (face.contours != null) face else outlineAlone(bitmap, face) ?: face }
    }

    /** Detects [face] again in a crop around it, sized so the face is about [OUTLINE_FACE_PX] wide. */
    private suspend fun outlineAlone(bitmap: Bitmap, face: FaceLandmarks): FaceLandmarks? {
        val b = face.bounds
        val side = max(b.width, b.height) * CROP_MARGIN
        val left = (b.center.x - side / 2f).toInt().coerceIn(0, bitmap.width - 1)
        val top = (b.center.y - side / 2f).toInt().coerceIn(0, bitmap.height - 1)
        val right = (b.center.x + side / 2f).toInt().coerceIn(left + 1, bitmap.width)
        val bottom = (b.center.y + side / 2f).toInt().coerceIn(top + 1, bitmap.height)
        val zoom = (OUTLINE_FACE_PX / b.width).coerceIn(0.25f, 4f)
        val w = max(1, ((right - left) * zoom).toInt())
        val h = max(1, ((bottom - top) * zoom).toInt())
        val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
        val sized = if (w != crop.width || h != crop.height) Bitmap.createScaledBitmap(crop, w, h, true) else crop
        val again = try {
            detect(sized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        } finally {
            if (sized !== crop) sized.recycle()
            if (crop !== bitmap) crop.recycle()
        }
        val inv = 1f / zoom
        val centre = Pt(w / 2f, h / 2f)
        val best = again.minByOrNull { f ->
            val c = f.boundingBox
            val dx = c.exactCenterX() - centre.x
            val dy = c.exactCenterY() - centre.y
            dx * dx + dy * dy
        } ?: return null
        val local = toLandmarks(best, inv)
        val contours = local.contours ?: return null
        // The face found again must be the same face: its centre within a third of a face width.
        val dx = local.bounds.center.x + left - b.center.x
        val dy = local.bounds.center.y + top - b.center.y
        if (dx * dx + dy * dy > (b.width / 3f) * (b.width / 3f)) return null
        return FaceLandmarks(b, FaceLandmarks(local.bounds, contours).translated(left.toFloat(), top.toFloat()).contours)
    }

    override fun close() = detector.close()

    private suspend fun detect(bitmap: Bitmap): List<Face> = suspendCancellableCoroutine { cont ->
        detector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    private fun toLandmarks(face: Face, k: Float): FaceLandmarks {
        val b = face.boundingBox
        fun points(type: Int): List<Pt> = face.getContour(type)?.points.orEmpty().map { Pt(it.x * k, it.y * k) }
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
        return FaceLandmarks(Box(b.left * k, b.top * k, b.right * k, b.bottom * k), contours.takeIf { it.isComplete })
    }

    companion object {
        private const val MIN_FACE_FRACTION = 0.05f
        private const val MAX_FACES = 6
        private const val DETECT_LONG_SIDE = 1600f
        private const val CROP_MARGIN = 1.8f
        private const val OUTLINE_FACE_PX = 480f

        /** [face] with every coordinate multiplied by [k], for a photo that was resized. */
        fun scaled(face: FaceLandmarks, k: Float): FaceLandmarks {
            fun s(list: List<Pt>) = list.map { Pt(it.x * k, it.y * k) }
            val b = face.bounds
            val c = face.contours
            return FaceLandmarks(
                Box(b.left * k, b.top * k, b.right * k, b.bottom * k),
                c?.let {
                    FaceContours(
                        s(it.oval), s(it.leftEye), s(it.rightEye), s(it.leftBrowTop), s(it.leftBrowBottom), s(it.rightBrowTop),
                        s(it.rightBrowBottom), s(it.upperLipTop), s(it.upperLipBottom), s(it.lowerLipTop), s(it.lowerLipBottom),
                        noseBridge = s(it.noseBridge), noseBottom = s(it.noseBottom),
                    )
                },
            )
        }
    }
}
