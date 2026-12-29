package com.presetcam.processing

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.ModelStore
import com.presetcam.data.EditStore
import com.presetcam.data.StyleRepository
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.Look
import com.presetcam.domain.develop.CopiedEdits
import com.presetcam.domain.develop.EditPaste
import com.presetcam.domain.develop.EditState
import com.presetcam.domain.develop.PhotoDocument
import com.presetcam.ui.editor.EditorLookMath
import com.presetcam.ui.editor.EditorLookRender
import com.presetcam.ui.editor.LookChoice
import com.presetcam.ui.editor.crop.GeometryBitmap
import kotlinx.coroutines.CancellationException

/**
 * Pastes copied edits onto several photos at once, as Lightroom's batch paste and One UI's
 * Gallery do. Each photo keeps its own crop, retouching and masks; its edit history gains one
 * "Paste edits" step, so the editor can still take it back, and a developed copy is saved beside
 * the original, which is never changed.
 *
 * A photo that already carries retouching or AI steps only gets the history step: those steps
 * need the editor's face checks to render, so the copy is saved when the photo is opened there.
 */
class BatchEditor(private val context: Context, private val diagnostics: DiagnosticsLog) {

    /** How a batch went, for the gallery's message. */
    data class Outcome(val saved: Int, val historyOnly: Int, val failed: Int) {
        val message: String
            get() = buildList {
                if (saved > 0) add("Saved $saved edited ${if (saved == 1) "copy" else "copies"} in Pictures/Lumora")
                if (historyOnly > 0) add("$historyOnly with retouching: open ${if (historyOnly == 1) "it" else "them"} in the editor to save")
                if (failed > 0) add("$failed could not be edited")
            }.joinToString(". ").ifEmpty { "Nothing to paste" }
    }

    suspend fun paste(uris: List<Uri>, copied: CopiedEdits, progress: (done: Int, total: Int) -> Unit = { _, _ -> }): Outcome {
        val engine = DevelopEngine(diagnostics)
        val store = ModelStore(context, diagnostics)
        val editor = PhotoEditor(context, store, DeviceProfiler(context), diagnostics)
        val edits = EditStore(context)
        var saved = 0
        var historyOnly = 0
        var failed = 0
        try {
            engine.start()
            uris.forEachIndexed { index, uri ->
                progress(index, uris.size)
                try {
                    if (pasteOne(uri, copied, engine, editor, edits)) saved++ else historyOnly++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed++
                    diagnostics.warn(TAG, "Batch paste failed on one photo: ${e.message}")
                } catch (e: OutOfMemoryError) {
                    failed++
                    diagnostics.warn(TAG, "Batch paste ran out of memory on one photo")
                }
            }
            progress(uris.size, uris.size)
        } finally {
            runCatching { editor.close() }
            runCatching { engine.close() }
        }
        return Outcome(saved, historyOnly, failed)
    }

    /** The look to draw for [state]: its look, or its imported .cube style with the table read (R-053). */
    private suspend fun lookOf(state: EditState): LookChoice {
        val id = state.lut ?: return LookChoice(state.look ?: Look.NONE, state.lookStrength).clamped()
        val repository = StyleRepository.get(context)
        val style = runCatching { repository.load() }.getOrNull()?.firstOrNull { it.id == id }
        val table = style?.let { runCatching { repository.lut(it) }.getOrNull() }
        if (table == null) diagnostics.warn(TAG, "Pasted .cube style is gone; pasted without it")
        return LookChoice(Look.NONE, state.lookStrength, lutId = id, lutName = style?.name, lut = table).clamped()
    }

    /** True when a copy was saved, false when only the history step was added. */
    private suspend fun pasteOne(uri: Uri, copied: CopiedEdits, engine: DevelopEngine, editor: PhotoEditor, edits: EditStore): Boolean {
        val document = edits.load(uri) ?: PhotoDocument()
        val current = document.current
        // R-036: a copied look comes along, so the saved copy matches what the editor shows.
        val next = EditPaste.apply(current, copied)
        val settings = next.settings
        val look = lookOf(next)
        edits.save(uri, document.commit("Paste edits", next, System.currentTimeMillis()))
        if (current.steps.isNotEmpty()) return false

        val full = editor.load(uri)
        var developed: Bitmap = full
        var framed: Bitmap = full
        try {
            if (!settings.isDefault) {
                // The guides come from a preview-sized copy, as in the editor, so the batch matches what it would save.
                val small = editor.downscale(full, GUIDE_LONG_SIDE)
                val read = engine.analyse(small)
                // Dehaze's skin guard, read on the same preview-sized copy as the editor reads it,
                // so a pasted Dehaze holds people's skin as the editor's save does.
                val analysis = if (settings[com.presetcam.domain.develop.DevelopParam.DEHAZE] > 0f) {
                    val guard = try {
                        editor.dehazeSkinGuard(small, editor.findFaces(small))
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        diagnostics.warn(TAG, "Dehaze skin guard unavailable: ${e.message.orEmpty()}")
                        null
                    }
                    read.withSkinGuard(guard)
                } else {
                    read
                }
                if (small !== full) small.recycle()
                developed = engine.develop(full, settings, analysis, full.width, full.height, tile = SAVE_TILE, geometry = next.geometry)
            }
            val cropped = GeometryBitmap.apply(developed, next.geometry)
            framed = EditorLookRender.apply(cropped, look)
            if (cropped !== framed && cropped !== developed) cropped.recycle()
            val summary = "Lumora edits: " + listOfNotNull(
                settings.summary().takeIf { it.isNotEmpty() },
                "Crop & rotate".takeIf { !GeometryBitmap.isIdentity(next.geometry) },
                EditorLookMath.label(look.copy(strength = EditorLookMath.FULL)).takeIf { look.active },
            ).joinToString(", ")
            editor.saveCopy(framed, uri, summary)
            return true
        } finally {
            if (framed !== developed && framed !== full) framed.recycle()
            if (developed !== full) developed.recycle()
            full.recycle()
        }
    }

    private companion object {
        const val TAG = "BatchEdit"
        const val GUIDE_LONG_SIDE = 2048
        const val SAVE_TILE = 1024
    }
}
