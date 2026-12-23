package com.presetcam.processing

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Document scan mode. Google's on-device scanner (Play services) finds the page edges, flattens
 * and cleans each page, and lets the person retake, reorder and crop. PresetCam keeps the pages
 * as JPEGs in its own Scans folder, so they show in the gallery, and the PDF in Documents.
 * Nothing leaves the phone.
 */
object DocumentScans {

    const val PAGE_FOLDER: String = "Pictures/PresetCam/Scans"
    const val PDF_FOLDER: String = "Documents/PresetCam"
    const val PAGE_LIMIT: Int = 30

    data class Saved(val pages: Int, val pdf: Boolean) {
        val message: String
            get() = when {
                pages == 0 && !pdf -> "The scan could not be saved"
                pages == 0 -> "Scan saved as a PDF in Documents"
                else -> (if (pages == 1) "Scanned 1 page" else "Scanned $pages pages") + if (pdf) ", PDF saved in Documents" else ""
            }
    }

    fun options(): GmsDocumentScannerOptions = GmsDocumentScannerOptions.Builder()
        .setGalleryImportAllowed(true)
        .setPageLimit(PAGE_LIMIT)
        .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG, GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        .build()

    /** "Scan 2026-12-23 21.40.05" and, for several pages, " p2" after it. */
    fun baseName(at: Long): String =
        "Scan " + SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(Date(at))

    fun pageName(base: String, index: Int, count: Int): String =
        if (count <= 1) "$base.jpg" else "$base p${index + 1}.jpg"

    suspend fun save(context: Context, result: GmsDocumentScanningResult, at: Long = System.currentTimeMillis()): Saved =
        withContext(Dispatchers.IO) {
            val base = baseName(at)
            val pages = result.pages.orEmpty()
            var saved = 0
            pages.forEachIndexed { i, page ->
                if (copy(context, page.imageUri, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, pageName(base, i, pages.size), "image/jpeg", PAGE_FOLDER)) saved++
            }
            val pdf = result.pdf?.let { copy(context, it.uri, MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), "$base.pdf", "application/pdf", PDF_FOLDER) } ?: false
            Saved(saved, pdf)
        }

    private fun copy(context: Context, from: Uri, collection: Uri, name: String, mime: String, folder: String): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return false
        val ok = runCatching {
            resolver.openInputStream(from)?.use { input ->
                resolver.openOutputStream(target)?.use { output -> input.copyTo(output) } ?: error("no output")
            } ?: error("no input")
        }.isSuccess
        if (!ok) {
            runCatching { resolver.delete(target, null, null) }
            return false
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        runCatching { resolver.update(target, values, null, null) }
        return true
    }
}
