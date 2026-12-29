package com.presetcam.domain.capture

import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.selftest.CaseStatus
import com.presetcam.domain.selftest.PhotoFacts
import com.presetcam.domain.selftest.PixelSummary
import com.presetcam.domain.selftest.Severity
import com.presetcam.domain.selftest.Verdicts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

/**
 * IQ5 / C6 of the 1.23.24 run: Moon saved a black photo in a room (mean luma 1.6 of 255, 54%
 * crushed) because its sunlit exposure ran with no moon in view. The viewfinder frames here are
 * 160 x 120 display luma, as the gate reads them; at 10x the moon is about 9 px across.
 */
class MoonGateTest {
    private val w = MoonView.SAMPLE_WIDTH
    private val h = 120

    private fun frame(fill: (x: Int, y: Int) -> Float): FloatArray = FloatArray(w * h) { i -> fill(i % w, i / w).coerceIn(0f, 1f) }

    private fun noise(seed: Int, sigma: Float): (Int, Int) -> Float {
        val r = Random(seed)
        val n = FloatArray(w * h) { (r.nextFloat() - 0.5f) * 2f * sigma }
        return { x, y -> n[y * w + x] }
    }

    private fun disc(cx: Float, cy: Float, radius: Float, x: Int, y: Int) = hypot(x - cx, y - cy) <= radius

    /** The sunlit moon at its designed exposure: grey maria and bright craters, nothing clipped. */
    private fun moonSunlit(level: Float = 0.6f, radius: Float = 4.6f): FloatArray {
        val n = noise(1, 0.003f)
        return frame { x, y -> if (disc(70f, 50f, radius, x, y)) level + 0.15f * ((x + 2 * y) % 3 - 1) / 1f else 0.004f + n(x, y) }
    }

    @Test
    fun aRoomAtTheMoonsExposureShowsNothingLit() {
        val n = noise(2, 0.004f)
        val room = frame { x, y -> 0.006f + 0.004f * (x % 7) / 7f + n(x, y) }
        assertEquals(MoonView.Seen.NOTHING_LIT, MoonView.underSunlit(room, w, h))
    }

    @Test
    fun theMoonACrescentAndDaylightReadAsLit() {
        assertEquals(MoonView.Seen.LIT, MoonView.underSunlit(moonSunlit(), w, h))
        // Through haze the disc is dimmer but still lit.
        assertEquals(MoonView.Seen.LIT, MoonView.underSunlit(moonSunlit(level = 0.22f), w, h))
        // A thin crescent: the disc less a disc shifted by most of its radius.
        val crescent = frame { x, y -> if (disc(70f, 50f, 4.6f, x, y) && !disc(73.5f, 50f, 4.6f, x, y)) 0.5f else 0.004f }
        assertEquals(MoonView.Seen.LIT, MoonView.underSunlit(crescent, w, h))
        val daylight = frame { x, y -> 0.25f + 0.5f * y / h + 0.1f * (x % 5) / 5f }
        assertEquals(MoonView.Seen.LIT, MoonView.underSunlit(daylight, w, h))
    }

    @Test
    fun aLampAtTheMoonsExposureIsOnlyALight() {
        val lamp = frame { x, y -> if (disc(80f, 40f, 2.5f, x, y)) 1f else 0.003f }
        assertEquals(MoonView.Seen.LIGHT_ONLY, MoonView.underSunlit(lamp, w, h))
    }

    @Test
    fun inAutoExposureTheMoonIsABrightDiscOnADarkSky() {
        val n = noise(3, 0.05f)
        val night = frame { x, y ->
            val d = hypot(x - 70f, y - 50f)
            when {
                d <= 6f -> 1f
                d <= 9f -> 0.6f - 0.15f * (d - 6f)
                else -> 0.14f + n(x, y)
            }
        }
        assertEquals(MoonView.Seen.MOON, MoonView.underAuto(night, w, h))
        // A room in auto exposure is not a dark field, even with a lamp in it.
        val room = frame { x, y -> if (disc(80f, 40f, 3f, x, y)) 1f else 0.45f + 0.1f * (x % 9) / 9f }
        assertEquals(MoonView.Seen.NO_MOON, MoonView.underAuto(room, w, h))
        // Stars are single pixels, not a disc.
        val stars = frame { x, y -> if ((x * 31 + y * 17) % 997 == 0) 0.9f else 0.12f + n(x, y) }
        assertEquals(MoonView.Seen.NO_MOON, MoonView.underAuto(stars, w, h))
    }

