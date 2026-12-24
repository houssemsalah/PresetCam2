package com.presetcam.processing

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.Gainmap
import android.net.Uri
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.GradeParams
import com.presetcam.domain.ImageResemblance
import com.presetcam.domain.Rgb
import com.presetcam.domain.hdr.GainMapHandling
import com.presetcam.domain.hdr.GainMapMath
import com.presetcam.domain.hdr.GainMapMetadata
import com.presetcam.domain.hdr.HighlightGainMap
import com.presetcam.domain.quality.FinishSettings
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.stack.ArgbFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Post-capture processing of a saved JPEG, decoded once and encoded once:
 * 1. Retouch Studio ([PhotoRetoucher]) on the CPU, face by face, at full resolution;
 * 2. the same colour shader as the viewfinder, on the GPU, at full resolution.
 * CameraX's own effect pipeline can only filter photos with its internal processor, so photos
 * are processed here right after capture. Keeps EXIF and, on Android 14+, the Ultra HDR gain map
 * (turned to luminance for black-and-white looks, see [GainMapMath]).
 *
 * Everything a saved photo still needs happens in this one pass: the Ultra HDR gain map for
 * photos saved without one, the look, the retouch and the preset name in EXIF, so the JPEG is
 * read, decoded, encoded and written once. The GL context and the compiled shader live on one
 * thread and are kept between photos instead of being rebuilt for each.
 */
