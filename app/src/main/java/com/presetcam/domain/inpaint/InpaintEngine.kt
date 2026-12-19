package com.presetcam.domain.inpaint

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** What the user asked the brush to do. */
enum class InpaintMode {
    /** Remove the painted object: heal for small spots, content-aware fill for the rest. */
    REMOVE,

    /** Lightroom-style heal: copy texture from a source spot, blend its tone to the surroundings. */
    HEAL,

    /** Clone stamp: copy a source spot as it is, with a soft edge. */
    CLONE,
}

/** How the painted area was actually filled. */
enum class FillMethod(val label: String) {
    HEAL("Heal"),
    CLONE("Clone"),
    CONTENT_AWARE("Content-aware fill"),
    AI_GUIDED("AI fill"),
}

/** The painted mask, placed in photo coordinates, so a 50 MP photo needs no 50 MP mask. */
class PlacedMask(val left: Int, val top: Int, val mask: HoleMask) {
    val right: Int get() = left + mask.width
    val bottom: Int get() = top + mask.height

    /** The hole's bounds in photo coordinates, or null when nothing is painted. */
    fun bounds(): IntRect? = mask.bounds()?.let { IntRect(it.left + left, it.top + top, it.right + left, it.bottom + top) }

    fun isHole(x: Int, y: Int): Boolean {
        val mx = x - left
        val my = y - top
        return mx >= 0 && my >= 0 && mx < mask.width && my < mask.height && mask[mx, my]
    }

    companion object {
        /** Places a soft 0..1 brush plane (BrushMask output) of [width]×[height] at ([left], [top]). */
        fun fromAlpha(left: Int, top: Int, width: Int, height: Int, alpha: FloatArray, threshold: Float = 0.5f): PlacedMask =
            PlacedMask(left, top, HoleMask.fromAlpha(width, height, alpha, threshold))
    }
}

/**
 * @property source for [InpaintMode.HEAL] and [InpaintMode.CLONE]: where to copy from, or null to
 *   let [HealSourceFinder] choose.
 * @property protect pixels the fill must never copy from (faces, a second object).
 * @property allowAi let a downloaded AI model lay out large fills.
 */
data class InpaintRequest(
    val mode: InpaintMode = InpaintMode.REMOVE,
    val source: SourceOffset? = null,
    val protect: PlacedMask? = null,
    val allowAi: Boolean = true,
)

/**
 * @property edgeGrowPx the painted mask grows by this much (at full size) before filling, so the
 *   object's soft edge and contact shadow line go with it.
 * @property contextScale context kept around the hole for the fill to copy from, as a multiple of
 *   the hole's larger side; never less than [minContextPx].
 * @property maxWorkPixels the fill runs on at most this many pixels; bigger areas are filled on a
 *   smaller copy and their full-size detail is carried back from the matched source pixels.
 * @property maxHoleFraction holes covering more of the photo than this are refused: nothing a
 *   patch-based fill makes from what's left would look real.
 * @property healMaxSide in [InpaintMode.REMOVE], spots up to this size (work pixels) are healed
 *   from a source when a good one exists, as Lightroom does for blemishes and dust.
 * @property healMaxCost the largest ring mismatch at which a found heal source counts as good.
 * @property aiMinSide holes at least this size (work pixels) use the AI model as a guide when
 *   one is available and allowed.
 */
data class InpaintSettings(
    val patchMatch: PatchMatchSettings = PatchMatchSettings(),
    val edgeGrowPx: Float = 2f,
    val contextScale: Float = 1.25f,
    val minContextPx: Int = 48,
    val maxWorkPixels: Int = 3_000_000,
    val maxHoleFraction: Float = 0.35f,
    val healMaxSide: Int = 80,
    val healMaxCost: Float = 0.004f,
    val aiMinSide: Int = 120,
)

/** A loaded AI model and its runner, offered to the engine when the gate allowed it. */
class AiFillBackend(val model: AiFillModel, val runner: AiFillRunner)

sealed interface InpaintResult {
    /**
     * @property changed the photo rectangle that was rewritten.
     * @property quality 0..1, how well the fill matched its surroundings (1 = perfect); below
     *   about 0.5 the editor can suggest AI fill or a smaller stroke.
     * @property note one plain line for the editor, or null.
     */
    data class Done(
        val changed: IntRect,
        val method: FillMethod,
        val millis: Long,
        val quality: Float,
        val workScale: Float,
        val note: String? = null,
    ) : InpaintResult

