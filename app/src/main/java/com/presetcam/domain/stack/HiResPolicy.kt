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
 *
 * IQ3 (image reviewer, 1.23.24 baseline): even on the main lens and the telephotos, the JPEG merge's
 * 25 MP held no more real detail than the lens's own 12 MP and added staircase and stipple texture.
 * So a lens gets Hi-Res only where [SuperResGate] lists it as proven on the chart for the frames
 * the capture can give ([raw]: a RAW burst); everywhere else the photo is the lens's own size.
 */
object HiResPolicy {
    enum class Decision(val note: String?) {
        HI_RES(null),
        NOT_PROVEN("Saved at the lens's own size: a larger photo would only be enlarged, super-resolution has not passed the chart test on this lens"),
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
     * ratio against the main camera is judged). [raw]: the capture can take the burst as RAW frames.
     */
    fun decide(front: Boolean, zoom: Float, serving: PhysicalLens?, raw: Boolean = false): Decision {
        val base = serving?.zoomBase ?: if (front) 1f else zoom.coerceAtMost(1f)
        // A crop of the serving lens is enlarged whatever the merge: never larger than the lens.
        if (!front && base >= ULTRA_WIDE_BELOW && zoom / base > MAX_CROP) return Decision.DIGITAL_CROP
        val input = if (raw && serving?.supportsRaw != false) SuperResGate.Input.RAW else SuperResGate.Input.JPEG
        if (SuperResGate.passes(SuperResGate.lensFor(front, serving, base), input)) return Decision.HI_RES
        return when {
            front -> Decision.FRONT_CAMERA
            base < ULTRA_WIDE_BELOW || zoom < ULTRA_WIDE_BELOW -> Decision.ULTRA_WIDE
            else -> Decision.NOT_PROVEN
        }
    }
}
