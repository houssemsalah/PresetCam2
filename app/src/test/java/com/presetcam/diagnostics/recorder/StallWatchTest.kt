package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StallWatchTest {
    private var now = 1_000L
    private val stalls = mutableListOf<StallWatch.PreviewStall>()
    private val gaps = mutableListOf<Long>()
    private val slow = mutableListOf<StallWatch.SlowCapture>()
    private val frame = StackTraceElement("com.presetcam.camera.CameraEngine", "bind", "CameraEngine.kt", 812)
    private val sink = object : StallSink {
        override fun previewStall(s: StallWatch.PreviewStall) { stalls += s }
        override fun previewGapCounted(ms: Long) { gaps += ms }
        override fun slowCapture(c: StallWatch.SlowCapture) { slow += c }
    }
    private val watch = StallWatch({ now }, sink, { listOf(frame) }, { mapOf("DefaultDispatcher-worker-1" to listOf(frame)) }, maxRecords = 2)

    private fun frames(n: Int, everyMs: Long = 33) = repeat(n) { now += everyMs; watch.frame(gpu = false); watch.step() }

    @Test
    fun aGapInTheOpenPreviewIsAStallWithSamples() {
        watch.foreground(true)
        watch.previewOpened()
        frames(30)
        repeat(6) { now += 250; watch.step() }
        frames(3)
        assertEquals(1, stalls.size)
        assertTrue("${stalls[0].lengthMs}", stalls[0].lengthMs in 1_500..1_600)
        assertTrue(stalls[0].samples.size >= 3)
        assertTrue(stalls[0].text(), stalls[0].text().contains("CameraEngine.bind") && stalls[0].text().contains("from the camera"))
    }

    @Test
    fun noStallWhileClosedInTheBackgroundOrBeforeTheFirstFrame() {
        watch.foreground(true)
        watch.previewOpened()
        now += 3_000 // first frame late: that is the open time the benchmarks track, not a stall
        frames(5)
        watch.foreground(false)
        now += 5_000
        frames(2)
        watch.foreground(true)
        now += 4_000
        frames(2)
        watch.previewClosed()
        now += 2_000
        frames(2)
        assertTrue("$stalls", stalls.isEmpty())
        assertTrue("$gaps", gaps.isEmpty())
    }

    @Test
    fun gpuFramesWinOverCameraFrames() {
        watch.foreground(true)
        watch.previewOpened()
        now += 33; watch.frame(gpu = true)
        repeat(30) { now += 33; watch.frame(gpu = true); watch.frame(gpu = false); watch.step() }
        repeat(30) { now += 33; watch.frame(gpu = false); watch.step() } // the camera goes on, the screen does not
        now += 33; watch.frame(gpu = true); watch.step()
        assertEquals(1, stalls.size)
        assertTrue(stalls[0].text(), stalls[0].text().contains("GPU filter"))
    }

    @Test
    fun recordsAreCappedButEveryGapIsCounted() {
        watch.foreground(true)
        watch.previewOpened()
        frames(2)
        repeat(4) { frames(1, everyMs = 700) }
        assertEquals(2, stalls.size)
        assertEquals(4, gaps.size)
    }

    @Test
    fun aPhotoOverThreeTimesItsBudgetIsSlowAndALongExposureIsNot() {
        val single = watch.captureStarted()
        repeat(10) { now += 500; watch.step() }
        single.framesIn()
        now += 100
        single.ended("JPEG", 1, 30, "save 4900 ms", "saved")
        val merge = watch.captureStarted()
        now += 3_000; merge.framesIn(); now += 4_000
        merge.ended("SMART 8 frames", 8, 240, "merge 3800 ms", "saved")
        val night = watch.captureStarted()
        now += 10_000; night.framesIn(); now += 2_000
        night.ended("NIGHT 6 frames", 6, 9_000, "merge 1900 ms", "saved")
        assertEquals(1, slow.size)
        assertEquals("JPEG", slow[0].kind)
        assertTrue(slow[0].samples.isNotEmpty())
        assertTrue(slow[0].text(), slow[0].text().contains("DefaultDispatcher-worker-1") && slow[0].text().contains("save 4900 ms"))
    }

    @Test
    fun aGapDuringAPhotoIsMarked() {
        watch.foreground(true)
        watch.previewOpened()
        frames(3)
        val c = watch.captureStarted()
        frames(1, everyMs = 900)
        c.framesIn()
        c.ended("JPEG", 1, 0, "", "saved")
        assertEquals(1, stalls.size)
        assertTrue(stalls[0].duringCapture)
    }

    @Test
    fun frameCountsPerScreen() {
        val counts = FrameCounts()
        repeat(10) { counts.add("camera", 16.0) }
        counts.add("camera", 40.0)
        counts.add("Gallery", 900.0)
        val d = counts.drain()
        assertEquals(11, d["frames_camera_all"])
        assertEquals(1, d["frames_camera_over_32ms"])
        assertEquals(null, d["frames_camera_over_700ms"])
        assertEquals(1, d["frames_gallery_over_700ms"])
        assertTrue(counts.drain().isEmpty())
    }
}
