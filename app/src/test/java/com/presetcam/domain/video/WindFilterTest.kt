package com.presetcam.domain.video

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class WindFilterTest {
    private val rate = 48_000

    private fun rms(samples: ShortArray, channel: Int, from: Int): Double {
        var sum = 0.0
        var n = 0
        var i = from * 2 + channel
        while (i < samples.size) {
            sum += samples[i].toDouble() * samples[i]
            n++
            i += 2
        }
        return sqrt(sum / n)
    }

    private fun db(ratio: Double) = 20 * log10(ratio)

    /**
     * Noise low-passed twice (falling 12 dB per octave above about 80 Hz), independent per mic:
     * what wind buffeting does to two microphones.
     */
    private fun wind(seconds: Int, seed: Long): ShortArray {
        val random = Random(seed)
        val out = ShortArray(rate * seconds * 2)
        val first = DoubleArray(2)
        val second = DoubleArray(2)
        for (f in 0 until rate * seconds) for (c in 0..1) {
            first[c] += 0.01 * (random.nextGaussian() - first[c])
            second[c] += 0.01 * (first[c] - second[c])
            out[f * 2 + c] = (second[c] * 400_000).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    private fun tone(seconds: Int, hz: Double, amplitude: Double): ShortArray {
        val out = ShortArray(rate * seconds * 2)
        for (f in 0 until rate * seconds) {
            val v = (amplitude * sin(2 * PI * hz * f / rate)).toInt().toShort()
            out[f * 2] = v
            out[f * 2 + 1] = v
        }
        return out
    }

    @Test
    fun `stereo wind is turned down strongly`() {
        val input = wind(3, 1)
        val before = rms(input, 0, rate)
        val filter = WindFilter(2, rate)
        filter.process(input, input.size)
        val after = rms(input, 0, rate)
        assertTrue("wind amount ${filter.windAmount}", filter.windAmount > 0.7f)
        assertTrue("reduced by ${db(before / after)} dB", db(before / after) > 8)
    }

    @Test
    fun `a voice-band tone passes untouched`() {
        val input = tone(2, 1000.0, 8000.0)
        val before = rms(input, 0, rate / 2)
        WindFilter(2, rate).process(input, input.size)
        val after = rms(input, 0, rate / 2)
        assertTrue(kotlin.math.abs(db(after / before)) < 0.3)
    }

    @Test
    fun `a low sound both mics hear the same is not mistaken for wind`() {
        val input = tone(2, 90.0, 9000.0)
        val before = rms(input, 0, rate / 2)
        val filter = WindFilter(2, rate)
        filter.process(input, input.size)
        val after = rms(input, 0, rate / 2)
        assertTrue("wind ${filter.windAmount}", filter.windAmount < 0.1f)
        assertTrue("changed by ${db(after / before)} dB", kotlin.math.abs(db(after / before)) < 1.0)
    }

    @Test
    fun `speech heard through wind keeps its level`() {
        val w = wind(3, 2)
        val t = tone(3, 700.0, 5000.0)
        val mixed = ShortArray(w.size) { i -> (w[i] + t[i]).coerceIn(-32768, 32767).toShort() }
        WindFilter(2, rate).process(mixed, mixed.size)
        // What's left after the filter is mostly the 700 Hz voice band.
        val cleanTone = tone(3, 700.0, 5000.0)
        val residual = ShortArray(mixed.size) { i -> (mixed[i] - cleanTone[i]).coerceIn(-32768, 32767).toShort() }
        assertTrue(rms(residual, 0, rate) < rms(w, 0, rate) / 2.5)
    }
}
