package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.edit.ColorMath
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Natural everyday makeup in one slider: tinted lips, a soft blush, fuller brows and a fine lash
 * line. Colour is laid on in OKLab like a translucent product: lightness is scaled, never
 * replaced, so lip lines, pores and brow hairs keep their own texture and light. At 45 it reads
 * as "fresh", at 100 as clearly made up, never as a mask.
 */
object Makeup {
    /**
     * A lip and blush shade. The lip colour is the OKLab a/b a lipstick of that shade shows on a
     * mid lip, and [lipDepth] how much it darkens the lip; the blush is an a/b shift on skin.
     */
    enum class Shade(val label: String, val lipA: Float, val lipB: Float, val lipDepth: Float, val blushA: Float, val blushB: Float) {
        ROSE("Rose", 0.135f, 0.030f, 0.90f, 0.058f, -0.002f),
        CORAL("Coral", 0.125f, 0.075f, 0.93f, 0.052f, 0.014f),
        BERRY("Berry", 0.150f, 0.000f, 0.80f, 0.060f, -0.010f),
        NUDE("Nude", 0.065f, 0.040f, 0.95f, 0.036f, 0.004f),
    }

    fun apply(image: RgbImage, c: FaceContours, skin: Plane, amount: Float, shade: Shade = Shade.ROSE): Boolean {
        if (amount <= 0f) return false
        val a = amount.coerceIn(0f, 1f)
        val f = FaceFrame(c)
        lips(image, c, f, a, shade)
        blush(image, f, skin, a, shade)
        brows(image, c, f, a)
        lashLine(image, c, f, a)
        return true
    }

