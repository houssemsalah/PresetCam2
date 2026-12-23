package com.presetcam.domain.upscale

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.log10
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingJpegWriterTest {
    private fun photo(w: Int, h: Int): IntArray = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val r = (128 + 100 * kotlin.math.sin(x / 9.0) * kotlin.math.cos(y / 13.0)).toInt().coerceIn(0, 255)
        val g = (x * 255 / w).coerceIn(0, 255)
        val b = (y * 255 / h).coerceIn(0, 255)
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun encode(px: IntArray, w: Int, h: Int, rowsPerCall: Int): ByteArray {
        val bytes = ByteArrayOutputStream()
        StreamingJpegWriter(bytes, w, h, 95).use { jpeg ->
            var y = 0
            while (y < h) {
                val n = minOf(rowsPerCall, h - y)
                jpeg.writeRows(px, y * w, n)
                y += n
            }
            jpeg.finish()
        }
        return bytes.toByteArray()
    }

    private fun psnr(a: IntArray, b: IntArray): Double {
        var se = 0.0
        for (i in a.indices) for (s in intArrayOf(16, 8, 0)) {
            val d = ((a[i] shr s) and 0xFF) - ((b[i] shr s) and 0xFF)
            se += d * d
        }
        val mse = se / (a.size * 3)
        return 10 * log10(255.0 * 255.0 / mse)
    }

    @Test
    fun decodesAsAStandardJpegCloseToTheSource() {
        // Sizes that are not multiples of 16, to cover the padded edges.
        val w = 203
        val h = 117
        val px = photo(w, h)
        val decoded = ImageIO.read(ByteArrayInputStream(encode(px, w, h, 7)))
        assertEquals(w, decoded.width)
        assertEquals(h, decoded.height)
        val back = decoded.getRGB(0, 0, w, h, null, 0, w)
        val q = psnr(px, back)
        assertTrue("PSNR $q", q > 36.0)
    }

    @Test
    fun rowsCanArriveInAnyGrouping() {
        val w = 64
        val h = 40
        val px = photo(w, h)
        assertTrue(encode(px, w, h, 1).contentEquals(encode(px, w, h, 40)))
    }

    @Test
    fun extraSegmentsGoRightAfterTheStartMarker() {
        val app1 = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0, 6, 'T'.code.toByte(), 'e'.code.toByte(), 's'.code.toByte(), 't'.code.toByte())
        val bytes = ByteArrayOutputStream()
        StreamingJpegWriter(bytes, 16, 16, 90, app1).use { j ->
            j.writeRows(IntArray(256) { 0xFF808080.toInt() }, 0, 16)
            j.finish()
        }
        val out = bytes.toByteArray()
        assertEquals(0xE1, out[3].toInt() and 0xFF)
        assertTrue(ImageIO.read(ByteArrayInputStream(out)) != null)
    }
}
