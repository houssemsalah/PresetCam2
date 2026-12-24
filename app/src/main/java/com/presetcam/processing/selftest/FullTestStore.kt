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

    /** Saves a JPEG copy of [bitmap] (a camera photo, at most 1600 px) under the run's images. */
    fun saveJpeg(runId: String, name: String, bitmap: Bitmap): String? = try {
        val safe = name.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".jpg"
        File(imagesDir(runId), safe).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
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
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val PRETTY = Json { prettyPrint = true; encodeDefaults = true }
    }
}
