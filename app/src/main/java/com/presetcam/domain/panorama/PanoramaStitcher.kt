package com.presetcam.domain.panorama

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/** One frame of a sweep with the phone's orientation when it was taken (radians). */
data class PanoShot(val source: PanoSource, val yawRad: Float, val pitchRad: Float, val rollRad: Float)

/** What the stitch did, for the diagnostics log and the tests. */
data class StitchReport(
    val frames: Int,
    /** Frame pairs placed by image matching; the rest followed the gyroscope. */
    val matchedPairs: Int,
    val gyroPairs: Int,
    val focalPx: Float,
    val fieldOfViewDegrees: Float,
    val width: Int,
    val height: Int,
)

class PanoramaResult(val image: ArgbImage, val report: StitchReport)

/**
 * Stitches a guided sweep into one cylindrical panorama, on the phone:
 *  1. every frame is projected onto a cylinder (CylinderWarp), with the phone's roll undone;
 *  2. neighbours are matched on small copies (FrameAligner), with the gyroscope as the starting
 *     guess and the fallback for blank sky or walls; the focal length is refined from the matches;
 *  3. exposure and white balance are evened out with per-frame RGB gains measured in the overlaps;
 *  4. the horizon slope from a tilted sweep is straightened;
 *  5. at full size each frame is placed (re-matched to the pixel), joined to the panorama along the
 *     path where both frames agree best (so a walking person is not cut in half), and blended in two
 *     bands: broad light over a wide zone, fine detail over a few pixels, which leaves no visible seam
 *     and no ghosting;
 *  6. the ragged edges are cropped to the largest clean rectangle.
 */
object PanoramaStitcher {

    data class Options(
        /** Size of the copies used for matching. */
        val alignScale: Float = 0.25f,
        /** Below this NCC a match is distrusted and the gyroscope places the frame. */
        val minScore: Float = 0.45f,
        /** Longest side of the result; a wider sweep is stitched at a smaller scale to keep memory in check. */
        val maxWidth: Int = 12_000,
    )

    fun stitch(
        shots: List<PanoShot>,
        focalPx: Float,
        options: Options = Options(),
        progress: (Float) -> Unit = {},
    ): PanoramaResult {
        require(shots.size >= 2) { "A panorama needs at least two frames" }
        require(focalPx > 0f) { "Focal length must be positive" }
        // Always stitch left to right: a sweep to the left is the same sweep read backwards.
        val deltas = shots.zipWithNext { a, b -> wrap(b.yawRad - a.yawRad) }
        val leftward = deltas.sum() < 0f
        val ordered = if (leftward) shots.reversed() else shots
        val yawSteps = ordered.zipWithNext { a, b -> abs(wrap(b.yawRad - a.yawRad)) }
        val pitchSteps = ordered.zipWithNext { a, b -> b.pitchRad - a.pitchRad }

        var focal = focalPx
        var plan = planLayout(ordered, yawSteps, pitchSteps, focal, options)
        refinedFocal(plan, yawSteps, focal, options.alignScale)?.let { better ->
            focal = better
            plan = planLayout(ordered, yawSteps, pitchSteps, focal, options)
        }
        progress(PLAN_SHARE)

        // Full-size positions, with the horizon slope taken out.
        val (fw0, _) = CylinderWarp.size(ordered[0].source.width, ordered[0].source.height, focal, 1f)
        val fullWidth = plan.x.last() / options.alignScale + fw0
        val outScale = (options.maxWidth / fullWidth).coerceAtMost(1f)
        val inv = outScale / options.alignScale
        val xs = plan.x.map { it * inv }
        val ysRaw = plan.y.map { it * inv }
        val slope = slopeOf(xs, ysRaw)
        val xsFull = xs.map { it.roundToInt() }
        val ysFull = xs.indices.map { (ysRaw[it] - slope * xs[it]).roundToInt() }

        val (fw, fh) = CylinderWarp.size(ordered[0].source.width, ordered[0].source.height, focal, outScale)
        val minX = xsFull.min()
        val minY = ysFull.min()
        val canvasW = xsFull.max() - minX + fw + 2 * MARGIN
        val canvasH = ysFull.max() - minY + fh + 2 * MARGIN
        val canvas = ArgbImage(canvasW, canvasH)
        var rightEdge = 0
        for (i in ordered.indices) {
            val warped = CylinderWarp.warp(ordered[i].source, focal, ordered[i].rollRad, outScale, plan.gains[i])
            var px = xsFull[i] - minX + MARGIN
            var py = ysFull[i] - minY + MARGIN
            if (i > 0) {
                val (ddx, ddy) = refineAgainstCanvas(canvas, warped, px, py)
                px = (px + ddx).coerceIn(0, canvasW - warped.width)
                py = (py + ddy).coerceIn(0, canvasH - warped.height)
            }
            composite(canvas, warped, px, py, rightEdge)
            rightEdge = maxOf(rightEdge, px + warped.width)
            progress(PLAN_SHARE + (1f - PLAN_SHARE) * (i + 1) / ordered.size)
        }
        val cropped = cropToClean(canvas)
        val sweep = ordered.zipWithNext { a, b -> abs(wrap(b.yawRad - a.yawRad)) }.sum()
        val frameFov = 2f * kotlin.math.atan(((ordered[0].source.width - 1) / 2f) / focal)
        return PanoramaResult(
            cropped,
            StitchReport(
                frames = ordered.size,
                matchedPairs = plan.matched,
                gyroPairs = ordered.size - 1 - plan.matched,
                focalPx = focal * outScale,
                fieldOfViewDegrees = Math.toDegrees((sweep + frameFov).toDouble()).toFloat(),
                width = cropped.width,
                height = cropped.height,
            ),
        )
    }

