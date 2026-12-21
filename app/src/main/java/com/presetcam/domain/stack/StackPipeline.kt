package com.presetcam.domain.stack

import kotlinx.coroutines.Deferred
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

    /** Frames up to this size (16.8 MP) are decoded and aligned one ahead of the merge. */
    const val PREFETCH_MAX_PIXELS: Long = 16_800_000L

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
     * Stacks [count] frames for SMART or NIGHT. [frame] decodes one on demand and may be called from
     * a background thread. While one frame is added on [threads] workers, the next one is already
     * decoded and aligned, so decoding and alignment no longer wait for the merge; frames above
     * [PREFETCH_MAX_PIXELS] go one at a time to keep memory down.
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
        // The reference frame is not kept in a local: the merger has copied it into its sums, and
        // its 50 MB of pixels must be collectable before the finishing step's memory peak.
        val merger = StackMerger(frame(referenceIndex))
        val others = (0 until count).filter { it != referenceIndex }
        val records = mutableListOf<FrameRecord>()
        val prefetch = merger.width.toLong() * merger.height <= PREFETCH_MAX_PIXELS
        val workers = max(1, threads)

        fun load(index: Int): Loaded {
            val next = frame(index)
            if (next.width != merger.width || next.height != merger.height) return Loaded(index, next, null)
            return Loaded(index, next, merger.prepare(next))
        }

        coroutineScope {
            var pending: Deferred<Loaded>? = others.firstOrNull()?.let { first -> async { load(first) } }
            others.forEachIndexed { n, _ ->
                progress("Merging ${n + 2}/$count")
                val current = pending!!.await()
                pending = null
                val nextIndex = others.getOrNull(n + 1)
                // Prefetch the next frame while this one is merged, unless frames are very large.
                if (nextIndex != null && prefetch) pending = async { load(nextIndex) }
                add(current, merger, records, workers)
                if (nextIndex != null && !prefetch) pending = async { load(nextIndex) }
            }
        }
        val tone = if (mode == MultiFrame.NIGHT) StackTone.night(merger.frames) else StackTone.smart()
        val note = if (merger.acceptance < LOW_ACCEPTANCE) "Lots of movement: moving parts come from one frame" else null
        Output(merger.result(tone), referenceIndex, merger.frames, merger.acceptance, note, records)
    }

    private class Loaded(val index: Int, val frame: ArgbFrame, val prepared: StackMerger.Prepared?)

    private suspend fun add(loaded: Loaded, merger: StackMerger, records: MutableList<FrameRecord>, workers: Int) {
        val prepared = loaded.prepared
        if (prepared == null) {
            records += FrameRecord(loaded.index, 0f, 0f, 0f, skipped = true)
            return
        }
        val next = loaded.frame
        val (shift, maxShift) = MergeReport.shift(prepared.field)
        records += FrameRecord(loaded.index, shift, maxShift, prepared.accepted)
        val rows = (next.height + workers - 1) / workers
        coroutineScope {
            (0 until workers).map { t ->
                async { merger.accumulate(next, prepared, t * rows, min(next.height, (t + 1) * rows)) }
            }.awaitAll()
        }
        merger.frameDone(prepared)
    }

    /** Fuses an exposure bracket (HDR merge) around the exposure closest to 0 EV. */
    suspend fun fuse(exposures: List<ExposureFusion.Exposure>): Output = withContext(Dispatchers.Default) {
        require(exposures.isNotEmpty()) { "No exposures to fuse" }
        val referenceIndex = hdrReferenceIndex(exposures.map { it.ev })
        Output(ExposureFusion.fuse(exposures, referenceIndex), referenceIndex, exposures.size, 1f, null)
    }
}
