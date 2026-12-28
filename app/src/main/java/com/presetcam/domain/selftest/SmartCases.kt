package com.presetcam.domain.selftest

import com.presetcam.domain.scene.FaceHint
import com.presetcam.domain.scene.LumaFrame
import com.presetcam.domain.scene.SceneLabelHit
import com.presetcam.domain.scene.SceneRecognizer
import com.presetcam.domain.scene.SceneTaxonomy
import com.presetcam.domain.scene.SmartScene
import com.presetcam.domain.scene.TemplateTracker
import com.presetcam.domain.scene.TrackBox
import com.presetcam.domain.scene.TrackState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Self-test cases for the smart camera (R 1.23.9): how fast and how closely the tracking box
 * follows a moving subject, and how often scene suggestions are right or wrong.
 *
 * Tracking runs on made-up frames with a textured subject moving over a textured background, at
 * the size the app tracks (160 px wide). Scene suggestions run the phone's own labeller on sample
 * photos with a known scene and on ordinary scenes that must make no suggestion (floor tiles with
 * a comb on them, a plain wall, wood, cloth, patterned tiles).
 */
object SmartCases {

    // ------------------------------------------------------------------------------------- tracking

    /** [speed]: share of the frame width the subject moves each frame (at 30 frames a second). */
    data class TrackRun(val msMedian: Double, val msP95: Double, val meanError: Double, val maxError: Double, val lostAt: Int?, val frames: Int)

    fun trackRun(speed: Float, frames: Int = 90, seed: Int = 7): TrackRun {
        val w = 160
        val h = 213
        val rnd = Random(seed)
        val background = FloatArray(w * h) { 0.35f + 0.3f * rnd.nextFloat() }
        // Smooth the background a little so it looks like a real scene, not pure noise.
        val bg = blur(background, w, h)
        val side = 26
        val subject = FloatArray(side * side) { i -> val x = i % side; val y = i / side; 0.15f + 0.7f * ((x / 4 + y / 4) % 2) * (0.6f + 0.4f * rnd.nextFloat()) }
        fun frame(t: Int): Pair<LumaFrame, Pair<Float, Float>> {
            // A Lissajous path keeps the subject inside the frame and changes direction now and then.
            val cx = w / 2f + (w * 0.32f) * sin(t * speed * 6.2f / 0.64f * 0.5f).toFloat()
            val cy = h / 2f + (h * 0.28f) * cos(t * speed * 6.2f / 0.56f * 0.35f).toFloat()
            val data = bg.copyOf()
            val x0 = (cx - side / 2f).roundToInt()
            val y0 = (cy - side / 2f).roundToInt()
            for (j in 0 until side) for (i in 0 until side) {
                val x = x0 + i
                val y = y0 + j
                if (x in 0 until w && y in 0 until h) data[y * w + x] = subject[j * side + i]
            }
            return LumaFrame(w, h, data) to (cx to cy)
        }
        val tracker = TemplateTracker()
        val (first, c0) = frame(0)
        tracker.start(first, TrackBox(c0.first / w, c0.second / h, side.toFloat() / w, side.toFloat() / h))
        val times = ArrayList<Double>(frames)
        var errSum = 0.0
        var errMax = 0.0
        var lost: Int? = null
        for (t in 1..frames) {
            val (f, c) = frame(t)
            val start = System.nanoTime()
            val r = tracker.update(f)
            times += (System.nanoTime() - start) / 1e6
            if (r.state == TrackState.LOST && lost == null) lost = t
            val e = max(abs(r.box.cx * w - c.first), abs(r.box.cy * h - c.second)) / side
            errSum += e
            errMax = max(errMax, e.toDouble())
        }
        times.sort()
        return TrackRun(times[times.size / 2], times[(times.size * 95 / 100).coerceAtMost(times.size - 1)], errSum / frames, errMax, lost, frames)
    }

