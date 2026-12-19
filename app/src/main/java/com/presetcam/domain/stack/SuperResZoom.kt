package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Zoom past the camera's own limit by merging a handheld burst (multi-frame super resolution, the
 * approach of Wronski et al., "Handheld Multi-Frame Super-Resolution", SIGGRAPH 2019).
 *
 * The camera stops at its longest zoom (10x on the S25 Ultra). A plain crop past that has fewer
 * pixels than the screen, and stretching it only makes the pixels bigger. A hand never holds still,
 * so every frame of a burst samples the scene at a slightly different sub-pixel position: together
 * they hold detail no single frame has. Each frame is aligned to the reference to a fraction of a
 * pixel (tile search, then Lucas-Kanade refinement), and every output pixel gathers the nearby
 * samples of all frames through a kernel shaped by the reference: long and thin along edges, so
 * edges stay crisp and their noise averages out, round and wide on flat areas. Samples that
 * disagree with the reference by more than noise can explain (something moved) are left out.
 *
 * Honest by construction: the output never has more pixels than the frames can fill. It is the crop
 * enlarged by at most [ZoomMerge.MAX_SCALE], and less when the frames barely moved (a tripod): then
 * the samples all fall on the same spots and there is no new detail to put in extra pixels.
 * [Result.detailGain] estimates the gain in resolved detail over a plain crop of the same zoom.
 *
 * @param factor how far past the frames' zoom to go (2 = 20x from 10x frames).
 */
class SuperResZoom(private val reference: ArgbFrame, val factor: Float) {
    init {
        require(factor >= 1f) { "Zoom factor must be at least 1" }
    }

    /** The crop of the reference that the zoomed photo shows, in reference pixels. */
    val cropWidth: Int = max(MIN_CROP, (reference.width / factor).roundToInt()).coerceAtMost(reference.width)
    val cropHeight: Int = max(MIN_CROP, (reference.height / factor).roundToInt()).coerceAtMost(reference.height)
    val cropX: Int = (reference.width - cropWidth) / 2
    val cropY: Int = (reference.height - cropHeight) / 2

    /** Scale of the accumulation grid over the crop: never more pixels than a whole frame. */
    val gridScale: Float = min(ZoomMerge.MAX_SCALE, factor)
    val outWidth: Int = max(1, (cropWidth * gridScale).roundToInt())
    val outHeight: Int = max(1, (cropHeight * gridScale).roundToInt())

    // Analysis region: the crop plus a margin, so tiles at the crop's edge see texture on both sides.
    private val regionX: Int = max(0, cropX - REGION_MARGIN)
    private val regionY: Int = max(0, cropY - REGION_MARGIN)
    private val regionW: Int = min(reference.width, cropX + cropWidth + REGION_MARGIN) - regionX
    private val regionH: Int = min(reference.height, cropY + cropHeight + REGION_MARGIN) - regionY

    private val refLuma: Plane = lumaRegion(reference)
    private val sigma: Float = max(FrameStats.noiseSigma(refLuma), MIN_SIGMA)
    private val refGradient: Plane = Raster.boxBlur(FrameStats.gradient(refLuma), 1)
    private val gradX: Plane
    private val gradY: Plane

    /** Inverse kernel covariance per region pixel: (a, b, c) of [[a, b], [b, c]], from the structure tensor. */
    private val kernelA: FloatArray
    private val kernelB: FloatArray
    private val kernelC: FloatArray

    private val sumR = FloatArray(outWidth * outHeight)
    private val sumG = FloatArray(outWidth * outHeight)
    private val sumB = FloatArray(outWidth * outHeight)
    private val weight = FloatArray(outWidth * outHeight)

    /** Region-pixel position of every output column / row (sub-pixel), shared by all frames. */
    private val columnPos = FloatArray(outWidth) { (cropX - regionX) + (it + 0.5f) / gridScale - 0.5f }
    private val rowPos = FloatArray(outHeight) { (cropY - regionY) + (it + 0.5f) / gridScale - 0.5f }

    private val phaseCells = BooleanArray(PHASE_TILES * PHASE_TILES * PHASE_BINS * PHASE_BINS)

    /** Frames merged so far, the reference included. */
    var frames: Int = 1
        private set
    private var acceptanceSum = 0.0

