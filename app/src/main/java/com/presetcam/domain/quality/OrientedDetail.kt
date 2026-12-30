package com.presetcam.domain.quality

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.sqrt

/**
 * Gives back the oriented texture that noise reduction took with the grain (IQ8): the weave of a
 * cloth, the grain of wood, the threads of a curtain. Such texture is often only one or two noise
 * deviations strong, so a filter that judges each spot by its energy alone (the wavelet noise
 * reduction) cannot tell it from grain and flattens it.
 *
 * What noise reduction removed (before − after) is averaged along the texture's own direction,
 * read from the structure tensor of the photo before noise reduction, over [LINE_HALF] pixels each
 * way. Grain has no direction, so the average cancels it (to about a third over nine samples);
 * stripes run along the line, so they add up and come back whole. The result is added back in
 * proportion to how clearly the spot has one direction (coherence between [COHERENCE_LO] and
 * [COHERENCE_HI]): a flat wall, whose grain reads as no direction, keeps its cleaning.
 *
 * Texture with no one direction (carpet, stone, gravel) is judged spot by spot by the noise
 * reduction, so where its contrast dips a little it is cleaned and next to it kept: smooth holes
 * in the texture. Inside texture, [TEXTURE_RETURN] of the rest of what was removed comes back,
 * evenly, where grain is hidden by the texture itself (as on a rug the eye never sees it).
 * Texture is found in the photo before noise reduction, in a band between about 1 and 4 px
 * ([BAND_FINE], [BAND_COARSE]): grain, being finer, mostly drops out of it, while carpet and
 * stone fill it (on his PRE-SHOT-09, 0.07 noise variances on the wall against 2 to 3.5 on the
 * carpet). That energy, averaged over about 12 px, maps texture between [TEXTURE_LO] and
 * [TEXTURE_HI] noise variances. A single line or speck on a wall also fills the band near
 * itself, so the map is opened ([EDGE_RADIUS]: narrowed, then widened back): only areas wider
 * than a line stay. Then it is closed ([HOLE_RADIUS]): a gap inside texture is filled, while
 * the texture's outline, and the wall next to it, stay where they were.
 */
object OrientedDetail {
    /** Samples each way along the texture's direction: nine in all. */
    const val LINE_HALF: Int = 4

    /** Coherence (0 no direction, 1 one direction) where giving back starts and where it is full. */
    const val COHERENCE_LO: Float = 0.3f
    const val COHERENCE_HI: Float = 0.7f

    /** Share of the rest of the removed detail given back inside texture. */
    const val TEXTURE_RETURN: Float = 0.5f

    /** Band energy before noise reduction, in noise variances, where texture starts and where it is full. */
    const val TEXTURE_LO: Float = 0.3f
    const val TEXTURE_HI: Float = 1.5f

    /** Box radii (two passes each) of the two blurs whose difference is the texture band. */
    private const val BAND_FINE: Int = 1
    private const val BAND_COARSE: Int = 4

    /** Box radius over which the band's energy is averaged (two passes, about 12 px). */
    private const val TEXTURE_RADIUS: Int = 6

    /** Texture narrower than about twice this (a line, a speck) is not texture. */
    const val EDGE_RADIUS: Int = 12

    /** Gaps up to about twice this across inside texture are filled in the texture map. */
    const val HOLE_RADIUS: Int = 10

    /** Box radius for the gradient pre-blur (two passes, σ about 1.2 px). */
    private const val GRADIENT_RADIUS: Int = 1

    /** Box radius for the structure tensor's window (two passes, σ about 2.8 px). */
    private const val TENSOR_RADIUS: Int = 3

    /** Rows the direction step reads beyond the rows it writes. */
    private const val TENSOR_CONTEXT: Int = 2 * GRADIENT_RADIUS + 1 + 2 * TENSOR_RADIUS + LINE_HALF + 1

