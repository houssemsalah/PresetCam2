package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** The shared viewfinder copy (supervisor L10): readers never see an item rewritten or released under them. */
class FrameSlotsTest {
    private class Item(val id: Int) {
        var value: Int = 0
        var released: Boolean = false
    }

    private var next = 0
    private val released = ArrayList<Item>()
    private fun slots(capacity: Int = FrameSlots.DEFAULT_CAPACITY) = FrameSlots<Item>(capacity) { it.released = true; released += it }
    private fun make() = Item(next++)

    @Test
    fun readersGetTheNewestCopyWhileItIsFresh() {
        val s = slots()
        assertNull("nothing before the first copy", s.read(0, 100) { it })
        val a = s.claim(1L, ::make)!!.also { it.value = 7 }
        s.publish(a, at = 1_000)
        assertEquals(7, s.read(1_050, 100) { it.value })
        assertNull("a copy older than the limit is not handed out", s.read(1_101, 100) { it })
        assertNull("a copy from the future (clock confusion) is not handed out", s.read(999, 100) { it })
    }

    @Test
    fun itemsAreReusedNotMadeEveryFrame() {
        val s = slots()
        repeat(300) { frame ->
            val item = checkNotNull(s.claim(1L, ::make))
            s.publish(item, at = frame.toLong())
            s.read(frame.toLong(), 50) { }
        }
        assertTrue("made ${s.made} items for 300 copies", s.made <= 2)
        assertTrue(released.isEmpty())
    }

    @Test
    fun anItemHeldByAReaderIsNeverRewrittenOrReleased() {
        val s = slots()
        val first = s.claim(1L, ::make)!!.also { it.value = 1 }
        s.publish(first, 0)
        s.read(0, 1_000) { held ->
            // While it is held, the producer keeps writing new copies.
            repeat(10) { i ->
                val item = checkNotNull(s.claim(1L, ::make)) { "no free item while one is held" }
                assertNotSame("the held item was handed out for writing", held, item)
                item.value = 100 + i
                s.publish(item, i.toLong())
            }
            assertEquals("the held item changed under its reader", 1, held.value)
            assertTrue(!held.released)
        }
        assertTrue("at most capacity items", s.made <= FrameSlots.DEFAULT_CAPACITY)
    }

    @Test
    fun whenEveryItemIsBusyTheCopyIsSkipped() {
        val s = slots(capacity = 2)
        val a = s.claim(1L, ::make)!!
        s.publish(a, 0)
        s.read(0, 10) {
            val b = s.claim(1L, ::make)!!
            assertNull("no third item beyond the capacity", s.claim(1L, ::make))
            s.abandon(b)
            assertSame("an abandoned item is free again", b, s.claim(1L, ::make))
        }
    }

    @Test
    fun anOlderSizeIsLetGoOnceNobodyHoldsIt() {
        val s = slots()
        val small = s.claim(1L, ::make)!!
        s.publish(small, 0)
        s.read(0, 100) { held ->
            val big = s.claim(2L, ::make)!!
            s.publish(big, 1)
            assertTrue("released while a reader held it", !held.released)
        }
        assertTrue("the old size was not let go", small.released)
        assertEquals(1, s.alive)
    }

    @Test
    fun clearDropsTheCopyAndFreesEverything() {
        val s = slots()
        val a = s.claim(1L, ::make)!!
        s.publish(a, 0)
        s.clear()
        assertNull(s.read(0, 100) { it })
        assertTrue(a.released)
        assertEquals(0, s.alive)
        assertNull(s.newestAt())
    }

    @Test
    fun manyReadersAndOneWriterAtOnce() {
        val s = slots()
        val pool = Executors.newFixedThreadPool(4)
        val stop = CountDownLatch(1)
        val torn = AtomicInteger()
        val reads = AtomicInteger()
        repeat(3) {
            pool.execute {
                while (stop.count > 0) {
                    s.read(System.nanoTime(), Long.MAX_VALUE / 2) { item ->
                        val v = item.value
                        if (item.released) torn.incrementAndGet()
                        Thread.yield()
                        if (item.value != v || item.released) torn.incrementAndGet()
                        reads.incrementAndGet()
                    }
                }
            }
        }
        pool.execute {
            var n = 0
            while (n < 20_000) {
                val item = s.claim(if (n % 5_000 == 0) n.toLong() else (n / 5_000).toLong() * 5_000) { make() } ?: continue
                item.value = n
                s.publish(item, System.nanoTime())
                n += 1
            }
            stop.countDown()
        }
        assertTrue(stop.await(30, TimeUnit.SECONDS))
        pool.shutdown()
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))
        assertEquals("an item changed or was released while read", 0, torn.get())
        assertTrue(reads.get() > 0)
        assertNotNull(s.newestAt())
    }
}
