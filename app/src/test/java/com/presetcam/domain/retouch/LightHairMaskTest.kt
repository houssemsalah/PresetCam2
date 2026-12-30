package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.look.LookColor
import com.presetcam.domain.selftest.FaceStage
import com.presetcam.domain.selftest.TestPng
import java.io.File
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Review of 1.23.26 (T4c): the saved Skin tone evened a light blonde fringe toward skin colour.
 * The skin mask told hair from skin only by darkness and roughness, and light hair is as bright
 * and smooth as skin, so the fringe stayed in the mask (mean 0.6 on the blonde test face, 0.55 on
 * platinum). These faces are the repository's sample face with its brown hair recoloured: the
 * hair is found by its own colour (OKLab hue 70..105, chroma over 0.04, darker than skin, in
 * pieces over 2000 px, above the mouth), then given a blonde or platinum colour that keeps its strand shading.
 */
class LightHairMaskTest {
    private companion object {
        // Mask weight on the sample's shadowed far cheek: 3594 before the hair cut, 3351 when the
        // cut judged melanin without the skin's own line through lightness; at most 1% may go.
        const val SHADOWED_CHEEK_FLOOR = 3558.0

        // Mean mask on the forehead's lit skin just below the fringe with the code before the
        // hair cut, on every test face. The cut may take at most 0.3% of it.
        const val FOREHEAD_BEFORE = 0.7904
    }

    private val contours = FaceStage.contours()
    private val face = FaceStage.landmarks()

    private class Stage(val image: RgbImage, val hair: Plane, val nearHair: BooleanArray, val oval: Plane)

    private fun stage(hairColour: FloatArray?, patch: Boolean = false, shadow: Boolean = false): Stage {
        val p = FaceStage.of(TestPng.read(File("src/main/assets/selftest/astronaut.png")))
        val im = RgbImage.blank(p.w, p.h)
        for (i in 0 until p.w * p.h) {
            val c = p.px[i]
            im.r.values[i] = (c shr 16 and 0xFF) / 255f
            im.g.values[i] = (c shr 8 and 0xFF) / 255f
            im.b.values[i] = (c and 0xFF) / 255f
        }
        val hard = hairPixels(im)
        val hair = Raster.boxBlur(Plane(im.width, im.height, FloatArray(hard.size) { if (hard[it]) 1f else 0f }), 2)
        if (hairColour != null) {
            var ySum = 0.0
            var n = 0
            for (i in hard.indices) if (hard[i]) { ySum += luma(im, i); n++ }
            val meanY = (ySum / n).toFloat()
            for (i in 0 until im.width * im.height) {
                val a = hair.values[i]
                if (a <= 0f) continue
                // Strand shading carried over: a blonde lock is light but not flat.
                val shade = 0.55f + 0.45f * luma(im, i) / meanY
                for (c in 0..2) {
                    val v = im.channels[c].values[i]
                    im.channels[c].values[i] = (v + a * ((hairColour[c] * shade).coerceIn(0f, 1f) - v))
                }
            }
        }
        if (patch) {
            // A bloodless patch in the middle of the cheek (concealer, a yellow light, a scar).
            val cx = FaceStage.x(0.415f)
            val cy = FaceStage.y(0.24f)
            val r = contours.faceWidth * 0.06f
            for (y in 0 until im.height) for (x in 0 until im.width) {
                val d2 = ((x - cx) * (x - cx) + (y - cy) * (y - cy)) / (r * r)
                if (d2 > 4f) continue
                val i = y * im.width + x
                val a = exp(-d2)
                // Take away the face's redness there: more green, as concealer does.
                val g = im.g.values[i]
                im.g.values[i] = g + a * (0.92f * im.r.values[i] - g)
            }
        }
        if (shadow) {
            // Side light: the far cheek falls into shadow toward the outline, and shadowed skin
            // reads warmer (light down 0.43 and melanin up 0.37 in ln RGB at the outline, as the
            // sample's own shadowed cheek measures), all the way up past the eyes to the temple.
            val cx = FaceStage.x(0.5f)
            val half = contours.faceWidth * 0.5f
            val shift = floatArrayOf(-0.54f, -0.62f, -0.80f)
            for (y in 0 until im.height) for (x in 0 until im.width) {
                val t = ((x - cx - 0.1f * half) / (0.9f * half)).coerceIn(0f, 1f)
                if (t <= 0f) continue
                val i = y * im.width + x
                for (c in 0..2) im.channels[c].values[i] *= exp(shift[c] * t)
            }
        }
        val near = BooleanArray(hard.size)
        val wide = Raster.boxBlur(hair, 7)
        for (i in near.indices) near[i] = wide.values[i] > 0f
        val oval = Plane(im.width, im.height).also { Raster.fillPolygon(it, contours.ovalPolygon(), 1f) }
        return Stage(im, hair, near, oval)
    }

