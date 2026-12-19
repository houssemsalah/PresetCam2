package com.presetcam.data.backup

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.presetcam.BuildConfig
import com.presetcam.data.ConfigBundle
import com.presetcam.data.ConfigCodec
import com.presetcam.data.ConfigDecodeResult
import com.presetcam.data.EditStore
import com.presetcam.data.PresetCodec
import com.presetcam.data.PresetRepository
import com.presetcam.data.ProVideoRepository
import com.presetcam.data.SettingsRepository
import com.presetcam.data.StoredPresets
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.develop.PhotoDocument
import com.presetcam.domain.video.ProVideoSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** Which parts of a backup to bring back. [replacePresets] drops presets that are not in the backup. */
data class RestoreOptions(
    val presets: Boolean = true,
    val replacePresets: Boolean = false,
    val settings: Boolean = true,
    val proVideo: Boolean = true,
    val edits: Boolean = true,
    val care: Boolean = true,
)

sealed interface BackupResult {
    data class Saved(val manifest: BackupManifest) : BackupResult
    data class Failed(val message: String) : BackupResult
}

sealed interface RestoreResult {
    /** [refused]: presets left out because their settings contradict each other. */
    data class Restored(val summary: String, val refused: Int) : RestoreResult
    data class Failed(val message: String) : RestoreResult
}

/**
 * Backs up and restores everything the user built in PresetCam: presets (built-in edits and
 * their own), Camera Assistant settings, pro video settings, saved photo edits and battery care.
 *
 * Files go wherever the user picks in the system file picker (Storage Access Framework), so
 * Google Drive, a USB stick or the phone's own storage all work with no account code here. Every
 * restore first writes a safety copy of the current state to app storage, so the last restore
 * can be undone in one tap.
 */
