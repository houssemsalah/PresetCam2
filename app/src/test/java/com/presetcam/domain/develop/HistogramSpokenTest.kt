package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Test

/** R-042: TalkBack hears what the histogram shows. */
class HistogramSpokenTest {
    private fun grey(level: Int, n: Int = 1000) = IntArray(n) { (0xFF shl 24) or (level shl 16) or (level shl 8) or level }

    @Test
    fun darkPhotoWithCrushedShadows() {
        val h = Histogram.of(grey(0, 100) + grey(40, 900))
        assertEquals("Histogram: mostly dark tones, shadows clipped. Tap to show clipped pixels", h.spokenSummary(0.0005f))
    }

    @Test
    fun brightPhotoWithBlownHighlights() {
        val h = Histogram.of(grey(255, 100) + grey(220, 900))
        assertEquals("Histogram: mostly bright tones, highlights clipped. Tap to show clipped pixels", h.spokenSummary(0.0005f))
    }

    @Test
    fun evenPhotoClipsNothing() {
        val h = Histogram.of(grey(128))
        assertEquals("Histogram: mostly middle tones, nothing clipped. Tap to show clipped pixels", h.spokenSummary(0.0005f))
    }
}
