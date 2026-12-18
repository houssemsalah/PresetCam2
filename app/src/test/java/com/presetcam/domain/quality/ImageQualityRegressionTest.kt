package com.presetcam.domain.quality

import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.ExposureFusion
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.stack.StackPipeline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Image-quality regression tests for PresetCam's own merges: Smart Photo, Night Stack and HDR
 * Merge run through [StackPipeline], the exact code the app runs after a burst, on synthetic
 * scenes with known ground truth. Each test pins a floor (noise cut, detail kept, no ghosts,
 * highlights recovered) so a change that makes photos worse fails CI.
 *
 * These complement, and do not replace, the real-photo comparison on the phone
 * (see docs/IMAGE_QUALITY_TESTING.md).
 */
class ImageQualityRegressionTest {
    private val scene = SyntheticScene(width = 320, height = 240)
    private val inner = Region(32, 32, 288, 208)

    private fun stack(mode: MultiFrame, frames: List<ArgbFrame>, referenceIndex: Int = 0): StackPipeline.Output =
        runBlocking { StackPipeline.stack(mode, frames.size, referenceIndex, threads = 2) { frames[it] } }

    private fun handheldBurst(count: Int, noise: Float, gain: Float = 1f, seed: Int = 0): List<ArgbFrame> =
        (0 until count).map { k ->
            // Hand shake: a few pixels, with sub-pixel parts, different every frame.
            scene.render(shiftX = SHAKE_X[k % SHAKE_X.size], shiftY = SHAKE_Y[k % SHAKE_Y.size], noise = noise, gain = gain, seed = seed + k)
        }

    @Test
    fun `smart photo cuts noise and keeps detail on a handheld burst`() {
        val truth = scene.render()
        val burst = handheldBurst(MultiFrame.SMART.frames(onTripod = false), noise = 0.035f)
        val out = stack(MultiFrame.SMART, burst)
        val single = burst[0]
        val noiseBefore = ImageQuality.residualNoise(single, truth, FLAT)
        val noiseAfter = ImageQuality.residualNoise(out.frame, truth, FLAT)
        assertEquals(4, out.framesMerged)
        assertTrue("noise $noiseBefore -> $noiseAfter", noiseAfter < noiseBefore / 1.5)
        assertTrue("psnr", ImageQuality.psnr(out.frame, truth, inner) > ImageQuality.psnr(single, truth, inner) + 2.0)
        val detail = ImageQuality.detailRetention(out.frame, truth, TEXTURE)
        assertTrue("detail kept $detail", detail in 0.8..1.4)
    }

    @Test
    fun `night stack of 8 frames cleans a dark handheld scene`() {
        val truth = scene.render(gain = DARK)
        val burst = handheldBurst(MultiFrame.NIGHT.frames(onTripod = false), noise = 0.05f, gain = DARK, seed = 10)
        val out = stack(MultiFrame.NIGHT, burst)
        assertEquals(8, out.framesMerged)
        val noiseBefore = ImageQuality.residualNoise(burst[0], truth, FLAT)
        val noiseAfter = ImageQuality.residualNoise(out.frame, truth, FLAT)
        // Night tone lifts shadows, which also lifts what noise is left; it must still drop clearly.
        assertTrue("noise $noiseBefore -> $noiseAfter", noiseAfter < noiseBefore / 1.8)
        assertTrue("no crushed blacks", ImageQuality.crushedShadows(out.frame) <= ImageQuality.crushedShadows(burst[0]))
        assertTrue("acceptance ${out.acceptance}", out.acceptance > 0.8f)
    }

    @Test
    fun `tripod night stack of 16 frames beats the handheld 8`() {
        val truth = scene.render(gain = DARK)
        val tripod = (0 until MultiFrame.NIGHT.frames(onTripod = true)).map { scene.render(noise = 0.05f, gain = DARK, seed = 40 + it) }
        val handheld = handheldBurst(MultiFrame.NIGHT.frames(onTripod = false), noise = 0.05f, gain = DARK, seed = 40)
        val sixteen = stack(MultiFrame.NIGHT, tripod)
        val eight = stack(MultiFrame.NIGHT, handheld)
        assertEquals(16, sixteen.framesMerged)
        assertTrue(ImageQuality.residualNoise(sixteen.frame, truth, FLAT) < ImageQuality.residualNoise(eight.frame, truth, FLAT))
    }

