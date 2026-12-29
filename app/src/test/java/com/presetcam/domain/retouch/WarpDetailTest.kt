package com.presetcam.domain.retouch

import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.Liquify
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.PortraitFixture.SIZE
import com.presetcam.domain.retouch.PortraitFixture.contours
import com.presetcam.domain.retouch.PortraitFixture.portrait
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every face reshape tool moves pixels by fractions of a pixel. The warp used to read them with
 * a bilinear sample, which averages neighbours and blurs: Head 50 looked out of focus next to
 * the original. These checks hold the warp to the exact answer.
 */
class WarpDetailTest {
    /** Photo-like detail with a known formula, so a shifted copy has an exact answer. */
    private fun texture(x: Float, y: Float): Float {
        var v = 0.5f
        val f = floatArrayOf(0.5f, 0.8f, 1.1f, 1.4f, 1.6f)
        for (k in f.indices) v += 0.06f * sin(f[k] * x + k * 1.1f) * cos(f[(k + 2) % 5] * y + k * 0.7f)
        return v
    }

    private fun grey(w: Int, h: Int, at: (Int, Int) -> Float): RgbImage {
        val p = Plane(w, h)
        for (y in 0 until h) for (x in 0 until w) p.values[y * w + x] = at(x, y)
        return RgbImage(p.copy(), p.copy(), p)
    }

    private fun shifted(image: RgbImage, dx: Float, dy: Float): RgbImage {
        val out = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
        BackgroundLock.warp(out, MlsWarp.sampled(image.width, image.height, 4) { _, _ -> Pt(dx, dy) }, null)
        return out
    }

    @Test
    fun aSubPixelMoveKeepsFineDetail() {
        val n = 128
        val image = grey(n, n) { x, y -> texture(x.toFloat(), y.toFloat()) }
        for (s in listOf(0.25f, 0.5f)) {
            val out = shifted(image, s, s)
            var err = 0.0
            var signal = 0.0
            for (y in 8 until n - 8) for (x in 8 until n - 8) {
                val truth = texture(x + s, y + s)
                err += (out.g.values[y * n + x] - truth).toDouble().pow(2)
                signal += (truth - 0.5f).toDouble().pow(2)
            }
            val off = sqrt(err / signal)
            // Bilinear was 23% off at a quarter pixel and 31% at half; the sharp sample is 5-6%.
            assertTrue("shift $s: ${"%.1f".format(off * 100)}% off the exact image (bilinear 23-31%)", off < 0.10)
        }
    }

    @Test
    fun aSharpEdgeGetsNoHalo() {
        val n = 64
        val image = grey(n, n) { x, _ -> if (x < 32) 0.2f else 0.8f }
        val out = shifted(image, 0.5f, 0.3f)
        for (y in 4 until n - 4) for (x in 1 until n - 1) {
            val v = out.g.values[y * n + x]
            assertTrue("($x,$y) $v outside the edge's two sides", v in 0.2f - 1e-5f..0.8f + 1e-5f)
            assertTrue("($x,$y) not monotone", v >= out.g.values[y * n + x - 1] - 1e-5f)
        }
    }

    @Test
    fun headSizeKeepsTheSkinTexture() {
        val c = contours()
        fun textured(): RgbImage {
            val im = portrait()
            val face = Plane(SIZE, SIZE).also { Raster.fillPolygon(it, c.ovalPolygon(), 1f) }
            for (i in 0 until SIZE * SIZE) if (face.values[i] > 0f) {
                val g = 0.035f * (texture((i % SIZE).toFloat(), (i / SIZE).toFloat()) - 0.5f) / 0.06f
                im.r.values[i] += g; im.g.values[i] += g; im.b.values[i] += g
            }
            return im
        }
        val f = FaceFrame(c)
        val cx = f.at(0f, (f.foreheadDown + f.chinDown) * 0.5f).x.toInt()
        val cy = f.at(0f, (f.foreheadDown + f.chinDown) * 0.5f).y.toInt()
        fun detail(at: (Int, Int) -> Float): Double {
            var e = 0.0
            for (y in cy - 12..cy + 12) for (x in cx - 12..cx + 12) {
                val lap = 4 * at(x, y) - at(x - 1, y) - at(x + 1, y) - at(x, y - 1) - at(x, y + 1)
                e += (lap * lap).toDouble()
            }
            return e
        }
        for (amount in listOf(0.5f, 1f, -1f)) {
            val after = textured().also { FaceReshaper.headSize(it, c, amount) }
            val plain = portrait().also { FaceReshaper.headSize(it, c, amount) }
            // The exact answer: the same skin scaled about the chin, as the tool promises.
            val k = 1f + amount * FaceReshaper.HEAD_SCALE
            val ideal = detail { x, y ->
                val sx = f.chin.x + (x - f.chin.x) / k
                val sy = f.chin.y + (y - f.chin.y) / k
                0.035f * (texture(sx, sy) - 0.5f) / 0.06f
            }
            val got = detail { x, y -> after.g.values[y * SIZE + x] - plain.g.values[y * SIZE + x] }
            val kept = got / ideal
            // Bilinear kept 67% at 50 and 100, 52% at -100; the sharp sample keeps 86-111%.
            assertTrue("head $amount keeps ${"%.0f".format(kept * 100)}% of the fine detail", kept > 0.80)
        }
    }