    /** Positions (at align scale) and gains of every frame, plus the measured pair offsets. */
    private class Layout(
        val x: List<Float>,
        val y: List<Float>,
        val gains: List<ChannelGains>,
        val matched: Int,
        /** Per pair: measured dx at align scale, or null when the gyroscope was used. */
        val measuredDx: List<Int?>,
    )

    private fun planLayout(
        shots: List<PanoShot>,
        yawSteps: List<Float>,
        pitchSteps: List<Float>,
        focal: Float,
        options: Options,
    ): Layout {
        val s = options.alignScale
        val small = shots.map { CylinderWarp.warp(it.source, focal, it.rollRad, s) }
        val grays = small.map { FrameAligner.Gray.of(it) }
        val x = ArrayList<Float>(shots.size).apply { add(0f) }
        val y = ArrayList<Float>(shots.size).apply { add(0f) }
        val ratios = ArrayList<ChannelGains>(shots.size).apply { add(ChannelGains.IDENTITY) }
        val measured = ArrayList<Int?>(shots.size)
        var matched = 0
        for (i in 1 until shots.size) {
            val expDx = (focal * s * yawSteps[i - 1]).roundToInt()
            val expDy = (-focal * s * pitchSteps[i - 1]).roundToInt()
            val w = grays[i].width
            val h = grays[i].height
            val found = FrameAligner.align(
                grays[i - 1], grays[i],
                expectedDx = expDx, expectedDy = expDy,
                rangeX = maxOf(SEARCH_MIN_PX, (w * SEARCH_X_FRACTION).roundToInt()),
                rangeY = maxOf(SEARCH_MIN_PX, (h * SEARCH_Y_FRACTION).roundToInt() + abs(expDy)),
            )
            val use = found?.takeIf { it.score >= options.minScore && it.dx > 0 && it.dx < w }
            val dx = use?.dx ?: expDx
            val dy = use?.dy ?: expDy
            if (use != null) matched++
            measured += use?.dx
            x += x.last() + dx
            y += y.last() + dy
            ratios += overlapRatio(small[i - 1], small[i], dx, dy)
        }
        return Layout(x, y, normalisedGains(ratios), matched, measured)
    }

    /**
     * Focal length implied by the matches (pixels moved per radian turned), used when it differs
     * enough to matter. Sums over the sweep, so gyroscope noise on the frames in between cancels.
     */
    private fun refinedFocal(plan: Layout, yawSteps: List<Float>, focal: Float, scale: Float): Float? {
        var moved = 0f
        var turned = 0f
        var pairs = 0
        plan.measuredDx.forEachIndexed { i, dx ->
            if (dx != null) {
                moved += dx
                turned += yawSteps[i]
                pairs++
            }
        }
        if (pairs < 2 || turned < MIN_TURN_FOR_FOCAL) return null
        val estimate = moved / (scale * turned)
        val clamped = estimate.coerceIn(focal * (1f - FOCAL_CLAMP), focal * (1f + FOCAL_CLAMP))
        return if (abs(clamped / focal - 1f) > FOCAL_TOLERANCE) clamped else null
    }

