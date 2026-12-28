package com.presetcam.domain.stack

import com.presetcam.domain.PhysicalLens

/**
 * Whether a Hi-Res (multi-frame super-resolution) photo can add real detail, or would only
 * enlarge what the lens already gives.
 *
 * Super-resolution recovers detail from the sub-pixel shifts between frames of one lens at its
 * own sampling. It cannot add detail to a frame that is already a digital crop (the crop is
 * upscaled first, so the splat interpolates interpolated pixels: small text turned into blocks at
 * 2x and 3x in the 20:22 phone run), and it has little to work with on the front camera or the
 * ultra-wide, whose frames are soft and noisy (watercolour skin on the 25 MP selfie). Those
 * photos are merged at the lens's own size instead, which is what Samsung and iPhone save too.
 */
object HiResPolicy {
    enum class Decision(val note: String?) {
        HI_RES(null),
        FRONT_CAMERA("Front camera: saved at the lens's own size, sharper than an enlarged selfie"),
        ULTRA_WIDE("Ultra-wide: saved at the lens's own size, it has no extra detail to recover"),
        DIGITAL_CROP("Digital zoom: saved at the lens's own size, enlarging a crop adds no detail"),
    }

    /** A crop of the serving lens beyond this is digital zoom (CameraX switches lenses within ~10%). */
    const val MAX_CROP: Float = 1.2f

    /** A lens whose own view is wider than this ratio of the main camera is the ultra-wide. */
    const val ULTRA_WIDE_BELOW: Float = 0.9f

    /**
     * [front]: the photo comes from the front camera. [zoom]: the logical zoom ratio of the shot.
     * [serving]: the physical lens that produces [zoom], or null when unknown (then only the zoom
     * ratio against the main camera is judged).
     */
    fun decide(front: Boolean, zoom: Float, serving: PhysicalLens?): Decision {
        if (front) return Decision.FRONT_CAMERA
        val base = serving?.zoomBase ?: 1f
        if (base < ULTRA_WIDE_BELOW || zoom < ULTRA_WIDE_BELOW) return Decision.ULTRA_WIDE
        if (zoom / base > MAX_CROP) return Decision.DIGITAL_CROP
        return Decision.HI_RES
    }
}
