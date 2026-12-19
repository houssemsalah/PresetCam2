package com.presetcam.uitest

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Where the tests put what they want a person (or Claude) to look at: screenshots, before/after
 * pairs and contact sheets, plus a summary of checks. The CI job pulls the whole folder from
 * /sdcard/Android/data/<app>/files/ui-gallery and publishes it.
 */
object Gallery {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    /** The app under test: its external files are readable by adb without root. */
    val target: Context get() = instrumentation.targetContext

    /** The test APK, which carries the sample photos in its assets. */
    private val testContext: Context get() = instrumentation.context

    fun dir(section: String): File =
        File(requireNotNull(target.getExternalFilesDir(null)) { "No external files dir" }, "ui-gallery/$section").apply { mkdirs() }

    fun save(section: String, name: String, bitmap: Bitmap, quality: Int = 90): File {
        val file = File(dir(section), "$name.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        return file
    }

    /** One line in the section's summary.md, read by the CI job and by whoever reviews the run. */
    fun note(section: String, line: String) {
        File(dir(section), "summary.md").appendText(line + "\n")
    }

    /** Sample photos bundled with the tests, plus any the CI job downloaded into samples/extra. */
    fun samples(): List<Sample> {
        val assets = testContext.assets
        val bundled = assets.list("samples").orEmpty().filter { it.endsWith(".png") || it.endsWith(".jpg") }.map { "samples/$it" }
        val extra = assets.list("samples/extra").orEmpty().filter { it.endsWith(".png") || it.endsWith(".jpg") }.map { "samples/extra/$it" }
        return (bundled + extra).mapNotNull { path ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_SAMPLE_SIDE) sampleSize *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: return@mapNotNull null
            Sample(path.substringAfterLast('/').substringBeforeLast('.'), bitmap.copy(Bitmap.Config.ARGB_8888, true))
        }
    }

    class Sample(val name: String, val bitmap: Bitmap)

    /** Downloaded portraits can be 20+ MP; a phone-sized 12 MP-ish photo is enough here. */
    private const val MAX_SAMPLE_SIDE = 3000

    /** [bitmap] no longer than [longSide] on its long side. */
    fun fit(bitmap: Bitmap, longSide: Int): Bitmap {
        val k = min(1f, longSide.toFloat() / max(bitmap.width, bitmap.height))
        if (k >= 1f) return bitmap
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).roundToInt(), (bitmap.height * k).roundToInt(), true)
    }

    /** Images side by side with a caption over each, all scaled to the same height. */
    fun row(items: List<Pair<String, Bitmap>>, height: Int = 720): Bitmap {
        val scaled = items.map { (label, b) ->
            val w = (b.width * height.toFloat() / b.height).roundToInt().coerceAtLeast(1)
            label to Bitmap.createScaledBitmap(b, w, height, true)
        }
        val gap = 8
        val out = Bitmap.createBitmap(scaled.sumOf { it.second.width } + gap * (scaled.size - 1), height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        var x = 0
        scaled.forEach { (label, b) ->
            canvas.drawBitmap(b, x.toFloat(), 0f, null)
            caption(canvas, label, x.toFloat(), 0f)
            x += b.width + gap
        }
        return out
    }

    /** A grid of captioned tiles, [columns] wide, each tile [tile] px on its long side. */
    fun grid(items: List<Pair<String, Bitmap>>, columns: Int, tile: Int = 480): Bitmap {
        val first = items.first().second
        val k = tile.toFloat() / max(first.width, first.height)
        val tw = (first.width * k).roundToInt()
        val th = (first.height * k).roundToInt()
        val rows = (items.size + columns - 1) / columns
        val gap = 6
        val out = Bitmap.createBitmap(columns * tw + (columns - 1) * gap, rows * th + (rows - 1) * gap, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        items.forEachIndexed { i, (label, b) ->
            val x = (i % columns) * (tw + gap)
            val y = (i / columns) * (th + gap)
            canvas.drawBitmap(b, null, Rect(x, y, x + tw, y + th), Paint(Paint.FILTER_BITMAP_FLAG))
            caption(canvas, label, x.toFloat(), y.toFloat())
        }
        return out
    }

    private fun caption(canvas: Canvas, text: String, x: Float, y: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        }
        val bg = Paint().apply { color = Color.argb(170, 0, 0, 0) }
        val w = paint.measureText(text)
        canvas.drawRect(RectF(x, y, x + w + 16f, y + 38f), bg)
        canvas.drawText(text, x + 8f, y + 28f, paint)
    }

    /** A crop of [bitmap] around [box] (x, y, w, h in pixels), padded by [pad] of the box size. */
    fun crop(bitmap: Bitmap, box: RectF, pad: Float = 0.25f): Bitmap {
        val px = box.width() * pad
        val py = box.height() * pad
        val left = (box.left - px).roundToInt().coerceIn(0, bitmap.width - 1)
        val top = (box.top - py).roundToInt().coerceIn(0, bitmap.height - 1)
        val right = (box.right + px).roundToInt().coerceIn(left + 1, bitmap.width)
        val bottom = (box.bottom + py).roundToInt().coerceIn(top + 1, bitmap.height)
        return Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    }

    /**
     * Mean absolute RGB difference (0..255) between [a] and [b] inside [inside] and outside it.
     * [b] is scaled to [a]'s size first. Used to check that a face tool changed the face and
     * left the rest of the photo alone.
     */
    fun diff(a: Bitmap, b: Bitmap, inside: RectF?): Pair<Double, Double> {
        val bb = if (b.width == a.width && b.height == a.height) b else Bitmap.createScaledBitmap(b, a.width, a.height, true)
        val step = max(1, max(a.width, a.height) / 512)
        var inSum = 0.0
        var inN = 0
        var outSum = 0.0
        var outN = 0
        var y = 0
        while (y < a.height) {
            var x = 0
            while (x < a.width) {
                val p = a.getPixel(x, y)
                val q = bb.getPixel(x, y)
                val d = (abs(Color.red(p) - Color.red(q)) + abs(Color.green(p) - Color.green(q)) + abs(Color.blue(p) - Color.blue(q))) / 3.0
                if (inside != null && inside.contains(x.toFloat(), y.toFloat())) {
                    inSum += d
                    inN++
                } else {
                    outSum += d
                    outN++
                }
                x += step
            }
            y += step
        }
        return (if (inN == 0) 0.0 else inSum / inN) to (if (outN == 0) 0.0 else outSum / outN)
    }

    fun fmt(v: Double): String = String.format(java.util.Locale.US, "%.2f", v)
}
