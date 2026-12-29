package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Skin colour as light passing through two pigments: melanin (brown) and haemoglobin (red).
 *
 * Pigment absorbs a share of the light, so a blotch multiplies the skin's colour, and in
 * ln(R, G, B) it adds a fixed vector whatever the lighting. Shading and shape multiply all three
 * channels alike, which ln turns into an equal shift that has no colour, so the colour part of a
 * deviation measures pigment and not the face's modelling. A tool finds how much extra pigment
 * a patch holds against the skin around it and takes exactly that out: the patch gets back both
 * its colour and its brightness, as if the blood or melanin were not there, while a shadow or a
 * fold stays as it was.
 *
 * The pigment directions are shares of light absorbed per channel, from the pigments' absorption
 * spectra at about 610, 545 and 465 nm: melanin falls steadily with wavelength (about lambda to
 * the -3.5), oxy-haemoglobin peaks in green (542 and 577 nm), absorbs blue a little less and red
 * hardly at all.
 */
internal object SkinPigment {
    private const val UNDER_SHARE = 0.9f

    val MELANIN: FloatArray = floatArrayOf(-0.30f, -0.52f, -1f)
    val HAEMOGLOBIN: FloatArray = floatArrayOf(-0.06f, -1f, -0.78f)

    /** Natural log of each channel, floored so black stays finite. */
    class LogRgb(val image: RgbImage) {
        val channels: List<Plane> = image.channels.map { p ->
            Plane(p.width, p.height, FloatArray(p.size) { ln(max(p.values[it], FLOOR)) })
        }
    }

    /**
     * Extra [pigment] at each pixel. A pixel can differ from the skin around it in three ways:
     * light (shading multiplies all channels alike), shine (a highlight or the camera's tone
     * curve adds white, which lifts the darker channels most) and pigment. Each has its own
     * direction in ln(R, G, B), so each deviation is split into the three and only the pigment
     * share is kept: a shiny cheek no longer reads as paler skin, nor a shadow as a blotch.
     *
     * [local] is the pixel (softened over [small]) against the face's smooth field (blurred over
     * [large], far wider than a patch); [broad] is that field against the face's typical
     * (median) skin. Units are the pigment vector: 0.07 is 7% more green absorbed for
     * haemoglobin.
     */
    class Excess(val local: Plane, val broad: Plane)

    fun excess(log: LogRgb, weight: Plane, small: Int, large: Int, pigment: FloatArray): Excess {
        val low = log.channels.map { RetouchEngine.maskedBlur(it, weight, small) }
        val field = low.map { RetouchEngine.maskedBlur(it, weight, large) }
        val typical = low.map { weightedMedian(it, weight) }
        val w = weight.width
        val h = weight.height
        val local = Plane(w, h)
        val broad = Plane(w, h)
        val f = FloatArray(3)
        for (i in 0 until weight.size) {
            if (weight.values[i] <= 0f) continue
            for (c in 0..2) f[c] = field[c].values[i]
            local.values[i] = share(low[0].values[i] - f[0], low[1].values[i] - f[1], low[2].values[i] - f[2], f, pigment)
            broad.values[i] = share(f[0] - typical[0], f[1] - typical[1], f[2] - typical[2], typical.toFloatArray(), pigment)
        }
        return Excess(local, broad)
    }

    /**
     * The pigment share of a deviation (dr, dg, db) in ln(RGB) from skin whose ln colour is
     * [base]: solves deviation = light (1, 1, 1) + shine (1 / colour) + pigment.
     */
    private fun share(dr: Float, dg: Float, db: Float, base: FloatArray, p: FloatArray): Float {
        val wr = 1f / max(exp(base[0]), SHINE_FLOOR)
        val wg = 1f / max(exp(base[1]), SHINE_FLOOR)
        val wb = 1f / max(exp(base[2]), SHINE_FLOOR)
        // Columns light, shine, pigment; Cramer's rule for the pigment column.
        val det = det3(1f, wr, p[0], 1f, wg, p[1], 1f, wb, p[2])
        if (abs(det) < 1e-6f) return 0f
        return det3(1f, wr, dr, 1f, wg, dg, 1f, wb, db) / det
    }

    private fun det3(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float, g: Float, h: Float, k: Float): Float =
        a * (e * k - f * h) - b * (d * k - f * g) + c * (d * h - e * g)

    /**
     * The typical skin around each pixel of [low] (ln channels, already lightly blurred): a blur
     * over [weight] within [radius], taken a second time with every pixel that stands out from
     * the first (a blotch, a highlight, a shadow) weighted down, so neither the flaw being judged
     * nor a nearby highlight or shadow pulls the baseline it is judged against. The first [judged]
     * planes decide what stands out (by their mean difference); any further planes are averaged
     * with the same trust.
     */
    fun typicalAround(low: List<Plane>, weight: Plane, radius: Int, judged: Int = 3): List<Plane> {
        // The baseline is smooth over [radius], so it is found on a grid TYPICAL_CELLS times finer
        // than the radius and brought back up: the same field at a fraction of the cost.
        val factor = max(1, radius / TYPICAL_CELLS)
        if (factor > 1) {
            val w = weight.width
            val smallWeight = Raster.downsample(weight, factor)
            val small = low.map { p ->
                val sum = Raster.downsampleOf(w, weight.height, factor) { p.values[it] * weight.values[it] }
                Plane(sum.width, sum.height, FloatArray(sum.size) { i ->
                    val d = smallWeight.values[i]
                    if (d > 1e-4f) sum.values[i] / d else 0f
                })
            }
            return typicalAround(small, smallWeight, max(1, radius / factor), judged)
                .map { Raster.upsample(it, w, weight.height) }
        }
        var field = blurAll(low, weight, radius)
        val perPlane = TYPICAL_SPREAD / 3f
        repeat(TYPICAL_PASSES) {
            val trust = Plane(weight.width, weight.height)
            for (i in 0 until weight.size) {
                val w = weight.values[i]
                if (w <= 0f) continue
                var spread = 0f
                for (c in 0 until judged) spread += abs(low[c].values[i] - field[c].values[i])
                val z = spread / judged / perPlane
                trust.values[i] = w / (1f + z * z)
            }
            field = blurAll(low, trust, radius)
        }
        return field
    }