    @Test
    fun noMoveAndWholePixelMovesAreExact() {
        val n = 64
        val image = grey(n, n) { x, y -> texture(x.toFloat(), y.toFloat()) }
        val still = shifted(image, 0f, 0f)
        for (i in 0 until n * n) assertEquals("pixel $i", image.g.values[i], still.g.values[i], 0f)
        val moved = shifted(image, 1f, 2f)
        for (y in 0 until n - 2) for (x in 0 until n - 1) {
            assertEquals("($x,$y)", image.g.values[(y + 2) * n + x + 1], moved.g.values[y * n + x], 0f)
        }
    }

    /**
     * The sample must not sharpen: a grating of any fineness, moved a quarter or half a pixel,
     * comes out no stronger than it went in (Lanczos ripple allows 2%), and the finest pattern a
     * photo can hold, a one-pixel checker, moved half a pixel comes out flat at its true value
     * there instead of as a coarser false pattern. So Head size's fine detail above the exact
     * answer is ripple on a few frequencies, not overshoot or aliasing.
     */
    @Test
    fun noFrequencyIsBoostedAndNoneIsMadeUp() {
        val n = 96
        for (s in listOf(0.25f, 0.5f)) for (w in listOf(0.3f, 0.8f, 1.3f, 1.8f, 2.3f, 2.7f, 3.0f)) {
            val out = shifted(grey(n, n) { x, _ -> 0.5f + 0.3f * cos(w * x) }, s, 0f)
            val gain = gratingAmplitude(out, n, w, s) / 0.3
            assertTrue("grating ${"%.1f".format(w)} rad/px moved $s: gain ${"%.3f".format(gain)}", gain <= 1.02)
        }
        val checker = grey(n, n) { x, y -> if ((x + y) % 2 == 0) 0.2f else 0.8f }
        for ((dx, dy) in listOf(0.5f to 0.5f, 0.5f to 0f, 0f to 0.5f)) {
            val out = shifted(checker, dx, dy)
            for (y in 6 until n - 8) for (x in 6 until n - 8) {
                assertEquals("checker moved ($dx,$dy) at ($x,$y)", 0.5f, out.g.values[y * n + x], 1e-4f)
            }
        }
    }

    /** Head size's own scale (9% larger and smaller) over a zone plate: no value past the input's range. */
    @Test
    fun aZonePlateScaledLikeHeadSizeHasNoOvershoot() {
        val n = 160
        val c = n / 2f
        fun plate(x: Float, y: Float) = 0.5f + 0.3f * cos(((x - c) * (x - c) + (y - c) * (y - c)) * Math.PI.toFloat() / (2.2f * n))
        val image = grey(n, n) { x, y -> plate(x.toFloat(), y.toFloat()) }
        for (k in listOf(1f + FaceReshaper.HEAD_SCALE, 1f / (1f + FaceReshaper.HEAD_SCALE))) {
            val out = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
            BackgroundLock.warp(out, MlsWarp.sampled(n, n, 4) { x, y -> Pt(c + (x - c) / k - x + 0.37f, c + (y - c) / k - y + 0.21f) }, null)
            var err = 0.0
            var signal = 0.0
            for (y in 4 until n - 4) for (x in 4 until n - 4) {
                val v = out.g.values[y * n + x]
                assertTrue("scale $k ($x,$y) $v past the plate's 0.2..0.8", v in 0.2f - 1e-5f..0.8f + 1e-5f)
                val sx = c + (x - c) / k + 0.37f
                val sy = c + (y - c) / k + 0.21f
                if (sx < 4f || sy < 4f || sx > n - 5f || sy > n - 5f) continue
                val truth = plate(sx, sy)
                err += (v - truth).toDouble().pow(2)
                signal += (truth - 0.5f).toDouble().pow(2)
            }
            assertTrue("scale $k: ${"%.1f".format(sqrt(err / signal) * 100)}% off the exact plate", sqrt(err / signal) < 0.06)
        }
    }

