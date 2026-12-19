package com.presetcam.domain.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class AudioLevelsTest {
    private fun sine(freq: Double, amplitude: Double, rate: Int, seconds: Double, channels: Int = 1): ShortArray {
        val frames = (rate * seconds).toInt()
        return ShortArray(frames * channels) { i ->
            val f = i / channels
            (amplitude * 32767 * sin(2 * PI * freq * f / rate)).toInt().toShort()
        }
    }

    private fun rms(s: ShortArray, from: Int = 0): Double {
        var sum = 0.0
        for (i in from until s.size) sum += (s[i] / 32768.0) * (s[i] / 32768.0)
        return sqrt(sum / (s.size - from))
    }

    @Test
    fun `meter reads a half-scale sine at about -6 dB peak and -9 dB rms`() {
        val meter = AudioMeter(1, 48000)
        val s = sine(1000.0, 0.5, 48000, 0.1)
        meter.feed(s, s.size)
        val level = meter.snapshot(0L)
        assertEquals(-6.0f, level.peakDb[0], 0.2f)
        assertEquals(-9.0f, level.rmsDb[0], 0.3f)
        assertFalse(level.clipped)
    }

    @Test
    fun `meter latches clipping and holds the peak`() {
        val meter = AudioMeter(2, 48000)
        val loud = ShortArray(8) { Short.MAX_VALUE }
        meter.feed(loud, loud.size)
        val first = meter.snapshot(0L)
        assertTrue(first.clipped)
        assertEquals(0f, first.peakDb[0], 0.01f)
        val quiet = ShortArray(8) { 100 }
        meter.feed(quiet, quiet.size)
        val second = meter.snapshot(500_000_000L)
        assertFalse(second.clipped)
        assertEquals(0f, second.holdDb[1], 0.01f) // still held at 0.5 s
        meter.feed(quiet, quiet.size)
        val third = meter.snapshot(3_000_000_000L)
        assertTrue(third.holdDb[1] < -20f) // fell after the hold time
    }

    @Test
    fun `gain raises the level by the set decibels`() {
        val s = sine(1000.0, 0.05, 48000, 0.2)
        val before = rms(s)
        AudioProcessor(1, 48000, gainDb = 12f, lowCut = false, limiter = false).process(s, s.size)
        assertEquals(12.0, 20 * Math.log10(rms(s) / before), 0.2)
    }

    @Test
    fun `limiter never exceeds full scale and leaves quiet audio alone`() {
        assertEquals(0.5f, AudioMath.softLimit(0.5f), 0f)
        for (x in listOf(0.9f, 2f, 10f, -10f)) assertTrue(abs(AudioMath.softLimit(x)) <= AudioMath.CEILING)
        val s = sine(1000.0, 0.9, 48000, 0.05)
        AudioProcessor(1, 48000, gainDb = 20f, lowCut = false, limiter = true).process(s, s.size)
        assertTrue(s.all { it < Short.MAX_VALUE && it > Short.MIN_VALUE })
    }

    @Test
    fun `low cut removes rumble and keeps voice`() {
        val rumble = sine(30.0, 0.5, 48000, 1.0)
        val voice = sine(1000.0, 0.5, 48000, 1.0)
        val r0 = rms(rumble)
        val v0 = rms(voice)
        AudioProcessor(1, 48000, 0f, lowCut = true, limiter = false).process(rumble, rumble.size)
        AudioProcessor(1, 48000, 0f, lowCut = true, limiter = false).process(voice, voice.size)
        val settle = 4800
        assertTrue("rumble cut by at least 12 dB", 20 * Math.log10(rms(rumble, settle) / r0) < -12)
        assertEquals(0.0, 20 * Math.log10(rms(voice, settle) / v0), 0.5)
    }

    @Test
    fun `db conversions round trip`() {
        assertEquals(6f, AudioMath.gainToDb(AudioMath.dbToGain(6f)), 0.001f)
        assertEquals(AudioLevel.SILENCE_DB, AudioMath.gainToDb(0f), 0f)
    }
}
