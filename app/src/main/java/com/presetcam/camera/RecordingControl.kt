package com.presetcam.camera

/**
 * What pressed the shutter, started or stopped a recording. Every recording start and stop is logged
 * with its source: two ten-minute recordings ended at about 305 s with nothing in the log to say why
 * (R18), so the next one that ends early names its cause.
 */
enum class ShutterSource(val label: String) {
    /** A tap on the on-screen shutter button. */
    BUTTON("shutter button"),

    /** The floating shutter button. */
    FLOATING_BUTTON("floating shutter"),
    VOLUME_KEY("volume key"),
    VOICE("voice command"),
    PALM("palm gesture"),

    /** Holding the shutter in photo mode (hold-to-record). */
    HOLD("shutter hold"),

    /** Lifting the finger after a hold. */
    HOLD_RELEASE("shutter released after a hold"),

    /** The camera screen went away or the camera was released. */
    LIFECYCLE("camera closed"),

    /** The phone got too hot to keep recording (R-024). */
    HEAT("phone too hot"),
}

/** Rules for which source may stop which recording, pure so they can be tested. */
object RecordingStopPolicy {
    /**
     * True when a stop from [stop] may end a recording started by [start]. A finger lifted after a hold
     * only ends a recording that the hold started; a recording started by a tap (or a voice command,
     * a key) ignores it, so a stray touch-up on the shutter cannot end it (R18).
     */
    fun accepts(start: ShutterSource?, stop: ShutterSource): Boolean =
        stop != ShutterSource.HOLD_RELEASE || start == ShutterSource.HOLD

    /** A readable name for a CameraX recorder error code (VideoRecordEvent.Finalize.ERROR_*). */
    fun finalizeErrorName(code: Int): String = when (code) {
        0 -> "none"
        1 -> "unknown error"
        2 -> "file size limit reached"
        3 -> "storage full"
        4 -> "camera stopped delivering frames"
        5 -> "invalid output"
        6 -> "encoder failed"
        7 -> "recorder error"
        8 -> "no valid data"
        9 -> "duration limit reached"
        10 -> "recording object was released"
        else -> "error $code"
    }
}
