package com.presetcam.domain.selftest

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.abs

/**
 * Reads and writes 8-bit RGB and RGBA PNGs without java.awt, which Android's unit-test classpath
 * does not have. Enough for the sample photos in assets and for dumping test pictures.
 */
object TestPng {
    fun read(file: File): Picture {
        val data = file.readBytes()
        var pos = 8
        var w = 0
        var h = 0
        var channels = 0
        val idat = ByteArrayOutputStream()
        while (pos < data.size) {
            val len = int(data, pos)
            val type = String(data, pos + 4, 4, Charsets.US_ASCII)
            when (type) {
                "IHDR" -> {
                    w = int(data, pos + 8)
                    h = int(data, pos + 12)
                    require(data[pos + 16].toInt() == 8) { "Only 8-bit PNGs" }
                    channels = when (data[pos + 17].toInt()) {
                        2 -> 3
                        6 -> 4
                        else -> error("Only RGB and RGBA PNGs")
                    }
                    require(data[pos + 20].toInt() == 0) { "Interlaced PNGs are not supported" }
                }
                "IDAT" -> idat.write(data, pos + 8, len)
                "IEND" -> break
            }
            pos += 12 + len
        }
        val stride = w * channels
        val raw = ByteArray((stride + 1) * h)
        Inflater().apply {
            setInput(idat.toByteArray())
            var off = 0
            while (off < raw.size && !finished()) off += inflate(raw, off, raw.size - off)
            end()
        }
        val cur = IntArray(stride)
        val prev = IntArray(stride)
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val filter = raw[y * (stride + 1)].toInt()
            for (i in 0 until stride) {
                val x = raw[y * (stride + 1) + 1 + i].toInt() and 0xFF
                val a = if (i >= channels) cur[i - channels] else 0
                val b = prev[i]
                val c = if (i >= channels) prev[i - channels] else 0
                cur[i] = (x + when (filter) {
                    0 -> 0
                    1 -> a
                    2 -> b
                    3 -> (a + b) / 2
                    4 -> paeth(a, b, c)
                    else -> error("Bad PNG filter $filter")
                }) and 0xFF
            }
            for (x in 0 until w) px[y * w + x] = (0xFF shl 24) or (cur[x * channels] shl 16) or (cur[x * channels + 1] shl 8) or cur[x * channels + 2]
            cur.copyInto(prev)
        }
        return Picture(file.nameWithoutExtension, px, w, h)
    }

    /** Writes [p] as an RGB PNG, for looking at test results. */
    fun write(p: Picture, file: File) {
        val raw = ByteArray((p.w * 3 + 1) * p.h)
        for (y in 0 until p.h) for (x in 0 until p.w) {
            val c = p.px[y * p.w + x]
            val o = y * (p.w * 3 + 1) + 1 + x * 3
            raw[o] = (c shr 16).toByte()
            raw[o + 1] = (c shr 8).toByte()
            raw[o + 2] = c.toByte()
        }
        val deflater = Deflater().apply { setInput(raw); finish() }
        val z = ByteArrayOutputStream()
        val buf = ByteArray(65536)
        while (!deflater.finished()) z.write(buf, 0, deflater.deflate(buf))
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))
        fun chunk(type: String, body: ByteArray) {
            out.write(be(body.size))
            val t = type.toByteArray(Charsets.US_ASCII)
            out.write(t)
            out.write(body)
            out.write(be(CRC32().apply { update(t); update(body) }.value.toInt()))
        }
        chunk("IHDR", be(p.w) + be(p.h) + byteArrayOf(8, 2, 0, 0, 0))
        chunk("IDAT", z.toByteArray())
        chunk("IEND", ByteArray(0))
        file.writeBytes(out.toByteArray())
    }

    private fun paeth(a: Int, b: Int, c: Int): Int {
        val p = a + b - c
        val pa = abs(p - a)
        val pb = abs(p - b)
        val pc = abs(p - c)
        return if (pa <= pb && pa <= pc) a else if (pb <= pc) b else c
    }

    private fun int(d: ByteArray, o: Int): Int =
        (d[o].toInt() and 0xFF shl 24) or (d[o + 1].toInt() and 0xFF shl 16) or (d[o + 2].toInt() and 0xFF shl 8) or (d[o + 3].toInt() and 0xFF)

    private fun be(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
}
