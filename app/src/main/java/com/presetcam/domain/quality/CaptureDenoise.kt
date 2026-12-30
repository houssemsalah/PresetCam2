package com.presetcam.domain.quality

import com.presetcam.domain.edit.Adjust
import com.presetcam.domain.edit.AdjustGeometry
import com.presetcam.domain.edit.AdjustPlan
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.NoiseProfile
import com.presetcam.domain.edit.NoiseSampler
import com.presetcam.domain.edit.Wavelet
import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.max
import kotlin.math.min

/**
 * Luma noise reduction for a single-frame photo whose grain the phone left in (IQ8, review C3).
 *
 * The phone's own still-capture noise reduction is asked for at full quality ([com.presetcam.domain.DetailTuner.stillNoiseReduction]);
 * this pass is the safety net for when it still leaves visible grain: a phone that ignores the
 * request, a RAW + JPEG capture, or a user who chose Fast. It runs only on a photo whose measured
 * noise ([NoiseEstimate.sigma], 8-bit luma levels) is above [START], so a clean photo is never
 * touched, and its strength follows that noise ([amountFor]) toward the grain of the camera's
 * own high-quality shots (Samsung's HQ Pro 1x frame reads about 1.1 levels on a flat wall), not
 * to zero: a little grain stays, as Samsung's and Apple's single frames keep it.
 *
 * It is the editor's Noise reduction, unchanged (scale by scale Wiener gains against the photo's
 * own noise profile, edges guarded by the coarser scales), run on the full photo band by band;
 * its colour companion is left to the finishing pass's own colour step ([Adjust.lumaNoisePlan]).
 * One noise profile is measured first, from every [PROFILE_STRIDE]th band across the whole
 * photo, so every band uses the same reading and no band edge can show.
 */
object CaptureDenoise {
    /** Measured noise (8-bit luma levels) below which nothing happens: clean single frames read 0.3 to 1.1. */
    const val START: Float = 1.6f

    /** Noise at which the strength is [REF_AMOUNT]: the Pro 1x RAW + JPEG shots of the Dec 25 run read 2.7 to 2.9. */
    const val REF_NOISE: Float = 2.8f

    /**
     * Noise reduction at [REF_NOISE]. On his three Pro 1x shots, with the finishing pass after it,
     * flat-wall grain goes from 3.6-3.9 levels to about 1.3 (Samsung's own HQ frame reads 1.1)
     * and texture stays at 109-110% of the photo; 0.25 left 1.7-1.9 with visible mottling.
     */
    const val REF_AMOUNT: Float = 0.4f

    /** Never stronger than this, however noisy: a single frame stays photographic, not plastic. */
    const val MAX_AMOUNT: Float = 0.5f

    /** A brightness band's noise reading is held to this many times the median band's ([capped]). */
    const val BIN_CAP: Float = 1.8f

    /** Bands of the photo the noise profile reads: one in this many, spread over its whole height (a 12 MP photo gives some 400 000 samples). */
    const val PROFILE_STRIDE: Int = 2

    /** Rows per band; each band reads [AdjustPlan.pad] more above and below. */
    const val BAND_ROWS: Int = 128

    /** Floats per pixel of a band in flight: RGB, luma, three wavelet levels, their energies, base, the colour companion's planes, the detail recovery's luma, removed part and tensor, and its texture map with its two blurs and energy. */
    private const val FLOATS_PER_PIXEL: Int = 42

    /** Strength for a photo measuring [sigma] levels of noise: 0 up to [START], [REF_AMOUNT] at [REF_NOISE], at most [MAX_AMOUNT]. */
    fun amountFor(sigma: Float): Float =
        if (sigma <= START) 0f else ((sigma - START) / (REF_NOISE - START) * REF_AMOUNT).coerceAtMost(MAX_AMOUNT)

    /** Bytes [apply] needs on top of the photo with [threads] bands in flight, plus the boundary rows it keeps. */
    fun workingBytes(width: Int, height: Int, threads: Int): Long {
        val pad = padFor(width, height)
        val bands = (height + BAND_ROWS - 1) / BAND_ROWS
        val boundary = (bands - 1).coerceAtLeast(0).toLong() * 2 * pad * width * 4
        val perBand = (BAND_ROWS + 2L * pad) * width * (4L * FLOATS_PER_PIXEL + 8)
        return boundary + perBand * threads.coerceAtLeast(1)
    }

    /** Context rows above and below each band. */
    fun padFor(width: Int, height: Int): Int =
        max(Adjust.lumaNoisePlan(0f, geometry(width, height), NoiseProfile.white(0f)).pad + OrientedDetail.REACH, OrientedDetail.CONTEXT)

