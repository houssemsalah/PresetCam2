package com.presetcam.domain.stack

import com.presetcam.domain.PhysicalLens
import kotlin.math.abs

/**
 * Where a photo larger than the lens's own size is honest (IQ3, image reviewer's 1.23.24 baseline).
 *
 * The phone gives apps at most the lens's own sampling (12.5 MP on the main, 5x and ultra-wide, 12 MP
 * on the 3x and front). A larger photo is only worth saving where multi-frame super-resolution adds
 * detail a plain enlargement does not, and that is proven on a chart, per lens and per kind of
 * input, by [com.presetcam.domain.raw.superres] 's chart harness (app/src/test, SuperResChartTest):
 * all of the reviewer's bar must hold, on three bursts, (a) slanted-edge MTF50 at least 15% over the
 * single frame's Lanczos upscale, both measured before any sharpening (sharpening alone moves MTF50
 * as much as the bar), (b) a Siemens star resolved to a smaller radius, (c) closer to a
 * higher-resolution reference than the Lanczos upscale, and (d) smaller text read and no line read
 * worse, with no more halo, noise or false colour than the shipped single photo. Everywhere else the
 * photo is saved at the lens's own size (docs/design/raw-superres.md). The chart test fails when this list claims a lens the harness does not pass, or leaves out
 * one it passes, so the list and the measurement cannot drift apart.
 */
object SuperResGate {
    private const val UM_PER_MM = 1000f
    private const val ZOOM_TOLERANCE = 0.15f
    private const val APERTURE_TOLERANCE = 0.15f

    /** What the merge starts from. */
    enum class Input {
        /** The camera's own JPEGs: demosaiced, denoised and sharpened before the merge sees them. */
        JPEG,
        /** The sensor's Bayer RAW frames (DNG), merged before any demosaic. */
        RAW,
    }

    /**
     * The S25 Ultra's lenses as its probe lists them (SM-S938B, Dec 18): pixel pitch from the
     * physical sensor width over the pixel array, f-number, RAW size, optical stabilisation. The
     * chart harness simulates each one's sampling from these numbers.
     */
    enum class Lens(
        val label: String,
        val front: Boolean,
        val zoomBase: Float,
        val fNumber: Float,
        val rawWidth: Int,
        val rawHeight: Int,
        val sensorWidthMm: Float,
        val ois: Boolean,
    ) {
        MAIN("1x main", false, 1f, 1.7f, 4080, 3060, 9.792f, true),
        TELE_3X("3x telephoto", false, 2.74f, 2.4f, 4000, 3000, 4.48f, true),
        TELE_5X("5x periscope", false, 5.06f, 3.4f, 4080, 3060, 5.712f, true),
        ULTRA_WIDE("0.6x ultra-wide", false, 0.6f, 1.9f, 4080, 3060, 5.712f, false),
        FRONT("front", true, 1f, 2.2f, 4000, 3000, 4.48f, false),
        ;

        /** Photosite pitch in micrometres. */
        val pitchUm: Float get() = sensorWidthMm * UM_PER_MM / rawWidth
    }

    /**
     * Lenses and inputs whose chart test passes every part of the bar. Kept equal to the harness's
     * verdict by SuperResChartTest. Empty until a merge earns its place: nothing is enlarged on trust.
     */
    val PASSED: Set<Pair<Lens, Input>> = emptySet()

    fun passes(lens: Lens?, input: Input): Boolean = lens != null && (lens to input) in PASSED

    /** Any lens of this phone at all, with this input: the Hi-Res option is shown only then. */
    fun anyPasses(input: Input): Boolean = PASSED.any { it.second == input }

    /**
     * The profile of the physical lens serving a photo, or null when it is not one the harness
     * simulated (another phone, or a lens that reports other optics): such a lens is never enlarged.
     * [serving] null is judged from [front] and [zoomBase] alone.
     */
    fun lensFor(front: Boolean, serving: PhysicalLens?, zoomBase: Float = serving?.zoomBase ?: 1f): Lens? {
        val candidates = Lens.entries.filter { it.front == front && abs(it.zoomBase - zoomBase) <= it.zoomBase * ZOOM_TOLERANCE }
        val lens = candidates.firstOrNull() ?: return null
        if (serving == null) return lens
        if (serving.aperture > 0f && abs(serving.aperture - lens.fNumber) > APERTURE_TOLERANCE) return null
        val raw = serving.maxRawSize
        if (raw != null && !(maxOf(raw.width, raw.height) == lens.rawWidth && minOf(raw.width, raw.height) == lens.rawHeight)) return null
        return lens
    }
}
