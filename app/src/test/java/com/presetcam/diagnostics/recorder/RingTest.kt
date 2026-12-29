package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.RandomAccessFile

class RingTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun keepsTheLast64InOrderAcrossWrapAround() {
        val f = tmp.newFile("ring.bin")
        val ring = BreadcrumbRing.open(f)
        assertTrue(ring.isMapped)
        for (i in 1..1000) ring.add(i * 10L, 'I', "[Tag] action $i")
        ring.heartbeat(9_999, "heap 80 MB, screen CAMERA")
        val s = assertNotNull(BreadcrumbRing.read(f)).let { BreadcrumbRing.read(f)!! }
        assertEquals(64, s.crumbs.size)
        assertEquals("[Tag] action 937", s.crumbs.first().text)
        assertEquals("[Tag] action 1000", s.crumbs.last().text)
        assertEquals((937L..1000L).toList(), s.crumbs.map { it.seq })
        assertEquals("heap 80 MB, screen CAMERA", s.heartbeat)
    }

    @Test
    fun aTornSlotIsSkippedNotMisread() {
        val f = tmp.newFile("ring.bin")
        val ring = BreadcrumbRing.open(f)
        for (i in 1..10) ring.add(i.toLong(), 'W', "step $i")
        // Damage slot 5's text the way a crash in the middle of a write would.
        RandomAccessFile(f, "rw").use { raf ->
            raf.seek(64L + 1024 + 4 * 1000 + 23)
            raf.write("XXXX".toByteArray())
        }
        val s = BreadcrumbRing.read(f)!!
        assertEquals(9, s.crumbs.size)
        assertTrue(s.crumbs.none { it.text.startsWith("XX") || it.text == "step 5" })
    }

    @Test
    fun longTextIsCutAtACharacterAndANonRingIsNull() {
        val f = tmp.newFile("ring.bin")
        val ring = BreadcrumbRing.open(f)
        ring.add(1, 'I', "é".repeat(800))
        val text = BreadcrumbRing.read(f)!!.crumbs.single().text
        assertTrue(text.length in 400..500 && text.all { it == 'é' })
        assertNull(BreadcrumbRing.read(tmp.newFile("empty.bin")))
    }

    @Test
    fun aReopenedRingCarriesOn() {
        val f = tmp.newFile("ring.bin")
        BreadcrumbRing.open(f).add(1, 'I', "first")
        BreadcrumbRing.open(f).add(2, 'I', "second")
        assertEquals(listOf("first", "second"), BreadcrumbRing.read(f)!!.crumbs.map { it.text })
    }
}
