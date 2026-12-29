package com.presetcam.domain.stack

import com.presetcam.domain.PhysicalLens
import com.presetcam.domain.stack.HiResPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The S25 Ultra's lenses as the phone run reported them: 0.6x, 1x, 3x (2.74) and 5x (5.06). */
class HiResPolicyTest {
    private val wide = PhysicalLens("2", 0.5986f, 13f)
    private val main = PhysicalLens("5", 1f, 23f)
    private val tele3 = PhysicalLens("6", 2.7408f, 69f)
    private val tele5 = PhysicalLens("7", 5.0612f, 115f)

    /**
     * IQ3 (image reviewer, 1.23.24 baseline): the JPEG merge's 25 MP held no more detail than the
     * lens's own 12 MP on 1x, 3x and 5x and added stipple texture. Until a lens's chart test passes
     * ([SuperResGate.PASSED]), its photo is saved at the lens's own size. Before this fix, all four
     * calls below returned HI_RES and the photo was enlarged.
     */
    @Test fun lensesWithoutAPassedChartTestSaveAtTheLensSize() {
        for ((zoom, lens) in listOf(1f to main, 2.7408f to tele3, 3f to tele3, 5f to tele5)) {
            for (raw in listOf(false, true)) {
                val expected = if (SuperResGate.passes(SuperResGate.lensFor(false, lens), if (raw) SuperResGate.Input.RAW else SuperResGate.Input.JPEG)) {
                    Decision.HI_RES
                } else {
                    Decision.NOT_PROVEN
                }
                assertEquals("zoom $zoom raw $raw", expected, HiResPolicy.decide(false, zoom, lens, raw))
            }
        }
    }

    /** The camera's own JPEGs never pass (the merge only splats demosaiced, sharpened frames): no lens is enlarged from them. */
    @Test fun noLensIsEnlargedFromJpegFrames() {
        for (lens in listOf(main, tele3, tele5)) assertEquals(Decision.NOT_PROVEN, HiResPolicy.decide(false, lens.zoomBase, lens, raw = false))
        assertTrue(SuperResGate.PASSED.none { it.second == SuperResGate.Input.JPEG })
    }

    @Test fun eachProfileIsFoundFromTheProbedLens() {
        assertEquals(SuperResGate.Lens.MAIN, SuperResGate.lensFor(false, main))
        assertEquals(SuperResGate.Lens.TELE_3X, SuperResGate.lensFor(false, tele3))
        assertEquals(SuperResGate.Lens.TELE_5X, SuperResGate.lensFor(false, tele5))
        assertEquals(SuperResGate.Lens.ULTRA_WIDE, SuperResGate.lensFor(false, wide))
        assertEquals(SuperResGate.Lens.FRONT, SuperResGate.lensFor(true, null))
        // Another phone's lens (other aperture or RAW size) is not a profile the chart simulated.
        assertEquals(null, SuperResGate.lensFor(false, main.copy(aperture = 1.4f)))
        assertEquals(null, SuperResGate.lensFor(false, main.copy(maxRawSize = com.presetcam.domain.PhotoSize(8160, 6120))))
    }

    @Test fun digitalCropsStayAtTheLensSize() {
        assertEquals(Decision.DIGITAL_CROP, HiResPolicy.decide(false, 2f, main))
        assertEquals(Decision.DIGITAL_CROP, HiResPolicy.decide(false, 10f, tele5))
        assertEquals(Decision.DIGITAL_CROP, HiResPolicy.decide(false, 1.5f, null))
    }

    @Test fun ultraWideAndFrontStayAtTheLensSize() {
        assertEquals(Decision.ULTRA_WIDE, HiResPolicy.decide(false, 0.6f, wide))
        assertEquals(Decision.ULTRA_WIDE, HiResPolicy.decide(false, 0.6f, null))
        assertEquals(Decision.FRONT_CAMERA, HiResPolicy.decide(true, 1f, main))
    }
}
