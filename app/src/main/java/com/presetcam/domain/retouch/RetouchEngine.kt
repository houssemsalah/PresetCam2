package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** An RGB image (or a crop of one) as three planes of 0..1 values. */
class RgbImage(val r: Plane, val g: Plane, val b: Plane) {
    init {
        require(r.width == g.width && g.width == b.width && r.height == g.height && g.height == b.height) { "Channel sizes differ" }
    }

    val width: Int get() = r.width
    val height: Int get() = r.height
    val channels: List<Plane> get() = listOf(r, g, b)

    companion object {
        fun blank(width: Int, height: Int): RgbImage = RgbImage(Plane(width, height), Plane(width, height), Plane(width, height))
    }
}

/** What the retoucher did to one face, for the diagnostics log. */
data class RetouchResult(val applied: Boolean, val steps: List<String>, val reason: String? = null)

/**
 * Face retouching in the spirit of a portrait retoucher's workflow, done on the full-resolution
 * photo:
 * 1. A skin mask: the face outline minus eyes, brows and lips, gated by skin colour (so hair,
 *    glasses and background stay sharp) and feathered.
 * 2. Blemishes: small spots darker or redder than their surroundings are filled from their
 *    neighbourhood, keeping the fine texture on top.
 * 3. Smoothing by frequency separation: the low frequencies go through an edge-preserving
 *    guided filter, then the original pore-level texture is added back by the Texture amount, so
 *    skin never turns to plastic.
 * 4. Even tone, under-eye lift, eye clarity, teeth whitening, each in its own mask.
 * 5. Optional shape changes (slimmer face, larger eyes) with smooth local warps.
 *
 * Pure Kotlin on [RgbImage] crops, so every step is unit tested on the JVM.
 */
object RetouchEngine {
    /** Faces narrower than this (in pixels) are too small to retouch without visible artefacts. */
    const val MIN_FACE_PX: Float = 48f

    /** Retouches the face [face] (in [image] coordinates) in place. */
    fun retouch(image: RgbImage, face: FaceLandmarks, settings: RetouchSettings): RetouchResult {
        val s = settings.normalized()
        if (s.isNoOp) return RetouchResult(applied = false, steps = emptyList(), reason = "Retouch is off")
        val contours = face.contours?.takeIf { it.isComplete }
        val faceWidth = contours?.faceWidth ?: face.bounds.width
        if (faceWidth < MIN_FACE_PX) {
            return RetouchResult(applied = false, steps = emptyList(), reason = "Face is ${faceWidth.roundToInt()} px wide, too small to retouch")
        }
        val steps = mutableListOf<String>()
        val skin = skinMask(image, face, contours, faceWidth)
        if (s.blemishes > 0) {
            removeBlemishes(image, skin, faceWidth, s.blemishes / MAXF)
            steps += "blemishes"
        }
        if (s.smoothing > 0) {
            smooth(image, skin, faceWidth, s.smoothing / MAXF, s.texture / MAXF)
            steps += "smoothing"
        }
        if (s.evenTone > 0) {
            evenTone(image, skin, faceWidth, s.evenTone / MAXF)
            steps += "even tone"
        }
        if (contours != null) {
            if (s.underEye > 0) {
                liftUnderEyes(image, skin, contours, s.underEye / MAXF)
                steps += "under-eye"
            }
            if (s.eyes > 0) {
                brightenEyes(image, contours, s.eyes / MAXF)
                steps += "eyes"
            }
            if (s.teeth > 0) {
                whitenTeeth(image, contours, s.teeth / MAXF)
                steps += "teeth"
            }
            if (s.slimFace > 0 || s.enlargeEyes > 0) {
                reshape(image, contours, s.slimFace / MAXF, s.enlargeEyes / MAXF)
                steps += "shape"
            }
        } else if (s.underEye > 0 || s.eyes > 0 || s.teeth > 0 || s.slimFace > 0 || s.enlargeEyes > 0) {
            steps += "skin only (no face outline for this face)"
        }
        image.channels.forEach { plane -> for (i in 0 until plane.size) plane.values[i] = plane.values[i].coerceIn(0f, 1f) }
        return RetouchResult(applied = true, steps = steps)
    }

    // --- Masks ------------------------------------------------------------------------------

