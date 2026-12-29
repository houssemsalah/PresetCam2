package com.presetcam.domain.raw.superres

import com.presetcam.domain.stack.SuperResGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The image reviewer's super-resolution bar (IQ3, baseline 1.23.24), measured on [ChartLab]'s
 * synthetic handheld bursts of [ChartScene] through each S25 Ultra lens, and kept equal to
 * [SuperResGate.PASSED]: a lens is enlarged only if every part holds on every hand-shake draw.
 *
 * Against the lens's own photo enlarged by Lanczos-3 ("lanczos"), at the same output size:
 * - MTF50 (slanted edge) at least [MTF_GAIN] higher, both without sharpening (what the sensor and
 *   the merge actually captured: MTF50 rises with any sharpening, so a sharpened comparison would
 *   reward halos; the shipped photos are held to no-halo checks below instead);
 * - the Siemens star resolved further, unsharpened and as shipped;
 * - closer to the reference (the chart through the same lens, recorded noise-free on the finer
 *   grid) than the upscale, unsharpened and as shipped;
 * - text: a smaller line read than the upscale reads, and no line read worse;
 * - as shipped, no more overshoot, flat-patch noise or false colour than the shipped upscale.
 * The merge must also have chosen to enlarge (its own gates, [RawSuperRes]).
 */
class SuperResChartTest {
    private class Judged(val passes: Boolean, val failures: List<String>, val table: String)

    private fun judge(lens: SuperResGate.Lens, seed: Long): Judged {
        val lab = ChartLab(lens, ABERRATION_UM, seed = seed)
        val scale = RawSuperRes.SCALE.toDouble()
        val truth = lab.truth(scale)
        val lanczos0 = ChartMetrics.report(lab.lanczos(scale, sharpened = false), lab, truth)
        val lanczos = ChartMetrics.report(lab.lanczos(scale), lab, truth)
        val (image0, developed) = lab.merge(tuning = KernelMerge.Tuning.DEFAULT.copy(sharpen = 0f))
        val failures = mutableListOf<String>()
        if (developed.merged.nativeReason != null) {
            failures += "kept at the lens's size: ${developed.merged.nativeReason}"
            return Judged(false, failures, "$lens seed $seed: ${failures.single()}")
        }
        val merge0 = ChartMetrics.report(image0, lab, truth)
        val merge = ChartMetrics.report(lab.merge().first, lab, truth)
        fun check(ok: Boolean, what: String) {
            if (!ok) failures += what
        }
        check(merge0.edge.mtf50 >= MTF_GAIN * lanczos0.edge.mtf50, "MTF50 %.4f < %.2f x %.4f".format(merge0.edge.mtf50, MTF_GAIN, lanczos0.edge.mtf50))
        check(merge0.star.limit > lanczos0.star.limit && merge.star.limit > lanczos.star.limit, "star %.4f/%.4f not beyond %.4f/%.4f".format(merge0.star.limit, merge.star.limit, lanczos0.star.limit, lanczos.star.limit))
        check(merge0.fidelity.rms < lanczos0.fidelity.rms && merge.fidelity.rms < lanczos.fidelity.rms, "error %.4f/%.4f not below %.4f/%.4f".format(merge0.fidelity.rms, merge.fidelity.rms, lanczos0.fidelity.rms, lanczos.fidelity.rms))
        check(merge.text.smallestReadable < lanczos.text.smallestReadable, "smallest text read %.1f, upscale %.1f".format(merge.text.smallestReadable, lanczos.text.smallestReadable))
        for ((size, accuracy) in lanczos.text.accuracy) check((merge.text.accuracy[size] ?: 0.0) >= accuracy, "text %.1f read worse".format(size))
        check(merge.edge.overshoot <= lanczos.edge.overshoot, "overshoot %.3f > %.3f".format(merge.edge.overshoot, lanczos.edge.overshoot))
        check(merge.flatNoise <= lanczos.flatNoise, "flat noise %.4f > %.4f".format(merge.flatNoise, lanczos.flatNoise))
        check(merge.star.falseColour <= lanczos.star.falseColour, "false colour %.3f > %.3f".format(merge.star.falseColour, lanczos.star.falseColour))
        fun row(name: String, r: ChartMetrics.Report) = "  %-9s MTF50 %.3f  overshoot %.3f  star %.3f  false colour %.3f  error %.4f  smallest text %.1f  flat noise %.4f".format(
            name, r.edge.mtf50, r.edge.overshoot, r.star.limit, r.star.falseColour, r.fidelity.rms, r.text.smallestReadable, r.flatNoise,
        )
        val table = buildString {
            appendLine("$lens seed $seed (lens blur %.2f photosites, robustness %.2f, cover %.2f):".format(lab.psfSigma, developed.merged.meanRobustness, developed.merged.cover))
            appendLine(row("lanczos0", lanczos0))
            appendLine(row("merge0", merge0))
            appendLine(row("lanczos", lanczos))
            appendLine(row("merge", merge))
            append("  ").append(if (failures.isEmpty()) "passes" else failures.joinToString("; "))
        }
        return Judged(failures.isEmpty(), failures, table)
    }

