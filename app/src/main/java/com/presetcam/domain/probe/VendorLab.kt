package com.presetcam.domain.probe

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Vendor Lab: measures whether a vendor (Qualcomm) session parameter really changes the image
 * this app receives. Each trial streams the same scene with one key set, and the frame is
 * compared with baselines taken with no key. Only measured differences larger than the
 * baseline-to-baseline variation count; everything else is reported as "no measurable change".
 */
object VendorLab {

    /** Prefixes of keys that are tested. Every other vendor key is left alone. */
    private val CANDIDATE_SUFFIXES: List<String> = listOf(
        "enableMFNR", "enableQLL", "EnableMFHDR", "EnableSHDR", "inSensorSHDRMode", "EnableHDRDCGMode",
        "EnableQHDR", "EnableXHDR", "SnapshotHDRMode", "HDRMode", "EnableAutoHDR", "EnableInsensorZoom",
        "EnableSnapshotOnlyInsensorZoom", "ExtendedMaxZoom", "EnableXCFAOptimization", "EnableIdealRAW",
        "AICameraMode", "EnableSalinet", "EnableVIULL", "enableMCTFwithReferenceFrame",
    )

    /**
     * Keys that are never set: fault injection, security, resource-cost overrides, debug
     * visualisers and buffer plumbing. Setting them can crash or wedge the camera service.
     */
    private val NEVER: List<String> = listOf(
        "Induce", "enableSecureMode", "overrideResourceCostValidation", "enableStatsVisualizer", "numPCRsBeforeStreamOn",
        "ExtraPreviewMaxBuffers", "HALOutputBufferCombined", "CallbackInfo", "RawCbSourceType", "contour_version",
        "dynamicFPSConfig", "MultiCameraMode", "EnableMCXMasterCb", "EnableOfflineHALZSL", "SpatialVideoMode",
    )

    fun isNeverTouched(name: String): Boolean = NEVER.any { name.contains(it) }

    /** The keys among [available] that this lab tests, in a stable order. */
    fun candidates(available: List<String>): List<String> = available
        .filterNot(::isNeverTouched)
        .filter { name -> CANDIDATE_SUFFIXES.any { suffix -> name.endsWith(".$suffix") } }
        .sorted()