    /**
     * Lip colour: a/b move toward the shade by the slider and lightness is scaled by the shade's
     * depth, so every lip gets the same visible tint (the old pull in Cb/Cr toward a target near
     * natural lip colour barely moved real lips). Teeth and gloss highlights are found relative to
     * this mouth's own lips, not by a fixed brightness, so a bright, well-lit lip is still tinted.
     *
     * Three things keep it a lipstick on every face (review T2):
     * - The shade's chroma follows the lip's own depth. A translucent product over a deeper lip
     *   shows deeper and less vivid; a fixed chroma turned deep lips neon (Rose at 100 on a lip at
     *   OKLab L 0.44 had a green channel of 24 of 255) and pushed Berry out of the sRGB gamut.
     * - The edge comes from the image, not a blur of the outline: near the outline each pixel is
     *   tinted by how lip-coloured it is (between the skin just outside and this lip's core), so
     *   no colour lands on skin when the outline is a little wide, the lip's real edge is still
     *   reached when it is a little narrow, and the edge is as soft as the lip's own.
     * - A colour outside sRGB loses chroma at its own lightness and hue, never a channel clip.
     */
    fun lips(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float, shade: Shade) {
        val polygon = c.lipsPolygon()
        val lipBox = Box.around(polygon)
        val lipWidth = lipBox.width
        if (lipWidth < 6f) return
        val band = max(2, (lipWidth * LIP_BAND).roundToInt())
        val margin = 2 * band + SKIN_GAP + 4
        val x0 = max(0, floor(lipBox.left).toInt() - margin)
        val y0 = max(0, floor(lipBox.top).toInt() - margin)
        val x1 = min(image.width - 1, ceil(lipBox.right).toInt() + margin)
        val y1 = min(image.height - 1, ceil(lipBox.bottom).toInt() + margin)
        if (x1 <= x0 || y1 <= y0) return
        val w = x1 - x0 + 1
        val h = y1 - y0 + 1
        val shift = Pt(-x0.toFloat(), -y0.toFloat())
        val lips = Plane(w, h).also { Raster.fillPolygon(it, polygon.map { p -> p + shift }, 1f) }
        val mouth = Plane(w, h).also { Raster.fillPolygon(it, c.mouthPolygon().map { p -> p + shift }, 1f) }
        val core = Raster.minFilter(lips, band)
        // Skin is sampled a little beyond the band, clear of a soft lip edge's tail.
        val reach = Raster.maxFilter(lips, band + SKIN_GAP)
        val ring = Raster.maxFilter(lips, 2 * band + SKIN_GAP + 2)
        val mouthWide = Raster.maxFilter(mouth, band)
        val n = w * h
        val lab = FloatArray(3 * n)
        val tmp = FloatArray(3)
        for (j in 0 until h) for (i in 0 until w) {
            val k = j * w + i
            if (ring.values[k] <= 0f) continue
            val o = (y0 + j) * image.width + x0 + i
            ColorMath.linearToOklab(ColorMath.toLinear(image.r.values[o]), ColorMath.toLinear(image.g.values[o]), ColorMath.toLinear(image.b.values[o]), tmp)
            lab[3 * k] = tmp[0]; lab[3 * k + 1] = tmp[1]; lab[3 * k + 2] = tmp[2]
        }
        // This mouth's lip colour (well inside the outline, away from teeth) and the skin around it.
        val lipL = ArrayList<Float>(); val lipA = ArrayList<Float>(); val lipB = ArrayList<Float>()
        val skinL = ArrayList<Float>(); val skinA = ArrayList<Float>(); val skinB = ArrayList<Float>()
        for (k in 0 until n) {
            if (core.values[k] > 0f && mouthWide.values[k] <= 0f) { lipL += lab[3 * k]; lipA += lab[3 * k + 1]; lipB += lab[3 * k + 2] }
            else if (ring.values[k] > 0f && reach.values[k] <= 0f) { skinL += lab[3 * k]; skinA += lab[3 * k + 1]; skinB += lab[3 * k + 2] }
        }
        // The lip colour itself from deeper inside where the lip is thick enough: a soft lip edge
        // blends with skin for a few pixels past where the outline puts it, and those pixels in
        // the reference dilute the lip colour, so the share reaches 1 early and the edge reads
        // harder than the photo's.
        val inner = Raster.minFilter(lips, 2 * band)
        val dl = ArrayList<Float>(); val da = ArrayList<Float>(); val db = ArrayList<Float>()
        for (k in 0 until n) if (inner.values[k] > 0f && mouthWide.values[k] <= 0f) { dl += lab[3 * k]; da += lab[3 * k + 1]; db += lab[3 * k + 2] }
        if (dl.size >= MIN_RING_PIXELS) { lipL.clear(); lipA.clear(); lipB.clear(); lipL += dl; lipA += da; lipB += db }
        if (lipL.isEmpty()) for (k in 0 until n) if (lips.values[k] > 0f && mouth.values[k] <= 0f) { lipL += lab[3 * k]; lipA += lab[3 * k + 1]; lipB += lab[3 * k + 2] }
        if (lipL.isEmpty()) return
        val mL = median(lipL); val mA = median(lipA); val mB = median(lipB)
        // Lip against skin: a/b and, only as far as the lip's colour alone is too close to the
        // skin's (a nude lip), lightness at up to half weight. The shadow under the lower lip is
        // darker skin, not lip: counting lightness on a red lip made that shadow read as lip and
        // pushed the colour 3 px onto the chin. Too little difference of either kind and the
        // outline alone draws the edge.
        val guided = skinL.size >= MIN_RING_PIXELS
        val skL = if (guided) median(skinL) else mL
        // Colour as a and b over lightness, scaled to the skin's lightness: OKLab is a cube root
        // of light, so shade scales L, a and b alike and leaves a/L and b/L as they are. The
        // shadow under the lower lip and the shading round a cheek then read as the skin they
        // are, not as lip; on a and b themselves that shadow read as part lip and carried the
        // colour 2 px onto the chin.
        fun ratio(v: Float, l: Float) = v / max(l, LIP_MIN_L) * skL
        val lipCa = median(ArrayList(lipA.indices.map { ratio(lipA[it], lipL[it]) })); val lipCb = median(ArrayList(lipB.indices.map { ratio(lipB[it], lipL[it]) }))
        val skA = if (guided) median(ArrayList(skinA.indices.map { ratio(skinA[it], skinL[it]) })) else lipCa
        val skB = if (guided) median(ArrayList(skinB.indices.map { ratio(skinB[it], skinL[it]) })) else lipCb
        val chroma = kotlin.math.sqrt((lipCa - skA) * (lipCa - skA) + (lipCb - skB) * (lipCb - skB))
        val lWeight = LIP_L_WEIGHT * (1f - chroma / LIP_CHROMA_ENOUGH).coerceIn(0f, 1f)
        val dL = if (guided) (mL - skL) * lWeight else 0f
        val dA = if (guided) lipCa - skA else 0f
        val dB = if (guided) lipCb - skB else 0f
        val dd = dL * dL + dA * dA + dB * dB
        val useImage = guided && dd >= LIP_MIN_CONTRAST * LIP_MIN_CONTRAST
        // The lip band between the outer and inner outlines, drawn with smooth (supersampled)
        // edges: a pixel the outline crosses takes the share of it inside, nothing outside it.
        val cover = smoothFill(w, h, polygon.map { p -> p + shift }, c.mouthPolygon().map { p -> p + shift })
        val inside = cover
        // Past the outer outline the image may carry the lip's own soft edge on, as far as a soft
        // real edge reaches (about 5 px on a 160 px mouth); never past the inner outline into the
        // mouth, where blurred tooth edges and gums read as lip-coloured.
        val mouthCover = smoothFill(w, h, c.mouthPolygon().map { p -> p + shift }, emptyList())
        val outer = smoothFill(w, h, polygon.map { p -> p + shift } , emptyList()).also { o ->
            for (k in 0 until n) o.values[k] = max(o.values[k], mouthCover.values[k]) }
        // Each pixel's share of the way from the skin's colour to the lip's, on the same axes.
        val sL = skL; val sA = skA; val sB = skB
        val share = if (!useImage) null else FloatArray(n).also { t ->
            for (k in 0 until n) if (ring.values[k] > 0f) {
                val pl = (lab[3 * k] - sL) * lWeight; val pa = ratio(lab[3 * k + 1], lab[3 * k]) - sA; val pb = ratio(lab[3 * k + 2], lab[3 * k]) - sB
                t[k] = (pl * dL + pa * dA + pb * dB) / dd
            }
        }
        // How soft this photo's lip edge is, measured: the share's slope where it crosses the
        // middle, as a 10-90% width. The colour may follow the edge past the outline by half that
        // width plus the outline's own error, so a soft edge is not cut short and a hard one
        // gets no room to spill.
        val edgeWidth = share?.let { lipEdgeWidth(it, ring, w, h) }?.coerceIn(1f, lipWidth * LIP_EDGE_MAX) ?: 0f
        val pastReach = max(2, ceil(0.5f * edgeWidth + LIP_OUTLINE_ERROR).toInt())
        val past = if (share != null) Raster.softBlur(Raster.maxFilter(outer, pastReach), 1) else null
        // How deep into the lip band: near the outlines the image may still hold a pixel back (an
        // outline drawn too wide over skin, a dark open mouth); deep inside the whole lip takes it.
        val deep = Raster.softBlur(cover, band)
        // The shade on this lip: chroma follows the lip's depth, as a translucent colour does.
        val depthScale = (mL / LIP_REF_L).coerceIn(LIP_MIN_SCALE, 1f)
        val targetA = shade.lipA * depthScale
        val targetB = shade.lipB * depthScale
        val k0 = min(1f, amount * LIP_STRENGTH)
        val window = FloatArray(9)
        // Below the skin's own noise reads as skin, so grain and pores around the mouth take no
        // colour. The floor is measured per photo from the noise alone: the robust spread
        // (1.4826 x the median absolute deviation) of the share's fine detail (each pixel less its
        // 3x3 median) on the skin sample, scaled to what is left after the 3x3 median (0.42 of
        // it), three of them. Taken from the share's level instead (a percentile, or the median
        // plus a spread), the floor also counts the tail of a soft lip edge and any shading on
        // the skin sample, and cuts that tail off: on a soft test lip it rose to 0.1 and the
        // colour stopped 2 px short of the photo's own edge.
        val floor = if (share == null) 0f else {
            val v = ArrayList<Float>()
            for (j in 0 until h) for (i in 0 until w) { val k = j * w + i; if (ring.values[k] > 0f && reach.values[k] <= 0f) v += share[k] - median3(share, ring, w, h, i, j, window) }
            if (v.isEmpty()) 0f else {
                val med = median(v)
                val mad = median(ArrayList(v.map { kotlin.math.abs(it - med) }))
                (3f * MEDIAN3_NOISE * 1.4826f * mad).coerceIn(0f, LIP_FLOOR_MAX)
            }
        }
        // Each lip's own level: one mouth's lips differ (a redder upper lip, a lower lip lit
        // paler), so a share against one median for both reached 1.4 on the upper lip and,
        // clipped at 1, put full colour 2 px before the photo's own lip did and drew a hard line
        // along the top. Each pixel's share is taken against the median share of its own lip
        // (upper or lower of the line midway between the inner outlines), softened so the two
        // meet smoothly at the corners, and never under LIP_LEVEL_MIN so a pale lip is not
        // stretched to full. A local maximum instead let the gloss highlight, and across the
        // mouth the redder upper lip, set the level and took a quarter of the colour off the
        // lower lip.
        val level = if (share == null) null else {
            fun yAt(line: List<Pt>, x: Float): Float {
                val sl = line.sortedBy { it.x }
                if (x <= sl.first().x) return sl.first().y
                for (q in 0 until sl.size - 1) if (x <= sl[q + 1].x) { val f = (x - sl[q].x) / max(1e-3f, sl[q + 1].x - sl[q].x); return sl[q].y + f * (sl[q + 1].y - sl[q].y) }
                return sl.last().y
            }
            val isUpper = BooleanArray(n)
            for (i in 0 until w) {
                val x = (i + x0).toFloat()
                val mid = 0.5f * (yAt(c.upperLipBottom, x) + yAt(c.lowerLipTop, x)) - y0
                for (j in 0 until h) isUpper[j * w + i] = j < mid
            }
            val up = ArrayList<Float>(); val lo = ArrayList<Float>()
            for (j in 0 until h) for (i in 0 until w) { val k = j * w + i; if (core.values[k] > 0f && mouthWide.values[k] <= 0f) (if (isUpper[k]) up else lo) += median3(share, ring, w, h, i, j, window) }
            val all = ArrayList(up + lo)
            val both = if (all.isEmpty()) 1f else median(all)
            val lu = max(LIP_LEVEL_MIN, if (up.size >= MIN_RING_PIXELS) median(up) else both)
            val ll = max(LIP_LEVEL_MIN, if (lo.size >= MIN_RING_PIXELS) median(lo) else both)
            Raster.softBlur(Plane(w, h).also { l -> for (k in 0 until n) l.values[k] = if (isUpper[k]) lu else ll }, band)
        }
        for (j in 0 until h) for (i in 0 until w) {
            val k = j * w + i
            val m0 = inside.values[k]
            if (m0 <= 0f && (past == null || past.values[k] <= 0f || ring.values[k] <= 0f)) continue
            val m = if (past == null || share == null) m0 else {
                // Lip-likeness as the 3x3 median, so sensor noise does not speckle the edge: a median
                // leaves a straight edge's own profile, hard or soft, exactly where it is (a 3x3
                // mean widened a hard edge by a pixel each side).
                val t = median3(share, ring, w, h, i, j, window)
                // A pixel on a soft lip edge is a blend of skin and lip, so this share is its own
                // matte; taken linearly it gives the colour the photo's own edge width and centre
                // (a smoothstep here halved a 4 px edge, and the outline then cut what was left).
                // Faded in from zero to twice the skin's noise floor rather than shifted by it, so
                // the edge's slope above that is the photo's own; a pixel of grain at the floor
                // keeps under a tenth of the share it reads.
                val like = (t / level!!.values[k]).coerceIn(0f, 1f) * Raster.smoothstep(0f, 2f * floor + 1e-4f, t)
                val keep = Raster.smoothstep(DEEP_LOW, DEEP_HIGH, deep.values[k])
                // Where the image may decide: the lip band itself, and past the outer outline as far
                // as a soft edge reaches, never into the mouth.
                val zone = max(m0, Raster.smoothstep(0f, 1f, past.values[k]) * (1f - mouthCover.values[k]))
                max(keep * m0, like * zone)
            }
            if (m <= 0f) continue
            val l = lab[3 * k]
            val aa = lab[3 * k + 1]
            val bb = lab[3 * k + 2]
            val chroma = sqrt(aa * aa + bb * bb)
            // Teeth: brighter than the lips and nearly neutral. Gloss: much brighter than the lips.
            val teeth = Raster.smoothstep(mL + 0.03f, mL + 0.10f, l) * (1f - Raster.smoothstep(0.025f, 0.055f, chroma))
            val gloss = GLOSS_KEEP * Raster.smoothstep(mL + 0.08f, mL + 0.20f, l)
            // An open mouth: much darker than the lips and inside the outline.
            val dark = 1f - Raster.smoothstep(mL - DARK_BELOW, mL - DARK_BELOW + 0.1f, l)
            val wgt = m * k0 * (1f - max(max(teeth, gloss), dark))
            if (wgt <= 0f) continue
            val outL = l * (1f - wgt * (1f - shade.lipDepth))
            // The shade moves this lip's colour by one offset (from the lip's own median), so a
            // pixel that is part lip and part skin changes by its lip share of what the lip
            // changes, as a lipstick covering only the lip part of it would, and the lip keeps its
            // own colour variation under the tint. Pulling each pixel to the shade instead moved
            // paler, skin-like pixels on the edge further, which hardened the edge.
            inGamut(outL, aa + wgt * (targetA - mA), bb + wgt * (targetB - mB), tmp)
            val o = (y0 + j) * image.width + x0 + i
            image.r.values[o] = ColorMath.toSrgb(tmp[0]).coerceIn(0f, 1f)
            image.g.values[o] = ColorMath.toSrgb(tmp[1]).coerceIn(0f, 1f)
            image.b.values[o] = ColorMath.toSrgb(tmp[2]).coerceIn(0f, 1f)
        }
    }

