package com.presetcam.domain

import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RetouchStyle
import com.presetcam.domain.settings.CapturePriority
import com.presetcam.domain.settings.UltraHdrPriority
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.domain.stack.MultiFrame

/**
 * Built-in presets. The first eight are the agreed v1 set; the rest follow published guidance
 * (sources in PRESETS.md) and the S25 Ultra probe: 4K tops out at 30 fps, 1080p at 60, 24 fps is
 * a native rate, and the logical camera's longest exposure is ~176 ms (255 ms on the main lens
 * alone). Every value maps to a real control; looks are an ISP tone curve plus a GPU grade
 * (see [Look]). Zoom values are nominal ("3" = the 2.74x tele); the planner snaps them to the lens.
 */
object DefaultPresets {
    private const val NANOS_PER_SECOND: Long = 1_000_000_000L

    /**
     * The plain camera: no look, no filter, no merge, no preset effects. The phone's own colour and
     * tone, like Samsung's stock camera, first on the ring so it is one tap away.
     */
    val ORIGINAL: CameraPreset = CameraPreset(
        id = "builtin.original",
        name = "Original",
        category = PresetCategory.NATURAL,
        look = Look.NONE,
        builtIn = true,
    )

    val DAILY: CameraPreset = CameraPreset(
        id = "builtin.daily",
        name = "Daily",
        category = PresetCategory.NATURAL,
        look = Look.NATURAL,
        favourite = true,
        builtIn = true,
    )

    val DAYLIGHT_RAW: CameraPreset = CameraPreset(
        id = "builtin.daylight_raw",
        name = "Daylight RAW",
        category = PresetCategory.NATURAL,
        photoFormat = PhotoFormat.RAW_JPEG,
        whiteBalance = WhiteBalance.Preset(WbIlluminant.DAYLIGHT),
        look = Look.NATURAL,
        builtIn = true,
    )

    val PORTRAIT_3X: CameraPreset = CameraPreset(
        id = "builtin.portrait_3x",
        name = "Portrait 3x",
        category = PresetCategory.PORTRAIT,
        zoomRatio = 3f,
        extension = ExtensionKind.BOKEH,
        subject = SubjectHint.PEOPLE,
        look = Look.SOFT_GLOW,
        filter = FilterSettings(intensity = 0.35f, keepNeutrals = true),
        favourite = true,
        builtIn = true,
    )

    val NIGHT: CameraPreset = CameraPreset(
        id = "builtin.night",
        name = "Night",
        category = PresetCategory.NIGHT,
        extension = ExtensionKind.NIGHT,
        look = Look.NIGHT_TUNGSTEN,
        filter = FilterSettings(intensity = 0.4f, keepNeutrals = true),
        favourite = true,
        builtIn = true,
    )

    /**
     * Tripod night: ISO 100 with the shutter metered up to the locked main lens's own 255 ms limit
     * (the logical camera stops at 176 ms), then a 16-frame night stack. The JPEG is the merged
     * stack; the DNG is the RAW merge of the frames' DNGs (single frame, with a note, when that
     * merge fails). 2 s timer so pressing the shutter cannot shake it.
     */
    val TRIPOD_NIGHT_RAW: CameraPreset = CameraPreset(
        id = "builtin.tripod_night_raw",
        name = "Tripod night RAW",
        category = PresetCategory.NIGHT,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(iso = 100),
        focus = FocusSetting.Infinity,
        subject = SubjectHint.STATIC,
        onTripod = true,
        multiFrame = MultiFrame.NIGHT,
        look = Look.NIGHT_TUNGSTEN,
        filter = FilterSettings(intensity = 0.4f, keepNeutrals = true),
        lens = LensChoice.LOCK,
        options = PresetOptions(timerSeconds = 2, showLevel = true),
        builtIn = true,
    )

