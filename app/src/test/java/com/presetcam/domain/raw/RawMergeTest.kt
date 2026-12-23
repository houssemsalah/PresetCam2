package com.presetcam.domain.raw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlin.random.Random

class RawMergeTest {
    private val width = 320
    private val height = 240
    private val black = 64
    private val white = 1023

    /** A smooth, non-repeating scene in raw units above black, different per Bayer position. */
    private fun scene(x: Int, y: Int): Double {
        val base = 180.0 + 120.0 * kotlin.math.sin(x * 0.037 + y * 0.011) * kotlin.math.cos(y * 0.029 - x * 0.007)
        val edge = if ((x / 40 + y / 34) % 3 == 0) 160.0 else 0.0
        val cfa = if (x % 2 == 0 && y % 2 == 0) 0.8 else if (x % 2 == 1 && y % 2 == 1) 0.6 else 1.0
        return (base + edge) * cfa
    }

    private fun frame(seed: Int, shiftX: Int = 0, shiftY: Int = 0, patch: Boolean = false): ShortArray {
        val rnd = Random(seed)
        return ShortArray(width * height) { i ->
            val x = i % width
            val y = i / width
            var v = scene(x + shiftX, y + shiftY)
            if (patch && x in 100 until 140 && y in 80 until 120) v += 300.0
            val noisy = black + v + rnd.nextGaussian() * 12.0
            noisy.toInt().coerceIn(0, white).toShort()
        }
    }

    private fun Random.nextGaussian(): Double {
        val u = nextDouble(1e-12, 1.0)
        val w = nextDouble()
        return sqrt(-2 * kotlin.math.ln(u)) * kotlin.math.cos(2 * Math.PI * w)
    }

    private fun truth(): DoubleArray = DoubleArray(width * height) { black + scene(it % width, it / width) }

    /** Minimal DngCreator-like file: IFD0 holds a 16-bit uncompressed CFA image in one strip. */
    private fun dng(pixels: ShortArray, rationalBlack: Boolean = true, noise: DoubleArray? = null, blackFraction: Pair<Int, Int> = black to 1): ByteArray {
        val entries = mutableListOf<IntArray>() // tag, type, count, value-or-offset
        val extra = ByteArrayOutputStream()
        val headerSize = 8
        val tags = if (noise != null) 12 else 11
        val ifdSize = 2 + tags * 12 + 4
        val extraStart = headerSize + ifdSize
        fun le32(v: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
        val blackOffset = extraStart + extra.size()
        if (rationalBlack) repeat(4) { extra.write(le32(blackFraction.first)); extra.write(le32(blackFraction.second)) }
        val noiseOffset = extraStart + extra.size()
        noise?.forEach { extra.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(it).array()) }
        val pixelOffset = extraStart + extra.size()
        entries += intArrayOf(254, 4, 1, 0)
        entries += intArrayOf(256, 4, 1, width)
        entries += intArrayOf(257, 4, 1, height)
        entries += intArrayOf(258, 3, 1, 16)
        entries += intArrayOf(259, 3, 1, 1)
        entries += intArrayOf(262, 3, 1, 32803)
        entries += intArrayOf(273, 4, 1, pixelOffset)
        entries += intArrayOf(277, 3, 1, 1)
        entries += intArrayOf(279, 4, 1, width * height * 2)
        entries += if (rationalBlack) intArrayOf(50714, 5, 4, blackOffset) else intArrayOf(50714, 3, 1, black)
        entries += intArrayOf(50717, 4, 1, white)
        if (noise != null) entries += intArrayOf(51041, 12, noise.size, noiseOffset)
        val buf = ByteBuffer.allocate(pixelOffset + width * height * 2).order(ByteOrder.LITTLE_ENDIAN)
        buf.put('I'.code.toByte()).put('I'.code.toByte()).putShort(42).putInt(headerSize)
        buf.putShort(tags.toShort())
        for (e in entries) {
            buf.putShort(e[0].toShort()).putShort(e[1].toShort()).putInt(e[2])
            if (e[1] == 3 && e[2] == 1) buf.putShort(e[3].toShort()).putShort(0) else buf.putInt(e[3])
        }
        buf.putInt(0)
        buf.put(extra.toByteArray())
        for (p in pixels) buf.putShort(p)
        return buf.array()
    }

    private fun rmse(pixels: ShortArray, scale: Int, margin: Int = 16): Double {
        val t = truth()
        var sum = 0.0
        var n = 0
        for (y in margin until height - margin) for (x in margin until width - margin) {
            val i = y * width + x
            val d = (pixels[i].toInt() and 0xFFFF) / scale.toDouble() - t[i]
            sum += d * d
            n++
        }
        return sqrt(sum / n)
    }

