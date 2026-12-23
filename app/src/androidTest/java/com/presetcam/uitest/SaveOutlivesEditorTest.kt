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
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.ui.editor.EditorViewModel
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Leaving the editor while a save runs must not lose the save (R-066). Before, the save ran in
 * the editor's own scope, so closing the screen cancelled it and no copy appeared, with no word.
 * The test opens a 12 MP photo, makes one edit, presses Save and closes the editor at once, then
 * waits for the copy to reach the gallery.
 */
@RunWith(AndroidJUnit4::class)
class SaveOutlivesEditorTest {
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
            put(MediaStore.MediaColumns.DISPLAY_NAME, "save-outlives-${System.currentTimeMillis()}")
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

    @Test
    fun aSaveFinishesAfterTheEditorCloses() {
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample")
        val source = Bitmap.createScaledBitmap(sample.bitmap, 4000, 3000, true)
        val original = insertOriginal(source)
        source.recycle()
        var saved: Uri? = null
        val store = ViewModelStore()
        try {
            lateinit var vm: EditorViewModel
            onMain {
                vm = ViewModelProvider(store, EditorViewModel.factory(context, DiagnosticsLog(context)))[EditorViewModel::class.java]
                vm.open(original)
            }
            waitUntil("photo open", 90_000) { vm.state.value.preview != null && vm.state.value.busy == null }
            onMain { vm.setSlider(DevelopParam.EXPOSURE, 0.4f) }
            waitUntil("edit drawn", 30_000) { vm.state.value.edited && vm.state.value.busy == null }
            val since = System.currentTimeMillis() / 1000 - 2
            val pressed = SystemClock.elapsedRealtime()
            // Save, then close the editor straight away, as pressing Back after Save does.
            onMain {
                vm.save()
                store.clear()
            }
            val end = SystemClock.elapsedRealtime() + 120_000
            while (saved == null && SystemClock.elapsedRealtime() < end) {
                saved = newestEdit(since)
                if (saved == null) SystemClock.sleep(250)
            }
            send("save-outlives", if (saved != null) "copy in the gallery ${SystemClock.elapsedRealtime() - pressed} ms after Save and close" else "no copy after 120 s")
            assertNotNull("The save was lost when the editor closed", saved)
        } finally {
            onMain { store.clear() }
            saved?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            runCatching { context.contentResolver.delete(original, null, null) }
        }
    }
}
