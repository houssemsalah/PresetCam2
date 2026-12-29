package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Colour noise against charts whose colour is known exactly (ledger T1, second review).
 *
 * The old tool smoothed colour with a guided filter led by luma alone. Between two colours of the
 * same brightness luma is flat, so it pulled each colour into the other over its whole radius:
 * on a clean chart, colour 84 px wrong over 3 edges at 100 and 54 at 50. These tests fail on it.
 */
class ColourNoiseTest {
    private val size = 384
    private val geometry = AdjustGeometry(size, size, Frame(0f, 0f, 1f, 4000f, 3000f))

    // A warm red and a cool blue with exactly the same luma.
    private val a = floatArrayOf(0.70f, 0.38f, 0.30f)
    private val b = run {
        val b0 = floatArrayOf(0.30f, 0.50f, 0.62f)
        val shift = ColorMath.luminance(a[0], a[1], a[2]) - ColorMath.luminance(b0[0], b0[1], b0[2])
        FloatArray(3) { b0[it] + shift }
    }

    private fun cr(img: RgbImage, i: Int) = img.r.values[i] - ColorMath.luminance(img.r.values[i], img.g.values[i], img.b.values[i])

    /** Cells 96 px wide alternating [a] and [b], with white noise of [levels] on each channel. */
    private fun checker(levels: Float, seed: Long = 3): RgbImage {
        val rnd = Random(seed)
        val n = size * size
        val ch = Array(3) { FloatArray(n) }
        for (y in 0 until size) for (x in 0 until size) {
            val c = if ((x / 96 + y / 192) % 2 == 0) a else b
            for (k in 0 until 3) ch[k][y * size + x] = c[k] + (rnd.nextGaussian() * levels / 255).toFloat()
        }
        return RgbImage(Plane(size, size, ch[0]), Plane(size, size, ch[1]), Plane(size, size, ch[2]))
    }

    private fun colourNoise(img: RgbImage, amount: Float): RgbImage {
        Adjust.apply(img, Adjust.plan(EditTool.COLOR_NOISE, amount, geometry, noise = NoiseProfile.of(img)))
        return img
    }

    /** Columns whose mean R - Y over rows 20-76 is off its cell's colour by more than 10% of the gap. */
    private fun bleedColumns(img: RgbImage): Int {
        val crA = a[0] - ColorMath.luminance(a[0], a[1], a[2])
        val crB = b[0] - ColorMath.luminance(b[0], b[1], b[2])
        val gap = abs(crA - crB)
        var count = 0
        for (x in 0 until size) {
            var m = 0f
            for (y in 20 until 76) m += cr(img, y * size + x)
            m /= 56
            if (abs(m - if ((x / 96) % 2 == 0) crA else crB) > 0.1f * gap) count++
        }
        return count
    }

    @Test
    fun colourStaysOnItsSideOfASameBrightnessEdge() {
        for (levels in floatArrayOf(0f, 2f)) for (amount in floatArrayOf(0.5f, 1f)) {
            val bleed = bleedColumns(colourNoise(checker(levels), amount))
            // Two columns per edge are the 2x2 colour average every guide needs.
            assertTrue("noise $levels, amount $amount: colour wrong in $bleed columns over 3 edges (old 54-84)", bleed <= 6)
        }
        val heavy = bleedColumns(colourNoise(checker(6f), 1f))
        assertTrue("heavy noise at 100: colour wrong in $heavy columns (old 84)", heavy <= 40)
    }

    @Test
    fun colourNoiseIsRemovedInsideEachColour() {
        for (levels in floatArrayOf(2f, 6f)) {
            val img = colourNoise(checker(levels), 1f)
            val crA = a[0] - ColorMath.luminance(a[0], a[1], a[2])
            var se = 0.0
            var n = 0
            for (y in 60 until 130) for (x in 36 until 60) { val d = cr(img, y * size + x) - crA; se += d * d; n++ }
            val left = sqrt(se / n) * 255
            // White noise of L levels per channel gives R - Y noise of about 0.8 L.
            assertTrue("noise $levels: ${"%.2f".format(left)} levels of colour noise left", left <= 0.1 * levels)
        }
    }

