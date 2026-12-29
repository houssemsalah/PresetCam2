package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.domain.GradeParams
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.FaceAxes
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RgbImage
import com.presetcam.domain.retouch.SkinField
import com.presetcam.domain.retouch.SkinPigment
import com.presetcam.domain.selftest.FaceStage
import com.presetcam.domain.selftest.Picture
import com.presetcam.processing.EglCore
import com.presetcam.processing.FilterProgram
import com.presetcam.processing.LiveFace
import com.presetcam.processing.LiveSkin
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/**
 * The live Tone slider, run through the real viewfinder shader, against the saved photo's Tone
 * (RetouchEngine) on the self-test face with planted sun spots and red patches (R 1.24.0, T4).
 * Until 1.24.0 the viewfinder took out 0-3% of either while the saved photo took out 34-77%, so
 * what he saw was not what Tone saved. Each flaw is measured paired, as the beauty self-test does:
 * the tool on the flawed face against the tool on the clean face, as a share of the flaw. Checked:
 * the share the viewfinder takes out is close to the saved photo's, the colours on the skin
 * agree, the lips keep their colour, and no grain is added. Before and after go to the gallery.
 *
 * Since the supervisor's changes on T4 the viewfinder reads Tone's skin field (SkinField),
 * measured as the viewfinder measures it: on the frame read back at the detector's size, with the
 * face's outline. A paler face is checked too: the old per-pixel skin test left the band above its brows
 * out, so the preview there was 0.27 L darker than the saved photo. The old per-pixel path
 * stays for a face with no outline yet, and is checked on its old limits.
 */
@RunWith(AndroidJUnit4::class)
class ToneLiveTest {
    private class Stage(val clean: RgbImage, val flawed: RgbImage, val brown: List<FloatArray>, val red: List<FloatArray>)

    private val contours: FaceContours = FaceStage.contours()
    private val face = FaceStage.landmarks()