    init {
        val (gx, gy) = gradients(refLuma)
        gradX = gx
        gradY = gy
        val n = refLuma.size
        kernelA = FloatArray(n)
        kernelB = FloatArray(n)
        kernelC = FloatArray(n)
        buildKernels()
        // The reference's own samples fill the phase cell of every tile.
        for (ty in 0 until PHASE_TILES) for (tx in 0 until PHASE_TILES) markPhase(tx, ty, 0f, 0f)
    }

    /** Alignment and motion mask of one frame, ready for [accumulate]. */
    class Prepared internal constructor(
        val field: OffsetField,
        /** Share of the crop the merge uses from this frame (0..1); the rest is treated as motion. */
        val accepted: Float,
        internal val robustness: Plane,
    )

    /**
     * Aligns [frame] (same size as the reference) to a fraction of a pixel and finds where it
     * disagrees with the reference. Keeps no state, so the next frame can be prepared while
     * this one is accumulated.
     */
    fun prepare(frame: ArgbFrame): Prepared {
        require(frame.width == reference.width && frame.height == reference.height) { "Frame size differs from the reference" }
        val luma = lumaRegion(frame)
        val coarse = Aligner.align(refLuma, luma, 1)
        val field = refine(coarse, luma)
        val robustness = robustness(field, luma)
        var accepted = 0.0
        for (y in cropY - regionY until cropY - regionY + cropHeight) {
            for (x in cropX - regionX until cropX - regionX + cropWidth) accepted += robustness.values[y * regionW + x]
        }
        return Prepared(field, (accepted / (cropWidth.toDouble() * cropHeight)).toFloat(), robustness)
    }

    /** Adds the reference itself; call once, before any other frame. */
    fun accumulateReference(rowStart: Int, rowEnd: Int) {
        gather(reference, null, null, rowStart, rowEnd)
    }

    /** Adds [frame] for output rows [rowStart] until [rowEnd]. Safe for disjoint row ranges at once. */
    fun accumulate(frame: ArgbFrame, prepared: Prepared, rowStart: Int, rowEnd: Int) {
        gather(frame, prepared.field, prepared.robustness, rowStart, rowEnd)
    }

    /** Call once after every row of a frame has been accumulated. */
    fun frameDone(prepared: Prepared) {
        acceptanceSum += prepared.accepted
        frames++
        val field = prepared.field
        // Where the frame's samples land between the reference's: the sub-pixel phase of each region tile.
        for (ty in 0 until PHASE_TILES) {
            for (tx in 0 until PHASE_TILES) {
                val x = (cropX - regionX) + (tx + 0.5f) * cropWidth / PHASE_TILES
                val y = (cropY - regionY) + (ty + 0.5f) * cropHeight / PHASE_TILES
                val rx = x.toInt().coerceIn(0, regionW - 1)
                val ry = y.toInt().coerceIn(0, regionH - 1)
                if (prepared.robustness.values[ry * regionW + rx] < PHASE_MIN_WEIGHT) continue
                markPhase(tx, ty, field.dxAt(x, y), field.dyAt(x, y))
            }
        }
    }

    /** Share of the merged frames' pixels that were used (1 = nothing rejected as motion). */
    val acceptance: Float get() = ((acceptanceSum + 1.0) / frames).toFloat()

    /**
     * How well the frames' samples fill the gaps between the reference's (0..1): 1 when every
     * quarter-pixel position is covered by some frame, [1 / PHASE_BINS²] when nothing moved.
     */
    val coverage: Float
        get() {
            var filled = 0
            for (v in phaseCells) if (v) filled++
            return filled.toFloat() / phaseCells.size
        }

    /** The merged zoom. [sharpen] restores the crispness the kernels and resampling soften. */
    class Result(
        val frame: ArgbFrame,
        /** Output pixels per crop pixel (1 = the crop's own size). */
        val scale: Float,
        /** Estimated linear gain in resolved detail over a plain crop at the same zoom (1 = none). */
        val detailGain: Float,
        val coverage: Float,
        val frames: Int,
        val acceptance: Float,
    )

