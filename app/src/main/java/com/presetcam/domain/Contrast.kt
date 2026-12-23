package com.presetcam.domain

import kotlin.math.pow

/**
 * WCAG 2 contrast for viewfinder text, which sits over whatever the camera sees (R-040). A
 * translucent disc behind the text is composited over the worst case, a white sky, before the
 * ratio is taken.
 */
object Contrast {
    /** Ratio of two sRGB colours 0..1 (each channel), 1..21. */
    fun ratio(fg: FloatArray, bg: FloatArray): Double {
        val a = luminance(fg)
        val b = luminance(bg)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** [top] at [alpha] over [under], per sRGB channel (as the screen blends it). */
    fun over(top: FloatArray, alpha: Float, under: FloatArray): FloatArray =
        FloatArray(3) { top[it] * alpha + under[it] * (1f - alpha) }

    private fun luminance(c: FloatArray): Double {
        fun lin(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(c[0]) + 0.7152 * lin(c[1]) + 0.0722 * lin(c[2])
    }
}
