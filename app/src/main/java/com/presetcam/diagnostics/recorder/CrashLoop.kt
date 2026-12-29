package com.presetcam.diagnostics.recorder

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * One start of the app in `starts.bin` (docs/design/crash-reporting.md, 11): its session, its
 * build and what is known of how it went, one letter each in [fate].
 */
data class StartEntry(val session: String, val code: Long, val name: String, val startWall: Long, val fate: Set<Char>) {
    fun line(): String = listOf(session, code, name, startWall, fate.sorted().joinToString("")).joinToString("\t")

    /** [short] is [shortName] of the version, worked out once per process (no regular expression on the start path). */
    fun of(code: Long, short: String): Boolean = this.code == code && name == short

    companion object {
        const val ID_CHARS = 16
        private const val NAME_CHARS = 40

        fun parse(line: String): StartEntry? {
            val p = line.split('\t')
            if (p.size != 5 || p[0].isBlank()) return null
            return StartEntry(p[0], p[1].toLongOrNull() ?: return null, p[2], p[3].toLongOrNull() ?: return null, p[4].toSet())
        }

        fun of(session: String, v: VersionKey, startWall: Long, short: String = shortName(v)) =
            StartEntry(session.take(ID_CHARS), v.code, short, startWall, emptySet())

        fun shortName(v: VersionKey) = VersionKey.safe(v.name).take(NAME_CHARS)
    }
}

/**
 * `starts.bin`: the last [KEEP] starts, a few hundred bytes (never over 1 KB), rewritten whole
 * through a .tmp file by the start itself, the crash handler and the recorder's thread. The start
 * reads and writes it once on the main thread, so the crash-loop check needs no wait.
 */
class StartLog(private val file: File) {
    private val tmp = File(file.parentFile, file.name + ".tmp")

    /** Bytes read and written by the last call, and the time each took (the start check's counts). */
    @Volatile var lastReadNanos = 0L
        private set
    @Volatile var lastWriteNanos = 0L
        private set

    @Synchronized
    fun read(): List<StartEntry> {
        val t0 = System.nanoTime()
        val text = try {
            FileInputStream(file).use { input ->
                val buf = ByteArray(MAX_BYTES)
                var n = 0
                while (n < buf.size) {
                    val got = input.read(buf, n, buf.size - n)
                    if (got < 0) break
                    n += got
                }
                String(buf, 0, n, Charsets.ISO_8859_1)
            }
        } catch (ignored: IOException) {
            "" // none yet (first start), or unreadable: no earlier starts
        }
        lastReadNanos = System.nanoTime() - t0
        return text.split('\n').drop(1).mapNotNull { StartEntry.parse(it) }
    }

    /** Puts this start on file and returns the earlier ones on file. */
    @Synchronized
    fun begin(entry: StartEntry): List<StartEntry> {
        val before = read().filter { it.session != entry.session }
        write((before + entry).takeLast(KEEP))
        return before
    }

    /** Adds [mark] to one start's fate (nothing when that start has left the file). */
    fun mark(session: String, mark: Char) = markAll(mapOf(session to mark))

    @Synchronized
    fun markAll(marks: Map<String, Char>) {
        val byId = marks.mapKeys { it.key.take(StartEntry.ID_CHARS) }
        val all = read()
        if (all.none { it.session in byId }) return
        write(all.map { e -> byId[e.session]?.let { e.copy(fate = e.fate + it) } ?: e })
    }

    private fun write(entries: List<StartEntry>) {
        val t0 = System.nanoTime()
        val bytes = entries.joinToString("", prefix = "$HEADER\n") { it.line() + "\n" }.toByteArray(Charsets.ISO_8859_1)
        try {
            if (bytes.size <= MAX_BYTES) {
                try {
                    FileOutputStream(tmp).use { it.write(bytes) }
                } catch (ignored: IOException) {
                    // The folder is made once, on the first start only.
                    file.parentFile?.mkdirs()
                    FileOutputStream(tmp).use { it.write(bytes) }
                }
                if (!tmp.renameTo(file)) {
                    FileOutputStream(file).use { it.write(bytes) }
                    tmp.delete()
                }
            }
        } catch (ignored: IOException) {
            // Without the line the next start may miss a loop; it never stops the app.
        }
        lastWriteNanos = System.nanoTime() - t0
    }

