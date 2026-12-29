package com.presetcam.domain.raw

import com.presetcam.domain.image.MemoryBudget
import com.presetcam.domain.stack.MultiFrame

/**
 * Where the JPEG of a RAW+JPEG burst comes from (ledger IQ4).
 *
 * A night stack shot as RAW+JPEG (Tripod night RAW) merges its DNGs into the gallery DNG
 * ([RawMerge]) and used to merge the camera's JPEG frames a second time for the JPEG. That JPEG
 * merge holds seven full-size planes ([com.presetcam.domain.stack.StackPipeline.peakPlanes]: 333 MB
 * at 12.5 MP), so after a 16-frame RAW burst (317 MB free on the S25 Ultra, run 20261225_202200)
 * its memory plan fell to half size and the photo was saved at 1530 × 2040 (3.1 MP) next to a
 * full 12.5 MP DNG. Now the JPEG is the merged DNG itself developed at the sensor's full size by
 * [RawDevelop], which needs about four planes, as Expert RAW and ProRAW render their photo from
 * the merged RAW: one merge, one picture in both files, and 16 frames of light in the JPEG too.
 *
 * Only the night stack: a Smart burst is short and its JPEG merge fits; time stacks (long
 * exposure, light trails, astro) blend by design and the RAW merge rejects motion.
 */
object RawNightRender {
    /**
     * Full-size 4-byte planes [RawDevelop.develop] holds at its peak, the file's bytes included:
     * the merged 12.5 MP DNG of that run developed in a 200 MB heap and not in 170 MB.
     */
    const val DEVELOP_PEAK_PLANES: Double = 4.0

    /** True when a [mode] burst's JPEG is developed from its merged RAW ([merged]: the RAW merge was written). */
    fun fromMergedRaw(mode: MultiFrame, merged: Boolean): Boolean = merged && mode == MultiFrame.NIGHT

    /** Heap the development of a [rawWidth] × [rawHeight] DNG needs at its peak. */
    fun developBytes(rawWidth: Int, rawHeight: Int): Long = MemoryBudget.bytes(rawWidth, rawHeight, DEVELOP_PEAK_PLANES)
}