    @Test
    fun theFirstFrameInARoomTurnsMoonToAutoAtOnceAndAMoonBringsTheSunlitExposureBack() {
        val gate = MoonGate()
        assertEquals(false, gate.update(MoonView.Seen.NOTHING_LIT))
        assertFalse(gate.sunlit)
        assertNull(gate.update(MoonView.Seen.MOON))
        assertEquals(true, gate.update(MoonView.Seen.MOON))
        // One empty frame (a cloud, a bird) does not flip it; two do.
        assertNull(gate.update(MoonView.Seen.NOTHING_LIT))
        assertNull(gate.update(MoonView.Seen.LIT))
        assertNull(gate.update(MoonView.Seen.NOTHING_LIT))
        assertEquals(false, gate.update(MoonView.Seen.NOTHING_LIT))
    }

    @Test
    fun aLampDoesNotPumpTheExposure() {
        val gate = MoonGate()
        gate.update(MoonView.Seen.LIT)
        var flips = 0
        // 60 samples (about 20 s) of a lamp: a moon in auto exposure, only a light at the sunlit one.
        repeat(60) {
            val seen = if (gate.sunlit) MoonView.Seen.LIGHT_ONLY else MoonView.Seen.MOON
            if (gate.update(seen) != null) flips++
        }
        assertTrue("The exposure flipped $flips times in 20 s on a lamp", flips <= 8)
        assertTrue(gate.moonVotesNeeded > MoonGate.MOON_VOTES)
        // Pointing away clears the history: the real moon is found again in two frames.
        if (gate.sunlit) { gate.update(MoonView.Seen.LIGHT_ONLY); gate.update(MoonView.Seen.LIGHT_ONLY) }
        gate.update(MoonView.Seen.NO_MOON)
        gate.update(MoonView.Seen.NO_MOON)
        assertEquals(MoonGate.MOON_VOTES, gate.moonVotesNeeded)
    }

    @Test
    fun onlyMoonInPhotoModeTurnsToAutoExposure() {
        val moon = DefaultPresets.MOON
        val auto = MoonGate.applyTo(moon, sunlit = false)
        assertNull(auto.exposure.iso)
        assertNull(auto.exposure.shutterNanos)
        assertEquals(moon, MoonGate.applyTo(moon, sunlit = true))
        assertEquals(DefaultPresets.DAILY, MoonGate.applyTo(DefaultPresets.DAILY, sunlit = false))
        val video = moon.copy(mode = CaptureMode.VIDEO)
        assertEquals(video, MoonGate.applyTo(video, sunlit = false))
    }

    @Test
    fun aBlackMoonPhotoIsAProblemButTheMoonOnBlackIsNot() {
        fun facts(mean: Double, std: Double) = PhotoFacts(
            saved = true, widthPx = 4000, heightPx = 3000,
            summary = PixelSummary(meanLuma = mean, stdLuma = std, meanSat = 0.1, clipHigh = 0.0, clipLow = 0.5, meanR = mean, meanG = mean, meanB = mean),
            brightSubjectExposure = "ISO 50, 1/640 s",
        )
        // The 1.23.24 photo: mean 1.6, spread 0.87.
        val black = Verdicts.photo("Moon", facts(1.6, 0.868), Severity.P1)
        assertEquals(CaseStatus.WARN, black.status)
        assertTrue(black.problems.any { it.startsWith("Saved black") })
        val moonOnSky = Verdicts.photo("Moon", facts(2.4, 9.0), Severity.P1)
        assertTrue(moonOnSky.problems.none { it.startsWith("Saved black") })
    }
}
