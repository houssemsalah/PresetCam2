package com.presetcam.domain.raw

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * IQ1 (image reviewer, 1.23.24 baseline): 5x RAW HDR came out with red and blue swapped, a yellow
 * bottle light blue. CameraX writes each DNG with the logical camera's description (on the S25
 * Ultra the main sensor's GBRG and matrices) while the pixels come from the lens picked with
 * setPhysicalCameraId. These files are built the way DngCreator writes them: the claimed layout,
 * the lens shading maps placed for it and the noise planes picked by it.
 */
class DngSensorPatchTest {
    private val rggb = intArrayOf(0, 1, 1, 2)
    private val grbg = intArrayOf(1, 0, 2, 1)
    private val gbrg = intArrayOf(1, 2, 0, 1)
    private val bggr = intArrayOf(2, 1, 1, 0)
    private val layouts = listOf(rggb, grbg, gbrg, bggr)

    // The S25 Ultra main sensor's calibration as its DNGs carry it (PRE-SHOT-02/05/11/15, run 20261225_202200).
    private val mainCm1 = doubleArrayOf(0.792, -0.1777, -0.1279, -0.333, 1.2988, 0.0166, -0.1064, 0.3438, 0.4209)
    private val mainCm2 = doubleArrayOf(1.7236, -1.0312, -0.2178, 0.0205, 1.04, -0.1738, 0.084, 0.1514, 0.4238)
    private val mainFm1 = doubleArrayOf(0.6182, 0.1299, 0.2158, 0.166, 0.8027, 0.0312, 0.0156, -0.4629, 1.2725)
    private val mainFm2 = doubleArrayOf(0.3623, 0.2324, 0.3701, -0.0781, 0.8779, 0.2012, -0.1641, -1.0342, 2.0234)
    private val mainCal = doubleArrayOf(1.0117, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.9971)

    // A tele calibration of its own (any other sensor's matrices differ from the main one's).
    private val teleCm1 = doubleArrayOf(0.85, -0.21, -0.11, -0.36, 1.31, 0.03, -0.08, 0.29, 0.47)
    private val teleCm2 = doubleArrayOf(1.62, -0.95, -0.2, 0.01, 1.06, -0.16, 0.07, 0.16, 0.44)
    private val teleFm1 = doubleArrayOf(0.64, 0.11, 0.21, 0.19, 0.78, 0.03, 0.02, -0.41, 1.22)
    private val teleFm2 = doubleArrayOf(0.38, 0.22, 0.36, -0.06, 0.86, 0.2, -0.15, -0.98, 1.96)
    private val teleCal = doubleArrayOf(0.9902, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0081)

    private val neutral = doubleArrayOf(0.55, 1.0, 0.65)

    /** Linear camera RGB of a saturated yellow bottle (before white balance). */
    private val yellow = doubleArrayOf(0.30, 0.42, 0.05)

