package com.presetcam.ui.settings

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.PresetCamApp
import com.presetcam.camera.PowerReading
import com.presetcam.data.ConfigCodec
import com.presetcam.data.ConfigDecodeResult
import com.presetcam.data.PresetCodec
import com.presetcam.data.TransferResult
import com.presetcam.data.backup.BackupContents
import com.presetcam.data.backup.BackupReadResult
import com.presetcam.data.backup.BackupResult
import com.presetcam.data.backup.CareSettings
import com.presetcam.data.backup.RestoreOptions
import com.presetcam.data.backup.RestoreResult
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.sharing.QrCodes
import com.presetcam.domain.sharing.QrMatrix
import com.presetcam.domain.sharing.ShareCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** A preset (or several) ready to share: the text of each QR code, in order. */
data class SharedCodes(val title: String, val presets: List<CameraPreset>, val parts: List<String>)

/** Presets read from scanned codes or a photo, waiting for the user to confirm the import. */
data class ScannedShare(val json: String, val names: List<String>)

data class BackupUiState(
    val busy: String? = null,
    val restore: BackupContents? = null,
    val canUndo: Boolean = false,
    val share: SharedCodes? = null,
    val scanning: Boolean = false,
    val scanProgress: String? = null,
    val scanned: ScannedShare? = null,
    val message: String? = null,
    /** The message offers Undo (shown after a restore). */
    val offerUndo: Boolean = false,
)

/**
 * Backup, sharing and battery: full backups to a file the user picks (Google Drive included,
 * through the system picker), restore with undo, a kept backup file, presets as QR codes, and
 * the battery and heat care switch.
 */