    /** The median of [share] over the 3x3 window at ([i], [j]) inside [ring]. */
    private fun median3(share: FloatArray, ring: Plane, w: Int, h: Int, i: Int, j: Int, window: FloatArray): Float {
        var cnt = 0
        for (dy in -1..1) for (dx in -1..1) {
            val yy = j + dy; val xx = i + dx
            if (yy < 0 || yy >= h || xx < 0 || xx >= w) continue
            val q = yy * w + xx
            if (ring.values[q] <= 0f) continue
            window[cnt++] = share[q]
        }
        if (cnt == 0) return 0f
        java.util.Arrays.sort(window, 0, cnt)
        return window[cnt / 2]
    }

    /**
     * 10-90% width of the lip edge in pixels: 0.8 over the median slope of [share] where it is
     * between 0.25 and 0.75 (on a straight soft edge the share is the lip's own matte).
     */
    private fun lipEdgeWidth(share: FloatArray, ring: Plane, w: Int, h: Int): Float? {
        val slopes = ArrayList<Float>()
        for (j in 1 until h - 1) for (i in 1 until w - 1) {
            val k = j * w + i
            val t = share[k]
            if (t < 0.25f || t > 0.75f || ring.values[k] <= 0f) continue
            if (ring.values[k - 1] <= 0f || ring.values[k + 1] <= 0f || ring.values[k - w] <= 0f || ring.values[k + w] <= 0f) continue
            val gx = 0.5f * (share[k + 1] - share[k - 1])
            val gy = 0.5f * (share[k + w] - share[k - w])
            slopes += sqrt(gx * gx + gy * gy)
        }
        if (slopes.size < MIN_RING_PIXELS) return null
        val g = median(slopes)
        return if (g <= 1e-4f) null else 0.8f / g
    }

