package com.presetcam.domain.selftest

import java.util.Locale

/** What a camera case measured on its photo, for [Verdicts.photo]. */
data class PhotoFacts(
    val saved: Boolean,
    val error: String? = null,
    /** True when the camera never answered: no photo and no error. */
    val silent: Boolean = false,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val summary: PixelSummary? = null,
    /** Sharpness on the 1024 px copy. */
    val sharpness: Double? = null,
    val shutterToSavedMs: Long? = null,
    /** The longest a save may take in this mode before it is worth a look. */
    val budgetMs: Long = 1500,
    val expectedZoom: Float? = null,
    val actualZoom: Float? = null,
    /**
     * The preset fixes an exposure for a bright subject (the moon, daylight), so a dark room
     * comes out nearly black by design: say so instead of failing it.
     */
    val brightSubjectExposure: String? = null,
)

/** The verdicts that are pure rules on measured facts, unit tested on the computer. */
object Verdicts {
    /** Below this luma spread (of 255) a dark photo holds nothing at all: a black frame. */
    const val BLACK_FRAME_STD: Double = 3.0

    fun photo(what: String, f: PhotoFacts, failSeverity: Severity): Judgement {
        val problems = mutableListOf<String>()
        val remarks = mutableListOf<String>()
        val metrics = linkedMapOf<String, Double>()
        var status = CaseStatus.PASS
        var severity: Severity? = null
        fun flag(s: CaseStatus, sev: Severity) {
            if (rank(s) > rank(status)) status = s
            if (severity == null || sev.ordinal < severity!!.ordinal) severity = sev
        }
        if (!f.saved) {
            val why = when {
                f.silent -> "the camera gave no answer"
                !f.error.isNullOrBlank() -> f.error
                else -> "no photo was saved"
            }
            problems += "No photo: $why"
            if (f.silent) metrics["silent"] = 1.0
            flag(CaseStatus.FAIL, failSeverity)
            return Judgement(status, severity, "$what: no photo, $why", problems, remarks, metrics)
        }
        val mp = f.widthPx.toDouble() * f.heightPx / 1_000_000.0
        metrics["width_px"] = f.widthPx.toDouble()
        metrics["height_px"] = f.heightPx.toDouble()
        metrics["megapixels"] = mp
        f.summary?.let { s ->
            metrics["mean_luma"] = s.meanLuma
            metrics["contrast_std"] = s.stdLuma
            metrics["saturation"] = s.meanSat
            metrics["clip_high_pct"] = s.clipHigh * 100
            metrics["clip_low_pct"] = s.clipLow * 100
            when {
                // IQ5: Moon now takes a normal photo when nothing bright is in view (MoonGate), so a
                // flat black frame means the check failed. A bright subject on black (the moon on
                // the night sky) still has contrast and stays dark by design.
                s.meanLuma < 6 && f.brightSubjectExposure != null && s.stdLuma < BLACK_FRAME_STD -> {
                    problems += "Saved black: nothing bright was in view, so ${f.brightSubjectExposure} should have given way to a normal exposure"
                    flag(CaseStatus.WARN, Severity.P1)
                }
                s.meanLuma < 6 && f.brightSubjectExposure != null ->
                    remarks += "Dark around a bright subject, as ${f.brightSubjectExposure} intends"
                s.meanLuma < 6 -> { problems += "The photo is almost black"; flag(CaseStatus.FAIL, failSeverity) }
                s.meanLuma > 250 -> { problems += "The photo is almost white"; flag(CaseStatus.FAIL, failSeverity) }
                s.meanLuma < 30 -> { remarks += "The photo is dark; fine if the phone faced a dark scene" }
            }
            if (s.clipHigh > 0.20) {
                problems += "%.0f%% of the photo is blown to white".format(Locale.US, s.clipHigh * 100)
                flag(CaseStatus.WARN, Severity.P2)
            }
            if (s.stdLuma < 4 && s.meanLuma in 6.0..250.0) remarks += "Very flat photo: the phone may have faced a plain surface"
        }
        f.sharpness?.let {
            metrics["sharpness"] = it
            if (it < 0.8) remarks += "Little fine detail (%.2f): blurred, out of focus, or a plain scene".format(Locale.US, it)
        }
        if (mp in 0.01..1.0) {
            problems += "The photo is only %.1f MP".format(Locale.US, mp)
            flag(CaseStatus.WARN, Severity.P2)
        }
        f.shutterToSavedMs?.let { ms ->
            metrics["shutter_to_saved_ms"] = ms.toDouble()
            when {
                // Over the mode's time limit is a fail (Dec 25: 4 to 9 s saves only warned, so they stayed).
                ms > f.budgetMs * 2 -> { problems += "Took $ms ms to save, over twice the ${f.budgetMs} ms limit"; flag(CaseStatus.FAIL, Severity.P1) }
                ms > f.budgetMs -> { problems += "Took $ms ms to save, over the ${f.budgetMs} ms limit"; flag(CaseStatus.FAIL, Severity.P2) }
            }
        }
        if (f.expectedZoom != null && f.actualZoom != null && f.actualZoom + 0.05f < f.expectedZoom) {
            remarks += "Asked for ${FullTestPlan.zoomLabel(f.expectedZoom)}, the camera went to ${FullTestPlan.zoomLabel(f.actualZoom)} (its limit)"
        }
        val time = f.shutterToSavedMs?.let { ", saved in $it ms" } ?: ""
        val actual = "$what: %.1f MP photo%s".format(Locale.US, mp, time) +
            (f.summary?.let { ", brightness %.0f, %.1f%% clipped".format(Locale.US, it.meanLuma, it.clipHigh * 100) } ?: "")
        return Judgement(status, severity, actual, problems, remarks, metrics)
    }

