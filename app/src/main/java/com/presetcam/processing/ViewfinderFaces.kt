package com.presetcam.processing

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.opengl.GLES20
import android.os.Handler
import android.os.SystemClock
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.presetcam.domain.GradeParams
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceAxes
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.FaceSteadier
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.SkinField
import com.presetcam.domain.retouch.SkinFieldSmoother
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.roundToInt

private const val LOG_TAG = "ViewfinderFaces"

/**
 * Finds the face in the viewfinder for the live Portrait tools. As often as the detector keeps up (20 to 30 times a second) the camera
 * frame is drawn small into an offscreen texture exactly as the viewfinder shows it, read back,
 * and handed to ML Kit's fast face detector; the eyes and mouth come back in the viewfinder's
 * own space, so the shader can place its effects without knowing how the phone is held.
 *
 * The picture in the camera's buffer may be turned (the phone's screen turns it back), so the
 * detector tries the four turns and keeps the one that finds a face. Between detections the
 * points glide toward the newest ones, and a lost face fades out instead of jumping off.
 *
 * While Tone is on, the detector also traces the face's outline, and every [SKIN_EVERY_MS] the
 * frame it read goes with that outline to a background thread that measures Tone's skin field
 * with the saved photo's own code ([SkinField]); the shader reads it at each pixel's place in the
 * face, so the preview's Tone is the saved photo's (T4).
 *
 * Everything but the detection and the skin field runs on the GL thread that owns [handler].
 */