    /** Grey with colour noise of [levels] on R and B, upscaled 2x (digital zoom's blotches) when [blotchy]. */
    private fun greyWithColourNoise(levels: Float, blotchy: Boolean): RgbImage {
        val rnd = Random(9)
        val f = if (blotchy) 2 else 1
        val small = size / f
        fun field(): FloatArray {
            val p = Plane(small, small, FloatArray(small * small) { rnd.nextGaussian().toFloat() })
            val up = if (f == 1) p else Raster.upsample(p, size, size)
            val sd = sqrt(up.values.sumOf { (it * it).toDouble() } / up.size).toFloat()
            return FloatArray(size * size) { 0.5f + up.values[it] / sd * levels / 255 }
        }
        val r = field()
        val bl = field()
        val y = FloatArray(size * size) { 0.5f }
        // Green chosen so luma stays exactly 0.5: the noise is colour only.
        val g = FloatArray(size * size) { (y[it] - ColorMath.LR * r[it] - ColorMath.LB * bl[it]) / ColorMath.LG }
        return RgbImage(Plane(size, size, r), Plane(size, size, g), Plane(size, size, bl))
    }

    private fun chromaRms(img: RgbImage): Double {
        var se = 0.0
        var n = 0
        for (yy in 24 until size - 24) for (x in 24 until size - 24) {
            val i = yy * size + x
            val l = ColorMath.luminance(img.r.values[i], img.g.values[i], img.b.values[i])
            val dr = img.r.values[i] - l
            val db = img.b.values[i] - l
            se += (dr * dr + db * db).toDouble()
            n++
        }
        return sqrt(se / n)
    }

    @Test
    fun blotchyColourNoiseIsRemovedToo() {
        for (blotchy in listOf(false, true)) {
            val img = greyWithColourNoise(4f, blotchy)
            val before = chromaRms(img)
            val left = chromaRms(colourNoise(img, 1f)) / before
            assertTrue("blotchy=$blotchy: ${"%.0f".format(left * 100)}% of the colour noise left", left <= if (blotchy) 0.35 else 0.15)
        }
    }

    @Test
    fun aCleanColourfulPhotoKeepsItsColours() {
        // Clean colour detail at several scales: nothing here is noise, so nothing should move.
        val rnd = Random(21)
        val n = size * size
        val ch = Array(3) { k ->
            var p = Plane(size, size, FloatArray(n) { rnd.nextGaussian().toFloat() })
            repeat(2) { p = Raster.boxBlur(p, 4 + 3 * k) }
            val sd = sqrt(p.values.sumOf { (it * it).toDouble() } / n).toFloat()
            FloatArray(n) { (0.5f + 0.15f * p.values[it] / sd).coerceIn(0.05f, 0.95f) }
        }
        val img = RgbImage(Plane(size, size, ch[0].copyOf()), Plane(size, size, ch[1].copyOf()), Plane(size, size, ch[2].copyOf()))
        colourNoise(img, 1f)
        var sum = 0.0
        for (i in 0 until n) for ((k, c) in listOf(img.r, img.g, img.b).withIndex()) sum += abs(c.values[i] - ch[k][i])
        val mean = sum / (3 * n) * 255
        assertTrue("clean colours moved ${"%.2f".format(mean)} levels on average (old 14.0)", mean <= 3.0)
    }

