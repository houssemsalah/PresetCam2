package com.presetcam.domain.raw

import com.presetcam.domain.image.MemoryBudget
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.stack.StackPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Ledger IQ4: Tripod night (RAW) saved its JPEG at 1530 × 2040 (3.1 MP) next to a 12.5 MP DNG.
 * Phone run 20261225_202200 (S25 Ultra, 16 RAW+JPEG frames of 4080 × 3060): "NIGHT memory plan:
 * 4080x3060 at 1/2 ... free 317 MB". The JPEG now comes from the merged DNG at full size.
 */
class RawNightRenderTest {
    /** The phone's heap at that shot: 512 MB large heap, 317 MB free. */
    private val phoneHeap = MemoryBudget.Heap(max = 512L * MB, used = (512L - 317L) * MB)

    @Test
    fun theOldJpegStackPlanAtThePhonesHeapWasHalfSize() {
        // What the JPEG frames' merge picks with that heap: half size, the 3.1 MP photo of IQ4.
        val plan = MemoryBudget.plan(4080, 3060, phoneHeap, planes = StackPipeline::peakPlanes)
        assertEquals(2, plan.scale)
        assertEquals(4080 / 2 * (3060 / 2), 2040 * 1530)
    }

    @Test
    fun developingTheMergedRawFitsAtFullSizeInThatHeap() {
        // 12.5 MP: the sensor's full RAW output (4080 × 3060 on the S25 Ultra main sensor).
        val need = RawNightRender.developBytes(4080, 3060)
        assertTrue("needs ${MemoryBudget.mb(need)} MB", MemoryBudget.fits(need, phoneHeap))
        // ...with room to spare for the camera, also on a tighter heap (250 MB free).
        val tighter = MemoryBudget.Heap(max = 512L * MB, used = (512L - 250L) * MB)
        assertTrue(MemoryBudget.fits(need, tighter))
        // While the JPEG stack does not fit at full size even with 317 MB.
        assertFalse(MemoryBudget.fits(MemoryBudget.bytes(4080, 3060, StackPipeline.peakPlanes(false)), phoneHeap))
    }

    @Test
    fun onlyAMergedNightStackIsDevelopedFromItsRaw() {
        assertTrue(RawNightRender.fromMergedRaw(MultiFrame.NIGHT, merged = true))
        // A RAW merge that failed or did not run: the JPEG frames are merged instead.
        assertFalse(RawNightRender.fromMergedRaw(MultiFrame.NIGHT, merged = false))
        // Smart (short burst, fits) and the time stacks keep their JPEG merge.
        for (mode in listOf(MultiFrame.SMART, MultiFrame.LONG_EXPOSURE, MultiFrame.LIGHT_TRAILS, MultiFrame.ASTRO, MultiFrame.OFF)) {
            assertFalse(mode.name, RawNightRender.fromMergedRaw(mode, merged = true))
        }
    }

    @Test
    fun aNightBurstMergedAndDevelopedIsFullSizeUprightAndCleaner() {
        // Portrait shot (EXIF orientation 6), dim scene, 8 noisy frames: the real path of the engine
        // (RawMerge.merge, then RawDevelop.develop with the merge's effective frames).
        val frames = (0 until 8).map { dng(frame(seed = it)) }
        val merge = checkNotNull(RawMerge.merge(frames[0], frames.drop(1).map { bytes -> { bytes } }))
        val parsed = checkNotNull(RawDng.parse(merge.bytes))
        assertEquals(W, parsed.width)
        assertEquals(H, parsed.height)
        val settings = RawDevelop.Settings(effectiveFrames = merge.effectiveFrames, denoise = false, sharpen = 0f, clarity = 0f, localTone = false)
        val developed = checkNotNull(RawDevelop.develop(parsed, settings))
        // Every photosite of the sensor becomes a pixel: no binned or downscaled output.
        assertEquals(H, developed.width)
        assertEquals(W, developed.height)
        val single = RawDevelop.develop(RawDng.parse(frames[0])!!, settings.copy(effectiveFrames = 1.0))!!
        val noiseMerged = flatNoise(developed)
        val noiseSingle = flatNoise(single)
        assertTrue("merged $noiseMerged vs one frame $noiseSingle", noiseMerged < noiseSingle * 0.6)
    }

    /** Spread of the green channel on the flat patch, against its local mean (scene detail removed). */
    private fun flatNoise(r: RawDevelop.Result): Double {
        var sum = 0.0
        var n = 0
        for (y in 20 until 60) for (x in 20 until 60) {
            val g = (r.argb[y * r.width + x] shr 8) and 0xFF
            var local = 0.0
            for (dy in -2..2) for (dx in -2..2) local += (r.argb[(y + dy) * r.width + x + dx] shr 8) and 0xFF
            val d = g - local / 25.0
            sum += d * d
            n++
        }
        return sqrt(sum / n)
    }

