package com.presetcam.domain.capture

/** The sounds the app itself plays. */
enum class CameraSound { PHOTO, RECORD_START, RECORD_STOP }

/** The phone's ringer mode, as AudioManager reports it. */
enum class Ringer { NORMAL, VIBRATE, SILENT }

/**
 * Which app sounds play. The photo click follows "Shutter sound"; the record start and stop beeps
 * follow "Recording sounds". With "Follow silent mode" on, nothing plays while the phone is on
 * vibrate or silent. Where the law makes the system play the click itself
 * (CameraInfo.mustPlayShutterSound), the app does not play a second one, and the user cannot turn
 * it off ([forcedBySystem]).
 */
object SoundPolicy {
    /** Time the START beep needs to finish before the recorder opens the microphone, so it isn't recorded. */
    const val START_BEEP_MS = 450L

    fun wanted(kind: CameraSound, shutterSound: Boolean, recordingSounds: Boolean): Boolean =
        if (kind == CameraSound.PHOTO) shutterSound else recordingSounds

    fun shouldPlay(wanted: Boolean, followSilentMode: Boolean, ringer: Ringer, systemPlaysIt: Boolean): Boolean =
        !systemPlaysIt && wanted && !(followSilentMode && ringer != Ringer.NORMAL)

    /** True when either sound is on: the quick toggle shows "sounds on". */
    fun anyOn(shutterSound: Boolean, recordingSounds: Boolean): Boolean = shutterSound || recordingSounds

    /** The quick toggle's reason text when the user cannot mute the click, or null when they can. */
    fun forcedBySystem(systemPlaysIt: Boolean): String? =
        if (systemPlaysIt) "The law in this country makes the phone play the shutter sound" else null
}
