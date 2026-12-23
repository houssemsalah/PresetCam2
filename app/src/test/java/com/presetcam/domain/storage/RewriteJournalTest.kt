package com.presetcam.domain.storage

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RewriteJournalTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a rewrite that finishes leaves nothing behind`() {
        val dir = tmp.newFolder("journal")
        val journal = RewriteJournal(dir)
        var written: ByteArray? = null
        assertTrue(journal.write("content://photo/1", byteArrayOf(1, 2, 3)) { written = it; true })
        assertArrayEquals(byteArrayOf(1, 2, 3), written)
        assertEquals(0, dir.listFiles()!!.size)
    }

    @Test
    fun `a rewrite cut short is written again on the next start`() {
        val dir = tmp.newFolder("journal")
        val photo = byteArrayOf(9, 8, 7, 6)
        try {
            RewriteJournal(dir).write("content://photo/2", photo) { throw IllegalStateException("app killed mid-write") }
        } catch (e: IllegalStateException) {
            // The truncated photo is what the gallery holds now.
        }
        val restored = mutableMapOf<String, ByteArray>()
        val count = RewriteJournal(dir).recover { target, bytes -> restored[target] = bytes }
        assertEquals(1, count)
        assertArrayEquals(photo, restored["content://photo/2"])
        assertEquals("recovered once, then removed", 0, dir.listFiles()!!.size)
        assertEquals(0, RewriteJournal(dir).recover { _, _ -> error("nothing left to recover") })
    }

    @Test
    fun `a rewrite this run has just started is left alone`() {
        val dir = tmp.newFolder("journal")
        dir.resolve("1-1.bytes").writeBytes(byteArrayOf(5))
        dir.resolve("1-1.target").writeText("content://photo/3")
        val startedAt = System.currentTimeMillis() - 60_000
        assertEquals(0, RewriteJournal(dir).recover(before = startedAt) { _, _ -> error("still being written") })
        assertEquals(2, dir.listFiles()!!.size)
    }

    @Test
    fun `bytes saved before the target was touched are simply dropped`() {
        val dir = tmp.newFolder("journal")
        dir.resolve("1-1.bytes").writeBytes(byteArrayOf(1))
        assertEquals(0, RewriteJournal(dir).recover { _, _ -> error("the photo was never touched") })
        assertEquals(0, dir.listFiles()!!.size)
    }
}
