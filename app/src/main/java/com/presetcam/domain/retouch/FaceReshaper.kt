package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * A face's own coordinate frame: the origin between the eyes, x along the eye line, y toward
 * the mouth, both in face widths. Every reshape is written in this frame, so it works the same on
 * a tilted, turned, near or far face.
 */
class FaceFrame(val contours: FaceContours) {
    val faceWidth: Float = contours.faceWidth
    val axis: Pt = contours.axis
    val origin: Pt = (contours.leftEyeCenter + contours.rightEyeCenter) * 0.5f
    val down: Pt
    val mouth: Pt = FaceContours.centroid(contours.mouthPolygon())

    init {
        val d = Pt(-axis.y, axis.x)
        down = if (d.x * (mouth.x - origin.x) + d.y * (mouth.y - origin.y) < 0f) d * -1f else d
    }

    fun side(p: Pt): Float = ((p.x - origin.x) * axis.x + (p.y - origin.y) * axis.y) / faceWidth
    fun dn(p: Pt): Float = ((p.x - origin.x) * down.x + (p.y - origin.y) * down.y) / faceWidth

    /** The point [side] face widths along the eye line and [dn] toward the mouth. */
    fun at(side: Float, dn: Float): Pt = origin + axis * (side * faceWidth) + down * (dn * faceWidth)

    /** A movement of [side] and [dn] face widths. */
    fun vec(side: Float, dn: Float): Pt = axis * (side * faceWidth) + down * (dn * faceWidth)

    val mouthDown: Float = dn(mouth)
    val chin: Pt = contours.oval.maxBy { dn(it) }
    val chinDown: Float = dn(chin)
    val foreheadDown: Float = contours.oval.minOf { dn(it) }
    val mouthCorners: Pair<Pt, Pt>
        get() {
            val lips = contours.upperLipTop + contours.lowerLipBottom + contours.upperLipBottom + contours.lowerLipTop
            return lips.minBy { side(it) } to lips.maxBy { side(it) }
        }

    /** Nose tip, top of the bridge and the two wings: from the detector when it has them, else estimated. */
    val nose: Nose
        get() {
            val c = contours
            val lipTop = FaceContours.centroid(c.upperLipTop)
            val estTip = origin + (lipTop - origin) * NOSE_TIP_FRACTION
            val tip = if (c.noseBridge.size >= 2) c.noseBridge.maxBy { dn(it) } else estTip
            val top = if (c.noseBridge.size >= 2) c.noseBridge.minBy { dn(it) } else at(side(tip) * 0.3f, NOSE_TOP_DOWN)
            val base = if (c.noseBottom.size >= 3) c.noseBottom else emptyList()
            val wingL = base.minByOrNull { side(it) } ?: (tip + vec(-NOSE_HALF_WIDTH, NOSE_WING_DROP))
            val wingR = base.maxByOrNull { side(it) } ?: (tip + vec(NOSE_HALF_WIDTH, NOSE_WING_DROP))
            val bottom = if (base.size >= 3) base.maxBy { dn(it) } else tip + vec(0f, NOSE_BASE_DROP)
            return Nose(top, tip, bottom, wingL, wingR)
        }

    data class Nose(val top: Pt, val tip: Pt, val bottom: Pt, val wingLeft: Pt, val wingRight: Pt)

    private companion object {
        const val NOSE_TIP_FRACTION = 0.72f
        const val NOSE_TOP_DOWN = 0.04f
        const val NOSE_HALF_WIDTH = 0.12f
        const val NOSE_WING_DROP = 0.025f
        const val NOSE_BASE_DROP = 0.045f
    }
}

/**
 * Face reshaping in the way BeautyPlus, Facetune and PortraitPro do it: landmarks are moved by a
 * small, tool-specific amount, the rest of the face follows with a similarity MLS warp, and the
 * eyes, brows and lips are pinned so the person still looks like themselves. Background Lock keeps
 * everything behind the person exactly where it was.
 *
 * Movements are in face widths. At 100 every tool is clearly visible; at 50 it reads as a natural
 * photo. Bipolar tools ([headSize], [volume]) take -1..1.
 */
