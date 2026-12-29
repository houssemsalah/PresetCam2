package com.presetcam.domain.raw.superres

import com.presetcam.domain.raw.RawDevelop
import com.presetcam.domain.raw.RawDng
import com.presetcam.domain.stack.SuperResGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * The super-resolution's parts, each on the chart burst where the answer is known: the aligner
 * against the hand's true motion, the robustness map against a static scene and a moving object,
 * and the merge's own gates (tripod, too few frames, ghosts).
 */
class SuperResPartsTest {
    private fun frames(lab: ChartLab, dngs: List<ByteArray> = lab.dngs): List<BurstFrame> {
        val ref = requireNotNull(RawDevelop.prepare(requireNotNull(RawDng.parse(dngs[0])), lab.settings, smooth = false))
        return dngs.mapIndexed { n, bytes ->
            val p = if (n == 0) ref else requireNotNull(RawDevelop.prepare(requireNotNull(RawDng.parse(bytes)), lab.settings, neutral = ref.neutral, smooth = false))
            BurstFrame.of(p.width, p.height, p.cfa, p.mosaic)
        }
    }

    /** Worst and RMS distance (photosites) between the aligner's offsets and the hand's true motion, over all tiles. */
    private fun alignmentError(lab: ChartLab): Pair<Double, Double> {
        val burst = frames(lab)
        val ref = burst.first()
        val refGrey = ref.grey()
        val p0 = lab.poses[0]
        var worst = 0.0
        var sum = 0.0
        var count = 0
        for (n in 1 until burst.size) {
            val field = BurstAlign.align(refGrey, burst[n].grey(), ref.quadWidth, ref.quadHeight, lab.noise)
            val pn = lab.poses[n]
            for (ty in 0 until field.tilesY) for (tx in 0 until field.tilesX) {
                val x = ((tx + 0.5) * field.tileSize).coerceAtMost(ref.width - 1.0)
                val y = ((ty + 0.5) * field.tileSize).coerceAtMost(ref.height - 1.0)
                val sx = p0.sceneX(x, y)
                val sy = p0.sceneY(x, y)
                val tdx = pn.frameX(sx, sy) - x
                val tdy = pn.frameY(sx, sy) - y
                val e = hypot(field.dxAt(x.toFloat(), y.toFloat()) - tdx, field.dyAt(x.toFloat(), y.toFloat()) - tdy)
                worst = max(worst, e)
                sum += e * e
                count++
            }
        }
        return worst to sqrt(sum / count)
    }