    fun result(sharpen: Float = DEFAULT_SHARPEN): Result {
        val cover = coverage
        val scale = supportedScale(gridScale, cover)
        val n = outWidth * outHeight
        val r = FloatArray(n)
        val g = FloatArray(n)
        val b = FloatArray(n)
        for (y in 0 until outHeight) {
            for (x in 0 until outWidth) {
                val i = y * outWidth + x
                val w = weight[i]
                if (w > MIN_TOTAL_WEIGHT) {
                    val inv = 1f / (w * 255f)
                    r[i] = sumR[i] * inv
                    g[i] = sumG[i] * inv
                    b[i] = sumB[i] * inv
                } else {
                    // No frame reached this pixel strongly enough: bilinear from the reference.
                    val p = bilinear(reference, regionX + columnPos[x], regionY + rowPos[y])
                    r[i] = ((p shr 16) and 0xFF) / 255f
                    g[i] = ((p shr 8) and 0xFF) / 255f
                    b[i] = (p and 0xFF) / 255f
                }
            }
        }
        var width = outWidth
        var height = outHeight
        var red = r
        var green = g
        var blue = b
        if (scale < gridScale - SCALE_EPS) {
            width = max(1, (cropWidth * scale).roundToInt())
            height = max(1, (cropHeight * scale).roundToInt())
            red = Resample.area(r, outWidth, outHeight, width, height)
            green = Resample.area(g, outWidth, outHeight, width, height)
            blue = Resample.area(b, outWidth, outHeight, width, height)
        }
        val gain = ZoomMerge.detailGain(scale, cover)
        val frame = StackTone.apply(width, height, red, green, blue, StackTone(shadowLift = 0f, sharpen = sharpen))
        return Result(frame, scale, gain, cover, frames, acceptance)
    }

    // ---- alignment ----------------------------------------------------------------------------

    private fun lumaRegion(frame: ArgbFrame): Plane {
        val out = FloatArray(regionW * regionH)
        val p = frame.pixels
        for (y in 0 until regionH) {
            val src = (regionY + y) * frame.width + regionX
            for (x in 0 until regionW) out[y * regionW + x] = ArgbFrame.lumaOf(p[src + x]) / ArgbFrame.LUMA_SCALE
        }
        return Plane(regionW, regionH, out)
    }

    /**
     * Lucas-Kanade refinement of every textured tile of [coarse]: the tile search finds whole and
     * roughly half pixels, which is enough for a stack but not for putting samples between pixels.
     */
    private fun refine(coarse: OffsetField, frame: Plane): OffsetField {
        val dx = coarse.dx.copyOf()
        val dy = coarse.dy.copyOf()
        val confidence = FloatArray(dx.size)
        val half = max(LK_MIN_HALF, (coarse.tileSize / 2f).roundToInt())
        for (ty in 0 until coarse.tilesY) {
            for (tx in 0 until coarse.tilesX) {
                val i = ty * coarse.tilesX + tx
                val cx = ((tx + 0.5f) * coarse.tileSize).toInt()
                val cy = ((ty + 0.5f) * coarse.tileSize).toInt()
                val x0 = max(1, cx - half)
                val y0 = max(1, cy - half)
                val x1 = min(regionW - 1, cx + half)
                val y1 = min(regionH - 1, cy + half)
                if (x1 - x0 < LK_MIN_HALF || y1 - y0 < LK_MIN_HALF) continue
                var sxx = 0f
                var sxy = 0f
                var syy = 0f
                for (y in y0 until y1) for (x in x0 until x1) {
                    val gx = gradX.values[y * regionW + x]
                    val gy = gradY.values[y * regionW + x]
                    sxx += gx * gx
                    sxy += gx * gy
                    syy += gy * gy
                }
                val det = sxx * syy - sxy * sxy
                val count = (x1 - x0) * (y1 - y0)
                // Too flat, or texture in one direction only (a lone edge slides along itself): keep the search's value.
                if (det <= LK_MIN_DET * count * count || min(sxx, syy) <= 0f) continue
                val trace = sxx + syy
                val disc = sqrt(max(0f, trace * trace / 4f - det))
                val lambdaMin = trace / 2f - disc
                if (lambdaMin < LK_MIN_EIGEN * count) continue
                var ux = dx[i]
                var uy = dy[i]
                for (iteration in 0 until LK_ITERATIONS) {
                    var bx = 0f
                    var by = 0f
                    for (y in y0 until y1) for (x in x0 until x1) {
                        val e = frame.sample(x + ux, y + uy) - refLuma.values[y * regionW + x]
                        bx += gradX.values[y * regionW + x] * e
                        by += gradY.values[y * regionW + x] * e
                    }
                    // Inverse compositional step: the reference's gradients stand in for the frame's.
                    val stepX = -(syy * bx - sxy * by) / det
                    val stepY = -(sxx * by - sxy * bx) / det
                    ux += stepX.coerceIn(-LK_MAX_STEP, LK_MAX_STEP)
                    uy += stepY.coerceIn(-LK_MAX_STEP, LK_MAX_STEP)
                    if (abs(stepX) < LK_DONE && abs(stepY) < LK_DONE) break
                }
                // A refinement that walks far from the search's answer locked onto something else.
                if (abs(ux - coarse.dx[i]) <= LK_MAX_DRIFT && abs(uy - coarse.dy[i]) <= LK_MAX_DRIFT) {
                    dx[i] = ux
                    dy[i] = uy
                    confidence[i] = lambdaMin / count
                }
            }
        }
        medianOutliers(dx, coarse.tilesX, coarse.tilesY)
        medianOutliers(dy, coarse.tilesX, coarse.tilesY)
        fitAffine(dx, dy, confidence, coarse)
        return OffsetField(coarse.tilesX, coarse.tilesY, coarse.tileSize, dx, dy)
    }

