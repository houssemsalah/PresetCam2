package com.presetcam.domain.develop

import com.presetcam.domain.edit.Adjust
import com.presetcam.domain.edit.AdjustGeometry
import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.GridAverager
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * What the local tools need to know about the whole photo, worked out once when it opens (or
 * when a pixel edit changes it) and shared by the preview, zoomed-in crops and the saved photo:
 *
 * - edge-aware base layers of log2 luminance for Highlights/Shadows and for Clarity, kept as
 *   guided-filter coefficients (base = A·logY + B) on a coarse grid;
 * - the dehaze transmission map and the haze's colour.
 *
 * Grids are addressed by position in the photo (0..1), so any crop at any scale reads them the
 * same way.
 */
class DevelopAnalysis(
    val toneA: Plane,
    val toneB: Plane,
    val clarityA: Plane,
    val clarityB: Plane,
    /** Grid cells per unit of photo width and height (cell centres at (i + 0.5) / these). */
    val guideCellsX: Float,
    val guideCellsY: Float,
    val haze: Plane,
    val hazeCellsX: Float,
    val hazeCellsY: Float,
    /** The haze's colour in linear light. */
    val air: FloatArray,
    /**
     * Where this photo's own whites are: the perceptual brightness of its brightest areas
     * (99.5th percentile of the analysis grid), so Highlights and Whites reach a dark photo's
     * brightest parts too instead of only the top of the absolute scale.
     */
    val top: Float = 1f,
    /**
     * Clarity's edge guard: the clarity slope's largest value nearby (out to twice the filter's
     * radius), smoothed. The slope alone is low a radius or two off a big edge, which is where
     * the guided base still leans across the edge and Clarity drew a halo.
     */
    val clarityEdge: Plane = clarityA,
    /** The haze floor (perceptual): how far haze lifts even the darkest parts. See [Haze.veil]. */
    val veil: Float = 0f,
    /**
     * The haze floor per region (1.23.28): at a pixel with perceptual luma Y the local floor is
     * veilA·Y + veilB, on the haze grid. Null: the photo's own [veil] everywhere.
     */
    val veilA: Plane? = null,
    val veilB: Plane? = null,
    /** How sure the analysis is that a raised floor is haze (0..1), on the haze grid. Null: none anywhere. */
    val evidence: Plane? = null,
    /** The sky share at a pixel with perceptual luma Y is skyA·Y + skyB, on the haze grid. Null: no sky. */
    val skyA: Plane? = null,
    val skyB: Plane? = null,
    /** Noise of the analysed image: standard deviation of its perceptual luma (0..1), from flat areas. */
    val noise: Float = 0f,
    /**
     * The noise by brightness: [NOISE_BINS] values, the standard deviation of perceptual luma
     * where the 3×3 neighbourhood's mean perceptual luma falls in each equal slice of 0..1. A
     * camera's noise after its tone curve is far from even (shadows carry two to four times the
     * highlights' in levels), so one figure for the photo lets the shadows' noise through
     * dehaze's ceiling. Null: [noise] everywhere.
     */
    val noiseByLuma: FloatArray? = null,
    /** Long side, in pixels, of the image the analysis was made from, to scale [noise] to other sizes. */
    val analysedLong: Int = 0,
    /** The airlight the physical dehaze clears with (linear): read off the sky, or [air] without one. */
    val modelAir: FloatArray? = null,
    /** The 99.5th percentile of the brightest channel (linear) over the photo: its white, for dehaze's roll-off. */
    val peak: Float = 1f,
    /** True when [modelAir] was read off a sky at the horizon: the photo is an open view with distance. */
    val skyRead: Boolean = false,
    /**
     * Where the photo's people's skin is (0..1, from the skin model's face and body masks), over the
     * whole photo: cell centres at ((i + 0.5) / width, (j + 0.5) / height) of the photo. Dehaze
     * holds its change to skin there (see [DevelopKernel.guardSkin]). Null: no mask (no face, or the
     * model not on the phone), and skin is told by its colour alone.
     */
    val skinGuard: Plane? = null,
) {
    /**
     * How skin-coloured the airlight read off the sky is (0..1): a low sun's orange haze shares
     * skin's hue, and dehaze lets skin go where such haze lies thick (see [DevelopKernel]). 0
     * without a sky read.
     */
    val skinAir: Float = if (skyRead && modelAir != null) DevelopKernel.skinHue(modelAir.copyOf(), FloatArray(3)) else 0f

    /** [modelAir], or [air] when the photo showed no sky to read it from. */
    val clearAir: FloatArray get() = modelAir ?: air

    /** The haze floor at photo position ([u], [v]) for a pixel of linear colour [r], [g], [b]. */
    fun veilAt(u: Float, v: Float, r: Float, g: Float, b: Float): Float {
        val a = veilA ?: return veil
        val bb = veilB ?: return veil
        val y = com.presetcam.domain.edit.Adjust.veilGuide(r, g, b)
        return (sample(a, hazeCellsX, hazeCellsY, u, v) * y + sample(bb, hazeCellsX, hazeCellsY, u, v)).coerceIn(0f, 1f)
    }

    /** The evidence of haze at photo position ([u], [v]): 0 where a raised floor may be a pale surface. */
    fun evidenceAt(u: Float, v: Float): Float = evidence?.let { sample(it, hazeCellsX, hazeCellsY, u, v).coerceIn(0f, 1f) } ?: 0f

    /** The sky share at photo position ([u], [v]) for a pixel of linear colour [r], [g], [b]. */
    fun skyAt(u: Float, v: Float, r: Float, g: Float, b: Float): Float {
        val a = skyA ?: return 0f
        val bb = skyB ?: return 0f
        val y = com.presetcam.domain.edit.Adjust.veilGuide(r, g, b)
        // The fit is a soft matte, a few cells wide across the horizon; hardened, so the sky keeps
        // all of its share down to the land and the land under it all of its dehaze.
        return ColorMath.smoothstep(SKY_MATTE_LO, SKY_MATTE_HI, sample(a, hazeCellsX, hazeCellsY, u, v) * y + sample(bb, hazeCellsX, hazeCellsY, u, v))
    }

    /** The skin mask at photo position ([u], [v]): 0 off skin or without a mask. */
    fun skinGuardAt(u: Float, v: Float): Float =
        skinGuard?.let { sample(it, it.width.toFloat(), it.height.toFloat(), u, v).coerceIn(0f, 1f) } ?: 0f

    /** This analysis with [guard] as its [skinGuard]; the same analysis when [guard] is already it. */
    fun withSkinGuard(guard: Plane?): DevelopAnalysis = if (guard === skinGuard) this else DevelopAnalysis(
        toneA, toneB, clarityA, clarityB, guideCellsX, guideCellsY, haze, hazeCellsX, hazeCellsY, air, top, clarityEdge,
        veil, veilA, veilB, evidence, skyA, skyB, noise, noiseByLuma, analysedLong, modelAir, peak, skyRead, guard,
    )

    /** Bilinear read of [plane] at photo position ([u], [v]) with [cellsX]×[cellsY] cells per unit. */
    fun sample(plane: Plane, cellsX: Float, cellsY: Float, u: Float, v: Float): Float =
        bilinear(plane, u * cellsX - 0.5f, v * cellsY - 0.5f)

    companion object {
        private val LINEAR = FloatArray(256) { ColorMath.toLinear(it / 255f) }
        /** Perceptual luminance (luminance to 1/2.2) against the square root of luminance, to read between. */
        private val PERCEPTUAL = FloatArray(4097) { (it / 4096.0).pow(2.0 / 2.2).toFloat() }
        /** Slices of brightness [noiseByLuma] is read in. */
        const val NOISE_BINS = 8
        /** Readings a slice needs to give its own noise: its lower quartile is then within about 3%. */
        private const val NOISE_BIN_MIN = 2000
        private const val NOISE_SAMPLES = 1_000_000.0
        /**
         * How much of the colour of the airlight read off the sky at the horizon [modelAir] keeps:
         * all of it. By Koschmieder the horizon is the airlight, the colour the haze over the land
         * was added in, so its colour is what clearing takes away: a blue-grey horizon's, or a low
         * sun's orange (the golden-hour scene keeps its warmth in the land's own colour). Clearing
         * with a greyer air leaves a blue cast behind, or with a warmer one strips the land's
         * blue; the sunset test reads within 2 levels of the truth and clears 61% of the land.
         */
        private const val SKY_AIR_COLOUR = 1f
        /**
         * How much of its colour an airlight taken from the hazy floor keeps, where no sky shows:
         * the floor's colour is the haze's and the land's together, so it is trusted less.
         */
        private const val FLOOR_AIR_COLOUR = 0.8f

        /** The sky matte's soft band, hardened by a smoothstep from LO to HI (the GPU mirrors it). */
        const val SKY_MATTE_LO: Float = 0.2f
        const val SKY_MATTE_HI: Float = 0.8f
        const val TONE_RADIUS: Float = 0.025f
        const val CLARITY_RADIUS: Float = 0.03f

        /** Grid cell size, from the finest radius, so the base layers stay smooth. */
        private const val GRID_RADIUS: Float = 0.015f
        private const val TONE_EPS = 0.12f
        private const val CLARITY_EPS = 1.0f
        private const val GUIDE_CELLS = 8f
        private const val MAX_GRID = 1024
        private const val HAZE_GRID = 360

        /** Bilinear sample with clamped edges, written so the GPU shader can do exactly the same. */
        fun bilinear(p: Plane, gx: Float, gy: Float): Float {
            val x = gx.coerceIn(0f, (p.width - 1).toFloat())
            val y = gy.coerceIn(0f, (p.height - 1).toFloat())
            val x0 = floor(x).toInt()
            val y0 = floor(y).toInt()
            val x1 = min(x0 + 1, p.width - 1)
            val y1 = min(y0 + 1, p.height - 1)
            val fx = x - x0
            val fy = y - y0
            val top = p[x0, y0] + (p[x1, y0] - p[x0, y0]) * fx
            val bottom = p[x0, y1] + (p[x1, y1] - p[x0, y1]) * fx
            return top + (bottom - top) * fy
        }

        /**
         * Analyses a whole photo given as ARGB pixels (sRGB), at whatever size it is shown. [sky],
         * when the scene model has run, is its sky share over the whole photo at any size.
         */
        fun of(pixels: IntArray, width: Int, height: Int, sky: Plane? = null): DevelopAnalysis {
            val long = max(width, height)
            val minFactor = max(1, ceil(long / MAX_GRID.toFloat()).toInt())
            val guideFactor = max(minFactor, (GRID_RADIUS * long / GUIDE_CELLS).toInt())
            val hazeFactor = max(1, ceil(long / HAZE_GRID.toFloat()).toInt())
            val guideGrid = GridAverager(width, height, guideFactor)
            val hazeGrid = GridAverager(width, height, hazeFactor)
            guideGrid.addArgb(pixels, 0, height)
            hazeGrid.addArgb(pixels, 0, height)
            val guideLinear = guideGrid.build()
            val tone = Adjust.guide(guideLinear, guideFactor, TONE_RADIUS * long, TONE_EPS)
            val clarity = Adjust.guide(guideLinear, guideFactor, CLARITY_RADIUS * long, CLARITY_EPS)
            val geometry = AdjustGeometry(width, height, Frame(0f, 0f, 1f, width.toFloat(), height.toFloat()))
            val hazeLinear = hazeGrid.build()
            val skyGrid = sky?.let { resample(it, hazeLinear.width, hazeLinear.height) }
            val haze = Adjust.haze(hazeLinear, hazeFactor, geometry, skyGrid)
            val noise = noiseProfileOf(pixels, width, height)
            return DevelopAnalysis(
                toneA = tone.a,
                toneB = tone.b,
                clarityA = clarity.a,
                clarityB = clarity.b,
                guideCellsX = width / guideFactor.toFloat(),
                guideCellsY = height / guideFactor.toFloat(),
                haze = haze.transmission,
                hazeCellsX = width / hazeFactor.toFloat(),
                hazeCellsY = height / hazeFactor.toFloat(),
                air = neutralAir(FloatArray(3) { ColorMath.srgbToLinearExact(haze.air[it]) }),
                top = topOf(guideLinear),
                clarityEdge = nearbyMax(clarity.a, max(2, (CLARITY_RADIUS * long / guideFactor).roundToInt())),
                veil = haze.veil,
                veilA = haze.veilA,
                veilB = haze.veilB,
                evidence = haze.evidence,
                skyA = haze.skyA,
                skyB = haze.skyB,
                modelAir = haze.skyAir?.let { a -> keepColour(FloatArray(3) { ColorMath.srgbToLinearExact(a[it]) }, if (haze.skyRead) SKY_AIR_COLOUR else FLOOR_AIR_COLOUR) },
                skyRead = haze.skyRead,
                noise = noise[0],
                noiseByLuma = noise.copyOfRange(1, NOISE_BINS + 1),
                peak = peakOf(guideLinear),
                analysedLong = long,
            )
        }

        /** [src] resampled bilinearly to [w]×[h], pixel centres aligned. */
        internal fun resample(src: Plane, w: Int, h: Int): Plane {
            val sx = src.width.toFloat() / w
            val sy = src.height.toFloat() / h
            return Plane(w, h, FloatArray(w * h) { i -> src.sample((i % w + 0.5f) * sx - 0.5f, (i / w + 0.5f) * sy - 0.5f).coerceIn(0f, 1f) })
        }

        /**
         * The noise of [pixels] (perceptual luma, 0..1): Immerkær's Laplacian-difference estimator
         * with the median in place of the mean, so edges and texture, which give large responses,
         * do not count as noise. For Gaussian noise the 3×3 mask's response has a standard deviation
         * of 6σ and its median magnitude is 0.6745 of that. Read on at most a million pixels.
         */
        internal fun noiseOf(pixels: IntArray, width: Int, height: Int): Float = noiseProfileOf(pixels, width, height)[0]

        /**
         * [noiseOf] for the whole photo, then the same read by brightness: the responses sorted
         * into [NOISE_BINS] slices of their 3×3 mean's perceptual luma. Within a slice texture
         * is a larger share of the responses than over the photo (a slice can be all foliage), so
         * a slice reads its lower quartile, which texture moves far less than the median (|N(0,
         * 6σ)|'s quartile is 0.3186 of 6σ). A slice with too few readings takes its nearest
         * neighbours', or the photo's. Returns the photo's figure, then the slices'.
         */
        internal fun noiseProfileOf(pixels: IntArray, width: Int, height: Int): FloatArray {
            val out = FloatArray(NOISE_BINS + 1)
            if (width < 3 || height < 3) return out
            val step = max(1, kotlin.math.sqrt((width - 2).toDouble() * (height - 2) / NOISE_SAMPLES).toInt())
            val nx = (width - 2 + step - 1) / step
            val ny = (height - 2 + step - 1) / step
            val all = FloatArray(nx * ny)
            val slice = ByteArray(nx * ny)
            val counts = IntArray(NOISE_BINS)
            val row = Array(3) { FloatArray(width) }
            // Read in the develop's own perceptual luminance (DevelopCpu's p), the one dehaze's
            // detail is measured in: in dark colours it differs from the luma of the sRGB codes.
            fun load(r: FloatArray, yy: Int) {
                val o = yy * width
                for (x in 0 until width) {
                    val c = pixels[o + x]
                    val y = 0.2126f * LINEAR[(c shr 16) and 0xFF] + 0.7152f * LINEAR[(c shr 8) and 0xFF] + 0.0722f * LINEAR[c and 0xFF]
                    val u = kotlin.math.sqrt(y.coerceIn(0f, 1f)) * (PERCEPTUAL.size - 1)
                    val k = min(u.toInt(), PERCEPTUAL.size - 2)
                    r[x] = PERCEPTUAL[k] + (PERCEPTUAL[k + 1] - PERCEPTUAL[k]) * (u - k)
                }
            }
            // Each row is read once: neighbouring sample rows share their rows (all of them at
            // step 1, one at step 2), so a buffer still holding a needed row is used again.
            val held = intArrayOf(-1, -1, -1)
            fun rowAt(yy: Int, keep0: Int, keep1: Int): FloatArray {
                for (i in 0 until 3) if (held[i] == yy) return row[i]
                var i = 0
                while (held[i] == keep0 || held[i] == keep1) i++
                load(row[i], yy)
                held[i] = yy
                return row[i]
            }
            var n = 0
            var yy = 1
            while (yy < height - 1) {
                val a = rowAt(yy - 1, yy, yy + 1)
                val b = rowAt(yy, yy - 1, yy + 1)
                val c = rowAt(yy + 1, yy - 1, yy)
                var x = 1
                while (x < width - 1) {
                    val r = a[x - 1] - 2f * a[x] + a[x + 1] - 2f * b[x - 1] + 4f * b[x] - 2f * b[x + 1] + c[x - 1] - 2f * c[x] + c[x + 1]
                    val mean = (a[x - 1] + a[x] + a[x + 1] + b[x - 1] + b[x] + b[x + 1] + c[x - 1] + c[x] + c[x + 1]) / 9f
                    val k = (mean * NOISE_BINS).toInt().coerceIn(0, NOISE_BINS - 1)
                    all[n] = kotlin.math.abs(r)
                    slice[n] = k.toByte()
                    counts[k]++
                    n++
                    x += step
                }
                yy += step
            }
            if (n == 0) return out
            val byBin = Array(NOISE_BINS) { FloatArray(counts[it]) }
            val fill = IntArray(NOISE_BINS)
            for (i in 0 until n) {
                val k = slice[i].toInt()
                byBin[k][fill[k]++] = all[i]
            }
            // Order statistics by selection, not a full sort: the same values, in linear time
            // (sorting the three million readings of a 2000 x 1500 picture took most of the analysis).
            out[0] = Raster.kth(all, n, n / 2) / (6f * 0.6745f)
            val read = BooleanArray(NOISE_BINS)
            for (k in 0 until NOISE_BINS) {
                if (counts[k] < NOISE_BIN_MIN) continue
                val v = byBin[k]
                out[k + 1] = Raster.kth(v, v.size, v.size / 4) / (6f * 0.3186f)
                read[k] = true
            }
            if (read.none { it }) {
                for (k in 1..NOISE_BINS) out[k] = out[0]
                return out
            }
            for (k in 0 until NOISE_BINS) {
                if (read[k]) continue
                var lo = k - 1
                while (lo >= 0 && !read[lo]) lo--
                var hi = k + 1
                while (hi < NOISE_BINS && !read[hi]) hi++
                out[k + 1] = when {
                    lo < 0 -> out[hi + 1]
                    hi >= NOISE_BINS -> out[lo + 1]
                    else -> out[lo + 1] + (out[hi + 1] - out[lo + 1]) * (k - lo) / (hi - lo).toFloat()
                }
            }
            return out
        }

        /** [a]'s largest value within twice [r] cells, box-smoothed over [r]: see [clarityEdge]. */
        internal fun nearbyMax(a: Plane, r: Int): Plane {
            val negated = Plane(a.width, a.height, FloatArray(a.size) { -a.values[it] })
            val dilated = Raster.minFilter(negated, 2 * r)
            for (i in 0 until dilated.size) dilated.values[i] = -dilated.values[i]
            return Raster.boxBlur(dilated, r)
        }

        /** The 99.5th percentile of the brightest channel over [grid] (linear RGB): see [peak]. */
        internal fun peakOf(grid: RgbImage): Float {
            val n = grid.r.size
            if (n == 0) return 1f
            val p = FloatArray(n) { max(grid.r.values[it], max(grid.g.values[it], grid.b.values[it])) }
            return Raster.kth(p, n, min(n - 1, (n * 0.995f).toInt())).coerceIn(0.05f, 1f)
        }

        /** The 99.5th percentile of perceptual brightness over [grid] (linear RGB). */
        internal fun topOf(grid: RgbImage): Float {
            val n = grid.r.size
            if (n == 0) return 1f
            val p = FloatArray(n) {
                ColorMath.luminance(grid.r.values[it], grid.g.values[it], grid.b.values[it]).coerceAtLeast(0f).pow(DevelopKernel.INV_GAMMA)
            }
            return Raster.kth(p, n, min(n - 1, (n * 0.995f).toInt())).coerceIn(0.05f, 1f)
        }

        /**
         * The haze colour, mostly grey: the brightest hazy part of a photo is often a light,
         * a lamp or a sunset rather than the haze itself, and its colour would tint everything
         * dehaze touches. Real haze is close to grey anyway.
         */
        internal fun neutralAir(air: FloatArray): FloatArray = keepColour(air, AIR_COLOUR)

        /** [air] with only [share] of its colour kept, its luminance unchanged. */
        internal fun keepColour(air: FloatArray, share: Float): FloatArray {
            val y = ColorMath.luminance(air[0], air[1], air[2])
            return FloatArray(3) { (y + (air[it] - y) * share).coerceIn(0f, 1f) }
        }

        private const val AIR_COLOUR = 0.3f

        /** A flat analysis for an image with nothing local to find (tests, tiny images). */
        fun flat(): DevelopAnalysis {
            val one = Plane(1, 1, floatArrayOf(1f))
            val zero = Plane(1, 1, floatArrayOf(0f))
            return DevelopAnalysis(one, zero, one, zero, 1f, 1f, Plane(1, 1, floatArrayOf(1f)), 1f, 1f, floatArrayOf(1f, 1f, 1f), clarityEdge = zero)
        }
    }
}
