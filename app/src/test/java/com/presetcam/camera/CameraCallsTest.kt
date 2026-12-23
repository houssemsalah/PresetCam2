package com.presetcam.camera

import androidx.camera.core.CameraControl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

/** R-062: a camera request that fails in any of the ways CameraX fails one never ends the app. */
class CameraCallsTest {

    /** Stands in for CallbackToFutureAdapter.FutureGarbageCollectedException: a Throwable that is not an Exception. */
    private class CompleterCollected : Throwable("The completer object was garbage collected")

    private fun ending(block: suspend () -> Unit): Pair<CameraCallEnd, Throwable?> = runBlocking {
        var result: Pair<CameraCallEnd, Throwable?>? = null
        runCameraCall(block) { end, e -> result = end to e }
        result!!
    }

    @Test
    fun `a request the camera dropped is reported, not thrown`() {
        val dropped = CompleterCollected()
        val (end, e) = ending { throw dropped }
        assertEquals(CameraCallEnd.DROPPED, end)
        assertSame(dropped, e)
    }

    @Test
    fun `a superseded request and a failed one are told apart`() {
        assertEquals(CameraCallEnd.SUPERSEDED, ending { throw CameraControl.OperationCanceledException("newer") }.first)
        assertEquals(CameraCallEnd.FAILED, ending { throw IllegalStateException("closed") }.first)
        assertEquals(CameraCallEnd.DONE, ending { }.first)
    }

    @Test
    fun `cancellation and real errors still go up`() {
        for (thrown in listOf<Throwable>(CancellationException("stop"), OutOfMemoryError("full"))) {
            try {
                ending { throw thrown }
                fail("${thrown.javaClass.simpleName} was swallowed")
            } catch (e: Throwable) {
                assertSame(thrown, e)
            }
        }
    }
}
