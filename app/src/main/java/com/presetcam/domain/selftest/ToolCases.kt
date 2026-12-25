package com.presetcam.domain.selftest

import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.edit.ToolKind
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import java.util.Locale

/** What the editor gave back for one render of the tool cases. */
data class ToolRender(
    val pixels: IntArray,
    /** False when the editor left the step out, with [note] saying why. */
    val applied: Boolean,
    val note: String? = null,
    val backend: String? = null,
    val millis: Long = 0L,
    val faces: Int = 0,
)

/** The editor, as the tool cases use it: the phone passes its own PhotoEditor. */
interface ToolRenderer {
    /** Renders [steps] on [source]. */
    suspend fun render(source: Picture, steps: List<EditStep>): ToolRender

    /** True when the model for [task] is on the phone; the test never downloads one. */
    fun modelReady(task: ModelTask): Boolean
}

/**
 * The editor's tool cases (Adjust tools, portrait and reshape tools, built-in and AI tools):
 * each tool is applied the way a person would, on the chart or a sample, and the change is
 * measured where it should happen and where it shouldn't.
 */
object ToolCases {
    /** Below this RMSE outside the painted area the rest of the photo counts as unchanged. */
    const val LEAK_RMSE: Double = 1.5

    /** Change in the painted area a person would see. */
    const val VISIBLE_RMSE: Double = 1.2

    suspend fun run(case: TestCase, renderer: ToolRenderer, chart: Picture, portrait: Picture?, scene: Picture?): CaseOutcome {
        val tool = EditTool.valueOf(case.params.getValue("tool"))
        val mode = case.params["mode"]?.let { ToolMode.valueOf(it) } ?: tool.modes.first()
        tool.modelTask?.let { task ->
            if (!renderer.modelReady(task)) {
                return CaseOutcome.skip("The ${tool.label} model is not on this phone", "Download it in the editor's AI tools to include this case; the self-test never downloads models")
            }
        }
        return when {
            tool.kind == ToolKind.PORTRAIT || tool.kind == ToolKind.RESHAPE -> {
                val pic = portrait ?: return CaseOutcome.skip("The portrait sample is missing", "Reinstall the app")
                if (mode == ToolMode.MANUAL) painted(case, tool, renderer, pic, centreStroke(pic)) else portraitAuto(case, tool, renderer, pic)
            }
            tool == EditTool.LENS_BLUR -> lensBlur(case, renderer, portrait ?: chart)
            tool.brushOnly -> painted(case, tool, renderer, scene ?: chart, spotStroke(scene ?: chart))
            tool.kind == ToolKind.AI -> whole(case, tool, renderer, scene ?: chart)
            mode == ToolMode.MANUAL -> painted(case, tool, renderer, chart, leftHalfStroke(chart))
            else -> slider(case, tool, renderer, chart)
        }
    }

    /** An Adjust tool on the whole chart at its low, half and full values. */
    private suspend fun slider(case: TestCase, tool: EditTool, renderer: ToolRenderer, chart: Picture): CaseOutcome {
        val e = SliderChecks.expectation(tool) ?: Expectation(Effect.CHANGES, strict = false)
        val v = SliderChecks.values(tool)
        val timings = linkedMapOf<String, Long>()
        suspend fun at(label: String, value: Float): ToolRender {
            val r = timed(timings, label) { renderer.render(chart, listOf(EditStep(tool, value.toInt()))) }
            return r
        }
        val low = at("render_low", v.low)
        val mid = at("render_mid", v.mid)
        val high = at("render_high", v.high)
        if (!high.applied) return notApplied(tool, high, timings)
        val j = SliderChecks.judge(tool.label, e, chart.px, low.pixels, mid.pixels, high.pixels, chart.w, chart.h)
        val strip = Picture.strip("${case.id}_low_mid_high", listOf(chart.withPixels("low", low.pixels), chart.withPixels("mid", mid.pixels), chart.withPixels("high", high.pixels)), ImageCases.STRIP_HEIGHT)
        return CaseOutcome(j.copy(remarks = j.remarks + backendRemark(high)), timings, listOf(strip))
    }

