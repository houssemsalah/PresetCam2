package com.presetcam.domain.selftest

import java.util.Locale

/**
 * IQ3 (image reviewer, 1.23.24 baseline): the 25 MP option saved an enlargement with no real detail.
 * Until multi-frame super-resolution passes the chart bar on a lens
 * ([com.presetcam.domain.stack.SuperResGate]), every photo is saved at its lens's own size. The
 * self-test holds every photo it takes to that, on the phone itself.
 */
object SizeChecks {
    private const val MEGA = 1_000_000.0

    /** More pixels than the lens's own largest photo by this share is an enlargement. */
    const val ENLARGED: Double = 1.05

    /**
     * [j] with the saved size against the lens's own: [lensW] x [lensH] is the largest photo the
     * lens that served the shot gives (0 = unknown, nothing checked). [proven]: the capture was
     * allowed to super-resolve on this lens (its chart test passed).
     */
    fun judge(j: Judgement, savedW: Int, savedH: Int, lensW: Int, lensH: Int, proven: Boolean, failSeverity: Severity = Severity.P1): Judgement {
        if (savedW <= 0 || savedH <= 0 || lensW <= 0 || lensH <= 0) return j
        val saved = savedW.toDouble() * savedH
        val lens = lensW.toDouble() * lensH
        val ratio = saved / lens
        val metrics = j.metrics + mapOf("lens_megapixels" to lens / MEGA, "saved_to_lens_pixels" to ratio)
        if (ratio <= ENLARGED) return j.copy(metrics = metrics)
        val sizes = "%.1f MP from a %.1f MP lens".format(Locale.US, saved / MEGA, lens / MEGA)
        if (proven) return j.copy(metrics = metrics, remarks = j.remarks + "Super-resolved: $sizes (this lens passed the chart test)")
        return j.copy(
            status = CaseStatus.FAIL,
            severity = j.severity?.takeIf { it.ordinal < failSeverity.ordinal } ?: failSeverity,
            problems = j.problems + "Saved $sizes: an enlargement, super-resolution has not passed the chart test on this lens",
            metrics = metrics,
        )
    }
}
