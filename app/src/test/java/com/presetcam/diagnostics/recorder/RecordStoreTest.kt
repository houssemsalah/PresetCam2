package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecordStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun overTheBudgetTheOldestVersionGoesFirst() {
        val store = RecordStore(tmp.newFolder("r"), budgetBytes = 20L * 1024 * 1024)
        val chunk = "x".repeat(500 * 1024)
        val old = VersionKey(68, "1.23.26")
        val mid = VersionKey(69, "1.23.27")
        val new = VersionKey(70, "1.23.28")
        repeat(10) { store.write(old, RecordKind.CRASH, "a$it", chunk) }
        repeat(20) { store.write(mid, RecordKind.FREEZE, "b$it", chunk) }
        repeat(20) { store.write(new, RecordKind.NATIVE, "c$it", chunk) }
        assertTrue("size ${store.size()}", store.size() <= 20L * 1024 * 1024)
        assertFalse(store.versions().contains(old))
        assertTrue(store.versions().contains(new))
        assertEquals(20, store.records(new, RecordKind.NATIVE).size)
    }

    @Test
    fun oneVersionOverTheBudgetLosesItsOldestRecordsOfTheLargestKind() {
        val store = RecordStore(tmp.newFolder("r"), budgetBytes = 3L * 1024 * 1024)
        val v = VersionKey(70, "1.23.28")
        val chunk = "y".repeat(400 * 1024)
        store.write(v, RecordKind.CRASH, "crash", chunk)
        repeat(10) { store.write(v, RecordKind.FREEZE, "f$it", chunk) }
        assertTrue(store.size() <= 3L * 1024 * 1024)
        assertEquals(1, store.records(v, RecordKind.CRASH).size)
        assertEquals("f9.txt", store.records(v, RecordKind.FREEZE).last().name)
    }

    @Test
    fun aHugeRecordIsCutInTheMiddle() {
        val store = RecordStore(tmp.newFolder("r"), maxRecordChars = 1000)
        val f = store.write(VersionKey(1, "a"), RecordKind.ANR, "big", "START" + "m".repeat(5000) + "END")!!
        val t = f.readText()
        assertTrue(t.length <= 1000 && t.startsWith("START") && t.endsWith("END") && t.contains("cut from the middle"))
    }

    @Test
    fun versionsNewestFirstAndCounters() {
        val store = RecordStore(tmp.newFolder("r"))
        store.write(VersionKey(69, "1.23.27"), RecordKind.CRASH, "a", "x")
        store.write(VersionKey(70, "1.23.28-rb"), RecordKind.CRASH, "a", "x")
        store.write(VersionKey.UNKNOWN, RecordKind.ANR, "a", "x")
        assertEquals(listOf(70L, 69L, -1L), store.versions().map { it.code })
        assertEquals("1.23.28-rb (70)", store.versions().first().label)
        store.bump(VersionKey(70, "1.23.28-rb"), "stall_1000_2000")
        store.bump(VersionKey(70, "1.23.28-rb"), "stall_1000_2000")
        assertEquals(2, store.counters(VersionKey(70, "1.23.28-rb"))["stall_1000_2000"])
    }
}
