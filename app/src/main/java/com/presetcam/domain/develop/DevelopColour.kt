package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * The eight colours of the colour mixer and the black and white mixer, as in Lightroom. Each
 * sits at its colour's hue in OKLab ([hue], degrees), so a slider moves the colours people see
 * as red, orange, etc., and a colour between two of them is moved by both, with no hard border.
 */
enum class MixColour(val label: String, val hue: Float, val argb: Long) {
    RED("Red", 29.2f, 0xFFE5484D),
    ORANGE("Orange", 52.8f, 0xFFF08A3C),
    YELLOW("Yellow", 109.8f, 0xFFF2D13A),
    GREEN("Green", 142.5f, 0xFF4CB862),
    AQUA("Aqua", 194.8f, 0xFF3CC4CF),
    BLUE("Blue", 264.1f, 0xFF3B6FE0),
    PURPLE("Purple", 293.8f, 0xFF8A4FE0),
    MAGENTA("Magenta", 328.4f, 0xFFD94FC4),
    ;

    val hueParam: DevelopParam get() = DevelopParam.valueOf("MIX_${name}_HUE")
    val saturationParam: DevelopParam get() = DevelopParam.valueOf("MIX_${name}_SAT")
    val luminanceParam: DevelopParam get() = DevelopParam.valueOf("MIX_${name}_LUM")
    val monoParam: DevelopParam get() = DevelopParam.valueOf("BW_$name")
}

/** The tonal ranges of colour grading, each with a colour wheel and a luminance slider. */
enum class GradeZone(val label: String) {
    SHADOWS("Shadows"),
    MIDTONES("Midtones"),
    HIGHLIGHTS("Highlights"),
    GLOBAL("Global"),
    ;

    private val key: String get() = when (this) {
        SHADOWS -> "SHADOW"
        MIDTONES -> "MID"
        HIGHLIGHTS -> "HIGH"
        GLOBAL -> "GLOBAL"
    }
    val hueParam: DevelopParam get() = DevelopParam.valueOf("GRADE_${key}_HUE")
    val saturationParam: DevelopParam get() = DevelopParam.valueOf("GRADE_${key}_SAT")
    val luminanceParam: DevelopParam get() = DevelopParam.valueOf("GRADE_${key}_LUM")
}

/**
 * The colour step's maths, shared by [DevelopKernel] and copied line for line into the GPU
 * shader: which two mixer colours a hue sits between, and the soft approach to the edge of the
 * sRGB gamut used by saturation, the mixer and grading.
 */
object DevelopColour {
    /** Hue centres in order, from [MixColour]. */
    val CENTRES: FloatArray = FloatArray(8) { MixColour.entries[it].hue }

    /**
     * The two mixer colours either side of [hue] (degrees, any range) and how far it is from
     * the first to the second, eased so the weights join smoothly: writes the first index into
     * [band] 0, and returns the second colour's weight (the first's is 1 minus it). The second
     * index is always (first + 1) mod 8.
     */
    fun band(hue: Float, band: IntArray): Float {
        var h = hue % 360f
        if (h < 0f) h += 360f
        if (h < CENTRES[0]) h += 360f
        var i = 7
        for (k in 0 until 7) {
            if (h >= CENTRES[k] && h < CENTRES[k + 1]) i = k
        }
        val c0 = CENTRES[i]
        val c1 = if (i == 7) CENTRES[0] + 360f else CENTRES[i + 1]
        val t = ((h - c0) / (c1 - c0)).coerceIn(0f, 1f)
        band[0] = i
        return t * t * (3f - 2f * t)
    }

    /** [values] read at a hue between colour [i] and the next, with weight [s] on the next. */
    fun blend(values: FloatArray, i: Int, s: Float): Float = values[i] + (values[(i + 1) % 8] - values[i]) * s

