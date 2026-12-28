package com.presetcam.domain.stack

import com.presetcam.domain.PhysicalLens
import com.presetcam.domain.stack.HiResPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Test

/** The S25 Ultra's lenses as the phone run reported them: 0.6x, 1x, 3x (2.74) and 5x (5.06). */
class HiResPolicyTest {
    private val wide = PhysicalLens("2", 0.5986f, 13f)
    private val main = PhysicalLens("5", 1f, 23f)
    private val tele3 = PhysicalLens("6", 2.7408f, 69f)
    private val tele5 = PhysicalLens("7", 5.0612f, 115f)

    @Test fun mainCameraAtOneTimesGetsHiRes() = assertEquals(Decision.HI_RES, HiResPolicy.decide(false, 1f, main))

    @Test fun eachTelephotoAtItsOwnZoomGetsHiRes() {
        assertEquals(Decision.HI_RES, HiResPolicy.decide(false, 2.7408f, tele3))
        assertEquals(Decision.HI_RES, HiResPolicy.decide(false, 3f, tele3))
        assertEquals(Decision.HI_RES, HiResPolicy.decide(false, 5f, tele5))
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