    /**
     * Reduces [target]'s luma noise in place at [amount] (0..1), then gives back the texture it
     * took ([OrientedDetail]). [noise] is the photo's measured grain ([NoiseEstimate.sigma], or [NoiseEstimate.effective] for an enlarged crop).
     * [parallel] runs `task(i)` for i in 0 until count, in any order, on any threads. Reads and
     * writes of [target] are serialised.
     */
    fun apply(
        target: PixelRows,
        amount: Float,
        noise: Float = NoiseEstimate.sigma(target),
        parallel: (count: Int, task: (Int) -> Unit) -> Unit = { n, task -> for (i in 0 until n) task(i) },
    ) {
        if (amount <= 0f) return
        val w = target.width
        val h = target.height
        if (w < 16 || h < 16) return
        val geometry = geometry(w, h)
        val plan = Adjust.lumaNoisePlan(amount.coerceAtMost(1f), geometry, profile(target))
        // Detail recovery reads the noise-reduced rows up to REACH beyond the band, and those
        // rows need the full noise-reduction context of their own, so no band edge can show.
        val reach = OrientedDetail.REACH
        val pad = padFor(w, h)
        val bands = (h + BAND_ROWS - 1) / BAND_ROWS
        // Rows next to a band boundary as captured, so a band never reads a neighbour's output.
        val boundary = HashMap<Int, IntArray>()
        for (s in 1 until bands) {
            val y = s * BAND_ROWS
            for (yy in max(0, y - pad) until min(h, y + pad)) {
                if (yy !in boundary) boundary[yy] = IntArray(w).also { target.read(yy, 1, it) }
            }
        }
        val lock = Any()
        parallel(bands) { s ->
            val y0 = s * BAND_ROWS
            val y1 = min(h, y0 + BAND_ROWS)
            val e0 = max(0, y0 - pad)
            val e1 = min(h, y1 + pad)
            val own = IntArray((y1 - y0) * w)
            synchronized(lock) { target.read(y0, y1 - y0, own) }
            val ext = IntArray((e1 - e0) * w)
            for (yy in e0 until e1) {
                val src = if (yy in y0 until y1) own else boundary.getValue(yy)
                System.arraycopy(src, if (yy in y0 until y1) (yy - y0) * w else 0, ext, (yy - e0) * w, w)
            }
            val image = toImage(ext, w, e1 - e0)
            val before = image.let { im -> FloatArray(ext.size) { 0.299f * im.r.values[it] + 0.587f * im.g.values[it] + 0.114f * im.b.values[it] } }
            Adjust.apply(image, plan, null, max(0, y0 - e0 - reach), min(e1 - e0, y1 - e0 + reach), 0, e0)
            OrientedDetail.recover(before, image, y0 - e0, y1 - e0, noise)
            val r = image.r.values
            val g = image.g.values
            val b = image.b.values
            val off = (y0 - e0) * w
            for (i in own.indices) own[i] = pack(r[off + i], g[off + i], b[off + i])
            synchronized(lock) { target.write(y0, y1 - y0, own) }
        }
    }

    /** The photo's noise profile, read band by band with enough overlap that every row is sampled once. */
    internal fun profile(source: PixelRows): NoiseProfile {
        val w = source.width
        val h = source.height
        val overlap = Wavelet.CONTEXT + 1
        val sampler = NoiseSampler()
        val rows = IntArray((BAND_ROWS + 2 * overlap) * w)
        var top = 0
        while (top < h) {
            val bottom = min(h, top + BAND_ROWS)
            if ((top / BAND_ROWS) % PROFILE_STRIDE != 0) {
                top = bottom
                continue
            }
            val readTop = max(0, top - overlap)
            val readBottom = min(h, bottom + overlap)
            val n = readBottom - readTop
            source.read(readTop, n, rows)
            sampler.add(toImage(rows, w, n))
            top = bottom
        }
        return capped(sampler.build())
    }

    /**
     * The profile with any brightness band far above the others brought down to [BIN_CAP] times
     * their median. Sensor noise changes smoothly with brightness (his noisy Pro frames: 0.9 to
     * 2.5 levels from shadow to highlight); a band that reads far above that has no smooth area
     * to measure on and read its texture (a sheer curtain, a bright window) as noise, and the
     * noise reduction would flatten it. The editor keeps the raw reading, since its user sees
     * the result; this pass runs unseen, so it must not guess high.
     */
    internal fun capped(profile: NoiseProfile): NoiseProfile {
        val v = profile.values()
        val sorted = v.sorted()
        val median = (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2f
        val cap = BIN_CAP * median
        val scale = FloatArray(v.size) { if (v[it] > cap) cap / v[it] else 1f }
        if (scale.all { it == 1f }) return profile
        val levels = Array(Wavelet.LEVELS) { l -> profile.levelValues(l).let { a -> FloatArray(a.size) { a[it] * scale[it] } } }
        val chroma = profile.chromaValues().let { c -> FloatArray(c.size) { c[it] * scale[it] } }
        return NoiseProfile(levels, chroma)
    }

    private fun geometry(width: Int, height: Int) = AdjustGeometry(width, height, Frame(0f, 0f, 1f))

    private fun toImage(argb: IntArray, w: Int, rows: Int): RgbImage {
        val n = w * rows
        return RgbImage(
            Plane(w, rows, FloatArray(n) { ((argb[it] shr 16) and 0xFF) * INV_255 }),
            Plane(w, rows, FloatArray(n) { ((argb[it] shr 8) and 0xFF) * INV_255 }),
            Plane(w, rows, FloatArray(n) { (argb[it] and 0xFF) * INV_255 }),
        )
    }

    private fun pack(r: Float, g: Float, b: Float): Int {
        val rr = (r * 255f + 0.5f).toInt().coerceIn(0, 255)
        val gg = (g * 255f + 0.5f).toInt().coerceIn(0, 255)
        val bb = (b * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
    }

    private const val INV_255: Float = 1f / 255f
}
