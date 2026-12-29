package com.presetcam.domain.raw.superres

import com.presetcam.domain.stack.OffsetField
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Aligns a RAW burst frame to its reference to a few hundredths of a photosite, the precision the
 * super-resolution merge needs (an error of half a photosite would smear the very detail it adds).
 *
 * Works on each frame's half-size grey (the mean of every 2x2 Bayer quad, so colours never mix).
 * A handheld burst of a still scene moves as a whole: the hand slides and turns the phone a little
 * between frames, and the rolling shutter shears it. So the frame's motion is first measured as one
 * affine map over the whole picture, by a dense Gauss-Newton (Lucas-Kanade) fit on every pixel,
 * coarse to fine from an integer search on the coarsest level, with Huber weights so that things
 * that moved don't pull it. Both greys are low-passed first (Gaussian, sigma one quad pixel):
 * detail near the grey's own Nyquist limit is aliased differently in every frame (that difference
 * is the very detail the merge recovers) and would bias any gradient fit.
 *
 * Why no per-tile offsets (HDR+'s coarse-to-fine tile search, or a Lucas-Kanade step per tile):
 * on the chart, a free tile search locked onto a neighbouring period of fine periodic detail
 * (text, the Siemens star) up to 6 photosites off, and a per-tile refinement from the frame's own
 * motion still moved tiles on clean edges by 0.5 to 1.4 photosites, following its own
 * interpolation error, while the whole-picture fit stayed within 0.04 photosites RMS. Things
 * that really moved are left to [Robustness], which takes them from the reference alone: never a
 * ghost there, only no extra detail.
 */
object BurstAlign {
    /** Tile pitch on the grey (quad) grid: 32 photosites. */
    const val TILE: Int = 16

    private const val PARAMS = 6
    private const val SPARSE = 7
    private const val GLOBAL_SEARCH = 8
    private const val ALIAS_SIGMA = 1.0f
    private const val ALIAS_RADIUS = 3
    private const val MIN_LEVEL_SIDE = 40
    private const val MAX_LEVELS = 5
    private const val DENSE_ITERATIONS = 10
    private const val DENSE_DONE = 1e-4
    private const val MIN_DENSE_PIXELS = 64

    /** Below this gradient energy per pixel a tile has nothing to align on. */
    private const val FLAT = 1e-7f
    private const val GAIN_LOW = 0.03f
    private const val GAIN_HIGH = 0.8f
    private const val MIN_GAIN = 0.6f
    private const val MAX_GAIN = 1.6f
    private const val GAIN_DEAD = 0.02f
    private const val QUARTER = 0.25f
    private const val HALF = 0.5f
    private const val TIE = 1e-6f

    /** Huber threshold of the dense fit's residual, in noise sigmas of a grey difference. */
    private const val HUBER_SIGMAS = 3.0
    private const val RIDGE = 1e-6
    private const val SINGULAR = 1e-30


    /** A plane of the pyramid. */
    internal class Level(val w: Int, val h: Int, val v: FloatArray) {
        fun at(x: Int, y: Int): Float = v[min(h - 1, max(0, y)) * w + min(w - 1, max(0, x))]

        fun inside(x: Float, y: Float): Boolean = x >= 0f && y >= 0f && x <= w - 1f && y <= h - 1f

        fun bilinear(x: Float, y: Float): Float {
            val cx = x.coerceIn(0f, w - 1f)
            val cy = y.coerceIn(0f, h - 1f)
            val x0 = floor(cx).toInt()
            val y0 = floor(cy).toInt()
            val x1 = min(x0 + 1, w - 1)
            val y1 = min(y0 + 1, h - 1)
            val fx = cx - x0
            val fy = cy - y0
            val top = v[y0 * w + x0] + (v[y0 * w + x1] - v[y0 * w + x0]) * fx
            val bottom = v[y1 * w + x0] + (v[y1 * w + x1] - v[y1 * w + x0]) * fx
            return top + (bottom - top) * fy
        }

        fun down(): Level {
            val nw = w / 2
            val nh = h / 2
            return Level(nw, nh, FloatArray(nw * nh) { i ->
                val x = 2 * (i % nw)
                val y = 2 * (i / nw)
                QUARTER * (v[y * w + x] + v[y * w + x + 1] + v[(y + 1) * w + x] + v[(y + 1) * w + x + 1])
            })
        }
    }

    private fun pyramid(base: Level): List<Level> {
        val levels = mutableListOf(base)
        while (levels.size < MAX_LEVELS && min(levels.last().w, levels.last().h) / 2 >= MIN_LEVEL_SIDE) levels += levels.last().down()
        return levels
    }

    /**
     * The frame's motion: frame(x + dx(x, y), y + dy(x, y)) shows reference(x, y), with
     * dx = p0 + p1 (x - cx) + p2 (y - cy) and dy = p3 + p4 (x - cx) + p5 (y - cy) about the centre
     * (cx, cy) of the plane it was fitted on, in that plane's pixels.
     */
    class Motion(val p: DoubleArray, val cx: Double, val cy: Double) {
        fun dx(x: Float, y: Float): Float = (p[0] + p[1] * (x - cx) + p[2] * (y - cy)).toFloat()

        fun dy(x: Float, y: Float): Float = (p[3] + p[4] * (x - cx) + p[5] * (y - cy)).toFloat()

        /**
         * The same motion on the plane one pyramid level finer, centred on (ncx, ncy): a pixel x of
         * this plane is pixel 2x + 0.5 there (the 2x2 mean's centre).
         */
        fun finer(ncx: Double, ncy: Double): Motion {
            val ox = (ncx - HALF) / 2 - cx
            val oy = (ncy - HALF) / 2 - cy
            val q = doubleArrayOf(2 * (p[0] + p[1] * ox + p[2] * oy), p[1], p[2], 2 * (p[3] + p[4] * ox + p[5] * oy), p[4], p[5])
            return Motion(q, ncx, ncy)
        }
    }

    /**
     * Offsets of [frame] against [reference] (both quad greys of [qw] x [qh]), in photosites:
     * frame(x + dx, y + dy) shows what reference(x, y) shows; [noise] is the frames' noise.
     */
    fun align(reference: FloatArray, frame: FloatArray, qw: Int, qh: Int, noise: BurstNoise = BurstNoise.NONE): OffsetField {
        require(reference.size == qw * qh && frame.size == qw * qh)
        // Low-passed first: detail near the grey's own Nyquist limit is aliased, differently in every
        // frame (that difference is what the merge recovers), and would bias a gradient fit.
        val gain = gain(reference, frame)
        val ref = lowPass(reference, qw, qh)
        val frm = lowPass(scaled(frame, gain), qw, qh)
        return tiles(qw, qh, motion(ref, frm, qw, qh, noise))
    }

    /** The frame's whole-picture motion on the quad grid ([Motion]), from low-passed, exposure-matched greys. */
    internal fun motion(reference: FloatArray, frame: FloatArray, qw: Int, qh: Int, noise: BurstNoise): Motion {
        val ref = pyramid(Level(qw, qh, reference))
        val frm = pyramid(Level(qw, qh, frame))
        val top = ref.size - 1
        val (gx, gy) = global(ref[top], frm[top])
        var motion = Motion(doubleArrayOf(gx.toDouble(), 0.0, 0.0, gy.toDouble(), 0.0, 0.0), (ref[top].w - 1) / 2.0, (ref[top].h - 1) / 2.0)
        for (l in top downTo 0) {
            if (l < top) motion = motion.finer((ref[l].w - 1) / 2.0, (ref[l].h - 1) / 2.0)
            motion = dense(ref[l], frm[l], motion, greyVariance(ref[l], noise, l))
        }
        return motion
    }

    /** Gaussian blur of sigma [ALIAS_SIGMA] (quad pixels), edges clamped. */
    internal fun lowPass(src: FloatArray, w: Int, h: Int): FloatArray {
        val taps = FloatArray(2 * ALIAS_RADIUS + 1) { k -> kotlin.math.exp(-((k - ALIAS_RADIUS) * (k - ALIAS_RADIUS)) / (2f * ALIAS_SIGMA * ALIAS_SIGMA)) }
        val sum = taps.sum()
        for (k in taps.indices) taps[k] /= sum
        val tmp = FloatArray(src.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var a = 0f
                for (k in taps.indices) a += taps[k] * src[row + min(w - 1, max(0, x + k - ALIAS_RADIUS))]
                tmp[row + x] = a
            }
        }
        val out = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var a = 0f
            for (k in taps.indices) a += taps[k] * tmp[min(h - 1, max(0, y + k - ALIAS_RADIUS)) * w + x]
            out[y * w + x] = a
        }
        return out
    }

    private fun scaled(frame: FloatArray, gain: Float): FloatArray = if (gain == 1f) frame else FloatArray(frame.size) { frame[it] * gain }

    /** Noise variance of a grey pixel of pyramid level [l] (a mean of 4^l quads) at the plane's mean level. */
    private fun greyVariance(level: Level, noise: BurstNoise, l: Int): Double {
        var sum = 0.0
        var n = 0
        for (i in level.v.indices step SPARSE) {
            sum += level.v[i]
            n++
        }
        val mean = max(0.0, sum / max(1, n))
        var share = 1.0
        repeat(l) { share *= QUARTER }
        return max(FLAT.toDouble(), share * noise.grey(mean.toFloat()))
    }

    /**
     * Gauss-Newton on the six affine parameters over every pixel whose match lies inside the frame,
     * with the reference's gradient (the frames differ by a fraction of a pixel and a few hundredths
     * of a degree, so it stands for the frame's). Huber weights on the residual keep moving things
     * and the frame's own noise from pulling the fit.
     */
    private fun dense(r: Level, f: Level, start: Motion, variance: Double): Motion {
        val p = start.p.copyOf()
        val cx = start.cx
        val cy = start.cy
        val huber = HUBER_SIGMAS * sqrt(2 * variance)
        val m = DoubleArray(PARAMS * PARAMS)
        val b = DoubleArray(PARAMS)
        val j = DoubleArray(PARAMS)
        for (it in 0 until DENSE_ITERATIONS) {
            m.fill(0.0)
            b.fill(0.0)
            var used = 0
            for (y in 1 until r.h - 1) {
                val yc = y - cy
                val row = y * r.w
                for (x in 1 until r.w - 1) {
                    val xc = x - cx
                    val fx = (x + p[0] + p[1] * xc + p[2] * yc).toFloat()
                    val fy = (y + p[3] + p[4] * xc + p[5] * yc).toFloat()
                    if (!f.inside(fx, fy)) continue
                    val gx = HALF * (r.v[row + x + 1] - r.v[row + x - 1])
                    val gy = HALF * (r.v[row + r.w + x] - r.v[row - r.w + x])
                    val e = (f.bilinear(fx, fy) - r.v[row + x]).toDouble()
                    val ae = abs(e)
                    val wgt = if (ae <= huber) 1.0 else huber / ae
                    j[0] = gx.toDouble()
                    j[1] = gx * xc
                    j[2] = gx * yc
                    j[3] = gy.toDouble()
                    j[4] = gy * xc
                    j[5] = gy * yc
                    for (a in 0 until PARAMS) {
                        val wa = wgt * j[a]
                        b[a] += wa * e
                        for (c in a until PARAMS) m[a * PARAMS + c] += wa * j[c]
                    }
                    used++
                }
            }
            if (used < MIN_DENSE_PIXELS) break
            for (a in 0 until PARAMS) for (c in 0 until a) m[a * PARAMS + c] = m[c * PARAMS + a]
            // A little ridge keeps a plane with structure in one direction only from turning at random.
            val ridge = RIDGE * (m[0] + m[3 * PARAMS + 3])
            m[0] += ridge
            m[3 * PARAMS + 3] += ridge
            for (a in intArrayOf(1, 4)) m[a * PARAMS + a] += ridge * (cx * cx + 1)
            for (a in intArrayOf(2, 5)) m[a * PARAMS + a] += ridge * (cy * cy + 1)
            val step = solve(m, b) ?: break
            var size = 0.0
            for (a in 0 until PARAMS) {
                p[a] -= step[a]
                size += step[a] * step[a]
            }
            if (sqrt(size) < DENSE_DONE) break
        }
        return Motion(p, cx, cy)
    }

    /** Gaussian elimination with partial pivoting; null when singular. */
    private fun solve(m: DoubleArray, b: DoubleArray): DoubleArray? {
        val n = b.size
        val a = m.copyOf()
        val x = b.copyOf()
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) if (abs(a[row * n + col]) > abs(a[pivot * n + col])) pivot = row
            if (abs(a[pivot * n + col]) < SINGULAR) return null
            if (pivot != col) {
                for (k in 0 until n) {
                    val t = a[col * n + k]
                    a[col * n + k] = a[pivot * n + k]
                    a[pivot * n + k] = t
                }
                val t = x[col]
                x[col] = x[pivot]
                x[pivot] = t
            }
            for (row in col + 1 until n) {
                val factor = a[row * n + col] / a[col * n + col]
                if (factor == 0.0) continue
                for (k in col until n) a[row * n + k] -= factor * a[col * n + k]
                x[row] -= factor * x[col]
            }
        }
        for (row in n - 1 downTo 0) {
            var s = x[row]
            for (k in row + 1 until n) s -= a[row * n + k] * x[k]
            x[row] = s / a[row * n + row]
        }
        return x
    }

    /** The [motion] sampled at the centres of [OffsetField]'s tiles, in photosites. */
    internal fun tiles(qw: Int, qh: Int, motion: Motion): OffsetField {
        val tilesX = ceilDiv(qw, TILE)
        val tilesY = ceilDiv(qh, TILE)
        val dxs = FloatArray(tilesX * tilesY)
        val dys = FloatArray(tilesX * tilesY)
        for (ty in 0 until tilesY) for (tx in 0 until tilesX) {
            // OffsetField puts tile t's centre at photosite (t + 0.5) 2 TILE; quad q is centred on photosite 2q + 0.5.
            val cx = (tx + HALF) * TILE - QUARTER
            val cy = (ty + HALF) * TILE - QUARTER
            dxs[ty * tilesX + tx] = 2f * motion.dx(cx, cy)
            dys[ty * tilesX + tx] = 2f * motion.dy(cx, cy)
        }
        return OffsetField(tilesX, tilesY, 2f * TILE, dxs, dys)
    }

    /**
     * Brightness ratio reference / frame of the whole pictures' mid-tones, each frame on its own (exposure
     * can drift between RAW frames; a per-pixel ratio before alignment would read the hand's motion as
     * exposure). Under [GAIN_DEAD] the frames count as equally exposed.
     */
    private fun gain(reference: FloatArray, frame: FloatArray): Float {
        var a = 0.0
        var na = 0
        var b = 0.0
        var nb = 0
        for (i in reference.indices step SPARSE) {
            val r = reference[i]
            val f = frame[i]
            if (r in GAIN_LOW..GAIN_HIGH) {
                a += r
                na++
            }
            if (f in GAIN_LOW..GAIN_HIGH) {
                b += f
                nb++
            }
        }
        if (na == 0 || nb == 0 || b <= 0.0) return 1f
        val g = ((a / na) / (b / nb)).toFloat()
        return if (abs(g - 1f) < GAIN_DEAD) 1f else g.coerceIn(MIN_GAIN, MAX_GAIN)
    }

    private fun global(r: Level, f: Level): Pair<Int, Int> {
        var best = Float.MAX_VALUE
        var bx = 0
        var by = 0
        val m = min(GLOBAL_SEARCH, min(r.w, r.h) / 4)
        for (oy in -m..m) for (ox in -m..m) {
            val c = cost(r, f, m, m, r.w - m, r.h - m, ox, oy) + TIE * (abs(ox) + abs(oy))
            if (c < best) {
                best = c
                bx = ox
                by = oy
            }
        }
        return bx to by
    }

    /** Mean absolute difference of [r]'s window against [f] moved by (ox, oy). */
    private fun cost(r: Level, f: Level, x0: Int, y0: Int, x1: Int, y1: Int, ox: Int, oy: Int): Float {
        var sum = 0f
        var n = 0
        for (y in y0 until y1) {
            val fy = y + oy
            if (fy < 0 || fy >= f.h) continue
            val rr = y * r.w
            val fr = fy * f.w
            for (x in x0 until x1) {
                val fx = x + ox
                if (fx < 0 || fx >= f.w) continue
                sum += abs(r.v[rr + x] - f.v[fr + fx])
                n++
            }
        }
        return if (n * 4 < (x1 - x0) * (y1 - y0)) Float.MAX_VALUE / 2 else sum / n
    }

    private fun ceilDiv(a: Int, b: Int): Int = (a + b - 1) / b
}
