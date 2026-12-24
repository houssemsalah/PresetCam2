package com.presetcam.domain.selftest

import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.edit.EditTool
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** What a slider should do to the test chart as it goes from its low end to its high end. */
enum class Effect(val label: String) {
    BRIGHTER("brighter overall"),
    BRIGHTER_TONE("brighter in its tones"),
    MORE_CONTRAST("more contrast"),
    WARMER("warmer (more red than blue)"),
    MORE_MAGENTA("more magenta, less green"),
    MORE_SATURATED("stronger colours"),
    LESS_SATURATED("colour goes away (black and white)"),
    SHARPER("more fine detail"),
    LESS_NOISE("less noise in the noisy patch"),
    LESS_COLOUR_NOISE("less colour noise in the noisy patch"),
    MORE_GRAIN("more grain on the flat grey patch"),
    LIGHTER_CORNERS("lighter corners"),
    BAND_SATURATION("stronger colour in its band"),
    BAND_LUMINANCE("brighter in its colour band"),
    BAND_HUE("hue of its band moves"),
    CHANGES("a visible change"),
    OPTIONAL("a change where the chart has something for it to work on"),
}

/**
 * What is expected of one slider: the effect, the tones or colour band it works on, whether a
 * wrong direction is a failure ([strict]) or only worth a look, and the other sliders that must
 * be set for it to do anything (a vignette's midpoint needs a vignette).
 */
data class Expectation(
    val effect: Effect,
    val strict: Boolean = true,
    val tones: ClosedFloatingPointRange<Double>? = null,
    val band: Int? = null,
    val context: Map<DevelopParam, Float> = emptyMap(),
) {
    val mustChange: Boolean get() = effect != Effect.OPTIONAL
}

/** The low, half and high values a slider is tried at. */
data class SliderValues(val low: Float, val mid: Float, val high: Float)

/** The verdict on one slider or tool. */
data class Judgement(
    val status: CaseStatus,
    val severity: Severity?,
    val actual: String,
    val problems: List<String>,
    val remarks: List<String>,
    val metrics: Map<String, Double>,
)

object SliderChecks {
    private val TONE_HIGH = 170.0..256.0
    private val TONE_MID = 85.0..170.0
    private val TONE_LOW = 0.0..85.0

