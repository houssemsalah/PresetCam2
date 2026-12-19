package com.presetcam.domain.upscale

import com.presetcam.domain.ai.Backend
import com.presetcam.domain.ai.DeviceProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpscaleMemoryGateTest {
    private val s25Ultra = DeviceProfile(totalRamMb = 12 * 1024, availableRamMb = 5000, lowRamDevice = false, gpuDelegate = true, supported64Bit = true)
    private val denoise = RepairStep(RepairKind.DENOISE, "NAFNet denoise", 62_454_048, tile = 256, pad = 32, msPerTileGpu = 110)
    private val deblur = RepairStep(RepairKind.DEBLUR, "NAFNet deblur", 38_000_000, tile = 256, pad = 32, msPerTileGpu = 97)
    private val upscale2x = RepairStep(RepairKind.UPSCALE, "Real-ESRGAN 2x", 4_930_256, tile = 256, pad = 16, scale = 2, msPerTileGpu = 60, verdict = RunVerdict.MOSTLY_GPU)

    @Test
    fun putsRepairsInTheOrderTheyMustRun() {
        val ordered = RepairChain.order(listOf(upscale2x, deblur, denoise))
        assertEquals(listOf(RepairKind.DENOISE, RepairKind.DEBLUR, RepairKind.UPSCALE), ordered.map { it.kind })
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesTwoModelsOfOneKind() {
        RepairChain.order(listOf(denoise, denoise.copy(name = "other")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun onlyTheUpscaleMayChangeTheSize() {
        denoise.copy(scale = 2)
    }

    @Test
    fun sizesFollowTheChain() {
        val sizes = RepairChain.sizes(listOf(denoise, upscale2x), 4000, 3000)
        assertEquals(listOf(4000 to 3000, 4000 to 3000, 8000 to 6000), sizes)
    }

    @Test
    fun a12MegapixelPhotoCanBeCleanedAndDoubledOnAGalaxyS25Ultra() {
        val decision = UpscaleMemoryGate.decide(listOf(upscale2x, denoise), s25Ultra, 4000, 3000)
        decision as ChainDecision.Allowed
        assertEquals(8000, decision.outputWidth)
        assertEquals(6000, decision.outputHeight)
        assertEquals(listOf(RepairKind.DENOISE, RepairKind.UPSCALE), decision.steps.map { it.step.kind })
        assertTrue(decision.peakMb in 200..1000)
        assertEquals(decision.steps.maxOf { it.peakMb }, decision.peakMb)
        assertTrue(decision.estimatedSeconds!! > 0)
        assertEquals(decision.steps.sumOf { it.tiles }, decision.tiles)
    }

    @Test
    fun stepsRunOneAfterAnotherSoThePeakIsTheLargestStepNotTheSum() {
        val decision = UpscaleMemoryGate.decide(listOf(denoise, deblur, upscale2x), s25Ultra, 4000, 3000) as ChainDecision.Allowed
        val sum = decision.steps.sumOf { it.peakMb }
        assertTrue(decision.peakMb < sum)
    }

    @Test
    fun laterStepsCountThePhotoTheEditorKeeps() {
        val first = UpscaleMemoryGate.cost(denoise, 4000, 3000, keepsOriginal = false, device = s25Ultra)
        val later = UpscaleMemoryGate.cost(denoise, 4000, 3000, keepsOriginal = true, device = s25Ultra, original = 4000L * 3000)
        assertEquals(4000L * 3000 * 4, later.peakBytes - first.peakBytes)
    }

    @Test
    fun aResultPast64MegapixelsIsRefusedWithASmallerOption() {
        val upscale4x = upscale2x.copy(scale = 4, name = "Real-ESRGAN 4x")
        val decision = UpscaleMemoryGate.decide(listOf(upscale4x), s25Ultra, 4000, 3000)
        decision as ChainDecision.Blocked
        assertTrue(decision.reason, decision.reason.contains("192 MP"))
        assertEquals("A 2x upscale fits", decision.suggestion)
    }

    @Test
    fun tooLittleFreeMemoryIsRefused() {
        val busy = s25Ultra.copy(availableRamMb = 700)
        val decision = UpscaleMemoryGate.decide(listOf(denoise, upscale2x), busy, 4000, 3000)
        decision as ChainDecision.Blocked
        assertTrue(decision.reason, decision.reason.contains("700 MB free"))
        assertEquals("Close other apps and try again", decision.suggestion)
    }

    @Test
    fun smallPhonesAndModelsThatWontLoadAreRefused() {
        val small = s25Ultra.copy(totalRamMb = 4096)
        assertTrue(UpscaleMemoryGate.decide(listOf(denoise), small, 4000, 3000) is ChainDecision.Blocked)
        assertTrue(UpscaleMemoryGate.decide(listOf(denoise), s25Ultra.copy(supported64Bit = false), 4000, 3000) is ChainDecision.Blocked)
        val scunet = denoise.copy(name = "SCUNet", verdict = RunVerdict.WILL_NOT_LOAD)
        val decision = UpscaleMemoryGate.decide(listOf(scunet), s25Ultra, 4000, 3000) as ChainDecision.Blocked
        assertTrue(decision.reason.contains("SCUNet"))
    }

    @Test
    fun cpuModelsAreSlowerAndMarkedCpu() {
        val gpu = UpscaleMemoryGate.cost(denoise, 2000, 1500, false, s25Ultra)
        val cpu = UpscaleMemoryGate.cost(denoise.copy(verdict = RunVerdict.CPU_ONLY), 2000, 1500, false, s25Ultra)
        val noDelegate = UpscaleMemoryGate.cost(denoise, 2000, 1500, false, s25Ultra.copy(gpuDelegate = false))
        assertEquals(Backend.GPU, gpu.backend)
        assertEquals(Backend.CPU, cpu.backend)
        assertEquals(Backend.CPU, noDelegate.backend)
        assertEquals(gpu.seconds!! * 8, cpu.seconds!!, 1e-6)
        val mostly = UpscaleMemoryGate.cost(upscale2x, 2000, 1500, false, s25Ultra)
        assertEquals(Backend.GPU, mostly.backend)
    }

    @Test
    fun noTimeIsGuessedWithoutAMeasuredSpeed() {
        val unmeasured = upscale2x.copy(msPerTileGpu = null)
        val decision = UpscaleMemoryGate.decide(listOf(denoise, unmeasured), s25Ultra, 2000, 1500) as ChainDecision.Allowed
        assertNull(decision.estimatedSeconds)
        assertNull(decision.steps.last().seconds)
    }
}
