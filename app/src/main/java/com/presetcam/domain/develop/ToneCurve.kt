package com.presetcam.domain.develop

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** One point of a tone curve: input and output brightness, both 0..1 in sRGB. */
@Serializable
data class CurvePoint(val x: Float, val y: Float)

/** Which curve the point editor shows: the one for all channels, or one colour channel. */
@Serializable
enum class CurveChannel(val label: String) { MASTER("All"), RED("Red"), GREEN("Green"), BLUE("Blue") }

/**
 * The point curves of one photo, Lightroom style: one for all channels and one for each of
 * red, green and blue. An empty list is the straight line. A list always holds its two end
 * points, so the black and white ends can be moved too (a faded black, a softened white).
 */
@Serializable
data class PointCurves(
    val master: List<CurvePoint> = emptyList(),
    val red: List<CurvePoint> = emptyList(),
    val green: List<CurvePoint> = emptyList(),
    val blue: List<CurvePoint> = emptyList(),
) {
    operator fun get(channel: CurveChannel): List<CurvePoint> = when (channel) {
        CurveChannel.MASTER -> master
        CurveChannel.RED -> red
        CurveChannel.GREEN -> green
        CurveChannel.BLUE -> blue
    }

    /** [channel]'s curve set to [points], tidied; a straight line is stored as empty. */
    fun with(channel: CurveChannel, points: List<CurvePoint>): PointCurves {
        val tidy = ToneCurves.tidy(points).takeUnless { ToneCurves.isStraight(it) } ?: emptyList()
        return when (channel) {
            CurveChannel.MASTER -> copy(master = tidy)
            CurveChannel.RED -> copy(red = tidy)
            CurveChannel.GREEN -> copy(green = tidy)
            CurveChannel.BLUE -> copy(blue = tidy)
        }
    }

    fun isDefault(channel: CurveChannel): Boolean = this[channel].isEmpty()

    val isDefault: Boolean get() = master.isEmpty() && red.isEmpty() && green.isEmpty() && blue.isEmpty()

    /** The channels whose curve was changed, in display order. */
    val changed: List<CurveChannel> get() = CurveChannel.entries.filter { !isDefault(it) }

    companion object {
        val NONE: PointCurves = PointCurves()
    }
}

/**
 * Tone curve maths, shared by the editor's curve view and the develop engine.
 *
 * Everything works on sRGB-encoded brightness, where a photographer reads a curve. The engine
 * applies, in order, the profile's base curve, the parametric curve (Highlights, Lights, Darks,
 * Shadows over three movable split points), the point curve for all channels and then each
 * channel's own point curve, folded into one lookup table per channel.
 *
 * Point curves are monotone cubic splines (Fritsch and Carlson), so a curve through rising
 * points never wiggles back down between them and adding a point never makes a ripple elsewhere.
 */
object ToneCurves {
    /** Entries in each channel's lookup table. */
    const val SIZE: Int = 256

    /** The most points a curve keeps, ends included. */
    const val MAX_POINTS: Int = 16

    /** Points closer than this in x are merged. */
    const val MIN_GAP: Float = 0.02f

    /** How far the parametric sliders move the curve at ±100, in sRGB brightness. */
    const val PARAMETRIC_REACH: Float = 0.2f

