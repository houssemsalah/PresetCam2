package com.presetcam.diagnostics.recorder

import com.presetcam.camera.PerfStats

/**
 * The camera's end of a timed photo, so its hook stays one line: the kind, the frame count and the
 * stage times come from the engine's [perf] figures for this photo, and the exposure the user asked
 * for ([shutterNanos] per frame, the longer of the planned and the last measured) is left out of the
 * time judged against the budget.
 */
fun StallWatch.Capture.ended(perf: PerfStats, format: String, plannedNanos: Long?, measuredNanos: Long?, outcome: Any?) {
    val frames = perf.lastFrames ?: 1
    val perFrame = maxOf(plannedNanos ?: 0L, measuredNanos ?: 0L)
    ended(
        kind = perf.lastCaptureKind ?: format,
        frames = frames,
        exposureMs = perFrame / NANOS_PER_MS * frames,
        stages = listOfNotNull(
            perf.framesCapturedMs?.let { "frames in $it ms" },
            perf.focusWaitMs?.let { "focus wait $it ms" },
            perf.mergeMs?.let { "merge $it ms" },
            perf.saveMs?.let { "save $it ms" },
            perf.lookMs?.let { "look $it ms" },
            perf.processingMs?.let { "finishing $it ms" },
        ).joinToString(", ").ifEmpty { "(no stage times)" },
        outcome = outcome?.let { it::class.simpleName } ?: "no result (the capture threw)",
    )
}

private const val NANOS_PER_MS = 1_000_000L