    @Test
    fun `a subject that moves between frames comes from the reference only`() {
        // A dark object crosses the frame: in the reference it sits on the left; later frames have it further right.
        val frames = (0 until MultiFrame.NIGHT.frames(onTripod = false)).map { k ->
            scene.render(noise = 0.015f, seed = 70 + k, subjectX = 60 + k * 22)
        }
        val out = stack(MultiFrame.NIGHT, frames)
        val reference = frames[0]
        // Where the subject is in the reference, it must stay solid (no see-through ghost).
        val atSubject = Region(62, 92, 92, 132)
        // Where it appears only in other frames, the background must stay clean (no double image).
        val trail = Region(150, 92, 220, 132)
        val solid = ImageQuality.ghosting(out.frame, toneMatched(reference, out.frame, Region(10, 10, 50, 50)), atSubject)
        val clean = ImageQuality.ghosting(out.frame, toneMatched(reference, out.frame, Region(10, 10, 50, 50)), trail)
        assertTrue("subject ghost $solid", solid < GHOST_LIMIT)
        assertTrue("trail ghost $clean", clean < GHOST_LIMIT)
        assertTrue("motion is reported", out.acceptance < 1f)
    }

    @Test
    fun `a low-contrast subject does not leave a half-transparent trail`() = runBlocking<Unit> {
        // A grey subject on a slightly lighter background: the hardest case for motion rejection,
        // because its difference from the background is only a few noise levels.
        for (level in floatArrayOf(0.10f, 0.15f, 0.20f)) {
            val frames = (0 until 8).map { k -> scene.render(noise = 0.015f, seed = 40 + k, subjectX = 60 + k * 22, subjectLevel = level) }
            val truth = scene.render(subjectX = 60, subjectLevel = level)
            val out = StackPipeline.stack(MultiFrame.SMART, frames.size, 0) { frames[it] }
            val trail = ImageQuality.ghosting(out.frame, truth, Region(100, 92, 260, 132))
            val single = ImageQuality.ghosting(frames[0], truth, Region(100, 92, 260, 132))
            assertTrue("level $level: trail $trail vs single frame $single", trail < single * LOW_CONTRAST_TRAIL)
        }
    }

    @Test
    fun `smart photo with a fast subject keeps one sharp copy`() {
        val frames = (0 until MultiFrame.SMART.frames(onTripod = false)).map { k ->
            scene.render(noise = 0.02f, seed = 90 + k, subjectX = 100 + k * 40)
        }
        val out = stack(MultiFrame.SMART, frames)
        val reference = toneMatched(frames[0], out.frame, Region(10, 10, 50, 50))
        assertTrue(ImageQuality.ghosting(out.frame, reference, Region(102, 92, 132, 132)) < GHOST_LIMIT)
        assertTrue(ImageQuality.ghosting(out.frame, reference, Region(150, 92, 230, 132)) < GHOST_LIMIT)
    }

    @Test
    fun `hdr merge recovers highlights and shadows of a high-contrast scene`() {
        val evs = MultiFrame.HDR_BRACKET_EV
        val exposures = evs.mapIndexed { i, ev ->
            ExposureFusion.Exposure(scene.render(gain = HIGH_CONTRAST * Math.pow(2.0, ev.toDouble()).toFloat(), noise = 0.01f, seed = 120 + i, window = true), ev)
        }
        val out = runBlocking { StackPipeline.fuse(exposures) }
        val reference = exposures[out.referenceIndex].frame
        assertEquals(0, out.referenceIndex)
        val clippedBefore = ImageQuality.clippedHighlights(reference)
        val clippedAfter = ImageQuality.clippedHighlights(out.frame)
        assertTrue("clipped $clippedBefore -> $clippedAfter", clippedAfter < clippedBefore * 0.5)
        assertTrue("shadows", ImageQuality.crushedShadows(out.frame) <= ImageQuality.crushedShadows(reference) + 0.001)
    }

