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
) {
    /** Bilinear read of [plane] at photo position ([u], [v]) with [cellsX]×[cellsY] cells per unit. */
    fun sample(plane: Plane, cellsX: Float, cellsY: Float, u: Float, v: Float): Float =
        bilinear(plane, u * cellsX - 0.5f, v * cellsY - 0.5f)

    companion object {
        const val TONE_RADIUS: Float = 0.025f
        const val CLARITY_RADIUS: Float = 0.03f

        /** Grid cell size, from the finest radius, so the base layers stay smooth. */
        private const val GRID_RADIUS: Float = 0.015f
        private const val TONE_EPS = 0.12f
        private const val CLARITY_EPS = 1.0f
        private const val GUIDE_CELLS = 8f
        private const val MAX_GRID = 1024
        private const val HAZE_GRID = 360
        private const val BAND = 256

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

        /** Analyses a whole photo given as ARGB pixels (sRGB), at whatever size it is shown. */
        fun of(pixels: IntArray, width: Int, height: Int): DevelopAnalysis {
            val long = max(width, height)
            val minFactor = max(1, ceil(long / MAX_GRID.toFloat()).toInt())
            val guideFactor = max(minFactor, (GRID_RADIUS * long / GUIDE_CELLS).toInt())
            val hazeFactor = max(1, ceil(long / HAZE_GRID.toFloat()).toInt())
            val guideGrid = GridAverager(width, height, guideFactor)
            val hazeGrid = GridAverager(width, height, hazeFactor)
            var y0 = 0
            while (y0 < height) {
                val rows = min(BAND, height - y0)
                val band = RgbImage.blank(width, rows)
                for (i in 0 until width * rows) {
                    val c = pixels[y0 * width + i]
                    band.r.values[i] = ((c shr 16) and 0xFF) / 255f
                    band.g.values[i] = ((c shr 8) and 0xFF) / 255f
                    band.b.values[i] = (c and 0xFF) / 255f
                }
                guideGrid.add(band, y0)
                hazeGrid.add(band, y0)
                y0 += rows
            }
            val guideLinear = guideGrid.build()
            val tone = Adjust.guide(guideLinear, guideFactor, TONE_RADIUS * long, TONE_EPS)
            val clarity = Adjust.guide(guideLinear, guideFactor, CLARITY_RADIUS * long, CLARITY_EPS)
            val geometry = AdjustGeometry(width, height, Frame(0f, 0f, 1f, width.toFloat(), height.toFloat()))
            val haze = Adjust.haze(hazeGrid.build(), hazeFactor, geometry)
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
            )
        }

        /** [a]'s largest value within twice [r] cells, box-smoothed over [r]: see [clarityEdge]. */
        internal fun nearbyMax(a: Plane, r: Int): Plane {
            val negated = Plane(a.width, a.height, FloatArray(a.size) { -a.values[it] })
            val dilated = Raster.minFilter(negated, 2 * r)
            for (i in 0 until dilated.size) dilated.values[i] = -dilated.values[i]
            return Raster.boxBlur(dilated, r)
        }

        /** The 99.5th percentile of perceptual brightness over [grid] (linear RGB). */
        internal fun topOf(grid: RgbImage): Float {
            val n = grid.r.size
            if (n == 0) return 1f
            val p = FloatArray(n) {
                ColorMath.luminance(grid.r.values[it], grid.g.values[it], grid.b.values[it]).coerceAtLeast(0f).pow(DevelopKernel.INV_GAMMA)
            }
            p.sort()
            return p[min(n - 1, (n * 0.995f).toInt())].coerceIn(0.05f, 1f)
        }

        /**
         * The haze colour, mostly grey: the brightest hazy part of a photo is often a light,
         * a lamp or a sunset rather than the haze itself, and its colour would tint everything
         * dehaze touches. Real haze is close to grey anyway.
         */
        internal fun neutralAir(air: FloatArray): FloatArray {
            val y = ColorMath.luminance(air[0], air[1], air[2])
            return FloatArray(3) { y + (air[it] - y) * AIR_COLOUR }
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