    /** [RetouchEngine.maskedBlur] of every plane with one [weight], whose blur is done once. */
    private fun blurAll(planes: List<Plane>, weight: Plane, radius: Int): List<Plane> {
        val den = Raster.softBlur(weight, radius)
        return planes.map { plane ->
            val num = Raster.softBlur(Plane(plane.width, plane.height, FloatArray(plane.size) { i -> plane.values[i] * weight.values[i] }), radius)
            Plane(plane.width, plane.height, FloatArray(plane.size) { i ->
                val d = den.values[i]
                if (d > 1e-3f) num.values[i] / d else plane.values[i]
            })
        }
    }

    /** How far the colour difference (dr, dg, db) in ln(RGB) points along [pigment]'s colour, light taken out. */
    fun colourShare(dr: Float, dg: Float, db: Float, pigment: FloatArray): Float {
        val pm = (pigment[0] + pigment[1] + pigment[2]) / 3f
        val p0 = pigment[0] - pm
        val p1 = pigment[1] - pm
        val p2 = pigment[2] - pm
        val m = (dr + dg + db) / 3f
        return ((dr - m) * p0 + (dg - m) * p1 + (db - m) * p2) / (p0 * p0 + p1 * p1 + p2 * p2)
    }

    /** Median of [plane] over pixels where [weight] is at least half, from a sparse sample. */
    internal fun weightedMedian(plane: Plane, weight: Plane): Float {
        val step = max(1, weight.size / MEDIAN_SAMPLES)
        val values = ArrayList<Float>()
        var i = 0
        while (i < weight.size) {
            if (weight.values[i] >= 0.5f) values += plane.values[i]
            i += step
        }
        if (values.isEmpty()) return 0f
        values.sort()
        return values[values.size / 2]
    }

    /**
     * Takes [amount] (in pigment units, per pixel) of [pigment] out of [image] where [mask] is
     * set: each channel is divided by the light the pigment absorbed there.
     */
    fun remove(image: RgbImage, mask: Plane, amount: Plane, pigment: FloatArray) {
        val planes = image.channels
        for (i in 0 until mask.size) {
            val m = mask.values[i]
            val t = amount.values[i]
            if (m <= 0f || t == 0f) continue
            for (c in 0..2) {
                val v = planes[c].values[i]
                val fixed = v * exp(-t * pigment[c])
                planes[c].values[i] = min(1f, v + m * (fixed - v))
            }
        }
    }

    /**
     * Takes the white [shine] (per pixel, linear light, the same in all channels: light reflected
     * off the surface, which carries no pigment) off [image] where [mask] is set, so what is left
     * is the skin's own colour. At most [UNDER_SHARE] of the pixel's darkest linear channel goes,
     * so some skin colour is always left to work on. Returns the white actually taken, which
     * [putWhite] puts back unchanged.
     */
    fun takeWhite(image: RgbImage, mask: Plane, shine: Plane): Plane {
        val planes = image.channels
        val taken = Plane(mask.width, mask.height)
        for (i in 0 until mask.size) {
            val s = shine.values[i]
            if (mask.values[i] <= 0f || s <= 0f) continue
            var darkest = Float.MAX_VALUE
            for (c in 0..2) darkest = min(darkest, ColorMath.toLinear(planes[c].values[i]))
            val white = min(s, UNDER_SHARE * darkest)
            if (white <= 0f) continue
            taken.values[i] = white
            for (c in 0..2) planes[c].values[i] = ColorMath.toSrgb(max(0f, ColorMath.toLinear(planes[c].values[i]) - white))
        }
        return taken
    }

    /** Puts the white that [takeWhite] took back on top of [image], in linear light. */
    fun putWhite(image: RgbImage, mask: Plane, taken: Plane) {
        val planes = image.channels
        for (i in 0 until mask.size) {
            val white = taken.values[i]
            if (white <= 0f) continue
            for (c in 0..2) planes[c].values[i] = ColorMath.toSrgb(min(1f, ColorMath.toLinear(min(1f, planes[c].values[i])) + white))
        }
    }

    private const val FLOOR = 1f / 512f
    private const val MEDIAN_SAMPLES = 20_000
    /** Summed ln difference at which a pixel counts half toward the typical skin around it. */
    private const val TYPICAL_SPREAD = 0.06f
    private const val TYPICAL_PASSES = 2
    /** Grid cells per [typicalAround] radius. */
    private const val TYPICAL_CELLS = 8
    private const val SHINE_FLOOR = 0.05f
}
