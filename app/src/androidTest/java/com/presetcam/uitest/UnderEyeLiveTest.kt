package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.domain.FaceTools
import com.presetcam.domain.GradeParams
import com.presetcam.domain.retouch.Pt
import com.presetcam.processing.EglCore
import com.presetcam.processing.FilterProgram
import com.presetcam.processing.LiveFace
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The live Under-eye tool, run through the real viewfinder shader on a test face (R 1.23.25).
 * On his S25 at 100 it drew a dark ring along the lashes, cut a straight line beside the nose and
 * left a flat orange band. Here, on a face with brown circles, lashes and pore texture:
 * the circles come up most of the way to the cheek, the lashes keep their darkness, no dark
 * band thicker than the lashes is left at the lid, no new edge appears, pores stay, and nothing
 * outside the circles moves. The before and after go to the gallery.
 */
@RunWith(AndroidJUnit4::class)
class UnderEyeLiveTest {
    private val w = 600
    private val h = 800
    private val eyeY = 300
    private val eyes = listOf(200, 400)
    private val faceD = 200f

    private val skin = floatArrayOf(0.80f, 0.60f, 0.48f)
    private val circle = floatArrayOf(0.47f, 0.31f, 0.25f)

    private fun luma(c: Int): Float = (0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c)) / 255f

    private fun face(): Bitmap {
        val rnd = Random(3)
        val px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var c = skin.copyOf()
            for (ex in eyes) {
                val si = (x - ex) / faceD
                val al = (y - eyeY) / faceD
                // A brown circle from just under the lid to a fifth of the eye distance down.
                val lid = 0.08f * sqrt(max(0f, 1f - (si / 0.25f) * (si / 0.25f)))
                val inCircle = al > lid + 0.01f && al < 0.22f && abs(si) < 0.24f
                if (inCircle) {
                    val k = smooth(0.24f, 0.16f, abs(si)) * smooth(0.22f, 0.17f, al)
                    c = FloatArray(3) { i -> c[i] + (circle[i] - c[i]) * k }
                }
                // The eye: dark iris in the middle, white either side, a thin dark lash line along the lower lid.
                val ey = (si / 0.24f) * (si / 0.24f) + (al / 0.075f) * (al / 0.075f)
                if (ey < 1f) c = if (abs(si) < 0.07f) floatArrayOf(0.10f, 0.08f, 0.07f) else floatArrayOf(0.85f, 0.83f, 0.80f)
                if (abs(si) < 0.24f && abs(al - lid) < 0.012f && al > 0f) c = floatArrayOf(0.12f, 0.10f, 0.10f)
            }
            // A mouth, so the face has its "down".
            val mx = (x - 300) / 70f
            val my = (y - 540) / 22f
            if (mx * mx + my * my < 1f) c = floatArrayOf(0.65f, 0.30f, 0.30f)
            val pore = (rnd.nextFloat() - 0.5f) * 0.04f
            px[y * w + x] = Color.rgb(
                ((c[0] + pore).coerceIn(0f, 1f) * 255).toInt(),
                ((c[1] + pore).coerceIn(0f, 1f) * 255).toInt(),
                ((c[2] + pore).coerceIn(0f, 1f) * 255).toInt(),
            )
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun smooth(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun render(source: Bitmap, underEye: Float): Bitmap {
        val egl = EglCore(recordable = false)
        val surface = egl.createPbufferSurface(1, 1)
        egl.makeCurrent(surface)
        val program = FilterProgram(external = false)
        val input = program.createTexture()
        val output = program.createTexture()
        val fb = IntArray(1)
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, input)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, source, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, output)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glGenFramebuffers(1, fb, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fb[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, output, 0)
            val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
            val aspect = w.toFloat() / h
            // Bitmap (x, y) is output (x / w, y / h) here: row 0 is texture row 0 and is read back first.
            fun pt(x: Int, y: Int) = Pt(x.toFloat() / w * aspect, y.toFloat() / h)
            val face = LiveFace(1f, aspect, pt(eyes[0], eyeY), pt(eyes[1], eyeY), pt(300, 540))
            val grade = GradeParams.IDENTITY.copy(face = FaceTools(underEye = underEye))
            program.draw(input, identity, grade, 1f, w, h, face = face)
            val pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
            pixels.rewind()
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glDeleteFramebuffers(1, fb, 0)
            program.deleteTexture(input)
            program.deleteTexture(output)
            program.release()
            egl.releaseSurface(surface)
            egl.release()
        }
    }

    private fun meanLuma(b: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        var s = 0f
        var n = 0
        for (y in y0 until y1) for (x in x0 until x1) { s += luma(b.getPixel(x, y)); n++ }
        return s / n
    }

    private fun stdLuma(b: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        val m = meanLuma(b, x0, y0, x1, y1)
        var s = 0f
        var n = 0
        for (y in y0 until y1) for (x in x0 until x1) { val d = luma(b.getPixel(x, y)) - m; s += d * d; n++ }
        return sqrt(s / n)
    }

    @Test
    fun liftsTheCirclesWithoutARingOrAnEdge() {
        val src = face()
        val before = render(src, 0f)
        val after = render(src, 1f)
        Gallery.save("under-eye", "before", before)
        Gallery.save("under-eye", "after-100", after)
        val problems = mutableListOf<String>()
        for (ex in eyes) {
            // The circle: 0.13 to 0.18 eye distances down, the middle third of the eye's width.
            val cy0 = eyeY + (0.13f * faceD).toInt()
            val cy1 = eyeY + (0.18f * faceD).toInt()
            val cx0 = ex - 15
            val cx1 = ex + 15
            val b = meanLuma(before, cx0, cy0, cx1, cy1)
            val a = meanLuma(after, cx0, cy0, cx1, cy1)
            val cheek = meanLuma(before, ex - 15, eyeY + 120, ex + 15, eyeY + 135)
            val share = (a - b) / max(0.01f, cheek * 0.97f - b)
            Gallery.note("under-eye", "- eye at $ex: circle $b -> $a, cheek $cheek, ${"%.0f".format(share * 100)}% of the gap closed")
            if (share < 0.6f) problems += "eye at $ex: only ${"%.0f".format(share * 100)}% of the circle lifted"
            val pb = stdLuma(before, cx0, cy0, cx1, cy1)
            val pa = stdLuma(after, cx0, cy0, cx1, cy1)
            if (pa < 0.75f * pb) problems += "eye at $ex: pore texture fell from $pb to $pa"
            // The lashes keep their darkness (not washed grey), and the dark band at the lid is no
            // thicker than the lashes themselves: a thicker one is the eyeliner ring he saw.
            val lidY = eyeY + (0.08f * faceD).toInt()
            val lashB = meanLuma(before, ex - 10, lidY - 1, ex + 10, lidY + 2)
            val lashA = meanLuma(after, ex - 10, lidY - 1, ex + 10, lidY + 2)
            if (lashA - lashB > 0.04f) problems += "eye at $ex: the lash line was washed out ($lashB -> $lashA)"
            var band = 0
            for (y in lidY - 3 until lidY + 40) if (meanLuma(after, ex - 10, y, ex + 10, y + 1) < cheek - 0.15f) band++
            Gallery.note("under-eye", "- eye at $ex: lash $lashB -> $lashA, dark band at the lid $band px")
            if (band > 6) problems += "eye at $ex: a dark ring $band px thick under the eye"
        }
        // No new edge: away from the lashes and the eye, the result is never steeper than the photo was.
        val g0 = Array(h) { y -> FloatArray(w) { x -> luma(before.getPixel(x, y)) } }
        val g1 = Array(h) { y -> FloatArray(w) { x -> luma(after.getPixel(x, y)) } }
        fun step(g: Array<FloatArray>, x: Int, y: Int) = max(abs(g[y][x] - g[y][x - 1]), abs(g[y][x] - g[y - 1][x]))
        val nearEdge = Array(h) { BooleanArray(w) }
        for (y in 1 until h) for (x in 1 until w) if (step(g0, x, y) > 0.08f) {
            for (dy in -3..3) for (dx in -3..3) {
                val yy = y + dy
                val xx = x + dx
                if (yy in 0 until h && xx in 0 until w) nearEdge[yy][xx] = true
            }
        }
        var worstNewEdge = 0f
        for (y in 1 until h) for (x in 1 until w) if (!nearEdge[y][x]) {
            worstNewEdge = max(worstNewEdge, step(g1, x, y) - step(g0, x, y))
        }
        Gallery.note("under-eye", "- steepest new edge: $worstNewEdge")
        if (worstNewEdge > 0.045f) problems += "a hard edge in the change ($worstNewEdge a pixel)"
        // Nothing moves outside the circles: forehead, cheeks, beside the nose at eye height, the eye itself.
        val still = listOf(
            "forehead" to intArrayOf(250, 150, 350, 200),
            "lower cheek" to intArrayOf(170, 430, 230, 470),
            "beside the nose at eye height" to intArrayOf(285, 290, 315, 305),
            "iris" to intArrayOf(195, 292, 205, 305),
        )
        for ((name, r) in still) {
            val d = abs(meanLuma(after, r[0], r[1], r[2], r[3]) - meanLuma(before, r[0], r[1], r[2], r[3]))
            if (d > 0.012f) problems += "$name changed by $d"
        }
        Gallery.note("under-eye", if (problems.isEmpty()) "- ok" else problems.joinToString("\n") { "- FAIL: $it" })
        assertTrue(problems.joinToString("; "), problems.isEmpty())
    }
}
