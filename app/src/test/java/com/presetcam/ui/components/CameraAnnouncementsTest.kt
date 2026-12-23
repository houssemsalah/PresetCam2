package com.presetcam.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CameraAnnouncementsTest {
    private fun s(seconds: Long) = seconds * 1_000_000_000L

    @Test
    fun displayTicksEverySecond() {
        assertEquals("00:00", RecordingClock.display(0))
        assertEquals("00:09", RecordingClock.display(s(9) + 999_999_999))
        assertEquals("01:05", RecordingClock.display(s(65)))
        assertEquals("1:00:01", RecordingClock.display(s(3601)))
    }

    @Test
    fun spokenChangesOnlyEveryTenSeconds() {
        assertEquals("Recording", RecordingClock.spoken(s(9)))
        assertEquals("Recording, 10 seconds", RecordingClock.spoken(s(10)))
        assertEquals(RecordingClock.spoken(s(10)), RecordingClock.spoken(s(19)))
        assertEquals("Recording, 1 minute", RecordingClock.spoken(s(61)))
        assertEquals("Recording, 2 minutes 30 seconds", RecordingClock.spoken(s(155)))
        // Over a minute of recording the spoken text takes at most 7 values (0, 10 ... 60).
        assertEquals(7, (0L..60L).map { RecordingClock.spoken(s(it)) }.distinct().size)
    }

    @Test
    fun noticesFoldToFirstAndCount() {
        assertNull(Notices.folded(emptyList()))
        assertEquals("A", Notices.folded(listOf("A")))
        assertEquals("A · 2 more", Notices.folded(listOf("A", "B", "C")))
        assertEquals("3 notices. A", Notices.spoken(listOf("A", "B", "C")))
    }
}
