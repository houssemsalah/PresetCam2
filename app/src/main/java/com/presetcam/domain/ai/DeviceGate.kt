package com.presetcam.domain.ai

import kotlin.math.ceil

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
    /** Largest photo PresetCam writes, in megapixels. Bigger upscales are refused, never faked. */
    const val MAX_OUTPUT_MP: Int = 64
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
            outMp > MAX_OUTPUT_MP ->
                GateDecision.Blocked("The result would be ${outMp.toInt()} MP; PresetCam stops at $MAX_OUTPUT_MP MP. Crop or pick a smaller photo first")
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

    fun tileCount(model: AcceptedModel, width: Int, height: Int): Int =
        TilePlan.of(width, height, model.spec.tile, model.spec.pad).tiles.size

    /**
     * Memory at the busiest moment: source and output ARGB bitmaps, the model file mapped in, and
     * float input and output tensors with the interpreter's own working set (about four times its
     * output tensor).
     */
    fun peakMb(model: AcceptedModel, width: Int, height: Int): Int {
        val scale = model.scale.toLong()
        val source = width.toLong() * height * 4
        val output = source * scale * scale
        val tile = model.spec.tile.toLong()
        val tensors = tile * tile * 3 * 4 * (1 + 5 * scale * scale)
        val bytes = source + output + model.spec.sizeBytes + tensors
        return (bytes / (1024 * 1024)).toInt() + 1
    }
}
