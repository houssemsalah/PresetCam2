package com.presetcam.domain.upscale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpCompatibilityTest {
    private val f32 = setOf(TensorKind.FLOAT32)

    private fun scan(vararg ops: OpUse, inputKind: TensorKind = TensorKind.FLOAT32): ModelScan {
        val io = listOf(TensorInfo("x", inputKind, listOf(1, 256, 256, 3)))
        return ModelScan(3, ops.toList(), io, listOf(TensorInfo("y", TensorKind.FLOAT32, listOf(1, 256, 256, 3))), 1, ops.sumOf { it.uses }, f32)
    }

    private fun op(name: String, version: Int = 1, uses: Int = 1, kinds: Set<TensorKind> = f32, rank: Int = 4): OpUse {
        val code = LiteRtOps.registered.values.single { it.name == name }.code
        return OpUse(code, null, version, uses, kinds, rank)
    }

    @Test
    fun theShippedRuntimeStopsAtPadVersionFour() {
        val pad = LiteRtOps.registered.getValue(LiteRtOps.PAD)
        assertEquals("PAD", pad.name)
        assertEquals(4, pad.maxVersion)
        assertEquals("PADV2", LiteRtOps.registered.getValue(LiteRtOps.PADV2).name)
    }

    @Test
    fun aPaddedTrueFalseMaskStopsTheModelLoadingAndSaysHowToFixIt() {
        val report = OpCompatibility.check(scan(op("CONV_2D", uses = 40), op("PAD", version = 5, kinds = setOf(TensorKind.BOOL, TensorKind.INT32))))
        assertEquals(RunVerdict.WILL_NOT_LOAD, report.verdict)
        assertFalse(report.loads)
        val issue = report.issues.single { it.blocksLoading }
        assertEquals("PAD", issue.op)
        assertTrue(issue.reason, issue.reason.contains("up to 4"))
        assertTrue(issue.reason, issue.reason.contains("float constant"))
        assertTrue(report.summary, report.summary.startsWith(RunVerdict.WILL_NOT_LOAD.label))
    }

    @Test
    fun aNewerVersionWithoutMasksSuggestsAnOlderConverter() {
        val report = OpCompatibility.check(scan(op("CONV_2D", version = 99)))
        assertTrue(report.issues.single().reason.contains("older converter"))
    }

    @Test
    fun plainConvolutionModelsRunFullyOnTheGpu() {
        val report = OpCompatibility.check(scan(op("CONV_2D", 3, 120), op("ADD", 1, 60), op("DEPTHWISE_CONV_2D", 1, 30), op("PAD", 1, 4)))
        assertEquals(RunVerdict.GPU, report.verdict)
        assertTrue(report.issues.isEmpty())
        assertEquals(1f, report.gpuShare, 0f)
    }

    @Test
    fun oneOpWithoutAGpuKernelLeavesTheRestOnTheGpu() {
        val report = OpCompatibility.check(scan(op("CONV_2D", uses = 177), op("RELU_0_TO_1")))
        assertEquals(RunVerdict.MOSTLY_GPU, report.verdict)
        val issue = report.issues.single()
        assertTrue(issue.gpuOnly)
        assertFalse(issue.blocksLoading)
        assertTrue(report.summary, report.summary.contains("99%"))
    }

    @Test
    fun manyCpuOnlyNodesMakeItACpuModel() {
        val report = OpCompatibility.check(scan(op("CONV_2D", uses = 10), op("SELECT", uses = 10, kinds = setOf(TensorKind.BOOL, TensorKind.FLOAT32))))
        assertEquals(RunVerdict.CPU_ONLY, report.verdict)
        assertTrue(report.issues.single().reason.contains("bool"))
    }

    @Test
    fun tensorsAboveFourDimensionsLeaveTheGpu() {
        val report = OpCompatibility.check(scan(op("TRANSPOSE", version = 6, rank = 6)))
        assertEquals(RunVerdict.CPU_ONLY, report.verdict)
        assertTrue(report.issues.single().reason.contains("6-D"))
    }

    @Test
    fun tensorFlowSelectOpsAreRefused() {
        val flex = OpUse(LiteRtOps.CUSTOM, "FlexErf", 1, 1, f32, 4)
        val report = OpCompatibility.check(scan(op("CONV_2D"), flex))
        assertEquals(RunVerdict.WILL_NOT_LOAD, report.verdict)
        assertTrue(report.summary.contains("TensorFlow Select"))
    }

    @Test
    fun operatorsMissingFromTheRuntimeAreRefused() {
        val unknown = OpUse(250, null, 1, 1, f32, 4)
        val report = OpCompatibility.check(scan(unknown))
        assertEquals(RunVerdict.WILL_NOT_LOAD, report.verdict)
        assertTrue(report.issues.single().reason.contains("not built into"))
    }

    @Test
    fun graphInputsMustBeFloat() {
        val report = OpCompatibility.check(scan(op("CONV_2D"), inputKind = TensorKind.UINT8))
        assertEquals(RunVerdict.WILL_NOT_LOAD, report.verdict)
        assertEquals("graph", report.issues.single().op)
    }

    @Test
    fun checksAgainstAnotherRuntimeTable() {
        val newer = LiteRtOps.registered + (LiteRtOps.PAD to RegisteredOp(LiteRtOps.PAD, "PAD", 1, 6, gpu = true))
        val report = OpCompatibility.check(scan(op("PAD", version = 5, kinds = setOf(TensorKind.FLOAT32))), newer, "newer")
        assertEquals(RunVerdict.GPU, report.verdict)
        assertEquals("newer", report.runtime)
    }

    @Test
    fun scannedFileFeedsTheChecker() {
        val bytes = TinyTflite.model(
            codes = listOf(TinyTflite.Code(LiteRtOps.PAD, version = 5)),
            tensors = listOf(TinyTflite.Tensor(listOf(1, 8, 8, 1), TensorKind.FLOAT32), TinyTflite.Tensor(listOf(1, 8, 8, 1), TensorKind.BOOL), TinyTflite.Tensor(listOf(1, 9, 9, 1))),
            nodes = listOf(TinyTflite.Node(0, listOf(1))),
            inputs = listOf(0),
            outputs = listOf(2),
        )
        val report = OpCompatibility.check(TfliteModelScanner.scan(bytes))
        assertEquals(RunVerdict.WILL_NOT_LOAD, report.verdict)
    }

    @Test
    fun registeredOpNamesAreUnique() {
        val names = LiteRtOps.registered.values.map { it.name }
        assertEquals(names.size, names.toSet().size)
        assertTrue(LiteRtOps.registered.all { (code, op) -> code == op.code && op.minVersion in 1..op.maxVersion })
    }
}
