package com.presetcam.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Viewfinder copies (supervisor L10): one in flight, its result shared, never a queue. */
class CoalescerTest {

    @Test
    fun callersDuringAJobShareItsResult() = runBlocking {
        val c = Coalescer<String>(this)
        val gate = CompletableDeferred<Unit>()
        var inFlight = 0
        var most = 0
        val callers = (1..8).map {
            async {
                c.get(100) { size ->
                    inFlight += 1
                    most = maxOf(most, inFlight)
                    gate.await()
                    inFlight -= 1
                    "copy@$size"
                }
            }
        }
        repeat(3) { yield() }
        gate.complete(Unit)
        val results = callers.awaitAll()
        assertEquals("one job for eight callers", 1, c.started)
        assertEquals(1, most)
        assertTrue(results.all { it == "copy@100" })
    }

    @Test
    fun aCallerAfterTheJobEndedStartsANewOne() = runBlocking {
        val c = Coalescer<Int>(this)
        assertEquals(1, c.get(10) { 1 })
        assertEquals(2, c.get(10) { 2 })
        assertEquals(2, c.started)
    }

    @Test
    fun aBiggerAskWaitsForTheSmallJobThenStartsOneThatFits() = runBlocking {
        val c = Coalescer<Int>(this)
        val gate = CompletableDeferred<Unit>()
        var inFlight = 0
        var most = 0
        val job: suspend (Int) -> Int = { size ->
            inFlight += 1
            most = maxOf(most, inFlight)
            if (size == 72) gate.await()
            inFlight -= 1
            size
        }
        val small = async { c.get(72, job) }
        repeat(2) { yield() }
        val big = async { c.get(360, job) }
        val alsoSmall = async { c.get(72, job) }
        repeat(3) { yield() }
        gate.complete(Unit)
        assertEquals(72, small.await())
        assertEquals("a small ask shares the running small job", 72, alsoSmall.await())
        assertEquals("the big ask is never answered with a smaller copy", 360, big.await())
        assertEquals("never two at once", 1, most)
        assertEquals(2, c.started)
    }

    @Test
    fun aCancelledCallerDoesNotCancelTheSharedJob() = runBlocking {
        val c = Coalescer<Int>(this)
        val gate = CompletableDeferred<Unit>()
        val first = async { c.get(10) { gate.await(); 5 } }
        repeat(2) { yield() }
        val second = async { c.get(10) { error("must not start") } }
        repeat(2) { yield() }
        first.cancel()
        gate.complete(Unit)
        assertEquals(5, second.await())
    }
}
