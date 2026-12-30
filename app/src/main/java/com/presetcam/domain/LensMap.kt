package com.presetcam.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * One physical sensor behind the logical back camera, read from its own CameraCharacteristics.
 * A locked lens is planned with these values, not the logical camera's: on the S25 Ultra the
 * main lens alone allows 255 ms while the logical camera stops at 176 ms, and the 3x tele is
 * f/2.4 against f/1.7 on the main lens.
 */
data class PhysicalLens(
    val id: String,
    /** Logical zoom ratio at which this lens shows its full, uncropped field of view. */
    val zoomBase: Float,
    val equivalentFocalMm: Float,
    /** Closest focus in diopters (LENS_INFO_MINIMUM_FOCUS_DISTANCE); 0 = fixed focus or unknown. */
    val minFocusDiopters: Float = 0f,
    /** LENS_INFO_AVAILABLE_APERTURES[0]; 0 when the lens does not report it. */
    val aperture: Float = 0f,
    /** Real focal length in mm (LENS_INFO_AVAILABLE_FOCAL_LENGTHS[0]); 0 when unknown. */
    val focalLengthMm: Float = 0f,
    /** Sensor diagonal in mm (SENSOR_INFO_PHYSICAL_SIZE); 0 when unknown. */
    val sensorDiagonalMm: Float = 0f,
    val isoRange: IntRange? = null,
    val exposureTimeRangeNs: LongRange? = null,
    /** LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION contains ON. */
    val hasOis: Boolean = false,
    /** JPEG_R (Ultra HDR) is in this lens's own stream configuration map. */
    val supportsUltraHdr: Boolean = false,
    /** REQUEST_AVAILABLE_CAPABILITIES_RAW in this lens's own characteristics: it saves its own DNG. */
    val supportsRaw: Boolean = false,
    /** Largest normal JPEG size of this lens's own stream map (the S25 Ultra 3x lens tops out at 4000x3000, not 4080x3060). */
    val maxPhotoSize: PhotoSize? = null,
    /** Largest RAW_SENSOR size of this lens's own map; a RAW or RAW+JPEG stream must use it (3x lens: 4000x3000). */
    val maxRawSize: PhotoSize? = null,
)

/** A zoom pill: a lens's own field of view, or an in-sensor crop of a lens. */
data class ZoomStop(val zoom: Float, val kind: Kind, val lensZoomBase: Float) {
    enum class Kind { LENS, CROP }
}

/**
 * Pure lens logic shared by the planner, the engine and the UI. On the S25 Ultra the probe
 * measured bases 0.599 (id 2), 1.0 (id 5), 2.74 (id 6) and 5.06 (id 7); 2x and 10x are
 * in-sensor crops of the main and 5x lenses, never "native".
 */
object LensMap {
    private const val LOCK_TOLERANCE: Float = 0.03f
    private const val DEDUPE_TOLERANCE: Float = 0.05f
    /** A lens base within this share below the reported minimum zoom still counts as reachable. */
    private const val RANGE_TOLERANCE: Float = 0.02f
    private const val CROP_FACTOR: Float = 2f
    private const val LABEL_SNAP: Float = 0.1f

    /** The lens whose native field of view is [zoom], if any; only those zooms can be lens-locked. */
    fun lensAt(zoom: Float, lenses: List<PhysicalLens>): PhysicalLens? =
        lenses.firstOrNull { abs(zoom - it.zoomBase) <= it.zoomBase * LOCK_TOLERANCE }

    /**
     * How many times the JPEG of a capture with a RAW stream is enlarged at [zoom] (review C2): with
     * RAW on, the camera crops the serving lens's binned frame and scales the crop up, so 2x on the
     * main lens is a 3 MP crop enlarged 2x (PRE-SHOT-15), while a JPEG-only session at the same
     * zoom uses the sensor's own crop at full detail (PRE-SHOT-13). 1 at a lens's own zoom.
     */
    fun rawStreamEnlargement(zoom: Float, lenses: List<PhysicalLens>): Float {
        val lens = servingLens(zoom, lenses) ?: return 1f
        if (lensAt(zoom, lenses) != null) return 1f
        return (zoom / lens.zoomBase).coerceAtLeast(1f)
    }

    /** Enlargement from which a RAW-stream JPEG's grain is read at two pixels as well as one ([rawStreamEnlargement]). */
    const val ENLARGED_CROP: Float = 1.2f

