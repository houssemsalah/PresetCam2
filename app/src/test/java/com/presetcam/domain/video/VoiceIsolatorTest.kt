package com.presetcam.domain.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class VoiceIsolatorTest {
    private val rate = 48_000

    private fun rms(samples: ShortArray, from: Int, to: Int): Double {
        var sum = 0.0
        for (i in from until to) sum += samples[i].toDouble() * samples[i]
        return sqrt(sum / (to - from))
    }

    @Test
    fun `fft round trip returns the input`() {
        val random = Random(3)
        val re = FloatArray(256) { random.nextFloat() - 0.5f }
        val copy = re.copyOf()
        val im = FloatArray(256)
        Fft.transform(re, im, inverse = false)
        Fft.transform(re, im, inverse = true)
        for (i in re.indices) assertEquals(copy[i], re[i], 1e-4f)
    }

    @Test
    fun `steady background noise is lowered between words`() {
        val random = Random(5)
        val seconds = 6
        val input = ShortArray(rate * seconds) { (random.nextGaussian() * 1200).toInt().toShort() }
        val noiseOnly = rms(input, rate * 4, rate * 6)
        VoiceIsolator(1, rate).process(input, input.size)
        val after = rms(input, rate * 4, rate * 6)
        val reduction = 20 * log10(noiseOnly / after)
        assertTrue("reduced by $reduction dB", reduction > 10)
        // Never removed completely: the floor keeps a natural background.
        assertTrue("reduced by $reduction dB", reduction < -VoiceIsolator.FLOOR_DB + 3)
    }

    @Test
    fun `a voice over the noise keeps its level`() {
        val random = Random(9)
        val seconds = 6
        val voice = DoubleArray(rate * seconds) { f ->
            // Syllable-like bursts of a 220 Hz voice with harmonics, 4 per second.
            val on = (f / (rate / 8)) % 2 == 0 && f > rate * 2
            if (on) 6000 * (sin(2 * PI * 220 * f / rate) + 0.5 * sin(2 * PI * 440 * f / rate) + 0.3 * sin(2 * PI * 880 * f / rate)) else 0.0
        }
        val input = ShortArray(voice.size) { f -> (voice[f] + random.nextGaussian() * 800).toInt().coerceIn(-32768, 32767).toShort() }
        VoiceIsolator(1, rate).process(input, input.size)
        val lag = VoiceIsolator.LATENCY_FRAMES
        // Compare the voice's level in a burst late in the clip, allowing for the fixed delay.
        val start = rate * 5
        val end = start + rate / 8
        var voiceSum = 0.0
        for (f in start until end) voiceSum += voice[f] * voice[f]
        val voiceRms = sqrt(voiceSum / (end - start))
        val outRms = rms(input, start + lag, end + lag)
        val change = 20 * log10(outRms / voiceRms)
        assertTrue("voice changed by $change dB", change > -3 && change < 2)
    }

    @Test
    fun `stereo channels stay aligned and delayed by the stated latency`() {
        val input = ShortArray(rate * 2)
        // An impulse in both channels at frame 20000, after a little noise so the noise estimate is low.
        val random = Random(1)
        for (i in input.indices) input[i] = (random.nextGaussian() * 30).toInt().toShort()
        input[20_000 * 2] = 20_000
        input[20_000 * 2 + 1] = 20_000
        VoiceIsolator(2, rate).process(input, input.size)
        var peak = 0
        for (f in 0 until rate) if (kotlin.math.abs(input[f * 2].toInt()) > kotlin.math.abs(input[peak * 2].toInt())) peak = f
        assertEquals(20_000 + VoiceIsolator.LATENCY_FRAMES, peak)
        assertEquals(input[peak * 2], input[peak * 2 + 1])
    }
}
