package com.presetcam.domain.stack

import com.presetcam.domain.image.MemoryBudget
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * R1: the finishing of a merge streams in strips and the merges plan their memory before they start.
 * The streamed finishing must give exactly what the whole-plane version gave.
 */
class StackMemoryTest {
    private fun planes(width: Int, height: Int, seed: Int): Triple<FloatArray, FloatArray, FloatArray> {
        val random = Random(seed)
        val n = width * height
        // A scene with smooth gradients, edges and noise, so every filter has something to do.
        fun value(i: Int, k: Float): Float {
            val x = i % width
            val y = i / width
            val base = 0.15f + 0.6f * x / width * (if ((x / 37 + y / 23) % 2 == 0) 1f else 0.35f) + 0.1f * y / height
            return (base * k + (random.nextFloat() - 0.5f) * 0.04f).coerceIn(0f, 1f)
        }
        return Triple(FloatArray(n) { value(it, 1f) }, FloatArray(n) { value(it, 0.9f) }, FloatArray(n) { value(it, 0.8f) })
    }

    @Test
    fun streamedFinishingEqualsTheWholePlaneFinishing() {
        // Heights below, at and above one strip, and not multiples of it.
        for ((w, h) in listOf(97 to 41, 120 to 256, 130 to 530, 64 to 777)) {
            for (tone in listOf(StackTone.smart(), StackTone.night(8), StackTone(0.3f, 0f), StackTone.NONE)) {
                val (r, g, b) = planes(w, h, w * 31 + h)
                val expected = WholePlaneTone.apply(w, h, r.copyOf(), g.copyOf(), b.copyOf(), tone)
                val actual = StackTone.apply(w, h, r.copyOf(), g.copyOf(), b.copyOf(), tone).pixels
                // Running-sum blurs restarted at each strip round differently in the last float bit,
                // which can move a channel by one 8-bit step in rare pixels; nothing more.
                var differing = 0
                for (i in expected.indices) {
                    val d = maxChannelDifference(expected[i], actual[i])
                    assertTrue("${w}x$h $tone pixel $i differs by $d", d <= 1)
                    if (d > 0) differing++
                }
                assertTrue("${w}x$h $tone: $differing pixels differ", differing <= expected.size / 1000)
            }
        }
    }

