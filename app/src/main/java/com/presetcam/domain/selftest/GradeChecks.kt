package com.presetcam.domain.selftest

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * The verdict on a look, a preset's colour or an editor tool applied to a picture: it should
 * change the picture when it is meant to, and stay natural: no black or white result, no new
 * clipping, no banding on smooth gradients, no big brightness jump, and skin keeps its hue.
 */
object GradeChecks {
    /** True for a black and white look, whose colour checks don't apply. */
    fun isMono(look: com.presetcam.domain.Look): Boolean = look.group == com.presetcam.domain.LookGroup.BW

    const val MEAN_SHIFT_WARN: Double = 40.0
    const val CLIP_RISE_WARN: Double = 0.08
    const val CLIP_RISE_NOTE: Double = 0.03
    const val SKIN_DRIFT_WARN_DEG: Double = 12.0
    const val NO_CHANGE_RMSE: Double = 0.4
    const val DETAIL_LOST: Double = 0.25
    const val DETAIL_SOFT: Double = 0.6

    /**
     * [chart] says the picture is the test chart, whose ramp is checked for banding. [mono] is a
     * black and white result, whose skin hue is not checked.
     */
    fun judge(what: String, source: IntArray, out: IntArray, w: Int, h: Int, mustChange: Boolean, chart: Boolean, mono: Boolean = false): Judgement {
        val problems = mutableListOf<String>()
        val remarks = mutableListOf<String>()
        val metrics = linkedMapOf<String, Double>()
        var status = CaseStatus.PASS
        var severity: Severity? = null
        fun flag(s: CaseStatus, sev: Severity) {
            if (rank(s) > rank(status)) status = s
            if (severity == null || sev.ordinal < severity!!.ordinal) severity = sev
        }
        val a = PixelStats.summary(source, w, h)
        val b = PixelStats.summary(out, w, h)
        val rmse = PixelStats.rmse(source, out, w, h)
        metrics["change_rmse"] = rmse
        metrics["mean_luma_before"] = a.meanLuma
        metrics["mean_luma_after"] = b.meanLuma
        metrics["contrast_before"] = a.stdLuma
        metrics["contrast_after"] = b.stdLuma
        metrics["saturation_before"] = a.meanSat
        metrics["saturation_after"] = b.meanSat
        metrics["warmth_shift"] = b.warmth - a.warmth
        metrics["clip_high_before_pct"] = a.clipHigh * 100
        metrics["clip_high_after_pct"] = b.clipHigh * 100
        metrics["clip_low_before_pct"] = a.clipLow * 100
        metrics["clip_low_after_pct"] = b.clipLow * 100
        if (mustChange && rmse < NO_CHANGE_RMSE) {
            problems += "No visible change (%.2f)".format(Locale.US, rmse)
            flag(CaseStatus.FAIL, Severity.P1)
        }
        if (b.meanLuma < 4 || b.meanLuma > 251) {
            problems += "The result is almost all ${if (b.meanLuma < 4) "black" else "white"}"
            flag(CaseStatus.FAIL, Severity.P0)
        }
        val shift = b.meanLuma - a.meanLuma
        if (abs(shift) > MEAN_SHIFT_WARN) {
            problems += "Brightness jumps by %.0f levels".format(Locale.US, shift)
            flag(CaseStatus.WARN, Severity.P2)
        }
        // On the chart, the bright patch is a fine checker just under white: it is judged by how much of
        // its detail survives, and the clipping count leaves it out.
        val outside = if (chart) BooleanArray(w * h) { i -> !TestChart.Region.HIGHLIGHTS.rect(w, h, 0f).contains(i % w, i / w) } else null
        val a2 = if (outside != null) PixelStats.summary(source, w, h, mask = outside) else a
        val b2 = if (outside != null) PixelStats.summary(out, w, h, mask = outside) else b
        val highRise = b2.clipHigh - a2.clipHigh
        val lowRise = b2.clipLow - a2.clipLow
        if (highRise > CLIP_RISE_WARN) {
            problems += "%.1f%% more of the picture is blown to white".format(Locale.US, highRise * 100)
            flag(CaseStatus.WARN, Severity.P2)
        } else if (highRise > CLIP_RISE_NOTE) {
            remarks += "%.1f%% more of the picture reaches full brightness in one colour channel".format(Locale.US, highRise * 100)
        }
        if (lowRise > CLIP_RISE_WARN) {
            problems += "%.1f%% more of the picture is crushed to black".format(Locale.US, lowRise * 100)
            flag(CaseStatus.WARN, Severity.P2)
        }
        if (chart) {
            val hi = TestChart.Region.HIGHLIGHTS.rect(w, h)
            val sh = TestChart.Region.SHADOWS.rect(w, h)
            val hiBefore = PixelStats.summary(source, w, h, hi).stdLuma
            val hiAfter = PixelStats.summary(out, w, h, hi).stdLuma
            val shBefore = PixelStats.summary(source, w, h, sh).stdLuma
            val shAfter = PixelStats.summary(out, w, h, sh).stdLuma
            val hiKept = if (hiBefore > 0) hiAfter / hiBefore else 1.0
            val shKept = if (shBefore > 0) shAfter / shBefore else 1.0
            metrics["highlight_detail_kept_pct"] = hiKept * 100
            metrics["shadow_detail_kept_pct"] = shKept * 100
            if (hiKept < DETAIL_LOST) {
                problems += "Highlight detail drops to %.0f%%".format(Locale.US, hiKept * 100)
                flag(CaseStatus.WARN, Severity.P2)
            } else if (hiKept < DETAIL_SOFT) {
                remarks += "Highlights are compressed (%.0f%% of their detail kept)".format(Locale.US, hiKept * 100)
            }
            if (shKept < DETAIL_LOST) {
                problems += "Shadow detail drops to %.0f%%".format(Locale.US, shKept * 100)
                flag(CaseStatus.WARN, Severity.P2)
            } else if (shKept < DETAIL_SOFT) {
                remarks += "Shadows are compressed (%.0f%% of their detail kept)".format(Locale.US, shKept * 100)
            }
        }
        if (chart) {
            val ramp = TestChart.Region.RAMP.rect(w, h)
            val before = PixelStats.rampStep(source, w, h, ramp)
            val after = PixelStats.rampStep(out, w, h, ramp)
            metrics["ramp_step_before"] = before
            metrics["ramp_step_after"] = after
            if (after > max(SliderChecks.BANDING_STEP, before * 3)) {
                problems += "Banding on the smooth ramp: steps of %.1f levels".format(Locale.US, after)
                flag(CaseStatus.WARN, Severity.P2)
            }
        }
        if (!mono) {
            val skin = PixelStats.skinMask(source)
            if (PixelStats.share(skin) > 0.005) {
                val h1 = PixelStats.meanHue(source, skin)
                val h2 = PixelStats.meanHue(out, skin)
                if (!h1.isNaN() && !h2.isNaN()) {
                    val drift = abs(PixelStats.hueDelta(h1, h2))
                    metrics["skin_hue_drift_deg"] = drift
                    if (drift > SKIN_DRIFT_WARN_DEG) {
                        problems += "Skin tones change hue by %.0f°".format(Locale.US, drift)
                        flag(CaseStatus.WARN, Severity.P2)
                    }
                }
            }
        } else {
            remarks += "Black and white result: skin hue not checked"
        }
        val actual = "$what: change %.1f, brightness %.0f to %.0f, contrast %.0f to %.0f, saturation %.2f to %.2f".format(
            Locale.US, rmse, a.meanLuma, b.meanLuma, a.stdLuma, b.stdLuma, a.meanSat, b.meanSat,
        )
        return Judgement(status, severity, actual, problems, remarks, metrics)
    }

