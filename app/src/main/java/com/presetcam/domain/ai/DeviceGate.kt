package com.presetcam.domain.ai

import kotlin.math.ceil
import kotlin.math.max

/** Where a model runs. GPU means the LiteRT GPU delegate; CPU is LiteRT's XNNPACK path. */
enum class Backend(val label: String) { GPU("GPU"), CPU("CPU") }

/**
 * What the phone can give an AI edit right now.
 *
 * @property totalRamMb installed memory.
 * @property availableRamMb memory the system reports free at this moment.
 * @property lowRamDevice the system's own low-memory flag.
 * @property gpuDelegate true when LiteRT says its GPU delegate supports this phone.
 * @property supported64Bit true on a 64-bit ABI; models are built for arm64 only.
 */
data class DeviceProfile(
    val totalRamMb: Int,
    val availableRamMb: Int,
    val lowRamDevice: Boolean,
    val gpuDelegate: Boolean,
    val supported64Bit: Boolean,
)

sealed interface GateDecision {
    data class Allowed(
        val backend: Backend,
        val outputWidth: Int,
        val outputHeight: Int,
        val tiles: Int,
        val peakMb: Int,
        val estimatedSeconds: Int?,
    ) : GateDecision

    data class Blocked(val reason: String) : GateDecision
}

/**
 * Decides whether a model may run on a photo, before any work starts. It refuses rather than
 * risk the app being killed halfway through: the output bitmap, the source bitmap and the
 * model's working memory must fit in what the system says is free, with a margin.
 */
object DeviceGate {
    /**
     * No size limit of PresetCam's own: an upscale runs whenever the phone has the memory for it.
     * Only two limits of the formats remain. A JPEG can't be wider or taller than 65,535 pixels,
     * and Android keeps one photo in a single block of at most 2 GB (about 536 MP). Past those a
     * photo can't be held or saved at all, so the upscale is refused with that reason.
     */
    const val MAX_SIDE: Int = 65_500
    const val MAX_OUTPUT_PIXELS: Long = Int.MAX_VALUE / 4L
    private const val MIN_TOTAL_RAM_MB = 6 * 1024
    private const val SAFETY_MB = 600
    private const val CPU_SLOWDOWN = 8

    fun decide(model: AcceptedModel, device: DeviceProfile, width: Int, height: Int): GateDecision {
        val scale = model.scale
        val outW = width.toLong() * scale
        val outH = height.toLong() * scale
        val outMp = outW * outH / 1_000_000.0
        return when {
            !device.supported64Bit -> GateDecision.Blocked("AI edits need a 64-bit phone")
            device.lowRamDevice || device.totalRamMb < MIN_TOTAL_RAM_MB ->
                GateDecision.Blocked("AI edits need at least ${MIN_TOTAL_RAM_MB / 1024} GB of memory")
            device.totalRamMb < model.spec.minRamMb ->
                GateDecision.Blocked("${model.spec.name} needs ${model.spec.minRamMb / 1024} GB of memory")
            max(outW, outH) > MAX_SIDE ->
                GateDecision.Blocked("The result would be ${outW}×${outH} pixels, and a JPEG can't be more than 65,535 pixels on a side. ${smaller(scale)}")
            outW * outH > MAX_OUTPUT_PIXELS ->
                GateDecision.Blocked("The result would be ${outMp.toInt()} MP, more than Android can hold as one photo (about ${MAX_OUTPUT_PIXELS / 1_000_000} MP). ${smaller(scale)}")
            else -> {
                val peak = peakMb(model, width, height)
                if (peak + SAFETY_MB > device.availableRamMb) {
                    GateDecision.Blocked("Not enough free memory right now (${device.availableRamMb} MB free, about ${peak + SAFETY_MB} MB needed). Close other apps and try again")
                } else {
                    val backend = if (device.gpuDelegate) Backend.GPU else Backend.CPU
                    val tiles = tileCount(model, width, height)
                    val seconds = model.spec.msPerTileGpu?.let { ms ->
                        val perTile = if (backend == Backend.GPU) ms else ms * CPU_SLOWDOWN
                        ceil(tiles * perTile / 1000.0).toInt()
                    }
                    GateDecision.Allowed(backend, outW.toInt(), outH.toInt(), tiles, peak, seconds)
                }
            }
        }
    }

    private fun smaller(scale: Int): String = if (scale > 2) "Try 2x, or crop first" else "Crop the photo first"

    fun tileCount(model: AcceptedModel, width: Int, height: Int): Int =
        TilePlan.of(width, height, model.spec.tile, model.spec.pad).tiles.size

    /**
     * Memory at the busiest moment of the save: the full photo the editor keeps and its working
     * copy, the model's output and the developed copy of it (each step frees the one before), the
     * model file mapped in, and float input and output tensors with the interpreter's own working
     * set (about four times its output tensor).
     */
    fun peakMb(model: AcceptedModel, width: Int, height: Int): Int {
        val scale = model.scale.toLong()
        val source = width.toLong() * height * 4
        val output = source * scale * scale
        val tile = model.spec.tile.toLong()
        val tensors = tile * tile * 3 * 4 * (1 + 5 * scale * scale)
        val kept = if (scale > 1) 2 * source + 2 * output else source + output
        val bytes = kept + model.spec.sizeBytes + tensors
        return (bytes / (1024 * 1024)).toInt() + 1
    }
}