    /** Mean colour of [prev] over mean colour of [cur] where both overlap: the gain that makes cur match prev. */
    private fun overlapRatio(prev: ArgbImage, cur: ArgbImage, dx: Int, dy: Int): ChannelGains {
        var sr = 0.0; var sg = 0.0; var sb = 0.0
        var tr = 0.0; var tg = 0.0; var tb = 0.0
        var n = 0
        for (yy in 0 until cur.height step 2) {
            val py = yy + dy
            if (py < 0 || py >= prev.height) continue
            for (xx in 0 until cur.width step 2) {
                val px = xx + dx
                if (px < 0 || px >= prev.width) continue
                val a = prev.pixels[py * prev.width + px]
                val b = cur.pixels[yy * cur.width + xx]
                if ((a ushr 24) == 0 || (b ushr 24) == 0) continue
                // Clipped highlights and black shadows say nothing about exposure.
                val la = luma(a)
                val lb = luma(b)
                if (la < DARK || la > BRIGHT || lb < DARK || lb > BRIGHT) continue
                sr += (a ushr 16) and 0xFF; sg += (a ushr 8) and 0xFF; sb += a and 0xFF
                tr += (b ushr 16) and 0xFF; tg += (b ushr 8) and 0xFF; tb += b and 0xFF
                n++
            }
        }
        if (n < MIN_GAIN_SAMPLES) return ChannelGains.IDENTITY
        fun r(num: Double, den: Double): Float = if (den <= 0.0) 1f else (num / den).toFloat().coerceIn(MIN_RATIO, MAX_RATIO)
        return ChannelGains(r(sr, tr), r(sg, tg), r(sb, tb))
    }

    /** Chains pair ratios into per-frame gains whose geometric mean is 1, so overall exposure is kept. */
    private fun normalisedGains(ratios: List<ChannelGains>): List<ChannelGains> {
        val chained = ArrayList<ChannelGains>(ratios.size)
        var acc = ChannelGains.IDENTITY
        for (r in ratios) {
            acc = acc * r
            chained += acc
        }
        fun mean(sel: (ChannelGains) -> Float): Float = exp(chained.sumOf { ln(sel(it).toDouble()) } / chained.size).toFloat()
        val mr = mean { it.r }
        val mg = mean { it.g }
        val mb = mean { it.b }
        return chained.map { ChannelGains(it.r / mr, it.g / mg, it.b / mb) }
    }

    /** Least-squares slope of y against x (0 for a single point). */
    private fun slopeOf(xs: List<Float>, ys: List<Float>): Float {
        val n = xs.size
        if (n < 2) return 0f
        val mx = xs.average()
        val my = ys.average()
        var num = 0.0
        var den = 0.0
        for (i in 0 until n) {
            num += (xs[i] - mx) * (ys[i] - my)
            den += (xs[i] - mx) * (xs[i] - mx)
        }
        return if (den == 0.0) 0f else (num / den).toFloat()
    }

    /** Pixel-level correction of a frame's place against what is already on the canvas. */
    private fun refineAgainstCanvas(canvas: ArgbImage, frame: ArgbImage, px: Int, py: Int): Pair<Int, Int> {
        val r = REFINE_PX
        val x0 = (px - r).coerceAtLeast(0)
        val y0 = (py - r).coerceAtLeast(0)
        val x1 = (px + frame.width + r).coerceAtMost(canvas.width)
        val y1 = (py + frame.height + r).coerceAtMost(canvas.height)
        val crop = ArgbImage(x1 - x0, y1 - y0)
        for (yy in y0 until y1) System.arraycopy(canvas.pixels, yy * canvas.width + x0, crop.pixels, (yy - y0) * crop.width, crop.width)
        val prev = FrameAligner.Gray.of(crop)
        val cur = FrameAligner.Gray.of(frame)
        var best = 0 to 0
        var bestScore = Float.NEGATIVE_INFINITY
        for (dy in -r..r) {
            for (dx in -r..r) {
                val s = FrameAligner.ncc(prev, cur, px - x0 + dx, py - y0 + dy, step = REFINE_STEP) ?: continue
                if (s > bestScore) {
                    bestScore = s
                    best = dx to dy
                }
            }
        }
        return best
    }

