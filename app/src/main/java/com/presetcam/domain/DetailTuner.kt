package com.presetcam.domain

import com.presetcam.domain.settings.Sharpening

/** Camera2 NOISE_REDUCTION_MODE / EDGE_MODE values, mirrored so the domain stays Android-free. */
object Camera2Modes {
    const val NR_OFF: Int = 0
    const val NR_FAST: Int = 1
    const val NR_HIGH_QUALITY: Int = 2
    const val NR_MINIMAL: Int = 3
    const val EDGE_OFF: Int = 0
    const val EDGE_FAST: Int = 1
    const val EDGE_HIGH_QUALITY: Int = 2
}

/** Sensor gain bands the tuner switches between. */
enum class IsoBand { LOW, MID, HIGH }

/** The NR and edge modes to request; `null` when the HAL lists none of the candidates. */
data class DetailModes(val noiseReduction: Int?, val edge: Int?)

/**
 * Adaptive noise reduction: picks NOISE_REDUCTION_MODE and EDGE_MODE from the live ISO and
 * whether faces are in frame.
 *
 * These bands are for the viewfinder; a single still asks for the still-capture mode
 * ([stillNoiseReduction]) for its one request.
 *
 * - Low ISO: minimal NR keeps fine texture (pores, hair, fabric).
 * - Mid ISO: fast NR; with faces, sharpening is capped at light so skin is not crunchy.
 * - High ISO: high-quality NR; sharpening is capped at light (off with faces) because it
 *   amplifies the noise that NR just removed.
 *
 * The band only changes after [STABLE_FRAMES] frames past a threshold, and leaving a band needs
 * the ISO to fall [HYSTERESIS] below its threshold, so the image does not flicker between modes.
 * Not thread-safe: call from the single camera callback thread.
 */
