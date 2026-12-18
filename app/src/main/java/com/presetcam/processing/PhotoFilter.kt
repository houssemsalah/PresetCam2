package com.presetcam.processing

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.GradeParams
import com.presetcam.domain.retouch.RetouchSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * Post-capture processing of a saved JPEG, decoded once and encoded once:
 * 1. Retouch Studio ([PhotoRetoucher]) on the CPU, face by face, at full resolution;
 * 2. the same colour shader as the viewfinder, on the GPU, at full resolution.
 * CameraX's own effect pipeline can only filter photos with its internal processor, so photos
 * are processed here right after capture. Keeps EXIF and, on Android 14+, the Ultra HDR gain map.
 */
class PhotoFilter(private val context: Context, private val diagnostics: DiagnosticsLog) {
    private val glDispatcher: ExecutorCoroutineDispatcher =
        Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "PresetCamPhotoFilter") }.asCoroutineDispatcher()
    private val retoucher: PhotoRetoucher by lazy { PhotoRetoucher(diagnostics) }

    sealed interface Result {
        /** The photo was processed; [note] tells the user about a step that did not apply (e.g. no face). */
        data class Processed(val note: String?) : Result
        data class Skipped(val reason: String) : Result
    }

    /**
     * Processes the JPEG at [uri]. [filter] is the GPU grade (null = none); [retouch] the face
     * retouch (null = none). [saveOriginal] receives the untouched JPEG before a retouch overwrites it.
     */
    suspend fun apply(
        uri: Uri,
        filter: GradeParams?,
        retouch: RetouchSettings? = null,
        saveOriginal: (suspend (ByteArray) -> Unit)? = null,
    ): Result {
        val grade = filter?.takeIf { !it.isIdentity }
        val face = retouch?.takeIf { !it.isNoOp }
        if (grade == null && face == null) return Result.Processed(null)
        return try {
            val original = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                ?: return Result.Skipped("Photo could not be opened")
            val decoded = withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(original, 0, original.size, BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = face != null
                })
            } ?: return Result.Skipped("Photo could not be decoded")
            var note: String? = null
            var changed = false
            if (face != null) {
                saveOriginal?.invoke(original)
                val orientation = ExifInterface(ByteArrayInputStream(original))
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                val outcome = withContext(Dispatchers.Default) { retoucher.retouch(decoded, orientation, face) }
                diagnostics.event(TAG, "Retouch: ${outcome.faces} face(s) found, ${outcome.retouched} retouched")
                note = outcome.note
                changed = outcome.retouched > 0
            }
            val output = if (grade != null) {
                withContext(glDispatcher) { render(decoded, grade) }?.also { changed = true } ?: run {
                    note = note ?: "Saved without filter: photo is larger than the GPU can filter in one pass"
                    decoded
                }
            } else {
                decoded
            }
            if (!changed) {
                if (output !== decoded) output.recycle()
                decoded.recycle()
                return Result.Processed(note)
            }
            if (output !== decoded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                decoded.gainmap?.let { output.gainmap = it }
            }
            val encoded = withContext(Dispatchers.Default) {
                ByteArrayOutputStream(original.size).use { out ->
                    output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    out.toByteArray()
                }
            }
            if (output !== decoded) output.recycle()
            decoded.recycle()
            val withExif = JpegExif.extract(original)?.let { JpegExif.insert(encoded, it) } ?: encoded
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(withExif) } }
                ?: return Result.Skipped("Photo could not be written")
            Result.Processed(note)
        } catch (e: IOException) {
            diagnostics.event(TAG, "Photo processing I/O failed", e)
            Result.Skipped("Photo processing failed: ${e.message}")
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "Photo processing failed", e)
            Result.Skipped("Photo processing failed: ${e.message}")
        } catch (e: com.google.mlkit.common.MlKitException) {
            diagnostics.event(TAG, "Face detection failed", e)
            Result.Skipped("Face detection failed: saved without retouch")
        } catch (e: OutOfMemoryError) {
            diagnostics.event(TAG, "Photo processing out of memory", e)
            Result.Skipped("Not enough memory to process this photo")
        }
    }

    /** Draws [source] through the shader into an offscreen framebuffer and reads it back. */
    private fun render(source: Bitmap, filter: GradeParams): Bitmap? {
        val width = source.width
        val height = source.height
        val egl = EglCore(recordable = false)
        val pbuffer = egl.createPbufferSurface(1, 1)
        try {
            egl.makeCurrent(pbuffer)
            val maxSize = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxSize, 0)
            if (width > maxSize[0] || height > maxSize[0]) {
                diagnostics.event(TAG, "Photo ${width}x$height exceeds GL_MAX_TEXTURE_SIZE ${maxSize[0]}")
                return null
            }
            val program = FilterProgram(external = false)
            val input = program.createTexture()
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, source, 0)

            val output = program.createTexture()
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            val framebuffers = IntArray(1)
            GLES20.glGenFramebuffers(1, framebuffers, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, output, 0)
            check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "Framebuffer incomplete" }

            // Bitmap row 0 is texture row 0 and glReadPixels returns row 0 first: no flip needed.
            val identity = FloatArray(MATRIX_SIZE).also { Matrix.setIdentityM(it, 0) }
            program.draw(input, identity, filter, PHOTO_SEED, width, height)

            val pixels = ByteBuffer.allocateDirect(width * height * BYTES_PER_PIXEL).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
            pixels.rewind()
            val result = createBitmap(width, height, Bitmap.Config.ARGB_8888)
            result.copyPixelsFromBuffer(pixels)

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glDeleteFramebuffers(1, framebuffers, 0)
            program.deleteTexture(input)
            program.deleteTexture(output)
            program.release()
            return result
        } finally {
            egl.releaseSurface(pbuffer)
            egl.release()
        }
    }

    private companion object {
        const val TAG = "PhotoFilter"
        const val JPEG_QUALITY = 95
        const val MATRIX_SIZE = 16
        const val BYTES_PER_PIXEL = 4
        const val PHOTO_SEED = 7.31f
    }
}
