package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln

/**
 * What the plan promised for a photo (spec B-11), taken at the shutter press so the photo can be
 * audited later against what the camera really ran.
 */
data class PlannedCapture(
    val presetId: String,
    val presetName: String,
    /** Physical lens the plan locks; null when the camera picks. */
    val lensId: String?,
    /** Manual sensor values when exposure is manual; null for auto exposure. */
    val manual: ManualExposure?,
    val multiFrame: MultiFrame,
    val zoom: Float,
    val look: String,
) {
    companion object {
        fun of(plan: ExposurePlan): PlannedCapture = PlannedCapture(
            presetId = plan.preset.id,
            presetName = plan.preset.name,
            lensId = plan.lens?.id,
            manual = plan.manual,
            multiFrame = plan.multiFrame,
            zoom = plan.preset.zoomRatio,
            look = plan.preset.look.name,
        )
    }
}

/** What the camera reported at the shutter press: the lens in use and the sensor values. */
data class ActualCapture(val lensId: String?, val iso: Int?, val shutterNanos: Long?)

object CaptureReadback {
    /** Exposure differences smaller than this (in stops) are rounding, not a change. */
    const val EXPOSURE_TOLERANCE_STOPS: Double = 1.0 / 6.0

    /** Plain-language differences between [planned] and [actual]; empty when they agree. */
    fun differences(planned: PlannedCapture, actual: ActualCapture): List<String> = buildList {
        if (planned.lensId != null && actual.lensId != null && planned.lensId != actual.lensId) {
            add("Lens ${actual.lensId} was in use instead of the planned lens ${planned.lensId}")
        }
        val manual = planned.manual
        if (manual != null) {
            actual.iso?.let { iso ->
                if (stops(iso.toDouble(), manual.iso.toDouble()) > EXPOSURE_TOLERANCE_STOPS) add("ISO $iso instead of ${manual.iso}")
            }
            actual.shutterNanos?.let { ns ->
                if (stops(ns.toDouble(), manual.shutterNanos.toDouble()) > EXPOSURE_TOLERANCE_STOPS) {
                    add("Shutter ${PresetCaveats.shutterLabel(ns)} instead of ${PresetCaveats.shutterLabel(manual.shutterNanos)}")
                }
            }
        }
    }

    private fun stops(a: Double, b: Double): Double = if (a <= 0.0 || b <= 0.0) 0.0 else abs(ln(a / b) / ln(2.0))

    const val NS: String = "https://github.com/houssemsalah/PresetCam2/ns/capture/1.0/"

    /** XMP packet with the plan, the reported values and the differences. */
    fun xmp(planned: PlannedCapture, actual: ActualCapture, differences: List<String>): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        fun attr(name: String, value: Any?) = if (value == null) "" else " pcc:$name=\"${esc(value.toString())}\""
        return buildString {
            append("<?xpacket begin=\"\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>")
            append("<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">")
            append("<rdf:Description rdf:about=\"\" xmlns:pcc=\"").append(NS).append('"')
            append(attr("PresetId", planned.presetId))
            append(attr("PresetName", planned.presetName))
            append(attr("PlannedLens", planned.lensId))
            append(attr("PlannedIso", planned.manual?.iso))
            append(attr("PlannedShutterNs", planned.manual?.shutterNanos))
            append(attr("MultiFrame", planned.multiFrame.name))
            append(attr("Zoom", String.format(Locale.US, "%.2f", planned.zoom)))
            append(attr("Look", planned.look))
            append(attr("ActualLens", actual.lensId))
            append(attr("ActualIso", actual.iso))
            append(attr("ActualShutterNs", actual.shutterNanos))
            append(attr("Differences", differences.joinToString("; ").ifEmpty { "none" }))
            append("/></rdf:RDF></x:xmpmeta><?xpacket end=\"w\"?>")
        }
    }
}