    /** A lens passes only when every hand-shake draw passes; the first failing draw settles it. */
    private fun verdict(lens: SuperResGate.Lens): Boolean {
        for (seed in SEEDS) {
            val judged = judge(lens, seed)
            println(judged.table)
            if (!judged.passes) return false
        }
        return true
    }

    @Test
    fun theGateListsExactlyTheLensesThatPassTheChart() {
        val passed = SuperResGate.Lens.entries.filter { verdict(it) }.map { it to SuperResGate.Input.RAW }.toSet()
        assertEquals("SuperResGate.PASSED must equal the chart's verdict", passed, SuperResGate.PASSED.filter { it.second == SuperResGate.Input.RAW }.toSet())
    }

    @Test
    fun theOldJpegMergeAddsNoRealDetail() {
        // IQ3: the 25 MP option merged the camera's own (demosaiced, sharpened) JPEGs. On the main
        // lens it resolves the star no further than the Lanczos upscale of one photo.
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM, seed = SEEDS.first())
        val scale = RawSuperRes.SCALE.toDouble()
        val truth = lab.truth(scale)
        val lanczos = ChartMetrics.report(lab.lanczos(scale), lab, truth)
        val jpeg = ChartMetrics.report(lab.jpegMerge(RawSuperRes.SCALE), lab, truth)
        val raw = ChartMetrics.report(lab.merge().first, lab, truth)
        println("JPEG merge: MTF50 %.3f star %.3f error %.4f; Lanczos: MTF50 %.3f star %.3f error %.4f; RAW merge: star %.3f error %.4f".format(
            jpeg.edge.mtf50, jpeg.star.limit, jpeg.fidelity.rms, lanczos.edge.mtf50, lanczos.star.limit, lanczos.fidelity.rms, raw.star.limit, raw.fidelity.rms,
        ))
        assertFalse("the JPEG merge resolves the star further than the upscale", jpeg.star.limit > lanczos.star.limit)
        assertFalse("SuperResGate lists a JPEG input", SuperResGate.PASSED.any { it.second == SuperResGate.Input.JPEG })
        assertTrue("the RAW merge resolves the star further than the JPEG merge", raw.star.limit > jpeg.star.limit)
    }

    @Test
    fun theHarnessMeasuresWhatItShould() {
        // The measurement itself: a finer noise-free sensor resolves more than the lens's own grid,
        // reads all the text, and the reference scores no error against itself.
        val lab = ChartLab(SuperResGate.Lens.MAIN, ABERRATION_UM)
        val fine = lab.truth(RawSuperRes.SCALE.toDouble())
        val own = lab.truth(1.0)
        val fineReport = ChartMetrics.report(fine, lab, fine)
        val ownReport = ChartMetrics.report(own, lab, own)
        assertTrue(fineReport.edge.mtf50 > ownReport.edge.mtf50)
        assertTrue(fineReport.star.limit > ownReport.star.limit)
        assertEquals(0.0, fineReport.fidelity.rms, 1e-6)
        assertEquals(ChartScene.TEXT_SIZES.min(), fineReport.text.smallestReadable, 0.0)
        // A blurrier lens measures blurrier.
        val soft = ChartLab(SuperResGate.Lens.MAIN, 2.0).truth(1.0)
        val softReport = ChartMetrics.report(soft, lab, own)
        assertTrue(softReport.edge.mtf50 < ownReport.edge.mtf50)
        assertTrue(softReport.star.limit < ownReport.star.limit)
        assertTrue(softReport.fidelity.rms > 0.01)
    }

    private companion object {
        /**
         * Lens aberration assumed for every lens, a Gaussian of this sigma at the sensor on top of
         * diffraction: about a quarter of the main camera's 2.4 micrometre photosite. The phone's
         * own chart burst replaces it per lens (docs/design/raw-superres.md, what the phone must show).
         */
        const val ABERRATION_UM = 0.7
        const val MTF_GAIN = 1.15
        val SEEDS = listOf(1L, 2L, 3L)
    }
}
