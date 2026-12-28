package com.presetcam.domain

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.FaceTone
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RetouchStyle
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test
    fun slimBendsStraightLinesSmoothlyWithoutSteps() {
        val image = portrait(noise = 0f)
        // A vertical door edge in the background beside the jaw: dark left of x = 62, bright right.
        image.channels.forEach { ch -> for (y in 0 until size) for (x in 0 until size) if (!inOval(x, y)) ch.values[y * size + x] = if (x < 62) 0.1f else 0.9f }
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 0, slimFace = 100))
        fun edgeAt(y: Int): Float {
            for (x in 1 until 140) {
                val a = image.g[x - 1, y]
                val b = image.g[x, y]
                if (a < 0.5f && b >= 0.5f) return x - 1 + (0.5f - a) / (b - a)
            }
            return Float.NaN
        }
        val edges = (150 until 390).map { edgeAt(it) }
        assertTrue("edge lost", edges.none { it.isNaN() })
        val maxJump = edges.zipWithNext { a, b -> abs(b - a) }.max()
        assertTrue("door edge jumps $maxJump px between rows", maxJump < 0.6f)
        val curvature = edges.windowed(3) { (a, b, c) -> abs(a - 2 * b + c) }.max()
        assertTrue("door edge kinks by $curvature px", curvature < 0.25f)
    }

    @Test
    fun blemishesLeaveShadingAndPoresAlone() {
        val image = portrait(noise = 0.02f)
        // Broad shading down the left cheek: darker by 0.15 over 60 px. Not a spot.
        for (y in 0 until size) for (x in 0 until size) {
            val shade = 0.15f * (1f - Raster.smoothstep(80f, 140f, x.toFloat()))
            image.channels.forEach { it.values[y * size + x] -= shade }
        }
        val before = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 100, evenTone = 0, underEye = 0, eyes = 0, teeth = 0))
        assertEquals("shading kept", mean(before.g, 95, 220, 110, 260), mean(image.g, 95, 220, 110, 260), 0.01f)
        val poresBefore = stdDev(before.g, 160, 220, 200, 260)
        val poresAfter = stdDev(image.g, 160, 220, 200, 260)
        assertTrue("pore texture $poresBefore -> $poresAfter", poresAfter > poresBefore * 0.85f)
    }

    @Test
    fun eyeClarityNeverHalosOrGlows() {
        val image = portrait(noise = 0f)
        // Right half of each eye is a bright white, left half a dark iris: a hard edge.
        for (y in 0 until size) for (x in 0 until size) {
            val inLeft = abs(x - 150f) < 22f && abs(y - 170f) < 8f
            val inRight = abs(x - 250f) < 22f && abs(y - 170f) < 8f
            if (inLeft || inRight) {
                val v = if ((inLeft && x >= 150) || (inRight && x >= 250)) 0.75f else 0.15f
                image.channels.forEach { it.values[y * size + x] = v }
            }
        }
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 0).copy(eyes = 100))
        val row = (130 until 170).map { image.g[it, 170] }
        assertTrue("white glows to ${row.max()}", row.max() < 0.83f)
        assertTrue("iris crushed to ${row.min()}", row.min() > 0.11f)
        val pupil = (124 until 129).map { image.g[it, 170] }
        assertTrue("dark edge crushed to ${pupil.min()}", pupil.min() > 0.065f)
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

    @Test
    fun faceLightBrightensWithoutAnOrangeCast() {
        val image = portrait(noise = 0f)
        val before = floatArrayOf(image.r[200, 230], image.g[200, 230], image.b[200, 230])
        val region = FaceTone.FaceRegion.of(size, size, face().bounds, contours())
        FaceTone.faceLight(image, region, 1f)
        val after = floatArrayOf(image.r[200, 230], image.g[200, 230], image.b[200, 230])
        fun luma(c: FloatArray) = 0.299f * c[0] + 0.587f * c[1] + 0.114f * c[2]
        fun saturation(c: FloatArray) = (c.max() - c.min()) / c.max()
        assertTrue("brighter ${luma(before)} -> ${luma(after)}", luma(after) > luma(before) + 0.03f)
        assertTrue("saturation ${saturation(before)} -> ${saturation(after)}", saturation(after) <= saturation(before) + 0.005f)
    }

    @Test
    fun evenToneCalmsABlotchButKeepsTheLight() {
        val image = portrait(noise = 0f)
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            val dx = x - 140f
            val dy = y - 240f
            if (dx * dx + dy * dy < 64f) { image.r.values[i] += 0.06f; image.g.values[i] -= 0.02f }
            if (y > 250) image.channels.forEach { it.values[i] -= 0.08f }
        }
        val redBefore = image.r[140, 240] - image.g[140, 240]
        val shadowBefore = mean(image.g, 180, 280, 220, 300) - mean(image.g, 180, 200, 220, 230)
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 100, underEye = 0, eyes = 0, teeth = 0))
        val redAfter = image.r[140, 240] - image.g[140, 240]
        val shadowAfter = mean(image.g, 180, 280, 220, 300) - mean(image.g, 180, 200, 220, 230)
        assertTrue("blotch $redBefore -> $redAfter", redAfter < redBefore - 0.02f)
        assertEquals("light on the face stays", shadowBefore, shadowAfter, 0.01f)
    }

    @Test
    fun darkCirclesAreVisiblyLifted() {
        val image = portrait(noise = 0.01f)
        for (y in 182 until 198) for (x in 130 until 170) image.channels.forEach { it.values[y * size + x] -= 0.12f }
        val before = mean(image.g, 140, 186, 160, 194)
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 100, eyes = 0, teeth = 0))
        assertTrue("under-eye ${before} -> ${mean(image.g, 140, 186, 160, 194)}", mean(image.g, 140, 186, 160, 194) > before + 0.05f)
    }

    @Test
    fun largerEyesLeaveTheBrowsWhereTheyAre() {
        fun withBrows(): RgbImage = portrait(noise = 0f).also { img ->
            for (y in 135 until 145) for (x in 120 until 180) img.channels.forEach { it.values[y * size + x] = 0.15f }
        }
        val before = withBrows()
        val after = withBrows()
        RetouchEngine.retouch(after, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 0, enlargeEyes = 100))
        val browShift = (120 until 180).maxOf { x -> (128 until 152).maxOf { y -> abs(before.g[x, y] - after.g[x, y]) } }
        assertTrue("brows moved by $browShift", browShift < 0.08f)
    }

    @Test
    fun whiteningIsVisibleAtFullStrength() {
        val image = portrait(noise = 0f)
        val before = image.g[200, 307]
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 0, underEye = 0, eyes = 0, teeth = 100))
        assertTrue("teeth ${before} -> ${image.g[200, 307]}", image.g[200, 307] > before + 0.02f)
    }


    @Test
    fun glamStyleKeepsTheSkinsColour() {
        val image = portrait()
        fun saturation(img: RgbImage): Float {
            val r = mean(img.r, 110, 200, 150, 240); val g = mean(img.g, 110, 200, 150, 240); val b = mean(img.b, 110, 200, 150, 240)
            return (maxOf(r, g, b) - minOf(r, g, b)) / maxOf(r, g, b)
        }
        val before = saturation(image)
        RetouchEngine.retouch(image, face(), RetouchSettings.of(RetouchStyle.GLAM))
        assertEquals("skin saturation", before, saturation(image), 0.03f)
    }


    /** Real selfie, Dec 28: Skin tone at 100 turned the shine on a nose green-yellow. */
    @Test
    fun evenToneLeavesTheShineItsOwnColour() {
        val image = portrait(noise = 0f)
        for (y in 205 until 250) for (x in 194 until 206) {
            val i = y * size + x
            image.r.values[i] = 1f; image.g.values[i] = 0.9f; image.b.values[i] = 0.84f
        }
        val before = floatArrayOf(image.r[200, 228], image.g[200, 228], image.b[200, 228])
        RetouchEngine.retouch(image, face(), RetouchSettings(enabled = true, smoothing = 0, blemishes = 0, evenTone = 100, underEye = 0, eyes = 0, teeth = 0))
        val after = floatArrayOf(image.r[200, 228], image.g[200, 228], image.b[200, 228])
        assertEquals("shine red-green ${before.toList()} -> ${after.toList()}", before[0] - before[1], after[0] - after[1], 0.01f)
        assertEquals("shine green-blue ${before.toList()} -> ${after.toList()}", before[1] - before[2], after[1] - after[2], 0.01f)
    }

    /** Real selfie, Dec 28: Smooth flattened the nose's shine and the shade between the brows. */
    @Test
    fun smoothKeepsTheNoseAndEyesButOpensForeheadAndCheeks() {
        val open = RetouchEngine.openSkin(size, size, face(), contours(), 260f)
        assertTrue("nose ridge ${open[200, 225]}", open[200, 225] < 0.25f)
        assertTrue("under the eye ${open[150, 178]}", open[150, 178] < 0.25f)
        assertTrue("forehead above the brows ${open[200, 100]}", open[200, 100] > 0.6f)
        assertTrue("cheek ${open[125, 245]}", open[125, 245] > 0.6f)
    }
}
