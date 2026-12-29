package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

class ExportLayoutTest {
    @get:Rule val tmp = TemporaryFolder()

    private val a = VersionKey(69, "1.23.27")
    private val b = VersionKey(70, "1.23.28")

    private fun run(root: File, id: String, version: String): File = File(root, id).apply {
        File(this, "images").mkdirs()
        File(this, "state.json").writeText("""{"info":{"runId":"$id","startedAt":"x","appVersion":"$version","device":"d"},"phase":"DONE"}""")
        File(this, "report.md").writeText("# report $id")
        File(this, "images/shot.jpg").writeBytes(ByteArray(5000) { (it % 251).toByte() })
    }

    private fun fixture(): Pair<DiagnosticsExporter, RecordStore> {
        val store = RecordStore(tmp.newFolder("rec"))
        store.addSession(Session("s1", 10, 1_000, a, "debug"))
        store.addSession(Session("s2", 20, 2_000, b, "debug"))
        store.addSession(Session("s3", 30, 3_000, b, "debug"))
        store.write(a, RecordKind.CRASH, "20261229-010203_java_pid10_", "boom")
        store.write(b, RecordKind.FREEZE, "20261229-020304_freeze_pid20_1_2.6s", "blocked")
        store.bump(b, "stall_1000_2000")
        val runs = tmp.newFolder("fulltest")
        run(runs, "20261228_100000", "1.23.27 (69, debug build)")
        run(runs, "20261229_090000", "1.23.28 (70, debug build)")
        run(runs, "20261229_100000", "1.23.28 (70, debug build)")
        val log = tmp.newFile("events.log").apply {
            writeText(
                "early line\n" +
                    "2026-12-28 10:00:00.000 INFO  [PresetCamDiag] === App start: Lumora 1.23.27 (69, debug) ===\n" +
                    "2026-12-28 10:00:01.000 INFO  [Save] saved content://media/external/images/media/7\n" +
                    "2026-12-29 09:00:00.000 INFO  [PresetCamDiag] === App start: Lumora 1.23.28 (70, debug) ===\n" +
                    "2026-12-29 09:00:02.000 WARN  [Camera] fallback at 36.8065, 10.1815\n",
            )
        }
        return DiagnosticsExporter(store, listOf(File(log.parentFile, "events.1.log"), log), runs, "Test phone", listOf("Android 16: everything is recorded")) to store
    }

    @Test
    fun oneFolderPerVersionWithItsRecordsLogAndRuns() {
        val (ex, _) = fixture()
        val out = File(tmp.root, "export.zip")
        val summary = ex.export(out, 1_767_000_000_000)
        val names = ZipFile(out).use { z -> z.entries().toList().map { it.name } }.toSet()
        val expected = setOf(
            "index.md", "index.json", "device.txt", "log-before-the-first-start.txt",
            "1.23.28 (70)/freezes/20261229-020304_freeze_pid20_1_2.6s.txt", "1.23.28 (70)/counts.txt", "1.23.28 (70)/log.txt",
            "1.23.28 (70)/selftests/20261229_090000.zip", "1.23.28 (70)/selftests/20261229_100000.zip",
            "1.23.27 (69)/crashes/20261229-010203_java_pid10_.txt", "1.23.27 (69)/log.txt", "1.23.27 (69)/selftests/20261228_100000.zip",
        )
        assertEquals(expected, names)
        assertEquals(listOf(b, a), summary.versions.map { it.version })
        assertEquals(2, summary.versions.first().sessions)
        assertEquals(1, summary.versions.first().counts[RecordKind.FREEZE])
        ZipFile(out).use { z ->
            val index = z.getInputStream(z.getEntry("index.md")).readBytes().decodeToString()
            assertTrue(index, index.contains("| 1.23.28 (70) | 2 |") && index.contains("| 1 | 1 | 0 | 0 | 0 | 2 |"))
            val log = z.getInputStream(z.getEntry("1.23.28 (70)/log.txt")).readBytes().decodeToString()
            assertTrue(log.contains("<location>") && !log.contains("36.8065"))
            val oldLog = z.getInputStream(z.getEntry("1.23.27 (69)/log.txt")).readBytes().decodeToString()
            assertFalse(oldLog.contains("content://"))
            val inner = z.getInputStream(z.getEntry("1.23.28 (70)/selftests/20261229_090000.zip")).readBytes()
            val innerNames = ZipInputStream(ByteArrayInputStream(inner)).use { zi -> generateSequence { zi.nextEntry }.map { it.name }.toList() }
            assertEquals(listOf("images/shot.jpg", "report.md", "state.json"), innerNames)
            val json = z.getInputStream(z.getEntry("index.json")).readBytes().decodeToString()
            assertTrue(json, json.contains("\"code\":70") && json.contains("\"freezes\":1") && json.contains("\"stall_1000_2000\":1"))
        }
    }

