package com.presetcam.domain.selftest

import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.edit.BrushMask
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.RgbImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The self-test's Acne case must pass with the real healer and fail when Acne does nothing or only
 * fades the spots. Regression for the 1.23.24 run, where Acne found nothing on the clean test face
 * and the case only warned.
 */
class AcneCaseTest {
    private val portrait: Picture get() = sample

    private val plan = FullTestPlan.build()

    private fun case(mode: ToolMode) = plan.first { it.exec == CaseExec.TOOL_RENDER && it.params["tool"] == EditTool.BLEMISHES.name && it.params["mode"] == mode.name }

    /** The editor's portrait path without Android: the face box of the sample, no contours. */
    private object Healer : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val image = RgbImage.blank(source.w, source.h)
            for (i in 0 until source.w * source.h) {
                val c = source.px[i]
                image.r.values[i] = (c shr 16 and 0xFF) / 255f
                image.g.values[i] = (c shr 8 and 0xFF) / 255f
                image.b.values[i] = (c and 0xFF) / 255f
            }
            val f = ToolCases.SampleFace
            val face = FaceLandmarks(Box(FaceStage.x(f.LEFT), FaceStage.y(f.TOP), FaceStage.x(f.RIGHT), FaceStage.y(f.BOTTOM)), null)
            val step = steps.single()
            val result = if (step.mode == ToolMode.MANUAL) {
                PortraitTools.applyPainted(image, BrushMask.rasterize(step.strokes, Frame.IDENTITY, source.w, source.h), step, face.bounds.width)
            } else PortraitTools.apply(image, face, step)
            val out = IntArray(source.w * source.h) { i ->
                fun q(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                (0xFF shl 24) or (q(image.r.values[i]) shl 16) or (q(image.g.values[i]) shl 8) or q(image.b.values[i])
            }
            return ToolRender(out, result.applied, result.note, "CPU (test)", 1, faces = 1)
        }

        override fun modelReady(task: ModelTask) = false
    }

    /** Applies but changes nothing, like the 1.23.24 run where Acne found no spot. */
    private object NoOp : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>) = ToolRender(source.px.copyOf(), true, "No spots found on this face", "fake", 1, faces = 1)
        override fun modelReady(task: ModelTask) = false
    }

    /** Fades each spot by a third: visible change, but the spots stay. */
    private object Faint : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val clean = FaceStage.of(sample)
            val out = IntArray(source.px.size) { i ->
                val a = source.px[i]
                val c = clean.px[i]
                fun mix(s: Int) = ((a shr s and 0xFF) + ((c shr s and 0xFF) - (a shr s and 0xFF)) / 3)
                (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
            }
            return ToolRender(out, true, null, "fake", 1, faces = 1)
        }

        override fun modelReady(task: ModelTask) = false
    }

    @Test
    fun realHealerPassesAuto() = runBlocking {
        val out = ToolCases.run(case(ToolMode.AUTO), Healer, portrait, portrait, portrait)
        println("ACNE-CASE auto ${out.judgement.actual} ${out.judgement.problems}")
        dump(out, "auto")
        assertEquals(out.judgement.toString(), CaseStatus.PASS, out.judgement.status)
        assertEquals(1, out.images.size)
    }

    @Test
    fun realHealerPassesTappedOnEachSpot() = runBlocking {
        val out = ToolCases.run(case(ToolMode.MANUAL), Healer, portrait, portrait, portrait)
        println("ACNE-CASE manual ${out.judgement.actual} ${out.judgement.problems}")
        dump(out, "manual")
        assertEquals(out.judgement.toString(), CaseStatus.PASS, out.judgement.status)
    }

    @Test
    fun doingNothingFails() = runBlocking {
        val out = ToolCases.run(case(ToolMode.AUTO), NoOp, portrait, portrait, portrait)
        assertEquals(CaseStatus.FAIL, out.judgement.status)
        assertTrue(out.judgement.problems.joinToString(), out.judgement.problems.any { "left in place" in it })
    }

    @Test
    fun fadingTheSpotsFails() = runBlocking {
        val out = ToolCases.run(case(ToolMode.AUTO), Faint, portrait, portrait, portrait)
        assertEquals(out.judgement.toString(), CaseStatus.FAIL, out.judgement.status)
    }

    @Test
    fun plantedSpotsAreAtThePlannedPlaces() {
        val big = FaceStage.of(portrait)
        val spots = AcneCase.spots()
        val spotted = AcneCase.planted(big, spots)
        spots.forEach { s -> assertTrue("spot at ${s.x},${s.y} not planted", AcneCase.away(spotted.px, big, s) > 20) }
        assertEquals((FaceStage.X1 - FaceStage.X0) * FaceStage.SCALE, big.w)
    }

    private companion object {
        val sample: Picture by lazy { TestPng.read(File("src/main/assets/selftest/astronaut.png")) }
    }

    private fun dump(out: CaseOutcome, name: String) {
        val dir = System.getenv("ACNE_DUMP") ?: return
        TestPng.write(out.images.first(), File(dir, "acne-case-$name.png"))
    }
}
