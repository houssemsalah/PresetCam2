package com.presetcam.domain.probe

import com.presetcam.domain.Camera2Modes
import com.presetcam.domain.IsoBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import kotlin.random.Random

class NrBenchmarkTest {
    private val size = 256
    private val allNr = setOf(Camera2Modes.NR_OFF, Camera2Modes.NR_FAST, Camera2Modes.NR_HIGH_QUALITY, Camera2Modes.NR_MINIMAL)
    private val allEdge = setOf(Camera2Modes.EDGE_OFF, Camera2Modes.EDGE_FAST, Camera2Modes.EDGE_HIGH_QUALITY)

    /** Textured left half, flat right half, plus Gaussian-ish noise of [sigma] levels. */
    private fun frame(sigma: Float, seed: Int, texture: Float = 40f): ByteArray {
        val random = Random(seed)
        return ByteArray(size * size) { i ->
            val x = i % size
            val y = i / size
            val base = if (x < size / 2) 120f + texture * sin(x * 0.9f) * sin(y * 0.8f) else 120f
            val n = (random.nextFloat() + random.nextFloat() + random.nextFloat() - 1.5f) * 2f * sigma
            (base + n).toInt().coerceIn(0, 255).toByte()
        }
    }

    @Test
    fun temporalNoiseMatchesTheNoiseAdded() {
        listOf(2f, 6f).forEach { sigma ->
            // Three uniforms summed and scaled by 2: std = sigma.
            val m = NrBenchmark.measure(frame(sigma, 1), frame(sigma, 2), size, size)
            assertEquals("sigma $sigma", sigma, m.temporalNoise, sigma * 0.12f)
        }
    }

    @Test
    fun detailDoesNotRiseWithNoise() {
        val clean = NrBenchmark.measure(frame(1f, 1), frame(1f, 2), size, size)
        val noisy = NrBenchmark.measure(frame(6f, 1), frame(6f, 2), size, size)
        assertEquals(clean.detail, noisy.detail, clean.detail * 0.2f)
        val smeared = NrBenchmark.measure(frame(1f, 3, texture = 15f), frame(1f, 4, texture = 15f), size, size)
        assertTrue(smeared.detail < clean.detail * 0.6f)
    }

    @Test
    fun planHoldsBrightnessAndAddsTheAdaptivePair() {
        val steps = NrBenchmark.plan(200, 10_000_000L, 50..3200, 10_000L..250_000_000L, allNr, allEdge)
        steps.forEach { step -> assertEquals(step.label, 2e9, step.iso.toDouble() * step.exposureNs, 2e9 * 0.01) }
        IsoBand.entries.forEach { band ->
            val group = steps.filter { it.band == band }
            assertEquals(1, group.count { it.adaptivePick })
            assertTrue(group.filter { !it.adaptivePick && it.label in setOf("Off", "Minimal", "Fast", "High quality") }.all { it.edge == Camera2Modes.EDGE_OFF })
        }
        val high = steps.single { it.band == IsoBand.HIGH && it.adaptivePick }
        assertEquals(Camera2Modes.NR_HIGH_QUALITY, high.noiseReduction)
        assertFalse(steps.any { it.band == IsoBand.HIGH && it.label.startsWith("High quality +") })
        assertTrue(steps.any { it.band == IsoBand.LOW && it.label.startsWith("High quality +") })
    }

    @Test
    fun exposureIsClampedToTheSensor() {
        val steps = NrBenchmark.plan(3200, 100_000_000L, 50..1600, 10_000L..250_000_000L, allNr, allEdge)
        assertTrue(steps.all { it.exposureNs <= 250_000_000L && it.iso <= 1600 })
    }

    private fun trial(label: String, band: String, nr: Int, edge: Int, noise: Float, detail: Float, adaptive: Boolean = false) = NrTrial(
        label = label, band = band, iso = 100, exposureNs = 10_000_000L, noiseReductionMode = nr, edgeMode = edge, adaptivePick = adaptive,
        measurement = NrMeasurement(noise, detail, noise, 120f),
    )

    @Test
    fun findingsNameTheBetterChoice() {
        val trials = listOf(
            trial("Off", "LOW", Camera2Modes.NR_OFF, Camera2Modes.EDGE_OFF, 3f, 10f),
            trial("High quality", "LOW", Camera2Modes.NR_HIGH_QUALITY, Camera2Modes.EDGE_OFF, 1.5f, 7f),
            trial("Adaptive (Minimal + full sharpening)", "LOW", Camera2Modes.NR_MINIMAL, Camera2Modes.EDGE_HIGH_QUALITY, 2.5f, 12f, adaptive = true),
            trial("High quality + full sharpening", "LOW", Camera2Modes.NR_HIGH_QUALITY, Camera2Modes.EDGE_HIGH_QUALITY, 1.6f, 12.2f),
        )
        val findings = NrBenchmark.findings(trials)
        assertTrue(findings.joinToString("\n"), findings.any { it.contains("High quality is better than Adaptive") })
        assertTrue(findings.joinToString("\n"), findings.any { it.contains("visible smearing") })
    }

    @Test
    fun brightnessDriftIsFlagged() {
        val trials = listOf(
            trial("Off", "LOW", Camera2Modes.NR_OFF, Camera2Modes.EDGE_OFF, 3f, 10f),
            trial("Fast", "LOW", Camera2Modes.NR_FAST, Camera2Modes.EDGE_OFF, 2f, 9f).let { it.copy(measurement = it.measurement!!.copy(meanLevel = 140f)) },
        )
        assertTrue(NrBenchmark.findings(trials).any { it.startsWith("Brightness changed") })
    }
}
