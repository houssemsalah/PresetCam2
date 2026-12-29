package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Supervisor on Skin tone's shine guard (943d7ec/bc523e1): the guard that holds back paler
 * readings near clipping needs a proof on fair skin, whose red sits close to clipping everywhere,
 * and the shine split needs a proof on a physically made highlight: white light added in linear
 * light on top of the skin's own colour (the dichromatic model), not a blend toward white.
 */
class SkinToneFairAndSpecularTest {
    private val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), PortraitFixture.contours())

    private fun sq(v: Float) = v * v
    private fun luma(im: RgbImage, x: Int, y: Int) = 0.299f * im.r[x, y] + 0.587f * im.g[x, y] + 0.114f * im.b[x, y]

    /** The fixture portrait with its skin replaced by [skin] (sRGB) under the same noise. */
    private fun withSkin(skin: FloatArray, seed: Int): RgbImage {
        val image = PortraitFixture.portrait()
        val oval = PortraitFixture.ovalMask()
        val random = Random(seed)
        for (i in 0 until image.r.values.size) {
            if (oval.values[i] <= 0f) continue
            val isSkin = abs(image.r.values[i] - PortraitFixture.SKIN[0]) < 0.03f &&
                abs(image.g.values[i] - PortraitFixture.SKIN[1]) < 0.03f &&
                abs(image.b.values[i] - PortraitFixture.SKIN[2]) < 0.03f
            if (!isSkin) continue
            val n = (random.nextFloat() - 0.5f) * 0.04f
            for (k in 0..2) image.channels[k].values[i] = (skin[k] + n).coerceIn(0f, 1f)
        }
        return image
    }

    /** Puts [t] units of melanin (negative: less) into a cone of radius [r] at ([cx], [cy]). */
    private fun pigment(image: RgbImage, cx: Float, cy: Float, r: Float, t: Float) {
        for (y in (cy - r).toInt()..(cy + r).toInt()) for (x in (cx - r).toInt()..(cx + r).toInt()) {
            val d = (sq(x - cx) + sq(y - cy)) / sq(r)
            if (d >= 1f) continue
            val i = y * image.width + x
            for (k in 0..2) {
                val ch = image.channels[k]
                ch.values[i] = (ch.values[i] * exp(t * (1f - d) * SkinPigment.MELANIN[k])).coerceIn(0f, 1f)
            }
        }
    }

    private fun mean(im: RgbImage, cx: Int, cy: Int, r: Int): Float {
        var sum = 0f
        for (y in cy - r..cy + r) for (x in cx - r..cx + r) sum += luma(im, x, y)
        return sum / ((2 * r + 1) * (2 * r + 1))
    }

    private fun ring(im: RgbImage, cx: Int, cy: Int, from: Float, to: Float): Float {
        var sum = 0f
        var n = 0
        for (y in cy - to.toInt()..cy + to.toInt()) for (x in cx - to.toInt()..cx + to.toInt()) {
            val d = sqrt(sq((x - cx).toFloat()) + sq((y - cy).toFloat()))
            if (d in from..to) { sum += luma(im, x, y); n++ }
        }
        return sum / n
    }

    private fun evened(src: RgbImage, out: RgbImage, cx: Int, cy: Int): Float {
        val before = abs(mean(src, cx, cy, 2) - ring(src, cx, cy, 13f, 18f))
        val after = abs(mean(out, cx, cy, 2) - ring(out, cx, cy, 13f, 18f))
        return 1f - after / before
    }

    /** Fair skin (sRGB 0.95/0.80/0.72): a paler patch t = -0.15 takes red to about 0.994. */
    @Test
    fun aPalerPatchOnFairSkinIsEvened() {
        fun make() = withSkin(FAIR, 3).also {
            pigment(it, 268f, 250f, 9f, -0.15f)
            pigment(it, 130f, 245f, 9f, 0.25f)
        }
        val src = make()
        val out = make()
        PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, 100))
        val pale = evened(src, out, 268, 250)
        val blotch = evened(src, out, 130, 245)
        println("SKIN fair: pale patch evened %.0f%%, blotch %.0f%%".format(pale * 100, blotch * 100))
        assertTrue("fair skin: paler patch only %.0f%% evened".format(pale * 100), pale >= 0.5f)
        assertTrue("fair skin: blotch only %.0f%% evened".format(blotch * 100), blotch >= 0.5f)
    }

    /**
     * A specular highlight made in linear light: skin (0.62, 0.38, 0.27) linear plus up to 0.30
     * white, with sensor noise. The shine keeps its brightness and texture, and a brown blotch on
     * the shine (melanin in the skin under the white) is evened as on matte skin.
     */
    @Test
    fun aLinearLightSpecularKeepsItsShineAndItsBlotchIsEvened() {
        val at = Pt(200f, 225f)
        val blotchAt = Pt(206f, 232f)
        fun make(withBlotch: Boolean): RgbImage {
            val body = FloatArray(3) { ColorMath.toSrgb(SPECULAR_BODY[it]) }
            val image = withSkin(body, 9)
            val random = Random(13)
            for (y in 0 until image.height) for (x in 0 until image.width) {
                val i = y * image.width + x
                val s = exp(-(sq(x - at.x) + sq(y - at.y)) / sq(22f))
                if (s < 0.01f) continue
                val db = (sq(x - blotchAt.x) + sq(y - blotchAt.y)) / sq(7f)
                val t = if (withBlotch && db < 1f) 0.25f * (1f - db) else 0f
                val n = (random.nextFloat() - 0.5f) * 0.04f
                for (k in 0..2) {
                    val skin = ColorMath.toLinear(image.channels[k].values[i]) * exp(t * SkinPigment.MELANIN[k])
                    image.channels[k].values[i] = (ColorMath.toSrgb(skin + SPECULAR_WHITE * s) + n).coerceIn(0f, 1f)
                }
            }
            return image
        }
        val clean = make(false)
        fun p99(im: RgbImage): Float {
            val v = ArrayList<Float>()
            for (y in 195..255) for (x in 170..230) if (luma(clean, x, y) >= 0.82f) v += luma(im, x, y)
            v.sort()
            return v[((v.size - 1) * 0.99).toInt()] * 255f
        }
        fun detail(im: RgbImage): Double {
            var s = 0.0
            var s2 = 0.0
            var n = 0
            for (y in 195..255) for (x in 170..230) {
                if (luma(clean, x, y) < 0.82f) continue
                var m = 0f
                for (dy in -2..2) for (dx in -2..2) m += luma(im, x + dx, y + dy)
                val d = (luma(im, x, y) - m / 25f) * 255.0
                s += d
                s2 += d * d
                n++
            }
            assertTrue("the fixture has a shine ($n px)", n > 400)
            return sqrt(s2 / n - (s / n) * (s / n))
        }
        val before = p99(clean)
        val texture = detail(clean)
        for (amount in listOf(50, 100)) {
            val out = make(false)
            PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, amount))
            val drop = before - p99(out)
            val tex = detail(out)
            println("SKIN specular $amount: shine p99 drop %.2f levels, detail %.2f -> %.2f".format(drop, texture, tex))
            assertTrue("Skin tone $amount dimmed a linear-light shine by %.1f levels".format(drop), drop <= 3f)
            assertTrue("Skin tone $amount added texture to a linear-light shine: %.2f to %.2f".format(texture, tex), tex <= texture * 1.02)
        }
        // The blotch's own share, as the self-test reads it: flawed result minus clean result
        // against the planted difference.
        val flawed = make(true)
        val outClean = make(false)
        val outFlawed = make(true)
        PortraitTools.apply(outClean, face, EditStep(EditTool.SKIN_TONE, 100))
        PortraitTools.apply(outFlawed, face, EditStep(EditTool.SKIN_TONE, 100))
        var planted = 0f
        var left = 0f
        for (y in blotchAt.y.toInt() - 3..blotchAt.y.toInt() + 3) for (x in blotchAt.x.toInt() - 3..blotchAt.x.toInt() + 3) {
            planted += luma(clean, x, y) - luma(flawed, x, y)
            left += luma(outClean, x, y) - luma(outFlawed, x, y)
        }
        val removed = 1f - left / planted
        println("SKIN specular blotch on the shine: %.0f%% evened".format(removed * 100))
        assertTrue("the blotch on the shine is planted", planted > 0.5f)
        assertTrue("Skin tone 100 evened only %.0f%% of a blotch on a linear-light shine".format(removed * 100), removed >= 0.5f)
    }

    private companion object {
        val FAIR = floatArrayOf(0.95f, 0.80f, 0.72f)
        val SPECULAR_BODY = floatArrayOf(0.62f, 0.38f, 0.27f)
        const val SPECULAR_WHITE = 0.30f
    }
}