    /**
     * At long focal lengths a handheld frame moves as a whole: a shift, a hint of rotation and
     * rolling-shutter shear, all affine over the crop. Fitting that to the confident tiles averages
     * away each tile's error (a tenth of a pixel alone, a few hundredths together). Tiles that
     * disagree are a moving subject, and the motion mask leaves those out anyway. When too few
     * tiles carry texture, the per-tile field stays.
     */
    private fun fitAffine(dx: FloatArray, dy: FloatArray, confidence: FloatArray, field: OffsetField) {
        val weights = confidence.copyOf()
        var fitX: DoubleArray? = null
        var fitY: DoubleArray? = null
        repeat(AFFINE_PASSES) {
            fitX = weightedPlane(dx, weights, field) ?: return
            fitY = weightedPlane(dy, weights, field) ?: return
            for (ty in 0 until field.tilesY) for (tx in 0 until field.tilesX) {
                val i = ty * field.tilesX + tx
                val ex = dx[i] - evalPlane(requireNotNull(fitX), tx, ty)
                val ey = dy[i] - evalPlane(requireNotNull(fitY), tx, ty)
                if (abs(ex) > AFFINE_OUTLIER_PX || abs(ey) > AFFINE_OUTLIER_PX) weights[i] = 0f
            }
        }
        var used = 0
        for (w in weights) if (w > 0f) used++
        if (used < AFFINE_MIN_TILES) return
        val ax = requireNotNull(fitX)
        val ay = requireNotNull(fitY)
        for (ty in 0 until field.tilesY) for (tx in 0 until field.tilesX) {
            val i = ty * field.tilesX + tx
            dx[i] = evalPlane(ax, tx, ty).toFloat()
            dy[i] = evalPlane(ay, tx, ty).toFloat()
        }
    }

    private fun evalPlane(c: DoubleArray, tx: Int, ty: Int): Double = c[0] + c[1] * tx + c[2] * ty

    /** Weighted least-squares fit v = c0 + c1 tx + c2 ty; null when the weights cannot pin it down. */
    private fun weightedPlane(values: FloatArray, weights: FloatArray, field: OffsetField): DoubleArray? {
        val m = DoubleArray(9)
        val r = DoubleArray(3)
        var count = 0
        for (ty in 0 until field.tilesY) for (tx in 0 until field.tilesX) {
            val i = ty * field.tilesX + tx
            val w = weights[i].toDouble()
            if (w <= 0.0) continue
            count++
            val basis = doubleArrayOf(1.0, tx.toDouble(), ty.toDouble())
            for (a in 0 until 3) {
                r[a] += w * basis[a] * values[i]
                for (b in 0 until 3) m[a * 3 + b] += w * basis[a] * basis[b]
            }
        }
        if (count < AFFINE_MIN_TILES) return null
        return solve3(m, r)
    }

    private fun solve3(m: DoubleArray, r: DoubleArray): DoubleArray? {
        fun det(a: DoubleArray) = a[0] * (a[4] * a[8] - a[5] * a[7]) - a[1] * (a[3] * a[8] - a[5] * a[6]) + a[2] * (a[3] * a[7] - a[4] * a[6])
        val d = det(m)
        if (abs(d) < 1e-18 * (abs(m[0]) + 1).let { it * it * it }) return null
        return DoubleArray(3) { col ->
            val a = m.copyOf()
            for (row in 0 until 3) a[row * 3 + col] = r[row]
            det(a) / d
        }
    }

