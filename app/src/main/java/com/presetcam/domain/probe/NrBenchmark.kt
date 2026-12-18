package com.presetcam.domain.probe

import com.presetcam.domain.Camera2Modes
import com.presetcam.domain.DetailTuner
import com.presetcam.domain.IsoBand
import com.presetcam.domain.settings.Sharpening
import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Noise and detail of one benchmark capture pair, in 8-bit luma units. */
@Serializable
data class NrMeasurement(
    /** Frame-to-frame noise: std of the difference of two identical captures / √2. Scene-independent. */
    val temporalNoise: Float,
    /** Mean edge strength in the most textured quarter of the frame, minus what the noise adds. */
    val detail: Float,
    /** Spatial noise left in the flattest fifth of the frame (grain and blotches the eye sees). */
    val flatNoise: Float,
    /** Mean luma, to catch a capture that came out at another brightness. */
    val meanLevel: Float,
)

@Serializable
data class NrTrial(
    val label: String,
    val band: String,
    val iso: Int,
    val exposureNs: Long,
    val noiseReductionMode: Int,
    val edgeMode: Int,
    /** The pair the app's Adaptive setting would request at this ISO. */
    val adaptivePick: Boolean = false,
    val measurement: NrMeasurement? = null,
    val error: String? = null,
)

@Serializable
data class NrBenchmarkReport(
    val cameraId: String,
    val startedAtEpochMs: Long,
    val width: Int,
    val height: Int,
    val trials: List<NrTrial>,
    val findings: List<String>,
    val note: String,
)

/**
 * Benchmarks the camera's own noise reduction modes against the app's Adaptive choice
 * ([DetailTuner]) on the same scene, at a low, mid and high ISO with the exposure adjusted to keep
 * the brightness. Every step is captured twice with manual exposure, so noise is measured from
 * the difference of two identical frames and does not depend on what the scene looks like.
 * Edge enhancement is off for the plain NR modes so they are compared on noise reduction alone;
 * the Adaptive pair and High quality with the same sharpening are compared like for like.
 */
object NrBenchmark {
    /** Representative ISO for each band the tuner switches between. */
    val BAND_ISO: Map<IsoBand, Int> = linkedMapOf(IsoBand.LOW to 100, IsoBand.MID to 640, IsoBand.HIGH to 3200)

    /** Noise or detail differences smaller than this share are reported as equal. */
    const val SAME_WITHIN: Float = 0.05f

    /** Below this share of the baseline's detail a mode is called detail-destroying. */
    const val DETAIL_FLOOR: Float = 0.85f

    private val NR_ORDER: List<Pair<Int, String>> = listOf(
        Camera2Modes.NR_OFF to "Off",
        Camera2Modes.NR_MINIMAL to "Minimal",
        Camera2Modes.NR_FAST to "Fast",
        Camera2Modes.NR_HIGH_QUALITY to "High quality",
    )

    data class Step(
        val label: String,
        val band: IsoBand,
        val iso: Int,
        val exposureNs: Long,
        val noiseReduction: Int,
        val edge: Int,
        val adaptivePick: Boolean,
    )

    /**
     * The captures to make. Exposure keeps the settled brightness: exposure × ISO is held at
     * [settledIso] × [settledExposureNs] inside the sensor's ranges.
     */
    fun plan(
        settledIso: Int,
        settledExposureNs: Long,
        isoRange: IntRange,
        exposureRange: LongRange,
        nrModes: Set<Int>,
        edgeModes: Set<Int>,
    ): List<Step> {
        val plainEdge = if (Camera2Modes.EDGE_OFF in edgeModes) Camera2Modes.EDGE_OFF else edgeModes.minOrNull() ?: Camera2Modes.EDGE_OFF
        val product = settledIso.toDouble() * settledExposureNs
        val steps = mutableListOf<Step>()
        BAND_ISO.forEach { (band, wanted) ->
            val iso = wanted.coerceIn(isoRange)
            val exposure = (product / iso).toLong().coerceIn(exposureRange)
            NR_ORDER.filter { it.first in nrModes }.forEach { (mode, name) ->
                steps += Step(name, band, iso, exposure, mode, plainEdge, adaptivePick = false)
            }
            val adaptive = DetailTuner.modesFor(band, facesInFrame = false, Sharpening.FULL, nrModes, edgeModes)
            val nr = adaptive.noiseReduction
            val edge = adaptive.edge
            if (nr != null && edge != null) {
                steps += Step("Adaptive (${nrName(nr)} + ${edgeName(edge)} sharpening)", band, iso, exposure, nr, edge, adaptivePick = true)
                if (Camera2Modes.NR_HIGH_QUALITY in nrModes && nr != Camera2Modes.NR_HIGH_QUALITY) {
                    steps += Step(
                        "High quality + ${edgeName(edge)} sharpening",
                        band, iso, exposure, Camera2Modes.NR_HIGH_QUALITY, edge, adaptivePick = false,
                    )
                }
            }
        }
        return steps
    }

