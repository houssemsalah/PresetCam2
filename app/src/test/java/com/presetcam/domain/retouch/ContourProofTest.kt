package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The proofs for Contour as rebuilt in 1.23.28 (supervisor's review of 1.23.27; design note
 * docs/design/contour-skin-gate.md), on the shared synthetic portrait with a plain light wall and
 * an outline a quarter wider than the skin. Each runs with the skin model's mask (the app's
 * normal path) and without it (the colour fallback, with the looser limits written here).
 *
 * 1. The wall beside the face: under 0.1% of its pixels move by more than 3 levels.
 * 2. A side-lit face (the far cheek three stops down, deep Rembrandt light): the shadow cheek's change in stops is
 *    within 25% of the lit cheek's. 1.23.27 switched the shadow cheek off.
 * 3. The silhouette: a ring 2% of the face wide inside the skin's edge changes at most half as
 *    much as the cheekbone hollow, so the face's outline does not darken against the wall.
 * 4. No pore print: the high-pass of the change in stops, at a 120th of the face, stays under 10%
 *    of its mean.
 */
class ContourProofTest {
    private val size = PortraitFixture.SIZE
    private val truth: Plane = PortraitFixture.ovalMask()
    private val width = PortraitFixture.contours().faceWidth

    private fun overshooting(): FaceContours =
        PortraitFixture.contours().copy(oval = FaceContours.ellipse(Pt(200f, 210f), 165f, 190f, 0f, 36))

