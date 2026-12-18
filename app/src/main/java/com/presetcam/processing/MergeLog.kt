package com.presetcam.processing

import android.content.Context
import com.presetcam.domain.stack.MergeReport
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Keeps the last [KEEP] merge reports as JSON in the probe folder, so the Camera Lab can show how
 * recent Smart, Night and HDR shots were aligned and where motion was rejected.
 */
class MergeLog(context: Context) {
    private val dir: File = File(context.getExternalFilesDir(null) ?: context.filesDir, DIR)

    fun write(report: MergeReport) {
        try {
            dir.mkdirs()
            File(dir, "merge_${report.epochMs}.json").writeText(JSON.encodeToString(MergeReport.serializer(), report))
            files().drop(KEEP).forEach { it.delete() }
        } catch (_: IOException) {
            // A diagnostic only: a full disk must never fail the photo.
        }
    }

    /** Newest first. Unreadable files are skipped. */
    fun recent(): List<MergeReport> = files().mapNotNull { file ->
        try {
            JSON.decodeFromString(MergeReport.serializer(), file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun files(): List<File> =
        dir.listFiles { f -> f.isFile && f.name.startsWith("merge_") && f.name.endsWith(".json") }
            ?.sortedByDescending { it.name.removePrefix("merge_").removeSuffix(".json").toLongOrNull() ?: 0L }
            .orEmpty()

    companion object {
        const val DIR: String = "probe/merges"
        const val KEEP: Int = 20
        private val JSON: Json = Json {
            prettyPrint = true
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    }
}
