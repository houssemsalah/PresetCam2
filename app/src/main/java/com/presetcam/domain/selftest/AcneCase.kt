package com.presetcam.domain.selftest

import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.edit.ToolMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Acne measured the way people use it. The portrait sample is enlarged four times, so the face is
 * about 370 px wide like a face in a phone photo, and six red spots of pimple size are planted on
 * clean skin at known places. Each spot must be mostly gone, and the skin around it, the nostril
 * and the smile line kept. A tool that finds nothing, or only lightens the spots a little, fails.
 *
 * The same planting and the same measures are used by the unit test on the real healer, so a pass
 * here means what that test means.
 */
object AcneCase {
    /** How much the 512 px sample is enlarged. */
    const val SCALE = 4

    /** Spot radius as a share of the face width: a small pimple. */
    const val SPOT_SHARE = 0.012f

    /** Below this share removed, a spot counts as left in place (fail). */
    const val MIN_REMOVED = 0.5

    /** At least [GOOD_COUNT] spots must be this far gone. */
    const val GOOD_REMOVED = 0.7
    const val GOOD_COUNT = 4

    /** Mean change around a spot, in levels of 255, above which the skin around it was damaged. */
    const val DAMAGE_WARN = 2.0
    const val DAMAGE_FAIL = 4.0

    /** Planted spots, in the enlarged picture's pixels. */
    data class Spot(val x: Float, val y: Float, val r: Float)

    /** [p] enlarged [k] times with Catmull-Rom bicubic filtering, like a phone photo of the face. */
    fun enlarged(p: Picture, k: Int): Picture {
        val w = p.w * k
        val h = p.h * k
        val out = IntArray(w * h)
        // Separable: rows first into float planes, then columns.
        val rows = Array(3) { FloatArray(w * p.h) }
        val weights = FloatArray(4)
        for (x in 0 until w) {
            val sx = (x + 0.5f) / k - 0.5f
            val x0 = floor(sx).toInt()
            cubic(sx - x0, weights)
            for (y in 0 until p.h) {
                var r = 0f
                var g = 0f
                var b = 0f
                for (t in 0..3) {
                    val c = p.px[y * p.w + (x0 - 1 + t).coerceIn(0, p.w - 1)]
                    r += weights[t] * (c shr 16 and 0xFF)
                    g += weights[t] * (c shr 8 and 0xFF)
                    b += weights[t] * (c and 0xFF)
                }
                rows[0][y * w + x] = r
                rows[1][y * w + x] = g
                rows[2][y * w + x] = b
            }
        }
        for (y in 0 until h) {
            val sy = (y + 0.5f) / k - 0.5f
            val y0 = floor(sy).toInt()
            cubic(sy - y0, weights)
            for (x in 0 until w) {
                val ch = IntArray(3)
                for (c in 0..2) {
                    var v = 0f
                    for (t in 0..3) v += weights[t] * rows[c][(y0 - 1 + t).coerceIn(0, p.h - 1) * w + x]
                    ch[c] = v.roundToInt().coerceIn(0, 255)
                }
                out[y * w + x] = (0xFF shl 24) or (ch[0] shl 16) or (ch[1] shl 8) or ch[2]
            }
        }
        return Picture("${p.name}_x$k", out, w, h)
    }

    private fun cubic(t: Float, out: FloatArray) {
        val t2 = t * t
        val t3 = t2 * t
        out[0] = 0.5f * (-t3 + 2 * t2 - t)
        out[1] = 0.5f * (3 * t3 - 5 * t2 + 2)
        out[2] = 0.5f * (-3 * t3 + 4 * t2 + t)
        out[3] = 0.5f * (t3 - t2)
    }

    /** The six spot places on the enlarged sample, sized [SPOT_SHARE] of the face. */
    fun spots(p: Picture): List<Spot> {
        val r = ToolCases.SampleFace.width(p) * SPOT_SHARE
        return ToolCases.SampleFace.SKIN_POINTS.map { (fx, fy) -> Spot(p.w * fx, p.h * fy, r) }
    }

    /**
     * [clean] with red, slightly dark spots at [spots], like inflamed pimples: redness falls off
     * smoothly from the middle, green and blue drop more than red rises (haemoglobin).
     */
    fun planted(clean: Picture, spots: List<Spot>): Picture {
        val out = clean.px.copyOf()
        for (s in spots) {
            val reach = 3 * s.r
            for (y in (s.y - reach).toInt()..(s.y + reach).toInt()) for (x in (s.x - reach).toInt()..(s.x + reach).toInt()) {
                if (x !in 0 until clean.w || y !in 0 until clean.h) continue
                val g = exp(-((x - s.x) * (x - s.x) + (y - s.y) * (y - s.y)) / (s.r * s.r)) * 0.8f
                val i = y * clean.w + x
                val c = out[i]
                val r = ((c shr 16 and 0xFF) + 0.03f * 255 * g).roundToInt().coerceIn(0, 255)
                val gg = ((c shr 8 and 0xFF) - 0.14f * 255 * g).roundToInt().coerceIn(0, 255)
                val b = ((c and 0xFF) - 0.10f * 255 * g).roundToInt().coerceIn(0, 255)
                out[i] = (c and 0xFF000000.toInt()) or (r shl 16) or (gg shl 8) or b
            }
        }
        return clean.withPixels("${clean.name}_spots", out)
    }

