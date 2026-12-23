package com.presetcam.processing

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.Closeable
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Where the faces in a viewfinder frame are, quickly and on the phone: boxes only, for the frame
 * drawn around them. [FaceFinder] is the thorough one that the retouch uses.
 */
class FaceSpotter : Closeable {
    private val detector: FaceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).setMinFaceSize(MIN_FACE).build(),
    )

    /** Face boxes as shares of [frame]'s size, largest first; none when detection fails. */
    suspend fun find(frame: Bitmap): List<Rect> {
        val width = frame.width.toFloat()
        val height = frame.height.toFloat()
        return detect(frame)
            .map { it.boundingBox }
            .sortedByDescending { it.width() * it.height() }
            .take(MAX_FACES)
            .map { Rect(it.left / width, it.top / height, it.right / width, it.bottom / height) }
    }

    override fun close() = detector.close()

    private suspend fun detect(frame: Bitmap): List<Face> = suspendCancellableCoroutine { cont ->
        detector.process(InputImage.fromBitmap(frame, 0))
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resume(emptyList()) }
    }

    private companion object {
        const val MIN_FACE = 0.12f
        const val MAX_FACES = 4
    }
}