    fun expectation(p: DevelopParam): Expectation {
        val name = p.name
        bandOf(name, "MIX_")?.let { (band, part) ->
            return when (part) {
                "HUE" -> Expectation(Effect.BAND_HUE, band = band)
                "SAT" -> Expectation(Effect.BAND_SATURATION, band = band)
                else -> Expectation(Effect.BAND_LUMINANCE, band = band)
            }
        }
        if (name.startsWith("BW_")) {
            val band = TestChart.BANDS.indexOfFirst { it.first == name.removePrefix("BW_") }
            if (band >= 0) return Expectation(Effect.BAND_LUMINANCE, band = band, context = mapOf(DevelopParam.BW to 1f))
        }
        return when (p) {
            DevelopParam.EXPOSURE -> Expectation(Effect.BRIGHTER)
            DevelopParam.CONTRAST -> Expectation(Effect.MORE_CONTRAST)
            DevelopParam.HIGHLIGHTS -> Expectation(Effect.BRIGHTER_TONE, tones = TONE_HIGH)
            DevelopParam.SHADOWS -> Expectation(Effect.BRIGHTER_TONE, tones = TONE_LOW)
            DevelopParam.WHITES -> Expectation(Effect.BRIGHTER_TONE, tones = 200.0..256.0)
            DevelopParam.BLACKS -> Expectation(Effect.BRIGHTER_TONE, tones = 0.0..50.0)
            DevelopParam.CURVE_HIGHLIGHTS -> Expectation(Effect.BRIGHTER_TONE, tones = 190.0..256.0)
            DevelopParam.CURVE_LIGHTS -> Expectation(Effect.BRIGHTER_TONE, tones = 128.0..190.0)
            DevelopParam.CURVE_DARKS -> Expectation(Effect.BRIGHTER_TONE, tones = 64.0..128.0)
            DevelopParam.CURVE_SHADOWS -> Expectation(Effect.BRIGHTER_TONE, tones = 0.0..64.0)
            DevelopParam.CURVE_SPLIT_SHADOWS, DevelopParam.CURVE_SPLIT_MIDTONES, DevelopParam.CURVE_SPLIT_HIGHLIGHTS ->
                Expectation(Effect.CHANGES, strict = false, context = CURVE_CONTEXT)
            DevelopParam.TEMPERATURE -> Expectation(Effect.WARMER)
            DevelopParam.TINT -> Expectation(Effect.MORE_MAGENTA)
            DevelopParam.PROFILE_AMOUNT -> Expectation(Effect.OPTIONAL, strict = false)
            DevelopParam.VIBRANCE, DevelopParam.SATURATION -> Expectation(Effect.MORE_SATURATED)
            DevelopParam.GRADE_SHADOW_HUE -> Expectation(Effect.CHANGES, strict = false, context = mapOf(DevelopParam.GRADE_SHADOW_SAT to 60f))
            DevelopParam.GRADE_MID_HUE -> Expectation(Effect.CHANGES, strict = false, context = mapOf(DevelopParam.GRADE_MID_SAT to 60f))
            DevelopParam.GRADE_HIGH_HUE -> Expectation(Effect.CHANGES, strict = false, context = mapOf(DevelopParam.GRADE_HIGH_SAT to 60f))
            DevelopParam.GRADE_GLOBAL_HUE -> Expectation(Effect.CHANGES, strict = false, context = mapOf(DevelopParam.GRADE_GLOBAL_SAT to 60f))
            DevelopParam.GRADE_SHADOW_SAT -> Expectation(Effect.CHANGES, context = mapOf(DevelopParam.GRADE_SHADOW_HUE to 220f))
            DevelopParam.GRADE_MID_SAT -> Expectation(Effect.CHANGES, context = mapOf(DevelopParam.GRADE_MID_HUE to 40f))
            DevelopParam.GRADE_HIGH_SAT -> Expectation(Effect.CHANGES, context = mapOf(DevelopParam.GRADE_HIGH_HUE to 50f))
            DevelopParam.GRADE_GLOBAL_SAT -> Expectation(Effect.CHANGES, context = mapOf(DevelopParam.GRADE_GLOBAL_HUE to 30f))
            DevelopParam.GRADE_SHADOW_LUM -> Expectation(Effect.BRIGHTER_TONE, strict = false, tones = TONE_LOW)
            DevelopParam.GRADE_MID_LUM -> Expectation(Effect.BRIGHTER_TONE, strict = false, tones = TONE_MID)
            DevelopParam.GRADE_HIGH_LUM -> Expectation(Effect.BRIGHTER_TONE, strict = false, tones = TONE_HIGH)
            DevelopParam.GRADE_GLOBAL_LUM -> Expectation(Effect.BRIGHTER, strict = false)
            DevelopParam.GRADE_BLENDING, DevelopParam.GRADE_BALANCE -> Expectation(Effect.CHANGES, strict = false, context = GRADING_CONTEXT)
            DevelopParam.BW -> Expectation(Effect.LESS_SATURATED)
            DevelopParam.TEXTURE -> Expectation(Effect.SHARPER)
            DevelopParam.CLARITY -> Expectation(Effect.SHARPER, strict = false)
            DevelopParam.DEHAZE -> Expectation(Effect.MORE_CONTRAST)
            DevelopParam.VIGNETTE -> Expectation(Effect.LIGHTER_CORNERS, strict = false)
            DevelopParam.GRAIN -> Expectation(Effect.MORE_GRAIN)
            DevelopParam.SHARPENING -> Expectation(Effect.SHARPER)
            DevelopParam.NOISE_REDUCTION -> Expectation(Effect.LESS_NOISE)
            DevelopParam.COLOR_NOISE -> Expectation(Effect.LESS_COLOUR_NOISE)
            DevelopParam.COLOR_NOISE_DETAIL -> Expectation(Effect.OPTIONAL, strict = false, context = mapOf(DevelopParam.COLOR_NOISE to 60f))
            else -> {
                val parent = p.parent
                if (parent != null) {
                    Expectation(Effect.CHANGES, strict = false, context = mapOf(parent to parentStrength(parent)))
                } else {
                    Expectation(Effect.CHANGES, strict = false)
                }
            }
        }
    }

