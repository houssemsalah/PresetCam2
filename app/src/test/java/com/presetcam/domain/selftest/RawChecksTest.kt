package com.presetcam.domain.selftest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The phone self-test's RAW checks (IQ1, IQ4). On 1.23.24 the self-test passed CAM-RAWZ-02 (5x RAW
 * HDR with red and blue swapped) and PRE-SHOT-05 (tripod night JPEG at 3.1 MP beside a 12.5 MP
 * DNG): it judged brightness, sharpness and time only. These checks fail both.
 */
class RawChecksTest {
    private fun judgement() = Judgement(CaseStatus.PASS, null, "ok", emptyList(), emptyList(), emptyMap())

    @Test
    fun `PRE-SHOT-05's 3_1 MP JPEG beside its 12_5 MP DNG fails, a full-size JPEG passes`() {
        // The old self-test's own verdict on the 1.23.24 numbers: a pass (only under 1 MP warned).
        val old = Verdicts.photo("Tripod night RAW", PhotoFacts(saved = true, widthPx = 1530, heightPx = 2040, shutterToSavedMs = 4000, budgetMs = 6000), Severity.P1)
        assertEquals(CaseStatus.PASS, old.status)
        val dng = DngCheck("5", claimed = "GBRG", lens = "GBRG", rawWidthPx = 4080, rawHeightPx = 3060)
        val small = RawChecks.judge(old, listOf(dng), "RAW_JPEG", 1530, 2040)
        assertEquals(CaseStatus.FAIL, small.status)
        assertEquals(Severity.P1, small.severity)
        assertTrue(small.problems.joinToString(), small.problems.any { "3.1 MP beside a 12.5 MP DNG" in it })
        assertEquals(0.25, small.metrics.getValue("jpeg_to_raw_pixels"), 1e-3)
        val full = RawChecks.judge(judgement(), listOf(dng), "RAW_JPEG", 3060, 4080)
        assertEquals(CaseStatus.PASS, full.status)
        assertEquals(1.0, full.metrics.getValue("jpeg_to_raw_pixels"), 1e-9)
        // A JPEG-only photo (RAW HDR saves no DNG to the gallery) is not held to a DNG's size.
        assertEquals(CaseStatus.PASS, RawChecks.judge(judgement(), listOf(dng), "JPEG", 1530, 2040).status)
    }

    @Test
    fun `a DNG that still describes another sensor fails, a fixed and confirmed one passes and says what changed`() {
        val fixed = DngCheck("7", claimed = "GBRG", lens = "GRBG", changed = listOf("CFAPattern", "GainMaps", "ColorMatrix1"), verified = true, rawWidthPx = 4080, rawHeightPx = 3060)
        val ok = RawChecks.judge(judgement(), List(8) { fixed }, null, 0, 0)
        assertEquals(CaseStatus.PASS, ok.status)
        assertEquals(1, ok.remarks.size)
        assertTrue(ok.remarks.single(), "layout GBRG -> GRBG" in ok.remarks.single() && "checked after writing" in ok.remarks.single())
        assertEquals(8.0, ok.metrics.getValue("dng_layout_changed"), 0.0)
        val notConfirmed = RawChecks.judge(judgement(), listOf(fixed.copy(verified = false)), null, 0, 0)
        assertEquals(CaseStatus.FAIL, notConfirmed.status)
        assertTrue(notConfirmed.problems.single(), "lens 7 still describes another sensor (GBRG against the lens's GRBG)" in notConfirmed.problems.single())
        val failed = RawChecks.judge(judgement(), listOf(DngCheck("7", error = "not allowed")), null, 0, 0)
        assertEquals(CaseStatus.FAIL, failed.status)
        val unknown = RawChecks.judge(judgement(), listOf(DngCheck(null, claimed = "GBRG")), null, 0, 0)
        assertEquals(CaseStatus.WARN, unknown.status)
        // No DNG: nothing to add.
        assertEquals(judgement(), RawChecks.judge(judgement(), emptyList(), "RAW_JPEG", 100, 100))
    }