    @Test
    fun aSelfTestGetsItsOwnVersionOnly() {
        val (ex, _) = fixture()
        val dir = File(tmp.root, "run/diagnostics")
        ex.copyVersion(dir, b)
        val files = dir.walkTopDown().filter { it.isFile }.map { it.relativeTo(dir).invariantSeparatorsPath }.toSet()
        assertEquals(setOf("freezes/20261229-020304_freeze_pid20_1_2.6s.txt", "counts.txt", "log.txt", "README.txt"), files)
        assertTrue(File(dir, "README.txt").readText().contains("1 freezes of 2 s or more"))
    }

    @Test
    fun progressReachesTheEstimateAndCancelLeavesNoFile() {
        val (ex, _) = fixture()
        val out = File(tmp.root, "export.zip")
        val seen = mutableListOf<Pair<Long, Long>>()
        ex.export(out, 1_767_000_000_000, progress = { d, t -> seen += d to t })
        assertTrue(seen.isNotEmpty())
        assertTrue("$seen", seen.zipWithNext().all { (x, y) -> y.first >= x.first })
        assertEquals(seen.last().second, seen.last().first)
        assertTrue(ex.estimate() >= 15_000)
        var files = 0
        try {
            ex.export(out, 1_767_000_000_000, cancelled = { ++files > 3 })
            throw AssertionError("not cancelled")
        } catch (expected: DiagnosticsExporter.Cancelled) {
            assertFalse(out.exists())
        }
    }

    @Test
    fun theIndexSaysWhatMayBeMissing() {
        val (ex, store) = fixture()
        store.bump(a, RecordStore.EXIT_READS)
        store.bump(b, RecordStore.TRIMMED, 2)
        val out = File(tmp.root, "export.zip")
        ex.export(out, 1_767_000_000_000)
        ZipFile(out).use { z ->
            val index = z.getInputStream(z.getEntry("index.md")).readBytes().decodeToString()
            assertTrue(index, index.contains("were never read for: 1.23.28 (70)") && !index.contains("read for: 1.23.28 (70), 1.23.27"))
            assertTrue(index, index.contains("1.23.28 (70): 2 record(s) cut in the middle"))
        }
    }

    @Test
    fun framesPerScreenAndStallsAreInTheIndex() {
        val (ex, store) = fixture()
        store.bumpAll(b, mapOf("frames_camera_all" to 1200, "frames_camera_over_32ms" to 14, "preview_stall_500_2000" to 3, "slow_captures" to 1))
        val out = File(tmp.root, "export.zip")
        ex.export(out, 1_767_000_000_000)
        ZipFile(out).use { z ->
            val index = z.getInputStream(z.getEntry("index.md")).readBytes().decodeToString()
            assertTrue(index, index.contains("| 1.23.28 (70) | camera | 1200 | 14 | 0 |"))
            assertTrue(index, index.contains("| 1 | 1 | 3 | 1 | 0 | 2 |"))
        }
    }
}