    /** The worst of several judgements, with their problems and measurements merged under [names]. */
    fun merge(what: String, parts: List<Pair<String, Judgement>>): Judgement {
        var status = CaseStatus.PASS
        var severity: Severity? = null
        val problems = mutableListOf<String>()
        val remarks = mutableListOf<String>()
        val metrics = linkedMapOf<String, Double>()
        parts.forEach { (name, j) ->
            if (rank(j.status) > rank(status)) status = j.status
            j.severity?.let { if (severity == null || it.ordinal < severity!!.ordinal) severity = it }
            j.problems.forEach { problems += "$name: $it" }
            j.remarks.distinct().forEach { if (it !in remarks) remarks += it }
            j.metrics.forEach { (k, v) -> metrics["${name}_$k"] = v }
        }
        val bad = parts.count { it.second.status == CaseStatus.FAIL || it.second.status == CaseStatus.WARN }
        val actual = "$what: ${parts.size - bad} of ${parts.size} pictures fine" + (parts.firstOrNull()?.let { " (${it.first}: ${it.second.actual.substringAfter(": ")})" } ?: "")
        return Judgement(status, severity, actual, problems, remarks, metrics)
    }

    private fun rank(s: CaseStatus): Int = when (s) {
        CaseStatus.PASS, CaseStatus.SKIP -> 0
        CaseStatus.WARN -> 1
        CaseStatus.FAIL -> 2
        CaseStatus.ERROR -> 3
    }
}
