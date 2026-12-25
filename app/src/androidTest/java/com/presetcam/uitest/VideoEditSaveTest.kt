package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.domain.videoedit.VideoAspect
import com.presetcam.domain.videoedit.VideoGrade
import com.presetcam.processing.VideoExporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The video editor's Save (R 1.23.22, "Video edit save dont work"): every kind of edit the editor
 * makes is saved through [VideoExporter], the same code the Save button runs, from a short video
 * made here. Each case must come back Saved, give a file that plays (a frame can be read from it)
 * and has about the expected length; the vignette case must also show darker corners.
 * Results go to the instrumentation output as "video-save".
 */
@RunWith(AndroidJUnit4::class)
@UnstableApi
class VideoEditSaveTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private class Case(val name: String, val edit: (Long) -> QuickVideoEdit, val check: ((Bitmap) -> String?)? = null)

    @Test
    fun everyKindOfEditSaves() {
        val source = makeSource()
        val sourceUri = Uri.fromFile(source)
        val durationMs = MediaMetadataRetriever().run {
            setDataSource(source.absolutePath)
            val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            release()
            d
        }
        assertTrue("source video has a length ($durationMs ms)", durationMs > 1_000)

        val cases = listOf(
            Case("trim", { QuickVideoEdit(it).withStart(500).withEnd(2_500) }),
            Case("speed 2x", { QuickVideoEdit(it).withSpeed(2f) }),
            Case("no sound", { QuickVideoEdit(it, muted = true) }),
            Case("rotate", { QuickVideoEdit(it).rotated() }),
            Case("crop 1:1", { QuickVideoEdit(it, aspect = VideoAspect.SQUARE) }),
            Case("colour", { QuickVideoEdit(it, grade = VideoGrade(warmth = 0.5f, saturation = 0.3f, exposure = 0.3f)) }),
            Case("brightness", { QuickVideoEdit(it, grade = VideoGrade(brightness = 0.5f)) }),
            Case("sharpen", { QuickVideoEdit(it, grade = VideoGrade(sharpen = 1f)) }),
            Case("grain", { QuickVideoEdit(it, grade = VideoGrade(grain = 1f)) }),
            Case("vignette", { QuickVideoEdit(it, grade = VideoGrade(vignette = -1f)) }, ::darkerCorners),
            Case("everything", {
                QuickVideoEdit(it, muted = false, aspect = VideoAspect.PORTRAIT,
                    grade = VideoGrade(contrast = 0.3f, warmth = 0.2f, brightness = 0.2f, sharpen = 0.5f, vignette = -0.5f, grain = 0.4f))
                    .withStart(300).withSpeed(1.5f).rotated()
            }),
        )

        val exporter = VideoExporter(context, DiagnosticsLog(context))
        val results = mutableListOf<String>()
        val failures = mutableListOf<String>()
        val saved = mutableListOf<Uri>()
        cases.forEach { c ->
            val edit = c.edit(durationMs)
            val started = System.currentTimeMillis()
            val outcome = runBlocking { exporter.export(sourceUri, "selftest-${c.name.replace(' ', '-')}.mp4", edit) }
            val took = System.currentTimeMillis() - started
            when (outcome) {
                is VideoExporter.Outcome.Failed -> {
                    results += "${c.name}: FAILED ${outcome.reason} (${took} ms)"
                    failures += "${c.name}: ${outcome.reason}"
                }
                is VideoExporter.Outcome.Saved -> {
                    saved += outcome.uri
                    val r = MediaMetadataRetriever()
                    val problem = try {
                        r.setDataSource(context, outcome.uri)
                        val length = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        val frame = r.getFrameAtTime(200_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        when {
                            frame == null -> "no frame can be read"
                            kotlin.math.abs(length - edit.outputMs) > 600 -> "length $length ms, expected about ${edit.outputMs} ms"
                            else -> c.check?.invoke(frame)
                        }
                    } catch (e: RuntimeException) {
                        "can't be opened: ${e.message}"
                    } finally {
                        r.release()
                    }
                    results += "${c.name}: ${problem ?: "ok"} (${took} ms)"
                    if (problem != null) failures += "${c.name}: $problem"
                }
            }
        }
        instrumentation.sendStatus(0, Bundle().apply { putString("video-save", results.joinToString("; ")) })
        saved.forEach { runCatching { context.contentResolver.delete(it, null, null) } }
        source.delete()
        if (failures.isNotEmpty()) fail("Video saves failed: ${failures.joinToString("; ")}")
    }

    /** Corners at least a little darker than the middle, as a vignette of -1 makes them. */
    private fun darkerCorners(frame: Bitmap): String? {
        fun luma(x: Int, y: Int): Double {
            val c = frame.getPixel(x.coerceIn(0, frame.width - 1), y.coerceIn(0, frame.height - 1))
            return 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        }
        val mid = luma(frame.width / 2, frame.height / 2)
        val corner = (luma(4, 4) + luma(frame.width - 5, 4) + luma(4, frame.height - 5) + luma(frame.width - 5, frame.height - 5)) / 4
        return if (corner < mid - 10) null else "corners not darker (middle ${mid.toInt()}, corners ${corner.toInt()})"
    }

    /** A 3 s 1280x720 video of a grey card with a pattern, made from a picture by Transformer. */
    private fun makeSource(): File {
        val dir = File(context.cacheDir, "video-save-test").apply { mkdirs() }
        val png = File(dir, "card.png")
        val bitmap = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.rgb(128, 128, 128))
            val paint = Paint().apply { color = Color.rgb(200, 90, 60); strokeWidth = 6f }
            for (x in 0 until 1280 step 80) drawLine(x.toFloat(), 0f, x.toFloat() + 200f, 720f, paint)
            paint.color = Color.WHITE
            paint.textSize = 72f
            drawText("Lumora", 480f, 380f, paint)
        }
        png.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val out = File(dir, "source.mp4").apply { delete() }
        val item = MediaItem.Builder().setUri(Uri.fromFile(png)).setImageDurationMs(3_000).build()
        val edited = EditedMediaItem.Builder(item).setFrameRate(30).build()
        val composition = Composition.Builder(EditedMediaItemSequence.withVideoFrom(listOf(edited))).build()
        val done = CountDownLatch(1)
        var error: String? = null
        instrumentation.runOnMainSync {
            Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) = done.countDown()
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        error = "${exportException.errorCodeName} ${exportException.message}"
                        done.countDown()
                    }
                })
                .build()
                .start(composition, out.absolutePath)
        }
        assertTrue("making the source video took too long", done.await(120, TimeUnit.SECONDS))
        error?.let { fail("couldn't make the source video: $it") }
        return out
    }
}
