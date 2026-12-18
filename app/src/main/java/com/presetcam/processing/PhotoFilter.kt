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
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.GradeParams
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * Runs the same filter shader as the viewfinder on a saved JPEG, on the GPU, at full
 * resolution. CameraX's own effect pipeline can only filter photos with its internal processor,
 * so photos are filtered here right after capture. Keeps EXIF and, on Android 14+, the
 * Ultra HDR gain map.
 */
class PhotoFilter(private val context: Context, private val diagnostics: DiagnosticsLog) {
    private val glDispatcher: ExecutorCoroutineDispatcher =
        Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "PresetCamPhotoFilter") }.asCoroutineDispatcher()

    sealed interface Result {
        data object Filtered : Result
        data class Skipped(val reason: String) : Result
    }

    suspend fun apply(uri: Uri, filter: GradeParams): Result = withContext(glDispatcher) {
        try {
            val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.Skipped("Photo could not be opened")
            val source = BitmapFactory.decodeByteArray(original, 0, original.size, BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = false
            }) ?: return@withContext Result.Skipped("Photo could not be decoded")
            val filtered = render(source, filter) ?: run {
                source.recycle()
                return@withContext Result.Skipped("Photo is larger than the GPU can filter in one pass")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                source.gainmap?.let { filtered.gainmap = it }
            }
            source.recycle()
            val encoded = ByteArrayOutputStream(original.size).use { out ->
                filtered.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
            filtered.recycle()
            val withExif = JpegExif.extract(original)?.let { JpegExif.insert(encoded, it) } ?: encoded
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(withExif) }
                ?: return@withContext Result.Skipped("Photo could not be written")
            Result.Filtered
        } catch (e: IOException) {
            diagnostics.event(TAG, "Photo filter I/O failed", e)
            Result.Skipped("Photo filter failed: ${e.message}")
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "Photo filter GPU failed", e)
            Result.Skipped("Photo filter failed on the GPU")
        } catch (e: OutOfMemoryError) {
            diagnostics.event(TAG, "Photo filter out of memory", e)
            Result.Skipped("Not enough memory to filter this photo")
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
