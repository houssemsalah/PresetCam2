package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.random.Random

/** A synthetic portrait shared by the portrait-extras tests: skin oval, eyes, nostrils, lips, striped background. */
object PortraitFixture {
    const val SIZE = 400
    val SKIN = floatArrayOf(0.70f, 0.52f, 0.44f)

    fun contours(): FaceContours {
        fun line(from: Pt, to: Pt, n: Int): List<Pt> = (0 until n).map { i -> from + (to - from) * (i / (n - 1f)) }
        return FaceContours(
            oval = FaceContours.ellipse(Pt(200f, 210f), 130f, 170f, 0f, 36),
            leftEye = FaceContours.ellipse(Pt(150f, 170f), 25f, 10f, 0f, 16),
            rightEye = FaceContours.ellipse(Pt(250f, 170f), 25f, 10f, 0f, 16),
            leftBrowTop = line(Pt(120f, 135f), Pt(180f, 135f), 5),
            leftBrowBottom = line(Pt(120f, 145f), Pt(180f, 145f), 5),
            rightBrowTop = line(Pt(220f, 135f), Pt(280f, 135f), 5),
            rightBrowBottom = line(Pt(220f, 145f), Pt(280f, 145f), 5),
            upperLipTop = line(Pt(160f, 290f), Pt(240f, 290f), 11),
            upperLipBottom = line(Pt(165f, 300f), Pt(235f, 300f), 9),
            lowerLipTop = line(Pt(165f, 315f), Pt(235f, 315f), 9),
            lowerLipBottom = line(Pt(160f, 325f), Pt(240f, 325f), 9),
        )
    }

    val LIPS = Box(162f, 292f, 238f, 323f)

    /** Pixels inside the oval polygon, unfeathered. */
    fun ovalMask(): Plane = Plane(SIZE, SIZE).also { Raster.fillPolygon(it, contours().ovalPolygon(), 1f) }

    fun isStripe(x: Int): Boolean = (x / 6) % 2 == 0

    fun portrait(
        withNostrils: Boolean = true,
        lipColour: FloatArray = floatArrayOf(0.66f, 0.38f, 0.38f),
        skin: FloatArray = SKIN,
        c: FaceContours = contours(),
        /** Colour between the lips (an open mouth); null keeps skin there. */
        mouthColour: FloatArray? = null,
        /** Skin-coloured pixels outside the face oval (an ear), or null. */
        ear: ((Int, Int) -> Boolean)? = null,
    ): RgbImage {
        val oval = Plane(SIZE, SIZE).also { Raster.fillPolygon(it, c.ovalPolygon(), 1f) }
        val mouth = Plane(SIZE, SIZE).also { if (mouthColour != null) Raster.fillPolygon(it, c.mouthPolygon(), 1f) }
        val eyes = Plane(SIZE, SIZE).also {
            Raster.fillPolygon(it, c.leftEyePolygon(), 1f)
            Raster.fillPolygon(it, c.rightEyePolygon(), 1f)
        }
        val lips = Plane(SIZE, SIZE).also {
            Raster.fillPolygon(it, c.upperLipTop + c.upperLipBottom.reversed(), 1f)
            Raster.fillPolygon(it, c.lowerLipTop + c.lowerLipBottom.reversed(), 1f)
        }
        val image = RgbImage.blank(SIZE, SIZE)
        val random = Random(11)
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val i = y * SIZE + x
            val n = (random.nextFloat() - 0.5f) * 0.04f
            val nostril = withNostrils && (sq(x - 178) + sq(y - 262) < 25 || sq(x - 222) + sq(y - 262) < 25)
            val rgb = when {
                eyes.values[i] > 0f -> floatArrayOf(0.08f, 0.07f, 0.07f)
                nostril -> floatArrayOf(0.30f, 0.18f, 0.16f)
                lips.values[i] > 0f -> lipColour
                mouth.values[i] > 0f && mouthColour != null -> mouthColour
                oval.values[i] > 0f -> skin
                ear != null && ear(x, y) -> skin
                isStripe(x) -> floatArrayOf(0.15f, 0.2f, 0.25f)
                else -> floatArrayOf(0.85f, 0.85f, 0.8f)
            }
            image.r.values[i] = rgb[0] + n
            image.g.values[i] = rgb[1] + n
            image.b.values[i] = rgb[2] + n
        }
        return image
    }

    private fun sq(v: Int) = v * v

    fun eyeCentroid(image: RgbImage): Pt {
        var sx = 0f
        var sy = 0f
        var n = 0
        for (y in 140 until 200) for (x in 110 until 190) if (image.g[x, y] < 0.12f) { sx += x; sy += y; n++ }
        return Pt(sx / n, sy / n)
    }

    /** Centroid of dark nostril pixels on one side of the centre line. */
    fun nostril(image: RgbImage, left: Boolean): Pt {
        var sx = 0f
        var sy = 0f
        var n = 0
        val xs = if (left) 160 until 200 else 200 until 240
        for (y in 245 until 280) for (x in xs) if (image.g[x, y] < 0.3f && image.r[x, y] > 0.2f) { sx += x; sy += y; n++ }
        return Pt(sx / n, sy / n)
    }

    /** Leftmost skin pixel on a row, a sub-pixel estimate from the red channel's step. */
    fun leftEdge(image: RgbImage, y: Int): Float {
        for (x in 1 until SIZE / 2) {
            if (isSkin(image, x, y)) return x.toFloat()
        }
        return Float.NaN
    }

    fun rightEdge(image: RgbImage, y: Int): Float {
        for (x in SIZE - 2 downTo SIZE / 2) if (isSkin(image, x, y)) return x.toFloat()
        return Float.NaN
    }

    /** Lowest skin row in a column. */
    fun bottomEdge(image: RgbImage, x: Int): Float {
        for (y in SIZE - 2 downTo SIZE / 2) if (isSkin(image, x, y)) return y.toFloat()
        return Float.NaN
    }

    fun isSkin(image: RgbImage, x: Int, y: Int): Boolean {
        val r = image.r[x, y]
        val g = image.g[x, y]
        val b = image.b[x, y]
        return r in 0.6f..0.8f && g in 0.42f..0.62f && b in 0.34f..0.54f && r - b > 0.15f
    }
}
