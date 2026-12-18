package com.presetcam.domain.probe

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/** Mean colour of the centre of one rear lens's picture, with the exposure it was taken at. */
@Serializable
data class LensSample(
    val cameraId: String,
    /** 35 mm equivalent focal length, 0 when unknown. */
    val equivalentFocalMm: Float,
    /** Mean 8-bit R, G, B of the centre crop (full-range BT.601 from the YUV stream). */
    val red: Float = 0f,
    val green: Float = 0f,
    val blue: Float = 0f,
    val iso: Int = 0,
    val exposureNs: Long = 0L,
    val error: String? = null,
)

/** How one lens differs from the reference lens on the same scene. */
@Serializable
data class LensDifference(
    val cameraId: String,
    val name: String,
    /** Picture brightness relative to the reference, in stops (positive = brighter). */
    val brightnessEv: Float,
    /** Red/blue balance relative to the reference, in percent (positive = warmer). */
    val warmthPercent: Float,
    /** Green against red and blue, in percent (positive = greener, negative = more magenta). */
    val tintPercent: Float,
    val matches: Boolean,
)

@Serializable
data class LensConsistencyReport(
    val startedAtEpochMs: Long,
    val referenceId: String,
    val referenceName: String,
    val samples: List<LensSample>,
    val differences: List<LensDifference>,
    val findings: List<String>,
    val note: String,
)

/**
 * Cross-lens consistency: the same plain, evenly lit surface photographed with every rear lens
 * should come out with the same brightness and colour. Each lens's centre is compared with the
 * main lens (the one closest to 24 mm). Differences above a few percent show as a colour or
 * brightness jump when zooming through the lenses.
 */
object LensConsistency {
    /** Within these limits two lenses look the same when switching. */
    const val BRIGHTNESS_TOLERANCE_EV: Float = 0.15f
    const val WARMTH_TOLERANCE_PERCENT: Float = 4f
    const val TINT_TOLERANCE_PERCENT: Float = 3f
    private const val MAIN_FOCAL_MM: Float = 24f
    private const val GAMMA: Float = 2.2f
    private const val FULL_FRAME_DIAGONAL_MM: Float = 43.27f
    private const val PERCENT: Float = 100f
    private const val MIN_LEVEL: Float = 8f
    private const val NANOS_PER_SECOND: Double = 1e9

    /** 35 mm equivalent of [focalMm] on a sensor of [sensorWidthMm] × [sensorHeightMm]. */
    fun equivalentFocal(focalMm: Float, sensorWidthMm: Float, sensorHeightMm: Float): Float {
        val diagonal = sqrt(sensorWidthMm * sensorWidthMm + sensorHeightMm * sensorHeightMm)
        return if (diagonal <= 0f) 0f else focalMm * FULL_FRAME_DIAGONAL_MM / diagonal
    }

    /** Plain name of a rear lens by its equivalent focal length. */
    fun lensName(equivalentFocalMm: Float): String = when {
        equivalentFocalMm <= 0f -> "Lens"
        equivalentFocalMm < 18f -> "Ultra wide"
        equivalentFocalMm < 35f -> "Main"
        else -> String.format(Locale.US, "%.0fx telephoto", equivalentFocalMm / MAIN_FOCAL_MM)
    }

    /** Full-range BT.601 YUV means to RGB means. */
    fun rgb(y: Float, u: Float, v: Float): Triple<Float, Float, Float> {
        val cb = u - 128f
        val cr = v - 128f
        return Triple(
            (y + 1.402f * cr).coerceIn(0f, 255f),
            (y - 0.344136f * cb - 0.714136f * cr).coerceIn(0f, 255f),
            (y + 1.772f * cb).coerceIn(0f, 255f),
        )
    }

    /** Compares every measured lens with the one closest to 24 mm. */
    fun analyze(samples: List<LensSample>, startedAtEpochMs: Long): LensConsistencyReport {
        val measured = samples.filter { it.error == null && it.green >= MIN_LEVEL && it.red >= MIN_LEVEL && it.blue >= MIN_LEVEL }
        val reference = measured.minByOrNull { abs(it.equivalentFocalMm - MAIN_FOCAL_MM) }
        val note = "Point the phone at a plain, evenly lit wall or a grey card that fills the frame of every lens. " +
            "Each lens sets its own exposure and white balance, as it would when you zoom."
        if (reference == null) {
            return LensConsistencyReport(
                startedAtEpochMs, "", "", samples, emptyList(),
                listOf("No lens gave a usable picture: the scene is too dark or the cameras could not be opened"), note,
            )
        }
        val differences = measured.filter { it.cameraId != reference.cameraId }.map { compare(it, reference) }
        return LensConsistencyReport(
            startedAtEpochMs = startedAtEpochMs,
            referenceId = reference.cameraId,
            referenceName = lensName(reference.equivalentFocalMm),
            samples = samples,
            differences = differences,
            findings = findings(differences, lensName(reference.equivalentFocalMm), samples),
            note = note,
        )
    }

