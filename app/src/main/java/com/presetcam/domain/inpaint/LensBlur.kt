package com.presetcam.domain.inpaint

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Lens blur settings.
 *
 * Depth comes in as relative disparity in 0..1, where 1 is nearest (the format a monocular depth
 * model such as Depth Anything V2 Small gives after per-image normalisation). The blur radius is the
 * circle of confusion of a real lens: it grows with the disparity distance from the focus plane and
 * scales with 1/f-number, so f/2.8 gives half the blur of f/1.4.
 */
data class LensBlurSettings(
    /** Simulated aperture. 1.4 is the strongest blur, 16 is nearly everything sharp. */
    val fNumber: Float = 2.0f,
    /** Disparity (0 far .. 1 near) that stays sharp. Use [LensBlur.focusAt] for tap to focus. */
    val focusDisparity: Float = 0.8f,
    /** Disparity range around the focus plane that stays fully sharp, like depth of field. */
    val focusBand: Float = 0.03f,
    /** Largest blur radius at f/1.4, as a fraction of the image's long side. */
    val maxBlurFraction: Float = 0.03f,
    /** Foreground blur is a little weaker than background blur on real portrait lenses. */
    val foregroundScale: Float = 0.8f,
    /** 0 draws round bokeh; 5 to 9 draws the polygon of an aperture with that many blades. */
    val blades: Int = 0,
    /** Rotation of the polygon in radians. */
    val bladeRotation: Float = 0f,
    /** Linear luminance above which highlights are boosted so they bloom into bokeh balls. */
    val highlightThreshold: Float = 0.75f,
    /** How much bright highlights are boosted before blurring. 0 turns it off. */
    val highlightGain: Float = 2.5f,
    /** Matte edge refinement radius in pixels of the working image (hair, fur). 0 turns it off. */
    val matteRefineRadius: Int = 4,
) {
    init {
        require(fNumber > 0f) { "fNumber must be positive" }
        require(blades == 0 || blades in 3..12) { "blades must be 0 or 3..12" }
    }
}

/** A rendered lens blur together with the per pixel blur radius map it used. */
class LensBlurResult(val image: InpaintImage, val radius: FloatArray, val maxRadius: Float)

/**
 * CPU reference for portrait lens blur, written to be ported 1:1 to a GPU shader.
 *
 * Pipeline:
 *  1. Circle of confusion from disparity, focus and aperture; the subject matte forces sharpness.
 *  2. Highlights are taken to linear light and boosted, so bright spots bloom like real bokeh.
 *  3. Pixels are softly split into depth layers by blur radius. Background layers are drawn back to
 *     front over a background plate whose hidden parts (behind the subject and foreground) are filled
 *     from surrounding background with push-pull, so the subject never smears into the blur (no halo).
 *  4. Each layer is convolved with the aperture kernel (disc or blade polygon). Big radii run on a
 *     downscaled copy, which keeps the cost near constant per pixel.
 *  5. The sharp subject is laid in through the (guided filter refined) matte, then foreground layers
 *     are composited on top, so near objects blur over the subject the way a real lens does.
 */
object LensBlur {

    /** Radii of the depth layers in pixels. Neighbours are about 1.4 times apart. */
    internal val LAYER_RADII = floatArrayOf(0f, 1f, 2f, 3f, 4.5f, 6.5f, 9f, 13f, 18f, 25f, 35f, 50f, 70f, 100f, 140f)

    /** Layers with a radius above this are blurred on a downscaled copy. */
    private const val FULL_RES_RADIUS = 6f

    /** Largest blur radius in pixels for an image of this size at the given settings. */
    fun maxRadius(width: Int, height: Int, settings: LensBlurSettings): Float =
        max(width, height) * settings.maxBlurFraction * (1.4f / settings.fNumber).coerceAtMost(1f)