    /** The lips polygon minus the mouth, area-covered per pixel (4x4 samples), on a [w] x [h] crop. */
    private fun smoothFill(w: Int, h: Int, lips: List<Pt>, mouth: List<Pt>): Plane {
        val f = SUPERSAMPLE.toFloat()
        val big = Plane(w * SUPERSAMPLE, h * SUPERSAMPLE)
        Raster.fillPolygon(big, lips.map { Pt(it.x * f, it.y * f) }, 1f)
        if (mouth.size >= 3) Raster.fillPolygon(big, mouth.map { Pt(it.x * f, it.y * f) }, 0f)
        return Raster.downsample(big, SUPERSAMPLE)
    }

    /**
     * Linear RGB for an OKLab colour, with chroma reduced at the same lightness and hue until it
     * fits sRGB: a channel clip would shift the hue (a deep rose turning brown or magenta).
     */
    internal fun inGamut(l: Float, a: Float, b: Float, out: FloatArray) {
        ColorMath.oklabToLinear(l, a, b, out)
        if (fits(out)) return
        var lo = 0f
        var hi = 1f
        repeat(GAMUT_STEPS) {
            val mid = 0.5f * (lo + hi)
            ColorMath.oklabToLinear(l, a * mid, b * mid, out)
            if (fits(out)) lo = mid else hi = mid
        }
        ColorMath.oklabToLinear(l, a * lo, b * lo, out)
    }