    data class Refused(val reason: String) : InpaintResult
}

/**
 * Remove, heal and clone for the editor. Works in place on the photo's ARGB pixels and only ever
 * unpacks the crop around the stroke.
 *
 * Remove: grow the stroke a little, take the hole plus generous context, fill it with
 * [PatchMatchInpainter] (optionally starting from an AI model's layout), then [PoissonBlender]
 * matches the fill's tone to the real pixels around it. Small spots with a good nearby source are
 * healed instead, which keeps texture best of all.
 *
 * Heal: copy from a source spot (chosen or found), then Poisson blend.
 * Clone: copy from a source spot with a feathered edge.
 */
class InpaintEngine(private val settings: InpaintSettings = InpaintSettings()) {
    private val inpainter = PatchMatchInpainter(settings.patchMatch)

    fun apply(
        pixels: IntArray,
        width: Int,
        height: Int,
        stroke: PlacedMask,
        request: InpaintRequest = InpaintRequest(),
        ai: AiFillBackend? = null,
        cancel: CancelSignal = CancelSignal.NEVER,
        clock: () -> Long = System::currentTimeMillis,
    ): InpaintResult {
        require(pixels.size == width * height) { "Pixel count ${pixels.size} is not $width×$height" }
        val started = clock()
        val strokeBounds = stroke.bounds()?.let { clip(it, width, height) }
        if (strokeBounds == null || strokeBounds.isEmpty) return InpaintResult.Refused("Paint over what you want to remove first")
        val painted = countHoles(stroke, strokeBounds)
        if (painted > settings.maxHoleFraction * width.toLong() * height) {
            return InpaintResult.Refused("That covers too much of the photo to fill naturally. Paint a smaller area.")
        }
        val grow = if (request.mode == InpaintMode.REMOVE) settings.edgeGrowPx else 0f
        val holeSide = max(strokeBounds.width, strokeBounds.height)
        val context = max(settings.minContextPx, (holeSide * settings.contextScale).roundToInt())
        val growPx = ceil(grow).toInt()
        val work = strokeBounds.expandedBy(context + growPx, width, height)
        val scale = min(1f, sqrt(settings.maxWorkPixels.toFloat() / work.area.toFloat()))
        val ww = max(1, (work.width * scale).roundToInt())
        val wh = max(1, (work.height * scale).roundToInt())
        val sx = work.width.toFloat() / ww
        val sy = work.height.toFloat() / wh

        val base = if (scale >= 1f) InpaintImage.fromArgbRegion(pixels, width, work) else scaledCrop(pixels, width, work, ww, wh)
        var hole = workMask(stroke, work, ww, wh, sx, sy)
        if (grow > 0f) hole = hole.dilated(grow / sx)
        if (hole.isEmpty) return InpaintResult.Refused("The painted area is too thin to fill")
        val protect = request.protect?.let { workMask(it, work, ww, wh, sx, sy) }?.let { p ->
            HoleMask(ww, wh, BooleanArray(ww * wh) { p.hole[it] && !hole.hole[it] })
        }

        val outcome = when (request.mode) {
            InpaintMode.CLONE -> clone(base, hole, protect, request.source?.let { scaleOffset(it, sx, sy) })
            InpaintMode.HEAL -> heal(base, hole, protect, request.source?.let { scaleOffset(it, sx, sy) }, cancel)
            InpaintMode.REMOVE -> remove(base, hole, protect, request.allowAi, ai, cancel)
        } ?: return InpaintResult.Refused("There's no clean area nearby to copy from. Try content-aware remove or paint a smaller spot.")

        val changed = writeBack(pixels, width, work, scale, base, outcome, hole)
        val note = when {
            outcome.quality < 0.45f && outcome.method != FillMethod.AI_GUIDED -> "The photo has little that matches here; AI fill or a smaller stroke may look better"
            scale < 1f -> null
            else -> null
        }
        return InpaintResult.Done(changed, outcome.method, clock() - started, outcome.quality, scale, note)
    }

    /** A fill at work scale, before it is written back. */
    private class Outcome(
        val image: InpaintImage,
        val alpha: FloatArray,
        val method: FillMethod,
        val quality: Float,
        /** Per work pixel inside the hole: the work pixel its detail should come from, or −1. */
        val detailSource: IntArray?,
        val detailOffset: SourceOffset?,
    )

