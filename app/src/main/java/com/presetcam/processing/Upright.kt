package com.presetcam.processing

import android.graphics.Bitmap
import android.graphics.Gainmap
import android.graphics.Matrix
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import com.presetcam.domain.capture.UprightCheck

/**
 * Turns photo pixels upright before they are written, so a saved photo stands the right way in
 * every app, including ones that ignore the EXIF orientation tag (and on phones whose camera
 * reported the wrong one). The written file then says ORIENTATION_NORMAL.
 */
object Upright {

    /** EXIF orientation value for a clockwise [degrees] turn. */
    fun orientationOf(degrees: Int): Int = when (UprightCheck.normal(degrees)) {
        90 -> ExifInterface.ORIENTATION_ROTATE_90
        180 -> ExifInterface.ORIENTATION_ROTATE_180
        270 -> ExifInterface.ORIENTATION_ROTATE_270
        else -> ExifInterface.ORIENTATION_NORMAL
    }

    /** Matrix for an EXIF orientation (turns and flips), or null when nothing has to change. */
    fun matrixFor(orientation: Int): Matrix? {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(-90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            else -> return null
        }
        return m
    }

    /**
     * [bitmap] turned by EXIF [orientation]: a new bitmap (the old one is recycled), or [bitmap]
     * itself when it already stands upright. The Ultra HDR gain map turns with it.
     * Throws [OutOfMemoryError] when there is no room for the turned copy.
     */
    fun turned(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = matrixFor(orientation) ?: return bitmap
        val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (out === bitmap) return bitmap
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) keepGainmap(bitmap, out, matrix)
        bitmap.recycle()
        return out
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun keepGainmap(source: Bitmap, out: Bitmap, matrix: Matrix) {
        val map = source.gainmap ?: return
        if (out.hasGainmap()) return
        val contents = map.gainmapContents
        val turnedContents = Bitmap.createBitmap(contents, 0, 0, contents.width, contents.height, matrix, true)
        out.gainmap = Gainmap(turnedContents).apply {
            map.ratioMin.let { setRatioMin(it[0], it[1], it[2]) }
            map.ratioMax.let { setRatioMax(it[0], it[1], it[2]) }
            map.gamma.let { setGamma(it[0], it[1], it[2]) }
            map.epsilonSdr.let { setEpsilonSdr(it[0], it[1], it[2]) }
            map.epsilonHdr.let { setEpsilonHdr(it[0], it[1], it[2]) }
            minDisplayRatioForHdrTransition = map.minDisplayRatioForHdrTransition
            displayRatioForFullHdr = map.displayRatioForFullHdr
        }
    }
}