    /** Export: [psnr] of the decoded copy, [encodeMs] and [lossless]. */
    fun export(name: String, bytes: Long, encodeMs: Long, decodeMs: Long, psnr: Double, lossless: Boolean, quality: Int): Judgement {
        val problems = mutableListOf<String>()
        val metrics = linkedMapOf(
            "bytes" to bytes.toDouble(),
            "megabytes" to bytes / 1_048_576.0,
            "encode_ms" to encodeMs.toDouble(),
            "decode_ms" to decodeMs.toDouble(),
            "psnr_db" to psnr,
        )
        var status = CaseStatus.PASS
        var severity: Severity? = null
        val need = when {
            lossless -> 60.0
            quality >= 95 -> 38.0
            quality >= 90 -> 36.0
            else -> 32.0
        }
        if (bytes <= 0) {
            problems += "Nothing was written"
            status = CaseStatus.FAIL
            severity = Severity.P1
        } else {
            if (psnr < need) {
                problems += "Decoded copy differs from the original: %.1f dB (want %.0f dB or more)".format(Locale.US, psnr, need)
                status = if (psnr < need - 8) CaseStatus.FAIL else CaseStatus.WARN
                severity = Severity.P2
            }
            if (encodeMs > 1500) {
                problems += "Saving took $encodeMs ms (aim under 1500 ms)"
                if (status == CaseStatus.PASS) status = CaseStatus.WARN
                if (severity == null) severity = Severity.P2
            }
        }
        val actual = "%s: %.1f MB in %d ms, decoded in %d ms, %.1f dB".format(Locale.US, name, bytes / 1_048_576.0, encodeMs, decodeMs, psnr)
        return Judgement(status, severity, actual, problems, emptyList(), metrics)
    }

    /** A time against a target and a hard limit. */
    fun timing(what: String, ms: Double, target: Double, limit: Double, sev: Severity): Judgement {
        val metrics = linkedMapOf("ms" to ms, "target_ms" to target, "limit_ms" to limit)
        return when {
            ms.isNaN() || ms < 0 -> Judgement(CaseStatus.SKIP, null, "$what could not be measured in this run", emptyList(), listOf("Run the cases it needs first"), metrics)
            ms > limit -> Judgement(CaseStatus.FAIL, sev, "$what: %.0f ms".format(Locale.US, ms), listOf("%.0f ms is over the %.0f ms limit".format(Locale.US, ms, limit)), emptyList(), metrics)
            ms > target -> Judgement(CaseStatus.WARN, Severity.P2, "$what: %.0f ms".format(Locale.US, ms), listOf("%.0f ms; aim under %.0f ms".format(Locale.US, ms, target)), emptyList(), metrics)
            else -> Judgement(CaseStatus.PASS, null, "$what: %.0f ms (target %.0f ms)".format(Locale.US, ms, target), emptyList(), emptyList(), metrics)
        }
    }

