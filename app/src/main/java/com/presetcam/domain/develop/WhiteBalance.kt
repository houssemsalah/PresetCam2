package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * White balance choices for a photo that the camera has already balanced (a JPEG or HEIF).
 * "As shot" keeps the camera's balance, "Auto" works out the scene's light from the photo,
 * and the named presets move the balance from the camera's the way that light would: Cloudy
 * and Shade warm it, Tungsten and Fluorescent cool it. A JPEG has no record of the real light,
 * so these are moves from the camera's choice, not absolute Kelvin values, and the panel says so.
 */
enum class WhiteBalancePreset(val label: String, val temp: Float, val tint: Float) {
    AS_SHOT("As shot", 0f, 0f),
    AUTO("Auto", 0f, 0f),
    DAYLIGHT("Daylight", 8f, 0f),
    CLOUDY("Cloudy", 30f, 2f),
    SHADE("Shade", 48f, 4f),
    TUNGSTEN("Tungsten", -80f, 0f),
    FLUORESCENT("Fluorescent", -45f, 22f),
    FLASH("Flash", 14f, 0f),
    ;

    companion object {
        /** The preset whose values the settings hold, or null when the sliders were set by hand. */
        fun matching(settings: DevelopSettings, auto: Pair<Float, Float>?): WhiteBalancePreset? {
            val t = settings[DevelopParam.TEMPERATURE]
            val n = settings[DevelopParam.TINT]
            if (t == 0f && n == 0f) return AS_SHOT
            if (auto != null && abs(t - auto.first) < 0.5f && abs(n - auto.second) < 0.5f) return AUTO
            return entries.firstOrNull { it != AS_SHOT && it != AUTO && abs(t - it.temp) < 0.5f && abs(n - it.tint) < 0.5f }
        }
    }
}

/** The Temp and Tint slider values that make a colour neutral, and whether the range ran out. */
data class Neutral(val temp: Float, val tint: Float, val outOfRange: Boolean)

/**
 * The maths behind the eyedropper and Auto white balance: finds the Temp and Tint that turn a
 * colour grey, by Newton steps on the develop engine's own white balance matrix, so what the
 * sliders show is exactly what the engine applies.
 */
object WhiteBalance {
    /** A colour this close to grey (OKLab chroma) counts as neutral. */
    private const val DONE = 2e-4f
    private const val OUT_OF_RANGE = 0.012f

    /**
     * The Temp and Tint (slider units, -100..100) that render [linear] (a linear sRGB colour,
     * before white balance) as grey. When the colour is too far from grey for the sliders'
     * range, the nearest the range allows comes back with [Neutral.outOfRange] set.
     */
    fun neutralise(linear: FloatArray): Neutral {
        val y = ColorMath.luminance(linear[0], linear[1], linear[2])
        require(y > 0f) { "Pick a colour that isn't black" }
        val c = FloatArray(3) { max(linear[it], 1e-6f) / y }
        var t = 0f
        var n = 0f
        val ab = FloatArray(2)
        val probe = FloatArray(2)
        val step = 1e-3f
        repeat(24) {
            chroma(c, t, n, ab)
            if (ab[0] * ab[0] + ab[1] * ab[1] < DONE * DONE) return@repeat
            // Jacobian of (a, b) in (temp, tint) by finite differences.
            chroma(c, t + step, n, probe)
            val j00 = (probe[0] - ab[0]) / step
            val j10 = (probe[1] - ab[1]) / step
            chroma(c, t, n + step, probe)
            val j01 = (probe[0] - ab[0]) / step
            val j11 = (probe[1] - ab[1]) / step
            val det = j00 * j11 - j01 * j10
            if (abs(det) < 1e-9f) return@repeat
            val dt = (j11 * ab[0] - j01 * ab[1]) / det
            val dn = (-j10 * ab[0] + j00 * ab[1]) / det
            // Damped, so a far-off colour doesn't overshoot past the range.
            val len = sqrt(dt * dt + dn * dn)
            val scale = if (len > 0.5f) 0.5f / len else 1f
            t = (t - dt * scale).coerceIn(-1f, 1f)
            n = (n - dn * scale).coerceIn(-1f, 1f)
        }
        chroma(c, t, n, ab)
        val left = sqrt(ab[0] * ab[0] + ab[1] * ab[1])
        return Neutral(round(t * 100f), round(n * 100f), left > OUT_OF_RANGE)
    }

    /** The OKLab a, b of [c] after the engine's white balance at [temp], [tint] (both -1..1). */
    fun chroma(c: FloatArray, temp: Float, tint: Float, out: FloatArray) {
        val m = DevelopUniforms.whiteBalance(temp, tint)
        val rgb = c.copyOf()
        ColorMath.applyMatrix(m, rgb)
        val lab = FloatArray(3)
        ColorMath.linearToOklab(max(rgb[0], 0f), max(rgb[1], 0f), max(rgb[2], 0f), lab)
        out[0] = lab[1]
        out[1] = lab[2]
    }

    /** Average linear colour of the [radius]-pixel square around ([x], [y]) in sRGB [pixels]. */
    fun sample(pixels: IntArray, width: Int, height: Int, x: Int, y: Int, radius: Int): FloatArray {
        val sum = FloatArray(3)
        var count = 0
        for (yy in (y - radius).coerceAtLeast(0)..(y + radius).coerceAtMost(height - 1)) {
            for (xx in (x - radius).coerceAtLeast(0)..(x + radius).coerceAtMost(width - 1)) {
                val p = pixels[yy * width + xx]
                sum[0] += ColorMath.srgbToLinearExact(((p shr 16) and 0xFF) / 255f)
                sum[1] += ColorMath.srgbToLinearExact(((p shr 8) and 0xFF) / 255f)
                sum[2] += ColorMath.srgbToLinearExact((p and 0xFF) / 255f)
                count++
            }
        }
        if (count > 0) for (i in 0..2) sum[i] /= count
        return sum
    }

    private fun round(v: Float): Float = kotlin.math.round(v)
}