    @Test
    fun noiseReductionAlsoTakesTheColourSpeckle() {
        // Image reviewer IQ18: Noise reduction alone left all of the colour speckle (the 5x lettering
        // crops kept 98-100% of it), which then stood out on the smoothed surface.
        for ((amount, bar) in listOf(0.4f to 0.6, 1f to 0.15)) {
            val img = greyWithColourNoise(4f, blotchy = false)
            val before = chromaRms(img)
            Adjust.apply(img, Adjust.plan(EditTool.NOISE_REDUCTION, amount, geometry, noise = NoiseProfile.of(img)))
            val left = chromaRms(img) / before
            assertTrue("Noise reduction ${(amount * 100).toInt()} left ${"%.0f".format(left * 100)}% of the colour speckle (old 100%)", left <= bar)
        }
    }

    @Test
    fun noiseReductionKeepsAColourfulPhotosColours() {
        // Strong clean colour detail at 4-10 px: the colour pass must not wash it out. The old
        // whole-tool bug moved this chart 14 levels; the luma pass alone moves it 1.0, Colour noise
        // at 50 alone 1.1 and at 100 alone 2.2.
        val rnd = Random(21)
        val n = size * size
        val ch = Array(3) { k ->
            var p = Plane(size, size, FloatArray(n) { rnd.nextGaussian().toFloat() })
            repeat(2) { p = Raster.boxBlur(p, 4 + 3 * k) }
            val sd = sqrt(p.values.sumOf { (it * it).toDouble() } / n).toFloat()
            FloatArray(n) { (0.5f + 0.15f * p.values[it] / sd).coerceIn(0.05f, 0.95f) }
        }
        for ((amount, bar) in listOf(0.4f to 1.5, 1f to 2.5)) {
            val img = RgbImage(Plane(size, size, ch[0].copyOf()), Plane(size, size, ch[1].copyOf()), Plane(size, size, ch[2].copyOf()))
            Adjust.apply(img, Adjust.plan(EditTool.NOISE_REDUCTION, amount, geometry, noise = NoiseProfile.of(img)))
            var sum = 0.0
            for (i in 0 until n) for ((k, c) in listOf(img.r, img.g, img.b).withIndex()) sum += abs(c.values[i] - ch[k][i])
            val mean = sum / (3 * n) * 255
            assertTrue("Noise reduction ${(amount * 100).toInt()} moved clean colours ${"%.2f".format(mean)} levels on average", mean <= bar)
        }
    }

    @Test
    fun noiseReductionBandsMatchTheWholeImageInColour() {
        val src = greyWithColourNoise(4f, blotchy = true)
        val rnd = Random(4)
        for (c in listOf(src.r, src.g, src.b)) for (i in c.values.indices) c.values[i] += 0.01f * rnd.nextGaussian().toFloat()
        val whole = RgbImage(Plane(size, size, src.r.values.copyOf()), Plane(size, size, src.g.values.copyOf()), Plane(size, size, src.b.values.copyOf()))
        val profile = NoiseProfile.of(whole)
        Adjust.apply(whole, Adjust.plan(EditTool.NOISE_REDUCTION, 0.6f, geometry, noise = profile))
        val pad = Adjust.padFor(EditTool.NOISE_REDUCTION, geometry)
        var maxDiff = 0f
        var top = 0
        while (top < size) {
            val bottom = minOf(size, top + 64)
            val from = maxOf(0, top - pad)
            val to = minOf(size, bottom + pad)
            fun cut(p: Plane) = Plane(size, to - from, p.values.copyOfRange(from * size, to * size))
            val band = RgbImage(cut(src.r), cut(src.g), cut(src.b))
            Adjust.apply(band, Adjust.plan(EditTool.NOISE_REDUCTION, 0.6f, geometry, noise = profile), coreTop = top - from, coreBottom = bottom - from, originY = from)
            for (y in top until bottom) for (x in 0 until size) for ((bc, wc) in listOf(band.r to whole.r, band.g to whole.g, band.b to whole.b)) {
                maxDiff = maxOf(maxDiff, abs(bc.values[(y - from) * size + x] - wc.values[y * size + x]))
            }
            top = bottom
        }
        assertTrue("bands differ from the whole image by ${maxDiff * 255} levels", maxDiff * 255 < 0.05f)
    }
}