    /**
     * Signed circle of confusion radius in pixels: negative behind the focus plane, positive in front.
     * Zero inside the focus band.
     */
    fun circleOfConfusion(disparity: Float, settings: LensBlurSettings, maxRadius: Float): Float {
        val delta = disparity - settings.focusDisparity
        val outside = (abs(delta) - settings.focusBand).coerceAtLeast(0f)
        if (outside == 0f) return 0f
        // Relative depth has no absolute scale, so each side is normalised on its own: the farthest
        // background reaches the maximum radius, and so does the nearest foreground (times its scale).
        val side = if (delta > 0) 1f - settings.focusDisparity else settings.focusDisparity
        val span = (side - settings.focusBand).coerceAtLeast(0.05f)
        val r = (outside / span * maxRadius).coerceAtMost(maxRadius)
        return if (delta > 0) r * settings.foregroundScale else -r
    }

    /** Median disparity in a small window around a tap, for tap to focus. */
    fun focusAt(disparity: FloatArray, width: Int, height: Int, x: Int, y: Int, radius: Int = 6): Float {
        require(disparity.size == width * height) { "disparity size mismatch" }
        val values = ArrayList<Float>()
        for (yy in max(0, y - radius)..min(height - 1, y + radius)) {
            for (xx in max(0, x - radius)..min(width - 1, x + radius)) values.add(disparity[yy * width + xx])
        }
        values.sort()
        return values[values.size / 2]
    }

    /**
     * Renders the lens blur.
     *
     * @param disparity relative disparity, 0 far .. 1 near, one value per pixel.
     * @param matte optional subject matte, 1 on the subject. The subject always stays sharp.
     */
    fun render(
        image: InpaintImage,
        disparity: FloatArray,
        settings: LensBlurSettings,
        matte: FloatArray? = null,
        cancel: CancelSignal = CancelSignal.NEVER,
    ): LensBlurResult {
        val w = image.width
        val h = image.height
        val n = w * h
        require(disparity.size == n) { "disparity size mismatch" }
        require(matte == null || matte.size == n) { "matte size mismatch" }

        val maxR = maxRadius(w, h, settings)
        val refinedMatte = matte?.let {
            if (settings.matteRefineRadius > 0) GuidedFilter.refine(it, image, settings.matteRefineRadius) else it
        }
        val coc = FloatArray(n) { circleOfConfusion(disparity[it], settings, maxR) }
        if (refinedMatte != null) {
            for (i in 0 until n) if (refinedMatte[i] >= 0.5f) coc[i] = 0f
        }

        val linear = toBoostedLinear(image, settings)
        val split = splitLayers(coc, refinedMatte)
        checkCancel(cancel)

        // Background: farthest layer first, as a fully filled plate.
        val acc = FloatArray(n * 3)
        var plateDone = false
        for (layer in split.backgroundOrder) {
            val alpha = split.alphas[layer] ?: continue
            val r = LAYER_RADII[split.radiusIndex[layer]]
            if (!plateDone) {
                val filled = PushPull.fill(linear, alpha, w, h)
                val blurred = blurLayer(filled, FloatArray(n) { 1f }, w, h, r, settings, cancel)
                System.arraycopy(blurred.first, 0, acc, 0, n * 3)
                plateDone = true
            } else {
                compositeOver(acc, blurLayer(linear, alpha, w, h, r, settings, cancel))
            }
            checkCancel(cancel)
        }
        if (!plateDone) {
            // Everything is in focus or foreground: start from the background filled image itself.
            System.arraycopy(linear, 0, acc, 0, n * 3)
        }

        // Subject or in-focus layer.
        val focusAlpha = refinedMatte ?: split.alphas[split.focusLayer]
        if (focusAlpha != null) {
            for (i in 0 until n) {
                val a = focusAlpha[i].coerceIn(0f, 1f)
                if (a == 0f) continue
                for (c in 0..2) acc[i * 3 + c] = linear[i * 3 + c] * a + acc[i * 3 + c] * (1 - a)
            }
        }

        // Foreground: nearest last so it covers what is behind it.
        val foregroundCover = FloatArray(n)
        for (layer in split.foregroundOrder) {
            val alpha = split.alphas[layer] ?: continue
            val blurred = blurLayer(linear, alpha, w, h, LAYER_RADII[split.radiusIndex[layer]], settings, cancel)
            compositeOver(acc, blurred)
            val cover = blurred.second
            for (i in 0 until n) foregroundCover[i] = cover[i] + foregroundCover[i] * (1 - cover[i].coerceIn(0f, 1f))
            checkCancel(cancel)
        }

        val out = fromLinear(acc, w, h, settings)
        if (refinedMatte != null) {
            // Keep the subject's original pixels exactly where the matte is solid and nothing nearer covers it.
            for (i in 0 until n) {
                if (refinedMatte[i] >= 0.999f && coc[i] == 0f && foregroundCover[i] < 1e-3f) {
                    for (c in 0..2) out.data[i * 3 + c] = image.data[i * 3 + c]
                }
            }
        }
        return LensBlurResult(out, FloatArray(n) { abs(coc[it]) }, maxR)
    }