    /**
     * Puts [frame] on the canvas at (px, py). Where it overlaps what is there (columns px until
     * [rightEdge]) it is joined along the best seam and blended in two bands.
     */
    private fun composite(canvas: ArgbImage, frame: ArgbImage, px: Int, py: Int, rightEdge: Int) {
        val x0 = px
        val x1 = minOf(rightEdge, px + frame.width)
        val stripW = x1 - x0
        if (stripW >= MIN_STRIP_PX) blendStrip(canvas, frame, px, py, x0, stripW)
        val from = if (stripW >= MIN_STRIP_PX) stripW else 0
        // The rest of the frame (and a too-thin overlap) goes in as it is where the frame has pixels.
        for (fy in 0 until frame.height) {
            val crow = (py + fy) * canvas.width
            val frow = fy * frame.width
            for (fx in from until frame.width) {
                val c = frame.pixels[frow + fx]
                if ((c ushr 24) != 0) {
                    val idx = crow + px + fx
                    if (fx >= x1 - px || (canvas.pixels[idx] ushr 24) == 0) canvas.pixels[idx] = c
                }
            }
        }
    }

    private fun blendStrip(canvas: ArgbImage, frame: ArgbImage, px: Int, py: Int, x0: Int, w: Int) {
        val h = frame.height
        val n = w * h
        val oldPx = IntArray(n)
        val newPx = IntArray(n)
        for (yy in 0 until h) {
            System.arraycopy(canvas.pixels, (py + yy) * canvas.width + x0, oldPx, yy * w, w)
            System.arraycopy(frame.pixels, yy * frame.width + (x0 - px), newPx, yy * w, w)
        }
        val seam = bestSeam(oldPx, newPx, w, h)
        // Mask: 1 where the new frame wins.
        val mask = FloatArray(n)
        val valid = BooleanArray(n)
        for (yy in 0 until h) {
            val s = seam[yy]
            for (xx in 0 until w) {
                val i = yy * w + xx
                val ov = (oldPx[i] ushr 24) != 0
                val nv = (newPx[i] ushr 24) != 0
                valid[i] = ov || nv
                mask[i] = if (nv && (xx >= s || !ov)) 1f else 0f
            }
        }
        // The mask's blur must stay inside the strip so its edges meet the untouched pixels exactly.
        val lowMask = mask.copyOf()
        boxBlur3(lowMask, w, h, maxOf(1, (w * WIDE_FRACTION / 3f).roundToInt()))
        val fineMask = mask.copyOf()
        boxBlur3(fineMask, w, h, FINE_RADIUS)
        for (i in 0 until n) {
            // Where only one frame has a pixel, it alone decides.
            val ov = (oldPx[i] ushr 24) != 0
            val nv = (newPx[i] ushr 24) != 0
            if (!ov || !nv) {
                lowMask[i] = mask[i]
                fineMask[i] = mask[i]
            }
        }
        val lowRadius = maxOf(2, (w * LOW_BAND_FRACTION / 3f).roundToInt())
        val out = IntArray(n)
        val a = FloatArray(n)
        val b = FloatArray(n)
        val channels = intArrayOf(16, 8, 0)
        val result = Array(3) { FloatArray(0) }
        for ((ci, shift) in channels.withIndex()) {
            for (i in 0 until n) {
                val ov = (oldPx[i] ushr 24) != 0
                val nv = (newPx[i] ushr 24) != 0
                val av = if (ov) ((oldPx[i] ushr shift) and 0xFF).toFloat() else -1f
                val bv = if (nv) ((newPx[i] ushr shift) and 0xFF).toFloat() else -1f
                // Fill each frame's holes with the other, so blurs never pull in black.
                a[i] = if (av >= 0f) av else if (bv >= 0f) bv else 0f
                b[i] = if (bv >= 0f) bv else if (av >= 0f) av else 0f
            }
            val lowA = a.copyOf().also { boxBlur3(it, w, h, lowRadius) }
            val lowB = b.copyOf().also { boxBlur3(it, w, h, lowRadius) }
            val res = FloatArray(n)
            for (i in 0 until n) {
                val ml = lowMask[i]
                val mh = fineMask[i]
                res[i] = lowA[i] * (1f - ml) + lowB[i] * ml + (a[i] - lowA[i]) * (1f - mh) + (b[i] - lowB[i]) * mh
            }
            result[ci] = res
        }
        for (i in 0 until n) {
            out[i] = if (valid[i]) argb(result[0][i], result[1][i], result[2][i]) else 0
        }
        for (yy in 0 until h) System.arraycopy(out, yy * w, canvas.pixels, (py + yy) * canvas.width + x0, w)
    }

