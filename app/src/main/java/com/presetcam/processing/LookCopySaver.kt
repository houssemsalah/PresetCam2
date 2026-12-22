package com.presetcam.processing

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Save copy" for a look picked by swiping on a taken photo (UX analysis §B8 and §F12). The
 * original is never written: its bytes are copied into a new photo in Pictures/PresetCam (so the
 * EXIF, location and Ultra HDR gain map come along), and the copy then goes through the same full
 * resolution pipeline as a capture ([PhotoFilter], GPU with the CPU twin as fallback), which
 * grades it in place and tags it with the look and its strength, e.g. "Warm film 60 %".
 */
class LookCopySaver(context: Context, private val diagnostics: DiagnosticsLog) {
    private val app = context.applicationContext
    private val filter by lazy { PhotoFilter(app, diagnostics) }

    sealed interface Outcome {
        data class Saved(val uri: Uri, val note: String?) : Outcome
        data class Failed(val reason: String) : Outcome
    }

    /**
     * Saves [original] with [look] at [strength] (0..1; the slider only lowers a look) as a new
     * photo. [label] is what the EXIF records, e.g. "Warm film 60 %".
     */
    suspend fun save(original: Uri, look: Look, strength: Float, label: String, protectSkin: Boolean = true): Outcome {
        val grade = gradeFor(look, strength, protectSkin)
            ?: return Outcome.Failed("Original has nothing to save")
        val copy = try {
            copyOriginal(original)
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Copy not created: ${e.message.orEmpty()}")
            return Outcome.Failed(e.message ?: "Could not create the copy")
        }
        return try {
            when (val result = filter.apply(copy, grade, presetName = "look $label")) {
                is PhotoFilter.Result.Processed -> {
                    publish(copy)
                    Outcome.Saved(copy, result.note)
                }
                is PhotoFilter.Result.Skipped -> {
                    discard(copy)
                    Outcome.Failed(result.reason)
                }
            }
        } catch (e: Exception) {
            discard(copy)
            diagnostics.warn(TAG, "Look copy failed: ${e.message.orEmpty()}")
            Outcome.Failed(e.message ?: "Could not save the copy")
        }
    }

    /** A new pending photo holding the original's exact bytes. */
    private suspend fun copyOriginal(original: Uri): Uri = withContext(Dispatchers.IO) {
        val resolver = app.contentResolver
        val name = "PC_LOOK_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("The gallery refused the new photo")
        try {
            val input = resolver.openInputStream(original) ?: error("The photo could not be read")
            input.use { src ->
                val out = resolver.openOutputStream(uri) ?: error("Could not write the new photo")
                out.use { src.copyTo(it) }
            }
        } catch (e: Exception) {
            discard(uri)
            throw e
        }
        uri
    }

    private suspend fun publish(uri: Uri) = withContext(Dispatchers.IO) {
        runCatching {
            app.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }
    }

    private suspend fun discard(uri: Uri) = withContext(Dispatchers.IO) {
        runCatching { app.contentResolver.delete(uri, null, null) }
    }

    companion object {
        private const val TAG = "LookCopy"

        /** The full grade for [look] at [strength] (clamped to 0..1), or null when it changes nothing. */
        fun gradeFor(look: Look, strength: Float, protectSkin: Boolean = true): GradeParams? {
            if (look == Look.NONE) return null
            val k = if (strength.isNaN()) 1f else strength.coerceIn(0f, 1f)
            if (k <= 0f) return null
            return GradeParams.combine(look, FilterSettings(intensity = k), protectSkin).takeIf { !it.isIdentity }
        }
    }
}
