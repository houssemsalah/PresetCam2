package com.presetcam.domain.inpaint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class PoissonAndMaskTest {
    @Test
    fun `blend removes a constant colour shift and keeps texture`() {
        val base = InpaintTestImages.ramp(80, 80)
        val hole = HoleMask.disc(80, 80, 40f, 40f, 14f)
        val region = hole.dilated(4f)
        // Synth: the true texture, but 0.2 too bright everywhere in the region.
        val synth = base.copy()
        for (i in 0 until base.pixelCount) if (region.hole[i]) for (c in 0 until 3) synth.data[i * 3 + c] += 0.2f
        val out = PoissonBlender.blend(base, synth, region, hole)
        val err = InpaintTestImages.meanAbsError(out.image, base, hole)
        assertTrue("shift left after blend: $err", err < 0.01f)
        assertTrue(out.correction > 0.15f)
    }

    @Test
    fun `blend follows a brightness ramp across the hole`() {
        val base = InpaintTestImages.ramp(120, 60, seed = 5)
        val hole = HoleMask(120, 60)
        for (y in 15 until 45) for (x in 30 until 90) hole[x, y] = true
        val region = hole.dilated(4f)
        // Synth copied from a dark corner: flat and too dark.
        val synth = base.copy()
        for (i in 0 until base.pixelCount) if (region.hole[i]) for (c in 0 until 3) synth.data[i * 3 + c] = 0.2f
        val out = PoissonBlender.blend(base, synth, region, hole)
        // The middle of the hole should land near the ramp's value there.
        val mid = out.image.r(60, 30)
        assertEquals(base.r(60, 30), mid, 0.04f)
        // Left side darker than right, as in the photo.
        assertTrue(out.image.r(35, 30) < out.image.r(85, 30))
    }

    @Test
    fun `large regions use the coarse solve and still converge`() {
        val w = 360
        val h = 360
        val base = InpaintTestImages.ramp(w, h, seed = 9)
        val hole = HoleMask(w, h)
        for (y in 20 until 340) for (x in 20 until 340) hole[x, y] = true
        val region = hole.dilated(3f)
        val synth = base.copy()
        for (i in 0 until base.pixelCount) if (region.hole[i]) for (c in 0 until 3) synth.data[i * 3 + c] -= 0.15f
        val out = PoissonBlender.blend(base, synth, region, hole)
        val err = InpaintTestImages.meanAbsError(out.image, base, hole)
        assertTrue("coarse blend error $err", err < 0.02f)
    }

    @Test
    fun `distance transform matches brute force`() {
        val rnd = Random(3)
        val w = 23
        val h = 17
        val m = HoleMask(w, h, BooleanArray(w * h) { rnd.nextFloat() < 0.08f })
        val d = m.distanceToHole()
        for (y in 0 until h) for (x in 0 until w) {
            var best = Float.MAX_VALUE
            for (yy in 0 until h) for (xx in 0 until w) if (m[xx, yy]) {
                val dd = sqrt(((x - xx) * (x - xx) + (y - yy) * (y - yy)).toFloat())
                if (dd < best) best = dd
            }
            assertEquals(best, d[y * w + x], 1e-4f)
        }
    }

    @Test
    fun `dilating a dot gives a disc`() {
        val m = HoleMask(21, 21)
        m[10, 10] = true
        val d = m.dilated(5f)
        assertTrue(d[10, 5] && d[15, 10] && d[13, 14])
        assertTrue(!d[14, 14]) // corner of the square is outside the disc
    }

    @Test
    fun `feather alpha is one inside and fades to zero`() {
        val m = HoleMask.disc(40, 40, 20f, 20f, 5f)
        val a = m.featherAlpha(6f)
        assertEquals(1f, a[20 * 40 + 20], 0f)
        assertTrue(a[20 * 40 + 27] in 0.01f..0.99f)
        assertEquals(0f, a[20 * 40 + 35], 0f)
    }

    @Test
    fun `downsampled mask keeps any hole pixel`() {
        val m = HoleMask(8, 8)
        m[3, 3] = true
        val d = m.downsample(4)
        assertTrue(d[0, 0])
        assertEquals(1, d.holeCount)
        assertNull(HoleMask(4, 4).bounds())
        assertEquals(IntRect(3, 3, 4, 4), m.bounds())
    }

    @Test
    fun `argb round trip is exact`() {
        val rnd = Random(4)
        val px = IntArray(64) { (0xFF shl 24) or rnd.nextInt(0x1000000) }
        val back = InpaintImage.fromArgb(px, 8, 8).toArgb()
        for (i in px.indices) assertEquals(px[i], back[i])
        val crop = InpaintImage.fromArgbRegion(px, 8, IntRect(2, 3, 6, 7))
        assertEquals(px[3 * 8 + 2], crop.argbAt(0))
        assertTrue(abs(crop.width - 4) == 0)
    }
}
