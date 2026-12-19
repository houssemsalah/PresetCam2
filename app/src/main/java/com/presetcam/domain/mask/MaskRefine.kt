package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Edge-aware mask refinement with the guided filter (He, Sun and Tang, "Guided Image Filtering",
 * 2013), the standard way to turn a coarse AI mask into one that follows the photo's real edges:
 * the output is locally a linear function of the photo, so it can only change where the photo
 * changes. Run on a 256² model output and a full-size photo, it recovers sharp outlines and soft
 * transitions in hair and foliage. The fast variant computes the coefficients at 1/factor size
 * (He and Sun, "Fast Guided Filter", 2015).
 */
object MaskRefine {
    /** Guided filter with a single-channel [guide] (cheap; used to clean up range masks). */
    fun guided(guide: Plane, input: Plane, radius: Int, eps: Float, factor: Int): Plane {
        require(guide.width == input.width && guide.height == input.height) { "Guide and mask sizes differ" }
        val f = max(1, factor)
        val gs = Raster.downsample(guide, f)
        val ps = Raster.downsample(input, f)
        val r = max(1, radius / f)
        val n = gs.size
        val meanI = Raster.boxBlur(gs, r)
        val meanP = Raster.boxBlur(ps, r)
        val corrII = Raster.boxBlur(Plane(gs.width, gs.height, FloatArray(n) { gs.values[it] * gs.values[it] }), r)
        val corrIP = Raster.boxBlur(Plane(gs.width, gs.height, FloatArray(n) { gs.values[it] * ps.values[it] }), r)
        val a = FloatArray(n)
        val b = FloatArray(n)
        for (i in 0 until n) {
            val mi = meanI.values[i]
            val mp = meanP.values[i]
            val varI = corrII.values[i] - mi * mi
            val cov = corrIP.values[i] - mi * mp
            val ai = cov / (varI + eps)
            a[i] = ai
            b[i] = mp - ai * mi
        }
        val ma = Raster.upsample(Raster.boxBlur(Plane(gs.width, gs.height, a), r), guide.width, guide.height)
        val mb = Raster.upsample(Raster.boxBlur(Plane(gs.width, gs.height, b), r), guide.width, guide.height)
        val out = FloatArray(guide.size)
        for (i in out.indices) out[i] = ma.values[i] * guide.values[i] + mb.values[i]
        return Plane(guide.width, guide.height, out)
    }

