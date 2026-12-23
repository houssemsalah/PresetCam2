package com.presetcam.domain.develop

import com.presetcam.domain.ai.NoiseLevel
import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One-tap settings worked out from the photo itself:
 *
 * - **Auto** sets Exposure, Contrast, Highlights, Shadows, Whites, Blacks, Vibrance and
 *   Saturation, as Lightroom's Auto does. It doesn't guess from the first look alone: each
 *   step is tried on a small copy of the photo with the real develop engine and measured, so
 *   the result fits this engine's curves and never clips more than the photo already does.
 * - **Auto white balance** finds the colour of the light from the near-grey parts of the photo
 *   (skin, strong colours and clipped areas left out), and keeps a little of a warm cast and
 *   most of a sunset's glow, so faces don't go cold.
 * - **Enhance** is Auto plus white balance, colour and presence (texture, clarity, dehaze when
 *   the photo is hazy), with an amount, like the magic wand on iPhone or Samsung's auto adjust.
 *
 * Both are measured, not stretched: every correction is scaled by how much the photo needs it,
 * so a photo that is already well exposed (most phone photos are) changes only a little, and a
 * scene keeps its own mood (a dim room stays a little dim, a bright beach stays bright). When the
 * photo has faces, exposure keeps them in a natural brightness band, and Enhance keeps texture
 * and clarity light on a portrait so skin doesn't turn gritty.
 *
 * Everything here is plain Kotlin on ARGB pixels, so it is tested on the JVM and runs on any
 * thread.
 */
