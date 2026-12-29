package com.presetcam.diagnostics.recorder

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Why a process ended, as `ApplicationExitInfo` reports it (mapped from its REASON_ constants). */
enum class ExitReason(val label: String) {
    CRASH("crash (Java/Kotlin)"),
    CRASH_NATIVE("native crash"),
    ANR("ANR, app not responding"),
    LOW_MEMORY("killed for low memory"),
    EXCESSIVE_RESOURCE_USAGE("killed for using too much CPU or memory"),
    INITIALIZATION_FAILURE("failed to start"),
    SIGNALED("killed by a signal"),
    DEPENDENCY_DIED("a process it needed died"),
    FREEZER("frozen and killed by the system"),
    EXIT_SELF("ended itself"),
    USER_REQUESTED("closed by the user or a system tool"),
    USER_STOPPED("force-stopped"),
    PERMISSION_CHANGE("a permission changed"),
    PACKAGE_UPDATED("the app was updated"),
    PACKAGE_STATE_CHANGE("the app was disabled or changed"),
    OTHER("other"),
    UNKNOWN("unknown"),
    ;

    /** Where it is filed: a fault gets a record of its own, the rest only a line in exits.csv. */
    val kind: RecordKind?
        get() = when (this) {
            CRASH -> RecordKind.CRASH
            CRASH_NATIVE -> RecordKind.NATIVE
            ANR -> RecordKind.ANR
            LOW_MEMORY, EXCESSIVE_RESOURCE_USAGE, INITIALIZATION_FAILURE, SIGNALED, DEPENDENCY_DIED, FREEZER -> RecordKind.EXIT
            else -> null
        }
}

/** An `ApplicationExitInfo`, copied out of the Android class so the filing is plain Kotlin. */
class ExitRecord(
    val pid: Int,
    val timestamp: Long,
    val reason: ExitReason,
    val status: Int,
    val importance: Int,
    val pssKb: Long,
    val rssKb: Long,
    val description: String?,
    /** What the process set with setProcessStateSummary; null when it set none. */
    val summary: String?,
    /** The tombstone (native crash) or the ANR trace; read only when the exit is filed. */
    val trace: () -> ByteArray?,
) {
    val key: String get() = "$pid@$timestamp"
}

/** What the filer needs from the running process. */
interface ExitContext {
    /** The breadcrumbs and heartbeat of the session that died, if its ring file is still there. */
    fun ring(sessionId: String?): RingSnapshot?
    val device: String
}

/**
 * Files the exits the system reports at each start (docs/design/crash-reporting.md, 1 and 3): each
 * under the version of the process that died, found from the summary it set ("v=<code>;n=<name>;
 * s=<session>"), else from the session that had that pid and started before it died, else under
 * "unknown version", never under the build that happens to read it. Each exit is filed once.
 */
class ExitFiler(private val store: RecordStore, private val context: ExitContext) {

    data class Filed(val version: VersionKey, val reason: ExitReason, val file: java.io.File?)

    fun fileAll(exits: List<ExitRecord>): List<Filed> {
        val seen = store.seen()
        val sessions = store.sessions()
        val out = mutableListOf<Filed>()
        // Oldest first, so records and exits.csv read in order.
        for (e in exits.sortedBy { it.timestamp }) {
            if (e.key in seen) continue
            out += file(e, sessions)
            seen += e.key
        }
        store.saveSeen(seen)
        return out
    }

    fun versionOf(e: ExitRecord, sessions: List<Session>): Pair<VersionKey, String?> {
        parseSummary(e.summary)?.let { return it }
        val s = sessions.filter { it.pid == e.pid && it.startWall <= e.timestamp + CLOCK_SLACK_MS }.maxByOrNull { it.startWall }
        return if (s != null) s.version to s.id else VersionKey.UNKNOWN to null
    }

