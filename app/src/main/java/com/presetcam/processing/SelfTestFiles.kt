package com.presetcam.processing

import android.content.Context
import android.net.Uri
import android.os.Build
import com.presetcam.BuildConfig
import com.presetcam.domain.selftest.SelfTestReport
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The photo self-test's folder: the app's own `probe/selftest/<time>` folder, which the probe's
 * file provider shares. Photos are copied in from the gallery under the shot's name.
 */
class SelfTestFiles(private val context: Context) {

    val appVersion: String get() = BuildConfig.VERSION_NAME
    val device: String get() = "${Build.MANUFACTURER} ${Build.MODEL}"
    val android: String get() = Build.VERSION.RELEASE.orEmpty()

    fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    fun newRunDir(): File {
        val root = File(context.getExternalFilesDir(null) ?: context.filesDir, "probe/selftest")
        val dir = File(root, SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()))
        dir.mkdirs()
        return dir
    }

    /** Copies a saved photo into [dir] as [name] plus its type's extension; null when it can't be read. */
    fun copy(uri: Uri, dir: File, name: String): String? {
        val resolver = context.contentResolver
        val extension = when (resolver.getType(uri)) {
            "image/x-adobe-dng" -> "dng"
            "image/heic", "image/heif" -> "heic"
            else -> "jpg"
        }
        val file = File(dir, "$name.$extension")
        return try {
            val copied = resolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            if (copied == null) null else file.name
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    fun writeReport(dir: File, report: SelfTestReport, diagnostics: String) {
        File(dir, "report.json").writeText(JSON.encodeToString(SelfTestReport.serializer(), report))
        File(dir, "report.txt").writeText(report.toText())
        File(dir, "diagnostics.txt").writeText(diagnostics)
    }

    private companion object {
        val JSON = Json { prettyPrint = true; encodeDefaults = false }
    }
}
