package com.presetcam.domain.probe

import kotlinx.serialization.Serializable
import java.util.Locale

/** One burst format tried on the camera (spec B-06 feasibility). */
@Serializable
data class BurstFormatTrial(
    val format: String,
    val width: Int,
    val height: Int,
    val requested: Int,
    val received: Int,
    /** From the burst request to the last frame, in ms. */
    val millis: Long,
    /** The capture results carried SENSOR_NOISE_PROFILE (spec B-10). */
    val noiseProfile: Boolean,
    /** Noise reduction mode the burst asked for (MINIMAL or OFF when the camera has them). */
    val noiseReductionMode: Int?,
    val error: String? = null,
) {
    val framesPerSecond: Double get() = if (millis <= 0L || received == 0) 0.0 else received * 1000.0 / millis
    val complete: Boolean get() = error == null && received == requested
}

@Serializable
data class BurstFormatReport(
    val cameraId: String,
    val startedAtEpochMs: Long,
    val trials: List<BurstFormatTrial>,
    val findings: List<String>,
)

/**
 * Whether PresetCam can merge bursts from camera-native frames instead of the camera's JPEGs
 * (spec B-06): full-size 10-bit YUV (P010), 8-bit YUV and RAW, each with the camera's own noise
 * reduction turned down, captured as one burst and timed.
 */
object BurstFormats {
    const val BURST: Int = 8

    /** A burst slower than this is too slow for handheld merging. */
    const val MIN_USEFUL_FPS: Double = 5.0

    fun findings(trials: List<BurstFormatTrial>): List<String> = buildList {
        trials.forEach { t ->
            add(
                if (t.error != null) {
                    "${t.format}: ${t.error}"
                } else {
                    String.format(
                        Locale.US,
                        "%s %d×%d: %d/%d frames in %d ms (%.1f fps), noise profile %s",
                        t.format, t.width, t.height, t.received, t.requested, t.millis, t.framesPerSecond, if (t.noiseProfile) "yes" else "no",
                    )
                },
            )
        }
        val p010 = trials.firstOrNull { it.format == "P010" }
        add(
            when {
                p010 == null || p010.error != null -> "B-06: 10-bit P010 bursts are not available to apps on this camera; the RAW path (B-08) is the way to merge un-processed frames."
                p010.complete && p010.framesPerSecond >= MIN_USEFUL_FPS ->
                    String.format(Locale.US, "B-06 feasible: full-size P010 bursts at %.1f fps.", p010.framesPerSecond)
                else -> String.format(Locale.US, "B-06 limited: P010 delivered %d of %d frames at %.1f fps.", p010.received, p010.requested, p010.framesPerSecond)
            },
        )
        if (trials.any { it.error == null && !it.noiseProfile }) add("Some formats came without SENSOR_NOISE_PROFILE: the merge falls back to its measured noise there (B-10).")
    }

    fun toMarkdown(report: BurstFormatReport): String = buildString {
        appendLine("# Burst formats (camera ${report.cameraId})")
        appendLine()
        report.findings.forEach { appendLine("- $it") }
    }
}
