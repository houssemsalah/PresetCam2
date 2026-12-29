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
    private val contours = FaceStage.contours()
    private val face = FaceStage.landmarks()

    private class Stage(val image: RgbImage, val hair: Plane, val nearHair: BooleanArray, val oval: Plane)

    private fun stage(hairColour: FloatArray?, patch: Boolean = false): Stage {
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

    @Test
    fun lightHairLeavesTheSkinMaskAndSkinStays() {
        val brown = stage(null)
        val skinRef = onSkin(brown, mask(brown))
        // Skin floor per face: recolouring the hair moves the face's own skin statistics, which
        // already costs the skin 0.5% (blonde) and 1.1% (platinum) of its weight in the old
        // code; the cut may take at most 0.3% more.
        val faces = listOf(
            Triple("blonde", floatArrayOf(0.86f, 0.70f, 0.42f), 0.992),
            Triple("platinum", floatArrayOf(0.92f, 0.88f, 0.76f), 0.986),
        )
        for ((name, colour, skinFloor) in faces) {
            val s = stage(colour)
            val m = mask(s)
            val hair = onHair(s, m)
            val skin = onSkin(s, m) / skinRef
            println("$name: mask on the hair inside the outline %.3f, skin kept %.4f of the brown-haired face's".format(hair, skin))
            // The old mask kept 0.78 of its weight on this blonde core, so Tone pulled the fringe
            // toward skin colour; after the fix 0.03 (blonde) and 0.02 (platinum).
            assertTrue("$name hair stays in the skin mask: $hair", hair < 0.08f)
            assertTrue("$name skin lost mask weight: $skin", skin > skinFloor)
        }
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
