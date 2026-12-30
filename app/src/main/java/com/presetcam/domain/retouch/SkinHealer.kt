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
        // Reduce the colour channels first: Y and Cr are linear in R, G and B, so this gives the same
        // planes as reducing Y and Cr, without three full-size planes on a large face.
        val small = if (factor > 1) RgbImage(Raster.downsample(image.r, factor), Raster.downsample(image.g, factor), Raster.downsample(image.b, factor)) else image
        val ycc = RetouchEngine.Ycc.of(small)
        val y = ycc.y
        val cr = ycc.cr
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
        val bestResponse = FloatArray(w * h)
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
            val red = FloatArray(w * h) { i -> redC.values[i] - redS.values[i] }
            redContrast += Plane(w, h, red)
            centres += centre
            surrounds += surround
            // Inflamed acne stands out by colour more than by darkness, so a spot clearly redder
            // than its ring counts even when the light barely drops; pores and stubble are not red.
            val tRed = max(k * robustSigma(red, zone), floor * RED_FLOOR_SHARE)
            for (i in 0 until w * h) {
                if (zone.values[i] < 0.8f || cover.values[i] < INTERIOR) continue
                val q = if (response[i] > 0f) max(response[i] / t, red[i] / tRed) else response[i] / t
                if (q > bestQ[i]) bestQ[i] = q
                // The size is the scale where the spot stands out most in absolute terms (centre
                // minus surround grows until the centre matches the spot), not where it beats the
                // noise most: noise falls with scale too, which would pick a scale far too small for
                // a large spot and then judge its own edge as a tail.
                if (q > 1f && response[i] > bestResponse[i]) {
                    bestResponse[i] = response[i]
                    bestScale[i] = si
                } else if (bestScale[i] < 0 && q > 0f && bestQ[i] == q) {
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
            val red = redContrast[si].values[i] > RED_SPOT
            // A red spot is judged on its redness: a fold or a nostril beside it is dark but not
            // red, and would otherwise read as a tail. A red line (a lip edge, a vein) still does.
            val shape = if (red) redContrast[si] else centres[si]
            if (hasTail(shape, xx, yy, max(TAIL_RING * rc, profile * TAIL_PAST_EDGE))) continue
            // A dark spot that is not red must stand clear on every side. The tail test allows for
            // even shading across the face, and the end of a fold (beside the nose, under the eye)
            // looks just like that, so here the darkness is judged as it is.
            if (!red && attached(centres[si], xx, yy, max(TAIL_RING * rc, profile * TAIL_PAST_EDGE))) continue
            val radius = profile * factor
            val mole = !red && si >= MOLE_SCALE && s < 0.9f
            if (mole) continue
            // A red spot beside a fold or a nostril is found a little off towards the dark line, so its
            // centre is moved to the middle of its redness, which the line does not have.
            val (fx, fy) = if (red) rednessCentre(redContrast[si], xx, yy, max(rc.toFloat(), profile)) else Pair(xx + 0.5f, yy + 0.5f)
            val cx = fx * factor
            val cy = fy * factor
            if (accepted.any { hypot(it.x - cx, it.y - cy) < 0.9f * (it.radius + radius) }) continue
            accepted += Spot(cx, cy, radius, bestQ[i], red)
        }
        return accepted
    }

    /**
     * Heals every spot in [spots]; [amount] 0..1 is how fully each one goes.
     *
     * Red spots on one face, in one light, through one camera lose about the same brightness per
     * unit of redness (it is the blood that does it). So the darkening is first fitted for every
     * red spot, and a spot whose own fit is far from the face's typical value (a fold or a nostril
     * right beside it took part in the fit) is healed with the typical value instead.
     */
    fun heal(image: RgbImage, skin: Plane, spots: List<Spot>, amount: Float) {
        if (amount <= 0f) return
        val fitted = spots.filter { it.red }.mapNotNull { healOne(image, skin, it.x, it.y, it.radius, amount, keepLight = true, red = true, dryRun = true) }
        val faceDarkening = if (fitted.size >= FACE_FIT_MIN_SPOTS) fitted.sorted()[fitted.size / 2] else null
        spots.forEach { healOne(image, skin, it.x, it.y, it.radius, amount, keepLight = true, red = it.red, faceDarkening = faceDarkening) }
    }

    /** Auto mode: finds spots in [skin] and heals them. Returns how many were healed. */
    fun removeSpots(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float): Int {
        if (amount <= 0f) return 0
        val spots = detect(image, skin, faceWidth, sensitivity = AUTO_SENSITIVITY_MIN + (1f - AUTO_SENSITIVITY_MIN) * amount)
        heal(image, skin, spots, strength(amount))
        return spots.size
    }

    /**
     * Manual mode, the spot-healing brush. Under every small dab the spot is looked for, with the
     * skin around it for context, and healed at its own size and middle exactly as in Auto: a tap
     * is rarely centred and is wider than the spot, and filling the whole tap left a flat disc with
     * a visible rim. A dab with no spot found under it is healed as one spot where it was painted.
     * A broad painted area is searched for spots, which are healed, and the rest of it is left
     * alone. Returns how many spots were healed.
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
        val dabs = ArrayList<Triple<Float, Float, Float>>()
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
                dabs += Triple(cx, cy, extent)
            } else {
                for (q in 0 until n) broad.values[queue[q]] = paint.values[queue[q]]
            }
        }
        if (dabs.isNotEmpty()) healed += healDabs(image, skin, dabs, faceWidth, strength(amount))
        if (broad.values.any { it > 0f }) {
            val area = Plane(w, h, FloatArray(w * h) { i -> broad.values[i] * skin.values[i] })
            val spots = detect(image, area, faceWidth, sensitivity = PAINTED_SENSITIVITY_MIN + (1f - PAINTED_SENSITIVITY_MIN) * amount)
            heal(image, skin, spots, strength(amount))
            healed += spots.size
        }
        return healed
    }

    /** Heals the spot under each dab ([x], [y], extent), or the dab itself where none is found. */
    private fun healDabs(image: RgbImage, skin: Plane, dabs: List<Triple<Float, Float, Float>>, faceWidth: Float, amount: Float): Int {
        val w = image.width
        val h = image.height
        val near = Plane(w, h)
        for ((cx, cy, extent) in dabs) {
            val reach = extent * DAB_CONTEXT
            for (y in max(0, (cy - reach).toInt())..min(h - 1, (cy + reach).toInt())) {
                for (x in max(0, (cx - reach).toInt())..min(w - 1, (cx + reach).toInt())) {
                    if (hypot(x + 0.5f - cx, y + 0.5f - cy) <= reach) near.values[y * w + x] = skin.values[y * w + x]
                }
            }
        }
        // A tap says there is a spot here, so faint ones count.
        val found = detect(image, near, faceWidth, sensitivity = DAB_SENSITIVITY)
        val spots = LinkedHashSet<Spot>()
        val missed = ArrayList<Triple<Float, Float, Float>>()
        for (dab in dabs) {
            val (cx, cy, extent) = dab
            val under = found.filter { hypot(it.x - cx, it.y - cy) <= extent }.maxByOrNull { it.score }
            if (under != null) spots += under else missed += dab
        }
        heal(image, skin, spots.toList(), amount)
        for ((cx, cy, extent) in missed) {
            healOne(image, skin, cx, cy, max(1.5f, extent * DAB_FIT), amount, keepLight = true, red = true)
        }
        return spots.size + missed.size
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
        val peak = centre.values[y * centre.width + x]
        val ring = Circle.of(centre, x, y, ringRadius) ?: return false
        val height = peak - ring.median
        if (height <= 0f) return true
        val bestK = ring.strongest
        if (ring.excess(bestK) <= TAIL_SHARE * height) return false
        // A neighbouring spot or a feature sits apart from the spot; a line runs into it.
        // Walk from the spot towards the strongest ring sample: a tail stays raised all the way.
        // Each step is judged against its own circle with the even slope across it taken out, so
        // the spot's own shoulder and the face's shading (a cheek darkening towards the side) cancel
        // out, while a line or fold, narrow on every circle, stays raised at every radius.
        var lowest = Float.MAX_VALUE
        for (s in 1..TAIL_PATH_STEPS) {
            val r = ringRadius * (TAIL_PATH_START + (1f - TAIL_PATH_START) * s / TAIL_PATH_STEPS)
            // The slope is the ring's, scaled to this circle (a straight gradient grows with the
            // radius); the level is a low share of the circle, because near the spot a line covers
            // much of a small circle and would lift its median.
            val circle = Circle.of(centre, x, y, r, slope = ring.slopeAt(r / ringRadius), level = PATH_LEVEL) ?: continue
            lowest = min(lowest, circle.excess(bestK))
        }
        return lowest != Float.MAX_VALUE && lowest > TAIL_PATH_SHARE * height
    }

    /** True when some side of the circle around the spot is nearly as raised as the spot is. */
    private fun attached(centre: Plane, x: Int, y: Int, ringRadius: Float): Boolean {
        val peak = centre.values[y * centre.width + x]
        val ring = Circle.of(centre, x, y, ringRadius, slope = floatArrayOf(0f, 0f)) ?: return false
        val height = peak - ring.median
        if (height <= 0f) return true
        return ring.excess(ring.strongest) > ATTACHED_SHARE * height
    }

    /**
     * [TAIL_SAMPLES] values of a plane on a circle, with the circle's even slope (its first harmonic,
     * what a straight shading gradient gives) removed; [median] is the level of the rest.
     */
    private class Circle(private val residual: FloatArray, private val inside: BooleanArray, val median: Float, private val slope: FloatArray) {
        /** The circle's slope as it would be on a circle [k] times as wide. */
        fun slopeAt(k: Float): FloatArray = floatArrayOf(slope[0] * k, slope[1] * k)

        /** How far sample [k] stands above the circle's level once the slope is removed. */
        fun excess(k: Int): Float = if (inside[k]) residual[k] - median else -Float.MAX_VALUE

        val strongest: Int get() = residual.indices.filter { inside[it] }.maxByOrNull { residual[it] } ?: 0

        companion object {
            /**
             * [slope], when given, is taken out instead of the circle's own; [level] is the share of
             * the sorted samples taken as the circle's level (a half is the median).
             */
            fun of(plane: Plane, x: Int, y: Int, r: Float, slope: FloatArray? = null, level: Float = 0.5f): Circle? {
                val w = plane.width
                val h = plane.height
                val v = FloatArray(TAIL_SAMPLES)
                val inside = BooleanArray(TAIL_SAMPLES)
                var count = 0
                var sum = 0f
                for (k in 0 until TAIL_SAMPLES) {
                    val t = 2.0 * Math.PI * k / TAIL_SAMPLES
                    val px = (x + r * kotlin.math.cos(t)).roundToInt()
                    val py = (y + r * kotlin.math.sin(t)).roundToInt()
                    if (px !in 0 until w || py !in 0 until h) continue
                    v[k] = plane.values[py * w + px]
                    inside[k] = true
                    sum += v[k]
                    count++
                }
                if (count < TAIL_SAMPLES / 2) return null
                val mean = sum / count
                var bc = 0f
                var bs = 0f
                for (k in 0 until TAIL_SAMPLES) {
                    if (!inside[k]) continue
                    val t = 2.0 * Math.PI * k / TAIL_SAMPLES
                    bc += (v[k] - mean) * kotlin.math.cos(t).toFloat()
                    bs += (v[k] - mean) * kotlin.math.sin(t).toFloat()
                }
                bc *= 2f / count
                bs *= 2f / count
                if (slope != null) {
                    bc = slope[0]
                    bs = slope[1]
                }
                val residual = FloatArray(TAIL_SAMPLES) { k ->
                    val t = 2.0 * Math.PI * k / TAIL_SAMPLES
                    v[k] - bc * kotlin.math.cos(t).toFloat() - bs * kotlin.math.sin(t).toFloat()
                }
                val sorted = (0 until TAIL_SAMPLES).filter { inside[it] }.map { residual[it] }.sorted()
                return Circle(residual, inside, sorted[((sorted.size - 1) * level).roundToInt()], floatArrayOf(bc, bs))
            }
        }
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
    private fun healOne(
        image: RgbImage, skin: Plane, cx: Float, cy: Float, radius: Float, amount: Float,
        keepLight: Boolean = false, red: Boolean = false, faceDarkening: Float? = null, dryRun: Boolean = false,
    ): Float? {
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
        if (bw < 3 || bh < 3) return null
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
        val channels = image.channels
        val locals = channels.map { crop(it, 0, 0) }
        val den = Raster.softBlur(weight, fillR)
        val fills = locals.map { local ->
            val num = Raster.softBlur(Plane(bw, bh, FloatArray(bw * bh) { local.values[it] * weight.values[it] }), fillR)
            val fill = Plane(bw, bh, FloatArray(bw * bh) { i -> if (den.values[i] > 1e-4f) num.values[i] / den.values[i] else local.values[i] })
            Raster.softBlur(fill, max(1, fillR / 2))
        }
        val textures = channels.map { ch ->
            val donor = crop(ch, ox, oy)
            val donorLow = Raster.softBlur(donor, poreR)
            FloatArray(bw * bh) { donor.values[it] - donorLow.values[it] }
        }
        // A detected spot is darker and/or redder than the skin around it, never lighter. Where the
        // skin under it is lighter than the skin around it (a highlight on the forehead or nose), a
        // fill from around would leave a darker disc with a visible edge. So the brightness is
        // rebuilt from the photo itself: for a red spot, the part of the brightness that has the
        // spot's own redness profile is taken out (fitted against smooth skin shading), which keeps
        // the highlight, the pores and any fold beside it; for a dark spot, brightness never drops
        // below what the photo already has. The colour always comes from the skin around.
        val lift = FloatArray(bw * bh)
        val keepTexture = BooleanArray(bw * bh)
        var fitted: Float? = null
        if (keepLight) {
            val localY = FloatArray(bw * bh) { i -> luma(locals, i) }
            val fillY = FloatArray(bw * bh) { i -> luma(fills, i) }
            val model = if (red) underRedSpot(locals, fills, localY, crop(skin, 0, 0), bw, bh, cx - x0, cy - y0, radius, faceDarkening) else null
            fitted = model?.fitted
            if (dryRun) return fitted
            val under = model?.under
            for (i in 0 until bw * bh) {
                if (under != null) {
                    // The photo's own brightness without the spot: folds, pores and shading stay.
                    lift[i] = under[i] - fillY[i]
                    keepTexture[i] = true
                } else if (localY[i] > fillY[i]) {
                    lift[i] = localY[i] - fillY[i]
                }
            }
        }
        for (c in channels.indices) {
            val ch = channels[c]
            for (i in 0 until bw * bh) {
                val m = blend[i] * amount
                if (m <= 0f) continue
                val target = fills[c].values[i] + lift[i] + if (keepTexture[i]) 0f else textures[c][i]
                val gi = (y0 + i / bw) * w + x0 + i % bw
                ch.values[gi] += m * (target - ch.values[gi])
            }
        }
        return fitted
    }

    /** Redness-weighted middle of the spot near ([x], [y]) within [reach], in work pixels. */
    private fun rednessCentre(red: Plane, x: Int, y: Int, reach: Float): Pair<Float, Float> {
        val r = ceil(reach).toInt()
        var sx = 0f
        var sy = 0f
        var sw = 0f
        for (yy in max(0, y - r)..min(red.height - 1, y + r)) {
            for (xx in max(0, x - r)..min(red.width - 1, x + r)) {
                if (hypot((xx - x).toFloat(), (yy - y).toFloat()) > reach) continue
                val v = red.values[yy * red.width + xx]
                if (v <= 0f) continue
                sx += v * (xx + 0.5f)
                sy += v * (yy + 0.5f)
                sw += v
            }
        }
        return if (sw > 0f) Pair(sx / sw, sy / sw) else Pair(x + 0.5f, y + 0.5f)
    }

    private fun luma(planes: List<Plane>, i: Int): Float =
        LUMA_R * planes[0].values[i] + LUMA_G * planes[1].values[i] + LUMA_B * planes[2].values[i]

    /**
     * The brightness of the skin under a red spot. The spot's redness against the skin colour
     * around it gives its exact shape; the brightness is modelled as smooth skin shading (a
     * quadratic, which also follows a highlight) plus that shape times one darkening factor, fitted
     * by least squares over the spot and a margin around it. Taking the fitted darkening out leaves
     * the shading and pores that are really there. Null when the fit says the spot is not darker.
     */
    private fun underRedSpot(
        locals: List<Plane>, fills: List<Plane>, localY: FloatArray, skin: Plane?,
        bw: Int, bh: Int, cx: Float, cy: Float, radius: Float, faceDarkening: Float?,
    ): UnderSpot? {
        val n = bw * bh
        val dist = FloatArray(n) { i -> hypot(i % bw + 0.5f - cx, i / bw + 0.5f - cy) }
        // The spot's shape is its own redness against the skin colour around it (only its own: a
        // nostril or lip close by is red too and must not count).
        val redness = FloatArray(n) { i ->
            val fillRed = fills[0].values[i] - luma(fills, i)
            val localRed = locals[0].values[i] - localY[i]
            max(0f, localRed - fillRed) * (1f - Raster.smoothstep(radius * OWN_RED_INNER, radius * OWN_RED_OUTER, dist[i]))
        }
        val reach = radius * UNDER_FIT
        val inside = (0 until n).filter { dist[it] <= reach }
        if (inside.size < 20) return null
        val rows = inside.map { i ->
            val dx = ((i % bw + 0.5f - cx) / reach).toDouble()
            val dy = ((i / bw + 0.5f - cy) / reach).toDouble()
            doubleArrayOf(1.0, dx, dy, dx * dx, dy * dy, dx * dy, redness[i].toDouble())
        }
        val weights = DoubleArray(inside.size) { k -> (skin?.values?.get(inside[k])?.toDouble() ?: 1.0).coerceAtLeast(0.05) }
        var solved: DoubleArray? = null
        // Least squares, then twice more with pixels that do not fit (a nostril's edge, a hair)
        // weighed down, so they cannot pull the fit.
        repeat(UNDER_ROUNDS) { round ->
            if (round > 0) {
                val fit = solved ?: return@repeat
                val residual = DoubleArray(inside.size) { k -> localY[inside[k]] - rows[k].indices.sumOf { rows[k][it] * fit[it] } }
                val sigma = max(1e-4, residual.map { abs(it) }.sorted()[residual.size / 2] * MAD_TO_SIGMA)
                for (k in inside.indices) {
                    val base = (skin?.values?.get(inside[k])?.toDouble() ?: 1.0).coerceAtLeast(0.05)
                    val z = residual[k] / (2.0 * sigma)
                    weights[k] = base / (1.0 + z * z)
                }
            }
            val ata = Array(7) { DoubleArray(7) }
            val atb = DoubleArray(7)
            for (k in inside.indices) {
                val row = rows[k]
                val wk = weights[k]
                for (p in 0 until 7) {
                    atb[p] += wk * row[p] * localY[inside[k]]
                    for (q in 0 until 7) ata[p][q] += wk * row[p] * row[q]
                }
            }
            solved = solve(ata, atb) ?: return null
        }
        val darkening = solved?.get(6)?.toFloat() ?: return null
        if (darkening >= 0f) return null
        // Blood takes away green and blue: a spot loses about one unit of brightness per unit of
        // redness, at most about 1.5. A fit beyond that is also fitting something else (a nostril or
        // a fold right beside the spot), so the typical value is used, which keeps that fold.
        val k = when {
            // This face's own value, measured on its other spots, takes over as this fit moves away
            // from it: fully past FACE_SPREAD, not at all within FACE_AGREE, smoothly between. A hard
            // switch was a cliff: a spot beside a nostril's shadow fitted 31% off the face's value,
            // just inside the old 35% line, and a 1% change elsewhere on the face (the skin mask's
            // brightness median) moved it across and left it 10 levels too bright.
            faceDarkening != null -> {
                val off = abs(darkening - faceDarkening) / max(1e-6f, abs(faceDarkening))
                val own = 1f - Raster.smoothstep(FACE_AGREE, FACE_SPREAD, off)
                faceDarkening + own * (darkening - faceDarkening)
            }
            darkening < -MAX_DARKENING_PER_RED -> -TYPICAL_DARKENING_PER_RED
            else -> darkening
        }
        // Never brighter than the light skin right around the spot: rebuilt skin is skin.
        val around = (0 until n).filter { dist[it] > radius * 1.3f && dist[it] < radius * 2.5f }.map { localY[it] }.sorted()
        if (around.isEmpty()) return null
        val ceiling = around[(around.size * 0.9f).toInt().coerceAtMost(around.size - 1)]
        return UnderSpot(darkening, FloatArray(n) { i ->
            val y = localY[i] - k * redness[i]
            if (y > localY[i]) min(y, max(localY[i], ceiling)) else y
        })
    }

    /** The brightness under a red spot ([under], per pixel of its box) and the darkening fitted on it. */
    private class UnderSpot(val fitted: Float, val under: FloatArray)

    /** Solves the small symmetric system [a] x = [b] by Gaussian elimination; null if singular. */
    private fun solve(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val size = b.size
        val m = Array(size) { r -> DoubleArray(size + 1) { c -> if (c < size) a[r][c] else b[r] } }
        for (col in 0 until size) {
            val pivot = (col until size).maxByOrNull { kotlin.math.abs(m[it][col]) } ?: return null
            if (kotlin.math.abs(m[pivot][col]) < 1e-12) return null
            val t = m[col]; m[col] = m[pivot]; m[pivot] = t
            for (r in 0 until size) {
                if (r == col) continue
                val f = m[r][col] / m[col][col]
                for (c in col..size) m[r][c] -= f * m[col][c]
            }
        }
        return DoubleArray(size) { m[it][size] / m[it][it] }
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
    private val SCALES = floatArrayOf(1f / 400f, 1f / 230f, 1f / 140f, 1f / 90f, 1f / 60f, 1f / 42f, 1f / 30f)
    private const val MOLE_SCALE = 3
    private const val RED_WEIGHT = 1.6f
    private const val RED_SPOT = 0.006f
    private const val RED_FLOOR_SHARE = 0.4f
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

    /** Around a dab, this many of its radii of skin are searched, so the spot has a ring to compare with. */
    private const val DAB_CONTEXT = 4f

    /** Detection sensitivity under a dab. */
    private const val DAB_SENSITIVITY = 0.9f
    private const val LUMA_R = 0.299f
    private const val LUMA_G = 0.587f
    private const val LUMA_B = 0.114f
    private const val UNDER_FIT = 2.2f
    private const val UNDER_ROUNDS = 3
    private const val OWN_RED_INNER = 1.3f
    private const val OWN_RED_OUTER = 1.9f
    /** At most this much brightness is put back per unit of redness (a deep red spot is also dark). */
    private const val MAX_DARKENING_PER_RED = 1.5f
    /** Red spots needed on a face before their typical darkening is trusted over one spot's fit. */
    private const val FACE_FIT_MIN_SPOTS = 3

    /** A spot's fit this far (as a share) from the face's typical darkening is not trusted. */
    private const val FACE_SPREAD = 0.35f
    private const val FACE_AGREE = 0.15f

    private const val TYPICAL_DARKENING_PER_RED = 1f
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
    private const val ATTACHED_SHARE = 0.6f
    private const val TAIL_PATH_STEPS = 6
    private const val TAIL_PATH_START = 0.45f
    private const val TAIL_PATH_SHARE = 0.35f
    private const val PATH_LEVEL = 0.3f
    private const val WIDE_PROFILE = 3.2f
    private const val WIDE_MIN_SCORE = 1.3f
}
