package com.presetcam.domain.upscale

import com.presetcam.domain.ai.PixelSource
import com.presetcam.domain.ai.TileModel
import com.presetcam.domain.retouch.RgbImage
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JpegRowSinkTest {
    private class Source(val image: RgbImage) : PixelSource {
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

    private class Nearest(override val scale: Int) : TileModel {
        override fun run(input: RgbImage): RgbImage {
            val out = RgbImage.blank(input.width * scale, input.height * scale)
            for (c in 0 until 3) for (y in 0 until out.height) for (x in 0 until out.width) {
                out.channels[c].values[y * out.width + x] = input.channels[c].values[(y / scale) * input.width + x / scale]
            }
            return out
        }
    }

    /** Flat colour bands, so a nearest 2x upscale has exact values to compare. */
    private fun bands(w: Int, h: Int): RgbImage {
        val img = RgbImage.blank(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            img.channels[0].values[i] = ((x / 10) % 4) * 80 / 255f
            img.channels[1].values[i] = ((y / 7) % 3) * 100 / 255f
            img.channels[2].values[i] = 0.5f
        }
        return img
    }

    @Test
    fun aStreamedUpscaleMatchesCollectingTheWholeResultFirst() {
        val src = bands(150, 97)
        val s = 2
        val outW = src.width * s
        val outH = src.height * s
        val streamed = ByteArrayOutputStream()
        StreamingJpegWriter(streamed, outW, outH, 92).use { jpeg ->
            val sink = JpegRowSink(jpeg, outW, outH)
            SeamBlendRunner.run(Source(src), sink, Nearest(s), BlendTilePlan(src.width, src.height, 48, 6, 8))
            assertTrue(sink.complete)
            jpeg.finish()
        }
        // The same run collected in memory, then written in one go.
        val px = IntArray(outW * outH)
        val collect = com.presetcam.domain.ai.PixelSink { x, y, from, fromX, fromY, w, h ->
            for (j in 0 until h) for (i in 0 until w) {
                val k = (fromY + j) * from.width + fromX + i
                val r = (from.r.values[k] * 255f + 0.5f).toInt().coerceIn(0, 255)
                val g = (from.g.values[k] * 255f + 0.5f).toInt().coerceIn(0, 255)
                val b = (from.b.values[k] * 255f + 0.5f).toInt().coerceIn(0, 255)
                px[(y + j) * outW + x + i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        SeamBlendRunner.run(Source(src), collect, Nearest(s), BlendTilePlan(src.width, src.height, 48, 6, 8))
        val whole = ByteArrayOutputStream()
        StreamingJpegWriter(whole, outW, outH, 92).use { it.writeRows(px, 0, outH); it.finish() }
        assertArrayEquals(whole.toByteArray(), streamed.toByteArray())
    }

    @Test
    fun keepsOnlyTheApplicationSegmentsOfAHeader() {
        val jpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(),
            0xFF.toByte(), 0xE1.toByte(), 0, 4, 1, 2,
            0xFF.toByte(), 0xE0.toByte(), 0, 3, 9,
            0xFF.toByte(), 0xDB.toByte(), 0, 3, 7,
        )
        val app = JpegSegments.leadingApp(jpeg)
        assertEquals(11, app.size)
        assertEquals(0xE1, app[1].toInt() and 0xFF)
        assertEquals(0, JpegSegments.leadingApp(byteArrayOf(1, 2, 3, 4)).size)
    }
}
