package com.presetcam.domain.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureTest {

    private fun p(x: Float, y: Float, l: Float = 0.9f) = BodyPoint(x, y, l)
    private val noHand = HandPose(null, null, null, null, null)

    /** Person facing the camera, shoulders 200 px apart at y = 500, head at y = 300. */
    private fun body(right: HandPose = noHand, shoulders: Boolean = true) = UpperBody(
        nose = p(500f, 300f),
        leftEye = p(520f, 280f),
        rightEye = p(480f, 280f),
        leftShoulder = if (shoulders) p(600f, 500f) else null,
        rightShoulder = if (shoulders) p(400f, 500f) else null,
        left = noHand,
        right = right,
    )

    private val palmUp = HandPose(wrist = p(300f, 380f), index = p(320f, 300f), pinky = p(270f, 310f), thumb = p(340f, 350f), elbow = p(320f, 520f))

    @Test fun raisedOpenPalmCounts() = assertTrue(PalmGesture.isRaised(body(palmUp)))

    @Test fun palmWithoutShouldersInFrameCounts() = assertTrue(PalmGesture.isRaised(body(palmUp.copy(elbow = null), shoulders = false)))

    @Test fun handAtChestDoesNotCount() {
        val low = HandPose(wrist = p(450f, 620f), index = p(470f, 540f), pinky = p(420f, 550f), thumb = null, elbow = p(470f, 760f))
        assertFalse(PalmGesture.isRaised(body(low)))
    }

    @Test fun waveSidewaysOrFistDoesNotCount() {
        val fist = palmUp.copy(index = p(305f, 350f), pinky = p(298f, 352f))
        assertFalse(PalmGesture.isRaised(body(fist)))
        val pointingDown = palmUp.copy(index = p(320f, 430f), pinky = p(270f, 440f))
        assertFalse(PalmGesture.isRaised(body(pointingDown)))
    }

    @Test fun unsureLandmarksDoNotCount() = assertFalse(PalmGesture.isRaised(body(palmUp.copy(index = p(320f, 300f, 0.2f)))))

    @Test fun holdFiresOnceThenNeedsRelease() {
        val t = HoldTrigger(holdMs = 600, gapMs = 350, cooldownMs = 3000)
        var fired = 0
        for (ms in 0L..1000L step 100) if (t.update(true, ms)) fired++
        assertEquals(1, fired)
        // Still held long after the cooldown: no second shot until the hand drops.
        for (ms in 1100L..5000L step 100) if (t.update(true, ms)) fired++
        assertEquals(1, fired)
        for (ms in 5100L..5600L step 100) t.update(false, ms)
        for (ms in 5700L..6400L step 100) if (t.update(true, ms)) fired++
        assertEquals(2, fired)
    }

    @Test fun shortFlickerDoesNotBreakTheHold() {
        val t = HoldTrigger(holdMs = 600, gapMs = 350)
        assertFalse(t.update(true, 0))
        assertFalse(t.update(false, 200))
        assertFalse(t.update(true, 400))
        assertTrue(t.update(true, 650))
    }

    @Test fun voiceWordsMatchWholeWordsOnly() {
        assertEquals(VoiceCommand.TAKE_PHOTO, VoiceCommands.match("OK, say Cheese!", videoMode = false, recording = false))
        assertEquals(VoiceCommand.TAKE_PHOTO, VoiceCommands.match("Ouistiti", videoMode = false, recording = false))
        assertNull(VoiceCommands.match("I want a cheeseburger", videoMode = false, recording = false))
        assertNull(VoiceCommands.match("the photographer is late", videoMode = false, recording = false))
        assertEquals(VoiceCommand.START_VIDEO, VoiceCommands.match("start recording", videoMode = true, recording = false))
        assertEquals(VoiceCommand.STOP_VIDEO, VoiceCommands.match("stop", videoMode = true, recording = true))
        assertNull(VoiceCommands.match("cheese", videoMode = true, recording = true))
        assertEquals(VoiceCommand.STOP_VIDEO, VoiceCommands.match("Arrête", videoMode = true, recording = true))
    }
}
