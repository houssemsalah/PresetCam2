package com.presetcam.domain.upscale

import java.io.BufferedOutputStream
import java.io.OutputStream

/**
 * A baseline JPEG encoder that takes the photo a few rows at a time, so a result too large for
 * Android to hold as one bitmap (past about 536 MP) can still be written, strip by strip.
 *
 * Standard JPEG: 8-bit YCbCr, chroma at half size each way (4:2:0, as cameras save), the quality
 * tables of the JPEG standard (Annex K) scaled like libjpeg, and the standard Huffman tables. Only
 * 16 rows are held at a time, so memory is 64 bytes per pixel of width.
 *
 * @param segments APPn segments (EXIF, XMP) written straight after the start marker. When empty,
 *   a plain JFIF header is written instead.
 */
class StreamingJpegWriter(
    output: OutputStream,
    val width: Int,
    val height: Int,
    quality: Int = 95,
    segments: ByteArray = ByteArray(0),
) : AutoCloseable {
    private val out = BufferedOutputStream(output, 1 shl 16)
    private val rows = IntArray(width * MCU)
    private var buffered = 0
    private var written = 0
    private var finished = false
    private val yTable = FloatArray(64)
    private val cTable = FloatArray(64)
    private var bitBuffer = 0
    private var bitCount = 0
    private var dcY = 0
    private var dcCb = 0
    private var dcCr = 0
    private val block = FloatArray(64)
    private val quantised = IntArray(64)
    private val yPlane = FloatArray(MCU * MCU)
    private val cbPlane = FloatArray(64)
    private val crPlane = FloatArray(64)

    init {
        require(width in 1..MAX_SIDE && height in 1..MAX_SIDE) { "A JPEG must be 1 to $MAX_SIDE pixels on a side, not ${width}×$height" }
        val q = quality.coerceIn(1, 100)
        val scale = if (q < 50) 5000 / q else 200 - 2 * q
        val yq = IntArray(64)
        val cq = IntArray(64)
        for (i in 0 until 64) {
            yq[ZIGZAG[i]] = ((LUMA_Q[i] * scale + 50) / 100).coerceIn(1, 255)
            cq[ZIGZAG[i]] = ((CHROMA_Q[i] * scale + 50) / 100).coerceIn(1, 255)
        }
        var k = 0
        for (row in 0 until 8) for (col in 0 until 8) {
            yTable[k] = 1f / (yq[ZIGZAG[k]] * AAN[row] * AAN[col] * 8f)
            cTable[k] = 1f / (cq[ZIGZAG[k]] * AAN[row] * AAN[col] * 8f)
            k++
        }
        writeHeaders(yq, cq, segments)
    }

    /** Adds [count] rows of ARGB pixels, [width] each, from [pixels] starting at [offset]. */
    fun writeRows(pixels: IntArray, offset: Int = 0, count: Int = 1) {
        check(!finished) { "The JPEG is already finished" }
        require(written + buffered + count <= height) { "More rows than the image's height of $height" }
        for (r in 0 until count) {
            System.arraycopy(pixels, offset + r * width, rows, buffered * width, width)
            buffered++
            if (buffered == MCU) flushStrip()
        }
    }

    /** Rows taken so far. */
    val rowsWritten: Int get() = written + buffered

    /** Writes the last strip and the end marker. Every row must have been given. */
    fun finish() {
        if (finished) return
        check(written + buffered == height) { "Only ${written + buffered} of $height rows were written" }
        if (buffered > 0) flushStrip()
        // Pad the last byte with ones, as the standard asks.
        if (bitCount > 0) writeBits(0x7F, 7)
        out.write(0xFF)
        out.write(0xD9)
        out.flush()
        finished = true
    }

    override fun close() {
        out.close()
    }

    private fun flushStrip() {
        val valid = buffered
        // Past the bottom edge, repeat the last row so the padding adds no false edge.
        for (r in valid until MCU) System.arraycopy(rows, (valid - 1) * width, rows, r * width, width)
        var x = 0
        while (x < width) {
            loadMcu(x)
            for (by in 0 until 2) for (bx in 0 until 2) {
                for (j in 0 until 8) for (i in 0 until 8) block[j * 8 + i] = yPlane[(by * 8 + j) * MCU + bx * 8 + i]
                dcY = encodeBlock(yTable, dcY, DC_LUMA, AC_LUMA)
            }
            System.arraycopy(cbPlane, 0, block, 0, 64)
            dcCb = encodeBlock(cTable, dcCb, DC_CHROMA, AC_CHROMA)
            System.arraycopy(crPlane, 0, block, 0, 64)
            dcCr = encodeBlock(cTable, dcCr, DC_CHROMA, AC_CHROMA)
            x += MCU
        }
        written += valid
        buffered = 0
    }

    /** One 16×16 area at column [x0]: full-size Y and 2×2-averaged Cb and Cr, all centred on 0. */
    private fun loadMcu(x0: Int) {
        cbPlane.fill(0f)
        crPlane.fill(0f)
        for (j in 0 until MCU) {
            val rowStart = j * width
            for (i in 0 until MCU) {
                val p = rows[rowStart + minOf(x0 + i, width - 1)]
                val r = (p shr 16 and 0xFF).toFloat()
                val g = (p shr 8 and 0xFF).toFloat()
                val b = (p and 0xFF).toFloat()
                yPlane[j * MCU + i] = 0.299f * r + 0.587f * g + 0.114f * b - 128f
                val c = (j shr 1) * 8 + (i shr 1)
                cbPlane[c] += 0.25f * (-0.168736f * r - 0.331264f * g + 0.5f * b)
                crPlane[c] += 0.25f * (0.5f * r - 0.418688f * g - 0.081312f * b)
            }
        }
    }

    /** DCT, quantise and Huffman-code [block]; returns the new DC predictor. */
    private fun encodeBlock(table: FloatArray, previousDc: Int, dc: HuffmanTable, ac: HuffmanTable): Int {
        forwardDct(block)
        for (i in 0 until 64) {
            val v = block[i] * table[i]
            quantised[ZIGZAG[i]] = if (v > 0f) (v + 0.5f).toInt() else (v - 0.5f).toInt()
        }
        val dcValue = quantised[0]
        val diff = dcValue - previousDc
        if (diff == 0) {
            writeCode(dc, 0)
        } else {
            val size = bitSize(diff)
            writeCode(dc, size)
            writeBits(valueBits(diff, size), size)
        }
        var last = 63
        while (last > 0 && quantised[last] == 0) last--
        var zeros = 0
        var i = 1
        while (i <= last) {
            val v = quantised[i]
            if (v == 0) {
                zeros++
            } else {
                while (zeros >= 16) {
                    writeCode(ac, 0xF0)
                    zeros -= 16
                }
                val size = bitSize(v)
                writeCode(ac, (zeros shl 4) or size)
                writeBits(valueBits(v, size), size)
                zeros = 0
            }
            i++
        }
        if (last < 63) writeCode(ac, 0x00)
        return dcValue
    }

    private fun writeCode(table: HuffmanTable, symbol: Int) = writeBits(table.codes[symbol], table.lengths[symbol])

    private fun writeBits(value: Int, count: Int) {
        if (count == 0) return
        bitBuffer = (bitBuffer shl count) or (value and ((1 shl count) - 1))
        bitCount += count
        while (bitCount >= 8) {
            val byte = (bitBuffer shr (bitCount - 8)) and 0xFF
            out.write(byte)
            if (byte == 0xFF) out.write(0)
            bitCount -= 8
        }
        bitBuffer = bitBuffer and ((1 shl bitCount) - 1)
    }

    private fun writeHeaders(yq: IntArray, cq: IntArray, segments: ByteArray) {
        out.write(0xFF)
        out.write(0xD8)
        if (segments.isEmpty()) {
            out.write(byteArrayOf(0xFF.toByte(), 0xE0.toByte(), 0, 16, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0, 1, 1, 0, 0, 1, 0, 1, 0, 0))
        } else {
            out.write(segments)
        }
        // Quantisation tables, in zigzag order (yq and cq are already indexed by zigzag position).
        marker(0xDB, 2 + 2 * 65)
        out.write(0)
        for (i in 0 until 64) out.write(yq[i])
        out.write(1)
        for (i in 0 until 64) out.write(cq[i])
        // Frame: 8-bit, three components, Y sampled 2×2, Cb and Cr 1×1.
        marker(0xC0, 17)
        out.write(8)
        short(height)
        short(width)
        out.write(3)
        out.write(byteArrayOf(1, 0x22, 0, 2, 0x11, 1, 3, 0x11, 1))
        // Huffman tables.
        val tables = listOf(0x00 to DC_LUMA, 0x10 to AC_LUMA, 0x01 to DC_CHROMA, 0x11 to AC_CHROMA)
        marker(0xC4, 2 + tables.sumOf { 17 + it.second.values.size })
        for ((id, t) in tables) {
            out.write(id)
            t.counts.forEach { out.write(it) }
            t.values.forEach { out.write(it) }
        }
        marker(0xDA, 12)
        out.write(byteArrayOf(3, 1, 0x00, 2, 0x11, 3, 0x11, 0, 63, 0))
    }

    private fun marker(code: Int, length: Int) {
        out.write(0xFF)
        out.write(code)
        short(length)
    }

    private fun short(v: Int) {
        out.write(v shr 8 and 0xFF)
        out.write(v and 0xFF)
    }

    /** One Huffman table as the standard lists it (counts per code length, then symbols). */
    internal class HuffmanTable(val counts: IntArray, val values: IntArray) {
        val codes = IntArray(256)
        val lengths = IntArray(256)

        init {
            var code = 0
            var k = 0
            for (len in 1..16) {
                repeat(counts[len - 1]) {
                    codes[values[k]] = code
                    lengths[values[k]] = len
                    code++
                    k++
                }
                code = code shl 1
            }
        }
    }

    companion object {
        const val MAX_SIDE: Int = 65_535
        private const val MCU = 16

        private fun bitSize(v: Int): Int {
            var a = if (v < 0) -v else v
            var n = 0
            while (a > 0) {
                n++
                a = a shr 1
            }
            return n
        }

        private fun valueBits(v: Int, size: Int): Int = if (v >= 0) v else v + (1 shl size) - 1

        /** Float AAN forward DCT (as libjpeg's jfdctflt), in place; output is scaled by 8·AAN factors. */
        internal fun forwardDct(d: FloatArray) {
            for (pass in 0 until 2) {
                for (k in 0 until 8) {
                    val step = if (pass == 0) 1 else 8
                    val base = if (pass == 0) k * 8 else k
                    val i0 = base
                    val i1 = base + step
                    val i2 = base + 2 * step
                    val i3 = base + 3 * step
                    val i4 = base + 4 * step
                    val i5 = base + 5 * step
                    val i6 = base + 6 * step
                    val i7 = base + 7 * step
                    val tmp0 = d[i0] + d[i7]
                    val tmp7 = d[i0] - d[i7]
                    val tmp1 = d[i1] + d[i6]
                    val tmp6 = d[i1] - d[i6]
                    val tmp2 = d[i2] + d[i5]
                    val tmp5 = d[i2] - d[i5]
                    val tmp3 = d[i3] + d[i4]
                    val tmp4 = d[i3] - d[i4]
                    var tmp10 = tmp0 + tmp3
                    val tmp13 = tmp0 - tmp3
                    var tmp11 = tmp1 + tmp2
                    var tmp12 = tmp1 - tmp2
                    d[i0] = tmp10 + tmp11
                    d[i4] = tmp10 - tmp11
                    val z1 = (tmp12 + tmp13) * 0.707106781f
                    d[i2] = tmp13 + z1
                    d[i6] = tmp13 - z1
                    tmp10 = tmp4 + tmp5
                    tmp11 = tmp5 + tmp6
                    tmp12 = tmp6 + tmp7
                    val z5 = (tmp10 - tmp12) * 0.382683433f
                    val z2 = 0.541196100f * tmp10 + z5
                    val z4 = 1.306562965f * tmp12 + z5
                    val z3 = tmp11 * 0.707106781f
                    val z11 = tmp7 + z3
                    val z13 = tmp7 - z3
                    d[i5] = z13 + z2
                    d[i3] = z13 - z2
                    d[i1] = z11 + z4
                    d[i7] = z11 - z4
                }
            }
        }

        private val AAN = floatArrayOf(1.0f, 1.387039845f, 1.306562965f, 1.175875602f, 1.0f, 0.785694958f, 0.541196100f, 0.275899379f)

        /** ZIGZAG[natural index] = position in zigzag order. */
        internal val ZIGZAG = intArrayOf(
            0, 1, 5, 6, 14, 15, 27, 28,
            2, 4, 7, 13, 16, 26, 29, 42,
            3, 8, 12, 17, 25, 30, 41, 43,
            9, 11, 18, 24, 31, 40, 44, 53,
            10, 19, 23, 32, 39, 45, 52, 54,
            20, 22, 33, 38, 46, 51, 55, 60,
            21, 34, 37, 47, 50, 56, 59, 61,
            35, 36, 48, 49, 57, 58, 62, 63,
        )

        /** Annex K quality tables, in natural (row by row) order. */
        private val LUMA_Q = intArrayOf(
            16, 11, 10, 16, 24, 40, 51, 61,
            12, 12, 14, 19, 26, 58, 60, 55,
            14, 13, 16, 24, 40, 57, 69, 56,
            14, 17, 22, 29, 51, 87, 80, 62,
            18, 22, 37, 56, 68, 109, 103, 77,
            24, 35, 55, 64, 81, 104, 113, 92,
            49, 64, 78, 87, 103, 121, 120, 101,
            72, 92, 95, 98, 112, 100, 103, 99,
        )
        private val CHROMA_Q = intArrayOf(
            17, 18, 24, 47, 99, 99, 99, 99,
            18, 21, 26, 66, 99, 99, 99, 99,
            24, 26, 56, 99, 99, 99, 99, 99,
            47, 66, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99,
        )

        internal val DC_LUMA = HuffmanTable(
            intArrayOf(0, 1, 5, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0),
            intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
        )
        internal val DC_CHROMA = HuffmanTable(
            intArrayOf(0, 3, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0),
            intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
        )
        internal val AC_LUMA = HuffmanTable(
            intArrayOf(0, 2, 1, 3, 3, 2, 4, 3, 5, 5, 4, 4, 0, 0, 1, 0x7D),
            intArrayOf(
                0x01, 0x02, 0x03, 0x00, 0x04, 0x11, 0x05, 0x12, 0x21, 0x31, 0x41, 0x06, 0x13, 0x51, 0x61, 0x07,
                0x22, 0x71, 0x14, 0x32, 0x81, 0x91, 0xA1, 0x08, 0x23, 0x42, 0xB1, 0xC1, 0x15, 0x52, 0xD1, 0xF0,
                0x24, 0x33, 0x62, 0x72, 0x82, 0x09, 0x0A, 0x16, 0x17, 0x18, 0x19, 0x1A, 0x25, 0x26, 0x27, 0x28,
                0x29, 0x2A, 0x34, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3A, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48, 0x49,
                0x4A, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5A, 0x63, 0x64, 0x65, 0x66, 0x67, 0x68, 0x69,
                0x6A, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7A, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89,
                0x8A, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9A, 0xA2, 0xA3, 0xA4, 0xA5, 0xA6, 0xA7,
                0xA8, 0xA9, 0xAA, 0xB2, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xB8, 0xB9, 0xBA, 0xC2, 0xC3, 0xC4, 0xC5,
                0xC6, 0xC7, 0xC8, 0xC9, 0xCA, 0xD2, 0xD3, 0xD4, 0xD5, 0xD6, 0xD7, 0xD8, 0xD9, 0xDA, 0xE1, 0xE2,
                0xE3, 0xE4, 0xE5, 0xE6, 0xE7, 0xE8, 0xE9, 0xEA, 0xF1, 0xF2, 0xF3, 0xF4, 0xF5, 0xF6, 0xF7, 0xF8,
                0xF9, 0xFA,
            ),
        )
        internal val AC_CHROMA = HuffmanTable(
            intArrayOf(0, 2, 1, 2, 4, 4, 3, 4, 7, 5, 4, 4, 0, 1, 2, 0x77),
            intArrayOf(
                0x00, 0x01, 0x02, 0x03, 0x11, 0x04, 0x05, 0x21, 0x31, 0x06, 0x12, 0x41, 0x51, 0x07, 0x61, 0x71,
                0x13, 0x22, 0x32, 0x81, 0x08, 0x14, 0x42, 0x91, 0xA1, 0xB1, 0xC1, 0x09, 0x23, 0x33, 0x52, 0xF0,
                0x15, 0x62, 0x72, 0xD1, 0x0A, 0x16, 0x24, 0x34, 0xE1, 0x25, 0xF1, 0x17, 0x18, 0x19, 0x1A, 0x26,
                0x27, 0x28, 0x29, 0x2A, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3A, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48,
                0x49, 0x4A, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5A, 0x63, 0x64, 0x65, 0x66, 0x67, 0x68,
                0x69, 0x6A, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7A, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87,
                0x88, 0x89, 0x8A, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9A, 0xA2, 0xA3, 0xA4, 0xA5,
                0xA6, 0xA7, 0xA8, 0xA9, 0xAA, 0xB2, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xB8, 0xB9, 0xBA, 0xC2, 0xC3,
                0xC4, 0xC5, 0xC6, 0xC7, 0xC8, 0xC9, 0xCA, 0xD2, 0xD3, 0xD4, 0xD5, 0xD6, 0xD7, 0xD8, 0xD9, 0xDA,
                0xE2, 0xE3, 0xE4, 0xE5, 0xE6, 0xE7, 0xE8, 0xE9, 0xEA, 0xF2, 0xF3, 0xF4, 0xF5, 0xF6, 0xF7, 0xF8,
                0xF9, 0xFA,
            ),
        )
    }
}
