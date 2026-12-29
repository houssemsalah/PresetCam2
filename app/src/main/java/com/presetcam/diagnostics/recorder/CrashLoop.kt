package com.presetcam.diagnostics.recorder

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets

/**
 * One start of the app in `starts.bin` (docs/design/crash-reporting.md, 11): its session, its
 * build and what is known of how it went, one letter each in [fate].
 *
 * The start path (parse, [has], [line]) is written with plain loops and Java's own String, Long and
 * ArrayList, so the check at the top of Application.onCreate loads no Kotlin collection or text
 * helpers before the app does.
 */
data class StartEntry(val session: String, val code: Long, val name: String, val startWall: Long, val fate: String) {
    fun has(letter: Char): Boolean {
        for (i in 0 until fate.length) if (fate[i] == letter) return true
        return false
    }

    fun with(letter: Char): StartEntry = if (has(letter)) this else copy(fate = fate + letter)

    fun line(out: StringBuilder) {
        out.append(session).append('\t').append(code).append('\t').append(name).append('\t').append(startWall).append('\t').append(fate).append('\n')
    }

    fun of(code: Long, short: String): Boolean = this.code == code && name == short

    companion object {
        const val ID_CHARS = 16
        private const val NAME_CHARS = 40

        /** One line of the file, from [from] to [to] (exclusive), or null when it is not one. */
        fun parse(bytes: ByteArray, from: Int, to: Int): StartEntry? {
            val cut = IntArray(FIELDS - 1)
            var n = 0
            for (i in from until to) {
                if (bytes[i] == TAB) {
                    if (n == cut.size) return null
                    cut[n++] = i
                }
            }
            if (n != cut.size || cut[0] == from) return null
            fun text(a: Int, b: Int) = String(bytes, a, b - a, StandardCharsets.ISO_8859_1)
            return try {
                StartEntry(
                    session = text(from, cut[0]),
                    code = java.lang.Long.parseLong(text(cut[0] + 1, cut[1])),
                    name = text(cut[1] + 1, cut[2]),
                    startWall = java.lang.Long.parseLong(text(cut[2] + 1, cut[3])),
                    fate = text(cut[3] + 1, to),
                )
            } catch (bad: NumberFormatException) {
                null
            }
        }

        fun of(session: String, v: VersionKey, startWall: Long, short: String = shortName(v)) =
            StartEntry(if (session.length > ID_CHARS) session.substring(0, ID_CHARS) else session, v.code, short, startWall, "")

        fun shortName(v: VersionKey): String = VersionKey.safe(v.name).let { if (it.length > NAME_CHARS) it.substring(0, NAME_CHARS) else it }

        private const val FIELDS = 5
        private const val TAB = '\t'.code.toByte()
    }
}

/**
 * `starts.bin`: the last [KEEP] starts, a few hundred bytes (never over [MAX_BYTES]), rewritten
 * whole through a .tmp file by the start itself, the crash handler and the recorder's thread. The
 * start reads and writes it once on the main thread, so the crash-loop check needs no wait.
 */
class StartLog(private val file: File) {
    private val tmp = File(file.parentFile, file.name + ".tmp")

    /** The time the last call's read and write took (the start check's counts). */
    @Volatile var lastReadNanos = 0L
        private set
    @Volatile var lastWriteNanos = 0L
        private set

    @Synchronized
    fun read(): ArrayList<StartEntry> {
        val t0 = System.nanoTime()
        val buf = ByteArray(MAX_BYTES)
        var n = 0
        try {
            val input = FileInputStream(file)
            try {
                while (n < buf.size) {
                    val got = input.read(buf, n, buf.size - n)
                    if (got < 0) break
                    n += got
                }
            } finally {
                input.close()
            }
        } catch (ignored: IOException) {
            n = 0 // none yet (first start), or unreadable: no earlier starts
        }
        lastReadNanos = System.nanoTime() - t0
        val out = ArrayList<StartEntry>(KEEP + 1)
        var line = 0
        var from = 0
        for (i in 0 until n) {
            if (buf[i] == NEWLINE) {
                // Line 0 is the header.
                if (line > 0) StartEntry.parse(buf, from, i)?.let { out.add(it) }
                line++
                from = i + 1
            }
        }
        return out
    }

