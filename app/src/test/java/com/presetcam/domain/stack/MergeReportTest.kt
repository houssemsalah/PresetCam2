package com.presetcam.domain.stack

import com.presetcam.domain.quality.SyntheticScene
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeReportTest {
    private val scene = SyntheticScene(320, 240)

    @Test
    fun alignerRecoversAKnownShiftWithinHalfAPixel() {
        val reference = scene.render(noise = 0.004f, seed = 1)
        val shifted = scene.render(shiftX = 3.5f, shiftY = -2f, noise = 0.004f, seed = 2)
        val field = Aligner.align(reference.luma(1), shifted.luma(1), 1)
        val inner = (0 until field.tilesX * field.tilesY).filter { t ->
            val x = t % field.tilesX
            val y = t / field.tilesX
            x in 1 until field.tilesX - 1 && y in 1 until field.tilesY - 1
        }
        val dx = inner.map { field.dx[it] }.sorted()[inner.size / 2]
        val dy = inner.map { field.dy[it] }.sorted()[inner.size / 2]
        // render() samples the scene at x + shift, so the frame matches the reference at x - shift.
        assertEquals(-3.5f, dx, 0.5f)
        assertEquals(2f, dy, 0.5f)
    }

    @Test
    fun steadyBurstReportsSmallShiftAndFullAcceptance() = runBlocking<Unit> {
        val frames = List(4) { scene.render(shiftX = (it % 2).toFloat(), noise = 0.01f, seed = it) }
        val out = StackPipeline.stack(MultiFrame.SMART, frames.size, 0) { frames[it] }
        assertEquals(3, out.frames.size)
        assertTrue(out.frames.toString(), out.frames.all { it.shiftPx <= 1.6f && it.accepted > 0.9f })
        val report = report(out, frames.size)
        assertTrue(report.findings().first().startsWith("Steady"))
    }

    @Test
    fun movingSubjectIsRejectedAndReported() = runBlocking<Unit> {
        val frames = List(4) { scene.render(noise = 0.01f, seed = it, subjectX = 40 + it * 60) }
        val out = StackPipeline.stack(MultiFrame.NIGHT, frames.size, 0) { frames[it] }
        assertTrue(out.frames.all { it.accepted < 0.99f })
        assertTrue(out.acceptance < 1f)
        assertTrue(out.frames.none { it.skipped })
    }

    @Test
    fun differentSizedFramesAreMarkedSkipped() = runBlocking<Unit> {
        val frames = listOf(scene.render(), SyntheticScene(160, 120).render(), scene.render(seed = 3))
        val out = StackPipeline.stack(MultiFrame.SMART, frames.size, 0) { frames[it] }
        assertTrue(out.frames.single { it.index == 1 }.skipped)
        assertTrue(report(out, frames.size).findings().any { it.contains("another size") })
    }

    @Test
    fun findingsCallOutShakeAndRejectedFrames() {
        val report = MergeReport(
            mode = MultiFrame.NIGHT, epochMs = 0L, width = 100, height = 100, referenceIndex = 0, framesCaptured = 3, framesMerged = 3,
            acceptance = 0.6f, durationMs = 10L,
            frames = listOf(FrameRecord(1, 14f, 15f, 0.9f), FrameRecord(2, 3f, 20f, 0.3f)),
        )
        val findings = report.findings()
        assertTrue(findings[0].startsWith("Strong shake"))
        assertTrue(findings.any { it.contains("moved inside frames #2") })
        assertTrue(findings.any { it.startsWith("Mostly rejected as motion: #2") })
    }

    private fun report(out: StackPipeline.Output, captured: Int) = MergeReport(
        mode = MultiFrame.SMART, epochMs = 0L, width = out.frame.width, height = out.frame.height, referenceIndex = out.referenceIndex,
        framesCaptured = captured, framesMerged = out.framesMerged, acceptance = out.acceptance, frames = out.frames, durationMs = 0L,
    )
}
