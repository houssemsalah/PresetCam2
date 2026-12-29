package com.presetcam.domain.raw.superres

import com.presetcam.domain.raw.RawDenoise
import com.presetcam.domain.raw.RawDevelop
import com.presetcam.domain.raw.RawDng
import com.presetcam.domain.stack.OffsetField
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * RAW multi-frame super-resolution, end to end: a handheld burst of Bayer DNGs aligned
 * ([BurstAlign]), judged for motion ([Robustness]) and merged straight from the photosites onto a
 * grid [SCALE] times finer ([KernelMerge]), then developed by Lumora's own RAW developer
 * ([RawDevelop.finish]) at that size.
 *
 * Honesty gates, so a photo is never enlarged where the burst cannot add detail:
 * - the lens must have passed the chart test ([com.presetcam.domain.stack.SuperResGate]; the caller asks);
 * - the frames' sub-photosite positions must cover the Bayer pattern's 2x2 phase cell well enough
 *   ([coverage] at most [MAX_COVER] photosites): on a tripod, or with strong stabilisation, every
 *   frame sits on the same phase and there is nothing to recover;
 * - at least [MIN_FRAMES] frames must line up over most of the picture ([MIN_ROBUSTNESS]).
 * When a gate fails, the same merge runs at the lens's own size (scale 1): still no demosaic, less
 * noise, and nothing invented.
 */
object RawSuperRes {
    private const val HALF = 0.5f
    private const val CELL = 2f
    private const val PROBES = 8
    private const val STRIP_ROWS = 64

    /** Output grid of a passing burst: 1.5x per side (12.5 MP in, 28 MP out). */
    const val SCALE: Float = 1.5f

    /** Largest distance (photosites) from any phase of the 2x2 Bayer cell to the nearest frame's phase. */
    const val MAX_COVER: Float = 0.75f

    const val MIN_FRAMES: Int = 4

    /** Mean robustness of the merged frames under which the burst moved too much to add detail. */
    const val MIN_ROBUSTNESS: Float = 0.6f

    class Merged(
        val merge: KernelMerge,
        val frames: Int,
        val meanRobustness: Float,
        /** Median over tiles of the phase cover radius ([coverage]). */
        val cover: Float,
        val alignMs: Long,
        val robustMs: Long,
        /** Why the burst was merged at the lens's own size, or null when it was enlarged. */
        val nativeReason: String?,
    ) {
        val scale: Float get() = merge.scale
    }

    /**
     * Aligns and judges [frames] (the first is the reference) and prepares the merge at [scale], or at
     * 1 when a gate fails. [noise] is the frames' noise.
     */
    fun merge(
        frames: List<BurstFrame>,
        noise: BurstNoise,
        scale: Float = SCALE,
        tuning: KernelMerge.Tuning = KernelMerge.Tuning.DEFAULT,
        robustTuning: Robustness.Tuning = Robustness.Tuning.DEFAULT,
        pool: ExecutorService? = null,
    ): Merged {
        require(frames.isNotEmpty())
        val ref = frames.first()
        val started = System.currentTimeMillis()
        val refGrey = ref.grey()
        val usable = frames.filter { it.width == ref.width && it.height == ref.height && it.cfa.contentEquals(ref.cfa) }
        val others = usable.drop(1)
        val fields: List<OffsetField> = if (pool == null || others.size < 2) {
            others.map { BurstAlign.align(refGrey, it.grey(), ref.quadWidth, ref.quadHeight, noise) }
        } else {
            others.map { f -> pool.submit(Callable { BurstAlign.align(refGrey, f.grey(), ref.quadWidth, ref.quadHeight, noise) }) }.map { it.get() }
        }
        val aligned = System.currentTimeMillis()
        val judged = if (pool == null || others.size < 2) {
            others.indices.map { Robustness.of(ref, others[it], fields[it], noise, robustTuning) }
        } else {
            others.indices.map { i -> pool.submit(Callable { Robustness.of(ref, others[i], fields[i], noise, robustTuning) }) }.map { it.get() }
        }
        val robustAt = System.currentTimeMillis()
        val meanRobust = if (judged.isEmpty()) 0f else judged.map { it.second }.average().toFloat()
        val cover = coverage(fields, ref.width, ref.height)
        val reason = when {
            scale <= 1f -> null
            usable.size < MIN_FRAMES -> "only ${usable.size} frames"
            meanRobust < MIN_ROBUSTNESS -> "the frames moved too much to line up"
            cover > MAX_COVER -> "the camera hardly moved between frames"
            else -> null
        }
        val used = if (reason == null) scale else 1f
        val merge = KernelMerge(usable, listOf<OffsetField?>(null) + fields, listOf<ByteArray?>(null) + judged.map { it.first }, noise, used, tuning)
        return Merged(merge, usable.size, meanRobust, cover, aligned - started, robustAt - aligned, reason)
    }

