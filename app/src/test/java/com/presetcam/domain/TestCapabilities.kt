package com.presetcam.domain

/**
 * Physical lenses of the SM-S938B as the Camera Lab probe and the extract measured them
 * (review of PresetCam 0.1.0): ids, bases, apertures, closest focus, ISO and exposure limits,
 * OIS, and whether JPEG_R (Ultra HDR) is in each lens's own stream map.
 */
val S25_ULTRA_LENSES: List<PhysicalLens> = listOf(
    PhysicalLens(
        id = "2", zoomBase = 0.599f, equivalentFocalMm = 13.2f, minFocusDiopters = 20f, aperture = 1.9f,
        focalLengthMm = 2.2f, sensorDiagonalMm = 7.2f, isoRange = 50..3200, exposureTimeRangeNs = 10_000L..250_000_000L,
        hasOis = false, supportsUltraHdr = true,
    ),
    PhysicalLens(
        id = "5", zoomBase = 1.0f, equivalentFocalMm = 22.0f, minFocusDiopters = 10f, aperture = 1.7f,
        focalLengthMm = 6.3f, sensorDiagonalMm = 12.4f, isoRange = 12..3200, exposureTimeRangeNs = 10_000L..255_000_000L,
        hasOis = true, supportsUltraHdr = false,
    ),
    PhysicalLens(
        id = "6", zoomBase = 2.74f, equivalentFocalMm = 61.0f, minFocusDiopters = 2.5f, aperture = 2.4f,
        focalLengthMm = 9.0f, sensorDiagonalMm = 6.4f, isoRange = 50..3200, exposureTimeRangeNs = 10_000L..350_000_000L,
        hasOis = true, supportsUltraHdr = false,
    ),
    PhysicalLens(
        id = "7", zoomBase = 5.061f, equivalentFocalMm = 112.7f, minFocusDiopters = 1.25f, aperture = 3.4f,
        focalLengthMm = 14.6f, sensorDiagonalMm = 5.6f, isoRange = 50..3200, exposureTimeRangeNs = 10_000L..274_000_000L,
        hasOis = true, supportsUltraHdr = false,
    ),
)

/** Capabilities of the S25 Ultra rear logical camera (id 0) for planner tests. */
fun s25UltraRear(
    extensions: Set<ExtensionKind> = setOf(ExtensionKind.NIGHT, ExtensionKind.BOKEH, ExtensionKind.HDR, ExtensionKind.AUTO, ExtensionKind.FACE_RETOUCH),
    supportsRaw: Boolean = true,
    supportsRawPlusJpeg: Boolean = true,
    manualSensor: Boolean = true,
    videoFps: Map<VideoQuality, Set<Int>> = mapOf(
        VideoQuality.UHD to setOf(24, 30),
        VideoQuality.FHD to setOf(24, 30, 60),
        VideoQuality.HD to setOf(30),
    ),
    lenses: List<PhysicalLens> = S25_ULTRA_LENSES,
    supportsUltraHdr: Boolean = true,
    supportsHlgVideo: Boolean = true,
    awbPresets: Set<WbIlluminant>? = WbIlluminant.entries.toSet(),
): CameraCapabilities = CameraCapabilities(
    isoRange = if (manualSensor) 50..3200 else null,
    exposureTimeRangeNs = if (manualSensor) 10_000L..176_000_000L else null,
    minFocusDistanceDiopters = 10f,
    supportsRaw = supportsRaw,
    supportsRawPlusJpeg = supportsRawPlusJpeg,
    minZoom = 0.6f,
    maxZoom = 100f,
    equivalentFocalMmAt1x = 22f,
    zoomStops = LensMap.stops(lenses, 0.6f, 100f).ifEmpty { listOf(ZoomStop(1f, ZoomStop.Kind.LENS, 1f)) },
    extensions = extensions,
    videoFps = videoFps,
    lenses = lenses,
    supportsUltraHdr = supportsUltraHdr,
    supportsHlgVideo = supportsHlgVideo,
    supportsVideoStabilization = true,
    supportsPreviewStabilization = true,
    hasFlash = true,
    awbPresets = awbPresets,
    aperture = 1.7f,
    focalLengthMm = 6.3f,
    sensorDiagonalMm = 12.4f,
)

/** The S25 Ultra front camera (id 1): one lens, no stabilisation, no flash. */
fun s25UltraFront(): CameraCapabilities = CameraCapabilities(
    isoRange = 50..3200,
    exposureTimeRangeNs = 10_000L..100_000_000L,
    minFocusDistanceDiopters = 0f,
    supportsRaw = true,
    supportsRawPlusJpeg = true,
    minZoom = 1f,
    maxZoom = 4f,
    equivalentFocalMmAt1x = 25f,
    zoomStops = listOf(ZoomStop(1f, ZoomStop.Kind.LENS, 1f)),
    extensions = setOf(ExtensionKind.BOKEH, ExtensionKind.NIGHT, ExtensionKind.FACE_RETOUCH),
    videoFps = mapOf(VideoQuality.UHD to setOf(30), VideoQuality.FHD to setOf(30, 60)),
    supportsUltraHdr = true,
    supportsHlgVideo = true,
    supportsVideoStabilization = false,
    supportsPreviewStabilization = false,
    hasFlash = false,
    aperture = 2.2f,
    isFront = true,
)
