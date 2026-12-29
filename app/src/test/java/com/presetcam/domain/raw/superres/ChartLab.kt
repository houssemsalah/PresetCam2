package com.presetcam.domain.raw.superres

import com.presetcam.domain.raw.RawDevelop
import com.presetcam.domain.raw.RawDng
import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.SuperResGate
import com.presetcam.domain.stack.SuperResolution
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Simulates one of the S25 Ultra's lenses shooting [ChartScene] handheld, and runs Lumora's real
 * pipelines on the result:
 * - optics: diffraction (Gaussian sigma 0.42 x wavelength x f-number) plus the lens's own
 *   aberrations ([aberrationUm], a Gaussian of that sigma at the sensor), from the probe's f-number
 *   and pixel pitch ([SuperResGate.Lens]);
 * - photosites: a full box over each photosite's pitch (binned sensors integrate the whole binned
 *   area), RGGB colour filters with daylight raw gains, shot and read noise ([noiseS], [noiseO] in
 *   units of white), 10-bit codes with black 64 and white 1023, written as DNGs;
 * - the hand: each frame moved and turned a little from the last (a random walk of [shakePx]
 *   photosites and [rollDegrees] per frame), as a handheld burst is.
 * The pipelines are the production ones: [RawDevelop.develop] for the lens's own photo,
 * [RawSuperRes.develop] for the RAW merge, and [SuperResolution] on developed frames for the old
 * JPEG merge. The reference ("what a sensor with finer photosites would see behind the same lens")
 * is the chart through the same optics, integrated over output-sized pixels, noise-free.
 */
