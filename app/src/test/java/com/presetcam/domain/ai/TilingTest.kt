package com.presetcam.domain.ai

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TilingTest {
    private fun noise(w: Int, h: Int, seed: Int = 1): RgbImage {
        val r = Random(seed)
        return RgbImage(
            Plane(w, h, FloatArray(w * h) { r.nextFloat() }),
            Plane(w, h, FloatArray(w * h) { r.nextFloat() }),
            Plane(w, h, FloatArray(w * h) { r.nextFloat() }),
        )
    }

    /** A local operator with a known receptive radius, standing in for a convolutional model. */
    private class BlurModel(private val radius: Int, override val scale: Int = 1) : TileModel {
        override fun run(input: RgbImage): RgbImage = apply(input, radius, scale)

        companion object {
            fun apply(input: RgbImage, radius: Int, scale: Int): RgbImage {
                val blurred = input.channels.map { Raster.boxBlur(it, radius) }
                if (scale == 1) return RgbImage(blurred[0], blurred[1], blurred[2])
                val w = input.width * scale
                val h = input.height * scale
                val up = blurred.map { p -> Plane(w, h, FloatArray(w * h) { i -> p[(i % w) / scale, (i / w) / scale] }) }
                return RgbImage(up[0], up[1], up[2])
            }
        }
    }

    @Test
    fun coresCoverEveryPixelExactlyOnceAndStayInsideTheirWindows() {
        listOf(Triple(500, 333, 64 to 8), Triple(64, 64, 64 to 8), Triple(40, 90, 64 to 4), Triple(1000, 7, 128 to 16)).forEach { (w, h, tp) ->
            val (tile, pad) = tp
            val plan = TilePlan.of(w, h, tile, pad)
            val hits = IntArray(w * h)
            plan.tiles.forEach { t ->
                assertTrue(t.coreX >= t.x && t.coreX + t.coreWidth <= t.x + tile)
                assertTrue(t.coreY >= t.y && t.coreY + t.coreHeight <= t.y + tile)
                if (w >= tile) assertTrue(t.x >= 0 && t.x + tile <= w)
                if (h >= tile) assertTrue(t.y >= 0 && t.y + tile <= h)
                for (y in t.coreY until t.coreY + t.coreHeight) for (x in t.coreX until t.coreX + t.coreWidth) hits[y * w + x]++
            }
            assertTrue("$w×$h", hits.all { it == 1 })
        }
    }

    @Test
    fun tiledResultMatchesTheWholeImageAtOnce() {
        listOf(1, 2).forEach { scale ->
            val image = noise(301, 187)
            val model = BlurModel(radius = 3, scale = scale)
            val whole = BlurModel.apply(image, 3, scale)
            val sink = ImageSink(RgbImage.blank(image.width * scale, image.height * scale))
            val report = TiledRunner.run(ImageSource(image), sink, model, TilePlan.of(image.width, image.height, 64, 4))
            for (c in 0 until 3) {
                val worst = whole.channels[c].values.indices.maxOf { abs(whole.channels[c].values[it] - sink.image.channels[c].values[it]) }
                assertTrue("scale $scale channel $c differs by $worst", worst < 1e-5f)
            }
            assertTrue(report.blocks > 0)
        }
    }

    @Test
    fun tooLittlePaddingShowsSeams() {
        val image = noise(200, 200)
        val whole = BlurModel.apply(image, 6, 1)
        val sink = ImageSink(RgbImage.blank(200, 200))
        TiledRunner.run(ImageSource(image), sink, BlurModel(6), TilePlan.of(200, 200, 64, 2))
        val worst = whole.r.values.indices.maxOf { abs(whole.r.values[it] - sink.image.r.values[it]) }
        assertTrue("padding below the receptive radius must be detectable", worst > 1e-3f)
    }

    @Test
    fun zeroWeightKeepsThePhotoAndHalfWeightMixes() {
        val image = noise(150, 120)
        val model = BlurModel(2)
        val keep = ImageSink(RgbImage.blank(150, 120))
        TiledRunner.run(ImageSource(image), keep, model, TilePlan.of(150, 120, 64, 4), BlendWeight.constant(0f))
        assertEquals(0f, image.g.values.indices.maxOf { abs(image.g.values[it] - keep.image.g.values[it]) }, 1e-6f)

        val half = ImageSink(RgbImage.blank(150, 120))
        TiledRunner.run(ImageSource(image), half, model, TilePlan.of(150, 120, 64, 4), BlendWeight.constant(0.5f))
        val full = BlurModel.apply(image, 2, 1)
        val i = 75 * 150 + 60
        assertEquals((image.g.values[i] + full.g.values[i]) / 2f, half.image.g.values[i], 1e-5f)
    }

    @Test
    fun fidelityPassesRealDetailAndCatchesDriftAndInventedShapes() {
        val smooth = RgbImage.blank(256, 256).also { img -> img.channels.forEach { it.values.fill(0.5f) } }
        val detail = object : TileModel {
            override val scale = 2
            override fun run(input: RgbImage): RgbImage {
                val out = BlurModel.apply(input, 0, 2)
                // Fine checkerboard: new texture that averages out within each block.
                out.channels.forEach { p -> for (i in p.values.indices) p.values[i] += if (((i % p.width) + (i / p.width)) % 2 == 0) 0.05f else -0.05f }
                return out
            }
        }
        assertTrue(run(smooth, detail).passed)

        val warmer = object : TileModel {
            override val scale = 1
            override fun run(input: RgbImage): RgbImage = BlurModel.apply(input, 0, 1).also { o -> o.r.values.indices.forEach { o.r.values[it] += 0.03f } }
        }
        val shifted = run(smooth, warmer)
        assertFalse(shifted.passed)
        assertTrue(shifted.colourShift[0] > 0.02f)

        val invents = object : TileModel {
            override val scale = 1
            override fun run(input: RgbImage): RgbImage = BlurModel.apply(input, 0, 1).also { o ->
                for (y in 20 until 40) for (x in 20 until 40) o.channels.forEach { it.values[y * o.width + x] = 0.95f }
            }
        }
        val invented = run(smooth, invents)
        assertFalse(invented.passed)
        assertTrue(invented.worstBlock > FidelityReport.MAX_WORST)
    }

    private fun run(image: RgbImage, model: TileModel): FidelityReport =
        TiledRunner.run(ImageSource(image), ImageSink(RgbImage.blank(image.width * model.scale, image.height * model.scale)), model, TilePlan.of(image.width, image.height, 128, 16))
}
