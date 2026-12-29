package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import kotlin.math.exp
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Image review of 1.23.28, PRE-SHOT-23 (his profile by a window): Skin tone dimmed the lit side
 * of his nose by 4.3 levels and his forehead by 3.2 (the top 5% of the skin's light, p99). The
 * daylight on the nose is cooler than the light on his cheek, so the lit side read as skin with
 * less melanin, and melanin was put back on it.
 *
 * Here a stripe of the fixture face, like the side of a nose, is lit by a brighter, cooler light.
 * At Skin tone 50 and 100 the stripe's brightest 5% must stay within 3 levels, while a pale patch
 * (less melanin) in even light and a brown blotch on the lit stripe must each still lose at least
 * 40% of what was planted.
 */
class SkinToneLitSideTest {
    private val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), PortraitFixture.contours())

    private fun sq(v: Float) = v * v

    /** How much of the cooler light falls on (x, y): a soft vertical stripe. */
    private fun light(x: Int, y: Int): Float =
        if (y < STRIPE_TOP || y > STRIPE_BOTTOM) 0f else exp(-sq((x - STRIPE_X) / STRIPE_SIGMA))

    private fun make(pale: Boolean, blotch: Boolean): RgbImage {
        val image = PortraitFixture.portrait()
        val random = Random(7)
        for (i in 0 until image.r.values.size) {
            val x = i % image.width
            val y = i / image.width
            val n = (random.nextFloat() - 0.5f) * 0.02f
            if (!PortraitFixture.isSkin(image, x, y)) continue
            var t = 0f
            if (pale) {
                val b = (sq(x - PALE_AT.x) + sq(y - PALE_AT.y)) / sq(SPOT_R)
                if (b < 1f) t -= SPOT * (1f - b)
            }
            if (blotch) {
                val b = (sq(x - BLOTCH_AT.x) + sq(y - BLOTCH_AT.y)) / sq(SPOT_R)
                if (b < 1f) t += SPOT * (1f - b)
            }
            val w = light(x, y)
            for (k in 0..2) {
                val skin = ColorMath.toLinear(PortraitFixture.SKIN[k]) * exp(t * SkinPigment.MELANIN[k]) * (1f + w * COOL_GAIN[k])
                image.channels[k].values[i] = (ColorMath.toSrgb(skin) + n).coerceIn(0f, 1f)
            }
        }
        return image
    }

    private fun luma(im: RgbImage, i: Int) = (0.299f * im.r.values[i] + 0.587f * im.g.values[i] + 0.114f * im.b.values[i]) * 255f

    private fun difference(a: RgbImage, b: RgbImage, at: Pt): Float {
        var sum = 0f
        for (y in at.y.toInt() - 2..at.y.toInt() + 2) for (x in at.x.toInt() - 2..at.x.toInt() + 2) {
            val i = y * a.width + x
            for (k in 0..2) sum += ColorMath.toLinear(a.channels[k].values[i]) - ColorMath.toLinear(b.channels[k].values[i])
        }
        return sum
    }

    @Test
    fun theLitSideKeepsItsLightAndSpotsAreStillEvened() {
        val clean = make(false, false)
        val unlit = PortraitFixture.portrait()
        val lit = (0 until clean.r.values.size).filter {
            val x = it % clean.width
            val y = it / clean.width
            light(x, y) > 0.8f && PortraitFixture.isSkin(unlit, x, y)
        }
        val level = { im: RgbImage -> lit.map { luma(im, it) }.average().toFloat() }
        for (amount in listOf(50, 100)) {
            val out = make(false, false)
            PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, amount))
            val dim = level(clean) - level(out)
            val left = { pale: Boolean, at: Pt ->
                val flawed = make(pale, !pale)
                val outFlawed = make(pale, !pale)
                PortraitTools.apply(outFlawed, face, EditStep(EditTool.SKIN_TONE, amount))
                difference(out, outFlawed, at) / difference(clean, flawed, at)
            }
            val paleLeft = left(true, PALE_AT)
            val blotchLeft = left(false, BLOTCH_AT)
            println("SKIN lit side $amount: lit side down %.1f levels, pale patch keeps %.0f%%, blotch on the lit side keeps %.0f%%".format(dim, paleLeft * 100, blotchLeft * 100))
            assertTrue("Skin tone $amount dimmed the lit side by %.1f levels".format(dim), dim <= 3f)
            assertTrue("Skin tone $amount: a pale patch keeps %.0f%%".format(paleLeft * 100), paleLeft <= 0.6f)
            assertTrue("Skin tone $amount: a blotch on the lit side keeps %.0f%%".format(blotchLeft * 100), blotchLeft <= 0.6f)
        }
    }

    private companion object {
        const val STRIPE_X = 150f
        const val STRIPE_SIGMA = 10f
        const val STRIPE_TOP = 150
        const val STRIPE_BOTTOM = 300
        /**
         * Extra light in linear RGB: brighter, and cooler than the light on the rest of the face.
         * Before the fix Skin tone 100 dimmed this stripe by 6.0 levels.
         */
        val COOL_GAIN = floatArrayOf(0.7f, 0.85f, 1.1f)
        const val SPOT = 0.25f
        const val SPOT_R = 6f
        val PALE_AT = Pt(250f, 260f)
        val BLOTCH_AT = Pt(150f, 220f)
    }
}
