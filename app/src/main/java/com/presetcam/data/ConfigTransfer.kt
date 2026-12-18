package com.presetcam.data

import android.content.ContentResolver
import android.net.Uri
import com.presetcam.BuildConfig
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.PresetCompatibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

sealed interface TransferResult {
    data class Exported(val presetCount: Int) : TransferResult
    /** [refused]: presets left out because their settings contradict each other. */
    data class Imported(
        val presetCount: Int,
        val settingsApplied: Boolean,
        val refused: List<PresetCompatibility.Refusal> = emptyList(),
    ) : TransferResult
    data class Failed(val message: String) : TransferResult
}

/** File import/export through the Storage Access Framework (no storage permission needed). */
class ConfigTransfer(
    private val resolver: ContentResolver,
    private val presets: PresetRepository,
    private val settings: SettingsRepository,
    private val diagnostics: DiagnosticsLog,
) {

    /** Writes changes only: edited fields of built-ins, the user's presets, and the Camera Assistant settings. */
    suspend fun exportAll(target: Uri): TransferResult {
        val stored = presets.stored()
        val bundle = ConfigBundle(
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            builtInChanges = stored.overrides,
            presets = stored.custom,
            assistant = settings.settings.first(),
        )
        return write(target, ConfigCodec.encode(bundle)) { TransferResult.Exported(stored.overrides.size + stored.custom.size) }
    }

    suspend fun exportPreset(target: Uri, preset: CameraPreset): TransferResult =
        write(target, ConfigCodec.encodePresetFile(preset)) { TransferResult.Exported(1) }

    suspend fun exportDiagnostics(target: Uri): TransferResult =
        write(target, diagnostics.report()) { TransferResult.Exported(0) }

    /** Imports presets (merged by id) and, when [applySettings] and the file has them, the Assistant settings. */
    suspend fun import(source: Uri, applySettings: Boolean): TransferResult {
        val text = readText(source).getOrElse { return TransferResult.Failed(it.message.orEmpty()) }
        return importText(text, applySettings)
    }

    /** Imports several files at once (batch import); stops at nothing, reports the total. */
    suspend fun importMany(sources: List<Uri>, applySettings: Boolean): TransferResult {
        var count = 0
        var applied = false
        val refused = mutableListOf<PresetCompatibility.Refusal>()
        val failures = mutableListOf<String>()
        for (source in sources) {
            when (val result = import(source, applySettings && !applied)) {
                is TransferResult.Imported -> {
                    count += result.presetCount
                    applied = applied || result.settingsApplied
                    refused += result.refused
                }
                is TransferResult.Failed -> failures += result.message
                is TransferResult.Exported -> Unit
            }
        }
        return if (count == 0 && refused.isEmpty() && failures.isNotEmpty()) TransferResult.Failed(failures.first()) else TransferResult.Imported(count, applied, refused)
    }

    private suspend fun readText(source: Uri): Result<String> {
        val text = try {
            withContext(Dispatchers.IO) {
                resolver.openInputStream(source)?.use { stream ->
                    val buffer = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(CHUNK_BYTES)
                    var tooLarge = false
                    while (!tooLarge) {
                        val read = stream.read(chunk)
                        if (read < 0) break
                        buffer.write(chunk, 0, read)
                        tooLarge = buffer.size() > MAX_BYTES
                    }
                    if (tooLarge || buffer.size() == 0) null else buffer.toByteArray().decodeToString()
                }
            }
        } catch (e: FileNotFoundException) {
            return Result.failure(IOException("File not found"))
        } catch (e: IOException) {
            return Result.failure(IOException("Could not read the file: ${e.message.orEmpty()}"))
        } catch (e: SecurityException) {
            return Result.failure(IOException("No permission to read that file"))
        } ?: return Result.failure(IOException("File is empty or larger than 4 MB"))
        return Result.success(text)
    }

    /** Imports already-read text (also used for files shared into the app). */
    suspend fun importText(text: String, applySettings: Boolean): TransferResult =
        when (val decoded = ConfigCodec.decode(text)) {
            is ConfigDecodeResult.Failure -> TransferResult.Failed(decoded.message)
            is ConfigDecodeResult.Success -> {
                val refused = presets.importAll(decoded.config.presets, decoded.config.builtInChanges)
                val assistant = decoded.config.assistant
                val applied = applySettings && assistant != null
                if (applied && assistant != null) settings.replace(assistant)
                val imported = decoded.config.presetCount - refused.size
                diagnostics.event(TAG, "Imported $imported presets, refused ${refused.size}, settings=$applied")
                TransferResult.Imported(imported, applied, refused)
            }
        }

    private suspend fun write(target: Uri, text: String, success: () -> TransferResult): TransferResult = try {
        withContext(Dispatchers.IO) {
            val stream = resolver.openOutputStream(target, "wt") ?: throw IOException("No output stream")
            stream.use { it.write(text.encodeToByteArray()) }
        }
        success()
    } catch (e: IOException) {
        TransferResult.Failed("Could not write the file: ${e.message.orEmpty()}")
    } catch (e: SecurityException) {
        TransferResult.Failed("No permission to write that file")
    }

    private companion object {
        const val TAG = "ConfigTransfer"
        const val MAX_BYTES = 4_000_000
        const val CHUNK_BYTES = 16_384
    }
}
