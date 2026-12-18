package com.presetcam.domain

/**
 * Built-in presets. The first eight are the agreed v1 set; the rest follow published guidance
 * (sources in PRESETS.md) and the S25 Ultra probe: 4K tops out at 30 fps, 1080p at 60, 24 fps is
 * a native rate, and the logical camera's longest exposure is ~176 ms. Every value maps to a
 * real control; looks are ISP tone curves (see [Look]).
 */
object DefaultPresets {
    private const val NANOS_PER_SECOND: Long = 1_000_000_000L

    val DAILY: CameraPreset = CameraPreset(
        id = "builtin.daily",
        name = "Daily",
        category = PresetCategory.NATURAL,
        builtIn = true,
    )

    val DAYLIGHT_RAW: CameraPreset = CameraPreset(
        id = "builtin.daylight_raw",
        name = "Daylight RAW",
        category = PresetCategory.NATURAL,
        photoFormat = PhotoFormat.RAW_JPEG,
        whiteBalance = WhiteBalance.Preset(WbIlluminant.DAYLIGHT),
        builtIn = true,
    )

    val PORTRAIT_3X: CameraPreset = CameraPreset(
        id = "builtin.portrait_3x",
        name = "Portrait 3x",
        category = PresetCategory.PORTRAIT,
        zoomRatio = 3f,
        extension = ExtensionKind.BOKEH,
        subject = SubjectHint.PEOPLE,
        builtIn = true,
    )

    val NIGHT: CameraPreset = CameraPreset(
        id = "builtin.night",
        name = "Night",
        category = PresetCategory.NIGHT,
        extension = ExtensionKind.NIGHT,
        builtIn = true,
    )

    val TRIPOD_NIGHT_RAW: CameraPreset = CameraPreset(
        id = "builtin.tripod_night_raw",
        name = "Tripod night RAW",
        category = PresetCategory.NIGHT,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(iso = 100),
        focus = FocusSetting.Infinity,
        subject = SubjectHint.STATIC,
        onTripod = true,
        builtIn = true,
    )