    fun compare(sample: LensSample, reference: LensSample): LensDifference {
        val brightness = log2(linear(luma(sample)) / linear(luma(reference)))
        val warmth = ((sample.red / sample.blue) / (reference.red / reference.blue) - 1f) * PERCENT
        val tint = ((sample.green / sqrt(sample.red * sample.blue)) / (reference.green / sqrt(reference.red * reference.blue)) - 1f) * PERCENT
        return LensDifference(
            cameraId = sample.cameraId,
            name = lensName(sample.equivalentFocalMm),
            brightnessEv = brightness,
            warmthPercent = warmth,
            tintPercent = tint,
            matches = abs(brightness) <= BRIGHTNESS_TOLERANCE_EV &&
                abs(warmth) <= WARMTH_TOLERANCE_PERCENT &&
                abs(tint) <= TINT_TOLERANCE_PERCENT,
        )
    }

    fun findings(differences: List<LensDifference>, referenceName: String, samples: List<LensSample>): List<String> {
        val out = mutableListOf<String>()
        if (differences.isEmpty()) {
            out += "Only one lens could be measured"
        } else if (differences.all { it.matches }) {
            out += "Every lens matches the $referenceName lens in brightness and colour"
        }
        differences.filterNot { it.matches }.forEach { d ->
            val parts = mutableListOf<String>()
            if (abs(d.brightnessEv) > BRIGHTNESS_TOLERANCE_EV) {
                parts += String.format(Locale.US, "%.1f stop %s", abs(d.brightnessEv), if (d.brightnessEv > 0f) "brighter" else "darker")
            }
            if (abs(d.warmthPercent) > WARMTH_TOLERANCE_PERCENT) {
                parts += String.format(Locale.US, "%.0f%% %s", abs(d.warmthPercent), if (d.warmthPercent > 0f) "warmer" else "cooler")
            }
            if (abs(d.tintPercent) > TINT_TOLERANCE_PERCENT) {
                parts += String.format(Locale.US, "%.0f%% %s", abs(d.tintPercent), if (d.tintPercent > 0f) "greener" else "more magenta")
            }
            out += "${d.name}: ${parts.joinToString(", ")} than $referenceName"
        }
        samples.filter { it.error != null }.forEach { out += "${lensName(it.equivalentFocalMm)} (camera ${it.cameraId}): ${it.error}" }
        return out
    }

    fun toMarkdown(report: LensConsistencyReport): String = buildString {
        appendLine("# Lens consistency")
        appendLine()
        report.findings.forEach { appendLine("- $it") }
        appendLine()
        appendLine("| Lens | Camera | Brightness | Warmth | Tint | ISO | Shutter |")
        appendLine("| --- | --- | --- | --- | --- | --- | --- |")
        report.samples.filter { it.error == null }.forEach { s ->
            val d = report.differences.firstOrNull { it.cameraId == s.cameraId }
            val shutter = if (s.exposureNs > 0) String.format(Locale.US, "1/%.0f s", NANOS_PER_SECOND / s.exposureNs) else "?"
            val row = if (d == null) {
                "reference | | "
            } else {
                String.format(Locale.US, "%+.2f EV | %+.1f%% | %+.1f%%", d.brightnessEv, d.warmthPercent, d.tintPercent)
            }
            appendLine("| ${lensName(s.equivalentFocalMm)} (${String.format(Locale.US, "%.0f", s.equivalentFocalMm)} mm) | ${s.cameraId} | $row | ${s.iso} | $shutter |")
        }
        appendLine()
        appendLine(report.note)
    }

    private fun luma(s: LensSample): Float = 0.299f * s.red + 0.587f * s.green + 0.114f * s.blue

    private fun linear(level: Float): Float = (level / 255f).coerceAtLeast(1e-4f).pow(GAMMA)

    private fun log2(x: Float): Float = (ln(x.toDouble()) / ln(2.0)).toFloat()
}
