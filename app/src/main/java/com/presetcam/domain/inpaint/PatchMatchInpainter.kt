package com.presetcam.domain.inpaint

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Lets a long fill stop early when the user leaves the editor or starts a new stroke. */
fun interface CancelSignal {
    fun isCancelled(): Boolean

    companion object {
        val NEVER: CancelSignal = CancelSignal { false }
    }
}

class InpaintCancelledException : RuntimeException("Fill was cancelled")

/**
 * @property patchRadius patches are (2r+1)² pixels; 3 (7×7) is the usual balance between keeping
 *   structure and copying fine texture.
 * @property coarsestHoleSide the pyramid gets deep enough that the hole is at most this many pixels
 *   across at the coarsest level, where the rough layout of the fill is decided.
 * @property emCoarse fill-and-vote rounds at the coarsest level; they fall to [emFine] at the finest.
 * @property searchPerEm PatchMatch sweeps (propagation and random search) per round.
 * @property maxSearchPixels levels with more pixels than this skip the random search and only
 *   refine the match found one level down, then vote. Full-size pixels are still copied, so
 *   texture stays sharp, at a fraction of the time.
 * @property boundaryConfidence Wexler's confidence: a patch k pixels inside the hole counts
 *   `boundaryConfidence^-k` as much as one at the edge, so what touches real pixels wins.
 */
data class PatchMatchSettings(
    val patchRadius: Int = 3,
    val coarsestHoleSide: Int = 14,
    val maxLevels: Int = 9,
    val emCoarse: Int = 10,
    val emFine: Int = 4,
    val searchPerEm: Int = 3,
    val maxSearchPixels: Int = 1_500_000,
    val boundaryConfidence: Float = 1.3f,
    val seed: Int = 7,
) {
    init {
        require(patchRadius in 1..6) { "Patch radius must be 1..6" }
        require(emCoarse >= 1 && emFine >= 1 && searchPerEm >= 1) { "Iterations must be positive" }
    }

    val patchSide: Int get() = 2 * patchRadius + 1
}

/**
 * What a fill produced.
 *
 * @property image the input with every hole pixel replaced.
 * @property synthesis the same, but also re-synthesised in the ring of known pixels that a patch
 *   reaching into the hole covers ([synthesisRegion]). The Poisson blend uses this ring to see
 *   how far the fill's colour drifts from the real surroundings and corrects it smoothly.
 * @property sourceOf for each target pixel, the pixel index its own patch was matched to (−1
 *   elsewhere); used to carry full-resolution detail when the fill ran on a smaller copy.
 * @property meanPatchDistance mean squared colour error per channel of the chosen patches over
 *   the hole at the finest searched level; high values mean the photo held nothing that fits.
 */
class PatchMatchResult(
    val image: InpaintImage,
    val synthesis: InpaintImage,
    val synthesisRegion: HoleMask,
    val levels: Int,
    val searchedLevels: Int,
    val meanPatchDistance: Float,
    val sourceOf: IntArray,
)

/**
 * Content-aware fill: multi-scale PatchMatch (Barnes et al. 2009) inside Wexler, Shechtman and
 * Irani's expectation–maximisation completion, the method behind classic content-aware fill.
 *
 * At each pyramid level, from coarse to fine:
 * 1. For every patch that touches the hole, PatchMatch finds the most similar patch made only of
 *    known pixels, by propagating good matches to neighbours and searching randomly at
 *    shrinking radii.
 * 2. Every hole pixel becomes the weighted mean of what the overlapping matched patches say it
 *    should be (good matches near real pixels count most).
 * 3. Repeat; then upsample the matches to the next level.
 *
 * Only real photo pixels are ever copied, so the fill keeps the photo's own grain and detail.
 * An optional [guide] (for example an AI model's low-resolution fill) replaces the rough
 * starting fill, so the AI decides the layout and PatchMatch adds full-resolution texture.
 */
class PatchMatchInpainter(private val settings: PatchMatchSettings = PatchMatchSettings()) {
    private val r = settings.patchRadius

