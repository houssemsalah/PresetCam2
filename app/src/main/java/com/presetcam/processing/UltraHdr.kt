package com.presetcam.processing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Gainmap
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.hdr.HighlightGainMap
import com.presetcam.domain.stack.ArgbFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer

/**
 * Gives photos PresetCam made itself an Ultra HDR gain map ([HighlightGainMap]): merged Smart,
 * Night and HDR photos, and photos from a lens or mode that can't save Ultra HDR (telephoto,
 * Smart Auto). Android writes the map into the JPEG when the bitmap carries one (Android 14+).
 */
object UltraHdr {
    /** Attaches a highlight gain map built from [pixels] to [bitmap]. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun attach(bitmap: Bitmap, pixels: ArgbFrame, maxStops: Float) {
        bitmap.gainmap = gainmap(HighlightGainMap.build(pixels, maxStops))
    }

    /** Attaches [map], built for [bitmap]'s pixels (a bracket's scene map, R-010), to [bitmap]. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun attach(bitmap: Bitmap, map: HighlightGainMap.Map) {
        bitmap.gainmap = gainmap(map)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun gainmap(map: HighlightGainMap.Map): Gainmap {
        val alpha = createBitmap(map.width, map.height, Bitmap.Config.ALPHA_8)
        val rowBytes = alpha.rowBytes
        val buffer = ByteBuffer.allocate(rowBytes * map.height)
        for (row in 0 until map.height) {
            buffer.position(row * rowBytes)
            buffer.put(map.values, row * map.width, map.width)
        }
        buffer.rewind()
        alpha.copyPixelsFromBuffer(buffer)
        val meta = map.metadata
        return Gainmap(alpha).apply {
            setRatioMin(meta.ratioMin.r, meta.ratioMin.g, meta.ratioMin.b)
            setRatioMax(meta.ratioMax.r, meta.ratioMax.g, meta.ratioMax.b)
            setGamma(meta.gamma.r, meta.gamma.g, meta.gamma.b)
            setEpsilonSdr(meta.epsilonSdr.r, meta.epsilonSdr.g, meta.epsilonSdr.b)
            setEpsilonHdr(meta.epsilonHdr.r, meta.epsilonHdr.g, meta.epsilonHdr.b)
            minDisplayRatioForHdrTransition = 1f
            displayRatioForFullHdr = map.maxRatio
        }
    }

    /**
     * Adds a gain map to the saved JPEG at [uri] when it has none, keeping its EXIF. Returns true
     * when the photo was rewritten. Runs after capture, behind the shutter.
     */
    suspend fun addIfMissing(context: Context, uri: Uri, diagnostics: DiagnosticsLog, maxStops: Float = HighlightGainMap.DEFAULT_STOPS): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return rewrite(context, uri, diagnostics, maxStops)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun rewrite(context: Context, uri: Uri, diagnostics: DiagnosticsLog, maxStops: Float): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val original = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext false
                val encoded = withContext(Dispatchers.Default) { encodeWithGainmap(original, maxStops) } ?: return@withContext false
                val withExif = JpegExif.extract(original)?.let { JpegExif.insert(encoded, it) } ?: encoded
                if (!SafeRewrite.write(context, uri, withExif)) return@withContext false
                true
            } catch (e: IOException) {
                diagnostics.warn(TAG, "Ultra HDR not added to $uri: ${e.message.orEmpty()}")
                false
            } catch (e: SecurityException) {
                diagnostics.warn(TAG, "Ultra HDR not added to $uri: ${e.message.orEmpty()}")
                false
            } catch (e: OutOfMemoryError) {
                diagnostics.event(TAG, "Ultra HDR out of memory for $uri", e)
                false
            }
        }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun encodeWithGainmap(jpeg: ByteArray, maxStops: Float): ByteArray? {
        val bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return null
        try {
            // Already Ultra HDR (the camera wrote one): leave the photo untouched.
            if (bitmap.hasGainmap()) return null
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            attach(bitmap, ArgbFrame(bitmap.width, bitmap.height, pixels), maxStops)
            return ByteArrayOutputStream(jpeg.size).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private const val TAG = "UltraHdr"
    private const val JPEG_QUALITY = 95
}
