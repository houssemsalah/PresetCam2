package com.presetcam.domain.quality

import com.presetcam.domain.image.Plane
import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.FrameStats
import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** No-reference measurements of one photo, on the crop both photos share. 8-bit units. */
@Serializable
data class PhotoMetrics(
    /** Noise left in the flattest fifth of the frame (Immerkær estimate): lower is cleaner. */
    val noise: Float,
    /** Mean edge strength in the most textured quarter: higher is crisper (sharpening raises it too). */
    val detail: Float,
    /** Detail divided by noise: higher means texture without grain. */
    val detailToNoise: Float,
    /** Share of pixels with a channel at 254 or 255. */
    val clippedPercent: Float,
    /** Share of pixels with luma at 2 or below. */
    val crushedPercent: Float,
    /** Stops between the 1st and 99th luma percentile: how much of the range the photo uses. */
    val tonalRangeStops: Float,
    val meanLuma: Float,
    /** Mean chroma (max − min channel): how saturated the photo is overall. */
    val saturation: Float,
    /** Colour cast of near-neutral areas: red minus green and blue minus green, in levels. */
    val castRed: Float,
    val castBlue: Float,
    /** How many near-neutral tiles the cast was measured on; fewer than 4 means the cast is not reliable. */
    val neutralTiles: Int,
)

enum class Better { LOWER, HIGHER }

enum class Outcome { AHEAD, SAME, BEHIND, NOT_SCORED }

@Serializable
data class MetricResult(
    val name: String,
    val presetCam: Float,
    val reference: Float,
    val outcome: Outcome,
    val note: String,
)

@Serializable
data class ComparisonReport(
    val epochMs: Long,
    val presetCamName: String,
    val referenceName: String,
    val width: Int,
    val height: Int,
    val presetCam: PhotoMetrics,
    val reference: PhotoMetrics,
    val results: List<MetricResult>,
    val summary: String,
    val caveats: List<String>,
)

/**
 * Compares a PresetCam photo with the same scene shot by another camera app (the bar is Samsung
 * Camera on the same phone). Both photos are scaled to the same width and cut to the centre area
 * they share, then measured without a reference image. It scores noise, detail, clipping, crushed
 * shadows, tonal range and white balance; the same scene must be shot from the same spot within
 * seconds of each other, or the comparison means little.
 */
object PhotoComparison {
    /** Differences smaller than this share are a tie. */
    const val TIE: Float = 0.08f

    /** Clipping and crushing within this many percentage points are a tie. */
    const val CLIP_TIE_POINTS: Float = 0.3f

    /** Casts within this many levels are a tie; under it the eye rarely sees a cast. */
    const val CAST_TIE_LEVELS: Float = 2f

    /** Brightness gap (levels) above which noise and detail are not comparable. */
    const val BRIGHTNESS_GAP: Float = 20f

    const val MIN_NEUTRAL_TILES: Int = 4

    fun measure(frame: ArgbFrame): PhotoMetrics {
        val luma = frame.luma(1)
        val tiles = tiles(luma)
        val byEnergy = tiles.sortedBy { it.energy }
        val flat = byEnergy.take(max(1, byEnergy.size / FLAT_FRACTION))
        val textured = byEnergy.takeLast(max(1, byEnergy.size / TEXTURED_FRACTION))
        val noise = flat.map { it.noise }.sorted().let { it[it.size / 2] } * LEVELS
        val detail = textured.map { it.energy }.average().toFloat() * LEVELS
        val hist = IntArray(HIST)
        var clipped = 0
        var crushed = 0
        var lumaSum = 0.0
        var chromaSum = 0.0
        for (p in frame.pixels) {
            val r = (p shr 16) and BYTE
            val g = (p shr 8) and BYTE
            val b = p and BYTE
            val y = (ArgbFrame.lumaOf(p) shr 8).coerceIn(0, BYTE)
            hist[y]++
            lumaSum += y
            chromaSum += max(r, max(g, b)) - min(r, min(g, b))
            if (r >= CLIP || g >= CLIP || b >= CLIP) clipped++
            if (y <= CRUSH) crushed++
        }
        val n = frame.pixels.size.toFloat()
        val p1 = percentile(hist, frame.pixels.size, LOW_PERCENTILE)
        val p99 = percentile(hist, frame.pixels.size, HIGH_PERCENTILE)
        val (castRed, castBlue, neutral) = cast(frame)
        return PhotoMetrics(
            noise = noise,
            detail = detail,
            detailToNoise = detail / max(noise, MIN_NOISE),
            clippedPercent = clipped / n * PERCENT,
            crushedPercent = crushed / n * PERCENT,
            tonalRangeStops = (ln((p99 + 1).toDouble() / (p1 + 1)) / ln(2.0)).toFloat(),
            meanLuma = (lumaSum / n).toFloat(),
            saturation = (chromaSum / n).toFloat(),
            castRed = castRed,
            castBlue = castBlue,
            neutralTiles = neutral,
        )
    }

