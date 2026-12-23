package com.presetcam.domain.raw

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lens shading (GainMap), hot pixels and chroma noise in PresetCam's RAW developer. */
class RawCleanupTest {
    /** An OpcodeList2 with one GainMap, big-endian as the DNG spec writes it. */
    private fun opcodeList(gains: FloatArray, pointsV: Int, pointsH: Int): ByteArray {
        val params = 76 + gains.size * 4
        val b = ByteBuffer.allocate(4 + 16 + params)
        b.putInt(1)
        b.putInt(9).putInt(0x01030000).putInt(0).putInt(params)
        b.putInt(0).putInt(1).putInt(100).putInt(200) // top, left, bottom, right
        b.putInt(0).putInt(1).putInt(2).putInt(2) // plane, planes, row pitch, column pitch
        b.putInt(pointsV).putInt(pointsH)
        b.putDouble(1.0 / (pointsV - 1)).putDouble(1.0 / (pointsH - 1)).putDouble(0.0).putDouble(0.0)
        b.putInt(1)
        gains.forEach { b.putFloat(it) }
        return b.array()
    }

    @Test
    fun opcodeListGainMapIsReadAndInterpolated() {
        val maps = GainMap.parseOpcodeList(opcodeList(floatArrayOf(2f, 1f, 1f, 3f), 2, 2))
        assertEquals(1, maps.size)
        val m = maps[0]
        assertEquals(1, m.left)
        assertEquals(2, m.rowPitch)
        assertEquals(2f, m.gainAt(0.0, 0.0), 1e-6f)
        assertEquals(3f, m.gainAt(1.0, 1.0), 1e-6f)
        assertEquals(1.75f, m.gainAt(0.5, 0.5), 1e-6f)
        assertTrue(m.covers(1, 0) && !m.covers(0, 0) && !m.covers(1, 1))
    }

    @Test
    fun aMalformedOpcodeListGivesNoMaps() {
        val good = opcodeList(floatArrayOf(1f, 1f, 1f, 1f), 2, 2)
        assertTrue(GainMap.parseOpcodeList(good.copyOf(good.size - 8)).isEmpty())
        assertTrue(GainMap.parseOpcodeList(ByteArray(3)).isEmpty())
    }

    @Test
    fun cameraShadingMapUndoesVignettingPerBayerPosition() {
        val w = 64
        val h = 48
        // Gains 1 in the centre, 2 in the corners, red and blue a little different from green.
        val cols = 3
        val rows = 3
        val map = FloatArray(cols * rows * 4) { i ->
            val p = i / 4
            val corner = (p % cols != 1) && (p / cols != 1)
            val ch = i % 4
            if (corner) (if (ch == 0) 2.2f else if (ch == 3) 1.8f else 2f) else if (p == 4) 1f else 1.5f
        }
        val maps = GainMap.fromCameraMap(map, cols, rows, w, h, DngColour.RGGB)
        assertEquals(4, maps.size)
        val mosaic = FloatArray(w * h) { 1f }
        GainMap.applyTo(maps, mosaic, w, h)
        assertEquals(2.2f, mosaic[0], 1e-5f) // red at the top-left corner
        assertEquals(2f, mosaic[1], 0.03f) // green on the red row, one photosite in
        assertEquals(1.8f, mosaic[(h - 1) * w + w - 1], 1e-5f) // blue at the bottom-right corner
    }

    @Test
    fun hotPixelsAreRemovedAndTextureIsNot() {
        val w = 40
        val h = 30
        val rnd = Random(1)
        val mosaic = FloatArray(w * h) { 0.1f + rnd.nextFloat() * 0.01f }
        val stripe = FloatArray(w * h) { i -> if ((i % w) in 18..21) 0.6f else 0.1f }
        mosaic[15 * w + 20] = 0.9f
        mosaic[8 * w + 9] = 0.7f
        val nz = RawDenoise(4e-4, 1e-6)
        assertEquals(2, nz.removeHotPixels(mosaic, w, h))
        assertTrue(mosaic[15 * w + 20] < 0.12f && mosaic[8 * w + 9] < 0.12f)
        // A bright line four photosites wide is detail, not a hot pixel.
        assertEquals(0, nz.removeHotPixels(stripe, w, h))
    }

