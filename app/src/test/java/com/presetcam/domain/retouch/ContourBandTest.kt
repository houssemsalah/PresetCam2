package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ln
import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cheekbone hollow's shape, as the image reviewer judges it (IQ21, Dec 29): a slanted band whose
 * long axis is at least 1.6 times its short one and points at the mouth corner, not a round patch;
 * and over a beard the band moves up onto bare skin instead of dying at the beard line.
 */
class ContourBandTest {
    private val size = PortraitFixture.SIZE
    private val truth: Plane = PortraitFixture.ovalMask()

    private fun outline(nose: List<Pt>? = null): FaceContours {
        val base = PortraitFixture.contours().copy(oval = FaceContours.ellipse(Pt(200f, 210f), 165f, 190f, 0f, 36))
        return if (nose == null) base else base.copy(noseBottom = nose)
    }

    /** The fixture on a light wall; with [beard], every face pixel from row [BEARD_FROM] down is dark hair. */
    private fun portrait(beard: Boolean): RgbImage {
        val image = PortraitFixture.portrait()
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            val (r, g, b) = when {
                truth.values[i] <= 0f -> Triple(0.90f, 0.91f, 0.92f)
                beard && y >= BEARD_FROM -> Triple(0.13f, 0.11f, 0.10f)
                else -> continue
            }
            image.r.values[i] = r
            image.g.values[i] = g
            image.b.values[i] = b
        }
        return image
    }

    private fun stops(before: RgbImage, after: RgbImage): Plane = Plane(size, size, FloatArray(size * size) { i ->
        val b = ColorMath.toLinear(before.g.values[i])
        if (b < 1e-4f) 0f else ln(ColorMath.toLinear(after.g.values[i]) / b) / ln(2f)
    })

    private fun contoured(beard: Boolean, face: FaceContours = outline()): Pair<RgbImage, Plane> {
        val before = portrait(beard)
        val after = portrait(beard)
        val skin = Plane(size, size, FloatArray(size * size) { i -> if (beard && i / size >= BEARD_FROM) 0f else truth.values[i] })
        val hair = Plane(size, size, FloatArray(size * size) { i -> if (beard && i / size >= BEARD_FROM && truth.values[i] > 0f) 1f else 0f })
        PortraitTools.apply(after, FaceLandmarks(Box(35f, 20f, 365f, 400f), face), EditStep(EditTool.CONTOUR, 100), skin = PortraitTools.SkinParts(skin, null, hair))
        return before to stops(before, after)
    }

    /** The half-depth region around the deepest point in columns [x0] until [x1]. */
    private class Band(val peak: Float, val cx: Float, val cy: Float, val aspect: Float, val angle: Float)

    /**
     * The connected region around the deepest point in columns [x0] until [x1] where the shade is
     * deeper than [below] EV (negative), or than half the deepest when [below] is null.
     */
    private fun band(ev: Plane, x0: Int, x1: Int, below: Float? = null): Band {
        var best = 0f
        var start = -1
        val n = ev.width
        for (y in 0 until ev.height) for (x in x0 until x1) if (ev[x, y] < best) { best = ev[x, y]; start = y * n + x }
        check(start >= 0) { "no shade in columns $x0 until $x1" }
        val level = below ?: (best * 0.5f)
        val seen = BooleanArray(n * ev.height)
        val stack = ArrayDeque<Int>().apply { add(start) }
        seen[start] = true
        val region = ArrayList<Int>()
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            region += i
            val x = i % n
            val y = i / n
            for ((nx, ny) in listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1)) {
                if (nx !in x0 until x1 || ny !in 0 until ev.height) continue
                val j = ny * n + nx
                if (!seen[j] && ev.values[j] <= level) { seen[j] = true; stack.add(j) }
            }
        }
        val mx = region.sumOf { it % n }.toDouble() / region.size
        val my = region.sumOf { it / n }.toDouble() / region.size
        var sxx = 0.0
        var syy = 0.0
        var sxy = 0.0
        for (i in region) {
            val dx = i % n - mx
            val dy = i / n - my
            sxx += dx * dx
            syy += dy * dy
            sxy += dx * dy
        }
        val half = (sxx + syy) / 2
        val root = sqrt(((sxx - syy) / 2).let { it * it } + sxy * sxy)
        return Band(best, mx.toFloat(), my.toFloat(), sqrt((half + root) / (half - root)).toFloat(), (0.5 * atan2(2 * sxy, sxx - syy)).toFloat())
    }

    /** Angle in degrees, 0..90, between the band's long axis and the line from its centre to [to]. */
    private fun offAim(b: Band, to: Pt): Float {
        val aim = atan2(to.y - b.cy, to.x - b.cx)
        var d = Math.toDegrees((b.angle - aim).toDouble()).toFloat() % 180f
        if (d < 0f) d += 180f
        return if (d > 90f) 180f - d else d
    }

    private fun checkShape(name: String, ev: Plane, face: FaceContours) {
        val mouth = face.upperLipTop
        for ((side, cols, corner) in listOf(Triple("left", 0 until 200, mouth.first()), Triple("right", 200 until size, mouth.last()))) {
            val b = band(ev, cols.first, cols.last + 1)
            val off = offAim(b, corner)
            val at05 = band(ev, cols.first, cols.last + 1, -0.05f)
            val at10 = band(ev, cols.first, cols.last + 1, -0.10f)
            println("CONTOUR band $name $side: peak ${"%.3f".format(b.peak)} EV at (${b.cx.toInt()}, ${b.cy.toInt()}), long/short ${"%.2f".format(at05.aspect)} / ${"%.2f".format(at10.aspect)} / ${"%.2f".format(b.aspect)} (EV < -0.05 / < -0.10 / half), ${"%.0f".format(off)} deg off the mouth corner")
            for ((what, s) in listOf("EV < -0.05" to at05, "EV < -0.10" to at10, "half depth" to b)) {
                assertTrue("$name $side: the hollow is a round patch at $what, long/short ${s.aspect}", s.aspect >= 1.6f)
            }
            assertTrue("$name $side: the band points $off deg away from the mouth corner", off <= 20f)
        }
    }

    @Test
    fun theHollowIsASlantedBandAimedAtTheMouthCorner() {
        checkShape("straight", contoured(beard = false).second, outline())
        // About 30 degrees of turn (see ContourProofTest): both bands keep their slant.
        val turned = outline(listOf(Pt(270f, 255f), Pt(282f, 262f), Pt(294f, 255f)))
        checkShape("turned", contoured(beard = false, face = turned).second, turned)
    }

    @Test
    fun aBeardMovesTheHollowUpOntoBareSkin() {
        val bare = contoured(beard = false).second
        val (before, bearded) = contoured(beard = true)
        val width = outline().faceWidth
        for ((side, x0, x1) in listOf(Triple("left", 0, 200), Triple("right", 200, size))) {
            val clean = band(bare, x0, x1)
            val moved = band(bearded, x0, x1)
            val rise = clean.cy - moved.cy
            println("CONTOUR beard $side: peak ${"%.3f".format(moved.peak)} EV (bare face ${"%.3f".format(clean.peak)}), band ${"%.1f".format(rise)} px higher")
            assertTrue("$side: the hollow died at the beard line, ${moved.peak} vs ${clean.peak}", moved.peak <= clean.peak * 0.85f)
            assertTrue("$side: the hollow didn't move up, $rise px", rise > 0f)
            // It stays under the cheekbone, below the eyes (bottom edge at row 180). The lift is at
            // most 0.08 face widths; the band's visible centre rises a little more because the
            // beard's edge fade trims its lower half.
            assertTrue("$side: the hollow climbed to row ${moved.cy}, onto the cheekbone", moved.cy >= 180f + 0.12f * width)
        }
        // Nothing lands on the beard itself.
        var worst = 0f
        for (y in BEARD_FROM until size) for (x in 0 until size) {
            if (truth[x, y] > 0f && before.g.values[y * size + x] < 0.2f) worst = maxOf(worst, abs(bearded[x, y]))
        }
        println("CONTOUR beard: most change on beard pixels ${"%.4f".format(worst)} EV")
        assertTrue("the beard was shaded by $worst EV", worst < 0.005f)
    }

    /**
     * The face the image reviewer measured (IQ21 round 3, Dec 29), rebuilt from its outline only:
     * a head turned so the right cheek is the near, wide one, its mouth corner near the face's middle,
     * a moustache and beard from the mouth down and a dark sideburn beyond the right cheek, on a light
     * wall. Plain skin, no photo. On it round 3's near-cheek shade was an oval: long/short 1.42 at
     * EV < -0.05, 1.49 at < -0.10 and 1.53 at half depth on the photo.
     */
    private fun turnedFace(beard: Boolean = true): Triple<RgbImage, RgbImage, FaceLandmarks> {
        fun line(from: Pt, to: Pt, n: Int): List<Pt> = (0 until n).map { i -> from + (to - from) * (i / (n - 1f)) }
        val c = FaceContours(
            oval = FaceContours.ellipse(Pt(300f, 390f), 225f, 300f, 0f, 36),
            leftEye = FaceContours.ellipse(Pt(178f, 250f), 42f, 16f, -0.05f, 16),
            rightEye = FaceContours.ellipse(Pt(362f, 243f), 45f, 17f, 0.05f, 16),
            leftBrowTop = line(Pt(125f, 175f), Pt(240f, 150f), 5), leftBrowBottom = line(Pt(125f, 190f), Pt(240f, 168f), 5),
            rightBrowTop = line(Pt(290f, 135f), Pt(440f, 165f), 5), rightBrowBottom = line(Pt(290f, 152f), Pt(440f, 185f), 5),
            upperLipTop = line(Pt(170f, 425f), Pt(310f, 420f), 11), upperLipBottom = line(Pt(175f, 445f), Pt(305f, 440f), 9),
            lowerLipTop = line(Pt(175f, 448f), Pt(305f, 443f), 9), lowerLipBottom = line(Pt(175f, 475f), Pt(305f, 470f), 9),
        )
        val w = 650
        val h = 750
        val oval = Plane(w, h).also { Raster.fillPolygon(it, c.ovalPolygon(), 1f) }
        // Moustache and beard: from the cheeks beside the mouth down over the chin and jaw.
        val hair = Plane(w, h).also {
            if (beard) Raster.fillPolygon(
                it,
                listOf(
                    Pt(60f, 470f), Pt(120f, 470f), Pt(160f, 402f), Pt(200f, 360f), Pt(260f, 368f), Pt(300f, 398f), Pt(340f, 429f),
                    Pt(360f, 500f), Pt(440f, 503f), Pt(470f, 550f), Pt(540f, 520f), Pt(560f, 760f), Pt(40f, 760f),
                ),
                1f,
            )
        }
        val image = RgbImage.blank(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val sideburn = x in 500..580 && y in 200..440
            val (r, g, b) = when {
                oval.values[i] > 0f && hair.values[i] > 0f -> Triple(0.16f, 0.13f, 0.12f)
                oval.values[i] > 0f -> Triple(0.80f, 0.62f, 0.52f)
                sideburn -> Triple(0.14f, 0.12f, 0.11f)
                else -> Triple(0.88f, 0.89f, 0.90f)
            }
            image.r.values[i] = r
            image.g.values[i] = g
            image.b.values[i] = b
        }
        val after = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
        val face = FaceLandmarks(Box(75f, 90f, 525f, 690f), c)
        PortraitTools.apply(after, face, EditStep(EditTool.CONTOUR, 100))
        return Triple(image, after, face)
    }

    /** Stops of change, averaged over [r] pixels around, as the reviewer reads the shade (7 x 7 on a 450 px face). */
    private fun meanStops(before: RgbImage, after: RgbImage, r: Int): Plane {
        val w = before.r.width
        val h = before.r.height
        val raw = Plane(w, h, FloatArray(w * h) { i ->
            val b = ColorMath.toLinear(before.g.values[i])
            if (b < 1e-3f) 0f else ln(ColorMath.toLinear(after.g.values[i]) / b) / ln(2f)
        })
        return Plane(w, h, FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            var sum = 0f
            var count = 0
            for (yy in maxOf(0, y - r)..minOf(h - 1, y + r)) for (xx in maxOf(0, x - r)..minOf(w - 1, x + r)) {
                sum += raw.values[yy * w + xx]
                count++
            }
            sum / count
        })
    }

    @Test
    fun theNearCheekOfATurnedBeardedFaceIsABandNotAnOval() {
        val (before, after, face) = turnedFace()
        val ev = meanStops(before, after, 3)
        val corner = face.contours!!.upperLipTop.last()
        val half = band(ev, 300, 650)
        val at05 = band(ev, 300, 650, -0.05f)
        val at10 = band(ev, 300, 650, -0.10f)
        val off = offAim(half, corner)
        println(
            "CONTOUR near cheek, turned bearded face: peak ${"%.3f".format(half.peak)} EV, long/short ${"%.2f".format(at05.aspect)} / " +
                "${"%.2f".format(at10.aspect)} / ${"%.2f".format(half.aspect)} (EV < -0.05 / < -0.10 / half), axis " +
                "${"%.0f".format(Math.toDegrees(half.angle.toDouble()).let { if (it < 0) it + 180 else it })} deg, ${"%.0f".format(off)} deg off the mouth corner",
        )
        assertTrue("the near cheek's shade is ${half.peak} EV deep, not about 0.30", half.peak <= -0.28f && half.peak >= -0.32f)
        for ((what, b) in listOf("EV < -0.05" to at05, "EV < -0.10" to at10, "half depth" to half)) {
            assertTrue("the near cheek's shade is an oval at $what: long/short ${b.aspect}", b.aspect >= 1.6f)
        }
        assertTrue("the near cheek's band points $off deg away from the mouth corner", off <= 20f)
        // Nothing lands on the moustache or beard.
        var worst = 0f
        for (i in 0 until before.r.size) if (before.g.values[i] < 0.2f) worst = maxOf(worst, abs(after.g.values[i] - before.g.values[i]))
        println("CONTOUR near cheek, turned bearded face: most change on beard pixels ${"%.4f".format(worst)}")
        assertTrue("the beard was shaded by $worst", worst < 0.002f)
    }

    /**
     * Round 4 runs the near cheek's band further toward the mouth, so check where it ends on a
     * clean-shaven face: its visible end (a sixth of its depth) lands on the nasolabial fold, about
     * 0.04 face widths short of the mouth corner, and the corner itself is not shaded.
     */
    @Test
    fun theNearCheeksBandStopsAtTheNasolabialFold() {
        val (before, after, face) = turnedFace(beard = false)
        val ev = meanStops(before, after, 3)
        val c = face.contours!!
        val corner = c.upperLipTop.last()
        val w = before.r.width
        fun at(p: Pt) = ev.values[p.y.toInt() * w + p.x.toInt()]
        val peak = band(ev, 300, 650)
        val toCorner = Pt(corner.x - peak.cx, corner.y - peak.cy)
        val len = toCorner.length()
        val fold = Pt(corner.x - toCorner.x / len * FOLD_GAP * c.faceWidth, corner.y - toCorner.y / len * FOLD_GAP * c.faceWidth)
        val halfway = Pt(peak.cx + toCorner.x * 0.5f, peak.cy + toCorner.y * 0.5f)
        println(
            "CONTOUR clean turned face: peak ${"%.3f".format(peak.peak)} EV; halfway to the mouth corner ${"%.3f".format(at(halfway))}, " +
                "at the fold (${fold.x.toInt()}, ${fold.y.toInt()}) ${"%.3f".format(at(fold))}, at the corner ${"%.3f".format(at(corner))} EV",
        )
        assertTrue("the band stops short of the mouth: only ${at(halfway)} EV halfway to the corner", at(halfway) <= peak.peak * 0.4f)
        assertTrue("the band runs past the fold: ${at(fold)} EV there", at(fold) >= peak.peak / 6f - 0.01f)
        assertTrue("the mouth corner was shaded ${at(corner)} EV", abs(at(corner)) < 0.01f)
    }

    private companion object {
        /** The beard's top edge: a few rows below the bare face's band centre, so it would cut the band's lower half. */
        const val BEARD_FROM = 270

        /** Where the nasolabial fold crosses the band's line, in face widths short of the mouth corner. */
        const val FOLD_GAP = 0.04f
    }
}
