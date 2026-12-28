package com.presetcam.domain.retouch

import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.PortraitTools
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import org.junit.Test

class TmpGateTest {
    private fun load(f: String): RgbImage {
        val b = ImageIO.read(File(f))
        val img = RgbImage.blank(b.width, b.height)
        for (y in 0 until b.height) for (x in 0 until b.width) {
            val c = b.getRGB(x, y); val i = y * b.width + x
            img.r.values[i] = (c shr 16 and 255) / 255f; img.g.values[i] = (c shr 8 and 255) / 255f; img.b.values[i] = (c and 255) / 255f
        }
        return img
    }
    private fun save(list: List<RgbImage>, f: String) {
        val w = list[0].width; val h = list[0].height
        val out = BufferedImage(w * list.size + 8 * (list.size - 1), h, BufferedImage.TYPE_INT_RGB)
        list.forEachIndexed { k, im -> for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            fun q(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            out.setRGB(k * (w + 8) + x, y, (q(im.r.values[i]) shl 16) or (q(im.g.values[i]) shl 8) or q(im.b.values[i]))
        } }
        ImageIO.write(out, "png", File(f))
    }
    fun contours(): FaceContours {
        fun line(from: Pt, to: Pt, n: Int): List<Pt> = (0 until n).map { i -> from + (to - from) * (i / (n - 1f)) }
        return FaceContours(
            oval = FaceContours.ellipse(Pt(300f, 390f), 225f, 300f, 0f, 36),
            leftEye = FaceContours.ellipse(Pt(178f, 250f), 42f, 16f, -0.05f, 16),
            rightEye = FaceContours.ellipse(Pt(362f, 243f), 45f, 17f, 0.05f, 16),
            leftBrowTop = line(Pt(125f, 175f), Pt(240f, 150f), 5),
            leftBrowBottom = line(Pt(125f, 190f), Pt(240f, 168f), 5),
            rightBrowTop = line(Pt(290f, 135f), Pt(440f, 165f), 5),
            rightBrowBottom = line(Pt(290f, 152f), Pt(440f, 185f), 5),
            upperLipTop = line(Pt(170f, 425f), Pt(310f, 420f), 11),
            upperLipBottom = line(Pt(175f, 445f), Pt(305f, 440f), 9),
            lowerLipTop = line(Pt(175f, 448f), Pt(305f, 443f), 9),
            lowerLipBottom = line(Pt(175f, 475f), Pt(305f, 470f), 9),
        )
    }
    @Test fun gate() {
        val tag = System.getenv("TAG") ?: "new"
        val src = load("/home/claude/gate-in/face19_small.png")
        val face = FaceLandmarks(Box(75f, 90f, 525f, 690f), contours())
        val outs = listOf(35, 100).map { a -> val im = load("/home/claude/gate-in/face19_small.png"); PortraitTools.apply(im, face, EditStep(EditTool.CONTOUR, a)); im }
        save(listOf(src) + outs, "/home/claude/kc/tmpgate/contour-$tag.png")
        // wall left of the cheek, inside the outline: x 76..100, y 250..520 where the photo is wall
        for ((k, o) in outs.withIndex()) {
            var worst = 0f; var sum = 0f; var n = 0; var moved = 0
            for (y in 0 until src.height) for (x in 0 until src.width) {
                val i = y * src.width + x
                val wall = src.r.values[i] > 0.85f && src.g.values[i] > 0.85f && src.b.values[i] > 0.85f && abs(src.r.values[i] - src.b.values[i]) < 0.04f
                if (!wall) continue
                val d = abs(o.g.values[i] - src.g.values[i]) * 255f
                worst = maxOf(worst, d); sum += d; n++; if (d > 3f) moved++
            }
            var face2 = 0f; var fn = 0
            for (y in 330 until 400) for (x in 120 until 160) { face2 += (src.g[x, y] - o.g[x, y]) * 255f; fn++ }
            println("TAG $tag amount ${listOf(35,100)[k]}: wall px $n worst ${"%.2f".format(worst)} mean ${"%.3f".format(sum / n)} moved>3 ${moved} ; left cheek darkened ${"%.2f".format(face2 / fn)} levels")
        }
    }
}
