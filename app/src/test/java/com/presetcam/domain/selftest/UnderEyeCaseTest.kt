package com.presetcam.domain.selftest

import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.ToolMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The self-test's Under-eye case must pass with the real tool and fail when Under-eye does nothing
 * or only nudges the circles. Regression for his reports "Under eys dont zork" (1.23.2x) and the
 * 1.23.24 run, where the case passed on a one-pixel change.
 */
class UnderEyeCaseTest {
    private val plan = FullTestPlan.build()

    private fun case(mode: ToolMode) = plan.first { it.exec == CaseExec.TOOL_RENDER && it.params["tool"] == EditTool.DARK_CIRCLES.name && it.params["mode"] == mode.name }

    private object NoOp : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>) = ToolRender(source.px.copyOf(), true, null, "fake", 1, faces = 1)
        override fun modelReady(task: ModelTask) = false
    }

    /** Lifts each circle a fifth of the way: a visible change, but the circles stay. */
    private object Faint : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val clean = AcneCase.enlarged(sample, AcneCase.SCALE)
            val out = IntArray(source.px.size) { i ->
                val a = source.px[i]
                val c = clean.px[i]
                fun mix(s: Int) = ((a shr s and 0xFF) + ((c shr s and 0xFF) - (a shr s and 0xFF)) / 5)
                (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
            }
            return ToolRender(out, true, null, "fake", 1, faces = 1)
        }

        override fun modelReady(task: ModelTask) = false
    }

    /** Brightens the whole area under and over the eyes alike: circles go, but the eyes wash out. */
    private object Wash : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val eyes = UnderEyeCase.eyes(source)
            val out = source.px.copyOf()
            for (i in out.indices) {
                val x = i % source.w
                val y = i / source.w
                if (eyes.none { kotlin.math.abs(x - it.x) < 1.5f * it.width && y > it.y - 0.5f * it.width && y < it.y + 1.3f * it.width }) continue
                val a = out[i]
                fun up(s: Int) = ((a shr s and 0xFF) + 25).coerceAtMost(255)
                out[i] = (0xFF shl 24) or (up(16) shl 16) or (up(8) shl 8) or up(0)
            }
            return ToolRender(out, true, null, "fake", 1, faces = 1)
        }

        override fun modelReady(task: ModelTask) = false
    }

    @Test
    fun realToolPassesAuto() = runBlocking {
        val out = ToolCases.run(case(ToolMode.AUTO), SampleRenderer, sample, sample, sample)
        println("UNDER-EYE auto ${out.judgement.actual} ${out.judgement.problems} ${out.judgement.metrics}")
        dump(out, "auto")
        assertEquals(out.judgement.toString(), CaseStatus.PASS, out.judgement.status)
    }

    @Test
    fun realToolPassesPainted() = runBlocking {
        val out = ToolCases.run(case(ToolMode.MANUAL), SampleRenderer, sample, sample, sample)
        println("UNDER-EYE manual ${out.judgement.actual} ${out.judgement.problems} ${out.judgement.metrics}")
        dump(out, "manual")
        assertEquals(out.judgement.toString(), CaseStatus.PASS, out.judgement.status)
    }

    @Test
    fun doingNothingFails() = runBlocking {
        val out = ToolCases.run(case(ToolMode.AUTO), NoOp, sample, sample, sample)
        assertEquals(CaseStatus.FAIL, out.judgement.status)
    }

    @Test
    fun nudgingTheCirclesFails() = runBlocking {
        val out = ToolCases.run(case(ToolMode.AUTO), Faint, sample, sample, sample)
        assertEquals(out.judgement.toString(), CaseStatus.FAIL, out.judgement.status)
    }

    @Test
    fun washingOutTheEyesFails() = runBlocking {
        val out = ToolCases.run(case(ToolMode.AUTO), Wash, sample, sample, sample)
        assertEquals(out.judgement.toString(), CaseStatus.FAIL, out.judgement.status)
        assertTrue(out.judgement.problems.joinToString(), out.judgement.problems.any { "eye itself" in it })
    }

    @Test
    fun circlesArePlantedUnderTheEyesOnly() {
        val big = AcneCase.enlarged(sample, AcneCase.SCALE)
        val eyes = UnderEyeCase.eyes(big)
        val shadow = UnderEyeCase.shadow(big, eyes)
        eyes.forEach { e ->
            val core = UnderEyeCase.core(big, shadow, e)
            assertTrue("no circle under ${e.x},${e.y}", core.count { it } > 200)
            val opening = UnderEyeCase.opening(big, e)
            assertTrue("circle on the eye", opening.indices.none { opening[it] && shadow[it] > 0f })
        }
    }

    private fun dump(out: CaseOutcome, name: String) {
        val dir = System.getenv("ACNE_DUMP") ?: return
        TestPng.write(out.images.first(), File(dir, "under-eye-case-$name.png"))
    }

    private companion object {
        val sample: Picture by lazy { TestPng.read(File("src/main/assets/selftest/astronaut.png")) }
    }
}
