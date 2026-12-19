package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Finds and heals acne, spots and small marks the way a retoucher does with a spot-healing
 * brush, instead of softening the whole face.
 *
 * Detection is a multi-scale blob search (difference of masked means, the classic DoG / LoG
 * detector) on a "spot signal" that rises where skin is darker or redder than the skin around it.
 * Each scale is compared with that scale's own noise on this face, so clean skin finds nothing
 * and real spots stand out whatever the lighting. Every candidate must sit fully inside skin (so
 * beard, brows, lashes, hairline and nostrils never count), be round rather than a line (wrinkles,
 * hairs and lash lines are rejected by the Hessian's eigenvalue ratio) and be small next to its
 * surround (shading on the side of the nose is not a spot).
 *
 * Healing works per spot: the broad colour and light under the spot are filled in from the skin
 * ring around it (normalised convolution, a fast stand-in for a harmonic fill), and real pore
 * texture is copied from a nearby clean patch (the healing brush's donor), so the healed skin
 * keeps its grain instead of turning into a smooth dot.
 */
object SkinHealer {
    /** One spot, in image pixels. [score] is how far above this face's noise it stood. */
    data class Spot(val x: Float, val y: Float, val radius: Float, val score: Float, val red: Boolean)

    /**
     * Spots inside [skin]. [sensitivity] 0..1: at 0 only clear spots, at 1 faint ones too.
     * Moles (dark, not red, larger) are kept unless [sensitivity] is near 1, because they are
     * part of the face.
     */
    fun detect(image: RgbImage, skin: Plane, faceWidth: Float, sensitivity: Float): List<Spot> {
        val s = sensitivity.coerceIn(0f, 1f)
        val factor = max(1, (faceWidth / WORK_FACE_PX).roundToInt())
        val ycc = RetouchEngine.Ycc.of(image)
        val y = Raster.downsample(ycc.y, factor)
        val cr = Raster.downsample(ycc.cr, factor)
        val zone = zone(image, Raster.downsample(skin, factor), y, faceWidth / factor)
        val w = y.width
        val h = y.height
        val signal = Plane(w, h, FloatArray(w * h) { i -> -y.values[i] + RED_WEIGHT * cr.values[i] })
        val redSignal = cr
        val work = faceWidth / factor
        val k = THRESHOLD_STRICT + (THRESHOLD_LOOSE - THRESHOLD_STRICT) * s
        val floor = FLOOR_STRICT + (FLOOR_LOOSE - FLOOR_STRICT) * s

        val bestQ = FloatArray(w * h)
        val bestScale = IntArray(w * h) { -1 }
        val centres = ArrayList<Plane>(SCALES.size)
        val surrounds = ArrayList<Plane>(SCALES.size)
        val redContrast = ArrayList<Plane>(SCALES.size)
        SCALES.forEachIndexed { si, frac ->
            val rc = max(1, (work * frac).roundToInt())
            val rs = rc * 3 + 2
            val centre = RetouchEngine.maskedBlur(signal, zone, rc)
            val surround = RetouchEngine.maskedBlur(signal, zone, rs)
            val cover = Raster.boxBlur(zone, 2 * rc + 1)
            val response = FloatArray(w * h) { i -> centre.values[i] - surround.values[i] }
            val sigma = robustSigma(response, zone)
            val t = max(k * sigma, floor)
            val redC = RetouchEngine.maskedBlur(redSignal, zone, rc)
            val redS = RetouchEngine.maskedBlur(redSignal, zone, rs)
            redContrast += Plane(w, h, FloatArray(w * h) { i -> redC.values[i] - redS.values[i] })
            centres += centre
            surrounds += surround
            for (i in 0 until w * h) {
                if (zone.values[i] < 0.8f || cover.values[i] < INTERIOR) continue
                val q = response[i] / t
                if (q > bestQ[i]) {
                    bestQ[i] = q
                    bestScale[i] = si
                }
            }
        }

        val candidates = ArrayList<Int>()
        for (yy in 1 until h - 1) {
            for (xx in 1 until w - 1) {
                val i = yy * w + xx
                val q = bestQ[i]
                if (q <= 1f) continue
                var isMax = true
                loop@ for (dy in -1..1) for (dx in -1..1) {
                    if ((dx != 0 || dy != 0) && bestQ[i + dy * w + dx] > q) {
                        isMax = false
                        break@loop
                    }
                }
                if (isMax) candidates += i
            }
        }
        candidates.sortByDescending { bestQ[it] }
        val accepted = ArrayList<Spot>()
        for (i in candidates) {
            if (accepted.size >= MAX_SPOTS) break
            val si = bestScale[i]
            val rc = max(1, (work * SCALES[si]).roundToInt())
            val xx = i % w
            val yy = i / w
            if (!isRound(centres[si], xx, yy, rc)) continue
            // Shading test: a "spot" whose surroundings stand out just as much is a shadow or a patch.
            if (hotAround(bestQ, w, h, xx, yy, rc, bestQ[i]) > MAX_HOT_AROUND) continue
            val profile = estimateRadius(signal, zone, xx, yy, rc)
            // A profile much wider than the scale it was found at is a soft patch, not a spot,
            // unless it stands out clearly.
            if (profile > WIDE_PROFILE * rc && bestQ[i] < WIDE_MIN_SCORE) continue
            if (hasTail(centres[si], xx, yy, max(TAIL_RING * rc, profile * TAIL_PAST_EDGE))) continue
            val radius = profile * factor
            val red = redContrast[si].values[i] > RED_SPOT
            val mole = !red && si >= MOLE_SCALE && s < 0.9f
            if (mole) continue
            val cx = (xx + 0.5f) * factor
            val cy = (yy + 0.5f) * factor
            if (accepted.any { hypot(it.x - cx, it.y - cy) < 0.9f * (it.radius + radius) }) continue
            accepted += Spot(cx, cy, radius, bestQ[i], red)
        }
        return accepted
    }

    /** Heals every spot in [spots]; [amount] 0..1 is how fully each one goes. */
    fun heal(image: RgbImage, skin: Plane, spots: List<Spot>, amount: Float) {
        if (amount <= 0f) return
        spots.forEach { healOne(image, skin, it.x, it.y, it.radius, amount) }
    }

    /** Auto mode: finds spots in [skin] and heals them. Returns how many were healed. */
    fun removeSpots(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float): Int {
        if (amount <= 0f) return 0
        val spots = detect(image, skin, faceWidth, sensitivity = AUTO_SENSITIVITY_MIN + (1f - AUTO_SENSITIVITY_MIN) * amount)
        heal(image, skin, spots, strength(amount))
        return spots.size
    }

    /**
     * Manual mode, the spot-healing brush: every small dab is healed as one spot exactly where it
     * was painted; a broad painted area is searched for spots, which are healed, and the rest of
     * it is left alone. Returns how many spots were healed.
     */
    fun healPainted(image: RgbImage, paint: Plane, skin: Plane, faceWidth: Float, amount: Float): Int {
        if (amount <= 0f) return 0
        val w = paint.width
        val h = paint.height
        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)
        val maxDab = faceWidth * MAX_DAB
        var healed = 0
        val broad = Plane(w, h)
        for (start in 0 until w * h) {
            if (seen[start] || paint.values[start] < PAINTED) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            var sx = 0.0
            var sy = 0.0
            var minX = w
            var maxX = 0
            var minY = h
            var maxY = 0
            while (head < tail) {
                val p = queue[head++]
                val px = p % w
                val py = p / w
                sx += px
                sy += py
                minX = min(minX, px)
                maxX = max(maxX, px)
                minY = min(minY, py)
                maxY = max(maxY, py)
                if (px > 0) tail = visit(p - 1, paint, seen, queue, tail)
                if (px < w - 1) tail = visit(p + 1, paint, seen, queue, tail)
                if (py > 0) tail = visit(p - w, paint, seen, queue, tail)
                if (py < h - 1) tail = visit(p + w, paint, seen, queue, tail)
            }
            val n = tail
            val cx = (sx / n).toFloat() + 0.5f
            val cy = (sy / n).toFloat() + 0.5f
            val extent = 0.5f * max(maxX - minX + 1, maxY - minY + 1)
            if (extent <= maxDab) {
                healOne(image, skin, cx, cy, max(1.5f, extent * DAB_FIT), strength(amount))
                healed++
            } else {
                for (q in 0 until n) broad.values[queue[q]] = paint.values[queue[q]]
            }
        }
        if (broad.values.any { it > 0f }) {
            val area = Plane(w, h, FloatArray(w * h) { i -> broad.values[i] * skin.values[i] })
            val spots = detect(image, area, faceWidth, sensitivity = PAINTED_SENSITIVITY_MIN + (1f - PAINTED_SENSITIVITY_MIN) * amount)
            heal(image, skin, spots, strength(amount))
            healed += spots.size
        }
        return healed
    }

    /** Slider to heal strength: half the slider already removes most of a spot. */
    fun strength(amount: Float): Float = min(1f, HEAL_BASE + (1f - HEAL_BASE) * amount * 1.4f) * min(1f, amount * 4f)

    private fun visit(p: Int, paint: Plane, seen: BooleanArray, queue: IntArray, tail: Int): Int {
        if (seen[p] || paint.values[p] < PAINTED) return tail
        seen[p] = true
        queue[tail] = p
        return tail + 1
    }

    /**
     * Where spots may be searched: skin, minus anything dark or rough next to the face's own
     * skin (beard, stubble, brows, hairline, nostrils), so their edges never read as spots.
     */
    private fun zone(image: RgbImage, skin: Plane, y: Plane, work: Float): Plane {
        val w = y.width
        val h = y.height
        val median = weightedMedian(y, skin)
        val r = max(1, (work / 150f).roundToInt())
        val mean = Raster.boxBlur(y, r)
        val sq = Plane(w, h, FloatArray(w * h) { y.values[it] * y.values[it] })
        val meanSq = Raster.boxBlur(sq, r)
        return Plane(w, h, FloatArray(w * h) { i ->
            val sk = skin.values[i]
            if (sk <= 0.05f) return@FloatArray 0f
            val m = mean.values[i]
            val sd = sqrt(max(0f, meanSq.values[i] - m * m))
            val bright = Raster.smoothstep(median * DARK_EDGE_LOW, median * DARK_EDGE_HIGH, m)
            val calm = 1f - Raster.smoothstep(ROUGH_LOW, ROUGH_HIGH, sd)
            Raster.smoothstep(0.3f, 0.7f, sk) * bright * calm
        }).let { raw ->
            // Shrink a little so the edge of beard or hair is never inside the zone.
            val grown = Raster.minFilter(raw, max(1, r))
            Raster.softBlur(grown, 1)
        }
    }

    private fun weightedMedian(plane: Plane, weights: Plane): Float {
        val values = ArrayList<Float>()
        for (i in 0 until plane.size) if (weights.values[i] > 0.6f) values += plane.values[i]
        if (values.isEmpty()) return 0.5f
        values.sort()
        return values[values.size / 2]
    }

    /** Median absolute response inside the zone, scaled to a standard deviation. */
    private fun robustSigma(response: FloatArray, zone: Plane): Float {
        val values = ArrayList<Float>()
        val step = max(1, response.size / SIGMA_SAMPLES)
        var i = 0
        while (i < response.size) {
            if (zone.values[i] > 0.9f) values += abs(response[i])
            i += step
        }
        if (values.size < 16) return 0.01f
        values.sort()
        return max(1e-4f, values[values.size / 2] * MAD_TO_SIGMA)
    }

    /** Share of the ring two to four spot radii out that stands out at least half as much as the spot. */
    private fun hotAround(q: FloatArray, w: Int, h: Int, x: Int, y: Int, rc: Int, peak: Float): Float {
        val inner = 2 * rc + 1
        val outer = 4 * rc + 2
        var hot = 0
        var all = 0
        val step = max(1, rc / 2)
        var dy = -outer
        while (dy <= outer) {
            var dx = -outer
            while (dx <= outer) {
                val d = hypot(dx.toFloat(), dy.toFloat())
                val px = x + dx
                val py = y + dy
                if (d >= inner && d <= outer && px in 0 until w && py in 0 until h) {
                    all++
                    if (q[py * w + px] > 0.5f * peak) hot++
                }
                dx += step
            }
            dy += step
        }
        return if (all == 0) 1f else hot.toFloat() / all
    }

    /**
     * The spot's own size from its profile: the radius where it falls to half its height above
     * the skin around it, widened to take in its soft edge. In work pixels.
     */
    private fun estimateRadius(signal: Plane, zone: Plane, x: Int, y: Int, rc: Int): Float {
        val w = signal.width
        val h = signal.height
        val maxR = rc * 6 + 3
        val sum = FloatArray(maxR + 1)
        val weight = FloatArray(maxR + 1)
        for (dy in -maxR..maxR) {
            val py = y + dy
            if (py !in 0 until h) continue
            for (dx in -maxR..maxR) {
                val px = x + dx
                if (px !in 0 until w) continue
                val d = hypot(dx.toFloat(), dy.toFloat()).roundToInt()
                if (d > maxR) continue
                val z = zone.values[py * w + px]
                if (z <= 0.05f) continue
                sum[d] += z * signal.values[py * w + px]
                weight[d] += z
            }
        }
        val ring = FloatArray(maxR + 1) { if (weight[it] > 0f) sum[it] / weight[it] else Float.NaN }
        val peak = (0..max(1, rc / 2)).mapNotNull { ring[it].takeUnless { v -> v.isNaN() } }.average().toFloat()
        val baseFrom = (maxR * 0.7f).toInt()
        val base = (baseFrom..maxR).mapNotNull { ring[it].takeUnless { v -> v.isNaN() } }.average().toFloat()
        if (peak.isNaN() || base.isNaN() || peak <= base) return SPOT_RADIUS * rc
        val half = base + 0.5f * (peak - base)
        var hm = maxR.toFloat()
        for (r in 1..maxR) {
            val v = ring[r]
            if (!v.isNaN() && v < half) {
                val prev = ring[r - 1].takeUnless { it.isNaN() } ?: half
                hm = r - 1 + (prev - half) / max(1e-6f, prev - v)
                break
            }
        }
        return (hm * HALF_TO_EDGE).coerceIn(rc.toFloat(), rc * 4f + 2f)
    }

    /**
     * True when something just as dark leaves the spot in one direction: the end of a wrinkle,
     * a hair or a crease, not an isolated spot.
     */
    private fun hasTail(centre: Plane, x: Int, y: Int, ringRadius: Float): Boolean {
        val w = centre.width
        val h = centre.height
        val peak = centre.values[y * w + x]
        var count = 0
        var bestK = -1
        var best = -Float.MAX_VALUE
        val inside = ArrayList<Float>(TAIL_SAMPLES)
        for (k in 0 until TAIL_SAMPLES) {
            val t = 2.0 * Math.PI * k / TAIL_SAMPLES
            val px = (x + ringRadius * kotlin.math.cos(t)).roundToInt()
            val py = (y + ringRadius * kotlin.math.sin(t)).roundToInt()
            if (px !in 0 until w || py !in 0 until h) continue
            val v = centre.values[py * w + px]
            inside += v
            count++
            if (v > best) { best = v; bestK = k }
        }
        if (count < TAIL_SAMPLES / 2 || bestK < 0) return false
        inside.sort()
        // Heights are measured against the ring itself, so a spot found at a finer scale than
        // its size is judged by how it stands out, not by the scale's local surround.
        val median = inside[inside.size / 2]
        val height = peak - median
        if (height <= 0f) return true
        if (best - median <= TAIL_SHARE * height) return false
        // A neighbouring spot or a feature sits apart from the spot; a line runs into it.
        // Walk from the spot towards the strongest ring sample: a tail stays raised all the way.
        val t = 2.0 * Math.PI * bestK / TAIL_SAMPLES
        val cx = kotlin.math.cos(t)
        val cy = kotlin.math.sin(t)
        var lowest = Float.MAX_VALUE
        for (s in 1..TAIL_PATH_STEPS) {
            val r = ringRadius * (TAIL_PATH_START + (1f - TAIL_PATH_START) * s / TAIL_PATH_STEPS)
            val px = (x + r * cx).roundToInt()
            val py = (y + r * cy).roundToInt()
            if (px !in 0 until w || py !in 0 until h) continue
            lowest = min(lowest, centre.values[py * w + px])
        }
        return lowest - median > TAIL_PATH_SHARE * height
    }

    /** A spot is round: both Hessian eigenvalues curve the same way and neither dwarfs the other. */
    private fun isRound(centre: Plane, x: Int, y: Int, step: Int): Boolean {
        val w = centre.width
        val h = centre.height
        if (x - step < 0 || y - step < 0 || x + step >= w || y + step >= h) return false
        fun v(dx: Int, dy: Int) = centre.values[(y + dy) * w + x + dx]
        val c = v(0, 0)
        val dxx = v(step, 0) + v(-step, 0) - 2f * c
        val dyy = v(0, step) + v(0, -step) - 2f * c
        val dxy = 0.25f * (v(step, step) + v(-step, -step) - v(step, -step) - v(-step, step))
        val tr = dxx + dyy
        val det = dxx * dyy - dxy * dxy
        if (tr >= 0f || det <= 0f) return false
        val disc = sqrt(max(0f, tr * tr / 4f - det))
        val l1 = abs(tr / 2f - disc)
        val l2 = abs(tr / 2f + disc)
        return max(l1, l2) <= MAX_ELONGATION * min(l1, l2)
    }

    /**
     * Heals one round spot at ([cx], [cy]) of [radius] pixels: the light and colour are filled in
     * from the skin ring around it and the pore texture comes from the cleanest nearby patch.
     */
    private fun healOne(image: RgbImage, skin: Plane, cx: Float, cy: Float, radius: Float, amount: Float) {
        val w = image.width
        val h = image.height
        val inner = radius * INNER
        val outer = radius * OUTER
        val hole = radius * HOLE
        val half = ceil(radius * BOX).toInt()
        val x0 = max(0, (cx - half).toInt())
        val y0 = max(0, (cy - half).toInt())
        val x1 = min(w - 1, (cx + half).toInt())
        val y1 = min(h - 1, (cy + half).toInt())
        val bw = x1 - x0 + 1
        val bh = y1 - y0 + 1
        if (bw < 3 || bh < 3) return
        val weight = Plane(bw, bh)
        val blend = FloatArray(bw * bh)
        for (by in 0 until bh) {
            for (bx in 0 until bw) {
                val d = hypot(x0 + bx + 0.5f - cx, y0 + by + 0.5f - cy)
                val sk = skin.values[(y0 + by) * w + x0 + bx]
                weight.values[by * bw + bx] = if (d < hole) 0f else max(0.05f, sk)
                blend[by * bw + bx] = 1f - Raster.smoothstep(inner, outer, d)
            }
        }
        val fillR = max(1, ceil(radius * FILL).toInt())
        val poreR = max(1, (radius * PORE).roundToInt())
        val (ox, oy) = donorOffset(image, skin, cx, cy, radius)
        val crop = { plane: Plane, dx: Int, dy: Int ->
            Plane(bw, bh, FloatArray(bw * bh) { i ->
                val px = (x0 + i % bw + dx).coerceIn(0, w - 1)
                val py = (y0 + i / bw + dy).coerceIn(0, h - 1)
                plane.values[py * w + px]
            })
        }
        for (ch in image.channels) {
            val local = crop(ch, 0, 0)
            val num = Raster.softBlur(Plane(bw, bh, FloatArray(bw * bh) { local.values[it] * weight.values[it] }), fillR)
            val den = Raster.softBlur(weight, fillR)
            val fill = Plane(bw, bh, FloatArray(bw * bh) { i -> if (den.values[i] > 1e-4f) num.values[i] / den.values[i] else local.values[i] })
            val smoothFill = Raster.softBlur(fill, max(1, fillR / 2))
            val donor = crop(ch, ox, oy)
            val donorLow = Raster.softBlur(donor, poreR)
            for (i in 0 until bw * bh) {
                val m = blend[i] * amount
                if (m <= 0f) continue
                val target = smoothFill.values[i] + (donor.values[i] - donorLow.values[i])
                val gi = (y0 + i / bw) * w + x0 + i % bw
                ch.values[gi] += m * (target - ch.values[gi])
            }
        }
    }

    /**
     * Where to take texture from: of eight directions, the patch that is all skin and whose
     * brightness matches the ring around the spot best.
     */
    private fun donorOffset(image: RgbImage, skin: Plane, cx: Float, cy: Float, radius: Float): Pair<Int, Int> {
        val w = image.width
        val h = image.height
        val dist = radius * DONOR_DISTANCE
        fun lumaAt(x: Int, y: Int): Float {
            val i = y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)
            return 0.299f * image.r.values[i] + 0.587f * image.g.values[i] + 0.114f * image.b.values[i]
        }
        val ring = (0 until 16).map { a ->
            val t = a * Math.PI.toFloat() / 8f
            lumaAt((cx + kotlin.math.cos(t) * radius * 1.8f).toInt(), (cy + kotlin.math.sin(t) * radius * 1.8f).toInt())
        }.average().toFloat()
        var best = Pair((dist).roundToInt(), 0)
        var bestScore = Float.MAX_VALUE
        for (a in 0 until 8) {
            val t = a * Math.PI.toFloat() / 4f
            val ox = (kotlin.math.cos(t) * dist).roundToInt()
            val oy = (kotlin.math.sin(t) * dist).roundToInt()
            val px = (cx + ox).toInt()
            val py = (cy + oy).toInt()
            if (px < radius || py < radius || px >= w - radius || py >= h - radius) continue
            var skinSum = 0f
            var lumaSum = 0f
            var lumaSq = 0f
            var count = 0
            val r = max(1, radius.roundToInt())
            var dy = -r
            while (dy <= r) {
                var dx = -r
                while (dx <= r) {
                    val i = (py + dy).coerceIn(0, h - 1) * w + (px + dx).coerceIn(0, w - 1)
                    skinSum += skin.values[i]
                    val l = lumaAt(px + dx, py + dy)
                    lumaSum += l
                    lumaSq += l * l
                    count++
                    dx += max(1, r / 3)
                }
                dy += max(1, r / 3)
            }
            val skinShare = skinSum / count
            val mean = lumaSum / count
            val spread = sqrt(max(0f, lumaSq / count - mean * mean))
            // Prefer a patch that matches the surrounding brightness and is evenly textured,
            // so no wrinkle, hair or edge is copied into the healed spot.
            val score = abs(mean - ring) + DONOR_SPREAD * spread + (1f - skinShare) * 2f
            if (score < bestScore) {
                bestScore = score
                best = Pair(ox, oy)
            }
        }
        return best
    }

    /** Detection runs with the face about this wide, so scales mean the same on every photo. */
    private const val WORK_FACE_PX = 640f
    /** Spot sizes searched, as fractions of the face width (centre radius). */
    private val SCALES = floatArrayOf(1f / 400f, 1f / 230f, 1f / 140f, 1f / 90f, 1f / 60f)
    private const val MOLE_SCALE = 3
    private const val RED_WEIGHT = 1.6f
    private const val RED_SPOT = 0.006f
    private const val THRESHOLD_STRICT = 6.5f
    private const val THRESHOLD_LOOSE = 3.2f
    private const val FLOOR_STRICT = 0.03f
    private const val FLOOR_LOOSE = 0.011f
    private const val INTERIOR = 0.9f
    private const val MAX_HOT_AROUND = 0.4f
    private const val MAX_ELONGATION = 3.2f
    private const val MAX_SPOTS = 400
    private const val SIGMA_SAMPLES = 60_000
    private const val MAD_TO_SIGMA = 1.4826f
    private const val SPOT_RADIUS = 1.9f
    private const val HALF_TO_EDGE = 1.7f
    private const val DARK_EDGE_LOW = 0.55f
    private const val DARK_EDGE_HIGH = 0.75f
    private const val ROUGH_LOW = 0.06f
    private const val ROUGH_HIGH = 0.11f
    private const val AUTO_SENSITIVITY_MIN = 0.35f
    private const val PAINTED_SENSITIVITY_MIN = 0.6f
    private const val HEAL_BASE = 0.55f
    private const val PAINTED = 0.15f
    private const val MAX_DAB = 0.05f
    private const val DAB_FIT = 0.9f
    private const val INNER = 1.0f
    private const val OUTER = 1.7f
    private const val HOLE = 1.35f
    private const val BOX = 4.5f
    private const val FILL = 1.3f
    private const val PORE = 0.25f
    private const val DONOR_DISTANCE = 2.8f
    private const val DONOR_SPREAD = 1.5f
    private const val TAIL_RING = 2.5f
    private const val TAIL_PAST_EDGE = 1.2f
    private const val TAIL_SAMPLES = 24
    private const val TAIL_SHARE = 0.45f
    private const val TAIL_PATH_STEPS = 6
    private const val TAIL_PATH_START = 0.45f
    private const val TAIL_PATH_SHARE = 0.35f
    private const val WIDE_PROFILE = 3.2f
    private const val WIDE_MIN_SCORE = 1.3f
}
