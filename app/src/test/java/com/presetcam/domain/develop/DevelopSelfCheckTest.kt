package com.presetcam.domain.develop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevelopSelfCheckTest {

    @Test
    fun everySliderIsCheckedOnTheGpuAtStartUp() {
        // R-036: a slider no case moves is a stage a driver bug could break unseen.
        val cases = listOf(DevelopSelfCheck.settings) + DevelopSelfCheck.extraCases.map { it.second }
        val unchecked = DevelopParam.entries.filter { p ->
            !p.name.startsWith("MIX_") && cases.none { it.values.containsKey(p) }
        }
        assertTrue("Not moved by any start-up case: $unchecked", unchecked.isEmpty())
    }

    @Test
    fun eachExtraCaseChangesThePicture() {
        val analysis = DevelopSelfCheck.analysis()
        val plain = DevelopSelfCheck.reference(analysis, DevelopSettings())
        for ((name, settings) in DevelopSelfCheck.extraCases) {
            val r = DevelopSelfCheck.compare(plain, DevelopSelfCheck.reference(analysis, settings))
            assertFalse("$name leaves the test picture as it is", r.passed)
        }
    }
}
