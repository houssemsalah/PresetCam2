package com.presetcam.domain.raw.superres

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The image reviewer's super-resolution bar, measured on a [ChartLab.Image] of the chart. Every
 * place on the chart is found from its known geometry through the reference frame's pose, so no
 * fit can flatter a result. Frequencies are in cycles per photosite of the lens (not per output
 * pixel), so a lens-size photo, its enlargement and a merge are compared on one scale.
 */
object ChartMetrics {
    /** Slanted edge (ISO 12233 e-SFR): MTF50, and over/undershoot of the edge profile as a share of the step. */
    class Edge(val mtf50: Double, val overshoot: Double, val mtf: DoubleArray)

    /** Siemens star: smallest radius (photosites) still at 10% modulation, false colour and spurious (moire) energy outside it. */
    class Star(val radius: Double, val falseColour: Double, val moire: Double) {
        /** Finest resolved detail, cycles per photosite. */
        val limit: Double get() = ChartScene.STAR_CYCLES / (2 * PI * radius)
    }

    /** Error against the reference: whole-image RMS and RMS of the detail band. */
    class Fidelity(val rms: Double, val detailRms: Double)

    /** Characters read correctly per line (size in photosites). */
    class Text(val accuracy: Map<Double, Double>) {
        /** Smallest size read at [READABLE] or better, all larger sizes too; infinity when none. */
        val smallestReadable: Double
            get() {
                var best = Double.POSITIVE_INFINITY
                for (size in ChartScene.TEXT_SIZES.sortedDescending()) {
                    if ((accuracy[size] ?: 0.0) >= READABLE) best = size else break
                }
                return best
            }
    }

    class Report(val edge: Edge, val star: Star, val fidelity: Fidelity, val text: Text, val flatNoise: Double)

    const val READABLE = 0.9
    private const val ESF_BIN = 0.125
    private const val ESF_HALF = 8.0
    private const val FREQ_STEP = 0.0025
    private const val STAR_MODULATION = 0.1
    private const val STAR_STEP = 0.25

    fun report(image: ChartLab.Image, lab: ChartLab, truth: ChartLab.Image): Report =
        Report(edge(image, lab), star(image, lab), fidelity(image, lab, truth), text(image, lab), flatNoise(image, lab))

