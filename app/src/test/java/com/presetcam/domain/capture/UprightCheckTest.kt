package com.presetcam.domain.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class UprightCheckTest {

    @Test
    fun `a right report is kept`() {
        assertEquals(90, UprightCheck.rotation(90, 4000, 3000, 90, heldUpright = true))
        assertEquals(0, UprightCheck.rotation(0, 4000, 3000, 0, heldUpright = false))
    }

    @Test
    fun `sensor pixels reported as upright are turned the expected way`() {
        // The S25 Ultra case: landscape sensor pixels, rotation 0, phone held upright.
        assertEquals(90, UprightCheck.rotation(0, 4000, 3000, 90, heldUpright = true))
        assertEquals(270, UprightCheck.rotation(0, 4000, 3000, 270, heldUpright = true))
    }

    @Test
    fun `pixels already turned by the camera are not turned again`() {
        assertEquals(0, UprightCheck.rotation(90, 3000, 4000, 90, heldUpright = true))
    }

    @Test
    fun `a phone held sideways keeps a landscape photo`() {
        assertEquals(0, UprightCheck.rotation(90, 4000, 3000, 0, heldUpright = false))
        assertEquals(180, UprightCheck.rotation(180, 4000, 3000, 0, heldUpright = false))
    }

    @Test
    fun `square photos and unknown expectations keep the report`() {
        assertEquals(90, UprightCheck.rotation(90, 3000, 3000, 0, heldUpright = true))
        assertEquals(0, UprightCheck.rotation(0, 4000, 3000, null, heldUpright = true))
    }
}
