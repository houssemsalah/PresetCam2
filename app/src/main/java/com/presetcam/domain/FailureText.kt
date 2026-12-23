package com.presetcam.domain

import java.io.FileNotFoundException
import java.io.IOException

/**
 * A plain cause for an error the user sees (R-050). Exception text ("Failed to decode stream:
 * android.graphics.ImageDecoder$DecodeException...") means nothing to them; the full text still
 * goes to the diagnostics log.
 */
object FailureText {
    fun cause(error: Throwable): String = when (error) {
        is OutOfMemoryError -> "the phone ran out of memory for this photo"
        is FileNotFoundException -> "the photo was moved or deleted"
        is SecurityException -> "PresetCam no longer has access to this photo"
        is IOException -> "the photo could not be read or written"
        else -> "something went wrong. The Camera Lab log has the details"
    }
}
