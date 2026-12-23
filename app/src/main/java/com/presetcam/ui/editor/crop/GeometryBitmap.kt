package com.presetcam.ui.editor.crop

import android.graphics.Bitmap
import com.presetcam.domain.geometry.ArgbPixels
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.geometry.GeometryTransform
import com.presetcam.domain.geometry.GeometryWarper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Applies a crop/rotate edit to a bitmap with the CPU [GeometryWarper] (bicubic, supersampled when
 * shrinking). The crop is kept as fractions of the picture, so the same settings give the same
 * framing on the working copy and on the full-size photo.
 */
object GeometryBitmap {

    /** True when [g] leaves the picture as it is. */
    fun isIdentity(g: GeometrySettings): Boolean = g == GeometrySettings.NONE

    /** [src] with [g] applied; [src] itself when [g] changes nothing. The caller owns the result. */
    suspend fun apply(src: Bitmap, g: GeometrySettings): Bitmap {
        if (isIdentity(g)) return src
        val warper = GeometryWarper(GeometryTransform(src.width, src.height, g))
        val w = warper.outputWidth
        val h = warper.outputHeight
        if (w <= 0 || h <= 0) return src
        val bytes = (src.width.toLong() * src.height + w.toLong() * h) * 4
        if (bytes > Runtime.getRuntime().maxMemory() / 4) return applyInBands(src, warper, w, h)
        val pixels = IntArray(src.width * src.height)
        src.getPixels(pixels, 0, src.width, 0, 0, src.width, src.height)
        val out = IntArray(w * h)
        // Rows are independent: split them over the cores.
        val bands = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
        val rows = (h + bands - 1) / bands
        coroutineScope {
            (0 until bands).map { b ->
                async(Dispatchers.Default) {
                    val start = b * rows
                    if (start < h) warper.warp(pixels, out, start, min(h, start + rows))
                }
            }.awaitAll()
        }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, w, 0, 0, w, h)
        return result
    }

    /**
     * For a photo too big for the Java heap (a 4x upscale, a 200 MP shot): the source stays in
     * native memory and the result is written a band of rows at a time, so only a few bands are
     * ever on the heap.
     */
    private suspend fun applyInBands(src: Bitmap, warper: GeometryWarper, w: Int, h: Int): Bitmap {
        val buffer = ByteBuffer.allocateDirect(src.byteCount).order(ByteOrder.nativeOrder())
        src.copyPixelsToBuffer(buffer)
        val raw = buffer.asIntBuffer()
        // The buffer holds the bitmap's bytes as R, G, B, A; turn each into ARGB as getPixels would.
        val pixels = ArgbPixels { i ->
            val c = raw.get(i)
            if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN) {
                (c and 0xFF00FF00.toInt()) or ((c and 0xFF) shl 16) or ((c ushr 16) and 0xFF)
            } else {
                (c ushr 8) or (c shl 24)
            }
        }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bands = (h + BAND_ROWS - 1) / BAND_ROWS
        val workers = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
        val lock = Mutex()
        coroutineScope {
            (0 until workers).map { worker ->
                async(Dispatchers.Default) {
                    val band = IntArray(w * BAND_ROWS)
                    var b = worker
                    while (b < bands) {
                        val start = b * BAND_ROWS
                        val end = min(h, start + BAND_ROWS)
                        warper.warp(pixels, band, start, end, 0, dstFirstRow = start)
                        lock.withLock { result.setPixels(band, 0, w, 0, start, w, end - start) }
                        b += workers
                    }
                }
            }.awaitAll()
        }
        return result
    }

    private const val BAND_ROWS = 128
}