object FaceReshaper {
    /** What changed, for the editor's status line. */
    data class Outcome(val moved: Boolean, val locked: Boolean)

    /** Slimmer lower face: the jaw sides move toward the centre line, strongest at the jaw angle. */
    fun slim(image: RgbImage, c: FaceContours, amount: Float, people: Plane? = null): Outcome {
        val f = FaceFrame(c)
        val hs = Handles(f)
        c.oval.forEach { p ->
            val s = f.side(p)
            val d = f.dn(p)
            val taper = Raster.smoothstep(0.02f, 0.3f, d) * (1f - Raster.smoothstep(f.chinDown - 0.1f, f.chinDown + 0.02f, d) * 0.6f) *
                Raster.smoothstep(0.06f, 0.28f, abs(s))
            if (taper <= 0f) hs.anchor(p) else hs.move(p, f.vec(-sign(s) * amount * SLIM * taper, 0f))
        }
        hs.features(nose = true)
        hs.ring()
        return run(image, f, hs, subject(image, f, people, neck = true), amount)
    }

    /**
     * Double chin: the chin and jawline lift a little and the soft area under the chin is pulled
     * up into the neck, then a faint shadow under the new jawline defines it.
     */
    fun doubleChin(image: RgbImage, c: FaceContours, amount: Float, people: Plane? = null): Outcome {
        val f = FaceFrame(c)
        val hs = Handles(f)
        val lift = amount * CHIN_LIFT
        val start = f.mouthDown + 0.06f
        c.oval.forEach { p ->
            val s = f.side(p)
            val d = f.dn(p)
            if (d < start) {
                hs.anchor(p)
                return@forEach
            }
            val low = Raster.smoothstep(start, f.chinDown, d)
            val centre = 1f - Raster.smoothstep(0.12f, 0.45f, abs(s)) * 0.55f
            hs.move(p, f.vec(-sign(s) * amount * CHIN_TIGHTEN * Raster.smoothstep(0.15f, 0.35f, abs(s)), -lift * low * centre))
        }
        // Under the chin: pulled up less and less down to the neck, which stays put.
        listOf(-0.22f, -0.11f, 0f, 0.11f, 0.22f).forEach { s ->
            val centre = 1f - abs(s) * 1.4f
            hs.move(f.at(s, f.chinDown + 0.1f), f.vec(0f, -lift * 0.7f * centre))
            hs.move(f.at(s, f.chinDown + 0.2f), f.vec(0f, -lift * 0.3f * centre))
            hs.anchor(f.at(s, f.chinDown + NECK_ANCHOR))
        }
        hs.anchor(f.at(-0.42f, f.chinDown + 0.15f))
        hs.anchor(f.at(0.42f, f.chinDown + 0.15f))
        hs.features(nose = true)
        hs.ring(skipBelow = true)
        val outcome = run(image, f, hs, subject(image, f, people, neck = true), amount)
        if (outcome.moved) jawShadow(image, f, hs, amount)
        return outcome
    }

