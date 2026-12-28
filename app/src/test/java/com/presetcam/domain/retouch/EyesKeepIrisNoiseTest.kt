package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Second review of 1.23.26 (S9): Eyes at 100 put blocky noise into the iris. The clarity now comes
 * from iris-scale detail only: the fibres gain contrast, the pixel noise does not.
 */
class EyesKeepIrisNoiseTest {
    private val w = 400
    private val h = 160
    private val centres = listOf(Pt(110f, 80f), Pt(290f, 80f))
    private val rx = 44f
    private val ry = 18f
    private val irisR = 16f

    /** Grey skin, white eyes, a dark iris with 7 radial fibres and pixel noise of about 3 levels. */
    private fun eyes(): Pair<RgbImage, Plane> {
        val img = RgbImage.blank(w, h)
        val fibre = Plane(w, h)
        val rnd = java.util.Random(5)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            var v = 0.62f
            for (c in centres) {
                val u = (x - c.x) / rx
                val t = (y - c.y) / ry
                if (u * u + t * t <= 1f) v = 0.8f
                val d = hypot(x - c.x, y - c.y)
                if (d <= irisR) {
                    val f = sin(atan2(y - c.y, x - c.x) * 7f)
                    fibre.values[i] = f
                    v = 0.25f + 0.04f * f + (rnd.nextGaussian() * 0.012).toFloat()
                }
            }
            img.r.values[i] = v
            img.g.values[i] = v
            img.b.values[i] = v
        }
        return img to fibre
    }

    private fun contours() = FaceContours(
        oval = FaceContours.ellipse(Pt(200f, 80f), 190f, 75f, 0f, 36),
        leftEye = FaceContours.ellipse(centres[0], rx, ry, 0f, 16),
        rightEye = FaceContours.ellipse(centres[1], rx, ry, 0f, 16),
        leftBrowTop = listOf(Pt(70f, 40f), Pt(150f, 40f)),
        leftBrowBottom = listOf(Pt(70f, 48f), Pt(150f, 48f)),
        rightBrowTop = listOf(Pt(250f, 40f), Pt(330f, 40f)),
        rightBrowBottom = listOf(Pt(250f, 48f), Pt(330f, 48f)),
        upperLipTop = emptyList(), upperLipBottom = emptyList(), lowerLipTop = emptyList(), lowerLipBottom = emptyList(),
    )

    /** In the iris: the fibre amplitude (fit to the known pattern) and the leftover pixel noise. */
    private fun measure(img: RgbImage, fibre: Plane): Pair<Double, Double> {
        var sfy = 0.0
        var sff = 0.0
        val pts = mutableListOf<Int>()
        for (c in centres) for (y in (c.y - irisR + 2).toInt()..(c.y + irisR - 2).toInt()) for (x in (c.x - irisR + 2).toInt()..(c.x + irisR - 2).toInt()) {
            if (hypot(x - c.x, y - c.y) > irisR - 3f) continue
            pts += y * w + x
        }
        val mean = pts.map { img.g.values[it].toDouble() }.average()
        for (i in pts) {
            sfy += fibre.values[i] * (img.g.values[i] - mean)
            sff += fibre.values[i] * fibre.values[i]
        }
        val gain = sfy / sff
        // Pixel noise: each pixel against the mean of its 3 x 3 neighbours (the fibres are far coarser).
        var noise = 0.0
        for (i in pts) {
            var m = 0f
            for (dy in -1..1) for (dx in -1..1) m += img.g.values[i + dy * w + dx]
            val r = img.g.values[i] - m / 9f
            noise += r * r
        }
        return gain to sqrt(noise / pts.size)
    }

    @Test
    fun theFibresGainContrastAndTheNoiseDoesNot() {
        val (before, fibre) = eyes()
        val (gain0, noise0) = measure(before, fibre)
        for (amount in listOf(0.5f, 1f)) {
            val after = eyes().first
            RetouchEngine.brightenEyes(after, contours(), amount)
            val (gain, noise) = measure(after, fibre)
            println("Eyes $amount: fibres ${"%.4f".format(gain0)} -> ${"%.4f".format(gain)}, noise ${"%.4f".format(noise0)} -> ${"%.4f".format(noise)}")
            // 1.23.26: fibres x1.21 and noise x1.39 at 0.5; 1.23.27: x1.07 and x1.07.
            assertTrue("fibres at $amount: $gain0 -> $gain", gain > gain0 * (1f + 0.1f * amount))
            assertTrue("noise at $amount: $noise0 -> $noise", noise < noise0 * (1f + 0.2f * amount))
        }
    }
}