    /** What an Adjust tool of the editor's tool tabs should do. Null for portrait, reshape and AI tools. */
    fun expectation(tool: EditTool): Expectation? = when (tool) {
        EditTool.EXPOSURE, EditTool.BRIGHTNESS -> Expectation(Effect.BRIGHTER)
        EditTool.CONTRAST, EditTool.DEHAZE -> Expectation(Effect.MORE_CONTRAST)
        EditTool.HIGHLIGHTS -> Expectation(Effect.BRIGHTER_TONE, tones = TONE_HIGH)
        EditTool.SHADOWS -> Expectation(Effect.BRIGHTER_TONE, tones = TONE_LOW)
        EditTool.WHITES -> Expectation(Effect.BRIGHTER_TONE, tones = 200.0..256.0)
        EditTool.BLACKS -> Expectation(Effect.BRIGHTER_TONE, tones = 0.0..50.0)
        EditTool.WARMTH -> Expectation(Effect.WARMER)
        EditTool.TINT -> Expectation(Effect.MORE_MAGENTA, strict = false)
        EditTool.VIBRANCE, EditTool.SATURATION -> Expectation(Effect.MORE_SATURATED)
        EditTool.TEXTURE, EditTool.SHARPEN -> Expectation(Effect.SHARPER)
        EditTool.CLARITY -> Expectation(Effect.SHARPER, strict = false)
        EditTool.NOISE_REDUCTION -> Expectation(Effect.LESS_NOISE)
        EditTool.COLOR_NOISE -> Expectation(Effect.LESS_COLOUR_NOISE)
        EditTool.VIGNETTE -> Expectation(Effect.LIGHTER_CORNERS, strict = false)
        EditTool.GRAIN -> Expectation(Effect.MORE_GRAIN)
        EditTool.DEFRINGE, EditTool.HALATION, EditTool.MOIRE -> Expectation(Effect.OPTIONAL, strict = false)
        else -> null
    }

    fun values(p: DevelopParam): SliderValues {
        if (p.unit == "°") return SliderValues(60f, 150f, 240f)
        val low = if (p.min < p.default) p.min else p.default
        val high = p.max
        return SliderValues(low, p.default + (high - p.default) / 2f, high)
    }

    fun values(tool: EditTool): SliderValues = SliderValues(tool.minIntensity.toFloat(), 50f, 100f)

