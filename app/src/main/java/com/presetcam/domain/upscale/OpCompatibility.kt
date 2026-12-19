package com.presetcam.domain.upscale

/** Where a model can run in the shipped LiteRT, best first. */
enum class RunVerdict(val label: String) {
    GPU("Runs fully on the GPU"),
    MOSTLY_GPU("Runs on the GPU with some nodes on the CPU"),
    CPU_ONLY("Runs on the CPU only"),
    WILL_NOT_LOAD("LiteRT cannot load it"),
}

/**
 * One problem found in a model.
 *
 * @property blocksLoading true when the interpreter will refuse the model outright.
 * @property gpuOnly true when the op only falls back from the GPU to the CPU.
 */
data class OpIssue(val op: String, val version: Int, val reason: String, val blocksLoading: Boolean, val gpuOnly: Boolean = false)

/**
 * Whether a scanned model will run in [runtime], and how.
 *
 * @property gpuNodes nodes whose operator the GPU delegate can run.
 * @property nodes all nodes in the model.
 */
data class CompatibilityReport(
    val runtime: String,
    val verdict: RunVerdict,
    val issues: List<OpIssue>,
    val gpuNodes: Int,
    val nodes: Int,
) {
    val loads: Boolean get() = verdict != RunVerdict.WILL_NOT_LOAD

    /** Share of nodes the GPU can take, 0..1. */
    val gpuShare: Float get() = if (nodes == 0) 0f else gpuNodes.toFloat() / nodes

    /** One line for the diagnostics log and the model list. */
    val summary: String
        get() = buildString {
            append(verdict.label).append(" (").append(runtime).append(")")
            val blocking = issues.filter { it.blocksLoading }
            if (blocking.isNotEmpty()) append(": ").append(blocking.joinToString("; ") { it.reason })
            else if (verdict == RunVerdict.MOSTLY_GPU) append(": ${(gpuShare * 100).toInt()}% of nodes on the GPU")
        }
}

/**
 * Checks a [ModelScan] against the operators and versions built into the app's LiteRT, so a
 * downloaded model that cannot run is refused with a plain reason before any memory is spent,
 * instead of failing deep inside the interpreter with "Didn't find op for builtin opcode".
 *
 * The GPU side is a forecast: the delegate also checks shapes and options per node, which the
 * scan does not see, so [RunVerdict.GPU] means every operator has a GPU kernel and no input type
 * rules it out. The app still falls back to the CPU if the delegate refuses at load time.
 */
object OpCompatibility {
    /** Element types the GPU delegate cannot hold in its buffers. */
    private val gpuUnsafeKinds = setOf(TensorKind.BOOL, TensorKind.INT64, TensorKind.STRING, TensorKind.COMPLEX64, TensorKind.FLOAT64)

    /** GPU kernels work on tensors of at most this rank. */
    private const val GPU_MAX_RANK = 4

    /** Below this share of nodes on the GPU, the copies between GPU and CPU cost more than they save. */
    private const val MOSTLY_GPU = 0.9f

    fun check(scan: ModelScan, ops: Map<Int, RegisteredOp> = LiteRtOps.registered, runtime: String = LiteRtOps.RUNTIME): CompatibilityReport {
        val issues = mutableListOf<OpIssue>()
        var gpuNodes = 0
        scan.ops.forEach { use ->
            val registered = ops[use.code]
            when {
                use.code == LiteRtOps.CUSTOM -> issues += OpIssue(use.name, use.version, customReason(use.name), blocksLoading = true)
                registered == null -> issues += OpIssue(use.name, use.version, "${use.name} is not built into $runtime", blocksLoading = true)
                use.version > registered.maxVersion ->
                    issues += OpIssue(use.name, use.version, versionReason(use, registered, runtime), blocksLoading = true)
                use.version < registered.minVersion ->
                    issues += OpIssue(use.name, use.version, "${use.name} version ${use.version} is older than $runtime accepts", blocksLoading = true)
                else -> {
                    val gpuProblem = when {
                        !registered.gpu -> "${use.name} has no GPU kernel"
                        use.inputKinds.any { it in gpuUnsafeKinds } ->
                            "${use.name} reads ${use.inputKinds.filter { it in gpuUnsafeKinds }.joinToString { it.label }} tensors, which the GPU cannot hold"
                        use.maxInputRank > GPU_MAX_RANK -> "${use.name} works on ${use.maxInputRank}-D tensors; the GPU stops at $GPU_MAX_RANK-D"
                        else -> null
                    }
                    if (gpuProblem == null) gpuNodes += use.uses
                    else issues += OpIssue(use.name, use.version, gpuProblem, blocksLoading = false, gpuOnly = true)
                }
            }
        }
        val graphKinds = (scan.inputs + scan.outputs).map { it.kind }.toSet()
        if (graphKinds.any { it != TensorKind.FLOAT32 }) {
            issues += OpIssue("graph", 0, "Inputs and outputs must be float32, found ${graphKinds.joinToString { it.label }}", blocksLoading = true)
        }
        val verdict = when {
            issues.any { it.blocksLoading } -> RunVerdict.WILL_NOT_LOAD
            scan.nodes > 0 && gpuNodes == scan.nodes -> RunVerdict.GPU
            scan.nodes > 0 && gpuNodes.toFloat() / scan.nodes >= MOSTLY_GPU -> RunVerdict.MOSTLY_GPU
            else -> RunVerdict.CPU_ONLY
        }
        return CompatibilityReport(runtime, verdict, issues, gpuNodes, scan.nodes)
    }

    private fun customReason(name: String): String = when {
        name.startsWith("Flex") -> "$name needs TensorFlow Select ops, which PresetCam does not ship"
        else -> "Custom op $name is not built into LiteRT"
    }

    private fun versionReason(use: OpUse, registered: RegisteredOp, runtime: String): String {
        val base = "${use.name} version ${use.version} is newer than $runtime supports (up to ${registered.maxVersion})"
        val hint = when {
            (use.code == LiteRtOps.PAD || use.code == LiteRtOps.PADV2) && TensorKind.BOOL in use.inputKinds ->
                ". It pads a true/false tensor, usually a window-attention mask; export the mask as a float constant instead"
            use.inputKinds.any { it == TensorKind.BOOL } -> ". It works on true/false tensors; export them as float"
            else -> ". Convert the model with an older converter or move PresetCam to a newer LiteRT"
        }
        return base + hint
    }
}
