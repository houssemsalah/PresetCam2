package com.presetcam.domain.upscale

import com.presetcam.domain.ai.PixelSink
import com.presetcam.domain.retouch.RgbImage

/**
 * Collects the blocks an upscale writes and hands finished rows, top to bottom, to a
 * [StreamingJpegWriter], so a result larger than Android can hold as one bitmap goes straight
 * to a file. Only the rows of the band being written are kept in memory.
 *
 * The runner writes every output pixel exactly once, in reading order of block rows, so a row
 * is complete when all [width] of its pixels have arrived.
 */
class JpegRowSink(private val writer: StreamingJpegWriter, val width: Int, val height: Int) : PixelSink {
    private class Row(val pixels: IntArray, var filled: Int)

    private val rows = HashMap<Int, Row>()
    private var next = 0

    val complete: Boolean get() = next == height

    override fun write(x: Int, y: Int, from: RgbImage, fromX: Int, fromY: Int, width: Int, height: Int) {
        val w = minOf(width, this.width - x)
        val h = minOf(height, this.height - y)
        if (w <= 0 || h <= 0) return
        for (j in 0 until h) {
            val ry = y + j
            if (ry < next) continue
            val row = rows.getOrPut(ry) { Row(IntArray(this.width), 0) }
            val base = (fromY + j) * from.width + fromX
            for (i in 0 until w) {
                val s = base + i
                row.pixels[x + i] = argb(from.r.values[s], from.g.values[s], from.b.values[s])
            }
            row.filled += w
        }
        flush()
    }

    private fun flush() {
        while (true) {
            val row = rows[next] ?: return
            if (row.filled < width) return
            writer.writeRows(row.pixels, 0, 1)
            rows.remove(next)
            next++
        }
    }

    private fun argb(r: Float, g: Float, b: Float): Int {
        val rr = (r * 255f + 0.5f).toInt().coerceIn(0, 255)
        val gg = (g * 255f + 0.5f).toInt().coerceIn(0, 255)
        val bb = (b * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
    }
}

/** The JPEG header segments to carry over into a streamed file. */
object JpegSegments {
    /** The APPn segments (EXIF, XMP, JFIF) right after the start marker of [jpeg], as one byte run. */
    fun leadingApp(jpeg: ByteArray): ByteArray {
        if (jpeg.size < 4 || u8(jpeg, 0) != 0xFF || u8(jpeg, 1) != 0xD8) return ByteArray(0)
        var pos = 2
        while (pos + 4 <= jpeg.size && u8(jpeg, pos) == 0xFF) {
            val marker = u8(jpeg, pos + 1)
            if (marker !in 0xE0..0xEF) break
            val len = (u8(jpeg, pos + 2) shl 8) or u8(jpeg, pos + 3)
            if (len < 2 || pos + 2 + len > jpeg.size) break
            pos += 2 + len
        }
        return jpeg.copyOfRange(2, pos)
    }

    private fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF
}