    private fun frame(seed: Int): ShortArray {
        val rnd = Random(seed)
        return ShortArray(W * H) { i ->
            val x = i % W
            val y = i / W
            // A flat patch at the top left of the upright photo (right columns before rotation), a soft gradient elsewhere.
            val flat = x >= W - 80 && y < 80
            val base = if (flat) 90.0 else 60.0 + 50.0 * kotlin.math.sin(x * 0.05) * kotlin.math.cos(y * 0.04)
            val cfa = if (x % 2 == 0 && y % 2 == 0) 0.55 else if (x % 2 == 1 && y % 2 == 1) 0.7 else 1.0
            (BLACK + base * cfa + rnd.gaussian() * 9.0).toInt().coerceIn(0, WHITE).toShort()
        }
    }

    private fun Random.gaussian(): Double {
        val u = nextDouble(1e-12, 1.0)
        return sqrt(-2 * kotlin.math.ln(u)) * kotlin.math.cos(2 * Math.PI * nextDouble())
    }

    /** A DngCreator-like file: one 16-bit RGGB CFA strip in IFD0, EXIF orientation 6, a noise profile. */
    private fun dng(pixels: ShortArray): ByteArray {
        class Tag(val id: Int, val type: Int, val count: Int, val data: ByteArray)
        fun le(n: Int) = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN)
        fun rationals(vs: DoubleArray) = le(8 * vs.size).apply { vs.forEach { putInt((it * 10000).toInt()).putInt(10000) } }.array()
        val raw = le(W * H * 2).apply { pixels.forEach { putShort(it) } }.array()
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val noise = doubleArrayOf(1.2e-4, 8e-5, 1.2e-4, 8e-5, 1.2e-4, 8e-5)
        val tags = listOf(
            Tag(254, 4, 1, le(4).putInt(0).array()),
            Tag(256, 4, 1, le(4).putInt(W).array()),
            Tag(257, 4, 1, le(4).putInt(H).array()),
            Tag(258, 3, 1, le(4).putShort(16).array()),
            Tag(259, 3, 1, le(4).putShort(1).array()),
            Tag(262, 3, 1, le(4).putShort(32803.toShort()).array()),
            Tag(273, 4, 1, ByteArray(4)),
            Tag(274, 3, 1, le(4).putShort(6).array()),
            Tag(277, 3, 1, le(4).putShort(1).array()),
            Tag(279, 4, 1, le(4).putInt(raw.size).array()),
            Tag(33421, 3, 2, le(4).putShort(2).putShort(2).array()),
            Tag(33422, 1, 4, byteArrayOf(0, 1, 1, 2)),
            Tag(50714, 3, 1, le(4).putShort(BLACK.toShort()).array()),
            Tag(50717, 3, 1, le(4).putShort(WHITE.toShort()).array()),
            Tag(50721, 10, 9, rationals(identity)),
            Tag(50728, 5, 3, rationals(doubleArrayOf(0.55, 1.0, 0.7))),
            Tag(50778, 3, 1, le(4).putShort(21).array()),
            Tag(51041, 12, 6, le(48).apply { noise.forEach { putDouble(it) } }.array()),
        )
        val ifdSize = 2 + tags.size * 12 + 4
        val extra = ByteArrayOutputStream()
        val offsets = IntArray(tags.size)
        tags.forEachIndexed { i, t -> if (t.data.size > 4) { offsets[i] = 8 + ifdSize + extra.size(); extra.write(t.data) } }
        val pixelOffset = 8 + ifdSize + extra.size()
        val buf = le(pixelOffset + raw.size)
        buf.put('I'.code.toByte()).put('I'.code.toByte()).putShort(42).putInt(8).putShort(tags.size.toShort())
        tags.forEachIndexed { i, t ->
            buf.putShort(t.id.toShort()).putShort(t.type.toShort()).putInt(t.count)
            when {
                t.id == 273 -> buf.putInt(pixelOffset)
                t.data.size > 4 -> buf.putInt(offsets[i])
                else -> buf.put(t.data.copyOf(4))
            }
        }
        buf.putInt(0)
        buf.put(extra.toByteArray())
        buf.put(raw)
        return buf.array()
    }

    private companion object {
        const val MB = 1024L * 1024L
        const val W = 256
        const val H = 192
        const val BLACK = 64
        const val WHITE = 1023
    }
}
