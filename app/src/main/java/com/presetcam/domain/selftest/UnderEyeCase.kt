package com.presetcam.domain.selftest

import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.edit.ToolMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Under-eye (Dark circles) measured the way people use it: the portrait sample enlarged like a
 * phone photo, with a purple-brown shadow of a typical dark circle planted under each eye. The
 * shadow must be at least half gone at the default setting, and the eyes and the cheeks below
 * must stay as they were. A tool that only nudges the shadow, or does nothing, fails.
 */
object UnderEyeCase {
    /** Share of the shadow that must be gone, or the case fails. */
    const val MIN_REMOVED = 0.4

    /** Below this share the case warns: visible, but lighter than a person expects. */
    const val GOOD_REMOVED = 0.55

    /** Mean change of the eye openings and the cheeks below, in levels of 255, above which they were touched. */
    const val KEEP_WARN = 2.0
    const val KEEP_FAIL = 4.0

    /** Planted darkening at the middle of each circle, in levels of 255, per channel (blood and thin skin). */
    private val SHADOW = floatArrayOf(13f, 18f, 10f)

    data class Eye(val x: Float, val y: Float, val width: Float)

    /** Both eyes on a staged picture ([FaceStage]). */
    fun eyes(): List<Eye> {
        val f = ToolCases.SampleFace
        val w = f.EYE_WIDTH * FaceStage.SAMPLE * FaceStage.SCALE
        return listOf(Eye(FaceStage.x(f.LEFT_EYE_X), FaceStage.y(f.LEFT_EYE_Y), w), Eye(FaceStage.x(f.RIGHT_EYE_X), FaceStage.y(f.RIGHT_EYE_Y), w))
    }

    /** How strongly each pixel is in a dark circle, 0..1: a soft crescent under each eye, none on the eye. */
    fun shadow(p: Picture, eyes: List<Eye>): FloatArray {
        val out = FloatArray(p.w * p.h)
        for (e in eyes) {
            val cx = e.x
            val cy = e.y + 0.55f * e.width
            val rx = 0.62f * e.width
            val ry = 0.30f * e.width
            for (y in (cy - 3 * ry).toInt()..(cy + 3 * ry).toInt()) for (x in (cx - 2 * rx).toInt()..(cx + 2 * rx).toInt()) {
                if (x !in 0 until p.w || y !in 0 until p.h) continue
                val dx = (x - cx) / rx
                val dy = (y - cy) / ry
                var g = exp(-(dx * dx + dy * dy))
                // Nothing on the eye itself or above its lower lid.
                if (onEye(e, x, y)) g = 0f
                val i = y * p.w + x
                if (g > out[i]) out[i] = g
            }
        }
        return out
    }

    private fun onEye(e: Eye, x: Int, y: Int): Boolean {
        val dx = (x - e.x) / (0.6f * e.width)
        val dy = (y - e.y) / (0.28f * e.width)
        return dx * dx + dy * dy <= 1f || y < e.y
    }

    fun planted(clean: Picture, shadow: FloatArray): Picture {
        val out = IntArray(clean.px.size) { i ->
            val c = clean.px[i]
            val g = shadow[i]
            if (g <= 0f) c else {
                val r = ((c shr 16 and 0xFF) - SHADOW[0] * g).roundToInt().coerceIn(0, 255)
                val gg = ((c shr 8 and 0xFF) - SHADOW[1] * g).roundToInt().coerceIn(0, 255)
                val b = ((c and 0xFF) - SHADOW[2] * g).roundToInt().coerceIn(0, 255)
                (c and 0xFF000000.toInt()) or (r shl 16) or (gg shl 8) or b
            }
        }
        return clean.withPixels("${clean.name}_circles", out)
    }

