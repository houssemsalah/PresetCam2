package com.presetcam.uitest

import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.ai.ModelStore
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.edit.EditTool
import kotlinx.coroutines.runBlocking
import com.presetcam.ui.editor.EditorViewModel
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A save after an AI tool must not run the model on the whole photo again from the start
 * (R-066). The editor now runs the AI steps at full size in the background as soon as they are
 * added; the save waits for that run and adds the rest. The test adds AI denoise, waits for the
 * background run to finish, then saves, and checks the save took a fraction of the AI time and
 * used the prepared result.
 */
@RunWith(AndroidJUnit4::class)
class SavePreparedAiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = Gallery.target

    private fun send(key: String, text: String) = instrumentation.sendStatus(0, Bundle().apply { putString(key, text) })

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun waitUntil(what: String, timeoutMs: Long, check: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            var ok = false
            onMain { ok = check() }
            if (ok) return
            SystemClock.sleep(200)
        }
        error("Timed out waiting for $what")
    }

    private fun insertOriginal(bitmap: Bitmap): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "save-prepared-${System.currentTimeMillis()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCamTest")
        }
        val uri = requireNotNull(context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        requireNotNull(context.contentResolver.openOutputStream(uri)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return uri
    }

    /** The newest edited copy added since [sinceSeconds], or null. */
    private fun newestEdit(sinceSeconds: Long): Uri? {
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.MediaColumns.DATE_ADDED} >= ?"
        val args = arrayOf("PC_EDIT_%", sinceSeconds.toString())
        context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, args, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
            if (c.moveToFirst()) return Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0).toString())
        }
        return null
    }

    private fun lastMs(report: String, prefix: String): Long? =
        report.lineSequence().filter { prefix in it }.lastOrNull()?.let { Regex("$prefix (\\d+) ms").find(it)?.groupValues?.get(1)?.toLong() }

    @Test
    fun aSaveAfterAiUsesTheFullSizeRunStartedInTheBackground() {
        val diagnostics = DiagnosticsLog(context).also { it.clear() }
        val store = ModelStore(context, diagnostics)
        runBlocking {
            val ready = store.manifest(refresh = true) as? ModelStore.ManifestResult.Ready ?: error("Model list not ready")
            val denoise = ready.check.accepted.first { it.spec.task == ModelTask.DENOISE }
            if (!store.isInstalled(denoise)) store.download(denoise) { _, _ -> }
        }
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample")
        val source = Bitmap.createScaledBitmap(sample.bitmap, 800, 600, true)
        val original = insertOriginal(source)
        source.recycle()
        var saved: Uri? = null
        val vmStore = ViewModelStore()
        try {
            lateinit var vm: EditorViewModel
            onMain {
                vm = ViewModelProvider(vmStore, EditorViewModel.factory(context, diagnostics))[EditorViewModel::class.java]
                vm.refreshLibrary(false)
                vm.open(original)
            }
            waitUntil("photo open", 90_000) { vm.state.value.preview != null && vm.state.value.busy == null }
            waitUntil("denoise model listed", 60_000) { ModelTask.DENOISE in vm.state.value.installed }
            onMain { vm.openTool(EditTool.AI_DENOISE) }
            // The preview's own pace gives the whole photo's time (R-069), shown under the tool.
            waitUntil("denoise preview with its whole-photo time", 600_000) {
                vm.state.value.toolFailed || vm.state.value.toolNote?.contains("The whole photo takes") == true
            }
            val note = vm.state.value.toolNote.orEmpty()
            send("ai-time-note", note)
            assertTrue("No whole-photo time under AI denoise: $note", "The whole photo takes" in note)
            onMain { vm.applyTool() }
            waitUntil("full-size AI in the background", 900_000) { "Full-size AI ready" in diagnostics.report() }
            val aiMs = lastMs(diagnostics.report(), "Full-size AI ready in") ?: error("No AI time logged")
            val since = System.currentTimeMillis() / 1000 - 2
            val pressed = SystemClock.elapsedRealtime()
            onMain { vm.save() }
            val end = SystemClock.elapsedRealtime() + 300_000
            while (saved == null && SystemClock.elapsedRealtime() < end) {
                saved = newestEdit(since)
                if (saved == null) SystemClock.sleep(250)
            }
            val saveMs = SystemClock.elapsedRealtime() - pressed
            val used = "Save used the full-size AI result" in diagnostics.report()
            send("save-prepared", "AI denoise at full size in the background $aiMs ms; then Save to the gallery $saveMs ms; prepared result used: $used")
            assertNotNull("No copy saved", saved)
            assertTrue("The save did not use the prepared AI result", used)
            assertTrue("The save took $saveMs ms, not much less than the AI's $aiMs ms", saveMs < aiMs / 2 + 3_000)
        } finally {
            onMain { vmStore.clear() }
            saved?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            runCatching { context.contentResolver.delete(original, null, null) }
        }
    }
}