object DevelopAuto {
    /** A face, as fractions (0..1) of the photo's width and height. */
    data class FaceArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val area: Float get() = max(0f, right - left) * max(0f, bottom - top)
    }

    /** Long side of the copy Auto measures on. */
    const val WORK_SIZE: Int = 224

    /** Settings Auto writes; the rest of the photo's settings are kept. */
    val TONE_PARAMS: List<DevelopParam> = listOf(
        DevelopParam.EXPOSURE, DevelopParam.CONTRAST, DevelopParam.HIGHLIGHTS, DevelopParam.SHADOWS,
        DevelopParam.WHITES, DevelopParam.BLACKS, DevelopParam.VIBRANCE, DevelopParam.SATURATION,
    )

    /** Settings Enhance writes on top of Auto's. */
    val ENHANCE_PARAMS: List<DevelopParam> = TONE_PARAMS + listOf(
        DevelopParam.TEMPERATURE, DevelopParam.TINT, DevelopParam.TEXTURE, DevelopParam.CLARITY, DevelopParam.DEHAZE,
    )

    /** A small copy of a photo, its analysis, and what it measures as now. */
    class Work(val pixels: IntArray, val width: Int, val height: Int) {
        val analysis: DevelopAnalysis = DevelopAnalysis.of(pixels, width, height)
        val frame: DevelopFrame = DevelopFrame(1f, width.toFloat(), height.toFloat())
        private val out = IntArray(width * height)

        /** The small copy developed with [settings]. */
        fun develop(settings: DevelopSettings): IntArray {
            DevelopCpu.develop(pixels, width, height, 0, 0, DevelopUniforms(settings, frame), analysis, out)
            return out
        }

        fun measure(settings: DevelopSettings): Tones = Tones.of(develop(settings))
    }

    /** Brightness statistics of developed pixels, in perceptual brightness (0..1). */
    class Tones(private val sorted: FloatArray, val clippedHigh: Float, val clippedLow: Float, val meanLog: Float) {
        fun at(q: Float): Float = sorted[((sorted.size - 1) * q).roundToInt().coerceIn(0, sorted.size - 1)]
        val median: Float get() = at(0.5f)

        /** Share of pixels brighter (or darker) than [p]. */
        fun above(p: Float): Float = 1f - rank(p)
        fun below(p: Float): Float = rank(p)

        private fun rank(p: Float): Float {
            var lo = 0
            var hi = sorted.size
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (sorted[mid] < p) lo = mid + 1 else hi = mid
            }
            return lo / sorted.size.toFloat()
        }

        /** Spread of brightness: the distance between the 10th and 90th percentiles. */
        val spread: Float get() = at(0.9f) - at(0.1f)

        companion object {
            fun of(pixels: IntArray): Tones {
                val p = FloatArray(pixels.size)
                var high = 0
                var low = 0
                var logSum = 0.0
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    if (r >= 254 || g >= 254 || b >= 254) high++
                    if (r <= 1 && g <= 1 && b <= 1) low++
                    val y = ColorMath.luminance(LIN[r], LIN[g], LIN[b])
                    p[i] = max(y, 0f).pow(DevelopKernel.INV_GAMMA)
                    logSum += ln(max(y, 1e-4f).toDouble())
                }
                p.sort()
                return Tones(p, high / pixels.size.toFloat(), low / pixels.size.toFloat(), (logSum / pixels.size).toFloat())
            }

            private val LIN = FloatArray(256) { ColorMath.srgbToLinearExact(it / 255f) }
        }
    }

    /** A copy of [pixels] no longer than [WORK_SIZE] on its long side, box-averaged. */
    fun work(pixels: IntArray, width: Int, height: Int, size: Int = WORK_SIZE): Work {
        val factor = max(1, (max(width, height) + size - 1) / size)
        if (factor == 1) return Work(pixels.copyOf(), width, height)
        val w = max(1, width / factor)
        val h = max(1, height / factor)
        val out = IntArray(w * h)
        val lin = FloatArray(256) { ColorMath.srgbToLinearExact(it / 255f) }
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0f
                var g = 0f
                var b = 0f
                for (dy in 0 until factor) {
                    val row = (y * factor + dy) * width
                    for (dx in 0 until factor) {
                        val c = pixels[row + x * factor + dx]
                        r += lin[(c shr 16) and 0xFF]
                        g += lin[(c shr 8) and 0xFF]
                        b += lin[c and 0xFF]
                    }
                }
                val n = (factor * factor).toFloat()
                out[y * w + x] = (0xFF shl 24) or (enc(r / n) shl 16) or (enc(g / n) shl 8) or enc(b / n)
            }
        }
        return Work(out, w, h)
    }

    private fun enc(v: Float): Int = (ColorMath.linearToSrgbExact(v.coerceIn(0f, 1f)) * 255f + 0.5f).toInt()

    // --- Auto -----------------------------------------------------------------------------

    /**
     * Lightroom-style Auto for the photo in [work], starting from [base] (the photo's other
     * settings, such as white balance, stay and are taken into account). Returns the values of
     * [TONE_PARAMS].
     */
    fun auto(work: Work, base: DevelopSettings = DevelopSettings.DEFAULT, faces: List<FaceArea> = emptyList()): Map<DevelopParam, Float> {
        val start = base.with(TONE_PARAMS.associateWith { it.default })
        val before = work.measure(start)
        // How much the photo needs fixing, 0..1. A good photo only gets a light touch, so Auto
        // never turns it into a flat, over-processed "HDR" look.
        val gentle = 0.4f + 0.6f * need(before)

        // 1. Recover highlights and open shadows in proportion to how much of the photo needs it.
        // A bright wall or sky that still holds detail is left bright: pulling it down only greys
        // it and flattens the photo (the "washed out" look). Highlights move for real clipping, or
        // for a large share of the photo close to white, and only as much as that needs.
        val nearWhite = before.above(0.93f)
        val clipped = before.clippedHigh
        val highlights = -(when {
            clipped > 0.002f -> 12f + 120f * nearWhite + 2600f * clipped
            nearWhite > 0.05f -> 60f * nearWhite
            else -> 0f
        }).coerceIn(0f, 55f) * max(gentle, ColorMath.smoothstep(0.002f, 0.03f, clipped))
        // A night scene is judged on the photo as taken, before Shadows opens it up.
        val nightLike = isNight(before)
        val darkShare = before.below(0.18f)
        // At night the dark is the scene, not a mistake: Shadows opens it only a little, or the
        // night turns into a grey, noisy dusk.
        val shadows = if (darkShare < 0.06f) 0f else (150f * darkShare * (1f - darkShare)).coerceIn(0f, 42f) * gentle * (if (nightLike) NIGHT_SHADOWS else 1f)
        var s = start.with(mapOf(DevelopParam.HIGHLIGHTS to highlights, DevelopParam.SHADOWS to shadows))

        // 2. Exposure: toward mid-grey, keeping much of the scene's own key (its mood), and
        // compressing big errors (a badly underexposed photo is a mistake, not a look).
        val now = work.measure(s)
        val key = keyOf(now)
        val wanted = if (nightLike) min(0.3f, key + NIGHT_LIFT) else KEY + KEY_KEEP * soft(key - KEY, KEY_SOFT)
        var ev = solve(-maxEv(nightLike), maxEv(nightLike)) { e -> keyOf(work.measure(s.with(DevelopParam.EXPOSURE, e))) - wanted }

        // Faces: keep each in a natural band. Only a face that ends too dark (backlit) or too
        // bright moves the exposure; a face inside the band, whatever its skin tone, is left as it is.
        val boxes = faces.filter { it.area > MIN_FACE }
        if (boxes.isNotEmpty()) {
            val face = faceBrightness(work, work.develop(s.with(DevelopParam.EXPOSURE, ev)), boxes)
            if (face != null && (face < FACE_LOW || face > FACE_HIGH)) {
                val target = if (face < FACE_LOW) FACE_LOW else FACE_HIGH
                val lo = if (face < FACE_LOW) ev else max(-maxEv(nightLike), ev - FACE_DOWN)
                val hi = if (face < FACE_LOW) min(maxEv(nightLike), ev + FACE_UP) else ev
                val faceEv = solve(lo, hi) { e -> (faceBrightness(work, work.develop(s.with(DevelopParam.EXPOSURE, e)), boxes) ?: target) - target }
                ev += (faceEv - ev) * FACE_WEIGHT
            }
        }
        // A bright scene (a white room, a beach) is never pushed brighter: that is what makes a
        // well-lit indoor photo look washed out. It may still come down, or brighten a face that
        // is genuinely too dark.
        if (key > KEY && ev > 0f) {
            val faceDark = boxes.isNotEmpty() && (faceBrightness(work, work.develop(s), boxes) ?: 1f) < FACE_LOW
            if (!faceDark) ev = 0f
        }
        // A lift never clips what the photo kept: bright reds, lit signs and night lights would
        // blow out in a channel, and Whites would then have to pull the whole top end down to
        // undo it, which greys and flattens the brightest colours. So the lift stops where new
        // clipping starts (a face that is too dark may still be brightened).
        if (ev > 0f) {
            val clipLimit = max(before.clippedHigh, 0.0005f) * 1.5f + 0.0005f
            val faceDark = boxes.isNotEmpty() && (faceBrightness(work, work.develop(s), boxes) ?: 1f) < FACE_LOW
            if (!faceDark && work.measure(s.with(DevelopParam.EXPOSURE, ev)).clippedHigh > clipLimit) {
                ev = solve(0f, ev) { e -> work.measure(s.with(DevelopParam.EXPOSURE, e)).clippedHigh - clipLimit }
            }
        }
        // Phone photos come already tone-mapped, so a big lift is almost never what the scene
        // needs: past half a stop the lift is eased, and it stays under a stop and a half.
        if (ev > 0f && !nightLike) ev = soft(ev, EV_UP_SOFT)
        s = s.with(DevelopParam.EXPOSURE, ev)

        // 3. Whites: only when the brightest detail sits clearly below white (a flat photo) or
        // clips; a photo whose highlights already sit right is left alone. Never more clipping than before.
        val top = work.measure(s)
        val clipBefore = max(before.clippedHigh, 0.0005f)
        // When a big part of the photo is bright (a white wall, an overcast sky), lifting the white
        // point turns all of it paper-white, so the lift stays small and stops short of white.
        val brightArea = ColorMath.smoothstep(0.08f, 0.3f, top.above(0.78f))
        val whitePoint = WHITE_POINT - 0.04f * brightArea
        val whitesCap = 40f - 28f * brightArea
        // Bright detail above the white point that does not clip (a sunlit red flower, a lit
        // sign) is left alone: pulling Whites down there only greys and flattens the brightest
        // colours. Whites comes down only for real new clipping.
        val whites = if (top.at(0.995f) >= whitePoint - 0.05f && top.clippedHigh <= clipBefore * 1.5f + 0.0005f) {
            0f
        } else {
            solve(-60f, whitesCap) { w ->
                val t = work.measure(s.with(DevelopParam.WHITES, w))
                if (t.clippedHigh > clipBefore * 1.5f + 0.0005f) 1f else t.at(0.995f) - whitePoint
            }
        }
        s = s.with(DevelopParam.WHITES, whites)

        // 4. Blacks: only a lifted (grey) or crushed bottom moves, to a soft black with depth
        // (about sRGB 10, like a well-processed photo, never crushed to pure black).
        val tones = work.measure(s)
        val low = tones.at(0.005f)
        val blacks = if (low > BLACKS_LIFTED || low < 0.03f) {
            solve(BLACKS_FLOOR - BLACKS_HAZE * ColorMath.smoothstep(0.22f, 0.4f, low), 30f) { b -> work.measure(s.with(DevelopParam.BLACKS, b)).at(0.005f) - BLACK_POINT }
        } else {
            0f
        }
        s = s.with(DevelopParam.BLACKS, blacks)

        // 5. Contrast for a flat photo, a little less for a harsh one.
        // Measured in the midtones, where faces and most subjects sit: a white wall beside a dark
        // sofa makes the whole range look wide even when the subject itself is flat.
        val measured = work.measure(s)
        val spread = measured.spread
        val mid = measured.at(0.75f) - measured.at(0.25f)
        var contrast = when {
            spread < 0.33f -> (0.33f - spread) * 90f
            spread > 0.72f -> -(spread - 0.72f) * 50f
            else -> 0f
        } + (0.34f - mid).coerceAtLeast(0f) * 40f
        // A face gets a little depth so skin and beard don't look grey and hazy.
        if (boxes.isNotEmpty() && spread < 0.72f) contrast += 5f
        contrast = contrast.coerceIn(-10f, 18f)
        s = s.with(DevelopParam.CONTRAST, contrast)

        // 6. Colour: lift muted photos a little, leave colourful ones alone (vibrance protects skin).
        val chroma = medianChroma(work.develop(s))
        val vibrance = (22f - 200f * chroma).coerceIn(0f, 18f) * gentle
        val saturation = (4f - 40f * chroma).coerceIn(0f, 3f) * gentle
        s = s.with(mapOf(DevelopParam.VIBRANCE to vibrance, DevelopParam.SATURATION to saturation))
        return TONE_PARAMS.associateWith { kotlin.math.round(s[it] * 100f) / 100f }
    }

    /**
     * How far the photo is from a well-exposed one, 0..1: off-key, clipped, flat or harsh, a
     * grey (lifted) or deep dark bottom. A phone photo that was already tone-mapped scores low.
     */
    fun need(t: Tones): Float {
        val offKey = ColorMath.smoothstep(0.03f, 0.15f, abs(keyOf(t) - KEY))
        val clip = ColorMath.smoothstep(0.002f, 0.02f, t.clippedHigh)
        val flat = ColorMath.smoothstep(0.42f, 0.25f, t.spread)
        val harsh = ColorMath.smoothstep(0.62f, 0.78f, t.spread)
        val lifted = ColorMath.smoothstep(0.16f, 0.28f, t.at(0.005f))
        val dark = ColorMath.smoothstep(0.12f, 0.35f, t.below(0.12f))
        return maxOf(offKey, clip, flat, harsh, lifted, dark)
    }

    /**
     * Median perceptual brightness of the faces in [developed] (the work copy after develop),
     * from the middle of each face box so hair and background stay out, or null when too few
     * pixels are left.
     */
    private fun faceBrightness(work: Work, developed: IntArray, faces: List<FaceArea>): Float? {
        val values = ArrayList<Float>()
        val skin = ArrayList<Float>()
        val lin = FloatArray(3)
        val lab = FloatArray(3)
        for (f in faces) {
            val cx = (f.left + f.right) / 2f
            val cy = (f.top + f.bottom) / 2f
            val hw = (f.right - f.left) * 0.3f
            val hh = (f.bottom - f.top) * 0.3f
            val x0 = ((cx - hw) * work.width).toInt().coerceIn(0, work.width - 1)
            val x1 = ((cx + hw) * work.width).toInt().coerceIn(0, work.width - 1)
            val y0 = ((cy - hh) * work.height).toInt().coerceIn(0, work.height - 1)
            val y1 = ((cy + hh) * work.height).toInt().coerceIn(0, work.height - 1)
            for (y in y0..y1) for (x in x0..x1) {
                val c = developed[y * work.width + x]
                lin[0] = ColorMath.srgbToLinearExact(((c shr 16) and 0xFF) / 255f)
                lin[1] = ColorMath.srgbToLinearExact(((c shr 8) and 0xFF) / 255f)
                lin[2] = ColorMath.srgbToLinearExact((c and 0xFF) / 255f)
                val v = max(ColorMath.luminance(lin[0], lin[1], lin[2]), 0f).pow(DevelopKernel.INV_GAMMA)
                values += v
                if (DevelopKernel.skinWeight(lin, lab) > 0.35f) skin += v
            }
        }
        // Skin only: a beard, glasses or dark hair inside the face box would read the face as
        // dark and push the whole photo brighter. Without enough skin (very dark or very lit skin
        // can miss the skin test), the middle of the box stands in for it.
        if (skin.size >= MIN_FACE_PIXELS && skin.size >= values.size / 6) {
            skin.sort()
            return skin[skin.size / 2]
        }
        if (values.size < MIN_FACE_PIXELS) return null
        values.sort()
        return values[values.size / 2]
    }

    /** Faces smaller than this share of the photo are too small to meter on. */
    private const val MIN_FACE = 0.002f
    private const val MIN_FACE_PIXELS = 12

    /** A face's natural brightness band (perceptual); outside it, exposure moves toward the band's edge. */
    private const val FACE_LOW = 0.30f
    private const val FACE_HIGH = 0.76f
    private const val FACE_UP = 0.6f
    private const val FACE_DOWN = 0.7f
    private const val FACE_WEIGHT = 0.75f

    /** Share of the scene's own brightness (its mood) that Auto keeps, and how far that offset reaches. */
    private const val KEY_KEEP = 0.8f
    private const val KEY_SOFT = 0.09f
    private const val EV_UP_SOFT = 1.5f
    private const val WHITE_POINT = 0.95f
    private const val BLACK_POINT = 0.06f

    /** Darkest parts brighter than this read as lifted grey (about sRGB 22), so Blacks deepens them. */
    private const val BLACKS_LIFTED = 0.085f

    /** Blacks reaches this far, and [BLACKS_HAZE] further on a hazy photo whose darkest parts are lifted grey. */
    private const val BLACKS_FLOOR = -60f
    private const val BLACKS_HAZE = 45f

    /** Mid-grey key in perceptual brightness: the log-average a well-exposed photo sits at. */
    private const val KEY = 0.43f

    /** A night scene's key is below this, ... */
    private const val NIGHT_KEY = 0.18f

    /** ... its 99th percentile (the lights) above this, ... */
    private const val NIGHT_LIGHTS = 0.6f

    /** ... and more than this share of it is darker than 0.12. */
    private const val NIGHT_DARK = 0.2f

    /** How far a night scene's key may rise (perceptual, about half a stop), and the most it is lifted. */
    private const val NIGHT_LIFT = 0.025f
    private const val NIGHT_MAX_EV = 0.5f

    /** Share of Enhance's white balance correction a night scene keeps: its warm lights are the mood. */
    private const val NIGHT_WB = 0.35f
    private const val ENHANCE_WB = 0.6f

    /** Share of the usual Shadows lift a night scene gets. */
    private const val NIGHT_SHADOWS = 0.4f

    private fun maxEv(night: Boolean): Float = if (night) NIGHT_MAX_EV else 2.0f

    /**
     * A night scene: mostly dark with bright lights in it. Night modes (Samsung Night, the
     * iPhone's, HDR+) tone-map their lights well below white, so the lights are looked for at the
     * 99th percentile above 0.6 rather than at clipping. A dim photo with no lights in it is
     * underexposed, not night, and still gets lifted.
     */
    private fun isNight(t: Tones): Boolean = keyOf(t) < NIGHT_KEY && t.at(0.99f) > NIGHT_LIGHTS && t.below(0.12f) > NIGHT_DARK

    /**
     * The photo's key: a log-average of brightness (so a few bright lamps don't decide it),
     * mixed with the median.
     */
    private fun keyOf(t: Tones): Float {
        val logAvg = kotlin.math.exp(t.meanLog.toDouble()).toFloat().pow(DevelopKernel.INV_GAMMA)
        return 0.3f * logAvg + 0.7f * t.median
    }

    /**
     * The value in [lo]..[hi] where [f] crosses zero, assuming it rises with the value; ends of
     * the range when it doesn't cross. [cap] limits the answer from above.
     */
    private fun solve(lo: Float, hi: Float, cap: Float = hi, f: (Float) -> Float): Float {
        var a = lo
        var b = min(hi, cap)
        val fa = f(a)
        val fb = f(b)
        if (fa >= 0f) return a
        if (fb <= 0f) return b
        repeat(SOLVE_STEPS) {
            val m = 0.5f * (a + b)
            if (f(m) < 0f) a = m else b = m
        }
        return 0.5f * (a + b)
    }

    private const val SOLVE_STEPS = 7

    private fun medianChroma(pixels: IntArray): Float {
        val lab = FloatArray(3)
        val values = FloatArray(pixels.size)
        var n = 0
        for (i in pixels.indices step 2) {
            val c = pixels[i]
            ColorMath.linearToOklab(
                ColorMath.srgbToLinearExact(((c shr 16) and 0xFF) / 255f),
                ColorMath.srgbToLinearExact(((c shr 8) and 0xFF) / 255f),
                ColorMath.srgbToLinearExact((c and 0xFF) / 255f),
                lab,
            )
            values[n++] = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        }
        val v = values.copyOf(n)
        v.sort()
        return if (n == 0) 0f else v[n / 2]
    }

    // --- White balance ----------------------------------------------------------------------

    /**
     * Auto white balance: the Temp and Tint that neutralise the light found in the near-grey
     * parts of [work]. A warm cast keeps a little warmth, and a strong warm cast over a bright
     * (a sunset, candles) keeps a little more, because that light is often the point of the
     * photo.
     */
    fun whiteBalance(work: Work, faces: Boolean = false): Pair<Float, Float> {
        val light = light(work) ?: return 0f to 0f
        val full = WhiteBalance.neutralise(light)
        var temp = full.temp
        if (temp < 0f) {
            // Removing warmth: keep 15% of it, and a little more of a very warm light (a sunset,
            // candles), which is usually why the photo was taken.
            temp *= 0.85f * (1f - 0.25f * ColorMath.smoothstep(-40f, -80f, temp))
            // Skin reads as cold, grey or blue long before a wall looks warm, and mixed light (a
            // warm lamp beside blue LEDs) fools the grey finder, so a portrait is only cooled a little.
            if (faces) temp = max(temp * 0.35f, -FACE_COOL_LIMIT)
        } else {
            // Removing coolness (shade, blue hour): keep some of the mood, and much more of it
            // in a dim scene, where a blue light is the look rather than a mistake.
            val key = keyOf(work.measure(DevelopSettings.DEFAULT))
            temp = soft(temp * COOL_KEEP * (1f - 0.55f * ColorMath.smoothstep(0.34f, 0.16f, key)), TEMP_LIMIT)
        }
        // Real light varies mostly along warm-cool; a strong green or magenta reading is more
        // often a coloured object taken for grey, so Tint moves less and never to an extreme.
        val tint = soft(full.tint * TINT_SHARE, if (faces) TINT_LIMIT_FACES else TINT_LIMIT)
        return kotlin.math.round(temp) to kotlin.math.round(tint)
    }

    /** [x] eased toward ±[limit]: unchanged when small, never past the limit. */
    private fun soft(x: Float, limit: Float): Float = limit * kotlin.math.tanh(x / limit)

    private const val COOL_KEEP = 0.75f
    private const val FACE_COOL_LIMIT = 12f
    private const val TINT_SHARE = 0.9f
    private const val TINT_LIMIT = 30f

    /** With faces, a green or magenta shift shows on skin first (grey-pink or sickly), so it stays small. */
    private const val TINT_LIMIT_FACES = 10f
    private const val TEMP_LIMIT = 75f

    /**
     * The colour of the light in [work] (linear RGB, unit luminance), or null when the photo
     * has no part that could be grey (a photo of one strong colour).
     *
     * A colour cast moves every colour in the photo the same way, so the photo's near-grey
     * surfaces (walls, roads, clouds, clothes) gather into one cluster off the grey point. The
     * densest cluster close to grey wins, so a big blue sky or green lawn, which sit further
     * out, doesn't pull the answer; skin, clipped and very dark pixels are left out.
     */
    fun light(work: Work): FloatArray? {
        val n = work.pixels.size
        val lab = FloatArray(3)
        val c = FloatArray(3)
        val pa = FloatArray(n)
        val pb = FloatArray(n)
        val weight = FloatArray(n)
        val hist = FloatArray(BINS * BINS)
        var total = 0f
        for (i in 0 until n) {
            val p = work.pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            if (max(r, max(g, b)) >= 250) continue
            c[0] = ColorMath.srgbToLinearExact(r / 255f)
            c[1] = ColorMath.srgbToLinearExact(g / 255f)
            c[2] = ColorMath.srgbToLinearExact(b / 255f)
            if (ColorMath.luminance(c[0], c[1], c[2]) < 0.012f) continue
            if (DevelopKernel.skinWeight(c, lab) > 0.4f) continue
            // skinWeight left the colour's OKLab in lab.
            val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
            if (chroma > RANGE) continue
            // Leaves and grass: a sunlit bush fills the photo with yellow-green that the cluster
            // took for grey, so Enhance cooled the photo and pushed it magenta (red flowers turned
            // pink). A real green cast on grey is far weaker than foliage, so foliage never forms
            // the cluster; it still counts in grey world.
            val foliage = chroma > FOLIAGE_CHROMA && lab[1] < 0f && lab[2] > -0.3f * lab[1]
            val w = lab[0]
            pa[i] = lab[1]
            pb[i] = lab[2]
            weight[i] = w
            total += w
            if (!foliage) hist[bin(lab[1]) * BINS + bin(lab[2])] += w
        }
        if (total <= 0f) return null
        // Grey world: averaged over a whole scene, colours tend to grey, so the average leans
        // the way of the light. It breaks ties between clusters (a grey wall under warm light
        // or a blue sky that the warmth turned grey).
        var worldA = 0f
        var worldB = 0f
        for (i in 0 until n) {
            worldA += pa[i] * weight[i]
            worldB += pb[i] * weight[i]
        }
        worldA /= total
        worldB /= total
        // Densest cluster, smoothed over neighbouring bins, preferring ones near grey.
        var best = -1
        var bestScore = 0f
        for (ia in 0 until BINS) {
            for (ib in 0 until BINS) {
                var mass = 0f
                for (da in -1..1) for (db in -1..1) {
                    val ja = ia + da
                    val jb = ib + db
                    if (ja in 0 until BINS && jb in 0 until BINS) mass += hist[ja * BINS + jb] * if (da == 0 && db == 0) 1f else 0.5f
                }
                val ca = centre(ia)
                val cb = centre(ib)
                val wa = ca - worldA
                val wb = cb - worldB
                val score = mass * kotlin.math.exp(-(ca * ca + cb * cb) / (2f * NEAR * NEAR) - (wa * wa + wb * wb) / (2f * WORLD * WORLD))
                if (score > bestScore) {
                    bestScore = score
                    best = ia * BINS + ib
                }
            }
        }
        if (best < 0) return null
        // The light is the average colour of the pixels in that cluster.
        val peakA = centre(best / BINS)
        val peakB = centre(best % BINS)
        val sum = DoubleArray(3)
        var count = 0f
        for (i in 0 until n) {
            if (weight[i] <= 0f) continue
            val da = pa[i] - peakA
            val db = pb[i] - peakB
            if (da * da + db * db > CLUSTER * CLUSTER) continue
            val p = work.pixels[i]
            val w = weight[i]
            sum[0] += ColorMath.srgbToLinearExact(((p shr 16) and 0xFF) / 255f) * w
            sum[1] += ColorMath.srgbToLinearExact(((p shr 8) and 0xFF) / 255f) * w
            sum[2] += ColorMath.srgbToLinearExact((p and 0xFF) / 255f) * w
            count += w
        }
        // Too small a cluster to trust: no grey in the photo.
        if (count < total * 0.04f) return null
        return unit(FloatArray(3) { (sum[it] / count).toFloat() })
    }

    private const val RANGE = 0.15f
    private const val FOLIAGE_CHROMA = 0.05f
    private const val BINS = 25
    private const val NEAR = 0.07f
    private const val WORLD = 0.04f
    private const val CLUSTER = 0.018f

    private fun bin(v: Float): Int = (((v + RANGE) / (2f * RANGE)) * BINS).toInt().coerceIn(0, BINS - 1)

    private fun centre(i: Int): Float = -RANGE + (i + 0.5f) * 2f * RANGE / BINS

    private fun unit(c: FloatArray): FloatArray {
        val y = ColorMath.luminance(c[0], c[1], c[2])
        return FloatArray(3) { max(c[it], 1e-4f) / max(y, 1e-4f) }
    }

    // --- Enhance ----------------------------------------------------------------------------

    /**
     * Enhance at full strength: Auto (measured after the white balance it picks), white
     * balance, a touch more colour, and presence where the photo can take it. Returns the values
     * of [ENHANCE_PARAMS].
     */
    fun enhance(work: Work, base: DevelopSettings = DevelopSettings.DEFAULT, faces: List<FaceArea> = emptyList()): Map<DevelopParam, Float> {
        val (fullTemp, fullTint) = whiteBalance(work, faces.any { it.area > MIN_FACE })
        // A night street or a candle-lit room is warm on purpose: Enhance keeps most of it, as the
        // phone makers' night modes do, instead of neutralising it to a cold blue.
        val nightShare = if (isNight(work.measure(base.with(TONE_PARAMS.associateWith { it.default })))) NIGHT_WB else 1f
        // Enhance polishes a photo the camera has already balanced: it moves part of the way to the
        // estimate, so a wrong guess (sunlit leaves or soil taken for grey) can't flip the colours,
        // while a real cast still clearly improves. Auto White Balance in Light gives the full move.
        val temp = fullTemp * nightShare * ENHANCE_WB
        val tint = fullTint * nightShare * ENHANCE_WB
        val balanced = base.with(mapOf(DevelopParam.TEMPERATURE to temp, DevelopParam.TINT to tint))
        val tone = auto(work, balanced, faces)
        var s = balanced.with(tone)
        val tones = work.measure(s)
        val hazy = haze(work)
        val flat = ColorMath.smoothstep(0.55f, 0.3f, tones.spread)
        val gentle = 0.5f + 0.5f * need(work.measure(base.with(TONE_PARAMS.associateWith { it.default })))
        // A portrait (faces covering much of the frame) gets little texture and clarity: both
        // show pores and blemishes and make skin look harsh and fake.
        val portrait = ColorMath.smoothstep(0.02f, 0.12f, faces.sumOf { it.area.toDouble() }.toFloat())
        val presence = 1f - 0.7f * portrait
        val changes = mapOf(
            DevelopParam.VIBRANCE to (s[DevelopParam.VIBRANCE] + 6f * gentle).coerceAtMost(26f),
            DevelopParam.TEXTURE to 7f * presence,
            DevelopParam.CLARITY to (3f + 7f * flat) * presence,
            DevelopParam.DEHAZE to 22f * hazy,
            DevelopParam.SHADOWS to (s[DevelopParam.SHADOWS] + if (tones.below(0.18f) > 0.08f) 4f else 0f).coerceAtMost(45f),
        )
        s = s.with(changes)
        return ENHANCE_PARAMS.associateWith { kotlin.math.round(s[it] * 100f) / 100f }
    }

    /** What Smart retouch sets, on top of [ENHANCE_PARAMS]. */
    val RETOUCH_PARAMS: List<DevelopParam> = ENHANCE_PARAMS + listOf(
        DevelopParam.NOISE_REDUCTION, DevelopParam.COLOR_NOISE, DevelopParam.SHARPENING, DevelopParam.SHARPEN_MASKING,
    )

    /**
     * Smart retouch: the whole photo in one tap, as a careful editor would do it. Enhance's light,
     * colour and white balance (face-aware), then detail that fits the photo: grain and colour
     * speckle cleaned in proportion to the measured [noise] (unless [aiDenoise] runs the AI model
     * instead), and a light sharpen on clean photos that only touches edges, so skin and flat
     * areas stay smooth. On portraits texture and clarity stay lower still, so skin never looks
     * etched. The face retouch itself is a separate step the editor adds.
     */
    fun retouch(
        work: Work,
        base: DevelopSettings = DevelopSettings.DEFAULT,
        faces: List<FaceArea> = emptyList(),
        noise: NoiseLevel? = null,
        aiDenoise: Boolean = false,
    ): Map<DevelopParam, Float> {
        val enhanced = enhance(work, base, faces)
        var s = base.with(enhanced)
        val portrait = ColorMath.smoothstep(0.02f, 0.12f, faces.sumOf { it.area.toDouble() }.toFloat())
        val level = noise ?: NoiseLevel.LOW
        val (luma, colour) = when (level) {
            NoiseLevel.CLEAN -> 0f to 0f
            NoiseLevel.LOW -> 12f to 20f
            NoiseLevel.MEDIUM -> 28f to 35f
            NoiseLevel.HIGH -> 42f to 50f
        }
        // Phones sharpen their own photos, so only a clean one gets a touch more, on edges only.
        val sharpen = when (level) {
            NoiseLevel.CLEAN -> 18f
            NoiseLevel.LOW -> 10f
            else -> 0f
        } * (1f - 0.5f * portrait)
        val changes = mapOf(
            DevelopParam.TEXTURE to s[DevelopParam.TEXTURE] * (1f - 0.5f * portrait),
            DevelopParam.CLARITY to s[DevelopParam.CLARITY] * (1f - 0.4f * portrait),
            // Never less than what the photo already had: the user's own choices stay.
            DevelopParam.NOISE_REDUCTION to if (aiDenoise) base[DevelopParam.NOISE_REDUCTION] else max(base[DevelopParam.NOISE_REDUCTION], luma),
            DevelopParam.COLOR_NOISE to if (aiDenoise) base[DevelopParam.COLOR_NOISE] else max(base[DevelopParam.COLOR_NOISE], colour),
            DevelopParam.SHARPENING to if (base[DevelopParam.SHARPENING] > 0f) base[DevelopParam.SHARPENING] else sharpen,
            DevelopParam.SHARPEN_MASKING to if (base[DevelopParam.SHARPENING] <= 0f && sharpen > 0f) 60f else base[DevelopParam.SHARPEN_MASKING],
        )
        s = s.with(changes)
        return RETOUCH_PARAMS.associateWith { kotlin.math.round(s[it] * 100f) / 100f }
    }

    /**
     * How hazy the photo is, 0..1. Haze is a veil over the whole photo: even its darkest parts
     * are lifted, and the dehaze map shows low transmission across most of it. A grey wall can
     * look hazy to the dehaze map alone, so both have to agree.
     */
    fun haze(work: Work): Float {
        val t = work.analysis.haze.values
        if (t.isEmpty()) return 0f
        val sorted = t.copyOf()
        sorted.sort()
        val transmission = sorted[sorted.size / 2]
        val darkest = FloatArray(work.pixels.size) { i ->
            val c = work.pixels[i]
            min((c shr 16) and 0xFF, min((c shr 8) and 0xFF, c and 0xFF)) / 255f
        }
        darkest.sort()
        val floor = darkest[(darkest.size * 0.03f).toInt()]
        return ColorMath.smoothstep(0.18f, 0.38f, floor) * ColorMath.smoothstep(0.8f, 0.5f, transmission)
    }

    /**
     * [full] (Enhance or Auto at 100%) scaled to [amount] percent of the change from [base]:
     * 0 gives back [base], 150 goes half as far again, each value kept inside its slider.
     */
    fun scaled(base: DevelopSettings, full: Map<DevelopParam, Float>, amount: Float): DevelopSettings {
        val k = amount / 100f
        return base.with(full.mapValues { (p, v) -> base[p] + (v - base[p]) * k })
    }

    // --- Black and white --------------------------------------------------------------------

    /**
     * A black and white mix for [work]: a natural base (skin a little lighter, sky a little
     * darker, as panchromatic film renders them), then colours that would come out as the same
     * grey are pushed apart, so the photo keeps its separation instead of turning to mush.
     */
    fun monoMix(work: Work): Map<DevelopParam, Float> {
        val weight = FloatArray(8)
        val lightness = FloatArray(8)
        val lab = FloatArray(3)
        val band = IntArray(1)
        var total = 0f
        var lSum = 0f
        for (c in work.pixels) {
            val r = ColorMath.srgbToLinearExact(((c shr 16) and 0xFF) / 255f)
            val g = ColorMath.srgbToLinearExact(((c shr 8) and 0xFF) / 255f)
            val b = ColorMath.srgbToLinearExact((c and 0xFF) / 255f)
            ColorMath.linearToOklab(r, g, b, lab)
            val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
            lSum += lab[0]
            if (chroma < 0.03f) continue
            val hue = Math.toDegrees(kotlin.math.atan2(lab[2], lab[1]).toDouble()).toFloat()
            val t = DevelopColour.band(hue, band)
            val i = band[0]
            val j = (i + 1) % 8
            weight[i] += chroma * (1f - t)
            weight[j] += chroma * t
            lightness[i] += lab[0] * chroma * (1f - t)
            lightness[j] += lab[0] * chroma * t
            total += chroma
        }
        val mean = lSum / work.pixels.size
        val mix = NATURAL_MONO.copyOf()
        if (total > 0f) {
            for (i in 0 until 8) {
                val share = weight[i] / total
                if (share < 0.06f) continue
                val l = lightness[i] / weight[i]
                // Colours near the photo's mean grey move away from it, in the direction they lean.
                val near = 1f - ColorMath.smoothstep(0.04f, 0.15f, abs(l - mean))
                val dir = if (l >= mean) 1f else -1f
                mix[i] += dir * near * 30f * min(1f, share * 3f)
            }
        }
        return MixColour.entries.associate { it.monoParam to mix[it.ordinal].roundToInt().toFloat().coerceIn(-100f, 100f) }
    }

    /** Red, orange, yellow, green, aqua, blue, purple, magenta: a natural black and white. */
    private val NATURAL_MONO = floatArrayOf(0f, 12f, 6f, -6f, -10f, -15f, -6f, 0f)
}

