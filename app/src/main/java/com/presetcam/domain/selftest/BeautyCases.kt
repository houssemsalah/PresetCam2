package com.presetcam.domain.selftest

import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.edit.ToolMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The beauty tools measured on what they are for, on the enlarged sample face ([FaceStage]): a
 * typical flaw is planted where the tool should find it (a red patch for Redness, brown blotches
 * for Skin tone, blotchy skin for Smooth, yellow on the teeth for Whiten), and a set share of it
 * must be gone at the default setting, while the parts the tool must leave alone (lips, eyes,
 * pores, the background) stay as they were. Eyes and Face light have no flaw to plant: their
 * effect itself is measured. A tool that does nothing, or only a pixel's worth, fails.
 */
object BeautyCases {
    /** Share of the planted flaw that must be gone at the default, or the case fails; below [GOOD] it warns. */
    const val MIN_REMOVED = 0.4
    const val GOOD = 0.55
    /** A planted flaw whose largest brightness change is below this many levels is too faint to judge alone. */
    const val FAINT_LEVELS = 3.0

    /** Mean change, in levels of 255, of a part that must be kept: above [KEEP_WARN] warns, above [KEEP_FAIL] fails. */
    const val KEEP_WARN = 2.5
    const val KEEP_FAIL = 5.0

    /** Tiles at a height where the skin can be judged by eye. */
    private const val STRIP_HEIGHT = 560

    /** Light and shade coarser than this share of the face is its shape, not a blotch. */
    private const val SHAPE_SCALE = 1f / 14f
    /** Change of the face's shape, in levels, that reads as flattening (warn) or a flat face (fail). */
    private const val SHAPE_WARN = 1.5
    private const val SHAPE_FAIL = 3.0

    /** Debug only (BEAUTY_DEBUG set): clean, flawed, after and the clean face's result, of the last case. */
    @Volatile
    internal var debugFrames: List<Picture>? = null

    val TOOLS = setOf(EditTool.REDNESS, EditTool.SKIN_TONE, EditTool.SKIN_SMOOTH, EditTool.TEETH, EditTool.EYES, EditTool.FACE_LIGHT)

    /** An ellipse on the staged face, centred at sample shares, sized in staged pixels. */
    data class Area(val name: String, val x: Float, val y: Float, val rx: Float, val ry: Float) {
        val cx: Float get() = FaceStage.x(x)
        val cy: Float get() = FaceStage.y(y)

        fun mask(p: Picture): BooleanArray = BooleanArray(p.w * p.h) { i ->
            val dx = (i % p.w - cx) / rx
            val dy = (i / p.w - cy) / ry
            dx * dx + dy * dy <= 1f
        }

        /** 0..1 gaussian bump, 1 at the centre, about 0.37 at the rim. */
        fun bump(x: Int, y: Int): Float {
            val dx = (x - cx) / rx
            val dy = (y - cy) / ry
            return exp(-(dx * dx + dy * dy))
        }

        fun stroke(): Stroke = Stroke(listOf(BrushPoint(cx - 0.6f * rx, cy), BrushPoint(cx, cy), BrushPoint(cx + 0.6f * rx, cy)), 0.9f * max(rx, ry))
    }

    private val face get() = FaceStage.faceWidth

    // Places on the sample face (shares of the 512 px sample) and their sizes on the staged face.
    private fun cheekL() = Area("left cheek", 0.385f, 0.235f, 0.08f * face, 0.06f * face)
    private fun cheekR() = Area("right cheek", 0.493f, 0.235f, 0.08f * face, 0.06f * face)
    private fun forehead() = Area("forehead", 0.444f, 0.167f, 0.08f * face, 0.028f * face)
    private fun lips() = Area("lips", 0.432f, 0.284f, 0.24f * face, 0.11f * face)
    private fun teeth() = Area("teeth", 0.431f, 0.284f, 0.19f * face, 0.075f * face)
    private fun eyeL() = Area("left eye", ToolCases.SampleFace.LEFT_EYE_X, ToolCases.SampleFace.LEFT_EYE_Y, 0.042f * face, 0.014f * face)
    private fun eyeR() = Area("right eye", ToolCases.SampleFace.RIGHT_EYE_X, ToolCases.SampleFace.RIGHT_EYE_Y, 0.042f * face, 0.014f * face)
    private fun faceCore() = Area("face", 0.441f, 0.250f, 0.38f * face, 0.50f * face)
    private fun background() = Area("background", 0.60f, 0.08f, 0.03f * face, 0.03f * face)

