package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame

/**
 * The mode carousel under the viewfinder. Each mode is a transformation of the working preset,
 * so presets stay the single source of truth for what the camera does.
 */
enum class ShootingMode(val label: String, val requiredExtension: ExtensionKind?) {
    NIGHT("Night", ExtensionKind.NIGHT),
    PORTRAIT("Portrait", ExtensionKind.BOKEH),
    /** PresetCam's own Retouch Studio: face-aware retouch at full resolution, previewed live. Needs no vendor extension. */
    BEAUTY("Beauty", null),
    /** Smart Auto: picks Smart, Night stack or HDR merge and the look for each scene. */
    AUTO("Auto", null),
    PHOTO("Photo", null),
    VIDEO("Video", null),
    PRO("Pro", null),
    PRO_VIDEO("Pro video", null),
    /** Slow motion at 120 or 240 fps in a high-speed session, as on the stock camera. Needs a camera with high-speed video. */
    SLOW_MOTION("Slow motion", null),
    /** Guided sweep: frames are taken as the phone turns and stitched on the phone. Needs no vendor extension. */
    PANORAMA("Panorama", null),
    /**
     * PresetCam's own RAW pipeline: a RAW burst merged and developed on the phone into the JPEG.
     * Needs a camera that streams RAW and JPEG together ([available]). Last, so it sits after Video on the strip.
     */
    RAW_HDR("RAW HDR", null),
    ;

    val isVideo: Boolean get() = this == VIDEO || this == PRO_VIDEO || this == SLOW_MOTION
    val isPro: Boolean get() = this == PRO || this == PRO_VIDEO

