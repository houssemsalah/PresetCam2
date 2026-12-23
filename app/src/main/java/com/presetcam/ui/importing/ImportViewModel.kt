package com.presetcam.ui.importing

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.PresetCamApp
import com.presetcam.data.ConfigTransfer
import com.presetcam.data.StyleRepository
import com.presetcam.data.TransferResult
import com.presetcam.domain.develop.DevelopAuto
import com.presetcam.domain.presetimport.DuplicateRules
import com.presetcam.domain.presetimport.DuplicateStatus
import com.presetcam.domain.presetimport.ImportArchive
import com.presetcam.domain.presetimport.ImportChoice
import com.presetcam.domain.presetimport.ImportItem
import com.presetcam.domain.presetimport.ImportSource
import com.presetcam.domain.presetimport.LightroomPresetImporter
import com.presetcam.domain.presetimport.ReviewItem
import com.presetcam.domain.presetimport.SkippedFile
import com.presetcam.domain.presetimport.StyleApply
import com.presetcam.domain.presetimport.StyleCandidate
import com.presetcam.domain.presetimport.StyleGroup
import com.presetcam.domain.presetimport.StyleImporter
import com.presetcam.domain.presetimport.StyleSource
import com.presetcam.domain.presetimport.UserStyle
import com.presetcam.domain.presetimport.readAtMost
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class ImportPhase { PICK, READING, REVIEW, SAVING, DONE }

/** One parsed style on the review list, with what the user has set for it. */
data class ImportRow(
    val key: Int,
    val candidate: StyleCandidate,
    val name: String,
    val group: StyleGroup,
    val status: DuplicateStatus,
    /** The saved style it clashes with or duplicates, by name, for the row's note. */
    val existingName: String?,
    val existingId: String?,
    val choice: ImportChoice,
    /** Strength 0..1 (reduce only; 1 is the style as made). */
    val amount: Float = 1f,
) {
    val willSave: Boolean get() = choice != ImportChoice.SKIP
}

data class ImportUiState(
    val phase: ImportPhase = ImportPhase.PICK,
    val rows: List<ImportRow> = emptyList(),
    /** Files that couldn't be imported, each with a reason. */
    val failures: List<SkippedFile> = emptyList(),
    /** PresetCam camera-preset files (.json) found in the batch, imported directly. */
    val presetCamMessages: List<String> = emptyList(),
    val progress: String? = null,
    /** "12 kept, 2 skipped, 1 could not be read" once saved. */
    val summary: String? = null,
    /** Saved styles the editor offers under Looks > Your styles, .cube LUTs included (R-028, R-053). */
    val editorStyles: Int = 0,
) {
    val keepCount: Int get() = rows.count { it.willSave }
}

/** A before/after pair on the sample photo, as ARGB pixels. */
class PreviewPixels(val width: Int, val height: Int, val before: IntArray, val after: IntArray)

/**
 * Import-first creation (UX analysis §B6): reads picked files, folders and zips, parses them
 * off the main thread, offers each style for review (preview, name, group, amount, duplicates)
 * and saves the ones kept to [StyleRepository]. PresetCam .json files found in the batch go
 * through [ConfigTransfer] as before.
 */
