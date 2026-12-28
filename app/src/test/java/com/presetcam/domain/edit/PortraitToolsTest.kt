package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.FaceTone
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortraitToolsTest {
    private val size = 400
    private val skin = floatArrayOf(0.70f, 0.52f, 0.44f)

    private fun contours(dx: Float = 0f, dy: Float = 0f, widen: Float = 1f): FaceContours {
        fun line(from: Pt, to: Pt, n: Int): List<Pt> = (0 until n).map { i -> from + (to - from) * (i / (n - 1f)) }
        fun p(x: Float, y: Float) = Pt(x + dx, y + dy)
        return FaceContours(
            oval = FaceContours.ellipse(p(200f, 210f), 130f * widen, 170f, 0f, 36),
            leftEye = FaceContours.ellipse(p(150f, 170f), 25f, 10f, 0f, 16),
            rightEye = FaceContours.ellipse(p(250f, 170f), 25f, 10f, 0f, 16),
            leftBrowTop = line(p(120f, 135f), p(180f, 135f), 5),
            leftBrowBottom = line(p(120f, 145f), p(180f, 145f), 5),
            rightBrowTop = line(p(220f, 135f), p(280f, 135f), 5),
            rightBrowBottom = line(p(220f, 145f), p(280f, 145f), 5),
            upperLipTop = line(p(160f, 290f), p(240f, 290f), 11),
            upperLipBottom = line(p(165f, 300f), p(235f, 300f), 9),
            lowerLipTop = line(p(165f, 315f), p(235f, 315f), 9),
            lowerLipBottom = line(p(160f, 325f), p(240f, 325f), 9),
        )
    }

    private val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), contours())

    /** Skin with fine texture, dark eyes, a red patch on the left cheek, grey background. */
    private fun portrait(): RgbImage {
        val c = contours()
        val oval = Plane(size, size).also { Raster.fillPolygon(it, c.ovalPolygon(), 1f) }
        val eyes = Plane(size, size).also {
            Raster.fillPolygon(it, c.leftEyePolygon(), 1f)
            Raster.fillPolygon(it, c.rightEyePolygon(), 1f)
        }
        val image = RgbImage.blank(size, size)
        val random = Random(7)
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            val n = (random.nextFloat() - 0.5f) * 0.04f
            val red = if ((x - 130) * (x - 130) + (y - 240) * (y - 240) < 25 * 25) 0.10f else 0f
            val rgb = when {
                eyes.values[i] > 0f -> floatArrayOf(0.08f, 0.07f, 0.07f)
                oval.values[i] > 0f -> floatArrayOf(skin[0] + red, skin[1] - red * 0.4f, skin[2] - red * 0.3f)
                else -> floatArrayOf(0.4f, 0.45f, 0.5f)
            }
            image.r.values[i] = rgb[0] + n
            image.g.values[i] = rgb[1] + n
            image.b.values[i] = rgb[2] + n
        }
        return image
    }

    private fun mean(p: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float =
        (y0 until y1).flatMap { y -> (x0 until x1).map { x -> p[x, y] } }.average().toFloat()

    private fun std(p: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        val v = (y0 until y1).flatMap { y -> (x0 until x1).map { x -> p[x, y] } }
        val m = v.average()
        return sqrt(v.sumOf { (it - m) * (it - m) } / v.size).toFloat()
    }

    private fun eyeCentroid(image: RgbImage): Pt {
        var sx = 0f; var sy = 0f; var n = 0
        for (y in 140 until 200) for (x in 110 until 190) if (image.g[x, y] < 0.25f) { sx += x; sy += y; n++ }
        return Pt(sx / n, sy / n)
    }

    private fun redness(image: RgbImage, x0: Int, y0: Int, x1: Int, y1: Int): Float =
        mean(image.r, x0, y0, x1, y1) - mean(image.g, x0, y0, x1, y1)

    @Test
    fun rednessCalmsTheRedPatchAndLeavesEvenSkinAlone() {
        val before = portrait()
        val after = portrait()
        PortraitTools.apply(after, face, EditStep(EditTool.REDNESS, 100))
        val patchBefore = redness(before, 122, 232, 138, 248)
        val patchAfter = redness(after, 122, 232, 138, 248)
        assertTrue("patch $patchBefore → $patchAfter", patchAfter < patchBefore - 0.05f)
        assertEquals(redness(before, 250, 240, 270, 260), redness(after, 250, 240, 270, 260), 0.01f)
    }

    @Test
    fun faceLightBrightensTheFaceKeepsItsTextureAndLeavesTheBackground() {
        val before = portrait()
        val after = portrait()
        PortraitTools.apply(after, face, EditStep(EditTool.FACE_LIGHT, 100))
        val centreGain = mean(after.g, 185, 220, 215, 250) / mean(before.g, 185, 220, 215, 250)
        assertTrue("centre gain $centreGain", centreGain in 1.08f..1.35f)
        assertEquals(mean(before.g, 0, 0, 30, 30), mean(after.g, 0, 0, 30, 30), 1e-4f)
        val textureRatio = std(after.g, 185, 220, 215, 250) / std(before.g, 185, 220, 215, 250)
        assertTrue("texture ratio $textureRatio", textureRatio in 0.95f..1.4f)
    }

    @Test
    fun contourShadesTheCheekHollowsLightsTheCentreAndStaysSubtle() {
        val before = portrait()
        val after = portrait()
        PortraitTools.apply(after, face, EditStep(EditTool.CONTOUR, 100))
        // Under the cheekbones, on the line from the ear toward the mouth corner.
        val left = mean(after.g, 105, 247, 113, 255) / mean(before.g, 105, 247, 113, 255)
        val right = mean(after.g, 287, 247, 295, 255) / mean(before.g, 287, 247, 295, 255)
        val centre = mean(after.g, 195, 200, 205, 230) / mean(before.g, 195, 200, 205, 230)
        assertTrue("left hollow $left", left < 0.97f && left > 0.85f)
        assertTrue("right hollow $right", right < 0.97f && right > 0.85f)
        assertEquals("both hollows alike", left, right, 0.01f)
        assertTrue("centre $centre", centre > 1.01f && centre < 1.05f)
        assertEquals(mean(before.g, 360, 0, 400, 40), mean(after.g, 360, 0, 400, 40), 1e-5f)
    }

    @Test
    fun noPortraitToolMovesAFeature() {
        val reference = eyeCentroid(portrait())
        // Teeth fix and hair need teeth or hair in the photo, and body slim needs paint, so they're tested on their own.
        val needsMore = setOf(EditTool.TEETH_FIX, EditTool.HAIR, EditTool.BODY_SLIM)
        EditTool.entries.filter { it.kind == ToolKind.PORTRAIT && it !in needsMore }.forEach { tool ->
            val image = portrait()
            assertTrue(tool.name, PortraitTools.apply(image, face, EditStep(tool, 100)).applied)
            val moved = (eyeCentroid(image) - reference).length()
            assertTrue("${tool.label} moved the eye by $moved px", moved < 0.75f)
        }
    }

    @Test
    fun eyeSizeAndSlimMoveOnlyWhenAskedAndOnlyALittle() {
        val reference = eyeCentroid(portrait())
        val bigger = portrait()
        assertTrue(PortraitTools.apply(bigger, face, EditStep(EditTool.EYE_SIZE, 100)).applied)
        assertTrue("eyes stay centred", (eyeCentroid(bigger) - reference).length() < 2f)
        val slim = portrait()
        assertTrue(PortraitTools.apply(slim, face, EditStep(EditTool.SLIM, 100)).applied)
        assertEquals(mean(portrait().g, 0, 0, 30, 30), mean(slim.g, 0, 0, 30, 30), 1e-5f)
    }

    @Test
    fun paintedSmoothingOnlyChangesThePaintedSkin() {
        val before = portrait()
        val after = portrait()
        val paint = Plane(size, size)
        for (y in 220 until 280) for (x in 230 until 290) paint.values[y * size + x] = 1f
        val result = PortraitTools.applyPainted(after, paint, EditStep(EditTool.SKIN_SMOOTH, 100, mode = ToolMode.MANUAL), 260f)
        assertTrue(result.applied)
        val noiseBefore = std(before.g, 240, 230, 280, 270)
        val noiseAfter = std(after.g, 240, 230, 280, 270)
        assertTrue("painted noise $noiseBefore → $noiseAfter", noiseAfter < noiseBefore * 0.9f)
        assertEquals(std(before.g, 120, 200, 160, 230), std(after.g, 120, 200, 160, 230), 1e-6f)
        assertFalse(PortraitTools.applyPainted(portrait(), Plane(size, size), EditStep(EditTool.SKIN_SMOOTH, 100, mode = ToolMode.MANUAL), 260f).applied)
    }

    @Test
    fun paintedDarkCircleLiftBrightensOnlyWhatIsDarkerThanAround() {
        val image = portrait()
        for (y in 200 until 215) for (x in 230 until 270) {
            val i = y * size + x
            image.r.values[i] -= 0.15f; image.g.values[i] -= 0.15f; image.b.values[i] -= 0.12f
        }
        val darkBefore = mean(image.g, 235, 203, 265, 212)
        val paint = Plane(size, size)
        for (y in 196 until 219) for (x in 226 until 274) paint.values[y * size + x] = 1f
        PortraitTools.applyPainted(image, paint, EditStep(EditTool.DARK_CIRCLES, 100, mode = ToolMode.MANUAL), 260f)
        val darkAfter = mean(image.g, 235, 203, 265, 212)
        assertTrue("dark patch $darkBefore → $darkAfter", darkAfter > darkBefore + 0.06f)
    }

    @Test
    fun zeroIntensityAndMissingOutlinesChangeNothing() {
        val image = portrait()
        val copy = portrait()
        assertFalse(PortraitTools.apply(image, face, EditStep(EditTool.EYES, 0)).applied)
        val noOutline = FaceLandmarks(face.bounds, null)
        assertFalse(PortraitTools.apply(image, noOutline, EditStep(EditTool.CONTOUR, 80)).applied)
        assertEquals(0f, image.r.values.indices.maxOf { abs(image.r.values[it] - copy.r.values[it]) }, 0f)
    }

    @Test
    fun identityGuardPassesTheSameFaceAndCatchesMovedOrReshapedFeatures() {
        val same = IdentityGuard.compare(contours(), contours())
        assertTrue(same.passed)
        assertEquals(0f, same.faceMove, 1e-6f)

        val doubled = contours().let { c ->
            fun s(l: List<Pt>) = l.map { Pt(it.x * 2f, it.y * 2f) }
            FaceContours(s(c.oval), s(c.leftEye), s(c.rightEye), s(c.leftBrowTop), s(c.leftBrowBottom), s(c.rightBrowTop), s(c.rightBrowBottom), s(c.upperLipTop), s(c.upperLipBottom), s(c.lowerLipTop), s(c.lowerLipBottom))
        }
        assertTrue(IdentityGuard.compare(contours(), doubled, scale = 2f).passed)

        assertTrue("detector wobble of 1 px passes", IdentityGuard.compare(contours(), contours(dx = 1f, dy = -1f)).passed)
        assertFalse("features shifted 8% of face width", IdentityGuard.compare(contours(), contours(dx = 20f)).passed)
        assertFalse("face 8% wider", IdentityGuard.compare(contours(), contours(widen = 1.08f)).passed)
    }
}
