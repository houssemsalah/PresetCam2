package com.presetcam.domain.video

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class FrameLinesTest {
    @Test
    fun `scope frame on an upright landscape viewfinder leaves bars top and bottom`() {
        val r = FrameLines.SCOPE.rect(1920f, 1080f, sideways = false)
        val h = 1920f / 2.39f
        assertArrayEquals(floatArrayOf(0f, (1080f - h) / 2f, 1920f, (1080f + h) / 2f), r, 0.01f)
    }

    @Test
    fun `scope frame with the phone on its side is a tall strip on the portrait screen`() {
        // Portrait screen 1080 x 1920, phone held sideways: scene is 1920 wide x 1080 high.
        val r = FrameLines.SCOPE.rect(1080f, 1920f, sideways = true)
        val sceneH = 1920f / 2.39f // along the screen's width
        assertArrayEquals(floatArrayOf((1080f - sceneH) / 2f, 0f, (1080f + sceneH) / 2f, 1920f), r, 0.01f)
    }

    @Test
    fun `square frame is centred`() {
        val r = FrameLines.SQUARE.rect(1080f, 1920f, sideways = false)
        assertArrayEquals(floatArrayOf(0f, 420f, 1080f, 1500f), r, 0.01f)
    }

    @Test
    fun `off covers the whole viewfinder`() {
        assertArrayEquals(floatArrayOf(0f, 0f, 100f, 50f), FrameLines.OFF.rect(100f, 50f, sideways = false), 0f)
    }
}
