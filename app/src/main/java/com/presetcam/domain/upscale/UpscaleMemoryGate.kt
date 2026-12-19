package com.presetcam.domain.upscale

import com.presetcam.domain.ai.Backend
import com.presetcam.domain.ai.DeviceProfile
import kotlin.math.ceil

/**
 * What one step of a repair chain will cost.
 *
 * @property peakBytes memory at the busiest moment of this step.
 * @property tiles model windows the step runs.
 * @property seconds estimated time, or null when the model has no measured speed.
 */
data class StepCost(
    val step: RepairStep,
    val inputWidth: Int,
    val inputHeight: Int,
    val tiles: Int,
    val peakBytes: Long,
    val backend: Backend,
    val seconds: Double?,
) {
    val outputWidth: Int get() = inputWidth * step.scale
    val outputHeight: Int get() = inputHeight * step.scale
    val peakMb: Int get() = ceilMb(peakBytes)
}

sealed interface ChainDecision {
    /**
     * @property steps the chain in the order it runs, with what each step costs.
     * @property peakMb the largest single-step peak; steps run one after the other and free
     *   their model and scratch before the next loads.
     * @property estimatedSeconds total time when every model has a measured speed.
     */
    data class Allowed(val steps: List<StepCost>, val peakMb: Int, val estimatedSeconds: Int?) : ChainDecision {
        val outputWidth: Int get() = steps.last().outputWidth
        val outputHeight: Int get() = steps.last().outputHeight
        val tiles: Int get() = steps.sumOf { it.tiles }
    }

    /** @property suggestion a smaller run that would fit, in plain words, when there is one. */
    data class Blocked(val reason: String, val suggestion: String? = null) : ChainDecision
}

/**
 * Decides whether a chain of repairs and an upscale may run on a photo, before any work starts.
 * Like the single-model gate it refuses rather than risk the system killing the app halfway: for
 * every step, the photo the editor keeps, that step's input and output bitmaps, the model file,
 * its tensors and the tiling engine's strips must fit in what the system reports free, with a
 * margin. Models that won't load on this runtime are refused with the reason the checker found.
 */
object UpscaleMemoryGate {
    const val MAX_OUTPUT_MP: Int = 64
    const val MIN_TOTAL_RAM_MB: Int = 6 * 1024
    const val SAFETY_MB: Int = 600
    private const val BITMAP_BYTES_PER_PIXEL = 4L
    private const val CPU_SLOWDOWN = 8.0
    private const val MOSTLY_GPU_SLOWDOWN = 1.5

    fun decide(steps: List<RepairStep>, device: DeviceProfile, width: Int, height: Int): ChainDecision {
        require(width > 0 && height > 0) { "Photo must not be empty" }
        val chain = RepairChain.order(steps)
        chain.firstOrNull { it.verdict == RunVerdict.WILL_NOT_LOAD }?.let {
            return ChainDecision.Blocked("${it.name} doesn't run on this version of the AI runtime")
        }
        if (!device.supported64Bit) return ChainDecision.Blocked("AI edits need a 64-bit phone")
        if (device.lowRamDevice || device.totalRamMb < MIN_TOTAL_RAM_MB) {
            return ChainDecision.Blocked("AI edits need at least ${MIN_TOTAL_RAM_MB / 1024} GB of memory")
        }
        val sizes = RepairChain.sizes(chain, width, height)
        val (outW, outH) = sizes.last()
        val outMp = outW.toLong() * outH / 1_000_000.0
        if (outMp > MAX_OUTPUT_MP) {
            return ChainDecision.Blocked(
                "The result would be ${outMp.toInt()} MP; PresetCam stops at $MAX_OUTPUT_MP MP",
                smallerUpscale(chain, device, width, height) ?: "Crop the photo first",
            )
        }
        val costs = chain.mapIndexed { i, step ->
            cost(step, sizes[i].first, sizes[i].second, keepsOriginal = i > 0, device = device, original = width.toLong() * height)
        }
        val peak = costs.maxOf { it.peakBytes }
        val peakMb = ceilMb(peak)
        if (peakMb + SAFETY_MB > device.availableRamMb) {
            return ChainDecision.Blocked(
                "Not enough free memory right now (${device.availableRamMb} MB free, about ${peakMb + SAFETY_MB} MB needed)",
                smallerUpscale(chain, device, width, height) ?: "Close other apps and try again",
            )
        }
        val seconds = if (costs.all { it.seconds != null }) ceil(costs.sumOf { it.seconds!! }).toInt() else null
        return ChainDecision.Allowed(costs, peakMb, seconds)
    }

    /**
     * Cost of one step. The editor always keeps the original photo; a later step also holds its
     * input (the previous step's result) and its output, both as ARGB bitmaps.
     */
    fun cost(step: RepairStep, width: Int, height: Int, keepsOriginal: Boolean, device: DeviceProfile, original: Long = 0): StepCost {
        val s = step.scale.toLong()
        val input = width.toLong() * height * BITMAP_BYTES_PER_PIXEL
        val output = input * s * s
        val kept = if (keepsOriginal) original * BITMAP_BYTES_PER_PIXEL else 0L
        val tile = step.tile.toLong()
        // Float input and output tensors plus the interpreter's working set (about four times its
        // output tensor), as measured for the single-model gate.
        val tensors = tile * tile * 3 * Float.SIZE_BYTES * (1 + 5 * s * s)
        val strips = SeamBlendRunner.workingBytes(width, step.tile, step.overlap, step.scale)
        val peak = kept + input + output + step.modelBytes + tensors + strips
        val plan = BlendTilePlan(width, height, step.tile, step.pad, step.overlap)
        val gpu = device.gpuDelegate && step.verdict != RunVerdict.CPU_ONLY
        val backend = if (gpu) Backend.GPU else Backend.CPU
        val perTile = step.msPerTileGpu?.let { ms ->
            when {
                !gpu -> ms * CPU_SLOWDOWN
                step.verdict == RunVerdict.MOSTLY_GPU -> ms * MOSTLY_GPU_SLOWDOWN
                else -> ms.toDouble()
            }
        }
        return StepCost(step, width, height, plan.tiles, peak, backend, perTile?.let { it * plan.tiles / 1000.0 })
    }

    /** A 2x upscale in place of a 4x one, when that would fit. */
    private fun smallerUpscale(chain: List<RepairStep>, device: DeviceProfile, width: Int, height: Int): String? {
        val up = chain.lastOrNull { it.kind == RepairKind.UPSCALE && it.scale == 4 } ?: return null
        val smaller = chain.map { if (it === up) it.copy(scale = 2, name = it.name) else it }
        return if (decide(smaller, device, width, height) is ChainDecision.Allowed) "A 2x upscale fits" else null
    }
}

internal fun ceilMb(bytes: Long): Int = ((bytes + 1024 * 1024 - 1) / (1024 * 1024)).toInt()
