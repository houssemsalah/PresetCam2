package com.presetcam.domain.retouch

import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contour falls on skin only. The face outline the phone finds often reaches past the cheek and
 * jaw onto the wall beside them; 1.23.26 shaded that wall in a grey band with a hard edge
 * (second review B1, his own photo). Here the outline is a quarter wider than the skin, with a
 * light wall beside the face, and the wall between the skin and the outline must not move.
 */
class ContourStaysOnSkinTest {
    private val size = PortraitFixture.SIZE

    /** The fixture's features, with an outline wider and taller than the skin it was drawn from. */
    private fun overshooting(): FaceContours =
        PortraitFixture.contours().copy(oval = FaceContours.ellipse(Pt(200f, 210f), 165f, 190f, 0f, 36))

    /** The fixture portrait with a plain light wall instead of stripes. */
    private fun portrait(): RgbImage {
        val image = PortraitFixture.portrait()
        val skin = PortraitFixture.ovalMask()
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (skin.values[i] > 0f) continue
            image.r.values[i] = 0.90f
            image.g.values[i] = 0.91f
            image.b.values[i] = 0.92f
        }
        return image
    }

    /** Wall pixels inside the outline but at least [margin] px outside the skin. */
    private fun wallInsideOutline(margin: Int): BooleanArray {
        val skin = Raster.boxBlur(PortraitFixture.ovalMask(), margin)
        val outline = Plane(size, size).also { Raster.fillPolygon(it, overshooting().ovalPolygon(), 1f) }
        return BooleanArray(size * size) { i -> outline.values[i] > 0f && skin.values[i] <= 0f }
    }

    private fun run(amount: Int): Pair<RgbImage, RgbImage> {
        val before = portrait()
        val after = portrait()
        val c = overshooting()
        PortraitTools.apply(after, FaceLandmarks(Box(35f, 20f, 365f, 400f), c), EditStep(EditTool.CONTOUR, amount))
        return before to after
    }

    @Test
    fun theWallBesideTheFaceKeepsItsLevel() {
        for (amount in listOf(35, 100)) {
            val (before, after) = run(amount)
            val wall = wallInsideOutline(margin = 3)
            var worst = 0f
            var n = 0
            for (i in wall.indices) {
                if (!wall[i]) continue
                n++
                for (ch in 0 until 3) worst = max(worst, abs(after.channels[ch].values[i] - before.channels[ch].values[i]) * 255f)
            }
            assertTrue("only $n wall pixels inside the outline", n > 2000)
            assertTrue("Contour $amount moved the wall beside the face by $worst levels", worst < 1f)
        }
    }

    @Test
    fun theCheeksStillGetTheirShade() {
        val (before, after) = run(100)
        fun mean(img: RgbImage, x0: Int, y0: Int, x1: Int, y1: Int): Float {
            var s = 0f
            var n = 0
            for (y in y0 until y1) for (x in x0 until x1) { s += img.g[x, y]; n++ }
            return s / n
        }
        // The hollow under the cheekbone, inside the skin.
        val side = mean(after, 105, 247, 113, 255) / mean(before, 105, 247, 113, 255)
        assertTrue("cheek shade $side", side < 0.97f)
    }
}