    /**
     * MTF from the four edges of the tilted square: each output pixel near an edge's middle 60% is
     * binned by its signed distance (photosites) to the true edge line, giving the edge spread
     * function at 8x oversampling; its derivative, Hamming-windowed, is Fourier transformed.
     */
    fun edge(image: ChartLab.Image, lab: ChartLab): Edge {
        val pose = lab.poses[0]
        val c = cos(ChartScene.SQUARE_ANGLE)
        val s = sin(ChartScene.SQUARE_ANGLE)
        val bins = (2 * ESF_HALF / ESF_BIN).toInt()
        val mtfSum = DoubleArray((1.0 / FREQ_STEP).toInt() + 1)
        var worstOvershoot = 0.0
        // Edge k: normal (nx, ny) pointing out of the dark square, through the side's middle.
        for (k in 0 until 4) {
            val nx = when (k) { 0 -> c; 1 -> -c; 2 -> -s; else -> s }
            val ny = when (k) { 0 -> s; 1 -> -s; 2 -> c; else -> -c }
            val tx = -ny
            val ty = nx
            val mx = ChartScene.SQUARE_X + nx * ChartScene.SQUARE_HALF
            val my = ChartScene.SQUARE_Y + ny * ChartScene.SQUARE_HALF
            val sum = DoubleArray(bins)
            val count = IntArray(bins)
            val reach = 0.6 * ChartScene.SQUARE_HALF
            // Scan output pixels around the edge's segment.
            val corners = listOf(-reach to -ESF_HALF, reach to -ESF_HALF, -reach to ESF_HALF, reach to ESF_HALF).map { (a, b) ->
                val x = mx + tx * a + nx * b
                val y = my + ty * a + ny * b
                image.pixelX(pose, x, y) to image.pixelY(pose, x, y)
            }
            val x0 = max(0, floor(corners.minOf { it.first }).toInt() - 1)
            val x1 = min(image.width - 1, corners.maxOf { it.first }.toInt() + 1)
            val y0 = max(0, floor(corners.minOf { it.second }).toInt() - 1)
            val y1 = min(image.height - 1, corners.maxOf { it.second }.toInt() + 1)
            for (py in y0..y1) for (px in x0..x1) {
                val fx = (px + 0.5) / image.scale - 0.5
                val fy = (py + 0.5) / image.scale - 0.5
                val sx = pose.sceneX(fx, fy) - mx
                val sy = pose.sceneY(fx, fy) - my
                val along = sx * tx + sy * ty
                val across = sx * nx + sy * ny
                if (abs(along) > reach || abs(across) >= ESF_HALF) continue
                val b = ((across + ESF_HALF) / ESF_BIN).toInt().coerceIn(0, bins - 1)
                sum[b] += image.luma(px, py)
                count[b]++
            }
            val esf = DoubleArray(bins)
            for (b in 0 until bins) esf[b] = if (count[b] > 0) sum[b] / count[b] else Double.NaN
            fillGaps(esf)
            val dark = esf.take(bins / 4).average()
            val light = esf.takeLast(bins / 4).average()
            val step = light - dark
            val over = (esf.max() - light) / step
            val under = (dark - esf.min()) / step
            worstOvershoot = max(worstOvershoot, max(over, under))
            val lsf = DoubleArray(bins - 1) { (esf[it + 1] - esf[it]) * (0.54 - 0.46 * cos(2 * PI * it / (bins - 2))) }
            for (f in mtfSum.indices) {
                val freq = f * FREQ_STEP
                var re = 0.0
                var im = 0.0
                for (i in lsf.indices) {
                    val x = (i + 0.5) * ESF_BIN
                    re += lsf[i] * cos(2 * PI * freq * x)
                    im -= lsf[i] * sin(2 * PI * freq * x)
                }
                mtfSum[f] += sqrt(re * re + im * im)
            }
        }
        val mtf = DoubleArray(mtfSum.size) { mtfSum[it] / mtfSum[0] }
        var mtf50 = 1.0
        for (f in 1 until mtf.size) {
            if (mtf[f] < 0.5) {
                val t = (mtf[f - 1] - 0.5) / (mtf[f - 1] - mtf[f])
                mtf50 = (f - 1 + t) * FREQ_STEP
                break
            }
        }
        return Edge(mtf50, worstOvershoot, mtf)
    }

    private fun fillGaps(v: DoubleArray) {
        for (i in v.indices) if (v[i].isNaN()) {
            val left = (i downTo 0).firstOrNull { !v[it].isNaN() }
            val right = (i until v.size).firstOrNull { !v[it].isNaN() }
            v[i] = when {
                left != null && right != null -> (v[left] + v[right]) / 2
                left != null -> v[left]
                right != null -> v[right]
                else -> 0.0
            }
        }
    }

