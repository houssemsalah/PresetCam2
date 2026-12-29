package com.presetcam.diagnostics.recorder

import java.io.File
import java.io.IOException

/** The build a record belongs to. [code] -1 is a record that could not be tied to any build. */
data class VersionKey(val code: Long, val name: String) {
    /** Folder in the app's storage: "70-1.23.28". */
    val folder: String get() = "$code-${safe(name)}"

    /** Folder in the export and label in the index: "1.23.28 (70)". */
    val label: String get() = if (code < 0) "unknown version" else "${safe(name)} ($code)"

    companion object {
        val UNKNOWN = VersionKey(-1, "unknown")

        fun parseFolder(folder: String): VersionKey? {
            val m = Regex("^(-?\\d+)-(.+)$").find(folder) ?: return null
            return VersionKey(m.groupValues[1].toLongOrNull() ?: return null, m.groupValues[2])
        }

        /** Letters a-z and A-Z, digits and ._+- kept, anything else "_", at most 60 (no regular expression: it runs at start). */
        internal fun safe(s: String): String {
            val out = StringBuilder(minOf(s.length, MAX_SAFE))
            for (c in s) {
                if (out.length == MAX_SAFE) break
                val keep = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '.' || c == '_' || c == '+' || c == '-'
                out.append(if (keep) c else '_')
            }
            return out.toString().ifEmpty { "_" }
        }

        private const val MAX_SAFE = 60
    }
}

/** The kinds of record, each in its own folder of a version. */
enum class RecordKind(val dir: String, val title: String) {
    CRASH("crashes", "Crashes"),
    NATIVE("native", "Native crashes"),
    ANR("anr", "ANRs (app not responding)"),
    FREEZE("freezes", "Freezes of 2 s or more"),
    EXIT("exits", "Killed by the system"),
    PREVIEW("preview-stalls", "Preview stalls of 0.5 s or more"),
    CAPTURE("slow-captures", "Photos over 3 times their save budget"),
}

/** One process start of the app: what links an exit the system reports later to its build. */
data class Session(val id: String, val pid: Int, val startWall: Long, val version: VersionKey, val buildType: String) {
    fun line(): String = listOf(id, pid, startWall, version.code, VersionKey.safe(version.name), VersionKey.safe(buildType)).joinToString("\t")

    companion object {
        fun parse(line: String): Session? {
            val p = line.split('\t')
            if (p.size < 6) return null
            return Session(
                id = p[0].takeIf { it.isNotBlank() } ?: return null,
                pid = p[1].toIntOrNull() ?: return null,
                startWall = p[2].toLongOrNull() ?: return null,
                version = VersionKey(p[3].toLongOrNull() ?: return null, p[4]),
                buildType = p[5],
            )
        }
    }
}

/**
 * Where the recorder keeps everything (docs/design/crash-reporting.md, 8):
 * `root/sessions.tsv`, `root/seen.txt`, `root/v/<code>-<name>/<kind>/<record>.txt`,
 * `root/v/<..>/exits.csv` and `root/v/<..>/counts.txt`. Every write keeps the whole store under
 * [budgetBytes], dropping the oldest version first and then the oldest record of the largest kind.
 */