    /**
     * Compares PresetCam's photo [ours] with [theirs]. Both must already be the same size (see
     * [commonCrop] and [crop]).
     */
    fun compare(
        ours: ArgbFrame,
        theirs: ArgbFrame,
        oursName: String,
        theirsName: String,
        epochMs: Long,
    ): ComparisonReport {
        require(ours.width == theirs.width && ours.height == theirs.height) { "Photos must be cut to the same size first" }
        val a = measure(ours)
        val b = measure(theirs)
        val caveats = mutableListOf<String>()
        val brightnessGap = abs(a.meanLuma - b.meanLuma)
        val comparableNoise = brightnessGap <= BRIGHTNESS_GAP
        if (!comparableNoise) {
            caveats += "Brightness differs by ${brightnessGap.roundToInt()} levels, so noise and detail are not scored: " +
                "brighter photos show more noise. Match exposure and shoot again."
        }
        val castReliable = a.neutralTiles >= MIN_NEUTRAL_TILES && b.neutralTiles >= MIN_NEUTRAL_TILES
        if (!castReliable) caveats += "Too few grey or white areas to judge white balance. Include a white wall or grey card."
        caveats += "Detail goes up with sharpening as well as real resolution: check the 100% crops for halos before trusting it."
        val results = listOf(
            score("Noise", a.noise, b.noise, Better.LOWER, comparableNoise, TIE),
            score("Detail", a.detail, b.detail, Better.HIGHER, comparableNoise, TIE),
            score("Detail to noise", a.detailToNoise, b.detailToNoise, Better.HIGHER, comparableNoise, TIE),
            scorePoints("Clipped highlights %", a.clippedPercent, b.clippedPercent),
            scorePoints("Crushed shadows %", a.crushedPercent, b.crushedPercent),
            score("Tonal range (stops)", a.tonalRangeStops, b.tonalRangeStops, Better.HIGHER, true, TIE / 2),
            scoreCast(a, b, castReliable),
            MetricResult("Brightness", a.meanLuma, b.meanLuma, Outcome.NOT_SCORED, "Shown for context"),
            MetricResult("Saturation", a.saturation, b.saturation, Outcome.NOT_SCORED, "A style choice, shown for context"),
        )
        return ComparisonReport(
            epochMs = epochMs,
            presetCamName = oursName,
            referenceName = theirsName,
            width = ours.width,
            height = ours.height,
            presetCam = a,
            reference = b,
            results = results,
            summary = summary(results),
            caveats = caveats,
        )
    }

    /** The largest width × height with the aspect both photos share, after scaling to the same width. */
    fun commonCrop(aWidth: Int, aHeight: Int, bWidth: Int, bHeight: Int, targetWidth: Int): Pair<Int, Int> {
        val width = minOf(targetWidth, aWidth, bWidth)
        val aScaledHeight = (aHeight.toLong() * width / aWidth).toInt()
        val bScaledHeight = (bHeight.toLong() * width / bWidth).toInt()
        return width to min(aScaledHeight, bScaledHeight)
    }