    // ---- layers ----

    internal class Split(
        val alphas: Array<FloatArray?>,
        val radiusIndex: IntArray,
        val backgroundOrder: List<Int>,
        val foregroundOrder: List<Int>,
        val focusLayer: Int,
    )

    /**
     * Soft splits every pixel between the two layers whose radius brackets its blur radius.
     * Layer ids: 0 = focus, 1..k = background by radius index, k+1..2k = foreground.
     */
    internal fun splitLayers(coc: FloatArray, matte: FloatArray?): Split {
        val k = LAYER_RADII.size - 1
        val alphas = arrayOfNulls<FloatArray>(2 * k + 1)
        val radiusIndex = IntArray(2 * k + 1) { if (it == 0) 0 else if (it <= k) it else it - k }
        val n = coc.size
        fun layerId(index: Int, front: Boolean): Int = if (index == 0) 0 else if (front) k + index else index
        fun add(id: Int, i: Int, a: Float) {
            if (a <= 0f) return
            val arr = alphas[id] ?: FloatArray(n).also { alphas[id] = it }
            arr[i] += a
        }
        for (i in 0 until n) {
            val subject = matte?.get(i)?.coerceIn(0f, 1f) ?: 0f
            val rest = 1f - subject
            if (rest <= 0f) continue
            val r = abs(coc[i])
            val front = coc[i] > 0
            var hi = 1
            while (hi < LAYER_RADII.size - 1 && LAYER_RADII[hi] < r) hi++
            val lo = hi - 1
            val t = ((r - LAYER_RADII[lo]) / (LAYER_RADII[hi] - LAYER_RADII[lo])).coerceIn(0f, 1f)
            // With a matte the focus layer is the matte itself; non-subject pixels go to their blur layers.
            if (matte != null && lo == 0) {
                add(layerId(hi, front), i, rest)
            } else {
                add(layerId(lo, front), i, rest * (1 - t))
                add(layerId(hi, front), i, rest * t)
            }
        }
        val background = (k downTo 1).filter { alphas[it] != null }
        val foreground = (1..k).map { it + k }.filter { alphas[it] != null }
        return Split(alphas, radiusIndex, background, foreground, 0)
    }

    private fun compositeOver(acc: FloatArray, layer: Pair<FloatArray, FloatArray>) {
        val (premul, alpha) = layer
        for (i in alpha.indices) {
            val a = alpha[i].coerceIn(0f, 1f)
            if (a == 0f) continue
            val k = 1 - a
            for (c in 0..2) acc[i * 3 + c] = premul[i * 3 + c] + acc[i * 3 + c] * k
        }
    }