    /** Mean signed difference from [clean] per channel over [mask], summed, in levels. */
    private fun away(px: IntArray, clean: Picture, mask: BooleanArray): Double {
        val d = DoubleArray(3)
        var n = 0
        for (i in mask.indices) {
            if (!mask[i]) continue
            val a = px[i]
            val c = clean.px[i]
            d[0] += (a shr 16 and 0xFF) - (c shr 16 and 0xFF)
            d[1] += (a shr 8 and 0xFF) - (c shr 8 and 0xFF)
            d[2] += (a and 0xFF) - (c and 0xFF)
            n++
        }
        return if (n == 0) 0.0 else d.sumOf { abs(it / n) }
    }

    private fun meanChange(px: IntArray, clean: Picture, mask: BooleanArray): Double {
        var sum = 0.0
        var n = 0
        for (i in mask.indices) {
            if (!mask[i]) continue
            val a = px[i]
            val c = clean.px[i]
            sum += (abs((a shr 16 and 0xFF) - (c shr 16 and 0xFF)) + abs((a shr 8 and 0xFF) - (c shr 8 and 0xFF)) + abs((a and 0xFF) - (c and 0xFF))) / 3.0
            n++
        }
        return if (n == 0) 0.0 else sum / n
    }

    /** The middle of the circle under [eye]: where the planted shadow is over half its depth. */
    fun core(p: Picture, shadow: FloatArray, eye: Eye): BooleanArray = BooleanArray(p.w * p.h) { i ->
        val x = i % p.w
        val y = i / p.w
        shadow[i] > 0.5f && abs(x - eye.x) < eye.width && y > eye.y
    }

    /** The eye opening, which must keep its lashes and whites. */
    fun opening(p: Picture, eye: Eye): BooleanArray = BooleanArray(p.w * p.h) { i ->
        val dx = (i % p.w - eye.x) / (0.45f * eye.width)
        val dy = (i / p.w - eye.y) / (0.18f * eye.width)
        dx * dx + dy * dy <= 1f
    }

    /** The cheek well below the circle, which must stay as it was. */
    fun cheek(p: Picture, eye: Eye): BooleanArray = BooleanArray(p.w * p.h) { i ->
        val dx = (i % p.w - eye.x) / (0.5f * eye.width)
        val dy = (i / p.w - (eye.y + 2.1f * eye.width)) / (0.25f * eye.width)
        dx * dx + dy * dy <= 1f
    }

    /** A stroke along each circle, the way a person paints under the eyes. */
    fun strokes(eyes: List<Eye>): List<Stroke> = eyes.map { e ->
        val y = e.y + 0.55f * e.width
        Stroke(listOf(BrushPoint(e.x - 0.55f * e.width, y), BrushPoint(e.x, y + 0.08f * e.width), BrushPoint(e.x + 0.55f * e.width, y)), 0.38f * e.width)
    }