    @Test
    fun `the 5x photo of a yellow bottle develops yellow, not light blue, once the lens's layout is in the file`() {
        // Phone: logical camera 0 says GBRG; the 5x periscope's photosites are GRBG (red and blue
        // sit where the main sensor has blue and red), which is exactly a red-blue swap.
        val truth = develop(file(sensor = grbg, claimed = grbg, scene = { _, _ -> yellow }, cm = teleCm1 to teleCm2, fm = teleFm1 to teleFm2, illuminant2 = TELE_ILLUMINANT_2))
        val asWritten = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow })
        val before = develop(asWritten)
        // The bug as the reviewer saw it: blue above red.
        assertTrue("unpatched ${before.toList()}", before[2] > before[0] + 40)
        val plan = DngSensorPatch.plan(asWritten, tele(grbg))
        assertNotNull(plan)
        assertTrue(plan!!.needed)
        assertArrayEquals(gbrg, plan.cfaBefore)
        assertArrayEquals(grbg, plan.cfaAfter)
        val after = develop(DngSensorPatch.apply(asWritten, plan))
        assertTrue("patched ${after.toList()}", after[0] > after[2] + 60 && after[1] > after[2] + 40)
        for (c in 0 until 3) assertEquals("channel $c: ${after.toList()} vs ${truth.toList()}", truth[c].toDouble(), after[c].toDouble(), 2.0)
    }

    @Test
    fun `every pair of claimed and real bayer layouts develops like a correctly written file`() {
        val scene = { x: Int, y: Int -> doubleArrayOf(0.12 + 0.3 * x / W, 0.2 + 0.2 * y / H, 0.35 - 0.25 * x / W) }
        for (real in layouts) for (claimed in layouts) {
            val truth = developAll(file(sensor = real, claimed = real, scene = scene, cm = teleCm1 to teleCm2, fm = teleFm1 to teleFm2, illuminant2 = TELE_ILLUMINANT_2))
            val written = file(sensor = real, claimed = claimed, scene = scene)
            val plan = DngSensorPatch.plan(written, tele(real))!!
            // The calibration is the lens's own in every case; the layout changes where it differs.
            assertTrue(plan.needed)
            assertEquals(!real.contentEquals(claimed), "CFAPattern" in plan.changed)
            val fixed = developAll(DngSensorPatch.apply(written, plan))
            val worst = truth.indices.maxOf { abs(chan(truth[it], 16) - chan(fixed[it], 16)) + abs(chan(truth[it], 0) - chan(fixed[it], 0)) }
            assertTrue("real ${real.toList()} claimed ${claimed.toList()}: worst $worst", worst <= 3)
            if (!real.contentEquals(claimed)) {
                // Before the fix the same file was visibly wrong.
                val broken = developAll(written)
                val off = truth.indices.maxOf { abs(chan(truth[it], 16) - chan(broken[it], 16)) + abs(chan(truth[it], 0) - chan(broken[it], 0)) }
                assertTrue("unpatched real ${real.toList()} claimed ${claimed.toList()} off by only $off", off > 30)
            }
        }
    }

    @Test
    fun `lens shading maps move with their colour, greens keep their row`() {
        val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow })
        val claimedMaps = RawDng.parse(written)!!.gainMaps
        // DngCreator put the red map (centre gain 1.1, corner 2.2) on the photosites it thought red: row 1, column 0.
        assertEquals(1, claimedMaps.single { it.gainAt(1.0, 1.0) == RED_CORNER }.top)
        val fixed = RawDng.parse(DngSensorPatch.apply(written, DngSensorPatch.plan(written, tele(grbg))!!))!!
        val red = fixed.gainMaps.single { it.gainAt(1.0, 1.0) == RED_CORNER }
        val blue = fixed.gainMaps.single { it.gainAt(1.0, 1.0) == BLUE_CORNER }
        val evenGreen = fixed.gainMaps.single { it.gainAt(1.0, 1.0) == GREEN_EVEN_CORNER }
        val oddGreen = fixed.gainMaps.single { it.gainAt(1.0, 1.0) == GREEN_ODD_CORNER }
        assertEquals(0 to 1, red.top to red.left)
        assertEquals(1 to 0, blue.top to blue.left)
        assertEquals(0 to 0, evenGreen.top to evenGreen.left)
        assertEquals(1 to 1, oddGreen.top to oddGreen.left)
    }

    @Test
    fun `noise planes follow the photosites that really carry each colour`() {
        val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow }, noise = doubleArrayOf(3e-4, 1e-6, 2e-4, 2e-6, 5e-4, 3e-6))
        val fixed = RawDng.parse(DngSensorPatch.apply(written, DngSensorPatch.plan(written, tele(grbg))!!))!!
        assertArrayEquals(doubleArrayOf(5e-4, 3e-6, 2e-4, 2e-6, 3e-4, 1e-6), fixed.noiseProfile, 0.0)
    }

    @Test
    fun `the lens's own calibration replaces the main sensor's`() {
        val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow })
        val plan = DngSensorPatch.plan(written, tele(grbg))!!
        assertTrue(plan.changed.containsAll(listOf("CFAPattern", "GainMaps", "ColorMatrix1", "ColorMatrix2", "ForwardMatrix1", "ForwardMatrix2", "CameraCalibration1", "CameraCalibration2", "CalibrationIlluminant2")))
        val colour = RawDng.parse(DngSensorPatch.apply(written, plan))!!.colour
        assertArrayEquals(teleCm1, colour.colorMatrix1, 1e-4)
        assertArrayEquals(teleCm2, colour.colorMatrix2, 1e-4)
        assertArrayEquals(teleFm1, colour.forwardMatrix1, 1e-4)
        assertArrayEquals(teleFm2, colour.forwardMatrix2, 1e-4)
        assertEquals(21, colour.illuminant1)
        assertEquals(TELE_ILLUMINANT_2, colour.illuminant2)
    }

    @Test
    fun `a lens with one calibration gets it in both slots, a lens without one keeps the file's`() {
        val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow })
        val single = DngSensorPatch.Sensor(grbg, colorMatrix1 = r(teleCm1), forwardMatrix1 = r(teleFm1), illuminant1 = 21)
        val colour = RawDng.parse(DngSensorPatch.apply(written, DngSensorPatch.plan(written, single)!!))!!.colour
        assertArrayEquals(teleCm1, colour.colorMatrix2, 1e-4)
        assertArrayEquals(teleFm1, colour.forwardMatrix2, 1e-4)
        assertEquals(21, colour.illuminant2)
        val bare = RawDng.parse(DngSensorPatch.apply(written, DngSensorPatch.plan(written, DngSensorPatch.Sensor(grbg))!!))!!.colour
        assertArrayEquals(grbg, bare.cfa)
        assertArrayEquals(mainCm1, bare.colorMatrix1, 1e-4)
        assertArrayEquals(mainCm2, bare.colorMatrix2, 1e-4)
    }

    @Test
    fun `the main lens's own file is left alone and a patched file needs nothing more`() {
        val main = DngSensorPatch.Sensor(gbrg, r(mainCm1), r(mainCm2), r(mainFm1), r(mainFm2), r(mainCal), r(mainCal), 21, 17)
        val own = file(sensor = gbrg, claimed = gbrg, scene = { _, _ -> yellow })
        assertFalse(DngSensorPatch.plan(own, main)!!.needed)
        val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow })
        val once = DngSensorPatch.apply(written, DngSensorPatch.plan(written, tele(grbg))!!)
        assertFalse(DngSensorPatch.plan(once, tele(grbg))!!.needed)
    }

    @Test
    fun `only tags change, same size and pixels, also in a big-endian file`() {
        for (little in listOf(true, false)) {
            val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow }, little = little)
            val fixed = DngSensorPatch.apply(written, DngSensorPatch.plan(written, tele(grbg))!!)
            assertEquals(written.size, fixed.size)
            assertArrayEquals(RawDng.parse(written)!!.pixels(), RawDng.parse(fixed)!!.pixels())
            assertArrayEquals(grbg, RawDng.parse(fixed)!!.colour.cfa)
            val c = develop(fixed)
            assertTrue("little=$little ${c.toList()}", c[0] > c[2] + 60)
        }
    }

    @Test
    fun `the plan needs only the start of the file`() {
        val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow })
        val header = written.copyOf(minOf(written.size, 4096))
        val full = DngSensorPatch.plan(written, tele(grbg))!!
        val partial = DngSensorPatch.plan(header, tele(grbg))!!
        assertEquals(full.writes.map { it.offset }, partial.writes.map { it.offset })
        // Not a DNG (a JPEG), or a file whose own layout can't be read: nothing to change.
        assertNull(DngSensorPatch.plan(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte(), 0, 0, 0, 0), tele(grbg)))
    }

    @Test
    fun `a header cut anywhere gives the whole plan or none, never the layout without its shading maps`() {
        val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow })
        val full = DngSensorPatch.plan(written, tele(grbg))!!
        assertTrue("GainMaps" in full.changed)
        var refused = 0
        for (size in 16..minOf(written.size, 8192) step 4) {
            val plan = DngSensorPatch.plan(written.copyOf(size), tele(grbg))
            if (plan == null) {
                refused++
                continue
            }
            if ("CFAPattern" in plan.changed) {
                assertTrue("cut at $size: layout fixed without its maps", "GainMaps" in plan.changed)
                assertEquals("cut at $size", full.writes.filter { it.bytes.size == 8 }.map { it.offset }, plan.writes.filter { it.bytes.size == 8 }.map { it.offset })
            }
        }
        assertTrue(refused > 0)
    }

    @Test
    fun `the self-test reads the claimed layout and the raw size, and a fixed file reads as the lens's own`() {
        // What the phone's self-test checks on every DNG it saves (IQ1) and compares the JPEG with (IQ4).
        for (little in listOf(true, false)) {
            val written = file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow }, little = little)
            assertArrayEquals(gbrg, DngSensorPatch.claimedLayout(written))
            assertEquals(W to H, DngSensorPatch.rawSize(written))
            val fixed = DngSensorPatch.apply(written, DngSensorPatch.plan(written, tele(grbg))!!)
            assertArrayEquals(grbg, DngSensorPatch.claimedLayout(fixed))
            assertFalse(DngSensorPatch.plan(fixed, tele(grbg))!!.needed)
        }
        assertNull(DngSensorPatch.claimedLayout(ByteArray(64)))
        assertNull(DngSensorPatch.rawSize(ByteArray(64)))
    }

    @Test
    fun `camera2 colour filter arrangements map to dng patterns`() {
        assertArrayEquals(rggb, DngSensorPatch.cfaOf(0))
        assertArrayEquals(grbg, DngSensorPatch.cfaOf(1))
        assertArrayEquals(gbrg, DngSensorPatch.cfaOf(2))
        assertArrayEquals(bggr, DngSensorPatch.cfaOf(3))
        // RGB, mono, NIR: no Bayer layout to write.
        for (a in 4..6) assertNull(DngSensorPatch.cfaOf(a))
    }

    @Test
    fun `a merged burst keeps the lens's layout`() {
        val frames = (0 until 3).map { DngSensorPatch.apply(file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow }, seed = it), DngSensorPatch.plan(file(sensor = grbg, claimed = gbrg, scene = { _, _ -> yellow }, seed = it), tele(grbg))!!) }
        val merged = RawMerge.merge(frames[0], frames.drop(1).map { f -> { f } })
        assertNotNull(merged)
        val dng = RawDng.parse(merged!!.bytes)!!
        assertArrayEquals(grbg, dng.colour.cfa)
        val c = RawDevelop.develop(dng, RawDevelop.Settings(effectiveFrames = merged.effectiveFrames))!!.argb[(H / 2) * W + W / 2]
        assertTrue("merged ${chan(c, 16)} ${chan(c, 8)} ${chan(c, 0)}", chan(c, 16) > chan(c, 0) + 60)
    }

    // ---- helpers ----------------------------------------------------------------------------

    private fun r(m: DoubleArray): IntArray = IntArray(18) { i -> if (i % 2 == 0) Math.round(m[i / 2] * 10_000).toInt() else 10_000 }

    private fun tele(cfa: IntArray) = DngSensorPatch.Sensor(cfa, r(teleCm1), r(teleCm2), r(teleFm1), r(teleFm2), r(teleCal), r(teleCal), 21, TELE_ILLUMINANT_2)

    private fun chan(argb: Int, shift: Int): Int = (argb shr shift) and 0xFF

    /** Mean developed colour of the middle of the frame. */
    private fun develop(bytes: ByteArray): IntArray {
        val out = RawDevelop.develop(RawDng.parse(bytes)!!, plain)!!
        val sum = IntArray(3)
        var n = 0
        for (y in out.height / 4 until out.height * 3 / 4) for (x in out.width / 4 until out.width * 3 / 4) {
            val p = out.argb[y * out.width + x]
            sum[0] += chan(p, 16)
            sum[1] += chan(p, 8)
            sum[2] += chan(p, 0)
            n++
        }
        return IntArray(3) { sum[it] / n }
    }

    private fun developAll(bytes: ByteArray): IntArray = RawDevelop.develop(RawDng.parse(bytes)!!, plain)!!.argb

    // The colour pipeline only: local tone, clarity, sharpening and noise steps judge the photo
    // as a whole and are the same with or without the fix.
    private val plain = RawDevelop.Settings(denoise = false, localTone = false, clarity = 0f, blackPoint = false, sharpen = 0f, balance = 0f, look = 0f, saturation = 1f)

    /**
     * A DngCreator-like DNG of a [sensor] mosaic of [scene] (linear camera RGB at each pixel) that
     * claims [claimed]: CFAPattern, lens shading maps placed for it and noise planes picked by it,
     * with the main sensor's calibration unless [cm]/[fm] say otherwise.
     */
    private fun file(
        sensor: IntArray,
        claimed: IntArray,
        scene: (Int, Int) -> DoubleArray,
        cm: Pair<DoubleArray, DoubleArray> = mainCm1 to mainCm2,
        fm: Pair<DoubleArray, DoubleArray> = mainFm1 to mainFm2,
        noise: DoubleArray = doubleArrayOf(2e-4, 1e-6, 2e-4, 1e-6, 2e-4, 1e-6),
        little: Boolean = true,
        seed: Int = 0,
        illuminant2: Int = 17,
    ): ByteArray {
        val order = if (little) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN
        fun buf(n: Int) = ByteBuffer.allocate(n).order(order)
        fun srational(vs: DoubleArray) = buf(8 * vs.size).apply { vs.forEach { putInt(Math.round(it * 10_000).toInt()).putInt(10_000) } }.array()
        fun rational(vs: DoubleArray) = srational(vs)
        val black = 64
        val white = 1023
        val shading = shadingByKey()
        val rng = java.util.Random(seed.toLong())
        val pixels = buf(W * H * 2).apply {
            for (y in 0 until H) for (x in 0 until W) {
                val c = sensor[(y and 1) * 2 + (x and 1)]
                val key = if (c == 1) (if ((y and 1) == 0) GREEN_EVEN else GREEN_ODD) else c
                // The sensor sees the scene darkened by its own shading; the maps undo it.
                val v = scene(x, y)[c] / shading[key]!!.gainAt(y / (H - 1.0), x / (W - 1.0)) * (white - black)
                putShort((black + v + rng.nextGaussian() * 0.3).toInt().coerceIn(0, white).toShort())
            }
        }.array()
        // DngCreator: each colour's map goes where the claimed layout puts that colour.
        val opcodes = ByteArrayOutputStream().apply {
            write(ByteBuffer.allocate(4).putInt(4).array())
            for ((k, colour) in claimed.withIndex()) {
                val key = if (colour == 1) (if (k / 2 == 0) GREEN_EVEN else GREEN_ODD) else colour
                write(gainMapOpcode(k / 2, k % 2, shadingByKey()[key]!!))
            }
        }.toByteArray()
        class Tag(val id: Int, val type: Int, val count: Int, val data: ByteArray)
        val tags = listOf(
            Tag(254, 4, 1, buf(4).putInt(0).array()),
            Tag(256, 4, 1, buf(4).putInt(W).array()),
            Tag(257, 4, 1, buf(4).putInt(H).array()),
            Tag(258, 3, 1, buf(4).putShort(16).array()),
            Tag(259, 3, 1, buf(4).putShort(1).array()),
            Tag(262, 3, 1, buf(4).putShort(32803.toShort()).array()),
            Tag(273, 4, 1, ByteArray(4)),
            Tag(274, 3, 1, buf(4).putShort(1).array()),
            Tag(277, 3, 1, buf(4).putShort(1).array()),
            Tag(279, 4, 1, buf(4).putInt(pixels.size).array()),
            Tag(33421, 3, 2, buf(4).putShort(2).putShort(2).array()),
            Tag(33422, 1, 4, ByteArray(4) { claimed[it].toByte() }),
            Tag(50714, 3, 1, buf(4).putShort(black.toShort()).array()),
            Tag(50717, 3, 1, buf(4).putShort(white.toShort()).array()),
            Tag(50721, 10, 9, srational(cm.first)),
            Tag(50722, 10, 9, srational(cm.second)),
            Tag(50723, 10, 9, srational(mainCal)),
            Tag(50724, 10, 9, srational(mainCal)),
            Tag(50728, 5, 3, rational(neutral)),
            Tag(50778, 3, 1, buf(4).putShort(21).array()),
            Tag(50779, 3, 1, buf(4).putShort(illuminant2.toShort()).array()),
            Tag(50964, 10, 9, srational(fm.first)),
            Tag(50965, 10, 9, srational(fm.second)),
            Tag(51009, 7, opcodes.size, opcodes),
            Tag(51041, 12, 6, buf(48).apply { noise.forEach { putDouble(it) } }.array()),
        )
        val ifdSize = 2 + tags.size * 12 + 4
        val extra = ByteArrayOutputStream()
        val offsets = IntArray(tags.size)
        tags.forEachIndexed { i, t ->
            if (t.data.size > 4) {
                offsets[i] = 8 + ifdSize + extra.size()
                extra.write(t.data)
            }
        }
        val pixelOffset = 8 + ifdSize + extra.size()
        val out = buf(pixelOffset + pixels.size)
        val magic = if (little) 'I'.code.toByte() else 'M'.code.toByte()
        out.put(magic).put(magic).putShort(42).putInt(8).putShort(tags.size.toShort())
        tags.forEachIndexed { i, t ->
            out.putShort(t.id.toShort()).putShort(t.type.toShort()).putInt(t.count)
            when {
                t.id == 273 -> out.putInt(pixelOffset)
                t.data.size > 4 -> out.putInt(offsets[i])
                else -> out.put(t.data.copyOf(4))
            }
        }
        out.putInt(0)
        out.put(extra.toByteArray())
        out.put(pixels)
        return out.array()
    }

    /** The sensor's shading per colour key: 0 red, 2 blue, GREEN_EVEN, GREEN_ODD; each its own corner gain. */
    private fun shadingByKey(): Map<Int, GainMap> = mapOf(
        0 to map(RED_CORNER),
        2 to map(BLUE_CORNER),
        GREEN_EVEN to map(GREEN_EVEN_CORNER),
        GREEN_ODD to map(GREEN_ODD_CORNER),
    )

    /** A 3×3 map: [corner] at the corners, 1.1 in the middle. */
    private fun map(corner: Float): GainMap {
        val g = floatArrayOf(corner, 1.3f, corner, 1.3f, 1.1f, 1.3f, corner, 1.3f, corner)
        return GainMap(0, 0, H, W, 2, 2, 3, 3, 0.5, 0.5, 0.0, 0.0, g)
    }

    private fun gainMapOpcode(top: Int, left: Int, m: GainMap): ByteArray {
        val params = ByteBuffer.allocate(76 + m.gains.size * 4).order(ByteOrder.BIG_ENDIAN)
        params.putInt(top).putInt(left).putInt(H).putInt(W).putInt(0).putInt(1).putInt(2).putInt(2)
            .putInt(m.pointsV).putInt(m.pointsH).putDouble(m.spacingV).putDouble(m.spacingH).putDouble(m.originV).putDouble(m.originH).putInt(1)
        m.gains.forEach { params.putFloat(it) }
        val p = params.array()
        return ByteBuffer.allocate(16 + p.size).order(ByteOrder.BIG_ENDIAN).putInt(9).putInt(0x01030000).putInt(0).putInt(p.size).put(p).array()
    }

    private companion object {
        const val W = 96
        const val H = 72
        const val GREEN_EVEN = 10
        const val GREEN_ODD = 11
        const val RED_CORNER = 2.2f
        const val BLUE_CORNER = 1.6f
        const val GREEN_EVEN_CORNER = 1.8f
        const val GREEN_ODD_CORNER = 1.75f
        const val TELE_ILLUMINANT_2 = 24
    }
}
