package com.presetcam.domain

import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.Plane
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.Raster
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RetouchStyle
import com.presetcam.domain.retouch.RgbImage
import com.presetcam.domain.retouch.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class RetouchEngineTest {
    private val size = 400
    private val skinColour = floatArrayOf(0.80f, 0.60f, 0.50f)
    private val teethColour = floatArrayOf(0.85f, 0.80f, 0.60f)
    private val leftEyeCenter = Pt(150f, 170f)
    private val rightEyeCenter = Pt(250f, 170f)

    private fun contours(): FaceContours {
        fun line(from: Pt, to: Pt, n: Int): List<Pt> = (0 until n).map { i -> from + (to - from) * (i / (n - 1f)) }
        return FaceContours(
            oval = FaceContours.ellipse(Pt(200f, 210f), 130f, 170f, 0f, 36),
            leftEye = FaceContours.ellipse(leftEyeCenter, 25f, 10f, 0f, 16),
            rightEye = FaceContours.ellipse(rightEyeCenter, 25f, 10f, 0f, 16),
            leftBrowTop = line(Pt(120f, 135f), Pt(180f, 135f), 5),
            leftBrowBottom = line(Pt(120f, 145f), Pt(180f, 145f), 5),
            rightBrowTop = line(Pt(220f, 135f), Pt(280f, 135f), 5),
            rightBrowBottom = line(Pt(220f, 145f), Pt(280f, 145f), 5),
            upperLipTop = line(Pt(160f, 290f), Pt(240f, 290f), 11),
            upperLipBottom = line(Pt(165f, 300f), Pt(235f, 300f), 9),
            lowerLipTop = line(Pt(165f, 315f), Pt(235f, 315f), 9),
            lowerLipBottom = line(Pt(160f, 325f), Pt(240f, 325f), 9),
        )
    }

    private fun face(): FaceLandmarks = FaceLandmarks(Box(70f, 40f, 330f, 380f), contours())

    /** Noisy skin, dark eyes, teeth in the mouth. */
    private fun portrait(noise: Float = 0.03f): RgbImage {
        val image = RgbImage.blank(size, size)
        val random = Random(42)
        val eyes = Plane(size, size)
        Raster.fillPolygon(eyes, contours().leftEyePolygon(), 1f)
        Raster.fillPolygon(eyes, contours().rightEyePolygon(), 1f)
        val mouth = Plane(size, size)
        Raster.fillPolygon(mouth, contours().mouthPolygon(), 1f)
        for (i in 0 until size * size) {
            val n = (random.nextFloat() - 0.5f) * 2f * noise * sqrt(3f)
            val colour = when {
                eyes.values[i] > 0f -> floatArrayOf(0.08f, 0.07f, 0.07f)
                mouth.values[i] > 0f -> teethColour
                else -> skinColour
            }
            image.r.values[i] = colour[0] + n
            image.g.values[i] = colour[1] + n
            image.b.values[i] = colour[2] + n
        }
        return image
    }

    private fun stdDev(plane: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        val values = (y0 until y1).flatMap { y -> (x0 until x1).map { x -> plane[x, y] } }
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size).toFloat()
    }

    private fun mean(plane: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float =
        (y0 until y1).flatMap { y -> (x0 until x1).map { x -> plane[x, y] } }.average().toFloat()

    private val onlySmoothing = RetouchSettings(enabled = true, smoothing = 80, texture = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 0)

    @Test
    fun disabledRetouchLeavesThePhotoUntouched() {
        val image = portrait()
        val before = image.r.values.copyOf()
        val result = RetouchEngine.retouch(image, face(), RetouchSettings(enabled = false))
        assertFalse(result.applied)
        assertTrue(before.contentEquals(image.r.values))
    }

    @Test
    fun smoothingFlattensSkinNoiseButNotTheEyes() {
        val image = portrait()
        val cheekBefore = stdDev(image.g, 110, 200, 150, 240)
        val eyeBefore = mean(image.g, 140, 167, 160, 173)
        RetouchEngine.retouch(image, face(), onlySmoothing)
        val cheekAfter = stdDev(image.g, 110, 200, 150, 240)
        assertTrue("cheek noise $cheekBefore -> $cheekAfter", cheekAfter < cheekBefore * 0.6f)
        assertEquals("eye must stay dark", eyeBefore, mean(image.g, 140, 167, 160, 173), 0.02f)
    }

    @Test
    fun textureSliderPutsPoreDetailBack() {
        val flat = portrait().also { RetouchEngine.retouch(it, face(), onlySmoothing) }
        val textured = portrait().also { RetouchEngine.retouch(it, face(), onlySmoothing.copy(texture = 100)) }
        assertTrue(stdDev(textured.g, 110, 200, 150, 240) > stdDev(flat.g, 110, 200, 150, 240) * 1.3f)
    }

    @Test
    fun blemishesAreFilledFromTheirSurroundings() {
        val image = portrait(noise = 0.005f)
        val spot = Pt(130f, 230f)
        for (y in 0 until size) for (x in 0 until size) {
            val d = sqrt((x - spot.x) * (x - spot.x) + (y - spot.y) * (y - spot.y))
            if (d < 5f) image.channels.forEach { it.values[y * size + x] -= 0.12f }
        }
        val depthBefore = mean(image.g, 140, 225, 150, 235) - image.g[130, 230]
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 100, evenTone = 0, underEye = 0, eyes = 0, teeth = 0))
        val depthAfter = mean(image.g, 140, 225, 150, 235) - image.g[130, 230]
        assertTrue("spot depth $depthBefore -> $depthAfter", depthAfter < depthBefore * 0.5f)
    }

    @Test
    fun teethLoseTheirYellowCast() {
        val image = portrait(noise = 0f)
        val yellowBefore = image.r[200, 307] - image.b[200, 307]
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 100))
        val yellowAfter = image.r[200, 307] - image.b[200, 307]
        assertTrue("yellow $yellowBefore -> $yellowAfter", yellowAfter < yellowBefore * 0.7f)
    }

    @Test
    fun enlargeEyesMakesTheDarkEyeWider() {
        fun darkWidth(image: RgbImage): Int = (100 until 200).count { x -> image.g[x, 170] < 0.3f }
        val image = portrait(noise = 0f)
        val before = darkWidth(image)
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 0, enlargeEyes = 100))
        assertTrue("eye width $before -> ${darkWidth(image)}", darkWidth(image) > before)
    }

    @Test
    fun slimFaceMovesTheJawInward() {
        val image = portrait(noise = 0f)
        // Background left of the jaw is black: the face edge on row 300 moves right when slimmed.
        image.channels.forEach { ch -> for (y in 0 until size) for (x in 0 until size) if (!inOval(x, y)) ch.values[y * size + x] = 0f }
        fun edge(img: RgbImage): Int = (0 until 200).first { x -> img.g[x, 300] > 0.3f }
        val before = edge(image)
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 0, slimFace = 100))
        assertTrue("jaw edge $before -> ${edge(image)}", edge(image) > before)
    }

    private fun inOval(x: Int, y: Int): Boolean {
        val dx = (x + 0.5f - 200f) / 130f
        val dy = (y + 0.5f - 210f) / 170f
        return dx * dx + dy * dy <= 1f
    }

    @Test
    fun skinLikelihoodAcceptsAllComplexionsAndRejectsSkyAndFoliage() {
        assertTrue(RetouchEngine.skinLikelihood(0.80f, 0.60f, 0.50f) > 0.5f)
        assertTrue(RetouchEngine.skinLikelihood(0.35f, 0.22f, 0.16f) > 0.5f)
        assertTrue(RetouchEngine.skinLikelihood(0.95f, 0.80f, 0.72f) > 0.3f)
        assertTrue(RetouchEngine.skinLikelihood(0.40f, 0.60f, 0.90f) < 0.05f)
        assertTrue(RetouchEngine.skinLikelihood(0.20f, 0.50f, 0.20f) < 0.05f)
    }

    @Test
    fun polygonFillMatchesTheEllipseArea() {
        val mask = Plane(200, 200)
        Raster.fillPolygon(mask, FaceContours.ellipse(Pt(100f, 100f), 60f, 40f, 0f, 64), 1f)
        val area = mask.values.count { it > 0f }
        assertEquals(PI * 60 * 40, area.toDouble(), PI * 60 * 40 * 0.03)
    }

    @Test
    fun guidedFilterKeepsHardEdgesWhileFlatteningNoise() {
        val random = Random(1)
        val plane = Plane(120, 60, FloatArray(120 * 60) { i -> (if (i % 120 < 60) 0.2f else 0.8f) + (random.nextFloat() - 0.5f) * 0.04f })
        val out = Raster.guidedFilter(plane, 8, 0.0004f, 2)
        assertTrue(out[30, 30] < 0.3f && out[90, 30] > 0.7f)
        assertTrue(abs(out[57, 30] - 0.2f) < 0.08f && abs(out[62, 30] - 0.8f) < 0.08f)
        assertTrue(stdDev(out, 10, 10, 50, 50) < stdDev(plane, 10, 10, 50, 50) * 0.6f)
    }

    @Test
    fun stylesSetTheSlidersButNeverTheFaceShape() {
        val custom = RetouchSettings(enabled = true, slimFace = 30, enlargeEyes = 20, style = RetouchStyle.CUSTOM)
        val glam = custom.withStyle(RetouchStyle.GLAM)
        assertEquals(RetouchStyle.GLAM, glam.style)
        assertEquals(30, glam.slimFace)
        assertEquals(20, glam.enlargeEyes)
        assertTrue(glam.smoothing > RetouchSettings.of(RetouchStyle.NATURAL).smoothing)
        RetouchStyle.entries.forEach { style ->
            assertEquals(0, RetouchSettings.of(style).slimFace)
            assertEquals(0, RetouchSettings.of(style).enlargeEyes)
        }
        assertEquals(100, RetouchSettings(smoothing = 250, teeth = -5).normalized().smoothing)
        assertEquals(0, RetouchSettings(teeth = -5).normalized().teeth)
    }

    @Test
    fun tinyFacesAreLeftAlone() {
        val image = portrait()
        val tiny = FaceLandmarks(Box(10f, 10f, 40f, 45f), null)
        val result = RetouchEngine.retouch(image, tiny, RetouchSettings.of(RetouchStyle.SOFT))
        assertFalse(result.applied)
    }
}