class ChartLab(
    val lens: SuperResGate.Lens,
    val aberrationUm: Double,
    val shakePx: Double = if (lens.ois) 0.8 else 2.0,
    val rollDegrees: Double = 0.02,
    val noiseS: Double = DAYLIGHT_S,
    val noiseO: Double = DAYLIGHT_O,
    val frames: Int = 8,
    val seed: Long = 7L,
) {
    val pitchUm: Double = lens.pitchUm.toDouble()

    /** Lens blur at the sensor, in photosites. */
    val psfSigma: Double = sqrt((DIFFRACTION * WAVELENGTH_UM * lens.fNumber).pow(2) + aberrationUm * aberrationUm) / pitchUm

    /** The frames' noise in the balanced units the merge works in. */
    val noise: BurstNoise = BurstNoise.of(noiseS, noiseO, GAINS)

    val optics: ChartScene.Optics by lazy { ChartScene.Optics(psfSigma) }

    /** Placement of a frame: scene = rotate(frame - centre, angle) + centre + shift. */
    class Pose(val dx: Double, val dy: Double, val angle: Double) {
        private val c = cos(angle)
        private val s = sin(angle)

        fun sceneX(x: Double, y: Double): Double = (x - CX) * c - (y - CY) * s + CX + dx

        fun sceneY(x: Double, y: Double): Double = (x - CX) * s + (y - CY) * c + CY + dy

        /** Frame coordinates of a scene point. */
        fun frameX(x: Double, y: Double): Double = (x - CX - dx) * c + (y - CY - dy) * s + CX

        fun frameY(x: Double, y: Double): Double = -(x - CX - dx) * s + (y - CY - dy) * c + CY
    }

    val poses: List<Pose> = run {
        val random = java.util.Random(seed)
        var x = random.nextDouble() - 0.5
        var y = random.nextDouble() - 0.5
        var a = 0.0
        List(frames) { n ->
            if (n > 0) {
                x += random.nextGaussian() * shakePx
                y += random.nextGaussian() * shakePx
                a += random.nextGaussian() * rollDegrees * PI / 180.0
            }
            Pose(x, y, a)
        }
    }

    /** Raw codes of frame [n] (black 64, white 1023, RGGB). */
    fun rawFrame(n: Int, moving: ((Double, Double) -> Float?)? = null): ShortArray {
        val pose = poses[n]
        val random = java.util.Random(seed * 1000 + n)
        val w = ChartScene.WIDTH
        val h = ChartScene.HEIGHT
        return ShortArray(w * h) { i ->
            val x = (i % w).toDouble()
            val y = (i / w).toDouble()
            val sx = pose.sceneX(x, y)
            val sy = pose.sceneY(x, y)
            val light = moving?.invoke(sx, sy)?.toDouble() ?: optics.box(sx, sy, 1.0)
            val c = CFA[(i / w and 1) * 2 + (i % w and 1)]
            val signal = light * GAINS[c]
            val sigma = sqrt(max(0.0, noiseS * signal + noiseO))
            val v = signal + random.nextGaussian() * sigma
            (BLACK + v * (WHITE - BLACK)).roundToInt().coerceIn(0, WHITE).toShort()
        }
    }

    fun dng(n: Int, moving: ((Double, Double) -> Float?)? = null): ByteArray = writeDng(rawFrame(n, moving))

    /** Linear RGB planes of an image (row-major, 3 floats per pixel), and how many output pixels per photosite. */
    class Image(val width: Int, val height: Int, val rgb: FloatArray, val scale: Double) {
        fun luma(x: Int, y: Int): Float {
            val i = 3 * (min(height - 1, max(0, y)) * width + min(width - 1, max(0, x)))
            return LUMA_R * rgb[i] + LUMA_G * rgb[i + 1] + LUMA_B * rgb[i + 2]
        }

        fun lumaAt(x: Double, y: Double): Float {
            val x0 = floor(x).toInt()
            val y0 = floor(y).toInt()
            val fx = (x - x0).toFloat()
            val fy = (y - y0).toFloat()
            val a = luma(x0, y0) + (luma(x0 + 1, y0) - luma(x0, y0)) * fx
            val b = luma(x0, y0 + 1) + (luma(x0 + 1, y0 + 1) - luma(x0, y0 + 1)) * fx
            return a + (b - a) * fy
        }

        fun channel(x: Int, y: Int, c: Int): Float = rgb[3 * (min(height - 1, max(0, y)) * width + min(width - 1, max(0, x))) + c]

        /** Output pixel of a scene point, through the reference frame's [pose]. */
        fun pixelX(pose: Pose, sx: Double, sy: Double): Double = (pose.frameX(sx, sy) + 0.5) * scale - 0.5

        fun pixelY(pose: Pose, sx: Double, sy: Double): Double = (pose.frameY(sx, sy) + 0.5) * scale - 0.5
    }

    /** The developer's chart settings: no local tone, clarity, look or curve, so the chart's light stays linear; sharpening as in production. */
    val settings = RawDevelop.Settings(
        baseCurveStops = 0.0,
        toe = 0.0,
        localTone = false,
        clarity = 0f,
        blackPoint = false,
        balance = 0f,
        look = 0f,
        saturation = 1f,
    )

    val dngs: List<ByteArray> by lazy { (0 until frames).map { dng(it) } }

    /** The lens's own photo: the reference frame developed alone (demosaic, colour noise reduction, capture sharpening). */
    val single: Image by lazy { linear(requireNotNull(RawDevelop.develop(requireNotNull(RawDng.parse(dngs[0])), settings)), 1.0) }

    /** The same photo without capture sharpening: the detail the sensor and demosaic actually captured. */
    val singleUnsharpened: Image by lazy { linear(requireNotNull(RawDevelop.develop(requireNotNull(RawDng.parse(dngs[0])), settings.copy(sharpen = 0f))), 1.0) }

    /** The lens's own photo enlarged by Lanczos-3 to [scale]. */
    fun lanczos(scale: Double, sharpened: Boolean = true): Image = Lanczos.resize(if (sharpened) single else singleUnsharpened, scale)

    /** Lumora's RAW super-resolution at [scale] (production code), its merge report and timings. */
    fun merge(scale: Float = RawSuperRes.SCALE, frameList: List<ByteArray> = dngs, tuning: KernelMerge.Tuning = KernelMerge.Tuning.DEFAULT): Pair<Image, RawSuperRes.Developed> {
        val developed = requireNotNull(RawSuperRes.develop(frameList.map { b -> { b } }, settings, scale, tuning = tuning))
        return linear(developed.photo, developed.merged.scale.toDouble()) to developed
    }

    /** The old 25 MP path: each frame developed (as the camera's JPEG would be), then the JPEG splat merge. */
    fun jpegMerge(scale: Float): Image {
        val developed = dngs.map { requireNotNull(RawDevelop.develop(requireNotNull(RawDng.parse(it)), settings)) }
        val frames = developed.map { ArgbFrame(it.width, it.height, it.argb) }
        val reference = frames.first()
        val others = frames.drop(1).map { SuperResolution.Aligned(it, SuperResolution.align(reference, it)) }
        val sigma = (sqrt(noiseS * MID_GREY + noiseO) * 255 * ENCODE_SLOPE).toFloat()
        val merged = SuperResolution.merge(reference, others, scale, sigma)
        return linear(RawDevelop.Result(merged.frame.pixels, merged.frame.width, merged.frame.height), scale.toDouble())
    }

    /** What a finer sensor behind the same lens would record on the reference frame's [scale] grid (noise-free). */
    fun truth(scale: Double): Image {
        val pose = poses[0]
        val ow = (ChartScene.WIDTH * scale).toInt()
        val oh = (ChartScene.HEIGHT * scale).toInt()
        val rgb = FloatArray(ow * oh * 3)
        for (y in 0 until oh) for (x in 0 until ow) {
            val fx = (x + 0.5) / scale - 0.5
            val fy = (y + 0.5) / scale - 0.5
            val v = optics.box(pose.sceneX(fx, fy), pose.sceneY(fx, fy), 1.0 / scale).toFloat()
            val i = 3 * (y * ow + x)
            rgb[i] = v
            rgb[i + 1] = v
            rgb[i + 2] = v
        }
        return Image(ow, oh, rgb, scale)
    }

    private fun linear(result: RawDevelop.Result, scale: Double): Image {
        val rgb = FloatArray(result.width * result.height * 3)
        for (i in result.argb.indices) {
            val p = result.argb[i]
            rgb[3 * i] = SRGB[(p shr 16) and 0xFF]
            rgb[3 * i + 1] = SRGB[(p shr 8) and 0xFF]
            rgb[3 * i + 2] = SRGB[p and 0xFF]
        }
        return Image(result.width, result.height, rgb, scale)
    }

    /** A DngCreator-like file: RGGB, black 64, white 1023, identity colour matrix, the raw gains as AsShotNeutral, and the noise profile. */
    private fun writeDng(pixels: ShortArray): ByteArray {
        val w = ChartScene.WIDTH
        val h = ChartScene.HEIGHT
        class Tag(val id: Int, val type: Int, val count: Int, val data: ByteArray)
        fun le(n: Int) = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN)
        fun rationals(vs: DoubleArray) = le(8 * vs.size).apply { vs.forEach { putInt((it * 10000).roundToInt()).putInt(10000) } }.array()
        val data = le(w * h * 2).apply { pixels.forEach { putShort(it) } }.array()
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val noise = le(6 * 8).apply { repeat(3) { putDouble(noiseS).putDouble(noiseO) } }.array()
        val tags = listOf(
            Tag(254, 4, 1, le(4).putInt(0).array()),
            Tag(256, 4, 1, le(4).putInt(w).array()),
            Tag(257, 4, 1, le(4).putInt(h).array()),
            Tag(258, 3, 1, le(4).putShort(16).array()),
            Tag(259, 3, 1, le(4).putShort(1).array()),
            Tag(262, 3, 1, le(4).putShort(32803.toShort()).array()),
            Tag(273, 4, 1, ByteArray(4)),
            Tag(274, 3, 1, le(4).putShort(1).array()),
            Tag(277, 3, 1, le(4).putShort(1).array()),
            Tag(279, 4, 1, le(4).putInt(data.size).array()),
            Tag(33421, 3, 2, le(4).putShort(2).putShort(2).array()),
            Tag(33422, 1, 4, byteArrayOf(0, 1, 1, 2)),
            Tag(50714, 3, 1, le(4).putShort(BLACK.toShort()).array()),
            Tag(50717, 3, 1, le(4).putShort(WHITE.toShort()).array()),
            Tag(50721, 10, 9, rationals(identity)),
            Tag(50728, 5, 3, rationals(GAINS)),
            Tag(50778, 3, 1, le(4).putShort(21).array()),
            Tag(51041, 12, 6, noise),
        )
        val ifdSize = 2 + tags.size * 12 + 4
        val extra = ByteArrayOutputStream()
        val offsets = IntArray(tags.size)
        tags.forEachIndexed { i, t ->
            if (t.data.size > 4) {
                offsets[i] = 8 + ifdSize + extra.size()
                extra.write(t.data)
            }
        }
        val pixelOffset = 8 + ifdSize + extra.size()
        val buf = le(pixelOffset + data.size)
        buf.put('I'.code.toByte()).put('I'.code.toByte()).putShort(42).putInt(8).putShort(tags.size.toShort())
        tags.forEachIndexed { i, t ->
            buf.putShort(t.id.toShort()).putShort(t.type.toShort()).putInt(t.count)
            when {
                t.id == 273 -> buf.putInt(pixelOffset)
                t.data.size > 4 -> buf.putInt(offsets[i])
                else -> buf.put(t.data.copyOf(4))
            }
        }
        buf.putInt(0)
        buf.put(extra.toByteArray())
        buf.put(data)
        return buf.array()
    }

    companion object {
        const val CX = ChartScene.WIDTH / 2.0
        const val CY = ChartScene.HEIGHT / 2.0
        const val BLACK = 64
        const val WHITE = 1023
        val CFA = intArrayOf(0, 1, 1, 2)
        /** Daylight raw gains (red and blue photosites see less of a grey than green). */
        val GAINS = doubleArrayOf(0.5, 1.0, 0.65)
        const val WAVELENGTH_UM = 0.55
        const val DIFFRACTION = 0.42
        /** Base-ISO daylight noise: shot noise S and read noise O, in units of white (about 60:1 at middle grey). */
        const val DAYLIGHT_S = 6e-5
        const val DAYLIGHT_O = 2e-6
        const val MID_GREY = 0.18
        const val ENCODE_SLOPE = 2.0
        const val LUMA_R = 0.2126f
        const val LUMA_G = 0.7152f
        const val LUMA_B = 0.0722f
        val SRGB = FloatArray(256) { i ->
            val v = i / 255.0
            (if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)).toFloat()
        }
    }
}