    /**
     * How well the frames' positions modulo the 2x2 Bayer cell cover it, median over tiles: the
     * largest toroidal distance from a probe point of the cell to the nearest frame (the reference
     * sits at 0, 0). Eight frames spread at random give about 0.5-0.7; a tripod burst gives 1.41.
     */
    fun coverage(fields: List<OffsetField>, width: Int, height: Int): Float {
        if (fields.isEmpty()) return sqrt(2f)
        val tiles = fields.first()
        val radii = mutableListOf<Float>()
        val px = FloatArray(fields.size + 1)
        val py = FloatArray(fields.size + 1)
        for (ty in 0 until tiles.tilesY) for (tx in 0 until tiles.tilesX) {
            val x = (tx + HALF) * tiles.tileSize
            val y = (ty + HALF) * tiles.tileSize
            if (x >= width || y >= height) continue
            px[0] = 0f
            py[0] = 0f
            for ((i, f) in fields.withIndex()) {
                px[i + 1] = mod2(f.dxAt(x, y))
                py[i + 1] = mod2(f.dyAt(x, y))
            }
            var worst = 0f
            for (j in 0 until PROBES) for (i in 0 until PROBES) {
                val qx = (i + HALF) * CELL / PROBES
                val qy = (j + HALF) * CELL / PROBES
                var nearest = Float.MAX_VALUE
                for (k in px.indices) {
                    val dx = torus(qx - px[k])
                    val dy = torus(qy - py[k])
                    nearest = min(nearest, dx * dx + dy * dy)
                }
                worst = max(worst, nearest)
            }
            radii += sqrt(worst)
        }
        if (radii.isEmpty()) return sqrt(2f)
        radii.sort()
        return radii[radii.size / 2]
    }

    private fun mod2(v: Float): Float = ((v % CELL) + CELL) % CELL

    private fun torus(d: Float): Float {
        val a = kotlin.math.abs(d) % CELL
        return min(a, CELL - a)
    }

    /** A developed super-resolution photo and what went into it. */
    class Developed(val photo: RawDevelop.Result, val merged: Merged, val mergeMs: Long, val prepareMs: Long)

    /**
     * Develops a RAW burst: [dngs] load each frame's file (the first is the reference); frames that
     * are missing, of another size or not plain Bayer are left out. Null when the reference can't be
     * developed at all. [scale] 1 merges at the lens's own size.
     */
    fun develop(
        dngs: List<() -> ByteArray?>,
        settings: RawDevelop.Settings = RawDevelop.Settings(),
        scale: Float = SCALE,
        pool: ExecutorService? = null,
        tuning: KernelMerge.Tuning = KernelMerge.Tuning.DEFAULT,
    ): Developed? {
        val started = System.currentTimeMillis()
        val refDng = dngs.firstOrNull()?.invoke()?.let(RawDng::parse) ?: return null
        val prepared = RawDevelop.prepare(refDng, settings, smooth = false) ?: return null
        val frames = mutableListOf(BurstFrame.of(prepared.width, prepared.height, prepared.cfa, prepared.mosaic))
        for (load in dngs.drop(1)) {
            val dng = load()?.let(RawDng::parse) ?: continue
            if (dng.width != refDng.width || dng.height != refDng.height || !dng.colour.cfa.contentEquals(refDng.colour.cfa)) continue
            val p = RawDevelop.prepare(dng, settings, neutral = prepared.neutral, smooth = false) ?: continue
            frames += BurstFrame.of(p.width, p.height, p.cfa, p.mosaic)
        }
        val noise = prepared.denoise ?: RawDenoise.of(prepared.mosaic, prepared.width, prepared.height, prepared.cfa, refDng.noiseProfile)
        val o = noise.sigma(0f) * noise.sigma(0f)
        val s = max(0f, noise.sigma(1f) * noise.sigma(1f) - o)
        val preparedAt = System.currentTimeMillis()
        val merged = merge(frames, BurstNoise.of(s.toDouble(), o.toDouble(), prepared.neutral), scale, tuning, pool = pool)
        val source = StripSource(merged.merge, pool)
        // The merge sharpened brightness itself, clamped to its neighbourhood: no second sharpening on top.
        val photo = RawDevelop.finish(prepared, settings.copy(sharpen = 0f), merged.merge.outWidth, merged.merge.outHeight, source)
        val done = System.currentTimeMillis()
        return Developed(photo, merged, done - preparedAt, preparedAt - started)
    }

    /** The merge's rows, made a strip at a time as the developer reads them top to bottom. */
    internal class StripSource(private val merge: KernelMerge, private val pool: ExecutorService?) : RawDevelop.PixelSource {
        private val rows = STRIP_ROWS
        private val buffer = FloatArray(rows * merge.outWidth * 3)
        private var start = -1

        override fun read(x: Int, y: Int, out: FloatArray) {
            if (start < 0 || y < start || y >= start + rows) {
                start = y - y % rows
                merge.rows(start, min(merge.outHeight, start + rows), buffer, pool)
            }
            val i = 3 * ((y - start) * merge.outWidth + x)
            out[0] = buffer[i]
            out[1] = buffer[i + 1]
            out[2] = buffer[i + 2]
        }
    }

}