    val ACTION: CameraPreset = CameraPreset(
        id = "builtin.action",
        name = "Action",
        category = PresetCategory.NATURAL,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 1000),
        subject = SubjectHint.MOTION,
        builtIn = true,
    )

    val ZOOM_5X: CameraPreset = CameraPreset(
        id = "builtin.zoom_5x",
        name = "Zoom 5x",
        category = PresetCategory.NATURAL,
        zoomRatio = 5f,
        builtIn = true,
    )

    val VIDEO_4K60: CameraPreset = CameraPreset(
        id = "builtin.video_4k60",
        name = "Video 4K60",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        whiteBalance = WhiteBalance.Locked,
        video = VideoSettings(quality = VideoQuality.UHD, fps = 60, audio = true),
        builtIn = true,
    )

    // ---- Everyday & occasions -------------------------------------------------------------

    /** Expose for the highlights (−⅓ EV); warm light from the Golden look with skin kept natural; RAW+JPEG. */
    val GOLDEN_HOUR: CameraPreset = CameraPreset(
        id = "builtin.golden_hour",
        name = "Golden hour",
        category = PresetCategory.LANDSCAPE,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(evThirds = -1),
        // Auto WB keeps skin neutral; the warmth comes from the Golden look, which protects skin.
        whiteBalance = WhiteBalance.Auto,
        subject = SubjectHint.STATIC,
        look = Look.GOLDEN,
        builtIn = true,
    )

    /** Wide scenes: lowest-noise main sensor, highlights protected, natural tone. */
    val LANDSCAPE: CameraPreset = CameraPreset(
        id = "builtin.landscape",
        name = "Landscape",
        category = PresetCategory.LANDSCAPE,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(evThirds = -1),
        focus = FocusSetting.Infinity,
        subject = SubjectHint.STATIC,
        look = Look.NATURAL,
        builtIn = true,
    )

    /** Ultra-wide for rooms and buildings; slight underexposure keeps windows from clipping. */
    val ARCHITECTURE: CameraPreset = CameraPreset(
        id = "builtin.architecture",
        name = "Architecture 0.6x",
        category = PresetCategory.LANDSCAPE,
        zoomRatio = 0.6f,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(evThirds = -1),
        subject = SubjectHint.STATIC,
        look = Look.NATURAL,
        builtIn = true,
    )

    /** Portrait without vendor blur: 3x tele (~61 mm) flatters faces, 1/125 s rule applies. */
    val PORTRAIT_NATURAL: CameraPreset = CameraPreset(
        id = "builtin.portrait_natural",
        name = "Portrait 3x natural",
        category = PresetCategory.PORTRAIT,
        zoomRatio = 3f,
        subject = SubjectHint.PEOPLE,
        look = Look.WARM_FILM,
        builtIn = true,
    )

    /** Food: warmer tones, a touch brighter, no flash, 2x to avoid wide-angle distortion. */
    val FOOD: CameraPreset = CameraPreset(
        id = "builtin.food",
        name = "Food",
        category = PresetCategory.FOOD,
        zoomRatio = 2f,
        exposure = ExposureSettings(evThirds = 1),
        look = Look.WARM_FILM,
        builtIn = true,
    )

    /** Close-up: the ultra-wide focuses down to ~5 cm on this phone. */
    val MACRO: CameraPreset = CameraPreset(
        id = "builtin.macro",
        name = "Close-up",
        category = PresetCategory.NATURAL,
        zoomRatio = 0.6f,
        subject = SubjectHint.STATIC,
        look = Look.NATURAL,
        builtIn = true,
    )

    /** Concerts: 1/250 s freezes performers; ISO follows (capped at the sensor's 3200); −⅔ EV for stage lights. */
    val CONCERT: CameraPreset = CameraPreset(
        id = "builtin.concert",
        name = "Concert",
        category = PresetCategory.SPORT,
        zoomRatio = 3f,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 250, evThirds = -2),
        subject = SubjectHint.MOTION,
        builtIn = true,
    )

    /** Kids and pets: shutter priority at 1/500 s, ISO follows the light. */
    val KIDS_PETS: CameraPreset = CameraPreset(
        id = "builtin.kids_pets",
        name = "Kids & pets",
        category = PresetCategory.SPORT,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 500),
        subject = SubjectHint.MOTION,
        builtIn = true,
    )

    /** Night streets without vendor Night processing: −⅓ EV keeps lights from clipping, tungsten look. */
    val NIGHT_CITY: CameraPreset = CameraPreset(
        id = "builtin.night_city",
        name = "Night city",
        category = PresetCategory.NIGHT,
        exposure = ExposureSettings(evThirds = -1),
        look = Look.NIGHT_TUNGSTEN,
        builtIn = true,
    )

    // ---- Selfies & social -----------------------------------------------------------------

    val SELFIE_NATURAL: CameraPreset = CameraPreset(
        id = "builtin.selfie_natural",
        name = "Selfie natural",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        exposure = ExposureSettings(evThirds = 1),
        subject = SubjectHint.PEOPLE,
        look = Look.NATURAL,
        builtIn = true,
    )

    val SELFIE_BRIGHT: CameraPreset = CameraPreset(
        id = "builtin.selfie_bright",
        name = "Selfie bright",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        exposure = ExposureSettings(evThirds = 1),
        subject = SubjectHint.PEOPLE,
        look = Look.BRIGHT,
        builtIn = true,
    )

    val SELFIE_WARM: CameraPreset = CameraPreset(
        id = "builtin.selfie_warm",
        name = "Selfie warm glow",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        subject = SubjectHint.PEOPLE,
        look = Look.GOLDEN,
        builtIn = true,
    )

    val SELFIE_PORTRAIT: CameraPreset = CameraPreset(
        id = "builtin.selfie_portrait",
        name = "Selfie portrait",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        extension = ExtensionKind.BOKEH,
        subject = SubjectHint.PEOPLE,
        builtIn = true,
    )

    val SELFIE_NIGHT: CameraPreset = CameraPreset(
        id = "builtin.selfie_night",
        name = "Selfie night",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        extension = ExtensionKind.NIGHT,
        subject = SubjectHint.PEOPLE,
        builtIn = true,
    )

    /** Reels / TikTok / Shorts: 1080p (records 1080x1920 held upright), 30 fps, rich look. */
    val REELS: CameraPreset = CameraPreset(
        id = "builtin.reels",
        name = "Reels 1080p",
        category = PresetCategory.SOCIAL,
        mode = CaptureMode.VIDEO,
        look = Look.RICH,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 30, audio = true),
        builtIn = true,
    )

    val VLOG_SELFIE: CameraPreset = CameraPreset(
        id = "builtin.vlog_selfie",
        name = "Vlog selfie",
        category = PresetCategory.SOCIAL,
        facing = CameraFacing.FRONT,
        mode = CaptureMode.VIDEO,
        look = Look.BRIGHT,
        subject = SubjectHint.PEOPLE,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 30, audio = true),
        builtIn = true,
    )

    // ---- Cinematic ------------------------------------------------------------------------

    /** 24 fps at a 180° shutter (1/48 s), locked white balance, teal & orange grade. */
    val CINEMATIC_24: CameraPreset = CameraPreset(
        id = "builtin.cinematic_24",
        name = "Cinematic 24",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 48),
        whiteBalance = WhiteBalance.Locked,
        look = Look.TEAL_ORANGE,
        video = VideoSettings(quality = VideoQuality.UHD, fps = 24, audio = true),
        builtIn = true,
    )

    /** Shoot flat, grade later: 4K 24 at 180°, flat curve, locked WB. */
    val CINEMATIC_FLAT: CameraPreset = CameraPreset(
        id = "builtin.cinematic_flat",
        name = "Cinematic flat",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 48),
        whiteBalance = WhiteBalance.Locked,
        look = Look.FLAT_LOG,
        video = VideoSettings(quality = VideoQuality.UHD, fps = 24, audio = true),
        builtIn = true,
    )

    /** City lights at night: 24 fps 180°, tungsten balance keeps street lamps from going orange. */
    val CINEMATIC_NIGHT: CameraPreset = CameraPreset(
        id = "builtin.cinematic_night",
        name = "Cinematic night",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 48),
        whiteBalance = WhiteBalance.Preset(WbIlluminant.INCANDESCENT),
        look = Look.NIGHT_TUNGSTEN,
        video = VideoSettings(quality = VideoQuality.UHD, fps = 24, audio = true),
        builtIn = true,
    )

    /** Smooth motion / 2.5x slow-down in a 24 fps edit: 1080p 60 at 180° (1/120 s). */
    val SMOOTH_60: CameraPreset = CameraPreset(
        id = "builtin.smooth_60",
        name = "Smooth 60",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 120),
        whiteBalance = WhiteBalance.Locked,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 60, audio = true),
        builtIn = true,
    )

    // ---- GPU filters (saturation, black & white, grain) -----------------------------------

    /** Classic street black & white: contrasty tone, visible grain. */
    val MONO_STREET: CameraPreset = CameraPreset(
        id = "builtin.mono_street",
        name = "Mono street",
        category = PresetCategory.FILM,
        exposure = ExposureSettings(evThirds = -1),
        look = Look.RICH,
        filter = FilterSettings(monochrome = true, grain = 0.35f),
        builtIn = true,
    )

    /** Colour negative film feel: warm curve, slightly muted colour, fine grain. */
    val FILM_400: CameraPreset = CameraPreset(
        id = "builtin.film_400",
        name = "Film 400",
        category = PresetCategory.FILM,
        look = Look.WARM_FILM,
        filter = FilterSettings(saturation = 0.9f, grain = 0.25f),
        builtIn = true,
    )

    /** Punchy feed photos: rich contrast with extra colour. */
    val VIVID: CameraPreset = CameraPreset(
        id = "builtin.vivid",
        name = "Vivid",
        category = PresetCategory.SOCIAL,
        look = Look.RICH,
        filter = FilterSettings(saturation = 1.25f),
        builtIn = true,
    )

    /** Muted, faded colour for a calm, editorial feed. */
    val MUTED: CameraPreset = CameraPreset(
        id = "builtin.muted",
        name = "Muted fade",
        category = PresetCategory.SOCIAL,
        look = Look.MATTE,
        filter = FilterSettings(saturation = 0.75f),
        builtIn = true,
    )

    /** Black & white selfie with soft grain. */
    val SELFIE_MONO: CameraPreset = CameraPreset(
        id = "builtin.selfie_mono",
        name = "Selfie B&W",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        exposure = ExposureSettings(evThirds = 1),
        subject = SubjectHint.PEOPLE,
        look = Look.RICH,
        filter = FilterSettings(monochrome = true, grain = 0.15f),
        builtIn = true,
    )

    /** Black & white film motion: 4K 24 at 180°, animated grain. */
    val CINEMATIC_MONO: CameraPreset = CameraPreset(
        id = "builtin.cinematic_mono",
        name = "Cinematic B&W",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 48),
        whiteBalance = WhiteBalance.Locked,
        look = Look.RICH,
        filter = FilterSettings(monochrome = true, grain = 0.3f),
        video = VideoSettings(quality = VideoQuality.UHD, fps = 24, audio = true),
        builtIn = true,
    )

    /** Teal & orange with film grain and slightly lifted colour. */
    val CINEMATIC_FILM: CameraPreset = CameraPreset(
        id = "builtin.cinematic_film",
        name = "Cinematic film",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 48),
        whiteBalance = WhiteBalance.Locked,
        look = Look.TEAL_ORANGE,
        filter = FilterSettings(saturation = 1.1f, grain = 0.2f),
        video = VideoSettings(quality = VideoQuality.UHD, fps = 24, audio = true),
        builtIn = true,
    )

    val ALL: List<CameraPreset> = listOf(
        DAILY, DAYLIGHT_RAW, PORTRAIT_3X, NIGHT, TRIPOD_NIGHT_RAW, ACTION, ZOOM_5X, VIDEO_4K60,
        GOLDEN_HOUR, LANDSCAPE, ARCHITECTURE, PORTRAIT_NATURAL, FOOD, MACRO, CONCERT, KIDS_PETS, NIGHT_CITY,
        SELFIE_NATURAL, SELFIE_BRIGHT, SELFIE_WARM, SELFIE_PORTRAIT, SELFIE_NIGHT, REELS, VLOG_SELFIE,
        CINEMATIC_24, CINEMATIC_FLAT, CINEMATIC_NIGHT, SMOOTH_60,
        MONO_STREET, FILM_400, VIVID, MUTED, SELFIE_MONO, CINEMATIC_MONO, CINEMATIC_FILM,
    )
}
