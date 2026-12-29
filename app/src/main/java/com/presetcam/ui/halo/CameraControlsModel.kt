package com.presetcam.ui.halo

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.PhotoResolutions
import com.presetcam.domain.PhotoSize
import com.presetcam.domain.PresetOptions
import com.presetcam.domain.capture.SoundPolicy
import com.presetcam.domain.extras.VideoKind
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.GridStyle
import com.presetcam.domain.settings.PhotoAspect
import com.presetcam.domain.stack.HiResPolicy
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.stack.SuperResolution
import com.presetcam.ui.PhotoSizes
import com.presetcam.ui.SlowRates
import com.presetcam.ui.components.MultiFrameChoice

/** What the flash control shows and offers on this camera. */
internal class FlashChoice(val shown: FlashSetting, val label: String, val cycle: List<FlashSetting>) {
    val on: Boolean get() = shown != FlashSetting.OFF

    /** The setting one tap moves to. */
    val next: FlashSetting get() = cycle[(cycle.indexOf(shown) + 1) % cycle.size]

    companion object {
        /**
         * Flash belongs to the preset and falls back to the global setting. The front camera has a
         * screen flash: on or off, since a screen can't meter for auto. Null when there is no flash.
         */
        fun of(options: PresetOptions, assistant: AssistantSettings, hasFlash: Boolean, front: Boolean, video: Boolean): FlashChoice? {
            if (!hasFlash && (!front || video)) return null
            val wanted = options.flash ?: assistant.flash
            val shown = if (front && wanted == FlashSetting.AUTO) FlashSetting.OFF else wanted
            val label = when (shown) {
                FlashSetting.OFF -> "Flash off"
                FlashSetting.AUTO -> "Flash auto"
                FlashSetting.ON -> if (video) "Torch on" else if (front) "Screen flash on" else "Flash on"
            }
            return FlashChoice(shown, label, if (front) listOf(FlashSetting.OFF, FlashSetting.ON) else FlashSetting.entries)
        }
    }
}

/** What the Controls sheet needs to know about the camera now. */
internal class ControlsState(
    val assistant: AssistantSettings,
    val preset: CameraPreset,
    val flash: FlashChoice?,
    val video: Boolean,
    val ultraHdrAvailable: Boolean,
    val rawAvailable: Boolean,
    val photoChoices: List<PhotoSize>,
    val boundPhotoSize: PhotoSize?,
    val looksOpen: Boolean,
    val looksUsable: Boolean,
    val lookActive: Boolean,
    val multiFrame: MultiFrameChoice?,
    val videoKind: VideoKind?,
    val slowRates: List<Int>,
    val sensorInfo: Boolean,
    /** Why the sounds can't be muted here (the law makes the phone play them), or null. */
    val soundForcedReason: String?,
    /** Whether Hi-Res really saves a larger photo on the lens in use (chart test passed, IQ3), or why not. */
    val hiRes: HiResPolicy.Decision = HiResPolicy.Decision.NOT_PROVEN,
)

/** What the Controls sheet can change. */
internal interface ControlsActions {
    fun assistant(change: (AssistantSettings) -> AssistantSettings)
    fun options(change: (PresetOptions) -> PresetOptions)
    fun format(format: PhotoFormat)
    fun multiFrame(value: MultiFrame)
    fun videoKind(kind: VideoKind)
    fun slowRate(fps: Int)
    fun looks()
    fun presets()
    fun sensorInfo()
    fun editPreset()
    fun sounds(on: Boolean)
    fun message(text: String)
}

/** Builds the Controls sheet's content: only what this camera and mode can really do. */
internal object CameraControls {

    fun segments(state: ControlsState, act: ControlsActions): List<ControlSegments> = buildList {
        state.flash?.let { flash ->
            add(
                ControlSegments(
                    icon = if (flash.on) Duo.Lightning else Duo.LightningSlash,
                    title = "Flash",
                    note = when (flash.shown) {
                        FlashSetting.OFF -> "Never fires"
                        FlashSetting.AUTO -> "Fires when it is dark"
                        FlashSetting.ON -> if (state.video) "Light stays on" else "Fires every time"
                    },
                    options = flash.cycle.map { setting ->
                        ControlOption(flashName(setting), selected = setting == flash.shown) { act.options { it.copy(flash = setting) } }
                    },
                ),
            )
        }
        if (!state.video) {
            val seconds = state.preset.options.timerSeconds
            add(
                ControlSegments(
                    icon = Duo.Timer,
                    title = "Timer",
                    note = if (seconds == 0) "Takes the photo as you press" else "Waits $seconds seconds after you press",
                    options = PresetOptions.TIMER_CHOICES.map { choice ->
                        ControlOption(if (choice == 0) "Off" else "${choice}s", selected = choice == seconds) { act.options { it.copy(timerSeconds = choice) } }
                    },
                ),
            )
            add(
                ControlSegments(
                    icon = Duo.Scan,
                    title = "Frame",
                    note = "The shape of the photo",
                    options = PhotoAspect.entries.map { aspect ->
                        ControlOption(aspect.label, selected = aspect == state.assistant.photoAspect) { act.assistant { it.copy(photoAspect = aspect) } }
                    },
                ),
            )
        }
    }

