package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLoopTest {
    private val v = VersionKey(70, "1.23.28")
    private val old = VersionKey(69, "1.23.27")

    private fun e(id: String, start: Long, vararg fate: Char, version: VersionKey = v) =
        StartEntry.of(id, version, start).copy(fate = String(fate))

    /** The verdict on [earlier] for [v], with the starts it would ask Android about. */
    private fun verdict(earlier: List<StartEntry>): Pair<Int, List<StartEntry>> {
        val open = ArrayList<StartEntry>()
        return CrashLoop.verdict(v.code, StartEntry.shortName(v), earlier, open) to open
    }

    private fun exit(id: String, at: Long, reason: ExitReason, version: VersionKey = v) = ExitRecord(
        pid = at.toInt(), timestamp = at, reason = reason, status = 0, importance = 100, pssKb = 0, rssKb = 0,
        description = null, summary = ExitFiler.summary(version, id), trace = { null },
    )

    @Test
    fun twoJavaCrashesInTheFirstMinuteAreALoopFromTheFileAlone() {
        assertEquals(CrashLoop.LOOP, verdict(listOf(e("a", 1_000, CrashLoop.JAVA), e("b", 100_000, CrashLoop.JAVA))).first)
    }

    @Test
    fun aStartThatLivedOrWasLeftEndsIt() {
        assertEquals(CrashLoop.NO_LOOP, verdict(listOf(e("a", 1_000, CrashLoop.JAVA), e("b", 100_000, CrashLoop.SURVIVED))).first)
        // Crashed after the user left: not a crash on the way in.
        assertEquals(CrashLoop.NO_LOOP, verdict(listOf(e("a", 1_000, CrashLoop.JAVA), e("b", 100_000, CrashLoop.JAVA, CrashLoop.SURVIVED))).first)
        assertEquals(CrashLoop.NO_LOOP, verdict(listOf(e("a", 1_000, CrashLoop.JAVA), e("b", 100_000, CrashLoop.SYSTEM_OTHER))).first)
    }

    @Test
    fun nativeCrashesAndAnrsAreAskedOfAndroidOnlyWhenNothingElseDecides() {
        val earlier = listOf(e("a", 1_000), e("b", 100_000, CrashLoop.JAVA))
        val (kind, ask) = verdict(earlier)
        assertEquals(CrashLoop.ASK, kind)
        assertEquals(listOf("a"), ask.map { it.session })
        val crashed = CrashLoop.fates(ask, listOf(exit("a", 6_000, ExitReason.CRASH_NATIVE)))
        assertEquals(mapOf("a" to CrashLoop.SYSTEM_CRASH), crashed)
        assertTrue(CrashLoop.afterAsk(ask, crashed))
        // An ANR in the first minute counts; a kill, or a crash after the minute, does not.
        assertTrue(CrashLoop.afterAsk(ask, CrashLoop.fates(ask, listOf(exit("a", 50_000, ExitReason.ANR)))))
        assertFalse(CrashLoop.afterAsk(ask, CrashLoop.fates(ask, listOf(exit("a", 6_000, ExitReason.LOW_MEMORY)))))
        assertFalse(CrashLoop.afterAsk(ask, CrashLoop.fates(ask, listOf(exit("a", 1_000 + CrashLoop.WINDOW_MS, ExitReason.CRASH)))))
        // No exit record that names the start: not a loop.
        assertFalse(CrashLoop.afterAsk(ask, emptyMap()))
    }

    @Test
    fun aSettledSystemCrashIsReadFromTheFile() {
        assertEquals(CrashLoop.LOOP, verdict(listOf(e("a", 1_000, CrashLoop.SYSTEM_CRASH), e("b", 100_000, CrashLoop.JAVA))).first)
    }

    @Test
    fun onlyThisVersionCounts() {
        val earlier = listOf(e("a", 1_000, CrashLoop.JAVA, version = old), e("b", 100_000, CrashLoop.JAVA))
        assertEquals(CrashLoop.NO_LOOP, verdict(earlier).first)
    }

    @Test
    fun theStoppedScreenIsPassedOverUntilTryAgain() {
        val shown = e("s", 150_000, CrashLoop.SCREEN, CrashLoop.SURVIVED)
        val earlier = listOf(e("a", 1_000, CrashLoop.JAVA), e("b", 100_000, CrashLoop.JAVA), shown)
        assertEquals(CrashLoop.LOOP, verdict(earlier).first)
        val retried = earlier.dropLast(1) + shown.copy(fate = shown.fate + CrashLoop.RETRY)
        assertEquals(CrashLoop.NO_LOOP, verdict(retried).first)
    }

    @Test
    fun theFileKeepsThreeStartsUnderOneKilobyteAndTheirMarks() {
        val dir = kotlin.io.path.createTempDirectory("loop").toFile()
        try {
            val log = StartLog(java.io.File(dir, StartLog.NAME))
            val long = VersionKey(Long.MAX_VALUE, "x".repeat(300))
            repeat(6) { i -> log.begin(StartEntry.of("%016x".format(Long.MAX_VALUE - i), long, Long.MAX_VALUE - i)) }
            assertEquals(StartLog.KEEP, log.read().size)
            assertTrue(java.io.File(dir, StartLog.NAME).length() <= 1024)
            val id = log.read().first().session
            log.mark(id, CrashLoop.JAVA)
            log.mark(id, CrashLoop.SCREEN)
            log.mark("gone", CrashLoop.RETRY)
            assertEquals("${CrashLoop.JAVA}${CrashLoop.SCREEN}", log.read().first().fate)
            assertFalse(java.io.File(dir, StartLog.NAME + ".tmp").exists())
            // begin returns the earlier starts only.
            val before = log.begin(StartEntry.of("new", v, 7))
            assertEquals(3, before.size)
            assertTrue(before.none { it.session == "new" })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun versionNamesAreMadeSafeWithoutARegularExpression() {
        assertEquals("1.23.28_beta__+x-y", VersionKey.safe("1.23.28 beta/\u00e9+x-y"))
        assertEquals("_", VersionKey.safe(""))
        assertEquals(60, VersionKey.safe("a".repeat(100)).length)
    }

    @Test
    fun aBrokenFileReadsAsNoStarts() {
        val dir = kotlin.io.path.createTempDirectory("loop").toFile()
        try {
            val f = java.io.File(dir, StartLog.NAME).also { it.writeText("lumora-starts 1\nnot a line\n\t\t\n") }
            assertTrue(StartLog(f).read().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
