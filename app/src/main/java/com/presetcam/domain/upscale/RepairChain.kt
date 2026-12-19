package com.presetcam.domain.upscale

/**
 * The kinds of repair PresetCam can chain, in the order they must run. Each step works on what
 * the camera actually recorded, so the order matters:
 * - compression blocks are removed first, before anything mistakes them for detail or noise;
 * - noise goes before deblur, which otherwise sharpens the grain;
 * - the upscale runs last on a clean, sharp photo, so it enlarges detail rather than defects,
 *   and every earlier step works on the smaller image.
 */
enum class RepairKind(val label: String) {
    COMPRESSION("JPEG clean-up"),
    DENOISE("Denoise"),
    DEBLUR("Deblur"),
    UPSCALE("Upscale"),
}

/**
 * One model in a repair chain.
 *
 * @property modelBytes size of the model file, which is memory-mapped while it runs.
 * @property scale 1 for repairs, 2 or 4 for an upscale.
 * @property msPerTileGpu measured time per window on the GPU delegate, when known.
 * @property verdict where the model runs, from [OpCompatibility] on the downloaded file.
 */
data class RepairStep(
    val kind: RepairKind,
    val name: String,
    val modelBytes: Long,
    val tile: Int,
    val pad: Int,
    val scale: Int = 1,
    val msPerTileGpu: Int? = null,
    val verdict: RunVerdict = RunVerdict.GPU,
) {
    init {
        require(modelBytes >= 0) { "Model size must not be negative" }
        require(tile > 2 * pad) { "Tile $tile leaves no core with padding $pad" }
        require(scale in setOf(1, 2, 4)) { "Scale must be 1, 2 or 4" }
        require(kind == RepairKind.UPSCALE || scale == 1) { "${kind.label} must keep the size" }
    }

    val overlap: Int get() = BlendTilePlan.defaultOverlap(tile, pad)
}

/** Puts the steps the person picked into the order they must run, one model per kind. */
object RepairChain {
    fun order(steps: List<RepairStep>): List<RepairStep> {
        require(steps.isNotEmpty()) { "Pick at least one repair" }
        val twice = steps.groupBy { it.kind }.filterValues { it.size > 1 }.keys
        require(twice.isEmpty()) { "Only one ${twice.first().label} model per run" }
        return steps.sortedBy { it.kind.ordinal }
    }

    /** Size of the photo after each step, starting with the input. */
    fun sizes(steps: List<RepairStep>, width: Int, height: Int): List<Pair<Int, Int>> {
        val sizes = ArrayList<Pair<Int, Int>>(steps.size + 1)
        var w = width
        var h = height
        sizes += w to h
        for (step in steps) {
            w *= step.scale
            h *= step.scale
            sizes += w to h
        }
        return sizes
    }
}
