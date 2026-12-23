package com.presetcam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceGateTest {
    private val sr2 = AcceptedModel(
        ModelSpec(
            "sr2x", ModelTask.SUPER_RESOLUTION_2X, "SR", "1", "https://github.com/o/r/m.tflite", "a".repeat(64),
            35_000_000, "BSD-3-Clause", "https://github.com/xinntao/Real-ESRGAN", 256, 16, 8192, msPerTileGpu = 120,
        ),
        CommercialLicence.BSD_3_CLAUSE,
    )
    private val sr4 = AcceptedModel(
        ModelSpec(
            "sr4x", ModelTask.SUPER_RESOLUTION_4X, "SR4", "1", "https://github.com/o/r/m4.tflite", "b".repeat(64),
            35_000_000, "BSD-3-Clause", "https://github.com/xinntao/Real-ESRGAN", 128, 16, 8192, msPerTileGpu = 120,
        ),
        CommercialLicence.BSD_3_CLAUSE,
    )
    private val s25Ultra = DeviceProfile(totalRamMb = 11_500, availableRamMb = 5_000, lowRamDevice = false, gpuDelegate = true, supported64Bit = true)

    @Test
    fun aTwelveMegapixelPhotoUpscalesOnTheS25Ultra() {
        val d = DeviceGate.decide(sr2, s25Ultra, 4000, 3000)
        assertTrue(d is GateDecision.Allowed)
        d as GateDecision.Allowed
        assertEquals(8000, d.outputWidth)
        assertEquals(Backend.GPU, d.backend)
        assertTrue(d.estimatedSeconds!! in 20..60)
    }

    @Test
    fun thereIsNoSixtyFourMegapixelCapAnyMore() {
        // A 48 MP photo at 2x and a 12 MP photo at 4x both make 192 MP: allowed when memory allows.
        val two = DeviceGate.decide(sr2, s25Ultra, 8160, 6120)
        assertTrue(two is GateDecision.Allowed)
        assertEquals(16320, (two as GateDecision.Allowed).outputWidth)
        val four = DeviceGate.decide(sr4, s25Ultra, 4000, 3000)
        assertTrue(four is GateDecision.Allowed)
        assertEquals(16000, (four as GateDecision.Allowed).outputWidth)
    }

    @Test
    fun onlyTheFormatsOwnLimitsRefuseAnUpscale() {
        // 50 MP at 4x is 799 MP: more than Android holds as one photo. The reason says so and offers 2x.
        val big = DeviceGate.decide(sr4, s25Ultra.copy(availableRamMb = 64_000), 8160, 6120)
        assertTrue(big is GateDecision.Blocked && big.reason.contains("Android") && big.reason.contains("2x"))
        // A panorama 4x wider than a JPEG can be.
        val wide = DeviceGate.decide(sr4, s25Ultra.copy(availableRamMb = 64_000), 20_000, 1_000)
        assertTrue(wide is GateDecision.Blocked && wide.reason.contains("65,535"))
    }

    @Test
    fun aSaveWritesAnUpscaleLargerThanAndroidCanHoldStraightToTheFile() {
        val big = DeviceGate.decide(sr4, s25Ultra, 8160, 6120, streamToFile = true)
        assertTrue(big is GateDecision.Allowed && big.streamed && big.outputWidth == 32640)
        // Only a band of rows is in memory, far less than the 3 GB the whole result would take.
        assertTrue((big as GateDecision.Allowed).peakMb < 2500)
        // A JPEG's 65,535-pixel side limit still holds.
        val wide = DeviceGate.decide(sr4, s25Ultra, 20_000, 1_000, streamToFile = true)
        assertTrue(wide is GateDecision.Blocked)
        // Small results stay in memory as before.
        assertTrue(!(DeviceGate.decide(sr2, s25Ultra, 4000, 3000, streamToFile = true) as GateDecision.Allowed).streamed)
    }

    @Test
    fun aBigUpscaleNeedsTheMemoryOfTheWholeSave() {
        val busy = DeviceGate.decide(sr2, s25Ultra.copy(availableRamMb = 1_500), 8160, 6120)
        assertTrue(busy is GateDecision.Blocked && busy.reason.contains("memory"))
    }

    @Test
    fun smallOrBusyPhonesAreRefusedWithAReason() {
        assertTrue(DeviceGate.decide(sr2, s25Ultra.copy(totalRamMb = 4_000), 4000, 3000) is GateDecision.Blocked)
        assertTrue(DeviceGate.decide(sr2, s25Ultra.copy(totalRamMb = 7_000), 4000, 3000) is GateDecision.Blocked)
        assertTrue(DeviceGate.decide(sr2, s25Ultra.copy(availableRamMb = 700), 4000, 3000) is GateDecision.Blocked)
        assertTrue(DeviceGate.decide(sr2, s25Ultra.copy(supported64Bit = false), 4000, 3000) is GateDecision.Blocked)
    }

    @Test
    fun withoutTheGpuDelegateItFallsBackToTheCpuAndTakesLonger() {
        val gpu = DeviceGate.decide(sr2, s25Ultra, 2000, 1500) as GateDecision.Allowed
        val cpu = DeviceGate.decide(sr2, s25Ultra.copy(gpuDelegate = false), 2000, 1500) as GateDecision.Allowed
        assertEquals(Backend.CPU, cpu.backend)
        assertTrue(cpu.estimatedSeconds!! > gpu.estimatedSeconds!! * 4)
    }

    @Test
    fun theEstimateCountsTheOverlappingTilesTheEditorRuns() {
        // AI denoise: 256 px tiles, 32 px padding, 32 px cross-fade: 25 x 19 windows on 12 MP (AiToolCostTest measured 475).
        val denoise = AcceptedModel(
            ModelSpec(
                "nafnet", ModelTask.DENOISE, "NAFNet", "1", "https://github.com/o/r/d.tflite", "c".repeat(64),
                62_000_000, "MIT", "https://github.com/megvii-research/NAFNet", 256, 32, 6144, msPerTileGpu = 110,
            ),
            CommercialLicence.MIT,
        )
        assertEquals(475, DeviceGate.tileCount(denoise, 4000, 3000))
    }
}