    /** Sorted, inside 0..1, close neighbours merged, at most [MAX_POINTS], with both ends present. */
    fun tidy(points: List<CurvePoint>): List<CurvePoint> {
        if (points.isEmpty()) return emptyList()
        val sorted = points
            .map { CurvePoint(it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f)) }
            .sortedBy { it.x }
        val out = ArrayList<CurvePoint>(sorted.size + 2)
        for (p in sorted) {
            val last = out.lastOrNull()
            if (last != null && p.x - last.x < MIN_GAP) {
                // Keep the end points at the ends; otherwise the later point wins.
                if (last.x == 0f) continue
                out[out.size - 1] = p
            } else {
                out += p
            }
        }
        if (out.first().x < MIN_GAP) out[0] = CurvePoint(0f, out.first().y) else out.add(0, CurvePoint(0f, 0f))
        if (1f - out.last().x < MIN_GAP) out[out.size - 1] = CurvePoint(1f, out.last().y) else out += CurvePoint(1f, 1f)
        while (out.size > MAX_POINTS) out.removeAt(out.size / 2)
        return out
    }

    /** True when [points] (tidied) is the straight line from black to white. */
    fun isStraight(points: List<CurvePoint>): Boolean =
        points.isEmpty() || points.all { abs(it.x - it.y) < 0.002f }

    /** The monotone cubic spline through [points] (tidied, at least two) at [x]. */
    fun evaluate(points: List<CurvePoint>, x: Float): Float {
        if (points.isEmpty()) return x
        if (points.size == 1) return points[0].y
        return Spline(points).at(x)
    }

    /** A spline built once and sampled many times. */
    class Spline(private val points: List<CurvePoint>) {
        private val n = points.size
        private val slopes = FloatArray(n)

        init {
            require(n >= 2) { "A curve needs two points" }
            val d = FloatArray(n - 1) { i ->
                val dx = points[i + 1].x - points[i].x
                if (dx <= 0f) 0f else (points[i + 1].y - points[i].y) / dx
            }
            slopes[0] = d[0]
            slopes[n - 1] = d[n - 2]
            for (i in 1 until n - 1) {
                slopes[i] = if (d[i - 1] * d[i] <= 0f) 0f else (d[i - 1] + d[i]) / 2f
            }
            // Fritsch and Carlson: keep each piece monotone.
            for (i in 0 until n - 1) {
                if (d[i] == 0f) {
                    slopes[i] = 0f
                    slopes[i + 1] = 0f
                    continue
                }
                val a = slopes[i] / d[i]
                val b = slopes[i + 1] / d[i]
                val s = a * a + b * b
                if (s > 9f) {
                    val t = 3f / sqrt(s)
                    slopes[i] = t * a * d[i]
                    slopes[i + 1] = t * b * d[i]
                }
            }
        }

        fun at(x: Float): Float {
            if (x <= points[0].x) return points[0].y
            if (x >= points[n - 1].x) return points[n - 1].y
            var i = 0
            while (i < n - 2 && x > points[i + 1].x) i++
            val p0 = points[i]
            val p1 = points[i + 1]
            val h = p1.x - p0.x
            if (h <= 0f) return p1.y
            val t = (x - p0.x) / h
            val t2 = t * t
            val t3 = t2 * t
            val y = (2f * t3 - 3f * t2 + 1f) * p0.y +
                (t3 - 2f * t2 + t) * h * slopes[i] +
                (-2f * t3 + 3f * t2) * p1.y +
                (t3 - t2) * h * slopes[i + 1]
            return y.coerceIn(0f, 1f)
        }
    }

    /**
     * The parametric curve at [x]: each slider (-1..1) bends its own range, softly overlapping its
     * neighbours like Lightroom's, and the black and white ends stay put.
     */
    fun parametric(highlights: Float, lights: Float, darks: Float, shadows: Float, split1: Float, split2: Float, split3: Float, x: Float): Float {
        if (highlights == 0f && lights == 0f && darks == 0f && shadows == 0f) return x
        val s1 = split1.coerceIn(0.05f, 0.9f)
        val s2 = split2.coerceIn(s1 + 0.02f, 0.93f)
        val s3 = split3.coerceIn(s2 + 0.02f, 0.96f)
        val offset = shadows * bump(x, 0f, s1) + darks * bump(x, s1, s2) + lights * bump(x, s2, s3) + highlights * bump(x, s3, 1f)
        val taper = sqrt((4f * x * (1f - x)).coerceAtLeast(0f))
        return (x + PARAMETRIC_REACH * offset * taper).coerceIn(0f, 1f)
    }

    private fun bump(x: Float, from: Float, to: Float): Float {
        val c = (from + to) / 2f
        val h = (to - from).coerceAtLeast(0.02f)
        val d = abs(x - c) / h
        if (d >= 1f) return 0f
        val k = cos(d * PI / 2).toFloat()
        return k * k
    }

    /**
     * The tone curves of [settings] as one lookup table per channel, laid out r, g, b for each
     * of [SIZE] inputs, or null when every curve is straight (the engine then skips the step).
     * [profile] adds its base curve, scaled by [profileAmount] (0..2).
     */
    fun lut(settings: DevelopSettings, profile: Profile = settings.profile, profileAmount: Float = settings[DevelopParam.PROFILE_AMOUNT] / 100f): FloatArray? {
        val h = settings[DevelopParam.CURVE_HIGHLIGHTS] / 100f
        val l = settings[DevelopParam.CURVE_LIGHTS] / 100f
        val d = settings[DevelopParam.CURVE_DARKS] / 100f
        val s = settings[DevelopParam.CURVE_SHADOWS] / 100f
        val parametricOn = h != 0f || l != 0f || d != 0f || s != 0f
        val base = profile.look.curve.takeIf { it.isNotEmpty() && profileAmount != 0f }
        val curves = settings.curve
        if (!parametricOn && base == null && curves.isDefault) return null
        val split1 = settings[DevelopParam.CURVE_SPLIT_SHADOWS] / 100f
        val split2 = settings[DevelopParam.CURVE_SPLIT_MIDTONES] / 100f
        val split3 = settings[DevelopParam.CURVE_SPLIT_HIGHLIGHTS] / 100f
        val baseSpline = base?.let { Spline(tidy(it)) }
        val master = curves.master.takeIf { it.size >= 2 }?.let { Spline(it) }
        val channel = arrayOf(curves.red, curves.green, curves.blue).map { pts -> pts.takeIf { it.size >= 2 }?.let { Spline(it) } }
        val out = FloatArray(SIZE * 3)
        for (i in 0 until SIZE) {
            val x = i / (SIZE - 1f)
            var y = x
            if (baseSpline != null) y = (y + (baseSpline.at(y) - y) * profileAmount).coerceIn(0f, 1f)
            if (parametricOn) y = parametric(h, l, d, s, split1, split2, split3, y)
            if (master != null) y = master.at(y)
            for (c in 0..2) out[i * 3 + c] = channel[c]?.at(y) ?: y
        }
        // The parametric bumps can leave a tiny dip where ranges overlap; a curve that brightens
        // should never darken a brighter input, so each channel is made non-decreasing when the
        // curves the user drew are themselves rising.
        if (curves.isDefault || isRising(curves)) {
            for (c in 0..2) {
                var top = 0f
                for (i in 0 until SIZE) {
                    val v = out[i * 3 + c]
                    if (v < top) out[i * 3 + c] = top else top = v
                }
            }
        }
        return out
    }

    /**
     * The tone curves split into the three stages the engine applies, in order: the profile's base
     * curve on each channel (part of the profile's look), the parametric sliders and the "All" curve
     * on brightness with the colour kept, then the Red, Green and Blue curves on their channel.
     * The middle stage used to run on each channel too, so Lights and Darks moved hues (skin went
     * pink, greens brown: Dec 25 review, 5/10). Null when every curve is straight.
     */
    fun parts(settings: DevelopSettings, profile: Profile = settings.profile, profileAmount: Float = settings[DevelopParam.PROFILE_AMOUNT] / 100f): CurveParts? {
        val h = settings[DevelopParam.CURVE_HIGHLIGHTS] / 100f
        val l = settings[DevelopParam.CURVE_LIGHTS] / 100f
        val d = settings[DevelopParam.CURVE_DARKS] / 100f
        val s = settings[DevelopParam.CURVE_SHADOWS] / 100f
        val parametricOn = h != 0f || l != 0f || d != 0f || s != 0f
        val base = profile.look.curve.takeIf { it.isNotEmpty() && profileAmount != 0f }
        val curves = settings.curve
        val master = curves.master.takeIf { it.size >= 2 }?.let { Spline(it) }
        val channel = arrayOf(curves.red, curves.green, curves.blue).map { pts -> pts.takeIf { it.size >= 2 }?.let { Spline(it) } }
        if (!parametricOn && base == null && master == null && channel.all { it == null }) return null
        val split1 = settings[DevelopParam.CURVE_SPLIT_SHADOWS] / 100f
        val split2 = settings[DevelopParam.CURVE_SPLIT_MIDTONES] / 100f
        val split3 = settings[DevelopParam.CURVE_SPLIT_HIGHLIGHTS] / 100f
        val pre = base?.let { b ->
            val spline = Spline(tidy(b))
            FloatArray(SIZE) { i -> val x = i / (SIZE - 1f); (x + (spline.at(x) - x) * profileAmount).coerceIn(0f, 1f) }
        }
        val tone = if (parametricOn || master != null) {
            FloatArray(SIZE) { i ->
                var y = i / (SIZE - 1f)
                if (parametricOn) y = parametric(h, l, d, s, split1, split2, split3, y)
                if (master != null) y = master.at(y)
                y
            }.also { if (curves.master.zipWithNext().all { (a, b) -> b.y >= a.y }) nonDecreasing(it) }
        } else {
            null
        }
        val post = if (channel.any { it != null }) {
            FloatArray(SIZE * 3) { k -> val x = (k / 3) / (SIZE - 1f); channel[k % 3]?.at(x) ?: x }
        } else {
            null
        }
        return CurveParts(pre, tone, post)
    }

    private fun nonDecreasing(v: FloatArray) {
        var top = 0f
        for (i in v.indices) if (v[i] < top) v[i] = top else top = v[i]
    }

    /** [table] (one value per input) at [e], interpolated. */
    fun sample1(table: FloatArray, e: Float): Float {
        val t = e.coerceIn(0f, 1f) * (SIZE - 1)
        val i0 = min(floor(t).toInt(), SIZE - 2)
        val f = t - i0
        return table[i0] + (table[i0 + 1] - table[i0]) * f
    }

    private fun isRising(curves: PointCurves): Boolean =
        CurveChannel.entries.all { ch -> curves[ch].zipWithNext().all { (a, b) -> b.y >= a.y } }

    /** [lut]'s value for channel [c] (0 r, 1 g, 2 b) at sRGB brightness [e], interpolated. */
    fun sample(lut: FloatArray, c: Int, e: Float): Float {
        val t = e.coerceIn(0f, 1f) * (SIZE - 1)
        val i0 = min(floor(t).toInt(), SIZE - 2)
        val f = t - i0
        val a = lut[i0 * 3 + c]
        val b = lut[(i0 + 1) * 3 + c]
        return a + (b - a) * f
    }

    /** A straight table, bound when no curve is on so the shader always has one. */
    val IDENTITY: FloatArray = FloatArray(SIZE * 3) { i -> (i / 3) / (SIZE - 1f) }

    /** [lut] as RGBA texels for a SIZE×1 float texture. */
    fun texels(lut: FloatArray?): FloatArray {
        val src = lut ?: IDENTITY
        return FloatArray(SIZE * 4) { i -> if (i % 4 == 3) 1f else src[(i / 4) * 3 + i % 4] }
    }
}