    suspend fun run(case: TestCase, mode: ToolMode, renderer: ToolRenderer, portrait: Picture): CaseOutcome {
        val timings = linkedMapOf<String, Long>()
        val t0 = System.nanoTime()
        val clean = FaceStage.of(portrait)
        val eyes = eyes()
        val shadow = shadow(clean, eyes)
        val planted = planted(clean, shadow)
        timings["prepare"] = (System.nanoTime() - t0) / 1_000_000
        val tool = EditTool.DARK_CIRCLES
        val step = if (mode == ToolMode.MANUAL) EditStep(tool, tool.defaultIntensity, mode = ToolMode.MANUAL, strokes = strokes(eyes)) else EditStep(tool, tool.defaultIntensity)
        val t1 = System.nanoTime()
        val r = renderer.render(planted, listOf(step))
        timings["render"] = (System.nanoTime() - t1) / 1_000_000
        val images = { after: IntArray -> listOf(tiles(case, clean, planted, after, eyes)) }
        if (!r.applied) {
            val why = r.note ?: "no reason given"
            val j = Judgement(CaseStatus.FAIL, case.severity, "Under-eye was left out by the editor: $why", listOf(why), emptyList(), mapOf("faces" to r.faces.toDouble()))
            return CaseOutcome(j, timings, images(planted.px))
        }
        val removed = eyes.map { e -> val m = core(clean, shadow, e); 1.0 - away(r.pixels, clean, m) / away(planted.px, clean, m).coerceAtLeast(1e-6) }
        val eyeChange = eyes.map { meanChange(r.pixels, clean, opening(clean, it)) }
        val cheekChange = eyes.map { meanChange(r.pixels, clean, cheek(clean, it)) }
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        fun worse(s: CaseStatus) {
            if (s.ordinal > status.ordinal) status = s
        }
        val side = listOf("left", "right")
        removed.forEachIndexed { k, v ->
            when {
                v < MIN_REMOVED -> {
                    problems += "Only %.0f%% of the %s dark circle was lifted".format(Locale.US, v * 100, side[k])
                    worse(CaseStatus.FAIL)
                }
                v < GOOD_REMOVED -> {
                    problems += "The %s dark circle was lifted %.0f%%, lighter than people expect at the default".format(Locale.US, side[k], v * 100)
                    worse(CaseStatus.WARN)
                }
            }
        }
        (eyeChange.indices).forEach { k ->
            if (eyeChange[k] > KEEP_WARN) {
                problems += "The %s eye itself changed by %.1f levels".format(Locale.US, side[k], eyeChange[k])
                worse(if (eyeChange[k] > KEEP_FAIL) CaseStatus.FAIL else CaseStatus.WARN)
            }
            if (cheekChange[k] > KEEP_WARN) {
                problems += "The %s cheek below the circle changed by %.1f levels".format(Locale.US, side[k], cheekChange[k])
                worse(if (cheekChange[k] > KEEP_FAIL) CaseStatus.FAIL else CaseStatus.WARN)
            }
        }
        val metrics = linkedMapOf(
            "left_removed_pct" to removed[0] * 100,
            "right_removed_pct" to removed[1] * 100,
            "eye_change_max_levels" to eyeChange.max(),
            "cheek_change_max_levels" to cheekChange.max(),
            "eye_width_px" to eyes.first().width.toDouble(),
            "faces" to r.faces.toDouble(),
            "render_ms" to r.millis.toDouble(),
        )
        val how = if (mode == ToolMode.MANUAL) "painted under both eyes" else "at %d".format(Locale.US, tool.defaultIntensity)
        val actual = "Under-eye %s: dark circles %.0f%% and %.0f%% lifted, eyes changed %.1f levels, cheeks %.1f".format(
            Locale.US, how, removed[0] * 100, removed[1] * 100, eyeChange.max(), cheekChange.max(),
        )
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, actual, problems, listOfNotNull("Ran on ${r.backend ?: "the editor"} in ${r.millis} ms", r.note), metrics)
        return CaseOutcome(j, timings, images(r.pixels))
    }

    /** Both eyes side by side: without circles, with them, after the tool. */
    fun tiles(case: TestCase, clean: Picture, planted: Picture, after: IntArray, eyes: List<Eye>): Picture {
        val e = eyes.first()
        val left = (eyes.minOf { it.x } - 1.2f * e.width).toInt().coerceAtLeast(0)
        val right = (eyes.maxOf { it.x } + 1.2f * e.width).toInt().coerceAtMost(clean.w)
        val top = (eyes.minOf { it.y } - 0.8f * e.width).toInt().coerceAtLeast(0)
        val bottom = (eyes.maxOf { it.y } + 2.6f * e.width).toInt().coerceAtMost(clean.h)
        fun crop(name: String, px: IntArray): Picture {
            val w = right - left
            val h = bottom - top
            return Picture(name, IntArray(w * h) { i -> px[(top + i / w) * clean.w + left + i % w] }, w, h)
        }
        val rows = listOf(crop("clean", clean.px), crop("circles", planted.px), crop("after", after))
        val w = rows.first().w
        val h = rows.sumOf { it.h } + 4 * (rows.size - 1)
        val out = IntArray(w * h) { 0xFF161616.toInt() }
        var y0 = 0
        rows.forEach { p ->
            System.arraycopy(p.px, 0, out, y0 * w, p.px.size)
            y0 += p.h + 4
        }
        return Picture("${case.id}_clean_circles_after", out, w, h)
    }
}
