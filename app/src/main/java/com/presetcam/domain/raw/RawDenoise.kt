package com.presetcam.domain.raw

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Clean-up on the balanced mosaic before and during demosaicing (spec B-08): hot-pixel removal and
 * edge-aware chroma noise reduction. Phone sensors at night leave isolated bright photosites and a
 * fine red-green-blue speckle that demosaicing turns into coloured confetti; the camera's own ISP
 * removes both, so a RAW developed without them looks far noisier than the JPEG beside it.
 *
 * Noise is modelled as variance S·x + O for signal x in 0..1 of the sensor range. [of] measures it
 * in the photo itself, from the two greens of each Bayer quad (whose difference is noise on flat
 * areas): a merged burst is far cleaner than the camera's NoiseProfile says, and Android's DNGs do
 * not always carry one. The profile is the fallback when the photo gives too little to measure.
 */
internal class RawDenoise(private val s: Double, private val o: Double) {
    /** The model's S (variance per unit of signal) and O (variance at black), for diagnostics. */
    val model: Pair<Double, Double> get() = s to o

    /** Standard deviation of one photosite at level [x] (0..1 of the sensor range). */
    fun sigma(x: Float): Float = sqrt(max(0.0, s * max(0f, x) + o)).toFloat()

    /**
     * Replaces photosites far brighter, or far darker, than every same-colour neighbour (two
     * photosites away) with the median of the four nearest ones: hot pixels, and dead or cold ones
     * that show as black specks in night photos. [mosaic] holds raw levels 0..1 before white balance.
     * Returns how many were replaced.
     */
    fun removeHotPixels(mosaic: FloatArray, w: Int, h: Int): Int {
        if (w < 5 || h < 5) return 0
        var fixed = 0
        val n = FloatArray(4)
        for (y in 2 until h - 2) {
            val row = y * w
            for (x in 2 until w - 2) {
                val v = mosaic[row + x]
                val up = mosaic[row - 2 * w + x]
                val down = mosaic[row + 2 * w + x]
                val left = mosaic[row + x - 2]
                val right = mosaic[row + x + 2]
                var peak = max(max(up, down), max(left, right))
                var trough = min(min(up, down), min(left, right))
                val hot = v > peak * HOT_RATIO + HOT_SIGMAS * sigma(peak)
                val cold = !hot && v < trough * COLD_RATIO - COLD_SIGMAS * sigma(trough)
                if (!hot && !cold) continue
                val ul = mosaic[row - 2 * w + x - 2]
                val ur = mosaic[row - 2 * w + x + 2]
                val dl = mosaic[row + 2 * w + x - 2]
                val dr = mosaic[row + 2 * w + x + 2]
                if (hot) {
                    peak = max(peak, max(max(ul, ur), max(dl, dr)))
                    if (v <= peak * HOT_RATIO + HOT_SIGMAS * sigma(peak)) continue
                } else {
                    trough = min(trough, min(min(ul, ur), min(dl, dr)))
                    if (v >= trough * COLD_RATIO - COLD_SIGMAS * sigma(trough)) continue
                }
                n[0] = up; n[1] = down; n[2] = left; n[3] = right
                n.sort()
                mosaic[row + x] = 0.5f * (n[1] + n[2])
                fixed++
            }
        }
        return fixed
    }

