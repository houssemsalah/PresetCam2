package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.PortraitFixture.SIZE
import com.presetcam.domain.retouch.PortraitFixture.contours
import com.presetcam.domain.retouch.PortraitFixture.portrait
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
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
}