    /** Rows of the photo before noise reduction [recover] reads beyond the rows it writes (the texture map's reach). */
    const val CONTEXT: Int = 2 * BAND_COARSE + 2 * TEXTURE_RADIUS + 2 * EDGE_RADIUS + 2 * HOLE_RADIUS + 1

    /** Rows of the noise-reduced photo [recover] reads beyond the rows it writes. */
    const val REACH: Int = LINE_HALF + 1

    /**
     * Rows [y0] until [y1] of [after] (the noise-reduced band) get the oriented part of what was
     * removed from [before] (the band's encoded luma before noise reduction, same size) added to
     * all three channels, and inside texture part of the rest. [CONTEXT] rows above and below
     * them should be real photo rows, and [REACH] rows of [after] already noise-reduced. [noise] is the photo's measured grain before
     * noise reduction (8-bit luma levels, [NoiseEstimate.sigma]).
     */
    fun recover(before: FloatArray, after: RgbImage, y0: Int, y1: Int, noise: Float) {
        val w = after.width
        val h = after.height
        val r = after.r.values
        val g = after.g.values
        val b = after.b.values
        // The direction step needs only TENSOR_CONTEXT rows around the band; the texture map needs more.
        val t0 = maxOf(0, y0 - TENSOR_CONTEXT)
        val t1 = minOf(h, y1 + TENSOR_CONTEXT)
        val wh = t1 - t0
        val n = w * wh
        val off = t0 * w
        val removed = FloatArray(n) { val i = off + it; before[i] - (0.299f * r[i] + 0.587f * g[i] + 0.114f * b[i]) }
        val smooth = blur2(Plane(w, wh, before.copyOfRange(off, off + n)), GRADIENT_RADIUS).values
        val jxx = FloatArray(n)
        val jyy = FloatArray(n)
        val jxy = FloatArray(n)
        for (y in 0 until wh) {
            val ym = if (y > 0) y - 1 else 0
            val yp = if (y < wh - 1) y + 1 else wh - 1
            for (x in 0 until w) {
                val xm = if (x > 0) x - 1 else 0
                val xp = if (x < w - 1) x + 1 else w - 1
                // Sobel.
                val gx = (smooth[ym * w + xp] + 2f * smooth[y * w + xp] + smooth[yp * w + xp]) -
                    (smooth[ym * w + xm] + 2f * smooth[y * w + xm] + smooth[yp * w + xm])
                val gy = (smooth[yp * w + xm] + 2f * smooth[yp * w + x] + smooth[yp * w + xp]) -
                    (smooth[ym * w + xm] + 2f * smooth[ym * w + x] + smooth[ym * w + xp])
                val i = y * w + x
                jxx[i] = gx * gx
                jyy[i] = gy * gy
                jxy[i] = gx * gy
            }
        }
        val txx = blur2(Plane(w, wh, jxx), TENSOR_RADIUS).values
        val tyy = blur2(Plane(w, wh, jyy), TENSOR_RADIUS).values
        val txy = blur2(Plane(w, wh, jxy), TENSOR_RADIUS).values
        val texture = textureMap(before, w, h, noise)
        for (y in y0 until y1) {
            val ly0 = y - t0
            for (x in 0 until w) {
                val i = y * w + x
                val li = ly0 * w + x
                val a = txx[li]
                val c = tyy[li]
                val d = txy[li]
                val trace = a + c
                val spread = sqrt((a - c) * (a - c) + 4f * d * d)
                val weight = if (trace > 1e-12f) ((spread / trace - COHERENCE_LO) / (COHERENCE_HI - COHERENCE_LO)).coerceIn(0f, 1f) else 0f
                var oriented = 0f
                if (weight > 0f && spread > 0f) {
                    // Gradient direction θ from (cos 2θ, sin 2θ); the texture runs across it.
                    val cos2 = (a - c) / spread
                    val sin2 = 2f * d / spread
                    val cosT = sqrt(((1f + cos2) * 0.5f).coerceAtLeast(0f))
                    val sinT = sqrt(((1f - cos2) * 0.5f).coerceAtLeast(0f)).let { if (sin2 < 0f) -it else it }
                    val lx = -sinT
                    val ly = cosT
                    var sum = 0f
                    for (t in -LINE_HALF..LINE_HALF) sum += sample(removed, w, wh, x + t * lx, ly0 + t * ly)
                    oriented = weight * sum / (2 * LINE_HALF + 1)
                }
                val back = oriented + TEXTURE_RETURN * texture[i] * (removed[li] - oriented)
                if (back == 0f) continue
                r[i] += back
                g[i] += back
                b[i] += back
            }
        }
    }

