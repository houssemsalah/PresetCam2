package com.presetcam.domain.quality

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The green cast a fixed white balance leaves under LED and fluorescent light.
 *
 * A preset that fixes the white balance (Daylight, Tungsten and the like) fixes the warm-cool
 * balance on purpose: Golden hour stays golden indoors. But those presets only describe light on
 * the warm-cool line, and most LED and fluorescent lamps sit off it, toward green. The phone's
 * auto white balance would take that out; a fixed one leaves it in. The phone run of 1.22.1
 * measured it in exactly the two Daylight presets: grey surfaces had green 17.7 (Daylight RAW)
 * and 14.3 (Golden hour) levels above the average of red and blue; every auto white balance
 * preset stayed within 2.2.
 *
 * This takes out most of the green and nothing else, like the Tint slider of a raw developer:
 * light on the warm-cool line has green close to the average of red and blue (in linear light),
 * so the warm-cool choice is untouched. Only near-grey, mid-bright pixels are read, so a green
 * lawn or a blue sky does not count. Magenta casts are left alone: lamps are rarely magenta,
 * while magenta-leaning greys are often real (a pink wall).
 */
object TintCast {
    /** Green over the red-blue average, in linear light, below which nothing changes (about 2 levels). */
    const val START: Float = 1.03f

    /** Share of the green excess taken out. */
    const val CORRECTION: Float = 0.85f

    /** The most green is ever lowered: a quarter in linear light. */
    const val MIN_GAIN: Float = 0.75f

    /** Near-grey pixels needed (share of samples) before the cast is trusted. */
    const val MIN_NEUTRAL_SHARE: Float = 0.04f

    private const val SAMPLES: Int = 120_000
    private const val LOW: Int = 40
    private const val HIGH: Int = 235
    /** A pixel is near grey when its channels spread less than this share of the brightest. */
    private const val GREY_SPREAD: Float = 0.2f

    /**
     * The linear-light gain for green that takes out [source]'s cast, or 1 when it has none (or
     * too little grey to judge). Apply it to 8-bit values with [encodedGain].
     */
    fun greenGain(source: PixelRows): Float {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return 1f
        val step = max(1, kotlin.math.sqrt(w.toDouble() * h / SAMPLES).toInt())
        val row = IntArray(w)
        var r = 0.0
        var g = 0.0
        var b = 0.0
        var grey = 0
        var seen = 0
        var y = step / 2
        while (y < h) {
            source.read(y, 1, row)
            var x = step / 2
            while (x < w) {
                val p = row[x]
                val pr = (p shr 16) and 0xFF
                val pg = (p shr 8) and 0xFF
                val pb = p and 0xFF
                val mx = max(pr, max(pg, pb))
                val mn = min(pr, min(pg, pb))
                seen++
                if (mx in LOW..HIGH && mx - mn < GREY_SPREAD * mx) {
                    r += LINEAR[pr]
                    g += LINEAR[pg]
                    b += LINEAR[pb]
                    grey++
                }
                x += step
            }
            y += step
        }
        if (seen == 0 || grey < MIN_NEUTRAL_SHARE * seen) return 1f
        val ratio = (g / ((r + b) / 2.0)).toFloat()
        return gainFor(ratio)
    }

    /** The green gain for a measured green-over-red-blue ratio. */
    fun gainFor(ratio: Float): Float {
        if (!ratio.isFinite() || ratio <= START) return 1f
        val target = 1f + (1f - CORRECTION) * (ratio - 1f)
        return (target / ratio).coerceIn(MIN_GAIN, 1f)
    }

    /** [linearGain] as a gain on 8-bit sRGB values (gamma 2.2 is close enough for a small change). */
    fun encodedGain(linearGain: Float): Float = linearGain.pow(1f / 2.2f)

    private val LINEAR: DoubleArray = DoubleArray(256) { i ->
        val c = i / 255.0
        if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}
