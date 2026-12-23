package com.presetcam.domain.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** R-033: a saved edit that can't be read is set aside, not overwritten by the next save. */
class DamagedFilesTest {
    @Test
    fun unreadableFileIsKeptBesideTheOriginalName() {
        val dir = Files.createTempDirectory("damaged").toFile()
        val doc = dir.resolve("abc.json").apply { writeText("{ not json") }
        val kept = DamagedFiles.setAside(doc, now = 42L)
        assertFalse("the name is free for the next save", doc.exists())
        assertEquals("abc.json.damaged-42", kept?.name)
        assertEquals("{ not json", kept?.readText())
    }

    @Test
    fun onlyTheNewestAreKept() {
        val dir = Files.createTempDirectory("damaged").toFile()
        for (t in 1..(DamagedFiles.KEEP + 5).toLong()) {
            DamagedFiles.setAside(dir.resolve("d$t.json").apply { writeText("x") }, now = t)
        }
        val left = dir.listFiles()!!.map { it.name }
        assertEquals(DamagedFiles.KEEP, left.size)
        assertTrue(left.contains("d25.json.damaged-25"))
        assertFalse(left.contains("d1.json.damaged-1"))
    }

    @Test
    fun missingFileIsNoOp() {
        val dir = Files.createTempDirectory("damaged").toFile()
        assertNull(DamagedFiles.setAside(dir.resolve("none.json")))
    }
}
