package com.presetcam.domain.storage

import java.util.Locale

/**
 * The viewfinder's free-space note. In video it shows whenever space is low: a recording that
 * fills the phone stops early, which a photo-only note (R-023) left unsaid.
 */
object StorageNote {
    private const val BYTES_PER_GB = 1024.0 * 1024 * 1024

    /** Null when nothing needs saying: space is fine and the details overlay is off. */
    fun text(freeBytes: Long, shotsRemaining: Long, low: Boolean, video: Boolean, overlay: Boolean): String? {
        if (!low && !overlay) return null
        val gb = String.format(Locale.US, "%.1f GB free", freeBytes / BYTES_PER_GB)
        return when {
            !video -> "$gb · about $shotsRemaining photos"
            low -> "$gb: a long recording may stop early"
            else -> gb
        }
    }
}