/**
 * The classic colour filters of black and white film, as mixer settings: a yellow filter
 * darkens a blue sky a little, red darkens it a lot and lightens skin, green lightens foliage
 * and darkens skin, blue does the opposite of red.
 */
enum class MonoFilter(val label: String, val mix: FloatArray) {
    NONE("None", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    YELLOW("Yellow", floatArrayOf(6f, 14f, 22f, 6f, -14f, -30f, -18f, -4f)),
    ORANGE("Orange", floatArrayOf(16f, 26f, 14f, -6f, -24f, -42f, -24f, 0f)),
    RED("Red", floatArrayOf(36f, 28f, 8f, -22f, -36f, -52f, -26f, 14f)),
    GREEN("Green", floatArrayOf(-22f, -10f, 16f, 30f, 10f, -10f, -14f, -18f)),
    BLUE("Blue", floatArrayOf(-28f, -22f, -14f, -6f, 22f, 32f, 18f, 0f)),
    ;

    fun settings(): Map<DevelopParam, Float> = MixColour.entries.associate { it.monoParam to mix[it.ordinal] }

    companion object {
        fun matching(settings: DevelopSettings): MonoFilter? =
            entries.firstOrNull { f -> MixColour.entries.all { settings[it.monoParam] == f.mix[it.ordinal] } }
    }
}