internal class ViewfinderFaces(private val handler: Handler) {
    private val detector: FaceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setMinFaceSize(MIN_FACE)
            .build(),
    )
    private var framebuffer: Int = 0
    private var colour: Int = 0
    private var bufferWidth: Int = 0
    private var bufferHeight: Int = 0
    private var pixels: ByteBuffer? = null
    private var busy: Boolean = false
    private var lastSample: Long = 0L
    private var lastSeen: Long = 0L
    private var turn: Int = 0
    private var misses: Int = 0
    private var target: Points? = null
    private var shown: Points? = null
    /** How fast the face moves (output units per millisecond), from the steadied detections. */
    private var velocity: Points? = null
    /** Smooths the detector's pixel-or-two noise away (R 1.23.25: the Under-eye area wobbled). */
    private val steadier = FaceSteadier()
    /** When the frame behind [target] was read: the points describe that moment, not now. */
    private var targetAt: Long = 0L
    private var closed: Boolean = false

    /** Traces the outline too, for Tone's skin field; used only while Tone is on. */
    /** The detector with the face's outline, made the first time Tone is on (it costs more per frame). */
    private val outlineLazy: Lazy<FaceDetector> = lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .setMinFaceSize(MIN_FACE)
                .build(),
        )
    }
    private val outlineDetector: FaceDetector by outlineLazy
    private val skinWorker: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "skin-field").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }
    /** Smooths the skin field over time; touched only on [skinWorker]. */
    private val skinSmoother = SkinFieldSmoother()
    /** The skin field shown now, and when it was measured (GL thread). */
    private var skin: LiveSkin? = null
    private var skinAt: Long = 0L
    private var skinBusy: Boolean = false
    private var lastSkinStart: Long = 0L
    /** Bumped when the face or the setting changes, so a measurement of the old one is dropped. */
    private var skinGeneration: Int = 0
    private var skinTone: Float = 0f

    /** Points in output space (x times aspect, y up), as the shader reads them. */
    private data class Points(val eyeL: Pt, val eyeR: Pt, val mouth: Pt) {
        fun toward(o: Points, k: Float): Points = Points(mix(eyeL, o.eyeL, k), mix(eyeR, o.eyeR, k), mix(mouth, o.mouth, k))
        fun ahead(v: Points, ms: Float): Points = Points(eyeL + v.eyeL * ms, eyeR + v.eyeR * ms, mouth + v.mouth * ms)
        fun toArray(): FloatArray = floatArrayOf(eyeL.x, eyeL.y, eyeR.x, eyeR.y, mouth.x, mouth.y)
        private fun mix(a: Pt, b: Pt, k: Float): Pt = Pt(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k)
    }

    /**
     * The face to draw this frame, or null. Call once per frame on the GL thread with the
     * viewfinder's [matrix] and size; samples a new frame for detection when one is due.
     */
    fun frame(gl: FilterProgram, texture: Int, matrix: FloatArray, width: Int, height: Int, tone: Float = 0f): LiveFace? {
        if (closed || width <= 0 || height <= 0) return null
        val now = SystemClock.uptimeMillis()
        if (tone <= 0f) {
            if (skin != null || skinTone > 0f) dropSkin()
        } else if (kotlin.math.abs(tone - skinTone) > SkinFieldSmoother.AMOUNT_STEP) {
            // The redness field depends on the setting: measure again as soon as the detector is free.
            lastSkinStart = 0L
        }
        skinTone = tone
        if (!busy && now - lastSample >= SAMPLE_EVERY_MS) {
            lastSample = now
            sample(gl, texture, matrix, width, height, tone)
        }
        // A skin field that stopped coming (the outline was lost) is dropped after a moment.
        if (now - skinAt > SKIN_HOLD_MS) skin = null
        val seen = target ?: return null
        // The detected points are where the face was when its frame was read (a detection takes
        // a few frames); carry them forward along the face's own motion so the effects stay on it
        // while you move, instead of trailing behind (R 1.23.14).
        val v = velocity
        val goal = if (v == null) seen else seen.ahead(v, (now - targetAt).coerceIn(0L, PREDICT_MAX_MS).toFloat())
        val current = shown?.toward(goal, GLIDE) ?: goal
        shown = current
        val sinceSeen = now - lastSeen
        val on = (1f - (sinceSeen - HOLD_MS).coerceAtLeast(0L) / FADE_MS.toFloat()).coerceIn(0f, 1f)
        if (on <= 0f) {
            target = null
            shown = null
            return null
        }
        return LiveFace(on, width.toFloat() / height, current.eyeL, current.eyeR, current.mouth, skin.takeIf { tone > 0f })
    }

    /** Forgets the skin field, and makes the background thread start its smoothing again. */
    private fun dropSkin() {
        skin = null
        skinGeneration++
        lastSkinStart = 0L
        if (!skinWorker.isShutdown) skinWorker.execute { skinSmoother.reset() }
    }

    /** Forget the face (the camera changed), so the next one does not glide in from the old place. */
    fun reset() {
        target = null
        shown = null
        velocity = null
        steadier.reset()
        misses = 0
        dropSkin()
    }

    fun release() {
        closed = true
        skinWorker.shutdownNow()
        skin = null
        if (outlineLazy.isInitialized()) outlineDetector.close()
        if (framebuffer != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
        if (colour != 0) GLES20.glDeleteTextures(1, intArrayOf(colour), 0)
        framebuffer = 0
        colour = 0
        detector.close()
    }

    private fun sample(gl: FilterProgram, texture: Int, matrix: FloatArray, width: Int, height: Int, tone: Float) {
        val scale = SAMPLE_SHORT_SIDE / minOf(width, height).toFloat()
        val w = max(1, (width * scale).roundToInt())
        val h = max(1, (height * scale).roundToInt())
        if (!ensureTarget(w, h)) return
        val buffer = pixels ?: return
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        gl.draw(texture, matrix, GradeParams.IDENTITY, 0f, w, h)
        buffer.rewind()
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        // Tone's skin field is measured on this same frame, so its pixels are kept when one is due.
        val now = SystemClock.uptimeMillis()
        val frame = if (tone > 0f && !skinBusy && now - lastSkinStart >= SKIN_EVERY_MS) {
            ByteArray(w * h * BYTES_PER_PIXEL).also {
                buffer.rewind()
                buffer.get(it)
            }
        } else {
            null
        }
        // Row 0 of the read is the bottom of the picture: bitmap (x, y) is output (x/w, y/h), y up.
        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        buffer.rewind()
        raw.copyPixelsFromBuffer(buffer)
        val tryTurn = if (misses == 0) turn else (turn + misses) % TURNS
        val toUpright = Matrix().apply {
            // Flip so the picture reads top-down, then try this quarter turn.
            postScale(1f, -1f)
            postRotate(tryTurn * QUARTER)
            val bounds = RectF(0f, 0f, w.toFloat(), h.toFloat())
            mapRect(bounds)
            postTranslate(-bounds.left, -bounds.top)
        }
        val upright = Bitmap.createBitmap(raw, 0, 0, w, h, toUpright, false)
        if (upright !== raw) raw.recycle()
        val back = Matrix().also { toUpright.invert(it) }
        busy = true
        val readAt = SystemClock.uptimeMillis()
        val skinJob = frame?.let { SkinJob(it, tone, skinGeneration) }
        val use = if (tone > 0f) outlineDetector else detector
        use.process(InputImage.fromBitmap(upright, 0))
            .addOnSuccessListener { faces -> handler.post { found(faces, back, w, h, tryTurn, readAt, skinJob) } }
            .addOnFailureListener { handler.post { found(emptyList(), back, w, h, tryTurn, readAt, null) } }
            .addOnCompleteListener { upright.recycle() }
    }

    /** A frame kept for Tone's skin field, the setting and the face it belongs to. */
    private class SkinJob(val rgba: ByteArray, val tone: Float, val generation: Int)

    private fun found(faces: List<Face>, back: Matrix, w: Int, h: Int, tried: Int, readAt: Long, skinJob: SkinJob?) {
        busy = false
        if (closed) return
        val face = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        val left = face?.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val right = face?.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val mouthL = face?.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthR = face?.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
        if (left == null || right == null || mouthL == null || mouthR == null) {
            // Try the next turn on the next sample until a face turns up, then stay on it.
            misses = (misses + 1) % TURNS
            return
        }
        turn = tried
        misses = 0
        val aspect = w.toFloat() / h
        fun out(x: Float, y: Float): Pt {
            val p = floatArrayOf(x, y)
            back.mapPoints(p)
            return Pt(p[0] / w * aspect, p[1] / h)
        }
        val raw = Points(out(left.x, left.y), out(right.x, right.y), out((mouthL.x + mouthR.x) / 2f, (mouthL.y + mouthR.y) / 2f))
        // A face far from the last one is a new face: start there instead of sliding across.
        val last = shown
        val newFace = last == null || distance(last.eyeL, raw.eyeL) > JUMP * distance(raw.eyeL, raw.eyeR)
        if (newFace) {
            steadier.reset()
            if (last != null) dropSkin()
        }
        // Each answer is a pixel or two off; the old speed from two raw answers, carried 160 ms
        // ahead, turned that into a visible wobble on a still face. Now the points are steadied
        // first and only a real movement is carried forward (R 1.23.25).
        val s = steadier.update(raw.toArray(), readAt)
        val next = Points(Pt(s[0], s[1]), Pt(s[2], s[3]), Pt(s[4], s[5]))
        if (newFace) shown = next
        val v = steadier.velocityPerMs()
        velocity = if (newFace) null else Points(Pt(v[0], v[1]), Pt(v[2], v[3]), Pt(v[4], v[5]))
        target = next
        targetAt = readAt
        lastSeen = SystemClock.uptimeMillis()
        if (skinJob != null && skinJob.generation == skinGeneration && face != null) measureSkin(face, back, w, h, next, readAt, skinJob)
    }

    /**
     * Measures Tone's skin field on [job]'s frame in the background. The outline comes from this
     * detection and the face's frame from the steadied points, both in the read-back frame's
     * pixels (row 0 at the bottom, as the output): a steadied point q is pixel q * h, and a pixel's
     * centre is half a pixel in from its corner, which the field's grid is sampled at.
     */
    private fun measureSkin(face: Face, back: Matrix, w: Int, h: Int, at: Points, readAt: Long, job: SkinJob) {
        val landmarks = outline(face, back) ?: return
        fun px(p: Pt) = Pt(p.x * h - HALF_PIXEL, p.y * h - HALF_PIXEL)
        val axes = FaceAxes.of(px(at.eyeL), px(at.eyeR), px(at.mouth)) ?: return
        skinBusy = true
        lastSkinStart = SystemClock.uptimeMillis()
        val generation = job.generation
        skinWorker.execute {
            val result = try {
                SkinField.measure(job.rgba, w, h, landmarks, axes, job.tone)?.let { measured ->
                    val field = skinSmoother.update(measured, readAt)
                    val bytes = field.pack()
                    LiveSkin(field, ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { position(0) })
                }
            } catch (e: RuntimeException) {
                // A frame the field can't be read from keeps the last field; the next frame tries again.
                Log.w(LOG_TAG, "Tone's skin field couldn't be measured on this frame", e)
                null
            }
            handler.post {
                skinBusy = false
                if (!closed && generation == skinGeneration && result != null) {
                    skin = result
                    skinAt = SystemClock.uptimeMillis()
                }
            }
        }
    }

    /** The detection's outline in the read-back frame's pixels, or null when the detector gave none. */
    private fun outline(face: Face, back: Matrix): FaceLandmarks? {
        fun points(type: Int): List<Pt> {
            val list = face.getContour(type)?.points.orEmpty()
            if (list.isEmpty()) return emptyList()
            val xy = FloatArray(list.size * 2)
            list.forEachIndexed { i, p ->
                xy[2 * i] = p.x
                xy[2 * i + 1] = p.y
            }
            back.mapPoints(xy)
            return List(list.size) { Pt(xy[2 * it], xy[2 * it + 1]) }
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
        if (!contours.isComplete) return null
        val oval = contours.oval
        return FaceLandmarks(Box(oval.minOf { it.x }, oval.minOf { it.y }, oval.maxOf { it.x }, oval.maxOf { it.y }), contours)
    }

    private fun distance(a: Pt, b: Pt): Float = (a - b).length()

    private fun ensureTarget(w: Int, h: Int): Boolean {
        if (framebuffer != 0 && w == bufferWidth && h == bufferHeight) return true
        if (framebuffer != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
        if (colour != 0) GLES20.glDeleteTextures(1, intArrayOf(colour), 0)
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        colour = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, colour)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glGenFramebuffers(1, ids, 0)
        framebuffer = ids[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, colour, 0)
        val complete = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (!complete) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
            GLES20.glDeleteTextures(1, intArrayOf(colour), 0)
            framebuffer = 0
            colour = 0
            return false
        }
        bufferWidth = w
        bufferHeight = h
        pixels = ByteBuffer.allocateDirect(w * h * BYTES_PER_PIXEL).order(ByteOrder.nativeOrder())
        return true
    }

    private companion object {
        /** Short side of the frame the detector sees: enough for a face across the room, fast to read back.
         * 384 (was 320) puts the eye points a fifth closer to where they really are (R 1.23.25). */
        const val SAMPLE_SHORT_SIDE = 384f
        /** The next frame goes to the detector as soon as the last answer is back (R 1.23.14: was 90 ms apart). */
        const val SAMPLE_EVERY_MS = 30L
        /** Share of the way to the newest points covered each frame. */
        const val GLIDE = 0.6f
        /** How far ahead the points are carried along the face's motion, at most (a detection's age). */
        const val PREDICT_MAX_MS = 100L
        /** A lost face keeps its effect this long (a blink, a turn of the head), then fades out. */
        const val HOLD_MS = 350L
        const val FADE_MS = 250L
        /** A move of more than this many eye distances is a different face. */
        const val JUMP = 1.5f
        const val MIN_FACE = 0.12f
        const val TURNS = 4
        const val QUARTER = 90f
        const val BYTES_PER_PIXEL = 4
        /** How often Tone's skin field is measured, at most (each takes about 100-300 ms on a phone's
         * background core; between measurements the field rides on the face's own frame). */
        const val SKIN_EVERY_MS = 120L
        /** A skin field this old with no new one (the outline was lost) is dropped. */
        const val SKIN_HOLD_MS = 700L
        const val HALF_PIXEL = 0.5f
    }
}
