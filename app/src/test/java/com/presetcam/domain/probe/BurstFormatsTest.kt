package com.presetcam.domain.probe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BurstFormatsTest {
    private fun trial(format: String, received: Int, millis: Long, noise: Boolean = true, error: String? = null) =
        BurstFormatTrial(format, 4080, 3060, BurstFormats.BURST, received, millis, noise, 1, error)

    @Test
    fun `a fast complete P010 burst says B-06 is feasible`() {
        val findings = BurstFormats.findings(listOf(trial("P010", 8, 800), trial("YUV", 8, 700), trial("RAW", 8, 1200)))
        assertTrue(findings.last().startsWith("B-06 feasible"))
        assertEquals(10.0, trial("P010", 8, 800).framesPerSecond, 1e-9)
    }

    @Test
    fun `a missing or partial P010 burst is reported as such`() {
        assertTrue(BurstFormats.findings(listOf(trial("P010", 0, 0, error = "not listed for apps"))).last().contains("not available"))
        assertTrue(BurstFormats.findings(listOf(trial("P010", 5, 2000))).last().startsWith("B-06 limited"))
    }

    @Test
    fun `formats without a noise profile are flagged`() {
        assertTrue(BurstFormats.findings(listOf(trial("P010", 8, 800, noise = false))).any { it.contains("SENSOR_NOISE_PROFILE") })
    }
}
