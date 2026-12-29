package com.presetcam.domain.retouch

import com.presetcam.domain.selftest.FaceStage
import com.presetcam.domain.selftest.Picture
import com.presetcam.domain.selftest.TestPng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max

/**
 * Tone's skin field for the viewfinder (T4, supervisor's changes). The field is the saved photo's
 * own skin mask and whole-face measurements, taken on the detector's small frame: these tests hold
 * it to the saved photo's values on the full-size photo, on the sample face and on a paler one
 * (the band above the brows, which the old per-pixel estimate left out by hue, is checked on its
 * own), and check the texture packing and the smoothing over time.
 */
class SkinFieldTest {
    private val contours = FaceStage.contours()
    private val face = FaceStage.landmarks()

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

    /** The sample face, or paler: melanin taken out over the skin and the exposure lowered. */
    private fun stage(pale: Boolean): RgbImage {
        val im = image(FaceStage.of(TestPng.read(File("src/main/assets/selftest/astronaut.png"))))
        if (pale) {
            val m = RetouchEngine.skinMask(im, face, contours, contours.faceWidth)
            for (i in 0 until im.width * im.height) for (c in 0..2) {
                val v = im.channels[c].values[i] * 0.88f
                im.channels[c].values[i] = (v * exp(m.values[i] * -0.2f * SkinPigment.MELANIN[c])).coerceIn(0f, 1f)
            }
        }
        return im
    }

    private class Frame(val rgba: ByteArray, val w: Int, val h: Int, val k: Int)

    /** [im] read back at the detector's size (a box average, as the GPU's linear read at half size). */
    private fun frame(im: RgbImage): Frame {
        val k = max(1, Math.round(im.height / 384f))
        val w = im.width / k
        val h = im.height / k
        val out = ByteArray(w * h * SkinField.BYTES_PER_TEXEL)
        for (y in 0 until h) for (x in 0 until w) {
            val o = (y * w + x) * SkinField.BYTES_PER_TEXEL
            for (c in 0..2) {
                var s = 0f
                for (dy in 0 until k) for (dx in 0 until k) s += im.channels[c].values[(y * k + dy) * im.width + x * k + dx]
                out[o + c] = Math.round(s / (k * k) * 255f).coerceIn(0, 255).toByte()
            }
            out[o + 3] = -1
        }
        return Frame(out, w, h, k)
    }

    private fun small(f: Frame): Pair<FaceLandmarks, FaceAxes> {
        fun m(v: Float) = (v + 0.5f) / f.k - 0.5f
        val landmarks = face.scaled(1f / f.k).translated(0.5f / f.k - 0.5f, 0.5f / f.k - 0.5f)
        val mouth = FaceContours.centroid(contours.lipsPolygon())
        val axes = FaceAxes.of(
            Pt(m(contours.leftEyeCenter.x), m(contours.leftEyeCenter.y)),
            Pt(m(contours.rightEyeCenter.x), m(contours.rightEyeCenter.y)),
            Pt(m(mouth.x), m(mouth.y)),
        )!!
        return landmarks to axes
    }

    private class Agreement(val maskGap: Float, val forehead: Float, val foreheadSaved: Float, val typicalGap: Float, val zoneGap: Float)

    /** The field measured on the small frame against the saved photo's own planes on the full photo. */
    private fun agreement(pale: Boolean, amount: Float): Agreement {
        val im = stage(pale)
        val f = frame(im)
        val (landmarks, axes) = small(f)
        val field = SkinField.measure(f.rgba, f.w, f.h, landmarks, axes, amount)
        assertNotNull("a field on the sample face", field)
        field!!
        val fw = contours.faceWidth
        val skin = RetouchEngine.skinMask(im, face, contours, fw)
        val work = RgbImage(im.r.copy(), im.g.copy(), im.b.copy())
        val stages = RetouchEngine.evenToneStages(work, skin, fw, amount)!!
        var maskSum = 0.0
        var maskN = 0
        var typSum = 0.0
        var zoneSum = 0.0
        var skinN = 0
        var fore = 0.0
        var foreSaved = 0.0
        var foreN = 0
        for (j in 0 until SkinField.ROWS) for (i in 0 until SkinField.COLS) {
            val p = axes.at(SkinField.cellU(i), SkinField.cellV(j))
            // The same place on the full photo.
            val x = (p.x + 0.5f) * f.k - 0.5f
            val y = (p.y + 0.5f) * f.k - 0.5f
            if (x < 0f || y < 0f || x > im.width - 1f || y > im.height - 1f) continue
            val saved = skin.sample(x, y)
            val live = field.value(i, j, SkinField.MASK)
            if (saved > 0.05f || live > 0.05f) {
                maskSum += abs(saved - live)
                maskN++
            }
            if (saved > 0.8f) {
                for (c in 0..2) typSum += abs(stages.typical[c].sample(x, y) - field.value(i, j, SkinField.TYPICAL + c)) / 3.0
                zoneSum += (abs(stages.cbFar.sample(x, y) - field.value(i, j, SkinField.ZONE)) +
                    abs(stages.crFar.sample(x, y) - field.value(i, j, SkinField.ZONE + 1))) / 2.0
                skinN++
            }
            // The band above the brows up to the hairline, between the temples. On this face the saved
            // mask reaches into the light fringe there (bright and smooth, inside the outline).
            val u = SkinField.cellU(i)
            val v = SkinField.cellV(j)
            if (abs(u) < 0.35f && v in -1.0f..-0.55f && saved > 0.5f) {
                fore += live
                foreSaved += saved
                foreN++
            }
        }
        return Agreement(
            (maskSum / max(1, maskN)).toFloat(), (fore / max(1, foreN)).toFloat(), (foreSaved / max(1, foreN)).toFloat(),
            (typSum / max(1, skinN)).toFloat(), (zoneSum / max(1, skinN)).toFloat(),
        )
    }