    /** The centre [width] × [height] of [frame]. */
    fun crop(frame: ArgbFrame, width: Int, height: Int): ArgbFrame {
        require(width <= frame.width && height <= frame.height) { "Crop is larger than the frame" }
        val left = (frame.width - width) / 2
        val top = (frame.height - height) / 2
        val out = IntArray(width * height)
        for (y in 0 until height) System.arraycopy(frame.pixels, (top + y) * frame.width + left, out, y * width, width)
        return ArgbFrame(width, height, out)
    }

    fun toMarkdown(report: ComparisonReport): String = buildString {
        appendLine("# PresetCam vs ${report.referenceName}")
        appendLine()
        appendLine(report.summary)
        appendLine()
        appendLine("Measured on the shared centre area, ${report.width}×${report.height}.")
        appendLine()
        appendLine("| Metric | PresetCam | ${report.referenceName} | Result |")
        appendLine("|---|---|---|---|")
        report.results.forEach {
            appendLine("| ${it.name} | ${fmt(it.presetCam)} | ${fmt(it.reference)} | ${label(it.outcome)}: ${it.note} |")
        }
        appendLine()
        report.caveats.forEach { appendLine("- $it") }
    }

    fun label(outcome: Outcome): String = when (outcome) {
        Outcome.AHEAD -> "PresetCam ahead"
        Outcome.SAME -> "Same"
        Outcome.BEHIND -> "PresetCam behind"
        Outcome.NOT_SCORED -> "Not scored"
    }

    private fun summary(results: List<MetricResult>): String {
        val ahead = results.filter { it.outcome == Outcome.AHEAD }.map { it.name.lowercase(Locale.US) }
        val behind = results.filter { it.outcome == Outcome.BEHIND }.map { it.name.lowercase(Locale.US) }
        return when {
            ahead.isEmpty() && behind.isEmpty() -> "Level on every scored measure."
            behind.isEmpty() -> "PresetCam is ahead on ${ahead.joinToString()} and level on the rest."
            ahead.isEmpty() -> "PresetCam is behind on ${behind.joinToString()} and level on the rest."
            else -> "PresetCam is ahead on ${ahead.joinToString()} and behind on ${behind.joinToString()}."
        }
    }

    private fun score(name: String, ours: Float, theirs: Float, better: Better, scored: Boolean, tie: Float): MetricResult {
        if (!scored) return MetricResult(name, ours, theirs, Outcome.NOT_SCORED, "Brightness differs too much")
        val reference = max(abs(theirs), MIN_NOISE)
        val change = (ours - theirs) / reference
        val outcome = when {
            abs(change) <= tie -> Outcome.SAME
            (change < 0) == (better == Better.LOWER) -> Outcome.AHEAD
            else -> Outcome.BEHIND
        }
        val note = if (outcome == Outcome.SAME) "within ${(tie * PERCENT).roundToInt()}%" else "${(abs(change) * PERCENT).roundToInt()}% ${if (change < 0) "lower" else "higher"}"
        return MetricResult(name, ours, theirs, outcome, note)
    }

    private fun scorePoints(name: String, ours: Float, theirs: Float): MetricResult {
        val gap = ours - theirs
        val outcome = when {
            abs(gap) <= CLIP_TIE_POINTS -> Outcome.SAME
            gap < 0 -> Outcome.AHEAD
            else -> Outcome.BEHIND
        }
        return MetricResult(name, ours, theirs, outcome, String.format(Locale.US, "%+.1f points", gap))
    }

    private fun scoreCast(a: PhotoMetrics, b: PhotoMetrics, reliable: Boolean): MetricResult {
        val ours = max(abs(a.castRed), abs(a.castBlue))
        val theirs = max(abs(b.castRed), abs(b.castBlue))
        if (!reliable) return MetricResult("White balance cast", ours, theirs, Outcome.NOT_SCORED, "Not enough neutral areas")
        val outcome = when {
            abs(ours - theirs) <= CAST_TIE_LEVELS -> Outcome.SAME
            ours < theirs -> Outcome.AHEAD
            else -> Outcome.BEHIND
        }
        return MetricResult("White balance cast", ours, theirs, outcome, "PresetCam ${castName(a)}, other ${castName(b)}")
    }

