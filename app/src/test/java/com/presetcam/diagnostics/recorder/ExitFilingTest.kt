package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExitFilingTest {
    @get:Rule val tmp = TemporaryFolder()

    private val a = VersionKey(69, "1.23.27")
    private val b = VersionKey(70, "1.23.28")

    private fun ctx(ring: RingSnapshot? = null) = object : ExitContext {
        override fun ring(sessionId: String?): RingSnapshot? = ring
        override val device: String = "Test phone, Android 16"
    }

    private fun exit(pid: Int, t: Long, reason: ExitReason, summary: String? = null, trace: ByteArray? = null, status: Int = 0) =
        ExitRecord(pid, t, reason, status, 100, 300_000, 400_000, "desc at /storage/emulated/0/DCIM/x.jpg", summary) { trace }

    @Test
    fun theSummaryFilesItUnderTheDyingBuildEvenAfterAnUpdate() {
        val store = RecordStore(tmp.newFolder("r"))
        store.addSession(Session("s1", 100, 1_000, a, "debug"))
        store.addSession(Session("s2", 200, 9_000, b, "debug")) // the build reading it
        val filed = ExitFiler(store, ctx()).fileAll(listOf(exit(100, 5_000, ExitReason.CRASH_NATIVE, ExitFiler.summary(a, "s1"), status = 11)))
        assertEquals(a, filed.single().version)
        assertEquals(1, store.records(a, RecordKind.NATIVE).size)
        assertTrue(store.records(b, RecordKind.NATIVE).isEmpty())
        val text = store.records(a, RecordKind.NATIVE).single().readText()
        assertTrue(text, text.contains("SIGSEGV") && text.contains("1.23.27 (69)"))
        assertFalse(text, text.contains("/storage") || text.contains("x.jpg"))
    }

    @Test
    fun withoutASummaryThePidAndStartTimeDecide() {
        val store = RecordStore(tmp.newFolder("r"))
        store.addSession(Session("s1", 100, 1_000, a, "debug"))
        store.addSession(Session("s9", 100, 50_000, b, "debug")) // pid reused later by another build
        val f = ExitFiler(store, ctx())
        assertEquals(a, f.fileAll(listOf(exit(100, 20_000, ExitReason.ANR))).single().version)
        assertEquals(b, f.fileAll(listOf(exit(100, 60_000, ExitReason.LOW_MEMORY))).single().version)
    }

    @Test
    fun anExitNoSessionExplainsGoesToUnknownNotToTheCurrentBuild() {
        val store = RecordStore(tmp.newFolder("r"))
        store.addSession(Session("s2", 200, 9_000, b, "debug"))
        val filed = ExitFiler(store, ctx()).fileAll(listOf(exit(77, 5_000, ExitReason.CRASH_NATIVE)))
        assertEquals(VersionKey.UNKNOWN, filed.single().version)
        assertTrue(store.records(b, RecordKind.NATIVE).isEmpty())
    }

    @Test
    fun eachExitIsFiledOnce() {
        val store = RecordStore(tmp.newFolder("r"))
        val e = exit(100, 5_000, ExitReason.ANR, ExitFiler.summary(a, "s1"))
        ExitFiler(store, ctx()).fileAll(listOf(e))
        ExitFiler(store, ctx()).fileAll(listOf(e))
        assertEquals(1, store.records(a, RecordKind.ANR).size)
    }

    @Test
    fun theSystemsCrashRecordJoinsTheJavaRecordOfThatPid() {
        val store = RecordStore(tmp.newFolder("r"))
        store.write(a, RecordKind.CRASH, "20261229-010203_java_pid100_", "java.lang.IllegalStateException: boom")
        ExitFiler(store, ctx()).fileAll(listOf(exit(100, 5_000, ExitReason.CRASH, ExitFiler.summary(a, "s1"))))
        val records = store.records(a, RecordKind.CRASH)
        assertEquals(1, records.size)
        assertTrue(records.single().readText().contains("What the system recorded"))
    }

    @Test
    fun ordinaryExitsAreOnlyLinesAndAFreezeEndedByAnAnrIsMarked() {
        val store = RecordStore(tmp.newFolder("r"))
        store.write(a, RecordKind.FREEZE, "20261229-010203_freeze_pid100_1_ongoing", "blocked")
        val crumbs = RingSnapshot("heap 90 MB", 1, listOf(Breadcrumb(1, 1, 'I', "[Camera] bound")))
        ExitFiler(store, ctx(crumbs)).fileAll(
            listOf(exit(100, 4_000, ExitReason.USER_REQUESTED, ExitFiler.summary(a, "s1")), exit(100, 5_000, ExitReason.ANR, ExitFiler.summary(a, "s1"))),
        )
        assertTrue(store.records(a, RecordKind.EXIT).isEmpty())
        assertEquals(3, java.io.File(store.versionDir(a), "exits.csv").readLines().size)
        assertTrue(store.records(a, RecordKind.FREEZE).single().name.endsWith("_ended-by-anr.txt"))
        val anr = store.records(a, RecordKind.ANR).single().readText()
        assertTrue(anr.contains("[Camera] bound") && anr.contains("heap 90 MB"))
    }

    @Test
    fun summaryRoundTrips() {
        assertEquals(a to "abc", ExitFiler.parseSummary(ExitFiler.summary(a, "abc")))
        assertEquals(null, ExitFiler.parseSummary("garbage"))
        assertTrue(ExitFiler.summary(VersionKey(1, "x".repeat(300)), "s").length <= 128)
    }
}