    private fun picture(): Picture {
        val bitmap = Gallery.target.assets.open("selftest/astronaut.png").use { BitmapFactory.decodeStream(it) }
        val px = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(px, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return FaceStage.of(Picture("astronaut", px, bitmap.width, bitmap.height))
    }

    private fun image(p: Picture): RgbImage {
        val im = RgbImage.blank(p.w, p.h)
        for (i in 0 until p.w * p.h) {
            val c = p.px[i]
            im.r.values[i] = (c shr 16 and 0xFF) / 255f
            im.g.values[i] = (c shr 8 and 0xFF) / 255f
            im.b.values[i] = (c and 0xFF) / 255f
        }
        return im
    }

    private fun copy(im: RgbImage) = RgbImage(im.r.copy(), im.g.copy(), im.b.copy())

    /** Adds [pigment] (ln RGB per unit) in soft blobs {x, y, sigma x, sigma y, strength}. */
    private fun plant(im: RgbImage, blobs: List<FloatArray>, pigment: FloatArray) {
        for (y in 0 until im.height) for (x in 0 until im.width) {
            var t = 0f
            for (b in blobs) {
                val dx = (x - b[0]) / b[2]
                val dy = (y - b[1]) / b[3]
                t += b[4] * exp(-0.5f * (dx * dx + dy * dy))
            }
            if (t < 1e-4f) continue
            val i = y * im.width + x
            for (c in 0..2) im.channels[c].values[i] = (im.channels[c].values[i] * exp(t * pigment[c])).coerceIn(0f, 1f)
        }
    }

    /** The face, deepened (or paled, below 0) by melanin over the skin and lit by [exposure], with spots and red patches planted. */
    private fun stage(deepen: Float, exposure: Float = 1f): Stage {
        val clean = image(picture())
        if (exposure != 1f) for (c in 0..2) for (i in 0 until clean.width * clean.height) clean.channels[c].values[i] *= exposure
        if (deepen != 0f) {
            val m = RetouchEngine.skinMask(clean, face, contours, contours.faceWidth)
            for (i in 0 until clean.width * clean.height) {
                val k = m.values[i]
                if (k <= 0f) continue
                for (c in 0..2) clean.channels[c].values[i] = (clean.channels[c].values[i] * exp(k * deepen * SkinPigment.MELANIN[c])).coerceIn(0f, 1f)
            }
        }
        val fw = contours.faceWidth
        fun at(x: Float, y: Float, sx: Float, sy: Float, t: Float) = floatArrayOf(FaceStage.x(x), FaceStage.y(y), sx * fw, sy * fw, t)
        // Sun spots on both cheeks and the forehead and a small one beside the nose; red patches on
        // both cheeks and a small one by the nose.
        val brown = listOf(
            at(0.390f, 0.240f, 0.035f, 0.028f, 0.18f), at(0.488f, 0.232f, 0.035f, 0.028f, 0.18f),
            at(0.440f, 0.165f, 0.035f, 0.028f, 0.18f), at(0.470f, 0.262f, 0.015f, 0.015f, 0.25f),
        )
        val red = listOf(
            at(0.400f, 0.258f, 0.06f, 0.045f, 0.10f), at(0.478f, 0.255f, 0.06f, 0.045f, 0.10f),
            at(0.425f, 0.235f, 0.02f, 0.02f, 0.14f),
        )
        val flawed = copy(clean)
        plant(flawed, brown, SkinPigment.MELANIN)
        plant(flawed, red, SkinPigment.HAEMOGLOBIN)
        return Stage(clean, flawed, brown, red)
    }

    private fun bitmap(im: RgbImage): Bitmap {
        fun q(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        val px = IntArray(im.width * im.height) { i -> (0xFF shl 24) or (q(im.r.values[i]) shl 16) or (q(im.g.values[i]) shl 8) or q(im.b.values[i]) }
        return Bitmap.createBitmap(px, im.width, im.height, Bitmap.Config.ARGB_8888)
    }

    private fun fromBitmap(b: Bitmap): RgbImage {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return image(Picture("live", px, b.width, b.height))
    }

    private fun saved(im: RgbImage, tone: Int): RgbImage {
        val out = copy(im)
        RetouchEngine.retouch(out, face, settings(tone))
        return out
    }

    private fun settings(tone: Int) = RetouchSettings(
        enabled = true, smoothing = 0, texture = 70, blemishes = 0, evenTone = tone, underEye = 0, eyes = 0, teeth = 0,
    )

    /**
     * Tone's skin field for [im], as the viewfinder measures it: the picture read back at the
     * detector's size (here a box average, as the GPU's linear read at a whole-number fraction), the
     * outline in that frame's pixels, and the face's frame from the eyes and mouth the shader gets.
     */
    private fun skinFor(im: RgbImage, tone: Int): LiveSkin? {
        if (tone <= 0) return null
        val k = max(1, Math.round(im.height / 384f))
        val w = im.width / k
        val h = im.height / k
        val rgba = ByteArray(w * h * 4)
        for (y in 0 until h) for (x in 0 until w) {
            for (c in 0..2) {
                var sum = 0f
                for (dy in 0 until k) for (dx in 0 until k) sum += im.channels[c].values[(y * k + dy) * im.width + x * k + dx]
                rgba[(y * w + x) * 4 + c] = Math.round(sum / (k * k) * 255f).coerceIn(0, 255).toByte()
            }
            rgba[(y * w + x) * 4 + 3] = -1
        }
        val small = face.scaled(1f / k).translated(0.5f / k - 0.5f, 0.5f / k - 0.5f)
        // As the viewfinder: a point the shader gets at q is pixel q * h of the small frame, and
        // the pixel drawn there is half a pixel in.
        fun px(p: Pt) = Pt(p.x / k - 0.5f, p.y / k - 0.5f)
        val axes = FaceAxes.of(px(contours.leftEyeCenter), px(contours.rightEyeCenter), px(FaceContours.centroid(contours.lipsPolygon()))) ?: return null
        val field = SkinField.measure(rgba, w, h, small, axes, tone / 100f) ?: return null
        val bytes = field.pack()
        return LiveSkin(field, ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { position(0) })
    }

    /** The viewfinder shader on [im], with the face where the photo's outlines put it, with Tone's skin field or ([withField] false) without. */
    private fun live(im: RgbImage, tone: Int, withField: Boolean = true): RgbImage {
        val w = im.width
        val h = im.height
        val source = bitmap(im)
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
            fun pt(p: Pt) = Pt(p.x / w * aspect, p.y / h)
            val mouth = FaceContours.centroid(contours.lipsPolygon())
            val skin = if (withField) skinFor(im, tone) else null
            if (withField && tone > 0) check(skin != null) { "no skin field on the test face" }
            val liveFace = LiveFace(1f, aspect, pt(contours.leftEyeCenter), pt(contours.rightEyeCenter), pt(mouth), skin)
            val grade = GradeParams.IDENTITY.copy(face = settings(tone).previewFace)
            program.draw(input, identity, grade, 1f, w, h, face = liveFace)
            val pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
            pixels.rewind()
            return fromBitmap(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) })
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

    /** OKLab x 100 (a difference of about 2 is just visible). */
    private fun oklab(im: RgbImage): Array<FloatArray> {
        fun lin(v: Float): Float = if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        val n = im.width * im.height
        val l = FloatArray(n)
        val a = FloatArray(n)
        val b = FloatArray(n)
        for (i in 0 until n) {
            val r = lin(im.r.values[i])
            val g = lin(im.g.values[i])
            val bl = lin(im.b.values[i])
            val lc = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * bl)
            val mc = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * bl)
            val sc = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * bl)
            l[i] = 100f * (0.2104542553f * lc + 0.7936177850f * mc - 0.0040720468f * sc)
            a[i] = 100f * (1.9779984951f * lc - 2.4285922050f * mc + 0.4505937099f * sc)
            b[i] = 100f * (0.0259040371f * lc + 0.7827717662f * mc - 0.8086757660f * sc)
        }
        return arrayOf(l, a, b)
    }

    private fun de(x: Array<FloatArray>, y: Array<FloatArray>, i: Int): Float {
        val dl = x[0][i] - y[0][i]
        val da = x[1][i] - y[1][i]
        val db = x[2][i] - y[2][i]
        return sqrt(dl * dl + da * da + db * db)
    }

    private fun mean(mask: BooleanArray, f: (Int) -> Float): Float {
        var s = 0.0
        var n = 0
        for (i in mask.indices) if (mask[i]) { s += f(i); n++ }
        return if (n == 0) 0f else (s / n).toFloat()
    }

    private fun blobMask(skin: BooleanArray, w: Int, blobs: List<FloatArray>) = BooleanArray(skin.size) { i ->
        val x = i % w
        val y = i / w
        skin[i] && blobs.any { b -> ((x - b[0]) / b[2]).let { it * it } + ((y - b[1]) / b[3]).let { it * it } < 1f }
    }

    /** Share of the flaw taken out: the tool on the flawed face against the tool on the clean face. */
    private fun gone(flawed: Array<FloatArray>, clean: Array<FloatArray>, out: Array<FloatArray>, outClean: Array<FloatArray>, m: BooleanArray): Float =
        1f - mean(m) { de(out, outClean, it) } / max(0.01f, mean(m) { de(flawed, clean, it) })

    /** Lightness detail finer than about 1.5 px (pores and grain): the spread of L minus a 3x3 box blur twice. */
    private fun grain(lab: Array<FloatArray>, w: Int, h: Int, m: BooleanArray): Float {
        val p = Plane(w, h, lab[0].copyOf())
        val blur = Raster.softBlur(p, 1)
        val mu = mean(m) { p.values[it] - blur.values[it] }
        return sqrt(mean(m) { (p.values[it] - blur.values[it] - mu).let { d -> d * d } })
    }

    @Test
    fun viewfinderToneMatchesTheSavedPhoto() {
        val problems = mutableListOf<String>()
        // Name, melanin added (below 0 taken out), exposure, Tone settings, with the skin field.
        data class Case(val name: String, val deepen: Float, val exposure: Float, val tones: List<Int>, val field: Boolean)
        val cases = listOf(
            Case("sample", 0f, 1f, listOf(25, 40, 100), true),
            Case("deeper", 1.2f, 1f, listOf(40, 100), true),
            Case("paler", -0.2f, 0.88f, listOf(40, 100), true),
            Case("sample-no-outline", 0f, 1f, listOf(40), false),
        )
        for (case in cases) {
            val deepen = case.deepen
            val tones = case.tones
            val s = stage(deepen, case.exposure)
            val w = s.clean.width
            val h = s.clean.height
            val skinPlane = RetouchEngine.skinMask(s.flawed, face, contours, contours.faceWidth)
            val skin = BooleanArray(w * h) { skinPlane.values[it] > 0.5f }
            // Skin away from its edge, for the grain check (the mask's own edge is not skin texture).
            val inner = BooleanArray(w * h) { i ->
                val x = i % w
                val y = i / w
                x in 8 until w - 8 && y in 8 until h - 8 && (-8..8 step 4).all { d -> skin[i + d] && skin[i + d * w] }
            }
            val lipsPlane = Plane(w, h).also { Raster.fillPolygon(it, contours.lipsPolygon(), 1f) }
            val lips = BooleanArray(w * h) { lipsPlane.values[it] > 0.5f }
            val brown = blobMask(skin, w, s.brown)
            val red = blobMask(skin, w, s.red)
            val name = case.name
            val flawedLab = oklab(s.flawed)
            val cleanLab = oklab(s.clean)
            val live0 = oklab(live(s.clean, 0))
            val cleanGrain = grain(cleanLab, w, h, inner)
            Gallery.save("tone-live", "$name-flawed", bitmap(s.flawed))
            for (tone in tones) {
                val savedF = saved(s.flawed, tone)
                val savedC = saved(s.clean, tone)
                val liveFImg = live(s.flawed, tone, case.field)
                val liveCImg = live(s.clean, tone, case.field)
                Gallery.save("tone-live", "$name-tone$tone-saved", bitmap(savedF))
                Gallery.save("tone-live", "$name-tone$tone-viewfinder", bitmap(liveFImg))
                val sf = oklab(savedF)
                val sc = oklab(savedC)
                val lf = oklab(liveFImg)
                val lc = oklab(liveCImg)
                val gap = mean(skin) { de(lf, sf, it) }
                val brownSaved = gone(flawedLab, cleanLab, sf, sc, brown)
                val brownLive = gone(flawedLab, cleanLab, lf, lc, brown)
                val redSaved = gone(flawedLab, cleanLab, sf, sc, red)
                val redLive = gone(flawedLab, cleanLab, lf, lc, red)
                val lipShift = mean(lips) { de(lc, live0, it) }
                val grainRatio = grain(lc, w, h, inner) / max(1e-3f, grain(live0, w, h, inner))
                val grainSaved = grain(sc, w, h, inner) / max(1e-3f, cleanGrain)
                val lightness = mean(skin) { lf[0][it] - sf[0][it] }
                Gallery.note(
                    "tone-live",
                    "- $name Tone $tone: viewfinder vs saved on skin dE ${"%.2f".format(gap)}; spots gone saved " +
                        "${"%.0f".format(brownSaved * 100)}% viewfinder ${"%.0f".format(brownLive * 100)}%; red gone saved " +
                        "${"%.0f".format(redSaved * 100)}% viewfinder ${"%.0f".format(redLive * 100)}%; lips moved dE " +
                        "${"%.2f".format(lipShift)}; fine grain x${"%.3f".format(grainRatio)} (saved x${"%.3f".format(grainSaved)}); " +
                        "lightness ${"%+.2f".format(lightness)}",
                )
                if (case.field) {
                    // With the skin field. CPU GL harness on the shipped shader with the field the app's own
                    // code measured: dE 0.17-0.28 on the sample, deeper and paler faces at 40 and 100,
                    // spots and red within 3 points of the saved photo, lightness within 0.09, grain within
                    // 4%. Without the field (1.24.0's first T4 build) the paler face was 0.67 off and 0.27
                    // darker; before T4, 1.34, 2.17 and 3.11 on the sample face.
                    if (gap > 0.5f) problems += "$name Tone $tone: viewfinder and saved photo differ by dE $gap on the skin (at most 0.5)"
                    if (abs(brownLive - brownSaved) > 0.08f) problems += "$name Tone $tone: viewfinder takes out ${brownLive * 100}% of the spots, the saved photo ${brownSaved * 100}%"
                    if (abs(redLive - redSaved) > 0.08f) problems += "$name Tone $tone: viewfinder takes out ${redLive * 100}% of the red, the saved photo ${redSaved * 100}%"
                    if (abs(lightness) > 0.3f) problems += "$name Tone $tone: viewfinder skin is ${"%+.2f".format(lightness)} L off the saved photo"
                    if (abs(grainRatio - grainSaved) > 0.06f) problems += "$name Tone $tone: fine grain x$grainRatio, the saved photo x$grainSaved"
                } else {
                    // The per-pixel path, for a face whose outline has not come yet: its old limits.
                    val gapLimit = if (tone <= 25) 1.0f else if (tone <= 40) 1.5f else 1.9f
                    if (gap > gapLimit) problems += "$name Tone $tone: viewfinder and saved photo differ by dE $gap on the skin (at most $gapLimit)"
                    if (brownLive < brownSaved - 0.15f) problems += "$name Tone $tone: viewfinder takes out ${brownLive * 100}% of the spots, the saved photo ${brownSaved * 100}%"
                    if (redLive < redSaved - 0.15f) problems += "$name Tone $tone: viewfinder takes out ${redLive * 100}% of the red, the saved photo ${redSaved * 100}%"
                    if (brownLive > brownSaved + 0.15f || redLive > redSaved + 0.15f) problems += "$name Tone $tone: viewfinder takes out far more than the saved photo"
                    if (abs(lightness) > 1.5f) problems += "$name Tone $tone: viewfinder skin is lighter or darker than the saved photo"
                }
                if (lipShift > 1.0f) problems += "$name Tone $tone: the lips moved by dE $lipShift"
                if (grainRatio > 1.08f) problems += "$name Tone $tone: fine grain on the skin grew x$grainRatio"
            }
        }
        Gallery.note("tone-live", if (problems.isEmpty()) "- ok" else problems.joinToString("\n") { "- FAIL: $it" })
        assertTrue(problems.joinToString("; "), problems.isEmpty())
    }
}