    /** The usability rules, judged on the results the run already has. */
    fun usability(rule: FullTestPlan.Rule, results: Map<String, CaseResult>): Judgement {
        fun metric(id: String, key: String): Double? = results[id]?.metrics?.get(key)
        fun timing(id: String, key: String): Long? = results[id]?.timingsMs?.get(key)
        return when (rule) {
            FullTestPlan.Rule.SHUTTER_REACH -> {
                val x = metric("UX-CAM-TAP", "shutter_x_share")
                val y = metric("UX-CAM-TAP", "shutter_y_share")
                if (x == null || y == null) {
                    skipped("The shutter was not found on the camera screen", "Run the camera screen checks first")
                } else {
                    val ok = y >= 0.66 && x in 0.2..0.8
                    val m = mapOf("shutter_x_share" to x, "shutter_y_share" to y)
                    val actual = "Shutter centre at %.0f%% across and %.0f%% down".format(Locale.US, x * 100, y * 100)
                    if (ok) Judgement(CaseStatus.PASS, null, actual, emptyList(), emptyList(), m)
                    else Judgement(CaseStatus.WARN, rule.severity, actual, listOf("The shutter is outside the easy thumb zone"), emptyList(), m)
                }
            }
            FullTestPlan.Rule.ONE_TAP_ENTRY -> {
                val r = results["UX-CAM-TAP"] ?: return skipped("The camera screen was not read", "Run the camera screen checks first")
                val entries = r.metrics.filterKeys { it.startsWith("entry_") }
                if (entries.isEmpty()) return skipped("The camera screen was not read", "Run the camera screen checks first")
                val missing = entries.filterValues { it < 0.5 }.keys.map { it.removePrefix("entry_").replace('_', ' ') }
                val actual = "${entries.size - missing.size} of ${entries.size} main actions are on the camera screen"
                if (missing.isEmpty()) Judgement(CaseStatus.PASS, null, actual, emptyList(), emptyList(), entries)
                else Judgement(CaseStatus.WARN, rule.severity, actual, missing.map { "Not found on the camera screen: $it" }, emptyList(), entries)
            }
            FullTestPlan.Rule.SHUTTER_TO_SAVED -> {
                val times = listOfNotNull(timing("CAM-ZOOM-02", "shutter_to_saved"), timing("CAM-MODE-02", "shutter_to_saved"))
                timing("Shutter to saved, Photo 1x", times.averageOrNaN(), 1500.0, 3000.0, rule.severity)
            }
            FullTestPlan.Rule.MODE_SWITCH_TIME -> timing("Average mode switch", metric("CAM-SWITCH-01", "average_ms") ?: Double.NaN, 1200.0, 2500.0, rule.severity)
            FullTestPlan.Rule.ZOOM_RESPONSE -> {
                val times = results.values.filter { it.id.startsWith("CAM-ZOOM-") }.mapNotNull { it.timingsMs["zoom_apply"] }
                timing("Slowest zoom step", times.maxOrNull()?.toDouble() ?: Double.NaN, 400.0, 1000.0, rule.severity)
            }
            FullTestPlan.Rule.EDITOR_OPEN -> timing("Editor open", metric("UX-EDI-OPEN", "open_ms") ?: Double.NaN, 1500.0, 3000.0, rule.severity)
            FullTestPlan.Rule.SLIDER_LATENCY -> timing("Average slider render", metric("ENG-05", "average_ms") ?: Double.NaN, 120.0, 400.0, rule.severity)
            FullTestPlan.Rule.CAPTURE_FEEDBACK -> {
                val cam = results.values.filter { it.id.startsWith("CAM-") || it.id.startsWith("PRE-SHOT-") }.filter { it.status != CaseStatus.SKIP }
                if (cam.isEmpty()) return skipped("No capture cases ran", "Run the camera cases first")
                val silent = cam.filter { (it.metrics["silent"] ?: 0.0) > 0.5 }
                val actual = "${cam.size - silent.size} of ${cam.size} captures ended with a saved file or a clear error"
                if (silent.isEmpty()) Judgement(CaseStatus.PASS, null, actual, emptyList(), emptyList(), mapOf("silent" to 0.0))
                else Judgement(CaseStatus.FAIL, rule.severity, actual, silent.take(8).map { "${it.id} got no answer from the camera" }, emptyList(), mapOf("silent" to silent.size.toDouble()))
            }
            FullTestPlan.Rule.STEPS_TO_EDIT -> {
                val thumb = metric("UX-CAM-TAP", "entry_gallery")
                val edit = metric("UX-GAL-TAP", "edit_button")
                if (thumb == null || edit == null) {
                    skipped("The camera and gallery screens were not both read", "Run the screen checks first")
                } else {
                    val taps = (if (thumb > 0.5) 1 else 2) + (if (edit > 0.5) 1 else 2)
                    val actual = "$taps taps from the camera to the editor"
                    if (taps <= 2) Judgement(CaseStatus.PASS, null, actual, emptyList(), emptyList(), mapOf("taps" to taps.toDouble()))
                    else Judgement(CaseStatus.WARN, rule.severity, actual, listOf("Takes $taps taps; 2 is the aim"), emptyList(), mapOf("taps" to taps.toDouble()))
                }
            }
            FullTestPlan.Rule.CONSISTENT_STYLE -> {
                val ux = results.values.filter { it.id.startsWith("UX-") && (it.id.endsWith("-TAP") || it.id.endsWith("-NAME") || it.id.endsWith("-OVERLAP")) }
                if (ux.isEmpty()) return skipped("No screen checks ran", "Run the screen checks first")
                val bad = ux.filter { it.status == CaseStatus.FAIL || it.status == CaseStatus.WARN }
                val actual = "${ux.size - bad.size} of ${ux.size} screen checks on tap targets, names and overlaps passed"
                if (bad.isEmpty()) Judgement(CaseStatus.PASS, null, actual, emptyList(), emptyList(), emptyMap())
                else Judgement(CaseStatus.WARN, rule.severity, actual, bad.map { "${it.id}: ${it.actual}" }, emptyList(), mapOf("checks_with_problems" to bad.size.toDouble()))
            }
        }
    }

    private fun skipped(actual: String, remark: String) = Judgement(CaseStatus.SKIP, null, actual, emptyList(), listOf(remark), emptyMap())

    private fun List<Long>.averageOrNaN(): Double = if (isEmpty()) Double.NaN else average()

    private fun rank(s: CaseStatus): Int = when (s) {
        CaseStatus.PASS, CaseStatus.SKIP -> 0
        CaseStatus.WARN -> 1
        CaseStatus.FAIL -> 2
        CaseStatus.ERROR -> 3
    }
}
