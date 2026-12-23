package com.presetcam.domain

import com.presetcam.domain.scene.SensorRect
import kotlin.math.roundToInt

/**
 * The sensor region auto-exposure reads for a [MeteringMode]. The region is centred in [crop],
 * the part of the sensor the picture currently shows (zoom included), so Spot stays the same small
 * patch of the frame at any zoom.
 */
object MeteringZones {
    /** Centre-weighted: the middle 40% of the frame's width and height. */
    const val CENTRE_FRACTION: Float = 0.4f

    /** Spot: about 6% of the frame's width, square. */
    const val SPOT_FRACTION: Float = 0.06f

    /** The region for [mode], or null for Matrix (the camera meters the whole frame itself). */
    fun regionFor(mode: MeteringMode, crop: SensorRect): SensorRect? {
        if (crop.isEmpty) return null
        val (w, h) = when (mode) {
            MeteringMode.MATRIX -> return null
            MeteringMode.CENTRE -> crop.width * CENTRE_FRACTION to crop.height * CENTRE_FRACTION
            MeteringMode.SPOT -> {
                val side = minOf(crop.width, crop.height) * SPOT_FRACTION * 1.5f
                side to side
            }
        }
        val halfW = (w / 2f).roundToInt().coerceAtLeast(1)
        val halfH = (h / 2f).roundToInt().coerceAtLeast(1)
        val cx = crop.centerX.roundToInt()
        val cy = crop.centerY.roundToInt()
        return SensorRect(
            (cx - halfW).coerceAtLeast(crop.left),
            (cy - halfH).coerceAtLeast(crop.top),
            (cx + halfW).coerceAtMost(crop.right),
            (cy + halfH).coerceAtMost(crop.bottom),
        )
    }

    fun label(mode: MeteringMode): String = when (mode) {
        MeteringMode.MATRIX -> "Matrix"
        MeteringMode.CENTRE -> "Centre"
        MeteringMode.SPOT -> "Spot"
    }
}

/** The user's exposure lock (AE-L) and focus lock (AF-L), each on its own. */
data class ViewLocks(val exposure: Boolean = false, val focus: Boolean = false) {
    val any: Boolean get() = exposure || focus

    /** "AE/AF lock", "AE lock" or "AF lock". */
    val label: String get() = when {
        exposure && focus -> "AE/AF lock"
        exposure -> "AE lock"
        focus -> "AF lock"
        else -> ""
    }
}