    /**
     * Lowest-cost top-to-bottom path through the overlap (dynamic programming over colour
     * difference), kept to its middle so the blend zones fit on both sides.
     */
    internal fun bestSeam(oldPx: IntArray, newPx: IntArray, w: Int, h: Int): IntArray {
        val lo = (w * SEAM_MARGIN).roundToInt().coerceIn(0, w - 1)
        val hi = (w * (1f - SEAM_MARGIN)).roundToInt().coerceIn(lo, w - 1)
        val centre = (lo + hi) / 2f
        val half = maxOf(1f, (hi - lo) / 2f)
        val acc = FloatArray(w * h)
        val from = IntArray(w * h)
        for (yy in 0 until h) {
            for (xx in 0 until w) {
                val i = yy * w + xx
                val cost = if (xx < lo || xx > hi) {
                    Float.MAX_VALUE / 4f
                } else {
                    val o = oldPx[i]
                    val nw = newPx[i]
                    val base = if ((o ushr 24) != 0 && (nw ushr 24) != 0) {
                        (abs(((o ushr 16) and 0xFF) - ((nw ushr 16) and 0xFF)) +
                            abs(((o ushr 8) and 0xFF) - ((nw ushr 8) and 0xFF)) +
                            abs((o and 0xFF) - (nw and 0xFF))) / 3f
                    } else {
                        ONE_SIDED_COST
                    }
                    base + CENTRE_BIAS * abs(xx - centre) / half
                }
                if (yy == 0) {
                    acc[i] = cost
                    from[i] = xx
                } else {
                    var best = xx
                    var bestVal = acc[i - w]
                    if (xx > 0 && acc[i - w - 1] < bestVal) { best = xx - 1; bestVal = acc[i - w - 1] }
                    if (xx < w - 1 && acc[i - w + 1] < bestVal) { best = xx + 1; bestVal = acc[i - w + 1] }
                    acc[i] = minOf(Float.MAX_VALUE / 2f, cost + bestVal)
                    from[i] = best
                }
            }
        }
        val seam = IntArray(h)
        var col = lo
        val last = (h - 1) * w
        for (xx in lo..hi) if (acc[last + xx] < acc[last + col]) col = xx
        for (yy in h - 1 downTo 0) {
            seam[yy] = col
            col = from[yy * w + col]
        }
        return seam
    }

    /** Three passes of a box blur, close to a Gaussian; edges are clamped. */
    internal fun boxBlur3(data: FloatArray, w: Int, h: Int, radius: Int) {
        if (radius <= 0) return
        val tmp = FloatArray(data.size)
        repeat(3) {
            boxPass(data, tmp, w, h, radius, horizontal = true)
            boxPass(tmp, data, w, h, radius, horizontal = false)
        }
    }

    private fun boxPass(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val stride = if (horizontal) 1 else w
        val norm = 1f / (2 * r + 1)
        for (line in 0 until lines) {
            val base = if (horizontal) line * w else line
            var sum = 0f
            for (k in -r..r) sum += src[base + k.coerceIn(0, len - 1) * stride]
            for (k in 0 until len) {
                dst[base + k * stride] = sum * norm
                val add = (k + r + 1).coerceAtMost(len - 1)
                val drop = (k - r).coerceAtLeast(0)
                sum += src[base + add * stride] - src[base + drop * stride]
            }
        }
    }