    /**
     * How far the middle of [s] is, on average, from the same place on [clean]: the mean signed
     * difference per channel over 0.8 of the radius, summed. Means and not pixel by pixel, because
     * healing brings in pore texture from nearby skin, which is right though its pixels differ.
     */
    fun away(px: IntArray, clean: Picture, s: Spot): Double {
        val d = DoubleArray(3)
        var n = 0
        for (y in (s.y - s.r).toInt()..(s.y + s.r).toInt()) for (x in (s.x - s.r).toInt()..(s.x + s.r).toInt()) {
            if (x !in 0 until clean.w || y !in 0 until clean.h) continue
            if (hypot(x - s.x, y - s.y) > 0.8f * s.r) continue
            val i = y * clean.w + x
            val a = px[i]
            val c = clean.px[i]
            d[0] += (a shr 16 and 0xFF) - (c shr 16 and 0xFF)
            d[1] += (a shr 8 and 0xFF) - (c shr 8 and 0xFF)
            d[2] += (a and 0xFF) - (c and 0xFF)
            n++
        }
        return if (n == 0) 0.0 else d.sumOf { abs(it / n) }
    }

    /** The share of spot [s] that is gone in [after], from 0 (as planted) to 1 (as the clean skin). */
    fun removed(after: IntArray, spotted: Picture, clean: Picture, s: Spot): Double {
        val before = away(spotted.px, clean, s)
        return if (before <= 0.0) 1.0 else 1.0 - away(after, clean, s) / before
    }

    /** Mean change from [clean] over the square 8 spot radii wide around [s], in levels of 255. */
    fun damage(after: IntArray, clean: Picture, s: Spot): Double {
        val half = 4 * s.r
        var sum = 0.0
        var n = 0
        for (y in (s.y - half).toInt()..(s.y + half).toInt()) for (x in (s.x - half).toInt()..(s.x + half).toInt()) {
            if (x !in 0 until clean.w || y !in 0 until clean.h) continue
            val i = y * clean.w + x
            val a = after[i]
            val c = clean.px[i]
            sum += (abs((a shr 16 and 0xFF) - (c shr 16 and 0xFF)) + abs((a shr 8 and 0xFF) - (c shr 8 and 0xFF)) + abs((a and 0xFF) - (c and 0xFF))) / 3.0
            n++
        }
        return if (n == 0) 0.0 else sum / n
    }

    /** One tap on each spot with a brush a little wider than it, the way a person clears one. */
    fun dabs(spots: List<Spot>): List<Stroke> = spots.map { Stroke(listOf(BrushPoint(it.x, it.y)), it.r * DAB_RADIUS) }

    /** Brush radius for a tap, in spot radii. */
    private const val DAB_RADIUS = 2.5f

