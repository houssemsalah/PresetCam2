package com.presetcam.domain.retouch

import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.PortraitFixture.SIZE
import com.presetcam.domain.retouch.PortraitFixture.contours
import com.presetcam.domain.retouch.PortraitFixture.eyeCentroid
import com.presetcam.domain.retouch.PortraitFixture.portrait
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortraitExtrasTest {
    private val c = contours()
    private val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), c)
    private fun skin(image: RgbImage) = RetouchEngine.skinMask(image, face, c, c.faceWidth)

    private fun mean(p: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float =
        (y0 until y1).flatMap { y -> (x0 until x1).map { x -> p[x, y] } }.average().toFloat()

    private fun std(p: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        val v = (y0 until y1).flatMap { y -> (x0 until x1).map { x -> p[x, y] } }
        val m = v.average()
        return sqrt(v.sumOf { (it - m) * (it - m) } / v.size).toFloat()
    }

    private fun cr(image: RgbImage, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        val ycc = RetouchEngine.Ycc.of(image)
        return mean(ycc.cr, x0, y0, x1, y1)
    }

    private fun sameOutside(before: RgbImage, after: RgbImage, x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
        for (y in y0 until y1) for (x in x0 until x1) if (before.g[x, y] != after.g[x, y]) return false
        return true
    }

    // --- Makeup ----------------------------------------------------------------------------

    @Test
    fun makeupTintsTheLipsKeepsTheirLinesAndLeavesEyesAndBackground() {
        val pale = floatArrayOf(0.62f, 0.45f, 0.42f)
        val before = portrait(lipColour = pale)
        val full = portrait(lipColour = pale).also { Makeup.apply(it, c, skin(it), 1f) }
        val half = portrait(lipColour = pale).also { Makeup.apply(it, c, skin(it), 0.5f) }
        val crBefore = cr(before, 175, 292, 225, 298)
        val crFull = cr(full, 175, 292, 225, 298)
        val crHalf = cr(half, 175, 292, 225, 298)
        assertTrue("lip colour $crBefore → half $crHalf → full $crFull", crFull > crBefore + 0.025f && crHalf in crBefore + 0.01f..crFull - 0.005f)
        // Texture within each row: the lip's soft upper edge is a gradient, not texture.
        fun rowStd(p: Plane) = (292 until 298).map { y -> std(p, 175, y, 225, y + 1) }.average().toFloat()
        val texture = rowStd(full.g) / rowStd(before.g)
        assertTrue("lip texture kept: $texture", texture in 0.7f..1.3f)
        assertTrue("eyes stay put", (eyeCentroid(full) - eyeCentroid(before)).length() < 0.3f)
        assertTrue("background untouched", sameOutside(before, full, 0, 0, 40, SIZE))
    }

    @Test
    fun blushWarmsTheCheeksSoftly() {
        val before = portrait()
        val after = portrait().also { Makeup.blush(it, FaceFrame(c), skin(it), 1f, Makeup.Shade.ROSE) }
        // Visible but never a painted patch: see MakeupVisibleTest for the measured levels.
        val left = cr(after, 128, 250, 142, 260) - cr(before, 128, 250, 142, 260)
        assertTrue("blush on the cheek: $left", left in 0.01f..0.06f)
        assertEquals("nose untouched", cr(before, 195, 220, 205, 240), cr(after, 195, 220, 205, 240), 0.004f)
    }

    // --- Teeth -----------------------------------------------------------------------------

    /** Teeth in the mouth: bright and neutral, one stained tooth, one dark gap, dark mouth corners. */
    private fun smile(): RgbImage {
        val image = portrait()
        val random = Random(3)
        for (y in 302 until 314) for (x in 168 until 233) {
            val i = y * SIZE + x
            val n = (random.nextFloat() - 0.5f) * 0.02f
            val rgb = when {
                x < 175 || x > 226 -> floatArrayOf(0.12f, 0.08f, 0.08f)
                x in 199..200 -> floatArrayOf(0.28f, 0.27f, 0.26f)
                x in 208..217 -> floatArrayOf(0.66f, 0.6f, 0.42f)
                else -> floatArrayOf(0.86f, 0.84f, 0.78f)
            }
            image.r.values[i] = rgb[0] + n
            image.g.values[i] = rgb[1] + n
            image.b.values[i] = rgb[2] + n
        }
        return image
    }

    @Test
    fun teethCorrectionEvensAStainedToothAndNarrowsAGap() {
        val before = smile()
        val after = smile().also { assertTrue(TeethTools.correct(it, c, 1f)) }
        fun yellow(im: RgbImage) = mean(im.r, 209, 304, 217, 312) - mean(im.b, 209, 304, 217, 312)
        assertTrue("stain ${yellow(before)} → ${yellow(after)}", yellow(after) < yellow(before) * 0.6f)
        assertTrue("stained tooth brighter", mean(after.g, 209, 304, 217, 312) > mean(before.g, 209, 304, 217, 312) + 0.05f)
        assertTrue("gap lifted", mean(after.g, 199, 304, 201, 312) > mean(before.g, 199, 304, 201, 312) + 0.1f)
        assertEquals("mouth corner stays dark", mean(before.g, 169, 304, 173, 312), mean(after.g, 169, 304, 173, 312), 0.02f)
        assertEquals("lips untouched", mean(before.g, 175, 292, 225, 297), mean(after.g, 175, 292, 225, 297), 0.01f)
    }

    @Test
    fun teethCorrectionSkipsAClosedMouth() {
        assertFalse(TeethTools.correct(portrait(), c, 1f))
    }

    // --- Hair ------------------------------------------------------------------------------

    /** Dark, striped hair over the top of the head. */
    private fun withHair(): Pair<RgbImage, Plane> {
        val image = portrait()
        val mask = Plane(SIZE, SIZE)
        val oval = PortraitFixture.ovalMask()
        val random = Random(5)
        for (y in 5 until 110) for (x in 60 until 340) {
            val i = y * SIZE + x
            if (oval.values[i] > 0f && y > 60) continue
            val strand = if ((x / 3) % 2 == 0) 0.04f else -0.04f
            val v = 0.22f + strand + (random.nextFloat() - 0.5f) * 0.03f
            image.r.values[i] = v + 0.03f
            image.g.values[i] = v
            image.b.values[i] = v - 0.02f
            mask.values[i] = 1f
        }
        return image to mask
    }

    @Test
    fun hairGetsDefinitionAndGlossOnlyInsideTheHair() {
        val (before, mask) = withHair()
        val (after, _) = withHair()
        assertTrue(HairTools.enhance(after, c, face.bounds, 1f, mask))
        val contrast = std(after.g, 150, 20, 250, 50) / std(before.g, 150, 20, 250, 50)
        assertTrue("strand contrast $contrast", contrast in 1.15f..2f)
        assertTrue("skin and background untouched", sameOutside(before, after, 0, 150, SIZE, SIZE))
    }

    @Test
    fun hairWithoutAMaskFindsTheHairAndLeavesAPlainWall() {
        val (before, _) = withHair()
        val (after, _) = withHair()
        assertTrue(HairTools.enhance(after, c, face.bounds, 1f))
        assertTrue("hair changed", std(after.g, 150, 20, 250, 50) > std(before.g, 150, 20, 250, 50) * 1.08f)
        val estimate = HairTools.estimate(before, c, face.bounds)
        assertTrue("face not counted as hair", mean(estimate, 160, 200, 240, 260) < 0.02f)
    }

    // --- One tap ---------------------------------------------------------------------------

    @Test
    fun oneTapSmoothsARoughFaceMoreThanASmoothOneAndNeverReshapes() {
        val smooth = portrait()
        val rough = portrait().also { im ->
            val random = Random(9)
            for (i in 0 until im.g.size) {
                val n = (random.nextFloat() - 0.5f) * 0.12f
                im.r.values[i] += n
                im.g.values[i] += n
                im.b.values[i] += n
            }
        }
        val planSmooth = OneTapRetouch.analyse(smooth, c, skin(smooth), c.faceWidth)
        val planRough = OneTapRetouch.analyse(rough, c, skin(rough), c.faceWidth)
        assertTrue("rough ${planRough.strength(OneTapRetouch.SMOOTH)} vs smooth ${planSmooth.strength(OneTapRetouch.SMOOTH)}",
            planRough.strength(OneTapRetouch.SMOOTH) > planSmooth.strength(OneTapRetouch.SMOOTH) + 0.1f)
        val after = portrait()
        val result = PortraitTools.applyExtra(after, face, PortraitExtra.RETOUCH, 1f)
        assertTrue(result.applied)
        assertTrue("eyes stay put", (eyeCentroid(after) - eyeCentroid(smooth)).length() < 0.5f)
        assertEquals("jaw edge stays", PortraitFixture.leftEdge(smooth, 300), PortraitFixture.leftEdge(after, 300), 1f)
    }

    @Test
    fun oneTapHealsASpot() {
        val image = portrait()
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            if ((x - 240) * (x - 240) + (y - 240) * (y - 240) < 16) image.channels.forEach { it.values[y * SIZE + x] -= 0.12f }
        }
        val depthBefore = mean(image.g, 250, 235, 260, 245) - image.g[240, 240]
        PortraitTools.applyExtra(image, face, PortraitExtra.RETOUCH, 1f)
        val depthAfter = mean(image.g, 250, 235, 260, 245) - image.g[240, 240]
        assertTrue("spot $depthBefore → $depthAfter", depthAfter < depthBefore * 0.5f)
    }

    // --- Dispatch --------------------------------------------------------------------------

    @Test
    fun everyFaceToolRunsAndKeepsTheEyesInPlace() {
        val reference = eyeCentroid(portrait())
        PortraitExtra.entries.filter { !it.painted && it != PortraitExtra.TALLER && it != PortraitExtra.HAIR && it != PortraitExtra.TEETH_FIX }.forEach { extra ->
            listOf(1f, if (extra.bipolar) -1f else 0.5f).forEach { amount ->
                val image = portrait()
                val result = PortraitTools.applyExtra(image, face, extra, amount)
                assertTrue("${extra.label} at $amount: ${result.note}", result.applied)
                val moved = (eyeCentroid(image) - reference).length()
                val limit = if (extra == PortraitExtra.HEAD_SIZE) 25f else 0.6f
                assertTrue("${extra.label} at $amount moved the eye by $moved px", moved < limit)
            }
        }
    }

    @Test
    fun oneWayToolsIgnoreANegativeAmount() {
        assertFalse(PortraitTools.applyExtra(portrait(), face, PortraitExtra.NOSE, -0.5f).applied)
        assertFalse(PortraitTools.applyExtra(portrait(), face, PortraitExtra.MAKEUP, 0f).applied)
    }

    // --- Body ------------------------------------------------------------------------------

    /** A torso-coloured block in front of a striped wall, painted over by the user. */
    private fun body(): Triple<RgbImage, Plane, Plane> {
        val image = RgbImage.blank(SIZE, SIZE)
        val people = Plane(SIZE, SIZE)
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val i = y * SIZE + x
            val inBody = x in 140 until 260
            people.values[i] = if (inBody) 1f else 0f
            val v = if (inBody) 0.6f else if (PortraitFixture.isStripe(x)) 0.15f else 0.85f
            image.r.values[i] = v
            image.g.values[i] = v * 0.9f
            image.b.values[i] = v * 0.8f
        }
        val paint = Plane(SIZE, SIZE)
        for (y in 150 until 260) for (x in 135 until 265) paint.values[y * SIZE + x] = 1f
        return Triple(image, paint, people)
    }

    private fun bodyWidth(image: RgbImage, y: Int): Int = (0 until SIZE).count { x -> abs(image.r[x, y] - 0.6f) < 0.05f }

    @Test
    fun bodySlimNarrowsThePaintedPartAndLocksTheWall() {
        val (before, paint, people) = body()
        val (after, _, _) = body()
        assertTrue(BodyTuner.slimPainted(after, paint, 1f, people))
        val narrower = bodyWidth(before, 205) - bodyWidth(after, 205)
        assertTrue("waist narrower by $narrower px", narrower in 10..40)
        assertEquals("unpainted rows stay", bodyWidth(before, 20), bodyWidth(after, 20))
        for (y in 0 until SIZE) for (x in 0 until 120) assertEquals("wall at $x,$y", before.r[x, y], after.r[x, y], 0f)
    }

    @Test
    fun tallerStretchesOnlyBelowTheLine() {
        val (image, _, _) = body()
        val taller = BodyTuner.taller(image, 200, 1f)
        assertTrue("height ${taller.height}", taller.height in 410..425)
        for (y in 0 until 200 step 7) assertEquals(image.r[30, y], taller.r[30, y], 0f)
        assertEquals(SIZE, BodyTuner.taller(image, 200, 0f).height)
    }
}