/** Lanczos-3 resampling of linear RGB, on the same pixel-centre convention as the merge. */
object Lanczos {
    private const val A = 3

    private fun kernel(x: Double): Double {
        if (x == 0.0) return 1.0
        if (kotlin.math.abs(x) >= A) return 0.0
        val px = PI * x
        return A * sin(px) * sin(px / A) / (px * px)
    }

    fun resize(src: ChartLab.Image, scale: Double): ChartLab.Image {
        val ow = (src.width * scale).toInt()
        val oh = (src.height * scale).toInt()
        val tmp = FloatArray(ow * src.height * 3)
        for (y in 0 until src.height) for (x in 0 until ow) {
            val c = (x + 0.5) / scale - 0.5
            val x0 = floor(c).toInt() - A + 1
            var ws = 0.0
            val acc = DoubleArray(3)
            for (k in x0 until x0 + 2 * A) {
                val wgt = kernel(c - k)
                ws += wgt
                for (ch in 0 until 3) acc[ch] += wgt * src.channel(k, y, ch)
            }
            for (ch in 0 until 3) tmp[3 * (y * ow + x) + ch] = (acc[ch] / ws).toFloat()
        }
        val out = FloatArray(ow * oh * 3)
        for (y in 0 until oh) {
            val c = (y + 0.5) / scale - 0.5
            val y0 = floor(c).toInt() - A + 1
            for (x in 0 until ow) {
                var ws = 0.0
                val acc = DoubleArray(3)
                for (k in y0 until y0 + 2 * A) {
                    val wgt = kernel(c - k)
                    ws += wgt
                    val yy = min(src.height - 1, max(0, k))
                    for (ch in 0 until 3) acc[ch] += wgt * tmp[3 * (yy * ow + x) + ch]
                }
                for (ch in 0 until 3) out[3 * (y * ow + x) + ch] = (acc[ch] / ws).toFloat()
            }
        }
        return ChartLab.Image(ow, oh, out, src.scale * scale)
    }
}