    companion object {
        const val KEEP = 3
        const val NAME = "starts.bin"
        const val MAX_BYTES = 1024
        private const val HEADER = "lumora-starts 1"
    }
}

/**
 * Decides at start whether this version is in a crash loop (docs/design/crash-reporting.md, 11):
 * the last two starts of the same version each died of a crash, a native crash or an ANR within a
 * minute of starting. Then the app opens a small "Lumora stopped" screen before the camera, with
 * Export diagnostics and Try again, so a phone stuck in a loop can still send its records.
 *
 * Each start's fate is in `starts.bin`: [JAVA] from the recorder's own crash handler (every
 * Android version), [SURVIVED] once it lived a minute or the user left it, [SYSTEM_CRASH] or
 * [SYSTEM_OTHER] once a later start read Android's exit record for it. Only when the two earlier
 * starts died in front within the minute with no Java crash does the start ask Android
 * ([Verdict.Ask]); that is the one case its exit records decide, and it is rare. A start that only
 * showed the stopped screen, without Try again, is passed over, so leaving that screen does not
 * end the loop by itself.
 */
object CrashLoop {
    const val WINDOW_MS = 60_000L

    /** The recorder's Java handler saw a crash in the start's first minute. */
    const val JAVA = 'J'

    /** The start lived its first minute, or the user left it. */
    const val SURVIVED = 'A'

    /** Android's exit record: a crash, native crash or ANR in the first minute. */
    const val SYSTEM_CRASH = 'C'

    /** Android's exit record: anything else (killed, stopped, updated, or later than the minute). */
    const val SYSTEM_OTHER = 'K'

    /** The stopped screen was shown in that start. */
    const val SCREEN = 'S'

    /** Try again was pressed on the stopped screen. */
    const val RETRY = 'R'

    private val crashes = setOf(ExitReason.CRASH, ExitReason.CRASH_NATIVE, ExitReason.ANR)

    sealed interface Verdict {
        data object Loop : Verdict
        data object NoLoop : Verdict

        /** These starts died in front within the minute with no Java crash: Android's exit records decide. */
        data class Ask(val starts: List<StartEntry>) : Verdict
    }

    /** The last two starts of [version] before this one, newest first, less those that only showed the stopped screen. */
    fun lastTwo(version: VersionKey, earlier: List<StartEntry>, short: String = StartEntry.shortName(version)): List<StartEntry> = earlier
        .filter { it.of(version.code, short) }
        .sortedByDescending { it.startWall }
        .filterNot { SCREEN in it.fate && RETRY !in it.fate }
        .take(2)

    fun verdict(version: VersionKey, earlier: List<StartEntry>, short: String = StartEntry.shortName(version)): Verdict {
        val last = lastTwo(version, earlier, short)
        if (last.size < 2) return Verdict.NoLoop
        // A start that lived or was left is no early crash, even if it crashed later in its minute.
        if (last.any { SURVIVED in it.fate || (SYSTEM_OTHER in it.fate && JAVA !in it.fate) }) return Verdict.NoLoop
        val open = last.filter { JAVA !in it.fate && SYSTEM_CRASH !in it.fate }
        return if (open.isEmpty()) Verdict.Loop else Verdict.Ask(open)
    }

    /** Each start's fate from Android's exit records: [SYSTEM_CRASH] or [SYSTEM_OTHER]; absent when no record names it. */
    fun fates(starts: List<StartEntry>, exits: List<ExitRecord>): Map<String, Char> {
        val bySession = starts.associateBy { it.session }
        val out = HashMap<String, Char>()
        exits.forEach { e ->
            val id = ExitFiler.parseSummary(e.summary)?.second?.take(StartEntry.ID_CHARS) ?: return@forEach
            val s = bySession[id] ?: return@forEach
            val early = e.reason in crashes && e.timestamp - s.startWall in 0 until WINDOW_MS
            if (out[id] != SYSTEM_CRASH) out[id] = if (early) SYSTEM_CRASH else SYSTEM_OTHER
        }
        return out
    }

    /** After asking: a loop only when every start asked about was an early crash by Android's records. */
    fun afterAsk(ask: Verdict.Ask, fates: Map<String, Char>): Boolean = ask.starts.all { fates[it.session] == SYSTEM_CRASH }
}