    private fun remove(base: InpaintImage, hole: HoleMask, protect: HoleMask?, allowAi: Boolean, ai: AiFillBackend?, cancel: CancelSignal): Outcome? {
        val b = hole.bounds() ?: return null
        val side = max(b.width, b.height)
        if (side <= settings.healMaxSide) {
            val found = HealSourceFinder.find(base, hole, protect)
            if (found != null && found.cost <= settings.healMaxCost) {
                return healWith(base, hole, found.offset, found.cost, cancel)
            }
        }
        var guide: InpaintImage? = null
        var method = FillMethod.CONTENT_AWARE
        if (allowAi && ai != null && side >= settings.aiMinSide) {
            val window = AiFill.window(b, base.width, base.height, ai.model)
            val inputs = AiFill.prepare(base, hole, window, ai.model)
            val output = runCatching { ai.runner.run(inputs) }.getOrNull()
            if (output != null && output.size == 3 * window.size * window.size) {
                guide = AiFill.guide(base, output, window, ai.model)
                method = FillMethod.AI_GUIDED
            }
        }
        val filled = inpainter.fill(base, hole, protect, guide, cancel)
        val region = HoleMask(base.width, base.height, BooleanArray(base.pixelCount) { filled.synthesisRegion.hole[it] || hole.hole[it] })
        val blended = PoissonBlender.blend(base, filled.synthesis, region, hole, cancel = cancel)
        val alpha = changeAlpha(base, blended.image, region)
        return Outcome(blended.image, alpha, method, qualityOf(filled.meanPatchDistance, blended.correction), filled.sourceOf, null)
    }

    private fun heal(base: InpaintImage, hole: HoleMask, protect: HoleMask?, source: SourceOffset?, cancel: CancelSignal): Outcome? {
        if (source != null) {
            if (!HealSourceFinder.isUsable(base.width, base.height, hole, source)) return null
            return healWith(base, hole, source, null, cancel)
        }
        val found = HealSourceFinder.find(base, hole, protect) ?: return null
        return healWith(base, hole, found.offset, found.cost, cancel)
    }

    private fun healWith(base: InpaintImage, hole: HoleMask, offset: SourceOffset, cost: Float?, cancel: CancelSignal): Outcome {
        val b = hole.bounds()!!
        val ring = InpaintMath.clampInt(max(b.width, b.height) / 6, 3, 10).toFloat()
        val region = hole.dilated(ring)
        val copied = HealSourceFinder.shiftedCopy(base, region, offset)
        val blended = PoissonBlender.blend(base, copied, region, hole, cancel = cancel)
        val alpha = changeAlpha(base, blended.image, region)
        val q = if (cost == null) qualityOf(0f, blended.correction) else qualityOf(cost, blended.correction)
        return Outcome(blended.image, alpha, FillMethod.HEAL, q, null, offset)
    }

    private fun clone(base: InpaintImage, hole: HoleMask, protect: HoleMask?, source: SourceOffset?): Outcome? {
        val offset = source?.takeIf { HealSourceFinder.isUsable(base.width, base.height, hole, it) }
            ?: if (source == null) HealSourceFinder.find(base, hole, protect)?.offset else null
        if (offset == null) return null
        val b = hole.bounds()!!
        val feather = InpaintMath.clampInt(max(b.width, b.height) / 10, 1, 6).toFloat()
        val a = hole.featherAlpha(feather)
        val region = HoleMask(base.width, base.height, BooleanArray(base.pixelCount) { a[it] > 0f })
        val copied = HealSourceFinder.shiftedCopy(base, region, offset)
        val out = base.copy()
        for (i in 0 until base.pixelCount) {
            val t = a[i]
            if (t <= 0f) continue
            for (c in 0 until 3) out.data[i * 3 + c] = base.data[i * 3 + c] * (1 - t) + copied.data[i * 3 + c] * t
        }
        return Outcome(out, a, FillMethod.CLONE, 1f, null, offset)
    }

    /** 1 where the result differs from the input, so write-back only touches changed pixels. */
    private fun changeAlpha(base: InpaintImage, out: InpaintImage, region: HoleMask): FloatArray =
        FloatArray(base.pixelCount) { i -> if (region.hole[i] && (base.data[i * 3] != out.data[i * 3] || base.data[i * 3 + 1] != out.data[i * 3 + 1] || base.data[i * 3 + 2] != out.data[i * 3 + 2])) 1f else 0f }