    /**
     * One planted flaw: a per-channel gain change at the middle of [area] (-0.07 = 7% less light, in linear light),
     * scaled by its bump. Pigment works by absorbing light, so the flaw multiplies: a red patch
     * takes green and blue away and so stays red even on a bright cheek, where an added red
     * would clip at 255 and leave only a grey shadow no tool should restore.
     */
    private class Flaw(val area: Area, val dr: Float, val dg: Float, val db: Float)

    private fun plant(clean: Picture, flaws: List<Flaw>, only: BooleanArray? = null, skinColour: FloatArray? = null): Picture {
        val out = clean.px.copyOf()
        for (f in flaws) {
            val a = f.area
            val reach = 3 * max(a.rx, a.ry)
            for (y in max(0, (a.cy - reach).toInt())..minOf(clean.h - 1, (a.cy + reach).toInt())) {
                for (x in max(0, (a.cx - reach).toInt())..minOf(clean.w - 1, (a.cx + reach).toInt())) {
                    val i = y * clean.w + x
                    if (only != null && !only[i]) continue
                    val g = a.bump(x, y)
                    if (g < 0.01f) continue
                    val c = out[i]
                    val lin = floatArrayOf(linear(c shr 16 and 0xFF), linear(c shr 8 and 0xFF), linear(c and 0xFF))
                    // Pigment filters only the light that entered the skin: on a shiny cheek the
                    // white shine on top stays white, as it does on a real face.
                    val shine = if (skinColour == null) 0f else shineOf(lin, skinColour)
                    val gain = floatArrayOf(1f + f.dr * g, 1f + f.dg * g, 1f + f.db * g)
                    val ch = IntArray(3) { k -> encode(shine + (lin[k] - shine) * gain[k]) }
                    out[i] = (c and 0xFF000000.toInt()) or (ch[0] shl 16) or (ch[1] shl 8) or ch[2]
                }
            }
        }
        return clean.withPixels("${clean.name}_flaws", out)
    }

    /**
     * The white shine on a skin pixel (linear light): the [lin] colour is split into skin of
     * colour [skin] times a level plus equal white, by least squares, and the white kept at 0 or
     * more and below the pixel's darkest channel.
     */
    private fun shineOf(lin: FloatArray, skin: FloatArray): Float {
        // lin = d * skin + s * (1, 1, 1): normal equations for (d, s).
        val kk = skin[0] * skin[0] + skin[1] * skin[1] + skin[2] * skin[2]
        val k1 = skin[0] + skin[1] + skin[2]
        val kp = skin[0] * lin[0] + skin[1] * lin[1] + skin[2] * lin[2]
        val p1 = lin[0] + lin[1] + lin[2]
        val det = kk * 3f - k1 * k1
        if (abs(det) < 1e-6f) return 0f
        val white = (kk * p1 - k1 * kp) / det
        return white.coerceIn(0f, minOf(lin[0], lin[1], lin[2]))
    }

    /** The face's own skin colour in linear light: the median of the right cheek's pixels. */
    private fun skinColour(clean: Picture): FloatArray {
        val a = cheekR()
        val rs = ArrayList<Int>()
        val gs = ArrayList<Int>()
        val bs = ArrayList<Int>()
        for (y in (a.cy - a.ry).toInt()..(a.cy + a.ry).toInt()) for (x in (a.cx - a.rx).toInt()..(a.cx + a.rx).toInt()) {
            val c = clean.px[y * clean.w + x]
            rs += c shr 16 and 0xFF; gs += c shr 8 and 0xFF; bs += c and 0xFF
        }
        return listOf(rs, gs, bs).map { v -> v.sort(); linear(v[v.size / 2]) }.toFloatArray()
    }

