package com.presetcam.domain.retouch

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
 * readings near clipping needs a proof on fair skin, whose red sits close to clipping everywhere.
 */
class SkinToneFairSkinTest {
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

    private companion object {
        val FAIR = floatArrayOf(0.95f, 0.80f, 0.72f)
    }
}