    /**
     * Blurs a layer with the aperture kernel. Returns premultiplied colour and coverage.
     * Radii above [FULL_RES_RADIUS] run on a box downscaled copy and come back with bilinear upscale.
     */
    internal fun blurLayer(
        colour: FloatArray,
        alpha: FloatArray,
        w: Int,
        h: Int,
        radius: Float,
        settings: LensBlurSettings,
        cancel: CancelSignal,
    ): Pair<FloatArray, FloatArray> {
        val n = w * h
        val premul = FloatArray(n * 3)
        for (i in 0 until n) for (c in 0..2) premul[i * 3 + c] = colour[i * 3 + c] * alpha[i]
        if (radius < 0.5f) return premul to alpha.copyOf()

        val factor = if (radius <= FULL_RES_RADIUS) 1 else ceil(radius / FULL_RES_RADIUS).toInt()
        val sw = (w + factor - 1) / factor
        val sh = (h + factor - 1) / factor
        val sp = if (factor == 1) premul else boxDown(premul, 3, w, h, factor)
        val sa = if (factor == 1) alpha else boxDown(alpha, 1, w, h, factor)
        val kernel = BokehKernel.build(radius / factor, settings.blades, settings.bladeRotation)
        val bp = FloatArray(sw * sh * 3)
        val ba = FloatArray(sw * sh)
        for (y in 0 until sh) {
            if (y % 16 == 0) checkCancel(cancel)
            for (x in 0 until sw) {
                var r = 0f
                var g = 0f
                var b = 0f
                var a = 0f
                var wsum = 0f
                for (t in kernel.weights.indices) {
                    val xx = x + kernel.dx[t]
                    val yy = y + kernel.dy[t]
                    // Clamp to edge so the frame border does not darken.
                    val cx = if (xx < 0) 0 else if (xx >= sw) sw - 1 else xx
                    val cy = if (yy < 0) 0 else if (yy >= sh) sh - 1 else yy
                    val j = cy * sw + cx
                    val kw = kernel.weights[t]
                    r += sp[j * 3] * kw
                    g += sp[j * 3 + 1] * kw
                    b += sp[j * 3 + 2] * kw
                    a += sa[j] * kw
                    wsum += kw
                }
                val o = y * sw + x
                bp[o * 3] = r / wsum
                bp[o * 3 + 1] = g / wsum
                bp[o * 3 + 2] = b / wsum
                ba[o] = a / wsum
            }
        }
        if (factor == 1) return bp to ba
        return bilinearUp(bp, 3, sw, sh, w, h) to bilinearUp(ba, 1, sw, sh, w, h)
    }

    private fun boxDown(src: FloatArray, ch: Int, w: Int, h: Int, f: Int): FloatArray {
        val sw = (w + f - 1) / f
        val sh = (h + f - 1) / f
        val out = FloatArray(sw * sh * ch)
        val count = IntArray(sw * sh)
        for (y in 0 until h) {
            val sy = y / f
            for (x in 0 until w) {
                val o = sy * sw + x / f
                count[o]++
                for (c in 0 until ch) out[o * ch + c] += src[(y * w + x) * ch + c]
            }
        }
        for (o in count.indices) for (c in 0 until ch) out[o * ch + c] /= count[o]
        return out
    }

    private fun bilinearUp(src: FloatArray, ch: Int, sw: Int, sh: Int, w: Int, h: Int): FloatArray {
        val out = FloatArray(w * h * ch)
        val fx = sw.toFloat() / w
        val fy = sh.toFloat() / h
        for (y in 0 until h) {
            val py = ((y + 0.5f) * fy - 0.5f).coerceIn(0f, (sh - 1).toFloat())
            val y0 = py.toInt()
            val y1 = min(y0 + 1, sh - 1)
            val ty = py - y0
            for (x in 0 until w) {
                val px = ((x + 0.5f) * fx - 0.5f).coerceIn(0f, (sw - 1).toFloat())
                val x0 = px.toInt()
                val x1 = min(x0 + 1, sw - 1)
                val tx = px - x0
                for (c in 0 until ch) {
                    val top = src[(y0 * sw + x0) * ch + c] * (1 - tx) + src[(y0 * sw + x1) * ch + c] * tx
                    val bottom = src[(y1 * sw + x0) * ch + c] * (1 - tx) + src[(y1 * sw + x1) * ch + c] * tx
                    out[(y * w + x) * ch + c] = top * (1 - ty) + bottom * ty
                }
            }
        }
        return out
    }

    // ---- colour ----

    private const val GAMMA = 2.2f

    /** Linear light with bright highlights boosted, so they spread into visible bokeh balls. */
    internal fun toBoostedLinear(image: InpaintImage, settings: LensBlurSettings): FloatArray {
        val out = FloatArray(image.data.size)
        val t = settings.highlightThreshold.coerceIn(0f, 0.999f)
        for (i in 0 until image.pixelCount) {
            val r = image.data[i * 3].coerceIn(0f, 1f).pow(GAMMA)
            val g = image.data[i * 3 + 1].coerceIn(0f, 1f).pow(GAMMA)
            val b = image.data[i * 3 + 2].coerceIn(0f, 1f).pow(GAMMA)
            var boost = 1f
            if (settings.highlightGain > 0f) {
                val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                if (lum > t) {
                    val s = (lum - t) / (1 - t)
                    boost = 1f + settings.highlightGain * s * s
                }
            }
            out[i * 3] = r * boost
            out[i * 3 + 1] = g * boost
            out[i * 3 + 2] = b * boost
        }
        return out
    }