    /**
     * Fills [mask]'s hole in [image].
     *
     * @param exclude extra pixels the fill must not copy from (another object, a face).
     * @param guide optional rough fill at any size, used as the starting point.
     */
    fun fill(
        image: InpaintImage,
        mask: HoleMask,
        exclude: HoleMask? = null,
        guide: InpaintImage? = null,
        cancel: CancelSignal = CancelSignal.NEVER,
    ): PatchMatchResult {
        require(image.width == mask.width && image.height == mask.height) { "Mask and image sizes differ" }
        require(exclude == null || (exclude.width == mask.width && exclude.height == mask.height)) { "Exclude mask size differs" }
        val bounds = mask.bounds()
        if (bounds == null) {
            return PatchMatchResult(image.copy(), image.copy(), HoleMask(image.width, image.height), 0, 0, 0f, IntArray(image.pixelCount) { -1 })
        }
        val forbidden = if (exclude == null) mask else HoleMask(mask.width, mask.height, BooleanArray(mask.hole.size) { mask.hole[it] || exclude.hole[it] })
        val levelCount = levelCount(bounds, image.width, image.height)
        val images = ArrayList<InpaintImage>(levelCount)
        val holes = ArrayList<HoleMask>(levelCount)
        val forbids = ArrayList<HoleMask>(levelCount)
        images += image
        holes += mask
        forbids += forbidden
        for (l in 1 until levelCount) {
            images += images[l - 1].downsample(2)
            holes += holes[l - 1].downsample(2)
            forbids += forbids[l - 1].downsample(2)
        }
        val random = Random(settings.seed)
        var level: Level? = null
        var searched = 0
        var meanDist = 0f
        for (l in levelCount - 1 downTo 0) {
            if (cancel.isCancelled()) throw InpaintCancelledException()
            val work = images[l].copy()
            val next = Level(work, holes[l], forbids[l], random)
            if (next.validCount == 0) {
                // Nothing at this level is a clean source patch (the hole fills the frame):
                // keep the smooth fill and go on, a finer level may have sources.
                next.diffuseFill()
                level = null
                continue
            }
            val coarse = level
            if (coarse == null) {
                if (guide != null) next.seedFromGuide(guide) else next.diffuseFill()
                next.randomInit()
            } else {
                next.seedFromCoarser(coarse)
                next.upsampleNnf(coarse)
            }
            val search = work.pixelCount <= settings.maxSearchPixels
            val rounds = if (!search) 1 else emRounds(l, levelCount)
            for (em in 0 until rounds) {
                if (cancel.isCancelled()) throw InpaintCancelledException()
                val sweeps = if (coarse == null && em == 0) settings.searchPerEm * 2 else settings.searchPerEm
                for (s in 0 until sweeps) next.sweep(forward = (s % 2 == 0), randomSearch = search, cancel = cancel)
                next.vote(intoRing = false)
            }
            if (search) {
                searched++
                meanDist = next.meanHoleDistance()
            }
            level = next
        }
        val finest = level
        val out = images[0].copy()
        val synth: InpaintImage
        val region: HoleMask
        val sources: IntArray
        if (finest == null) {
            // No level had any clean source: fall back to the smooth fill.
            val lone = Level(out, mask, forbidden, random)
            lone.diffuseFill()
            synth = out.copy()
            region = mask.copy()
            sources = IntArray(out.pixelCount) { -1 }
        } else {
            System.arraycopy(finest.img.data, 0, out.data, 0, out.data.size)
            synth = finest.voteSynthesis()
            region = HoleMask(out.width, out.height, finest.target.copyOf())
            sources = finest.nnf.copyOf()
        }
        return PatchMatchResult(out, synth, region, levelCount, searched, meanDist, sources)
    }

    private fun levelCount(bounds: IntRect, w: Int, h: Int): Int {
        var levels = 1
        var side = max(bounds.width, bounds.height)
        var lw = w
        var lh = h
        val minSide = settings.patchSide * 3
        while (levels < settings.maxLevels && side > settings.coarsestHoleSide && (lw + 1) / 2 >= minSide && (lh + 1) / 2 >= minSide) {
            side = (side + 1) / 2
            lw = (lw + 1) / 2
            lh = (lh + 1) / 2
            levels++
        }
        return levels
    }

    private fun emRounds(level: Int, levelCount: Int): Int {
        if (levelCount <= 1) return settings.emCoarse
        val t = level.toFloat() / (levelCount - 1)
        return (settings.emFine + (settings.emCoarse - settings.emFine) * t + 0.5f).toInt()
    }