    fun items(state: ControlsState, act: ControlsActions): List<ControlItem> = buildList {
        val assistant = state.assistant
        // The design's order: HDR, RAW, Motion, Grid, Level, Histogram, Mute, Size first, four to a
        // row; then what this app adds (looks, presets, edit, capture and video types, info).
        if (state.ultraHdrAvailable) {
            add(toggle(Duo.SunDim, "HDR", assistant.autoHdr, "Ultra HDR") { act.assistant { it.copy(autoHdr = !it.autoHdr) } })
        }
        if (state.rawAvailable) {
            val raw = state.preset.photoFormat.includesRaw
            add(toggle(Duo.Aperture, "RAW", raw, "RAW photos") { act.format(if (raw) PhotoFormat.JPEG else PhotoFormat.RAW_JPEG) })
        }
        if (!state.video) {
            add(toggle(Duo.Play, "Motion", assistant.motionPhoto, "Motion photos") { act.assistant { it.copy(motionPhoto = !it.motionPhoto) } })
        }
        add(grid(assistant.grid, act))
        add(toggle(Duo.Ruler, "Level", assistant.showLevel, "Level") { act.assistant { it.copy(showLevel = !it.showLevel) } })
        add(toggle(Duo.ChartBar, "Histogram", assistant.showHistogram, "Histogram") { act.assistant { it.copy(showHistogram = !it.showHistogram) } })
        add(sounds(state, act))
        if (!state.video && state.photoChoices.isNotEmpty()) add(photoSize(state, act))
        add(
            ControlItem(
                Duo.Palette, "Looks", if (state.lookActive) state.preset.look.label else "Off",
                description = if (!state.looksUsable) "Looks are off in this mode (tap for why)" else if (state.looksOpen) "Hide looks" else "Show looks (filters)",
                on = state.lookActive, dimmed = !state.looksUsable, onClick = act::looks,
            ),
        )
        add(ControlItem(Duo.StarFour, "Presets", "Browse all", "Show presets", tag = "presets_toggle", onClick = act::presets))
        add(ControlItem(Duo.PencilSimple, "Edit", "This preset", "Edit preset", tag = "edit_preset", onClick = act::editPreset))
        state.multiFrame?.let { add(captureType(it, act)) }
        state.videoKind?.let { add(videoType(it, act)) }
        if (state.slowRates.size > 1) add(slowRate(state, act))
        add(
            ControlItem(
                Duo.MagnifyingGlass, "Info", if (state.sensorInfo) "On" else "Off",
                description = if (state.sensorInfo) "Hide live sensor info" else "Show live sensor info",
                on = state.sensorInfo, onClick = act::sensorInfo,
            ),
        )
    }

    private fun flashName(setting: FlashSetting): String = when (setting) {
        FlashSetting.OFF -> "Off"
        FlashSetting.AUTO -> "Auto"
        FlashSetting.ON -> "On"
    }

    private fun toggle(icon: Duo, title: String, on: Boolean, spoken: String, onClick: () -> Unit) =
        ControlItem(icon, title, if (on) "On" else "Off", description = "$spoken ${if (on) "on" else "off"}", on = on, onClick = onClick)

    private fun grid(style: GridStyle, act: ControlsActions): ControlItem {
        fun name(value: GridStyle) = when (value) {
            GridStyle.OFF -> "Off"
            GridStyle.THIRDS -> "Thirds"
            GridStyle.SQUARE -> "Square"
            GridStyle.GOLDEN -> "Golden"
        }
        return ControlItem(
            Duo.GridFour, "Grid", name(style), "Change grid, now ${name(style)}", on = style != GridStyle.OFF,
            options = GridStyle.entries.map { value -> ControlOption(name(value), value == style) { act.assistant { it.copy(grid = value) } } },
        )
    }

    private fun captureType(choice: MultiFrameChoice, act: ControlsActions): ControlItem {
        val label = choice.options.firstOrNull { it.first == choice.selected }?.second ?: choice.selected.label
        return ControlItem(
            Duo.Stack, "Capture", label, "Change capture type, now $label", on = choice.selected != MultiFrame.OFF, tag = "capture_type",
            options = choice.options.map { (frame, name) -> ControlOption(name, frame == choice.selected) { act.multiFrame(frame) } },
        )
    }