    /**
     * Guided filter with the full colour [guide] (He et al., section 3.5): edges between
     * regions of equal brightness but different colour (a green tree on a blue sky of the same
     * lightness) are kept too. [input] must already be the guide's size.
     */
    fun guidedColour(guide: RgbImage, input: Plane, radius: Int, eps: Float, factor: Int): Plane {
        require(guide.width == input.width && guide.height == input.height) { "Guide and mask sizes differ" }
        val f = max(1, factor)
        val ir = Raster.downsample(guide.r, f)
        val ig = Raster.downsample(guide.g, f)
        val ib = Raster.downsample(guide.b, f)
        val p = Raster.downsample(input, f)
        val w = ir.width
        val h = ir.height
        val n = w * h
        val r = max(1, radius / f)
        fun blur(values: FloatArray): FloatArray = Raster.boxBlur(Plane(w, h, values), r).values
        fun prod(x: Plane, y: Plane): FloatArray = FloatArray(n) { x.values[it] * y.values[it] }
        val mr = blur(ir.values)
        val mg = blur(ig.values)
        val mb = blur(ib.values)
        val mp = blur(p.values)
        val rp = blur(prod(ir, p))
        val gp = blur(prod(ig, p))
        val bp = blur(prod(ib, p))
        val rr = blur(prod(ir, ir))
        val rg = blur(prod(ir, ig))
        val rb = blur(prod(ir, ib))
        val gg = blur(prod(ig, ig))
        val gb = blur(prod(ig, ib))
        val bb = blur(prod(ib, ib))
        val ar = FloatArray(n)
        val ag = FloatArray(n)
        val ab = FloatArray(n)
        val bq = FloatArray(n)
        for (i in 0 until n) {
            // Covariance of the guide in the window, plus eps on the diagonal.
            val srr = rr[i] - mr[i] * mr[i] + eps
            val srg = rg[i] - mr[i] * mg[i]
            val srb = rb[i] - mr[i] * mb[i]
            val sgg = gg[i] - mg[i] * mg[i] + eps
            val sgb = gb[i] - mg[i] * mb[i]
            val sbb = bb[i] - mb[i] * mb[i] + eps
            // Covariance of guide and mask.
            val cr = rp[i] - mr[i] * mp[i]
            val cg = gp[i] - mg[i] * mp[i]
            val cb = bp[i] - mb[i] * mp[i]
            // Inverse of the symmetric 3×3 by cofactors.
            val c00 = sgg * sbb - sgb * sgb
            val c01 = srb * sgb - srg * sbb
            val c02 = srg * sgb - srb * sgg
            val c11 = srr * sbb - srb * srb
            val c12 = srb * srg - srr * sgb
            val c22 = srr * sgg - srg * srg
            val det = srr * c00 + srg * c01 + srb * c02
            if (det <= 1e-12f) {
                ar[i] = 0f
                ag[i] = 0f
                ab[i] = 0f
                bq[i] = mp[i]
                continue
            }
            val inv = 1f / det
            val a0 = (c00 * cr + c01 * cg + c02 * cb) * inv
            val a1 = (c01 * cr + c11 * cg + c12 * cb) * inv
            val a2 = (c02 * cr + c12 * cg + c22 * cb) * inv
            ar[i] = a0
            ag[i] = a1
            ab[i] = a2
            bq[i] = mp[i] - a0 * mr[i] - a1 * mg[i] - a2 * mb[i]
        }
        val outW = guide.width
        val outH = guide.height
        val mar = Raster.upsample(Plane(w, h, blur(ar)), outW, outH).values
        val mag = Raster.upsample(Plane(w, h, blur(ag)), outW, outH).values
        val mab = Raster.upsample(Plane(w, h, blur(ab)), outW, outH).values
        val mbq = Raster.upsample(Plane(w, h, blur(bq)), outW, outH).values
        val out = FloatArray(outW * outH)
        val gr = guide.r.values
        val gg2 = guide.g.values
        val gb2 = guide.b.values
        for (i in out.indices) out[i] = mar[i] * gr[i] + mag[i] * gg2[i] + mab[i] * gb2[i] + mbq[i]
        return Plane(outW, outH, out)
    }

    /**
     * Turns a model's coarse probability map for the whole photo into a mask that follows the
     * photo's edges at [guide]'s size (the editor's working size, for example 1536 px on the
     * long side). The radius scales with the guide so the result looks the same at any size.
     *
     * @param probability the model output for the whole photo, 0..1, any size.
     * @param guide the whole photo at working size, sRGB 0..1.
     * @param edgeAdherence 0..1: higher follows fine detail (hair, leaves) more closely.
     */
    fun refineSegmentation(probability: Plane, guide: RgbImage, edgeAdherence: Float = 0.6f): Plane {
        val up = Raster.upsample(probability, guide.width, guide.height)
        val longSide = max(guide.width, guide.height)
        // The model is unsure for about one of its own pixels around an edge, so the window has
        // to reach across that band at the photo's size, or the edge can't snap to the photo.
        val modelPixel = max(guide.width.toFloat() / probability.width, guide.height.toFloat() / probability.height)
        val radius = max(2, max((longSide / RADIUS_DIVISOR).roundToInt(), ceil(modelPixel * MODEL_PIXEL_REACH).toInt()))
        val t = edgeAdherence.coerceIn(0f, 1f)
        // eps from 1e-2 (smooth) down to 1e-4 (follows every edge); geometric.
        val eps = EPS_SMOOTH * (EPS_SHARP / EPS_SMOOTH).pow(t)
        val factor = max(1, radius / 4)
        return guidedColour(guide, up, radius, eps, factor).clamped()
    }

    private const val RADIUS_DIVISOR = 96f
    private const val MODEL_PIXEL_REACH = 1.5f
    private const val EPS_SMOOTH = 1e-2f
    private const val EPS_SHARP = 1e-4f
}