    @Test
    fun readsTheCameraNoiseModelAndUsesItAsAFloor() {
        // 12 raw units of read noise over a 959-unit span, no shot noise.
        val o = (12.0 / (white - black)) * (12.0 / (white - black))
        val profile = doubleArrayOf(0.0, o, 0.0, o, 0.0, o)
        val parsed = RawDng.parse(dng(frame(1), noise = profile))
        assertNotNull(parsed)
        assertEquals(6, parsed!!.noiseProfile!!.size)
        assertEquals(o, parsed.noiseProfile!![1], 1e-12)
        assertNull(RawDng.parse(dng(frame(1)))!!.noiseProfile)
        // A difference of two quad sums: sqrt(2 * 4) * 12.
        val floor = RawMerge.modelNoise(profile, black.toFloat(), white.toFloat(), white * 4f)
        floor.forEach { assertEquals(sqrt(8.0) * 12.0, it.toDouble(), 0.01) }
        // The merge still cuts noise with the model present.
        val ref = dng(frame(1), noise = profile)
        val result = RawMerge.merge(ref, (2..6).map { s -> { dng(frame(s), noise = profile) } })
        assertNotNull(result)
        val merged = RawDng.parse(result!!.bytes)!!
        assertTrue(rmse(merged.pixels(), result.scale) < rmse(frame(1), 1) * 0.7)
    }

    @Test
    fun readsAndRewritesPixels() {
        val pixels = frame(1)
        val parsed = RawDng.parse(dng(pixels))
        assertNotNull(parsed)
        parsed!!
        assertEquals(width, parsed.width)
        assertEquals(black.toFloat(), parsed.black, 0.01f)
        assertEquals(white, parsed.whiteLevel)
        assertTrue(parsed.pixels().contentEquals(pixels))
        val copy = RawDng.parse(parsed.withPixels(ShortArray(width * height) { 7 }))!!
        assertTrue(copy.pixels().all { it.toInt() == 7 })
    }

    @Test
    fun rejectsWhatIsNotARawImage() {
        assertNull(RawDng.parse(ByteArray(64)))
        assertNull(RawMerge.merge(ByteArray(64), emptyList()))
    }

    @Test
    fun mergeCutsNoiseAndKeepsLevels() {
        val ref = frame(1)
        val others = (2..6).map { seed -> { dng(frame(seed)) } }
        val result = RawMerge.merge(dng(ref), others)!!
        val merged = RawDng.parse(result.bytes)!!
        assertEquals(6, result.frames)
        assertEquals(4, result.scale)
        assertEquals(white * 4, merged.whiteLevel)
        assertEquals(black * 4f, merged.black, 0.01f)
        val before = rmse(ref, 1)
        val after = rmse(merged.pixels(), 4)
        // Six frames: noise should drop well below 1/sqrt(2) of a single frame.
        assertTrue("before $before after $after", after < before * 0.6)
    }

    @Test
    fun alignsAHandheldShift() {
        val ref = frame(1)
        val others = listOf(4 to 6, -6 to 2, 2 to -4).mapIndexed { n, (dx, dy) -> { dng(frame(10 + n, dx, dy)) } }
        val result = RawMerge.merge(dng(ref), others)!!
        val after = rmse(RawDng.parse(result.bytes)!!.pixels(), result.scale, margin = 24)
        val before = rmse(ref, 1, margin = 24)
        assertTrue("before $before after $after weight ${result.meanWeight}", after < before * 0.7)
        assertTrue("weight ${result.meanWeight}", result.meanWeight > 0.7f)
    }

    @Test
    fun movingThingDoesNotGhost() {
        val ref = frame(1)
        val others = listOf({ dng(frame(2, patch = true)) }, { dng(frame(3)) })
        val result = RawMerge.merge(dng(ref), others)!!
        val merged = RawDng.parse(result.bytes)!!.pixels()
        val t = truth()
        // Inside the patch the merge must stay near the reference scene, not drift toward +300.
        var worst = 0.0
        for (y in 84 until 116) for (x in 104 until 136) {
            val i = y * width + x
            worst = maxOf(worst, (merged[i].toInt() and 0xFFFF) / result.scale.toDouble() - t[i])
        }
        assertTrue("ghost $worst", worst < 60.0)
    }

    @Test
    fun hugeBlackFractionScalesWithoutOverflow() {
        // Stored as 4294967295 / 82138896 (about 52.29): times 4 the numerator passes 32 bits, and
        // before the fix the black level came out wrong and the whole photo turned purple.
        val bytes = dng(frame(1), blackFraction = -1 to 82138896)
        val parsed = RawDng.parse(bytes)!!
        assertEquals(4294967295.0 / 82138896.0, parsed.black.toDouble(), 0.01)
        val scaled = RawDng.parse(parsed.withPixels(parsed.pixels(), scale = 4))!!
        assertEquals(4294967295.0 / 82138896.0 * 4, scaled.black.toDouble(), 0.01)
    }

    @Test
    fun integerBlackLevelAlsoScales() {
        val result = RawMerge.merge(dng(frame(1), rationalBlack = false), listOf { dng(frame(2), rationalBlack = false) })!!
        val merged = RawDng.parse(result.bytes)!!
        assertEquals(black * result.scale.toFloat(), merged.black, 0.01f)
    }

    @Test
    fun skipsFramesOfAnotherSize() {
        val result = RawMerge.merge(dng(frame(1)), listOf({ null }, { ByteArray(10) }))
        assertNull(result)
    }
}
