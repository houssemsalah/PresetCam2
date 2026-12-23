package com.presetcam.domain.raw

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Brightness balance for RAW develop, after the tone curve. The camera's exposure plus the base
 * curve put the photo's middle anywhere from 1.3 to 4 stops below white; phones pull it part of the
 * way toward middle grey, so a dim scene is brighter and a bright one calmer, without making every
 * photo the same. Measured on 9 HDR+ bursts, moving the middle [SHARE] of the way to
 * [TARGET_STOPS] matched the phone within 0.3 stops on 7 of them.
 *
 * The change is a curve on linear luminance that keeps black at black and white at white
 * (y·g / (1 + (g − 1)·y)), so highlights never clip from it; colour is scaled with luminance so hue
 * stays. Night scenes, whose middle is very low, are left dark on purpose.
 */
internal object RawExposure {
    /** Middle grey, in stops below white (2^-2.6 ≈ 16.5%). */
    const val TARGET_STOPS: Float = -2.6f

    /** How far toward [TARGET_STOPS] the middle moves; 0 = off. */
    const val SHARE: Float = 0.5f

    /** The most the middle is moved either way, in stops. */
    private const val MAX_STOPS = 0.8f

    /** Below this middle it is a night photo and stays as it is. */
    private const val NIGHT_STOPS = -4.6f

    /** Changes smaller than this are not worth the 8-bit round trip. */
    private const val MIN_STOPS = 0.05f

    private const val SAMPLE = 7

    /** The stops the middle should move for [argb], or 0. */
    fun planStops(argb: IntArray, share: Float = SHARE): Float {
        if (share <= 0f || argb.isEmpty()) return 0f
        val hist = IntArray(256)
        var i = 0
        while (i < argb.size) {
            hist[luma8(argb[i])]++
            i += SAMPLE
        }
        val half = hist.sum() / 2
        var acc = 0
        var med = 0
        while (med < 255) {
            acc += hist[med]
            if (acc >= half) break
            med++
        }
        val middle = log2(max(1e-4, LINEAR[med].toDouble())).toFloat()
        if (middle < NIGHT_STOPS) return 0f
        val stops = ((TARGET_STOPS - middle) * share).coerceIn(-MAX_STOPS, MAX_STOPS)
        return if (abs(stops) < MIN_STOPS) 0f else stops
    }

    /** Applies the balance in place; returns the stops it moved the middle by. */
    fun apply(argb: IntArray, share: Float = SHARE): Float {
        val stops = planStops(argb, share)
        if (stops == 0f) return 0f
        val m = middleLinear(argb)
        val k = 2.0.pow(stops.toDouble())
        // Slope g at black so the middle m lands on m·2^stops while 1 stays 1.
        val g = (k * (1 - m) / (1 - m * k)).toFloat()
        val enc = FloatArray(ENC_SIZE)
        for (j in enc.indices) enc[j] = encode(j / (ENC_SIZE - 1f))
        for (p in argb.indices) {
            val c = argb[p]
            val r = LINEAR[(c shr 16) and 0xFF]
            val gg = LINEAR[(c shr 8) and 0xFF]
            val b = LINEAR[c and 0xFF]
            val y = 0.2126f * r + 0.7152f * gg + 0.0722f * b
            if (y <= 0f) continue
            val y2 = y * g / (1f + (g - 1f) * y)
            var s = y2 / y
            // Never push a channel past white: scale down so the brightest channel lands at 1.
            val top = max(r, max(gg, b)) * s
            if (top > 1f) s /= top
            argb[p] = (c and 0xFF000000.toInt()) or
                (pack(enc, r * s) shl 16) or (pack(enc, gg * s) shl 8) or pack(enc, b * s)
        }
        return stops
    }

    private fun middleLinear(argb: IntArray): Double {
        val hist = IntArray(256)
        var i = 0
        while (i < argb.size) {
            hist[luma8(argb[i])]++
            i += SAMPLE
        }
        val half = hist.sum() / 2
        var acc = 0
        for (v in 0 until 256) {
            acc += hist[v]
            if (acc >= half) return LINEAR[v].toDouble().coerceIn(1e-4, 0.99)
        }
        return 0.18
    }

    private fun pack(enc: FloatArray, v: Float): Int =
        (enc[(min(1f, max(0f, v)) * (ENC_SIZE - 1) + 0.5f).toInt()] + 0.5f).toInt().coerceIn(0, 255)

    /** 8-bit sRGB luma of a pixel, from linear components, re-encoded. */
    private fun luma8(c: Int): Int {
        val y = 0.2126f * LINEAR[(c shr 16) and 0xFF] + 0.7152f * LINEAR[(c shr 8) and 0xFF] + 0.0722f * LINEAR[c and 0xFF]
        return (encode(y) + 0.5f).toInt().coerceIn(0, 255)
    }

    private const val ENC_SIZE = 4096

    private val LINEAR = FloatArray(256) { v ->
        val c = v / 255.0
        (if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)).toFloat()
    }

    private fun encode(y: Float): Float {
        val c = y.coerceIn(0f, 1f).toDouble()
        return (255.0 * if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1 / 2.4) - 0.055).toFloat()
    }

    private fun log2(v: Double) = ln(v) / ln(2.0)
}
