package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec B-04: every hue-shifting look protects skin, or says on record why it does not. */
class LookSkinRuleTest {
    @Test
    fun `every hue-shifting look keeps skin protection of at least the minimum or is a listed exception`() {
        assertEquals(emptyList<Look>(), LookSkinRule.violations())
    }

    @Test
    fun `every exception is a real recipe below the minimum, with a reason`() {
        LookSkinRule.exceptions.forEach { (look, reason) ->
            val recipe = LookRecipes.of(look)
            requireNotNull(recipe) { "$look has no recipe" }
            assertTrue("$look is listed but already meets the rule", recipe.skin < LookSkinRule.MIN_WHEN_HUE_SHIFTS)
            assertTrue("$look needs a reason", reason.isNotBlank())
        }
    }

    @Test
    fun `flat and black and white looks turn no hue`() {
        assertFalse(requireNotNull(LookRecipes.of(Look.FLAT_LOG)).shiftsHue)
        assertFalse(requireNotNull(LookRecipes.of(Look.MONO_RED)).shiftsHue)
        assertFalse(requireNotNull(LookRecipes.of(Look.TONED_MONO)).shiftsHue)
        assertTrue(requireNotNull(LookRecipes.of(Look.WARM_FILM)).shiftsHue)
    }
}