    /** The whole head a little larger or smaller ([amount] -1..1), scaled about the chin so the neck joins. */
    fun headSize(image: RgbImage, c: FaceContours, amount: Float, people: Plane? = null): Outcome {
        val f = FaceFrame(c)
        val hs = Handles(f)
        val k = 1f + amount * HEAD_SCALE
        val pivot = f.chin
        // A smaller head needs picture from beyond where its outline was; at the photo's edge
        // (a close selfie) there is none, and the warp pulled the edge row in as a band of
        // streaks. So a point near the edge moves less, fading in over [HEAD_EDGE] times its own
        // move. A larger head only pushes picture out past the edge, which needs nothing.
        fun scaled(p: Pt): Pt {
            val move = (p - pivot) * (k - 1f)
            if (k >= 1f) return p + move
            val edge = minOf(minOf(p.x, p.y), minOf(image.width - 1 - p.x, image.height - 1 - p.y))
            return p + move * Raster.smoothstep(0f, HEAD_EDGE * move.length(), edge)
        }
        val centre = f.at(0f, (f.foreheadDown + f.chinDown) * 0.5f - HEAD_UP)
        val angle = kotlin.math.atan2(f.axis.y, f.axis.x)
        val head = FaceContours.ellipse(centre, HEAD_RX * f.faceWidth, HEAD_RY * f.faceWidth, angle, HEAD_POINTS)
        head.forEach { p -> if (f.dn(p) < f.chinDown - 0.05f) hs.list += Handle(p, scaled(p)) }
        listOf(c.leftEyeCenter, c.rightEyeCenter, f.mouth, f.nose.tip).forEach { hs.list += Handle(it, scaled(it)) }
        c.oval.forEach { hs.list += Handle(it, scaled(it)) }
        listOf(-0.3f, 0f, 0.3f).forEach { s -> hs.anchor(f.at(s, f.chinDown + 0.3f)) }
        FaceContours.ellipse(centre, HEAD_RX * HEAD_RING * f.faceWidth, HEAD_RY * HEAD_RING * f.faceWidth, angle, HEAD_POINTS)
            .forEach { hs.anchor(it) }
        // Without a people mask the head's outline is unknown, so the background bends a little
        // instead of being mirrored in the wrong place.
        return run(image, f, hs, people, abs(amount))
    }

    /** Fuller cheeks and temples ([amount] > 0) or a more sculpted face (< 0), with matching soft light. */
    fun volume(image: RgbImage, c: FaceContours, amount: Float, people: Plane? = null): Outcome {
        val f = FaceFrame(c)
        val hs = Handles(f)
        c.oval.forEach { p ->
            val s = f.side(p)
            val d = f.dn(p)
            val cheek = Raster.smoothstep(-0.08f, 0.1f, d) * (1f - Raster.smoothstep(f.mouthDown, f.mouthDown + 0.15f, d))
            val temple = Raster.smoothstep(-0.4f, -0.2f, d) * (1f - Raster.smoothstep(-0.12f, 0.02f, d))
            val out = (cheek * VOLUME_CHEEK + temple * VOLUME_TEMPLE) * Raster.smoothstep(0.2f, 0.35f, abs(s))
            if (out <= 1e-4f) hs.anchor(p) else hs.move(p, f.vec(sign(s) * amount * out, 0f))
        }
        hs.anchor(f.chin)
        hs.features(nose = true)
        hs.ring()
        val outcome = run(image, f, hs, subject(image, f, people, neck = false), abs(amount))
        cheekLight(image, f, amount)
        return outcome.copy(moved = true)
    }

    /** A slimmer, slightly shorter nose: the wings and bridge narrow and the tip lifts a touch. */
    fun nose(image: RgbImage, c: FaceContours, amount: Float): Outcome {
        val f = FaceFrame(c)
        val n = f.nose
        val hs = Handles(f)
        hs.move(n.wingLeft, f.vec(amount * NOSE_WING, -amount * NOSE_LIFT * 0.5f))
        hs.move(n.wingRight, f.vec(-amount * NOSE_WING, -amount * NOSE_LIFT * 0.5f))
        hs.move(n.tip, f.vec(0f, -amount * NOSE_LIFT))
        hs.move(n.bottom, f.vec(0f, -amount * NOSE_LIFT * 0.8f))
        val mid = n.top + (n.tip - n.top) * 0.55f
        hs.move(mid + f.vec(-NOSE_BRIDGE_HALF, 0f), f.vec(amount * NOSE_BRIDGE, 0f))
        hs.move(mid + f.vec(NOSE_BRIDGE_HALF, 0f), f.vec(-amount * NOSE_BRIDGE, 0f))
        hs.anchor(n.top)
        // Pin the cheeks beside the nose and the lip below so only the nose changes.
        listOf(-0.27f, 0.27f).forEach { s ->
            hs.anchor(n.tip + f.vec(s, 0f))
            hs.anchor(n.tip + f.vec(s * 0.8f, -0.12f))
        }
        hs.anchor(n.bottom + f.vec(0f, 0.07f))
        hs.features(nose = false)
        c.oval.forEach { hs.anchor(it) }
        return run(image, f, hs, null, amount)
    }