    /** Applies this mode to [preset], keeping every value the mode does not own. */
    fun applyTo(preset: CameraPreset): CameraPreset {
        val auto = preset.exposure.copy(iso = null, shutterNanos = null)
        // Retouch belongs to Beauty: every other mode switches it off so it never runs unnoticed.
        val noRetouch = preset.retouch.copy(enabled = false)
        // The night stack belongs to Night and the pro captures (AEB, focus stack, long exposure,
        // astro) to Pro; other photo modes keep Smart / HDR merge.
        // RAW HDR's own burst belongs to RAW HDR.
        val dayMerge = if (preset.multiFrame == MultiFrame.NIGHT || preset.multiFrame == MultiFrame.RAW_FUSION || preset.multiFrame.proOnly) {
            MultiFrame.OFF
        } else {
            preset.multiFrame
        }
        // Smart Auto belongs to Auto: every other mode hands the choices back to the preset.
        val manual = preset.copy(smartAuto = false)
        return when (this) {
            // Look NONE means "Auto picks"; a look chosen by hand in Auto is kept and wins.
            AUTO -> preset.copy(
                mode = CaptureMode.PHOTO,
                extension = ExtensionKind.NONE,
                photoFormat = PhotoFormat.JPEG,
                exposure = auto,
                focus = FocusSetting.Auto,
                look = Look.NONE,
                retouch = noRetouch,
                multiFrame = MultiFrame.SMART,
                smartAuto = true,
            )
            // Night runs either the phone's Night processing or PresetCam's own night stack.
            NIGHT -> manual.copy(
                mode = CaptureMode.PHOTO,
                extension = if (preset.multiFrame == MultiFrame.NIGHT) ExtensionKind.NONE else ExtensionKind.NIGHT,
                multiFrame = if (preset.multiFrame == MultiFrame.NIGHT) MultiFrame.NIGHT else MultiFrame.OFF,
                photoFormat = PhotoFormat.JPEG,
                exposure = auto,
                retouch = noRetouch,
            )
            PORTRAIT -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.BOKEH, photoFormat = PhotoFormat.JPEG, exposure = auto,
                retouch = noRetouch, multiFrame = MultiFrame.OFF,
            )
            BEAUTY -> manual.copy(
                mode = CaptureMode.PHOTO,
                extension = ExtensionKind.NONE,
                photoFormat = if (preset.photoFormat.includesProcessed) preset.photoFormat else PhotoFormat.JPEG,
                exposure = auto,
                // Keeps the user's own slider values; a fresh preset starts from the Natural style.
                retouch = preset.retouch.copy(enabled = true),
                multiFrame = dayMerge,
            )
            PHOTO -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, exposure = auto, focus = FocusSetting.Auto,
                retouch = noRetouch, multiFrame = dayMerge,
            )
            // The preset stays JPEG: the planner sets the session to RAW+JPEG for the burst, and the
            // saved photo is the developed JPEG.
            RAW_HDR -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, photoFormat = PhotoFormat.JPEG, exposure = auto,
                focus = FocusSetting.Auto, retouch = noRetouch, multiFrame = MultiFrame.RAW_FUSION,
            )
            // A RAW or manual night stack (Tripod night RAW) is a Pro preset and keeps its stack there.
            PRO -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, retouch = noRetouch,
                multiFrame = when {
                    preset.isProNightStack -> MultiFrame.NIGHT
                    preset.multiFrame.proOnly -> preset.multiFrame
                    else -> dayMerge
                },
            )
            // Slow-motion rates belong to Slow motion: Video and Pro video go back to a normal rate.
            VIDEO -> manual.copy(
                mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, exposure = auto, focus = FocusSetting.Auto, retouch = noRetouch,
                video = preset.video.normalRate(),
            )
            PRO_VIDEO -> manual.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, retouch = noRetouch, video = preset.video.normalRate())
            // High-speed sessions only run auto exposure and focus; sound is off, as on the stock camera.
            SLOW_MOTION -> manual.copy(
                mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, exposure = auto, focus = FocusSetting.Auto, retouch = noRetouch,
                video = if (preset.video.fps > ExposurePlanner.MAX_NORMAL_FPS) preset.video
                else preset.video.copy(quality = VideoQuality.FHD, fps = SLOW_MOTION_FPS, audio = false),
            )
            // Plain processed frames from the viewfinder stream; the stitcher evens out exposure itself.
            PANORAMA -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, photoFormat = PhotoFormat.JPEG, exposure = auto,
                focus = FocusSetting.Auto, retouch = noRetouch, multiFrame = MultiFrame.OFF,
            )
        }
    }

    companion object {
        /** The mode a stored preset naturally opens in. */
        fun of(preset: CameraPreset): ShootingMode = when {
            preset.mode == CaptureMode.VIDEO && preset.video.fps > ExposurePlanner.MAX_NORMAL_FPS -> SLOW_MOTION
            preset.mode == CaptureMode.VIDEO -> if (preset.exposure.isManual || preset.focus != FocusSetting.Auto) PRO_VIDEO else VIDEO
            preset.multiFrame == MultiFrame.RAW_FUSION && preset.extension == ExtensionKind.NONE -> RAW_HDR
            preset.smartAuto && preset.extension == ExtensionKind.NONE -> AUTO
            preset.extension == ExtensionKind.NIGHT -> NIGHT
            preset.multiFrame == MultiFrame.NIGHT && preset.extension == ExtensionKind.NONE && !preset.isProNightStack -> NIGHT
            preset.extension == ExtensionKind.BOKEH -> PORTRAIT
            preset.extension == ExtensionKind.FACE_RETOUCH -> BEAUTY
            preset.retouch.enabled && preset.extension == ExtensionKind.NONE -> BEAUTY
            preset.multiFrame.proOnly && preset.extension == ExtensionKind.NONE -> PRO
            preset.exposure.isManual || preset.focus != FocusSetting.Auto || preset.photoFormat.includesRaw -> PRO
            else -> PHOTO
        }

        /** The rate Slow motion opens at: 240 fps, or the highest high-speed rate below it that the camera has. */
        const val SLOW_MOTION_FPS: Int = 240

        /**
         * Modes this camera can really run; extension modes are hidden when the vendor does not expose
         * them, Slow motion when the camera has no high-speed video ([highSpeed]), and RAW HDR when it
         * can't stream RAW and JPEG together ([rawPlusJpeg]).
         */
        fun available(extensions: Set<ExtensionKind>, highSpeed: Boolean = true, rawPlusJpeg: Boolean = true): List<ShootingMode> =
            entries.filter { mode ->
                (mode.requiredExtension == null || mode.requiredExtension in extensions) && (mode != SLOW_MOTION || highSpeed) &&
                    (mode != RAW_HDR || rawPlusJpeg)
            }
    }
}

/** The rate Video and Pro video use when a preset left Slow motion at 120 or 240 fps. */
private fun VideoSettings.normalRate(): VideoSettings = if (fps > ExposurePlanner.MAX_NORMAL_FPS) copy(fps = 30, audio = true) else this

/** A night stack with RAW frames or manual exposure: it opens in Pro, since Night mode is JPEG on auto exposure. */
private val CameraPreset.isProNightStack: Boolean
    get() = multiFrame == MultiFrame.NIGHT && (exposure.isManual || photoFormat.includesRaw)
