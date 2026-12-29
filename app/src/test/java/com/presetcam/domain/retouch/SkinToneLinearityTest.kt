package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Supervisor on Skin tone v12 (Dec 29): the fix must be linear in the blotch. The same brown
 * blotch (melanin under the white, in linear light) is planted on a linear-light shine and on
 * flat skin of the same colour; what is left of it, flawed result minus clean result in linear
 * light, must be the same share of what was planted in both places, within 10 points. The white
 * cancels in that difference, so the share reads the skin's own colour under the shine.
 */
class SkinToneLinearityTest {
    private val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), PortraitFixture.contours())

    private fun sq(v: Float) = v * v

    private fun make(blotches: Boolean): RgbImage {
        val image = PortraitFixture.portrait()
        val oval = PortraitFixture.ovalMask()
        val random = Random(9)
        for (i in 0 until image.r.values.size) {
            if (oval.values[i] <= 0f) continue
            val isSkin = abs(image.r.values[i] - PortraitFixture.SKIN[0]) < 0.03f &&
                abs(image.g.values[i] - PortraitFixture.SKIN[1]) < 0.03f &&
                abs(image.b.values[i] - PortraitFixture.SKIN[2]) < 0.03f
            if (!isSkin) continue
            val x = i % image.width
            val y = i / image.width
            val s = exp(-(sq(x - SHINE.x) + sq(y - SHINE.y)) / sq(22f))
            var t = 0f
            if (blotches) for (at in listOf(ON_SHINE, ON_FLAT)) {
                val d = (sq(x - at.x) + sq(y - at.y)) / sq(BLOTCH_R)
                if (d < 1f) t = BLOTCH * (1f - d)
            }
            val n = (random.nextFloat() - 0.5f) * 0.04f
            for (k in 0..2) {
                val skin = BODY[k] * exp(t * SkinPigment.MELANIN[k])
                image.channels[k].values[i] = (ColorMath.toSrgb(skin + WHITE * s) + n).coerceIn(0f, 1f)
            }
        }
        return image
    }

    /** Linear light difference a - b over the blotch's core, summed over channels. */
    private fun difference(a: RgbImage, b: RgbImage, at: Pt): Float {
        var sum = 0f
        for (y in at.y.toInt() - 3..at.y.toInt() + 3) for (x in at.x.toInt() - 3..at.x.toInt() + 3) {
            val i = y * a.width + x
            for (k in 0..2) sum += ColorMath.toLinear(a.channels[k].values[i]) - ColorMath.toLinear(b.channels[k].values[i])
        }
        return sum
    }

    @Test
    fun aBlotchOnTheShineLosesTheSameShareAsOnFlatSkin() {
        val clean = make(false)
        val flawed = make(true)
        for (amount in listOf(50, 100)) {
            val outClean = make(false)
            val outFlawed = make(true)
            PortraitTools.apply(outClean, face, EditStep(EditTool.SKIN_TONE, amount))
            PortraitTools.apply(outFlawed, face, EditStep(EditTool.SKIN_TONE, amount))
            val left = listOf(ON_SHINE, ON_FLAT).map { at -> difference(outClean, outFlawed, at) / difference(clean, flawed, at) }
            println("SKIN linearity $amount: left on the shine %.0f%%, on flat skin %.0f%%".format(left[0] * 100, left[1] * 100))
            assertTrue(
                "Skin tone $amount: a blotch on the shine keeps %.0f%%, on flat skin %.0f%%".format(left[0] * 100, left[1] * 100),
                abs(left[0] - left[1]) <= 0.10f,
            )
        }
    }

    private companion object {
        val BODY = floatArrayOf(0.62f, 0.38f, 0.27f)
        const val WHITE = 0.30f
        const val BLOTCH = 0.25f
        const val BLOTCH_R = 7f
        val SHINE = Pt(200f, 225f)
        val ON_SHINE = Pt(206f, 232f)
        val ON_FLAT = Pt(130f, 245f)
    }
}
