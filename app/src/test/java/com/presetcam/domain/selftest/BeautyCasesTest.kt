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
 * The self-test's cases for Redness, Skin tone, Smooth, Whiten, Eyes and Face light must pass
 * with the real tool, and fail when the tool does nothing or only nudges the flaw. Regression for
 * his reports "Spots tone skin dont work and teeth also dont work" and "All the other skin beaty
 * configs also dont work properly", which the 1.23.24 self-test passed on a one-pixel change.
 */
class BeautyCasesTest {
    private val plan = FullTestPlan.build()

    private fun cases(tool: EditTool) = plan.filter { it.exec == CaseExec.TOOL_RENDER && it.params["tool"] == tool.name }

    private object NoOp : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>) = ToolRender(source.px.copyOf(), true, null, "fake", 1, faces = 1)
        override fun modelReady(task: ModelTask) = false
    }

    /** The real tool's result, kept only a tenth of the way: a change, but not the tool's job. */
    private object Tenth : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val real = SampleRenderer.render(source, steps)
            val out = IntArray(source.px.size) { i ->
                val a = source.px[i]
                val c = real.pixels[i]
                fun mix(s: Int) = ((a shr s and 0xFF) + ((c shr s and 0xFF) - (a shr s and 0xFF)) / 10).coerceIn(0, 255)
                (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
            }
            return ToolRender(out, true, null, "fake", 1, faces = 1)
        }

        override fun modelReady(task: ModelTask) = false
    }

    @Test
    fun everyToolHasItsCase() {
        BeautyCases.TOOLS.forEach { assertTrue("no case for $it", cases(it).isNotEmpty()) }
    }

    @Test
    fun realToolsPass() = runBlocking {
        val bad = mutableListOf<String>()
        for (tool in BeautyCases.TOOLS) for (case in cases(tool)) {
            val out = ToolCases.run(case, SampleRenderer, sample, sample, sample)
            val mode = case.params["mode"]
            println("BEAUTY $tool $mode ${out.judgement.status} ${out.judgement.actual} ${out.judgement.problems} ${out.judgement.metrics}")
            dump(out, "${tool.name.lowercase()}-${mode!!.lowercase()}")
            if (out.judgement.status != CaseStatus.PASS) bad += "$tool $mode: ${out.judgement.status} ${out.judgement.problems}"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test
    fun doingNothingFails() = runBlocking {
        for (tool in BeautyCases.TOOLS) for (case in cases(tool)) {
            val out = ToolCases.run(case, NoOp, sample, sample, sample)
            assertEquals("$tool ${case.params["mode"]}: ${out.judgement}", CaseStatus.FAIL, out.judgement.status)
        }
    }

    @Test
    fun aTenthOfTheEffectFails() = runBlocking {
        for (tool in BeautyCases.TOOLS) for (case in cases(tool)) {
            val out = ToolCases.run(case, Tenth, sample, sample, sample)
            assertEquals("$tool ${case.params["mode"]}: ${out.judgement}", CaseStatus.FAIL, out.judgement.status)
        }
    }

    private fun dump(out: CaseOutcome, name: String) {
        val dir = System.getenv("ACNE_DUMP") ?: return
        TestPng.write(out.images.first(), File(dir, "beauty-$name.png"))
    }

    private companion object {
        val sample: Picture by lazy { TestPng.read(File("src/main/assets/selftest/astronaut.png")) }
    }
}