    /** 0..1 likelihood that a colour is skin, for any complexion (BT.601 chroma). */
    fun skinLikelihood(r: Float, g: Float, b: Float): Float {
        val y = LUMA_R * r + LUMA_G * g + LUMA_B * b
        val cb = (b - y) * CB_SCALE
        val cr = (r - y) * CR_SCALE
        val inCr = Raster.smoothstep(-0.005f, 0.03f, cr) * (1f - Raster.smoothstep(0.19f, 0.26f, cr))
        val inCb = Raster.smoothstep(-0.25f, -0.17f, cb) * (1f - Raster.smoothstep(0.01f, 0.05f, cb))
        val inY = Raster.smoothstep(0.04f, 0.12f, y) * (1f - Raster.smoothstep(0.96f, 0.995f, y))
        return inCr * inCb * inY
    }

    /** Face outline minus eyes, brows and lips, times skin colour, feathered. */
    fun skinMask(image: RgbImage, face: FaceLandmarks, contours: FaceContours?, faceWidth: Float): Plane {
        val geometry = Plane(image.width, image.height)
        if (contours != null) {
            Raster.fillPolygon(geometry, contours.ovalPolygon(), 1f)
            listOf(
                FaceContours.scaled(contours.leftEyePolygon(), EYE_CUTOUT),
                FaceContours.scaled(contours.rightEyePolygon(), EYE_CUTOUT),
                FaceContours.scaled(contours.leftBrowPolygon(), BROW_CUTOUT),
                FaceContours.scaled(contours.rightBrowPolygon(), BROW_CUTOUT),
                FaceContours.scaled(contours.lipsPolygon(), LIP_CUTOUT),
            ).forEach { Raster.fillPolygon(geometry, it, 0f) }
        } else {
            val b = face.bounds
            Raster.fillPolygon(geometry, FaceContours.ellipse(b.center, b.width * 0.46f, b.height * 0.56f, 0f), 1f)
        }
        val gateRadius = max(1, (faceWidth / 120f).roundToInt())
        val lr = Raster.boxBlur(image.r, gateRadius)
        val lg = Raster.boxBlur(image.g, gateRadius)
        val lb = Raster.boxBlur(image.b, gateRadius)
        val mask = Plane(image.width, image.height)
        for (i in 0 until mask.size) {
            val gm = geometry.values[i]
            if (gm > 0f) mask.values[i] = gm * skinLikelihood(lr.values[i], lg.values[i], lb.values[i])
        }
        return Raster.softBlur(mask, max(1, (faceWidth * FEATHER).roundToInt()))
    }

    // --- Skin -------------------------------------------------------------------------------

    /** Fills spots that are darker or redder than their surroundings from the neighbourhood. */
    fun removeBlemishes(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float) {
        val detect = max(2, (faceWidth / 70f).roundToInt())
        val fineR = max(1, (faceWidth / 350f).roundToInt())
        val ycc = Ycc.of(image)
        val yFine = Raster.boxBlur(ycc.y, fineR)
        val yLow = Raster.softBlur(ycc.y, detect)
        val crFine = Raster.boxBlur(ycc.cr, fineR)
        val crLow = Raster.softBlur(ycc.cr, detect)
        val spot = Plane(image.width, image.height)
        for (i in 0 until spot.size) {
            val sk = skin.values[i]
            if (sk <= 0f) continue
            val dark = Raster.smoothstep(0.012f, 0.045f, yLow.values[i] - yFine.values[i])
            val red = Raster.smoothstep(0.012f, 0.04f, crFine.values[i] - crLow.values[i])
            spot.values[i] = max(dark, red) * sk
        }
        val spread = Raster.softBlur(spot, max(1, detect / 3))
        for (ch in image.channels) {
            val fine = Raster.boxBlur(ch, fineR)
            val fill = Raster.softBlur(ch, detect * 2)
            for (i in 0 until ch.size) {
                val m = min(1f, spread.values[i] * SPOT_GAIN) * amount
                if (m > 0f) ch.values[i] += m * (fill.values[i] - fine.values[i])
            }
        }
    }

    /**
     * Frequency separation: the low-pass layer is smoothed by an edge-preserving guided filter,
     * then [texture] of the original fine detail is added back.
     */
    fun smooth(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float, texture: Float) {
        val radius = max(2, (faceWidth * 0.025f).roundToInt())
        val epsRoot = 0.010f + 0.045f * amount
        val eps = epsRoot * epsRoot
        val factor = (radius / 6).coerceIn(1, 4)
        val fineR = max(1, (faceWidth / 350f).roundToInt())
        val keep = 0.3f + 0.7f * texture
        val blend = min(1f, 0.35f + 0.65f * amount)
        for (ch in image.channels) {
            val fine = Raster.boxBlur(ch, fineR)
            val base = Raster.guidedFilter(fine, radius, eps, factor)
            for (i in 0 until ch.size) {
                val m = skin.values[i] * blend
                if (m <= 0f) continue
                val original = ch.values[i]
                val retouched = base.values[i] + keep * (original - fine.values[i])
                ch.values[i] = original + m * (retouched - original)
            }
        }
    }