    /** Back to display values. Boosted energy above 1 rolls off softly instead of clipping hard. */
    private fun fromLinear(linear: FloatArray, w: Int, h: Int, settings: LensBlurSettings): InpaintImage {
        val out = InpaintImage(w, h)
        val roll = settings.highlightGain > 0f
        for (i in linear.indices) {
            var v = linear[i].coerceAtLeast(0f)
            if (roll && v > 0.9f) v = 0.9f + 0.1f * (1f - 1f / (1f + (v - 0.9f) * 10f))
            out.data[i] = v.coerceAtMost(1f).pow(1f / GAMMA)
        }
        return out
    }

    private fun checkCancel(cancel: CancelSignal) {
        if (cancel.isCancelled()) throw InpaintCancelledException()
    }
}

/** Aperture kernel: a sparse list of offsets and weights, normalised to sum to 1. */
class BokehKernel private constructor(val dx: IntArray, val dy: IntArray, val weights: FloatArray, val radius: Float) {

    companion object {
        /**
         * Builds a disc (blades = 0) or regular polygon kernel of the given radius. Edges are anti aliased
         * over one pixel so a moving radius does not flicker.
         */
        fun build(radius: Float, blades: Int = 0, rotation: Float = 0f): BokehKernel {
            if (radius < 0.5f) return BokehKernel(intArrayOf(0), intArrayOf(0), floatArrayOf(1f), 0f)
            val reach = ceil(radius + 1).toInt()
            val dxs = ArrayList<Int>()
            val dys = ArrayList<Int>()
            val ws = ArrayList<Float>()
            for (y in -reach..reach) {
                for (x in -reach..reach) {
                    val d = sqrt((x * x + y * y).toFloat())
                    val edge = if (blades == 0) radius else polygonRadius(radius, blades, rotation, atan2(y.toFloat(), x.toFloat()))
                    val wgt = (edge + 0.5f - d).coerceIn(0f, 1f)
                    if (wgt > 0f) {
                        dxs.add(x)
                        dys.add(y)
                        ws.add(wgt)
                    }
                }
            }
            val sum = ws.sum()
            return BokehKernel(dxs.toIntArray(), dys.toIntArray(), FloatArray(ws.size) { ws[it] / sum }, radius)
        }

        /** Distance from the centre to the polygon edge along angle theta; corners sit at [radius]. */
        internal fun polygonRadius(radius: Float, blades: Int, rotation: Float, theta: Float): Float {
            val sector = (2 * PI / blades).toFloat()
            var a = (theta - rotation) % sector
            if (a < 0) a += sector
            val half = sector / 2
            return radius * cos(half) / cos(a - half)
        }
    }

    /** Sum of weights; 1 within rounding. */
    fun total(): Float = weights.sum()
}

/**
 * Push-pull fill: fills pixels with zero weight from a weighted image pyramid. Used for the background
 * plate behind the subject so the blur only ever sees background colours.
 */
internal object PushPull {

