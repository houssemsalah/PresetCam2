package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Acne on a real photographed face (the self-test portrait, enlarged so the face is about 370 px
 * wide, like a face in a phone photo) with red spots of real acne sizes planted on clean skin.
 * Regression for "Acne misses the real spots" (Dec 19) and the 1.23.24 run, where it found none.
 */
class AcneRealFaceTest {
    private val scale = 4

    private fun face(): Triple<RgbImage, Float, Int> {
        val src = ImageIO.read(File(ASSET))
        val w = src.width * scale
        val h = src.height * scale
        val big = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        big.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            drawImage(src, 0, 0, w, h, null)
            dispose()
        }
        val image = RgbImage.blank(w, h)
        for (i in 0 until w * h) {
            val c = big.getRGB(i % w, i / w)
            image.r.values[i] = (c shr 16 and 0xFF) / 255f
            image.g.values[i] = (c shr 8 and 0xFF) / 255f
            image.b.values[i] = (c and 0xFF) / 255f
        }
        return Triple(image, FACE_SHARE * w, w)
    }

    /** A red, slightly dark spot of radius [r] at ([cx], [cy]), like an inflamed pimple. */
    private fun plant(image: RgbImage, cx: Float, cy: Float, r: Float) {
        val w = image.width
        for (y in (cy - 3 * r).toInt()..(cy + 3 * r).toInt()) for (x in (cx - 3 * r).toInt()..(cx + 3 * r).toInt()) {
            val g = exp(-((x - cx) * (x - cx) + (y - cy) * (y - cy)) / (r * r)) * 0.8f
            val i = y * w + x
            image.r.values[i] = (image.r.values[i] + 0.03f * g).coerceAtMost(1f)
            image.g.values[i] -= 0.14f * g
            image.b.values[i] -= 0.10f * g
        }
    }

    private fun skinOf(image: RgbImage, faceWidth: Float): Plane {
        val w = image.width
        val h = image.height
        val face = FaceLandmarks(Box(0.36f * w, 0.13f * h, 0.54f * w, 0.36f * h), null)
        return RetouchEngine.skinMask(image, face, null, faceWidth)
    }

    private fun spots(w: Int) = SPOTS.map { (fx, fy) -> w * fx to w * fy }

    @Test
    fun findsSmallAndLargeSpotsAndLittleElse() {
        for (share in listOf(0.01f, 0.02f)) {
            val (image, faceWidth, w) = face()
            val r = faceWidth * share
            spots(w).forEach { (x, y) -> plant(image, x, y, r) }
            val found = SkinHealer.detect(image, skinOf(image, faceWidth), faceWidth, sensitivity = 0.7f)
            val hits = spots(w).count { (x, y) -> found.any { hypot(it.x - x, it.y - y) < 2 * r + it.radius } }
            val extra = found.count { f -> spots(w).none { (x, y) -> hypot(f.x - x, f.y - y) < 2 * r + f.radius } }
            val missed = spots(w).indices.filter { k -> val (x, y) = spots(w)[k]; found.none { hypot(it.x - x, it.y - y) < 2 * r + it.radius } }
            // All of them at pimple size. A large one (2% of the face) pressed against the nostril
            // rim, which is red too, reads as running into it and is left to the healing brush.
            val allowed = if (share < 0.015f) emptyList() else listOf(1)
            assertTrue("spots ${share * 100}% of the face wide: found $hits of ${SPOTS.size}, missed $missed", (missed - allowed).isEmpty())
            // Without face contours the mask includes the lips and the hair line, where one false
            // spot is allowed; on the phone the outline keeps them out.
            assertTrue("spots ${share * 100}%: $extra marks on clean skin", extra <= 1)
        }
    }

    @Test
    fun healsWhatItFinds() {
        val (image, faceWidth, w) = face()
        val clean = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
        val r = faceWidth * 0.012f
        spots(w).forEach { (x, y) -> plant(image, x, y, r) }
        val before = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
        val skin = skinOf(image, faceWidth)
        val healed = SkinHealer.removeSpots(image, skin, faceWidth, amount = 1f)
        assertTrue("healed $healed spots, planted ${SPOTS.size}", healed == SPOTS.size)
        val removed = spots(w).map { (x, y) -> 1f - away(image, clean, x, y, r) / away(before, clean, x, y, r) }
        if (System.getenv("ACNE_DUMP") != null) {
            val tile = (8 * r).toInt()
            val out = BufferedImage(tile * 3, tile * SPOTS.size, BufferedImage.TYPE_INT_RGB)
            spots(w).forEachIndexed { k, (cx, cy) ->
                listOf(clean, before, image).forEachIndexed { col, img ->
                    for (y in 0 until tile) for (x in 0 until tile) {
                        val i = (cy.toInt() - tile / 2 + y) * w + cx.toInt() - tile / 2 + x
                        out.setRGB(col * tile + x, k * tile + y, ((img.r.values[i].coerceIn(0f, 1f) * 255).toInt() shl 16) or ((img.g.values[i].coerceIn(0f, 1f) * 255).toInt() shl 8) or (img.b.values[i].coerceIn(0f, 1f) * 255).toInt())
                    }
                }
            }
            ImageIO.write(out, "png", File("/tmp/heal_tiles.png"))
            println("ACNE found " + SkinHealer.detect(before, skin, faceWidth, 1f).map { "%.0f,%.0f r%.1f".format(it.x, it.y, it.radius) } + " spots " + spots(w).map { "%.0f,%.0f".format(it.first, it.second) } + " r=$r")
        }
        // Every spot mostly gone, beside the nose and the smile line too.
        assertTrue("share of each spot removed: $removed", removed.all { it >= 0.5f } && removed.count { it >= 0.7f } >= 4)
        // And nothing around it damaged: no darker disc on a highlight, the nostril and the fold
        // kept. Mean change from the photo without spots over 8 spot radii, at most 2 levels of 255.
        val damage = spots(w).map { (x, y) -> meanChange(image, clean, x, y, 4 * r) }
        assertTrue("mean change around each spot: $damage", damage.all { it <= 2f / 255f })
    }

    /**
     * How far the spot's middle is, on average, from the same place in the photo without spots.
     * Means, not pixel by pixel: healing brings in pore texture from nearby skin, which is right
     * even though its pixels differ from the original ones.
     */
    private fun away(image: RgbImage, clean: RgbImage, cx: Float, cy: Float, r: Float): Float {
        val w = image.width
        val d = FloatArray(3)
        var n = 0
        for (y in (cy - r).toInt()..(cy + r).toInt()) for (x in (cx - r).toInt()..(cx + r).toInt()) {
            if (hypot(x - cx, y - cy) > 0.8f * r) continue
            val i = y * w + x
            d[0] += image.r.values[i] - clean.r.values[i]
            d[1] += image.g.values[i] - clean.g.values[i]
            d[2] += image.b.values[i] - clean.b.values[i]
            n++
        }
        return d.sumOf { kotlin.math.abs(it / n).toDouble() }.toFloat()
    }

    private fun meanChange(image: RgbImage, clean: RgbImage, cx: Float, cy: Float, half: Float): Float {
        val w = image.width
        var sum = 0f
        var n = 0
        for (y in (cy - half).toInt()..(cy + half).toInt()) for (x in (cx - half).toInt()..(cx + half).toInt()) {
            val i = y * w + x
            sum += (kotlin.math.abs(image.r.values[i] - clean.r.values[i]) + kotlin.math.abs(image.g.values[i] - clean.g.values[i]) + kotlin.math.abs(image.b.values[i] - clean.b.values[i])) / 3f
            n++
        }
        return sum / n
    }

    private companion object {
        const val ASSET = "src/main/assets/selftest/astronaut.png"
        const val FACE_SHARE = 0.18f
        /** Clean skin on both cheeks, beside the mouth and on the forehead (the image is square). */
        val SPOTS = listOf(0.381f to 0.250f, 0.393f to 0.272f, 0.497f to 0.250f, 0.486f to 0.274f, 0.427f to 0.168f, 0.460f to 0.172f)
    }
}
