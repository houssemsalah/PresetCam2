package com.presetcam.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.motion.BestMoment
import com.presetcam.domain.motion.ClipWindow
import com.presetcam.domain.motion.EncodedSample
import com.presetcam.domain.motion.FaceScore
import com.presetcam.domain.motion.MotionClip
import com.presetcam.domain.motion.MotionPhotoWriter
import com.presetcam.domain.motion.Moment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.coroutines.resume

/** What [MotionPhotoRecorder.attach] did to a photo. */
data class MotionResult(val embedded: Boolean, val bestMoment: Uri? = null)

/**
 * Motion photos: while it is on, viewfinder frames are encoded to H.264 all the time and the last
 * few seconds are kept ([MotionClip]). At the shutter the time is marked; once the photo is saved
 * and 1.5 s more have been recorded, the 1.5 s before and after are cut out on key frames, put in
 * an MP4 and appended to the photo in the Google Motion Photo format ([MotionPhotoWriter]).
 *
 * The same clip gives "best moment": when someone in the photo blinked, the frames around the
 * shutter are checked for one where everyone's eyes are open, and that one is saved beside it.
 */
class MotionPhotoRecorder(
    private val context: Context,
    private val hub: FrameHub,
    private val diagnostics: DiagnosticsLog,
) {
    private val clip = MotionClip(KEEP_US)
    private val lock = Any()
    private var codec: MediaCodec? = null
    private var outputFormat: MediaFormat? = null
    private var width = 0
    private var height = 0
    private var rotation = 0
    private var active = false
    private val info = MediaCodec.BufferInfo()

    /** When the encoder (and so the kept clip) last started, elapsed realtime ms. */
    @Volatile private var encoderStartedAt: Long = 0L

    /** Smallest arrival-minus-timestamp seen lately: maps the app clock onto frame timestamps. */
    private var minOffsetNs = Long.MAX_VALUE
    private var offsetSamples = 0

    private val sink = FrameSink { image -> encode(image) }

    /** Turns recording on while motion photos are on and the frame tap is bound. */
    fun setActive(on: Boolean) {
        if (on == active) return
        active = on
        if (on) {
            hub.add(sink)
        } else {
            hub.remove(sink)
            hub.executor.execute { release() }
        }
    }

    /**
     * Marks the shutter press. Returns the moment in frame time (µs), or null when no clip is
     * being recorded, in which case the photo stays a plain photo.
     */
    fun markShutter(): Long? {
        if (!active) return null
        synchronized(lock) {
            if (clip.size == 0 || minOffsetNs == Long.MAX_VALUE) return null
            val now = SystemClock.elapsedRealtimeNanos()
            // Same clock (timestamps from elapsedRealtime) when the offset is just the delivery delay.
            val sensorNs = if (minOffsetNs in 0..SAME_CLOCK_NS) now else now - minOffsetNs + TYPICAL_DELAY_NS
            return sensorNs / 1_000
        }
    }

    /**
     * Waits for the 1.5 s after [shutterUs], then turns the JPEG among [uris] into a motion photo.
     * Never throws for a recording problem: the photo is already saved and stays as it is.
     */
    suspend fun attach(shutterUs: Long, uris: List<Uri>, bestMoment: Boolean): MotionResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val jpegUri = uris.lastOrNull { resolver.getType(it) == "image/jpeg" } ?: return@withContext MotionResult(false)
        val waited = SystemClock.elapsedRealtime()
        while ((synchronized(lock) { clip.latestUs } ?: 0L) < shutterUs + AFTER_US && SystemClock.elapsedRealtime() - waited < WAIT_MS) delay(POLL_MS)
        val (cut, format) = synchronized(lock) { clip.cut(shutterUs, BEFORE_US, AFTER_US) to outputFormat }
        val count = cut?.samples?.size ?: 0
        if (cut == null || count < MIN_SAMPLES || format == null) {
            diagnostics.warn(TAG, "Too little video around the shutter ($count samples); saved as a plain photo")
            return@withContext MotionResult(false)
        }
        val samples = cut.samples
        val temp = File(context.cacheDir, "motion_${System.nanoTime()}.mp4")
        try {
            val firstUs = cut.firstUs
            // How much video really precedes the shutter (ST32 found none): logged with its likely cause.
            val preRollMs = cut.preRollUs / 1000
            val encoderAgeMs = SystemClock.elapsedRealtime() - encoderStartedAt
            if (ClipWindow.shortPreRoll(cut.preRollUs, BEFORE_US)) {
                diagnostics.warn(
                    TAG,
                    "Motion photo pre-roll only $preRollMs ms of ${BEFORE_US / 1000} ms: " +
                        if (encoderAgeMs < (BEFORE_US + AFTER_US) / 1000 + WAIT_MS) {
                            "the clip had started only ${encoderAgeMs} ms before (motion photos just turned on or the camera rebound)"
                        } else {
                            "the shutter time ${shutterUs / 1000} ms maps before the kept video (clock offset ${minOffsetNs / 1_000_000} ms)"
                        },
                )
            }
            mux(temp, format, samples, firstUs)
            val video = temp.readBytes()
            val photo = resolver.openInputStream(jpegUri)?.use { it.readBytes() } ?: throw IOException("Photo unreadable")
            val presentationUs = cut.presentationUs
            val motion = MotionPhotoWriter.write(photo, video, presentationUs)
            if (!com.presetcam.processing.SafeRewrite.write(context, jpegUri, motion)) throw IOException("Photo not writable")
            diagnostics.event(
                TAG,
                "Motion photo: ${samples.size} frames, ${video.size / 1024} KB video, still at ${presentationUs / 1000} ms " +
                    "(pre-roll $preRollMs ms, clip ${cut.lengthUs / 1000} ms)",
            )
            val best = if (bestMoment) pickBestMoment(photo, temp, presentationUs, jpegUri) else null
            MotionResult(true, best)
        } catch (e: IOException) {
            diagnostics.error(TAG, "Motion photo failed; kept the plain photo", e)
            MotionResult(false)
        } catch (e: IllegalArgumentException) {
            diagnostics.error(TAG, "Motion photo failed; kept the plain photo", e)
            MotionResult(false)
        } catch (e: IllegalStateException) {
            diagnostics.error(TAG, "Motion photo muxing failed; kept the plain photo", e)
            MotionResult(false)
        } finally {
            temp.delete()
        }
    }

    private fun encode(image: ImageProxy) {
        synchronized(lock) {
            if (!active) return
            val arrival = SystemClock.elapsedRealtimeNanos()
            val offset = arrival - image.imageInfo.timestamp
            // Let the minimum drift upwards slowly so a clock change is picked up.
            minOffsetNs = if (offsetSamples++ % OFFSET_RESET_FRAMES == 0) offset else minOf(minOffsetNs, offset)
            if (codec == null || image.width != width || image.height != height) {
                release()
                configure(image.width, image.height, image.imageInfo.rotationDegrees)
            } else if (image.imageInfo.rotationDegrees != rotation) {
                // Turning the phone changes only the clip's orientation tag, not its frames: keep the
                // encoder and the last seconds of video (restarting here threw the pre-roll away, ST32).
                rotation = image.imageInfo.rotationDegrees
            }
            val c = codec ?: return
            try {
                val index = c.dequeueInputBuffer(0)
                if (index >= 0) {
                    val target = c.getInputImage(index)
                    if (target != null) {
                        copy(image, target)
                        c.queueInputBuffer(index, 0, width * height * 3 / 2, image.imageInfo.timestamp / 1_000, 0)
                    } else {
                        c.queueInputBuffer(index, 0, 0, image.imageInfo.timestamp / 1_000, 0)
                    }
                }
                drain(c)
            } catch (e: IllegalStateException) {
                diagnostics.error(TAG, "Motion encoder failed; restarting it", e)
                release()
            }
        }
    }

    private fun configure(w: Int, h: Int, rot: Int) {
        width = w
        height = h
        rotation = rot
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, KEY_FRAME_SECONDS)
        }
        try {
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also {
                it.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                it.start()
            }
            clip.clear()
            outputFormat = null
            encoderStartedAt = SystemClock.elapsedRealtime()
            diagnostics.event(TAG, "Motion encoder ${w}x$h rotation $rot")
        } catch (e: IOException) {
            diagnostics.error(TAG, "No H.264 encoder for motion photos", e)
            codec = null
        } catch (e: IllegalStateException) {
            diagnostics.error(TAG, "H.264 encoder refused ${w}x$h", e)
            codec = null
        } catch (e: IllegalArgumentException) {
            diagnostics.error(TAG, "H.264 encoder refused ${w}x$h", e)
            codec = null
        }
    }

    private fun drain(c: MediaCodec) {
        while (true) {
            val index = c.dequeueOutputBuffer(info, 0)
            when {
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = c.outputFormat
                index < 0 -> return
                else -> {
                    val buffer = c.getOutputBuffer(index)
                    if (buffer != null && info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        val data = ByteArray(info.size)
                        buffer.position(info.offset)
                        buffer.get(data)
                        clip.add(EncodedSample(data, info.presentationTimeUs, info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0))
                    }
                    c.releaseOutputBuffer(index, false)
                }
            }
        }
    }

    private fun release() {
        synchronized(lock) {
            codec?.let {
                try {
                    it.stop()
                } catch (e: IllegalStateException) {
                    diagnostics.event(TAG, "Encoder stop", e)
                }
                it.release()
            }
            codec = null
            clip.clear()
            outputFormat = null
        }
    }

    private fun mux(file: File, format: MediaFormat, samples: List<EncodedSample>, firstUs: Long) {
        val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            muxer.setOrientationHint(rotation)
            val track = muxer.addTrack(format)
            muxer.start()
            val bufferInfo = MediaCodec.BufferInfo()
            for (s in samples) {
                bufferInfo.set(0, s.data.size, s.ptsUs - firstUs, if (s.keyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                muxer.writeSampleData(track, ByteBuffer.wrap(s.data), bufferInfo)
            }
            muxer.stop()
        } finally {
            muxer.release()
        }
    }

    /** Copies a YUV_420_888 frame into the encoder's input image, plane by plane, whatever the strides. */
    private fun copy(src: ImageProxy, dst: Image) {
        for (p in 0 until 3) {
            val s = src.planes[p]
            val d = dst.planes[p]
            val w = if (p == 0) src.width else src.width / 2
            val h = if (p == 0) src.height else src.height / 2
            val sb = s.buffer
            val db = d.buffer
            val row = ByteArray(s.rowStride)
            for (r in 0 until h) {
                val start = r * s.rowStride
                val len = minOf(s.rowStride, sb.capacity() - start)
                if (len <= 0) break
                sb.position(start)
                sb.get(row, 0, len)
                val base = r * d.rowStride
                if (s.pixelStride == 1 && d.pixelStride == 1) {
                    db.position(base)
                    db.put(row, 0, w)
                } else {
                    // Interleaved chroma shares memory with the other plane: write only this plane's bytes.
                    for (x in 0 until w) {
                        val si = x * s.pixelStride
                        if (si < len) db.put(base + x * d.pixelStride, row[si])
                    }
                }
            }
            sb.rewind()
        }
    }

    // ---- Best moment -------------------------------------------------------------------------

    private val faces: FaceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(MIN_FACE)
                .build(),
        )
    }

    private suspend fun detect(bitmap: Bitmap): List<FaceScore> {
        val found: List<Face> = suspendCancellableCoroutine { cont ->
            faces.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(emptyList()) }
        }
        val area = bitmap.width.toFloat() * bitmap.height
        return found.map { f ->
            FaceScore(f.leftEyeOpenProbability, f.rightEyeOpenProbability, f.smilingProbability, f.boundingBox.width() * f.boundingBox.height() / area)
        }
    }

    private suspend fun pickBestMoment(photo: ByteArray, video: File, stillUs: Long, original: Uri): Uri? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(photo, 0, photo.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= DETECT_SIDE) sample *= 2
        val small = BitmapFactory.decodeByteArray(photo, 0, photo.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val photoFaces = try {
            detect(uprightPhoto(small, photo))
        } finally {
            small.recycle()
        }
        val still = Moment(stillUs, photoFaces)
        if (!BestMoment.hasBlink(still)) return null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.absolutePath)
            val rotationDeg = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val frames = HashMap<Long, Bitmap>()
            val moments = ArrayList<Moment>()
            var t = (stillUs - BEFORE_US + CANDIDATE_STEP_US).coerceAtLeast(0L)
            while (t <= stillUs + AFTER_US - CANDIDATE_STEP_US) {
                val frame = retriever.getFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST)
                if (frame != null) {
                    val upright = upright(frame, rotationDeg, portrait = bounds.outHeight > bounds.outWidth || rotationDeg % 180 != 0)
                    frames[t] = upright
                    moments += Moment(t, detect(upright))
                }
                t += CANDIDATE_STEP_US
            }
            val pick = BestMoment.pick(still, moments)
            val uri = pick?.let { frames[it.timeUs] }?.let { saveBest(it, original) }
            frames.values.forEach { it.recycle() }
            return uri
        } catch (e: RuntimeException) {
            diagnostics.error(TAG, "Best moment check failed", e)
            return null
        } finally {
            retriever.release()
        }
    }

    /** The photo as seen (EXIF orientation applied), for face detection. */
    private fun uprightPhoto(bitmap: Bitmap, jpeg: ByteArray): Bitmap {
        val exif = androidx.exifinterface.media.ExifInterface(jpeg.inputStream())
        val degrees = exif.rotationDegrees
        return if (degrees == 0) bitmap else rotate(bitmap, degrees)
    }

    private fun upright(frame: Bitmap, rotationDeg: Int, portrait: Boolean): Bitmap {
        // Some decoders apply the track rotation, some don't: rotate only if the frame is not upright yet.
        val framePortrait = frame.height > frame.width
        return if (rotationDeg != 0 && framePortrait != portrait) rotate(frame, rotationDeg) else frame
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        if (out !== bitmap) bitmap.recycle()
        return out
    }

    private fun saveBest(bitmap: Bitmap, original: Uri): Uri? {
        val resolver = context.contentResolver
        val baseName = resolver.query(original, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.substringBeforeLast('.') else null
        } ?: "IMG_${System.currentTimeMillis()}"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${baseName}_BEST.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, BEST_QUALITY, it) } ?: throw IOException("No output")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            uri
        } catch (e: IOException) {
            diagnostics.error(TAG, "Saving the best moment failed", e)
            resolver.delete(uri, null, null)
            null
        }
    }

    companion object {
        private const val TAG = "MotionPhoto"
        const val BEFORE_US = 1_500_000L
        const val AFTER_US = 1_500_000L
        /** Enough for 1.5 s before the shutter plus one group of pictures, plus the photo's own delay. */
        private const val KEEP_US = 3_500_000L
        private const val WAIT_MS = 3_000L
        private const val POLL_MS = 50L
        private const val MIN_SAMPLES = 15
        private const val BIT_RATE = 12_000_000
        private const val FRAME_RATE = 30
        private const val KEY_FRAME_SECONDS = 1
        private const val SAME_CLOCK_NS = 200_000_000L
        private const val TYPICAL_DELAY_NS = 40_000_000L
        private const val OFFSET_RESET_FRAMES = 300
        private const val DETECT_SIDE = 1440
        private const val CANDIDATE_STEP_US = 150_000L
        private const val MIN_FACE = 0.08f
        private const val BEST_QUALITY = 95
    }
}