    private fun linear(v: Int): Float {
        val c = v / 255f
        return if (c <= 0.04045f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    }

    private fun encode(l: Float): Int {
        val c = l.coerceIn(0f, 1f)
        val e = if (c <= 0.0031308f) 12.92f * c else (1.055 * Math.pow(c.toDouble(), 1 / 2.4) - 0.055).toFloat()
        return (e * 255f).roundToInt().coerceIn(0, 255)
    }

    /**
     * Blotchy skin: soft patches of light and dark, three of each, about 7 mm across (5% of the face), the
     * unevenness Smooth is for. Smaller marks are spots (Acne) and finer ones pores, which Smooth
     * must keep.
     */
    private fun blotches(clean: Picture, areas: List<Area>): Picture {
        val out = clean.px.copyOf()
        val random = java.util.Random(7)
        val r = 0.03f * face
        for (a in areas) {
            repeat(6) { k ->
                val cx = a.cx + (random.nextFloat() * 2 - 1) * 0.8f * a.rx
                val cy = a.cy + (random.nextFloat() * 2 - 1) * 0.8f * a.ry
                random.nextBoolean()
                // Light and dark in turn: mottling, not a zone that is lighter as a whole (that is
                // the face's shape or tone, which Smooth must keep).
                val d = if (k % 2 == 0) 0.045f else -0.045f
                val reach = (3 * r).toInt()
                for (y in (cy - reach).toInt()..(cy + reach).toInt()) for (x in (cx - reach).toInt()..(cx + reach).toInt()) {
                    if (x !in 0 until clean.w || y !in 0 until clean.h) continue
                    val g = exp(-((x - cx) * (x - cx) + (y - cy) * (y - cy)) / (r * r))
                    if (g < 0.02f) continue
                    val i = y * clean.w + x
                    val c = out[i]
                    fun ch(s: Int) = ((c shr s and 0xFF) * (1f + d * g)).roundToInt().coerceIn(0, 255)
                    out[i] = (c and 0xFF000000.toInt()) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
                }
            }
        }
        return clean.withPixels("${clean.name}_blotches", out)
    }

    /** The bright, pale pixels inside the mouth: the teeth. */
    private fun teethMask(p: Picture): BooleanArray {
        val box = teeth().mask(p)
        return BooleanArray(p.w * p.h) { i ->
            if (!box[i]) return@BooleanArray false
            val c = p.px[i]
            val r = c shr 16 and 0xFF
            val g = c shr 8 and 0xFF
            val b = c and 0xFF
            0.299 * r + 0.587 * g + 0.114 * b > 175 && maxOf(r, g, b) - minOf(r, g, b) < 60
        }
    }

    /** The lips: red, darker pixels of the mouth box, which are not teeth. */
    private fun lipsMask(p: Picture): BooleanArray {
        val box = lips().mask(p)
        return BooleanArray(p.w * p.h) { i ->
            if (!box[i]) return@BooleanArray false
            val c = p.px[i]
            val r = c shr 16 and 0xFF
            val g = c shr 8 and 0xFF
            r - g > 45 && luma(c) < 160
        }
    }

    // --- Measures -------------------------------------------------------------------------

    /** Mean signed difference per channel over [mask], abs-summed, in levels. */
    private fun away(a: IntArray, b: IntArray, mask: BooleanArray): Double {
        val d = DoubleArray(3)
        var n = 0
        for (i in mask.indices) {
            if (!mask[i]) continue
            d[0] += (a[i] shr 16 and 0xFF) - (b[i] shr 16 and 0xFF)
            d[1] += (a[i] shr 8 and 0xFF) - (b[i] shr 8 and 0xFF)
            d[2] += (a[i] and 0xFF) - (b[i] and 0xFF)
            n++
        }
        return if (n == 0) 0.0 else d.sumOf { abs(it / n) }
    }

    /** Mean absolute per-pixel change over [mask], in levels. */
    private fun change(a: IntArray, b: IntArray, mask: BooleanArray): Double {
        var s = 0.0
        var n = 0
        for (i in mask.indices) {
            if (!mask[i]) continue
            s += (abs((a[i] shr 16 and 0xFF) - (b[i] shr 16 and 0xFF)) + abs((a[i] shr 8 and 0xFF) - (b[i] shr 8 and 0xFF)) + abs((a[i] and 0xFF) - (b[i] and 0xFF))) / 3.0
            n++
        }
        return if (n == 0) 0.0 else s / n
    }

    /** CIELAB (D65) of an sRGB pixel. */
    internal fun lab(c: Int): DoubleArray {
        fun lin(v: Int): Double { val x = v / 255.0; return if (x <= 0.04045) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4) }
        val r = lin(c shr 16 and 0xFF)
        val g = lin(c shr 8 and 0xFF)
        val b = lin(c and 0xFF)
        val x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047
        val y = 0.2126 * r + 0.7152 * g + 0.0722 * b
        val z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883
        fun f(t: Double) = if (t > 216.0 / 24389) Math.cbrt(t) else (24389.0 / 27 * t + 16) / 116
        return doubleArrayOf(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
    }

    private fun luma(c: Int) = 0.299 * (c shr 16 and 0xFF) + 0.587 * (c shr 8 and 0xFF) + 0.114 * (c and 0xFF)

    private fun meanLuma(px: IntArray, mask: BooleanArray): Double {
        var s = 0.0
        var n = 0
        for (i in mask.indices) if (mask[i]) { s += luma(px[i]); n++ }
        return if (n == 0) 0.0 else s / n
    }

    /** Mean Cb (blue minus yellow) over [mask]. */
    private fun meanCb(px: IntArray, mask: BooleanArray): Double {
        var s = 0.0
        var n = 0
        for (i in mask.indices) if (mask[i]) {
            val c = px[i]
            s += -0.168736 * (c shr 16 and 0xFF) - 0.331264 * (c shr 8 and 0xFF) + 0.5 * (c and 0xFF)
            n++
        }
        return if (n == 0) 0.0 else s / n
    }

    /** Luma averaged over a (2[radius]+1)-wide square around each pixel, from an integral image. */
    private fun lowLuma(px: IntArray, w: Int, h: Int, radius: Int): DoubleArray {
        val sum = DoubleArray((w + 1) * (h + 1))
        for (y in 0 until h) {
            var row = 0.0
            for (x in 0 until w) {
                row += luma(px[y * w + x])
                sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + row
            }
        }
        return DoubleArray(w * h) { i ->
            val x0 = max(0, i % w - radius)
            val x1 = minOf(w, i % w + radius + 1)
            val y0 = max(0, i / w - radius)
            val y1 = minOf(h, i / w + radius + 1)
            (sum[y1 * (w + 1) + x1] - sum[y0 * (w + 1) + x1] - sum[y1 * (w + 1) + x0] + sum[y0 * (w + 1) + x0]) / ((x1 - x0) * (y1 - y0))
        }
    }

    /**
     * How much the face's shape (its light and shade at the scale of the nose, the cheekbones and
     * the jaw, coarser than any blotch) changed from [before] to [after] over [mask], in levels.
     */
    private fun shapeChange(p: Picture, before: IntArray, after: IntArray, mask: BooleanArray): Double {
        val radius = max(2, (face * SHAPE_SCALE).roundToInt())
        val a = lowLuma(before, p.w, p.h, radius)
        val b = lowLuma(after, p.w, p.h, radius)
        var s = 0.0
        var n = 0
        for (i in mask.indices) if (mask[i]) { s += abs(b[i] - a[i]); n++ }
        return if (n == 0) 0.0 else s / n
    }

    /** Mean absolute luma detail finer than [radius] over [mask]: the image minus its box blur. */
    private fun detail(p: Picture, px: IntArray, mask: BooleanArray, radius: Int): Double {
        var s = 0.0
        var n = 0
        for (i in mask.indices) {
            if (!mask[i]) continue
            val x = i % p.w
            val y = i / p.w
            var sum = 0.0
            var k = 0
            for (dy in -radius..radius) for (dx in -radius..radius) {
                val xx = (x + dx).coerceIn(0, p.w - 1)
                val yy = (y + dy).coerceIn(0, p.h - 1)
                sum += luma(px[yy * p.w + xx])
                k++
            }
            s += abs(luma(px[i]) - sum / k)
            n++
        }
        return if (n == 0) 0.0 else s / n
    }

    // --- The run ----------------------------------------------------------------------------

    private class Check(val name: String, val value: Double, val fail: (Double) -> Boolean, val warn: (Double) -> Boolean, val problem: (Double) -> String)

    private fun removedCheck(what: String, v: Double) = Check(
        "${what.replace(' ', '_')}_removed_pct", v * 100, { it < MIN_REMOVED * 100 }, { it < GOOD * 100 },
        { "Only %.0f%% of the %s went".format(Locale.US, it, what) },
    )

    private fun faintCheck(what: String, v: Double, peak: Double) = Check(
        "${what.replace(' ', '_')}_faint_removed_pct", v * 100, { false }, { false },
        { "The %s barely shows under the shine (%.1f levels at most), so it is not judged alone".format(Locale.US, what, peak) },
    )

    private fun keepCheck(what: String, v: Double) = Check(
        "${what.replace(' ', '_')}_change_levels", v, { it > KEEP_FAIL }, { it > KEEP_WARN },
        { "The %s changed by %.1f levels".format(Locale.US, what, it) },
    )

    suspend fun run(case: TestCase, tool: EditTool, mode: ToolMode, renderer: ToolRenderer, portrait: Picture): CaseOutcome {
        val timings = linkedMapOf<String, Long>()
        val t0 = System.nanoTime()
        val clean = FaceStage.of(portrait)
        val cheeks = listOf(cheekL(), cheekR())
        val flawed: Picture
        val painted: List<Area>
        when (tool) {
            EditTool.REDNESS -> {
                flawed = plant(clean, cheeks.map { Flaw(it, 0.02f, -0.15f, -0.12f) }, skinColour = skinColour(clean))
                painted = cheeks
            }
            EditTool.SKIN_TONE -> {
                flawed = plant(clean, (cheeks + forehead()).map { Flaw(it.copy(rx = 0.6f * it.rx, ry = 0.6f * it.ry), -0.06f, -0.11f, -0.18f) }, skinColour = skinColour(clean))
                painted = cheeks + forehead()
            }
            EditTool.SKIN_SMOOTH -> {
                flawed = blotches(clean, cheeks + forehead())
                painted = cheeks + forehead()
            }
            EditTool.TEETH -> {
                val t = teethMask(clean)
                flawed = plant(clean, listOf(Flaw(teeth().copy(rx = 2f * teeth().rx, ry = 2f * teeth().ry), 0f, -0.05f, -0.26f)), t)
                painted = listOf(teeth())
            }
            else -> {
                flawed = clean
                painted = if (tool == EditTool.EYES) listOf(eyeL(), eyeR()) else listOf(faceCore())
            }
        }
        timings["prepare"] = (System.nanoTime() - t0) / 1_000_000
        val step = if (mode == ToolMode.MANUAL) {
            EditStep(tool, tool.defaultIntensity, mode = ToolMode.MANUAL, strokes = painted.map { it.stroke() })
        } else EditStep(tool, tool.defaultIntensity)
        val t1 = System.nanoTime()
        val r = renderer.render(flawed, listOf(step))
        timings["render"] = (System.nanoTime() - t1) / 1_000_000
        val strip = { after: IntArray -> listOf(Picture.strip("${case.id}_clean_flaw_after", listOf(clean, flawed, flawed.withPixels("after", after)), STRIP_HEIGHT)) }
        if (!r.applied) {
            val why = r.note ?: "no reason given"
            val j = Judgement(CaseStatus.FAIL, case.severity, "${tool.label} was left out by the editor: $why", listOf(why), emptyList(), mapOf("faces" to r.faces.toDouble()))
            return CaseOutcome(j, timings, strip(flawed.px))
        }
        val after = r.pixels
        // Redness, Skin tone and Smooth also even the face's own skin, which is their job: the
        // same tool on the clean face is the reference, so only the planted flaw is judged.
        val paired = tool == EditTool.REDNESS || tool == EditTool.SKIN_TONE || tool == EditTool.SKIN_SMOOTH
        val reference = if (paired) {
            val t2 = System.nanoTime()
            renderer.render(clean, listOf(step)).also { timings["render_clean"] = (System.nanoTime() - t2) / 1_000_000 }.pixels
        } else clean.px
        if (System.getenv("BEAUTY_DEBUG") != null) debugFrames = listOf(clean, flawed, flawed.withPixels("after", after), flawed.withPixels("reference", reference))
        val checks = mutableListOf<Check>()
        val lipsMask = lipsMask(clean)
        val eyes = listOf(eyeL(), eyeR())
        val eyeMask = BooleanArray(clean.w * clean.h).also { m -> eyes.forEach { e -> e.mask(clean).forEachIndexed { i, b -> if (b) m[i] = true } } }
        val bg = background().mask(clean)
        fun core(a: Area) = a.copy(rx = 0.7f * a.rx, ry = 0.7f * a.ry).mask(clean)

        /**
         * Share of the planted flaw gone inside [where]: how much of its exact pattern is left in
         * (the tool on the flawed face minus the tool on the clean face). Whatever else the tool
         * does to the skin is in both and cancels, so evening the face's own skin neither passes
         * nor fails a case; only the planted flaw is judged.
         */

        fun removedParts(where: BooleanArray): Pair<Double, Double> {
            // Judged in CIELAB, where equal distances look equally different: in plain RGB a
            // change of brightness counts three times (once per channel) and a change of colour,
            // what makes a patch read as red or brown, hardly at all.
            var left = 0.0
            var planted = 0.0
            for (i in where.indices) {
                if (!where[i] || flawed.px[i] == clean.px[i]) continue
                val c = lab(clean.px[i])
                val f = lab(flawed.px[i])
                val a = lab(after[i])
                val r = lab(reference[i])
                for (k in 0..2) {
                    val pf = f[k] - c[k]
                    left += (a[k] - r[k]) * pf
                    planted += pf * pf
                }
            }
            return left to planted
        }

        fun removedWithin(where: BooleanArray): Double = removedParts(where).let { (left, planted) -> if (planted <= 0.0) 0.0 else 1.0 - left / planted }

        /** Largest brightness change the flaw made inside [where], in levels. */
        fun plantedPeak(where: BooleanArray): Double {
            var peak = 0.0
            for (i in where.indices) {
                if (!where[i]) continue
                val d = luma(flawed.px[i]) - luma(clean.px[i])
                peak = max(peak, abs(d))
            }
            return peak
        }

        fun removedWithinAll(areas: List<BooleanArray>): Double {
            var left = 0.0
            var planted = 0.0
            areas.forEach { val (l, p) = removedParts(it); left += l; planted += p }
            return if (planted <= 0.0) 0.0 else 1.0 - left / planted
        }


        val summary: String
        when (tool) {
            EditTool.REDNESS, EditTool.SKIN_TONE -> {
                val areas = if (tool == EditTool.REDNESS) cheeks else cheeks + forehead()
                val masks = areas.map { a -> a.copy(rx = 1.5f * a.rx, ry = 1.5f * a.ry).mask(clean) }
                val each = masks.map { removedWithin(it) }
                val what = if (tool == EditTool.REDNESS) "red patch" else "brown blotch"
                checks += removedCheck(if (tool == EditTool.REDNESS) "red patches overall" else "brown blotches overall", removedWithinAll(masks))
                areas.forEachIndexed { k, a ->
                    val peak = plantedPeak(masks[k])
                    // Pigment colours only the light that enters the skin, so under strong shine a
                    // flaw barely shows; such an area is reported but not judged on its own.
                    checks += if (peak < FAINT_LEVELS) faintCheck("$what on the ${a.name}", each[k], peak) else removedCheck("$what on the ${a.name}", each[k])
                }
                checks += keepCheck("lips", change(after, flawed.px, lipsMask))
                checks += keepCheck("eyes", change(after, flawed.px, eyeMask))
                // Evening blotches may move the face a little toward its own average, never recolour it.
                val skin = faceCore().copy(rx = 0.7f * faceCore().rx, ry = 0.7f * faceCore().ry).mask(clean)
                areas.forEach { a -> a.copy(rx = 1.6f * a.rx, ry = 1.6f * a.ry).mask(clean).forEachIndexed { i, b -> if (b) skin[i] = false } }
                checks += Check("face_colour_shift_levels", away(after, flawed.px, skin), { it > 8.0 }, { it > 4.0 }, { "The whole face's colour shifted by %.1f levels".format(Locale.US, it) })
                summary = "%s: %s %.0f%%-%.0f%% gone".format(Locale.US, tool.label, what + "es".takeIf { tool == EditTool.SKIN_TONE }.orEmpty().ifEmpty { "s" }, each.min() * 100, each.max() * 100)
            }
            EditTool.SKIN_SMOOTH -> {
                val areas = cheeks + forehead()
                val each = areas.map { a -> removedWithin(a.mask(clean)) }
                areas.forEachIndexed { k, a -> checks += removedCheck("blotchiness on the ${a.name}", each[k]) }
                // Pores: fine detail in the same skin, against the photo before the tool.
                val skin = BooleanArray(clean.w * clean.h).also { m -> areas.forEach { a -> core(a).forEachIndexed { i, b -> if (b) m[i] = true } } }
                val fine = detail(clean, after, skin, 1) / detail(clean, flawed.px, skin, 1).coerceAtLeast(1e-6)
                checks += Check("pores_kept_pct", fine * 100, { it < 35 }, { it < 55 }, { "Pores and fine texture dropped to %.0f%%: plastic skin".format(Locale.US, it) })
                // The face keeps its modelling: on the clean face, the light and shade coarser than
                // a blotch (nose, cheekbones, jaw) stays, so Smooth never flattens the face.
                val shape = shapeChange(clean, clean.px, reference, faceCore().mask(clean))
                checks += Check("face_shape_change_levels", shape, { it > SHAPE_FAIL }, { it > SHAPE_WARN }, { "The face's light and shade changed by %.1f levels: it looks flatter".format(Locale.US, it) })
                checks += keepCheck("eyes", change(after, flawed.px, eyeMask))
                summary = "Smooth: blotchiness %.0f%%-%.0f%% gone, pores kept %.0f%%".format(Locale.US, each.min() * 100, each.max() * 100, fine * 100)
            }
            EditTool.TEETH -> {
                val t = teethMask(clean)
                val yellowBefore = meanCb(clean.px, t) - meanCb(flawed.px, t)
                val yellowAfter = meanCb(clean.px, t) - meanCb(after, t)
                val gone = 1 - yellowAfter / yellowBefore.coerceAtLeast(1e-6)
                checks += removedCheck("yellow on the teeth", gone)
                checks += keepCheck("lips", change(after, flawed.px, lipsMask))
                // The skin around the mouth, where a brush over the teeth spills: it must not turn
                // grey (1.23.25 painted whitening did).
                val ring = lips().let { it.copy(rx = 1.4f * it.rx, ry = 2.2f * it.ry) }.mask(clean)
                val lipBox = lips().mask(clean)
                val mouthSkin = BooleanArray(clean.w * clean.h) { i -> ring[i] && !lipBox[i] }
                checks += keepCheck("skin around the mouth", change(after, flawed.px, mouthSkin))
                val lift = meanLuma(after, t) - meanLuma(flawed.px, t)
                checks += Check("teeth_brightness_change_levels", lift, { it > 25 }, { it > 15 }, { "Teeth were brightened %.0f levels: they look painted".format(Locale.US, it) })
                summary = "Whiten: %.0f%% of the yellow gone, teeth %+.1f levels".format(Locale.US, gone * 100, lift)
            }
            EditTool.EYES -> {
                val gain = detail(clean, after, eyeMask, 2) / detail(clean, clean.px, eyeMask, 2).coerceAtLeast(1e-6) - 1
                checks += Check("eye_detail_gain_pct", gain * 100, { it < 8 }, { it < 15 }, { "Eye detail rose only %.0f%%".format(Locale.US, it) })
                checks += Check("eye_detail_gain_too_much_pct", gain * 100, { it > 90 }, { it > 60 }, { "Eye detail rose %.0f%%: over-sharpened".format(Locale.US, it) })
                val around = BooleanArray(clean.w * clean.h).also { m ->
                    eyes.forEach { e ->
                        val big = e.copy(rx = 2.2f * e.rx, ry = 4f * e.ry).mask(clean)
                        val inner = e.copy(rx = 1.4f * e.rx, ry = 2.2f * e.ry).mask(clean)
                        big.indices.forEach { i -> if (big[i] && !inner[i]) m[i] = true }
                    }
                }
                checks += keepCheck("skin around the eyes", change(after, clean.px, around))
                summary = "Eyes: detail %+.0f%% in the eyes".format(Locale.US, gain * 100)
            }
            else -> { // FACE_LIGHT
                val core = faceCore().copy(rx = 0.6f * faceCore().rx, ry = 0.6f * faceCore().ry).mask(clean)
                val lift = meanLuma(after, core) - meanLuma(clean.px, core)
                checks += Check("face_lift_levels", lift, { it < 2.0 }, { it < 4.0 }, { "The face got only %.1f levels brighter".format(Locale.US, it) })
                var clipped = 0
                var n = 0
                core.indices.forEach { i -> if (core[i]) { n++; if (luma(after[i]) >= 253 && luma(clean.px[i]) < 253) clipped++ } }
                val clip = 100.0 * clipped / max(1, n)
                checks += Check("newly_clipped_pct", clip, { it > 3 }, { it > 1 }, { "%.1f%% of the face went to white".format(Locale.US, it) })
                checks += keepCheck("background", change(after, clean.px, bg))
                summary = "Face light: face %+.1f levels, %.1f%% newly white".format(Locale.US, lift, clip)
            }
        }
        if (tool != EditTool.FACE_LIGHT) checks += keepCheck("background", change(after, flawed.px, bg))
        var status = CaseStatus.PASS
        val problems = mutableListOf<String>()
        checks.forEach { c ->
            when {
                c.fail(c.value) -> { status = CaseStatus.FAIL; problems += c.problem(c.value) }
                c.warn(c.value) -> { if (status == CaseStatus.PASS) status = CaseStatus.WARN; problems += c.problem(c.value) }
            }
        }
        val metrics = linkedMapOf<String, Double>()
        checks.forEach { metrics[it.name] = it.value }
        metrics["faces"] = r.faces.toDouble()
        metrics["render_ms"] = r.millis.toDouble()
        val how = if (mode == ToolMode.MANUAL) "painted" else "at ${tool.defaultIntensity}"
        val j = Judgement(status, if (status == CaseStatus.PASS) null else case.severity, "$summary ($how, ${FaceStage.faceWidth.roundToInt()} px face)", problems, listOfNotNull("Ran on ${r.backend ?: "the editor"} in ${r.millis} ms", r.note), metrics)
        return CaseOutcome(j, timings, strip(after))
    }
}
