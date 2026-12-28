package com.presetcam.domain.retouch

import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Second review of 1.23.26 (B2): at Skin tone 100 the shine on his nose turned speckled and
 * pitted; the fine detail there rose 2.14 to 2.54 levels (his photo). The fade over clipping was
 * read per pixel from the noisy photo, so neighbouring pixels got opposite fixes. Shine must keep
 * its own texture, and a brown blotch must still be evened.
 */
class SkinToneKeepsShineTest {
    private val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), PortraitFixture.contours())
    private val shineAt = Pt(200f, 225f)
    private val blotchAt = Pt(130f, 245f)
    private val paleAt = Pt(268f, 250f)

    private fun portrait(): RgbImage {
        val image = PortraitFixture.portrait()
        val random = Random(5)
        val oval = PortraitFixture.ovalMask()
        for (y in 0 until image.height) for (x in 0 until image.width) {
            val i = y * image.width + x
            if (oval.values[i] <= 0f) continue
            // A specular highlight: skin blended toward near white, with sensor noise, so the
            // brightest channel wanders in and out of clipping as on a real nose.
            val ds = (sq(x - shineAt.x) + sq(y - shineAt.y)) / sq(22f)
            val s = exp(-ds * ds)
            if (s > 0.02f) {
                val n = (random.nextFloat() - 0.5f) * 0.05f
                image.r.values[i] = (image.r.values[i] + s * (0.99f - image.r.values[i]) + n).coerceAtMost(1f)
                image.g.values[i] = (image.g.values[i] + s * (0.93f - image.g.values[i]) + n).coerceAtMost(1f)
                image.b.values[i] = (image.b.values[i] + s * (0.88f - image.b.values[i]) + n).coerceAtMost(1f)
            }
            // A brown blotch: extra melanin.
            val db = (sq(x - blotchAt.x) + sq(y - blotchAt.y)) / sq(9f)
            if (db < 1f) {
                val t = 0.25f * (1f - db)
                image.r.values[i] *= exp(t * SkinPigment.MELANIN[0])
                image.g.values[i] *= exp(t * SkinPigment.MELANIN[1])
                image.b.values[i] *= exp(t * SkinPigment.MELANIN[2])
            }
            // A paler patch: less melanin, well inside the fix's range.
            val dp = (sq(x - paleAt.x) + sq(y - paleAt.y)) / sq(9f)
            if (dp < 1f) {
                val t = -0.15f * (1f - dp)
                image.r.values[i] *= exp(t * SkinPigment.MELANIN[0])
                image.g.values[i] *= exp(t * SkinPigment.MELANIN[1])
                image.b.values[i] *= exp(t * SkinPigment.MELANIN[2])
            }
        }
        return image
    }

    private fun sq(v: Float) = v * v
    private fun luma(im: RgbImage, x: Int, y: Int) = 0.299f * im.r[x, y] + 0.587f * im.g[x, y] + 0.114f * im.b[x, y]

    /** Spread (levels) of each shine pixel's brightness around its 5x5 mean. */
    private fun shineDetail(src: RgbImage, im: RgbImage): Double {
        var s = 0.0
        var s2 = 0.0
        var n = 0
        for (y in 195..255) for (x in 170..230) {
            if (luma(src, x, y) < 0.82f) continue
            var m = 0f
            for (dy in -2..2) for (dx in -2..2) m += luma(im, x + dx, y + dy)
            val d = (luma(im, x, y) - m / 25f) * 255.0
            s += d
            s2 += d * d
            n++
        }
        assertTrue("the fixture has a shine ($n px)", n > 400)
        val mean = s / n
        return sqrt(s2 / n - mean * mean)
    }

    @Test
    fun theShineKeepsItsOwnTexture() {
        val src = portrait()
        val before = shineDetail(src, src)
        for (amount in listOf(50, 100)) {
            val out = portrait()
            PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, amount))
            val after = shineDetail(src, out)
            assertTrue(
                "Skin tone $amount added texture to the shine: %.2f to %.2f levels".format(before, after),
                after <= before * 1.02,
            )
        }
    }

    @Test
    fun aBrownBlotchIsStillEvened() {
        val src = portrait()
        val out = portrait()
        PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, 100))
        fun mean(im: RgbImage, cx: Int, cy: Int, r: Int): Float {
            var sum = 0f
            for (y in cy - r..cy + r) for (x in cx - r..cx + r) sum += luma(im, x, y)
            return sum / ((2 * r + 1) * (2 * r + 1))
        }
        fun gap(im: RgbImage): Float = mean(im, 105, 245, 3) - mean(im, blotchAt.x.toInt(), blotchAt.y.toInt(), 3)
        assertTrue("the blotch is darker than the skin", gap(src) > 0.04f)
        assertTrue("Skin tone 100 left %.3f of a %.3f blotch".format(gap(out), gap(src)), gap(out) < gap(src) * 0.5f)
    }

    /**
     * S3a (supervisor, 1.23.27 review): on his nose the shine's 99th-percentile brightness fell 5.3
     * levels at Skin tone 50 and 100, as melanin was put back into a highlight. Shine is light off
     * the surface, not missing pigment: it may move at most 3 levels.
     */
    @Test
    fun theShineKeepsItsBrightness() {
        val src = portrait()
        fun p99(im: RgbImage): Float {
            val v = ArrayList<Float>()
            for (y in 195..255) for (x in 170..230) if (luma(src, x, y) >= 0.82f) v += luma(im, x, y)
            v.sort()
            return v[((v.size - 1) * 0.99).toInt()] * 255f
        }
        for (amount in listOf(50, 100)) {
            val out = portrait()
            PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, amount))
            val drop = p99(src) - p99(out)
            assertTrue("Skin tone $amount dimmed the shine by %.1f levels".format(drop), drop <= 3f)
        }
    }

    @Test
    fun aPalerPatchIsStillEvened() {
        val src = portrait()
        val out = portrait()
        PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, 100))
        fun mean(im: RgbImage, cx: Int, cy: Int, r: Int): Float {
            var sum = 0f
            for (y in cy - r..cy + r) for (x in cx - r..cx + r) sum += luma(im, x, y)
            return sum / ((2 * r + 1) * (2 * r + 1))
        }
        fun gap(im: RgbImage): Float = mean(im, paleAt.x.toInt(), paleAt.y.toInt(), 3) - mean(im, 290, 250, 3)
        assertTrue("the patch is paler than the skin (%.3f)".format(gap(src)), gap(src) > 0.02f)
        assertTrue("Skin tone 100 left %.3f of a %.3f paler patch".format(gap(out), gap(src)), gap(out) < gap(src) * 0.5f)
    }

    /**
     * Supervisor on S3a (943d7ec): the shine guard read total brightness, so a paler patch at the
     * fix's limit sitting in a broadly lit zone of the cheek (1.10x) read about 1.28x and was
     * mostly held back. The guard now reads only the part of the difference that is not melanin.
     * Such a patch, at t = -0.25 on a wide 1.10x equal lift, must still be evened by at least half.
     */
    @Test
    fun aPalerPatchInABroadlyLitZoneIsStillEvened() {
        val at = Pt(255f, 205f)
        fun lit(): RgbImage {
            val image = portrait()
            for (y in 0 until image.height) for (x in 0 until image.width) {
                val i = y * image.width + x
                val dz = (sq(x - at.x) + sq(y - at.y)) / sq(45f)
                val zone = exp(kotlin.math.ln(1.10f) * exp(-dz))
                val dp = (sq(x - at.x) + sq(y - at.y)) / sq(8f)
                val t = if (dp < 1f) -0.25f * (1f - dp * dp) else 0f
                for (k in 0..2) {
                    val ch = image.channels[k]
                    ch.values[i] = (ch.values[i] * zone * exp(t * SkinPigment.MELANIN[k])).coerceAtMost(1f)
                }
            }
            return image
        }
        fun ring(im: RgbImage): Float {
            var sum = 0f
            var n = 0
            for (y in at.y.toInt() - 16..at.y.toInt() + 16) for (x in at.x.toInt() - 16..at.x.toInt() + 16) {
                val d = sqrt(sq(x - at.x) + sq(y - at.y))
                if (d in 12f..16f) { sum += luma(im, x, y); n++ }
            }
            return sum / n
        }
        fun core(im: RgbImage): Float {
            var sum = 0f
            for (y in at.y.toInt() - 2..at.y.toInt() + 2) for (x in at.x.toInt() - 2..at.x.toInt() + 2) sum += luma(im, x, y)
            return sum / 25f
        }
        val src = lit()
        val out = lit()
        PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, 100))
        val before = core(src) - ring(src)
        val after = core(out) - ring(out)
        println("SKIN pale in lit zone: gap %.4f -> %.4f".format(before, after))
        assertTrue("the patch is paler than the lit zone around it (%.3f)".format(before), before > 0.03f)
        assertTrue("Skin tone 100 left %.3f of a %.3f paler patch in a lit zone".format(after, before), after < before * 0.5f)
    }
}
