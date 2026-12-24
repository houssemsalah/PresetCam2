package com.presetcam.processing.selftest

import android.content.Context
import android.graphics.Bitmap
import com.presetcam.domain.selftest.CaseResult
import com.presetcam.domain.selftest.FullTestReport
import com.presetcam.domain.selftest.Picture
import com.presetcam.domain.selftest.RunInfo
import com.presetcam.domain.selftest.RunPhase
import com.presetcam.domain.selftest.RunSnapshot
import com.presetcam.domain.selftest.TestCase
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Where a full self-test run lives: `probe/fulltest/<run>/` in the app's own files, with
 * `state.json` (the phase, the case running and the time spent), `results.jsonl` (one line per
 * finished case, appended as each ends) and `images/`. Every case is on disk the moment it ends, so
 * a run killed half way resumes at the first case with no result.
 */
class FullTestStore(private val context: Context) : com.presetcam.domain.selftest.RunStore {
    private val root: File get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "probe/fulltest")
    private val pointer: File get() = File(context.filesDir, "fulltest-current.txt")

    @Serializable
    private data class State(val info: RunInfo, val phase: RunPhase, val current: String? = null, val activeMs: Long = 0L, val note: String? = null)

    fun newRunId(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    fun dir(runId: String): File = File(root, runId).also { it.mkdirs() }

    fun imagesDir(runId: String): File = File(dir(runId), IMAGES).also { it.mkdirs() }

    /** The last run, as it was saved; null when there is none or it can't be read. */
    override fun loadCurrent(): RunSnapshot? {
        val id = runCatching { pointer.readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val dir = File(root, id)
        val state = runCatching { JSON.decodeFromString(State.serializer(), File(dir, STATE).readText()) }.getOrNull() ?: return null
        val results = readResults(dir)
        return RunSnapshot(state.info, state.phase, results, state.current, state.activeMs, state.note)
    }

    private fun readResults(dir: File): List<CaseResult> {
        val file = File(dir, RESULTS)
        if (!file.exists()) return emptyList()
        // A line cut short by the app being killed is skipped; the case runs again.
        val all = file.readLines().mapNotNull { line -> line.takeIf { it.isNotBlank() }?.let { runCatching { JSON.decodeFromString(CaseResult.serializer(), it) }.getOrNull() } }
        return all.associateBy { it.id }.values.toList()
    }

    override fun begin(info: RunInfo) {
        val dir = dir(info.runId)
        File(dir, RESULTS).delete()
        pointer.writeText(info.runId)
        saveState(RunSnapshot(info, RunPhase.RUNNING, emptyList()))
    }

    override fun saveState(snap: RunSnapshot) {
        val dir = dir(snap.info.runId)
        val tmp = File(dir, "$STATE.tmp")
        tmp.writeText(JSON.encodeToString(State.serializer(), State(snap.info, snap.phase, snap.current, snap.activeMs, snap.note)))
        if (!tmp.renameTo(File(dir, STATE))) {
            File(dir, STATE).writeText(tmp.readText())
            tmp.delete()
        }
    }

    override fun append(runId: String, result: CaseResult) {
        File(dir(runId), RESULTS).appendText(JSON.encodeToString(CaseResult.serializer(), result) + "\n")
    }

    /** Saves [picture] as a PNG under the run's images; returns its path relative to the run folder. */
    override fun saveImage(runId: String, picture: Picture): String? = try {
        val bitmap = Bitmap.createBitmap(picture.px, 0, picture.w, picture.w, picture.h, Bitmap.Config.ARGB_8888)
        val name = picture.name.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".png"
        File(imagesDir(runId), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        "$IMAGES/$name"
    } catch (e: IOException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    /** Saves a JPEG copy of [bitmap] (a camera photo, or a 100% crop of one) under the run's images. */
    fun saveJpeg(runId: String, name: String, bitmap: Bitmap, quality: Int = 88): String? = try {
        val safe = name.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".jpg"
        File(imagesDir(runId), safe).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        "$IMAGES/$safe"
    } catch (e: IOException) {
        null
    }

    /**
     * Writes the reports into the run folder and packs everything into one zip in the share folder:
     * run.json, report.html, report.md, results.csv, diagnostics.txt and every picture so far.
     */
    fun export(plan: List<TestCase>, snap: RunSnapshot, diagnostics: String): File {
        val dir = dir(snap.info.runId)
        File(dir, "report.html").writeText(FullTestReport.html(plan, snap))
        File(dir, "report.md").writeText(FullTestReport.markdown(plan, snap))
        File(dir, "results.csv").writeText(FullTestReport.csv(plan, snap))
        File(dir, "run.json").writeText(PRETTY.encodeToString(RunSnapshot.serializer(), snap))
        File(dir, "diagnostics.txt").writeText(diagnostics)
        val share = File(context.cacheDir, "share").also { it.mkdirs() }
        share.listFiles { f -> f.name.startsWith(ZIP_PREFIX) }?.forEach { it.delete() }
        val counts = FullTestReport.counts(plan, snap)
        val zip = File(share, "$ZIP_PREFIX${snap.info.runId}_${counts.done}of${counts.total}.zip")
        ZipOutputStream(zip.outputStream().buffered()).use { out ->
            dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { f ->
                out.putNextEntry(ZipEntry(f.relativeTo(dir).path))
                f.inputStream().use { it.copyTo(out) }
                out.closeEntry()
            }
        }
        return zip
    }

    /** Notes a file a camera case saved (by its content address), for the full-size export. */
    fun addOriginal(runId: String, caseId: String, name: String, uri: String) {
        File(dir(runId), ORIGINALS).appendText(listOf(caseId, name, uri).joinToString("\t") + "\n")
    }

    /** What the full-size export wrote: the parts, where, and anything it could not read. */
    data class FullSizeExport(val parts: List<String>, val files: Int, val bytes: Long, val missing: Int, val folder: String)

    /**
     * Packs the run's original camera files, full size and untouched, into numbered zips of at most
     * [PART_LIMIT] bytes in Downloads/[FOLDER]. Each part holds its own manifest.txt (case, title,
     * mode, zoom, preset and every setting of the case, size in pixels and bytes), so a part makes
     * sense when sent alone. A file bigger than a part goes in a part of its own.
     */
    fun exportFullSize(plan: List<TestCase>, snap: RunSnapshot, split: Boolean): FullSizeExport {
        val runId = snap.info.runId
        val cases = plan.associateBy { it.id }
        val latest = FullTestReport.latest(snap)
        val lines = File(dir(runId), ORIGINALS).takeIf { it.exists() }?.readLines().orEmpty().mapNotNull { line ->
            line.split('\t').takeIf { it.size >= 3 }?.let { Triple(it[0], it[1], android.net.Uri.parse(it[2])) }
        }.distinctBy { it.third }
        val resolver = context.contentResolver
        data class Item(val caseId: String, val name: String, val uri: android.net.Uri, val size: Long, val ext: String)
        var missing = 0
        val items = lines.mapNotNull { (caseId, name, uri) ->
            val size = runCatching {
                resolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c -> if (c.moveToFirst()) c.getLong(0) else -1L } ?: -1L
            }.getOrDefault(-1L)
            if (size <= 0L) {
                missing++
                null
            } else {
                val ext = when (resolver.getType(uri)) {
                    "image/x-adobe-dng", "image/dng" -> "dng"
                    "image/heic", "image/heif" -> "heic"
                    "image/png" -> "png"
                    "video/mp4" -> "mp4"
                    else -> "jpg"
                }
                Item(caseId, name, uri, size, ext)
            }
        }
        // Greedy parts in case order, each under the limit (with room for the manifest).
        val groups = mutableListOf<MutableList<Item>>()
        var used = 0L
        items.forEach { item ->
            if (groups.isEmpty() || (split && used + item.size > PART_LIMIT - MANIFEST_ROOM)) {
                groups += mutableListOf<Item>()
                used = 0L
            }
            groups.last() += item
            used += item.size
        }
        if (groups.isEmpty()) groups += mutableListOf<Item>()
        val written = mutableListOf<String>()
        val runDir = dir(runId)
        groups.forEachIndexed { i, group ->
            val partName = if (split) "PresetCam-fullsize_${runId}_part${i + 1}of${groups.size}.zip" else "PresetCam-fullsize_${runId}_all.zip"
            val manifest = buildString {
                appendLine("PresetCam self-test, full-size photos: part ${i + 1} of ${groups.size}")
                appendLine("Run ${snap.info.runId}, ${snap.info.appVersion}, ${snap.info.device}, started ${snap.info.startedAt}")
                appendLine("Files are the originals as the camera saved them (JPEG, and DNG for RAW), not re-encoded.")
                if (!split) appendLine("The run's report, results and every test picture (100% crops, before and after strips) are in report/.")
                appendLine()
                group.forEach { item ->
                    val tc = cases[item.caseId]
                    val r = latest[item.caseId]
                    appendLine("${item.caseId}_${item.name}.${item.ext}  (${item.size / 1024} KB)")
                    tc?.let { appendLine("  ${it.title}") }
                    tc?.config?.forEach { (k, v) -> appendLine("  $k: $v") }
                    tc?.params?.forEach { (k, v) -> appendLine("  $k: $v") }
                    r?.let { res ->
                        appendLine("  result: ${res.status.label}. ${res.actual}")
                        res.metrics["width_px"]?.let { appendLine("  width ${it.toInt()} px") }
                        if (res.timingsMs.isNotEmpty()) appendLine("  timings: " + res.timingsMs.entries.joinToString(", ") { "${it.key} ${it.value} ms" })
                    }
                    appendLine()
                }
            }
            val ok = writeDownload(partName) { out ->
                ZipOutputStream(out.buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry("manifest.txt"))
                    zip.write(manifest.toByteArray())
                    zip.closeEntry()
                    // The one-file export also carries the whole report, so nothing else is needed with it.
                    if (!split) runDir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { f ->
                        zip.putNextEntry(ZipEntry("report/" + f.relativeTo(runDir).path))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                    group.forEach { item ->
                        // Photos are already compressed: stored as they are, so the part size is known.
                        val entry = ZipEntry("${item.caseId}_${item.name}.${item.ext}".replace(Regex("[^A-Za-z0-9_.-]"), "_"))
                        zip.putNextEntry(entry)
                        resolver.openInputStream(item.uri)?.use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
            if (ok) written += partName
        }
        return FullSizeExport(written, items.size, items.sumOf { it.size }, missing, "Download/$FOLDER")
    }

    /** Writes a file into the phone's Downloads folder (no permission needed from Android 10). */
    private fun writeDownload(name: String, write: (java.io.OutputStream) -> Unit): Boolean {
        val resolver = context.contentResolver
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/zip")
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Download/$FOLDER")
            put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = runCatching { resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
        return try {
            resolver.openOutputStream(uri)?.use(write) ?: return false
            resolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            true
        } catch (e: IOException) {
            runCatching { resolver.delete(uri, null, null) }
            false
        } catch (e: SecurityException) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    }

    /** The run's HTML report on its own, for sharing without the zip. */
    fun reportFile(plan: List<TestCase>, snap: RunSnapshot): File {
        val share = File(context.cacheDir, "share").also { it.mkdirs() }
        val f = File(share, "PresetCam-selftest-report.html")
        f.writeText(FullTestReport.html(plan, snap))
        return f
    }

    private companion object {
        const val STATE = "state.json"
        const val RESULTS = "results.jsonl"
        const val IMAGES = "images"
        const val ZIP_PREFIX = "PresetCam-selftest_"
        const val ORIGINALS = "originals.tsv"
        const val FOLDER = "PresetCam self-test"
        /** Under the 30 MB a file can be when sent in a chat app. */
        const val PART_LIMIT = 28_000_000L
        const val MANIFEST_ROOM = 200_000L
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val PRETTY = Json { prettyPrint = true; encodeDefaults = true }
    }
}