    private fun luma(im: RgbImage, i: Int): Float = 0.2126f * im.r.values[i] + 0.7152f * im.g.values[i] + 0.0722f * im.b.values[i]

    /** The sample's brown hair, found by colour and kept only in large connected pieces. */
    private fun hairPixels(im: RgbImage): BooleanArray {
        val lab = DoubleArray(3)
        val cand = BooleanArray(im.width * im.height)
        // The sample's hair is all above the mouth; below it the same hue is the neck in shadow.
        val mouth = FaceStage.y(0.273f)
        for (i in cand.indices) {
            if (i / im.width > mouth) continue
            LookColor.linearToOklab(
                LookColor.srgbDecode(im.r.values[i].toDouble()),
                LookColor.srgbDecode(im.g.values[i].toDouble()),
                LookColor.srgbDecode(im.b.values[i].toDouble()),
                lab,
            )
            val h = Math.toDegrees(atan2(lab[2], lab[1]))
            cand[i] = h in 70.0..105.0 && hypot(lab[1], lab[2]) > 0.04 && lab[0] < 0.62
        }
        val keep = BooleanArray(cand.size)
        val seen = BooleanArray(cand.size)
        val queue = IntArray(cand.size)
        for (s in cand.indices) {
            if (!cand[s] || seen[s]) continue
            var head = 0
            var tail = 0
            queue[tail++] = s
            seen[s] = true
            while (head < tail) {
                val i = queue[head++]
                val x = i % im.width
                val y = i / im.width
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= im.width || ny >= im.height) continue
                    val j = ny * im.width + nx
                    if (cand[j] && !seen[j]) { seen[j] = true; queue[tail++] = j }
                }
            }
            if (tail > 2000) for (k in 0 until tail) keep[queue[k]] = true
        }
        return keep
    }

    private fun mask(s: Stage): Plane = RetouchEngine.skinMask(s.image, face, contours, contours.faceWidth)

    /** Mean mask over the hair's core inside the outline. */
    private fun onHair(s: Stage, m: Plane): Float {
        var sum = 0.0
        var n = 0
        for (i in 0 until m.size) if (s.hair.values[i] >= 0.999f && s.oval.values[i] > 0f) { sum += m.values[i]; n++ }
        return (sum / n).toFloat()
    }

    /** Mask weight on skin well away from the hair, and on a disc around [at] when given. */
    private fun onSkin(s: Stage, m: Plane, at: Pt? = null, radius: Float = 0f): Double {
        var sum = 0.0
        for (i in 0 until m.size) {
            if (s.nearHair[i]) continue
            if (at != null) {
                val x = i % m.width - at.x
                val y = i / m.width - at.y
                if (sqrt(x * x + y * y) > radius) continue
            }
            sum += m.values[i]
        }
        return sum
    }

    /** Mean change in 8-bit levels on the hair's core inside the outline when Tone runs at 100. */
    private fun toneMoveOnHair(s: Stage, m: Plane): Double {
        val toned = RgbImage.blank(s.image.width, s.image.height)
        for (c in 0..2) System.arraycopy(s.image.channels[c].values, 0, toned.channels[c].values, 0, m.size)
        RetouchEngine.evenTone(toned, m, contours.faceWidth, 1f)
        var sum = 0.0
        var n = 0
        for (i in 0 until m.size) {
            if (s.hair.values[i] < 0.999f || s.oval.values[i] <= 0f) continue
            for (c in 0..2) sum += kotlin.math.abs(toned.channels[c].values[i] - s.image.channels[c].values[i])
            n++
        }
        return 255.0 * sum / (3 * n)
    }

    @Test
    fun hairOfEveryColourLeavesTheSkinMaskAndSkinStays() {
        val brown = stage(null)
        val brownMask = mask(brown)
        val skinRef = onSkin(brown, brownMask)
        // The sample's own light-brown fringe: 0.30 of its core stayed in the old mask (Tone 100
        // moved it 4.2 levels); now 0.04.
        assertTrue("brown hair stays in the skin mask", onHair(brown, brownMask) < 0.1f)
        assertTrue("Tone moves brown hair", toneMoveOnHair(brown, brownMask) <= 2.0)
        // Skin floor per face: recolouring the hair moves the face's own skin statistics, which
        // already costs the skin up to 1.1% (platinum) of its weight in the code before the cut;
        // the cut may take at most 0.3% more.
        val faces = listOf(
            Triple("light brown", floatArrayOf(0.66f, 0.49f, 0.33f), 0.9973),
            Triple("blonde", floatArrayOf(0.86f, 0.70f, 0.42f), 0.9916),
            Triple("platinum", floatArrayOf(0.92f, 0.88f, 0.76f), 0.9858),
            Triple("ginger", floatArrayOf(0.82f, 0.46f, 0.22f), 0.9961),
            Triple("auburn", floatArrayOf(0.56f, 0.26f, 0.16f), 0.9971),
            Triple("strawberry blonde", floatArrayOf(0.88f, 0.62f, 0.45f), 0.9936),
        )
        for ((name, colour, skinFloor) in faces) {
            val s = stage(colour)
            val m = mask(s)
            val hair = onHair(s, m)
            val move = toneMoveOnHair(s, m)
            val skin = onSkin(s, m) / skinRef
            println("$name: mask on the hair inside the outline %.3f, Tone 100 moves it %.2f levels, skin kept %.4f".format(hair, move, skin))
            // Before the cut: light brown 0.80, blonde 0.78, platinum 0.58, ginger 0.65,
            // strawberry 0.82 (Tone 100 moved them 9 to 18 levels). A cut by blood alone missed
            // light brown, ginger and strawberry blonde, which hold melanin and read as blood.
            assertTrue("$name hair stays in the skin mask: $hair", hair < 0.1f)
            assertTrue("Tone 100 moves $name hair by $move levels", move <= 2.0)
            assertTrue("$name skin lost mask weight: $skin", skin > skinFloor)
        }
    }

    /**
     * Mean mask on the forehead's lit skin just below the fringe: the strip's rows whose mean
     * brightness in the photo before any recolour is at least 95% of the strip's lit skin (above
     * that the rows still hold the fringe's soft edge).
     */
    private fun foreheadBelowFringe(m: Plane, plain: Stage): Double {
        val x0 = 260
        val x1 = 400
        val rows = (222 until 252).map { y -> y to (x0 until x1).map { x -> luma(plain.image, y * m.width + x) }.average() }
        val lit = 0.95 * rows.maxOf { it.second }
        var sum = 0.0
        var n = 0
        for ((y, rowLuma) in rows) {
            if (rowLuma < lit) continue
            for (x in x0 until x1) {
                sum += m.values[y * m.width + x]
                n++
            }
        }
        return sum / n
    }

    @Test
    fun foreheadBesideTheFringeKeepsItsWeight() {
        val plain = stage(null)
        val faces = listOf<Pair<String, FloatArray?>>(
            "brown" to null,
            "light brown" to floatArrayOf(0.66f, 0.49f, 0.33f),
            "blonde" to floatArrayOf(0.86f, 0.70f, 0.42f),
            "platinum" to floatArrayOf(0.92f, 0.88f, 0.76f),
            "ginger" to floatArrayOf(0.82f, 0.46f, 0.22f),
            "auburn" to floatArrayOf(0.56f, 0.26f, 0.16f),
            "strawberry blonde" to floatArrayOf(0.88f, 0.62f, 0.45f),
        )
        for ((name, colour) in faces) {
            val s = if (colour == null) plain else stage(colour)
            val kept = foreheadBelowFringe(mask(s), plain)
            println("$name: forehead below the fringe %.4f".format(kept))
            // The mask is feathered after it is built; the hair cut made before the feather faded
            // into this skin (0.4 to 1.5% of its weight, up to 4% on the row next to the fringe).
            // Made after it, with its own narrow edge: 0.00 to 0.14%.
            assertTrue("$name: the forehead below the fringe lost mask weight: $kept", kept > FOREHEAD_BEFORE * 0.997)
        }
    }

    @Test
    fun shadowedCheekAtTheOutlineStays() {
        val s = stage(null)
        val m = mask(s)
        // The sample's own far cheek, in shadow from the outline to the ear: it reads 3 sigmas
        // warmer (more melanin) than the lit skin at 5 sigmas less light.
        val at = Pt(490f, 430f)
        val r = 60f
        val kept = onSkin(s, m, at, r)
        println("shadowed cheek: mask weight %.1f".format(kept))
        assertTrue("the shadowed cheek at the outline left the mask: $kept", kept > SHADOWED_CHEEK_FLOOR)
    }

    @Test
    fun bloodlessPatchInTheMiddleOfTheFaceStays() {
        val plain = stage(floatArrayOf(0.86f, 0.70f, 0.42f))
        val patched = stage(floatArrayOf(0.86f, 0.70f, 0.42f), patch = true)
        val at = Pt(FaceStage.x(0.415f), FaceStage.y(0.24f))
        val r = contours.faceWidth * 0.12f
        val kept = onSkin(patched, mask(patched), at, r) / onSkin(plain, mask(plain), at, r)
        println("bloodless cheek patch: mask kept %.4f".format(kept))
        // Hair hangs in from the outline; a patch away from it is skin under make-up or light.
        assertTrue("a bloodless patch on the cheek left the mask: $kept", kept > 0.99)
    }
}