    @Test
    fun noiseModelIsMeasuredFromTheGreens() {
        val w = 400
        val h = 300
        val rnd = java.util.Random(4)
        val s = 2e-3
        val o = 1e-5
        val mosaic = FloatArray(w * h) { i ->
            val level = 0.02f + 0.5f * (i % w) / w
            (level + rnd.nextGaussian() * sqrt(s * level + o)).toFloat()
        }
        val nz = RawDenoise.of(mosaic, w, h, DngColour.RGGB, null)
        val expected = sqrt(s * 0.2 + o).toFloat()
        assertEquals(expected, nz.sigma(0.2f), expected * 0.15f)
    }

    @Test
    fun textureDoesNotReadAsNoiseWhenTheCameraKnowsItsNoise() {
        // Fine texture on one green of each pair (hair, leaves) plus real noise from the profile.
        val w = 400
        val h = 300
        val rnd = java.util.Random(5)
        val s = 1e-3
        val o = 1e-5
        val mosaic = FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val level = 0.03f + 0.4f * x / w
            val texture = if (x % 2 == 1 && y % 2 == 0) 0.08f * kotlin.math.sin(x * 1.7f + y * 0.9f) else 0f
            (level + texture + rnd.nextGaussian() * sqrt(s * level + o)).toFloat()
        }
        val profile = doubleArrayOf(s, o, s, o, s, o)
        val blind = RawDenoise.of(mosaic, w, h, DngColour.RGGB, null)
        val capped = RawDenoise.of(mosaic, w, h, DngColour.RGGB, profile)
        val truth = sqrt(s * 0.2 + o).toFloat()
        assertTrue("texture should inflate the blind reading", blind.sigma(0.2f) > truth * 1.5f)
        assertTrue("capped ${capped.sigma(0.2f)} vs $truth", capped.sigma(0.2f) <= truth * sqrt(1.2f) * 1.02f)
        // Eight frames' worth of light: the ceiling falls with them.
        val merged = RawDenoise.of(mosaic, w, h, DngColour.RGGB, profile, effectiveFrames = 8.0)
        assertTrue(merged.sigma(0.2f) <= truth * sqrt(1.2f / 8f) * 1.02f)
        // A smooth scene that matches the profile reads the same with or without it.
        val smooth = FloatArray(w * h) { i -> val level = 0.03f + 0.4f * (i % w) / w; (level + rnd.nextGaussian() * sqrt(s * level + o)).toFloat() }
        val a = RawDenoise.of(smooth, w, h, DngColour.RGGB, null).sigma(0.2f)
        val b = RawDenoise.of(smooth, w, h, DngColour.RGGB, profile).sigma(0.2f)
        assertEquals(a, b, a * 0.05f)
    }

    /** A balanced mosaic of grey with heavy colour noise and a red square, RGGB. */
    private fun noisy(w: Int, h: Int, sigma: Float): FloatArray {
        val rnd = java.util.Random(9)
        return FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val c = DngColour.RGGB[(y and 1) * 2 + (x and 1)]
            val red = x in 40..71 && y in 40..71
            val v = if (red) (if (c == 0) 0.3f else 0.06f) else 0.1f
            (v + rnd.nextGaussian() * sigma).toFloat()
        }
    }

    private fun develop(mosaic: FloatArray, w: Int, h: Int, nz: RawDenoise?): Array<FloatArray> {
        val neutral = doubleArrayOf(1.0, 1.0, 1.0)
        val chroma = nz?.chroma(mosaic, w, h, DngColour.RGGB, neutral)
        val px = FloatArray(3)
        return Array(w * h) { i ->
            RawDevelop.demosaicPixel(mosaic, w, h, DngColour.RGGB, i % w, i / w, px)
            if (chroma != null) nz.chromaAt(chroma, i % w, i / w, px)
            px.copyOf()
        }
    }

    private fun chromaSpread(img: Array<FloatArray>, w: Int, x0: Int, x1: Int, y0: Int, y1: Int): Double {
        var sum = 0.0
        var n = 0
        for (y in y0 until y1) for (x in x0 until x1) {
            val p = img[y * w + x]
            sum += (p[0] - p[1]).let { it * it } + (p[2] - p[1]).let { it * it }
            n++
        }
        return sqrt(sum / n)
    }

    @Test
    fun chromaNoiseDropsWhileAColouredSquareKeepsItsColour() {
        val w = 128
        val h = 128
        val sigma = 0.02f
        val mosaic = noisy(w, h, sigma)
        val nz = RawDenoise((sigma * sigma / 0.1f).toDouble() * 0.5, (sigma * sigma).toDouble() * 0.5)
        val before = develop(mosaic, w, h, null)
        val after = develop(mosaic, w, h, nz)
        val grey0 = chromaSpread(before, w, 4, 32, 4, 32)
        val grey1 = chromaSpread(after, w, 4, 32, 4, 32)
        assertTrue("grey chroma noise $grey0 -> $grey1", grey1 < grey0 * 0.35)
        // Inside the red square red stays well above green, as before.
        fun redness(img: Array<FloatArray>): Double {
            var s = 0.0
            for (y in 48 until 64) for (x in 48 until 64) s += img[y * w + x][0] - img[y * w + x][1]
            return s / 256.0
        }
        assertEquals(redness(before), redness(after), 0.03)
        // Brightness is kept: same mean green-weighted level on the grey.
        fun lum(img: Array<FloatArray>) = (4 until 32).sumOf { y -> (4 until 32).sumOf { x -> img[y * w + x].let { (it[0] + 2 * it[1] + it[2]) / 4.0 } } } / (28.0 * 28.0)
        assertEquals(lum(before), lum(after), 1e-3)
    }

    @Test
    fun darkNoiseIsNotLiftedOrTintedByClampingAtBlack() {
        // Pure black with noise: the developed average stays near black and neutral.
        val w = 64
        val h = 64
        val rnd = java.util.Random(2)
        val mosaic = FloatArray(w * h) { (rnd.nextGaussian() * 0.01).toFloat() }
        val img = develop(mosaic, w, h, RawDenoise(1e-3, 1e-4))
        val mean = FloatArray(3)
        img.forEach { p -> for (c in 0 until 3) mean[c] += p[c] / (w * h) }
        assertTrue("mean ${mean.toList()}", mean.all { abs(it) < 0.002f })
    }

    @Test
    fun deadPhotositesAreFilledToo() {
        val w = 40
        val h = 30
        val rnd = Random(2)
        val mosaic = FloatArray(w * h) { 0.2f + rnd.nextFloat() * 0.01f }
        mosaic[12 * w + 14] = 0.0f
        val nz = RawDenoise(4e-4, 1e-6)
        assertEquals(1, nz.removeHotPixels(mosaic, w, h))
        assertTrue(mosaic[12 * w + 14] > 0.19f)
    }

    @Test
    fun photositeSmoothingCutsNightGrainKeepsEdgesAndLeavesCleanPhotosAlone() {
        val w = 64
        val h = 64
        val rnd = java.util.Random(3)
        // A night-level step: 0.02 on the left, 0.08 on the right, with heavy noise.
        val nz = RawDenoise(4e-3, 4e-6)
        val clean = FloatArray(w * h) { i -> if (i % w < 32) 0.02f else 0.08f }
        val noisy = FloatArray(w * h) { i -> clean[i] + nz.sigma(clean[i]) * rnd.nextGaussian().toFloat() }
        val before = noisy.copyOf()
        val cfa = intArrayOf(0, 1, 1, 2)
        assertTrue(nz.smoothPhotosites(noisy, w, h, cfa))
        fun spread(a: FloatArray, x0: Int, x1: Int): Double {
            val v = (8 until 56).flatMap { y -> (x0 until x1).map { x -> (a[y * w + x] - clean[y * w + x]).toDouble() } }
            return sqrt(v.sumOf { it * it } / v.size)
        }
        assertTrue("noise on the dark side", spread(noisy, 4, 26) < 0.7 * spread(before, 4, 26))
        // The edge stays: the columns either side of it keep their levels on average.
        val left = (8 until 56).sumOf { y -> noisy[y * w + 30].toDouble() } / 48
        val right = (8 until 56).sumOf { y -> noisy[y * w + 33].toDouble() } / 48
        assertTrue("edge kept: $left vs $right", right - left > 0.045)
        // A clean daylight photo is left exactly as it was.
        val day = RawDenoise(2e-5, 1e-8)
        val bright = FloatArray(w * h) { 0.4f + rnd.nextFloat() * 0.01f }
        val copy = bright.copyOf()
        assertTrue(!day.smoothPhotosites(bright, w, h, cfa))
        assertTrue(bright.contentEquals(copy))
    }
}