    private fun fits(c: FloatArray): Boolean = c[0] in -GAMUT_EPS..1f + GAMUT_EPS && c[1] in -GAMUT_EPS..1f + GAMUT_EPS && c[2] in -GAMUT_EPS..1f + GAMUT_EPS

    private fun median(v: ArrayList<Float>): Float { v.sort(); return v[v.size / 2] }

    /**
     * A soft flush on the apples of the cheeks, only on skin, never on the eyes. Each cheek is
     * placed from its own side of the face: below that eye, a fifth of the way from the eye to
     * the face's edge at that height, and sized by that side's width. On a turned head the far
     * cheek is narrower in the picture, and a blush placed symmetrically about the eyes ran off
     * it toward the ear and hair (review T2).
     */
    fun blush(image: RgbImage, f: FaceFrame, skin: Plane, amount: Float, shade: Shade) {
        val soft = Plane(image.width, image.height)
        val angle = kotlin.math.atan2(f.axis.y, f.axis.x)
        val down = f.mouthDown * BLUSH_DOWN
        val faceHeight = (f.chinDown - f.foreheadDown).coerceAtLeast(0.5f) * f.faceWidth
        val ry = BLUSH_RY_OF_HEIGHT * faceHeight
        val middle = f.side(f.mouth)
        val oval = f.contours.oval
        listOf(-1f, 1f).forEach { s ->
            val eye = if (s < 0f) f.contours.leftEyeCenter else f.contours.rightEyeCenter
            // The face's edge on this side, at the blush's height.
            val near = oval.filter { (f.side(it) - middle) * s > 0f }.sortedBy { kotlin.math.abs(f.dn(it) - down) }.take(2)
            val edge = if (near.isEmpty()) middle + s * DEFAULT_HALF else near.map { f.side(it) }.average().toFloat()
            val half = kotlin.math.abs(edge - middle)
            val eyeSide = f.side(eye)
            // Kept on the cheek even where the detector puts the far eye near the face's edge.
            val fromMiddle = ((eyeSide + BLUSH_TOWARD_EDGE * (edge - eyeSide) - middle) * s).coerceIn(BLUSH_MIN_OF_HALF * half, BLUSH_MAX_OF_HALF * half)
            val centreSide = middle + s * fromMiddle
            val rx = BLUSH_RX_OF_HALF * half * f.faceWidth
            if (rx < 1f) return@forEach
            // Each cheek is feathered for its own size, so a narrow far cheek keeps its flush.
            val area = Plane(image.width, image.height)
            Raster.fillPolygon(area, FaceContours.ellipse(f.at(centreSide, down), rx, ry, angle + s * BLUSH_TILT), 1f)
            val feather = min(faceHeight * BLUSH_FEATHER_OF_HEIGHT, rx * BLUSH_FEATHER_OF_RX)
            val blurred = Raster.softBlur(area, max(1, feather.roundToInt()))
            for (i in 0 until soft.size) soft.values[i] = max(soft.values[i], blurred.values[i])
        }
        val tmp = FloatArray(3)
        // A flush is visible early and then builds slowly, as a brushed-on blush does.
        val strength = BLUSH_STRENGTH * amount.toDouble().pow(BLUSH_CURVE).toFloat()
        for (i in 0 until soft.size) {
            val m = soft.values[i] * skin.values[i]
            if (m <= 0f) continue
            val w = m * strength
            ColorMath.linearToOklab(ColorMath.toLinear(image.r.values[i]), ColorMath.toLinear(image.g.values[i]), ColorMath.toLinear(image.b.values[i]), tmp)
            ColorMath.oklabToLinear(tmp[0] * (1f - w * BLUSH_DEEPEN), tmp[1] + w * shade.blushA, tmp[2] + w * shade.blushB, tmp)
            image.r.values[i] = ColorMath.toSrgb(tmp[0]).coerceIn(0f, 1f)
            image.g.values[i] = ColorMath.toSrgb(tmp[1]).coerceIn(0f, 1f)
            image.b.values[i] = ColorMath.toSrgb(tmp[2]).coerceIn(0f, 1f)
        }
    }