class BackupManager(
    context: Context,
    private val resolver: ContentResolver,
    private val presets: PresetRepository,
    private val settings: SettingsRepository,
    private val proVideo: ProVideoRepository,
    private val care: CarePreferences,
    private val diagnostics: DiagnosticsLog,
) {
    private val editDir = File(context.filesDir, EditStore.DIR)
    private val safetyFile = File(File(context.filesDir, SAFETY_DIR), SAFETY_NAME)
    private val lock = Mutex()

    /** Collects the current state. */
    suspend fun gather(now: Long = System.currentTimeMillis()): BackupContents = withContext(Dispatchers.IO) {
        val stored = presets.stored()
        val assistant = settings.settings.first()
        val config = ConfigCodec.encode(
            ConfigBundle(
                exportedAtEpochMs = now,
                appVersion = BuildConfig.VERSION_NAME,
                builtInChanges = stored.overrides,
                presets = stored.custom,
                assistant = assistant,
            ),
        )
        val video = PresetCodec.json.encodeToString(ProVideoSettings.serializer(), proVideo.settings.first())
        val careJson = CarePreferences.encode(care.current().portable())
        val edits = readEdits()
        BackupContents(
            manifest = BackupManifest(
                createdAtEpochMs = now,
                appVersion = BuildConfig.VERSION_NAME,
                presets = stored.overrides.size + stored.custom.size,
                edits = edits.size,
                settings = true,
                proVideo = true,
            ),
            config = config,
            proVideo = video,
            care = careJson,
            edits = edits,
        )
    }

    /** Writes a backup to a file the user picked. */
    suspend fun backUp(target: Uri): BackupResult = lock.withLock {
        val contents = gather()
        val written = writeTo(target, contents)
        if (written != null) return@withLock BackupResult.Failed(written)
        care.update { it.copy(lastBackupMs = contents.manifest.createdAtEpochMs) }
        diagnostics.event(TAG, "Backed up ${contents.manifest.presets} presets and ${contents.manifest.edits} edits")
        BackupResult.Saved(contents.manifest)
    }

    /** Reads a backup the user picked, for the restore summary. Nothing is changed yet. */
    suspend fun inspect(source: Uri): BackupReadResult = withContext(Dispatchers.IO) {
        try {
            resolver.openInputStream(source)?.use { BackupArchive.read(it) } ?: BackupReadResult.Failure("Could not open the file")
        } catch (e: FileNotFoundException) {
            BackupReadResult.Failure("File not found")
        } catch (e: IOException) {
            BackupReadResult.Failure("Could not read the file: ${e.message.orEmpty()}")
        } catch (e: SecurityException) {
            BackupReadResult.Failure("No permission to read that file")
        }
    }

    /** Restores the chosen parts, after saving the current state so [undoLastRestore] can bring it back. */
    suspend fun restore(contents: BackupContents, options: RestoreOptions): RestoreResult = lock.withLock {
        val safety = try {
            withContext(Dispatchers.IO) {
                safetyFile.parentFile?.mkdirs()
                val temp = File(safetyFile.parentFile, "$SAFETY_NAME.tmp")
                temp.outputStream().use { BackupArchive.write(gather(), it) }
                if (!temp.renameTo(safetyFile)) {
                    safetyFile.delete()
                    temp.renameTo(safetyFile)
                }
            }
            true
        } catch (e: IOException) {
            diagnostics.error(TAG, "Could not write the safety copy before restoring", e)
            false
        }
        if (!safety) return@withLock RestoreResult.Failed("Phone storage is full: no room for the safety copy, so nothing was changed")
        apply(contents, options, exactEdits = false)
    }

    suspend fun canUndo(): Boolean = withContext(Dispatchers.IO) { safetyFile.isFile }

    /** Puts everything back as it was before the last restore. */
    suspend fun undoLastRestore(): RestoreResult = lock.withLock {
        val read = withContext(Dispatchers.IO) {
            if (!safetyFile.isFile) null else try {
                safetyFile.inputStream().use { BackupArchive.read(it) }
            } catch (e: IOException) {
                BackupReadResult.Failure("Could not read the safety copy")
            }
        } ?: return@withLock RestoreResult.Failed("There is no restore to undo")
        when (read) {
            is BackupReadResult.Failure -> RestoreResult.Failed(read.message)
            is BackupReadResult.Success -> {
                val result = apply(read.contents, RestoreOptions(replacePresets = true), exactEdits = true)
                if (result is RestoreResult.Restored) withContext(Dispatchers.IO) { safetyFile.delete() }
                if (result is RestoreResult.Restored) RestoreResult.Restored("Back to how it was before the restore", 0) else result
            }
        }
    }

    /**
     * Turns "Keep a backup up to date" on for [target] (keeping permission to write it after a
     * restart) and writes it at once, or turns it off when [target] is null.
     */
    suspend fun setAutoBackup(target: Uri?, name: String?): BackupResult? {
        val previous = care.current().autoBackupUri
        if (previous != null && previous != target?.toString()) {
            try {
                resolver.releasePersistableUriPermission(Uri.parse(previous), WRITE_FLAGS)
            } catch (e: SecurityException) {
                diagnostics.warn(TAG, "Kept permission for the old backup file was already gone")
            }
        }
        if (target == null) {
            care.update { it.copy(autoBackupUri = null, autoBackupName = null, lastFingerprint = null, lastAutoError = null) }
            return null
        }
        try {
            resolver.takePersistableUriPermission(target, WRITE_FLAGS)
        } catch (e: SecurityException) {
            return BackupResult.Failed("That place does not let PresetCam keep the file up to date; pick another folder")
        }
        care.update { it.copy(autoBackupUri = target.toString(), autoBackupName = name, lastFingerprint = null, lastAutoError = null) }
        return refreshAutoBackup(force = true)
    }

    /**
     * Rewrites the kept backup file when something changed since the last copy. Called when the
     * app starts and when Backup, sharing and battery closes. Returns null when nothing was due.
     */
    suspend fun refreshAutoBackup(force: Boolean = false): BackupResult? = lock.withLock {
        val state = care.current()
        val address = state.autoBackupUri ?: return@withLock null
        val contents = gather()
        val fingerprint = BackupArchive.fingerprint(contents)
        if (!force && fingerprint == state.lastFingerprint) return@withLock null
        val error = writeTo(Uri.parse(address), contents)
        if (error != null) {
            care.update { it.copy(lastAutoError = error) }
            diagnostics.warn(TAG, "Kept backup not updated: $error")
            return@withLock BackupResult.Failed(error)
        }
        val now = contents.manifest.createdAtEpochMs
        care.update { it.copy(lastAutoBackupMs = now, lastBackupMs = now, lastFingerprint = fingerprint, lastAutoError = null) }
        BackupResult.Saved(contents.manifest)
    }

    private suspend fun apply(contents: BackupContents, options: RestoreOptions, exactEdits: Boolean): RestoreResult {
        val done = mutableListOf<String>()
        var refused = 0
        val config = contents.config?.let { text ->
            when (val decoded = ConfigCodec.decode(text)) {
                is ConfigDecodeResult.Success -> decoded.config
                is ConfigDecodeResult.Failure -> return RestoreResult.Failed("The presets in this backup could not be read: ${decoded.message}")
            }
        }
        if (options.presets && config != null) {
            if (options.replacePresets) presets.replaceStored(StoredPresets())
            refused = presets.importAll(config.presets, config.builtInChanges).size
            val count = config.presetCount - refused
            done += if (count == 1) "1 preset" else "$count presets"
        }
        if (options.settings) {
            config?.assistant?.let { assistant ->
                settings.replace(assistant)
                done += "camera settings"
            }
        }
        if (options.proVideo) {
            contents.proVideo?.let(::decodeProVideo)?.let { restored ->
                proVideo.update { restored }
                done += "pro video settings"
            }
        }
        if (options.care) {
            contents.care?.let(CarePreferences::decode)?.let { restored ->
                care.update { it.copy(powerCare = restored.powerCare) }
                done += "battery care"
            }
        }
        if (options.edits) {
            val written = writeEdits(contents.edits, exact = exactEdits)
            if (written > 0) done += if (written == 1) "1 photo edit" else "$written photo edits"
        }
        diagnostics.event(TAG, "Restored ${done.joinToString()} (refused $refused, exactEdits=$exactEdits)")
        if (done.isEmpty()) return RestoreResult.Failed("Nothing to restore from the parts you picked")
        return RestoreResult.Restored("Restored " + joinWords(done), refused)
    }

    private fun decodeProVideo(text: String): ProVideoSettings? = try {
        PresetCodec.json.decodeFromString(ProVideoSettings.serializer(), text)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private suspend fun readEdits(): Map<String, String> = withContext(Dispatchers.IO) {
        val files = editDir.listFiles { f -> f.isFile && f.name.endsWith(JSON_SUFFIX) }.orEmpty()
        files.sortedByDescending { it.lastModified() }
            .asSequence()
            .mapNotNull { file ->
                val key = file.name.removeSuffix(JSON_SUFFIX)
                if (!BackupArchive.isEditKey(key) || file.length() > BackupArchive.MAX_ENTRY_BYTES) return@mapNotNull null
                try {
                    key to file.readText()
                } catch (e: IOException) {
                    null
                }
            }
            .take(BackupArchive.MAX_EDITS)
            .toMap()
    }

    /**
     * Writes photo edits: each one replaces the edit of the same photo, others stay. With [exact]
     * (undo), edits that are not in [edits] are removed, so the folder matches the safety copy.
     * Only documents that read back as a photo edit are written.
     */
    private suspend fun writeEdits(edits: Map<String, String>, exact: Boolean): Int = withContext(Dispatchers.IO) {
        editDir.mkdirs()
        var written = 0
        for ((key, text) in edits.entries.take(MAX_RESTORED_EDITS)) {
            if (!BackupArchive.isEditKey(key) || !isPhotoDocument(text)) continue
            val file = File(editDir, key + JSON_SUFFIX)
            val temp = File(editDir, "$key$JSON_SUFFIX.restore")
            try {
                temp.writeText(text)
                if (!temp.renameTo(file)) {
                    file.delete()
                    temp.renameTo(file)
                }
                written++
            } catch (e: IOException) {
                temp.delete()
                diagnostics.warn(TAG, "Could not restore one photo edit: ${e.message}")
            }
        }
        if (exact) {
            editDir.listFiles { f -> f.isFile && f.name.endsWith(JSON_SUFFIX) }.orEmpty()
                .filter { it.name.removeSuffix(JSON_SUFFIX) !in edits }
                .forEach { it.delete() }
        }
        written
    }

    private fun isPhotoDocument(text: String): Boolean = try {
        EDIT_JSON.decodeFromString(PhotoDocument.serializer(), text)
        true
    } catch (e: SerializationException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    }

    /** Writes [contents] to [target]; returns an error message, or null when it worked. */
    private suspend fun writeTo(target: Uri, contents: BackupContents): String? = try {
        withContext(Dispatchers.IO) {
            // Zip in memory first: a failure while zipping must not leave the user's old file truncated.
            val bytes = BackupArchive.toBytes(contents)
            val stream = resolver.openOutputStream(target, "wt") ?: throw IOException("No output stream")
            stream.use { it.write(bytes) }
        }
        null
    } catch (e: FileNotFoundException) {
        "The backup file is gone or was moved"
    } catch (e: IOException) {
        "Could not write the backup: ${e.message.orEmpty()}"
    } catch (e: SecurityException) {
        "No permission to write the backup file any more"
    }

    companion object {
        private const val TAG = "Backup"
        private const val SAFETY_DIR = "backups"
        private const val SAFETY_NAME = "before-restore.pcbackup"
        private const val JSON_SUFFIX = ".json"
        /** EditStore keeps the newest 500; restoring more would only be trimmed away. */
        private const val MAX_RESTORED_EDITS = 500
        private const val WRITE_FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        private val EDIT_JSON = Json { ignoreUnknownKeys = true }

        /** "a", "a and b", "a, b and c". */
        fun joinWords(parts: List<String>): String = when (parts.size) {
            0 -> ""
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
    }
}