    /** A tool painted over [area]: it must change the painted part and leave the rest alone. */
    private suspend fun painted(case: TestCase, tool: EditTool, renderer: ToolRenderer, pic: Picture, area: Pair<Stroke, PixelRect>): CaseOutcome {
        val (stroke, rect) = area
        val timings = linkedMapOf<String, Long>()
        val value = if (tool.bipolar) EditStep.MAX else maxOf(tool.defaultIntensity, 60)
        val r = timed(timings, "render") { renderer.render(pic, listOf(EditStep(tool, value, mode = ToolMode.MANUAL, strokes = listOf(stroke)))) }
        if (!r.applied) return notApplied(tool, r, timings)
        val inside = BooleanArray(pic.px.size) { i -> rect.contains(i % pic.w, i / pic.w) }
        // Everything the brush can reach, plus a ring for its soft edge, is left out of the outside count.
        val reach = stroke.radius + pad(pic)
        val outside = BooleanArray(pic.px.size) { i ->
            val x = (i % pic.w).toFloat()
            val y = (i / pic.w).toFloat()
            stroke.points.none { p -> (p.x - x) * (p.x - x) + (p.y - y) * (p.y - y) <= reach * reach }
        }
        val changeIn = PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h, mask = inside)
        val changeOut = if (outside.any { it }) PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h, mask = outside) else 0.0
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        if (changeIn < VISIBLE_RMSE) {
            problems += "The painted area hardly changed (RMSE %.2f)".format(Locale.US, changeIn)
            status = CaseStatus.FAIL
        }
        if (changeOut > LEAK_RMSE) {
            problems += "The tool also changed the photo outside the painted area (RMSE %.2f)".format(Locale.US, changeOut)
            if (status == CaseStatus.PASS) status = CaseStatus.WARN
        }
        val metrics = linkedMapOf("change_inside" to changeIn, "change_outside" to changeOut, "render_ms" to r.millis.toDouble())
        val actual = "%s painted at %d: change %.1f inside, %.2f outside".format(Locale.US, tool.label, value, changeIn, changeOut)
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, actual, problems, listOf(backendRemark(r)), metrics)
        return CaseOutcome(j, timings, listOf(Picture.strip("${case.id}_before_after", listOf(pic, pic.withPixels("after", r.pixels)), ImageCases.STRIP_HEIGHT)))
    }

    /** A portrait or reshape tool that finds the face itself. */
    private suspend fun portraitAuto(case: TestCase, tool: EditTool, renderer: ToolRenderer, pic: Picture): CaseOutcome {
        val timings = linkedMapOf<String, Long>()
        val value = if (tool.bipolar) EditStep.MAX / 2 else tool.defaultIntensity
        val r = timed(timings, "render") { renderer.render(pic, listOf(EditStep(tool, value))) }
        if (!r.applied) {
            val noFace = r.faces == 0 || (r.note ?: "").contains("face", ignoreCase = true)
            return if (noFace) {
                CaseOutcome(Judgement(CaseStatus.WARN, Severity.P2, "No face was found on the portrait sample, so ${tool.label} did nothing", listOf(r.note ?: "No face found"), emptyList(), mapOf("faces" to r.faces.toDouble())), timings)
            } else notApplied(tool, r, timings)
        }
        val change = PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h)
        // The top corners of the sample are background, far from the face.
        val corner = PixelRect(0, 0, pic.w / 5, pic.h / 6)
        val cornerChange = PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h, rect = corner)
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        if (change < 0.4) {
            problems += "The face hardly changed (RMSE %.2f)".format(Locale.US, change)
            status = CaseStatus.FAIL
        }
        if (cornerChange > LEAK_RMSE) {
            problems += "The background away from the face changed too (RMSE %.2f)".format(Locale.US, cornerChange)
            if (status == CaseStatus.PASS) status = CaseStatus.WARN
        }
        if (change > 25) {
            problems += "The change is very strong at the default setting (RMSE %.1f); check it looks natural".format(Locale.US, change)
            if (status == CaseStatus.PASS) status = CaseStatus.WARN
        }
        val metrics = linkedMapOf("change" to change, "background_change" to cornerChange, "faces" to r.faces.toDouble(), "render_ms" to r.millis.toDouble())
        val actual = "%s at %d on %d face(s): change %.1f, background %.2f".format(Locale.US, tool.label, value, r.faces, change, cornerChange)
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, actual, problems, listOfNotNull(backendRemark(r), r.note), metrics)
        return CaseOutcome(j, timings, listOf(Picture.strip("${case.id}_before_after", listOf(pic, pic.withPixels("after", r.pixels)), ImageCases.STRIP_HEIGHT)))
    }

    /** Lens blur: the background (the corners) gets softer and the middle stays sharp. */
    private suspend fun lensBlur(case: TestCase, renderer: ToolRenderer, pic: Picture): CaseOutcome {
        val timings = linkedMapOf<String, Long>()
        val r = timed(timings, "render") { renderer.render(pic, listOf(EditStep(EditTool.LENS_BLUR, 70))) }
        if (!r.applied) return notApplied(EditTool.LENS_BLUR, r, timings)
        val corner = PixelRect(0, 0, pic.w / 4, pic.h / 4)
        val before = PixelStats.sharpness(pic.px, pic.w, pic.h, corner)
        val after = PixelStats.sharpness(r.pixels, pic.w, pic.h, corner)
        val change = PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h)
        val softer = if (before > 0) 1.0 - after / before else 0.0
        val status = when {
            change < 0.5 -> CaseStatus.FAIL
            softer < 0.1 -> CaseStatus.WARN
            else -> CaseStatus.PASS
        }
        val problems = when (status) {
            CaseStatus.FAIL -> listOf("Lens blur made no visible change")
            CaseStatus.WARN -> listOf("The background corner is only %.0f%% softer".format(Locale.US, softer * 100))
            else -> emptyList()
        }
        val metrics = linkedMapOf("change" to change, "background_softer_share" to softer, "render_ms" to r.millis.toDouble())
        val actual = "Lens blur at 70: background %.0f%% softer, overall change %.1f".format(Locale.US, softer * 100, change)
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, actual, problems, listOf(backendRemark(r)), metrics)
        return CaseOutcome(j, timings, listOf(Picture.strip("${case.id}_before_after", listOf(pic, pic.withPixels("after", r.pixels)), ImageCases.STRIP_HEIGHT)))
    }

    /** An AI tool on the whole photo (denoise, upscale and the like). */
    private suspend fun whole(case: TestCase, tool: EditTool, renderer: ToolRenderer, pic: Picture): CaseOutcome {
        val timings = linkedMapOf<String, Long>()
        val r = timed(timings, "render") { renderer.render(pic, listOf(EditStep(tool, tool.defaultIntensity))) }
        if (!r.applied) return notApplied(tool, r, timings)
        val same = r.pixels.size == pic.px.size
        val change = if (same) PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h) else Double.NaN
        val status = if (same && change < 0.3) CaseStatus.WARN else CaseStatus.PASS
        val actual = if (same) "%s ran in %d ms, change %.1f".format(Locale.US, tool.label, r.millis, change) else "${tool.label} ran in ${r.millis} ms and changed the size"
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, actual, if (status == CaseStatus.WARN) listOf("${tool.label} made almost no change") else emptyList(), listOf(backendRemark(r)), mapOf("change" to change, "render_ms" to r.millis.toDouble()))
        return CaseOutcome(j, timings, if (same) listOf(Picture.strip("${case.id}_before_after", listOf(pic, pic.withPixels("after", r.pixels)), ImageCases.STRIP_HEIGHT)) else emptyList())
    }

    private fun notApplied(tool: EditTool, r: ToolRender, timings: Map<String, Long>): CaseOutcome {
        val note = r.note ?: "no reason given"
        val skip = note.contains("not downloaded", ignoreCase = true) || note.contains("model", ignoreCase = true)
        val j = if (skip) Judgement(CaseStatus.SKIP, null, "${tool.label} was not run: $note", emptyList(), listOf(note), emptyMap())
        else Judgement(CaseStatus.FAIL, Severity.P2, "${tool.label} was left out by the editor: $note", listOf(note), emptyList(), emptyMap())
        return CaseOutcome(j, timings)
    }

    private fun backendRemark(r: ToolRender): String = "Ran on ${r.backend ?: "the editor"} in ${r.millis} ms"

    private fun pad(p: Picture): Int = maxOf(4, minOf(p.w, p.h) / 24)

    /** A stroke down the middle of the left half, wide enough to cover most of it. */
    fun leftHalfStroke(p: Picture): Pair<Stroke, PixelRect> {
        val r = p.w / 4f
        val x = p.w / 4f
        val stroke = Stroke((0..8).map { BrushPoint(x, p.h * it / 8f) }, r)
        val rect = PixelRect((x - r * 0.6f).toInt(), (p.h * 0.15f).toInt(), (x + r * 0.6f).toInt(), (p.h * 0.85f).toInt()).clampTo(p.w, p.h)
        return stroke to rect
    }

    /** A short stroke across the middle of the picture (a cheek, on the portrait sample). */
    fun centreStroke(p: Picture): Pair<Stroke, PixelRect> {
        val r = minOf(p.w, p.h) / 10f
        val y = p.h * 0.45f
        val stroke = Stroke(listOf(BrushPoint(p.w * 0.4f, y), BrushPoint(p.w * 0.5f, y), BrushPoint(p.w * 0.6f, y)), r)
        val rect = PixelRect((p.w * 0.4f).toInt(), (y - r * 0.5f).toInt(), (p.w * 0.6f).toInt(), (y + r * 0.5f).toInt()).clampTo(p.w, p.h)
        return stroke to rect
    }

    /** A small spot, as for a mark to remove. */
    fun spotStroke(p: Picture): Pair<Stroke, PixelRect> {
        val r = minOf(p.w, p.h) / 14f
        val cx = p.w * 0.62f
        val cy = p.h * 0.4f
        val stroke = Stroke(listOf(BrushPoint(cx - r, cy), BrushPoint(cx, cy), BrushPoint(cx + r, cy)), r)
        val rect = PixelRect((cx - r).toInt(), (cy - r * 0.5f).toInt(), (cx + r).toInt(), (cy + r * 0.5f).toInt()).clampTo(p.w, p.h)
        return stroke to rect
    }

    private suspend fun <T> timed(timings: MutableMap<String, Long>, key: String, block: suspend () -> T): T {
        val t = System.nanoTime()
        val out = block()
        timings[key] = (System.nanoTime() - t) / 1_000_000
        return out
    }
}