    /**
     * Photosite-level noise reduction for very noisy photos (night, high ISO): each photosite is
     * averaged with its nearest same-colour neighbours (and, on green, the quad's other green),
     * each weighted down when it differs by more than the expected noise, so edges well above the
     * noise survive. Applied only in part ([PHOTOSITE_MAX] at most), and only where the noise is a
     * large share of the signal, so well-lit photos keep all their pixel detail. Works in place on
     * raw levels 0..1 before shading and white balance, keeping a five-row copy of the originals,
     * so it needs no second full-size buffer on the phone. Returns whether it changed anything.
     */
    fun smoothPhotosites(mosaic: FloatArray, w: Int, h: Int, cfa: IntArray): Boolean {
        if (w < 5 || h < 5) return false
        // Skip photos whose noise is small everywhere: at a mid level the relative noise decides.
        if (sigma(PHOTOSITE_TEST_LEVEL) / PHOTOSITE_TEST_LEVEL < PHOTOSITE_FROM) return false
        val ring = FloatArray(5 * w)
        fun load(r: Int) = System.arraycopy(mosaic, r * w, ring, (r % 5) * w, w)
        for (r in 0 until min(h, 3)) load(r)
        fun o(xx: Int, yy: Int): Float {
            val cy = if (yy < 0) -yy else if (yy >= h) 2 * (h - 1) - yy else yy
            val cx = if (xx < 0) -xx else if (xx >= w) 2 * (w - 1) - xx else xx
            return ring[(cy % 5) * w + cx]
        }
        var changed = false
        for (y in 0 until h) {
            if (y + 2 < h) load(y + 2)
            for (x in 0 until w) {
                val v = o(x, y)
                val level = max(v, 0f)
                val sd = sigma(level)
                val amount = PHOTOSITE_MAX * smoothstep(PHOTOSITE_FROM, PHOTOSITE_FULL, sd / max(level, 1e-4f))
                if (amount <= 0.01f) continue
                val inv = 1f / (2f * (PHOTOSITE_K * sd) * (PHOTOSITE_K * sd) + 1e-12f)
                var acc = v
                var ws = 1f
                fun take(xx: Int, yy: Int, spatial: Float) {
                    val n = o(xx, yy)
                    val d = n - v
                    val e = d * d * inv
                    if (e > CUTOFF) return
                    val wgt = spatial * fastExp(-e)
                    acc += wgt * n
                    ws += wgt
                }
                take(x - 2, y, 1f); take(x + 2, y, 1f); take(x, y - 2, 1f); take(x, y + 2, 1f)
                take(x - 2, y - 2, 0.5f); take(x + 2, y - 2, 0.5f); take(x - 2, y + 2, 0.5f); take(x + 2, y + 2, 0.5f)
                if (cfa[(y and 1) * 2 + (x and 1)] == 1) {
                    take(x - 1, y - 1, 1f); take(x + 1, y - 1, 1f); take(x - 1, y + 1, 1f); take(x + 1, y + 1, 1f)
                }
                mosaic[y * w + x] = v + (acc / ws - v) * amount
                changed = true
            }
        }
        return changed
    }

    /**
     * Smoothed chroma at half resolution, one value per 2×2 Bayer quad, for [chromaAt]: the colour
     * differences red − green and blue − green of the balanced mosaic (linear, so noise averages out
     * without bias even near black), averaged edge-aware: weights fall off with brightness and
     * colour differences beyond the expected noise, so edges and real colour detail keep their
     * colour and only the speckle is averaged away. Two passes widen the reach to about 18 pixels, and a coarser level
     * reaches further still for the blotchy colour noise of night shots.
     */
    class Chroma(
        val qw: Int,
        val qh: Int,
        val cr: FloatArray,
        val cb: FloatArray,
        val strength: FloatArray,
        /** Brightness correction per quad (smoothed minus own), already scaled by how much to apply. */
        val dLum: FloatArray? = null,
    )