    /** The lens that produces [zoom]: the longest lens whose base is at or below it (within tolerance). */
    fun servingLens(zoom: Float, lenses: List<PhysicalLens>): PhysicalLens? =
        lensAt(zoom, lenses) ?: lenses.filter { it.zoomBase <= zoom }.maxByOrNull { it.zoomBase } ?: lenses.minByOrNull { it.zoomBase }

    /**
     * A preset asking for the nominal value of a lens ("3" for the 2.74x tele, "5" for 5.06x,
     * "0.6" for 0.599x) means that lens: returns its exact base, otherwise [zoom] unchanged.
     */
    fun snapNominal(zoom: Float, lenses: List<PhysicalLens>): Float {
        lensAt(zoom, lenses)?.let { return it.zoomBase }
        return lenses.firstOrNull { label(it.zoomBase) == label(zoom) && abs(zoom - it.zoomBase) <= it.zoomBase * LABEL_SNAP }
            ?.zoomBase ?: zoom
    }

    private fun inRange(value: Float, minZoom: Float, maxZoom: Float): Boolean =
        value >= minZoom * (1f - RANGE_TOLERANCE) && value <= maxZoom * (1f + RANGE_TOLERANCE)

    /** Each lens's own field of view inside the zoom range: the only optical stops. */
    fun lensStops(lenses: List<PhysicalLens>, minZoom: Float, maxZoom: Float): List<Float> =
        lenses.map { it.zoomBase }.filter { inRange(it, minZoom, maxZoom) }.sorted().dedupe()

    /** 2x in-sensor crops of the main and the longest lens; never counted as native. */
    fun cropStops(lenses: List<PhysicalLens>, minZoom: Float, maxZoom: Float): List<Float> {
        if (lenses.isEmpty()) return emptyList()
        val lensBases = lensStops(lenses, minZoom, maxZoom)
        val main = lenses.minByOrNull { abs(it.zoomBase - 1f) }
        val longest = lenses.maxByOrNull { it.zoomBase }
        return listOfNotNull(main?.zoomBase?.times(CROP_FACTOR), longest?.zoomBase?.times(CROP_FACTOR)?.coerceAtMost(maxZoom))
            .filter { inRange(it, minZoom, maxZoom) }
            .filter { crop -> lensBases.none { abs(it - crop) <= it * DEDUPE_TOLERANCE } }
            .sorted()
            .dedupe()
    }

    /** Lens stops and crop stops, labelled, in zoom order: what the zoom pills offer. */
    fun stops(lenses: List<PhysicalLens>, minZoom: Float, maxZoom: Float): List<ZoomStop> {
        val optical = lensStops(lenses, minZoom, maxZoom).map { ZoomStop(it, ZoomStop.Kind.LENS, it) }
        val crops = cropStops(lenses, minZoom, maxZoom).map { crop ->
            ZoomStop(crop, ZoomStop.Kind.CROP, servingLens(crop, lenses)?.zoomBase ?: 1f)
        }
        return (optical + crops).sortedBy { it.zoom }
    }

    /**
     * Focus enhancer target: the longest lens shorter than [active] that focuses closer. A
     * locked tele hands over to the main lens; the main lens hands over to the ultra-wide.
     */
    fun closeFocusFallback(lenses: List<PhysicalLens>, active: PhysicalLens): PhysicalLens? =
        lenses.filter { it.zoomBase < active.zoomBase && it.minFocusDiopters > active.minFocusDiopters }
            .maxByOrNull { it.zoomBase }

    /** "3" for 2.74, "0.6" for 0.6: how a stop is labelled, never what is applied. */
    fun label(zoom: Float): String {
        val nearest = zoom.roundToInt()
        return when {
            zoom >= 1f && abs(zoom - nearest) <= LABEL_SNAP * nearest -> "$nearest"
            zoom < 1f -> String.format(java.util.Locale.US, "%.1f", zoom)
            else -> String.format(java.util.Locale.US, "%.1f", zoom).removeSuffix(".0")
        }
    }

    private fun List<Float>.dedupe(): List<Float> = fold(emptyList()) { acc, value ->
        val last = acc.lastOrNull()
        if (last != null && abs(value - last) <= last * DEDUPE_TOLERANCE) acc else acc + value
    }
}