class RecordStore(
    val root: File,
    private val budgetBytes: Long = 20L * 1024 * 1024,
    private val maxRecordChars: Int = 512 * 1024,
) {
    private val versionsDir: File get() = File(root, "v")
    val sessionsFile: File get() = File(root, "sessions.tsv")
    val seenFile: File get() = File(root, "seen.txt")

    fun versionDir(v: VersionKey): File = File(versionsDir, v.folder)

    /** Every version that has anything, newest build code first (unknown last). */
    fun versions(): List<VersionKey> =
        versionsDir.listFiles { f -> f.isDirectory }.orEmpty()
            .mapNotNull { VersionKey.parseFolder(it.name) }
            .sortedWith(compareByDescending<VersionKey> { it.code }.thenBy { it.name })

    fun records(v: VersionKey, kind: RecordKind): List<File> =
        File(versionDir(v), kind.dir).listFiles { f -> f.isFile && f.name.endsWith(".txt") }.orEmpty().sortedBy { it.name }

    /**
     * Writes one record (already scrubbed by the caller) as `<stamp>_<slug>.txt`, replacing a record
     * of that name (a freeze that is still going is rewritten as it grows). Over the size limit, the
     * middle is cut, keeping the start (what crashed, where) and the end (the last actions).
     */
    @Synchronized
    fun write(v: VersionKey, kind: RecordKind, name: String, text: String): File? = try {
        val dir = File(versionDir(v), kind.dir).also { it.mkdirs() }
        val file = File(dir, safeName(name) + ".txt")
        val tmp = File(dir, file.name + ".tmp")
        if (text.length > maxRecordChars) bump(v, TRIMMED)
        tmp.writeText(trimMiddle(text, maxRecordChars))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
        enforceBudget(keep = file)
        file
    } catch (ignored: IOException) {
        null
    }

    @Synchronized
    fun rename(file: File, name: String): File {
        val target = File(file.parentFile, safeName(name) + ".txt")
        return if (file.renameTo(target)) target else file
    }

    @Synchronized
    fun appendExit(v: VersionKey, csvLine: String) {
        try {
            val f = File(versionDir(v), "exits.csv")
            f.parentFile?.mkdirs()
            if (!f.exists()) f.writeText("time,pid,reason,status,importance,pss_kb,rss_kb,description\n")
            f.appendText(csvLine.trimEnd() + "\n")
        } catch (ignored: IOException) {
            // A missing context line never stops the recording.
        }
    }

    /** Counters per version that are not records (short stalls), kept as "key=value" lines. */
    @Synchronized
    fun bump(v: VersionKey, key: String, by: Int = 1) {
        val all = counters(v).toMutableMap()
        all[key] = (all[key] ?: 0) + by
        try {
            val f = File(versionDir(v), "counts.txt")
            f.parentFile?.mkdirs()
            replaceAtomically(f, all.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}\n" })
        } catch (ignored: IOException) {
            // Counters are context; a failed write is not worth more than that.
        }
    }

    /** Several counters in one write (the heartbeat's frame counts). */
    @Synchronized
    fun bumpAll(v: VersionKey, by: Map<String, Int>) {
        if (by.isEmpty()) return
        val all = counters(v).toMutableMap()
        by.forEach { (k, n) -> all[k] = (all[k] ?: 0) + n }
        try {
            val f = File(versionDir(v), "counts.txt")
            f.parentFile?.mkdirs()
            replaceAtomically(f, all.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}\n" })
        } catch (ignored: IOException) {
            // Counters are context; a failed write is not worth more than that.
        }
    }

    /** Keeps the larger of a counter and [value] (the slowest start check). */
    @Synchronized
    fun raise(v: VersionKey, key: String, value: Int) {
        val all = counters(v).toMutableMap()
        if ((all[key] ?: Int.MIN_VALUE) >= value) return
        all[key] = value
        try {
            val f = File(versionDir(v), "counts.txt")
            f.parentFile?.mkdirs()
            replaceAtomically(f, all.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}\n" })
        } catch (ignored: IOException) {
            // Counters are context; a failed write is not worth more than that.
        }
    }

    fun counters(v: VersionKey): Map<String, Int> = try {
        val f = File(versionDir(v), "counts.txt")
        if (!f.exists()) emptyMap() else f.readLines().mapNotNull { line ->
            val eq = line.indexOf('=')
            if (eq <= 0) null else line.substring(0, eq) to (line.substring(eq + 1).toIntOrNull() ?: return@mapNotNull null)
        }.toMap()
    } catch (ignored: IOException) {
        emptyMap()
    }

    @Synchronized
    /** Rewrites a small index file whole through a temporary one, so a process dying mid-write leaves the old copy. */
    private fun replaceAtomically(file: File, text: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            file.writeText(text)
            tmp.delete()
        }
    }

    fun addSession(s: Session, keep: Int = 500) {
        try {
            root.mkdirs()
            val lines = (if (sessionsFile.exists()) sessionsFile.readLines() else emptyList()).filter { it.isNotBlank() } + s.line()
            replaceAtomically(sessionsFile, lines.takeLast(keep).joinToString("\n", postfix = "\n"))
        } catch (ignored: IOException) {
            // Without the line, a later exit falls back to the summary the system keeps.
        }
    }

    fun sessions(): List<Session> = try {
        if (sessionsFile.exists()) sessionsFile.readLines().mapNotNull { Session.parse(it) } else emptyList()
    } catch (ignored: IOException) {
        emptyList()
    }

    fun seen(): MutableSet<String> = try {
        if (seenFile.exists()) seenFile.readLines().filter { it.isNotBlank() }.toMutableSet() else mutableSetOf()
    } catch (ignored: IOException) {
        mutableSetOf()
    }

    @Synchronized
    fun saveSeen(keys: Collection<String>, keep: Int = 400) {
        try {
            root.mkdirs()
            replaceAtomically(seenFile, keys.toList().takeLast(keep).joinToString("\n", postfix = "\n"))
        } catch (ignored: IOException) {
            // Worst case an exit is filed a second time; it is never lost.
        }
    }

    /** Total bytes of the version folders (sessions and rings are small and kept apart). */
    fun size(): Long = versionsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    @Synchronized
    fun enforceBudget(keep: File? = null) {
        var total = size()
        if (total <= budgetBytes) return
        // Oldest version first: the lowest build code (unknown, -1, goes before every real build).
        val oldestFirst = versions().sortedWith(compareBy<VersionKey> { it.code }.thenBy { it.name })
        for (v in oldestFirst) {
            if (total <= budgetBytes) return
            if (v == oldestFirst.last()) break
            val dir = versionDir(v)
            if (keep != null && keep.path.startsWith(dir.path + File.separator)) continue
            total -= dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            dir.deleteRecursively()
            noteDropped(v)
        }
        // Still over with one version left: its oldest records, from the largest kind.
        val v = versions().firstOrNull() ?: return
        while (total > budgetBytes) {
            val largest = RecordKind.entries.maxByOrNull { k -> records(v, k).sumOf { it.length() } } ?: return
            val victim = records(v, largest).firstOrNull { it != keep } ?: return
            total -= victim.length()
            victim.delete()
            bump(v, REMOVED_FOR_SPACE)
        }
    }

    val droppedFile: File get() = File(root, "dropped.txt")

    private fun noteDropped(v: VersionKey) {
        try {
            droppedFile.appendText("${v.label}\n")
        } catch (ignored: IOException) {
            // The index then does not name it; nothing else depends on it.
        }
    }

    /** Versions whose whole folder was dropped to keep the store under its budget, oldest first. */
    fun dropped(): List<String> = try {
        if (droppedFile.exists()) droppedFile.readLines().filter { it.isNotBlank() }.distinct() else emptyList()
    } catch (ignored: IOException) {
        emptyList()
    }

    @Synchronized
    fun clear() {
        versionsDir.deleteRecursively()
        seenFile.delete()
        droppedFile.delete()
    }

    companion object {
        /** Counter: records cut in the middle to stay under the record limit. */
        const val TRIMMED = "records_trimmed"

        /** Counter: records removed to keep the store under its budget. */
        const val REMOVED_FOR_SPACE = "records_removed_for_space"

        /** Counter: starts of this version that read Android's exit records. */
        const val EXIT_READS = "exit_records_read"

        fun safeName(name: String): String = name.replace(Regex("[^A-Za-z0-9._+-]"), "_").take(120)

        fun trimMiddle(text: String, max: Int): String {
            if (text.length <= max) return text
            val note = "\n\n[... ${text.length - max} characters cut from the middle to keep this record under ${max / 1024} KB ...]\n\n"
            val head = (max - note.length) * 2 / 3
            val tail = max - note.length - head
            return text.substring(0, head) + note + text.substring(text.length - tail)
        }
    }
}
