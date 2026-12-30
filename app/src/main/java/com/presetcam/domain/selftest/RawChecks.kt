package com.presetcam.domain.selftest

import com.presetcam.domain.look.LookColor
import java.util.Locale
import kotlin.math.sqrt

/**
 * What the camera found when it checked a DNG it had just saved against the lens that took it
 * (ledger IQ1, `DngLensFix`). Layouts are 2x2 Bayer names such as "GBRG".
 */
data class DngCheck(
    /** The lens streaming at the shutter press; null when the camera did not say. */
    val lensId: String?,
    /** The layout the file claimed as CameraX wrote it; null when the header could not be read. */
    val claimed: String? = null,
    /** The lens's own layout; null when the lens lists none or is unknown. */
    val lens: String? = null,
    /** Tags rewritten to the lens's own values; empty when the file already described the lens. */
    val changed: List<String> = emptyList(),
    /** The file read back after the writes needs no further change. Null when there was nothing to check. */
    val verified: Boolean? = null,
    /** The full-resolution CFA image's size; 0 when unknown. */
    val rawWidthPx: Int = 0,
    val rawHeightPx: Int = 0,
    val error: String? = null,
) {
    /** One line for the report. */
    fun summary(): String = buildString {
        append("DNG from lens ${lensId ?: "unknown"}: ")
        when {
            error != null -> append("not checked ($error)")
            claimed == null -> append("header not read")
            changed.isEmpty() -> append("$claimed, already the lens's own description")
            else -> {
                append(if (claimed != lens) "layout $claimed -> $lens, " else "layout $claimed, ")
                append("lens's own ${changed.joinToString()}")
                append(if (verified == true) ", checked after writing" else ", NOT confirmed after writing")
            }
        }
        if (rawWidthPx > 0) append(", ${rawWidthPx}x$rawHeightPx")
    }
}

/**
 * The self-test's RAW checks that only the phone can run: every DNG must describe the sensor that
 * took it (IQ1), a RAW+JPEG photo's JPEG must keep the DNG's resolution (IQ4), and a RAW photo's
 * colours must agree with a JPEG of the same scene from the same lens, not with its red and blue
 * exchanged (IQ1, CAM-RAWZ-02 at 5x: a yellow bottle saved light blue).
 */
object RawChecks {
    private const val MEGA = 1_000_000.0
    private const val MAX_LINES = 4

    /** A RAW+JPEG photo's JPEG must hold at least this share of the DNG's pixels. */
    const val MIN_JPEG_TO_RAW: Double = 0.9

    /** Cells of the comparison grid, across and down (4:3; a portrait photo is turned to match). */
    private const val GRID_W = 16
    private const val GRID_H = 12

    /** A cell is used only when its mean is above this (linear) and below clipping. */
    private const val DARK = 0.01
    private const val CLIPPED = 0.92

    /** At least this many usable cells, and this much colour spread in the reference, to judge. */
    const val MIN_CELLS: Int = 24
    const val MIN_SPREAD: Double = 0.015

    /** Swapped when the exchanged reading fits under this share of the straight one... */
    const val SWAP_RATIO: Double = 0.6

    /** ...and the straight reading is off by more than this (chromaticity units). */
    const val SWAP_FLOOR: Double = 0.02

    /** Over this, the colours differ from the JPEG enough to look at (not a fail on its own). */
    const val DIFFERS: Double = 0.03

