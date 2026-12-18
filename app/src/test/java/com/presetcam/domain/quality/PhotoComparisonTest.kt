package com.presetcam.domain.quality

import com.presetcam.domain.stack.ArgbFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoComparisonTest {
    private val scene = SyntheticScene(320, 240)

    private fun result(report: ComparisonReport, name: String): MetricResult = report.results.single { it.name == name }

    @Test
    fun cleanerPhotoWinsOnNoiseAndLevelOnTheRest() {
        val clean = scene.render(noise = 0.004f, seed = 1)
        val noisy = scene.render(noise = 0.03f, seed = 2)
        val report = PhotoComparison.compare(clean, noisy, "PresetCam", "Samsung", 0L)
        assertEquals(Outcome.AHEAD, result(report, "Noise").outcome)
        assertEquals(Outcome.AHEAD, result(report, "Detail to noise").outcome)
        assertEquals(Outcome.SAME, result(report, "Clipped highlights %").outcome)
        val reverse = PhotoComparison.compare(noisy, clean, "PresetCam", "Samsung", 0L)
        assertEquals(Outcome.BEHIND, result(reverse, "Noise").outcome)
        assertTrue(reverse.summary.contains("behind"))
    }

    @Test
    fun softerPhotoLosesOnDetail() {
        val sharp = scene.render(noise = 0.004f, seed = 1)
        val soft = scene.render(noise = 0.004f, seed = 1, blur = true)
        assertEquals(Outcome.AHEAD, result(PhotoComparison.compare(sharp, soft, "a", "b", 0L), "Detail").outcome)
    }

    @Test
    fun clippedHighlightsCount() {
        val clipped = scene.render(window = true, gain = 1f)
        val safe = scene.render(window = false)
        val report = PhotoComparison.compare(safe, clipped, "a", "b", 0L)
        assertTrue(report.reference.clippedPercent > report.presetCam.clippedPercent)
        assertEquals(Outcome.AHEAD, result(report, "Clipped highlights %").outcome)
    }

    @Test
    fun brightnessGapStopsNoiseScoring() {
        val dark = scene.render(gain = 0.3f)
        val bright = scene.render(gain = 1.5f)
        val report = PhotoComparison.compare(dark, bright, "a", "b", 0L)
        assertEquals(Outcome.NOT_SCORED, result(report, "Noise").outcome)
        assertTrue(report.caveats.any { it.startsWith("Brightness differs") })
    }

    @Test
    fun warmCastIsNamed() {
        val grey = IntArray(64 * 64) { -0x1000000 or (128 shl 16) or (128 shl 8) or 128 }
        val warm = IntArray(64 * 64) { -0x1000000 or (140 shl 16) or (128 shl 8) or 116 }
        val report = PhotoComparison.compare(ArgbFrame(64, 64, grey), ArgbFrame(64, 64, warm), "a", "b", 0L)
        assertEquals("neutral", PhotoComparison.castName(report.presetCam))
        assertEquals("warm", PhotoComparison.castName(report.reference))
        assertEquals(Outcome.AHEAD, result(report, "White balance cast").outcome)
    }

    @Test
    fun commonCropKeepsTheSharedArea() {
        assertEquals(2400 to 1800, PhotoComparison.commonCrop(4000, 3000, 4080, 3060, 2400))
        assertEquals(2400 to 1350, PhotoComparison.commonCrop(4000, 3000, 4000, 2250, 2400))
        val frame = scene.render()
        val cropped = PhotoComparison.crop(frame, 100, 50)
        assertEquals(frame.pixels[(frame.height - 50) / 2 * frame.width + (frame.width - 100) / 2], cropped.pixels[0])
    }
}