    @Test
    fun theAlignerFindsTheHandsMotionToAFewHundredthsOfAPhotosite() {
        // The chart's star and text are periodic: the old tile search locked onto false matches up to
        // 6.9 photosites away, and per-tile refinement followed interpolation error by 0.5-1.4.
        val (worst, rms) = alignmentError(ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, seed = 1L))
        assertTrue("alignment RMS $rms photosites", rms <= 0.06)
        assertTrue("worst tile $worst photosites", worst <= 0.15)
    }

    @Test
    fun theAlignerFollowsAStrongShakeAndRoll() {
        // A lens without stabilisation: 2.5 photosites per frame and a visible roll, so the burst
        // spans several photosites and the coarse search has to find it.
        val lab = ChartLab(SuperResGate.Lens.ULTRA_WIDE, ABERRATION_UM, shakePx = 2.5, rollDegrees = 0.08, frames = 5, seed = 2L)
        val span = lab.poses.maxOf { hypot(it.dx - lab.poses[0].dx, it.dy - lab.poses[0].dy) }
        assertTrue("the burst should move several photosites, moved $span", span > 3.0)
        val (worst, rms) = alignmentError(lab)
        assertTrue("alignment RMS $rms photosites", rms <= 0.08)
        assertTrue("worst tile $worst photosites", worst <= 0.2)
    }

    @Test
    fun aStaticSceneIsKeptAlmostEverywhere() {
        // Red and blue noise in balanced units was once taken for green's, and a long edge's
        // interpolated window reached a quad past the reference's: a still chart kept about half its
        // frames' light.
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, seed = 3L)
        val burst = frames(lab)
        val ref = burst.first()
        val refGrey = ref.grey()
        for (n in 1 until burst.size) {
            val field = BurstAlign.align(refGrey, burst[n].grey(), ref.quadWidth, ref.quadHeight, lab.noise)
            val (_, mean) = Robustness.of(ref, burst[n], field, lab.noise)
            assertTrue("frame $n kept $mean", mean >= 0.85f)
        }
    }

    @Test
    fun aMovingObjectIsRejectedWhereItIsAndOnlyThere() {
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, frames = 3, seed = 4L)
        val dngs = listOf(lab.dng(0), lab.dng(1), lab.dng(2, ::disc))
        val burst = frames(lab, dngs)
        val ref = burst.first()
        val refGrey = ref.grey()
        val field = BurstAlign.align(refGrey, burst[2].grey(), ref.quadWidth, ref.quadHeight, lab.noise)
        val (map, _) = Robustness.of(ref, burst[2], field, lab.noise)
        val clean = Robustness.of(ref, burst[1], BurstAlign.align(refGrey, burst[1].grey(), ref.quadWidth, ref.quadHeight, lab.noise), lab.noise).first
        fun at(m: ByteArray, sx: Double, sy: Double): Float {
            val qx = ((sx - lab.poses[0].dx) / 2).toInt()
            val qy = ((sy - lab.poses[0].dy) / 2).toInt()
            return (m[qy * ref.quadWidth + qx].toInt() and 0xFF) / 255f
        }
        assertTrue("inside the object ${at(map, DISC_X, DISC_Y)}", at(map, DISC_X, DISC_Y) <= 0.1f)
        assertTrue("clean frame there ${at(clean, DISC_X, DISC_Y)}", at(clean, DISC_X, DISC_Y) >= 0.8f)
        // Away from the object (the star, the edges, the text) the moving frame is still used.
        for ((sx, sy) in listOf(68.0 to 68.0, 196.0 to 62.0, 120.0 to 165.0)) {
            assertTrue("away from the object at $sx,$sy: ${at(map, sx, sy)}", at(map, sx, sy) >= 0.7f)
        }
    }

    @Test
    fun aMovingObjectLeavesNoGhostInTheMerge() {
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, seed = 2L)
        val clean = requireNotNull(RawSuperRes.develop(lab.dngs.map { b -> { b } }, lab.settings))
        // The object passes through half the burst, never in the reference.
        val ghosted = lab.dngs.mapIndexed { n, b -> if (n >= lab.frames / 2) lab.dng(n, ::disc) else b }
        val moved = requireNotNull(RawSuperRes.develop(ghosted.map { b -> { b } }, lab.settings))
        assertNull(clean.merged.nativeReason)
        assertNull(moved.merged.nativeReason)
        val scale = clean.merged.scale.toDouble()
        val x = ((DISC_X - lab.poses[0].dx + 0.5) * scale).toInt()
        val y = ((DISC_Y - lab.poses[0].dy + 0.5) * scale).toInt()
        val w = clean.photo.width
        var worst = 0
        for (dy in -3..3) for (dx in -3..3) {
            val a = clean.photo.argb[(y + dy) * w + x + dx]
            val b = moved.photo.argb[(y + dy) * w + x + dx]
            for (shift in intArrayOf(0, 8, 16)) worst = max(worst, abs(((a shr shift) and 0xFF) - ((b shr shift) and 0xFF)))
        }
        // Half the frames' light averaged in would lift the flat grey by about 50 codes.
        assertTrue("the object shows through by $worst codes", worst <= 8)
    }

    @Test
    fun aTripodBurstIsNotEnlarged() {
        // Every frame on the same Bayer phase: nothing to recover, so no upscale passed off as detail.
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, shakePx = 0.0, rollDegrees = 0.0, frames = 6, seed = 6L)
        val merged = RawSuperRes.merge(frames(lab), lab.noise)
        assertEquals(1f, merged.scale)
        assertEquals("the camera hardly moved between frames", merged.nativeReason)
        assertTrue("cover ${merged.cover}", merged.cover > RawSuperRes.MAX_COVER)
    }

    @Test
    fun tooFewFramesAreNotEnlarged() {
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, frames = 3, seed = 8L)
        val merged = RawSuperRes.merge(frames(lab), lab.noise)
        assertEquals(1f, merged.scale)
        assertEquals("only 3 frames", merged.nativeReason)
    }

    @Test
    fun aHandheldBurstIsEnlarged() {
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, seed = 1L)
        val merged = RawSuperRes.merge(frames(lab), lab.noise)
        assertNull(merged.nativeReason)
        assertEquals(RawSuperRes.SCALE, merged.scale)
        assertTrue("robustness ${merged.meanRobustness}", merged.meanRobustness >= 0.75f)
    }

    @Test
    fun noiseIsModelledPerColourInBalancedUnits() {
        // Balancing divides a colour's raw signal by its gain: its shot-noise slope by the gain and its
        // read noise by the gain squared, so red and blue are noisier than green at the same level.
        val noise = BurstNoise.of(6e-5, 2e-6, doubleArrayOf(0.5, 1.0, 0.65))
        assertEquals(6e-5 / 0.5 * 0.4 + 2e-6 / 0.25, noise.variance(0, 0.4f).toDouble(), 1e-9)
        assertEquals(6e-5 * 0.4 + 2e-6, noise.variance(1, 0.4f).toDouble(), 1e-9)
        assertTrue(noise.variance(2, 0.4f) > noise.variance(1, 0.4f))
        val grey = (noise.variance(0, 0.4f) + 2 * noise.variance(1, 0.4f) + noise.variance(2, 0.4f)) / 16f
        assertEquals(grey, noise.grey(0.4f), 1e-12f)
        assertEquals(0f, BurstNoise.NONE.variance(1, 0.5f), 0f)
    }

    @Test
    fun theFrameStoreKeepsTheMosaicToASixteenthOfACode() {
        val mosaic = floatArrayOf(-0.1f, 0f, 0.25f, 0.5f, 1f, 1.9f, 0.3333f, 0.0001f)
        val frame = BurstFrame.of(4, 2, intArrayOf(0, 1, 1, 2), mosaic)
        for (i in mosaic.indices) assertEquals(mosaic[i], frame.atIndex(i), 1f / 8192f)
        assertNotNull(frame.grey())
    }

    private fun disc(sx: Double, sy: Double): Float? = if (hypot(sx - DISC_X, sy - DISC_Y) <= DISC_R) DISC_LIGHT else null

    private companion object {
        const val ABERRATION_UM = 0.7
        // On the flat grey patch, clear of the chart's detail.
        const val DISC_X = 267.0
        const val DISC_Y = 62.0
        const val DISC_R = 11.0
        const val DISC_LIGHT = 0.9f
    }
}
