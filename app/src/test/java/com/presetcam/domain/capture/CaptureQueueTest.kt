package com.presetcam.domain.capture

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureQueueTest {
    @Test
    fun shutterIsFreeOnceFramesAreCapturedWhileThePhotoFinishes() = runTest {
        val background = TestScope(testScheduler)
        val queue = CaptureQueue(background)
        val finish = CompletableDeferred<Unit>()
        var saved: String? = null
        val free = queue.submit({ captured ->
            captured()
            finish.await()
            "photo"
        }) { saved = it }
        assertTrue(free)
        assertEquals(1, queue.pending.value)
        assertEquals(null, saved)
        finish.complete(Unit)
        background.runCurrent()
        assertEquals("photo", saved)
        assertEquals(0, queue.pending.value)
    }

    @Test
    fun failureBeforeCaptureReportsNotCaptured() = runTest {
        val background = TestScope(testScheduler)
        val queue = CaptureQueue(background)
        val free = queue.submit({ _ -> "failed" })
        assertFalse(free)
        background.runCurrent()
        assertEquals(0, queue.pending.value)
    }

    @Test
    fun aFullQueueHoldsTheNextPressUntilAPhotoIsDone() = runTest {
        val background = TestScope(testScheduler)
        val queue = CaptureQueue(background, maxPending = 2)
        val gates = List(3) { CompletableDeferred<Unit>() }
        repeat(2) { n -> assertTrue(queue.submit({ c -> c(); gates[n].await() })) }
        val third = async { queue.submit({ c -> c(); gates[2].await() }) }
        runCurrent()
        assertFalse(third.isCompleted)
        gates[0].complete(Unit)
        background.runCurrent()
        runCurrent()
        assertTrue(third.await())
        gates[1].complete(Unit)
        gates[2].complete(Unit)
        background.runCurrent()
        assertEquals(0, queue.pending.value)
    }

    @Test
    fun cancellingTheCallerStillFinishesThePhoto() = runTest {
        val background = TestScope(testScheduler)
        val queue = CaptureQueue(background)
        val gate = CompletableDeferred<Unit>()
        var saved = false
        val caller = launch { queue.submit({ _ -> gate.await() }) { saved = true } }
        runCurrent()
        caller.cancel()
        gate.complete(Unit)
        background.runCurrent()
        assertTrue(saved)
        assertEquals(0, queue.pending.value)
    }

    @Test
    fun aPhotoStillFinishesWhenTheScreenThatTookItIsGone() = runTest {
        // The queue lives in the app; the camera screen's own scope ends when Back is pressed.
        val app = TestScope(testScheduler)
        val queue = CaptureQueue(app)
        val screen = TestScope(testScheduler)
        val merge = CompletableDeferred<Unit>()
        var saved: String? = null
        screen.launch {
            queue.submit({ captured ->
                captured()
                merge.await()
                "night photo"
            }) { saved = it }
        }
        runCurrent()
        assertEquals(1, queue.pending.value)
        screen.cancel()
        merge.complete(Unit)
        runCurrent()
        assertEquals("night photo", saved)
        assertEquals(0, queue.pending.value)
    }
}
