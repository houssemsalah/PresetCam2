package com.presetcam.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/** One physical sensor behind the logical back camera, as measured from its characteristics. */
data class PhysicalLens(
    val id: String,
    /** Logical zoom ratio at which this lens shows its full, uncropped field of view. */
    val zoomBase: Float,
    val equivalentFocalMm: Float,
)

/**
 * Pure lens logic shared by the engine and the UI. On the S25 Ultra the probe measured bases
 * 0.6 (id 2), 1.0 (id 5), 2.74 (id 6) and 5.06 (id 7); 2x and 10x are in-sensor crops.
 */
object LensMap {
    private const val LOCK_TOLERANCE: Float = 0.03f
    private const val DEDUPE_TOLERANCE: Float = 0.05f
    private const val CROP_FACTOR: Float = 2f
    private const val LABEL_SNAP: Float = 0.1f

    /** The lens whose native field of view is [zoom], if any; only those zooms can be lens-locked. */
    fun lensAt(zoom: Float, lenses: List<PhysicalLens>): PhysicalLens? =
        lenses.firstOrNull { abs(zoom - it.zoomBase) <= it.zoomBase * LOCK_TOLERANCE }

    /** Lens bases plus the 2x in-sensor crop of the main and the longest lens, inside the reported zoom range. */
    fun stops(lenses: List<PhysicalLens>, minZoom: Float, maxZoom: Float): List<Float> {
        if (lenses.isEmpty()) return emptyList()
        val main = lenses.minByOrNull { abs(it.zoomBase - 1f) }
        val longest = lenses.maxByOrNull { it.zoomBase }
        val candidates = lenses.map { it.zoomBase } +
            listOfNotNull(main?.zoomBase?.times(CROP_FACTOR), longest?.zoomBase?.times(CROP_FACTOR)?.coerceAtMost(maxZoom))
        return candidates
            .filter { it >= minZoom - 0.001f && it <= maxZoom + 0.001f }
            .sorted()
            .fold(emptyList()) { acc, value ->
                val last = acc.lastOrNull()
                if (last != null && abs(value - last) <= last * DEDUPE_TOLERANCE) acc else acc + value
            }
    }

    /** "3" for 2.74, "0.6" for 0.6: how a stop is labelled, never what is applied. */
    fun label(zoom: Float): String {
        val nearest = zoom.roundToInt()
        return when {
            zoom >= 1f && abs(zoom - nearest) <= LABEL_SNAP * nearest -> "$nearest"
            zoom < 1f -> String.format(java.util.Locale.US, "%.1f", zoom)
            else -> String.format(java.util.Locale.US, "%.1f", zoom).removeSuffix(".0")
        }
    }
}