    /** Firmer skin: sagging jowls and cheeks lift a little and the folds beside the mouth soften. */
    fun firm(image: RgbImage, c: FaceContours, amount: Float, skin: Plane, people: Plane? = null): Outcome {
        val f = FaceFrame(c)
        val hs = Handles(f)
        c.oval.forEach { p ->
            val s = f.side(p)
            val d = f.dn(p)
            val jowl = Raster.smoothstep(f.mouthDown - 0.12f, f.mouthDown + 0.02f, d) *
                (1f - Raster.smoothstep(f.chinDown - 0.14f, f.chinDown - 0.04f, d)) * Raster.smoothstep(0.18f, 0.32f, abs(s))
            if (jowl <= 1e-4f) hs.anchor(p) else hs.move(p, f.vec(-sign(s) * amount * FIRM_IN * jowl, -amount * FIRM_UP * jowl))
        }
        listOf(-0.25f, 0.25f).forEach { s -> hs.move(f.at(s, f.mouthDown - 0.17f), f.vec(0f, -amount * FIRM_CHEEK)) }
        hs.anchor(f.chin)
        hs.features(nose = true)
        hs.ring()
        val outcome = run(image, f, hs, subject(image, f, people, neck = true), amount)
        softenFolds(image, f, skin, amount)
        return outcome.copy(moved = true)
    }

    // --- Shared ----------------------------------------------------------------------------

    /** Collects handles, with the feature pins every tool shares. */
    private class Handles(val f: FaceFrame) {
        val list = mutableListOf<Handle>()

        fun anchor(p: Pt) {
            list += Handle.anchor(p)
        }

        fun move(p: Pt, by: Pt) {
            list += Handle(p, p + by)
        }

        /** Eyes, brows and lips stay exactly where they are, which is what keeps identity. */
        fun features(nose: Boolean) {
            val c = f.contours
            listOf(c.leftEye, c.rightEye).forEach { eye ->
                anchor(FaceContours.centroid(eye))
                anchor(eye.minBy { f.side(it) })
                anchor(eye.maxBy { f.side(it) })
                anchor(eye.minBy { f.dn(it) })
                anchor(eye.maxBy { f.dn(it) })
            }
            listOf(c.leftBrowTop + c.leftBrowBottom, c.rightBrowTop + c.rightBrowBottom).filter { it.isNotEmpty() }.forEach { brow ->
                anchor(FaceContours.centroid(brow))
                anchor(brow.minBy { f.side(it) })
                anchor(brow.maxBy { f.side(it) })
            }
            val (left, right) = f.mouthCorners
            anchor(left)
            anchor(right)
            anchor(FaceContours.centroid(c.upperLipTop))
            anchor(FaceContours.centroid(c.lowerLipBottom))
            if (nose) {
                val n = f.nose
                anchor(n.tip)
                anchor(n.wingLeft)
                anchor(n.wingRight)
                anchor(n.top)
            }
        }

        /** A ring of pins outside the face keeps the warp local. */
        fun ring(skipBelow: Boolean = false) {
            FaceContours.scaled(f.contours.ovalPolygon(), RING).forEach { p ->
                if (skipBelow && f.dn(p) > f.mouthDown) return@forEach
                anchor(p)
            }
        }
    }

    private fun run(image: RgbImage, f: FaceFrame, hs: Handles, subject: Plane?, strength: Float): Outcome {
        if (strength <= 0f || hs.list.none { (it.to - it.from).length() > MlsWarp.MIN_MOVE }) return Outcome(false, subject != null)
        val margin = max(2f, FADE * min(image.width, image.height))
        val field = MlsWarp.field(image.width, image.height, hs.list, MlsWarp.stepFor(f.faceWidth), margin)
        BackgroundLock.warp(image, field, subject)
        return Outcome(!field.isIdentity, subject != null)
    }