    /**
     * Star: on circles of falling radius, the fundamental of the 36 spokes is projected onto the
     * spokes' true phase (a phase-reversed, spurious pattern counts as negative). The star is
     * resolved down to the last radius at 10% of the outer modulation. Inside the band it resolves,
     * false colour is the mean chroma over the star's contrast, and moire the share of the ring's
     * variation that is not the spokes' own fundamental or odd harmonics.
     */
    fun star(image: ChartLab.Image, lab: ChartLab): Star {
        val pose = lab.poses[0]
        val contrast = (ChartScene.STAR_LIGHT - ChartScene.STAR_DARK).toDouble()
        val samples = 1440
        fun ring(r: Double): Triple<Double, Double, Double> {
            val values = DoubleArray(samples)
            var chroma = 0.0
            for (k in 0 until samples) {
                val phi = 2 * PI * k / samples
                val sx = ChartScene.STAR_X + r * cos(phi)
                val sy = ChartScene.STAR_Y + r * sin(phi)
                val px = image.pixelX(pose, sx, sy)
                val py = image.pixelY(pose, sx, sy)
                values[k] = image.lumaAt(px, py).toDouble()
                val ix = px.toInt()
                val iy = py.toInt()
                val red = image.channel(ix, iy, 0)
                val green = image.channel(ix, iy, 1)
                val blue = image.channel(ix, iy, 2)
                chroma += sqrt(((red - green) * (red - green) + (blue - green) * (blue - green)).toDouble())
            }
            val mean = values.average()
            var variance = 0.0
            var harmonic = 0.0
            var projection = 0.0
            for (k in 0 until samples) variance += (values[k] - mean) * (values[k] - mean)
            variance /= samples
            for (h in listOf(1, 3, 5)) {
                var re = 0.0
                var im = 0.0
                for (k in 0 until samples) {
                    val a = h * ChartScene.STAR_CYCLES * 2 * PI * k / samples
                    re += (values[k] - mean) * cos(a)
                    im += (values[k] - mean) * sin(a)
                }
                re /= samples
                im /= samples
                harmonic += 2 * (re * re + im * im)
                if (h == 1) projection = 2 * im
            }
            // A square wave's fundamental is 4/pi of half its swing.
            val modulation = projection / (contrast / 2 * 4 / PI)
            val spurious = if (variance > 1e-12) max(0.0, 1 - harmonic / variance) else 0.0
            return Triple(modulation, chroma / samples / contrast, spurious)
        }
        val outer = ring(0.9 * ChartScene.STAR_R).first
        var radius = 0.9 * ChartScene.STAR_R
        val colours = mutableListOf<Double>()
        val moire = mutableListOf<Double>()
        var r = 0.9 * ChartScene.STAR_R
        while (r > 1.0) {
            val (m, colour, spurious) = ring(r)
            if (m / outer < STAR_MODULATION) break
            radius = r
            colours += colour
            moire += spurious
            r -= STAR_STEP
        }
        return Star(radius, colours.average(), moire.average())
    }

    /**
     * RMS error of linear luminance against the reference over the chart (8 photosites in from its
     * edges), after one gain and offset fitted for each image (so tone differences between the
     * developers don't count), and the same on the detail band (each minus its own blur).
     */
    fun fidelity(image: ChartLab.Image, lab: ChartLab, truth: ChartLab.Image): Fidelity {
        require(image.width == truth.width && image.height == truth.height)
        val m = (8 * image.scale).toInt()
        val w = image.width
        val h = image.height
        val a = FloatArray(w * h) { image.luma(it % w, it / w) }
        val b = FloatArray(w * h) { truth.luma(it % w, it / w) }
        var sa = 0.0
        var sb = 0.0
        var saa = 0.0
        var sab = 0.0
        var n = 0
        for (y in m until h - m) for (x in m until w - m) {
            val i = y * w + x
            sa += a[i]
            sb += b[i]
            saa += a[i] * a[i]
            sab += a[i] * b[i]
            n++
        }
        val gain = (n * sab - sa * sb) / (n * saa - sa * sa)
        val offset = (sb - gain * sa) / n
        val fit = FloatArray(a.size) { (a[it] * gain + offset).toFloat() }
        val sigma = 2.0 * image.scale
        val ba = ChartScene.gaussian(fit, w, h, sigma)
        val bb = ChartScene.gaussian(b, w, h, sigma)
        var e = 0.0
        var d = 0.0
        for (y in m until h - m) for (x in m until w - m) {
            val i = y * w + x
            e += (fit[i] - b[i]) * (fit[i] - b[i])
            val dd = (fit[i] - ba[i]) - (b[i] - bb[i])
            d += dd * dd
        }
        return Fidelity(sqrt(e / n), sqrt(d / n))
    }

