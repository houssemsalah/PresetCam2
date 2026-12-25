package com.presetcam.domain.selftest

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** A rectangle in pixels, right and bottom excluded. */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val isEmpty: Boolean get() = width <= 0 || height <= 0

    fun clampTo(w: Int, h: Int): PixelRect = PixelRect(left.coerceIn(0, w), top.coerceIn(0, h), right.coerceIn(0, w), bottom.coerceIn(0, h))

    fun contains(x: Int, y: Int): Boolean = x in left until right && y in top until bottom

    companion object {
        fun whole(w: Int, h: Int): PixelRect = PixelRect(0, 0, w, h)
    }
}

/** What the self-test measures on a picture. Luma and channels are 0..255, shares 0..1. */
data class PixelSummary(
    val meanLuma: Double,
    val stdLuma: Double,
    val meanSat: Double,
    val clipHigh: Double,
    val clipLow: Double,
    val meanR: Double,
    val meanG: Double,
    val meanB: Double,
) {
    val warmth: Double get() = meanR - meanB
    val magenta: Double get() = (meanR + meanB) / 2.0 - meanG
}

/**
 * Plain measurements on ARGB pixels for the self-test's verdicts. Pure Kotlin, so the thresholds
 * are unit tested on the computer and the phone measures exactly what the tests checked.
 */
object PixelStats {
    private const val R_W = 0.2126
    private const val G_W = 0.7152
    private const val B_W = 0.0722

    fun luma(c: Int): Double = R_W * ((c shr 16) and 0xFF) + G_W * ((c shr 8) and 0xFF) + B_W * (c and 0xFF)

    /** HSV saturation 0..1. */
    fun saturation(c: Int): Double {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        return if (mx == 0) 0.0 else (mx - mn).toDouble() / mx
    }

    /** Hue in degrees 0..360, NaN for greys. */
    fun hue(c: Int): Double {
        val r = ((c shr 16) and 0xFF) / 255.0
        val g = ((c shr 8) and 0xFF) / 255.0
        val b = (c and 0xFF) / 255.0
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val d = mx - mn
        if (d < 1e-6) return Double.NaN
        val h = when (mx) {
            r -> 60.0 * (((g - b) / d) % 6.0)
            g -> 60.0 * ((b - r) / d + 2.0)
            else -> 60.0 * ((r - g) / d + 4.0)
        }
        return if (h < 0) h + 360.0 else h
    }

    /** The smallest signed difference from hue [a] to hue [b], -180..180. */
    fun hueDelta(a: Double, b: Double): Double {
        var d = (b - a) % 360.0
        if (d > 180) d -= 360.0
        if (d < -180) d += 360.0
        return d
    }

