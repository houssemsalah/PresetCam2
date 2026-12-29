package com.presetcam.domain

import com.presetcam.domain.FocusReadiness.Companion.AF_MODE_AUTO
import com.presetcam.domain.FocusReadiness.Companion.AF_MODE_CONTINUOUS_PICTURE
import com.presetcam.domain.FocusReadiness.Companion.AF_MODE_OFF
import com.presetcam.domain.FocusReadiness.Companion.AF_STATE_ACTIVE_SCAN
import com.presetcam.domain.FocusReadiness.Companion.AF_STATE_FOCUSED_LOCKED
import com.presetcam.domain.FocusReadiness.Companion.AF_STATE_INACTIVE
import com.presetcam.domain.FocusReadiness.Companion.AF_STATE_PASSIVE_FOCUSED
import com.presetcam.domain.FocusReadiness.Companion.AF_STATE_PASSIVE_SCAN
import com.presetcam.domain.FocusReadiness.Companion.AF_STATE_PASSIVE_UNFOCUSED
import com.presetcam.domain.FocusReadiness.Companion.INACTIVE_SETTLED_FRAMES
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * IQ6: the 1.23.24 Architecture 0.6x photo (PRE-SHOT-11) was fired 564 ms after the ultra-wide's
 * first frame with nothing waiting for focus and came out defocused. Before this gate the shutter
 * had no notion of "the lens is still scanning" at all, so each sequence here fired at once.
 */
class FocusReadinessTest {

    private fun FocusReadiness.frames(count: Int, state: Int, moving: Boolean, mode: Int = AF_MODE_CONTINUOUS_PICTURE, lens: String? = "2") =
        repeat(count) { onFrame(mode, state, moving, lens) }

    @Test
    fun `nothing is known before the first frame of a new session`() {
        val gate = FocusReadiness()
        assertFalse(gate.isReady())
        gate.frames(1, AF_STATE_PASSIVE_FOCUSED, moving = false)
        assertTrue(gate.isReady())
        gate.reset()
        assertFalse(gate.isReady())
    }

    @Test
    fun `PRE-SHOT-11 ultra-wide just started, the scan holds the shutter until the lens settles`() {
        val gate = FocusReadiness()
        // First frames: continuous AF not started yet, then the scan with the lens moving (about 0.5 s).
        gate.frames(3, AF_STATE_INACTIVE, moving = false)
        assertFalse(gate.isReady())
        gate.frames(15, AF_STATE_PASSIVE_SCAN, moving = true)
        assertFalse("mid-scan is never ready", gate.isReady())
        // The HAL can report the scan over a frame before the lens stops.
        gate.frames(1, AF_STATE_PASSIVE_FOCUSED, moving = true)
        assertFalse(gate.isReady())
        gate.frames(1, AF_STATE_PASSIVE_FOCUSED, moving = false)
        assertTrue(gate.isReady())
    }

    @Test
    fun `a scan that ends unfocused still releases the shutter, it can't do better by waiting`() {
        val gate = FocusReadiness()
        gate.frames(10, AF_STATE_PASSIVE_SCAN, moving = true)
        gate.frames(1, AF_STATE_PASSIVE_UNFOCUSED, moving = false)
        assertTrue(gate.isReady())
    }

    @Test
    fun `a camera that never starts a scan does not hold the shutter forever`() {
        val gate = FocusReadiness()
        // PRE-SHOT-11 fired 564 ms (17 frames at 30 fps) after the first frame: still INACTIVE then is not settled.
        gate.frames(17, AF_STATE_INACTIVE, moving = false)
        assertFalse(gate.isReady())
        gate.reset()
        gate.frames(INACTIVE_SETTLED_FRAMES - 1, AF_STATE_INACTIVE, moving = false)
        assertFalse(gate.isReady())
        gate.frames(1, AF_STATE_INACTIVE, moving = false)
        assertTrue(gate.isReady())
    }

    @Test
    fun `switching lens or AF mode starts over, a settled lens is not inherited`() {
        val gate = FocusReadiness()
        gate.frames(2, AF_STATE_PASSIVE_FOCUSED, moving = false, lens = "5")
        assertTrue(gate.isReady())
        // The 1x lens reported focused; the ultra-wide that takes over has not scanned yet.
        gate.frames(1, AF_STATE_INACTIVE, moving = false, lens = "2")
        assertFalse(gate.isReady())
        gate.frames(1, AF_STATE_PASSIVE_FOCUSED, moving = false, lens = "2")
        assertTrue(gate.isReady())
        // Options re-applied with another AF mode: the AUTO scan below runs before the photo.
        gate.frames(1, AF_STATE_ACTIVE_SCAN, moving = true, mode = AF_MODE_AUTO)
        assertFalse(gate.isReady())
        gate.frames(1, AF_STATE_FOCUSED_LOCKED, moving = false, mode = AF_MODE_AUTO)
        assertTrue(gate.isReady())
    }

    @Test
    fun `manual focus is ready once the lens has reached its distance, no AF report means no wait`() {
        val gate = FocusReadiness()
        gate.frames(1, AF_STATE_INACTIVE, moving = true, mode = AF_MODE_OFF)
        assertFalse(gate.isReady())
        gate.frames(1, AF_STATE_INACTIVE, moving = false, mode = AF_MODE_OFF)
        assertTrue(gate.isReady())

        val bare = FocusReadiness()
        bare.onFrame(afMode = null, afState = null, lensMoving = false)
        assertTrue(bare.isReady())
    }
}
