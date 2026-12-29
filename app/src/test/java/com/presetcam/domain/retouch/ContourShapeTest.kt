package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shape of Contour's shade, as the supervisor's and image-quality reviewer's second review of
 * 1.23.28 asked (board, Dec 28 21:50 and 23:30): the cheekbone hollow is a tapered soft shade, not
 * a painted stripe; the edge fades by what lies beyond the face; and the skin mask fits the pixels
 * after Slim and Upright.
 *
 * 1. Slope: nowhere on the face (away from the skin mask's own edge) does the change in stops at
 *    100 rise faster than 0.03 stops per 1% of the face width.
 * 2. No flat core, no blunt ends: along and across the hollow, the stretch within 90% of the peak
 *    is under half the stretch within 50% (a Gaussian gives 0.39; an even stripe 0.8 to 1).
 * 3. Edge fade: against the wall the outer 4% of the face is untouched; against hair (a sideburn)
 *    the shade reaches to 2% of the edge, so it gets to the ear.
 * 4. Slim 100 before Contour: with the skin mask read after Slim (what the editor does now), no
 *    wall pixel moves by more than 3 levels; with the mask of the unedited photo they did.
 * 5. Upright 10 degrees: the editor turns the photo after every step, so the turned result has no
 *    moved wall pixels either.
 */
class ContourShapeTest {

    private val size = PortraitFixture.SIZE
    private val truth: Plane = PortraitFixture.ovalMask()
    private val face = FaceLandmarks(Box(35f, 20f, 365f, 400f), PortraitFixture.contours().copy(oval = FaceContours.ellipse(Pt(200f, 210f), 165f, 190f, 0f, 36)))
    /** The face width Contour works with: the overshooting outline's, as the phone's outline often is. */
    private val width = face.contours!!.faceWidth

    /** The fixture on a plain light wall, with a dark sideburn beside the left cheek when [sideburn]. */
    private fun portrait(sideburn: Boolean = false): RgbImage {
        val image = PortraitFixture.portrait()
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (truth.values[i] > 0f) continue
            val hair = sideburn && isSideburn(x, y)
            image.r.values[i] = if (hair) 0.16f else 0.90f
            image.g.values[i] = if (hair) 0.12f else 0.91f
            image.b.values[i] = if (hair) 0.10f else 0.92f
        }
        return image
    }

    private fun isSideburn(x: Int, y: Int): Boolean = x < 200 && y in 175..255 && truth[x, y] <= 0f && x > 30

    private fun hairPlane(): Plane = Plane(size, size, FloatArray(size * size) { i -> if (isSideburn(i % size, i / size)) 1f else 0f })

    private fun stops(before: RgbImage, after: RgbImage): Plane = Plane(size, size, FloatArray(size * size) { i ->
        val b = ColorMath.toLinear(before.g.values[i])
        val a = ColorMath.toLinear(after.g.values[i])
        if (b < 1e-4f) 0f else (ln(a / b) / ln(2f))
    })

    private fun contoured(model: Boolean, sideburn: Boolean = false, skin: Plane = truth, start: RgbImage = portrait(sideburn), f: FaceLandmarks = face): RgbImage {
        val after = RgbImage(start.r.copy(), start.g.copy(), start.b.copy())
        val parts = if (model) PortraitTools.SkinParts(skin.copy(), null, if (sideburn) hairPlane() else null) else null
        PortraitTools.apply(after, f, EditStep(EditTool.CONTOUR, 100), skin = parts)
        return after
    }

    /** Distance in pixels to the edge of the true skin, inside it (0 outside). */
    private val inside: Plane by lazy {
        val edge = ArrayList<Int>()
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val i = y * size + x
            if (truth.values[i] > 0f && (truth.values[i - 1] <= 0f || truth.values[i + 1] <= 0f || truth.values[i - size] <= 0f || truth.values[i + size] <= 0f)) edge += i
        }
        Plane(size, size, FloatArray(size * size) { i ->
            if (truth.values[i] <= 0f) 0f else {
                val x = i % size
                val y = i / size
                var best = Float.MAX_VALUE
                for (e in edge) {
                    val dx = (e % size - x).toFloat()
                    val dy = (e / size - y).toFloat()
                    best = minOf(best, dx * dx + dy * dy)
                }
                sqrt(best)
            }
        })
    }

    @Test
    fun theShadeNeverRisesFasterThanTheCap() {
        for (model in listOf(true, false)) for (sideburn in listOf(false, true)) {
            val before = portrait(sideburn)
            // Over 1% of the face (3 px here): a ramp, not the colour gate's pixel-to-pixel
            // texture, which the pore-print proof measures.
            val s = Raster.boxBlur(stops(before, contoured(model, sideburn, start = before)), 1)
            // Inside: past the widest edge fade (10% of the face), where only the template shapes
            // the shade. In the fade: between the skin mask's own edge and there, reported apart.
            // Eyes, brows, nostrils and lips: the skin gate's own edges, edges in the photo. Reported apart.
            val skinG = before.g.values[size / 2 * size + 120]
            // The colour gate also cuts out the brows, eyes and lips by the landmarks, where a real
            // photo has its own edges (here the fixture draws no brows).
            val cut = Plane(size, size, FloatArray(size * size) { i ->
                if (truth.values[i] > 0f && abs(before.g.values[i] - skinG) > 0.05f) 1f else 0f
            })
            val c = face.contours!!
            listOf(
                FaceContours.scaled(c.leftEyePolygon(), 1.3f), FaceContours.scaled(c.rightEyePolygon(), 1.3f),
                FaceContours.scaled(c.leftBrowPolygon(), 1.2f), FaceContours.scaled(c.rightBrowPolygon(), 1.2f),
                FaceContours.scaled(c.lipsPolygon(), 1.1f),
            ).forEach { Raster.fillPolygon(cut, it, 1f) }
            val feature = Raster.boxBlur(cut, (width * 0.03f).toInt())
            val worst = FloatArray(4)
            val where = IntArray(4)
            for (y in 1 until size - 1) for (x in 1 until size - 1) {
                val i = y * size + x
                val d = inside.values[i]
                if (d < 2f) continue
                val gx = (s.values[i + 1] - s.values[i - 1]) * 0.5f
                val gy = (s.values[i + size] - s.values[i - size]) * 0.5f
                val perPercent = sqrt(gx * gx + gy * gy) * width * 0.01f
                val k = when {
                    !model && feature.values[i] > 0f -> 3
                    d >= width * 0.10f + 1f -> 0
                    sideburn && isSideburnSide(x, y) -> 2
                    else -> 1
                }
                if (perPercent > worst[k]) { worst[k] = perPercent; where[k] = i }
            }
            val names = listOf("inside", "wall fade", "hair fade", "at an eye, brow, nostril or lip")
            for (k in 0 until 4) println("CONTOUR slope model=$model sideburn=$sideburn ${names[k]} max ${"%.4f".format(worst[k])} EV per 1% face at (${where[k] % size}, ${where[k] / size})")
            assertTrue("model=$model sideburn=$sideburn: slope inside the face ${worst[0]} EV per 1% of the face", worst[0] <= 0.03f)
            assertTrue("model=$model sideburn=$sideburn: slope in the wall fade ${worst[1]} EV per 1% of the face", worst[1] <= 0.03f)
            assertTrue("model=$model sideburn=$sideburn: slope in the hair fade ${worst[2]} EV per 1% of the face", worst[2] <= 0.03f)
        }
    }

    /** Within the sideburn's reach on the left cheek (where the hair fade applies). */
    private fun isSideburnSide(x: Int, y: Int): Boolean = x < 200 && y in 165..265

    /** The shade's profile through its deepest point on the left cheek, along [dx], [dy]. */
    private fun profile(s: Plane, cx: Float, cy: Float, dx: Float, dy: Float): List<Float> =
        (-120..120).map { t -> -s.sample(cx + dx * t * 0.5f, cy + dy * t * 0.5f) }

    private fun shareNear(profile: List<Float>, peak: Float, level: Float): Int = profile.count { it >= peak * level }

    @Test
    fun theHollowHasNoFlatCoreAndTaperedEnds() {
        for (model in listOf(true, false)) {
            val before = portrait()
            val s = stops(before, contoured(model, start = before))
            // The deepest point on the left cheek, below the eyes and above the mouth.
            var best = 0f
            var bx = 0
            var by = 0
            for (y in 185 until 300) for (x in 60 until 190) if (s[x, y] < best) { best = s[x, y]; bx = x; by = y }
            // The hollow's line: from the face's edge at tragus height toward the mouth corner.
            val ear = Pt(70f, 211f)
            val corner = Pt(165f, 307f)
            val d = corner - ear
            val len = d.length()
            val ux = d.x / len
            val uy = d.y / len
            val along = profile(s, bx.toFloat(), by.toFloat(), ux, uy)
            val across = profile(s, bx.toFloat(), by.toFloat(), -uy, ux)
            val peak = -best
            for ((name, p) in listOf("along" to along, "across" to across)) {
                val core = shareNear(p, peak, 0.9f)
                val half = shareNear(p, peak, 0.5f)
                val ratio = core.toFloat() / half
                println("CONTOUR profile model=$model $name peak ${"%.3f".format(peak)} EV at ($bx, $by): within 90% ${core / 2f} px, within 50% ${half / 2f} px, ratio ${"%.2f".format(ratio)}")
                assertTrue("model=$model $name: within 90% of the peak $core of $half samples within 50% (a flat core)", ratio < 0.5f)
            }
            // Both ends fall away: the ends of each profile are under a fifth of the peak.
            for (p in listOf(along, across)) assertTrue("model=$model: an end holds ${p.first()} / ${p.last()} of peak $peak", p.first() < peak * 0.2f && p.last() < peak * 0.2f)
        }
    }

    @Test
    fun theEdgeFadesByWhatLiesBeyondTheFace() {
        for (model in listOf(true, false)) {
            val before = portrait(sideburn = true)
            val s = stops(before, contoured(model, sideburn = true, start = before))
            // At tragus height the left cheek meets the sideburn, the right one the wall.
            fun deepestAt(fromEdge: Float, left: Boolean): Float {
                var best = 0f
                for (y in 195 until 235) for (x in (if (left) 60 until 120 else 280 until 340)) {
                    val d = inside[x, y]
                    if (d <= 0f || abs(d - fromEdge * width) > 1.5f) continue
                    best = minOf(best, s[x, y])
                }
                return best
            }
            val hair10 = deepestAt(0.010f, true)
            val hair15 = deepestAt(0.015f, true)
            val wall3 = deepestAt(0.03f, false)
            val hair35 = deepestAt(0.035f, true)
            val wall35 = deepestAt(0.035f, false)
            println("CONTOUR edge model=$model hair side 1% ${"%.4f".format(hair10)} 1.5% ${"%.4f".format(hair15)} 3.5% ${"%.4f".format(hair35)} EV; wall side 3% ${"%.4f".format(wall3)} 3.5% ${"%.4f".format(wall35)} EV")
            assertTrue("model=$model: the wall side moved $wall3 EV at 3% of the face from its edge", abs(wall3) < 0.005f)
            assertTrue("model=$model: the hair side moved $hair10 EV at 1% of the face from its edge", abs(hair10) < 0.005f)
            assertTrue("model=$model: the hair side moved $hair15 EV at 1.5% of the face from its edge", abs(hair15) < 0.02f)
            assertTrue("model=$model: against hair the shade did not reach toward the ear ($hair35 EV at 3.5%)", hair35 < -0.02f)
            assertTrue("model=$model: hair side $hair35 should be deeper than wall side $wall35", hair35 < wall35 - 0.015f)
        }
    }

    /** Share of wall pixels (not skin in [skin]) near the face that move by more than 3 levels. */
    private fun wallMoved(before: RgbImage, after: RgbImage, skin: Plane): Float {
        val near = Raster.boxBlur(skin, (width * 0.15f).toInt())
        var moved = 0
        var n = 0
        for (i in 0 until size * size) {
            if (skin.values[i] > 0.02f || near.values[i] <= 0f) continue
            n++
            var worst = 0f
            for (ch in 0 until 3) worst = max(worst, abs(after.channels[ch].values[i] - before.channels[ch].values[i]) * 255f)
            if (worst > 3f) moved++
        }
        return moved.toFloat() / n
    }

    @Test
    fun afterSlimTheMaskFitsTheMovedJaw() {
        val c = face.contours!!
        val slimmed = portrait()
        assertTrue(FaceReshaper.slim(slimmed, c, 1f).moved)
        // What the skin model sees after Slim: the same warp on the skin.
        val maskImage = RgbImage(truth.copy(), truth.copy(), truth.copy())
        FaceReshaper.slim(maskImage, c, 1f)
        val skinAfter = Plane(size, size, FloatArray(size * size) { i -> if (maskImage.g.values[i] >= 0.5f) 1f else 0f })
        assertTrue("Slim 100 moved no skin", (0 until size * size).count { truth.values[it] > 0f && skinAfter.values[it] <= 0f } > 200)
        val fresh = contoured(true, skin = skinAfter, start = slimmed)
        val stale = contoured(true, skin = truth, start = slimmed)
        val freshShare = wallMoved(slimmed, fresh, skinAfter)
        val staleShare = wallMoved(slimmed, stale, skinAfter)
        println("CONTOUR after Slim 100: wall moved ${"%.3f".format(freshShare * 100)}% with the mask read after Slim, ${"%.3f".format(staleShare * 100)}% with the unedited photo's")
        assertEquals("wall pixels moved after Slim 100", 0f, freshShare, 0f)
        // The unedited photo's mask calls the wall the jaw left skin: that is what a stale key
        // feeds Contour. (The 4% fade happens to hide it here; the jaw shade on a body does not.)
        val staleWall = (0 until size * size).count { truth.values[it] >= 0.5f && skinAfter.values[it] <= 0f && maskImage.g.values[it] < 0.02f }
        println("CONTOUR after Slim 100: the unedited photo's mask calls $staleWall wall pixels skin")
        assertTrue("the unedited photo's mask should have called the wall skin", staleWall > 200)
        assertTrue(EditTool.SLIM.changesWhereSkinIs)
        for (t in listOf(EditTool.EYE_SIZE, EditTool.FIRM, EditTool.DOUBLE_CHIN, EditTool.NOSE, EditTool.FACE_VOLUME, EditTool.HEAD_SIZE, EditTool.BODY_SLIM, EditTool.AI_ERASE, EditTool.HEAL, EditTool.REMOVE)) assertTrue(t.name, t.changesWhereSkinIs)
        for (t in listOf(EditTool.CONTOUR, EditTool.SKIN_TONE, EditTool.EXPOSURE, EditTool.LENS_BLUR, EditTool.AI_UPSCALE_2X)) assertFalse(t.name, t.changesWhereSkinIs)
    }

    /** [p] turned by [degrees] about the centre, bilinear, edges clamped. */
    private fun turned(p: Plane, degrees: Float): Plane {
        val a = Math.toRadians(degrees.toDouble())
        val c = cos(a).toFloat()
        val sn = sin(a).toFloat()
        val m = size / 2f
        return Plane(size, size, FloatArray(size * size) { i ->
            val x = i % size + 0.5f - m
            val y = i / size + 0.5f - m
            p.sample(c * x + sn * y + m - 0.5f, -sn * x + c * y + m - 0.5f)
        })
    }

    @Test
    fun uprightTurnsTheFinishedPhotoSoTheWallStaysPut() {
        val before = portrait()
        val after = contoured(true, start = before)
        val turnedBefore = RgbImage(turned(before.r, 10f), turned(before.g, 10f), turned(before.b, 10f))
        val turnedAfter = RgbImage(turned(after.r, 10f), turned(after.g, 10f), turned(after.b, 10f))
        val skin = turned(truth, 10f)
        val share = wallMoved(turnedBefore, turnedAfter, skin)
        println("CONTOUR Upright 10 deg: wall moved ${"%.3f".format(share * 100)}%")
        assertEquals("wall pixels moved after Upright 10 degrees", 0f, share, 0f)
    }
}