    /** [j] with the DNG checks of [checks] and the JPEG-against-DNG size added. */
    fun judge(j: Judgement, checks: List<DngCheck>, format: String?, jpegW: Int, jpegH: Int, failSeverity: Severity = Severity.P1): Judgement {
        if (checks.isEmpty()) return j
        val problems = j.problems.toMutableList()
        val remarks = j.remarks.toMutableList()
        val metrics = j.metrics.toMutableMap()
        var status = j.status
        var severity = j.severity
        fun flag(sev: Severity) {
            status = CaseStatus.FAIL
            if (severity == null || sev.ordinal < severity!!.ordinal) severity = sev
        }
        metrics["dng_files"] = checks.size.toDouble()
        metrics["dng_rewritten"] = checks.count { it.changed.isNotEmpty() }.toDouble()
        metrics["dng_layout_changed"] = checks.count { it.claimed != null && it.lens != null && it.claimed != it.lens }.toDouble()
        metrics["dng_not_confirmed"] = checks.count { it.verified == false || it.error != null }.toDouble()
        checks.map { it.summary() }.distinct().take(MAX_LINES).forEach { remarks += it }
        checks.filter { it.verified == false || it.error != null }.distinctBy { it.lensId }.forEach { c ->
            problems += "The DNG from lens ${c.lensId ?: "unknown"} still describes another sensor " +
                "(${c.claimed ?: "?"} against the lens's ${c.lens ?: "?"}): its RAW colours are wrong in every app"
            flag(failSeverity)
        }
        if (checks.any { it.lensId == null && it.error == null }) {
            problems += "The camera did not say which lens took a DNG, so its colour description could not be checked"
            if (status == CaseStatus.PASS) {
                status = CaseStatus.WARN
                severity = severity ?: Severity.P2
            }
        }
        val raw = checks.firstOrNull { it.rawWidthPx > 0 && it.rawHeightPx > 0 }
        if (raw != null && format == "RAW_JPEG" && jpegW > 0 && jpegH > 0) {
            val rawPx = raw.rawWidthPx.toDouble() * raw.rawHeightPx
            val ratio = jpegW.toDouble() * jpegH / rawPx
            metrics["raw_megapixels"] = rawPx / MEGA
            metrics["jpeg_to_raw_pixels"] = ratio
            if (ratio < MIN_JPEG_TO_RAW) {
                problems += "The JPEG is %.1f MP beside a %.1f MP DNG: it lost %.0f%% of the sensor's pixels".format(
                    Locale.US, jpegW.toDouble() * jpegH / MEGA, rawPx / MEGA, (1 - ratio) * 100,
                )
                flag(failSeverity)
            }
        }
        return j.copy(status = status, severity = severity, problems = problems, remarks = remarks, metrics = metrics)
    }

    /** How a RAW photo's colours compare with a JPEG of the same scene from the same lens. */
    data class Agreement(
        /** Mean chromaticity error, each picture's own mean cast removed. */
        val straight: Double,
        /** The same with the RAW photo's red and blue exchanged. */
        val exchanged: Double,
        /** Mean colour spread of the JPEG's cells: how much colour there was to compare. */
        val spread: Double,
        val cells: Int,
    ) {
        val judged: Boolean get() = cells >= MIN_CELLS && spread >= MIN_SPREAD
        val swapped: Boolean get() = judged && straight > SWAP_FLOOR && exchanged < straight * SWAP_RATIO
    }

    /**
     * Compares [raw] with [jpeg], two photos of one scene from one lens seconds apart. Each is cut
     * into a 16 x 12 grid of linear-light cell means and read as chromaticity (r and b over r+g+b),
     * so tone curves, exposure and sharpening drop out; each picture's mean chromaticity is taken
     * off, so a white balance difference drops out too. What is left is where colours sit relative
     * to each other: with red and blue exchanged the RAW photo's pattern matches the JPEG's only
     * once they are exchanged back.
     */
    fun agreement(raw: Picture, jpeg: Picture): Agreement {
        val a = cells(raw)
        val b = cells(jpeg)
        val use = a.indices.filter { a[it] != null && b[it] != null }
        if (use.isEmpty()) return Agreement(Double.NaN, Double.NaN, 0.0, 0)
        fun mean(c: List<DoubleArray>, k: Int) = c.sumOf { it[k] } / c.size
        val ac = use.map { a[it]!! }
        val bc = use.map { b[it]!! }
        val ar = mean(ac, 0)
        val ab = mean(ac, 1)
        val br = mean(bc, 0)
        val bb = mean(bc, 1)
        var straight = 0.0
        var exchanged = 0.0
        var spread = 0.0
        for (i in use.indices) {
            val (rr, rb) = ac[i][0] - ar to ac[i][1] - ab
            val (jr, jb) = bc[i][0] - br to bc[i][1] - bb
            straight += sqrt((rr - jr) * (rr - jr) + (rb - jb) * (rb - jb))
            // Exchanging red and blue in the RAW photo swaps its two chromaticities.
            val (xr, xb) = (ac[i][1] - ab) to (ac[i][0] - ar)
            exchanged += sqrt((xr - jr) * (xr - jr) + (xb - jb) * (xb - jb))
            spread += sqrt(jr * jr + jb * jb)
        }
        val n = use.size.toDouble()
        return Agreement(straight / n, exchanged / n, spread / n, use.size)
    }