    /** Pulls patchy skin colour (and a little patchy brightness) toward the face's own average. */
    fun evenTone(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float) {
        val r = max(2, (faceWidth / 15f).roundToInt())
        val ycc = Ycc.of(image)
        val cbLow = Raster.softBlur(ycc.cb, r)
        val crLow = Raster.softBlur(ycc.cr, r)
        val yLow = Raster.softBlur(ycc.y, r)
        val yWide = Raster.softBlur(ycc.y, r * 3)
        val meanCb = Raster.weightedMean(cbLow, skin, 0f)
        val meanCr = Raster.weightedMean(crLow, skin, 0f)
        val k = amount * 0.7f
        for (i in 0 until skin.size) {
            val m = skin.values[i] * k
            if (m <= 0f) continue
            ycc.cb.values[i] -= m * (cbLow.values[i] - meanCb)
            ycc.cr.values[i] -= m * (crLow.values[i] - meanCr)
            ycc.y.values[i] -= m * 0.25f * (yLow.values[i] - yWide.values[i])
        }
        ycc.writeTo(image)
    }

    // --- Eyes and mouth ---------------------------------------------------------------------

    private class EyeFrame(val center: Pt, val width: Float, val down: Pt, val angle: Float)

    private fun eyeFrames(c: FaceContours): List<EyeFrame> {
        val axis = c.axis
        var down = Pt(-axis.y, axis.x)
        val mouth = FaceContours.centroid(c.mouthPolygon())
        val eyesMid = (c.leftEyeCenter + c.rightEyeCenter) * 0.5f
        val toMouth = mouth - eyesMid
        if (down.x * toMouth.x + down.y * toMouth.y < 0f) down = down * -1f
        val angle = atan2(axis.y, axis.x)
        return listOf(c.leftEye, c.rightEye).map { eye ->
            val proj = eye.map { it.x * axis.x + it.y * axis.y }
            EyeFrame(FaceContours.centroid(eye), (proj.max() - proj.min()).coerceAtLeast(1f), down, angle)
        }
    }

    /** Lifts dark circles toward the brightness of the surrounding skin and removes their colour cast. */
    fun liftUnderEyes(image: RgbImage, skin: Plane, c: FaceContours, amount: Float) {
        val frames = eyeFrames(c)
        val eyeWidth = frames.maxOf { it.width }
        val mask = Plane(image.width, image.height)
        frames.forEach { f ->
            val center = f.center + f.down * (0.45f * f.width)
            Raster.fillPolygon(mask, FaceContours.ellipse(center, 0.55f * f.width, 0.3f * f.width, f.angle), 1f)
        }
        val feathered = Raster.softBlur(mask, max(1, (eyeWidth * 0.12f).roundToInt()))
        val ycc = Ycc.of(image)
        val yLow = Raster.softBlur(ycc.y, max(1, (eyeWidth * 0.15f).roundToInt()))
        val reference = Raster.weightedMean(yLow, skin, Raster.weightedMean(ycc.y, feathered, 0.5f))
        val meanCb = Raster.weightedMean(ycc.cb, skin, 0f)
        val meanCr = Raster.weightedMean(ycc.cr, skin, 0f)
        for (i in 0 until mask.size) {
            val m = feathered.values[i] * min(1f, skin.values[i] * 2f)
            if (m <= 0f) continue
            val lift = max(0f, reference - yLow.values[i]) * amount * 0.85f * m
            ycc.y.values[i] += lift
            ycc.cb.values[i] += (meanCb - ycc.cb.values[i]) * amount * 0.5f * m
            ycc.cr.values[i] += (meanCr - ycc.cr.values[i]) * amount * 0.5f * m
        }
        ycc.writeTo(image)
    }

    /** Clarity (unsharp mask) and a slight brightness lift inside the eye outlines. */
    fun brightenEyes(image: RgbImage, c: FaceContours, amount: Float) {
        val frames = eyeFrames(c)
        val eyeWidth = frames.maxOf { it.width }
        val mask = Plane(image.width, image.height)
        Raster.fillPolygon(mask, FaceContours.scaled(c.leftEyePolygon(), 1.1f), 1f)
        Raster.fillPolygon(mask, FaceContours.scaled(c.rightEyePolygon(), 1.1f), 1f)
        val feathered = Raster.softBlur(mask, max(1, (eyeWidth * 0.04f).roundToInt()))
        clarify(image, feathered, eyeWidth, amount)
    }

