package com.presetcam.domain

import com.presetcam.domain.probe.FrameMetrics
import com.presetcam.domain.probe.VendorLab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class VendorLabTest {

    private val prefix = "org.codeaurora.qcamera3.sessionParameters."

    @Test
    fun onlySafeCandidatesAreTested() {
        val keys = listOf(
            prefix + "enableMFNR", prefix + "EnableInsensorZoom", prefix + "InduceErrorCode",
            prefix + "enableSecureMode", prefix + "overrideResourceCostValidation", "android.control.aeMode",
            prefix + "McxYuvCallbackInfo", prefix + "EnableSHDR",
        )
        val tested = VendorLab.candidates(keys)
        assertEquals(listOf(prefix + "EnableInsensorZoom", prefix + "EnableSHDR", prefix + "enableMFNR"), tested)
        assertTrue(VendorLab.isNeverTouched(prefix + "InduceErrorCode"))
        assertFalse(VendorLab.isNeverTouched(prefix + "enableMFNR"))
    }

    private fun frame(noise: Double, seed: Long, size: Int = 64): ByteArray {
        val random = Random(seed)
        return ByteArray(size * size) { (128 + random.nextGaussian() * noise).toInt().coerceIn(0, 255).toByte() }
    }

    @Test
    fun noiseEstimateTracksRealNoise() {
        val flat = VendorLab.measure(ByteArray(64 * 64) { 128.toByte() }, 64, 64)
        assertEquals(0.0, flat.noiseSigma, 1e-9)
        val noisy = VendorLab.measure(frame(10.0, 1L), 64, 64)
        // Immerkær's estimator should land near the true sigma of 10.
        assertEquals(10.0, noisy.noiseSigma, 1.5)
        assertEquals(128.0, noisy.meanLuma, 1.0)
    }

    @Test
    fun clippingIsCounted() {
        val half = ByteArray(16 * 16) { i -> if (i < 128) 255.toByte() else 0 }
        val m = VendorLab.measure(half, 16, 16)
        assertEquals(50.0, m.clippedPercent, 0.01)
        assertEquals(50.0, m.crushedPercent, 0.01)
    }

    @Test
    fun verdictIgnoresChangesWithinBaselineSpread() {
        val base = listOf(FrameMetrics(120.0, 4.0, 2.0, 1.0, 10.0), FrameMetrics(121.0, 4.1, 2.1, 1.0, 10.2))
        assertEquals(listOf("No measurable change"), VendorLab.verdict(FrameMetrics(120.5, 4.05, 2.05, 1.0, 10.1), base))
        val better = VendorLab.verdict(FrameMetrics(120.5, 2.5, 2.0, 1.0, 10.1), base)
        assertTrue(better.any { it.startsWith("Lower noise") })
    }
}