    /** Each grid cell's (r, b) chromaticity, null for a dark, clipped or empty cell. */
    private fun cells(p: Picture): Array<DoubleArray?> {
        val portrait = p.h > p.w
        val out = arrayOfNulls<DoubleArray>(GRID_W * GRID_H)
        val sums = Array(GRID_W * GRID_H) { DoubleArray(4) }
        for (y in 0 until p.h) {
            for (x in 0 until p.w) {
                // Grid in the picture's own landscape frame, so a portrait JPEG and a portrait RAW meet cell for cell.
                val u = if (portrait) y.toDouble() / p.h else x.toDouble() / p.w
                val v = if (portrait) 1.0 - (x + 1).toDouble() / p.w else y.toDouble() / p.h
                val cx = (u * GRID_W).toInt().coerceIn(0, GRID_W - 1)
                val cy = (v * GRID_H).toInt().coerceIn(0, GRID_H - 1)
                val c = p.px[y * p.w + x]
                val s = sums[cy * GRID_W + cx]
                s[0] += LookColor.srgbDecode(((c shr 16) and 0xFF) / 255.0)
                s[1] += LookColor.srgbDecode(((c shr 8) and 0xFF) / 255.0)
                s[2] += LookColor.srgbDecode((c and 0xFF) / 255.0)
                s[3] += 1.0
            }
        }
        for (i in sums.indices) {
            val s = sums[i]
            if (s[3] < 1.0) continue
            val r = s[0] / s[3]
            val g = s[1] / s[3]
            val b = s[2] / s[3]
            val hi = maxOf(r, g, b)
            if (hi > CLIPPED || r + g + b < DARK * 3) continue
            val sum = r + g + b
            out[i] = doubleArrayOf(r / sum, b / sum)
        }
        return out
    }

    /** Adds [agreement] of a RAW photo against its JPEG reference to [j]. */
    fun judgeAgreement(j: Judgement, agreement: Agreement, what: String, failSeverity: Severity = Severity.P1): Judgement {
        val metrics = j.metrics.toMutableMap()
        metrics["colour_vs_jpeg"] = agreement.straight
        metrics["colour_vs_jpeg_red_blue_exchanged"] = agreement.exchanged
        metrics["colour_vs_jpeg_spread"] = agreement.spread
        metrics["colour_vs_jpeg_cells"] = agreement.cells.toDouble()
        val line = "Colours against a JPEG of the same scene: %.3f, %.3f with red and blue exchanged (spread %.3f, %d cells)".format(
            Locale.US, agreement.straight, agreement.exchanged, agreement.spread, agreement.cells,
        )
        return when {
            !agreement.judged -> j.copy(metrics = metrics, remarks = j.remarks + "$line: too little colour in the scene to judge")
            agreement.swapped -> j.copy(
                status = CaseStatus.FAIL,
                severity = j.severity?.takeIf { it.ordinal < failSeverity.ordinal } ?: failSeverity,
                problems = j.problems + "$what has red and blue swapped against the JPEG of the same scene (%.3f straight, %.3f exchanged)".format(
                    Locale.US, agreement.straight, agreement.exchanged,
                ),
                remarks = j.remarks + line,
                metrics = metrics,
            )
            agreement.straight > DIFFERS -> j.copy(
                status = if (j.status == CaseStatus.PASS) CaseStatus.WARN else j.status,
                severity = j.severity ?: Severity.P2,
                problems = j.problems + "$what's colours differ from the JPEG of the same scene (%.3f, look at both)".format(Locale.US, agreement.straight),
                remarks = j.remarks + line,
                metrics = metrics,
            )
            else -> j.copy(metrics = metrics, remarks = j.remarks + line)
        }
    }
}
