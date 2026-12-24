package com.presetcam.domain.selftest

import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.PresetCompatibility
import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopCpu
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A picture as packed ARGB pixels, row by row. */
class Picture(val name: String, val px: IntArray, val w: Int, val h: Int) {
    init {
        require(px.size >= w * h) { "Picture $name holds fewer than $w x $h pixels" }
    }

    fun withPixels(name: String, pixels: IntArray): Picture = Picture(name, pixels, w, h)

    /** A box-filtered copy [height] pixels high, for strips in the report. */
    fun scaledToHeight(height: Int): Picture {
        if (height >= h) return this
        val width = max(1, (w.toLong() * height / h).toInt())
        val out = IntArray(width * height)
        for (y in 0 until height) {
            val y0 = y * h / height
            val y1 = max(y0 + 1, (y + 1) * h / height)
            for (x in 0 until width) {
                val x0 = x * w / width
                val x1 = max(x0 + 1, (x + 1) * w / width)
                var r = 0L
                var g = 0L
                var b = 0L
                var n = 0
                for (yy in y0 until min(y1, h)) for (xx in x0 until min(x1, w)) {
                    val c = px[yy * w + xx]
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                    n++
                }
                out[y * width + x] = (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
            }
        }
        return Picture(name, out, width, height)
    }

    companion object {
        /** [parts] side by side at [height] pixels, with a 4 px dark gap between them. */
        fun strip(name: String, parts: List<Picture>, height: Int): Picture {
            val scaled = parts.map { it.scaledToHeight(height) }
            val gap = 4
            val width = scaled.sumOf { it.w } + gap * (scaled.size - 1).coerceAtLeast(0)
            val h = scaled.maxOfOrNull { it.h } ?: height
            val out = IntArray(max(1, width) * h) { 0xFF161616.toInt() }
            var left = 0
            scaled.forEach { p ->
                for (y in 0 until p.h) System.arraycopy(p.px, y * p.w, out, y * width + left, p.w)
                left += p.w + gap
            }
            return Picture(name, out, max(1, width), h)
        }
    }
}

/** Develops a picture with editor settings: the phone's GPU engine, or the reference one. */
interface PictureDeveloper {
    val name: String
    val isReference: Boolean get() = false
    suspend fun develop(source: Picture, settings: DevelopSettings): IntArray
}

/** The Kotlin reference of the develop engine, the one the GPU is checked against. */
object ReferenceDeveloper : PictureDeveloper {
    override val name: String = "Reference (CPU)"
    override val isReference: Boolean = true

    override suspend fun develop(source: Picture, settings: DevelopSettings): IntArray {
        val out = IntArray(source.w * source.h)
        val frame = DevelopFrame(1f, source.w.toFloat(), source.h.toFloat())
        DevelopCpu.develop(source.px, source.w, source.h, 0, 0, DevelopUniforms(settings, frame), DevelopAnalysis.of(source.px, source.w, source.h), out)
        return out
    }
}

/** What a case found: the verdict, timings, and pictures for the report. */
data class CaseOutcome(
    val judgement: Judgement,
    val timingsMs: Map<String, Long> = emptyMap(),
    val images: List<Picture> = emptyList(),
    /** Pictures already saved in the run folder (camera photos), relative to it. */
    val savedImages: List<String> = emptyList(),
) {
    fun toResult(case: TestCase, startedAt: Long, durationMs: Long, imagePaths: List<String>): CaseResult {
        val j = judgement
        val severity = when (j.status) {
            CaseStatus.PASS, CaseStatus.SKIP -> null
            else -> j.severity ?: case.severity
        }
        return CaseResult(
            id = case.id,
            status = j.status,
            actual = j.actual,
            severity = severity,
            metrics = j.metrics.filterValues { it.isFinite() },
            timingsMs = timingsMs,
            problems = j.problems,
            remarks = j.remarks,
            images = imagePaths,
            startedAt = startedAt,
            durationMs = durationMs,
        )
    }

    companion object {
        fun skip(actual: String, remark: String): CaseOutcome =
            CaseOutcome(Judgement(CaseStatus.SKIP, null, actual, emptyList(), listOf(remark), emptyMap()))

        fun error(what: String, e: Throwable): CaseOutcome =
            CaseOutcome(Judgement(CaseStatus.ERROR, Severity.P1, "$what stopped with an error", listOf("${e::class.simpleName}: ${e.message ?: "no message"}"), emptyList(), emptyMap()))
    }
}

/**
 * The self-test's picture cases that run on plain pixels: editor sliders and their combinations,
 * looks, preset colours and preset settings. The phone passes its own GPU engine; the unit tests
 * pass the reference one.
 */
object ImageCases {
    /** Height of the strips saved in the report. */
    const val STRIP_HEIGHT: Int = 160

