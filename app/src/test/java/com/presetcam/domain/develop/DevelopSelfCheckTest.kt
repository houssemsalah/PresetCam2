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

    @Test
    fun theDeblockCaseSmoothsItsSkyAndLeavesItsStripes() {
        // The GPU's pass 0 is only checked if the case gives it work: the grid must change the sky.
        val analysis = DevelopSelfCheck.deblockAnalysis()
        val smoothed = DevelopSelfCheck.deblockReference(analysis)
        val plain = DevelopSelfCheck.deblockReference(analysis, blocks = false)
        val w = DevelopSelfCheck.WIDTH
        var skyMoved = 0
        var stripesMoved = 0
        for (i in smoothed.indices) if (smoothed[i] != plain[i]) if (i / w < 56) skyMoved++ else stripesMoved++
        assertTrue("sky pixels moved: $skyMoved", skyMoved > 56 * w / 3)
        assertTrue("stripe pixels moved: $stripesMoved", stripesMoved <= w)
    }
}
