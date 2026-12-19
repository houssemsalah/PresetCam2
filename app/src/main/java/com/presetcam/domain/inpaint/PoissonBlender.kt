package com.presetcam.domain.inpaint

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Poisson (gradient-domain) blending, Pérez, Gangnet and Blake 2003.
 *
 * A fill copied from elsewhere in the photo has the right texture but often a slightly wrong
 * brightness or colour: a patch of wall from the shady side, sky from lower down. Poisson blending
 * keeps the fill's own gradients (its texture) and lets its low frequencies follow the real
 * pixels around it, so the seam disappears.
 *
 * Written in the membrane form that is exactly equivalent: result = synth + d, where d is the
 * smoothest correction (Laplace's equation, Δd = 0) that matches `base − synth` on the region's
 * edge. d is solved with Jacobi-preconditioned conjugate gradients; large regions are first solved
 * on a coarser grid, since d is smooth by construction, and only refined at full size.
 */
object PoissonBlender {
    /** Above this many unknowns the correction is first solved on a coarser grid. */
    const val DIRECT_LIMIT: Int = 60_000
    private const val EPS = 1e-6f

    /**
     * @property iterations conjugate-gradient iterations at full size, summed over channels.
     * @property residual final relative residual, the worst channel.
     * @property correction the mean absolute colour correction applied inside the hole; a large
     *   value means the copied pixels came from somewhere quite different in tone.
     */
    class Result(val image: InpaintImage, val iterations: Int, val residual: Float, val correction: Float)

    /**
     * Blends [synth] into [base].
     *
     * @param region pixels where [synth] holds a valid synthesis; must reach at least two pixels
     *   past [hole] all round so the edge has real fill values to compare.
     * @param hole pixels that must be fully replaced.
     * @param ringFeather how many pixels outside the hole the blended result fades back to [base],
     *   keeping the photo's real detail just outside the fill. Defaults to the region's width.
     */
    fun blend(
        base: InpaintImage,
        synth: InpaintImage,
        region: HoleMask,
        hole: HoleMask,
        ringFeather: Float? = null,
        maxIterations: Int = 400,
        tolerance: Float = 1e-4f,
        cancel: CancelSignal = CancelSignal.NEVER,
    ): Result {
        val w = base.width
        val h = base.height
        require(synth.width == w && synth.height == h && region.width == w && region.height == h && hole.width == w && hole.height == h) {
            "Blend inputs must share one size"
        }
        val n = w * h
        val inRegion = BooleanArray(n) { region.hole[it] || hole.hole[it] }
        // Unknowns: region pixels whose 4-neighbours are all in the region (or off the image).
        // The rest of the region is the edge, where the correction is known: base − synth.
        val unknown = BooleanArray(n)
        val edge = BooleanArray(n)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (!inRegion[i]) continue
            val inner = (x == 0 || inRegion[i - 1]) && (x == w - 1 || inRegion[i + 1]) && (y == 0 || inRegion[i - w]) && (y == h - 1 || inRegion[i + w])
            if (inner) unknown[i] = true else edge[i] = true
        }
        val out = base.copy()
        val unknownCount = unknown.count { it }
        if (unknownCount == 0) {
            for (i in 0 until n) if (hole.hole[i]) copyPixel(synth.data, out.data, i)
            return Result(out, 0, 0f, 0f)
        }
        val edgeDiff = FloatArray(n * 3)
        for (i in 0 until n) if (edge[i]) for (c in 0 until 3) edgeDiff[i * 3 + c] = base.data[i * 3 + c] - synth.data[i * 3 + c]

        val init = if (unknownCount > DIRECT_LIMIT) coarseGuess(w, h, unknown, edge, edgeDiff, cancel) else null
        val grid = Grid(w, h, unknown)
        val d = FloatArray(n * 3)
        var iterations = 0
        var worst = 0f
        val sweeps = if (init != null) min(maxIterations, 80) else maxIterations
        for (c in 0 until 3) {
            val solved = grid.solve(edgeDiff, c, init, sweeps, tolerance, cancel)
            iterations += solved.iterations
            worst = max(worst, solved.residual)
            for (k in 0 until grid.count) d[grid.pixel[k] * 3 + c] = solved.x[k]
        }
        for (i in 0 until n) if (edge[i]) for (c in 0 until 3) d[i * 3 + c] = edgeDiff[i * 3 + c]

        // Composite: fully blended inside the hole, fading to the untouched photo across the ring.
        val dist = hole.distanceToHole()
        val ring = ringFeather ?: ringWidth(dist, inRegion)
        var corr = 0.0
        var holeCount = 0
        for (i in 0 until n) {
            if (!inRegion[i]) continue
            val alpha = if (hole.hole[i]) 1f else 1f - InpaintMath.smoothstep(0f, max(1f, ring), dist[i])
            if (alpha <= 0f) continue
            for (c in 0 until 3) {
                val v = (synth.data[i * 3 + c] + d[i * 3 + c]).coerceIn(0f, 1f)
                out.data[i * 3 + c] = base.data[i * 3 + c] * (1f - alpha) + v * alpha
            }
            if (hole.hole[i]) {
                corr += (kotlin.math.abs(d[i * 3]) + kotlin.math.abs(d[i * 3 + 1]) + kotlin.math.abs(d[i * 3 + 2])) / 3.0
                holeCount++
            }
        }
        return Result(out, iterations, worst, if (holeCount == 0) 0f else (corr / holeCount).toFloat())
    }

    private fun ringWidth(dist: FloatArray, inRegion: BooleanArray): Float {
        var m = 0f
        for (i in dist.indices) if (inRegion[i] && dist[i] != Float.MAX_VALUE) m = max(m, dist[i])
        return m
    }

    private fun copyPixel(src: FloatArray, dst: FloatArray, i: Int) {
        dst[i * 3] = src[i * 3]
        dst[i * 3 + 1] = src[i * 3 + 1]
        dst[i * 3 + 2] = src[i * 3 + 2]
    }

    /**
     * Solves the correction on a grid [factor] times coarser and samples it back up, as the
     * starting point for the full-size solve. Coarse cells holding edge pixels take their mean
     * edge value; cells holding only unknowns are unknown.
     */
    private fun coarseGuess(w: Int, h: Int, unknown: BooleanArray, edge: BooleanArray, edgeDiff: FloatArray, cancel: CancelSignal): FloatArray {
        val count = unknown.count { it }
        var factor = 2
        while (count / (factor * factor) > DIRECT_LIMIT) factor *= 2
        val cw = (w + factor - 1) / factor
        val ch = (h + factor - 1) / factor
        val cn = cw * ch
        val cEdgeSum = FloatArray(cn * 3)
        val cEdgeCnt = IntArray(cn)
        val cHasUnknown = BooleanArray(cn)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val ci = (y / factor) * cw + x / factor
            if (edge[i]) {
                for (c in 0 until 3) cEdgeSum[ci * 3 + c] += edgeDiff[i * 3 + c]
                cEdgeCnt[ci]++
            } else if (unknown[i]) {
                cHasUnknown[ci] = true
            }
        }
        val cUnknown = BooleanArray(cn) { cHasUnknown[it] && cEdgeCnt[it] == 0 }
        val cEdge = FloatArray(cn * 3)
        val cDefined = BooleanArray(cn)
        for (ci in 0 until cn) {
            if (cEdgeCnt[ci] > 0) {
                for (c in 0 until 3) cEdge[ci * 3 + c] = cEdgeSum[ci * 3 + c] / cEdgeCnt[ci]
                cDefined[ci] = true
            }
        }
        // Coarse cells that are neither edge nor unknown are outside: their neighbours treat them
        // as free (no constraint), which the Grid does by only linking unknown-to-unknown and
        // reading edge values from cEdge, which is zero there. Mark them defined only if edge.
        val grid = Grid(cw, ch, cUnknown)
        val coarse = FloatArray(cn * 3)
        for (ci in 0 until cn) if (cDefined[ci]) for (c in 0 until 3) coarse[ci * 3 + c] = cEdge[ci * 3 + c]
        for (c in 0 until 3) {
            val s = grid.solve(cEdge, c, null, 2000, 1e-5f, cancel, edgeDefined = cDefined)
            for (k in 0 until grid.count) coarse[grid.pixel[k] * 3 + c] = s.x[k]
        }
        for (ci in 0 until cn) if (cUnknown[ci]) cDefined[ci] = true
        // Bilinear sample of the defined coarse cells at each fine pixel centre.
        val fine = FloatArray(w * h * 3)
        for (y in 0 until h) {
            val fy = ((y + 0.5f) / factor - 0.5f).coerceIn(0f, (ch - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(y0 + 1, ch - 1)
            val ty = fy - y0
            for (x in 0 until w) {
                val i = y * w + x
                if (!unknown[i]) continue
                val fx = ((x + 0.5f) / factor - 0.5f).coerceIn(0f, (cw - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(x0 + 1, cw - 1)
                val tx = fx - x0
                val idx = intArrayOf(y0 * cw + x0, y0 * cw + x1, y1 * cw + x0, y1 * cw + x1)
                val wts = floatArrayOf((1 - tx) * (1 - ty), tx * (1 - ty), (1 - tx) * ty, tx * ty)
                var ws = 0f
                val acc = FloatArray(3)
                for (k in 0 until 4) {
                    if (!cDefined[idx[k]]) continue
                    ws += wts[k]
                    for (c in 0 until 3) acc[c] += wts[k] * coarse[idx[k] * 3 + c]
                }
                if (ws > 0f) for (c in 0 until 3) fine[i * 3 + c] = acc[c] / ws
            }
        }
        return fine
    }

    /** The unknown pixels of one masked grid, numbered, with the 4-neighbour Laplacian on them. */
    private class Grid(val w: Int, val h: Int, val unknown: BooleanArray) {
        val index = IntArray(w * h) { -1 }
        val pixel: IntArray
        val count: Int

        init {
            var k = 0
            for (i in unknown.indices) if (unknown[i]) index[i] = k++
            count = k
            pixel = IntArray(count)
            for (i in unknown.indices) if (index[i] >= 0) pixel[index[i]] = i
        }

        class Solved(val x: FloatArray, val iterations: Int, val residual: Float)

        /**
         * Solves L·x = b for channel [c]: for each unknown p, deg(p)·x_p − Σ unknown neighbours =
         * Σ known neighbours' edge values. Neighbours off the image don't count (free edge).
         * When [edgeDefined] is given, only those known neighbours constrain the solution.
         */
        fun solve(
            edgeValues: FloatArray,
            c: Int,
            init: FloatArray?,
            maxIterations: Int,
            tolerance: Float,
            cancel: CancelSignal,
            edgeDefined: BooleanArray? = null,
        ): Solved {
            val diag = FloatArray(count)
            val b = FloatArray(count)
            for (k in 0 until count) {
                val i = pixel[k]
                val x = i % w
                val y = i / w
                var deg = 0
                var rhs = 0f
                fun neighbour(j: Int) {
                    if (index[j] >= 0) {
                        deg++
                    } else if (edgeDefined == null || edgeDefined[j]) {
                        deg++
                        rhs += edgeValues[j * 3 + c]
                    }
                }
                if (x > 0) neighbour(i - 1)
                if (x < w - 1) neighbour(i + 1)
                if (y > 0) neighbour(i - w)
                if (y < h - 1) neighbour(i + w)
                diag[k] = deg + EPS
                b[k] = rhs
            }
            val xs = FloatArray(count) { k -> init?.get(pixel[k] * 3 + c) ?: 0f }
            val res = FloatArray(count)
            applyA(xs, res, diag)
            for (k in 0 until count) res[k] = b[k] - res[k]
            val bNorm = sqrt(b.fold(0.0) { a, v -> a + v.toDouble() * v }).toFloat().coerceAtLeast(1e-12f)
            val z = FloatArray(count) { res[it] / diag[it] }
            val p = z.copyOf()
            val ap = FloatArray(count)
            var rz = dot(res, z)
            var it = 0
            var rel = norm(res) / bNorm
            while (it < maxIterations && rel > tolerance) {
                if ((it and 31) == 0 && cancel.isCancelled()) throw InpaintCancelledException()
                applyA(p, ap, diag)
                val pap = dot(p, ap)
                if (pap <= 0.0) break
                val alpha = (rz / pap).toFloat()
                for (k in 0 until count) {
                    xs[k] += alpha * p[k]
                    res[k] -= alpha * ap[k]
                }
                for (k in 0 until count) z[k] = res[k] / diag[k]
                val rzNew = dot(res, z)
                val beta = (rzNew / rz).toFloat()
                for (k in 0 until count) p[k] = z[k] + beta * p[k]
                rz = rzNew
                it++
                rel = norm(res) / bNorm
            }
            return Solved(xs, it, rel)
        }

        private fun applyA(v: FloatArray, out: FloatArray, diag: FloatArray) {
            for (k in 0 until count) {
                val i = pixel[k]
                val x = i % w
                val y = i / w
                var s = diag[k] * v[k]
                if (x > 0) { val j = index[i - 1]; if (j >= 0) s -= v[j] }
                if (x < w - 1) { val j = index[i + 1]; if (j >= 0) s -= v[j] }
                if (y > 0) { val j = index[i - w]; if (j >= 0) s -= v[j] }
                if (y < h - 1) { val j = index[i + w]; if (j >= 0) s -= v[j] }
                out[k] = s
            }
        }

        private fun dot(a: FloatArray, b: FloatArray): Double {
            var s = 0.0
            for (k in 0 until count) s += a[k].toDouble() * b[k]
            return s
        }

        private fun norm(a: FloatArray): Float = sqrt(dot(a, a)).toFloat()
    }
}