    @Test
    fun `hdr merge does not ghost a subject that moved between exposures`() {
        val evs = MultiFrame.HDR_BRACKET_EV
        val exposures = evs.mapIndexed { i, ev ->
            val gain = 1.5f * Math.pow(2.0, ev.toDouble()).toFloat()
            ExposureFusion.Exposure(scene.render(gain = gain, noise = 0.01f, seed = 150 + i, subjectX = 60 + i * 60), ev)
        }
        val out = runBlocking { StackPipeline.fuse(exposures) }
        // Where the subject was only in the -2 EV or +1 EV frame, the background from the reference must show.
        val reference = toneMatched(exposures[0].frame, out.frame, Region(10, 10, 50, 50))
        assertTrue(ImageQuality.ghosting(out.frame, reference, Region(124, 96, 150, 128)) < HDR_GHOST_LIMIT)
        assertTrue(ImageQuality.ghosting(out.frame, reference, Region(184, 96, 210, 128)) < HDR_GHOST_LIMIT)
    }

    @Test
    fun `the sharpest early frame becomes the reference`() {
        val sharp = scene.render(seed = 1)
        val blurred = scene.render(seed = 2, blur = true)
        val index = StackPipeline.referenceIndex(listOf(blurred, sharp, blurred).map(StackPipeline::sharpness))
        assertEquals(1, index)
        assertEquals(1, StackPipeline.hdrReferenceIndex(listOf(-2f, 0f, 1f)))
    }

    @Test
    fun `metrics behave on known inputs`() {
        val truth = scene.render()
        assertEquals(Double.POSITIVE_INFINITY, ImageQuality.psnr(truth, truth), 0.0)
        assertEquals(1.0, ImageQuality.detailRetention(truth, truth, TEXTURE), 1e-9)
        val soft = scene.render(blur = true)
        assertTrue(ImageQuality.detailRetention(soft, truth, TEXTURE) < 0.9)
        assertEquals(0.0, ImageQuality.ghosting(truth, truth, inner), 0.0)
    }

    /**
     * The merge applies a tone (night lift, light sharpening): compare against the reference
     * scaled to the merged result's brightness over a static patch, so only ghosts count.
     */
    private fun toneMatched(reference: ArgbFrame, merged: ArgbFrame, patch: Region): ArgbFrame {
        var r = 0.0
        var m = 0.0
        for (y in patch.y0 until patch.y1) for (x in patch.x0 until patch.x1) {
            r += ImageQuality.green(reference, x, y)
            m += ImageQuality.green(merged, x, y)
        }
        val k = if (r == 0.0) 1.0 else m / r
        return ArgbFrame(reference.width, reference.height, IntArray(reference.pixels.size) { i ->
            val p = reference.pixels[i]
            fun ch(shift: Int) = (((p shr shift) and 0xFF) * k).toInt().coerceIn(0, 255)
            -0x1000000 or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        })
    }

    private companion object {
        val SHAKE_X = floatArrayOf(0f, 2.4f, -1.6f, 3.2f, -2.8f, 1.2f, -0.6f, 2.0f)
        val SHAKE_Y = floatArrayOf(0f, -1.2f, 2.2f, 0.8f, -2.4f, 1.6f, -0.4f, -1.8f)

        /** A smooth area: noise is measured here, where there is no detail to confuse it. */
        val FLAT = Region(40, 180, 120, 220)

        /** The fine-detail area. */
        val TEXTURE = Region(180, 40, 280, 90)
        const val DARK = 0.18f
        const val HIGH_CONTRAST = 2.5f

        /** Mean absolute 8-bit difference allowed where a ghost would show. */
        const val GHOST_LIMIT = 14.0
        const val HDR_GHOST_LIMIT = 20.0

        /** The merged trail must be clearly cleaner than one noisy frame (was about 1.2x worse before 0.9.0). */
        const val LOW_CONTRAST_TRAIL = 0.75
    }
}
