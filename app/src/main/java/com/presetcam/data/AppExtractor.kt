package com.presetcam.data

import android.content.Context
import android.net.Uri
import android.os.Build
import com.presetcam.BuildConfig
import com.presetcam.camera.DeviceProbe
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.extract.AppExtractBuilder
import com.presetcam.domain.extract.ExtractDevice
import com.presetcam.domain.extract.ExtractInputs
import com.presetcam.domain.probe.DeviceProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Writes the full extract (see [com.presetcam.domain.extract.AppExtract]) to a file the user
 * picked. The hardware probe reads CameraCharacteristics and CameraX extension availability
 * only; it does not open a camera, so it runs while the viewfinder is live.
 */
class AppExtractor(
    private val context: Context,
    private val settings: SettingsRepository,
    private val diagnostics: DiagnosticsLog,
) {
    /** Must start on the main thread (CameraX provider); file writing moves to IO. */
    suspend fun extract(
        target: Uri,
        presets: List<CameraPreset>,
        back: CameraCapabilities?,
        front: CameraCapabilities?,
        describe: (PlanWarning) -> String,
    ): TransferResult {
        val errors = mutableListOf<String>()
        val profile: DeviceProfile? = try {
            DeviceProbe(context).run().also { errors += it.errors.map { e -> "Probe: $e" } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            errors += "Hardware probe needs the camera permission: ${e.message.orEmpty()}"
            null
        } catch (e: IllegalStateException) {
            errors += "Hardware probe failed: ${e.message.orEmpty()}"
            null
        } catch (e: IllegalArgumentException) {
            errors += "Hardware probe failed: ${e.message.orEmpty()}"
            null
        }
        if (back == null) errors += "Back camera capabilities unavailable (camera not started yet?)"
        val apkSha256 = withContext(Dispatchers.IO) { apkSha256() }
        val inputs = ExtractInputs(
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            device = ExtractDevice(
                manufacturer = Build.MANUFACTURER,
                model = Build.MODEL,
                androidRelease = Build.VERSION.RELEASE,
                sdkInt = Build.VERSION.SDK_INT,
                socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else null,
            ),
            assistant = settings.settings.first(),
            presets = presets,
            back = back,
            front = front,
            hardwareProfile = profile,
            errors = errors,
            buildCommit = BuildConfig.GIT_COMMIT,
            apkSha256 = apkSha256,
        )
        return try {
            withContext(Dispatchers.Default) {
                val text = AppExtractBuilder.encode(AppExtractBuilder.build(inputs, describe))
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("No output stream")
                    stream.use { it.write(text.encodeToByteArray()) }
                }
            }
            diagnostics.event(TAG, "Extract written: ${presets.size} presets, probe=${profile != null}, errors=${errors.size}")
            TransferResult.Exported(presets.size)
        } catch (e: IOException) {
            TransferResult.Failed("Could not write the extract: ${e.message.orEmpty()}")
        } catch (e: SecurityException) {
            TransferResult.Failed("No permission to write that file")
        }
    }

    /** SHA-256 of the installed base APK in hex, or null when it cannot be read. */
    private fun apkSha256(): String? = try {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        java.io.File(context.applicationInfo.sourceDir).inputStream().use { input ->
            val buffer = ByteArray(HASH_BUFFER)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (e: IOException) {
        diagnostics.warn(TAG, "APK hash unavailable: ${e.message.orEmpty()}")
        null
    } catch (e: SecurityException) {
        diagnostics.warn(TAG, "APK hash unavailable: ${e.message.orEmpty()}")
        null
    }

    private companion object {
        const val TAG = "AppExtractor"
        const val HASH_BUFFER = 1 shl 16
    }
}
