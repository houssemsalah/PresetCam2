package com.presetcam.camera

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.presetcam.domain.scene.Subject
import com.presetcam.domain.scene.TrackBox
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Finds the objects in a viewfinder frame with ML Kit's object detector (its model ships inside
 * the app; nothing is downloaded) in stream mode, which keeps an id on each object from frame
 * to frame. Tap-to-track uses it to fit the box to the whole subject and to put a drifting or
 * lost track back on it; the fast template tracker still moves the box between detections.
 */
class SubjectFinder {
    private val detector: ObjectDetector by lazy {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .enableMultipleObjects()
                .build(),
        )
    }

    /** The objects in [frame]; [frame] stays the caller's (not recycled here). Empty on any failure. */
    suspend fun find(frame: Bitmap): List<Subject> {
        if (frame.isRecycled || frame.width <= 0 || frame.height <= 0) return emptyList()
        // Making the client and process() read ML Kit's files: keep both off the main thread.
        val client = withContext(Dispatchers.Default) { detector }
        val w = frame.width.toFloat()
        val h = frame.height.toFloat()
        return withContext(Dispatchers.Default) {
            // Not cancellable on purpose: the caller recycles [frame] once this returns, so it has to
            // wait until ML Kit is done reading it.
            suspendCoroutine { cont ->
                client.process(InputImage.fromBitmap(frame, 0))
                    .addOnSuccessListener { found ->
                        val subjects = found.map { o ->
                            val r = o.boundingBox
                            Subject(TrackBox(r.exactCenterX() / w, r.exactCenterY() / h, r.width() / w, r.height() / h), o.trackingId)
                        }
                        cont.resume(subjects)
                    }
                    .addOnFailureListener { cont.resume(emptyList()) }
            }
        }
    }
}
