package com.presetcam.data

import android.content.Context
import android.net.Uri
import com.presetcam.domain.develop.PhotoDocument
import com.presetcam.domain.storage.DamagedFiles
import com.presetcam.domain.storage.EditKey
import com.presetcam.domain.storage.EditRetention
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
        // Edits saved before R-032 sit under the photo's raw address.
        val file = fileFor(uri).takeIf { it.exists() } ?: legacyFileFor(uri)?.takeIf { it.exists() } ?: return@withContext null
        runCatching { JSON.decodeFromString(PhotoDocument.serializer(), file.readText()) }.getOrElse {
            // Unreadable (cut short, or written by a newer version): keep it aside, or the next
            // save would replace every setting and version with a blank document (R-033).
            DamagedFiles.setAside(file)
            null
        }
    }

    suspend fun save(uri: Uri, document: PhotoDocument) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val file = fileFor(uri)
        val legacy = legacyFileFor(uri)
        if (document.entries.size == 1 && document.versions.isEmpty() && document.look == null) {
            file.delete()
            legacy?.delete()
            return@withContext
        }
        val temp = File(dir, "${file.name}.tmp")
        temp.writeText(JSON.encodeToString(PhotoDocument.serializer(), document))
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
        legacy?.delete()
        trim()
    }

    private fun trim() {
        val files = dir.listFiles { f -> f.name.endsWith(".json") } ?: return
        val stale = EditRetention.toRemove(files.map { EditRetention.Doc(it.name, it.length(), it.lastModified()) })
        if (stale.isEmpty()) return
        val names = stale.toSet()
        files.filter { it.name in names }.forEach { it.delete() }
    }

    private fun fileFor(uri: Uri): File = File(dir, key(EditKey.canonical(uri.toString())) + ".json")

    private fun legacyFileFor(uri: Uri): File? {
        val raw = uri.toString()
        return if (EditKey.canonical(raw) == raw) null else File(dir, key(raw) + ".json")
    }

    companion object {
        /** Apart from the edit reports, which the app trims on its own. */
        const val DIR: String = "edit-documents"
        private val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        fun key(address: String): String =
            MessageDigest.getInstance("SHA-256").digest(address.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
    }
}
