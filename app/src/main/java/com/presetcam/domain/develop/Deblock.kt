package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.max

/**
 * Where a JPEG's 8×8 compression blocks lie in a photo, in its own pixels at full size:
 * a block edge runs before every column x with (x − [phaseX]) a multiple of 8, and before every
 * row y with (y − [phaseY]) one. A phase of −1: no blocks found along that axis.
 *
 * The blocks show in a smooth sky as faint steps a level or two high. Dehaze lifts a hazy
 * area's large tones up to ten times (perceptual), and the steps with them, so a heavily
 * compressed photo's sky breaks into tiles (1.23.26 review, DEV-MIX-07). [Deblock] smooths the
 * steps before Dehaze sees them, and only where [detect] finds a grid: a camera's own JPEGs
 * (quality 95) show none and are left exactly as they are.
 */
data class BlockGrid(val phaseX: Int, val phaseY: Int) {
    init {
        require(phaseX in -1 until Deblock.BLOCK && phaseY in -1 until Deblock.BLOCK) { "Bad block grid" }
    }

    val any: Boolean get() = phaseX >= 0 || phaseY >= 0

    companion object {
        /** Rows read per band: 8 consecutive row edges, so every phase is seen. */
        private const val BAND = 11
        const val BAND_EVERY: Int = 64
        const val RATIO: Double = 1.4
        const val MARGIN: Double = 0.08
        const val MIN_SAMPLES: Int = 400

        /**
         * The block grid of an image [w]×[h] whose pixel (0, 0) is pixel ([originX], [originY]) of
         * the photo, or null when neither axis shows one. [row] fills its buffer with row y
         * (ARGB). Reads bands of 11 rows every [BAND_EVERY] rows, so a 12 MP photo costs about
         * 2 million pixel reads.
         *
         * Along each axis, the step across each of the 8 possible edge positions is averaged
         * over flat ground only (both sides' own slopes at most [Deblock.FLAT_MAX_LEVELS], the
         * step at most [Deblock.STEP_MAX_LEVELS]): texture and real edges say nothing about blocks.
         * A grid is the position whose mean step is over [RATIO] times the mean of the five positions
         * two or more pixels from it,
         * by at least [MARGIN] levels, from at least [MIN_SAMPLES] samples.
         */
        fun detect(w: Int, h: Int, originX: Int, originY: Int, row: (Int, IntArray) -> Unit): BlockGrid? {
            if (w < 4 * Deblock.BLOCK || h < 4 * Deblock.BLOCK) return null
            val sx = DoubleArray(Deblock.BLOCK)
            val nx = IntArray(Deblock.BLOCK)
            val sy = DoubleArray(Deblock.BLOCK)
            val ny = IntArray(Deblock.BLOCK)
            val rows = Array(BAND) { IntArray(w) }
            val luma = Array(BAND) { IntArray(w) }
            var y0 = 0
            while (y0 + BAND <= h) {
                for (k in 0 until BAND) {
                    row(y0 + k, rows[k])
                    val src = rows[k]
                    val dst = luma[k]
                    for (x in 0 until w) dst[x] = lumaOf(src[x])
                }
                for (k in 0 until BAND) {
                    val l = luma[k]
                    for (x in 2 until w - 1) add(l[x - 2], l[x - 1], l[x], l[x + 1], Math.floorMod(originX + x, Deblock.BLOCK), sx, nx)
                }
                for (k in 2 until BAND - 1) {
                    val phase = Math.floorMod(originY + y0 + k, Deblock.BLOCK)
                    val a = luma[k - 2]
                    val b = luma[k - 1]
                    val c = luma[k]
                    val d = luma[k + 1]
                    for (x in 0 until w step 2) add(a[x], b[x], c[x], d[x], phase, sy, ny)
                }
                y0 += BAND_EVERY
            }
            val px = phaseOf(sx, nx)
            val py = phaseOf(sy, ny)
            return if (px < 0 && py < 0) null else BlockGrid(px, py)
        }

        /** Detection on a whole ARGB image in memory. */
        fun detect(pixels: IntArray, w: Int, h: Int, originX: Int = 0, originY: Int = 0): BlockGrid? =
            detect(w, h, originX, originY) { y, buf -> System.arraycopy(pixels, y * w, buf, 0, w) }

        private fun lumaOf(c: Int): Int = (((c shr 16) and 0xFF) * 54 + ((c shr 8) and 0xFF) * 183 + (c and 0xFF) * 19) shr 8

        private fun add(p1: Int, p0: Int, q0: Int, q1: Int, phase: Int, s: DoubleArray, n: IntArray) {
            val sp = p0 - p1
            val sq = q1 - q0
            if (abs(sp) > Deblock.FLAT_MAX_LEVELS || abs(sq) > Deblock.FLAT_MAX_LEVELS) return
            val d = abs((q0 - p0) - (sp + sq) * 0.5)
            if (d > Deblock.STEP_MAX_LEVELS) return
            s[phase] += d
            n[phase]++
        }

        private fun phaseOf(s: DoubleArray, n: IntArray): Int {
            var best = -1
            var bestMean = -1.0
            for (k in 0 until Deblock.BLOCK) {
                if (n[k] == 0) continue
                val m = s[k] / n[k]
                if (m > bestMean) {
                    bestMean = m
                    best = k
                }
            }
            if (best < 0 || n[best] < MIN_SAMPLES) return -1
            // The positions either side of an edge see its step in their own slopes, so the
            // grid is judged against the five positions two or more pixels away from it.
            var others = 0.0
            var count = 0
            for (d in 2..Deblock.BLOCK - 2) {
                val k = (best + d) % Deblock.BLOCK
                if (n[k] == 0) continue
                others += s[k] / n[k]
                count++
            }
            if (count == 0) return -1
            val rest = others / count
            return if (bestMean >= rest * RATIO && bestMean - rest >= MARGIN) best else -1
        }

    }
}