    /** One tracking case: [speed] as a share of the width per frame, named for the report. */
    fun tracking(speed: Float, name: String): CaseOutcome {
        trackRun(speed, frames = 20) // warm up the JIT so the times are the steady ones
        val r = trackRun(speed)
        val metrics = linkedMapOf(
            "update_ms_median" to r.msMedian, "update_ms_p95" to r.msP95,
            "error_box_mean" to r.meanError, "error_box_max" to r.maxError,
            "speed_width_per_s" to speed * 30.0, "frames" to r.frames.toDouble(),
        )
        val problems = trackProblems(r.lostAt, r.frames, r.msP95, r.meanError)
        val actual = "$name: box within %.0f%% of the subject on average (worst %.0f%%), %.1f ms per update (slowest 5%%: %.1f ms)"
            .format(Locale.US, r.meanError * 100, r.maxError * 100, r.msMedian, r.msP95)
        val remarks = listOf(
            "The screen asks for one update per preview frame (33 ms) and the box glides between updates",
            "Budget left for the frame copy: %.0f ms".format(Locale.US, (33 - r.msP95).coerceAtLeast(0.0)),
        )
        val status = when {
            r.lostAt != null || r.meanError > TRACK_ERROR * 2 -> CaseStatus.FAIL
            problems.isNotEmpty() -> CaseStatus.WARN
            else -> CaseStatus.PASS
        }
        return CaseOutcome(Judgement(status, if (status == CaseStatus.FAIL) Severity.P1 else if (status == CaseStatus.WARN) Severity.P2 else null, actual, problems, remarks, metrics))
    }

    /** A still subject: the box must not shake. */
    /**
     * What a tracking run did wrong. Kept apart so every message is tested: 1.23.26 wrote "5%" in
     * the slow-update message, a format error that only showed when the emulator ran slow and
     * turned the case into a crash (TRK-03, Dec 28).
     */
    internal fun trackProblems(lostAt: Int?, frames: Int, msP95: Double, meanError: Double): List<String> {
        val problems = mutableListOf<String>()
        if (lostAt != null) problems += "Lost the subject at frame $lostAt of $frames"
        if (msP95 > TRACK_BUDGET_MS) problems += "Slowest 5%% of updates took %.1f ms; 30 updates a second need under %.0f ms".format(Locale.US, msP95, TRACK_BUDGET_MS)
        if (meanError > TRACK_ERROR) problems += "Box centre off by %.0f%% of the subject on average (aim under %.0f%%)".format(Locale.US, meanError * 100, TRACK_ERROR * 100)
        return problems
    }

    fun trackingStill(): CaseOutcome {
        val r = trackRun(0f)
        val metrics = linkedMapOf("jitter_box_max" to r.maxError, "update_ms_median" to r.msMedian)
        val ok = r.maxError <= STILL_JITTER && r.lostAt == null
        val actual = "Still subject: box moved at most %.1f%% of its size over %d frames".format(Locale.US, r.maxError * 100, r.frames)
        return CaseOutcome(
            Judgement(
                if (ok) CaseStatus.PASS else CaseStatus.WARN, if (ok) null else Severity.P2, actual,
                if (ok) emptyList() else listOf("The box shakes on a still subject (aim under %.0f%%)".format(Locale.US, STILL_JITTER * 100)), emptyList(), metrics,
            ),
        )
    }

    private fun blur(v: FloatArray, w: Int, h: Int): FloatArray {
        val out = FloatArray(v.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            var n = 0
            for (dy in -1..1) for (dx in -1..1) {
                val xx = x + dx
                val yy = y + dy
                if (xx in 0 until w && yy in 0 until h) { s += v[yy * w + xx]; n++ }
            }
            out[y * w + x] = s / n
        }
        return out
    }

    // -------------------------------------------------------------------------------- scene timing

    /** The suggestion must not flash up for a scene seen in one or two samples. */
    fun suggestionSteadiness(): CaseOutcome {
        val problems = mutableListOf<String>()
        val r = SceneRecognizer()
        val flashes = listOf(SmartScene.PET, null, SmartScene.FOOD, null, SmartScene.PET, SmartScene.PET, null, null)
        flashes.forEachIndexed { i, s -> r.offer(s, i * 700L)?.let { problems += "${it.title} shown after a flash at sample ${i + 1}" } }
        val steady = SceneRecognizer()
        var shownAt: Int? = null
        repeat(6) { i -> if (steady.offer(SmartScene.FOOD, i * 700L) != null && shownAt == null) shownAt = i + 1 }
        if (shownAt == null) problems += "A steady food scene was never offered"
        val ms = ((shownAt ?: 0) - 1) * 700.0
        val actual = if (problems.isEmpty()) "Flashes never show; a steady scene shows after ${shownAt} samples (%.1f s)".format(Locale.US, ms / 1000) else problems.first()
        return CaseOutcome(
            Judgement(
                if (problems.isEmpty()) CaseStatus.PASS else CaseStatus.FAIL, if (problems.isEmpty()) null else Severity.P2, actual, problems,
                listOf("Sampled every 0.7 s; three of the last four samples must agree"), mapOf("show_after_ms" to ms),
            ),
        )
    }

