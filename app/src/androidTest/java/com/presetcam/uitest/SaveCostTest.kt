package com.presetcam.uitest

import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.ModelStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.processing.DevelopEngine
import com.presetcam.processing.PhotoEditor
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Where the time goes when an edited photo is saved (R-066), stage by stage, the way the editor's
 * save does it: open the full photo, develop it at full size in 1024 px tiles, then write the copy
 * (JPEG, EXIF, XMP, gallery). A bare JPEG encode is timed beside the write to show its share. Run
 * at 12 MP and 50 MP, the sizes the S25 Ultra shoots most. Results go out as "save-<size>".
 */
@RunWith(AndroidJUnit4::class)
class SaveCostTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = Gallery.target
    private val diagnostics = DiagnosticsLog(context)

    private fun send(key: String, text: String) = instrumentation.sendStatus(0, Bundle().apply { putString(key, text) })

    private inline fun <T> timed(block: () -> T): Pair<T, Long> {
        val started = SystemClock.elapsedRealtime()
        val value = block()
        return value to SystemClock.elapsedRealtime() - started
    }

    private fun insertOriginal(bitmap: Bitmap, name: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCamTest")
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        requireNotNull(resolver.openOutputStream(uri)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return uri
    }

    @Test
    fun savingAnEditedPhotoStageByStage() = runBlocking<Unit> {
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample")
        val editor = PhotoEditor(context, ModelStore(context, diagnostics), DeviceProfiler(context), diagnostics)
        val engine = DevelopEngine(diagnostics).also { it.start() }
        val settings = DevelopSettings.DEFAULT
            .with(DevelopParam.EXPOSURE, 0.4f).with(DevelopParam.HIGHLIGHTS, -60f).with(DevelopParam.SHADOWS, 45f)
            .with(DevelopParam.TEMPERATURE, 12f).with(DevelopParam.VIBRANCE, 30f).with(DevelopParam.CLARITY, 20f)
            .with(DevelopParam.SHARPENING, 50f).with(DevelopParam.VIGNETTE, -25f)
        val made = mutableListOf<Uri>()
        val lines = mutableListOf<String>()
        try {
            SIZES.forEach { (label, w, h) ->
                val source = Bitmap.createScaledBitmap(sample.bitmap, w, h, true)
                val original = insertOriginal(source, "save-cost-$label")
                made += original
                source.recycle()
                val (full, openMs) = timed { editor.load(original) }
                val small = Gallery.fit(full, 2048)
                val analysis = engine.analyse(small)
                small.recycle()
                val (developed, developMs) = timed { engine.develop(full, settings, analysis, full.width, full.height, tile = 1024) }
                full.recycle()
                val (encoded, encodeMs) = timed { ByteArrayOutputStream().also { developed.compress(Bitmap.CompressFormat.JPEG, 95, it) }.size() }
                val (saved, writeMs) = timed { editor.saveCopy(developed, original, "PresetCam edits: save cost test") }
                made += saved
                developed.recycle()
                val total = openMs + developMs + writeMs
                val line = "$label (${w}x$h): open $openMs ms, develop $developMs ms, write $writeMs ms (of which JPEG encode $encodeMs ms, ${encoded / 1_000_000} MB), total $total ms, develop on ${engine.mode}"
                lines += line
                send("save-$label", line)
            }
        } finally {
            made.forEach { runCatching { context.contentResolver.delete(it, null, null) } }
            editor.close()
            engine.close()
        }
        assertTrue("No size was measured", lines.size == SIZES.size)
    }

    private companion object {
        val SIZES = listOf(Triple("12MP", 4000, 3000), Triple("50MP", 8160, 6120))
    }
}