    @Test
    fun fieldCarriesTheSavedPhotosSkin() {
        val problems = mutableListOf<String>()
        for (pale in listOf(false, true)) for (amount in listOf(0.4f, 1f)) {
            val a = agreement(pale, amount)
            val name = "${if (pale) "paler" else "sample"} face, Tone ${(amount * 100).toInt()}"
            println("$name: mask gap ${a.maskGap}, above the brows ${a.forehead} (saved ${a.foreheadSaved}), typical gap ${a.typicalGap}, zone gap ${a.zoneGap}")
            // Measured: 0.015 on both faces. The mask is the saved photo's at a quarter of the pixels.
            if (a.maskGap > 0.05f) problems += "$name: the field's skin mask is ${a.maskGap} off the saved photo's"
            // The old viewfinder's own skin test kept 0.17-0.35 of the paler face's band above the
            // brows where the saved photo keeps 0.80, so the preview there stayed 0.27 L darker. Now 0.77 of 0.77.
            if (a.forehead < 0.9f * a.foreheadSaved) problems += "$name: the band above the brows is kept at ${a.forehead}, the saved photo ${a.foreheadSaved}"
            // ln RGB; the old per-pixel baseline sat 0.025 browner. Measured 0.004-0.006.
            if (a.typicalGap > 0.015f) problems += "$name: the typical skin is ${a.typicalGap} off the saved photo's"
            if (a.zoneGap > 0.003f) problems += "$name: the zone colour is ${a.zoneGap} off the saved photo's"
        }
        assertTrue(problems.joinToString("; "), problems.isEmpty())
    }

    @Test
    fun noFieldWithoutAnOutlineToneOrEnoughFace() {
        val f = frame(stage(false))
        val (landmarks, axes) = small(f)
        assertNull("no outline", SkinField.measure(f.rgba, f.w, f.h, FaceLandmarks(landmarks.bounds, null), axes, 0.4f))
        assertNull("Tone off", SkinField.measure(f.rgba, f.w, f.h, landmarks, axes, 0f))
        // A face a tenth of the photo's size: its eye and lip cut-outs would be a few pixels.
        val tiny = landmarks.scaled(0.1f)
        val tinyAxes = FaceAxes(Pt(axes.eyeMid.x * 0.1f, axes.eyeMid.y * 0.1f), axes.down, axes.eyeDistance * 0.1f)
        assertNull("too small", SkinField.measure(f.rgba, f.w, f.h, tiny, tinyAxes, 0.4f))
    }

    private fun field(seed: Long, amount: Float = 0.4f, fill: ((Int) -> Float)? = null): SkinField {
        val rng = Random(seed)
        val cells = FloatArray(SkinField.COLS * SkinField.ROWS * SkinField.CHANNELS) { n ->
            fill?.invoke(n) ?: when (n % SkinField.CHANNELS) {
                SkinField.MASK -> rng.nextFloat()
                in SkinField.TYPICAL until SkinField.ZONE -> SkinField.LOG_LOW + rng.nextFloat() * (SkinField.LOG_HIGH - SkinField.LOG_LOW)
                else -> SkinField.CHROMA_LOW + rng.nextFloat() * (SkinField.CHROMA_HIGH - SkinField.CHROMA_LOW)
            }
        }
        return SkinField(cells, floatArrayOf(-1f, -1.5f, -1.8f), -0.05f, 0.06f, amount)
    }

    /** What the shader reads from texel bytes (hi, lo) of channel [c]: the 16-bit value in its range. */
    private fun decode(hi: Float, lo: Float, c: Int): Float {
        val n = (hi * 65280f + lo * 255f) / 65535f
        val (low, high) = when {
            c == SkinField.MASK -> 0f to 1f
            c < SkinField.ZONE -> SkinField.LOG_LOW to SkinField.LOG_HIGH
            else -> SkinField.CHROMA_LOW to SkinField.CHROMA_HIGH
        }
        return low + (high - low) * n
    }