class ImportViewModel(
    private val resolver: ContentResolver,
    private val styles: StyleRepository,
    private val configTransfer: ConfigTransfer?,
) : ViewModel() {
    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    private val previewLock = Mutex()
    private var sample: DevelopAuto.Work? = null

    /** Files picked with OpenMultipleDocuments (any of .xmp, .lrtemplate, .dng, .cube, .zip, .json). */
    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        start { uris.map { it to null } }
    }

    /** A folder picked with OpenDocumentTree: walked up to [MAX_DEPTH] levels, [ImportArchive.MAX_ENTRIES] files. */
    fun importTree(tree: Uri) {
        start { listTree(tree) }
    }

    private fun start(collect: suspend () -> List<Pair<Uri, String?>>) {
        if (_state.value.phase == ImportPhase.READING || _state.value.phase == ImportPhase.SAVING) return
        _state.update { ImportUiState(phase = ImportPhase.READING, progress = "Reading files…") }
        viewModelScope.launch {
            val existing = styles.load()
            val failures = mutableListOf<SkippedFile>()
            val items = withContext(Dispatchers.IO) {
                val picked = collect()
                val out = mutableListOf<ImportItem>()
                picked.forEachIndexed { i, (uri, knownName) ->
                    val name = knownName ?: displayName(uri) ?: uri.lastPathSegment ?: "File ${i + 1}"
                    _state.update { it.copy(progress = "Reading ${i + 1} of ${picked.size}: $name") }
                    when (val read = readBytes(uri)) {
                        is ReadResult.Ok -> out += StyleImporter.parse(ImportSource(name, read.bytes))
                        is ReadResult.Failed -> failures += SkippedFile(name, read.reason)
                    }
                }
                if (picked.size > ImportArchive.MAX_ENTRIES) failures += SkippedFile("Folder", "Only the first ${ImportArchive.MAX_ENTRIES} files were read.")
                out
            }
            val candidates = items.filterIsInstance<ImportItem.Style>().map { it.candidate }
            items.filterIsInstance<ImportItem.Failed>().forEach { failures += SkippedFile(it.fileName, it.reason) }
            val presetCam = mutableListOf<String>()
            for (file in items.filterIsInstance<ImportItem.PresetCamFile>()) {
                presetCam += presetCamImport(file)
            }
            val review = StyleImporter.review(candidates, existing)
            _state.update {
                ImportUiState(
                    phase = if (review.isEmpty()) ImportPhase.DONE else ImportPhase.REVIEW,
                    rows = review.mapIndexed { i, r -> rowOf(i, r) },
                    failures = failures,
                    presetCamMessages = presetCam,
                    summary = if (review.isEmpty()) summaryOf(0, 0, failures.size, presetCam) else null,
                )
            }
        }
    }

    private fun rowOf(key: Int, r: ReviewItem) = ImportRow(
        key = key,
        candidate = r.candidate,
        name = r.candidate.name,
        group = r.candidate.group,
        status = r.match.status,
        existingName = r.match.existing?.name,
        existingId = r.match.existing?.id?.takeUnless { it.startsWith("batch-") },
        choice = r.choice,
    )

    private suspend fun presetCamImport(file: ImportItem.PresetCamFile): String {
        val transfer = configTransfer ?: return "${file.fileName}: PresetCam files are imported from Settings."
        return when (val r = transfer.importText(file.text, applySettings = false)) {
            is TransferResult.Imported -> "${file.fileName}: ${r.presetCount} camera ${if (r.presetCount == 1) "preset" else "presets"} imported"
            is TransferResult.Failed -> "${file.fileName}: ${r.message}"
            is TransferResult.Exported -> "${file.fileName}: nothing imported"
        }
    }

    fun rename(key: Int, name: String) = edit(key) { it.copy(name = name) }
    fun setGroup(key: Int, group: StyleGroup) = edit(key) { it.copy(group = group) }
    fun setAmount(key: Int, amount: Float) = edit(key) { it.copy(amount = amount.coerceIn(0f, 1f)) }
    fun setChoice(key: Int, choice: ImportChoice) = edit(key) { it.copy(choice = choice) }

    fun setAll(keep: Boolean) = _state.update { s ->
        s.copy(
            rows = s.rows.map { r ->
                val choice = when {
                    !keep -> ImportChoice.SKIP
                    r.status == DuplicateStatus.NEW -> ImportChoice.KEEP
                    else -> ImportChoice.KEEP_BOTH
                }
                r.copy(choice = choice)
            },
        )
    }

    private fun edit(key: Int, change: (ImportRow) -> ImportRow) =
        _state.update { s -> s.copy(rows = s.rows.map { if (it.key == key) change(it) else it }) }

    /** Saves the rows not skipped; Replace keeps the replaced style's id. */
    fun keepSelected() {
        val s = _state.value
        if (s.phase != ImportPhase.REVIEW) return
        _state.update { it.copy(phase = ImportPhase.SAVING, progress = "Saving…") }
        viewModelScope.launch {
            val existing = styles.load()
            val taken = existing.map { it.name }.toMutableList()
            val replacing = s.rows.filter { it.choice == ImportChoice.REPLACE && it.existingId != null }.mapNotNull { it.existingName }
            taken.removeAll { name -> replacing.any { DuplicateRules.sameName(it, name) } }
            val now = System.currentTimeMillis()
            val toSave = s.rows.filter { it.willSave }.map { row ->
                val c = row.candidate
                val replaceId = if (row.choice == ImportChoice.REPLACE) row.existingId else null
                val name = if (replaceId != null) row.name.trim().ifEmpty { c.name } else DuplicateRules.uniqueName(row.name.ifBlank { c.name }, taken)
                taken += name
                val style = UserStyle(
                    id = replaceId ?: StyleRepository.newId(),
                    name = name,
                    group = row.group,
                    source = c.source,
                    // Lightroom styles have the amount baked in; a LUT keeps it as its mix.
                    settings = if (c.source == StyleSource.LIGHTROOM) c.settingsAt(row.amount) else c.settings,
                    toneCurve = c.toneCurve,
                    calibration = c.calibration,
                    amount = if (c.source == StyleSource.CUBE) row.amount else 1f,
                    createdAt = now,
                    uuid = c.uuid,
                    contentHash = c.contentHash,
                    sourceFile = c.fileName,
                    summary = c.summary,
                )
                style to c.lut
            }
            val saved = try {
                styles.save(toSave)
                true
            } catch (e: IOException) {
                false
            }
            val kept = if (saved) toSave.size else 0
            val skipped = s.rows.size - kept
            _state.update {
                it.copy(
                    phase = ImportPhase.DONE,
                    summary = if (saved) summaryOf(kept, skipped, it.failures.size, it.presetCamMessages) else "Could not save the styles (storage full?). Nothing was kept.",
                    // A .cube style is offered once its table is saved (R-053); the list's copy has no file name yet.
                    editorStyles = if (saved) toSave.count { (style, lut) -> if (StyleApply.isLut(style)) lut != null else !style.settings.isDefault } else 0,
                )
            }
        }
    }

    fun reset() {
        _state.value = ImportUiState()
    }

    /** Before/after of [row] on the sample photo, small; computed off the main thread, one at a time. */
    suspend fun preview(row: ImportRow): PreviewPixels = previewLock.withLock {
        withContext(Dispatchers.Default) {
            val work = sample ?: SamplePhoto.work().also { sample = it }
            val before = work.pixels
            val c = row.candidate
            val lut = c.lut
            val after = if (lut != null) {
                lut.applyTo(before, IntArray(before.size), row.amount)
            } else {
                work.develop(c.settingsAt(row.amount)).copyOf()
            }
            PreviewPixels(work.width, work.height, before, after)
        }
    }

    private sealed interface ReadResult {
        class Ok(val bytes: ByteArray) : ReadResult
        class Failed(val reason: String) : ReadResult
    }

    private fun readBytes(uri: Uri): ReadResult {
        val limit = LightroomPresetImporter.MAX_DNG_BYTES
        return try {
            val bytes = resolver.openInputStream(uri)?.use { readAtMost(it, limit + 1) } ?: return ReadResult.Failed("Could not open the file")
            when {
                bytes.isEmpty() -> ReadResult.Failed("The file is empty")
                bytes.size > limit -> ReadResult.Failed("The file is larger than 64 MB")
                else -> ReadResult.Ok(bytes)
            }
        } catch (e: FileNotFoundException) {
            ReadResult.Failed("File not found")
        } catch (e: IOException) {
            ReadResult.Failed("Could not read the file: ${e.message.orEmpty()}")
        } catch (e: SecurityException) {
            ReadResult.Failed("No permission to read that file")
        }
    }

    private fun displayName(uri: Uri): String? = try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: RuntimeException) {
        null
    }

    /** Files under a picked folder (depth ≤ [MAX_DEPTH]), with their names, at most one over the cap. */
    private fun listTree(tree: Uri): List<Pair<Uri, String>> {
        val out = mutableListOf<Pair<Uri, String>>()
        val rootId = try {
            DocumentsContract.getTreeDocumentId(tree)
        } catch (e: IllegalArgumentException) {
            return out
        }
        fun walk(docId: String, depth: Int, prefix: String) {
            if (out.size > ImportArchive.MAX_ENTRIES) return
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            val cursor: Cursor? = try {
                resolver.query(
                    children,
                    arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
                    null, null, null,
                )
            } catch (e: RuntimeException) {
                null
            }
            val dirs = mutableListOf<Pair<String, String>>()
            cursor?.use { c ->
                while (c.moveToNext() && out.size <= ImportArchive.MAX_ENTRIES) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    if (name.startsWith(".")) continue
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        dirs += id to name
                    } else if (name.substringAfterLast('.', "").lowercase() in FOLDER_EXTENSIONS) {
                        out += DocumentsContract.buildDocumentUriUsingTree(tree, id) to (prefix + name)
                    }
                }
            }
            if (depth < MAX_DEPTH) dirs.forEach { (id, name) -> walk(id, depth + 1, "$prefix$name/") }
        }
        walk(rootId, 0, "")
        return out
    }

    private fun summaryOf(kept: Int, skipped: Int, failed: Int, presetCam: List<String>): String {
        val parts = mutableListOf("$kept kept")
        if (skipped > 0) parts += "$skipped skipped"
        if (failed > 0) parts += "$failed could not be read"
        if (presetCam.isNotEmpty()) parts += "${presetCam.size} PresetCam ${if (presetCam.size == 1) "file" else "files"}"
        return parts.joinToString(", ")
    }

    companion object {
        const val MAX_DEPTH: Int = 3
        private val FOLDER_EXTENSIONS = ImportArchive.IMPORTABLE_EXTENSIONS + "zip"

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                ImportViewModel(
                    resolver = app.contentResolver,
                    styles = StyleRepository.get(app),
                    configTransfer = (app as? PresetCamApp)?.container?.configTransfer,
                )
            }
        }
    }
}
