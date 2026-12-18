package com.presetcam.domain.stack

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The merge itself, free of Android: Smart and Night stack frames with [StackMerger], HDR fuses
 * exposures with [ExposureFusion]. The app's processor decodes JPEGs and calls this; the
 * image-quality regression tests call exactly the same code with synthetic frames.
 */
object StackPipeline {
    /** The first frames compete to be the reference: the sharpest decides the moment. */
    const val REFERENCE_CANDIDATES: Int = 3

    /** Below this share of accepted tiles the photo note says that moving parts come from one frame. */
    const val LOW_ACCEPTANCE: Float = 0.6f

    data class Output(
        val frame: ArgbFrame,
        val referenceIndex: Int,
        val framesMerged: Int,
        /** Share of tiles the other frames contributed (1 = everything merged, no motion). */
        val acceptance: Float,
        val note: String?,
        /** Per-frame alignment and acceptance, reference excluded (empty for HDR). */
        val frames: List<FrameRecord> = emptyList(),
    )

    /** The sharpest of the first [REFERENCE_CANDIDATES] frames, by mean edge strength. */
    fun referenceIndex(sharpness: List<Float>): Int =
        sharpness.take(REFERENCE_CANDIDATES).withIndex().maxByOrNull { it.value }?.index ?: 0

    /** Index of the exposure closest to 0 EV: the HDR reference. */
    fun hdrReferenceIndex(evs: List<Float>): Int = evs.indices.minByOrNull { abs(evs[it]) } ?: 0

    /** Mean edge strength of a frame, the same measure the processor uses on a small decode. */
    fun sharpness(frame: ArgbFrame): Float = FrameStats.gradient(frame.luma(1)).values.average().toFloat()

    /**
     * Stacks [count] frames for SMART or NIGHT. [frame] decodes one on demand, so only the
     * reference and the current frame are in memory. Rows are merged on [threads] workers.
     */
    suspend fun stack(
        mode: MultiFrame,
        count: Int,
        referenceIndex: Int,
        threads: Int = 1,
        progress: (String) -> Unit = {},
        frame: (Int) -> ArgbFrame,
    ): Output = withContext(Dispatchers.Default) {
        require(mode == MultiFrame.SMART || mode == MultiFrame.NIGHT) { "Only Smart and Night stack frames" }
        require(count > 0 && referenceIndex in 0 until count) { "Bad frame count or reference" }
        val reference = frame(referenceIndex)
        val merger = StackMerger(reference)
        val others = (0 until count).filter { it != referenceIndex }
        val records = mutableListOf<FrameRecord>()
        others.forEachIndexed { n, index ->
            progress("Merging ${n + 2}/$count")
            val next = frame(index)
            if (next.width != reference.width || next.height != reference.height) {
                records += FrameRecord(index, 0f, 0f, 0f, skipped = true)
                return@forEachIndexed
            }
            val prepared = merger.prepare(next)
            val (shift, maxShift) = MergeReport.shift(prepared.field)
            records += FrameRecord(index, shift, maxShift, prepared.accepted)
            val workers = max(1, threads)
            val rows = (next.height + workers - 1) / workers
            coroutineScope {
                (0 until workers).map { t ->
                    async { merger.accumulate(next, prepared, t * rows, min(next.height, (t + 1) * rows)) }
                }.awaitAll()
            }
            merger.frameDone()
        }
        val tone = if (mode == MultiFrame.NIGHT) StackTone.night(merger.frames) else StackTone.smart()
        val note = if (merger.acceptance < LOW_ACCEPTANCE) "Lots of movement: moving parts come from one frame" else null
        Output(merger.result(tone), referenceIndex, merger.frames, merger.acceptance, note, records)
    }

    /** Fuses an exposure bracket (HDR merge) around the exposure closest to 0 EV. */
    suspend fun fuse(exposures: List<ExposureFusion.Exposure>): Output = withContext(Dispatchers.Default) {
        require(exposures.isNotEmpty()) { "No exposures to fuse" }
        val referenceIndex = hdrReferenceIndex(exposures.map { it.ev })
        Output(ExposureFusion.fuse(exposures, referenceIndex), referenceIndex, exposures.size, 1f, null)
    }
}