    /** Fuller brows: the hairs that are there get a little denser; bare skin in the brow barely changes. */
    fun brows(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float) {
        val polygons = listOf(c.leftBrowPolygon(), c.rightBrowPolygon()).filter { it.size >= 3 }
        if (polygons.isEmpty()) return
        val area = Plane(image.width, image.height)
        polygons.forEach { Raster.fillPolygon(area, FaceContours.scaled(it, 1.1f), 1f) }
        val soft = Raster.softBlur(area, max(1, (f.faceWidth * 0.012f).roundToInt()))
        val ycc = RetouchEngine.Ycc.of(image)
        val around = Raster.softBlur(ycc.y, max(2, (f.faceWidth * 0.05f).roundToInt()))
        for (i in 0 until soft.size) {
            val m = soft.values[i]
            if (m <= 0f) continue
            val y = ycc.y.values[i]
            val hair = max(0f, around.values[i] - y)
            // Only where brow hairs are: bare skin inside the outline never turns grey.
            val present = Raster.smoothstep(BROW_HAIR_LOW, BROW_HAIR_HIGH, hair)
            ycc.y.values[i] = y - m * amount * present * (BROW_DENSITY * hair + BROW_FILL * y)
        }
        ycc.writeTo(image, soft)
    }

    /** A fine, soft lash line along each upper lid, densest at the outer corner. */
    fun lashLine(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float) {
        val band = Plane(image.width, image.height)
        listOf(c.leftEye, c.rightEye).filter { it.size >= 4 }.forEach { eye ->
            val centre = FaceContours.centroid(eye)
            val upper = eye.filter { f.dn(it) <= f.dn(centre) }.sortedBy { f.side(it) }
            if (upper.size < 2) return@forEach
            val eyeWidth = (f.side(upper.last()) - f.side(upper.first())) * f.faceWidth
            val thick = max(1f, eyeWidth * LASH_THICK)
            val outerIsLeft = f.side(centre) < 0f
            for (k in 0 until upper.size - 1) {
                val a = upper[k]
                val b = upper[k + 1]
                val t = (k + 0.5f) / (upper.size - 1)
                val outer = if (outerIsLeft) 1f - t else t
                val w = thick * (0.6f + 0.6f * outer)
                val lift = f.vec(0f, -w * 0.5f / f.faceWidth)
                Raster.fillPolygon(band, listOf(a, b, b + lift + lift, a + lift + lift), 0.6f + 0.4f * outer)
            }
        }
        val soft = Raster.softBlur(band, 1)
        val ycc = RetouchEngine.Ycc.of(image)
        for (i in 0 until soft.size) {
            val m = soft.values[i]
            if (m <= 0f) continue
            ycc.y.values[i] *= 1f - m * amount * LASH_DARKEN
            ycc.cb.values[i] *= 1f - m * amount * 0.5f
            ycc.cr.values[i] *= 1f - m * amount * 0.5f
        }
        ycc.writeTo(image, soft)
    }

