package com.presetcam.processing

import android.opengl.GLES20
import android.opengl.GLES30
import android.os.SystemClock
import com.presetcam.domain.GradeParams
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Makes [frames]' copies on the GPU filter's GL thread (see [ViewfinderFrames]).
 *
 * At most every [EVERY_MS], while a copy is wanted, the camera frame is drawn small into an
 * offscreen texture exactly as the viewfinder draws it (same transform, same look and face tools,
 * no grain and no peaking, which would only be noise to the readers). With OpenGL ES 3 the pixels
 * are read into a pixel-pack buffer, which returns at once, and collected on the next copy, a frame
 * later, when the GPU has long finished: the GL thread never waits for the GPU. On ES 2 the read is
 * direct; the copy is small (about 0.2 MP), so that wait is short.
 *
 * Not thread-safe: call only on the GL thread, with the filter's context current.
 */
internal class ViewfinderAnalysis(private val frames: ViewfinderFrames, private val es3: Boolean) {
    private var framebuffer: Int = 0
    private var colour: Int = 0
    private var width: Int = 0
    private var height: Int = 0
    private var packBuffer: Int = 0
    private var direct: ByteBuffer? = null
    private var lastDraw: Long = Long.MIN_VALUE / 2

    /** A read-back issued and not collected yet: its size and when its frame was drawn. */
    private var pendingWidth: Int = 0
    private var pendingHeight: Int = 0
    private var pendingAt: Long = 0L
    private var pending: Boolean = false

    private var sourceGrade: GradeParams? = null
    private var analysisGrade: GradeParams = GradeParams.IDENTITY
    private var totalMs: Double = 0.0
    private var draws: Int = 0

    init {
        frames.asyncReadback = es3
    }

    /**
     * Call once per camera frame, before the viewfinder itself is drawn, with the viewfinder output's
     * [matrix]. Leaves the window's framebuffer bound.
     */
    fun frame(gl: FilterProgram, texture: Int, matrix: FloatArray, grade: GradeParams, face: LiveFace?) {
        val now = SystemClock.uptimeMillis()
        val size = frames.wantedSize(now)
        if (size == null) {
            // Nobody reads: collect what is in flight so nothing is left mapped, and draw nothing.
            if (pending) collect()
            return
        }
        if (now - lastDraw < EVERY_MS) return
        lastDraw = now
        val started = System.nanoTime()
        if (pending) collect()
        val (w, h) = size
        if (!ensureTarget(w, h)) return
        if (grade !== sourceGrade) {
            sourceGrade = grade
            analysisGrade = grade.copy(grain = 0f)
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        gl.draw(texture, matrix, analysisGrade, 0f, w, h, peaking = false, face = face)
        if (es3) {
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, packBuffer)
            GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
            GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, 0)
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
            pending = true
            pendingWidth = w
            pendingHeight = h
            pendingAt = now
        } else {
            val buffer = direct
            if (buffer != null) {
                buffer.rewind()
                GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
                publish(buffer, w, h, now)
            }
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        note((System.nanoTime() - started) / NANOS_PER_MS, w, h)
    }

    /** Forgets the stream's copies (a new camera stream starts). */
    fun reset() {
        if (pending) collect()
        frames.clear()
    }

    fun release() {
        if (pending) collect()
        if (framebuffer != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
        if (colour != 0) GLES20.glDeleteTextures(1, intArrayOf(colour), 0)
        if (packBuffer != 0) GLES30.glDeleteBuffers(1, intArrayOf(packBuffer), 0)
        framebuffer = 0
        colour = 0
        packBuffer = 0
        frames.clear()
    }

    /** Maps the read-back issued one copy ago (long done on the GPU by now) and publishes it. */
    private fun collect() {
        pending = false
        val bytes = pendingWidth * pendingHeight * BYTES_PER_PIXEL
        GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, packBuffer)
        val mapped = GLES30.glMapBufferRange(GLES30.GL_PIXEL_PACK_BUFFER, 0, bytes, GLES30.GL_MAP_READ_BIT) as? ByteBuffer
        if (mapped != null) {
            mapped.order(ByteOrder.nativeOrder())
            publish(mapped, pendingWidth, pendingHeight, pendingAt)
            GLES30.glUnmapBuffer(GLES30.GL_PIXEL_PACK_BUFFER)
        }
        GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
    }

    private fun publish(pixels: ByteBuffer, w: Int, h: Int, at: Long) {
        val bitmap = frames.claim(w, h) ?: return
        pixels.rewind()
        if (pixels.remaining() < bitmap.byteCount) {
            frames.abandon(bitmap)
            return
        }
        bitmap.copyPixelsFromBuffer(pixels)
        frames.publish(bitmap, at)
        frames.made += 1
    }

    private fun note(ms: Double, w: Int, h: Int) {
        draws += 1
        totalMs += ms
        frames.meanMs = (totalMs / draws).toFloat()
        if (ms > frames.worstMs) frames.worstMs = ms.toFloat()
        frames.lastWidth = w
        frames.lastHeight = h
    }

    private fun ensureTarget(w: Int, h: Int): Boolean {
        if (framebuffer != 0 && w == width && h == height) return true
        if (pending) collect()
        if (framebuffer != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
        if (colour != 0) GLES20.glDeleteTextures(1, intArrayOf(colour), 0)
        framebuffer = 0
        colour = 0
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
        val bytes = w * h * BYTES_PER_PIXEL
        if (es3) {
            if (packBuffer == 0) {
                GLES30.glGenBuffers(1, ids, 0)
                packBuffer = ids[0]
            }
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, packBuffer)
            GLES30.glBufferData(GLES30.GL_PIXEL_PACK_BUFFER, bytes, null, GLES30.GL_STREAM_READ)
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
        } else {
            direct = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
        }
        width = w
        height = h
        return true
    }

    private companion object {
        /** About 30 copies a second at most: tracking follows at the preview's pace, the rest read far less often. */
        const val EVERY_MS = 30L
        const val BYTES_PER_PIXEL = 4
        const val NANOS_PER_MS = 1_000_000.0
    }
}