    private fun maxChannelDifference(a: Int, b: Int): Int = maxOf(
        kotlin.math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)),
        kotlin.math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)),
        kotlin.math.abs((a and 0xFF) - (b and 0xFF)),
    )

    @Test
    fun guidedCoefficientsGiveTheUpsampledFilterExactly() {
        val random = Random(9)
        val plane = Plane(211, 157, FloatArray(211 * 157) { random.nextFloat() })
        for (factor in listOf(1, 2, 4)) {
            val small = Raster.downsample(plane, factor)
            val c = Raster.guidedCoefficients(small, 12, 0.02f, factor, plane.width, plane.height)
            val reference = WholePlaneTone.guidedFilter(plane, 12, 0.02f, factor)
            for (y in 0 until plane.height) for (x in 0 until plane.width) {
                val i = y * plane.width + x
                assertEquals("factor $factor at $x,$y", reference.values[i], c.at(x, y, plane.values[i]), 0f)
            }
        }
    }

    @Test
    fun downsampleOfAndNoiseSigmaOfMatchThePlaneVersions() {
        val random = Random(3)
        val plane = Plane(83, 61, FloatArray(83 * 61) { random.nextFloat() })
        assertArrayEquals(Raster.downsample(plane, 4).values, Raster.downsampleOf(83, 61, 4) { plane.values[it] }.values, 0f)
        assertEquals(FrameStats.noiseSigma(plane), FrameStats.noiseSigmaOf(83, 61) { plane.values[it] }, 0f)
    }

    @Test
    fun budgetFor12MpOnA512MbHeap() {
        val mb = 1024L * 1024
        val w = 4080
        val h = 3060
        // One plane is 47.6 MB. Fresh app, 40 MB used: a full-size Smart merge with read-ahead (8 planes) fits.
        val roomy = MemoryBudget.plan(w, h, MemoryBudget.Heap(512 * mb, 40 * mb)) { StackPipeline.peakPlanes(it) }
        assertEquals(1, roomy.scale)
        assertTrue(roomy.prefetch)
        // 120 MB used (camera, viewfinder): full size, but no second frame in memory (the R1 OOM in prepare()).
        val busy = MemoryBudget.plan(w, h, MemoryBudget.Heap(512 * mb, 120 * mb)) { StackPipeline.peakPlanes(it) }
        assertEquals(1, busy.scale)
        assertFalse(busy.prefetch)
        // 300 MB used: full size cannot fit, half size does.
        val tight = MemoryBudget.plan(w, h, MemoryBudget.Heap(512 * mb, 300 * mb)) { StackPipeline.peakPlanes(it) }
        assertEquals(2, tight.scale)
        assertTrue(tight.reduced)
        // The finishing alone (4 planes, 200 MB) fits where the old one (8 planes, 400 MB) did not.
        val heap = MemoryBudget.Heap(512 * mb, 150 * mb)
        assertTrue(MemoryBudget.fits(MemoryBudget.bytes(w, h, StackTone.PEAK_PLANES.toDouble()), heap))
        assertFalse(MemoryBudget.fits(MemoryBudget.bytes(w, h, 8.0), heap))
    }

    @Test
    fun budgetScaleForAndPlanBytes() {
        val mb = 1024L * 1024
        assertEquals(1, MemoryBudget.scaleFor(1000, 1000, 2.0, MemoryBudget.Heap(100 * mb, 0)))
        assertEquals(2, MemoryBudget.scaleFor(4000, 3000, 4.0, MemoryBudget.Heap(150 * mb, 0)))
        assertEquals(null, MemoryBudget.scaleFor(40000, 30000, 4.0, MemoryBudget.Heap(60 * mb, 0)))
        assertEquals(4000L * 3000 * 4 * 3 / 2, MemoryBudget.bytes(4000, 3000, 1.5))
    }

    @Test
    fun timeStackResultReleasesItsSumsAndCanBeCalledOnce() {
        val frame = ArgbFrame(16, 12, IntArray(16 * 12) { -0x1000000 or 0x404040 })
        val stack = TimeStack(frame, TimeStack.Blend.MEAN, align = false)
        stack.result()
        assertThrows(IllegalStateException::class.java) { stack.result() }
        assertThrows(IllegalStateException::class.java) { stack.add(frame) }
    }

    @Test
    fun prefetchIsSkippedWhenThePolicySaysNo() = kotlinx.coroutines.runBlocking {
        val frames = List(4) { k -> ArgbFrame(128, 96, IntArray(128 * 96) { i -> -0x1000000 or ((((i % 128) + (i / 128) + k) % 200) * 0x010101) }) }
        var concurrent = 0
        var maxConcurrent = 0
        val lock = Any()
        val out = StackPipeline.stack(MultiFrame.SMART, frames.size, 0, threads = 1, canPrefetch = { false }) { index ->
            synchronized(lock) { concurrent++; maxConcurrent = max(maxConcurrent, concurrent) }
            Thread.sleep(5)
            synchronized(lock) { concurrent-- }
            frames[index]
        }
        assertEquals(4, out.framesMerged)
        assertEquals(1, maxConcurrent)
    }

    /** The finishing exactly as it was before it streamed: whole planes for luma, output and filters. */
    private object WholePlaneTone {
        fun apply(width: Int, height: Int, r: FloatArray, g: FloatArray, b: FloatArray, tone: StackTone): IntArray {
            val n = width * height
            if (tone.shadowLift > 0f || tone.sharpen > 0f) {
                val luma = Plane(width, height, FloatArray(n) { 0.299f * r[it] + 0.587f * g[it] + 0.114f * b[it] })
                val out = luma.values.copyOf()
                if (tone.sharpen > 0f) sharpen(luma, out, tone.sharpen)
                if (tone.shadowLift > 0f) liftShadows(luma, out, tone.shadowLift)
                for (i in 0 until n) {
                    val y = luma.values[i]
                    val ratio = if (y > 1e-4f) out[i] / y else 1f
                    val add = if (y > 1e-4f) 0f else out[i] - y
                    r[i] = r[i] * ratio + add
                    g[i] = g[i] * ratio + add
                    b[i] = b[i] * ratio + add
                }
            }
            return IntArray(n) { i ->
                val rr = (r[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
                val gg = (g[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
                val bb = (b[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
                -0x1000000 or (rr shl 16) or (gg shl 8) or bb
            }
        }

        private fun sharpen(luma: Plane, out: FloatArray, amount: Float) {
            val core = FrameStats.noiseSigma(luma)
            val fine = Raster.boxBlur(luma, 1).values
            val medium = Raster.boxBlur(luma, 3).values
            val low = Raster.minFilter(luma, 1).values
            val high = Raster.maxFilter(luma, 1).values
            val s = luma.values
            for (i in out.indices) {
                val boost = coring(s[i] - fine[i], core) + 0.5f * coring(fine[i] - medium[i], core * 0.5f)
                out[i] = (out[i] + amount * boost).coerceIn(low[i] - 2f / 255f, high[i] + 2f / 255f)
            }
        }

        private fun liftShadows(luma: Plane, out: FloatArray, lift: Float) {
            val radius = max(4, min(luma.width, luma.height) / 24)
            val base = guidedFilter(luma, radius, 0.02f, 4)
            for (i in out.indices) {
                val shade = 1f - base.values[i].coerceIn(0f, 1f)
                val before = out[i]
                var lifted = before * (1f + lift * shade * shade)
                if (lifted > 0.9f) {
                    val t = (lifted - 0.9f) / (1f - 0.9f)
                    lifted = max(before, 0.9f + (1f - 0.9f) * (1f - exp(-t)))
                }
                out[i] = lifted
            }
        }

        /** The guided filter with its coefficients upsampled to full-resolution planes, as before. */
        fun guidedFilter(input: Plane, radius: Int, eps: Float, factor: Int): Plane {
            val small = Raster.downsample(input, factor)
            val r = max(1, radius / max(1, factor))
            val mean = Raster.boxBlur(small, r)
            val meanSq = Raster.boxBlur(Plane(small.width, small.height, FloatArray(small.size) { small.values[it] * small.values[it] }), r)
            val a = FloatArray(small.size)
            val b = FloatArray(small.size)
            for (i in 0 until small.size) {
                val m = mean.values[i]
                val variance = max(0f, meanSq.values[i] - m * m)
                val ai = variance / (variance + eps)
                a[i] = ai
                b[i] = m - ai * m
            }
            val meanA = Raster.upsample(Raster.boxBlur(Plane(small.width, small.height, a), r), input.width, input.height)
            val meanB = Raster.upsample(Raster.boxBlur(Plane(small.width, small.height, b), r), input.width, input.height)
            return Plane(input.width, input.height, FloatArray(input.size) { meanA.values[it] * input.values[it] + meanB.values[it] })
        }

        private fun coring(d: Float, threshold: Float): Float = when {
            d > threshold -> d - threshold
            d < -threshold -> d + threshold
            else -> 0f
        }
    }
}