    /** The chart measurement [e] is judged on. */
    fun measure(e: Expectation, source: IntArray, out: IntArray, w: Int, h: Int): Double = when (e.effect) {
        Effect.BRIGHTER -> PixelStats.summary(out, w, h).meanLuma
        Effect.BRIGHTER_TONE -> {
            val tones = e.tones ?: 0.0..256.0
            PixelStats.summary(out, w, h, mask = PixelStats.toneMask(source, tones.start, tones.endInclusive)).meanLuma
        }
        Effect.MORE_CONTRAST -> PixelStats.summary(out, w, h).stdLuma
        Effect.WARMER -> PixelStats.summary(out, w, h).warmth
        Effect.MORE_MAGENTA -> PixelStats.summary(out, w, h).magenta
        Effect.MORE_SATURATED -> PixelStats.summary(out, w, h).meanSat
        Effect.LESS_SATURATED -> -PixelStats.summary(out, w, h).meanSat
        Effect.SHARPER -> (
            PixelStats.sharpness(out, w, h, TestChart.Region.TEXTURE.rect(w, h)) +
                PixelStats.sharpness(out, w, h, TestChart.Region.LINES.rect(w, h))
            ) / 2.0
        Effect.LESS_NOISE -> -PixelStats.noise(out, w, h, TestChart.Region.NOISE.rect(w, h))
        Effect.LESS_COLOUR_NOISE -> -PixelStats.colourNoise(out, w, h, TestChart.Region.NOISE.rect(w, h))
        Effect.MORE_GRAIN -> PixelStats.noise(out, w, h, TestChart.midGrey(w, h))
        Effect.LIGHTER_CORNERS -> cornerLuma(out, w, h)
        Effect.BAND_SATURATION -> PixelStats.summary(out, w, h, TestChart.bandPatch(e.band ?: 0, w, h)).meanSat
        Effect.BAND_LUMINANCE -> PixelStats.summary(out, w, h, TestChart.bandPatch(e.band ?: 0, w, h)).meanLuma
        Effect.BAND_HUE -> {
            val rect = TestChart.bandPatch(e.band ?: 0, w, h)
            val mask = BooleanArray(out.size) { i -> rect.contains(i % w, i / w) }
            val hue = PixelStats.meanHue(out, mask)
            if (hue.isNaN()) 0.0 else PixelStats.hueDelta(TestChart.BANDS[e.band ?: 0].second, hue)
        }
        Effect.CHANGES, Effect.OPTIONAL -> PixelStats.rmse(out, source, w, h)
    }

    /** The smallest change of [measure] a person would see. */
    fun threshold(effect: Effect): Double = when (effect) {
        Effect.BRIGHTER, Effect.BRIGHTER_TONE, Effect.LIGHTER_CORNERS, Effect.BAND_LUMINANCE, Effect.WARMER -> 2.5
        Effect.MORE_CONTRAST, Effect.MORE_MAGENTA -> 1.5
        Effect.MORE_SATURATED, Effect.BAND_SATURATION -> 0.02
        Effect.LESS_SATURATED -> 0.05
        Effect.SHARPER -> 0.4
        Effect.LESS_NOISE, Effect.LESS_COLOUR_NOISE -> 0.3
        Effect.MORE_GRAIN -> 0.5
        Effect.BAND_HUE -> 2.0
        Effect.CHANGES, Effect.OPTIONAL -> 0.6
    }

