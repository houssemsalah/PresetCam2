package com.presetcam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** manifest-v3.json as published on the "models" release: native Real-ESRGAN 2x and 4x, every app check passed. */
class PublishedManifestV3Test {
    private val text: String = requireNotNull(javaClass.getResource("/models/published-manifest-v3.json")).readText()

    @Test
    fun everyPublishedModelIsAcceptedWithOneModelPerTask() {
        val check = ModelManifestReader.parse(text)
        assertTrue("rejected: ${check.rejected}", check.rejected.isEmpty())
        val byTask = check.accepted.groupBy { it.spec.task }
        assertEquals(
            setOf(ModelTask.DENOISE, ModelTask.SUPER_RESOLUTION_2X, ModelTask.SUPER_RESOLUTION_4X, ModelTask.INPAINT),
            byTask.keys,
        )
        byTask.values.forEach { assertEquals(1, it.size) }
        check.accepted.forEach { assertEquals("litert-1.4.0", it.spec.runtime) }
    }

    @Test
    fun upscalersAreTheNativeRealEsrganModels() {
        val accepted = ModelManifestReader.parse(text).accepted
        val x2 = accepted.single { it.spec.task == ModelTask.SUPER_RESOLUTION_2X }
        val x4 = accepted.single { it.spec.task == ModelTask.SUPER_RESOLUTION_4X }
        assertEquals("realesr-x2plus", x2.spec.id)
        assertEquals(2, x2.scale)
        assertEquals(256, x2.spec.tile)
        assertEquals("realesr-x4plus", x4.spec.id)
        assertEquals(4, x4.scale)
        assertEquals(128, x4.spec.tile)
        listOf(x2, x4).forEach { assertEquals("BSD-3-Clause", it.spec.licence) }
    }
}