    // ------------------------------------------------------------------------------ scene accuracy

    /**
     * A picture and the scenes that would be a right answer. A [positive] picture must get one of
     * [accepted]; any other picture must get nothing or one of [accepted] (a car in a street may
     * fairly be called a building, never a pet).
     */
    class Labelled(val name: String, val picture: Picture, val accepted: Set<SmartScene>, val description: String, val positive: Boolean = accepted.isNotEmpty())

    /** What the labeller said about one picture, and what the app made of it. */
    data class Reading(val item: Labelled, val labels: List<SceneLabelHit>, val verdict: SceneTaxonomy.Verdict, val ms: Long) {
        val right: Boolean get() = if (item.positive) verdict.scene in item.accepted else verdict.scene == null || verdict.scene in item.accepted
    }

    /** Positives: right scene found. [positive] picks which half of [readings] to judge. */
    fun accuracy(readings: List<Reading>, positive: Boolean): CaseOutcome {
        val mine = readings.filter { it.item.positive == positive }
        if (mine.isEmpty()) return CaseOutcome.skip("No sample pictures could be read", "The labeller did not run on this phone")
        val wrong = mine.filterNot { it.right }
        val share = (mine.size - wrong.size).toDouble() / mine.size
        val remarks = mine.map { r ->
            val top = r.labels.sortedByDescending { it.confidence }.take(5).joinToString(", ") { "${it.text} ${(it.confidence * 100).roundToInt()}%" }
            "${r.item.name} (${r.item.description}): ${r.verdict.scene?.title ?: "nothing"}; ${r.verdict.why}; labels: ${top.ifEmpty { "none" }}"
        }
        val problems = wrong.map { r ->
            val names = r.item.accepted.joinToString(" or ") { it.title }
            val want = when {
                r.item.positive -> names
                r.item.accepted.isEmpty() -> "nothing"
                else -> "nothing or $names"
            }
            "${r.item.name}: suggested ${r.verdict.scene?.title ?: "nothing"}, should be $want"
        }
        val metrics = linkedMapOf(
            "pictures" to mine.size.toDouble(), "right" to (mine.size - wrong.size).toDouble(),
            "share_right" to share, "label_ms_median" to mine.map { it.ms }.sorted()[mine.size / 2].toDouble(),
        )
        val actual = if (positive) {
            "Right scene found on ${mine.size - wrong.size} of ${mine.size} sample photos"
        } else {
            "No suggestion on ${mine.size - wrong.size} of ${mine.size} ordinary scenes (${wrong.size} false suggestions)"
        }
        val status = when {
            !positive && wrong.isNotEmpty() -> if (wrong.size * 4 > mine.size) CaseStatus.FAIL else CaseStatus.WARN
            positive && share < 0.5 -> CaseStatus.FAIL
            positive && share < 0.8 -> CaseStatus.WARN
            else -> CaseStatus.PASS
        }
        val sev = when (status) { CaseStatus.FAIL -> Severity.P1; CaseStatus.WARN -> Severity.P2; else -> null }
        return CaseOutcome(Judgement(status, sev, actual, problems, remarks, metrics))
    }

    /** Reads every picture with [label] and judges it with the app's own rules. */
    suspend fun read(items: List<Labelled>, label: suspend (Picture) -> List<SceneLabelHit>): List<Reading> = items.map { item ->
        val start = System.currentTimeMillis()
        val labels = runCatching { label(item.picture) }.getOrDefault(emptyList())
        Reading(item, labels, SceneTaxonomy.explain(labels, FaceHint(0, 0f)), System.currentTimeMillis() - start)
    }

