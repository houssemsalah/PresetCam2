package com.presetcam.ui.editor.crop

import android.graphics.Bitmap
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.geometry.GeometryTransform
import com.presetcam.domain.geometry.GeometryWarper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.math.min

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
}
