package com.presetcam.processing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentScansTest {

    @Test
    fun `one page keeps the plain name and several pages are numbered`() {
        assertEquals("Scan A.jpg", DocumentScans.pageName("Scan A", 0, 1))
        assertEquals("Scan A p1.jpg", DocumentScans.pageName("Scan A", 0, 3))
        assertEquals("Scan A p3.jpg", DocumentScans.pageName("Scan A", 2, 3))
    }

    @Test
    fun `scan names start with the date`() {
        assertTrue(DocumentScans.baseName(0L).matches(Regex("""Scan \d{4}-\d{2}-\d{2} \d{2}\.\d{2}\.\d{2}""")))
    }

    @Test
    fun `pages land in the gallery folder`() {
        assertTrue(DocumentScans.PAGE_FOLDER.startsWith("Pictures/PresetCam"))
    }

    @Test
    fun `the message says what was kept`() {
        assertEquals("Scanned 2 pages, PDF saved in Documents", DocumentScans.Saved(2, true).message)
        assertEquals("Scanned 1 page", DocumentScans.Saved(1, false).message)
        assertEquals("The scan could not be saved", DocumentScans.Saved(0, false).message)
    }
}