class PhotoFilter(private val context: Context, private val diagnostics: DiagnosticsLog) {
    private val glDispatcher: ExecutorCoroutineDispatcher =
        Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "PresetCamPhotoFilter") }.asCoroutineDispatcher()
    private val retoucher: PhotoRetoucher by lazy { PhotoRetoucher(diagnostics) }
    private val finisher: CaptureFinisher by lazy { CaptureFinisher(diagnostics) }

    /** The GL context, 1x1 surface and compiled shader, reused photo after photo. Only touched on [glDispatcher]. */
    private class GlSession(val egl: EglCore, val surface: EGLSurface, val program: FilterProgram, val maxTextureSize: Int) {
        fun release() {
            program.release()
            egl.releaseSurface(surface)
            egl.release()
        }
    }

    private var gl: GlSession? = null

    /** Set when a GPU render was rejected; the next render starts from a fresh context. */
    @Volatile private var glSuspect: Boolean = false

    /** Which renderer applied the look to the last photo; tests use it to prove the GPU path itself is right. */
    enum class LookRenderer { NONE, GPU, CPU_FALLBACK }

    @Volatile
    var lastLookRenderer: LookRenderer = LookRenderer.NONE
        private set

    sealed interface Result {
        /**
         * The photo was processed; [note] tells the user about a step that did not apply (e.g. no
         * face). [rewritten] is true when the JPEG was written again, preset name included.
         */
        data class Processed(val note: String?, val rewritten: Boolean = false) : Result
        data class Skipped(val reason: String) : Result
    }

    /**
     * Processes the JPEG at [uri]. [filter] is the GPU grade (null = none); [retouch] the face
     * retouch (null = none). [saveOriginal] receives the untouched JPEG before a retouch overwrites it.
     * [addGainmap] builds an Ultra HDR gain map from the photo as captured when it has none
     * (Android 14+). [presetName] goes into EXIF when the photo is written again; when it isn't,
     * the caller tags it ([Result.Processed.rewritten] is false). [finish] is the capture
     * finishing pass (detail, natural skin, highlight roll-off), after the retouch and before the
     * look; its highlight step alone never makes a photo be decoded. [downscale] (0..1) scales the
     * photo down to the size the user picked when the session could only bind a larger one (R8).
     * [upright], when given, is the EXIF orientation the stored pixels really need (checked against
     * how the phone was held); the photo is then always written again, turned upright, tagged
     * ORIENTATION_NORMAL. Any photo that is written again is turned upright too.
     */
    suspend fun apply(
        uri: Uri,
        filter: GradeParams?,
        retouch: RetouchSettings? = null,
        saveOriginal: (suspend (ByteArray) -> Unit)? = null,
        addGainmap: Boolean = false,
        presetName: String? = null,
        finish: FinishSettings = FinishSettings.NONE,
        downscale: Float? = null,
        upright: Int? = null,
    ): Result {
        val grade = filter?.takeIf { !it.isIdentity }
        val face = retouch?.takeIf { !it.isNoOp }
        val gainmapWanted = addGainmap && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val shrink = downscale?.takeIf { it > 0f && it < 1f }
        if (grade == null && face == null && !gainmapWanted && !finish.worthAPass && shrink == null && upright == null) return Result.Processed(null)
        val finishing = finish.takeIf { !it.isNoOp }
        return try {
            val original = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                ?: return Result.Skipped("Photo could not be opened")
            val decoded = withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(original, 0, original.size, BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = face != null || finishing != null
                })
            } ?: return Result.Skipped("Photo could not be decoded")
            diagnostics.event(TAG, "Look input colour space: ${decoded.colorSpace?.name ?: "none"}")
            var note: String? = null
            val fileOrientation = try {
                ExifInterface(ByteArrayInputStream(original)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } catch (e: IOException) {
                ExifInterface.ORIENTATION_NORMAL
            }
            val orientation = upright ?: fileOrientation
            // A wrong orientation tag alone is reason enough to write the photo again.
            var changed = upright != null && (upright != ExifInterface.ORIENTATION_NORMAL || fileOrientation != ExifInterface.ORIENTATION_NORMAL)
            // Built from the photo as captured, before the look and retouch, as UltraHdr does.
            if (gainmapWanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !decoded.hasGainmap()) {
                withContext(Dispatchers.Default) {
                    val pixels = IntArray(decoded.width * decoded.height)
                    decoded.getPixels(pixels, 0, decoded.width, 0, 0, decoded.width, decoded.height)
                    UltraHdr.attach(decoded, ArgbFrame(decoded.width, decoded.height, pixels), HighlightGainMap.DEFAULT_STOPS)
                }
                changed = true
            }
            if (face != null) {
                saveOriginal?.invoke(original)
                val outcome = withContext(Dispatchers.Default) { retoucher.retouch(decoded, orientation, face) }
                diagnostics.event(TAG, "Retouch: ${outcome.faces} face(s) found, ${outcome.retouched} retouched")
                note = outcome.note
                changed = changed || outcome.retouched > 0
            }
            if (finishing != null) {
                val rotation = degreesOf(orientation)
                if (withContext(Dispatchers.Default) { finisher.finish(decoded, rotation, finishing) }) changed = true
            }
            var output = if (grade != null) {
                val gpu = try {
                    withContext(glDispatcher) { render(decoded, grade) }
                } catch (e: IllegalStateException) {
                    diagnostics.error(TAG, "GPU look render failed; applying it on the CPU", e)
                    null
                }
                val checked = gpu?.let { withContext(Dispatchers.Default) { verified(decoded, it, grade) } }
                lastLookRenderer = if (checked != null) LookRenderer.GPU else LookRenderer.CPU_FALLBACK
                (checked ?: withContext(Dispatchers.Default) { cpuRender(decoded, grade) })?.also { changed = true } ?: run {
                    lastLookRenderer = LookRenderer.NONE
                    note = note ?: "Saved without filter: not enough memory to apply the look"
                    decoded
                }
            } else {
                decoded
            }
            if (shrink != null) {
                val scaled = withContext(Dispatchers.Default) { scaledDown(output, shrink) }
                diagnostics.event(TAG, "Photo ${output.width}x${output.height} scaled to the picked size ${scaled.width}x${scaled.height}")
                if (output !== decoded) output.recycle()
                output = scaled
                changed = true
            }
            if (!changed) {
                if (output !== decoded) output.recycle()
                decoded.recycle()
                return Result.Processed(note)
            }
            if (output !== decoded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                decoded.gainmap?.let { output.gainmap = withContext(Dispatchers.Default) { gainmapFor(it, grade) } }
            }
            // Written upright, so every app (and every phone) shows it the right way up.
            var savedOrientation = ExifInterface.ORIENTATION_NORMAL
            val beforeTurn = output
            output = try {
                withContext(Dispatchers.Default) { Upright.turned(beforeTurn, orientation) }
            } catch (e: OutOfMemoryError) {
                diagnostics.warn(TAG, "Not enough memory to turn the photo upright; the EXIF tag turns it")
                savedOrientation = orientation
                beforeTurn
            }
            val turned = output !== beforeTurn
            val encoded = withContext(Dispatchers.Default) {
                ByteArrayOutputStream(original.size).use { out ->
                    output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    out.toByteArray()
                }
            }
            val savedSize = if (shrink != null || turned) output.width to output.height else null
            if (output !== decoded) output.recycle()
            decoded.recycle()
            val withExif = JpegExif.extract(original)?.let { JpegExif.insert(encoded, it) } ?: encoded
            val orientationChanged = savedOrientation != fileOrientation
            val final = if (presetName != null || savedSize != null || orientationChanged) {
                withContext(Dispatchers.IO) { tagged(withExif, presetName, savedSize, savedOrientation.takeIf { orientationChanged }) }
            } else {
                withExif
            }
            if (!withContext(Dispatchers.IO) { SafeRewrite.write(context, uri, final) }) return Result.Skipped("Photo could not be written")
            if (orientationChanged) withContext(Dispatchers.IO) { syncGallery(uri, savedOrientation, savedSize) }
            Result.Processed(note, rewritten = presetName != null)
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

    /**
     * The gain map to write with a graded photo: the camera's own for colour looks, a luminance
     * map for black-and-white looks so HDR screens do not tint the highlights again.
     */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun gainmapFor(source: Gainmap, grade: GradeParams?): Gainmap {
        if (GainMapMath.handling(grade) == GainMapHandling.KEEP) return source
        val contents = source.gainmapContents
        if (contents.config == Bitmap.Config.ALPHA_8) return source
        val argbContents = if (contents.config == Bitmap.Config.ARGB_8888) contents else contents.copy(Bitmap.Config.ARGB_8888, false)
        if (argbContents == null) {
            diagnostics.event(TAG, "Gain map in ${contents.config} could not be converted; kept as is")
            return source
        }
        val width = argbContents.width
        val height = argbContents.height
        val argb = IntArray(width * height)
        argbContents.getPixels(argb, 0, width, 0, 0, width, height)
        if (argbContents !== contents) argbContents.recycle()
        val luminance = GainMapMath.toLuminance(
            argb,
            GainMapMetadata(
                ratioMin = source.ratioMin.toRgb(),
                ratioMax = source.ratioMax.toRgb(),
                gamma = source.gamma.toRgb(),
                epsilonSdr = source.epsilonSdr.toRgb(),
                epsilonHdr = source.epsilonHdr.toRgb(),
            ),
        )
        val alpha = createBitmap(width, height, Bitmap.Config.ALPHA_8)
        val rowBytes = alpha.rowBytes
        val buffer = ByteBuffer.allocate(rowBytes * height)
        for (row in 0 until height) {
            buffer.position(row * rowBytes)
            buffer.put(luminance.values, row * width, width)
        }
        buffer.rewind()
        alpha.copyPixelsFromBuffer(buffer)
        val meta = luminance.metadata
        return Gainmap(alpha).apply {
            setRatioMin(meta.ratioMin.r, meta.ratioMin.g, meta.ratioMin.b)
            setRatioMax(meta.ratioMax.r, meta.ratioMax.g, meta.ratioMax.b)
            setGamma(meta.gamma.r, meta.gamma.g, meta.gamma.b)
            setEpsilonSdr(meta.epsilonSdr.r, meta.epsilonSdr.g, meta.epsilonSdr.b)
            setEpsilonHdr(meta.epsilonHdr.r, meta.epsilonHdr.g, meta.epsilonHdr.b)
            minDisplayRatioForHdrTransition = source.minDisplayRatioForHdrTransition
            displayRatioForFullHdr = source.displayRatioForFullHdr
        }
    }

    private fun FloatArray.toRgb(): Rgb = Rgb(this[0], this[1], this[2])

    /**
     * [jpeg] with the preset name in its EXIF, and the pixel size when the photo was scaled ([size]).
     * ExifInterface edits a file, so this goes through a small file in the app's cache (fast internal
     * storage) rather than rewriting the gallery file a second time. Falls back to [jpeg] untagged if
     * that fails.
     */
    /** Clockwise turn of an EXIF orientation, flips included (as ExifInterface.rotationDegrees). */
    private fun degreesOf(orientation: Int): Int = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
        ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
        ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
        else -> 0
    }

    /**
     * Tells the gallery the photo's new orientation and size after it was turned upright: the
     * media database read the old tag when the photo was first saved, and some galleries turn the
     * photo by that value instead of the file's own tag.
     */
    private fun syncGallery(uri: Uri, orientation: Int, size: Pair<Int, Int>?) {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.ORIENTATION, degreesOf(orientation))
            size?.let { (w, h) ->
                put(android.provider.MediaStore.MediaColumns.WIDTH, w)
                put(android.provider.MediaStore.MediaColumns.HEIGHT, h)
            }
        }
        try {
            context.contentResolver.update(uri, values, null, null)
        } catch (e: IllegalArgumentException) {
            diagnostics.warn(TAG, "Gallery orientation not updated: ${e.message.orEmpty()}")
        } catch (e: SecurityException) {
            diagnostics.warn(TAG, "Gallery orientation not updated: ${e.message.orEmpty()}")
        } catch (e: UnsupportedOperationException) {
            diagnostics.warn(TAG, "Gallery orientation not updated: ${e.message.orEmpty()}")
        }
    }

    private fun tagged(jpeg: ByteArray, presetName: String?, size: Pair<Int, Int>? = null, orientation: Int? = null): ByteArray {
        val file = File.createTempFile("tag", ".jpg", context.cacheDir)
        return try {
            file.writeBytes(jpeg)
            ExifInterface(file).apply {
                if (presetName != null) {
                    setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, "PresetCam preset: $presetName")
                    setAttribute(ExifInterface.TAG_USER_COMMENT, "PresetCam preset: $presetName")
                    setAttribute(ExifInterface.TAG_SOFTWARE, "PresetCam")
                }
                orientation?.let { setAttribute(ExifInterface.TAG_ORIENTATION, it.toString()) }
                size?.let { (w, h) ->
                    setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, w.toString())
                    setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, h.toString())
                    setAttribute(ExifInterface.TAG_IMAGE_WIDTH, w.toString())
                    setAttribute(ExifInterface.TAG_IMAGE_LENGTH, h.toString())
                }
                saveAttributes()
            }
            file.readBytes()
        } catch (e: IOException) {
            diagnostics.warn(TAG, "Preset name not written: ${e.message.orEmpty()}")
            jpeg
        } finally {
            file.delete()
        }
    }

    /**
     * [source] scaled by [k] (0..1) with good quality: halved with filtering while it is more than
     * twice the target, then one filtered step to the exact size, so a large reduction does not alias.
     */
    private fun scaledDown(source: Bitmap, k: Float): Bitmap {
        val targetW = (source.width * k).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * k).roundToInt().coerceAtLeast(1)
        var current = source
        while (current.width / 2 >= targetW && current.height / 2 >= targetH) {
            val half = Bitmap.createScaledBitmap(current, current.width / 2, current.height / 2, true)
            if (current !== source) current.recycle()
            current = half
        }
        if (current.width == targetW && current.height == targetH) return current
        val exact = Bitmap.createScaledBitmap(current, targetW, targetH, true)
        if (current !== source) current.recycle()
        return exact
    }

    /** The kept GL session, made on first use. Runs on [glDispatcher]. */
    private fun session(): GlSession = gl ?: run {
        val egl = EglCore(recordable = false)
        val surface = egl.createPbufferSurface(1, 1)
        try {
            egl.makeCurrent(surface)
            val maxSize = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxSize, 0)
            GlSession(egl, surface, FilterProgram(external = false), maxSize[0]).also { gl = it }
        } catch (e: IllegalStateException) {
            // Shader compile/link or EGL failure: free what was made and let apply() report it.
            egl.releaseSurface(surface)
            egl.release()
            throw e
        }
    }

    /** Frees the kept GL context, e.g. when the camera screen goes away. Safe to call any time. */
    suspend fun release() {
        withContext(glDispatcher) {
            gl?.release()
            gl = null
        }
    }

    /**
     * [gpu] when it still shows the picture in [source], else null (and [gpu] is recycled). A GPU
     * render that bound the wrong texture (R23 saved the LUT atlas for 24 photos, each logged as a
     * clean save) or read back garbage is caught here and redone on the CPU.
     */
    private fun verified(source: Bitmap, gpu: Bitmap, grade: GradeParams): Bitmap? {
        val before = ImageResemblance.thumbnail(source.width, source.height) { x, y -> source.getPixel(x, y) }
        val after = ImageResemblance.thumbnail(gpu.width, gpu.height) { x, y -> gpu.getPixel(x, y) }
        if (ImageResemblance.resembles(before, after)) return gpu
        val r = ImageResemblance.correlation(before, after)
        diagnostics.error(
            TAG,
            "GPU look render does not resemble the photo (look=${grade.lut} correlation=${r?.let { "%.2f".format(it) } ?: "flat"}); " +
                "redone on the CPU",
        )
        gpu.recycle()
        // The context may be in a bad state: the GL thread rebuilds it before the next photo.
        glSuspect = true
        return null
    }

    /**
     * The look on the CPU ([GradeCpu]), in row strips so only one strip of pixels is held at a time;
     * null when even that does not fit in memory. Used when the GPU render is too large or rejected.
     */
    /** [source]'s own RGB colour space, sRGB when it has none. */
    private fun colourSpaceOf(source: Bitmap): ColorSpace =
        source.colorSpace?.takeIf { it.model == ColorSpace.Model.RGB } ?: ColorSpace.get(ColorSpace.Named.SRGB)

    private fun cpuRender(source: Bitmap, grade: GradeParams): Bitmap? = try {
        val started = android.os.SystemClock.elapsedRealtime()
        val width = source.width
        val height = source.height
        val out = createBitmap(width, height, Bitmap.Config.ARGB_8888, true, colourSpaceOf(source))
        val strip = IntArray(width * CPU_STRIP_ROWS)
        var row = 0
        while (row < height) {
            val rows = minOf(CPU_STRIP_ROWS, height - row)
            source.getPixels(strip, 0, width, 0, row, width, rows)
            GradeCpu.apply(strip, width, height, row, rows, grade, PHOTO_SEED)
            out.setPixels(strip, 0, width, 0, row, width, rows)
            row += rows
        }
        diagnostics.event(TAG, "Look applied on the CPU in ${android.os.SystemClock.elapsedRealtime() - started} ms (${width}x$height)")
        out
    } catch (e: OutOfMemoryError) {
        diagnostics.error(TAG, "CPU look render out of memory", e)
        null
    }

    /** Draws [source] through the shader into an offscreen framebuffer and reads it back. */
    private fun render(source: Bitmap, filter: GradeParams): Bitmap? {
        val width = source.width
        val height = source.height
        if (glSuspect) {
            glSuspect = false
            gl?.release()
            gl = null
        }
        val session = session()
        try {
            session.egl.makeCurrent(session.surface)
            return draw(session, source, filter, width, height)
        } catch (e: IllegalStateException) {
            // A lost or broken context: drop it so the next photo starts with a fresh one.
            session.release()
            gl = null
            throw e
        }
    }

    private fun draw(session: GlSession, source: Bitmap, filter: GradeParams, width: Int, height: Int): Bitmap? {
        if (width > session.maxTextureSize || height > session.maxTextureSize) {
            diagnostics.event(TAG, "Photo ${width}x$height exceeds GL_MAX_TEXTURE_SIZE ${session.maxTextureSize}")
            return null
        }
        val program = session.program
        val input = program.createTexture()
        val output = program.createTexture()
        val framebuffers = IntArray(1)
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, input)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, source, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, output)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glGenFramebuffers(1, framebuffers, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, output, 0)
            check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "Framebuffer incomplete" }

            // Bitmap row 0 is texture row 0 and glReadPixels returns row 0 first: no flip needed.
            program.draw(input, IDENTITY, filter, PHOTO_SEED, width, height)

            val pixels = ByteBuffer.allocateDirect(width * height * BYTES_PER_PIXEL).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
            pixels.rewind()
            // The look works on the photo's own encoded values, so the result keeps the photo's colour
            // space: a Display P3 photo labelled sRGB would lose its wider colours.
            return createBitmap(width, height, Bitmap.Config.ARGB_8888, true, colourSpaceOf(source)).apply { copyPixelsFromBuffer(pixels) }
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            if (framebuffers[0] != 0) GLES20.glDeleteFramebuffers(1, framebuffers, 0)
            program.deleteTexture(input)
            program.deleteTexture(output)
        }
    }

    private companion object {
        const val TAG = "PhotoFilter"
        const val JPEG_QUALITY = 95
        const val MATRIX_SIZE = 16
        const val BYTES_PER_PIXEL = 4
        const val PHOTO_SEED = 7.31f
        /** Rows per strip of the CPU look fallback: about 4 MB of pixels for a 4000-pixel-wide photo. */
        const val CPU_STRIP_ROWS = 256
        val IDENTITY: FloatArray = FloatArray(MATRIX_SIZE).also { Matrix.setIdentityM(it, 0) }
    }
}
