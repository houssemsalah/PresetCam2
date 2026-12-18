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
    fun biggerThanSixtyFourMegapixelsIsRefusedNotFaked() {
        val d = DeviceGate.decide(sr2, s25Ultra, 8160, 6120)
        assertTrue(d is GateDecision.Blocked && d.reason.contains("64 MP"))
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
}
