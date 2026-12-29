package com.presetcam.domain.retouch

import com.presetcam.domain.develop.EditState
import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.EditHistory
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.PortraitFixture.SIZE
import com.presetcam.domain.retouch.PortraitFixture.contours
import com.presetcam.domain.retouch.PortraitFixture.portrait
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The supervisor's changes to Makeup (review T2, Dec 29): one lipstick that suits fair, mid and
 * deep lips, an edge that follows the lip and not the outline, a blush that stays on a turned
 * cheek, a firm upper bound, and never on unless chosen. Colour differences are OKLab x100.
 */
class MakeupFitTest {
    private fun lab(img: RgbImage, i: Int): FloatArray = FloatArray(3).also {
        ColorMath.linearToOklab(ColorMath.srgbToLinearExact(img.r.values[i]), ColorMath.srgbToLinearExact(img.g.values[i]), ColorMath.srgbToLinearExact(img.b.values[i]), it)
    }

    private fun de(a: RgbImage, b: RgbImage, i: Int): Float {
        val p = lab(a, i)
        val q = lab(b, i)
        return 100f * sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2]))
    }

    private fun copy(img: RgbImage) = RgbImage(img.r.copy(), img.g.copy(), img.b.copy())

    private fun lipCore(x: Int, y: Int) = x in 180..220 && (y in 293..297 || y in 318..322)

    private fun meanLab(img: RgbImage, inside: (Int, Int) -> Boolean): FloatArray {
        val s = FloatArray(3)
        var n = 0
        for (y in 0 until SIZE) for (x in 0 until SIZE) if (inside(x, y)) { val l = lab(img, y * SIZE + x); for (k in 0..2) s[k] += l[k]; n++ }
        return FloatArray(3) { s[it] / n }
    }

    private fun meanDe(a: RgbImage, b: RgbImage, inside: (Int, Int) -> Boolean): Float {
        var s = 0f
        var n = 0
        for (y in 0 until SIZE) for (x in 0 until SIZE) if (inside(x, y)) { s += de(a, b, y * SIZE + x); n++ }
        return s / n
    }

    private class Depth(val name: String, val skin: FloatArray, val lip: FloatArray)

    private val depths = listOf(
        Depth("fair", floatArrayOf(0.93f, 0.78f, 0.70f), floatArrayOf(205 / 255f, 135 / 255f, 130 / 255f)),
        Depth("mid", floatArrayOf(0.78f, 0.58f, 0.46f), floatArrayOf(170 / 255f, 100 / 255f, 95 / 255f)),
        Depth("deep", floatArrayOf(0.42f, 0.28f, 0.21f), floatArrayOf(118 / 255f, 66 / 255f, 62 / 255f)),
    )

    @Test
    fun makeupIsNeverOnUntilChosen() {
        // Makeup runs only as an editor step the person adds (PortraitTools, MAKEUP); 45 is where
        // its slider starts once tapped. Nothing starts with it: a new edit has no steps, and the
        // camera's live Beauty settings have no lip or blush colour at all.
        assertTrue(EditState().steps.isEmpty())
        assertTrue(EditHistory().steps.isEmpty())
        assertEquals(45, PortraitExtra.MAKEUP.defaultIntensity)
        val names = RetouchSettings::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue("camera Beauty settings name no makeup: $names", names.none { it.contains("makeup") || it.contains("lip") || it.contains("blush") })
        // One-tap retouch (the only automatic portrait edit) leaves lip colour alone.
        val c = contours()
        val before = portrait()
        val after = copy(before)
        val face = FaceLandmarks(Box(70f, 40f, 330f, 380f), c)
        PortraitTools.applyExtra(after, face, PortraitExtra.RETOUCH, 1f)
        val b = meanLab(before, ::lipCore)
        val a = meanLab(after, ::lipCore)
        val cb = sqrt(b[1] * b[1] + b[2] * b[2])
        val ca = sqrt(a[1] * a[1] + a[2] * a[2])
        println("one-tap retouch on the lips: L ${b[0]} -> ${a[0]}, a ${b[1]} -> ${a[1]}, b ${b[2]} -> ${a[2]}")
        assertTrue("one-tap retouch adds no lip colour: chroma $cb -> $ca", ca <= cb + 0.004f)
    }

    @Test
    fun oneLipstickSuitsFairMidAndDeepLips() {
        val c = contours()
        val oval = PortraitFixture.ovalMask()
        val problems = ArrayList<String>()
        val out = HashMap<String, FloatArray>()
        val sat = HashMap<String, Float>()
        for (d in depths) for (amount in listOf(0.45f, 1f)) {
            val before = portrait(lipColour = d.lip, skin = d.skin)
            val after = copy(before)
            Makeup.apply(after, c, oval, amount)
            val b = meanLab(before, ::lipCore)
            val a = meanLab(after, ::lipCore)
            val chroma = sqrt(a[1] * a[1] + a[2] * a[2])
            val hue = Math.toDegrees(atan2(a[2], a[1]).toDouble())
            val moved = meanDe(before, after, ::lipCore)
            val tag = "${d.name} at ${(amount * 100).toInt()}"
            println("$tag: L ${b[0]} -> ${a[0]}, chroma $chroma, hue $hue, saturation ${chroma / a[0]}, moved $moved")
            if (a[0] > b[0] + 0.002f) problems += "$tag: lips lighter (${b[0]} -> ${a[0]}), a chalky lipstick"
            if (moved < 3f) problems += "$tag: moved only $moved"
            if (hue !in 0.0..35.0) problems += "$tag: hue $hue, not a rose"
            // In gamut with room: no channel crushed to 0 (the old fixed chroma gave G 24/255 on deep lips).
            for (y in 318..322) for (x in 180..220) {
                val i = y * SIZE + x
                if (minOf(after.r.values[i], after.g.values[i], after.b.values[i]) < 0.12f * a[0]) { problems += "$tag: a channel near 0 at ($x,$y)"; break }
            }
            if (amount == 1f) { out[d.name] = a; sat[d.name] = chroma / a[0] }
        }
        // Lightness order of the lips is kept, and the lipstick is as vivid relative to the lip on
        // every depth (chroma over lightness): neither neon on deep lips nor grey.
        if (!(out["fair"]!![0] > out["mid"]!![0] && out["mid"]!![0] > out["deep"]!![0])) problems += "lip lightness order lost"
        val mid = sat["mid"]!!
        for ((name, s) in sat) if (s !in 0.8f * mid..1.2f * mid) problems += "$name saturation $s vs mid $mid"
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun everyShadeStaysInGamutWithoutAHueFlip() {
        val c = contours()
        val oval = PortraitFixture.ovalMask()
        val problems = ArrayList<String>()
        for (d in depths) for (shade in Makeup.Shade.entries) {
            val before = portrait(lipColour = d.lip, skin = d.skin)
            val after = copy(before)
            Makeup.lips(after, c, FaceFrame(c), 1f, shade)
            val a = meanLab(after, ::lipCore)
            val hue = Math.toDegrees(atan2(a[2], a[1]).toDouble())
            val want = Math.toDegrees(atan2(shade.lipB, shade.lipA).toDouble())
            if (kotlin.math.abs(hue - want) > 12.0) problems += "${d.name} ${shade.label}: hue $hue, shade $want"
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun neverMoreThanAboutFourteenAtFull() {
        val c = contours()
        val oval = PortraitFixture.ovalMask()
        val lips = listOf(floatArrayOf(216 / 255f, 179 / 255f, 161 / 255f), floatArrayOf(240 / 255f, 200 / 255f, 188 / 255f)) + depths.map { it.lip }
        for (lip in lips) {
            val before = portrait(lipColour = lip)
            val after = copy(before)
            Makeup.apply(after, c, oval, 1f)
            val d = meanDe(before, after, ::lipCore)
            assertTrue("lip ${lip.toList()} moved $d at 100", d <= 14f)
        }
    }

    /** The fixture's lips drawn where they are, with the outline [grow] px wider (or narrower) than them. */
    private fun outline(grow: Float): FaceContours {
        val c = contours()
        fun up(p: List<Pt>) = p.map { Pt(it.x, it.y - grow) }
        fun dn(p: List<Pt>) = p.map { Pt(it.x, it.y + grow) }
        fun wide(p: List<Pt>) = p.mapIndexed { i, q -> if (i == 0) Pt(q.x - grow, q.y) else if (i == p.size - 1) Pt(q.x + grow, q.y) else q }
        return c.copy(upperLipTop = wide(up(c.upperLipTop)), lowerLipBottom = wide(dn(c.lowerLipBottom)), upperLipBottom = dn(c.upperLipBottom), lowerLipTop = up(c.lowerLipTop))
    }

    @Test
    fun theEdgeFollowsTheLipNotTheOutline() {
        val oval = PortraitFixture.ovalMask()
        val lipsDrawn = Plane(SIZE, SIZE).also { val c = contours(); Raster.fillPolygon(it, c.upperLipTop + c.upperLipBottom.reversed(), 1f); Raster.fillPolygon(it, c.lowerLipTop + c.lowerLipBottom.reversed(), 1f) }
        val near = Raster.maxFilter(lipsDrawn, 2)
        val problems = ArrayList<String>()
        for (grow in listOf(0f, 2.5f, -2.5f)) {
            val before = portrait(lipColour = floatArrayOf(170 / 255f, 100 / 255f, 95 / 255f), skin = floatArrayOf(0.78f, 0.58f, 0.46f))
            val after = copy(before)
            Makeup.lips(after, outline(grow), FaceFrame(contours()), 1f, Makeup.Shade.ROSE)
            val core = meanDe(before, after, ::lipCore)
            // Skin two pixels or more outside the drawn lips, around the mouth, gets no colour.
            var skinMax = 0f
            var at = ""
            for (y in 280..335) for (x in 150..250) {
                val i = y * SIZE + x
                if (near.values[i] <= 0f && de(before, after, i) > skinMax) { skinMax = de(before, after, i); at = "($x,$y)" }
            }
            // Lip pixels on the drawn lip's edge row.
            val edgeRow = meanDe(before, after) { x, y -> y == 324 && x in 175..225 }
            // Edge profile down the lower lip at x 200: fraction of the core's change.
            val prof = (318..330).map { y -> de(before, after, y * SIZE + 200) / core }
            val y90 = (318..330).last { prof[it - 318] >= 0.9f }
            val y10 = (318..330).firstOrNull { prof[it - 318] <= 0.1f } ?: 331
            val width = y10 - y90 - 1
            println("outline $grow: core $core, skin max $skinMax at $at, edge row $edgeRow, 90%..10% over $width px, profile ${prof.map { (it * 100).toInt() }}")
            if (skinMax > 0.5f) problems += "outline $grow: skin outside the lips moved $skinMax"
            // An outline drawn too narrow keeps the colour inside it; drawn true or too wide, the
            // lip's own edge row still takes it.
            if (grow >= 0f && edgeRow < 0.7f * core) problems += "outline $grow: the lip's own edge row moved $edgeRow of core $core"
            if (width > 1) problems += "outline $grow: the edge is soft over $width px"
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    /** Sub-pixel position where [p] crosses [level], or NaN. */
    private fun crossing(p: List<Float>, level: Float): Float {
        for (i in 0 until p.size - 1) {
            val a = p[i] - level
            val b = p[i + 1] - level
            if (a == 0f) return i.toFloat()
            if (a * b < 0f) return i + a / (a - b)
        }
        return Float.NaN
    }

    /**
     * A real lip edge is soft (about 4 px from 90% lip to 10% on his photos). The colour layer
     * must have that same softness, centred where the photo's edge is: a harder layer reads as a
     * cut-out sticker (image review of cb7a8d3: layer 10-90% 2.7 px against the photo's 4.3).
     */
    @Test
    fun theColourEdgeIsAsSoftAsThePhotosOwnLipEdge() {
        val lip = floatArrayOf(170 / 255f, 100 / 255f, 95 / 255f)
        val skin = floatArrayOf(0.78f, 0.58f, 0.46f)
        // The lip colour everywhere, and the bare face, blended by the matte below.
        val withLips = portrait(lipColour = lip, skin = lip)
        val bare = portrait(lipColour = skin, skin = skin)
        val drawn = Plane(SIZE, SIZE).also { val c = contours(); Raster.fillPolygon(it, c.upperLipTop + c.upperLipBottom.reversed(), 1f); Raster.fillPolygon(it, c.lowerLipTop + c.lowerLipBottom.reversed(), 1f) }
        val problems = ArrayList<String>()
        for (radius in listOf(1, 2)) {
            // The lip blended into the skin by a soft matte, as a lens and the lip's own shape draw it.
            val alpha = Raster.boxBlur(Raster.boxBlur(drawn, radius), radius)
            val before = copy(withLips)
            // Blended in linear light, as a lens blurs light.
            fun mix(a: Float, p: Float, q: Float) = ColorMath.linearToSrgbExact(a * ColorMath.srgbToLinearExact(p) + (1f - a) * ColorMath.srgbToLinearExact(q))
            for (i in 0 until SIZE * SIZE) {
                val a = alpha.values[i]
                before.r.values[i] = mix(a, withLips.r.values[i], bare.r.values[i])
                before.g.values[i] = mix(a, withLips.g.values[i], bare.g.values[i])
                before.b.values[i] = mix(a, withLips.b.values[i], bare.b.values[i])
            }
            for (grow in listOf(0f, 1.5f, -1.5f)) {
                val after = copy(before)
                Makeup.lips(after, outline(grow), FaceFrame(contours()), 1f, Makeup.Shade.ROSE)
                val core = meanDe(before, after) { x, y -> x in 180..220 && y in 318..320 }
                // The photo's own edge as the eye sees it: each pixel's colour distance from the bare
                // skin, as a share of the lip core's.
                val lipCoreFromSkin = meanDe(before, bare) { x, y -> x in 180..220 && y in 318..320 }
                // Down the lower lip at x 196..204: the photo's matte and the layer's share of the core.
                val photoW = ArrayList<Float>(); val layerW = ArrayList<Float>(); val shift = ArrayList<Float>()
                for (x in 196..204) {
                    val photo = (319..338).map { y -> de(before, bare, y * SIZE + x) / lipCoreFromSkin }
                    val layer = (319..338).map { y -> de(before, after, y * SIZE + x) / core }
                    photoW += crossing(photo, 0.1f) - crossing(photo, 0.9f)
                    layerW += crossing(layer, 0.1f) - crossing(layer, 0.9f)
                    shift += crossing(layer, 0.5f) - crossing(photo, 0.5f)
                }
                val pw = photoW.average().toFloat(); val lw = layerW.average().toFloat(); val sh = shift.average().toFloat()
                println("matte radius $radius, outline $grow: photo 10-90 ${"%.2f".format(pw)} px, colour 10-90 ${"%.2f".format(lw)} px, centre ${"%+.2f".format(sh)} px")
                if (lw.isNaN() || lw < 0.8f * pw || lw > 1.25f * pw) problems += "radius $radius outline $grow: colour edge ${"%.2f".format(lw)} px, photo ${"%.2f".format(pw)} px"
                if (sh.isNaN() || kotlin.math.abs(sh) > 0.75f) problems += "radius $radius outline $grow: colour edge centred ${"%+.2f".format(sh)} px from the photo's"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun anOpenMouthAndTeethInsideTheOutlineStayTheirColour() {
        val oval = PortraitFixture.ovalMask()
        val dark = floatArrayOf(0.16f, 0.06f, 0.06f)
        // The inner outline drawn 2.5 px too far into the lips: the dark gap reaches inside it.
        val c = contours().let { k -> k.copy(upperLipBottom = k.upperLipBottom.map { Pt(it.x, it.y + 2.5f) }, lowerLipTop = k.lowerLipTop.map { Pt(it.x, it.y - 2.5f) }) }
        val lip = floatArrayOf(170 / 255f, 100 / 255f, 95 / 255f)
        val before = portrait(lipColour = lip, mouthColour = dark)
        // Upper teeth showing along the upper lip's inner edge.
        for (y in 300..303) for (x in 185..215) { val i = y * SIZE + x; before.r.values[i] = 0.93f; before.g.values[i] = 0.90f; before.b.values[i] = 0.85f }
        val after = copy(before)
        Makeup.apply(after, c, oval, 1f)
        val core = meanDe(before, after) { x, y -> x in 180..220 && y in 318..322 }
        val gap = meanDe(before, after) { x, y -> x in 170..230 && y in 304..311 }
        val teeth = meanDe(before, after) { x, y -> x in 186..214 && y in 300..303 }
        println("core $core, dark gap $gap, teeth $teeth")
        assertTrue("dark mouth inside the outline moved $gap (lips $core)", gap < 0.25f * core)
        assertTrue("teeth moved $teeth (lips $core)", teeth < 0.25f * core)
    }

    /**
     * A head turned [degrees] to the side, the face an ellipsoid 95 px deep: features stand out
     * by their depth, so they move toward the far side and the far cheek narrows in the picture;
     * the outline is the ellipsoid's silhouette.
     */
    private fun turned(degrees: Float): FaceContours {
        val c = contours()
        val t = Math.toRadians(degrees.toDouble())
        fun yaw(p: Pt, depth: Float = 1f): Pt {
            val u = (p.x - 200f) / 130f
            val v = (p.y - 210f) / 170f
            val z = 95f * depth * sqrt(max(0f, 1f - u * u - v * v))
            return Pt((200f + (p.x - 200f) * cos(t) + z * sin(t)).toFloat(), p.y)
        }
        fun all(p: List<Pt>) = p.map { yaw(it) }
        return FaceContours(
            oval = c.oval.map { Pt((200f + (it.x - 200f) / 130f * sqrt(130.0 * 130.0 * cos(t) * cos(t) + 95.0 * 95.0 * sin(t) * sin(t))).toFloat(), it.y) },
            leftEye = all(c.leftEye), rightEye = all(c.rightEye),
            leftBrowTop = all(c.leftBrowTop), leftBrowBottom = all(c.leftBrowBottom),
            rightBrowTop = all(c.rightBrowTop), rightBrowBottom = all(c.rightBrowBottom),
            upperLipTop = all(c.upperLipTop), upperLipBottom = all(c.upperLipBottom),
            lowerLipTop = all(c.lowerLipTop), lowerLipBottom = all(c.lowerLipBottom),
        )
    }

    @Test
    fun blushStaysOnTheCheeksOfATurnedHead() {
        val problems = ArrayList<String>()
        for (deg in listOf(30f, 45f)) {
            val c = turned(deg)
            val ovalMask = Plane(SIZE, SIZE).also { Raster.fillPolygon(it, c.ovalPolygon(), 1f) }
            val ovalWide = Raster.maxFilter(ovalMask, 3)
            val leftEdge = c.oval.minOf { it.x }
            // The near side is the left of the picture (features moved right); its ear shows there.
            val ear = { x: Int, y: Int -> x.toFloat() in leftEdge - 22f..leftEdge - 2f && y in 180..270 }
            val before = portrait(withNostrils = false, c = c, ear = ear)
            val face = FaceLandmarks(Box(c.oval.minOf { it.x }, c.oval.minOf { it.y }, c.oval.maxOf { it.x }, c.oval.maxOf { it.y }), c)
            val skin = RetouchEngine.skinMask(before, face, c, c.faceWidth)
            val after = copy(before)
            Makeup.blush(after, FaceFrame(c), skin, 1f, Makeup.Shade.ROSE)
            var outside = 0f
            var earMax = 0f
            val f = FaceFrame(c)
            // Blush mass per side (split at the mouth's centre line) and its centre.
            val mid = f.side(f.mouth)
            val sum = DoubleArray(2); val sx = DoubleArray(2); var peak = FloatArray(2)
            for (y in 0 until SIZE) for (x in 0 until SIZE) {
                val i = y * SIZE + x
                val d = de(before, after, i)
                if (ovalWide.values[i] <= 0f) outside = max(outside, d)
                if (ear(x, y)) earMax = max(earMax, d)
                if (d > 0.3f && ovalMask.values[i] > 0f) {
                    val s = if (f.side(Pt(x + 0.5f, y + 0.5f)) < mid) 0 else 1
                    sum[s] += d.toDouble(); sx[s] += d.toDouble() * (x + 0.5f); peak[s] = max(peak[s], d)
                }
            }
            val nearX = sx[0] / sum[0]
            val farX = sx[1] / sum[1]
            val farEdge = c.oval.maxOf { it.x }
            val farEye = c.rightEyeCenter.x
            val mouthX = f.mouth.x
            println("turn $deg: outside $outside, ear $earMax, near peak ${peak[0]} at x $nearX (edge $leftEdge, eye ${c.leftEyeCenter.x}), far peak ${peak[1]} at x $farX (mouth $mouthX, eye $farEye, edge $farEdge)")
            if (outside > 0.5f) problems += "turn $deg: blush outside the face $outside"
            if (earMax > 0.3f) problems += "turn $deg: blush on the ear $earMax"
            // Each blush sits on its own cheek: between the mouth line and the face's edge, and the
            // far one is not squeezed against the edge.
            if (farX !in mouthX.toDouble()..farEdge.toDouble()) problems += "turn $deg: far blush at $farX"
            if (farEdge - farX < 0.3 * (farEdge - mouthX)) problems += "turn $deg: far blush hugs the edge ($farX of $mouthX..$farEdge)"
            if (nearX !in leftEdge.toDouble()..mouthX.toDouble()) problems += "turn $deg: near blush at $nearX"
            if (peak[1] < 0.6f * peak[0]) problems += "turn $deg: far blush ${peak[1]} vs near ${peak[0]}"
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
