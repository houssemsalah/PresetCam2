package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TeleShutterTest {
    @Test
    fun `main and 3x lenses keep auto exposure's own shutter`() {
        assertEquals(0L, TeleShutter.slowestAutoNanos(24f, 0L))
        assertEquals(0L, TeleShutter.slowestAutoNanos(67f, 0L))
        assertEquals(8_000_000L, TeleShutter.slowestAutoNanos(24f, 8_000_000L))
    }

    @Test
    fun `10x is held near 1 over 115 s, 5x near 1 over 58 s`() {
        assertEquals(8_695_652L, TeleShutter.slowestAutoNanos(230f, 0L))
        assertEquals(17_391_304L, TeleShutter.slowestAutoNanos(115f, 0L))
    }

    @Test
    fun `the stricter of the user's limit and the lens rule wins`() {
        assertEquals(4_000_000L, TeleShutter.slowestAutoNanos(230f, 4_000_000L))
        assertEquals(8_695_652L, TeleShutter.slowestAutoNanos(230f, 33_000_000L))
    }

    @Test
    fun `very long zoom stops at 1 over 250 s, and a tripod keeps no limit`() {
        assertEquals(TeleShutter.FASTEST_NANOS, TeleShutter.slowestAutoNanos(2300f, 0L))
        assertEquals(0L, TeleShutter.slowestAutoNanos(230f, 0L, onTripod = true))
    }
}
