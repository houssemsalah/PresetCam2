package com.presetcam.domain

/** How far the camera's focus distances can be trusted (Camera2 LENS_INFO_FOCUS_DISTANCE_CALIBRATION). */
enum class FocusCalibration {
    /** Distances are in real dioptres (1 / metres). */
    CALIBRATED,

    /** Dioptres, but only roughly right. */
    APPROXIMATE,

    /** Only the order is right (near to far); the numbers are not distances. */
    UNCALIBRATED,

    /** Not reported. */
    UNKNOWN,
}

/**
 * What the currently selected camera actually supports, read from CameraCharacteristics /
 * CameraX at runtime. The planner never assumes a capability that is not listed here.
 */
data class CameraCapabilities(
    /** `null` when the camera lacks REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR. */
    val isoRange: IntRange?,
    /** Sensor exposure-time range in nanoseconds; `null` without MANUAL_SENSOR. */
    val exposureTimeRangeNs: LongRange?,
    /** LENS_INFO_MINIMUM_FOCUS_DISTANCE in dioptres; 0 means fixed focus (no manual focus). */
    val minFocusDistanceDiopters: Float,
    val supportsRaw: Boolean,
    val supportsRawPlusJpeg: Boolean,
    val minZoom: Float,
    val maxZoom: Float,
    /** 35 mm-equivalent focal length at zoom ratio 1.0. */
    val equivalentFocalMmAt1x: Float,
    /** Zoom pills: each lens's own field of view, plus in-sensor crops marked as such. */
    val zoomStops: List<ZoomStop>,
    val extensions: Set<ExtensionKind>,
    /**
     * Vendor extensions that honour a zoom ratio (CONTROL_ZOOM_RATIO among the extension's capture
     * request keys, Android 13+). Empty when unknown: an extension is then assumed to shoot at 1x, as
     * the S25 Ultra's Portrait (Bokeh) did with a 2.74x plan (R24).
     */
    val zoomableExtensions: Set<ExtensionKind> = emptySet(),
    /** For each supported recording quality, the fixed frame rates (e.g. 30, 60) available. */
    val videoFps: Map<VideoQuality, Set<Int>>,
    /**
     * Slow-motion (constrained high-speed) frame rates per quality: only sizes the camera lists
     * in its high-speed configurations with a fixed range (e.g. 240-240) that CameraX's
     * high-speed Recorder also supports. Empty when the camera has no high-speed video.
     */
    val highSpeedFps: Map<VideoQuality, Set<Int>> = emptyMap(),
    /** Physical lenses behind the logical camera (empty for single-sensor cameras). */
    val lenses: List<PhysicalLens> = emptyList(),
    val supportsUltraHdr: Boolean = false,
    val supportsHlgVideo: Boolean = false,
    val supportsVideoStabilization: Boolean = false,
    val supportsPreviewStabilization: Boolean = false,
    val hasFlash: Boolean = false,
    /** White-balance presets in CONTROL_AWB_AVAILABLE_MODES; null when unknown (not validated). */
    val awbPresets: Set<WbIlluminant>? = null,
    /**
     * The sensor's colour calibration (ColorMatrix, ForwardMatrix, illuminants) when the camera
     * takes manual gains and a colour matrix (MANUAL_POST_PROCESSING with TRANSFORM_MATRIX), for
     * Kelvin white balance ([ManualWhiteBalance]); null when it can't.
     */
    val wbCalibration: com.presetcam.domain.raw.DngColour? = null,
    /** Logical camera's aperture (LENS_INFO_AVAILABLE_APERTURES[0]); 0 when unknown. */
    val aperture: Float = 0f,
    /** Real focal length (mm) and sensor diagonal (mm) of the logical camera, for hyperfocal maths. */
    val focalLengthMm: Float = 0f,
    val sensorDiagonalMm: Float = 0f,
    val isFront: Boolean = false,
    /** JPEG sizes the camera lists for apps, high-resolution ones included; empty when unknown. */
    val photoSizes: List<PhotoSize> = emptyList(),
    /**
     * RAW_SENSOR sizes of the logical camera's stream map: the only RAW sizes CameraX can pick, also
     * for a locked lens. A lens whose own RAW size is not among them cannot stream RAW (R3).
     */
    val rawSizes: List<PhotoSize> = emptyList(),
    /** LENS_INFO_FOCUS_DISTANCE_CALIBRATION: whether focus distances are real metres. */
    val focusCalibration: FocusCalibration = FocusCalibration.UNKNOWN,
) {
    val supportsManualSensor: Boolean get() = isoRange != null && exposureTimeRangeNs != null
    val supportsManualFocus: Boolean get() = minFocusDistanceDiopters > 0f

    /** True when a focus distance shown in metres is only approximate (spec B-21). */
    val focusDistanceApproximate: Boolean get() = focusCalibration != FocusCalibration.CALIBRATED

    /** Zoom ratios where a lens shows its own field of view (no crop). */
    val lensZoomStops: List<Float> get() = zoomStops.filter { it.kind == ZoomStop.Kind.LENS }.map { it.zoom }

    /** The main (widest non-ultra-wide) lens, which has the lowest-noise sensor on this phone. */
    val mainLens: PhysicalLens? get() = lenses.minByOrNull { kotlin.math.abs(it.zoomBase - 1f) }

    /** True when [zoom] is served by the main lens (its own view or its crop). */
    fun isMainSensor(zoom: Float): Boolean {
        val main = mainLens ?: return true
        return LensMap.servingLens(zoom, lenses)?.id == main.id
    }
}
