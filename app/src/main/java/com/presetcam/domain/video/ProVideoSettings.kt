package com.presetcam.domain.video

import kotlinx.serialization.Serializable

/**
 * Pro video and exposure-monitoring settings. Kept apart from AssistantSettings (own DataStore,
 * see ProVideoRepository) so these tools can grow without touching the shared settings model.
 * Every recording option is checked against what the phone's encoders report before it is used
 * (see [RecorderPlan]); nothing is faked when the phone can't do it.
 */
@Serializable
data class ProVideoSettings(
    // --- Recording -------------------------------------------------------------------------
    /** Video codec. AUTO keeps CameraX's choice (H.264 for SDR, HEVC for 10-bit HLG). */
    val codec: VideoCodec = VideoCodec.AUTO,
    /** Video bitrate. AUTO keeps the phone's own tuning for the quality and frame rate. */
    val bitrate: BitrateLevel = BitrateLevel.AUTO,
    /** Audio channels for the recording. */
    val audioChannels: AudioChannels = AudioChannels.STEREO,
    /** AAC bitrate in kbit/s; 0 = CameraX's default. */
    val audioBitrateKbps: Int = 256,

    // --- Pro audio path (own AudioRecord, mixed into the file after recording) ---------------
    /** Own audio path: gain, microphone choice, low cut and limiter. Off = CameraX's audio. */
    val proAudio: Boolean = false,
    /** Input gain in dB applied before encoding, [MIN_GAIN_DB]..[MAX_GAIN_DB]. */
    val gainDb: Int = 0,
    /** Which microphone the pro audio path records from. */
    val microphone: MicChoice = MicChoice.AUTO,
    /** Phone processing on the built-in mics: NATURAL asks for unprocessed audio where the phone has it. */
    val micProcessing: MicProcessing = MicProcessing.NATURAL,
    /** 80 Hz high-pass filter against wind rumble and handling noise. */
    val lowCut: Boolean = false,
    /** Soft limiter so loud peaks don't clip after gain. */
    val limiter: Boolean = true,
    /** Manual audio delay correction in ms (+ = audio later), for external Bluetooth mics. */
    val audioOffsetMs: Int = 0,
    /** Wind noise reduction (see WindFilter), in Video and Pro video. Idle when there is no wind. */
    val windFilter: Boolean = false,
    /** Voice isolation: steady background noise lowered so voices stand out (see VoiceIsolator). */
    val voiceIsolation: Boolean = false,

    // --- Monitoring ---------------------------------------------------------------------------
    /** Striped overlay on areas at or above [zebraIre]. */
    val zebras: Boolean = false,
    /** Zebra threshold in IRE (0-100, the viewfinder's luma on a 0-100 scale). */
    val zebraIre: Int = 95,
    /** Second, lower zebra band (e.g. 70 IRE for skin), drawn with a different stripe; 0 = off. */
    val zebraLowIre: Int = 0,
    /** False colour exposure map in place of the image. */
    val falseColour: Boolean = false,
    /** Waveform scope. */
    val waveform: WaveformMode = WaveformMode.OFF,
    /** RGB histogram with per-channel clipping. */
    val rgbHistogram: Boolean = false,
    /** Live audio level meters (dBFS peak and RMS with peak hold). */
    val audioMeters: Boolean = true,
    /** Cinema / social frame lines. */
    val frameLines: FrameLines = FrameLines.OFF,
    /** Darken the area outside the frame lines. */
    val frameLineShade: Boolean = true,
    /**
     * While recording 10-bit HLG ("HLG grading profile"), show a Rec.709 SDR view in the
     * viewfinder instead of the HLG signal: the monitoring LUT. Only when the phone streams an SDR
     * preview next to an HLG recording; otherwise the viewfinder stays HLG.
     */
    val rec709Monitor: Boolean = true,
) {
    fun normalized(): ProVideoSettings = copy(
        gainDb = gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB),
        zebraIre = zebraIre.coerceIn(MIN_ZEBRA_IRE, 100),
        zebraLowIre = if (zebraLowIre == 0) 0 else zebraLowIre.coerceIn(MIN_ZEBRA_IRE, zebraIre - 1),
        audioBitrateKbps = if (audioBitrateKbps == 0) 0 else audioBitrateKbps.coerceIn(MIN_AUDIO_KBPS, MAX_AUDIO_KBPS),
        audioOffsetMs = audioOffsetMs.coerceIn(-MAX_AUDIO_OFFSET_MS, MAX_AUDIO_OFFSET_MS),
    )

    /** True when the recording needs the own audio path rather than CameraX's. */
    val needsProAudio: Boolean
        get() = proAudio

    /** Wind filter or voice isolation is on: the video's audio is recorded by PresetCam's own audio path. */
    val audioCleanup: Boolean
        get() = windFilter || voiceIsolation

    /** Any overlay that reads viewfinder pixels is on. */
    val anyScope: Boolean
        get() = zebras || falseColour || waveform != WaveformMode.OFF || rgbHistogram

    companion object {
        const val MIN_GAIN_DB: Int = -12
        const val MAX_GAIN_DB: Int = 24
        const val MIN_ZEBRA_IRE: Int = 50
        const val MIN_AUDIO_KBPS: Int = 96
        const val MAX_AUDIO_KBPS: Int = 320
        const val MAX_AUDIO_OFFSET_MS: Int = 300
        val ZEBRA_STEPS: List<Int> = listOf(70, 80, 90, 95, 100)
        val AUDIO_BITRATES: List<Int> = listOf(128, 192, 256, 320)
    }
}

enum class VideoCodec(val label: String) {
    AUTO("Auto"),
    H264("H.264"),
    HEVC("HEVC"),
}

/** Bitrate as a multiple of a reference figure for the stream, capped by the encoder (see [VideoBitrate]). */
enum class BitrateLevel(val label: String) {
    AUTO("Auto"),
    STANDARD("Standard"),
    HIGH("High"),
    MAX("Max"),
}

enum class AudioChannels(val label: String, val count: Int) { MONO("Mono", 1), STEREO("Stereo", 2) }

enum class MicChoice(val label: String) {
    /** External mic when one is plugged in or paired, otherwise the phone's. */
    AUTO("Auto"),
    PHONE("Phone"),
    USB("USB-C"),
    WIRED("Wired"),
    BLUETOOTH("Bluetooth"),
}

enum class MicProcessing(val label: String) {
    /** MediaRecorder.AudioSource.UNPROCESSED where supported, else MIC. */
    NATURAL("Natural"),
    /** MediaRecorder.AudioSource.CAMCORDER: the phone's own noise reduction and tuning. */
    PHONE("Phone tuned"),
}

enum class WaveformMode(val label: String) { OFF("Off"), LUMA("Luma"), PARADE("RGB parade") }