/** The engine cases (GPU, speed, repeat, memory) and saving cases, on whatever engine the phone has. */
interface EngineProbe {
    /** "GPU (renderer)" or "CPU (reason)". */
    suspend fun mode(): String

    /** Develops a picture of [w] x [h] with [settings]; the time in ms. */
    suspend fun developTimed(w: Int, h: Int, settings: DevelopSettings): Long

    /** Develops [source] and returns its pixels. */
    suspend fun develop(source: Picture, settings: DevelopSettings): IntArray

    /** Memory in use by the app, in bytes, after a garbage collection. */
    fun usedMemory(): Long

    /** Encodes [w] x [h] pixels as [format] at [quality] and decodes them again. */
    suspend fun encode(source: Picture, format: String, quality: Int): Encoded?
}

data class Encoded(val bytes: Long, val encodeMs: Long, val decodeMs: Long, val decoded: IntArray?)

object EngineCases {
    /** A typical edit for the speed and memory cases. */
    val TYPICAL: DevelopSettings = DevelopSettings().with(
        mapOf(
            DevelopParam.EXPOSURE to 0.3f,
            DevelopParam.CONTRAST to 15f,
            DevelopParam.HIGHLIGHTS to -30f,
            DevelopParam.SHADOWS to 25f,
            DevelopParam.VIBRANCE to 20f,
        ),
    )