    fun chroma(mosaic: FloatArray, w: Int, h: Int, cfa: IntArray, neutral: DoubleArray): Chroma? {
        val qw = w / 2
        val qh = h / 2
        if (qw < 3 || qh < 3) return null
        val n = qw * qh
        val lum = FloatArray(n)
        var cr = FloatArray(n)
        var cb = FloatArray(n)
        val sc = FloatArray(n)
        val sl = FloatArray(n)
        val rgb = FloatArray(3)
        val count = IntArray(3)
        for (qy in 0 until qh) for (qx in 0 until qw) {
            rgb.fill(0f)
            count.fill(0)
            for (k in 0 until 4) {
                val c = cfa[k]
                rgb[c] += mosaic[(qy * 2 + k / 2) * w + qx * 2 + k % 2]
                count[c]++
            }
            for (c in 0 until 3) rgb[c] /= max(1, count[c])
            val i = qy * qw + qx
            lum[i] = (rgb[0] + 2f * rgb[1] + rgb[2]) / 4f
            cr[i] = rgb[0] - rgb[1]
            cb[i] = rgb[2] - rgb[1]
            // Noise of a colour difference, in balanced units: each channel's raw noise at its
            // level, scaled by its white balance, the quad's two greens averaged.
            fun sd(c: Int, v: Float, k: Int) = sigma(v * neutral[c].toFloat()) / neutral[c].toFloat() / sqrt(k.toFloat())
            val sg = sd(1, rgb[1], max(1, count[1]))
            val sr = sd(0, rgb[0], max(1, count[0]))
            val sb = sd(2, rgb[2], max(1, count[2]))
            sc[i] = sqrt(0.5f * (sr * sr + sb * sb) + sg * sg)
            sl[i] = sqrt(sr * sr + 4f * sg * sg + sb * sb) / 4f
        }
        val dLum = luma(qw, qh, lum, sl)
        repeat(PASSES) { pass ->
            val out = bilateral(qw, qh, lum, cr, cb, sc, if (pass == 0) 1f else 0.5f)
            cr = out.first
            cb = out.second
        }
        // Very noisy areas (a night sky, a dark street at high ISO) need colour averaged over a far
        // wider area than any edge-aware window at this scale reaches: a level four times coarser
        // is smoothed the same way and blended in where the noise is that strong.
        val cw = qw / COARSE
        val ch = qh / COARSE
        if (cw >= 3 && ch >= 3) {
            val cn = cw * ch
            val l2 = FloatArray(cn)
            val r2 = FloatArray(cn)
            val b2 = FloatArray(cn)
            val s2 = FloatArray(cn)
            for (y in 0 until ch * COARSE) for (x in 0 until cw * COARSE) {
                val i = y * qw + x
                val j = (y / COARSE) * cw + x / COARSE
                l2[j] += lum[i]; r2[j] += cr[i]; b2[j] += cb[i]; s2[j] += sc[i]
            }
            val area = (COARSE * COARSE).toFloat()
            for (j in 0 until cn) { l2[j] /= area; r2[j] /= area; b2[j] /= area; s2[j] /= area * COARSE }
            var cr2 = r2
            var cb2 = b2
            repeat(PASSES) { pass ->
                val out = bilateral(cw, ch, l2, cr2, cb2, s2, if (pass == 0) 1f else 0.5f)
                cr2 = out.first
                cb2 = out.second
            }
            for (qy in 0 until qh) for (qx in 0 until qw) {
                val i = qy * qw + qx
                val t = smoothstep(COARSE_FROM, COARSE_FULL, sc[i] / max(lum[i], 1e-4f))
                if (t <= 0f) continue
                val fx = ((qx + 0.5f) / COARSE - 0.5f).coerceIn(0f, (cw - 1).toFloat())
                val fy = ((qy + 0.5f) / COARSE - 0.5f).coerceIn(0f, (ch - 1).toFloat())
                val x0 = fx.toInt(); val y0 = fy.toInt()
                val x1 = min(cw - 1, x0 + 1); val y1 = min(ch - 1, y0 + 1)
                val tx = fx - x0; val ty = fy - y0
                fun bl(a: FloatArray): Float {
                    val top = a[y0 * cw + x0] + (a[y0 * cw + x1] - a[y0 * cw + x0]) * tx
                    val bottom = a[y1 * cw + x0] + (a[y1 * cw + x1] - a[y1 * cw + x0]) * tx
                    return top + (bottom - top) * ty
                }
                // Only where the fine result already agrees with the coarse colour within the noise,
                // so a small coloured object is not washed into its surroundings.
                val dr = bl(cr2) - cr[i]
                val db = bl(cb2) - cb[i]
                val agree = sc[i] * CHROMA_K
                val keep = if (dr * dr + db * db > 4f * agree * agree) 0f else t
                cr[i] += dr * keep
                cb[i] += db * keep
            }
        }
        // Noisy areas take the smoothed colour fully; clean, bright ones keep part of their own
        // pixel-level colour, which the half-resolution chroma would soften.
        val strength = FloatArray(n) { i ->
            val rel = sc[i] / max(lum[i], 1e-4f)
            MIN_STRENGTH + (1f - MIN_STRENGTH) * smoothstep(QUIET_SIGMA, NOISY_SIGMA, rel)
        }
        return Chroma(qw, qh, cr, cb, strength, dLum)
    }