    @Test
    fun `red and blue exchanged against the JPEG of the same scene is found through exposure, tone, white balance and a small framing shift`() {
        val jpeg = scene(seed = 1)
        // The RAW develop of the same frame: other exposure and tone curve, a warm cast, framing 1% off, its own noise.
        val wrong = scene(seed = 2, swap = true, gain = 1.35, gamma = 0.9, cast = doubleArrayOf(1.12, 1.0, 0.92), shiftPx = 8)
        val right = scene(seed = 3, swap = false, gain = 1.35, gamma = 0.9, cast = doubleArrayOf(1.12, 1.0, 0.92), shiftPx = 8)
        val bad = RawChecks.agreement(wrong, jpeg)
        val good = RawChecks.agreement(right, jpeg)
        assertTrue("swapped $bad", bad.swapped)
        assertFalse("right $good", good.swapped)
        assertTrue("right $good", good.straight < RawChecks.DIFFERS)
        assertTrue("swapped reads far off straight $bad", bad.straight > 3 * good.straight)
        val j = RawChecks.judgeAgreement(judgement(), bad, "RAW HDR at 5x")
        assertEquals(CaseStatus.FAIL, j.status)
        assertEquals(Severity.P1, j.severity)
        assertEquals(CaseStatus.PASS, RawChecks.judgeAgreement(judgement(), good, "RAW HDR at 5x").status)
    }

    @Test
    fun `a white balance difference alone is no swap, and a grey scene is not judged`() {
        val jpeg = scene(seed = 1)
        val blueCast = scene(seed = 4, cast = doubleArrayOf(0.8, 1.0, 1.25))
        val a = RawChecks.agreement(blueCast, jpeg)
        assertFalse("$a", a.swapped)
        val grey = scene(seed = 5, chroma = 0.0)
        val g = RawChecks.agreement(scene(seed = 6, chroma = 0.0, swap = true), grey)
        assertFalse("$g", g.judged)
        assertFalse(g.swapped)
        assertTrue(RawChecks.judgeAgreement(judgement(), g, "RAW HDR").remarks.single().endsWith("too little colour in the scene to judge"))
    }

    /**
     * A 640 x 480 room-like scene: a grey wall with a gradient, a yellow bottle, a cyan box, a red
     * bag, a blue oval and green leaves (the CAM-RAWZ-02 scene's colours), in linear light.
     */
    private fun scene(
        seed: Int,
        swap: Boolean = false,
        gain: Double = 1.0,
        gamma: Double = 1.0,
        cast: DoubleArray = doubleArrayOf(1.0, 1.0, 1.0),
        shiftPx: Int = 0,
        chroma: Double = 1.0,
    ): Picture {
        val w = 640
        val h = 480
        val rnd = Random(seed)
        val objects = listOf(
            Triple(intArrayOf(80, 120, 200, 400), doubleArrayOf(0.55, 0.42, 0.04), "yellow bottle"),
            Triple(intArrayOf(240, 200, 380, 360), doubleArrayOf(0.05, 0.35, 0.40), "cyan box"),
            Triple(intArrayOf(420, 140, 560, 330), doubleArrayOf(0.45, 0.05, 0.06), "red bag"),
            Triple(intArrayOf(300, 40, 520, 130), doubleArrayOf(0.06, 0.10, 0.45), "blue oval"),
            Triple(intArrayOf(20, 400, 620, 470), doubleArrayOf(0.08, 0.22, 0.05), "leaves"),
        )
        val px = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val sx = x + shiftPx
                val wall = 0.18 + 0.12 * sx / w
                var rgb = doubleArrayOf(wall, wall * 0.97, wall * 0.9)
                for ((box, colour, _) in objects) if (sx in box[0] until box[2] && y in box[1] until box[3]) rgb = colour.copyOf()
                val grey = (rgb[0] + rgb[1] + rgb[2]) / 3
                for (c in 0 until 3) rgb[c] = grey + (rgb[c] - grey) * chroma
                val out = IntArray(3) { c ->
                    val v = (rgb[c] * cast[c] * gain).coerceIn(0.0, 1.0).pow(gamma)
                    val enc = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
                    (enc * 255 + rnd.nextDouble(-3.0, 3.0)).roundToInt().coerceIn(0, 255)
                }
                val (r, g, b) = if (swap) Triple(out[2], out[1], out[0]) else Triple(out[0], out[1], out[2])
                px[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Picture("scene$seed", px, w, h)
    }
}