    /** Where the photo is texture (0 none to 1 full), read from [before] at grain [noise] (8-bit levels). */
    internal fun textureMap(before: FloatArray, w: Int, h: Int, noise: Float): FloatArray {
        val n = w * h
        val plane = Plane(w, h, before)
        val fine = blur2(plane, BAND_FINE).values
        val coarse = blur2(plane, BAND_COARSE).values
        val energy = blur2(Plane(w, h, FloatArray(n) { val d = fine[it] - coarse[it]; d * d }), TEXTURE_RADIUS).values
        val variance = (noise / 255f).let { it * it }.coerceAtLeast(1e-10f)
        val map = FloatArray(n) { ((energy[it] / variance - TEXTURE_LO) / (TEXTURE_HI - TEXTURE_LO)).coerceIn(0f, 1f) }
        extreme(map, w, h, EDGE_RADIUS, false)
        extreme(map, w, h, EDGE_RADIUS, true)
        extreme(map, w, h, HOLE_RADIUS, true)
        extreme(map, w, h, HOLE_RADIUS, false)
        return map
    }

    /** Running maximum (or minimum) over a (2r+1) square, separable, edges clamped. O(1) per pixel (van Herk / Gil-Werman). */
    private fun extreme(v: FloatArray, w: Int, h: Int, r: Int, max: Boolean) {
        val len = maxOf(w, h)
        val line = FloatArray(len + 2 * r)
        val fwd = FloatArray(line.size)
        val back = FloatArray(line.size)
        val k = 2 * r + 1
        fun pass(count: Int, lines: Int, at: (Int, Int) -> Int) {
            for (j in 0 until lines) {
                val m = count + 2 * r
                for (t in 0 until m) line[t] = v[at(j, (t - r).coerceIn(0, count - 1))]
                for (t in 0 until m) fwd[t] = if (t % k == 0) line[t] else if (max) maxOf(fwd[t - 1], line[t]) else minOf(fwd[t - 1], line[t])
                for (t in m - 1 downTo 0) back[t] = if (t == m - 1 || (t + 1) % k == 0) line[t] else if (max) maxOf(back[t + 1], line[t]) else minOf(back[t + 1], line[t])
                for (i in 0 until count) {
                    val a = back[i]
                    val b = fwd[i + 2 * r]
                    v[at(j, i)] = if (max) maxOf(a, b) else minOf(a, b)
                }
            }
        }
        pass(w, h) { j, i -> j * w + i }
        pass(h, w) { j, i -> i * w + j }
    }

    private fun blur2(p: Plane, radius: Int): Plane = Raster.boxBlur(Raster.boxBlur(p, radius), radius)

    private fun sample(v: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val cx = x.coerceIn(0f, (w - 1).toFloat())
        val cy = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = cx.toInt().coerceAtMost(w - 2).coerceAtLeast(0)
        val y0 = cy.toInt().coerceAtMost(h - 2).coerceAtLeast(0)
        val fx = cx - x0
        val fy = cy - y0
        val i = y0 * w + x0
        val top = v[i] + (v[i + 1] - v[i]) * fx
        val bottom = v[i + w] + (v[i + w + 1] - v[i + w]) * fx
        return top + (bottom - top) * fy
    }
}
