package com.presetcam.diagnostics.recorder

/**
 * Decides at start whether this version is in a crash loop (docs/design/crash-reporting.md, 9): the
 * last two starts of the same version each died of a crash, a native crash or an ANR within a
 * minute of starting. Then the app opens a small "Lumora stopped" screen before the camera, with
 * Export diagnostics and Try again, so a phone stuck in a loop can still send its records.
 *
 * A start is an early crash when the recorder's own Java crash handler marked it (every Android
 * version), or when Android's exit record for it (Android 11 and up) is a crash, native crash or
 * ANR less than [WINDOW_MS] after the session started. A start that only showed the stopped screen,
 * without Try again, is passed over, so leaving that screen does not end the loop by itself.
 */
object CrashLoop {
    const val WINDOW_MS = 60_000L

    /** A start's marks: the recorder's Java handler saw an early crash. */
    const val MARK_JAVA = "java"

    /** The stopped screen was shown in that start. */
    const val MARK_SCREEN = "screen"

    /** Try again was pressed on the stopped screen. */
    const val MARK_RETRY = "retry"

    private val crashes = setOf(ExitReason.CRASH, ExitReason.CRASH_NATIVE, ExitReason.ANR)

    fun isLoop(
        version: VersionKey,
        current: String,
        sessions: List<Session>,
        marks: Map<String, Set<String>>,
        exits: List<ExitRecord>,
    ): Boolean {
        val byId = sessions.associateBy { it.id }
        val earlyBySystem = exits.mapNotNullTo(HashSet()) { e ->
            if (e.reason !in crashes) return@mapNotNullTo null
            val id = ExitFiler.parseSummary(e.summary)?.second ?: return@mapNotNullTo null
            val s = byId[id] ?: return@mapNotNullTo null
            id.takeIf { e.timestamp - s.startWall in 0 until WINDOW_MS }
        }
        val last = sessions
            .filter { it.version == version && it.id != current }
            .sortedByDescending { it.startWall }
            .filterNot { s -> marks[s.id].orEmpty().let { MARK_SCREEN in it && MARK_RETRY !in it } }
            .take(2)
        return last.size == 2 && last.all { s -> MARK_JAVA in marks[s.id].orEmpty() || s.id in earlyBySystem }
    }
}