    /**
     * What moves: the face outline (and the neck below it), slightly feathered. With a people mask
     * it is the person's own pixels near that outline, so the true jawline moves but clothing,
     * collars and anything they hold beside the face stay as still as the wall behind them: a
     * people mask alone takes in the whole body, and the warp dragged a suit fitting beside the
     * jaw into a streak.
     */
    fun subject(image: RgbImage, f: FaceFrame, people: Plane?, neck: Boolean): Plane {
        val m = Plane(image.width, image.height)
        Raster.fillPolygon(m, f.contours.ovalPolygon(), 1f)
        if (neck) {
            val top = f.chinDown - 0.25f
            val bottom = f.chinDown + 1.2f
            Raster.fillPolygon(m, listOf(f.at(-NECK_HALF, top), f.at(NECK_HALF, top), f.at(NECK_HALF * 1.1f, bottom), f.at(-NECK_HALF * 1.1f, bottom)), 1f)
        }
        if (people != null && people.width == image.width && people.height == image.height) {
            // Grown a little past the landmark outline, which can sit inside the real jaw edge.
            val grown = Raster.softBlur(m, max(1, (f.faceWidth * SUBJECT_GROW).roundToInt()))
            for (i in 0 until m.size) m.values[i] = people.values[i] * Raster.smoothstep(0.02f, 0.3f, grown.values[i])
            return m
        }
        return Raster.softBlur(m, max(1, (f.faceWidth * SUBJECT_FEATHER).roundToInt()))
    }