    fun fill(colour: FloatArray, weight: FloatArray, w: Int, h: Int): FloatArray {
        val levels = ArrayList<Triple<FloatArray, FloatArray, IntArray>>()
        var c = FloatArray(w * h * 3)
        var a = FloatArray(w * h)
        for (i in 0 until w * h) {
            val wt = weight[i].coerceIn(0f, 1f)
            a[i] = wt
            for (k in 0..2) c[i * 3 + k] = colour[i * 3 + k] * wt
        }
        var cw = w
        var ch = h
        levels.add(Triple(c, a, intArrayOf(cw, ch)))
        while (cw > 1 || ch > 1) {
            val nw = (cw + 1) / 2
            val nh = (ch + 1) / 2
            val nc = FloatArray(nw * nh * 3)
            val na = FloatArray(nw * nh)
            for (y in 0 until ch) for (x in 0 until cw) {
                val o = (y / 2) * nw + x / 2
                na[o] += a[y * cw + x]
                for (k in 0..2) nc[o * 3 + k] += c[(y * cw + x) * 3 + k]
            }
            // Keep premultiplied sums, but cap coverage at 1 like a normal alpha pyramid.
            for (o in 0 until nw * nh) {
                if (na[o] > 1f) {
                    val s = 1f / na[o]
                    for (k in 0..2) nc[o * 3 + k] *= s
                    na[o] = 1f
                }
            }
            c = nc
            a = na
            cw = nw
            ch = nh
            levels.add(Triple(c, a, intArrayOf(cw, ch)))
        }
        // Pull: unpremultiply the top, then fill each finer level's gaps from the level above.
        val top = levels.last()
        var upSize = top.third
        var full = unpremultiply(top.first, top.second)
        for (l in levels.size - 2 downTo 0) {
            val (lc, la, size) = levels[l]
            val lw = size[0]
            val lh = size[1]
            val pw = upSize[0]
            val next = FloatArray(lw * lh * 3)
            for (y in 0 until lh) for (x in 0 until lw) {
                val i = y * lw + x
                val p = (y / 2) * pw + x / 2
                val wt = la[i].coerceIn(0f, 1f)
                for (k in 0..2) {
                    next[i * 3 + k] = lc[i * 3 + k] + (1 - wt) * full[p * 3 + k]
                }
            }
            full = next
            upSize = size
        }
        return full
    }

    private fun unpremultiply(c: FloatArray, a: FloatArray): FloatArray =
        FloatArray(c.size) { i -> val al = a[i / 3]; if (al > 1e-6f) c[i] / al else 0f }
}

/**
 * Guided filter (He et al.) that snaps a coarse subject matte to the image's own edges, which keeps
 * strands of hair and fine outlines instead of a cut-out look.
 */
object GuidedFilter {

    fun refine(matte: FloatArray, guide: InpaintImage, radius: Int, eps: Float = 1e-3f): FloatArray {
        val w = guide.width
        val h = guide.height
        val n = w * h
        require(matte.size == n) { "matte size mismatch" }
        val i = FloatArray(n) {
            0.299f * guide.data[it * 3] + 0.587f * guide.data[it * 3 + 1] + 0.114f * guide.data[it * 3 + 2]
        }
        val meanI = box(i, w, h, radius)
        val meanP = box(matte, w, h, radius)
        val corrI = box(FloatArray(n) { i[it] * i[it] }, w, h, radius)
        val corrIp = box(FloatArray(n) { i[it] * matte[it] }, w, h, radius)
        val a = FloatArray(n)
        val b = FloatArray(n)
        for (k in 0 until n) {
            val varI = corrI[k] - meanI[k] * meanI[k]
            val covIp = corrIp[k] - meanI[k] * meanP[k]
            a[k] = covIp / (varI + eps)
            b[k] = meanP[k] - a[k] * meanI[k]
        }
        val meanA = box(a, w, h, radius)
        val meanB = box(b, w, h, radius)
        return FloatArray(n) { (meanA[it] * i[it] + meanB[it]).coerceIn(0f, 1f) }
    }

    /** Mean over a (2r+1)² window, clipped at the borders, using an integral image. */
    internal fun box(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val sat = DoubleArray((w + 1) * (h + 1))
        for (y in 0 until h) {
            var row = 0.0
            for (x in 0 until w) {
                row += src[y * w + x]
                sat[(y + 1) * (w + 1) + x + 1] = sat[y * (w + 1) + x + 1] + row
            }
        }
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val y0 = max(0, y - r)
            val y1 = min(h, y + r + 1)
            for (x in 0 until w) {
                val x0 = max(0, x - r)
                val x1 = min(w, x + r + 1)
                val s = sat[y1 * (w + 1) + x1] - sat[y0 * (w + 1) + x1] - sat[y1 * (w + 1) + x0] + sat[y0 * (w + 1) + x0]
                out[y * w + x] = (s / ((y1 - y0) * (x1 - x0))).toFloat()
            }
        }
        return out
    }
}