    /** The fixture portrait on a plain light wall; [sideLit] shades the face from full light on the right to an eighth (three stops down) on the left. */
    private fun portrait(sideLit: Boolean): RgbImage {
        val image = PortraitFixture.portrait()
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (truth.values[i] <= 0f) {
                image.r.values[i] = 0.90f
                image.g.values[i] = 0.91f
                image.b.values[i] = 0.92f
                continue
            }
            if (!sideLit) continue
            val light = (0.125f + 0.875f * (x - 70f) / 260f).coerceIn(0.125f, 1f)
            for (ch in image.channels) ch.values[i] = ColorMath.toSrgb(ColorMath.toLinear(ch.values[i]) * light)
        }
        return image
    }

    private fun run(model: Boolean, sideLit: Boolean, amount: Int = 100): Pair<RgbImage, RgbImage> {
        val before = portrait(sideLit)
        val after = portrait(sideLit)
        val skin = if (model) PortraitTools.SkinParts(truth.copy(), null) else null
        PortraitTools.apply(after, FaceLandmarks(Box(35f, 20f, 365f, 400f), overshooting()), EditStep(EditTool.CONTOUR, amount), skin = skin)
        return before to after
    }

    /** Change in stops of the green channel, pixel by pixel. */
    private fun stops(before: RgbImage, after: RgbImage): Plane = Plane(size, size, FloatArray(size * size) { i ->
        val b = ColorMath.toLinear(before.g.values[i])
        val a = ColorMath.toLinear(after.g.values[i])
        if (b < 1e-4f) 0f else (ln(a / b) / ln(2f))
    })

    private fun mean(p: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        var s = 0.0
        var n = 0
        for (y in y0 until y1) for (x in x0 until x1) { s += p[x, y]; n++ }
        return (s / n).toFloat()
    }

    /**
     * Mean of [p] on the cheekbone hollow of one side: discs along the line from the outline by
     * the ear toward the mouth corner, 60% to 90% of the way along the hollow.
     */
    private fun hollow(p: Plane, left: Boolean): Float {
        // The fixture's skin edge at tragus height (eye line 170, mouth 307): a third of the way down.
        val y = 170f + 0.3f * (307.5f - 170f)
        val half = 130f * sqrt(1f - ((y - 210f) / 170f) * ((y - 210f) / 170f))
        val ear = if (left) Pt(200f - half, y) else Pt(200f + half, y)
        val corner = if (left) Pt(165f, 307f) else Pt(235f, 307f)
        val end = ear + (corner - ear) * 0.55f
        var s = 0.0
        var n = 0
        for (t in listOf(0.6f, 0.7f, 0.8f, 0.9f)) {
            val c = ear + (end - ear) * t
            for (dy in -4..4) for (dx in -4..4) if (dx * dx + dy * dy <= 16) { s += p[(c.x + dx).toInt(), (c.y + dy).toInt()]; n++ }
        }
        return (s / n).toFloat()
    }

    /** Distance in pixels to the edge of the true skin, inside it (0 outside). */
    private fun insideDistance(): Plane {
        val edge = ArrayList<Int>()
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val i = y * size + x
            if (truth.values[i] > 0f && (truth.values[i - 1] <= 0f || truth.values[i + 1] <= 0f || truth.values[i - size] <= 0f || truth.values[i + size] <= 0f)) edge += i
        }
        return Plane(size, size, FloatArray(size * size) { i ->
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

    private val inside by lazy { insideDistance() }

    @Test
    fun theWallBesideTheFaceStaysPut() {
        for (model in listOf(true, false)) for (sideLit in listOf(false, true)) {
            val (before, after) = run(model, sideLit)
            val near = Raster.boxBlur(truth, (width * 0.15f).toInt())
            var moved = 0
            var n = 0
            for (i in 0 until size * size) {
                if (truth.values[i] > 0f || near.values[i] <= 0f) continue
                n++
                var worst = 0f
                for (ch in 0 until 3) worst = max(worst, abs(after.channels[ch].values[i] - before.channels[ch].values[i]) * 255f)
                if (worst > 3f) moved++
            }
            val share = moved.toFloat() / n
            println("CONTOUR wall model=$model sideLit=$sideLit moved ${"%.4f".format(share * 100)}% of $n")
            assertTrue("model=$model sideLit=$sideLit: $moved of $n wall pixels moved by more than 3 levels", share < 0.001f)
        }
    }

    @Test
    fun aCheekInShadowGetsTheSameContourAsALitCheek() {
        for (model in listOf(true, false)) {
            val (before, after) = run(model, sideLit = true)
            val s = stops(before, after)
            val shadow = hollow(s, true)
            val lit = hollow(s, false)
            // Whatever the template, the face is symmetric: the whole shade on the shadow half
            // (sum of stops over its skin) must match the lit half's.
            var shadowSum = 0.0
            var litSum = 0.0
            for (y in 0 until size) for (x in 0 until size) {
                val i = y * size + x
                if (truth.values[i] <= 0f || s.values[i] >= 0f) continue
                if (x < 200) shadowSum += s.values[i] else if (x >= 200) litSum += s.values[i]
            }
            val halves = abs(shadowSum - litSum) / max(abs(shadowSum), abs(litSum))
            println("CONTOUR side-lit halves model=$model shadow ${"%.0f".format(shadowSum)} lit ${"%.0f".format(litSum)} gap ${"%.1f".format(halves * 100)}%")
            assertTrue("model=$model: shade over the shadow half $shadowSum, lit half $litSum (gap ${halves * 100}%)", halves <= (if (model) 0.25f else 0.35f))
            val gap = abs(shadow - lit) / max(abs(shadow), abs(lit))
            println("CONTOUR side-lit model=$model shadow ${"%.3f".format(shadow)} EV lit ${"%.3f".format(lit)} EV gap ${"%.1f".format(gap * 100)}%")
            // The sample spans 33-50% of the way from the ear, which in this fixture is 9-14% of
            // the face in from its edge; the shade may rise there at 0.025 EV per 1% of the face
            // from 4% in (the review's slope cap), so about 0.17 EV is all it can reach.
            assertTrue("model=$model: the lit cheek got no contour ($lit EV)", lit < -0.15f)
            val limit = if (model) 0.25f else 0.35f
            assertTrue("model=$model: shadow cheek $shadow EV, lit cheek $lit EV (gap ${gap * 100}%)", gap <= limit)
        }
    }

    @Test
    fun theSilhouetteDoesNotDarken() {
        for (model in listOf(true, false)) for (sideLit in listOf(false, true)) {
            val (before, after) = run(model, sideLit)
            val s = stops(before, after)
            var ring = 0.0
            var rn = 0
            for (i in 0 until size * size) {
                val d = inside.values[i]
                if (truth.values[i] <= 0f || d > width * 0.02f) continue
                ring += abs(s.values[i]); rn++
            }
            val ringMean = (ring / rn).toFloat()
            val hollow = (abs(hollow(s, true)) + abs(hollow(s, false))) / 2f
            println("CONTOUR ring model=$model sideLit=$sideLit ring ${"%.4f".format(ringMean)} EV hollow ${"%.4f".format(hollow)} EV")
            assertTrue("model=$model sideLit=$sideLit: ring $ringMean EV vs hollow $hollow EV", ringMean <= hollow * 0.5f)
        }
    }

    @Test
    fun theShadeCarriesNoPorePrint() {
        for (model in listOf(true, false)) for (sideLit in listOf(false, true)) {
            val (before, after) = run(model, sideLit)
            val s = stops(before, after)
            val r = max(1, (width / 120f).toInt())
            val low = Raster.boxBlur(s, r)
            val peak = s.values.maxOf { abs(it) }
            var hp = 0.0
            var level = 0.0
            var n = 0
            for (i in 0 until size * size) {
                if (truth.values[i] <= 0f || abs(low.values[i]) < peak * 0.25f) continue
                val d = s.values[i] - low.values[i]
                hp += d * d
                level += abs(low.values[i])
                n++
            }
            val ratio = (sqrt(hp / n) / (level / n)).toFloat()
            println("CONTOUR pore print model=$model sideLit=$sideLit hp/mean ${"%.3f".format(ratio)} over $n px")
            assertTrue("model=$model sideLit=$sideLit: shade high-pass is ${ratio * 100}% of its mean", ratio < 0.10f)
        }
    }

    @Test
    fun theNoteSaysWhichSkinPathRan() {
        val image = portrait(false)
        val face = FaceLandmarks(Box(35f, 20f, 365f, 400f), overshooting())
        val fallback = PortraitTools.apply(portrait(false), face, EditStep(EditTool.CONTOUR, 60))
        assertTrue(fallback.note.orEmpty(), fallback.note.orEmpty().contains("by colour"))
        val modelled = PortraitTools.apply(portrait(false), face, EditStep(EditTool.CONTOUR, 60), skin = PortraitTools.SkinParts(truth.copy(), null))
        assertEquals(null, modelled.note)
    }

    /**
     * Shiny skin: a highlight on the nose bridge, already near clipping (linear 0.85), is not
     * made louder by the light strip: its 99th-percentile luma rises at most 2 levels at 100.
     */
    @Test
    fun aShinyNoseIsNotLiftedFurther() {
        for (model in listOf(true, false)) {
            val before = portrait(false)
            val spot = ArrayList<Int>()
            for (y in 0 until size) for (x in 0 until size) {
                val dx = (x - 200f) / 9f
                val dy = (y - 225f) / 22f
                val k = kotlin.math.exp(-(dx * dx + dy * dy))
                if (k < 0.05f) continue
                val i = y * size + x
                if (k > 0.5f) spot += i
                for (ch in before.channels) {
                    val lin = ColorMath.toLinear(ch.values[i])
                    ch.values[i] = ColorMath.toSrgb(lin + (0.85f - lin) * k)
                }
            }
            val after = RgbImage(before.r.copy(), before.g.copy(), before.b.copy())
            val skin = if (model) PortraitTools.SkinParts(truth.copy(), null) else null
            PortraitTools.apply(after, FaceLandmarks(Box(35f, 20f, 365f, 400f), overshooting()), EditStep(EditTool.CONTOUR, 100), skin = skin)
            fun p99(img: RgbImage): Float = spot.map { i -> 255f * (0.299f * img.r.values[i] + 0.587f * img.g.values[i] + 0.114f * img.b.values[i]) }.sorted()[(spot.size * 0.99f).toInt().coerceAtMost(spot.size - 1)]
            val rise = p99(after) - p99(before)
            println("CONTOUR shine model=$model p99 ${"%.1f".format(p99(before))} -> ${"%.1f".format(p99(after))}")
            assertTrue("model=$model: shine p99 rose $rise levels", rise <= 2f)
        }
    }

    /**
     * A face turned about 30 degrees (the nose a quarter of the way toward the right edge of the
     * outline from the middle): the far cheek's band is narrowed and lightened by cos(yaw), the
     * near cheek keeps the full band.
     */
    @Test
    fun aTurnedFaceGetsALighterBandOnTheFarCheek() {
        val base = overshooting()
        // Outline centre x 200, half-width 165: the nose 82 px right makes the far half (right)
        // 83 px and the near half (left) 247 px, sin(yaw) = 0.5.
        val turned = base.copy(noseBottom = listOf(Pt(270f, 255f), Pt(282f, 262f), Pt(294f, 255f)))
        val skin = PortraitTools.SkinParts(truth.copy(), null)
        val before = portrait(false)
        val straight = RgbImage(before.r.copy(), before.g.copy(), before.b.copy())
        PortraitTools.apply(straight, FaceLandmarks(Box(35f, 20f, 365f, 400f), base), EditStep(EditTool.CONTOUR, 100), skin = skin)
        val after = RgbImage(before.r.copy(), before.g.copy(), before.b.copy())
        PortraitTools.apply(after, FaceLandmarks(Box(35f, 20f, 365f, 400f), turned), EditStep(EditTool.CONTOUR, 100), skin = PortraitTools.SkinParts(truth.copy(), null))
        val s0 = stops(before, straight)
        val s1 = stops(before, after)
        // The nose sets the band's height too (halfway to the nose base): compare peaks per half.
        fun peak(p: Plane, left: Boolean): Float {
            var best = 0f
            for (y in 150 until 300) for (x in (if (left) 60 until 200 else 200 until 340)) best = minOf(best, p[x, y])
            return best
        }
        val near = peak(s1, true)
        val far = peak(s1, false)
        println("CONTOUR turned near ${"%.3f".format(near)} far ${"%.3f".format(far)} straight ${"%.3f".format(peak(s0, true))}/${"%.3f".format(peak(s0, false))}")
        assertTrue("near cheek lost its band: $near", near < -0.2f)
        val ratio = far / near
        assertTrue("far/near band strength $ratio, expected about cos(30 deg) = 0.87", ratio in 0.78f..0.93f)
    }
}
