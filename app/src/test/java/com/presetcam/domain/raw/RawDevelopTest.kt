package com.presetcam.domain.raw

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class RawDevelopTest {
    private val layouts = listOf(intArrayOf(0, 1, 1, 2), intArrayOf(2, 1, 1, 0), intArrayOf(1, 0, 2, 1), intArrayOf(1, 2, 0, 1))

    @Test
    fun `demosaic gives back a flat colour exactly in every bayer layout`() {
        val w = 16
        val h = 12
        val rgb = floatArrayOf(0.6f, 0.35f, 0.2f)
        layouts.forEach { cfa ->
            val mosaic = FloatArray(w * h) { i -> rgb[cfa[((i / w) and 1) * 2 + ((i % w) and 1)]] }
            val out = FloatArray(3)
            for (y in 0 until h) for (x in 0 until w) {
                RawDevelop.demosaicPixel(mosaic, w, h, cfa, x, y, out)
                for (c in 0 until 3) assertEquals("cfa ${cfa.toList()} at $x,$y ch $c", rgb[c], out[c], 1e-5f)
            }
        }
    }

    @Test
    fun `a neutral grey develops to equal red, green and blue through either matrix`() {
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val d65 = doubleArrayOf(0.95047, 1.0, 1.08883)
        val viaColorMatrix = RawDevelop.cameraToSrgb(DngColour(colorMatrix1 = identity, illuminant1 = 21), d65)
        assertNotNull(viaColorMatrix)
        RawDevelop.apply(viaColorMatrix!!, doubleArrayOf(1.0, 1.0, 1.0)).forEach { assertEquals(1.0, it, 2e-3) }
        val forward = doubleArrayOf(0.96422, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.82521)
        val viaForward = RawDevelop.cameraToSrgb(DngColour(colorMatrix1 = identity, forwardMatrix1 = forward, illuminant1 = 21), d65)
        RawDevelop.apply(viaForward!!, doubleArrayOf(1.0, 1.0, 1.0)).forEach { assertEquals(1.0, it, 2e-3) }
    }

    @Test
    fun `matrix helpers invert and multiply`() {
        val m = doubleArrayOf(2.0, 1.0, 0.0, 0.0, 1.0, 3.0, 1.0, 0.0, 1.0)
        val product = RawDevelop.mul(m, RawDevelop.invert(m)!!)
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        product.indices.forEach { assertEquals(identity[it], product[it], 1e-9) }
        assertTrue(abs(RawDevelop.cctOf(doubleArrayOf(0.95047, 1.0, 1.08883)) - 6504) < 60)
    }

    @Test
    fun `kelvin white balance finds the camera neutral of that light`() {
        // Planckian locus check: 6504 K is close to D65 (0.3127, 0.3290), 2856 K to illuminant A.
        val d65 = RawDevelop.planckianXy(6504.0)
        assertEquals(0.3135, d65[0], 0.003)
        assertEquals(0.3237, d65[1], 0.003)
        val a = RawDevelop.planckianXy(2856.0)
        assertEquals(0.4476, a[0], 0.003)
        assertEquals(0.4074, a[1], 0.003)
        // With camera = XYZ, the neutral is the light's XYZ with green at 1; warmer light, more red.
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val colour = DngColour(colorMatrix1 = identity, illuminant1 = 21)
        val warm = RawDevelop.neutralFor(colour, 3000.0)!!
        val cool = RawDevelop.neutralFor(colour, 7500.0)!!
        assertEquals(1.0, warm[1], 1e-9)
        assertTrue(warm[0] > cool[0] && warm[2] < cool[2])
        // Tint only moves green.
        val magenta = RawDevelop.neutralFor(colour, 5000.0, tint = 1.0)!!
        assertTrue(magenta[1] > 1.0)
    }

    @Test
    fun `orientation turns the picture`() {
        // 3 wide, 2 high: 1 2 3 / 4 5 6.
        val src = intArrayOf(1, 2, 3, 4, 5, 6)
        val cw = RawDevelop.orient(src, 3, 2, 6)
        assertEquals(2, cw.width)
        assertArrayEquals(intArrayOf(4, 1, 5, 2, 6, 3), cw.argb)
        val ccw = RawDevelop.orient(src, 3, 2, 8)
        assertArrayEquals(intArrayOf(3, 6, 2, 5, 1, 4), ccw.argb)
        assertArrayEquals(intArrayOf(6, 5, 4, 3, 2, 1), RawDevelop.orient(src, 3, 2, 3).argb)
    }

    @Test
    fun `the highlight shoulder never passes white and keeps order`() {
        var last = -1.0
        for (i in 0..300) {
            val v = RawDevelop.shoulder(i / 100.0, 0.8)
            assertTrue(v <= 1.0 && v >= last)
            last = v
        }
        assertEquals(0.5, RawDevelop.shoulder(0.5, 0.8), 1e-12)
    }

    /** A DngCreator-like file with colour tags, RGGB, black 64, white 1023. */
    private fun dng(w: Int, h: Int, value: (x: Int, y: Int) -> Int, neutral: DoubleArray): ByteArray {
        class Tag(val id: Int, val type: Int, val count: Int, val data: ByteArray)
        fun le(n: Int) = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN)
        fun rationals(vs: DoubleArray) = le(8 * vs.size).apply {
            vs.forEach { putInt((it * 10000).toInt()).putInt(10000) }
        }.array()
        val pixels = le(w * h * 2).apply { for (y in 0 until h) for (x in 0 until w) putShort(value(x, y).toShort()) }.array()
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val tags = listOf(
            Tag(254, 4, 1, le(4).putInt(0).array()),
            Tag(256, 4, 1, le(4).putInt(w).array()),
            Tag(257, 4, 1, le(4).putInt(h).array()),
            Tag(258, 3, 1, le(4).putShort(16).array()),
            Tag(259, 3, 1, le(4).putShort(1).array()),
            Tag(262, 3, 1, le(4).putShort(32803.toShort()).array()),
            Tag(273, 4, 1, ByteArray(4)), // patched below
            Tag(274, 3, 1, le(4).putShort(1).array()),
            Tag(277, 3, 1, le(4).putShort(1).array()),
            Tag(279, 4, 1, le(4).putInt(pixels.size).array()),
            Tag(33421, 3, 2, le(4).putShort(2).putShort(2).array()),
            Tag(33422, 1, 4, byteArrayOf(0, 1, 1, 2)),
            Tag(50714, 3, 1, le(4).putShort(64).array()),
            Tag(50717, 3, 1, le(4).putShort(1023).array()),
            Tag(50721, 10, 9, rationals(identity)),
            Tag(50728, 5, 3, rationals(neutral)),
            Tag(50778, 3, 1, le(4).putShort(21).array()),
        )
        val ifdSize = 2 + tags.size * 12 + 4
        val extra = ByteArrayOutputStream()
        val offsets = IntArray(tags.size)
        tags.forEachIndexed { i, t -> if (t.data.size > 4) { offsets[i] = 8 + ifdSize + extra.size(); extra.write(t.data) } }
        val pixelOffset = 8 + ifdSize + extra.size()
        val buf = le(pixelOffset + pixels.size)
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
        buf.put(pixels)
        return buf.array()
    }

    @Test
    fun `a grey card shot under the camera's own balance develops neutral`() {
        // Camera neutral (0.5, 1, 0.8): grey gives red half and blue 0.8 of green's signal.
        val neutral = doubleArrayOf(0.5, 1.0, 0.8)
        val green = 300
        val bytes = dng(32, 24, { x, y ->
            val c = intArrayOf(0, 1, 1, 2)[(y and 1) * 2 + (x and 1)]
            64 + (green * neutral[c]).toInt()
        }, neutral)
        val parsed = RawDng.parse(bytes)
        assertNotNull(parsed)
        assertArrayEquals(intArrayOf(0, 1, 1, 2), parsed!!.colour.cfa)
        assertEquals(0.5, parsed.colour.asShotNeutral!![0], 1e-3)
        val result = RawDevelop.develop(parsed)
        assertNotNull(result)
        val p = result!!.argb[12 * 32 + 16]
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        // The default base curve renders about a stop brighter than plain linear sRGB, like the camera's JPEG.
        assertTrue("grey came out $r $g $b", abs(r - g) <= 3 && abs(b - g) <= 3 && g in 60..235)
    }

    @Test
    fun toeDeepensBlacksAndKeepsWhite() {
        val a = RawDevelop.DEFAULT_TOE
        org.junit.Assert.assertEquals(1.0, RawDevelop.toe(1.0, a), 1e-9)
        org.junit.Assert.assertEquals(0.0, RawDevelop.toe(0.0, a), 1e-9)
        // Deep shadows fall a lot, middle grey only a little, and the curve never turns back.
        org.junit.Assert.assertTrue(RawDevelop.toe(0.01, a) < 0.3 * 0.01)
        org.junit.Assert.assertTrue(RawDevelop.toe(0.18, a) > 0.8 * 0.18)
        var last = 0.0
        for (i in 1..1000) {
            val v = RawDevelop.toe(i / 1000.0, a)
            org.junit.Assert.assertTrue(v > last)
            last = v
        }
    }

    @Test
    fun colourIsRicherInDaylightAndCalmerAtNight() {
        val day = RawDevelop.saturationFor(0.015f)
        val night = RawDevelop.saturationFor(0.08f)
        assertTrue("day $day", day > 1.05f && day < 1.25f)
        assertTrue("night $night", night < 1f && night > 0.8f)
        // In between it moves smoothly, never past either end.
        var last = day
        for (i in 0..40) {
            val v = RawDevelop.saturationFor(0.015f + i * 0.0015f)
            assertTrue(v <= last + 1e-6f)
            last = v
        }
    }
    @Test
    fun curveFollowsTheNeighbourhoodForGrainButNotForEdges() {
        // Grain a fifth below its neighbourhood reads the curve from the neighbourhood.
        assertEquals(0.1, RawDevelop.curveBase(0.08, 0.1, 1.0), 1e-9)
        // An edge, far from its neighbourhood's mean, keeps its own brightness.
        assertEquals(0.3, RawDevelop.curveBase(0.3, 0.1, 1.0), 1e-9)
        // In daylight nothing changes.
        assertEquals(0.08, RawDevelop.curveBase(0.08, 0.1, 0.0), 1e-9)
        assertEquals(0f, RawDevelop.curveSmoothingFor(0.015f), 1e-6f)
        assertEquals(1f, RawDevelop.curveSmoothingFor(0.06f), 1e-6f)
    }

    @Test
    fun noisyDarkGreyHasNoBlackSpecksOrColourDots() {
        val neutral = doubleArrayOf(0.5, 1.0, 0.8)
        val rnd = java.util.Random(7)
        val w = 96
        val h = 64
        val bytes = dng(w, h, { x, y ->
            val c = intArrayOf(0, 1, 1, 2)[(y and 1) * 2 + (x and 1)]
            (64 + 14 * neutral[c] + rnd.nextGaussian() * 6.0).toInt().coerceIn(0, 1023)
        }, neutral)
        val result = RawDevelop.develop(RawDng.parse(bytes)!!)!!
        val lum = IntArray(w * h)
        var dots = 0
        for (y in 4 until h - 4) for (x in 4 until w - 4) {
            val p = result.argb[y * w + x]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            lum[y * w + x] = (r + g + b) / 3
            if (maxOf(r, g, b) - minOf(r, g, b) > 40) dots++
        }
        val inner = (4 until h - 4).flatMap { y -> (4 until w - 4).map { x -> lum[y * w + x] } }.sorted()
        val median = inner[inner.size / 2]
        val specks = inner.count { it < median * 0.4 }
        assertTrue("median $median", median > 8)
        // Without the neighbourhood curve this card had 80 black specks.
        assertTrue("black specks $specks of ${inner.size}", specks < inner.size / 75)
        assertTrue("colour dots $dots", dots < inner.size / 200)
    }

    @Test
    fun blownHighlightEdgesStayWhiteInsteadOfMagenta() {
        // A blown light on a dark wall: every photosite of the disc is at the sensor's white.
        val neutral = doubleArrayOf(0.5, 1.0, 0.8)
        val w = 96
        val h = 64
        val bytes = dng(w, h, { x, y ->
            val c = intArrayOf(0, 1, 1, 2)[(y and 1) * 2 + (x and 1)]
            val dx = x - 47.5
            val dy = y - 31.5
            if (dx * dx + dy * dy < 13.0 * 13.0) 1023 else (64 + 60 * neutral[c]).toInt()
        }, neutral)
        val result = RawDevelop.develop(RawDng.parse(bytes)!!)!!
        var tinted = 0
        var bright = 0
        for (y in 4 until h - 4) for (x in 4 until w - 4) {
            val p = result.argb[y * w + x]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            if (maxOf(r, g, b) < 150) continue
            bright++
            if (maxOf(r, g, b) - minOf(r, g, b) > 24) tinted++
        }
        assertTrue("bright $bright", bright > 400)
        assertTrue("tinted edge pixels $tinted of $bright", tinted == 0)
    }
}