    /** Slider to lip opacity: 45 lays the shade at 0.59, 77 and above at full. */
    const val LIP_STRENGTH = 1.3f
    /** Width of the band around the lip outline where the image draws the edge, of the lip width. */
    private const val LIP_BAND = 0.04f
    private const val LIP_L_WEIGHT = 0.5f
    private const val LIP_MIN_CONTRAST = 0.012f

    /** Lip-to-skin a/b difference at which lightness stops counting toward the lip matte. */
    private const val LIP_CHROMA_ENOUGH = 0.04f

    /** The lip level a share is taken against is never under this (a pale patch stays pale). */
    private const val LIP_LEVEL_MIN = 0.6f

    /** Lightness below which a/L and b/L are not trusted (near black, noise dominates). */
    private const val LIP_MIN_L = 0.15f
    /** What is left of white noise after a 3x3 median: about 0.42 of its spread. */
    private const val MEDIAN3_NOISE = 0.42f

    /** The skin noise floor on the lip matte is never taken above this share. */
    private const val LIP_FLOOR_MAX = 0.25f
    private const val DARK_BELOW = 0.25f
    /** Depth into the lip band (a blur of it) past which the image no longer holds a pixel back. */
    private const val DEEP_LOW = 0.9f
    private const val DEEP_HIGH = 0.995f
    private const val SUPERSAMPLE = 4
    /** How far past the outline, as a share of the lip width, a soft real lip edge may carry the colour. */
    /** Skin is sampled this many pixels beyond the band, clear of a soft edge's tail. */
    private const val SKIN_GAP = 3
    /** Largest lip edge width believed, of the lip width (a 160 px mouth: 16 px). */
    private const val LIP_EDGE_MAX = 0.1f
    /** How far, in pixels, a landmark outline may sit from the lip's real edge. */
    private const val LIP_OUTLINE_ERROR = 2f
    private const val MIN_RING_PIXELS = 20
    /** The lip lightness a shade's a/b is written for (a mid lip); deeper lips get less chroma. */
    private const val LIP_REF_L = 0.58f
    private const val LIP_MIN_SCALE = 0.72f
    private const val GAMUT_STEPS = 12
    private const val GAMUT_EPS = 1e-4f
    private const val GLOSS_KEEP = 0.7f
    private const val BLUSH_DOWN = 0.62f
    /** From the eye toward the face's edge: 0.2 puts a front-facing blush where it always was. */
    private const val BLUSH_TOWARD_EDGE = 0.2f
    /** Blush width of that side's half-width (0.11 face widths on a front-facing face). */
    private const val BLUSH_RX_OF_HALF = 0.229f
    /** Height and feather of the face's height, which a turned head does not shorten. */
    private const val BLUSH_RY_OF_HEIGHT = 0.0574f
    private const val BLUSH_FEATHER_OF_HEIGHT = 0.0535f
    private const val BLUSH_FEATHER_OF_RX = 0.64f
    private const val DEFAULT_HALF = 0.48f
    private const val BLUSH_MIN_OF_HALF = 0.3f
    private const val BLUSH_MAX_OF_HALF = 0.7f
    private const val BLUSH_TILT = -0.35f
    private const val BLUSH_DEEPEN = 0.03f
    private const val BLUSH_STRENGTH = 1.15f
    private const val BLUSH_CURVE = 0.75
    private const val BROW_DENSITY = 0.45f
    private const val BROW_FILL = 0.05f
    private const val BROW_HAIR_LOW = 0.01f
    private const val BROW_HAIR_HIGH = 0.06f
    private const val LASH_THICK = 0.07f
    private const val LASH_DARKEN = 0.28f
}
