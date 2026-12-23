package com.presetcam.domain.upscale

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.log10
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class StreamingJpegWriterTest {
    /** The desktop JDK's JPEG decoder, reached by reflection because android.jar hides javax.imageio at compile time. */
    private class Decoded(val width: Int, val height: Int, val argb: IntArray)

    private fun decode(bytes: ByteArray): Decoded? {
        val io = try {
            Class.forName("javax.imageio.ImageIO")
        } catch (e: ClassNotFoundException) {
            return null
        }
        val img = io.getMethod("read", InputStream::class.java).invoke(null, ByteArrayInputStream(bytes)) ?: return null
        val c = img.javaClass
        val w = c.getMethod("getWidth").invoke(img) as Int
        val h = c.getMethod("getHeight").invoke(img) as Int
        val px = IntArray(w * h)
        c.getMethod(
            "getRGB", Int::class.java, Int::class.java, Int::class.java, Int::class.java,
            IntArray::class.java, Int::class.java, Int::class.java,
        ).invoke(img, 0, 0, w, h, px, 0, w)
        return Decoded(w, h, px)
    }

    private fun hasDecoder(): Boolean = runCatching { Class.forName("javax.imageio.ImageIO") }.isSuccess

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
        assumeTrue(hasDecoder())
        val decoded = decode(encode(px, w, h, 7))!!
        assertEquals(w, decoded.width)
        assertEquals(h, decoded.height)
        val back = decoded.argb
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
        if (hasDecoder()) assertTrue(decode(out) != null)
    }
}