    /**
     * Brightness noise reduction at quad scale, for night shots where grain covers fine detail:
     * an edge-aware average of each quad's brightness with its neighbours, where only steps well
     * beyond the noise count as edges. Applied in part only ([LUMA_MAX] at most), and only where the
     * noise is a visible share of the brightness, so some fine grain stays and the photo keeps the
     * texture of a photo rather than a painting; well-lit areas are untouched. Null when nothing
     * in the photo is noisy enough to need it.
     */
    private fun luma(qw: Int, qh: Int, lum: FloatArray, sl: FloatArray): FloatArray? {
        val n = qw * qh
        val amount = FloatArray(n) { i -> LUMA_MAX * smoothstep(LUMA_FROM, LUMA_FULL, sl[i] / max(lum[i], 1e-4f)) }
        if (amount.none { it > 0.01f }) return null
        var cur = lum
        repeat(LUMA_PASSES) { pass ->
            val src = cur
            val out = FloatArray(n)
            for (qy in 0 until qh) for (qx in 0 until qw) {
                val i = qy * qw + qx
                if (amount[i] <= 0f) { out[i] = src[i]; continue }
                val sig = LUMA_K * sl[i] * (if (pass == 0) 1f else 0.6f)
                val inv = 1f / (2f * sig * sig + 1e-12f)
                var acc = 0f
                var ws = 0f
                for (dy in -RADIUS..RADIUS) {
                    val yy = min(qh - 1, max(0, qy + dy))
                    for (dx in -RADIUS..RADIUS) {
                        val j = yy * qw + min(qw - 1, max(0, qx + dx))
                        val d = src[j] - src[i]
                        val e = d * d * inv + (dx * dx + dy * dy) * SPATIAL
                        if (e > CUTOFF) continue
                        val wgt = fastExp(-e)
                        acc += wgt * src[j]
                        ws += wgt
                    }
                }
                out[i] = acc / ws
            }
            cur = out
        }
        return FloatArray(n) { i -> (cur[i] - lum[i]) * amount[i] }
    }

    /** One edge-aware pass over colour differences [cr], [cb] (see [chroma]); [shrink] tightens the colour test. */
    private fun bilateral(qw: Int, qh: Int, lum: FloatArray, cr: FloatArray, cb: FloatArray, sc: FloatArray, shrink: Float): Pair<FloatArray, FloatArray> {
        val n = qw * qh
        val outR = FloatArray(n)
        val outB = FloatArray(n)
        for (qy in 0 until qh) for (qx in 0 until qw) {
            val i = qy * qw + qx
            val sigC = sc[i] * shrink
            val sigL = sc[i] * 0.7f
            val invL = 1f / (2f * (LUM_K * sigL) * (LUM_K * sigL) + 1e-12f)
            val invC = 1f / (2f * (CHROMA_K * sigC) * (CHROMA_K * sigC) + 1e-12f)
            var wr = 0f
            var wb = 0f
            var ws = 0f
            for (dy in -RADIUS..RADIUS) {
                val yy = min(qh - 1, max(0, qy + dy))
                for (dx in -RADIUS..RADIUS) {
                    val j = yy * qw + min(qw - 1, max(0, qx + dx))
                    val dl = lum[j] - lum[i]
                    val dr = cr[j] - cr[i]
                    val db = cb[j] - cb[i]
                    val e = dl * dl * invL + (dr * dr + db * db) * invC
                    if (e > CUTOFF) continue
                    val wgt = fastExp(-e)
                    wr += wgt * cr[j]
                    wb += wgt * cb[j]
                    ws += wgt
                }
            }
            outR[i] = wr / ws
            outB[i] = wb / ws
        }
        return outR to outB
    }