    suspend fun run(case: TestCase, probe: EngineProbe, chart: Picture, photo: Picture?): CaseOutcome = when (case.exec) {
        CaseExec.ENGINE_GPU -> gpu(probe, chart)
        CaseExec.ENGINE_LARGE -> large(probe)
        CaseExec.ENGINE_REPEAT -> if (case.params["preview"] == "true") preview(probe) else repeat(probe, chart)
        CaseExec.ENGINE_MEMORY -> memory(probe)
        CaseExec.EXPORT_FORMAT -> export(case, probe, photo ?: chart)
        else -> CaseOutcome.skip("Not an engine case", "")
    }

    private suspend fun gpu(probe: EngineProbe, chart: Picture): CaseOutcome {
        val mode = probe.mode()
        val onGpu = mode.startsWith("GPU")
        val out = probe.develop(chart, TYPICAL)
        val ref = ReferenceDeveloper.develop(chart, TYPICAL)
        val psnr = PixelStats.psnr(PixelStats.rmse(out, ref, chart.w, chart.h))
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        if (!onGpu) {
            problems += "The editor is running on the CPU: $mode"
            status = CaseStatus.WARN
        }
        if (psnr < ImageCases.GPU_MATCH_DB) {
            problems += "The engine's result differs from the reference: %.1f dB".format(Locale.US, psnr)
            status = CaseStatus.FAIL
        }
        val j = Judgement(status, if (status == CaseStatus.PASS) null else Severity.P1, "$mode; matches the reference at %.1f dB".format(Locale.US, psnr), problems, emptyList(), mapOf("gpu" to if (onGpu) 1.0 else 0.0, "reference_psnr_db" to psnr))
        return CaseOutcome(j, emptyMap(), listOf(Picture.strip("ENG-01_engine_reference", listOf(chart.withPixels("engine", out), chart.withPixels("reference", ref)), ImageCases.STRIP_HEIGHT)))
    }

    private suspend fun large(probe: EngineProbe): CaseOutcome {
        val before = probe.usedMemory()
        val ms = probe.developTimed(4000, 3000, TYPICAL)
        val grew = (probe.usedMemory() - before) / 1_048_576.0
        val j = Verdicts.timing("12 MP develop", ms.toDouble(), 2500.0, 5000.0, Severity.P1)
        return CaseOutcome(j.copy(metrics = j.metrics + ("memory_growth_mb" to grew), remarks = j.remarks + "Memory grew by %.0f MB".format(Locale.US, grew)), mapOf("develop_12mp" to ms))
    }

