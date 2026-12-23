package com.presetcam.data

import android.content.Context
import android.net.Uri
import com.presetcam.domain.develop.CopiedEdits
import com.presetcam.domain.develop.PhotoDocument
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Keeps each photo's edits (settings, history and versions) in a small file of its own inside
 * the app, named after the photo's address. The photo itself is never written to, so the
 * original stays untouched and reopening it brings every slider back where it was.
 */
class EditStore(context: Context) {
    private val dir = File(context.filesDir, DIR)

    suspend fun load(uri: Uri): PhotoDocument? = withContext(Dispatchers.IO) {
        val file = fileFor(uri)
        if (!file.exists()) return@withContext null
        runCatching { JSON.decodeFromString(PhotoDocument.serializer(), file.readText()) }.getOrNull()
    }

    suspend fun save(uri: Uri, document: PhotoDocument) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val file = fileFor(uri)
        if (document.entries.size == 1 && document.versions.isEmpty() && document.look == null) {
            file.delete()
            return@withContext
        }
        val temp = File(dir, "${file.name}.tmp")
        temp.writeText(JSON.encodeToString(PhotoDocument.serializer(), document))
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
        trim()
    }

    /** The edits last copied with Copy edits, kept so they can be pasted after the app restarts. */
    suspend fun loadCopied(): CopiedEdits? = withContext(Dispatchers.IO) {
        val file = File(dir.parentFile, COPIED_FILE)
        if (!file.exists()) return@withContext null
        runCatching { JSON.decodeFromString(CopiedEdits.serializer(), file.readText()) }.getOrNull()
    }

    suspend fun saveCopied(copied: CopiedEdits) = withContext(Dispatchers.IO) {
        runCatching { File(dir.parentFile, COPIED_FILE).writeText(JSON.encodeToString(CopiedEdits.serializer(), copied)) }
    }

    private fun trim() {
        val files = dir.listFiles { f -> f.name.endsWith(".json") } ?: return
        if (files.size <= MAX_DOCUMENTS) return
        files.sortedByDescending { it.lastModified() }.drop(MAX_DOCUMENTS).forEach { it.delete() }
    }

    private fun fileFor(uri: Uri): File = File(dir, key(uri.toString()) + ".json")

    companion object {
        /** Apart from the edit reports, which the app trims on its own. */
        const val DIR: String = "edit-documents"
        private const val MAX_DOCUMENTS = 500
        private const val COPIED_FILE = "copied-edits.json"
        private val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        fun key(address: String): String =
            MessageDigest.getInstance("SHA-256").digest(address.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
    }
}
