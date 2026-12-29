package com.presetcam.diagnostics.recorder

import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds the one zip of the Export diagnostics button (docs/design/crash-reporting.md, 9): an
 * index, the device, then a folder per version with its records, its part of the app log and each
 * of its self-test runs as a zip; and puts one version's records into a self-test run (10).
 */
class DiagnosticsExporter(
    private val store: RecordStore,
    /** The app log, oldest file first (events.1.log, events.log). */
    private val timeline: List<File>,
    /** probe/fulltest: one folder per self-test run. */
    private val selfTestRoot: File?,
    private val device: String,
    /** Lines about what this phone's Android records (e.g. no native crashes before Android 11). */
    private val limits: List<String>,
) {
    data class VersionSummary(
        val version: VersionKey,
        val counts: Map<RecordKind, Int>,
        val counters: Map<String, Int>,
        val sessions: Int,
        val firstSeen: Long?,
        val lastSeen: Long?,
        val runs: List<String>,
        val logLines: Int,
    )

    data class Summary(val versions: List<VersionSummary>, val missingRuns: List<String>, val bytes: Long)

    /** Thrown out of [export] when [cancelled] turned true; the part written is deleted. */
    class Cancelled : Exception("Export cancelled")

    /** About how many bytes the export reads (and, with pictures stored as they are, about its size). */
    fun estimate(): Long {
        val records = store.versions().sumOf { v -> store.versionDir(v).walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        val logs = timeline.filter { it.isFile }.sumOf { it.length() }
        val tests = selfTestRoot?.listFiles { f -> f.isDirectory }.orEmpty().sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        return records + logs + tests
    }

    private var doneBytes = 0L
    private var totalBytes = 1L
    private var onProgress: ((Long, Long) -> Unit)? = null
    private var isCancelled: () -> Boolean = { false }

    private fun advance(bytes: Long) {
        if (isCancelled()) throw Cancelled()
        doneBytes += bytes
        onProgress?.invoke(doneBytes.coerceAtMost(totalBytes), totalBytes)
    }

    /**
     * Writes the export to [out]; [now] is the export's time, for the index. [progress] hears the
     * bytes done of about [estimate]; [cancelled] is asked after every file, and a true answer
     * deletes [out] and throws [Cancelled].
     */
    fun export(out: File, now: Long, progress: ((Long, Long) -> Unit)? = null, cancelled: () -> Boolean = { false }): Summary {
        doneBytes = 0
        totalBytes = estimate().coerceAtLeast(1)
        onProgress = progress
        isCancelled = cancelled
        return try {
            exportAll(out, now).also { progress?.invoke(totalBytes, totalBytes) }
        } catch (c: Cancelled) {
            out.delete()
            throw c
        }
    }

    private fun exportAll(out: File, now: Long): Summary {
        val logs = splitLog()
        onProgress?.invoke(0, totalBytes)
        val runs = runsByVersion()
        val sessions = store.sessions()
        val versions = (store.versions() + runs.keys + logs.keys.filterNotNull() + sessions.map { it.version })
            .distinct()
            .sortedWith(compareByDescending<VersionKey> { it.code }.thenBy { it.name })
        val summaries = versions.map { v ->
            val mine = sessions.filter { it.version == v }
            VersionSummary(
                v, RecordKind.entries.associateWith { store.records(v, it).size }, store.counters(v), mine.size,
                mine.minOfOrNull { it.startWall }, mine.maxOfOrNull { it.startWall },
                runs[v].orEmpty().map { it.name }, logs[v]?.size ?: 0,
            )
        }
        val missing = mutableListOf<String>()
        out.parentFile?.mkdirs()
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            text(zip, "index.md", indexMarkdown(summaries, now))
            text(zip, "index.json", indexJson(summaries, now))
            text(zip, "device.txt", device + "\n")
            logs[null]?.let { text(zip, "log-before-the-first-start.txt", it.joinToString("\n", postfix = "\n")) }
            summaries.forEach { s ->
                val dir = s.version.label + "/"
                writeRecords(zip, dir, s.version)
                logs[s.version]?.let {
                    text(zip, dir + "log.txt", it.joinToString("\n", postfix = "\n"))
                    advance(it.sumOf { line -> line.length + 1L })
                }
                runs[s.version].orEmpty().forEach { run ->
                    if (!run.isDirectory) {
                        missing += run.name
                    } else {
                        zip.setLevel(Deflater.NO_COMPRESSION)
                        zip.putNextEntry(ZipEntry("${dir}selftests/${run.name}.zip"))
                        runZip(run, zip)
                        zip.closeEntry()
                        zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                    }
                }
            }
        }
        return Summary(summaries, missing, out.length())
    }

    /** One version's records, counts and log under [prefix] in [zip] (a self-test export). */
    fun writeVersion(zip: ZipOutputStream, prefix: String, v: VersionKey) {
        writeRecords(zip, prefix, v)
        splitLog()[v]?.let { text(zip, prefix + "log.txt", it.joinToString("\n", postfix = "\n")) }
        text(zip, prefix + "README.txt", readme(v))
    }

    /** The same, as files in [dir] (a self-test run folder, which its exports then pack). */
    fun copyVersion(dir: File, v: VersionKey) {
        try {
            dir.deleteRecursively()
            dir.mkdirs()
            val src = store.versionDir(v)
            if (src.isDirectory) src.copyRecursively(dir, overwrite = true)
            splitLog()[v]?.let { File(dir, "log.txt").writeText(it.joinToString("\n", postfix = "\n")) }
            File(dir, "README.txt").writeText(readme(v))
        } catch (ignored: IOException) {
            // A self-test export goes on without them.
        }
    }

    private fun readme(v: VersionKey): String {
        val c = RecordKind.entries.joinToString(", ") { "${store.records(v, it).size} ${it.title.lowercase()}" }
        return "Crashes, freezes and system kills Lumora ${v.label} recorded on this phone: $c.\n" +
            "No photos, locations or file names are in these files.\n" + limits.joinToString("\n", postfix = "\n")
    }

    private fun writeRecords(zip: ZipOutputStream, prefix: String, v: VersionKey) {
        val base = store.versionDir(v)
        if (!base.isDirectory) return
        base.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.sortedBy { it.path }.forEach { f ->
            file(zip, prefix + f.relativeTo(base).invariantSeparatorsPath, f)
        }
    }

    /** The app log split at each "=== App start: Lumora <name> (<code>, ..." line, scrubbed. */
    fun splitLog(): Map<VersionKey?, List<String>> {
        val out = linkedMapOf<VersionKey?, MutableList<String>>()
        var current: VersionKey? = null
        val start = Regex("""=== App start: Lumora (\S+) \((\d+)""")
        timeline.filter { it.isFile }.forEach { f ->
            try {
                f.forEachLine { line ->
                    start.find(line)?.let { m -> current = VersionKey(m.groupValues[2].toLong(), m.groupValues[1]) }
                    out.getOrPut(current) { mutableListOf() } += Scrubber.clean(line)
                }
            } catch (ignored: IOException) {
                out.getOrPut(current) { mutableListOf() } += "(could not read ${f.name})"
            }
        }
        return out
    }

    /** Self-test runs by the version in their state.json ("1.23.27 (69, debug build)"). */
    private fun runsByVersion(): Map<VersionKey, List<File>> {
        val dirs = selfTestRoot?.listFiles { f -> f.isDirectory }.orEmpty().sortedBy { it.name }
        val app = Regex(""""appVersion"\s*:\s*"([^"(]+?)\s*\((\d+)""")
        return dirs.mapNotNull { d ->
            val state = File(d, "state.json")
            val m = try { if (state.exists()) app.find(state.readText()) else null } catch (ignored: IOException) { null }
            val v = m?.let { VersionKey(it.groupValues[2].toLong(), it.groupValues[1].trim()) } ?: VersionKey.UNKNOWN
            v to d
        }.groupBy({ it.first }, { it.second })
    }

    /** A run folder as a zip, written into [out] without closing it; pictures are not compressed again. */
    private fun runZip(run: File, out: OutputStream) {
        ZipOutputStream(KeepOpen(out)).use { inner ->
            run.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.sortedBy { it.path }.forEach { f ->
                val picture = f.extension.lowercase() in PICTURES
                inner.setLevel(if (picture) Deflater.NO_COMPRESSION else Deflater.DEFAULT_COMPRESSION)
                file(inner, f.relativeTo(run).invariantSeparatorsPath, f)
            }
        }
    }

    private fun text(zip: ZipOutputStream, path: String, body: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(body.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun file(zip: ZipOutputStream, path: String, f: File) {
        zip.putNextEntry(ZipEntry(path))
        try {
            f.inputStream().use { it.copyTo(zip) }
        } catch (e: IOException) {
            zip.write("(could not read this file: ${e.message.orEmpty()})".toByteArray())
        }
        zip.closeEntry()
        advance(f.length())
    }

    private fun indexMarkdown(all: List<VersionSummary>, now: Long): String = buildString {
        appendLine("# Lumora diagnostics, by version")
        appendLine()
        appendLine("Exported ${ExitFiler.stamp(now)} UTC. Newest version first. Each folder holds that version's records")
        appendLine("(crashes, native crashes, ANRs, freezes, system kills), its part of the app log and its self-test runs.")
        appendLine("No photos, locations or file names are in the records or logs; the self-test zips are as the app exported them.")
        limits.forEach { appendLine("- $it") }
        appendLine()
        appendLine(
            "| Version | Sessions | First start | Last start | Crashes | Native | ANRs | Freezes | Stalls 0.5-2 s | " +
                "Preview stalls | Slow photos | Killed | Self-tests |",
        )
        appendLine("|---|---|---|---|---|---|---|---|---|---|---|---|---|")
        all.forEach { s ->
            val stalls = (s.counters["stall_500_1000"] ?: 0) + (s.counters["stall_1000_2000"] ?: 0)
            val preview = (s.counters["preview_stall_500_2000"] ?: 0) + (s.counters["preview_stall_2000_plus"] ?: 0)
            appendLine(
                "| ${s.version.label} | ${s.sessions} | ${s.firstSeen?.let { ExitFiler.stamp(it) } ?: "-"} | ${s.lastSeen?.let { ExitFiler.stamp(it) } ?: "-"} | " +
                    "${s.counts[RecordKind.CRASH]} | ${s.counts[RecordKind.NATIVE]} | ${s.counts[RecordKind.ANR]} | ${s.counts[RecordKind.FREEZE]} | $stalls | " +
                    "$preview | ${s.counters["slow_captures"] ?: 0} | ${s.counts[RecordKind.EXIT]} | ${s.runs.size} |",
            )
        }
        appendLine()
        appendLine("Preview stalls count every gap of 0.5 s or more while the camera was open and in front; up to 20 per start have a record.")
        val frameLines = all.flatMap { s -> frameLines(s) }
        if (frameLines.isNotEmpty()) {
            appendLine()
            appendLine("## Frames per screen (over 32 ms is a visible hitch, over 700 ms a frozen frame)")
            appendLine()
            appendLine("| Version | Screen | Frames | Over 32 ms | Over 700 ms |")
            appendLine("|---|---|---|---|---|")
            frameLines.forEach { appendLine(it) }
        }
        appendLine()
        appendLine("## What may be missing")
        appendLine()
        val noExits = all.filter { (it.counters[RecordStore.EXIT_READS] ?: 0) == 0 && it.sessions > 0 }
        appendLine(
            if (noExits.isEmpty()) {
                "- Android's own exit records (native crashes, ANRs, system kills) were read for every version listed."
            } else {
                "- Android's own exit records (native crashes, ANRs, system kills) were never read for: " +
                    noExits.joinToString(", ") { it.version.label } + ". Android keeps them for apps from Android 11, and the " +
                    "recorder reads them at the next start, so a version's last exits show only after a later start."
            },
        )
        all.forEach { s ->
            val cut = s.counters[RecordStore.TRIMMED] ?: 0
            val removed = s.counters[RecordStore.REMOVED_FOR_SPACE] ?: 0
            if (cut > 0 || removed > 0) {
                appendLine("- ${s.version.label}: $cut record(s) cut in the middle to stay under 512 KB, $removed oldest record(s) removed to keep the recorder under 20 MB.")
            }
        }
        val dropped = store.dropped()
        if (dropped.isNotEmpty()) appendLine("- Whole older versions removed to keep the recorder under 20 MB: ${dropped.joinToString(", ")}.")
        if (all.none { (it.counters[RecordStore.TRIMMED] ?: 0) + (it.counters[RecordStore.REMOVED_FOR_SPACE] ?: 0) > 0 } && dropped.isEmpty()) {
            appendLine("- No record was cut or removed.")
        }
    }

    private fun frameLines(s: VersionSummary): List<String> {
        val screens = s.counters.keys.mapNotNull { Regex("^frames_(.+)_all$").find(it)?.groupValues?.get(1) }.sorted()
        return screens.map { sc ->
            "| ${s.version.label} | $sc | ${s.counters["frames_${sc}_all"] ?: 0} | ${s.counters["frames_${sc}_over_32ms"] ?: 0} | " +
                "${s.counters["frames_${sc}_over_700ms"] ?: 0} |"
        }
    }

    private fun indexJson(all: List<VersionSummary>, now: Long): String = buildString {
        append("{\"exported\":").append(q(ExitFiler.stamp(now))).append(",\"limits\":[").append(limits.joinToString(",") { q(it) }).append("],\"versions\":[")
        all.forEachIndexed { i, s ->
            if (i > 0) append(',')
            append("{\"name\":").append(q(s.version.name)).append(",\"code\":").append(s.version.code)
            append(",\"folder\":").append(q(s.version.label)).append(",\"sessions\":").append(s.sessions)
            RecordKind.entries.forEach { k -> append(",\"").append(k.dir).append("\":").append(s.counts[k] ?: 0) }
            s.counters.toSortedMap().forEach { (k, n) -> append(",").append(q(k)).append(':').append(n) }
            append(",\"selftests\":[").append(s.runs.joinToString(",") { q(it) }).append("],\"log_lines\":").append(s.logLines).append('}')
        }
        append("]}\n")
    }

    private fun q(s: String): String = buildString {
        append('"')
        s.forEach { c ->
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c < ' ' -> append(String.format(java.util.Locale.US, "\\u%04x", c.code))
                else -> append(c)
            }
        }
        append('"')
    }

    private companion object {
        val PICTURES = setOf("jpg", "jpeg", "png", "webp", "heic", "dng", "mp4")
    }
}

/** Passes writes on to [out] and, closed, only flushes it: a run's zip goes inside the export's zip, which stays open. */
private class KeepOpen(out: OutputStream) : FilterOutputStream(out) {
    override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)

    override fun close() = flush()
}
