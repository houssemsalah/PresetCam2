package com.presetcam.domain.quality

import com.presetcam.domain.LensMap
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.s25UltraRear
import com.presetcam.domain.stack.ArgbFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Review C2 (Concert 2x, PRE-SHOT-15): a photo the camera enlarged from a crop carries its grain
 * as blobs two pixels wide. The one-pixel noise reading saw 0.5 levels, so the finisher skipped
 * noise reduction and its texture sharpening drew the blobs into worms.
 */
class CropNoiseTest {
    private fun gray(v: Int): Int {
        val c = v.coerceIn(0, 255)
        return (0xFF shl 24) or (c shl 16) or (c shl 8) or c
    }

    /** Mid grey with white noise of [sigma] levels at full resolution. */
    private fun fullResNoise(w: Int, h: Int, sigma: Double, seed: Long = 3): ArgbFrame {
        val r = Random(seed)
        return ArgbFrame(w, h, IntArray(w * h) { gray(Math.round(128 + r.nextGaussian() * sigma).toInt()) })
    }

    /**
     * The camera's digital 2x zoom: a half-size frame with [sigma] levels of grain, enlarged 2x by
     * bilinear interpolation, then sharpened by the image processor (unsharp mask, radius 1.5 px,
     * amount 1.5). That reproduces the Concert frame's readings: about 0.3 to 0.7 levels at one
     * pixel, about 3 levels two pixels wide.
     */
    private fun croppedAndEnlarged(w: Int, h: Int, sigma: Double = 4.0, seed: Long = 5): ArgbFrame {
        val r = Random(seed)
        val sw = w / 2 + 2
        val sh = h / 2 + 2
        val small = FloatArray(sw * sh) { (128 + r.nextGaussian() * sigma).toFloat() }
        val up = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = (y + 0.5f) / 2f - 0.5f + 1f
            val y0 = fy.toInt()
            val ty = fy - y0
            for (x in 0 until w) {
                val fx = (x + 0.5f) / 2f - 0.5f + 1f
                val x0 = fx.toInt()
                val tx = fx - x0
                val a = small[y0 * sw + x0] * (1 - tx) + small[y0 * sw + x0 + 1] * tx
                val b = small[(y0 + 1) * sw + x0] * (1 - tx) + small[(y0 + 1) * sw + x0 + 1] * tx
                up[y * w + x] = a * (1 - ty) + b * ty
            }
        }
        val soft = blur(up, w, h, 1.5)
        return ArgbFrame(w, h, IntArray(w * h) { gray(Math.round(up[it] + 1.5f * (up[it] - soft[it]))) })
    }

    private fun blur(src: FloatArray, w: Int, h: Int, sigma: Double): FloatArray {
        val rad = Math.ceil(3 * sigma).toInt()
        val k = FloatArray(2 * rad + 1) { Math.exp(-((it - rad) * (it - rad)) / (2 * sigma * sigma)).toFloat() }
        val sum = k.sum()
        for (i in k.indices) k[i] /= sum
        val tmp = FloatArray(w * h)
        val out = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var a = 0f
            for (j in k.indices) a += k[j] * src[y * w + (x + j - rad).coerceIn(0, w - 1)]
            tmp[y * w + x] = a
        }
        for (y in 0 until h) for (x in 0 until w) {
            var a = 0f
            for (j in k.indices) a += k[j] * tmp[(y + j - rad).coerceIn(0, h - 1) * w + x]
            out[y * w + x] = a
        }
        return out
    }

    private val rawJpegSettings = FinishSettings(detail = FinishSettings.LIGHT_DETAIL, highlightRolloff = true, colourNoise = true, lumaNoise = true, enlargedCrop = true)

    @Test
    fun enlargedGrainIsSeenAtTheCoarseScale() {
        val rows = FrameRows(croppedAndEnlarged(480, 480))
        val fine = NoiseEstimate.sigma(rows)
        val coarse = NoiseEstimate.coarseSigma(rows)
        // The one-pixel kernel sees almost nothing (PRE-SHOT-15 read 0.5 on the phone) ...
        assertTrue("fine $fine", fine < CaptureDenoise.START)
        // ... while the grain two pixels wide reads about 3 (PRE-SHOT-15: 3.05).
        assertTrue("coarse $coarse", coarse in 2.4f..4.0f)
        assertEquals(coarse, NoiseEstimate.effective(rows), 1e-6f)
    }

    @Test
    fun fullResolutionGrainReadsTheSameAsBefore() {
        // A photo taken at full resolution (his RAW + JPEG 1x frames, 2.7 to 2.9 levels) keeps the reading it had.
        for (sigma in listOf(1.0, 2.8, 4.0)) {
            val rows = FrameRows(fullResNoise(480, 480, sigma))
            val fine = NoiseEstimate.sigma(rows)
            assertTrue("coarse below fine at $sigma", NoiseEstimate.coarseSigma(rows) < fine * 0.75f)
            assertEquals(fine, NoiseEstimate.effective(rows), 1e-6f)
        }
    }

    @Test
    fun finisherCleansAndCoresEnlargedGrain() {
        val plan = CaptureFinish.plan(FrameRows(croppedAndEnlarged(480, 480)), rawJpegSettings, emptyList())
        // 1.23.x: noise about 0.6, no noise reduction, coring 1.2 and near-full sharpening.
        assertTrue("luma NR ${plan.lumaAmount}", plan.lumaAmount > 0.25f)
        assertTrue("coring ${plan.coring}", plan.coring >= 4.4f)
        assertTrue("detail ${plan.detail}", plan.detail < 0.8f * FinishSettings.LIGHT_DETAIL)
    }

    @Test
    fun finishingLeavesLessWormGrainThanBefore() {
        val src = croppedAndEnlarged(320, 320)
        val target = ArgbFrame(src.width, src.height, src.pixels.copyOf())
        CaptureFinish.run(FrameRows(target), rawJpegSettings, emptyList())
        val before = NoiseEstimate.coarseSigma(FrameRows(src))
        val after = NoiseEstimate.coarseSigma(FrameRows(target))
        // Sharpening on the one-pixel reading made the blobs stronger; now they come out weaker.
        assertTrue("coarse grain $before -> $after", after < before * 0.85f)
    }

    @Test
    fun aPhotoTakenAtFullSizeKeepsTheOnePixelReading() {
        // Soft texture edge to edge also reads high two pixels wide; a photo not enlarged keeps
        // the one-pixel reading, so its texture is sharpened, not taken for grain.
        val src = croppedAndEnlarged(480, 480)
        val plan = CaptureFinish.plan(FrameRows(src), rawJpegSettings.copy(enlargedCrop = false), emptyList())
        assertEquals(NoiseEstimate.sigma(FrameRows(src)), plan.noise, 1e-6f)
        assertEquals(0f, plan.lumaAmount, 0f)
    }

    @Test
    fun rawStreamEnlargementFollowsTheServingLens() {
        val lenses = s25UltraRear().lenses
        assertEquals(1f, LensMap.rawStreamEnlargement(1f, lenses), 1e-4f)
        assertEquals(1f, LensMap.rawStreamEnlargement(0.6f, lenses), 1e-4f)
        assertEquals(1f, LensMap.rawStreamEnlargement(2.74f, lenses), 1e-4f)
        assertEquals(1f, LensMap.rawStreamEnlargement(5.061f, lenses), 1e-4f)
        // Concert's 2x is the main lens's frame cropped and enlarged 2x.
        assertEquals(2f, LensMap.rawStreamEnlargement(2f, lenses), 1e-4f)
        assertEquals(4f / 2.74f, LensMap.rawStreamEnlargement(4f, lenses), 1e-3f)
        assertEquals(10f / 5.061f, LensMap.rawStreamEnlargement(10f, lenses), 1e-3f)
        assertTrue(LensMap.rawStreamEnlargement(1.1f, lenses) < LensMap.ENLARGED_CROP)
    }

    @Test
    fun builtInRawPresetsSitOnALens() {
        // RAW + JPEG at a crop zoom makes the JPEG from a binned crop enlarged by the image
        // processor (half the detail, grain as worms) and the DNG stays uncropped; JPEG only gets
        // the sensor's own crop zoom. So a built-in preset saves RAW only at a lens's own zoom.
        val lenses = s25UltraRear().lenses
        for (p in DefaultPresets.ALL) {
            if (p.mode != CaptureMode.PHOTO || !p.photoFormat.includesRaw) continue
            assertTrue("${p.name} saves RAW at ${p.zoomRatio}x, off the lenses", LensMap.lensAt(LensMap.snapNominal(p.zoomRatio, lenses), lenses) != null)
        }
    }
}
