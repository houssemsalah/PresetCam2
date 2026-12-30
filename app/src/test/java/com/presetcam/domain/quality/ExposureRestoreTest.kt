package com.presetcam.domain.quality

import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.Sharpening
import com.presetcam.domain.stack.ArgbFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow

/**
 * IQ11: a front Portrait taken ⅔ EV darker by highlight priority keeps the face where it was and
 * gets the white wall behind it back below white, with its gradation.
 */
class ExposureRestoreTest {
    private fun decode(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    private fun encode(v: Float) = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - 0.055f

    /** The 8-bit level a scene light of [light] (1 = the old clipping point) is saved at, [thirds] darker. */
    private fun shot(light: Float, thirds: Int): Int = (encode((light / ExposureRestore.gain(thirds)).coerceAtMost(1f)) * 255f + 0.5f).toInt()

    private fun developed(level: Int, thirds: Int): Float = ExposureRestore.lut(thirds)[level]

    @Test
    fun `the face comes back to its level, within a level and a half`() {
        // PRE-SHOT-21: face median 120, cheeks 147, beard 40.
        for (face in listOf(40, 80, 120, 147, 170)) {
            val light = decode(face / 255f)
            val back = developed(shot(light, -2), -2)
            assertTrue("face $face came back as $back", abs(back - face) <= 1.5f)
        }
    }

    @Test
    fun `what used to clip lands in the top levels in order`() {
        val lights = listOf(1.0f, 1.2f, 1.4f, 1.55f)
        val out = lights.map { developed(shot(it, -2), -2) }
        for (i in 1 until out.size) assertTrue("light ${lights[i]} at ${out[i]} is above ${out[i - 1]}", out[i] > out[i - 1] + 2f)
        assertTrue("old clipping point at ${out[0]}", out[0] in 225f..240f)
        assertTrue("1.55x at ${out.last()} still below white", out.last() < 254.5f)
    }

    @Test
    fun `a white top that was not clipped stays bright`() {
        // The tank top of PRE-SHOT-20 sat at 237.
        val light = decode(237f / 255f)
        val back = developed(shot(light, -2), -2)
        assertTrue("white top 237 came back as $back", back >= 222f)
    }

    @Test
    fun `the curve is smooth, ends at black and white, and a third does less`() {
        for (t in listOf(-1, -2)) {
            val lut = ExposureRestore.lut(t)
            assertEquals(0f, lut[0], 0.01f)
            assertEquals(255f, lut[255], 0.01f)
            var lastStep = Float.MAX_VALUE
            for (v in 1..255) {
                val step = lut[v] - lut[v - 1]
                assertTrue("t=$t not rising at $v", step > 0f)
                // No kink: neighbouring steps differ by less than a level once off the toe.
                if (v > 40) assertTrue("t=$t kink at $v ($lastStep to $step)", abs(step - lastStep) < 0.6f)
                lastStep = step
            }
        }
        assertTrue(ExposureRestore.lut(-1)[100] < ExposureRestore.lut(-2)[100])
        assertEquals(100f, ExposureRestore.lut(0)[100], 0.01f)
    }

    @Test
    fun `a vendor photo gets only the develop step, and only when it was taken darker`() {
        fun settings(restore: Int) = FinishSettings.forCapture(
            original = false, mono = false, sharpening = Sharpening.FULL, protectSkinTones = true, autoWhiteBalance = true,
            vendorMode = true, noiseReduction = NoiseReduction.ADAPTIVE, vendorRestoreThirds = restore,
        )
        assertEquals(FinishSettings.NONE.copy(restoreThirds = -2), settings(-2))
        assertTrue(settings(-2).worthAPass)
        assertEquals(FinishSettings.NONE, settings(0))
        assertTrue(!settings(0).worthAPass)
    }

    @Test
    fun `the finishing pass develops the photo`() {
        val w = 64
        val h = 48
        val face = shot(decode(120f / 255f), -2)
        val wall = shot(1.3f, -2)
        val px = IntArray(w * h) { i -> val v = if (i % w < w / 2) face else wall; (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
        val frame = ArgbFrame(w, h, px)
        val plan = CaptureFinish.run(FrameRows(frame), FinishSettings.NONE.copy(restoreThirds = -2), emptyList())
        assertTrue(plan != null && plan.restoreThirds == -2)
        val faceOut = frame.pixels[w * 10 + 5] and 0xFF
        val wallOut = frame.pixels[w * 10 + w - 5] and 0xFF
        assertTrue("face $face developed to $faceOut", abs(faceOut - 120) <= 2)
        assertTrue("wall $wall developed to $wallOut", wallOut in 236..250)
    }
}