    /** A soft shadow just under the (moved) jawline, on skin only. */
    private fun jawShadow(image: RgbImage, f: FaceFrame, hs: Handles, amount: Float) {
        val moved = f.contours.oval.map { p -> hs.list.firstOrNull { it.from == p }?.to ?: p }
        val inside = Plane(image.width, image.height).also { Raster.fillPolygon(it, FaceContours.ordered(moved), 1f) }
        val spread = Raster.softBlur(inside, max(1, (f.faceWidth * JAW_BAND).roundToInt()))
        val ycc = RetouchEngine.Ycc.of(image)
        val mask = Plane(image.width, image.height)
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val i = y * image.width + x
                val band = (spread.values[i] - inside.values[i]).coerceAtLeast(0f) * 2f
                if (band <= 0f) continue
                val p = Pt(x.toFloat(), y.toFloat())
                val low = Raster.smoothstep(f.mouthDown + 0.1f, f.chinDown - 0.05f, f.dn(p))
                val skinLike = RetouchEngine.skinLikelihood(image.r.values[i], image.g.values[i], image.b.values[i])
                val m = band.coerceAtMost(1f) * low * skinLike * amount
                if (m <= 0f) continue
                ycc.y.values[i] *= 1f - JAW_SHADE * m
                mask.values[i] = 1f
            }
        }
        ycc.writeTo(image, mask)
    }

    /** Fuller: lifts the hollow under each cheekbone. Sculpted: shades it a touch. */
    private fun cheekLight(image: RgbImage, f: FaceFrame, amount: Float) {
        if (amount == 0f) return
        val area = Plane(image.width, image.height)
        val angle = kotlin.math.atan2(f.axis.y, f.axis.x)
        listOf(-HOLLOW_SIDE, HOLLOW_SIDE).forEach { s ->
            Raster.fillPolygon(area, FaceContours.ellipse(f.at(s, f.mouthDown - 0.12f), HOLLOW_RX * f.faceWidth, HOLLOW_RY * f.faceWidth, angle), 1f)
        }
        val soft = Raster.softBlur(area, max(1, (f.faceWidth * 0.07f).roundToInt()))
        val ycc = RetouchEngine.Ycc.of(image)
        for (i in 0 until soft.size) {
            val m = soft.values[i]
            if (m <= 0f) continue
            val skinLike = RetouchEngine.skinLikelihood(image.r.values[i], image.g.values[i], image.b.values[i])
            val y = ycc.y.values[i]
            ycc.y.values[i] = if (amount > 0f) y + amount * HOLLOW_LIFT * m * skinLike * (1f - y) else y * (1f + amount * HOLLOW_SHADE * m * skinLike)
        }
        ycc.writeTo(image, soft)
    }

    /** Lifts only what is darker than the skin around it along the nose-to-mouth folds. */
    private fun softenFolds(image: RgbImage, f: FaceFrame, skin: Plane, amount: Float) {
        val n = f.nose
        val (left, right) = f.mouthCorners
        val folds = listOf(n.wingLeft + f.vec(-0.03f, 0.01f) to left + f.vec(-0.035f, 0.02f), n.wingRight + f.vec(0.03f, 0.01f) to right + f.vec(0.035f, 0.02f))
        val band = Plane(image.width, image.height)
        val width = FOLD_WIDTH * f.faceWidth
        folds.forEach { (a, b) ->
            val x0 = max(0, (min(a.x, b.x) - width * 2).toInt())
            val x1 = min(image.width - 1, (max(a.x, b.x) + width * 2).toInt())
            val y0 = max(0, (min(a.y, b.y) - width * 2).toInt())
            val y1 = min(image.height - 1, (max(a.y, b.y) + width * 2).toInt())
            for (y in y0..y1) for (x in x0..x1) {
                val d = distanceToSegment(Pt(x.toFloat(), y.toFloat()), a, b)
                val v = 1f - Raster.smoothstep(width * 0.4f, width, d)
                val i = y * image.width + x
                if (v > band.values[i]) band.values[i] = v
            }
        }
        if (band.values.none { it > 0f }) return
        val ycc = RetouchEngine.Ycc.of(image)
        val around = Raster.softBlur(ycc.y, max(1, (f.faceWidth * FOLD_AROUND).roundToInt()))
        for (i in 0 until band.size) {
            val m = band.values[i] * skin.values[i]
            if (m <= 0f) continue
            val deficit = around.values[i] - ycc.y.values[i]
            if (deficit > 0f) ycc.y.values[i] += deficit * FOLD_LIFT * amount * m
        }
        ycc.writeTo(image, band)
    }

    private fun distanceToSegment(p: Pt, a: Pt, b: Pt): Float {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        val t = if (len2 < 1e-6f) 0f else (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
        val q = a + ab * t
        return sqrt((p.x - q.x) * (p.x - q.x) + (p.y - q.y) * (p.y - q.y))
    }

    private const val SLIM = 0.05f
    private const val CHIN_LIFT = 0.04f
    private const val CHIN_TIGHTEN = 0.012f
    private const val NECK_ANCHOR = 0.42f
    internal const val HEAD_SCALE = 0.09f
    /**
     * The head's outline in face widths, wide and tall enough to take in the hair: a smaller one
     * (0.62 x 0.82) cut through the hair, and the band between it and the still ring stretched the
     * hair into streaks (Dec 25 review, seen on the self-test face Dec 28).
     */
    private const val HEAD_UP = 0.18f
    private const val HEAD_RX = 0.75f
    private const val HEAD_RY = 1.0f
    private const val HEAD_RING = 1.45f
    private const val HEAD_EDGE = 6f
    private const val HEAD_POINTS = 24
    private const val VOLUME_CHEEK = 0.032f
    private const val VOLUME_TEMPLE = 0.016f
    private const val NOSE_WING = 0.024f
    private const val NOSE_LIFT = 0.012f
    private const val NOSE_BRIDGE = 0.009f
    private const val NOSE_BRIDGE_HALF = 0.055f
    private const val FIRM_UP = 0.022f
    private const val FIRM_IN = 0.01f
    private const val FIRM_CHEEK = 0.01f
    private const val RING = 1.3f
    private const val FADE = 0.05f
    private const val NECK_HALF = 0.26f
    private const val SUBJECT_FEATHER = 0.006f
    private const val SUBJECT_GROW = 0.025f
    private const val JAW_BAND = 0.025f
    private const val JAW_SHADE = 0.07f
    private const val HOLLOW_SIDE = 0.27f
    private const val HOLLOW_RX = 0.12f
    private const val HOLLOW_RY = 0.09f
    private const val HOLLOW_LIFT = 0.06f
    private const val HOLLOW_SHADE = 0.045f
    private const val FOLD_WIDTH = 0.035f
    private const val FOLD_AROUND = 0.05f
    private const val FOLD_LIFT = 0.7f
}