    /**
     * Judges one slider from the chart [source] and its renders at the low, half and high values.
     * [what] names the slider in the words the verdict uses.
     */
    fun judge(what: String, e: Expectation, source: IntArray, low: IntArray, mid: IntArray, high: IntArray, w: Int, h: Int): Judgement {
        val problems = mutableListOf<String>()
        val remarks = mutableListOf<String>()
        val metrics = linkedMapOf<String, Double>()
        val mLow = measure(e, source, low, w, h)
        val mMid = measure(e, source, mid, w, h)
        val mHigh = measure(e, source, high, w, h)
        val changeLow = PixelStats.rmse(low, source, w, h)
        val changeHigh = PixelStats.rmse(high, source, w, h)
        metrics["measure_low"] = mLow
        metrics["measure_mid"] = mMid
        metrics["measure_high"] = mHigh
        metrics["rmse_low_vs_source"] = changeLow
        metrics["rmse_high_vs_source"] = changeHigh
        val srcSummary = PixelStats.summary(source, w, h)
        val midSummary = PixelStats.summary(mid, w, h)
        val highSummary = PixelStats.summary(high, w, h)
        metrics["mean_luma_source"] = srcSummary.meanLuma
        metrics["mean_luma_mid"] = midSummary.meanLuma
        metrics["clip_high_mid_pct"] = midSummary.clipHigh * 100
        metrics["clip_low_mid_pct"] = midSummary.clipLow * 100
        val ramp = TestChart.Region.RAMP.rect(w, h)
        val rampSource = PixelStats.rampStep(source, w, h, ramp)
        val rampMid = PixelStats.rampStep(mid, w, h, ramp)
        metrics["ramp_step_source"] = rampSource
        metrics["ramp_step_mid"] = rampMid

        var status = CaseStatus.PASS
        var severity: Severity? = null
        fun raise(s: CaseStatus, sev: Severity) {
            if (rank(s) > rank(status)) status = s
            if (severity == null || sev.ordinal < severity!!.ordinal) severity = sev
        }

        val delta = mHigh - mLow
        val t = threshold(e.effect)
        val nothing = max(changeLow, changeHigh) < NO_CHANGE_RMSE
        val actual: String
        when {
            nothing && e.mustChange -> {
                actual = "$what left the chart unchanged at every value (largest change %.2f)".format(Locale.US, max(changeLow, changeHigh))
                problems += "No visible effect: expected ${e.effect.label}"
                raise(if (e.strict) CaseStatus.FAIL else CaseStatus.WARN, Severity.P1)
            }
            nothing -> {
                actual = "$what made no change on the chart, which has nothing for it to work on"
                remarks += "Expected only where there is something to fix; the chart has none"
            }
            e.effect == Effect.CHANGES || e.effect == Effect.OPTIONAL || e.effect == Effect.BAND_HUE -> {
                val size = if (e.effect == Effect.BAND_HUE) abs(delta) else max(changeLow, changeHigh)
                actual = "$what changed the chart (change %.2f)".format(Locale.US, size)
                if (size < t) {
                    problems += "Change is small (%.2f, below %.2f)".format(Locale.US, size, t)
                    raise(CaseStatus.WARN, Severity.P3)
                }
            }
            delta <= -t -> {
                actual = "$what went the wrong way: %.2f at the low end, %.2f at the high end".format(Locale.US, mLow, mHigh)
                problems += "Expected ${e.effect.label} as the value goes up, measured the opposite"
                raise(if (e.strict) CaseStatus.FAIL else CaseStatus.WARN, if (e.strict) Severity.P1 else Severity.P2)
            }
            delta < t -> {
                actual = "$what changed little in the expected way: %.2f to %.2f".format(Locale.US, mLow, mHigh)
                problems += "Effect is weak: ${e.effect.label} moved %.2f (wanted at least %.2f)".format(Locale.US, delta, t)
                raise(CaseStatus.WARN, Severity.P2)
            }
            else -> {
                actual = "$what works: ${e.effect.label}, %.2f at the low end to %.2f at the high end".format(Locale.US, mLow, mHigh)
                if (e.effect !in NOT_MONOTONIC && (mMid < minOf(mLow, mHigh) - t || mMid > maxOf(mLow, mHigh) + t)) {
                    problems += "Half strength (%.2f) is outside the low and high values: the slider is not smooth".format(Locale.US, mMid)
                    raise(CaseStatus.WARN, Severity.P2)
                }
            }
        }
        if (midSummary.meanLuma < 3.0 || midSummary.meanLuma > 252.0) {
            problems += "At half strength the picture is almost all ${if (midSummary.meanLuma < 3.0) "black" else "white"}"
            raise(CaseStatus.FAIL, Severity.P0)
        }
        if (midSummary.clipHigh - srcSummary.clipHigh > CLIP_JUMP && e.effect != Effect.BRIGHTER && e.effect != Effect.BRIGHTER_TONE) {
            problems += "Clips %.0f%% more highlights at half strength".format(Locale.US, (midSummary.clipHigh - srcSummary.clipHigh) * 100)
            raise(CaseStatus.WARN, Severity.P2)
        }
        if (rampMid > max(BANDING_STEP, rampSource * 3) && e.effect != Effect.MORE_GRAIN && e.effect != Effect.SHARPER && e.effect != Effect.MORE_CONTRAST) {
            problems += "Banding on the smooth ramp at half strength: steps of %.1f levels (the chart has %.1f)".format(Locale.US, rampMid, rampSource)
            raise(CaseStatus.WARN, Severity.P2)
        }
        val colourSlider = e.effect in COLOUR_EFFECTS || e.band != null
        if (!colourSlider) {
            val skin = PixelStats.skinMask(source)
            if (PixelStats.share(skin) > 0.005) {
                val before = PixelStats.meanHue(source, skin)
                val after = PixelStats.meanHue(mid, skin)
                if (!before.isNaN() && !after.isNaN()) {
                    val drift = abs(PixelStats.hueDelta(before, after))
                    metrics["skin_hue_drift_mid_deg"] = drift
                    if (drift > SKIN_DRIFT_DEG) {
                        problems += "Skin tones change hue by %.0f° at half strength".format(Locale.US, drift)
                        raise(CaseStatus.WARN, Severity.P2)
                    }
                }
            }
        }
        if (highSummary.clipHigh > 0.5) remarks += "At the high end %.0f%% of the picture is clipped white".format(Locale.US, highSummary.clipHigh * 100)
        return Judgement(status, severity, actual, problems, remarks, metrics)
    }

