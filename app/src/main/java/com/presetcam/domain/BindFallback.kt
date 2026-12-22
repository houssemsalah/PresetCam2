package com.presetcam.domain

/**
 * One configuration to try when the camera refuses the one asked for: what it gives up. Applied to
 * the requested session by the camera engine; each step is read on its own, not added to the ones
 * before it.
 */
data class BindFallback(
    /** A recorder setting every camera accepts. */
    val safeRecorder: Boolean = false,
    /** No motion-photo or panorama frames from the viewfinder. */
    val dropFrameTap: Boolean = false,
    val dropUltraHdr: Boolean = false,
    /** JPEG instead of RAW + JPEG, from the same locked lens (R3). */
    val jpegOnly: Boolean = false,
    val dropLensLock: Boolean = false,
    val dropGpuFilter: Boolean = false,
) {
    companion object {
        /**
         * The order to try when the camera refuses a configuration. The optical lens matters more
         * than the HDR container and more than RAW: Ultra HDR goes first, then RAW on the locked lens,
         * and only then the lens lock. Dropping the lock first saved 5x + Ultra HDR photos from the
         * 3x lens (R7) and 3x RAW presets as 1x DNGs (R3). Motion photos give way first, as an extra.
         *
         * [motionFrames]: the session taps viewfinder frames for a motion photo. [rawOnLockedLens]:
         * the session asks for RAW on a locked lens.
         */
        fun order(motionFrames: Boolean, rawOnLockedLens: Boolean): List<BindFallback> = buildList {
            add(BindFallback())
            add(BindFallback(safeRecorder = true))
            if (motionFrames) add(BindFallback(dropFrameTap = true))
            add(BindFallback(dropUltraHdr = true))
            if (rawOnLockedLens) {
                add(BindFallback(jpegOnly = true))
                add(BindFallback(jpegOnly = true, dropUltraHdr = true))
            }
            add(BindFallback(dropLensLock = true))
            add(BindFallback(dropLensLock = true, dropUltraHdr = true))
            add(BindFallback(dropGpuFilter = true))
            add(BindFallback(dropLensLock = true, dropUltraHdr = true, dropGpuFilter = true))
            add(BindFallback(dropLensLock = true, dropUltraHdr = true, dropGpuFilter = true, dropFrameTap = true))
        }
    }
}