    /**
     * Largest rectangle without empty pixels: the frames' curved top and bottom edges and any
     * up-and-down drift are cut away, trimming the two ends a little when that keeps more height.
     */
    internal fun cropToClean(canvas: ArgbImage): ArgbImage {
        val w = canvas.width
        val h = canvas.height
        val top = IntArray(w) { h }
        val bottom = IntArray(w) { -1 }
        for (xx in 0 until w) {
            // Longest run of filled pixels in this column.
            var bestStart = 0
            var bestLen = 0
            var runStart = -1
            for (yy in 0..h) {
                val filled = yy < h && (canvas.pixels[yy * w + xx] ushr 24) != 0
                if (filled && runStart < 0) runStart = yy
                if (!filled && runStart >= 0) {
                    if (yy - runStart > bestLen) { bestLen = yy - runStart; bestStart = runStart }
                    runStart = -1
                }
            }
            if (bestLen > 0) {
                top[xx] = bestStart
                bottom[xx] = bestStart + bestLen - 1
            }
        }
        val cols = (0 until w).filter { bottom[it] >= 0 }
        require(cols.isNotEmpty()) { "Nothing was stitched" }
        val first = cols.first()
        val last = cols.last()
        val maxTrim = ((last - first) * MAX_END_TRIM).roundToInt()
        var best = Triple(first, last, 0L)
        var bestTop = 0
        var bestBottom = -1
        val stepTrim = maxOf(1, maxTrim / TRIM_STEPS)
        var trimL = 0
        while (trimL <= maxTrim) {
            var trimR = 0
            while (trimR <= maxTrim) {
                val l = first + trimL
                val r = last - trimR
                if (r > l) {
                    var t = 0
                    var b = h - 1
                    for (xx in l..r) {
                        t = maxOf(t, top[xx]); b = minOf(b, bottom[xx])
                    }
                    val area = (r - l + 1).toLong() * maxOf(0, b - t + 1)
                    if (area > best.third) {
                        best = Triple(l, r, area)
                        bestTop = t
                        bestBottom = b
                    }
                }
                trimR += stepTrim
            }
            trimL += stepTrim
        }
        require(bestBottom >= bestTop) { "The frames do not share a common strip" }
        val outW = best.second - best.first + 1
        val outH = bestBottom - bestTop + 1
        val out = ArgbImage(outW, outH)
        for (yy in 0 until outH) {
            val src = (bestTop + yy) * w + best.first
            for (xx in 0 until outW) out.pixels[yy * outW + xx] = canvas.pixels[src + xx] or OPAQUE
        }
        return out
    }

    private fun luma(c: Int): Int = (77 * ((c ushr 16) and 0xFF) + 150 * ((c ushr 8) and 0xFF) + 29 * (c and 0xFF)) shr 8

    /** Angle difference in (-π, π]. */
    fun wrap(a: Float): Float {
        var x = a
        val twoPi = (2.0 * PI).toFloat()
        while (x > PI) x -= twoPi
        while (x <= -PI) x += twoPi
        return x
    }

    private const val PLAN_SHARE = 0.25f
    private const val MARGIN = 8
    private const val SEARCH_X_FRACTION = 0.18f
    private const val SEARCH_Y_FRACTION = 0.10f
    private const val SEARCH_MIN_PX = 6
    private const val MIN_TURN_FOR_FOCAL = 0.6f
    private const val FOCAL_CLAMP = 0.25f
    private const val FOCAL_TOLERANCE = 0.04f
    private const val DARK = 16
    private const val BRIGHT = 240
    private const val MIN_GAIN_SAMPLES = 50
    private const val MIN_RATIO = 0.6f
    private const val MAX_RATIO = 1.6f
    private const val REFINE_PX = 3
    private const val REFINE_STEP = 3
    private const val MIN_STRIP_PX = 12
    /** Blend zone of broad light, as a share of the overlap width (each side of the seam). */
    private const val WIDE_FRACTION = 0.14f
    private const val LOW_BAND_FRACTION = 0.10f
    private const val FINE_RADIUS = 1
    private const val SEAM_MARGIN = 0.22f
    private const val CENTRE_BIAS = 6f
    private const val ONE_SIDED_COST = 80f
    private const val MAX_END_TRIM = 0.06f
    private const val TRIM_STEPS = 12
    private const val OPAQUE = 0xFF000000.toInt()
}