    private fun file(e: ExitRecord, sessions: List<Session>): Filed {
        val (v, session) = versionOf(e, sessions)
        store.appendExit(
            v,
            listOf(stamp(e.timestamp), e.pid, e.reason.name, e.status, importance(e.importance), e.pssKb, e.rssKb,
                "\"" + Scrubber.clean(e.description.orEmpty()).replace("\"", "'").replace('\n', ' ') + "\"").joinToString(","),
        )
        val kind = e.reason.kind ?: return Filed(v, e.reason, null)
        // A Java crash the handler already wrote: add what the system says to that record.
        if (e.reason == ExitReason.CRASH) {
            store.records(v, RecordKind.CRASH).lastOrNull { it.name.contains("_pid${e.pid}_") }?.let { existing ->
                runCatching { existing.appendText("\n## What the system recorded\n${systemLines(e)}") }
                return Filed(v, e.reason, existing)
            }
        }
        val text = buildString {
            appendLine("# ${e.reason.label}")
            appendLine()
            appendLine("Version: ${v.label}${if (v.code < 0) " (the process set no summary and no session matched its pid)" else ""}")
            appendLine("When: ${stamp(e.timestamp)} UTC")
            appendLine(systemLines(e))
            appendLine("Device: ${context.device}")
            if (e.reason == ExitReason.CRASH_NATIVE) appendLine("Signal: ${signalName(e.status)} (${e.status})")
            appendLine()
            val trace = runCatching { e.trace() }.getOrNull()
            when (e.reason) {
                ExitReason.CRASH_NATIVE -> {
                    appendLine("## Tombstone")
                    appendLine(if (trace != null) Tombstone.decode(trace) else "(Android keeps the tombstone for apps from Android 12; none on this phone)")
                }
                ExitReason.ANR -> {
                    appendLine("## ANR trace (every thread at that moment)")
                    appendLine(if (trace != null) Scrubber.clean(String(trace, Charsets.UTF_8)) else "(Android keeps the ANR trace for apps from Android 11; none here)")
                }
                else -> if (trace != null) {
                    appendLine("## Trace")
                    appendLine(Scrubber.clean(String(trace, Charsets.UTF_8)))
                }
            }
            appendLine()
            append(BreadcrumbRing.format(context.ring(session)))
        }
        // A freeze still marked as going on in that process ended with this exit.
        if (e.reason == ExitReason.ANR || kind == RecordKind.EXIT) {
            store.records(v, RecordKind.FREEZE).filter { it.name.contains("_pid${e.pid}_") && it.name.endsWith("_ongoing.txt") }.forEach { f ->
                runCatching { f.appendText("\n## Ended by the system: ${e.reason.label} at ${stamp(e.timestamp)} UTC\n") }
                store.rename(f, f.nameWithoutExtension.removeSuffix("_ongoing") + "_ended-by-${e.reason.name.lowercase(Locale.US)}")
            }
        }
        val name = "${fileStamp(e.timestamp)}_${e.reason.name.lowercase(Locale.US)}_pid${e.pid}_"
        return Filed(v, e.reason, store.write(v, kind, name, text))
    }

    private fun systemLines(e: ExitRecord): String = buildString {
        appendLine("Process: pid ${e.pid}, ${importance(e.importance)} when it ended")
        appendLine("Memory at the end: PSS ${e.pssKb / 1024} MB, RSS ${e.rssKb / 1024} MB")
        appendLine("Exit status: ${e.status}")
        if (!e.description.isNullOrBlank()) appendLine("System's description: ${Scrubber.clean(e.description)}")
    }

    companion object {
        /** The system's exit time and the session's start come from two clocks; allow for it. */
        private const val CLOCK_SLACK_MS = 5_000L

        /** "v=70;n=1.23.28;s=ab12" from setProcessStateSummary. */
        fun summary(v: VersionKey, session: String): String = "v=${v.code};n=${VersionKey.safe(v.name)};s=$session".take(128)

        fun parseSummary(s: String?): Pair<VersionKey, String?>? {
            if (s.isNullOrBlank()) return null
            val parts = s.split(';').mapNotNull { p -> p.indexOf('=').takeIf { it > 0 }?.let { p.substring(0, it) to p.substring(it + 1) } }.toMap()
            val code = parts["v"]?.toLongOrNull() ?: return null
            val name = parts["n"]?.takeIf { it.isNotBlank() } ?: return null
            return VersionKey(code, name) to parts["s"]
        }

        fun importance(i: Int): String = when {
            i <= 0 -> "state unknown"
            i <= 100 -> "in the foreground"
            i <= 200 -> "visible or a foreground service"
            i <= 300 -> "a service"
            else -> "in the background"
        }

        fun signalName(n: Int): String = when (n) {
            4 -> "SIGILL"
            5 -> "SIGTRAP"
            6 -> "SIGABRT"
            7 -> "SIGBUS"
            8 -> "SIGFPE"
            9 -> "SIGKILL"
            11 -> "SIGSEGV"
            13 -> "SIGPIPE"
            15 -> "SIGTERM"
            31 -> "SIGSYS"
            else -> "signal"
        }

        private fun utc(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

        fun stamp(t: Long): String = utc("yyyy-MM-dd HH:mm:ss").format(Date(t))

        fun fileStamp(t: Long): String = utc("yyyyMMdd-HHmmss").format(Date(t))
    }
}