    /**
     * Measures two captures of the same scene ([first], [second]: 8-bit luma, [width] × [height]).
     * Clipped pixels are left out of the noise estimate.
     */
    fun measure(first: ByteArray, second: ByteArray, width: Int, height: Int): NrMeasurement {
        require(first.size == width * height && second.size == width * height) { "Frame size mismatch" }
        var sumDiff = 0.0
        var sumDiff2 = 0.0
        var counted = 0
        var level = 0.0
        val mean = FloatArray(first.size)
        for (i in first.indices) {
            val a = first[i].toInt() and BYTE_MASK
            val b = second[i].toInt() and BYTE_MASK
            mean[i] = (a + b) * 0.5f
            level += mean[i]
            if (a in UNCLIPPED && b in UNCLIPPED) {
                val d = (a - b).toDouble()
                sumDiff += d
                sumDiff2 += d * d
                counted++
            }
        }
        val temporal = if (counted > 1) {
            val m = sumDiff / counted
            sqrt(max(0.0, sumDiff2 / counted - m * m) / 2.0).toFloat()
        } else {
            0f
        }
        val tiles = tileStats(mean, width, height)
        val byEnergy = tiles.sortedBy { it.energy }
        val flat = byEnergy.take(max(1, byEnergy.size / FLAT_FRACTION))
        val textured = byEnergy.takeLast(max(1, byEnergy.size / TEXTURED_FRACTION))
        // Noise of the averaged pair is temporal/√2 per pixel; its gradient adds 1.128 σ (see FrameStats.gradient).
        val noiseGradient = NOISE_GRADIENT * temporal / sqrt(2f)
        val detail = max(0f, textured.map { it.energy }.average().toFloat() - noiseGradient)
        val flatNoise = flat.map { it.std }.average().toFloat()
        return NrMeasurement(
            temporalNoise = temporal,
            detail = detail,
            flatNoise = flatNoise,
            meanLevel = (level / first.size).toFloat(),
        )
    }

    /**
     * Plain-language results: per ISO, how each mode compares with no noise reduction, and
     * whether the Adaptive pick or High quality is the better choice.
     */
    fun findings(trials: List<NrTrial>): List<String> {
        val out = mutableListOf<String>()
        trials.groupBy { it.band }.forEach { (band, group) ->
            val measured = group.filter { it.measurement != null }
            if (measured.isEmpty()) {
                out += "$band: nothing measured"
                return@forEach
            }
            val iso = measured.first().iso
            val base = measured.firstOrNull { it.noiseReductionMode == Camera2Modes.NR_OFF && !it.adaptivePick }
                ?: measured.firstOrNull { it.noiseReductionMode == Camera2Modes.NR_MINIMAL && !it.adaptivePick }
            if (base != null) {
                val b = base.measurement!!
                measured.filter { it !== base && it.edgeMode == base.edgeMode && !it.adaptivePick }.forEach { t ->
                    val m = t.measurement!!
                    out += String.format(
                        Locale.US,
                        "ISO %d %s: %s noise, keeps %d%% of the detail of %s",
                        iso, t.label, change(m.temporalNoise, b.temporalNoise), percent(m.detail, b.detail), base.label,
                    ) + if (ratio(m.detail, b.detail) < DETAIL_FLOOR) " (visible smearing)" else ""
                }
            }
            val adaptive = measured.firstOrNull { it.adaptivePick }
            val hq = measured.firstOrNull { !it.adaptivePick && it.noiseReductionMode == Camera2Modes.NR_HIGH_QUALITY && it.edgeMode == adaptive?.edgeMode }
            if (adaptive != null && hq != null) {
                out += verdict(iso, adaptive, hq)
            } else if (adaptive != null && adaptive.noiseReductionMode == Camera2Modes.NR_HIGH_QUALITY) {
                out += "ISO $iso: Adaptive already uses High quality here"
            }
        }
        val warnings = trials.mapNotNull { it.measurement?.meanLevel }.let { levels ->
            if (levels.isNotEmpty() && levels.max() - levels.min() > LEVEL_DRIFT) {
                listOf("Brightness changed by ${(levels.max() - levels.min()).roundToInt()} levels between captures: keep the light steady and run again")
            } else {
                emptyList()
            }
        }
        return out + warnings
    }