class DetailTuner(
    private val lowMax: Int = LOW_MAX_ISO,
    private val midMax: Int = MID_MAX_ISO,
) {
    var band: IsoBand = IsoBand.LOW
        private set
    private var pending: IsoBand = IsoBand.LOW
    private var pendingFrames: Int = 0
    private var started: Boolean = false

    /** @return the new band when it changed on this frame, else null. */
    fun update(iso: Int): IsoBand? {
        val target = targetBand(iso)
        if (!started) {
            started = true
            band = target
            pending = target
            return target
        }
        if (target == band) {
            pendingFrames = 0
            return null
        }
        if (target != pending) {
            pending = target
            pendingFrames = 0
        }
        pendingFrames++
        if (pendingFrames < STABLE_FRAMES) return null
        band = target
        pendingFrames = 0
        return target
    }

    fun reset() {
        started = false
        pendingFrames = 0
    }

    /** Band for [iso], biased toward the current band by [HYSTERESIS]. */
    private fun targetBand(iso: Int): IsoBand {
        val lowLimit = if (band == IsoBand.LOW) lowMax else (lowMax * (1f - HYSTERESIS)).toInt()
        val midLimit = if (band == IsoBand.HIGH) (midMax * (1f - HYSTERESIS)).toInt() else midMax
        return when {
            iso <= lowLimit -> IsoBand.LOW
            iso <= midLimit -> IsoBand.MID
            else -> IsoBand.HIGH
        }
    }

    companion object {
        /**
         * How much noisier [lens]'s pixels are than the main lens's at the same ISO: the ratio of
         * sensor areas, (main diagonal / lens diagonal)². The ISO bands were set on the main lens;
         * the S25 Ultra's 0.6x and 5x sensors are about a third of its area, so at the same ISO they
         * need the next band's noise reduction. 1 when a size is unknown or the lens is not smaller.
         */
        fun isoScale(lens: PhysicalLens?, lenses: List<PhysicalLens>): Float {
            val own = lens?.sensorDiagonalMm ?: return 1f
            val main = lenses.minByOrNull { kotlin.math.abs(it.zoomBase - 1f) }?.sensorDiagonalMm ?: return 1f
            if (own <= 0f || main <= 0f) return 1f
            return ((main / own) * (main / own)).coerceIn(1f, MAX_ISO_SCALE)
        }

        /** The largest [isoScale]: a sensor beyond six times smaller is not one this tuning knows. */
        const val MAX_ISO_SCALE: Float = 6f

        const val LOW_MAX_ISO: Int = 200
        const val MID_MAX_ISO: Int = 800
        const val HYSTERESIS: Float = 0.2f
        const val STABLE_FRAMES: Int = 15

        /**
         * Modes for [band]. [userSharpening] is the ceiling the user chose; adaptation only ever
         * lowers it. Every result is one of [nrModes] / [edgeModes] (what the HAL lists).
         */
        fun modesFor(
            band: IsoBand,
            facesInFrame: Boolean,
            userSharpening: Sharpening,
            nrModes: Set<Int>,
            edgeModes: Set<Int>,
        ): DetailModes {
            val nrPreference = when (band) {
                IsoBand.LOW -> listOf(Camera2Modes.NR_MINIMAL, Camera2Modes.NR_FAST, Camera2Modes.NR_HIGH_QUALITY)
                IsoBand.MID -> listOf(Camera2Modes.NR_FAST, Camera2Modes.NR_HIGH_QUALITY, Camera2Modes.NR_MINIMAL)
                IsoBand.HIGH -> listOf(Camera2Modes.NR_HIGH_QUALITY, Camera2Modes.NR_FAST, Camera2Modes.NR_MINIMAL)
            }
            val userEdge = when (userSharpening) {
                Sharpening.OFF -> Camera2Modes.EDGE_OFF
                Sharpening.LIGHT -> Camera2Modes.EDGE_FAST
                Sharpening.FULL -> Camera2Modes.EDGE_HIGH_QUALITY
            }
            val cap = when {
                band == IsoBand.HIGH && facesInFrame -> Camera2Modes.EDGE_OFF
                band == IsoBand.HIGH -> Camera2Modes.EDGE_FAST
                band == IsoBand.MID && facesInFrame -> Camera2Modes.EDGE_FAST
                else -> Camera2Modes.EDGE_HIGH_QUALITY
            }
            val wantedEdge = edgeRank(userEdge).coerceAtMost(edgeRank(cap))
            // Nearest listed edge mode at or below the wanted strength, else the weakest listed.
            val edge = EDGE_BY_STRENGTH.filter { edgeRank(it) <= wantedEdge && it in edgeModes }.maxByOrNull(::edgeRank)
                ?: EDGE_BY_STRENGTH.firstOrNull { it in edgeModes }
            return DetailModes(noiseReduction = nrPreference.firstOrNull { it in nrModes }, edge = edge)
        }

        /**
         * Noise reduction for a single still while Adaptive runs the viewfinder: high quality, which
         * is what Camera2 itself puts in a still-capture request. The bands above are tuned for the
         * live 30 fps stream, where Fast and Minimal are what the HAL can afford; applied to the
         * still as well (Camera2CameraControl options reach every request), they left the full grain
         * of an ISO 300 shot in the JPEG: 2.7 to 2.9 levels on his 1x Pro photos against 0.8 to 1.0 on
         * ISO 1600 to 1900 shots that the High band had sent at high quality (IQ8, review C3). Null
         * when the HAL lists no high-quality mode; the live band then stays.
         */
        fun stillNoiseReduction(nrModes: Set<Int>): Int? = Camera2Modes.NR_HIGH_QUALITY.takeIf { it in nrModes }

        private val EDGE_BY_STRENGTH: List<Int> =
            listOf(Camera2Modes.EDGE_OFF, Camera2Modes.EDGE_FAST, Camera2Modes.EDGE_HIGH_QUALITY)

        private fun edgeRank(mode: Int): Int = EDGE_BY_STRENGTH.indexOf(mode)
    }
}