    private fun rank(s: CaseStatus): Int = when (s) {
        CaseStatus.PASS -> 0
        CaseStatus.SKIP -> 0
        CaseStatus.WARN -> 1
        CaseStatus.FAIL -> 2
        CaseStatus.ERROR -> 3
    }

    private fun cornerLuma(px: IntArray, w: Int, h: Int): Double {
        val cw = (w * 0.12).toInt().coerceAtLeast(1)
        val ch = (h * 0.12).toInt().coerceAtLeast(1)
        val boxes = listOf(PixelRect(0, 0, cw, ch), PixelRect(w - cw, 0, w, ch), PixelRect(0, h - ch, cw, h), PixelRect(w - cw, h - ch, w, h))
        return boxes.map { PixelStats.summary(px, w, h, it).meanLuma }.average()
    }

    private fun bandOf(name: String, prefix: String): Pair<Int, String>? {
        if (!name.startsWith(prefix)) return null
        val rest = name.removePrefix(prefix)
        val part = rest.substringAfterLast('_')
        val band = TestChart.BANDS.indexOfFirst { it.first == rest.substringBeforeLast('_') }
        return if (band >= 0) band to part else null
    }

    private fun parentStrength(parent: DevelopParam): Float = when (parent) {
        DevelopParam.VIGNETTE -> -60f
        DevelopParam.BW -> 1f
        else -> parent.default + (parent.max - parent.default) * 0.6f
    }

    private val CURVE_CONTEXT = mapOf(
        DevelopParam.CURVE_HIGHLIGHTS to 50f,
        DevelopParam.CURVE_LIGHTS to 30f,
        DevelopParam.CURVE_DARKS to -30f,
        DevelopParam.CURVE_SHADOWS to -50f,
    )

    private val GRADING_CONTEXT = mapOf(
        DevelopParam.GRADE_SHADOW_HUE to 220f,
        DevelopParam.GRADE_SHADOW_SAT to 50f,
        DevelopParam.GRADE_HIGH_HUE to 40f,
        DevelopParam.GRADE_HIGH_SAT to 50f,
    )

    private val COLOUR_EFFECTS = setOf(
        Effect.WARMER, Effect.MORE_MAGENTA, Effect.MORE_SATURATED, Effect.LESS_SATURATED,
        Effect.BAND_HUE, Effect.BAND_LUMINANCE, Effect.BAND_SATURATION, Effect.CHANGES, Effect.OPTIONAL,
    )

    /** Measures that can level off or turn back at the top of the range (clipping, noise floors). */
    private val NOT_MONOTONIC = setOf(Effect.SHARPER, Effect.LESS_NOISE, Effect.LESS_COLOUR_NOISE, Effect.MORE_CONTRAST, Effect.MORE_GRAIN)

    const val NO_CHANGE_RMSE: Double = 0.25
    const val CLIP_JUMP: Double = 0.08
    const val BANDING_STEP: Double = 6.0
    const val SKIN_DRIFT_DEG: Double = 10.0
}
