package com.presetcam.domain.selftest

import com.presetcam.domain.LensMap
import java.util.Locale

/**
 * Which sensor took a photo, as the camera's read-back found it (IQ2), and how long the photo
 * waited for focus (IQ6). The saved file's own EXIF focal length names the sensor: the live
 * active-lens id is no witness, because a locked session reports the locked id itself.
 */
data class LensCheck(
    /** The lens the plan wanted ([com.presetcam.domain.ExposurePlan.opticalLens]); null when unknown. */
    val plannedLens: String?,
    val plannedZoom: Float? = null,
    /** The lens the saved file's focal length names; null when none matched. */
    val savedLens: String? = null,
    val savedZoom: Float? = null,
    /** EXIF FocalLength of the saved photo, real millimetres. */
    val focalMm: Float? = null,
    /** The focus enhancer released the lock: the subject was nearer than the planned lens focuses. */
    val closeUp: Boolean = false,
    /** How long the photo waited for focus before the shutter; null when it did not wait. */
    val focusWaitMs: Long? = null,
    /** The focus gate's own line ("Focus gate: lens settled after 312 ms (afState=2 ...)"). */
    val focusGate: String? = null,
)

/** The self-test's lens checks that only the phone can run (IQ2, IQ6). */
object LensChecks {
    /** The first photo after a lens switch must keep this share of a settled photo's sharpness (IQ6). */
    const val MIN_FIRST_SHOT_SHARPNESS: Double = 0.8

    /** How long the IQ6 case waits on the new lens before its settled reference photo. */
    const val SETTLED_WAIT_MS: Long = 2_000L

    private fun lensName(zoom: Float?, id: String?): String = zoom?.let { "the ${LensMap.label(it)}x lens" } ?: "lens ${id ?: "?"}"

    /**
     * [j] with the lens check added: a photo from another sensor than the planned one fails (IQ2: a
     * 3x photo saved from a crop of the 1x lens), unless it was the close-up hand-over, which is
     * the camera's own fallback and is only noted.
     */
    fun judge(j: Judgement, check: LensCheck?, failSeverity: Severity = Severity.P1): Judgement {
        if (check == null) return j
        val problems = j.problems.toMutableList()
        val remarks = j.remarks.toMutableList()
        val metrics = j.metrics.toMutableMap()
        var status = j.status
        var severity = j.severity
        check.focalMm?.let { metrics["focal_length_mm"] = it.toDouble() }
        check.focusWaitMs?.let { metrics["focus_wait_ms"] = it.toDouble() }
        check.focusGate?.let { remarks += it }
        val planned = check.plannedLens
        val saved = check.savedLens
        when {
            check.focalMm == null -> remarks += "The saved photo gives no focal length, so the lens that took it could not be named"
            saved == null -> remarks += "No lens has the saved photo's focal length (%.1f mm)".format(Locale.US, check.focalMm)
            planned == null -> remarks += "Taken with ${lensName(check.savedZoom, saved)} (%.1f mm)".format(Locale.US, check.focalMm)
            planned == saved -> {
                metrics["lens_as_planned"] = 1.0
                remarks += "Taken with ${lensName(check.savedZoom, saved)} as planned (%.1f mm)".format(Locale.US, check.focalMm)
            }
            check.closeUp -> {
                metrics["lens_as_planned"] = 0.0
                remarks += "Close-up: ${lensName(check.savedZoom, saved)} took it in place of ${lensName(check.plannedZoom, planned)}, as the camera must when the subject is nearer than that lens focuses"
            }
            else -> {
                metrics["lens_as_planned"] = 0.0
                val crop = check.savedZoom != null && check.plannedZoom != null && check.savedZoom < check.plannedZoom
                problems += "Taken with ${lensName(check.savedZoom, saved)}${if (crop) " (a crop)" else ""} instead of ${lensName(check.plannedZoom, planned)} " +
                    "(file focal length %.1f mm)".format(Locale.US, check.focalMm)
                status = CaseStatus.FAIL
                if (severity == null || failSeverity.ordinal < severity.ordinal) severity = failSeverity
            }
        }
        return j.copy(status = status, severity = severity, problems = problems, remarks = remarks, metrics = metrics)
    }

    /**
     * IQ6: the first photo right after switching to a lens against one taken [SETTLED_WAIT_MS]
     * later on the same lens. On 1.23.24 the 0.6x shutter came 564 ms after the lens's first frame,
     * mid-scan, and the whole frame was soft; the focus gate must hold the shutter until the lens
     * settles, so the first photo is as sharp as the settled one.
     */
    fun focusAfterSwitch(what: String, first: Double?, settled: Double?, firstCheck: LensCheck?, failSeverity: Severity = Severity.P1): Judgement {
        val metrics = linkedMapOf<String, Double>()
        val remarks = listOfNotNull(firstCheck?.focusGate)
        firstCheck?.focusWaitMs?.let { metrics["first_focus_wait_ms"] = it.toDouble() }
        if (first == null || settled == null || settled <= 0.0) {
            return Judgement(CaseStatus.FAIL, failSeverity, "$what: no pair of photos to compare", listOf("A photo was not saved"), remarks, metrics)
        }
        val ratio = first / settled
        metrics["first_sharpness"] = first
        metrics["settled_sharpness"] = settled
        metrics["first_to_settled"] = ratio
        val actual = "$what: first photo sharpness %.2f, settled %.2f (%.0f%%)".format(Locale.US, first, settled, ratio * 100) +
            (firstCheck?.focusWaitMs?.let { ", waited $it ms for focus" } ?: "")
        return if (ratio < MIN_FIRST_SHOT_SHARPNESS) {
            Judgement(
                CaseStatus.FAIL, failSeverity, actual,
                listOf("The first photo after the lens switch is soft: %.0f%% of the settled photo's sharpness (needs %.0f%%)".format(Locale.US, ratio * 100, MIN_FIRST_SHOT_SHARPNESS * 100)),
                remarks, metrics,
            )
        } else {
            Judgement(CaseStatus.PASS, null, actual, emptyList(), remarks, metrics)
        }
    }
}
