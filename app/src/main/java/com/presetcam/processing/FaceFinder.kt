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
        return faces.map { toLandmarks(it, inv) }.sortedByDescending { it.bounds.width * it.bounds.height }.take(MAX_FACES)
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
        )
        return FaceLandmarks(Box(b.left * k, b.top * k, b.right * k, b.bottom * k), contours.takeIf { it.isComplete })
    }

    companion object {
        private const val MIN_FACE_FRACTION = 0.05f
        private const val MAX_FACES = 6
        private const val DETECT_LONG_SIDE = 1600f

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
                    )
                },
            )
        }
    }
}
