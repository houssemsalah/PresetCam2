package com.presetcam.domain.upscale

import com.presetcam.domain.ai.BlendWeight
import com.presetcam.domain.ai.PixelSink
import com.presetcam.domain.ai.PixelSource
import com.presetcam.domain.ai.TileModel
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class SeamBlendRunnerTest {
    /** A photo in memory; reads past the edge repeat the edge pixel. */
    private class ArraySource(val image: RgbImage) : PixelSource {
        override val width = image.width
        override val height = image.height

        override fun read(x: Int, y: Int, into: RgbImage) {
            for (j in 0 until into.height) {
                val sy = (y + j).coerceIn(0, height - 1)
                for (i in 0 until into.width) {
                    val sx = (x + i).coerceIn(0, width - 1)
                    for (c in 0 until 3) into.channels[c].values[j * into.width + i] = image.channels[c].values[sy * width + sx]
                }
            }
        }
    }

    /** Collects the output and counts how often each pixel was written. */
    private class ArraySink(val width: Int, val height: Int) : PixelSink {
        val image = RgbImage.blank(width, height)
        val writes = IntArray(width * height)
        var lastY = 0
        var inOrder = true

        override fun write(x: Int, y: Int, from: RgbImage, fromX: Int, fromY: Int, width: Int, height: Int) {
            if (y < lastY) inOrder = false
            lastY = y
            for (j in 0 until height) {
                for (i in 0 until width) {
                    val o = (y + j) * this.width + x + i
                    writes[o]++
                    for (c in 0 until 3) image.channels[c].values[o] = from.channels[c].values[(fromY + j) * from.width + fromX + i]
                }
            }
        }
    }

    private class Identity : TileModel {
        override val scale = 1

        override fun run(input: RgbImage): RgbImage {
            val out = RgbImage.blank(input.width, input.height)
            for (c in 0 until 3) input.channels[c].values.copyInto(out.channels[c].values)
            return out
        }
    }

    private class Nearest(override val scale: Int) : TileModel {
        override fun run(input: RgbImage): RgbImage {
            val out = RgbImage.blank(input.width * scale, input.height * scale)
            for (c in 0 until 3) {
                for (y in 0 until out.height) {
                    for (x in 0 until out.width) {
                        out.channels[c].values[y * out.width + x] = input.channels[c].values[(y / scale) * input.width + x / scale]
                    }
                }
            }
            return out
        }
    }

    /** Shifts the brightness of each window by a different amount, as global attention does. */
    private class DriftingWindows : TileModel {
        override val scale = 1
        private var calls = 0

        override fun run(input: RgbImage): RgbImage {
            val shift = if (calls++ % 2 == 0) 0.04f else -0.04f
            val out = Identity().run(input)
            for (c in 0 until 3) for (i in out.channels[c].values.indices) out.channels[c].values[i] += shift
            return out
        }
    }

    private fun photo(width: Int, height: Int): RgbImage {
        val img = RgbImage.blank(width, height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val i = y * width + x
                img.r.values[i] = 0.5f + 0.4f * sin(x * 0.07f + y * 0.03f)
                img.g.values[i] = (x % 37) / 37f
                img.b.values[i] = (y % 23) / 23f
            }
        }
        return img
    }

    private fun flat(width: Int, height: Int, value: Float): RgbImage =
        RgbImage.blank(width, height).also { img -> img.channels.forEach { it.values.fill(value) } }

    private fun run(image: RgbImage, model: TileModel, tile: Int = 64, pad: Int = 8, overlap: Int = 8, weight: BlendWeight = BlendWeight.constant(1f)): ArraySink {
        val sink = ArraySink(image.width * model.scale, image.height * model.scale)
        SeamBlendRunner.run(ArraySource(image), sink, model, BlendTilePlan(image.width, image.height, tile, pad, overlap), weight)
        return sink
    }

    @Test
    fun anIdentityModelGivesBackThePhotoExactly() {
        val image = photo(300, 210)
        val sink = run(image, Identity())
        for (c in 0 until 3) {
            image.channels[c].values.forEachIndexed { i, v -> assertEquals(v, sink.image.channels[c].values[i], 1e-5f) }
        }
    }

    @Test
    fun everyOutputPixelIsWrittenOnceAndInReadingOrder() {
        for (scale in listOf(1, 2)) {
            val model = if (scale == 1) Identity() else Nearest(2)
            val sink = run(photo(301, 199), model)
            assertTrue(sink.writes.all { it == 1 })
            assertTrue(sink.inOrder)
        }
    }

    @Test
    fun anEnlargingModelIsStitchedWithoutSeams() {
        val image = photo(200, 150)
        for (scale in listOf(2, 4)) {
            val sink = run(image, Nearest(scale), tile = 48, pad = 4, overlap = 6)
            val expected = Nearest(scale).run(image)
            for (c in 0 until 3) {
                expected.channels[c].values.forEachIndexed { i, v -> assertEquals("×$scale", v, sink.image.channels[c].values[i], 1e-5f) }
            }
        }
    }

    @Test
    fun windowsThatDisagreeAreCrossFadedInsteadOfLeavingAHardLine() {
        val sink = run(flat(400, 300, 0.5f), DriftingWindows(), overlap = 12)
        var worstStep = 0f
        val v = sink.image.r.values
        for (y in 0 until 300) for (x in 1 until 400) worstStep = maxOf(worstStep, abs(v[y * 400 + x] - v[y * 400 + x - 1]))
        for (y in 1 until 300) for (x in 0 until 400) worstStep = maxOf(worstStep, abs(v[y * 400 + x] - v[(y - 1) * 400 + x]))
        // Butting the windows together would jump by 0.08 at each seam.
        assertTrue("step $worstStep", worstStep < 0.012f)
    }

    @Test
    fun zeroStrengthKeepsThePhotoAndHalfStrengthMixes() {
        val image = photo(150, 130)
        val untouched = run(image, DriftingWindows(), weight = BlendWeight.constant(0f))
        image.r.values.forEachIndexed { i, v -> assertEquals(v, untouched.image.r.values[i], 1e-5f) }
        val brighter = object : TileModel {
            override val scale = 1

            override fun run(input: RgbImage): RgbImage = Identity().run(input).also { out -> out.channels.forEach { p -> for (i in p.values.indices) p.values[i] = 1f } }
        }
        val half = run(flat(150, 130, 0.2f), brighter, weight = BlendWeight.constant(0.5f))
        half.image.g.values.forEach { assertEquals(0.6f, it, 1e-5f) }
    }

    @Test
    fun zeroStrengthEnlargementIsTheSmoothlyEnlargedPhoto() {
        val sink = run(flat(120, 90, 0.3f), Nearest(2), weight = BlendWeight.constant(0f))
        sink.image.b.values.forEach { assertEquals(0.3f, it, 1e-5f) }
    }

    @Test
    fun aPhotoSmallerThanOneWindowRunsAsOneWindow() {
        val image = photo(40, 30)
        val sink = run(image, Identity())
        image.g.values.forEachIndexed { i, v -> assertEquals(v, sink.image.g.values[i], 1e-5f) }
        assertTrue(sink.writes.all { it == 1 })
    }

    @Test
    fun resultsAreClampedToTheValidRange() {
        val sink = run(flat(100, 100, 0.99f), DriftingWindows())
        sink.image.channels.forEach { p -> p.values.forEach { assertTrue(it in 0f..1f) } }
    }

    @Test
    fun reportsProgressAndFidelity() {
        val image = photo(260, 200)
        val plan = BlendTilePlan(260, 200, 64, 8, 8)
        val seen = mutableListOf<Int>()
        val report = SeamBlendRunner.run(ArraySource(image), ArraySink(260, 200), Identity(), plan, progress = { done, total ->
            assertEquals(plan.tiles, total)
            seen += done
        })
        assertEquals((1..plan.tiles).toList(), seen)
        assertTrue(report.summary, report.passed)
        assertTrue(report.blocks > 0)
    }

    @Test
    fun stopsWhenCancelled() {
        var reads = 0
        try {
            SeamBlendRunner.run(ArraySource(photo(300, 300)), ArraySink(300, 300), Identity(), BlendTilePlan(300, 300, 64, 8, 8),
                progress = { done, _ -> reads = done }, cancelled = { reads >= 3 })
            fail("Expected CancelledUpscale")
        } catch (_: CancelledUpscale) {
            assertEquals(3, reads)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesAModelThatReturnsTheWrongSize() {
        val wrong = object : TileModel {
            override val scale = 2

            override fun run(input: RgbImage): RgbImage = RgbImage.blank(input.width, input.height)
        }
        run(photo(100, 100), wrong)
    }

    @Test
    fun scratchMemoryStaysSmallForA64MegapixelResult() {
        val bytes = SeamBlendRunner.workingBytes(width = 4000, tile = 256, overlap = 32, scale = 2)
        assertTrue("$bytes bytes", bytes < 24L * 1024 * 1024)
        assertTrue(SeamBlendRunner.workingBytes(8000, 256, 32, 1) > SeamBlendRunner.workingBytes(4000, 256, 32, 1))
    }

    /** A model that smooths everything flat, like a denoiser that went too far. */
    private class Flatten : TileModel {
        override val scale = 1

        override fun run(input: RgbImage): RgbImage {
            val out = RgbImage.blank(input.width, input.height)
            for (c in 0 until 3) {
                val mean = input.channels[c].values.average().toFloat()
                out.channels[c].values.fill(mean)
            }
            return out
        }
    }

    @Test
    fun realTextureLaysThePhotosFineGrainBackOverASmoothResult() {
        val image = RgbImage.blank(128, 96)
        for (i in 0 until 128 * 96) {
            val v = 0.5f + if ((i % 128 + i / 128) % 2 == 0) 0.04f else -0.04f
            for (c in 0 until 3) image.channels[c].values[i] = v
        }
        fun spread(t: Float): Float {
            val out = SeamBlendRunnerTest.ArraySinkAccess.run(image, Flatten(), t)
            val v = out.channels[1].values
            val m = v.average().toFloat()
            return v.map { abs(it - m) }.average().toFloat()
        }
        val none = spread(0f)
        val some = spread(1f)
        assertTrue("flat without texture: $none", none < 0.005f)
        assertTrue("grain comes back: $some", some > 0.015f)
        // Clipped and scaled below the photo's own grain, so noise doesn't return in full.
        assertTrue("not all of it: $some", some < 0.04f)
    }

    private object ArraySinkAccess {
        fun run(image: RgbImage, model: TileModel, texture: Float): RgbImage {
            val sink = ArraySink(image.width, image.height)
            SeamBlendRunner.run(ArraySource(image), sink, model, BlendTilePlan(image.width, image.height, 64, 8, 8), texture = texture)
            return sink.image
        }
    }
}