    /** One pyramid level: its image (hole being filled), the matches and their weights. */
    private inner class Level(val img: InpaintImage, val hole: HoleMask, forbidden: HoleMask, val random: Random) {
        val w = img.width
        val h = img.height
        val n = w * h

        /** True where a patch centred here may be copied: inside the image and fully known. */
        val valid = BooleanArray(n)
        val validList: IntArray

        /** True where a patch centred here touches the hole: these need a match. */
        val target = BooleanArray(n)
        val targets: IntArray
        val nnf = IntArray(n) { -1 }
        val dist = FloatArray(n) { Float.MAX_VALUE }

        /** Wexler's spatial confidence per target centre. */
        val confidence = FloatArray(n)

        init {
            val forbidSum = integral(forbidden.hole)
            val holeSum = integral(hole.hole)
            var vc = 0
            var tc = 0
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (x >= r && y >= r && x < w - r && y < h - r && boxCount(forbidSum, x - r, y - r, x + r, y + r) == 0) {
                    valid[i] = true
                    vc++
                }
                val x0 = max(0, x - r)
                val y0 = max(0, y - r)
                val x1 = min(w - 1, x + r)
                val y1 = min(h - 1, y + r)
                if (boxCount(holeSum, x0, y0, x1, y1) > 0) {
                    target[i] = true
                    tc++
                }
            }
            validList = IntArray(vc)
            targets = IntArray(tc)
            var a = 0
            var b = 0
            for (i in 0 until n) {
                if (valid[i]) validList[a++] = i
                if (target[i]) targets[b++] = i
            }
            val distKnown = hole.distanceToKnown()
            val base = settings.boundaryConfidence.toDouble()
            for (i in targets) confidence[i] = base.pow(-distKnown[i].toDouble().coerceAtMost(60.0)).toFloat()
        }

        val validCount: Int get() = validList.size

        private fun integral(mask: BooleanArray): IntArray {
            val s = IntArray((w + 1) * (h + 1))
            for (y in 0 until h) {
                var row = 0
                for (x in 0 until w) {
                    if (mask[y * w + x]) row++
                    s[(y + 1) * (w + 1) + x + 1] = s[y * (w + 1) + x + 1] + row
                }
            }
            return s
        }

        private fun boxCount(s: IntArray, x0: Int, y0: Int, x1: Int, y1: Int): Int {
            val W = w + 1
            return s[(y1 + 1) * W + x1 + 1] - s[y0 * W + x1 + 1] - s[(y1 + 1) * W + x0] + s[y0 * W + x0]
        }

        /** Onion-peel fill: each hole layer takes the mean of its already-known neighbours. */
        fun diffuseFill() {
            val known = BooleanArray(n) { !hole.hole[it] }
            val d = img.data
            var frontier = IntArray(0)
            var remaining = n - known.count { it }
            if (remaining == n) {
                // Nothing known at all: mid grey is the only honest guess.
                for (i in 0 until n) img.set(i % w, i / w, 0.5f, 0.5f, 0.5f)
                return
            }
            while (remaining > 0) {
                val layer = ArrayList<Int>()
                for (i in 0 until n) {
                    if (known[i]) continue
                    val x = i % w
                    val y = i / w
                    if ((x > 0 && known[i - 1]) || (x < w - 1 && known[i + 1]) || (y > 0 && known[i - w]) || (y < h - 1 && known[i + w])) layer += i
                }
                frontier = layer.toIntArray()
                for (i in frontier) {
                    val x = i % w
                    val y = i / w
                    var cr = 0f
                    var cg = 0f
                    var cb = 0f
                    var cnt = 0
                    for (dy in -1..1) for (dx in -1..1) {
                        val xx = x + dx
                        val yy = y + dy
                        if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                        val j = yy * w + xx
                        if (!known[j]) continue
                        cr += d[j * 3]
                        cg += d[j * 3 + 1]
                        cb += d[j * 3 + 2]
                        cnt++
                    }
                    d[i * 3] = cr / cnt
                    d[i * 3 + 1] = cg / cnt
                    d[i * 3 + 2] = cb / cnt
                }
                for (i in frontier) known[i] = true
                remaining -= frontier.size
            }
        }

        fun seedFromGuide(guide: InpaintImage) {
            val g = guide.resized(w, h)
            for (i in 0 until n) if (hole.hole[i]) img.set(i % w, i / w, g.data[i * 3], g.data[i * 3 + 1], g.data[i * 3 + 2])
        }