/**
 * Smooths JPEG block steps in encoded (sRGB) colour, in place, before anything else of the
 * develop pipeline reads the image. It runs across the block edges [BlockGrid] found, first
 * along rows then along columns, in the photo's own pixels (frame scale 1: at smaller scales
 * the blocks are already averaged away). The GPU's DEBLOCK_H and DEBLOCK_V passes
 * ([DevelopShaders]) are the same arithmetic.
 *
 * At an edge between pixels p0 and q0 the step is what is left of q0 − p0 once the slope on
 * either side (p0 − p1, q1 − q0) is taken off, so a smooth gradient running through the edge is
 * not touched. The step is spread as a straight ramp over the 4 pixels on each side, the
 * pixels' own detail kept on top. It is taken in full up to half of [STEP_MAX_LEVELS] and not at
 * all past it, and only where both sides are flat (slopes up to half of [FLAT_MAX_LEVELS] in
 * full, none past it): a real edge or texture is never smoothed. The judgement is on luma; each
 * channel is moved by its own step.
 */
object Deblock {
    const val BLOCK: Int = 8

    /** Largest step across an edge (8-bit levels, after the slopes) taken as a block's. */
    const val STEP_MAX_LEVELS: Int = 6

    /** Largest slope on either side (8-bit levels per pixel) for the ground to count as flat. */
    const val FLAT_MAX_LEVELS: Int = 4

    /** Pixels of context the passes read beyond those they write. */
    const val REACH: Int = BLOCK

    private const val STEP_MAX = STEP_MAX_LEVELS / 255f
    private const val FLAT_MAX = FLAT_MAX_LEVELS / 255f

    /**
     * [r], [g], [b] ([w]×[h], encoded 0..1) deblocked in place; pixel (0, 0) is pixel
     * ([originX], [originY]) of the photo at full size.
     */
    fun apply(r: FloatArray, g: FloatArray, b: FloatArray, w: Int, h: Int, originX: Int, originY: Int, grid: BlockGrid) {
        if (grid.phaseX >= 0) pass(r, g, b, w, h, Math.floorMod(originX - grid.phaseX, BLOCK), true)
        if (grid.phaseY >= 0) pass(r, g, b, w, h, Math.floorMod(originY - grid.phaseY, BLOCK), false)
    }

    private fun pass(r: FloatArray, g: FloatArray, b: FloatArray, w: Int, h: Int, offset: Int, horizontal: Boolean) {
        val sr = r.copyOf()
        val sg = g.copyOf()
        val sb = b.copyOf()
        val o = FloatArray(3)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (shift(sr, sg, sb, w, h, x, y, offset, horizontal, o)) {
                r[i] = sr[i] + o[0]
                g[i] = sg[i] + o[1]
                b[i] = sb[i] + o[2]
            }
        }
    }

    /**
     * What pixel ([x], [y]) moves by, per channel, into [out]; false when it does not move.
     * [offset]: the pixel's coordinate plus this is a multiple of [BLOCK] at an edge's far side.
     */
    fun shift(r: FloatArray, g: FloatArray, b: FloatArray, w: Int, h: Int, x: Int, y: Int, offset: Int, horizontal: Boolean, out: FloatArray): Boolean {
        val c = if (horizontal) x else y
        val size = if (horizontal) w else h
        val j = Math.floorMod(c + offset + BLOCK / 2, BLOCK) - BLOCK / 2
        val e = c - j
        if (e - 2 < 0 || e + 1 > size - 1) return false
        val step = if (horizontal) 1 else w
        val q0 = if (horizontal) y * w + e else e * w + x
        val p0 = q0 - step
        val p1 = p0 - step
        val q1 = q0 + step
        val lp1 = luma(r, g, b, p1)
        val lp0 = luma(r, g, b, p0)
        val lq0 = luma(r, g, b, q0)
        val lq1 = luma(r, g, b, q1)
        val sp = lp0 - lp1
        val sq = lq1 - lq0
        val dl = (lq0 - lp0) - (sp + sq) * 0.5f
        val weight = (1f - smoothstep(STEP_MAX * 0.5f, STEP_MAX, abs(dl))) * (1f - smoothstep(FLAT_MAX * 0.5f, FLAT_MAX, max(abs(sp), abs(sq))))
        if (weight <= 0f) return false
        val ramp = weight * ((j + 0.5f) / BLOCK + 0.5f - if (j >= 0) 1f else 0f)
        out[0] = ramp * stepOf(r, p1, p0, q0, q1)
        out[1] = ramp * stepOf(g, p1, p0, q0, q1)
        out[2] = ramp * stepOf(b, p1, p0, q0, q1)
        return true
    }

    private fun stepOf(c: FloatArray, p1: Int, p0: Int, q0: Int, q1: Int): Float =
        ((c[q0] - c[p0]) - ((c[p0] - c[p1]) + (c[q1] - c[q0])) * 0.5f).coerceIn(-STEP_MAX, STEP_MAX)

    private fun luma(r: FloatArray, g: FloatArray, b: FloatArray, i: Int): Float = ColorMath.luminance(r[i], g[i], b[i])

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
