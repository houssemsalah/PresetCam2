package com.presetcam.domain.stack

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** How one frame of a burst was aligned and how much of it the merge used. */
@Serializable
data class FrameRecord(
    val index: Int,
    /** Typical offset from the reference, in full-resolution pixels (median over tiles): hand shake. */
    val shiftPx: Float,
    /** Largest tile offset: big gaps to [shiftPx] mean something moved inside the frame. */
    val maxShiftPx: Float,
    /** Share of the frame the merge used; the rest was rejected as motion (0..1). */
    val accepted: Float,
    /** The frame came out at another size and was left out. */
    val skipped: Boolean = false,
)

/**
 * Where a Smart or Night merge spent its time, so a slow merge on the phone shows which step to speed
 * up. [loadMs] is decoding and aligning frames, which runs beside [addMs], adding them to the sums;
 * [waitMs] is the time the merge stood waiting for the next frame to load (0 when loading kept up);
 * [toneMs] is the finishing step. [reusedFrames] counts frames decoded into a reused pixel array.
 */
@Serializable
data class StageTimes(
    val loadMs: Long,
    val addMs: Long,
    val waitMs: Long,
    val toneMs: Long,
    val reusedFrames: Int = 0,
)

/** One Smart, Night or HDR merge, kept so ghosting and alignment can be checked after the shot. */
@Serializable
data class MergeReport(
    val mode: MultiFrame,
    val epochMs: Long,
    val width: Int,
    val height: Int,
    val referenceIndex: Int,
    val framesCaptured: Int,
    val framesMerged: Int,
    /** Share of the other frames' pixels used overall (1 = nothing rejected as motion). */
    val acceptance: Float,
    val frames: List<FrameRecord>,
    val durationMs: Long,
    val evs: List<Float> = emptyList(),
    val note: String? = null,
    /** Time per merge step; null for HDR and older reports. */
    val stages: StageTimes? = null,
) {
    /** Plain-language reading of the report, most important first. */
    fun findings(): List<String> {
        val out = mutableListOf<String>()
        val merged = frames.filterNot { it.skipped }
        if (merged.isEmpty()) {
            if (mode == MultiFrame.HDR) {
                out += "HDR fused ${framesMerged} exposures around the one closest to 0 EV (#$referenceIndex)"
            } else {
                out += "Only the reference frame was used"
            }
            return out
        }
        val shake = merged.maxOf { it.shiftPx }
        out += when {
            shake < STEADY_PX -> "Steady: frames moved at most ${fmt(shake)} px"
            shake < SHAKY_PX -> "Hand shake up to ${fmt(shake)} px, aligned"
            else -> "Strong shake (${fmt(shake)} px): fine detail may be softer"
        }
        val moving = merged.filter { it.maxShiftPx - it.shiftPx > LOCAL_MOTION_PX }
        if (moving.isNotEmpty()) {
            out += "Something moved inside frames ${moving.joinToString { "#${it.index}" }}: those parts follow the reference"
        }
        val rejected = merged.filter { it.accepted < LOW_FRAME_ACCEPTANCE }
        if (rejected.isNotEmpty()) {
            out += rejected.joinToString(prefix = "Mostly rejected as motion: ") { "#${it.index} (${pct(it.accepted)}% used)" }
        }
        out += "Used ${pct(acceptance)}% of the pixels from $framesMerged of $framesCaptured frames"
        if (frames.any { it.skipped }) out += "Frames ${frames.filter { it.skipped }.joinToString { "#${it.index}" }} had another size and were left out"
        stages?.let { t ->
            out += if (t.waitMs > t.addMs) {
                "Took ${durationMs} ms, mostly waiting for frames to decode and align (${t.waitMs} ms)"
            } else {
                "Took ${durationMs} ms: adding frames ${t.addMs} ms, finishing ${t.toneMs} ms"
            }
        }
        return out
    }

    companion object {
        const val STEADY_PX: Float = 2f
        const val SHAKY_PX: Float = 12f
        const val LOCAL_MOTION_PX: Float = 6f
        const val LOW_FRAME_ACCEPTANCE: Float = 0.5f

        /** Typical and largest tile offset of [field], in full-resolution pixels. */
        /**
         * Camera shake as the magnitude of the median tile offset (medians of dx and dy taken apart, so
         * flat tiles that wander do not pull it), and the 90th percentile tile magnitude as the largest
         * local movement worth reporting.
         */
        fun shift(field: OffsetField): Pair<Float, Float> {
            if (field.dx.isEmpty()) return 0f to 0f
            val medianDx = field.dx.sorted()[field.dx.size / 2]
            val medianDy = field.dy.sorted()[field.dy.size / 2]
            val global = sqrt(medianDx * medianDx + medianDy * medianDy)
            val magnitudes = FloatArray(field.dx.size) { sqrt(field.dx[it] * field.dx[it] + field.dy[it] * field.dy[it]) }.sorted()
            val high = magnitudes[((magnitudes.size - 1) * LOCAL_PERCENTILE).roundToInt()]
            return global to max(global, high)
        }

        private fun fmt(value: Float): String = String.format(Locale.US, "%.1f", value)

        private fun pct(value: Float): Int = (value * PERCENT).roundToInt()

        private const val PERCENT: Float = 100f
        private const val LOCAL_PERCENTILE: Float = 0.9f
    }
}
