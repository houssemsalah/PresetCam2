package com.presetcam.processing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import com.presetcam.domain.quality.ComparisonReport
import com.presetcam.domain.quality.PhotoComparison
import com.presetcam.domain.stack.ArgbFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Decodes two photos of the same scene (PresetCam's and another camera app's), runs
 * [PhotoComparison] on the area they share, and saves the report with a side-by-side image of
 * the centre at 100% so detail, halos and noise can be judged by eye.
 */
class PhotoComparer(private val context: Context) {

    class Output(val report: ComparisonReport, val crops: File, val json: File, val markdown: File)

    suspend fun compare(ours: Uri, theirs: Uri, dir: File): Output = withContext(Dispatchers.Default) {
        val oursSize = size(ours)
        val theirsSize = size(theirs)
        val (width, height) = PhotoComparison.commonCrop(oursSize.first, oursSize.second, theirsSize.first, theirsSize.second, MEASURE_WIDTH)
        val scaledOurs = decodeScaled(ours, width, oursSize)
        val scaledTheirs = decodeScaled(theirs, width, theirsSize)
        val cropWidth = minOf(width, scaledOurs.width, scaledTheirs.width)
        val cropHeight = minOf(height, scaledOurs.height, scaledTheirs.height)
        val a = PhotoComparison.crop(scaledOurs, cropWidth, cropHeight)
        val b = PhotoComparison.crop(scaledTheirs, cropWidth, cropHeight)
        val now = System.currentTimeMillis()
        var report = PhotoComparison.compare(a, b, "PresetCam", displayName(theirs) ?: "Other camera", now)
        if (oursSize != theirsSize) {
            report = report.copy(
                caveats = report.caveats + "The photos have different resolutions (${oursSize.first}×${oursSize.second} and " +
                    "${theirsSize.first}×${theirsSize.second}), so the 100% crops cover different areas. Shoot both at 12 MP.",
            )
        }
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val crops = File(dir, "compare_$now.jpg")
            writeCrops(ours, theirs, report.referenceName, crops)
            val json = File(dir, "compare_$now.json").apply { writeText(JSON.encodeToString(ComparisonReport.serializer(), report)) }
            val markdown = File(dir, "compare_$now.md").apply { writeText(PhotoComparison.toMarkdown(report)) }
            Output(report, crops, json, markdown)
        }
    }

    /** Upright width and height. */
    private fun size(uri: Uri): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
            true
        } ?: false
        if (!opened) throw IOException("Photo could not be opened")
        if (options.outWidth <= 0 || options.outHeight <= 0) throw IOException("Photo could not be read")
        val rotation = rotation(uri)
        return if (rotation == QUARTER || rotation == THREE_QUARTERS) options.outHeight to options.outWidth else options.outWidth to options.outHeight
    }

    /** Decodes [uri] upright and scaled to [width] (its upright [size] keeps the aspect). */
    private fun decodeScaled(uri: Uri, width: Int, size: Pair<Int, Int>): ArgbFrame {
        val height = (size.second.toLong() * width / size.first).toInt()
        var sample = 1
        while (size.first / (sample * 2) >= width) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Photo could not be decoded")
        val rotation = rotation(uri)
        val uprightWidth = if (rotation == QUARTER || rotation == THREE_QUARTERS) decoded.height else decoded.width
        val uprightHeight = if (rotation == QUARTER || rotation == THREE_QUARTERS) decoded.width else decoded.height
        val matrix = Matrix().apply {
            postRotate(rotation.toFloat())
            postScale(width.toFloat() / uprightWidth, height.toFloat() / uprightHeight)
        }
        val scaled = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val w = minOf(width, scaled.width)
        val h = minOf(height, scaled.height)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return ArgbFrame(w, h, pixels)
    }

    /** The centre square of each photo at full resolution, side by side, labelled. */
    private fun writeCrops(ours: Uri, theirs: Uri, theirsName: String, file: File) {
        val left = centre(ours)
        val right = centre(theirs)
        val out = createBitmap(CROP * 2 + GAP, CROP + LABEL_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(left, 0f, LABEL_HEIGHT.toFloat(), null)
        canvas.drawBitmap(right, (CROP + GAP).toFloat(), LABEL_HEIGHT.toFloat(), null)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = LABEL_TEXT
        }
        canvas.drawText("PresetCam", LABEL_INSET, LABEL_BASELINE, paint)
        canvas.drawText(theirsName.take(MAX_LABEL), CROP + GAP + LABEL_INSET, LABEL_BASELINE, paint)
        FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.JPEG, CROP_QUALITY, it) }
        left.recycle()
        right.recycle()
        out.recycle()
    }

    private fun centre(uri: Uri): Bitmap {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Photo could not be opened")
        val region = stream.use { input ->
            val decoder = regionDecoder(input) ?: throw IOException("Photo could not be read")
            try {
                val side = minOf(CROP, decoder.width, decoder.height)
                val x = (decoder.width - side) / 2
                val y = (decoder.height - side) / 2
                decoder.decodeRegion(Rect(x, y, x + side, y + side), null) ?: throw IOException("Photo crop could not be decoded")
            } finally {
                decoder.recycle()
            }
        }
        val rotation = rotation(uri)
        if (rotation == 0) return region
        val rotated = Bitmap.createBitmap(region, 0, 0, region.width, region.height, Matrix().apply { postRotate(rotation.toFloat()) }, false)
        if (rotated !== region) region.recycle()
        return rotated
    }

    private fun regionDecoder(input: InputStream): BitmapRegionDecoder? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BitmapRegionDecoder.newInstance(input)
        } else {
            @Suppress("DEPRECATION")
            BitmapRegionDecoder.newInstance(input, false)
        }

    private fun rotation(uri: Uri): Int = context.contentResolver.openInputStream(uri)?.use {
        ExifInterface(it).rotationDegrees
    } ?: 0

    private fun displayName(uri: Uri): String? = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }

    companion object {
        const val DIR: String = "probe/compare"
        private const val MEASURE_WIDTH: Int = 2400
        private const val CROP: Int = 640
        private const val GAP: Int = 8
        private const val LABEL_HEIGHT: Int = 48
        private const val LABEL_TEXT: Float = 30f
        private const val LABEL_INSET: Float = 12f
        private const val LABEL_BASELINE: Float = 36f
        private const val MAX_LABEL: Int = 32
        private const val CROP_QUALITY: Int = 95
        private const val QUARTER: Int = 90
        private const val THREE_QUARTERS: Int = 270
        private val JSON: Json = Json {
            prettyPrint = true
            encodeDefaults = true
        }
    }
}