    /** Runs Acne in [mode] on the enlarged sample made from [portrait] and judges every spot. */
    suspend fun run(case: TestCase, mode: ToolMode, renderer: ToolRenderer, portrait: Picture): CaseOutcome {
        val timings = linkedMapOf<String, Long>()
        val t0 = System.nanoTime()
        val clean = enlarged(portrait, SCALE)
        val spots = spots(clean)
        val spotted = planted(clean, spots)
        timings["prepare"] = (System.nanoTime() - t0) / 1_000_000
        val tool = EditTool.BLEMISHES
        val step = if (mode == ToolMode.MANUAL) EditStep(tool, tool.defaultIntensity, mode = ToolMode.MANUAL, strokes = dabs(spots)) else EditStep(tool, tool.defaultIntensity)
        val t1 = System.nanoTime()
        val r = renderer.render(spotted, listOf(step))
        timings["render"] = (System.nanoTime() - t1) / 1_000_000
        if (!r.applied) {
            val noFace = r.faces == 0 && mode == ToolMode.AUTO
            val why = r.note ?: "no reason given"
            val j = Judgement(CaseStatus.FAIL, case.severity, if (noFace) "No face was found on the enlarged portrait, so Acne did nothing" else "Acne was left out by the editor: $why", listOf(why), emptyList(), mapOf("faces" to r.faces.toDouble()))
            return CaseOutcome(j, timings, listOf(tiles(case, clean, spotted, spotted.px, spots)))
        }
        val removed = spots.map { removed(r.pixels, spotted, clean, it) }
        val damage = spots.map { damage(r.pixels, clean, it) }
        // Away from the face: the top corners are background.
        val corner = PixelRect(0, 0, clean.w / 5, clean.h / 6)
        val background = PixelStats.rmse(r.pixels, spotted.px, clean.w, clean.h, rect = corner)
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        fun worse(s: CaseStatus) {
            if (s.ordinal > status.ordinal) status = s
        }
        val left = removed.indices.filter { removed[it] < MIN_REMOVED }
        if (left.isNotEmpty()) {
            problems += "%d of %d spots were left in place (%s removed)".format(Locale.US, left.size, spots.size, left.joinToString { "spot ${it + 1}: %.0f%%".format(Locale.US, removed[it] * 100) })
            worse(CaseStatus.FAIL)
        }
        if (removed.count { it >= GOOD_REMOVED } < GOOD_COUNT && left.isEmpty()) {
            problems += "Fewer than %d spots were cleared well (%.0f%% or more removed)".format(Locale.US, GOOD_COUNT, GOOD_REMOVED * 100)
            worse(CaseStatus.WARN)
        }
        val hurt = damage.indices.filter { damage[it] > DAMAGE_WARN }
        if (hurt.isNotEmpty()) {
            problems += "The skin around %s changed by %s levels on average".format(Locale.US, hurt.joinToString { "spot ${it + 1}" }, hurt.joinToString { "%.1f".format(Locale.US, damage[it]) })
            worse(if (hurt.any { damage[it] > DAMAGE_FAIL }) CaseStatus.FAIL else CaseStatus.WARN)
        }
        if (background > LEAK_RMSE) {
            problems += "The background away from the face changed too (RMSE %.2f)".format(Locale.US, background)
            worse(CaseStatus.WARN)
        }
        val metrics = linkedMapOf<String, Double>(
            "spots_planted" to spots.size.toDouble(),
            "spot_radius_px" to spots.first().r.toDouble(),
            "removed_min_pct" to removed.min() * 100,
            "removed_mean_pct" to removed.average() * 100,
            "damage_max_levels" to damage.max(),
            "background_change" to background,
            "faces" to r.faces.toDouble(),
            "render_ms" to r.millis.toDouble(),
        )
        removed.forEachIndexed { k, v -> metrics["spot${k + 1}_removed_pct"] = v * 100 }
        val how = if (mode == ToolMode.MANUAL) "tapped on each spot" else "at %d".format(Locale.US, tool.defaultIntensity)
        val actual = "Acne %s on a %d px face: %.0f%%-%.0f%% of each of %d spots removed (mean %.0f%%), skin around them changed at most %.1f levels".format(
            Locale.US, how, ToolCases.SampleFace.width(clean).roundToInt(), removed.min() * 100, removed.max() * 100, spots.size, removed.average() * 100, damage.max(),
        )
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, actual, problems, listOfNotNull("Ran on ${r.backend ?: "the editor"} in ${r.millis} ms", r.note), metrics)
        return CaseOutcome(j, timings, listOf(tiles(case, clean, spotted, r.pixels, spots)))
    }

    private const val LEAK_RMSE = ToolCases.LEAK_RMSE

    /** One row per spot: without spots, with the spot, after Acne, each tile 8 radii wide, enlarged. */
    fun tiles(case: TestCase, clean: Picture, spotted: Picture, after: IntArray, spots: List<Spot>): Picture {
        val side = max(8, (8 * spots.first().r).roundToInt())
        val zoom = max(1, min(4, TILE_PX / side))
        val tile = side * zoom
        val gap = 4
        val w = tile * 3 + gap * 2
        val h = tile * spots.size + gap * (spots.size - 1)
        val out = IntArray(w * h) { 0xFF161616.toInt() }
        val sources = listOf(clean.px, spotted.px, after)
        spots.forEachIndexed { row, s ->
            val left = s.x.toInt() - side / 2
            val top = s.y.toInt() - side / 2
            sources.forEachIndexed { col, px ->
                for (y in 0 until tile) for (x in 0 until tile) {
                    val sx = (left + x / zoom).coerceIn(0, clean.w - 1)
                    val sy = (top + y / zoom).coerceIn(0, clean.h - 1)
                    out[(row * (tile + gap) + y) * w + col * (tile + gap) + x] = px[sy * clean.w + sx]
                }
            }
        }
        return Picture("${case.id}_clean_spots_after", out, w, h)
    }

    private const val TILE_PX = 140
}
