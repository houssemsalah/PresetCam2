package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Image review of 1.23.28, PRE-SHOT-23 (his profile against a pale wall): Skin tone warmed and
 * darkened the wall beside his nose and beard (blue down up to 17 levels) and drew a warm, darker
 * rim along the nose's outline. The feathered skin mask reached past the face's edge, and the rim
 * light and edge pixels, pale and nearly colourless, read as skin with less melanin.
 *
 * Here the fixture face sits on a pale, slightly blue wall with rim light along its right side.
 * At Skin tone 50 and 100 the wall must stay within 2 levels, the rim within 3 levels in every
 * channel, and a brown blotch just inside the rim must still lose at least 40% of what was planted.
 */
class SkinToneOutlineTest {
    private val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), PortraitFixture.contours())
    private val centre = Pt(200f, 210f)

    /** Distance inside the oval's edge, in pixels, along the ray from its centre (negative outside). */
    private fun inside(x: Int, y: Int): Float {
        val dx = (x - centre.x) / RX
        val dy = (y - centre.y) / RY
        val r = sqrt(dx * dx + dy * dy)
        return (1f - r) * sqrt(sq(dx * RX) + sq(dy * RY)) / max(r, 1e-3f)
    }

    private fun sq(v: Float) = v * v

    private fun make(blotch: Boolean): RgbImage {
        val image = PortraitFixture.portrait()
        val oval = PortraitFixture.ovalMask()
        val random = Random(5)
        for (i in 0 until image.r.values.size) {
            val x = i % image.width
            val y = i / image.width
            val n = (random.nextFloat() - 0.5f) * 0.02f
            if (oval.values[i] <= 0f) {
                for (k in 0..2) image.channels[k].values[i] = (WALL[k] + n).coerceIn(0f, 1f)
                continue
            }
            if (!PortraitFixture.isSkin(image, x, y)) continue
            val d = inside(x, y)
            val rim = if (x > centre.x + 40f) exp(-sq(d / RIM_WIDTH)) * RIM else 0f
            var t = 0f
            if (blotch) {
                val b = (sq(x - BLOTCH_AT.x) + sq(y - BLOTCH_AT.y)) / sq(BLOTCH_R)
                if (b < 1f) t = BLOTCH * (1f - b)
            }
            for (k in 0..2) {
                val skin = ColorMath.toLinear(PortraitFixture.SKIN[k]) * exp(t * SkinPigment.MELANIN[k])
                image.channels[k].values[i] = (ColorMath.toSrgb(skin + rim) + n).coerceIn(0f, 1f)
            }
        }
        return image
    }

    private fun difference(a: RgbImage, b: RgbImage, at: Pt): Float {
        var sum = 0f
        for (y in at.y.toInt() - 2..at.y.toInt() + 2) for (x in at.x.toInt() - 2..at.x.toInt() + 2) {
            val i = y * a.width + x
            for (k in 0..2) sum += ColorMath.toLinear(a.channels[k].values[i]) - ColorMath.toLinear(b.channels[k].values[i])
        }
        return sum
    }

    @Test
    fun theWallAndTheRimLightStayAndABlotchByTheEdgeIsStillEvened() {
        val clean = make(false)
        val flawed = make(true)
        val oval = PortraitFixture.ovalMask()
        for (amount in listOf(50, 100)) {
            val out = make(false)
            PortraitTools.apply(out, face, EditStep(EditTool.SKIN_TONE, amount))
            var wall = 0f
            var rim = 0f
            for (i in 0 until out.r.values.size) {
                val x = i % out.width
                val y = i / out.width
                val change = (0..2).maxOf { abs(out.channels[it].values[i] - clean.channels[it].values[i]) } * 255f
                if (oval.values[i] <= 0f) wall = max(wall, change)
                else if (x > centre.x + 60f && inside(x, y) < RIM_WIDTH * 1.5f) rim = max(rim, change)
            }
            val outFlawed = make(true)
            PortraitTools.apply(outFlawed, face, EditStep(EditTool.SKIN_TONE, amount))
            val left = difference(out, outFlawed, BLOTCH_AT) / difference(clean, flawed, BLOTCH_AT)
            println("SKIN outline $amount: wall %.1f levels, rim %.1f levels, blotch by the edge keeps %.0f%%".format(wall, rim, left * 100))
            assertTrue("Skin tone $amount changed the wall by %.1f levels".format(wall), wall <= 2f)
            assertTrue("Skin tone $amount changed the rim light by %.1f levels".format(rim), rim <= 3f)
            assertTrue("Skin tone $amount: a blotch by the edge keeps %.0f%%".format(left * 100), left <= 0.6f)
        }
    }

    private companion object {
        const val RX = 130f
        const val RY = 170f
        val WALL = floatArrayOf(0.88f, 0.90f, 0.94f)
        const val RIM = 0.16f
        const val RIM_WIDTH = 5f
        const val BLOTCH = 0.25f
        const val BLOTCH_R = 6f
        val BLOTCH_AT = Pt(314f, 210f)
    }
}
