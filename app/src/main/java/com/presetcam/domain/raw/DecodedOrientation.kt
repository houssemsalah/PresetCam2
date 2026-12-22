package com.presetcam.domain.raw

/**
 * The turn still missing from a photo decoded by a decoder that may or may not apply the file's EXIF
 * orientation. Android's platform decoder ignored a DNG's Orientation tag, so an edited DNG exported
 * sideways next to the camera's JPEG (R15, N05); PresetCam's own developer applies it.
 *
 * Camera sensors are landscape, so for a quarter turn (orientations 5-8) a landscape decode means the
 * turn was not applied and a portrait one means it was. A half turn cannot be told from the size; the
 * platform decoder, which ignores quarter turns, ignores half turns too, so those are applied.
 */
object DecodedOrientation {
    /** Clockwise [degrees] to rotate, after mirroring left-right when [mirror] (EXIF order). */
    data class Correction(val degrees: Int, val mirror: Boolean)

    fun correction(exifOrientation: Int, decodedWidth: Int, decodedHeight: Int): Correction? {
        val quarter = exifOrientation in TRANSPOSE..ROTATE_270
        if (quarter && decodedWidth < decodedHeight) return null
        return when (exifOrientation) {
            FLIP_HORIZONTAL -> Correction(0, mirror = true)
            ROTATE_180 -> Correction(180, mirror = false)
            FLIP_VERTICAL -> Correction(180, mirror = true)
            TRANSPOSE -> Correction(270, mirror = true)
            ROTATE_90 -> Correction(90, mirror = false)
            TRANSVERSE -> Correction(90, mirror = true)
            ROTATE_270 -> Correction(270, mirror = false)
            else -> null
        }
    }

    private const val FLIP_HORIZONTAL = 2
    private const val ROTATE_180 = 3
    private const val FLIP_VERTICAL = 4
    private const val TRANSPOSE = 5
    private const val ROTATE_90 = 6
    private const val TRANSVERSE = 7
    private const val ROTATE_270 = 8
}