    /** Replaces a tile that disagrees with its 3x3 neighbourhood's median by more than [OUTLIER_PX]. */
    private fun medianOutliers(values: FloatArray, w: Int, h: Int) {
        val source = values.copyOf()
        val window = FloatArray(9)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var n = 0
                for (oy in -1..1) for (ox in -1..1) {
                    val sx = x + ox
                    val sy = y + oy
                    if (sx in 0 until w && sy in 0 until h) window[n++] = source[sy * w + sx]
                }
                if (n < 3) continue
                window.sort(0, n)
                val median = window[n / 2]
                if (abs(source[y * w + x] - median) > OUTLIER_PX) values[y * w + x] = median
            }
        }
    }

    /** Per-region-pixel weight (0..1) of [frame]: 0 where it shows something the reference does not. */
    private fun robustness(field: OffsetField, frame: Plane): Plane {
        val diff = FloatArray(refLuma.size)
        for (y in 0 until regionH) {
            for (x in 0 until regionW) {
                val fx = x + field.dxAt(x + 0.5f, y + 0.5f)
                val fy = y + field.dyAt(x + 0.5f, y + 0.5f)
                diff[y * regionW + x] = abs(frame.sample(fx, fy) - refLuma.values[y * regionW + x])
            }
        }
        val smooth = Raster.boxBlur(Plane(regionW, regionH, diff), PATCH_RADIUS)
        val patchTolerance = PATCH_SIGMAS * sigma * SQRT2 / (2 * PATCH_RADIUS + 1)
        val raw = FloatArray(refLuma.size)
        for (i in raw.indices) {
            val tolerance = patchTolerance + EDGE_TOLERANCE * refGradient.values[i]
            raw[i] = 1f - Raster.smoothstep(tolerance, tolerance * REJECT_RATIO, smooth.values[i])
        }
        return Raster.boxBlur(Raster.minFilter(Plane(regionW, regionH, raw), MOTION_MARGIN), MOTION_MARGIN)
    }

    // ---- kernels --------------------------------------------------------------------------------

    private fun gradients(plane: Plane): Pair<Plane, Plane> {
        val w = plane.width
        val h = plane.height
        val v = plane.values
        val gx = FloatArray(plane.size)
        val gy = FloatArray(plane.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                gx[y * w + x] = (v[y * w + min(x + 1, w - 1)] - v[y * w + max(x - 1, 0)]) * 0.5f
                gy[y * w + x] = (v[min(y + 1, h - 1) * w + x] - v[max(y - 1, 0) * w + x]) * 0.5f
            }
        }
        return Plane(w, h, gx) to Plane(w, h, gy)
    }

    /**
     * Kernel shape per pixel from the reference's local structure tensor: along an edge the kernel
     * reaches far (noise averages along the edge), across it stays narrow (the edge stays sharp);
     * on flat areas it is round and wide.
     */
    private fun buildKernels() {
        val n = refLuma.size
        val txx = FloatArray(n)
        val txy = FloatArray(n)
        val tyy = FloatArray(n)
        for (i in 0 until n) {
            val gx = gradX.values[i]
            val gy = gradY.values[i]
            txx[i] = gx * gx
            txy[i] = gx * gy
            tyy[i] = gy * gy
        }
        val sxx = Raster.boxBlur(Plane(regionW, regionH, txx), TENSOR_RADIUS).values
        val sxy = Raster.boxBlur(Plane(regionW, regionH, txy), TENSOR_RADIUS).values
        val syy = Raster.boxBlur(Plane(regionW, regionH, tyy), TENSOR_RADIUS).values
        // Edges must stand clear of the noise before the kernel narrows across them.
        val edgeFloor = EDGE_NOISE_SIGMAS * sigma
        for (i in 0 until n) {
            val a = sxx[i]
            val b = sxy[i]
            val c = syy[i]
            val half = (a + c) * 0.5f
            val disc = sqrt(max(0f, (a - c) * (a - c) * 0.25f + b * b))
            val l1 = half + disc
            val l2 = max(0f, half - disc)
            // Unit gradient direction (dominant eigenvector).
            var ex: Float
            var ey: Float
            if (abs(b) > 1e-12f) {
                ex = b
                ey = l1 - a
            } else if (a >= c) {
                ex = 1f
                ey = 0f
            } else {
                ex = 0f
                ey = 1f
            }
            val len = sqrt(ex * ex + ey * ey)
            ex /= len
            ey /= len
            val anisotropy = 1f + sqrt((l1 - l2) / (l1 + l2 + 1e-12f))
            val strength = sqrt(l1)
            val flat = (1f - (strength - edgeFloor) / EDGE_RANGE).coerceIn(0f, 1f)
            val across = (1f - flat) * (K_DETAIL / (K_SHRINK * anisotropy)) + flat * K_DETAIL * K_DENOISE
            val along = (1f - flat) * (K_DETAIL * K_STRETCH * anisotropy) + flat * K_DETAIL * K_DENOISE
            val va = max(across * across, MIN_VARIANCE)
            val vb = max(along * along, MIN_VARIANCE)
            // Inverse covariance: across-edge axis (ex, ey) gets 1/va, along-edge axis (-ey, ex) 1/vb.
            val ia = 1f / va
            val ib = 1f / vb
            kernelA[i] = ia * ex * ex + ib * ey * ey
            kernelB[i] = (ia - ib) * ex * ey
            kernelC[i] = ia * ey * ey + ib * ex * ex
        }
    }

    // ---- gather ---------------------------------------------------------------------------------

    private fun gather(frame: ArgbFrame, field: OffsetField?, robustness: Plane?, rowStart: Int, rowEnd: Int) {
        val p = frame.pixels
        val fw = frame.width
        val fh = frame.height
        val tilesX = field?.tilesX ?: 1
        val rowDx = FloatArray(tilesX)
        val rowDy = FloatArray(tilesX)
        val tableX = field?.let { AxisTable.mapping(outWidth, it.tilesX) { x -> (columnPos[x] + 0.5f) / it.tileSize - 0.5f } }
        val tableY = field?.let { AxisTable.mapping(outHeight, it.tilesY) { y -> (rowPos[y] + 0.5f) / it.tileSize - 0.5f } }
        for (oy in rowStart until min(rowEnd, outHeight)) {
            if (field != null) {
                requireNotNull(tableY).row(oy, field.dx, tilesX, rowDx)
                tableY.row(oy, field.dy, tilesX, rowDy)
            }
            val ry = rowPos[oy]
            val kyRow = ry.roundToInt().coerceIn(0, regionH - 1) * regionW
            for (ox in 0 until outWidth) {
                val rx = columnPos[ox]
                val k = kyRow + rx.roundToInt().coerceIn(0, regionW - 1)
                val motion = robustness?.values?.get(k) ?: 1f
                if (motion < MIN_ROBUSTNESS) continue
                val offX = if (field != null) requireNotNull(tableX).at(ox, rowDx) else 0f
                val offY = if (field != null) requireNotNull(tableX).at(ox, rowDy) else 0f
                // Where this output pixel's scene point lies in the frame.
                val px = regionX + rx + offX
                val py = regionY + ry + offY
                val cx = floor(px + 0.5f).toInt()
                val cy = floor(py + 0.5f).toInt()
                val ka = kernelA[k]
                val kb = kernelB[k]
                val kc = kernelC[k]
                var wr = 0f
                var wg = 0f
                var wb = 0f
                var ws = 0f
                for (j in -1..1) {
                    val sy = cy + j
                    if (sy < 0 || sy >= fh) continue
                    val dy = sy - py
                    val row = sy * fw
                    for (i in -1..1) {
                        val sx = cx + i
                        if (sx < 0 || sx >= fw) continue
                        val dx = sx - px
                        val q = ka * dx * dx + 2f * kb * dx * dy + kc * dy * dy
                        if (q >= KERNEL_CUTOFF) continue
                        val w = KernelLut.weight(q)
                        val c = p[row + sx]
                        wr += w * ((c shr 16) and 0xFF)
                        wg += w * ((c shr 8) and 0xFF)
                        wb += w * (c and 0xFF)
                        ws += w
                    }
                }
                if (ws <= 0f) continue
                val i = oy * outWidth + ox
                sumR[i] += motion * wr
                sumG[i] += motion * wg
                sumB[i] += motion * wb
                weight[i] += motion * ws
            }
        }
    }

    private fun markPhase(tx: Int, ty: Int, dx: Float, dy: Float) {
        // A frame sample at x sits at reference x - dx: its phase between reference pixels.
        val fx = frac(-dx)
        val fy = frac(-dy)
        val bx = min(PHASE_BINS - 1, (fx * PHASE_BINS).toInt())
        val by = min(PHASE_BINS - 1, (fy * PHASE_BINS).toInt())
        phaseCells[((ty * PHASE_TILES + tx) * PHASE_BINS + by) * PHASE_BINS + bx] = true
    }

    private fun frac(v: Float): Float {
        // Centred so the reference's own phase (0) sits in the middle of its bin.
        val shifted = v + 0.5f / PHASE_BINS
        return shifted - floor(shifted)
    }

    private fun bilinear(frame: ArgbFrame, x: Float, y: Float): Int {
        val cx = x.coerceIn(0f, (frame.width - 1).toFloat())
        val cy = y.coerceIn(0f, (frame.height - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = min(x0 + 1, frame.width - 1)
        val y1 = min(y0 + 1, frame.height - 1)
        val fx = cx - x0
        val fy = cy - y0
        var out = OPAQUE
        for (shift in intArrayOf(16, 8, 0)) {
            val a = (frame.pixels[y0 * frame.width + x0] shr shift) and 0xFF
            val b = (frame.pixels[y0 * frame.width + x1] shr shift) and 0xFF
            val c = (frame.pixels[y1 * frame.width + x0] shr shift) and 0xFF
            val d = (frame.pixels[y1 * frame.width + x1] shr shift) and 0xFF
            val v = (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy
            out = out or ((v + 0.5f).toInt().coerceIn(0, 255) shl shift)
        }
        return out
    }

    companion object {
        /** The crop never gets smaller than this many pixels on a side. */
        private const val MIN_CROP: Int = 64
        private const val REGION_MARGIN: Int = 48
        private const val MIN_SIGMA: Float = 1.5f / 255f
        private const val SQRT2: Float = 1.4142135f

        private const val LK_ITERATIONS: Int = 4
        private const val LK_MIN_HALF: Int = 8
        private const val LK_MAX_STEP: Float = 0.75f
        private const val LK_DONE: Float = 0.01f
        private const val LK_MAX_DRIFT: Float = 1.25f
        /** Determinant floor of the 2x2 gradient matrix, per pixel squared (0..1 luma). */
        private const val LK_MIN_DET: Float = 1e-10f
        /** Smaller eigenvalue floor, per pixel: texture must exist in both directions. */
        private const val LK_MIN_EIGEN: Float = 2e-6f
        private const val OUTLIER_PX: Float = 0.6f
        private const val AFFINE_PASSES: Int = 2
        private const val AFFINE_OUTLIER_PX: Float = 0.35f
        private const val AFFINE_MIN_TILES: Int = 6

        private const val PATCH_RADIUS: Int = 2
        private const val PATCH_SIGMAS: Float = 4f
        private const val EDGE_TOLERANCE: Float = 0.6f
        private const val REJECT_RATIO: Float = 2.5f
        private const val MOTION_MARGIN: Int = 2
        private const val MIN_ROBUSTNESS: Float = 0.01f

        // Kernel shape (standard deviations in frame pixels), tuned for already-demosaiced frames.
        private const val K_DETAIL: Float = 0.33f
        private const val K_STRETCH: Float = 3f
        private const val K_SHRINK: Float = 1.5f
        private const val K_DENOISE: Float = 2.5f
        private const val MIN_VARIANCE: Float = 0.06f
        private const val TENSOR_RADIUS: Int = 1
        private const val EDGE_NOISE_SIGMAS: Float = 1f
        /** Gradient strength (0..1 luma per pixel) over which a pixel goes from flat to edge. */
        private const val EDGE_RANGE: Float = 0.02f
        /** Quadratic-form value past which a sample's weight counts as zero (exp(-4.5)). */
        const val KERNEL_CUTOFF: Float = 9f
        private const val MIN_TOTAL_WEIGHT: Float = 1e-4f

        private const val PHASE_TILES: Int = 8
        private const val PHASE_BINS: Int = 2
        private const val PHASE_MIN_WEIGHT: Float = 0.5f
        private const val SCALE_EPS: Float = 0.01f
        const val DEFAULT_SHARPEN: Float = 0.3f
        private const val OPAQUE: Int = -0x1000000

        /** Output scale the frames support, from their sub-pixel [coverage] of the gaps. */
        fun supportedScale(maxScale: Float, coverage: Float): Float = when {
            coverage >= ZoomMerge.FULL_COVERAGE -> maxScale
            coverage >= ZoomMerge.PARTIAL_COVERAGE -> min(maxScale, ZoomMerge.PARTIAL_SCALE)
            else -> 1f
        }
    }
}

/** Weights exp(-q / 2) for the kernel's quadratic form, tabulated (the gather's hot loop). */
internal object KernelLut {
    private const val SIZE: Int = 2048
    private val step: Float = SuperResZoom.KERNEL_CUTOFF / SIZE
    private val table: FloatArray = FloatArray(SIZE + 1) { exp(-0.5f * it * step) }

    fun weight(q: Float): Float {
        val t = q / step
        val i = t.toInt()
        if (i >= SIZE) return 0f
        val f = t - i
        return table[i] * (1f - f) + table[i + 1] * f
    }
}

/** Area (box) resampling of one channel to a smaller size: every source pixel counts by its overlap. */
internal object Resample {
    fun area(src: FloatArray, sw: Int, sh: Int, dw: Int, dh: Int): FloatArray {
        require(src.size == sw * sh && dw in 1..sw && dh in 1..sh) { "Area resampling only shrinks" }
        val tmp = FloatArray(dw * sh)
        val sx = sw.toFloat() / dw
        for (y in 0 until sh) {
            for (x in 0 until dw) tmp[y * dw + x] = span(x * sx, (x + 1) * sx) { src[y * sw + it] }
        }
        val out = FloatArray(dw * dh)
        val sy = sh.toFloat() / dh
        for (x in 0 until dw) {
            for (y in 0 until dh) out[y * dw + x] = span(y * sy, (y + 1) * sy) { tmp[it * dw + x] }
        }
        return out
    }

    private inline fun span(start: Float, end: Float, value: (Int) -> Float): Float {
        var sum = 0f
        var i = floor(start).toInt()
        while (i < end) {
            val overlap = min(end, i + 1f) - max(start, i.toFloat())
            if (overlap > 0f) sum += value(i) * overlap
            i++
        }
        return sum / (end - start)
    }
}

/** How far past the camera's own zoom a merged photo may go, and how many frames it takes. */
object ZoomMerge {
    /** At most this many times the camera's longest zoom (30x on a 10x camera). */
    const val MAX_FACTOR: Float = 3f
    /** Below this ratio past the camera's zoom the camera's own photo is used. */
    const val MIN_FACTOR: Float = 1.02f
    /** The merge grid is at most twice as fine as the crop: past that, frames add no real detail. */
    const val MAX_SCALE: Float = 2f
    /** Burst length: enough frames to fill the gaps between pixels, short enough to hold steady. */
    const val FRAMES: Int = 8
    const val FULL_COVERAGE: Float = 0.75f
    const val PARTIAL_COVERAGE: Float = 0.5f
    const val PARTIAL_SCALE: Float = 1.5f

    /**
     * Share of the finer grid's extra resolution that merged camera JPEGs actually resolve,
     * measured on synthetic bursts (slanted-edge MTF50, see SuperResZoomTest). Camera frames
     * are already demosaiced and noise-reduced, so not all of the grid turns into detail.
     */
    const val EFFICIENCY: Float = 0.6f

    /** The longest zoom a merge reaches on a camera whose own zoom stops at [cameraMax]. */
    fun maxZoom(cameraMax: Float): Float = cameraMax * MAX_FACTOR

    /** How far past the camera [zoom] goes (1 = within the camera's own range, no merge). */
    fun factor(zoom: Float, cameraMax: Float): Float {
        if (cameraMax <= 0f) return 1f
        val f = zoom / cameraMax
        return if (f < MIN_FACTOR) 1f else min(f, MAX_FACTOR)
    }

    /** Estimated linear detail gain over a plain crop, for an output at [scale] with [coverage]. */
    fun detailGain(scale: Float, coverage: Float): Float =
        1f + (scale - 1f) * coverage.coerceIn(0f, 1f) * EFFICIENCY

    /** The note saved with a merged zoom photo: what it is and how much it really adds. */
    fun note(zoom: Float, frames: Int, result: SuperResZoom.Result, width: Int, height: Int): String {
        val mp = width.toLong() * height / 1_000_000.0
        val zoomText = if (zoom >= 10f) zoom.roundToInt().toString() else String.format(java.util.Locale.US, "%.1f", zoom)
        val mpText = String.format(java.util.Locale.US, "%.1f", mp)
        return if (result.detailGain >= NOTICEABLE_GAIN) {
            val gain = String.format(java.util.Locale.US, "%.1f", result.detailGain)
            "${zoomText}x merged from $frames frames: about ${gain}x the detail of a plain crop, $mpText MP"
        } else {
            "${zoomText}x from $frames frames: the frames barely moved, so this is a cleaner crop ($mpText MP), not extra detail"
        }
    }

    private const val NOTICEABLE_GAIN: Float = 1.1f
}