    /**
     * Moves the balanced camera colour [px] toward the smoothed chroma at photosite ([x], [y]),
     * keeping its brightness (R + 2G + B) / 4.
     */
    fun chromaAt(c: Chroma, x: Int, y: Int, px: FloatArray) {
        val fx = (x - 0.5f) / 2f
        val fy = (y - 0.5f) / 2f
        val x0 = min(c.qw - 1, max(0, fx.toInt()))
        val y0 = min(c.qh - 1, max(0, fy.toInt()))
        val x1 = min(c.qw - 1, x0 + 1)
        val y1 = min(c.qh - 1, y0 + 1)
        val tx = (fx - x0).coerceIn(0f, 1f)
        val ty = (fy - y0).coerceIn(0f, 1f)
        fun bl(a: FloatArray): Float {
            val top = a[y0 * c.qw + x0] + (a[y0 * c.qw + x1] - a[y0 * c.qw + x0]) * tx
            val bottom = a[y1 * c.qw + x0] + (a[y1 * c.qw + x1] - a[y1 * c.qw + x0]) * tx
            return top + (bottom - top) * ty
        }
        val dl = c.dLum
        if (dl != null) {
            val d = bl(dl)
            px[0] += d; px[1] += d; px[2] += d
        }
        val k = bl(c.strength)
        if (k <= 0f) return
        val lum = (px[0] + 2f * px[1] + px[2]) / 4f
        val d1 = (px[0] - px[1]) + (bl(c.cr) - (px[0] - px[1])) * k
        val d2 = (px[2] - px[1]) + (bl(c.cb) - (px[2] - px[1])) * k
        val g = lum - (d1 + d2) / 4f
        px[0] = g + d1
        px[1] = g
        px[2] = g + d2
    }

    /** e^x for x in [−CUTOFF, 0], to about 0.2%: the bilateral weights need no more. */
    private fun fastExp(x: Float): Float {
        val t = 1f + x / 256f
        var r = t * t
        r *= r; r *= r; r *= r; r *= r; r *= r; r *= r; r *= r
        return r
    }