    /** Ordinary scenes that must make no suggestion, drawn at [w] x [h]. */
    fun ordinaryScenes(w: Int = 320, h: Int = 427): List<Labelled> = listOf(
        Labelled("floor_comb", draw(w, h) { x, y, r -> floorTiles(x, y, w, r).let { base -> comb(x, y, w, h) ?: base } }, emptySet(), "grey floor tiles with a brown comb"),
        Labelled("blue_tiles", draw(w, h) { x, y, r -> patternTiles(x, y, w, r) }, emptySet(), "patterned blue wall tiles"),
        Labelled("plain_wall", draw(w, h) { x, y, r -> grey(0.78f - 0.2f * y / h + 0.03f * r.nextFloat()) }, emptySet(), "plain painted wall"),
        Labelled("wood", draw(w, h) { x, y, r -> wood(x, y, r) }, emptySet(), "wooden table top"),
        Labelled("denim", draw(w, h) { x, y, r -> denim(x, y, r) }, emptySet(), "jeans cloth"),
        Labelled("concrete", draw(w, h) { _, _, r -> grey(0.5f + 0.18f * (r.nextFloat() - 0.5f)) }, emptySet(), "rough concrete"),
    )

    private fun draw(w: Int, h: Int, colour: (Int, Int, Random) -> Int): Picture {
        val r = Random(11)
        val px = IntArray(w * h) { i -> colour(i % w, i / w, r) }
        return Picture("scene", px, w, h)
    }

    private fun rgb(r: Float, g: Float, b: Float): Int {
        fun c(v: Float) = (v.coerceIn(0f, 1f) * 255).roundToInt()
        return (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }

    private fun grey(v: Float) = rgb(v, v, v)

    private fun floorTiles(x: Int, y: Int, w: Int, r: Random): Int {
        val tile = w / 3
        val grout = x % tile < 2 || y % tile < 2
        val v = if (grout) 0.42f else 0.72f + 0.06f * (r.nextFloat() - 0.5f)
        return rgb(v, v * 0.99f, v * 0.96f)
    }

    private fun comb(x: Int, y: Int, w: Int, h: Int): Int? {
        // A comb about a sixth of the width long, tilted, slightly right of centre.
        val cx = w * 0.56f
        val cy = h * 0.42f
        val a = Math.toRadians(-75.0)
        val dx = x - cx
        val dy = y - cy
        val u = (dx * cos(a) + dy * sin(a)).toFloat()
        val v = (-dx * sin(a) + dy * cos(a)).toFloat()
        val len = w * 0.17f
        val thick = w * 0.035f
        if (abs(u) > len / 2 || abs(v) > thick) return null
        val teeth = v > 0 && (u * 3).toInt() % 2 == 0
        return if (teeth && v > thick * 0.4f) null else rgb(0.42f, 0.24f, 0.14f)
    }

    private fun patternTiles(x: Int, y: Int, w: Int, r: Random): Int {
        val t = w / 4
        val lx = (x % t).toFloat() / t - 0.5f
        val ly = (y % t).toFloat() / t - 0.5f
        val d = sqrt(lx * lx + ly * ly)
        val petal = abs(sin(8 * kotlin.math.atan2(ly, lx))) * 0.25f
        val ink = d < 0.12f || abs(d - 0.3f - petal * 0.3f) < 0.03f || abs(lx) < 0.02f || abs(ly) < 0.02f
        val n = 0.04f * (r.nextFloat() - 0.5f)
        return if (ink) rgb(0.22f + n, 0.36f + n, 0.48f + n) else rgb(0.8f + n, 0.84f + n, 0.86f + n)
    }

    private fun wood(x: Int, y: Int, r: Random): Int {
        val ring = sin((x * 0.08 + sin(y * 0.03) * 3.0)).toFloat()
        val v = 0.5f + 0.12f * ring + 0.04f * (r.nextFloat() - 0.5f)
        return rgb(v * 1.05f, v * 0.72f, v * 0.45f)
    }

    private fun denim(x: Int, y: Int, r: Random): Int {
        val twill = if ((x + y) % 4 < 2) 0.08f else -0.06f
        val v = 0.3f + twill + 0.06f * (r.nextFloat() - 0.5f)
        return rgb(v * 0.7f, v * 0.85f, v * 1.4f)
    }

    const val TRACK_BUDGET_MS = 8.0
    const val TRACK_ERROR = 0.35
    const val STILL_JITTER = 0.06
}
