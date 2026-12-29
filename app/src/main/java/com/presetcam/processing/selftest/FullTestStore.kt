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
    fun export(plan: List<TestCase>, snap: RunSnapshot, diagnostics: String, phoneNow: String? = null): File {
        val dir = dir(snap.info.runId)
        // The plain zip has no full-size files, so they are listed, not shown.
        val x = extras(snap, phoneNow).let { e -> e.copy(originals = e.originals.mapValues { (_, l) -> l.map { it.copy(isPicture = false, src = "") } }) }
        File(dir, "report.html").writeText(FullTestReport.html(plan, snap, x))
        File(dir, "report.md").writeText(FullTestReport.markdown(plan, snap, x))
        File(dir, "photos.html").writeText(FullTestReport.viewer(plan, snap, x))
        File(dir, "results.csv").writeText(FullTestReport.csv(plan, snap))
        File(dir, "run.json").writeText(PRETTY.encodeToString(RunSnapshot.serializer(), snap))
        File(dir, "diagnostics.txt").writeText(diagnostics)
        // This version's crashes, native crashes, ANRs, freezes and system kills, as the recorder filed them.
        com.presetcam.diagnostics.recorder.CrashRecorder.current?.copyVersionInto(File(dir, RECORDER_DIR))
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

    /** What the results export wrote: the files, where, their total size and anything it could not read. */
    data class ResultsExport(val parts: List<String>, val photos: Int, val bytes: Long, val missing: Int, val folder: String, val zipped: Boolean)

    /** A full-size file a camera case saved. */
    private data class Item(val caseId: String, val name: String, val uri: android.net.Uri, val size: Long, val ext: String, val mime: String, val detail: String) {
        val file: String get() = "${caseId}_$name.$ext".replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val isPicture: Boolean get() = ext == "jpg" || ext == "png"
    }

    private fun originals(runId: String): Pair<List<Item>, Int> {
        val resolver = context.contentResolver
        val lines = File(dir(runId), ORIGINALS).takeIf { it.exists() }?.readLines().orEmpty().mapNotNull { line ->
            line.split('\t').takeIf { it.size >= 3 }?.let { Triple(it[0], it[1], android.net.Uri.parse(it[2])) }
        }.distinctBy { it.third }
        var missing = 0
        val items = lines.mapNotNull { (caseId, name, uri) ->
            val cols = arrayOf(android.provider.OpenableColumns.SIZE, android.provider.MediaStore.MediaColumns.WIDTH, android.provider.MediaStore.MediaColumns.HEIGHT)
            val row = runCatching {
                resolver.query(uri, cols, null, null, null)?.use { c ->
                    if (!c.moveToFirst()) null else Triple(c.getLong(0), if (c.isNull(1)) 0 else c.getInt(1), if (c.isNull(2)) 0 else c.getInt(2))
                }
            }.getOrNull() ?: runCatching {
                resolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c -> if (c.moveToFirst()) Triple(c.getLong(0), 0, 0) else null }
            }.getOrNull()
            if (row == null || row.first <= 0L) {
                missing++
                null
            } else {
                val mime = resolver.getType(uri) ?: "image/jpeg"
                val ext = when (mime) {
                    "image/x-adobe-dng", "image/dng" -> "dng"
                    "image/heic", "image/heif" -> "heic"
                    "image/png" -> "png"
                    "video/mp4" -> "mp4"
                    else -> "jpg"
                }
                val px = if (row.second > 0 && row.third > 0) "${row.second} x ${row.third} px, " else ""
                Item(caseId, name, uri, row.first, ext, mime, "$px${kb(row.first)}, ${ext.uppercase(Locale.US)}")
            }
        }
        return items to missing
    }

    /** Size and pixel size of every picture in the run folder, by its path in the report. */
    private fun pictureInfo(dir: File): Map<String, String> = File(dir, IMAGES).listFiles().orEmpty().filter { it.isFile }.associate { f ->
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { android.graphics.BitmapFactory.decodeFile(f.path, o) }
        val px = if (o.outWidth > 0) "${o.outWidth} x ${o.outHeight} px, " else ""
        "$IMAGES/${f.name}" to "$px${kb(f.length())}"
    }

    /** The newest run before [runId] that has results, as its id and results. */
    private fun previousRun(runId: String): Pair<String, Map<String, CaseResult>>? =
        root.listFiles().orEmpty().filter { it.isDirectory && it.name < runId }.sortedByDescending { it.name }.firstNotNullOfOrNull { d ->
            readResults(d).takeIf { rs -> rs.any { it.status != com.presetcam.domain.selftest.CaseStatus.SKIP } }?.let { d.name to it.associateBy { r -> r.id } }
        }

    private fun kb(bytes: Long): String = if (bytes >= 1_000_000) "%.1f MB".format(Locale.US, bytes / 1_000_000.0) else "${bytes / 1000} KB"

    /** What the report shows beside the results: the phone now, picture sizes, the full-size files. */
    fun extras(snap: RunSnapshot, phoneNow: String?, src: (String) -> String = { it }, originalSrc: (String) -> String = { it }): FullTestReport.Extras {
        val (items, _) = originals(snap.info.runId)
        val prev = previousRun(snap.info.runId)
        return FullTestReport.Extras(
            previousRun = prev?.first,
            previous = prev?.second.orEmpty(),
            phoneNow = phoneNow,
            files = pictureInfo(dir(snap.info.runId)),
            originals = items.groupBy { it.caseId }.mapValues { (_, l) -> l.map { FullTestReport.Original(it.file, it.detail, originalSrc(it.file), it.isPicture) } },
            src = src,
        )
    }

    /**
     * The results, with every picture at full size, written to Downloads/[FOLDER] for sending to a
     * chat: one HTML file with everything inside when it fits under [PART_LIMIT]; otherwise numbered
     * zips under [PART_LIMIT] each. Each zip has its own index.html and cases.md listing just the
     * cases whose files it holds (with their full results), so any part reads on its own. Part 1
     * also has the whole report, the CSV, run.json and the diagnostics.
     */
    fun exportResults(plan: List<TestCase>, snap: RunSnapshot, phoneNow: String?, diagnostics: String): ResultsExport {
        val runId = snap.info.runId
        val runDir = dir(runId)
        export(plan, snap, diagnostics, phoneNow)
        val (items, missing) = originals(runId)
        val pictures = File(runDir, IMAGES).listFiles().orEmpty().filter { it.isFile }.sortedBy { it.name }
        val picBytes = pictures.sumOf { it.length() }
        val origBytes = items.sumOf { it.size }
        val textRoom = 600_000L + plan.size * 2_500L
        // Base64 makes embedded files a third bigger.
        val single = (picBytes + origBytes) * 4 / 3 + textRoom <= PART_LIMIT
        val counts = FullTestReport.counts(plan, snap)
        val stamp = "${runId}_${counts.done}of${counts.total}"
        if (single) {
            val name = "Lumora-selftest_$stamp.html"
            val x = extras(snap, phoneNow, src = { "$EMBED$it$EMBED_END" }, originalSrc = { "$EMBED$ORIG$it$EMBED_END" })
            val html = FullTestReport.html(plan, snap, x.copy(partNote = "One file: every picture and full-size photo is inside it."))
            val byName = items.associateBy { it.file }
            val ok = writeDownload(name, "text/html") { out ->
                val w = out.buffered()
                var at = 0
                val token = Regex("${Regex.escape(EMBED)}(.*?)${Regex.escape(EMBED_END)}")
                token.findAll(html).forEach { m ->
                    w.write(html.substring(at, m.range.first).toByteArray())
                    val ref = m.groupValues[1]
                    if (ref.startsWith(ORIG)) {
                        val item = byName[ref.removePrefix(ORIG)]
                        w.write("data:${item?.mime ?: "application/octet-stream"};base64,".toByteArray())
                        item?.let { context.contentResolver.openInputStream(it.uri)?.use { input -> base64(input, w) } }
                    } else {
                        val f = File(runDir, ref)
                        w.write("data:${if (ref.endsWith(".png")) "image/png" else "image/jpeg"};base64,".toByteArray())
                        if (f.exists()) f.inputStream().use { base64(it, w) }
                    }
                    at = m.range.last + 1
                }
                val tail = html.substring(at)
                val end = tail.lastIndexOf("</body>")
                val log = "<details><summary>App log (diagnostics)</summary><pre>" + escapeHtml(diagnostics.takeLast(LOG_IN_FILE)) + "</pre></details>\n" +
                    "<details><summary>Crashes, freezes and system kills of this version</summary><pre>" +
                    escapeHtml(recorderText(File(runDir, RECORDER_DIR))) + "</pre></details>\n"
                if (end >= 0) {
                    w.write(tail.substring(0, end).toByteArray())
                    w.write(log.toByteArray())
                    w.write(tail.substring(end).toByteArray())
                } else {
                    w.write(tail.toByteArray())
                    w.write(log.toByteArray())
                }
                w.flush()
            }
            return ResultsExport(if (ok) listOf(name) else emptyList(), items.size, picBytes + origBytes, missing, "Download/$FOLDER", zipped = false)
        }
        // Split: group each case's files together, in plan order, greedily under the limit.
        data class Entry(val case: String, val path: String, val size: Long, val file: File? = null, val item: Item? = null)
        val owner = Regex("^([A-Z]+-?[A-Z]*-?\\d+[A-Za-z]*)")
        val caseIds = plan.map { it.id }.toSet()
        fun caseOf(name: String): String = caseIds.filter { name.startsWith(it) }.maxByOrNull { it.length } ?: owner.find(name)?.value ?: "other"
        val entries = pictures.map { Entry(caseOf(it.name), "$IMAGES/${it.name}", it.length(), file = it) } +
            items.map { Entry(it.caseId, "fullsize/${it.file}", it.size, item = it) }
        val order = plan.mapIndexed { i, tc -> tc.id to i }.toMap()
        val byCase = entries.groupBy { it.case }.toList().sortedBy { order[it.first] ?: Int.MAX_VALUE }
        val reportFiles = listOf("report.html", "report.md", "results.csv", "run.json", "diagnostics.txt", "photos.html").map { File(runDir, it) }.filter { it.exists() } +
            File(runDir, RECORDER_DIR).walkTopDown().filter { it.isFile }.sortedBy { it.path }.toList()
        val firstRoom = reportFiles.sumOf { it.length() }
        val groups = mutableListOf<MutableList<Pair<String, List<Entry>>>>(mutableListOf())
        var used = firstRoom + textRoom
        byCase.forEach { (case, list) ->
            val size = list.sumOf { it.size }
            if (groups.last().isNotEmpty() && used + size > PART_LIMIT) {
                groups += mutableListOf<Pair<String, List<Entry>>>()
                used = textRoom
            }
            groups.last() += case to list
            used += size
        }
        // Cases with no files go in part 1's index too (they are in its full report).
        val written = mutableListOf<String>()
        groups.forEachIndexed { i, group ->
            val name = "Lumora-selftest_${stamp}_part${i + 1}of${groups.size}.zip"
            val cases = group.map { it.first }.toSet()
            val only = if (i == 0) cases + plan.map { it.id }.filter { id -> byCase.none { it.first == id } } else cases
            val note = "Part ${i + 1} of ${groups.size}: the cases whose pictures are in this zip, with their full results." +
                if (i == 0) " report.html here is the whole run." else " Part 1 has the whole report."
            val x = extras(snap, phoneNow, originalSrc = { "fullsize/$it" }).copy(only = only, partNote = note)
            val ok = writeDownload(name, "application/zip") { out ->
                ZipOutputStream(out.buffered()).use { zip ->
                    fun text(path: String, body: String) {
                        zip.putNextEntry(ZipEntry(path))
                        zip.write(body.toByteArray())
                        zip.closeEntry()
                    }
                    text("index.html", FullTestReport.html(plan, snap, x))
                    text("cases.md", FullTestReport.markdown(plan, snap, x))
                    text("photos-in-this-part.html", FullTestReport.viewer(plan, snap, x))
                    if (i == 0) reportFiles.forEach { f ->
                        zip.putNextEntry(ZipEntry(f.relativeTo(runDir).invariantSeparatorsPath))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                    group.flatMap { it.second }.forEach { e ->
                        zip.putNextEntry(ZipEntry(e.path))
                        if (e.file != null) e.file.inputStream().use { it.copyTo(zip) }
                        e.item?.let { item -> context.contentResolver.openInputStream(item.uri)?.use { it.copyTo(zip) } }
                        zip.closeEntry()
                    }
                }
            }
            if (ok) written += name
        }
        return ResultsExport(written, items.size, picBytes + origBytes, missing, "Download/$FOLDER", zipped = true)
    }

    /** The recorder's files for the one-file export: the readme, then each record, newest version's only. */
    private fun recorderText(dir: File): String {
        if (!dir.isDirectory) return "(no recorder files: none were recorded)"
        val files = dir.walkTopDown().filter { it.isFile && it.name != "log.txt" }.sortedBy { if (it.name == "README.txt") "" else it.path }.toList()
        val text = files.joinToString("\n") { f -> "=== ${f.relativeTo(dir).invariantSeparatorsPath}\n" + f.readText() }
        return if (text.length > LOG_IN_FILE) text.take(LOG_IN_FILE) + "\n(cut here: the zip export has every record)" else text
    }

    private fun base64(input: java.io.InputStream, out: java.io.OutputStream) {
        val b64 = android.util.Base64OutputStream(object : java.io.FilterOutputStream(out) {
            override fun close() = flush()
        }, android.util.Base64.NO_WRAP)
        input.copyTo(b64)
        b64.close()
    }

    /** Writes a file into the phone's Downloads folder (no permission needed from Android 10). */
    private fun writeDownload(name: String, mime: String, write: (java.io.OutputStream) -> Unit): Boolean {
        val resolver = context.contentResolver
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime)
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
        val f = File(share, "Lumora-selftest-report.html")
        f.writeText(FullTestReport.html(plan, snap, extras(snap, null)))
        return f
    }

    private companion object {
        const val STATE = "state.json"
        const val RESULTS = "results.jsonl"
        const val IMAGES = "images"
        const val ZIP_PREFIX = "Lumora-selftest_"
        const val ORIGINALS = "originals.tsv"
        const val FOLDER = "Lumora self-test"
        /** Under the 30 MB a file can be when sent in a chat app. */
        const val PART_LIMIT = 28_000_000L
        const val EMBED = "@@EMBED:"
        const val EMBED_END = "@@"
        const val ORIG = "orig:"
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val PRETTY = Json { prettyPrint = true; encodeDefaults = true }
    }
}

private const val LOG_IN_FILE = 400_000
private const val RECORDER_DIR = "crashes-and-freezes"

private fun escapeHtml(t: String): String = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