        /** Starts this level's hole from the coarser level's filled image, upsampled. */
        fun seedFromCoarser(coarse: Level) {
            val up = coarse.img.resized(w, h)
            for (i in 0 until n) if (hole.hole[i]) img.set(i % w, i / w, up.data[i * 3], up.data[i * 3 + 1], up.data[i * 3 + 2])
        }

        fun randomInit() {
            for (t in targets) {
                val s = validList[random.nextInt(validList.size)]
                nnf[t] = s
                dist[t] = patchDistance(t, s, Float.MAX_VALUE)
            }
        }

        /** Doubles the coarser level's matches: a pixel's match is twice its parent's, plus its offset. */
        fun upsampleNnf(coarse: Level) {
            for (t in targets) {
                val x = t % w
                val y = t / w
                val cx = min(x / 2, coarse.w - 1)
                val cy = min(y / 2, coarse.h - 1)
                val ci = cy * coarse.w + cx
                var s = -1
                val cs = coarse.nnf[ci]
                if (cs >= 0) {
                    val sx = (cs % coarse.w) * 2 + (x and 1)
                    val sy = (cs / coarse.w) * 2 + (y and 1)
                    s = nearestValid(InpaintMath.clampInt(sx, 0, w - 1), InpaintMath.clampInt(sy, 0, h - 1))
                }
                if (s < 0) s = validList[random.nextInt(validList.size)]
                nnf[t] = s
                dist[t] = patchDistance(t, s, Float.MAX_VALUE)
            }
        }

        private fun nearestValid(x: Int, y: Int): Int {
            for (rad in 0..2) {
                for (dy in -rad..rad) for (dx in -rad..rad) {
                    val xx = x + dx
                    val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val j = yy * w + xx
                    if (valid[j]) return j
                }
            }
            return -1
        }

        /**
         * Mean squared difference per channel between the patch around target [t] (current
         * estimate, hole pixels included) and the patch around source [s]. Target offsets that
         * fall outside the image are skipped. Stops early once the running sum passes [limit].
         */
        fun patchDistance(t: Int, s: Int, limit: Float): Float {
            val d = img.data
            val tx = t % w
            val ty = t / w
            val sx = s % w
            val sy = s / w
            var sum = 0f
            var count = 0
            val y0 = max(-r, -ty)
            val y1 = min(r, h - 1 - ty)
            val x0 = max(-r, -tx)
            val x1 = min(r, w - 1 - tx)
            val budget = if (limit == Float.MAX_VALUE) Float.MAX_VALUE else limit * (x1 - x0 + 1) * (y1 - y0 + 1) * 3
            for (dy in y0..y1) {
                var ti = ((ty + dy) * w + tx + x0) * 3
                var si = ((sy + dy) * w + sx + x0) * 3
                for (dx in x0..x1) {
                    val a = d[ti] - d[si]
                    val b = d[ti + 1] - d[si + 1]
                    val c = d[ti + 2] - d[si + 2]
                    sum += a * a + b * b + c * c
                    ti += 3
                    si += 3
                }
                count += x1 - x0 + 1
                if (sum > budget) return Float.MAX_VALUE
            }
            return sum / (count * 3)
        }

        private fun tryMatch(t: Int, s: Int) {
            if (s < 0 || s >= n || !valid[s] || s == nnf[t]) return
            val dd = patchDistance(t, s, dist[t])
            if (dd < dist[t]) {
                dist[t] = dd
                nnf[t] = s
            }
        }

        /** One PatchMatch sweep: propagate from scan-order neighbours, then random search. */
        fun sweep(forward: Boolean, randomSearch: Boolean, cancel: CancelSignal) {
            val maxRadius = max(w, h)
            val count = targets.size
            for (k in 0 until count) {
                if ((k and 4095) == 0 && cancel.isCancelled()) throw InpaintCancelledException()
                val t = if (forward) targets[k] else targets[count - 1 - k]
                val x = t % w
                val y = t / w
                if (forward) {
                    if (x > 0 && target[t - 1]) {
                        val s = nnf[t - 1]
                        if (s >= 0 && s % w < w - 1) tryMatch(t, s + 1)
                    }
                    if (y > 0 && target[t - w]) {
                        val s = nnf[t - w]
                        if (s >= 0 && s / w < h - 1) tryMatch(t, s + w)
                    }
                } else {
                    if (x < w - 1 && target[t + 1]) {
                        val s = nnf[t + 1]
                        if (s >= 0 && s % w > 0) tryMatch(t, s - 1)
                    }
                    if (y < h - 1 && target[t + w]) {
                        val s = nnf[t + w]
                        if (s >= 0 && s / w > 0) tryMatch(t, s - w)
                    }
                }
                if (randomSearch) {
                    var radius = maxRadius
                    while (radius >= 1) {
                        val best = nnf[t]
                        val bx = best % w
                        val by = best / w
                        val cx = InpaintMath.clampInt(bx + random.nextInt(-radius, radius + 1), r, w - 1 - r)
                        val cy = InpaintMath.clampInt(by + random.nextInt(-radius, radius + 1), r, h - 1 - r)
                        tryMatch(t, cy * w + cx)
                        radius /= 2
                    }
                }
            }
        }

