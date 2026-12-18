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
    fun `a focused frame or a farther subject restarts the count`() {
        val detector = CloseUpDetector()
        repeat(15) { detector.update(searching, 10f, 10f, 10f, closeUpActive = false) }
        assertNull(detector.update(CloseUpDetector.AF_PASSIVE_FOCUSED, 10f, 10f, 10f, closeUpActive = false))
        repeat(19) { assertNull(detector.update(searching, 10f, 10f, 10f, closeUpActive = false)) }
        assertNull(detector.update(searching, 5f, 10f, 10f, closeUpActive = false))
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