    val ACTION: CameraPreset = CameraPreset(
        id = "builtin.action",
        name = "Action",
        category = PresetCategory.SPORT,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 1000),
        subject = SubjectHint.MOTION,
        look = Look.RICH,
        filter = FilterSettings(intensity = 0.5f, keepNeutrals = true),
        options = PresetOptions(capturePriority = CapturePriority.SPEED),
        builtIn = true,
    )

    val ZOOM_5X: CameraPreset = CameraPreset(
        id = "builtin.zoom_5x",
        name = "Zoom 5x",
        category = PresetCategory.NATURAL,
        zoomRatio = 5f,
        look = Look.NATURAL,
        builtIn = true,
        options = PresetOptions(ultraHdrPriority = UltraHdrPriority.LENS),
    )

    val VIDEO_4K30: CameraPreset = CameraPreset(
        id = PresetIds.VIDEO_4K30,
        // 4K tops out at 30 fps for third-party apps on this phone; 1080p60 is "HDR 60" / "Smooth 60".
        name = "Video 4K30",
        category = PresetCategory.NATURAL,
        mode = CaptureMode.VIDEO,
        whiteBalance = WhiteBalance.Locked,
        look = Look.NATURAL,
        video = VideoSettings(quality = VideoQuality.UHD, fps = 30, audio = true),
        builtIn = true,
    )

    // ---- Everyday & occasions -------------------------------------------------------------

    /**
     * Expose for the highlights (−⅓ EV); daylight white balance keeps the evening light warm
     * instead of auto WB neutralising it; a lighter Golden look (60%) with skin protection; RAW+JPEG.
     */
    val GOLDEN_HOUR: CameraPreset = CameraPreset(
        id = "builtin.golden_hour",
        name = "Golden hour",
        category = PresetCategory.LANDSCAPE,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(evThirds = -1),
        whiteBalance = WhiteBalance.Preset(WbIlluminant.DAYLIGHT),
        subject = SubjectHint.STATIC,
        look = Look.GOLDEN,
        filter = FilterSettings(intensity = 0.6f),
        builtIn = true,
    )

    /**
     * Wide scenes: highlights protected, level on. Focus is auto: the phone run's Landscape photo
     * of a chair about a metre away came out completely soft, because hyperfocal focus on this
     * large, bright sensor is only sharp from about 1.5 m and only at small viewing sizes. Autofocus
     * finds the far scene in a real landscape and the subject in anything closer. Hyperfocal stays
     * one tap away in the preset editor.
     */
    val LANDSCAPE: CameraPreset = CameraPreset(
        id = "builtin.landscape",
        name = "Landscape",
        category = PresetCategory.LANDSCAPE,
        photoFormat = PhotoFormat.RAW_JPEG,
        exposure = ExposureSettings(evThirds = -1),
        focus = FocusSetting.Auto,
        subject = SubjectHint.STATIC,
        look = Look.VIVID_POP,
        filter = FilterSettings(intensity = 0.5f, keepNeutrals = true),
        options = PresetOptions(showLevel = true),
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
        look = Look.TRUE_TONE,
        filter = FilterSettings(intensity = 0.75f, keepNeutrals = true),
        options = PresetOptions(showLevel = true),
        builtIn = true,
    )

    /**
     * "Portrait 3x warm": 3x tele (~61 mm) flatters faces, warm film look, 1/125 s rule applies,
     * no vendor blur. The id keeps its old "portrait_natural" name so overrides and exports still match.
     */
    val PORTRAIT_NATURAL: CameraPreset = CameraPreset(
        id = "builtin.portrait_natural",
        name = "Portrait 3x warm",
        category = PresetCategory.PORTRAIT,
        zoomRatio = 3f,
        subject = SubjectHint.PEOPLE,
        look = Look.WARM_FILM,
        builtIn = true,
        options = PresetOptions(ultraHdrPriority = UltraHdrPriority.LENS),
    )

    /** Food: Fresh food look (clean blacks, a touch warm and vivid), a touch brighter, 2x to avoid wide-angle distortion. */
    val FOOD: CameraPreset = CameraPreset(
        id = "builtin.food",
        name = "Food",
        category = PresetCategory.FOOD,
        zoomRatio = 2f,
        exposure = ExposureSettings(evThirds = 1),
        look = Look.FRESH_FOOD,
        builtIn = true,
    )

    /**
     * Close-up and macro: 1x framing with the lens left to the camera, which switches to the
     * ultra-wide (focuses to ~5 cm) and crops it to 1x when the subject is close; focus peaking.
     */
    val MACRO: CameraPreset = CameraPreset(
        id = "builtin.macro",
        name = "Close-up / macro",
        category = PresetCategory.FOOD,
        zoomRatio = 1f,
        subject = SubjectHint.STATIC,
        look = Look.VIVID_POP,
        filter = FilterSettings(intensity = 0.5f, keepNeutrals = true),
        lens = LensChoice.AUTO,
        options = PresetOptions(focusPeaking = true),
        builtIn = true,
    )

    /**
     * Concerts: 2x crop of the f/1.7 main lens (the 3x tele is f/2.4 and noisier in the dark);
     * 1/250 s freezes performers; ISO follows; −⅔ EV for stage lights. JPEG only (review C2): with
     * a RAW stream the camera makes a 2x JPEG by enlarging a 3 MP crop of the binned frame (its
     * grain comes out as worms, PRE-SHOT-15) and the DNG stays an uncropped 1x frame, while a JPEG
     * session uses the sensor's own 2x crop at full detail (PRE-SHOT-13).
     */
    val CONCERT: CameraPreset = CameraPreset(
        id = "builtin.concert",
        name = "Concert",
        category = PresetCategory.SPORT,
        zoomRatio = 2f,
        look = Look.RICH,
        filter = FilterSettings(intensity = 0.5f, keepNeutrals = true),
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 250, evThirds = -2),
        subject = SubjectHint.MOTION,
        builtIn = true,
    )

    /**
     * Kids and pets: shutter priority at 1/320 s (1/500 indoors hits the ISO ceiling), faster in
     * bright light; speed priority for less shutter lag.
     */
    val KIDS_PETS: CameraPreset = CameraPreset(
        id = "builtin.kids_pets",
        name = "Kids & pets",
        category = PresetCategory.SPORT,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 320),
        subject = SubjectHint.MOTION,
        look = Look.BRIGHT,
        filter = FilterSettings(intensity = 0.45f, keepNeutrals = true),
        options = PresetOptions(capturePriority = CapturePriority.SPEED),
        builtIn = true,
    )

    /**
     * Night streets without vendor Night processing: −⅓ EV keeps lights from clipping, white
     * balance locked so street-light colour stays, tungsten look.
     */
    val NIGHT_CITY: CameraPreset = CameraPreset(
        id = "builtin.night_city",
        name = "Night city",
        category = PresetCategory.NIGHT,
        exposure = ExposureSettings(evThirds = -1),
        whiteBalance = WhiteBalance.Locked,
        look = Look.NIGHT_TUNGSTEN,
        // A single frame at night is grainy (the phone run shot it at ISO 284 and 1/33 s, and the
        // grain came out sharpened): four frames merged average the grain away, as the phone's own
        // camera does at night, and a merged photo skips the extra sharpening pass. Four, not
        // Night stack's eight, so moving people and cars stay single and the mood stays dark.
        multiFrame = MultiFrame.SMART,
        builtIn = true,
    )

    // ---- Selfies & social -----------------------------------------------------------------

    val SELFIE_NATURAL: CameraPreset = CameraPreset(
        id = "builtin.selfie_natural",
        name = "Selfie natural",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        exposure = ExposureSettings(evThirds = 0),
        subject = SubjectHint.PEOPLE,
        look = Look.NATURAL,
        builtIn = true,
    )

    val SELFIE_BRIGHT: CameraPreset = CameraPreset(
        id = "builtin.selfie_bright",
        name = "Selfie bright",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        exposure = ExposureSettings(evThirds = 0),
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
        look = Look.SOFT_GLOW,
        filter = FilterSettings(intensity = 0.35f, keepNeutrals = true),
        builtIn = true,
    )

    /** Selfie with Retouch Studio's Natural style (texture kept) and the soft, warm look. */
    val SELFIE_BEAUTY: CameraPreset = CameraPreset(
        id = "builtin.selfie_beauty",
        name = "Selfie beauty",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        subject = SubjectHint.PEOPLE,
        look = Look.SOFT_GLOW,
        retouch = RetouchSettings.of(RetouchStyle.NATURAL),
        builtIn = true,
    )

    /** Rear-camera portrait with Retouch Studio's Soft style: the main lens is far sharper than the front one. */
    val BEAUTY_PORTRAIT: CameraPreset = CameraPreset(
        id = "builtin.beauty_portrait",
        name = "Beauty portrait",
        category = PresetCategory.PORTRAIT,
        subject = SubjectHint.PEOPLE,
        look = Look.SOFT_GLOW,
        retouch = RetouchSettings.of(RetouchStyle.SOFT),
        builtIn = true,
    )

    /** Everyday photo with bright, punchy colour and protected skin: the bright phone-camera look. */
    val VIVID_EVERYDAY: CameraPreset = CameraPreset(
        id = "builtin.vivid_everyday",
        name = "Vivid everyday",
        category = PresetCategory.FILM,
        look = Look.VIVID_POP,
        builtIn = true,
    )

    /** Everyday photo with natural contrast and believable, slightly warm colour. */
    val TRUE_TONE_EVERYDAY: CameraPreset = CameraPreset(
        id = "builtin.true_tone",
        name = "True tone",
        category = PresetCategory.FILM,
        look = Look.TRUE_TONE,
        builtIn = true,
    )

    val SELFIE_NIGHT: CameraPreset = CameraPreset(
        id = "builtin.selfie_night",
        name = "Selfie night",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        extension = ExtensionKind.NIGHT,
        subject = SubjectHint.PEOPLE,
        look = Look.SOFT_GLOW,
        filter = FilterSettings(intensity = 0.35f, keepNeutrals = true),
        builtIn = true,
    )

    /** Reels / TikTok / Shorts: 1080p (records 1080x1920 held upright), 30 fps, rich look, 9:16 safe-zone guides. */
    val REELS: CameraPreset = CameraPreset(
        id = "builtin.reels",
        name = "Reels 1080p",
        category = PresetCategory.SOCIAL,
        mode = CaptureMode.VIDEO,
        look = Look.RICH,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 30, audio = true),
        options = PresetOptions(socialGuides = true),
        builtIn = true,
    )

    /** Front camera video. The front cameras report no stabilisation, so the planner warns. */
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

    /**
     * Shoot flat, grade later: 4K 24 at 180°, locked WB, recorded as 10-bit HLG so grading does not
     * band. HLG replaces the tone curve; where HLG is unavailable the Flat curve is used in 8-bit.
     */
    val CINEMATIC_FLAT: CameraPreset = CameraPreset(
        id = "builtin.cinematic_flat",
        name = "Cinematic flat",
        category = PresetCategory.CINEMATIC,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 48),
        whiteBalance = WhiteBalance.Locked,
        look = Look.FLAT_LOG,
        video = VideoSettings(quality = VideoQuality.UHD, fps = 24, audio = true),
        options = PresetOptions(hdrVideo = true),
        builtIn = true,
    )

    /**
     * City lights at night: 24 fps 180°, tungsten balance keeps street lamps from going orange.
     * Past ISO 1600 the shutter may open to 1/24 s (360°), reported as a warning.
     */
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

    /**
     * Smooth motion / 2.5x slow-down in a 24 fps edit: 1080p 60 at 1/100 s (216°), which doesn't
     * band under 50 Hz lighting the way 1/120 does and looks the same in motion.
     */
    val SMOOTH_60: CameraPreset = CameraPreset(
        id = "builtin.smooth_60",
        name = "Smooth 60",
        category = PresetCategory.SPORT,
        mode = CaptureMode.VIDEO,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 100),
        whiteBalance = WhiteBalance.Locked,
        look = Look.NATURAL,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 60, audio = true),
        builtIn = true,
    )

    /**
     * Slow motion: 1080p sensor readout at 240 fps in a constrained high-speed session, written
     * for 30 fps playback (8x slower). Auto exposure only; needs strong light (1/240 s minimum).
     */
    val SLOW_MO_240: CameraPreset = CameraPreset(
        id = "builtin.slow_mo_240",
        name = "Slow-mo 240",
        category = PresetCategory.SPORT,
        mode = CaptureMode.VIDEO,
        look = Look.NATURAL,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 240, audio = false),
        builtIn = true,
    )

    /** Slow motion at 120 fps (4x slower): twice the light of 240, and the front camera can do it. */
    val SLOW_MO_120: CameraPreset = CameraPreset(
        id = "builtin.slow_mo_120",
        name = "Slow-mo 120",
        category = PresetCategory.SPORT,
        mode = CaptureMode.VIDEO,
        look = Look.NATURAL,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 120, audio = false),
        builtIn = true,
    )

    // ---- GPU filters (saturation, black & white, grain) -----------------------------------

    /** Classic street black & white through a yellow filter: contrasty tone, visible grain. */
    val MONO_STREET: CameraPreset = CameraPreset(
        id = "builtin.mono_street",
        name = "Mono street",
        category = PresetCategory.FILM,
        exposure = ExposureSettings(evThirds = -1),
        look = Look.RICH,
        filter = FilterSettings(monochrome = true, monoFilter = MonoFilter.YELLOW, grain = 0.18f),
        builtIn = true,
    )

    /** Colour negative film feel: warm curve, slightly muted colour, fine grain. */
    val FILM_400: CameraPreset = CameraPreset(
        id = "builtin.film_400",
        name = "Film 400",
        category = PresetCategory.FILM,
        look = Look.WARM_FILM,
        builtIn = true,
    )

    /** Punchy feed photos: rich contrast with a little extra colour (about 1.07x over the camera's own). */
    val VIVID: CameraPreset = CameraPreset(
        id = "builtin.vivid",
        name = "Vivid",
        category = PresetCategory.FILM,
        look = Look.RICH,
        builtIn = true,
    )

    /** Muted, faded colour for a calm, editorial feed. */
    val MUTED: CameraPreset = CameraPreset(
        id = "builtin.muted",
        name = "Muted fade",
        category = PresetCategory.FILM,
        look = Look.MATTE,
        builtIn = true,
    )

    /**
     * Black & white selfie through an orange filter (smooth skin) with soft grain. Portrait mono
     * carries the filter and a tone that keeps beard, hair and dark cloth readable; Rich contrast
     * under the black-and-white switch crushed them (IQ11).
     */
    val SELFIE_MONO: CameraPreset = CameraPreset(
        id = "builtin.selfie_mono",
        name = "Selfie B&W",
        category = PresetCategory.SELFIE,
        facing = CameraFacing.FRONT,
        exposure = ExposureSettings(evThirds = 0),
        subject = SubjectHint.PEOPLE,
        look = Look.PORTRAIT_MONO,
        filter = FilterSettings(grain = 0.02f),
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
        filter = FilterSettings(monochrome = true, grain = 0.15f),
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
        filter = FilterSettings(grain = 0.08f),
        video = VideoSettings(quality = VideoQuality.UHD, fps = 24, audio = true),
        builtIn = true,
    )

    // ---- Added after the 0.1.0 review -----------------------------------------------------

    /** 1080p 60 in 10-bit HLG with preview stabilisation: the rear cameras support all three together. */
    val HDR_60: CameraPreset = CameraPreset(
        id = "builtin.hdr_60",
        name = "HDR 60",
        category = PresetCategory.HDR,
        mode = CaptureMode.VIDEO,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 60, audio = true),
        options = PresetOptions(hdrVideo = true, stabilization = VideoStabilization.SUPER_STEADY),
        builtIn = true,
    )

    /** Walking vlog on the rear ultra-wide: wider framing hides shake; strongest stabilisation. */
    val VLOG_WALK: CameraPreset = CameraPreset(
        id = "builtin.vlog_walk",
        name = "Vlog walk",
        category = PresetCategory.SOCIAL,
        mode = CaptureMode.VIDEO,
        zoomRatio = 0.6f,
        look = Look.BRIGHT,
        video = VideoSettings(quality = VideoQuality.FHD, fps = 30, audio = true),
        options = PresetOptions(stabilization = VideoStabilization.SUPER_STEADY),
        builtIn = true,
    )

    /**
     * The moon is sunlit: auto exposure overexposes it. 10x (crop of the 5x), ISO 50, 1/640 s,
     * focus at infinity. The sunlit rule (f/11 at 1/ISO) gives about 1/500 at f/3.4, so 1/640 keeps
     * the bright craters from clipping and is fast enough for the 10x handheld.
     */
    val MOON: CameraPreset = CameraPreset(
        id = "builtin.moon",
        name = "Moon",
        category = PresetCategory.NIGHT,
        zoomRatio = 10f,
        exposure = ExposureSettings(iso = 50, shutterNanos = NANOS_PER_SECOND / 640),
        focus = FocusSetting.Infinity,
        subject = SubjectHint.STATIC,
        look = Look.NATURAL,
        options = PresetOptions(timerSeconds = 2, ultraHdrPriority = UltraHdrPriority.LENS),
        builtIn = true,
    )

    /** Telephoto action: 5x lens, 1/1000 s, speed priority, hold the shutter for a burst. */
    val SPORT_5X: CameraPreset = CameraPreset(
        id = "builtin.sport_5x",
        name = "Sport 5x",
        category = PresetCategory.SPORT,
        zoomRatio = 5f,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 1000),
        subject = SubjectHint.MOTION,
        look = Look.RICH,
        filter = FilterSettings(intensity = 0.5f, keepNeutrals = true),
        options = PresetOptions(capturePriority = CapturePriority.SPEED, ultraHdrPriority = UltraHdrPriority.LENS),
        builtIn = true,
    )

    /** Zone focus at 3 m and 1/500 s: no autofocus delay; everything from ~1.5 m to far is sharp. */
    val STREET_ZONE: CameraPreset = CameraPreset(
        id = "builtin.street_zone",
        name = "Street zone focus",
        category = PresetCategory.FILM,
        exposure = ExposureSettings(shutterNanos = NANOS_PER_SECOND / 500),
        focus = FocusSetting.Manual(0.333f), // 3 m, written as stored so exports round-trip exactly
        subject = SubjectHint.MOTION,
        look = Look.RICH,
        options = PresetOptions(capturePriority = CapturePriority.SPEED),
        builtIn = true,
    )

    /** Faces against a bright sky: 3x tele, face-priority metering, +⅔ EV. */
    val BACKLIT_PORTRAIT: CameraPreset = CameraPreset(
        id = "builtin.backlit_portrait",
        name = "Backlit portrait",
        category = PresetCategory.PORTRAIT,
        zoomRatio = 3f,
        exposure = ExposureSettings(evThirds = 2),
        subject = SubjectHint.PEOPLE,
        look = Look.SOFT_GLOW,
        filter = FilterSettings(intensity = 0.35f, keepNeutrals = true),
        builtIn = true,
        options = PresetOptions(ultraHdrPriority = UltraHdrPriority.LENS),
    )

    /**
     * Snow and beach: auto exposure turns white scenes grey, so +⅔ EV puts white back to white.
     * It shares Landscape's outdoor signature (Vivid pop 50%): bright scenes keep open shadows,
     * clear skies and water, and white stays white. Cool 60% darkened them like the Motion family.
     */
    val SNOW_BEACH: CameraPreset = CameraPreset(
        id = "builtin.snow_beach",
        name = "Snow & beach",
        category = PresetCategory.LANDSCAPE,
        exposure = ExposureSettings(evThirds = 2),
        look = Look.VIVID_POP,
        filter = FilterSettings(intensity = 0.5f, keepNeutrals = true),
        builtIn = true,
    )

    /** Smart photo: 4 frames aligned and merged on every shot for cleaner detail, with the camera's own look. */
    val SMART_PHOTO: CameraPreset = CameraPreset(
        id = "builtin.smart_photo",
        name = "Smart photo",
        category = PresetCategory.NATURAL,
        multiFrame = MultiFrame.SMART,
        builtIn = true,
    )

    /** PresetCam's own handheld night stack (8 frames; 16 with the tripod flag), shadows lifted after the merge. */
    val NIGHT_STACK: CameraPreset = CameraPreset(
        id = "builtin.night_stack",
        name = "Night stack",
        category = PresetCategory.NIGHT,
        multiFrame = MultiFrame.NIGHT,
        subject = SubjectHint.STATIC,
        builtIn = true,
    )

    /** High-contrast scenes: a -2 / 0 / +1 EV bracket fused, so bright sky and dark foreground both keep detail. */
    val HDR_MERGE: CameraPreset = CameraPreset(
        id = "builtin.hdr_merge",
        name = "HDR merge",
        category = PresetCategory.HDR,
        multiFrame = MultiFrame.HDR,
        subject = SubjectHint.STATIC,
        builtIn = true,
    )

    val ALL: List<CameraPreset> = listOf(
        ORIGINAL, DAILY, DAYLIGHT_RAW, PORTRAIT_3X, NIGHT, TRIPOD_NIGHT_RAW, ACTION, ZOOM_5X, VIDEO_4K30,
        GOLDEN_HOUR, LANDSCAPE, ARCHITECTURE, PORTRAIT_NATURAL, FOOD, MACRO, CONCERT, KIDS_PETS, NIGHT_CITY,
        SELFIE_NATURAL, SELFIE_BRIGHT, SELFIE_WARM, SELFIE_PORTRAIT, SELFIE_BEAUTY, SELFIE_NIGHT, REELS, VLOG_SELFIE,
        CINEMATIC_24, CINEMATIC_FLAT, CINEMATIC_NIGHT, SMOOTH_60, SLOW_MO_240, SLOW_MO_120, BEAUTY_PORTRAIT, VIVID_EVERYDAY, TRUE_TONE_EVERYDAY,
        MONO_STREET, FILM_400, VIVID, MUTED, SELFIE_MONO, CINEMATIC_MONO, CINEMATIC_FILM,
        HDR_60, VLOG_WALK, MOON, SPORT_5X, STREET_ZONE, BACKLIT_PORTRAIT, SNOW_BEACH,
        SMART_PHOTO, NIGHT_STACK, HDR_MERGE,
    )
}