    /** Clarity and a slight lift inside [feathered] (a painted area); [eyeWidth] sets the detail scale. */
    fun clarify(image: RgbImage, feathered: Plane, eyeWidth: Float, amount: Float) {
        val blurR = max(1, (eyeWidth / 45f).roundToInt())
        for (ch in image.channels) {
            val blur = Raster.boxBlur(ch, blurR)
            for (i in 0 until ch.size) {
                val m = feathered.values[i] * amount
                if (m <= 0f) continue
                val v = ch.values[i]
                ch.values[i] = v + m * 1.2f * (v - blur.values[i]) + m * 0.05f * (1f - v)
            }
        }
    }

    /** Whitens bright, low-saturation pixels inside the mouth (teeth), never lips or gums. */
    fun whitenTeeth(image: RgbImage, c: FaceContours, amount: Float) {
        val mouth = c.mouthPolygon()
        val mouthWidth = Box.around(mouth).width
        if (mouthWidth < 4f) return
        val mask = Plane(image.width, image.height)
        Raster.fillPolygon(mask, mouth, 1f)
        val feathered = Raster.softBlur(mask, max(1, (mouthWidth * 0.02f).roundToInt()))
        whiten(image, feathered, amount)
    }

    /**
     * Whitens teeth inside [mask]: only bright, low-saturation, not-red pixels change, so lips,
     * gums and skin under a careless brush stay as they are.
     */
    fun whiten(image: RgbImage, mask: Plane, amount: Float) {
        val ycc = Ycc.of(image)
        for (i in 0 until mask.size) {
            val area = mask.values[i]
            if (area <= 0f) continue
            val y = ycc.y.values[i]
            val cb = ycc.cb.values[i]
            val cr = ycc.cr.values[i]
            val chroma = sqrt(cb * cb + cr * cr)
            val gate = Raster.smoothstep(0.25f, 0.38f, y) * (1f - Raster.smoothstep(0.13f, 0.2f, chroma)) *
                (1f - Raster.smoothstep(0.05f, 0.08f, cr))
            val m = area * gate * amount
            if (m <= 0f) continue
            ycc.y.values[i] = y + m * 0.10f * (1f - y)
            ycc.cb.values[i] = cb + m * 0.7f * max(0f, -cb)
            ycc.cr.values[i] = cr * (1f - 0.4f * m)
        }
        ycc.writeTo(image)
    }

    // --- Shape ------------------------------------------------------------------------------