    /**
     * Chroma [target] at lightness [l] and hue direction ([ha], [hb]), brought softly under the
     * largest chroma sRGB can show there. Up to the knee (the smaller of [base] and 75% of the
     * limit) nothing changes; beyond it chroma eases into the limit instead of clipping, so
     * strong settings keep the differences between colours.
     */
    fun fit(l: Float, ha: Float, hb: Float, target: Float, base: Float, tmp: FloatArray, room: Float = 1f): Float {
        var lo = 0f
        var hi = 0.5f
        repeat(DevelopKernel.GAMUT_STEPS + 2) {
            val mid = 0.5f * (lo + hi)
            ColorMath.oklabToLinear(l, ha * mid, hb * mid, tmp)
            if (inGamut(tmp)) lo = mid else hi = mid
        }
        // [room] below 1 keeps added colour short of the gamut edge; the colour a pixel already had stays.
        val cMax = max(min(base, lo), room * lo)
        val knee = min(DevelopKernel.GAMUT_KNEE * cMax, base)
        if (target > knee && cMax > knee + 1e-5f) {
            return knee + (cMax - knee) * tanh((target - knee) / (cMax - knee))
        }
        // At the very top or bottom of lightness there is no room for colour at all.
        return min(target, max(cMax, knee))
    }

    fun inGamut(c: FloatArray): Boolean = c[0] >= -1e-4f && c[0] <= 1.0001f && c[1] >= -1e-4f && c[1] <= 1.0001f && c[2] >= -1e-4f && c[2] <= 1.0001f

    /**
     * Colour grading on a linear colour [c], in place: each tonal range adds its colour (an
     * OKLab a/b offset) and its luminance, weighted by where the pixel's brightness falls.
     * Pure black and white stay neutral, and the result is brought softly into gamut. A tint
     * uses at most [GRADE_ROOM] of the colour room at its lightness, so a near-black or near-white
     * grey gets a gentle tint instead of being pushed to the gamut's edge (a channel crushed to 0
     * or 255: the Dec 25 review's "tints pure black and white").
     */
    fun grade(u: DevelopUniforms, c: FloatArray, lab: FloatArray, tmp: FloatArray) {
        val y = ColorMath.luminance(c[0], c[1], c[2])
        val p = max(y, 0f).pow(DevelopKernel.INV_GAMMA)
        val w = u.gradeWidth
        val sW = 1f - ColorMath.smoothstep(u.gradeLow - w, u.gradeLow + w, p)
        val hW = ColorMath.smoothstep(u.gradeHigh - w, u.gradeHigh + w, p)
        val mW = max(0f, 1f - sW - hW)
        val total = sW + mW + hW
        val gs = u.gradeShadows
        val gm = u.gradeMidtones
        val gh = u.gradeHighlights
        val gg = u.gradeGlobal
        val da = (sW * gs[0] + mW * gm[0] + hW * gh[0]) / total + gg[0]
        val db = (sW * gs[1] + mW * gm[1] + hW * gh[1]) / total + gg[1]
        val dl = (sW * gs[2] + mW * gm[2] + hW * gh[2]) / total + gg[2]
        ColorMath.linearToOklab(c[0], c[1], c[2], lab)
        val l0 = lab[0]
        val chroma0 = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        val fade = ColorMath.smoothstep(0f, 0.25f, l0) * (1f - 0.6f * ColorMath.smoothstep(0.85f, 1f, l0))
        val a = lab[1] + da * fade
        val b = lab[2] + db * fade
        val l = (l0 + dl * 4f * l0 * (1f - l0)).coerceIn(0f, 1f)
        val chroma = sqrt(a * a + b * b)
        if (chroma > 1e-5f) {
            val ha = a / chroma
            val hb = b / chroma
            val target = fit(l, ha, hb, chroma, min(chroma, chroma0), tmp, GRADE_ROOM)
            ColorMath.oklabToLinear(l, ha * target, hb * target, c)
        } else {
            ColorMath.oklabToLinear(l, 0f, 0f, c)
        }
        for (i in 0..2) c[i] = c[i].coerceIn(0f, 1f)
    }

    /** The share of the colour room at a lightness a grade tint may use. */
    const val GRADE_ROOM: Float = 0.5f
}