    fun summary(px: IntArray, w: Int, h: Int, rect: PixelRect = PixelRect.whole(w, h), mask: BooleanArray? = null): PixelSummary {
        var n = 0
        var sum = 0.0
        var sum2 = 0.0
        var sat = 0.0
        var high = 0
        var low = 0
        var r = 0.0
        var g = 0.0
        var b = 0.0
        val box = rect.clampTo(w, h)
        for (y in box.top until box.bottom) {
            val row = y * w
            for (x in box.left until box.right) {
                val i = row + x
                if (mask != null && !mask[i]) continue
                val c = px[i]
                val l = luma(c)
                sum += l
                sum2 += l * l
                sat += saturation(c)
                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF
                r += cr
                g += cg
                b += cb
                if (cr >= CLIP_HIGH || cg >= CLIP_HIGH || cb >= CLIP_HIGH) high++
                if (l <= CLIP_LOW) low++
                n++
            }
        }
        if (n == 0) return PixelSummary(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        val mean = sum / n
        return PixelSummary(
            meanLuma = mean,
            stdLuma = sqrt((sum2 / n - mean * mean).coerceAtLeast(0.0)),
            meanSat = sat / n,
            clipHigh = high.toDouble() / n,
            clipLow = low.toDouble() / n,
            meanR = r / n,
            meanG = g / n,
            meanB = b / n,
        )
    }

    /** Root mean square difference per channel, 0..255. Both pictures must be the same size. */
    fun rmse(a: IntArray, b: IntArray, w: Int, h: Int, rect: PixelRect = PixelRect.whole(w, h), mask: BooleanArray? = null): Double {
        require(a.size == b.size) { "Pictures differ in size" }
        val box = rect.clampTo(w, h)
        var n = 0L
        var sum = 0.0
        for (y in box.top until box.bottom) {
            for (x in box.left until box.right) {
                val i = y * w + x
                if (mask != null && !mask[i]) continue
                val p = a[i]
                val q = b[i]
                for (shift in intArrayOf(16, 8, 0)) {
                    val d = ((p shr shift) and 0xFF) - ((q shr shift) and 0xFF)
                    sum += (d * d).toDouble()
                }
                n += 3
            }
        }
        return if (n == 0L) 0.0 else sqrt(sum / n)
    }

    /** PSNR in dB from [rmse]; 99 for identical pictures. */
    fun psnr(rmse: Double): Double = if (rmse <= 1e-9) 99.0 else 20.0 * kotlin.math.log10(255.0 / rmse)

    /** Mean absolute Laplacian of luma: higher means more fine detail. */
    fun sharpness(px: IntArray, w: Int, h: Int, rect: PixelRect = PixelRect.whole(w, h)): Double {
        val box = PixelRect(max(rect.left, 1), max(rect.top, 1), min(rect.right, w - 1), min(rect.bottom, h - 1))
        if (box.isEmpty) return 0.0
        var sum = 0.0
        var n = 0
        for (y in box.top until box.bottom) {
            for (x in box.left until box.right) {
                val i = y * w + x
                val lap = 4 * luma(px[i]) - luma(px[i - 1]) - luma(px[i + 1]) - luma(px[i - w]) - luma(px[i + w])
                sum += abs(lap)
                n++
            }
        }
        return if (n == 0) 0.0 else sum / n
    }

    /** Standard deviation of luma in [rect]: the noise of a flat patch. */
    fun noise(px: IntArray, w: Int, h: Int, rect: PixelRect): Double = summary(px, w, h, rect).stdLuma

    /** Standard deviation of the colour differences R-G and B-G in [rect]: colour noise of a grey patch. */
    fun colourNoise(px: IntArray, w: Int, h: Int, rect: PixelRect): Double {
        val box = rect.clampTo(w, h)
        var n = 0
        var s1 = 0.0
        var s1q = 0.0
        var s2 = 0.0
        var s2q = 0.0
        for (y in box.top until box.bottom) {
            for (x in box.left until box.right) {
                val c = px[y * w + x]
                val g = (c shr 8) and 0xFF
                val a = (((c shr 16) and 0xFF) - g).toDouble()
                val b = ((c and 0xFF) - g).toDouble()
                s1 += a
                s1q += a * a
                s2 += b
                s2q += b * b
                n++
            }
        }
        if (n == 0) return 0.0
        val v1 = s1q / n - (s1 / n).pow(2)
        val v2 = s2q / n - (s2 / n).pow(2)
        return sqrt(((v1 + v2) / 2).coerceAtLeast(0.0))
    }

    /** Pixels of [px] with luma in [low, high). */
    fun toneMask(px: IntArray, low: Double, high: Double): BooleanArray = BooleanArray(px.size) { i -> luma(px[i]).let { it >= low && it < high } }

    /** Pixels whose hue is within [halfWidth] degrees of [centre] and saturation above [minSat]. */
    fun hueMask(px: IntArray, centre: Double, halfWidth: Double = 18.0, minSat: Double = 0.25): BooleanArray = BooleanArray(px.size) { i ->
        val c = px[i]
        val hh = hue(c)
        !hh.isNaN() && saturation(c) >= minSat && abs(hueDelta(centre, hh)) <= halfWidth
    }

    /** Skin-like pixels: warm hues, moderate saturation, not dark. */
    fun skinMask(px: IntArray): BooleanArray = BooleanArray(px.size) { i ->
        val c = px[i]
        val hh = hue(c)
        val s = saturation(c)
        !hh.isNaN() && (hh < 50 || hh > 345) && s in 0.12..0.65 && luma(c) > 60
    }

    /** Circular mean hue of the masked pixels; NaN when none. */
    fun meanHue(px: IntArray, mask: BooleanArray): Double {
        var sx = 0.0
        var sy = 0.0
        var n = 0
        for (i in px.indices) {
            if (!mask[i]) continue
            val hh = hue(px[i])
            if (hh.isNaN()) continue
            sx += kotlin.math.cos(Math.toRadians(hh))
            sy += kotlin.math.sin(Math.toRadians(hh))
            n++
        }
        if (n == 0) return Double.NaN
        val a = Math.toDegrees(atan2(sy, sx))
        return if (a < 0) a + 360 else a
    }

    /** Share of masked pixels, 0..1. */
    fun share(mask: BooleanArray): Double = if (mask.isEmpty()) 0.0 else mask.count { it }.toDouble() / mask.size

    /**
     * Banding along a smooth horizontal ramp in [rect]: the largest jump of mean luma between
     * neighbouring columns. A smooth 8-bit ramp a few hundred pixels wide jumps by 1 or 2.
     */
    fun rampStep(px: IntArray, w: Int, h: Int, rect: PixelRect): Double {
        val box = rect.clampTo(w, h)
        if (box.width < 3 || box.height < 1) return 0.0
        val cols = DoubleArray(box.width) { k ->
            var s = 0.0
            for (y in box.top until box.bottom) s += luma(px[y * w + box.left + k])
            s / box.height
        }
        var worst = 0.0
        for (k in 1 until cols.size) worst = max(worst, abs(cols[k] - cols[k - 1]))
        return worst
    }

    /** WCAG relative luminance of a colour, 0..1. */
    fun relativeLuminance(c: Int): Double {
        fun lin(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin((c shr 16) and 0xFF) + 0.7152 * lin((c shr 8) and 0xFF) + 0.0722 * lin(c and 0xFF)
    }

    /** WCAG contrast ratio between two colours, 1..21. */
    fun contrastRatio(a: Int, b: Int): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /**
     * Contrast of text drawn in [px]: the colours at the darkest and lightest tenth of the pixels,
     * which are the text and its background for text on a plain or blurred surface.
     */
    fun textContrast(px: IntArray): Double {
        if (px.size < 4) return 21.0
        val sorted = px.sortedBy { luma(it) }
        // Most of a text's box is background, so the median pixel is the background; the glyphs
        // are the far end on the other side (2% in, past the anti-aliased edges). Taking the 10th
        // and 90th percentiles instead read thin text as background and reported 1:1.
        val bg = sorted[sorted.size / 2]
        val dark = sorted[(sorted.size * TEXT_TAIL).toInt()]
        val light = sorted[(sorted.size * (1 - TEXT_TAIL)).toInt().coerceAtMost(sorted.size - 1)]
        val ink = if (luma(light) - luma(bg) >= luma(bg) - luma(dark)) light else dark
        return contrastRatio(bg, ink)
    }

    private const val TEXT_TAIL = 0.02

    private const val CLIP_HIGH = 254
    private const val CLIP_LOW = 1.5
}
