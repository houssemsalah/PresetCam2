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
    /** The plan promised an Ultra HDR photo (gain map). */
    val ultraHdr: Boolean = false,
    /** The lens that should take the photo ([ExposurePlan.opticalLens]), locked or not. */
    val opticalLensId: String? = null,
    /** That lens's zoom base, for naming it ("3x"). */
    val opticalLensZoom: Float? = null,
    /** The focus enhancer released the lock: the subject is nearer than the optical lens focuses. */
    val closeUp: Boolean = false,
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
            ultraHdr = plan.ultraHdr,
            opticalLensId = plan.opticalLens?.id,
            opticalLensZoom = plan.opticalLens?.zoomBase,
            closeUp = plan.closeUp,
        )
    }
}

/**
 * What the camera reported at the shutter press (the lens in use and the sensor values) and what the
 * saved file shows: [effectiveZoom] from its 35 mm-equivalent focal length against the 1x lens, and
 * [gainMap] whether it carries an Ultra HDR gain map. Null where unknown.
 */
data class ActualCapture(
    val lensId: String?,
    val iso: Int?,
    val shutterNanos: Long?,
    val effectiveZoom: Float? = null,
    val gainMap: Boolean? = null,
    /** Zoom base of [lensId]'s lens, for naming it ("1x"); null when unknown. */
    val lensZoom: Float? = null,
)

object CaptureReadback {
    /** Exposure differences smaller than this (in stops) are rounding, not a change. */
    const val EXPOSURE_TOLERANCE_STOPS: Double = 1.0 / 6.0

    /** Exposure differences beyond this (in stops) are shown to the user, not only logged. */
    const val VISIBLE_EXPOSURE_STOPS: Double = 1.0 / 3.0

    /**
     * Zoom differences beyond this share are a different framing (P03 saved a 1x photo for a 3x plan);
     * smaller ones are the lenses' rounding (a "3x" lens is 2.9x-3.1x).
     */
    const val ZOOM_TOLERANCE: Float = 0.15f

    /** Plain-language differences between [planned] and [actual]; empty when they agree. */
    fun differences(planned: PlannedCapture, actual: ActualCapture): List<String> = findings(planned, actual).map { it.text }

    /**
     * The difference worth showing on screen next to the saved photo, or null: a different lens or
     * framing, an exposure more than [VISIBLE_EXPOSURE_STOPS] off a manual plan, or Ultra HDR promised
     * and not saved.
     */
    fun visibleWarning(planned: PlannedCapture, actual: ActualCapture): String? =
        findings(planned, actual).firstOrNull { it.visible }?.let { if (it.expected) it.text else "Saved differently from the preset: ${it.text}" }

    /** [expected]: a fallback the camera had to make (close-up), told plainly, not as a fault. */
    private class Finding(val text: String, val visible: Boolean, val expected: Boolean = false)

    private fun findings(planned: PlannedCapture, actual: ActualCapture): List<Finding> = buildList {
        val wantedLens = planned.lensId ?: planned.opticalLensId
        if (wantedLens != null && actual.lensId != null && actual.lensId != wantedLens) add(otherSensor(planned, actual))
        actual.effectiveZoom?.let { zoom ->
            if (planned.zoom > 0f && abs(zoom / planned.zoom - 1f) > ZOOM_TOLERANCE) {
                add(Finding(String.format(Locale.US, "Framed at %.1fx instead of %.1fx", zoom, planned.zoom), visible = true))
            }
        }
        val manual = planned.manual
        if (manual != null) {
            actual.iso?.let { iso ->
                val off = stops(iso.toDouble(), manual.iso.toDouble())
                if (off > EXPOSURE_TOLERANCE_STOPS) add(Finding("ISO $iso instead of ${manual.iso}", visible = off > VISIBLE_EXPOSURE_STOPS))
            }
            actual.shutterNanos?.let { ns ->
                val off = stops(ns.toDouble(), manual.shutterNanos.toDouble())
                if (off > EXPOSURE_TOLERANCE_STOPS) {
                    add(
                        Finding(
                            "Shutter ${PresetCaveats.shutterLabel(ns)} instead of ${PresetCaveats.shutterLabel(manual.shutterNanos)}",
                            visible = off > VISIBLE_EXPOSURE_STOPS,
                        ),
                    )
                }
            }
        }
        when (actual.gainMap) {
            false -> if (planned.ultraHdr) add(Finding("Saved without Ultra HDR", visible = true))
            // Some lenses add a gain map on their own; that is no fault, only worth recording (R7).
            true -> if (!planned.ultraHdr) add(Finding("Ultra HDR was added by the camera on this lens", visible = false))
            null -> Unit
        }
    }

    /**
     * Another sensor than the planned one took the photo (locked or not). In close-up that is the
     * focus enhancer's own fallback (the optical lens can't focus that near): said plainly, as a
     * fact. Otherwise it is the IQ2 fault (3x served as a main-sensor crop) and is shown as one.
     */
    private fun otherSensor(planned: PlannedCapture, actual: ActualCapture): Finding {
        val wantedId = planned.lensId ?: planned.opticalLensId
        val wanted = planned.opticalLensZoom?.let { "the ${LensMap.label(it)}x lens" } ?: "lens $wantedId"
        val used = actual.lensZoom?.let { "the ${LensMap.label(it)}x lens" } ?: "lens ${actual.lensId}"
        val crop = actual.lensZoom != null && planned.opticalLensZoom != null && actual.lensZoom < planned.opticalLensZoom
        return if (planned.closeUp) {
            val how = if (crop) ", cropped to the same framing" else ""
            Finding("Close-up: the subject was nearer than $wanted can focus, so $used took this photo$how", visible = true, expected = true)
        } else {
            val how = if (crop) " (a crop)" else ""
            Finding("Taken with $used$how instead of $wanted", visible = true)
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
            append(attr("OpticalLens", planned.opticalLensId))
            append(attr("CloseUp", planned.closeUp.takeIf { it }))
            append(attr("ActualLens", actual.lensId))
            append(attr("ActualIso", actual.iso))
            append(attr("ActualShutterNs", actual.shutterNanos))
            append(attr("PlannedUltraHdr", planned.ultraHdr))
            append(attr("ActualGainMap", actual.gainMap))
            append(attr("ActualZoom", actual.effectiveZoom?.let { String.format(Locale.US, "%.2f", it) }))
            append(attr("Differences", differences.joinToString("; ").ifEmpty { "none" }))
            append("/></rdf:RDF></x:xmpmeta><?xpacket end=\"w\"?>")
        }
    }
}
