package com.presetcam.camera

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.extras.ExposureBlend
import com.presetcam.domain.extras.MultiExposure
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Multiple exposure: each saved photo is blended into a running result in linear light
 * (MultiExposure), row by row, so a 50 MP result needs one extra bitmap, not a stack of them.
 * The shots themselves stay in the gallery; the blend is saved as its own JPEG.
 */
class MultiExposureWriter(private val resolver: ContentResolver, private val diagnostics: DiagnosticsLog) {

    private var result: Bitmap? = null
    var count: Int = 0
        private set

    /** Blends the photo at [uri] in; false when it could not be read. */
    fun add(uri: Uri, mode: ExposureBlend): Boolean {
        val shot = decodeUpright(uri) ?: return false
        val current = result
        if (current == null) {
            result = if (shot.isMutable && shot.config == Bitmap.Config.ARGB_8888) shot else shot.copy(Bitmap.Config.ARGB_8888, true).also { shot.recycle() }
            count = 1
            return true
        }
        val fitted = if (shot.width != current.width || shot.height != current.height) {
            shot.scale(current.width, current.height).also { if (it !== shot) shot.recycle() }
        } else {
            shot
        }
        val width = current.width
        val rowResult = IntArray(width)
        val rowShot = IntArray(width)
        val index = count + 1
        for (y in 0 until current.height) {
            current.getPixels(rowResult, 0, width, 0, y, width, 1)
            fitted.getPixels(rowShot, 0, width, 0, y, width, 1)
            MultiExposure.blendRow(rowResult, rowShot, width, index, mode)
            current.setPixels(rowResult, 0, width, 0, y, width, 1)
        }
        fitted.recycle()
        count = index
        return true
    }

    /** A small copy of the running blend for the viewfinder overlay. */
    fun preview(maxSide: Int): Bitmap? {
        val current = result ?: return null
        val factor = maxSide.toFloat() / maxOf(current.width, current.height)
        if (factor >= 1f) return current.copy(Bitmap.Config.ARGB_8888, false)
        return current.scale((current.width * factor).toInt().coerceAtLeast(1), (current.height * factor).toInt().coerceAtLeast(1))
    }

    /** Saves the blend to Pictures/PresetCam and clears it; null when there was nothing to save or it failed. */
    fun save(): Uri? {
        val current = result ?: return null
        val name = "PC_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date()) + "_multi"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                if (!current.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) throw IOException("JPEG encoder refused the image")
            } ?: throw IOException("No output stream")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            diagnostics.event(TAG, "Multiple exposure of $count shots saved as $uri")
            uri
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            diagnostics.error(TAG, "Multiple exposure not saved", e)
            null
        } finally {
            clear()
        }
    }

    fun clear() {
        result?.recycle()
        result = null
        count = 0
    }

    private fun decodeUpright(uri: Uri): Bitmap? = try {
        val orientation = resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            ?: ExifInterface.ORIENTATION_NORMAL
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        if (bitmap == null) {
            null
        } else {
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val mirror = orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL
            if (degrees == 0f && !mirror) {
                bitmap
            } else {
                val matrix = Matrix().apply {
                    if (mirror) postScale(-1f, 1f)
                    postRotate(degrees)
                }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also { if (it !== bitmap) bitmap.recycle() }
            }
        }
    } catch (e: IOException) {
        diagnostics.warn(TAG, "Shot not readable for multiple exposure: ${e.message.orEmpty()}")
        null
    } catch (e: OutOfMemoryError) {
        diagnostics.error(TAG, "Out of memory reading a shot for multiple exposure", e)
        null
    }

    private companion object {
        const val TAG = "MultiExposure"
        const val JPEG_QUALITY = 95
    }
}
