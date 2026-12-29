package com.presetcam.domain.selftest

import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.ToolMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCasesTest {
    private val chart = Picture("chart", TestChart.render(192, 144), 192, 144)
    private val plan = FullTestPlan.build()

    /** Brightens by the exposure-like amount, only inside painted strokes when painted. */
    private class FakeEditor(val leak: Boolean = false) : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val s = steps.single()
            val add = (s.amount * 60).toInt()
            val out = IntArray(source.px.size) { i ->
                val x = i % source.w
                val y = i / source.w
                val inside = s.mode != ToolMode.MANUAL || leak || s.strokes.any { st -> st.points.any { p -> (p.x - x) * (p.x - x) + (p.y - y) * (p.y - y) <= st.radius * st.radius } }
                val c = source.px[i]
                if (!inside) c else {
                    val r = (((c shr 16) and 255) + add).coerceIn(0, 255)
                    val g = (((c shr 8) and 255) + add).coerceIn(0, 255)
                    val b = ((c and 255) + add).coerceIn(0, 255)
                    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            return ToolRender(out, applied = true, backend = "fake", millis = 3, faces = 1)
        }

        override fun modelReady(task: ModelTask): Boolean = false
    }

    private fun case(tool: EditTool, mode: ToolMode) = plan.first { it.exec == CaseExec.TOOL_RENDER && it.params["tool"] == tool.name && it.params["mode"] == mode.name }

    @Test
    fun exposureGoesBrighter() = runBlocking {
        val out = ToolCases.run(case(EditTool.EXPOSURE, ToolMode.AUTO), FakeEditor(), chart, chart, chart)
        assertEquals(out.judgement.toString(), CaseStatus.PASS, out.judgement.status)
        assertEquals(1, out.images.size)
    }

    @Test
    fun paintedToolMustStayInside() = runBlocking {
        val c = plan.first { it.exec == CaseExec.TOOL_RENDER && it.params["mode"] == ToolMode.MANUAL.name && it.area == TestArea.TOOL }
        val good = ToolCases.run(c, FakeEditor(), chart, chart, chart)
        assertEquals(good.judgement.toString(), CaseStatus.PASS, good.judgement.status)
        val bad = ToolCases.run(c, FakeEditor(leak = true), chart, chart, chart)
        assertEquals(CaseStatus.WARN, bad.judgement.status)
        assertTrue(bad.judgement.problems.any { "outside" in it })
    }

    /** Dec 25 run: Contour moved one pixel and passed. A face tool that moves a speck fails. */
    @Test
    fun aFaceToolThatMovesOnlyASpeckFails() = runBlocking {
        val speck = object : ToolRenderer {
            override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
                val out = source.px.copyOf()
                out[source.w * (source.h / 2) + source.w / 2] = 0xFF000000.toInt()
                return ToolRender(out, applied = true, backend = "fake", millis = 3, faces = 1)
            }
            override fun modelReady(task: ModelTask): Boolean = false
        }
        val out = ToolCases.run(case(EditTool.CONTOUR, ToolMode.AUTO), speck, chart, chart, chart)
        assertEquals(out.judgement.toString(), CaseStatus.FAIL, out.judgement.status)
        assertTrue(out.judgement.problems.any { "under what anyone sees" in it })
    }

    /** Darkens the face box, and with [spill] the band around it too, by 40 levels. */
    private class Shader(val spill: Boolean) : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val f = ToolCases.SampleFace
            val grow = if (spill) ToolCases.BESIDE_FACE_REACH * 1.5f else 0f
            val gw = (f.RIGHT - f.LEFT) * grow
            val gh = (f.BOTTOM - f.TOP) * grow
            val out = IntArray(source.px.size) { i ->
                val x = (i % source.w).toFloat() / source.w
                val y = (i / source.w).toFloat() / source.h
                val c = source.px[i]
                if (x < f.LEFT - gw || x >= f.RIGHT + gw || y < f.TOP - gh || y >= f.BOTTOM + gh) c else {
                    fun d(v: Int) = (v - 40).coerceAtLeast(0)
                    (0xFF shl 24) or (d(c shr 16 and 255) shl 16) or (d(c shr 8 and 255) shl 8) or d(c and 255)
                }
            }
            return ToolRender(out, applied = true, backend = "fake", millis = 3, faces = 1)
        }
        override fun modelReady(task: ModelTask): Boolean = false
    }

    /** Second review of 1.23.26 (B1): Contour painted a grey band beside the cheek and passed. */
    @Test
    fun aSkinToolThatDarkensBesideTheFaceFails() = runBlocking {
        val spill = ToolCases.run(case(EditTool.CONTOUR, ToolMode.AUTO), Shader(spill = true), chart, chart, chart)
        assertEquals(spill.judgement.toString(), CaseStatus.FAIL, spill.judgement.status)
        assertTrue(spill.judgement.problems.any { "reaches past the skin" in it })
        val inside = ToolCases.run(case(EditTool.CONTOUR, ToolMode.AUTO), Shader(spill = false), chart, chart, chart)
        assertTrue(inside.judgement.toString(), inside.judgement.problems.none { "reaches past the skin" in it })
    }

    @Test
    fun aiToolWithoutModelIsSkipped() = runBlocking {
        val c = plan.first { it.area == TestArea.AI && it.config["kind"] == "AI" }
        assertEquals(CaseStatus.SKIP, ToolCases.run(c, FakeEditor(), chart, chart, chart).judgement.status)
    }

    @Test
    fun everyToolCaseRuns() = runBlocking {
        plan.filter { it.exec == CaseExec.TOOL_RENDER }.forEach { c ->
            val out = ToolCases.run(c, FakeEditor(), chart, chart, chart)
            assertTrue("${c.id} ${out.judgement}", out.judgement.status != CaseStatus.ERROR)
        }
    }

    private object CpuProbe : EngineProbe {
        override suspend fun mode() = "CPU (test)"
        override suspend fun developTimed(w: Int, h: Int, settings: DevelopSettings): Long = 5
        override suspend fun develop(source: Picture, settings: DevelopSettings) = ReferenceDeveloper.develop(source, settings)
        override fun usedMemory() = 1L
        override suspend fun encode(source: Picture, format: String, quality: Int) = Encoded(1000, 10, 5, source.px.copyOf())
    }

    @Test
    fun engineAndExportCasesRun() = runBlocking {
        plan.filter { it.area == TestArea.ENGINE || it.area == TestArea.EXPORT }.forEach { c ->
            val out = EngineCases.run(c, CpuProbe, chart, chart)
            assertTrue("${c.id} ${out.judgement}", out.judgement.status != CaseStatus.ERROR)
        }
        val gpu = EngineCases.run(plan.first { it.id == "ENG-01" }, CpuProbe, chart, null)
        assertEquals(CaseStatus.WARN, gpu.judgement.status)
        assertEquals(DevelopParam.EXPOSURE, DevelopParam.valueOf("EXPOSURE"))
    }

    @Test
    fun dehazeSpeedCaseReportsEveryStep() = runBlocking {
        val probe = object : EngineProbe by CpuProbe {
            override suspend fun dehazeTimed(w: Int, h: Int) =
                mapOf("analysis" to 40L, "detect" to 30L, "full" to 2100L, "full_no_blocks" to 1900L, "preview" to 90L)
        }
        val out = EngineCases.run(plan.first { it.id == "ENG-06" }, probe, chart, null)
        assertEquals(CaseStatus.PASS, out.judgement.status)
        assertEquals(2100L, out.timingsMs["full"])
        assertTrue(out.judgement.remarks.toString(), out.judgement.remarks.any { "add 200 ms" in it })
        // A probe that can't time it skips the case rather than failing it.
        assertEquals(CaseStatus.SKIP, EngineCases.run(plan.first { it.id == "ENG-06" }, CpuProbe, chart, null).judgement.status)
    }
}