    /** Below this the GPU and the reference disagree visibly. */
    const val GPU_MATCH_DB: Double = 30.0

    /** The grain seed the camera's photo path uses, so a look's grain matches a taken photo's. */
    private const val SEED = 7.31f

    suspend fun developParam(case: TestCase, engine: PictureDeveloper, chart: Picture): CaseOutcome {
        val p = DevelopParam.valueOf(case.params.getValue("param"))
        val e = SliderChecks.expectation(p)
        val v = SliderChecks.values(p)
        val base = e.context.entries.fold(DevelopSettings()) { s, (k, value) -> s.with(k, value) }
        val timings = linkedMapOf<String, Long>()
        suspend fun run(label: String, s: DevelopSettings): IntArray {
            val t = System.nanoTime()
            val out = engine.develop(chart, s)
            timings[label] = (System.nanoTime() - t) / 1_000_000
            return out
        }
        val src = run("render_default", base)
        val low = run("render_low", base.with(p, v.low))
        val mid = run("render_mid", base.with(p, v.mid))
        val high = run("render_high", base.with(p, v.high))
        var j = SliderChecks.judge(p.label, e, src, low, mid, high, chart.w, chart.h)
        if (!engine.isReference) j = withReferenceMatch(j, chart, base.with(p, v.high), high)
        val strip = Picture.strip(
            "${case.id}_low_mid_high",
            listOf(chart.withPixels("low", low), chart.withPixels("mid", mid), chart.withPixels("high", high)),
            STRIP_HEIGHT,
        )
        val values = "Tried at %s, %s and %s".format(Locale.US, num(v.low), num(v.mid), num(v.high))
        return CaseOutcome(j.copy(remarks = j.remarks + values), timings, listOf(strip))
    }

    suspend fun developCombo(case: TestCase, engine: PictureDeveloper, chart: Picture, samples: List<Picture>): CaseOutcome {
        val (name, changes) = FullTestPlan.COMBOS[case.params.getValue("combo").toInt()]
        val settings = DevelopSettings().with(changes)
        val timings = linkedMapOf<String, Long>()
        val parts = mutableListOf<Pair<String, Judgement>>()
        val outs = mutableListOf<Picture>()
        (listOf(chart) + samples).forEach { pic ->
            val t = System.nanoTime()
            val out = engine.develop(pic, settings)
            timings["render_${pic.name}"] = (System.nanoTime() - t) / 1_000_000
            parts += pic.name to GradeChecks.judge(pic.name, pic.px, out, pic.w, pic.h, mustChange = true, chart = pic === chart)
            outs += pic.withPixels(pic.name, out)
        }
        var j = GradeChecks.merge(name, parts)
        if (!engine.isReference) j = withReferenceMatch(j, chart, settings, outs.first().px)
        val settingsText = changes.entries.joinToString(", ") { (k, value) -> "${k.label} ${num(value)}" }
        return CaseOutcome(j.copy(remarks = j.remarks + "Settings: $settingsText"), timings, listOf(Picture.strip("${case.id}_results", outs, STRIP_HEIGHT)))
    }

    fun look(case: TestCase, chart: Picture, samples: List<Picture>): CaseOutcome {
        val look = Look.valueOf(case.params.getValue("look"))
        val grade = GradeParams.combine(look, FilterSettings(intensity = 1f), protectSkin = false)
        return graded(case, look.label, grade, chart, samples, mustChange = !grade.isIdentity, mono = GradeChecks.isMono(look))
            .let { o -> if (grade.isIdentity) o.copy(judgement = o.judgement.copy(remarks = o.judgement.remarks + "This look is meant to leave the colours as they are")) else o }
    }

    fun presetRender(case: TestCase, chart: Picture, samples: List<Picture>, protectSkin: Boolean): CaseOutcome {
        val preset = preset(case)
        val grade = FilterSupport.grade(preset, protectSkin)
        val o = graded(case, preset.name, grade, chart, samples, mustChange = false, mono = GradeChecks.isMono(preset.look))
        val extra = buildList {
            if (grade.isIdentity) add("No colour grade: the preset keeps the camera's own colours")
            add("Look ${preset.look.label}, filter strength ${num(preset.filter.intensity * 100)}%, skin protection ${if (protectSkin) "on" else "off"}")
        }
        return o.copy(judgement = o.judgement.copy(remarks = o.judgement.remarks + extra))
    }