class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as PresetCamApp).container
    private val manager = container.backupManager
    private val transfer = container.configTransfer

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    val care: StateFlow<CareSettings> = container.carePreferences.settings.stateIn(viewModelScope, SharingStarted.Eagerly, CareSettings())
    val presets: StateFlow<List<CameraPreset>> = container.presetRepository.presets.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val power: StateFlow<PowerReading?> = container.powerManager.reading

    private val assembler = ShareCode.Assembler()

    init {
        refreshUndo()
        viewModelScope.launch(Dispatchers.Default) { container.powerManager.sample() }
    }

    fun dismissMessage() = _state.update { it.copy(message = null, offerUndo = false) }

    private fun say(message: String, offerUndo: Boolean = false) = _state.update { it.copy(message = message, offerUndo = offerUndo) }

    private fun refreshUndo() {
        viewModelScope.launch { _state.update { it.copy(canUndo = manager.canUndo()) } }
    }

    // ---- Backup and restore ------------------------------------------------------------------

    fun backUp(target: Uri) = work("Backing up") {
        when (val result = manager.backUp(target)) {
            is BackupResult.Saved -> say(backupSummary(result.manifest.presets, result.manifest.edits))
            is BackupResult.Failed -> say(result.message)
        }
    }

    fun inspect(source: Uri) = work("Reading the backup") {
        when (val read = manager.inspect(source)) {
            is BackupReadResult.Success -> _state.update { it.copy(restore = read.contents) }
            is BackupReadResult.Failure -> say(read.message)
        }
    }

    fun cancelRestore() = _state.update { it.copy(restore = null) }

    fun restore(options: RestoreOptions) {
        val contents = _state.value.restore ?: return
        _state.update { it.copy(restore = null) }
        work("Restoring") {
            when (val result = manager.restore(contents, options)) {
                is RestoreResult.Restored -> {
                    val refused = if (result.refused > 0) ". ${result.refused} left out: their settings contradict each other" else ""
                    say(result.summary + refused, offerUndo = true)
                }
                is RestoreResult.Failed -> say(result.message)
            }
            _state.update { it.copy(canUndo = manager.canUndo()) }
        }
    }

    fun undoRestore() = work("Undoing the restore") {
        when (val result = manager.undoLastRestore()) {
            is RestoreResult.Restored -> say(result.summary)
            is RestoreResult.Failed -> say(result.message)
        }
        _state.update { it.copy(canUndo = manager.canUndo()) }
    }

    fun keepUpToDate(target: Uri?) = work(if (target != null) "Writing the backup" else null) {
        val name = target?.let { displayName(it) }
        when (val result = manager.setAutoBackup(target, name)) {
            is BackupResult.Saved -> say("This backup now stays up to date")
            is BackupResult.Failed -> say(result.message)
            null -> say("The backup file is no longer kept up to date")
        }
    }

    private suspend fun displayName(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            getApplication<Application>().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: SecurityException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    fun setPowerCare(on: Boolean) {
        viewModelScope.launch { container.carePreferences.update { it.copy(powerCare = on) } }
    }

    /** Called when the screen closes: refresh the kept backup in the background if something changed. */
    fun onClosed() {
        container.appScope.launch(Dispatchers.IO) {
            try {
                manager.refreshAutoBackup()
            } catch (e: IOException) {
                container.diagnostics.warn("Backup", "Kept backup refresh failed: ${e.message}")
            }
        }
    }

    // ---- Sharing -----------------------------------------------------------------------------

    fun share(selected: List<CameraPreset>) {
        if (selected.isEmpty()) return
        val json = PresetCodec.encode(selected)
        val title = if (selected.size == 1) selected[0].name else "${selected.size} presets"
        when (val result = ShareCode.encode(json)) {
            is ShareCode.EncodeResult.Codes -> _state.update { it.copy(share = SharedCodes(title, selected, result.parts)) }
            is ShareCode.EncodeResult.TooLarge -> {
                say("$title would need ${result.parts} codes; sending it as a file instead")
                sendFile(selected)
            }
        }
    }

    fun closeShare() = _state.update { it.copy(share = null) }

    /** Opens the share sheet with the presets as a .json file (PresetCam on the other phone opens it). */
    fun sendFile(selected: List<CameraPreset>) {
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val name = if (selected.size == 1) fileSafe(selected[0].name) else "presetcam-presets"
            val text = if (selected.size == 1) ConfigCodec.encodePresetFile(selected[0]) else PresetCodec.encode(selected)
            val uri = writeShareFile("$name.json") { it.writeText(text) } ?: return@launch say("Could not prepare the file")
            launchShare(uri, "application/json", if (selected.size == 1) selected[0].name else "${selected.size} PresetCam presets")
        }
    }

    /** Opens the share sheet with one code as a picture, for chats that only take images. */
    fun sendCodePicture(text: String, label: String) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.Default) { QrCodes.encode(text)?.let { renderQr(it, SHARE_IMAGE_PX) } } ?: return@launch say("Could not draw the code")
            val uri = writeShareFile("${fileSafe(label)}-code.png") { file ->
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
            }
            bitmap.recycle()
            if (uri == null) return@launch say("Could not prepare the picture")
            launchShare(uri, "image/png", label)
        }
    }

    private suspend fun writeShareFile(name: String, write: (File) -> Unit): Uri? = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val dir = File(app.cacheDir, SHARE_DIR)
        try {
            dir.mkdirs()
            // Only the newest share is kept; earlier files were already handed over.
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, name)
            write(file)
            FileProvider.getUriForFile(app, app.packageName + FILE_AUTHORITY_SUFFIX, file)
        } catch (e: IOException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun launchShare(uri: Uri, mime: String, subject: String) {
        val app = getApplication<Application>()
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, "Share $subject").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(chooser)
    }

    // ---- Scanning ----------------------------------------------------------------------------

    fun startScan() {
        assembler.reset()
        _state.update { it.copy(scanning = true, scanProgress = null) }
    }

    fun stopScan() = _state.update { it.copy(scanning = false, scanProgress = null) }

    /** A QR code read by the live scanner or from a photo. Returns true when the share is complete. */
    fun onCodeRead(text: String): Boolean {
        when (val state = assembler.add(text)) {
            ShareCode.Assembler.State.Empty -> Unit
            is ShareCode.Assembler.State.Collecting -> _state.update {
                it.copy(scanProgress = "${state.have} of ${state.total} codes read: show the next one")
            }
            is ShareCode.Assembler.State.Complete -> {
                offer(state.json)
                return true
            }
            is ShareCode.Assembler.State.Failed -> _state.update { it.copy(scanProgress = state.message) }
        }
        return false
    }

    /** Reads codes from pictures (a screenshot of a code someone sent). */
    fun scanPictures(uris: List<Uri>) {
        if (uris.isEmpty()) return
        assembler.reset()
        work("Reading the pictures") {
            val texts = withContext(Dispatchers.Default) { uris.mapNotNull(::decodePicture) }
            if (texts.isEmpty()) return@work say("No PresetCam code found in the picture")
            var complete = false
            for (text in texts) complete = onCodeRead(text) || complete
            if (!complete) say(_state.value.scanProgress ?: "That code is not from PresetCam")
        }
    }

    private fun decodePicture(uri: Uri): String? {
        val bitmap = PictureDecoder.load(getApplication<Application>().contentResolver, uri, MAX_SCAN_SIDE) ?: return null
        return try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            QrCodes.decodeArgb(pixels, bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    private fun offer(json: String) {
        when (val decoded = ConfigCodec.decode(json)) {
            is ConfigDecodeResult.Success -> _state.update {
                it.copy(scanning = false, scanProgress = null, scanned = ScannedShare(json, decoded.config.presets.map(CameraPreset::name)))
            }
            is ConfigDecodeResult.Failure -> _state.update { it.copy(scanning = false, scanProgress = null, message = decoded.message) }
        }
    }

    fun cancelScanned() = _state.update { it.copy(scanned = null) }

    fun importScanned() {
        val scanned = _state.value.scanned ?: return
        _state.update { it.copy(scanned = null) }
        work("Adding the presets") {
            when (val result = transfer.importText(scanned.json, applySettings = false)) {
                is TransferResult.Imported -> {
                    val added = if (result.presetCount == 1) "Added 1 preset" else "Added ${result.presetCount} presets"
                    val refused = if (result.refused.isNotEmpty()) ". ${result.refused.size} left out: their settings contradict each other" else ""
                    say(added + refused)
                }
                is TransferResult.Failed -> say(result.message)
                is TransferResult.Exported -> Unit
            }
        }
    }

    private fun work(label: String?, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = label) }
            try {
                block()
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    companion object {
        private const val SHARE_DIR = "share"
        /** The FileProvider declared in the manifest (its paths include cache/share). */
        private const val FILE_AUTHORITY_SUFFIX = ".probe"
        private const val SHARE_IMAGE_PX = 1080
        private const val PNG_QUALITY = 100
        private const val MAX_SCAN_SIDE = 2400

        fun factory(app: Application): ViewModelProvider.Factory = viewModelFactory {
            initializer { BackupViewModel(app) }
        }

        fun backupSummary(presets: Int, edits: Int): String {
            val p = if (presets == 1) "1 preset" else "$presets presets"
            val e = if (edits == 1) "1 photo edit" else "$edits photo edits"
            return "Backed up $p, $e and your settings"
        }

        fun fileSafe(name: String): String = name.replace(Regex("[^A-Za-z0-9._ -]"), "").trim().ifEmpty { "preset" }.take(MAX_NAME)

        private const val MAX_NAME = 60

        /** Draws a code with a white quiet zone, black modules, sharp edges. */
        fun renderQr(matrix: QrMatrix, targetPx: Int): Bitmap {
            val scale = (targetPx / matrix.size).coerceAtLeast(1)
            val side = matrix.size * scale
            val pixels = IntArray(side * side)
            for (y in 0 until side) {
                val my = y / scale
                for (x in 0 until side) pixels[y * side + x] = if (matrix[x / scale, my]) DARK else LIGHT
            }
            return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
        }

        private const val DARK = 0xFF000000.toInt()
        private const val LIGHT = 0xFFFFFFFF.toInt()
    }
}