    private fun verdict(iso: Int, adaptive: NrTrial, hq: NrTrial): String {
        val a = adaptive.measurement!!
        val h = hq.measurement!!
        val noise = ratio(h.temporalNoise, a.temporalNoise)
        val detail = ratio(h.detail, a.detail)
        val pick = nrName(adaptive.noiseReductionMode)
        return when {
            noise < 1f - SAME_WITHIN && detail >= 1f - SAME_WITHIN ->
                "ISO $iso: High quality is better than Adaptive ($pick): ${percent(1f - noise)}% less noise with the same detail"
            noise > 1f + SAME_WITHIN && detail <= 1f + SAME_WITHIN ->
                "ISO $iso: Adaptive ($pick) is better: High quality leaves ${percent(noise - 1f)}% more noise"
            abs(1f - noise) <= SAME_WITHIN && abs(1f - detail) <= SAME_WITHIN ->
                "ISO $iso: Adaptive ($pick) and High quality are the same within 5%"
            else -> String.format(
                Locale.US,
                "ISO %d: trade-off. High quality has %s noise and keeps %d%% of Adaptive's (%s) detail",
                iso, change(h.temporalNoise, a.temporalNoise), percent(h.detail, a.detail), pick,
            )
        }
    }

    fun toMarkdown(report: NrBenchmarkReport): String = buildString {
        appendLine("# Noise reduction benchmark, camera ${report.cameraId}")
        appendLine()
        report.findings.forEach { appendLine("- $it") }
        appendLine()
        appendLine("| ISO | Shutter | Mode | Noise | Detail | Flat-area noise | Level |")
        appendLine("|---|---|---|---|---|---|---|")
        report.trials.forEach { t ->
            val m = t.measurement
            val shutter = String.format(Locale.US, "1/%d", (NANOS_PER_SECOND / t.exposureNs.coerceAtLeast(1L)).toInt())
            if (m == null) {
                appendLine("| ${t.iso} | $shutter | ${t.label} | ${t.error ?: "-"} | | | |")
            } else {
                appendLine(
                    String.format(
                        Locale.US,
                        "| %d | %s | %s | %.2f | %.2f | %.2f | %.0f |",
                        t.iso, shutter, t.label, m.temporalNoise, m.detail, m.flatNoise, m.meanLevel,
                    ),
                )
            }
        }
        appendLine()
        appendLine(report.note)
    }

    private class Tile(val energy: Float, val std: Float)

    private fun tileStats(mean: FloatArray, width: Int, height: Int): List<Tile> {
        val tiles = mutableListOf<Tile>()
        var ty = 0
        while (ty + TILE <= height) {
            var tx = 0
            while (tx + TILE <= width) {
                var sum = 0.0
                var sum2 = 0.0
                var energy = 0.0
                for (y in ty until ty + TILE) {
                    for (x in tx until tx + TILE) {
                        val v = mean[y * width + x]
                        sum += v
                        sum2 += v * v
                        val right = mean[y * width + minOf(x + 1, width - 1)]
                        val left = mean[y * width + maxOf(x - 1, 0)]
                        val down = mean[minOf(y + 1, height - 1) * width + x]
                        val up = mean[maxOf(y - 1, 0) * width + x]
                        energy += (abs(right - left) + abs(down - up)) * 0.5
                    }
                }
                val n = (TILE * TILE).toDouble()
                val m = sum / n
                tiles += Tile((energy / n).toFloat(), sqrt(max(0.0, sum2 / n - m * m)).toFloat())
                tx += TILE
            }
            ty += TILE
        }
        return tiles
    }

    private fun ratio(value: Float, reference: Float): Float = if (reference <= 0f) 1f else value / reference

    private fun percent(value: Float, reference: Float): Int = (ratio(value, reference) * PERCENT).roundToInt()

    private fun percent(fraction: Float): Int = (fraction * PERCENT).roundToInt()

    private fun change(value: Float, reference: Float): String {
        val r = ratio(value, reference)
        return when {
            abs(1f - r) <= SAME_WITHIN -> "the same"
            r < 1f -> "${percent(1f - r)}% less"
            else -> "${percent(r - 1f)}% more"
        }
    }

    private fun nrName(mode: Int): String = NR_ORDER.firstOrNull { it.first == mode }?.second ?: "mode $mode"

    private fun edgeName(mode: Int): String = when (mode) {
        Camera2Modes.EDGE_OFF -> "no"
        Camera2Modes.EDGE_FAST -> "light"
        Camera2Modes.EDGE_HIGH_QUALITY -> "full"
        else -> "mode $mode"
    }

    private const val BYTE_MASK: Int = 0xFF
    private val UNCLIPPED: IntRange = 4..250
    private const val TILE: Int = 32
    private const val FLAT_FRACTION: Int = 5
    private const val TEXTURED_FRACTION: Int = 4
    private const val NOISE_GRADIENT: Float = 1.128f
    private const val LEVEL_DRIFT: Float = 8f
    private const val PERCENT: Float = 100f
    private const val NANOS_PER_SECOND: Double = 1e9
}