    /**
     * Eye size and Liquify moved pixels with their own bilinear read until 1.24.0, so the iris and
     * lashes they enlarged, and everything a brush pushed, went soft while Head size stayed sharp.
     * The red and green channels carry each pixel's own position, so after the tool they say
     * where every pixel came from, and the blue channel can be held to the exact answer there.
     */
    @Test
    fun eyeSizeKeepsTheIrisDetail() {
        val c = contours()
        val image = traced(SIZE)
        RetouchEngine.reshape(image, c, slim = 0f, enlarge = 1f)
        val off = offExact(image, SIZE)
        assertTrue("Eye size 100: ${"%.1f".format(off * 100)}% off the exact image (bilinear $EYE_BILINEAR)", off < 0.10)
    }

    @Test
    fun liquifyKeepsTheDetailItPushes() {
        val n = 160
        val image = traced(n)
        Liquify.apply(image, listOf(Stroke((0..30).map { BrushPoint(50f + it * 0.9f, 80f + it * 0.3f) }, 40f)), Frame.IDENTITY, 1f)
        val off = offExact(image, n)
        assertTrue("Liquify: ${"%.1f".format(off * 100)}% off the exact image (bilinear $LIQUIFY_BILINEAR)", off < 0.10)
    }

    private fun traced(n: Int): RgbImage {
        val image = RgbImage.blank(n, n)
        for (y in 0 until n) for (x in 0 until n) {
            val i = y * n + x
            image.r.values[i] = x.toFloat()
            image.g.values[i] = y.toFloat()
            image.b.values[i] = texture(x.toFloat(), y.toFloat())
        }
        return image
    }

    /** How far the moved pixels' detail is from the texture at the place each came from. */
    private fun offExact(image: RgbImage, n: Int): Double {
        var err = 0.0
        var signal = 0.0
        var moved = 0
        for (y in 4 until n - 4) for (x in 4 until n - 4) {
            val i = y * n + x
            val sx = image.r.values[i]
            val sy = image.g.values[i]
            if (abs(sx - x) < 0.05f && abs(sy - y) < 0.05f) continue
            val truth = texture(sx, sy)
            err += (image.b.values[i] - truth).toDouble().pow(2)
            signal += (truth - 0.5f).toDouble().pow(2)
            moved++
        }
        assertTrue("only $moved pixels moved", moved > 300)
        return sqrt(err / signal)
    }

    /** The grating's amplitude at frequency [w] in [out], by a least-squares fit over its middle. */
    private fun gratingAmplitude(out: RgbImage, n: Int, w: Float, s: Float): Double {
        val m = Array(3) { DoubleArray(3) }
        val v = DoubleArray(3)
        for (y in 10 until n - 10) for (x in 10 until n - 10) {
            val basis = doubleArrayOf(1.0, cos(w * (x + s)).toDouble(), sin(w * (x + s)).toDouble())
            val z = out.g.values[y * n + x].toDouble()
            for (a in 0 until 3) {
                v[a] += basis[a] * z
                for (b in 0 until 3) m[a][b] += basis[a] * basis[b]
            }
        }
        val sol = solve3(m, v)
        return sqrt(sol[1] * sol[1] + sol[2] * sol[2])
    }

    private fun solve3(m: Array<DoubleArray>, v: DoubleArray): DoubleArray {
        val a = Array(3) { r -> DoubleArray(4) { c -> if (c < 3) m[r][c] else v[r] } }
        for (col in 0 until 3) {
            val piv = (col until 3).maxBy { abs(a[it][col]) }
            val t = a[col]
            a[col] = a[piv]
            a[piv] = t
            for (r in 0 until 3) if (r != col) {
                val f = a[r][col] / a[col][col]
                for (c in col until 4) a[r][c] -= f * a[col][c]
            }
        }
        return DoubleArray(3) { a[it][3] / a[it][it] }
    }

    private companion object {
        const val EYE_BILINEAR = "21.7%"
        const val LIQUIFY_BILINEAR = "21.6%"
    }
}