    /** Puts this start on file and returns the earlier ones on file. */
    @Synchronized
    fun begin(entry: StartEntry): ArrayList<StartEntry> {
        val before = read()
        for (i in before.size - 1 downTo 0) if (before[i].session == entry.session) before.removeAt(i)
        val keep = ArrayList<StartEntry>(KEEP)
        for (i in maxOf(0, before.size - (KEEP - 1)) until before.size) keep.add(before[i])
        keep.add(entry)
        write(keep)
        return before
    }

    /** Adds [mark] to one start's fate (nothing when that start has left the file). */
    fun mark(session: String, mark: Char) = markAll(mapOf(session to mark))

    @Synchronized
    fun markAll(marks: Map<String, Char>) {
        val byId = marks.mapKeys { it.key.take(StartEntry.ID_CHARS) }
        val all = read()
        if (all.none { it.session in byId }) return
        write(all.map { e -> byId[e.session]?.let { e.with(it) } ?: e })
    }

    private fun write(entries: List<StartEntry>) {
        val t0 = System.nanoTime()
        val text = StringBuilder(MAX_BYTES).append(HEADER).append('\n')
        for (i in 0 until entries.size) entries[i].line(text)
        val bytes = text.toString().toByteArray(StandardCharsets.ISO_8859_1)
        try {
            if (bytes.size <= MAX_BYTES) {
                try {
                    put(tmp, bytes)
                } catch (ignored: IOException) {
                    // The folder is made once, on the first start only.
                    file.parentFile?.mkdirs()
                    put(tmp, bytes)
                }
                if (!tmp.renameTo(file)) {
                    put(file, bytes)
                    tmp.delete()
                }
            }
        } catch (ignored: IOException) {
            // Without the line the next start may miss a loop; it never stops the app.
        }
        lastWriteNanos = System.nanoTime() - t0
    }

    private fun put(f: File, bytes: ByteArray) {
        val out = FileOutputStream(f)
        try {
            out.write(bytes)
        } finally {
            out.close()
        }
    }

    companion object {
        const val KEEP = 3
        const val NAME = "starts.bin"
        const val MAX_BYTES = 1024
        private const val HEADER = "lumora-starts 1"
        private const val NEWLINE = '\n'.code.toByte()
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
 * starts died in front within the minute with no Java crash does the start ask Android ([ASK]);
 * that is the one case its exit records decide, and it is rare. A start that only showed the
 * stopped screen, without Try again, is passed over, so leaving that screen does not end the loop
 * by itself.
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

    const val NO_LOOP = 0
    const val LOOP = 1

    /** The starts put in the verdict's list died in front within the minute with no Java crash: Android's exit records decide. */
    const val ASK = 2

    /**
     * The verdict on the last two starts of build [code] / [short] before this one, newest first,
     * passing over those that only showed the stopped screen. On [ASK], [open] holds the starts to
     * ask Android about.
     */
    fun verdict(code: Long, short: String, earlier: List<StartEntry>, open: MutableList<StartEntry>): Int {
        var first: StartEntry? = null
        var second: StartEntry? = null
        for (i in 0 until earlier.size) {
            val e = earlier[i]
            if (!e.of(code, short) || (e.has(SCREEN) && !e.has(RETRY))) continue
            when {
                first == null || e.startWall > first.startWall -> { second = first; first = e }
                second == null || e.startWall > second.startWall -> second = e
            }
        }
        if (first == null || second == null) return NO_LOOP
        // A start that lived or was left is no early crash, even if it crashed later in its minute.
        if (ended(first) || ended(second)) return NO_LOOP
        if (!settledCrash(first)) open.add(first)
        if (!settledCrash(second)) open.add(second)
        return if (open.isEmpty()) LOOP else ASK
    }

    private fun ended(e: StartEntry) = e.has(SURVIVED) || (e.has(SYSTEM_OTHER) && !e.has(JAVA))

    private fun settledCrash(e: StartEntry) = e.has(JAVA) || e.has(SYSTEM_CRASH)

    /** Each start's fate from Android's exit records: [SYSTEM_CRASH] or [SYSTEM_OTHER]; absent when no record names it. */
    fun fates(starts: List<StartEntry>, exits: List<ExitRecord>): Map<String, Char> {
        val crashes = setOf(ExitReason.CRASH, ExitReason.CRASH_NATIVE, ExitReason.ANR)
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
    fun afterAsk(open: List<StartEntry>, fates: Map<String, Char>): Boolean = open.all { fates[it.session] == SYSTEM_CRASH }
}