        /** Squared-distance scale for the vote weights: the 75th percentile of match errors. */
        private fun sigma2(): Float {
            val step = max(1, targets.size / 4096)
            val sample = ArrayList<Float>()
            var k = 0
            while (k < targets.size) {
                val dd = dist[targets[k]]
                if (dd != Float.MAX_VALUE) sample += dd
                k += step
            }
            if (sample.isEmpty()) return 1e-3f
            sample.sort()
            return max(1e-4f, sample[(sample.size * 3) / 4])
        }

        private fun weight(t: Int, s2: Float): Float {
            val dd = dist[t]
            if (dd == Float.MAX_VALUE) return 0f
            return confidence[t] * kotlin.math.exp(-dd / (2f * s2))
        }

        /**
         * Rebuilds each hole pixel (and, with [intoRing], each target pixel) as the weighted mean
         * of the matched patches that cover it. Returns the accumulated colours when [intoRing].
         */
        fun vote(intoRing: Boolean): FloatArray? {
            val acc = FloatArray(n * 3)
            val wsum = FloatArray(n)
            val s2 = sigma2()
            val d = img.data
            for (t in targets) {
                val wt = weight(t, s2)
                if (wt <= 0f) continue
                val s = nnf[t]
                val tx = t % w
                val ty = t / w
                val sx = s % w
                val sy = s / w
                for (dy in -r..r) {
                    val py = ty + dy
                    if (py < 0 || py >= h) continue
                    for (dx in -r..r) {
                        val px = tx + dx
                        if (px < 0 || px >= w) continue
                        val p = py * w + px
                        if (!(hole.hole[p] || (intoRing && target[p]))) continue
                        val q = ((sy + dy) * w + sx + dx) * 3
                        acc[p * 3] += wt * d[q]
                        acc[p * 3 + 1] += wt * d[q + 1]
                        acc[p * 3 + 2] += wt * d[q + 2]
                        wsum[p] += wt
                    }
                }
            }
            if (intoRing) {
                for (p in 0 until n) {
                    if (wsum[p] > 0f) {
                        acc[p * 3] /= wsum[p]
                        acc[p * 3 + 1] /= wsum[p]
                        acc[p * 3 + 2] /= wsum[p]
                    } else {
                        acc[p * 3] = d[p * 3]
                        acc[p * 3 + 1] = d[p * 3 + 1]
                        acc[p * 3 + 2] = d[p * 3 + 2]
                    }
                }
                return acc
            }
            for (p in 0 until n) {
                if (!hole.hole[p] || wsum[p] <= 0f) continue
                d[p * 3] = acc[p * 3] / wsum[p]
                d[p * 3 + 1] = acc[p * 3 + 1] / wsum[p]
                d[p * 3 + 2] = acc[p * 3 + 2] / wsum[p]
            }
            // Distances were measured against the old estimate; refresh them for the next round.
            for (t in targets) dist[t] = patchDistance(t, nnf[t], Float.MAX_VALUE)
            return null
        }

        /** The final image re-synthesised over the whole target region, for the Poisson blend. */
        fun voteSynthesis(): InpaintImage = InpaintImage(w, h, vote(intoRing = true)!!)

        fun meanHoleDistance(): Float {
            var sum = 0.0
            var cnt = 0
            for (t in targets) {
                if (!hole.hole[t] || dist[t] == Float.MAX_VALUE) continue
                sum += dist[t]
                cnt++
            }
            return if (cnt == 0) 0f else (sum / cnt).toFloat()
        }
    }
}