    private suspend fun repeat(probe: EngineProbe, chart: Picture): CaseOutcome {
        val a = probe.develop(chart, TYPICAL)
        val b = probe.develop(chart, TYPICAL)
        var worst = 0
        for (i in a.indices) {
            val x = a[i]
            val y = b[i]
            worst = maxOf(worst, kotlin.math.abs(((x shr 16) and 255) - ((y shr 16) and 255)), kotlin.math.abs(((x shr 8) and 255) - ((y shr 8) and 255)), kotlin.math.abs((x and 255) - (y and 255)))
        }
        val status = if (worst <= 1) CaseStatus.PASS else if (worst <= 4) CaseStatus.WARN else CaseStatus.FAIL
        val j = Judgement(status, if (status == CaseStatus.PASS) null else Severity.P2, "The two renders differ by at most $worst levels", if (status == CaseStatus.PASS) emptyList() else listOf("The same edit gave different results ($worst levels apart)"), emptyList(), mapOf("max_difference" to worst.toDouble()))
        return CaseOutcome(j)
    }

    private suspend fun preview(probe: EngineProbe): CaseOutcome {
        val times = mutableListOf<Long>()
        // A slow phone still gets a speed result: stop after a time budget and judge the renders done so far.
        for (i in 0 until PREVIEW_RENDERS) {
            val s = TYPICAL.with(DevelopParam.EXPOSURE, -1f + i / 15f)
            times += probe.developTimed(1440, 1080, s)
            if (times.size >= 3 && times.sum() > PREVIEW_BUDGET_MS) break
        }
        val avg = times.average()
        val j = Verdicts.timing("Slider preview render", avg, 120.0, 400.0, Severity.P2)
        val cut = if (times.size < PREVIEW_RENDERS) listOf("Stopped after ${times.size} of $PREVIEW_RENDERS renders because each one was slow") else emptyList()
        return CaseOutcome(
            j.copy(metrics = j.metrics + mapOf("average_ms" to avg, "slowest_ms" to (times.maxOrNull() ?: 0L).toDouble(), "renders" to times.size.toDouble()), remarks = j.remarks + cut),
            mapOf("first" to times.first(), "slowest" to (times.maxOrNull() ?: 0L)),
        )
    }

    private const val PREVIEW_RENDERS = 30
    private const val PREVIEW_BUDGET_MS = 20_000L

    private suspend fun memory(probe: EngineProbe): CaseOutcome {
        val before = probe.usedMemory()
        repeat(20) { i -> probe.developTimed(2000, 1500, TYPICAL.with(DevelopParam.CONTRAST, i.toFloat())) }
        val grew = (probe.usedMemory() - before) / 1_048_576.0
        val status = when {
            grew < 64 -> CaseStatus.PASS
            grew < 160 -> CaseStatus.WARN
            else -> CaseStatus.FAIL
        }
        val j = Judgement(status, if (status == CaseStatus.PASS) null else Severity.P2, "Memory grew by %.0f MB over 20 edits".format(Locale.US, grew), if (status == CaseStatus.PASS) emptyList() else listOf("Memory keeps growing (%.0f MB); this may be a leak".format(Locale.US, grew)), emptyList(), mapOf("memory_growth_mb" to grew))
        return CaseOutcome(j)
    }

    private suspend fun export(case: TestCase, probe: EngineProbe, photo: Picture): CaseOutcome {
        val format = case.params.getValue("format")
        val quality = case.params["quality"]?.toIntOrNull() ?: 95
        val name = case.config["format"] ?: format
        val e = probe.encode(photo, format, quality) ?: return CaseOutcome(Judgement(CaseStatus.FAIL, Severity.P1, "$name could not be written", listOf("The encoder returned nothing"), emptyList(), emptyMap()))
        val psnr = e.decoded?.takeIf { it.size == photo.px.size }?.let { PixelStats.psnr(PixelStats.rmse(it, photo.px, photo.w, photo.h)) } ?: 0.0
        val j = Verdicts.export(name, e.bytes, e.encodeMs, e.decodeMs, psnr, lossless = format == "PNG" || format == "WEBP_LOSSLESS", quality = quality)
        val size = "Tried on a %d x %d photo".format(Locale.US, photo.w, photo.h)
        return CaseOutcome(j.copy(remarks = j.remarks + size), mapOf("encode" to e.encodeMs, "decode" to e.decodeMs))
    }
}