    /**
     * Local warps: the sides of the lower face move toward its centre line ([slim]) and the eyes
     * are magnified in place ([enlarge]). Inverse-mapped with bilinear sampling, faded out
     * toward the crop's border so the crop blends back seamlessly.
     */
    fun reshape(image: RgbImage, c: FaceContours, slim: Float, enlarge: Float) {
        val w = image.width
        val h = image.height
        val dx = FloatArray(w * h)
        val dy = FloatArray(w * h)
        var touched = false
        if (enlarge > 0f) {
            eyeFrames(c).forEach { f ->
                val radius = f.width * 1.2f
                val a = enlarge * 0.22f
                forEachInCircle(w, h, f.center, radius) { x, y, i ->
                    val px = x - f.center.x
                    val py = y - f.center.y
                    val d = sqrt(px * px + py * py) / radius
                    val scale = 1f - (d - 1f) * (d - 1f) * a
                    dx[i] += px * scale - px
                    dy[i] += py * scale - py
                }
            }
            touched = true
        }
        if (slim > 0f) {
            val axis = c.axis
            val faceWidth = c.faceWidth
            val eyesMid = (c.leftEyeCenter + c.rightEyeCenter) * 0.5f
            var down = Pt(-axis.y, axis.x)
            val mouth = FaceContours.centroid(c.mouthPolygon())
            if (down.x * (mouth.x - eyesMid.x) + down.y * (mouth.y - eyesMid.y) < 0f) down = down * -1f
            val jaw = c.oval.filter { p ->
                val rel = p - eyesMid
                val side = rel.x * axis.x + rel.y * axis.y
                val below = rel.x * down.x + rel.y * down.y
                below > 0.05f * faceWidth && abs(side) > 0.18f * faceWidth
            }
            if (jaw.isNotEmpty()) {
                val radius = 0.2f * faceWidth
                val total = slim * 0.05f * faceWidth
                val spacing = c.oval.zipWithNext { a, b -> (b - a).length() }.average().toFloat().coerceAtLeast(1f)
                val overlap = max(1f, 2f * radius / spacing)
                val r2 = radius * radius
                jaw.forEach { p ->
                    val rel = p - eyesMid
                    val side = rel.x * axis.x + rel.y * axis.y
                    val move = axis * (if (side > 0f) -total / overlap else total / overlap)
                    val m2 = move.x * move.x + move.y * move.y
                    forEachInCircle(w, h, p, radius) { x, y, i ->
                        val qx = x - p.x
                        val qy = y - p.y
                        val d2 = qx * qx + qy * qy
                        val k = (r2 - d2) / (r2 - d2 + m2)
                        val wgt = k * k
                        dx[i] -= wgt * move.x
                        dy[i] -= wgt * move.y
                    }
                }
                val cap = total * 1.2f
                for (i in dx.indices) {
                    val len = sqrt(dx[i] * dx[i] + dy[i] * dy[i])
                    if (len > cap && len > 0f) {
                        dx[i] *= cap / len
                        dy[i] *= cap / len
                    }
                }
                touched = true
            }
        }
        if (!touched) return
        val margin = max(2f, 0.05f * min(w, h))
        val sources = image.channels.map { it.copy() }
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (dx[i] == 0f && dy[i] == 0f) continue
                val edge = min(min(x, w - 1 - x), min(y, h - 1 - y)).toFloat()
                val fade = Raster.smoothstep(0f, margin, edge)
                val sx = x + dx[i] * fade
                val sy = y + dy[i] * fade
                image.channels.forEachIndexed { ci, ch -> ch.values[i] = sources[ci].sample(sx, sy) }
            }
        }
    }

    private inline fun forEachInCircle(w: Int, h: Int, center: Pt, radius: Float, action: (x: Float, y: Float, index: Int) -> Unit) {
        val x0 = max(0, floor(center.x - radius).toInt())
        val x1 = min(w - 1, ceil(center.x + radius).toInt())
        val y0 = max(0, floor(center.y - radius).toInt())
        val y1 = min(h - 1, ceil(center.y + radius).toInt())
        val r2 = radius * radius
        for (y in y0..y1) {
            for (x in x0..x1) {
                val px = x - center.x
                val py = y - center.y
                if (px * px + py * py < r2) action(x.toFloat(), y.toFloat(), y * w + x)
            }
        }
    }

    // --- Colour space -----------------------------------------------------------------------

    /** BT.601 full-range Y'CbCr planes of an [RgbImage]. */
    class Ycc(val y: Plane, val cb: Plane, val cr: Plane) {
        fun writeTo(image: RgbImage) {
            for (i in 0 until y.size) {
                val yy = y.values[i]
                val cbv = cb.values[i]
                val crv = cr.values[i]
                image.r.values[i] = yy + 1.402f * crv
                image.g.values[i] = yy - 0.344136f * cbv - 0.714136f * crv
                image.b.values[i] = yy + 1.772f * cbv
            }
        }

        companion object {
            fun of(image: RgbImage): Ycc {
                val n = image.width * image.height
                val y = FloatArray(n)
                val cb = FloatArray(n)
                val cr = FloatArray(n)
                for (i in 0 until n) {
                    val r = image.r.values[i]
                    val g = image.g.values[i]
                    val b = image.b.values[i]
                    val yy = LUMA_R * r + LUMA_G * g + LUMA_B * b
                    y[i] = yy
                    cb[i] = (b - yy) * CB_SCALE
                    cr[i] = (r - yy) * CR_SCALE
                }
                return Ycc(Plane(image.width, image.height, y), Plane(image.width, image.height, cb), Plane(image.width, image.height, cr))
            }
        }
    }

    private const val MAXF: Float = RetouchSettings.MAX.toFloat()
    private const val LUMA_R: Float = 0.299f
    private const val LUMA_G: Float = 0.587f
    private const val LUMA_B: Float = 0.114f
    private const val CB_SCALE: Float = 0.564f
    private const val CR_SCALE: Float = 0.713f
    private const val EYE_CUTOUT: Float = 1.45f
    private const val BROW_CUTOUT: Float = 1.25f
    private const val LIP_CUTOUT: Float = 1.12f
    private const val FEATHER: Float = 0.02f
    private const val SPOT_GAIN: Float = 1.5f
}