    /**
     * Brightness-independent noise estimate (Immerkær 1996): the mean absolute response of a
     * Laplacian-difference kernel, scaled to the standard deviation of Gaussian noise. Image
     * detail raises it a little, so values are only compared between frames of the same scene.
     */
    fun measure(luma: ByteArray, width: Int, height: Int): FrameMetrics {
        require(width >= MIN_SIDE && height >= MIN_SIDE) { "Frame too small: ${width}x$height" }
        require(luma.size >= width * height) { "Luma buffer shorter than ${width}x$height" }
        var sum = 0L
        var clipped = 0L
        var crushed = 0L
        for (i in 0 until width * height) {
            val v = luma[i].toInt() and BYTE_MASK
            sum += v
            if (v >= CLIP_LEVEL) clipped++
            if (v <= CRUSH_LEVEL) crushed++
        }
        val pixels = (width * height).toDouble()
        var laplace = 0.0
        var gradient = 0.0
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                fun p(dx: Int, dy: Int): Int = luma[row + dy * width + x + dx].toInt() and BYTE_MASK
                val response = p(-1, -1) - 2 * p(0, -1) + p(1, -1) -
                    2 * p(-1, 0) + 4 * p(0, 0) - 2 * p(1, 0) +
                    p(-1, 1) - 2 * p(0, 1) + p(1, 1)
                laplace += abs(response)
                val gx = p(1, 0) - p(-1, 0)
                val gy = p(0, 1) - p(0, -1)
                gradient += sqrt((gx * gx + gy * gy).toDouble())
            }
        }
        val inner = (width - 2).toDouble() * (height - 2)
        return FrameMetrics(
            meanLuma = sum / pixels,
            noiseSigma = sqrt(Math.PI / 2.0) * laplace / (6.0 * inner),
            clippedPercent = 100.0 * clipped / pixels,
            crushedPercent = 100.0 * crushed / pixels,
            sharpness = gradient / inner,
        )
    }

    /**
     * Compares [trial] with the baselines. A change counts only when it is larger than the spread
     * between the baselines plus a fixed floor, so scene drift is not mistaken for an effect.
     */
    fun verdict(trial: FrameMetrics, baselines: List<FrameMetrics>): List<String> {
        if (baselines.isEmpty()) return listOf("No baseline")
        val base = FrameMetrics(
            meanLuma = baselines.map { it.meanLuma }.average(),
            noiseSigma = baselines.map { it.noiseSigma }.average(),
            clippedPercent = baselines.map { it.clippedPercent }.average(),
            crushedPercent = baselines.map { it.crushedPercent }.average(),
            sharpness = baselines.map { it.sharpness }.average(),
        )
        fun spread(select: (FrameMetrics) -> Double): Double =
            (baselines.maxOf(select) - baselines.minOf(select)).coerceAtLeast(0.0)

        val findings = mutableListOf<String>()
        val noiseChange = relative(trial.noiseSigma, base.noiseSigma)
        if (abs(noiseChange) > RELATIVE_FLOOR + relative(base.noiseSigma + spread { it.noiseSigma }, base.noiseSigma)) {
            findings += if (noiseChange < 0) "Lower noise ${percent(noiseChange)}" else "More noise ${percent(noiseChange)}"
        }
        val sharpChange = relative(trial.sharpness, base.sharpness)
        if (abs(sharpChange) > RELATIVE_FLOOR + relative(base.sharpness + spread { it.sharpness }, base.sharpness)) {
            findings += if (sharpChange > 0) "More detail ${percent(sharpChange)}" else "Less detail ${percent(sharpChange)}"
        }
        val clipChange = trial.clippedPercent - base.clippedPercent
        if (abs(clipChange) > PERCENT_FLOOR + spread { it.clippedPercent }) {
            findings += if (clipChange < 0) "Fewer blown highlights (${fmt(clipChange)} pts)" else "More blown highlights (+${fmt(clipChange)} pts)"
        }
        val crushChange = trial.crushedPercent - base.crushedPercent
        if (abs(crushChange) > PERCENT_FLOOR + spread { it.crushedPercent }) {
            findings += if (crushChange < 0) "More shadow detail (${fmt(crushChange)} pts)" else "Darker shadows (+${fmt(crushChange)} pts)"
        }
        val brightChange = relative(trial.meanLuma, base.meanLuma)
        if (abs(brightChange) > RELATIVE_FLOOR + relative(base.meanLuma + spread { it.meanLuma }, base.meanLuma)) {
            findings += "Brightness ${percent(brightChange)}"
        }
        return findings.ifEmpty { listOf("No measurable change") }
    }

    private fun relative(value: Double, reference: Double): Double = if (reference <= 0.0) 0.0 else (value - reference) / reference

    private fun percent(change: Double): String = (if (change > 0) "+" else "") + String.format(java.util.Locale.US, "%.0f%%", change * 100.0)

    private fun fmt(value: Double): String = String.format(java.util.Locale.US, "%.1f", value)

    private const val BYTE_MASK: Int = 0xFF
    private const val CLIP_LEVEL: Int = 250
    private const val CRUSH_LEVEL: Int = 5
    private const val MIN_SIDE: Int = 8
    private const val RELATIVE_FLOOR: Double = 0.08
    private const val PERCENT_FLOOR: Double = 0.5
}

@Serializable
data class FrameMetrics(
    val meanLuma: Double,
    val noiseSigma: Double,
    val clippedPercent: Double,
    val crushedPercent: Double,
    val sharpness: Double,
)

/** One frame as delivered: its metrics plus what the capture result reported. */
@Serializable
data class LabFrame(
    val metrics: FrameMetrics,
    val width: Int,
    val height: Int,
    val iso: Int? = null,
    val exposureNs: Long? = null,
    val zoomRatio: Float? = null,
    val cropRegion: String? = null,
)

@Serializable
data class VendorTrial(
    val key: String,
    /** "int32" or "byte": the type the camera accepted for the value. */
    val type: String? = null,
    val value: Int = 1,
    /** The session configured and streamed with the key set. */
    val streamed: Boolean = false,
    /** Value the capture result reported back for the key, when it did. */
    val echoed: String? = null,
    val frame: LabFrame? = null,
    val findings: List<String> = emptyList(),
    val error: String? = null,
)

@Serializable
data class VendorLabReport(
    val cameraId: String,
    val startedAtEpochMs: Long,
    val baselines: List<LabFrame>,
    val trials: List<VendorTrial>,
    val skippedKeys: List<String>,
    val note: String,
)
