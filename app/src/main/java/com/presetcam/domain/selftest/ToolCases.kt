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
import kotlin.math.abs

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

    /** Tools that change skin only, so nothing next to the face that isn't skin may move. */
    val SKIN_ONLY_TOOLS: Set<EditTool> = setOf(EditTool.SKIN_SMOOTH, EditTool.BLEMISHES, EditTool.SKIN_TONE, EditTool.REDNESS, EditTool.CONTOUR)

    /** How far past the face box the band beside the face reaches, as a share of the face's size. */
    const val BESIDE_FACE_REACH: Float = 0.25f

    /** Share (%) of non-skin pixels beside the face that may move: stray skin-coloured pixels in hair. */
    const val BESIDE_FACE_MAX_PCT: Double = 1.0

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
                when {
                    // The sample's skin is clean, so Acne gets planted spots on an enlarged face and
                    // is judged spot by spot.
                    tool == EditTool.BLEMISHES -> AcneCase.run(case, mode, renderer, pic)
                    // Likewise dark circles under both eyes for Under-eye.
                    tool == EditTool.DARK_CIRCLES -> UnderEyeCase.run(case, mode, renderer, pic)
                    // The other beauty tools each on a flaw of their own kind, or their own effect.
                    tool in BeautyCases.TOOLS -> BeautyCases.run(case, tool, mode, renderer, pic)
                    mode == ToolMode.MANUAL -> painted(case, tool, renderer, pic, cheekStroke(pic))
                    else -> portraitAuto(case, tool, renderer, pic)
                }
            }
            tool == EditTool.LENS_BLUR -> lensBlur(case, renderer, portrait ?: chart)
            tool.brushOnly -> painted(case, tool, renderer, scene ?: chart, spotStroke(scene ?: chart))
            tool.kind == ToolKind.AI -> whole(case, tool, renderer, scene ?: chart)
            // The chart is clean, so the noise and fringe tools get noise or fringes to remove first.
            mode == ToolMode.MANUAL -> {
                val src = when (tool) {
                    EditTool.NOISE_REDUCTION -> withNoise(chart, colour = false)
                    EditTool.COLOR_NOISE -> withNoise(chart, colour = true)
                    EditTool.DEFRINGE -> withFringes(chart)
                    else -> chart
                }
                painted(case, tool, renderer, src, leftHalfStroke(src))
            }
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
        val whole = PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h)
        // A tool for the eyes, teeth or nose changes a small part of the photo, so the change is
        // measured where the tool worked: the box around every pixel that moved.
        val worked = changedBox(r.pixels, pic)
        val change = worked?.let { PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h, rect = it) } ?: 0.0
        val workedShare = worked?.let { it.width.toDouble() * it.height / (pic.w.toDouble() * pic.h) } ?: 0.0
        // The top corners of the sample are background, far from the face.
        val corner = PixelRect(0, 0, pic.w / 5, pic.h / 6)
        val cornerChange = PixelStats.rmse(r.pixels, pic.px, pic.w, pic.h, rect = corner)
        // What is next to the face but not skin (wall, hair, collar): the 1.23.26 corner check
        // could not see Contour shading the wall beside his cheek (second review B1).
        val beside = besideFaceMovedPct(pic, r.pixels)
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        if (tool in SKIN_ONLY_TOOLS && beside > BESIDE_FACE_MAX_PCT) {
            problems += "%.1f%% of what is next to the face but not skin moved by more than %d levels: the tool reaches past the skin".format(Locale.US, beside, MOVED_LEVELS)
            status = CaseStatus.FAIL
        }
        if (change < VISIBLE_RMSE) {
            problems += "The face hardly changed (RMSE %.2f where it worked)".format(Locale.US, change)
            status = CaseStatus.FAIL
        }
        // Dec 25 run: Contour passed with one pixel moved, because the change was measured only
        // in the box of pixels that moved. A tool that works on the face moves a visible area.
        if (workedShare * 100 < MIN_WORKED_PCT) {
            problems += "Only %.3f%% of the photo changed by more than %d levels: under what anyone sees".format(Locale.US, workedShare * 100, MOVED_LEVELS)
            status = CaseStatus.FAIL
        }
        if (cornerChange > LEAK_RMSE) {
            problems += "The background away from the face changed too (RMSE %.2f)".format(Locale.US, cornerChange)
            if (status == CaseStatus.PASS) status = CaseStatus.WARN
        }
        if (whole > 25) {
            problems += "The change is very strong at the default setting (RMSE %.1f); check it looks natural".format(Locale.US, whole)
            if (status == CaseStatus.PASS) status = CaseStatus.WARN
        }
        val metrics = linkedMapOf("change" to change, "change_whole_photo" to whole, "worked_area_pct" to workedShare * 100, "background_change" to cornerChange, "beside_face_moved_pct" to beside, "faces" to r.faces.toDouble(), "render_ms" to r.millis.toDouble(), "render_ms_per_face" to r.millis.toDouble() / maxOf(1, r.faces))
        val actual = "%s at %d on %d face(s): change %.1f where it worked (%.1f%% of the photo), background %.2f, beside the face %.1f%% moved".format(Locale.US, tool.label, value, r.faces, change, workedShare * 100, cornerChange, beside)
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, actual, problems, listOfNotNull(backendRemark(r), r.note), metrics)
        return CaseOutcome(j, timings, listOf(Picture.strip("${case.id}_before_after", listOf(pic, pic.withPixels("after", r.pixels)), ImageCases.STRIP_HEIGHT)))
    }

    /**
     * Share (%) of the pixels in a band around the sample's face that are not skin and moved by
     * more than [MOVED_LEVELS]: the band runs from the face box out by [BESIDE_FACE_REACH] of the
     * face's width or height, where an outline that overshoots the cheek or jaw lands.
     */
    internal fun besideFaceMovedPct(pic: Picture, after: IntArray): Double {
        val f = SampleFace
        val l = f.LEFT * pic.w
        val t = f.TOP * pic.h
        val rt = f.RIGHT * pic.w
        val b = f.BOTTOM * pic.h
        val dx = (rt - l) * BESIDE_FACE_REACH
        val dy = (b - t) * BESIDE_FACE_REACH
        val outer = PixelRect((l - dx).toInt(), (t - dy).toInt(), (rt + dx).toInt(), (b + dy).toInt()).clampTo(pic.w, pic.h)
        val skin = PixelStats.skinMask(pic.px)
        var n = 0
        var moved = 0
        for (y in outer.top until outer.bottom) for (x in outer.left until outer.right) {
            if (x >= l && x < rt && y >= t && y < b) continue
            val i = y * pic.w + x
            if (skin[i]) continue
            n++
            val a = pic.px[i]
            val c = after[i]
            val d = maxOf(abs((a shr 16 and 255) - (c shr 16 and 255)), abs((a shr 8 and 255) - (c shr 8 and 255)), abs((a and 255) - (c and 255)))
            if (d > MOVED_LEVELS) moved++
        }
        return if (n == 0) 0.0 else moved * 100.0 / n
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
    /** Below this many levels on every channel a pixel counts as untouched (dither, rounding). */
    private const val MOVED_LEVELS = 3

    /** The least share of the photo, in percent, a face tool must visibly move (eyes alone are about 5%). */
    const val MIN_WORKED_PCT: Double = 0.5

    /** The box around every pixel of [after] that differs from [pic] by more than [MOVED_LEVELS]. */
    fun changedBox(after: IntArray, pic: Picture): PixelRect? {
        var l = pic.w
        var t = pic.h
        var r = -1
        var b = -1
        for (y in 0 until pic.h) for (x in 0 until pic.w) {
            val i = y * pic.w + x
            val p = after[i]
            val q = pic.px[i]
            val d = maxOf(
                kotlin.math.abs((p shr 16 and 0xFF) - (q shr 16 and 0xFF)),
                kotlin.math.abs((p shr 8 and 0xFF) - (q shr 8 and 0xFF)),
                kotlin.math.abs((p and 0xFF) - (q and 0xFF)),
            )
            if (d > MOVED_LEVELS) {
                if (x < l) l = x
                if (x > r) r = x
                if (y < t) t = y
                if (y > b) b = y
            }
        }
        return if (r < 0) null else PixelRect(l, t, r + 1, b + 1)
    }

    /** [pic] with grain: the same on every channel, or a different amount per channel for [colour]. */
    fun withNoise(pic: Picture, colour: Boolean): Picture {
        val rnd = java.util.Random(NOISE_SEED)
        val out = IntArray(pic.px.size) { i ->
            val c = pic.px[i]
            val n = (rnd.nextGaussian() * NOISE_LEVELS).toInt()
            fun ch(v: Int, k: Int): Int = (v + if (colour) (rnd.nextGaussian() * NOISE_LEVELS).toInt() * k else n).coerceIn(0, 255)
            (c and 0xFF000000.toInt()) or (ch(c shr 16 and 0xFF, 1) shl 16) or (ch(c shr 8 and 0xFF, -1) shl 8) or ch(c and 0xFF, 1)
        }
        return pic.withPixels("${pic.name}_noise", out)
    }

    /** [pic] with a purple fringe two pixels wide on the dark side of every strong edge. */
    fun withFringes(pic: Picture): Picture {
        val out = pic.px.copyOf()
        fun luma(c: Int): Int = ((c shr 16 and 0xFF) * 3 + (c shr 8 and 0xFF) * 6 + (c and 0xFF)) / 10
        for (y in 0 until pic.h) for (x in 2 until pic.w - 2) {
            val i = y * pic.w + x
            val d = luma(pic.px[i + 1]) - luma(pic.px[i - 1])
            if (kotlin.math.abs(d) < FRINGE_EDGE) continue
            val dark = if (d > 0) intArrayOf(i - 1, i - 2) else intArrayOf(i + 1, i + 2)
            for (j in dark) {
                val c = out[j]
                out[j] = (c and 0xFF000000.toInt()) or (((c shr 16 and 0xFF) + 70).coerceAtMost(255) shl 16) or ((c shr 8 and 0xFF) * 6 / 10 shl 8) or ((c and 0xFF) + 90).coerceAtMost(255)
            }
        }
        return pic.withPixels("${pic.name}_fringes", out)
    }

    private const val NOISE_SEED = 20261225L
    private const val NOISE_LEVELS = 14.0
    private const val FRINGE_EDGE = 90

    /** [pic] with six small red-brown spots across the middle of the face, as acne to remove. */
    /**
     * Where the face sits on the bundled portrait sample (the astronaut), as fractions of the
     * picture: the face's box, and points on the cheeks and forehead. The 1.23.2 phone run put
     * the acne spots and the manual stroke at the middle of the picture, which on this sample is
     * the black collar, so Acne found nothing to heal and the manual portrait cases were measured
     * on fabric instead of skin.
     */
    object SampleFace {
        const val LEFT = 0.36f
        const val TOP = 0.13f
        const val RIGHT = 0.54f
        const val BOTTOM = 0.36f

        /** Clean skin away from the eyes, nose and mouth: both cheeks, the forehead and the chin. */
        val SKIN_POINTS = listOf(
            0.381f to 0.250f, 0.393f to 0.272f, 0.497f to 0.250f,
            0.486f to 0.274f, 0.427f to 0.168f, 0.460f to 0.172f,
        )

        /** Eye centres (the pupils) and the eye width, measured on the sample. */
        const val LEFT_EYE_X = 0.3975f
        const val LEFT_EYE_Y = 0.1953f
        const val RIGHT_EYE_X = 0.4834f
        const val RIGHT_EYE_Y = 0.1992f
        const val EYE_WIDTH = 0.034f

        /** The left cheek, for a manual stroke. */
        const val CHEEK_X = 0.385f
        const val CHEEK_Y = 0.258f

        fun width(p: Picture): Float = (RIGHT - LEFT) * p.w
    }

    /** A short stroke over the left cheek of the portrait sample, for the manual portrait cases. */
    fun cheekStroke(p: Picture): Pair<Stroke, PixelRect> {
        val r = SampleFace.width(p) * 0.14f
        val cx = p.w * SampleFace.CHEEK_X
        val cy = p.h * SampleFace.CHEEK_Y
        val stroke = Stroke(listOf(BrushPoint(cx - r * 0.6f, cy - r * 0.4f), BrushPoint(cx, cy), BrushPoint(cx + r * 0.6f, cy + r * 0.4f)), r)
        val rect = PixelRect((cx - r).toInt(), (cy - r * 0.8f).toInt(), (cx + r).toInt(), (cy + r * 0.8f).toInt()).clampTo(p.w, p.h)
        return stroke to rect
    }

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

    /**
     * Dehaze +100 timings in ms on a [w] x [h] photo saved as a JPEG: "analysis" (the haze
     * analysis of the preview), "detect" (finding the JPEG block grid at full size), "full" (the
     * full-size develop with block smoothing), "full_no_blocks" (the same photo never compressed,
     * so no smoothing runs) and "preview" (a 1440 x 1080 develop). Empty where it can't be run.
     */
    suspend fun dehazeTimed(w: Int, h: Int): Map<String, Long> = emptyMap()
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
        CaseExec.ENGINE_LARGE -> if (case.params["dehaze"] == "true") dehaze(probe) else large(probe)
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

    /** ENG-06: Dehaze +100 at full size on a JPEG, step by step (1.23.28 supervisor's bar). */
    private suspend fun dehaze(probe: EngineProbe): CaseOutcome {
        val t = probe.dehazeTimed(4000, 3000)
        val full = t["full"] ?: return CaseOutcome(Verdicts.timing("Dehaze +100 at 12 MP", Double.NaN, 3000.0, 6000.0, Severity.P2))
        val j = Verdicts.timing("Dehaze +100 at 12 MP with JPEG block smoothing", full.toDouble(), 3000.0, 6000.0, Severity.P2)
        val smoothing = t["full_no_blocks"]?.let { full - it }
        val remarks = listOfNotNull(
            t["analysis"]?.let { "Haze analysis of the preview: $it ms" },
            t["detect"]?.let { "Finding the JPEG block grid at 12 MP: $it ms" },
            smoothing?.let { "Block smoothing and grid search add $it ms to the full-size develop" },
            t["preview"]?.let { "Preview develop at 1440 x 1080: $it ms" },
        )
        return CaseOutcome(
            j.copy(metrics = j.metrics + t.mapValues { it.value.toDouble() }, remarks = j.remarks + remarks),
            t,
        )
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
