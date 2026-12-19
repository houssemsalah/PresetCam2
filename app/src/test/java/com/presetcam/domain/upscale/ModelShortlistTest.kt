package com.presetcam.domain.upscale

import com.presetcam.domain.ai.CommercialLicence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelShortlistTest {
    @Test
    fun everyCandidateHasALicencePresetCamMayShip() {
        ModelShortlist.entries.filter { it.status != ShortlistStatus.REJECTED }.forEach {
            assertNotNull(it.id, it.licence)
            assertTrue(it.id, it.licence in CommercialLicence.entries)
        }
    }

    @Test
    fun idsAreUniqueAndSourcesAreGithubPages() {
        val ids = ModelShortlist.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        ModelShortlist.entries.forEach { assertTrue(it.source, it.source.startsWith("https://github.com/")) }
    }

    @Test
    fun theFailingDenoiseModelIsRejectedAndReplaced() {
        assertEquals(ShortlistStatus.REJECTED, ModelShortlist.entries.single { it.id == "scunet-real-denoise" }.status)
        assertEquals("nafnet-sidd-denoise", ModelShortlist.firstChoice.getValue(RepairKind.DENOISE).id)
    }

    @Test
    fun thereIsAFirstChoiceForDenoiseDeblurAndUpscale() {
        listOf(RepairKind.DENOISE, RepairKind.DEBLUR, RepairKind.UPSCALE).forEach { assertTrue(it.name, it in ModelShortlist.firstChoice) }
    }
}