/**
 * The three curve stages of [ToneCurves.parts]: [pre] and [tone] hold one value per input,
 * [post] r, g, b for each input; a null stage is straight and skipped.
 */
class CurveParts(val pre: FloatArray?, val tone: FloatArray?, val post: FloatArray?) {
    /** RGBA texels for a SIZE x 3 float texture: the base curve, the brightness curve, the channel curves. */
    fun texels(): FloatArray {
        val n = ToneCurves.SIZE
        val out = FloatArray(n * 3 * 4)
        for (i in 0 until n) {
            val x = i / (n - 1f)
            val p = pre?.get(i) ?: x
            val t = tone?.get(i) ?: x
            for (c in 0..2) {
                out[i * 4 + c] = p
                out[(n + i) * 4 + c] = t
                out[(2 * n + i) * 4 + c] = post?.get(i * 3 + c) ?: x
            }
            out[i * 4 + 3] = 1f
            out[(n + i) * 4 + 3] = 1f
            out[(2 * n + i) * 4 + 3] = 1f
        }
        return out
    }

    /** Which stages are on, as bits: 1 base, 2 brightness, 4 channels. */
    val stages: Int get() = (if (pre != null) 1 else 0) or (if (tone != null) 2 else 0) or (if (post != null) 4 else 0)

    override fun equals(other: Any?): Boolean = other is CurveParts &&
        (pre?.contentEquals(other.pre) ?: (other.pre == null)) &&
        (tone?.contentEquals(other.tone) ?: (other.tone == null)) &&
        (post?.contentEquals(other.post) ?: (other.post == null))

    override fun hashCode(): Int = (pre?.contentHashCode() ?: 0) * 31 * 31 + (tone?.contentHashCode() ?: 0) * 31 + (post?.contentHashCode() ?: 0)
}