    @Test
    fun packedFieldDecodesAndFiltersLinearly() {
        val f = field(3)
        val bytes = f.pack()
        assertEquals(SkinField.COLS * SkinField.ROWS * SkinField.TILES * SkinField.BYTES_PER_TEXEL, bytes.size)
        fun texel(i: Int, j: Int, c: Int): Pair<Float, Float> {
            val o = (((c / 2) * SkinField.ROWS + j) * SkinField.COLS + i) * SkinField.BYTES_PER_TEXEL + 2 * (c % 2)
            return (bytes[o].toInt() and 0xFF) / 255f to (bytes[o + 1].toInt() and 0xFF) / 255f
        }
        var worst = 0f
        var worstMix = 0f
        val rng = Random(9)
        repeat(4000) {
            val i = rng.nextInt(SkinField.COLS - 1)
            val j = rng.nextInt(SkinField.ROWS)
            val c = rng.nextInt(SkinField.CHANNELS)
            val (hi, lo) = texel(i, j, c)
            val span = if (c == SkinField.MASK) 1f else if (c < SkinField.ZONE) SkinField.LOG_HIGH - SkinField.LOG_LOW else 1f
            worst = max(worst, abs(decode(hi, lo, c) - f.value(i, j, c)) / span)
            // The GPU's linear filter mixes the bytes of neighbouring texels: the mix decodes to the mix.
            val (hi2, lo2) = texel(i + 1, j, c)
            val t = rng.nextFloat()
            val mixed = decode(hi + t * (hi2 - hi), lo + t * (lo2 - lo), c)
            val want = decode(hi, lo, c) + t * (decode(hi2, lo2, c) - decode(hi, lo, c))
            worstMix = max(worstMix, abs(mixed - want) / span)
        }
        // Half a step of 16 bits.
        assertTrue("decoded $worst of the range off", worst <= 0.5f / 65535f + 1e-6f)
        assertTrue("filtered read $worstMix of the range off", worstMix <= 1e-6f)
    }

    @Test
    fun smootherEasesTowardNewMeasurementsAndRestarts() {
        val a = field(1, fill = { if (it % SkinField.CHANNELS == SkinField.MASK) 0.2f else -1f })
        val b = field(2, fill = { if (it % SkinField.CHANNELS == SkinField.MASK) 0.6f else -2f })
        val s = SkinFieldSmoother()
        assertEquals(0.2f, s.update(a, 1000L).value(5, 5, SkinField.MASK), 1e-6f)
        val v0 = s.version
        // A quarter second later: 1 - 1/e of the way.
        val eased = s.update(b, 1250L)
        assertEquals(0.2f + 0.4f * (1f - exp(-1f)), eased.value(5, 5, SkinField.MASK), 1e-5f)
        assertEquals(-1f - (1f - exp(-1f)), eased.value(5, 5, SkinField.TYPICAL), 1e-5f)
        assertTrue("version moves", s.version > v0)
        // A changed setting, a long gap or a new face takes the new measurement as it is.
        val other = field(4, amount = 0.8f, fill = { 0.9f })
        assertEquals(0.9f, s.update(other, 1300L).value(1, 1, SkinField.MASK), 1e-6f)
        assertEquals(0.6f, s.update(b.let { field(2, amount = 0.8f, fill = { if (it % SkinField.CHANNELS == SkinField.MASK) 0.6f else -2f }) }, 2400L).value(1, 1, SkinField.MASK), 1e-6f)
        s.reset()
        assertNull(s.field)
        assertEquals(0.2f, s.update(a, 2500L).value(1, 1, SkinField.MASK), 1e-6f)
    }

    @Test
    fun fieldStaysOnTheFaceWhenItMoves() {
        // The same face shifted 7 px and the frame's points with it: the field in the face's own
        // frame is the same, so it does not need measuring again to stay on the skin.
        val im = stage(false)
        val f = frame(im)
        val (landmarks, axes) = small(f)
        val shifted = ByteArray(f.rgba.size)
        val dx = 7
        for (y in 0 until f.h) for (x in 0 until f.w) {
            val sx = (x - dx).coerceIn(0, f.w - 1)
            System.arraycopy(f.rgba, (y * f.w + sx) * 4, shifted, (y * f.w + x) * 4, 4)
        }
        val a = SkinField.measure(f.rgba, f.w, f.h, landmarks, axes, 0.4f)!!
        val moved = SkinField.measure(
            shifted, f.w, f.h, landmarks.translated(dx.toFloat(), 0f),
            axes.copy(eyeMid = Pt(axes.eyeMid.x + dx, axes.eyeMid.y)), 0.4f,
        )!!
        var gap = 0.0
        var n = 0
        for (j in 0 until SkinField.ROWS) for (i in 0 until SkinField.COLS) {
            if (a.value(i, j, SkinField.MASK) < 0.5f) continue
            gap += abs(a.value(i, j, SkinField.TYPICAL) - moved.value(i, j, SkinField.TYPICAL)) + abs(a.value(i, j, SkinField.MASK) - moved.value(i, j, SkinField.MASK))
            n++
        }
        assertTrue("moved face's field differs by ${gap / n}", gap / n < 1e-3)
        assertTrue("typical red ln ${a.typicalRed.toList()} vs ${moved.typicalRed.toList()}", (0..2).all { abs(a.typicalRed[it] - moved.typicalRed[it]) < 1e-3f })
    }
}
