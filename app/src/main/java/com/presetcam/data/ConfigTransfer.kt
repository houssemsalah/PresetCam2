package com.presetcam.data

import android.content.ContentResolver
import android.net.Uri
import com.presetcam.BuildConfig
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.CameraPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

sealed interface TransferResult {
    data class Exported(val presetCount: Int) : TransferResult
    data class Imported(val presetCount: Int, val settingsApplied: Boolean) : TransferResult
    data class Failed(val message: String) : TransferResult
}

/** File import/export through the Storage Access Framework (no storage permission needed). */
class ConfigTransfer(
    private val resolver: ContentResolver,
    private val presets: PresetRepository,
    private val settings: SettingsRepository,
    private val diagnostics: DiagnosticsLog,
) {

    /** Writes every preset (built-in, edited and custom) plus the Camera Assistant settings. */
    suspend fun exportAll(target: Uri, allPresets: List<CameraPreset>): TransferResult {
        val bundle = ConfigBundle(
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            presets = allPresets,
            assistant = settings.settings.first(),
        )
        return write(target, ConfigCodec.encode(bundle)) { TransferResult.Exported(allPresets.size) }
    }

    suspend fun exportPreset(target: Uri, preset: CameraPreset): TransferResult =
        write(target, ConfigCodec.encodePresetFile(preset)) { TransferResult.Exported(1) }

    suspend fun exportDiagnostics(target: Uri): TransferResult =
        write(target, diagnostics.report()) { TransferResult.Exported(0) }

    /** Imports presets (merged by id) and, when [applySettings] and the file has them, the Assistant settings. */
    suspend fun import(source: Uri, applySettings: Boolean): TransferResult {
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
            return TransferResult.Failed("File not found")
        } catch (e: IOException) {
            return TransferResult.Failed("Could not read the file: ${e.message.orEmpty()}")
        } catch (e: SecurityException) {
            return TransferResult.Failed("No permission to read that file")
        } ?: return TransferResult.Failed("File is empty or larger than 2 MB")

        return when (val decoded = ConfigCodec.decode(text)) {
            is ConfigDecodeResult.Failure -> TransferResult.Failed(decoded.message)
            is ConfigDecodeResult.Success -> {
                presets.importAll(decoded.config.presets)
                val assistant = decoded.config.assistant
                val applied = applySettings && assistant != null
                if (applied && assistant != null) settings.replace(assistant)
                diagnostics.event(TAG, "Imported ${decoded.config.presets.size} presets, settings=$applied")
                TransferResult.Imported(decoded.config.presets.size, applied)
            }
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
        const val MAX_BYTES = 2_000_000
        const val CHUNK_BYTES = 16_384
    }
}
