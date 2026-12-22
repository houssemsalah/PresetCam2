package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloseUpDetectorTest {
    private val searching: Int = 1 // CONTROL_AF_STATE_PASSIVE_SCAN

    @Test
    fun `enters after twenty unfocused frames at the lens's closest focus`() {
        val detector = CloseUpDetector()
        repeat(19) { assertNull(detector.update(searching, 10f, activeMinFocus = 10f, normalMinFocus = 10f, closeUpActive = false)) }
        assertEquals(true, detector.update(searching, 10f, activeMinFocus = 10f, normalMinFocus = 10f, closeUpActive = false))
    }

    @Test
    fun `hunting between scan and focused at the closest distance still enters (C18)`() {
        val detector = CloseUpDetector()
        var entered = false
        for (frame in 0 until 40) {
            val af = if (frame % 3 == 0) CloseUpDetector.AF_PASSIVE_FOCUSED else searching
            if (detector.update(af, 10f, 10f, 10f, closeUpActive = false) == true) entered = true
        }
        assertEquals(true, entered)
    }

    @Test
    fun `focus claimed at the limit enters, but more slowly`() {
        val detector = CloseUpDetector()
        repeat(39) { assertNull(detector.update(CloseUpDetector.AF_PASSIVE_FOCUSED, 10f, 10f, 10f, closeUpActive = false)) }
        assertEquals(true, detector.update(CloseUpDetector.AF_PASSIVE_FOCUSED, 10f, 10f, 10f, closeUpActive = false))
    }

    @Test
    fun `a farther subject drains the evidence`() {
        val detector = CloseUpDetector()
        repeat(15) { detector.update(searching, 10f, 10f, 10f, closeUpActive = false) }
        // Ten frames focused well beyond the limit: the subject moved away.
        repeat(10) { assertNull(detector.update(CloseUpDetector.AF_PASSIVE_FOCUSED, 5f, 10f, 10f, closeUpActive = false)) }
        assertEquals(0, detector.score)
        repeat(19) { assertNull(detector.update(searching, 10f, 10f, 10f, closeUpActive = false)) }
    }

    @Test
    fun `leaves after thirty focused frames well beyond the normal lens's limit`() {
        val detector = CloseUpDetector()
        // Ultra-wide (20 D) serving a main-lens preset (10 D): exit needs <= 6 D.
        repeat(29) { assertNull(detector.update(CloseUpDetector.AF_FOCUSED_LOCKED, 5f, 20f, 10f, closeUpActive = true)) }
        assertEquals(false, detector.update(CloseUpDetector.AF_FOCUSED_LOCKED, 5f, 20f, 10f, closeUpActive = true))
    }

    @Test
    fun `stays in close-up while the subject is still near`() {
        val detector = CloseUpDetector()
        repeat(60) { assertNull(detector.update(CloseUpDetector.AF_FOCUSED_LOCKED, 8f, 20f, 10f, closeUpActive = true)) }
    }

    @Test
    fun `missing metadata or a fixed-focus lens never switches`() {
        val detector = CloseUpDetector(enterFrames = 1)
        assertNull(detector.update(null, 10f, 10f, 10f, closeUpActive = false))
        assertNull(detector.update(searching, null, 10f, 10f, closeUpActive = false))
        assertNull(detector.update(searching, 0f, 0f, 0f, closeUpActive = false))
    }
}
