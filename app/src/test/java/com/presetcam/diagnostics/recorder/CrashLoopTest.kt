package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLoopTest {
    private val v = VersionKey(70, "1.23.28")
    private val old = VersionKey(69, "1.23.27")

    private fun s(id: String, start: Long, version: VersionKey = v) = Session(id, start.toInt(), start, version, "fast")

    private fun exit(id: String, at: Long, reason: ExitReason, version: VersionKey = v) = ExitRecord(
        pid = at.toInt(), timestamp = at, reason = reason, status = 0, importance = 100, pssKb = 0, rssKb = 0,
        description = null, summary = ExitFiler.summary(version, id), trace = { null },
    )

    @Test
    fun twoJavaCrashesInTheFirstMinuteAreALoop() {
        val sessions = listOf(s("a", 1_000), s("b", 100_000), s("now", 200_000))
        val marks = mapOf("a" to setOf(CrashLoop.MARK_JAVA), "b" to setOf(CrashLoop.MARK_JAVA))
        assertTrue(CrashLoop.isLoop(v, "now", sessions, marks, emptyList()))
    }

    @Test
    fun nativeCrashAndAnrFromTheSystemCountToo() {
        val sessions = listOf(s("a", 1_000), s("b", 100_000), s("now", 200_000))
        val exits = listOf(exit("a", 6_000, ExitReason.CRASH_NATIVE), exit("b", 140_000, ExitReason.ANR))
        assertTrue(CrashLoop.isLoop(v, "now", sessions, emptyMap(), exits))
    }

    @Test
    fun aCrashAfterTheFirstMinuteIsNoLoop() {
        val sessions = listOf(s("a", 1_000), s("b", 100_000), s("now", 300_000))
        val exits = listOf(exit("a", 6_000, ExitReason.CRASH), exit("b", 100_000 + CrashLoop.WINDOW_MS, ExitReason.CRASH))
        assertFalse(CrashLoop.isLoop(v, "now", sessions, emptyMap(), exits))
    }

    @Test
    fun oneCrashOrAKillIsNoLoop() {
        val sessions = listOf(s("a", 1_000), s("b", 100_000), s("now", 200_000))
        assertFalse(CrashLoop.isLoop(v, "now", sessions, mapOf("b" to setOf(CrashLoop.MARK_JAVA)), emptyList()))
        val exits = listOf(exit("a", 6_000, ExitReason.LOW_MEMORY), exit("b", 106_000, ExitReason.CRASH))
        assertFalse(CrashLoop.isLoop(v, "now", sessions, emptyMap(), exits))
    }

    @Test
    fun anotherVersionsCrashesDoNotCount() {
        val sessions = listOf(s("a", 1_000, old), s("b", 100_000), s("now", 200_000))
        val marks = mapOf("a" to setOf(CrashLoop.MARK_JAVA), "b" to setOf(CrashLoop.MARK_JAVA))
        assertFalse(CrashLoop.isLoop(v, "now", sessions, marks, emptyList()))
    }

    @Test
    fun leavingTheStoppedScreenKeepsTheLoopAndTryAgainEndsIt() {
        val sessions = listOf(s("a", 1_000), s("b", 100_000), s("shown", 200_000), s("now", 300_000))
        val marks = mutableMapOf(
            "a" to setOf(CrashLoop.MARK_JAVA), "b" to setOf(CrashLoop.MARK_JAVA), "shown" to setOf(CrashLoop.MARK_SCREEN),
        )
        assertTrue(CrashLoop.isLoop(v, "now", sessions, marks, emptyList()))
        marks["shown"] = setOf(CrashLoop.MARK_SCREEN, CrashLoop.MARK_RETRY)
        assertFalse(CrashLoop.isLoop(v, "now", sessions, marks, emptyList()))
    }

    @Test
    fun marksAreKeptInTheStore() {
        val dir = kotlin.io.path.createTempDirectory("loop").toFile()
        try {
            val store = RecordStore(dir)
            store.mark("a", CrashLoop.MARK_JAVA)
            store.mark("a", CrashLoop.MARK_SCREEN)
            store.mark("b", CrashLoop.MARK_RETRY)
            val m = store.marks()
            assertTrue(m["a"] == setOf(CrashLoop.MARK_JAVA, CrashLoop.MARK_SCREEN) && m["b"] == setOf(CrashLoop.MARK_RETRY))
        } finally {
            dir.deleteRecursively()
        }
    }
}