    /**
     * Maps patch error and Poisson correction to 0..1. A mean squared error of 0.01 per channel
     * (about 25 of 255 levels) or a mean correction of 0.12 is a poor match.
     */
    private fun qualityOf(meanSquaredError: Float, correction: Float): Float {
        val e = sqrt(max(0f, meanSquaredError)) / 0.1f
        val c = correction / 0.12f
        return (1f - 0.6f * min(1f, e) - 0.4f * min(1f, c)).coerceIn(0f, 1f)
    }

    private fun writeBack(pixels: IntArray, stride: Int, work: IntRect, scale: Float, base: InpaintImage, o: Outcome, hole: HoleMask): IntRect {
        val ww = base.width
        var minX = Int.MAX_VALUE
        var minY = Int.MAX_VALUE
        var maxX = -1
        var maxY = -1
        if (scale >= 1f) {
            for (y in 0 until base.height) for (x in 0 until ww) {
                val i = y * ww + x
                if (o.alpha[i] <= 0f) continue
                val px = work.left + x
                val py = work.top + y
                pixels[py * stride + px] = o.image.argbAt(i)
                minX = min(minX, px); maxX = max(maxX, px); minY = min(minY, py); maxY = max(maxY, py)
            }
        } else {
            DetailTransfer.write(pixels, stride, work, base, o.image, o.alpha, hole, o.detailSource, o.detailOffset)?.let { r ->
                minX = r.left; minY = r.top; maxX = r.right - 1; maxY = r.bottom - 1
            }
        }
        return if (maxX < 0) IntRect(work.left, work.top, work.left, work.top) else IntRect(minX, minY, maxX + 1, maxY + 1)
    }

    private fun scaleOffset(o: SourceOffset, sx: Float, sy: Float): SourceOffset = SourceOffset((o.dx / sx).roundToInt(), (o.dy / sy).roundToInt())

    private fun clip(r: IntRect, w: Int, h: Int): IntRect = IntRect(max(0, r.left), max(0, r.top), min(w, r.right), min(h, r.bottom))

    private fun countHoles(stroke: PlacedMask, within: IntRect): Long {
        var n = 0L
        for (y in within.top until within.bottom) for (x in within.left until within.right) if (stroke.isHole(x, y)) n++
        return n
    }

    /** The stroke at work scale: a work pixel is a hole when any photo pixel it covers is one. */
    private fun workMask(stroke: PlacedMask, work: IntRect, ww: Int, wh: Int, sx: Float, sy: Float): HoleMask {
        val m = HoleMask(ww, wh)
        val b = stroke.bounds() ?: return m
        val l = max(b.left, work.left)
        val t = max(b.top, work.top)
        val r = min(b.right, work.right)
        val btm = min(b.bottom, work.bottom)
        for (y in t until btm) for (x in l until r) {
            if (!stroke.isHole(x, y)) continue
            val wx = min(ww - 1, ((x - work.left) / sx).toInt())
            val wy = min(wh - 1, ((y - work.top) / sy).toInt())
            m[wx, wy] = true
        }
        return m
    }

    /** Box-averaged crop of [rect] at [ww]×[wh], straight from ARGB. */
    private fun scaledCrop(pixels: IntArray, stride: Int, rect: IntRect, ww: Int, wh: Int): InpaintImage {
        val out = InpaintImage(ww, wh)
        val sums = DoubleArray(ww * wh * 3)
        val counts = IntArray(ww * wh)
        val sx = rect.width.toFloat() / ww
        val sy = rect.height.toFloat() / wh
        for (y in rect.top until rect.bottom) {
            val wy = min(wh - 1, ((y - rect.top) / sy).toInt())
            for (x in rect.left until rect.right) {
                val wx = min(ww - 1, ((x - rect.left) / sx).toInt())
                val p = pixels[y * stride + x]
                val i = wy * ww + wx
                sums[i * 3] += ((p shr 16) and 0xFF).toDouble()
                sums[i * 3 + 1] += ((p shr 8) and 0xFF).toDouble()
                sums[i * 3 + 2] += (p and 0xFF).toDouble()
                counts[i]++
            }
        }
        for (i in 0 until ww * wh) {
            val c = max(1, counts[i]) * 255.0
            out.data[i * 3] = (sums[i * 3] / c).toFloat()
            out.data[i * 3 + 1] = (sums[i * 3 + 1] / c).toFloat()
            out.data[i * 3 + 2] = (sums[i * 3 + 2] / c).toFloat()
        }
        return out
    }
}