    private fun smoothstep(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        /**
         * The noise of [mosaic] (raw levels 0..1, before white balance): variance against level
         * from the green pair of each quad, binned by level, with a robust (median) spread per bin
         * so edges and texture count little, fitted to S·x + O.
         *
         * Hair, skin and leaves fill whole photos with texture, which the green pair can't tell from
         * noise: a selfie read twice its real noise and its detail was smoothed away. So the camera's
         * own [profile], lowered by the [effectiveFrames] averaged into the photo, is the ceiling
         * (plus [PROFILE_ROOM]); 0 frames turns the ceiling off.
         */
        fun of(mosaic: FloatArray, w: Int, h: Int, cfa: IntArray, profile: DoubleArray?, effectiveFrames: Double = 1.0): RawDenoise {
            val ceiling = profileModel(profile)?.takeIf { effectiveFrames > 0.0 }?.let { (s, o) ->
                val share = PROFILE_ROOM / max(1.0, effectiveFrames)
                s * share to o * share
            }
            val greens = (0 until 4).filter { cfa[it] == 1 }
            if (greens.size == 2 && w >= 8 && h >= 8) {
                val bins = Array(LEVEL_BINS) { FloatArray(MAX_PER_BIN) }
                val filled = IntArray(LEVEL_BINS)
                val step = max(1, (w / 2) * (h / 2) / (LEVEL_BINS * MAX_PER_BIN / 2))
                var q = 0
                for (qy in 0 until h / 2) for (qx in 0 until w / 2) {
                    if (q++ % step != 0) continue
                    val a = mosaic[(qy * 2 + greens[0] / 2) * w + qx * 2 + greens[0] % 2]
                    val b = mosaic[(qy * 2 + greens[1] / 2) * w + qx * 2 + greens[1] % 2]
                    val level = 0.5f * (a + b)
                    if (level >= CLIP_LEVEL) continue
                    val bin = min(LEVEL_BINS - 1, (sqrt(max(0f, level)) * LEVEL_BINS).toInt())
                    if (filled[bin] < MAX_PER_BIN) bins[bin][filled[bin]++] = abs(a - b)
                }
                // Variance of one photosite per bin: (1.4826 · median |a − b|)² / 2.
                var sx = 0.0; var sy = 0.0; var sxx = 0.0; var sxy = 0.0; var n = 0.0
                for (bin in 0 until LEVEL_BINS) {
                    if (filled[bin] < MIN_PER_BIN) continue
                    val d = bins[bin].copyOf(filled[bin]).also { it.sort() }
                    val sigma = 1.4826 * d[d.size / 2] / sqrt(2.0)
                    val x = ((bin + 0.5) / LEVEL_BINS).let { it * it }
                    val v = sigma * sigma
                    val wgt = filled[bin].toDouble()
                    sx += wgt * x; sy += wgt * v; sxx += wgt * x * x; sxy += wgt * x * v; n += wgt
                }
                if (n > 0.0) {
                    val det = n * sxx - sx * sx
                    val slope = if (det > 1e-18) (n * sxy - sx * sy) / det else 0.0
                    val fitS = max(0.0, slope)
                    val fitO = max(MIN_O, (sy - fitS * sx) / n)
                    if (fitS > 0.0 || fitO > MIN_O) {
                        if (ceiling == null) return RawDenoise(fitS, fitO)
                        return RawDenoise(min(fitS, ceiling.first), min(fitO, max(MIN_O, ceiling.second)))
                    }
                }
            }
            return profileModel(profile)?.let { (s, o) -> RawDenoise(s, o) } ?: RawDenoise(DEFAULT_S, DEFAULT_O)
        }

        /** The camera's NoiseProfile (pairs S, O per plane) averaged over its planes; null without a usable one. */
        private fun profileModel(profile: DoubleArray?): Pair<Double, Double>? {
            val planes = (profile?.size ?: 0) / 2
            if (profile == null || planes == 0) return null
            val s = (0 until planes).sumOf { profile[it * 2] } / planes
            val o = (0 until planes).sumOf { profile[it * 2 + 1] } / planes
            return (s to o).takeIf { s > 0.0 && o >= 0.0 }
        }

        /** How far above the camera's own noise model the measured noise may go. */
        private const val PROFILE_ROOM = 1.2

        private const val LEVEL_BINS = 16
        private const val MAX_PER_BIN = 4096
        private const val MIN_PER_BIN = 200
        private const val CLIP_LEVEL = 0.9f
        private const val MIN_O = 1e-8

        /** A middling ISO's noise for photos too small to measure and files without a NoiseProfile. */
        private const val DEFAULT_S = 4e-4
        private const val DEFAULT_O = 2e-6
        private const val EPS = 1e-5f

        /** A hot photosite is more than this times its brightest neighbour, plus [HOT_SIGMAS] of noise. */
        private const val HOT_RATIO = 1.6f
        private const val HOT_SIGMAS = 8f

        /** A cold photosite is below this share of its darkest neighbour, less [COLD_SIGMAS] of noise. */
        private const val COLD_RATIO = 0.5f
        private const val COLD_SIGMAS = 5f

        private const val RADIUS = 2
        private const val PASSES = 2
        private const val LUM_K = 2.5f
        private const val CHROMA_K = 2.5f
        private const val CUTOFF = 9f

        /** The coarse level is this many quads across, and blends in from/fully at this relative noise. */
        private const val COARSE = 4
        private const val COARSE_FROM = 0.08f
        private const val COARSE_FULL = 0.25f

        /** Photosite-level noise reduction: at most this share, fading in between these relative noises. */
        private const val PHOTOSITE_MAX = 0.75f
        private const val PHOTOSITE_FROM = 0.04f
        private const val PHOTOSITE_FULL = 0.25f
        private const val PHOTOSITE_K = 2f
        private const val PHOTOSITE_TEST_LEVEL = 0.02f

        /** Brightness noise reduction: at most this share, fading in between these relative noises. */
        private const val LUMA_MAX = 0.7f
        private const val LUMA_FROM = 0.02f
        private const val LUMA_FULL = 0.12f
        private const val LUMA_K = 2f
        private const val LUMA_PASSES = 2
        /** Spatial fall-off per quad² of the brightness average, so the centre counts most. */
        private const val SPATIAL = 0.15f

        /** Share of smoothed colour where the chroma noise is negligible, and the relative noise where it fades in. */
        private const val MIN_STRENGTH = 0.35f
        private const val QUIET_SIGMA = 0.01f
        private const val NOISY_SIGMA = 0.05f
    }
}