    private fun videoType(kind: VideoKind, act: ControlsActions) = ControlItem(
        Duo.VideoCamera, "Type", kind.label, "Video type: ${kind.label}", on = kind != VideoKind.NORMAL, tag = "video_kind",
        options = VideoKind.entries.map { value -> ControlOption("${value.label} video", value == kind) { act.videoKind(value) } },
    )

    private fun slowRate(state: ControlsState, act: ControlsActions): ControlItem {
        val fps = state.preset.video.fps
        return ControlItem(
            Duo.Timer, "Speed", "$fps fps", "Change slow-motion speed, now ${SlowRates.label(fps)}", tag = "slow_rate",
            options = state.slowRates.map { rate -> ControlOption(SlowRates.label(rate), rate == fps) { act.slowRate(rate) } },
        )
    }

    /** Lists only the sizes the camera driver offers apps, and says plainly what the largest one is. */
    private fun photoSize(state: ControlsState, act: ControlsActions): ControlItem {
        val assistant = state.assistant
        val choices = state.photoChoices
        val largest = choices.first()
        val requested = PhotoSizes.requested(choices, assistant.photoMegapixels)
        val current = PhotoSizes.saved(choices, assistant.photoMegapixels, state.boundPhotoSize, assistant.photoAspect)
        val full = PhotoResolutions.saved(largest, assistant.photoAspect)
        // IQ3: a larger photo only where super-resolution passed its chart test on this lens;
        // elsewhere Hi-Res says plainly that the photo stays at the lens's own size.
        val proven = state.hiRes == HiResPolicy.Decision.HI_RES
        val scale = SuperResolution.scaleFor(full.width, full.height)
        val hiResMp = if (proven) (full.width * scale).toInt().toLong() * (full.height * scale).toInt() / 1_000_000 else full.megapixels.toLong()
        val hiRes = ControlOption(
            if (proven) "Hi-Res ${hiResMp}M, RAW frames merged" else "Hi-Res: ${hiResMp}M on this lens",
            selected = assistant.hiRes,
            note = if (proven) {
                "Real detail from the hand's small movements, measured on a test chart. Takes longer to save; hold steady"
            } else {
                "Same size as the lens gives: super-resolution has not passed its chart test on this lens, and an enlarged photo adds no detail"
            },
            tag = "hiResSize",
        ) { act.assistant { it.copy(photoMegapixels = PhotoResolutions.LARGEST, hiRes = true) } }
        val sizes = choices.mapIndexed { index, size ->
            val saved = PhotoResolutions.saved(size, assistant.photoAspect)
            ControlOption(
                "${PhotoResolutions.label(saved)}, ${saved.width}×${saved.height}" + if (size.highResolution) " (slower)" else "",
                selected = !assistant.hiRes && size == requested,
            ) { act.assistant { it.copy(photoMegapixels = if (index == 0) PhotoResolutions.LARGEST else size.megapixels, hiRes = false) } }
        }
        val larger = assistant.hiRes && proven
        val megapixels = if (larger) "Hi-Res $hiResMp" else "${current.megapixels}"
        return ControlItem(
            Duo.Scan, "Size", if (larger) "${hiResMp}M HR" else "${current.megapixels}M",
            description = "Change photo size, now $megapixels megapixels",
            on = assistant.hiRes || assistant.photoMegapixels != PhotoResolutions.LARGEST,
            options = listOf(hiRes) + sizes,
            footnote = "Largest size this camera offers to apps: ${PhotoResolutions.label(largest)} (${largest.width}×${largest.height}). " +
                "Larger sensor modes are not exposed to apps by this phone's camera driver.",
        )
    }

    /** Mutes or unmutes every app sound; where the law makes the phone play the click, a tap says why. */
    private fun sounds(state: ControlsState, act: ControlsActions): ControlItem {
        val forced = state.soundForcedReason
        val on = forced != null || SoundPolicy.anyOn(state.assistant.shutterSound, state.assistant.recordingSounds)
        return ControlItem(
            Duo.SpeakerSlash, "Mute", if (on) "Off" else "On",
            description = when {
                forced != null -> "Camera sounds on, required here (tap for why)"
                on -> "Camera sounds on. Tap to mute"
                else -> "Camera sounds off. Tap to turn on"
            },
            on = !on, dimmed = forced != null, tag = "sounds",
        ) { if (forced != null) act.message(forced) else act.sounds(!on) }
    }
}