    /**
     * Each character is read by normalised correlation against all sixteen glyphs drawn at its
     * exact place and size through the same optics (what a perfect sensor would show). A character
     * counts as read when its own glyph matches best.
     */
    fun text(image: ChartLab.Image, lab: ChartLab): Text {
        val pose = lab.poses[0]
        val correct = mutableMapOf<Double, Int>()
        val total = mutableMapOf<Double, Int>()
        for (g in ChartScene.glyphs) {
            val pad = g.unit
            val sx0 = g.x - pad
            val sy0 = g.y - pad
            val sx1 = g.x + g.width + pad
            val sy1 = g.y + g.height + pad
            val xs = listOf(sx0, sx1).flatMap { x -> listOf(sy0, sy1).map { y -> image.pixelX(pose, x, y) } }
            val ys = listOf(sx0, sx1).flatMap { x -> listOf(sy0, sy1).map { y -> image.pixelY(pose, x, y) } }
            val x0 = max(0, xs.min().toInt())
            val x1 = min(image.width - 1, xs.max().toInt() + 1)
            val y0 = max(0, ys.min().toInt())
            val y1 = min(image.height - 1, ys.max().toInt() + 1)
            val patch = mutableListOf<Double>()
            val centres = mutableListOf<Pair<Double, Double>>()
            for (py in y0..y1) for (px in x0..x1) {
                patch += image.luma(px, py).toDouble()
                val fx = (px + 0.5) / image.scale - 0.5
                val fy = (py + 0.5) / image.scale - 0.5
                centres += pose.sceneX(fx, fy) to pose.sceneY(fx, fy)
            }
            var best = -2.0
            var bestGlyph = -1
            for (candidate in StrokeFont.GLYPHS.indices) {
                val template = centres.map { (cx, cy) -> templateValue(candidate, g, cx, cy, lab.psfSigma, 1.0 / image.scale) }
                val score = ncc(patch, template)
                if (score > best) {
                    best = score
                    bestGlyph = candidate
                }
            }
            total[g.height] = (total[g.height] ?: 0) + 1
            if (bestGlyph == g.index) correct[g.height] = (correct[g.height] ?: 0) + 1
        }
        return Text(total.keys.associateWith { (correct[it] ?: 0).toDouble() / total.getValue(it) })
    }

    /** Glyph [candidate] drawn in [g]'s place, blurred by the lens (Gaussian [psf]) and averaged over a pixel of side [pixel]. */
    private fun templateValue(candidate: Int, g: ChartScene.Glyph, x: Double, y: Double, psf: Double, pixel: Double): Double {
        val n = 5
        val spread = sqrt(psf * psf + pixel * pixel / 12)
        var s = 0.0
        for (j in 0 until n) for (i in 0 until n) {
            val ox = (i - (n - 1) / 2.0) / ((n - 1) / 2.0) * 1.5 * spread
            val oy = (j - (n - 1) / 2.0) / ((n - 1) / 2.0) * 1.5 * spread
            val wgt = kotlin.math.exp(-(ox * ox + oy * oy) / (2 * spread * spread))
            val inside = StrokeFont.covers(candidate, (x + ox - g.x) / g.unit, (y + oy - g.y) / g.unit)
            s += wgt * if (inside) ChartScene.INK else ChartScene.PAPER
        }
        return s
    }

    private fun ncc(a: List<Double>, b: List<Double>): Double {
        val ma = a.average()
        val mb = b.average()
        var ab = 0.0
        var aa = 0.0
        var bb = 0.0
        for (i in a.indices) {
            ab += (a[i] - ma) * (b[i] - mb)
            aa += (a[i] - ma) * (a[i] - ma)
            bb += (b[i] - mb) * (b[i] - mb)
        }
        return if (aa <= 0 || bb <= 0) -1.0 else ab / sqrt(aa * bb)
    }

    /** Standard deviation of luminance over the flat grey patch, relative to its mean: grain and any invented texture. */
    fun flatNoise(image: ChartLab.Image, lab: ChartLab): Double {
        val pose = lab.poses[0]
        val values = mutableListOf<Double>()
        for (py in 0 until image.height) for (px in 0 until image.width) {
            val fx = (px + 0.5) / image.scale - 0.5
            val fy = (py + 0.5) / image.scale - 0.5
            val sx = pose.sceneX(fx, fy)
            val sy = pose.sceneY(fx, fy)
            if (sx in ChartScene.FLAT_X0 + 2.0..ChartScene.FLAT_X1 - 2.0 && sy in ChartScene.FLAT_Y0 + 2.0..ChartScene.FLAT_Y1 - 2.0) values += image.luma(px, py).toDouble()
        }
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size) / mean
    }

    @Suppress("unused")
    private fun angle(x: Double, y: Double) = atan2(y, x)
}