    /**
     * A built-in preset must never contradict itself; what this phone adjusts is listed, since the
     * preset still works. [caps] is null when the camera hasn't opened yet: only the conflicts are checked.
     */
    fun presetCheck(case: TestCase, caps: CameraCapabilities?, describe: (PlanWarning) -> String): CaseOutcome {
        val preset = preset(case)
        val t = System.nanoTime()
        val report = PresetCompatibility.check(preset, caps)
        val ms = (System.nanoTime() - t) / 1_000_000
        val problems = report.conflicts.map { it.text }
        val adjust = report.adjustments.map { "This phone adjusts: ${describe(it)}" }
        val remarks = adjust + listOfNotNull(if (caps == null) "The camera's details weren't available, so only the preset's own settings were checked" else null)
        val status = if (problems.isNotEmpty()) CaseStatus.FAIL else CaseStatus.PASS
        val actual = when {
            problems.isNotEmpty() -> "${preset.name}: ${problems.size} conflicting setting${if (problems.size == 1) "" else "s"}"
            adjust.isNotEmpty() -> "${preset.name}: works, with ${adjust.size} adjustment${if (adjust.size == 1) "" else "s"} for this phone"
            else -> "${preset.name}: every setting works on this phone"
        }
        val metrics = mapOf("conflicts" to problems.size.toDouble(), "adjustments" to adjust.size.toDouble())
        return CaseOutcome(Judgement(status, if (problems.isEmpty()) null else Severity.P1, actual, problems, remarks, metrics), mapOf("check" to ms))
    }

    private fun graded(case: TestCase, what: String, grade: GradeParams, chart: Picture, samples: List<Picture>, mustChange: Boolean, mono: Boolean): CaseOutcome {
        val timings = linkedMapOf<String, Long>()
        val parts = mutableListOf<Pair<String, Judgement>>()
        val outs = mutableListOf<Picture>()
        (listOf(chart) + samples).forEach { pic ->
            val out = pic.px.copyOf(pic.w * pic.h)
            val t = System.nanoTime()
            if (!grade.isIdentity) GradeCpu.apply(out, pic.w, pic.h, 0, pic.h, grade, SEED)
            timings["render_${pic.name}"] = (System.nanoTime() - t) / 1_000_000
            parts += pic.name to GradeChecks.judge(pic.name, pic.px, out, pic.w, pic.h, mustChange, chart = pic === chart, mono = mono)
            outs += pic.withPixels(pic.name, out)
        }
        val j = GradeChecks.merge(what, parts)
        val mpPerSec = samples.sumOf { it.w.toLong() * it.h }.toDouble() / 1e6 /
            (samples.sumOf { timings["render_${it.name}"] ?: 0L }.coerceAtLeast(1) / 1000.0)
        val metrics = j.metrics + ("speed_mp_per_s" to mpPerSec)
        return CaseOutcome(j.copy(metrics = metrics), timings, listOf(Picture.strip("${case.id}_results", outs, STRIP_HEIGHT)))
    }

    private suspend fun withReferenceMatch(j: Judgement, chart: Picture, settings: DevelopSettings, phone: IntArray): Judgement {
        val ref = ReferenceDeveloper.develop(chart, settings)
        val db = PixelStats.psnr(PixelStats.rmse(ref, phone, chart.w, chart.h))
        val metrics = j.metrics + ("gpu_vs_reference_psnr_db" to db)
        if (db >= GPU_MATCH_DB) return j.copy(metrics = metrics)
        val status = if (j.status == CaseStatus.FAIL || j.status == CaseStatus.ERROR) j.status else CaseStatus.WARN
        val problem = "The phone's result differs from the reference engine (%.1f dB)".format(Locale.US, db)
        return j.copy(status = status, severity = j.severity ?: Severity.P2, problems = j.problems + problem, metrics = metrics)
    }

    private fun preset(case: TestCase): CameraPreset {
        val id = case.params.getValue("preset")
        return DefaultPresets.ALL.first { it.id == id }
    }

    private fun num(v: Float): String = if (v == v.roundToInt().toFloat()) v.roundToInt().toString() else "%.2f".format(Locale.US, v)
}