    /** Words for a cast: red minus green and blue minus green in near-neutral areas. */
    fun castName(m: PhotoMetrics): String {
        val warm = m.castRed - m.castBlue
        val green = -(m.castRed + m.castBlue) / 2f
        val parts = mutableListOf<String>()
        if (warm > CAST_TIE_LEVELS) parts += "warm" else if (warm < -CAST_TIE_LEVELS) parts += "cool"
        if (green > CAST_TIE_LEVELS) parts += "green" else if (green < -CAST_TIE_LEVELS) parts += "magenta"
        return if (parts.isEmpty()) "neutral" else parts.joinToString(" and ")
    }

    private class Tile(val energy: Float, val noise: Float)

    private fun tiles(luma: Plane): List<Tile> {
        val out = mutableListOf<Tile>()
        val gradient = FrameStats.gradient(luma)
        var ty = 0
        while (ty + TILE <= luma.height) {
            var tx = 0
            while (tx + TILE <= luma.width) {
                val values = FloatArray(TILE * TILE)
                var energy = 0.0
                for (y in 0 until TILE) {
                    for (x in 0 until TILE) {
                        val i = (ty + y) * luma.width + tx + x
                        values[y * TILE + x] = luma.values[i]
                        energy += gradient.values[i]
                    }
                }
                out += Tile((energy / values.size).toFloat(), FrameStats.noiseSigma(Plane(TILE, TILE, values)))
                tx += TILE
            }
            ty += TILE
        }
        return out
    }

    /** Mean (R − G, B − G) over tiles that are mid-grey and nearly colourless. */
    private fun cast(frame: ArgbFrame): Triple<Float, Float, Int> {
        var red = 0.0
        var blue = 0.0
        var count = 0
        var ty = 0
        while (ty + TILE <= frame.height) {
            var tx = 0
            while (tx + TILE <= frame.width) {
                var r = 0L
                var g = 0L
                var b = 0L
                for (y in ty until ty + TILE) {
                    for (x in tx until tx + TILE) {
                        val p = frame.pixels[y * frame.width + x]
                        r += (p shr 16) and BYTE
                        g += (p shr 8) and BYTE
                        b += p and BYTE
                    }
                }
                val n = (TILE * TILE).toFloat()
                val mr = r / n
                val mg = g / n
                val mb = b / n
                val chroma = max(mr, max(mg, mb)) - min(mr, min(mg, mb))
                if (mg in NEUTRAL_LUMA && chroma <= NEUTRAL_CHROMA) {
                    red += mr - mg
                    blue += mb - mg
                    count++
                }
                tx += TILE
            }
            ty += TILE
        }
        return if (count == 0) Triple(0f, 0f, 0) else Triple((red / count).toFloat(), (blue / count).toFloat(), count)
    }

    private fun percentile(hist: IntArray, total: Int, fraction: Float): Int {
        val target = (total * fraction).toLong()
        var seen = 0L
        hist.forEachIndexed { level, count ->
            seen += count
            if (seen > target) return level
        }
        return hist.size - 1
    }

    private fun fmt(value: Float): String = String.format(Locale.US, "%.2f", value)

    private const val TILE: Int = 32
    private const val FLAT_FRACTION: Int = 5
    private const val TEXTURED_FRACTION: Int = 4
    private const val LEVELS: Float = 255f
    private const val HIST: Int = 256
    private const val BYTE: Int = 0xFF
    private const val CLIP: Int = 254
    private const val CRUSH: Int = 2
    private const val LOW_PERCENTILE: Float = 0.01f
    private const val HIGH_PERCENTILE: Float = 0.99f
    private const val PERCENT: Float = 100f
    private const val MIN_NOISE: Float = 0.05f
    private val NEUTRAL_LUMA: ClosedFloatingPointRange<Float> = 60f..230f
    private const val NEUTRAL_CHROMA: Float = 24f
}
