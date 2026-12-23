package com.presetcam.processing

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** Burst frames kept in cache files read back whole and leave no folder behind once merged. */
class StackShotTest {

    @Test
    fun `a file-backed frame reads back and its burst folder goes with the last frame`() {
        val dir = Files.createTempDirectory("burst").toFile()
        val bytes = ByteArray(4096) { (it * 31).toByte() }
        val first = java.io.File(dir, "frame_0.jpg").apply { writeBytes(bytes) }
        val second = java.io.File(dir, "frame_1.jpg").apply { writeBytes(bytes) }
        val a = StackProcessor.Shot.inFile(first, 90)
        val b = StackProcessor.Shot.inFile(second, 90)
        assertArrayEquals(bytes, a.jpeg)
        a.discard()
        assertFalse(first.exists())
        assertTrue("the folder stays while another frame is in it", dir.exists())
        b.discard()
        assertFalse(dir.exists())
    }

    @Test
    fun `discarding an in-memory frame touches no file`() {
        StackProcessor.Shot(ByteArray(8), 0).discard()
    }
}
