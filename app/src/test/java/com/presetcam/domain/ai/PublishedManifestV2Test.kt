package com.presetcam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** manifest-v2.json as published on the "models" release, after the runtime load check, must pass every app check. */
class PublishedManifestV2Test {
    private val text: String = requireNotNull(javaClass.getResource("/models/published-manifest-v2.json")).readText()

    @Test
    fun everyPublishedModelIsAcceptedWithOneModelPerTask() {
        val check = ModelManifestReader.parse(text)
        assertTrue("rejected: ${check.rejected}", check.rejected.isEmpty())
        val byTask = check.accepted.groupBy { it.spec.task }
        assertEquals(setOf(ModelTask.DENOISE, ModelTask.SUPER_RESOLUTION_2X, ModelTask.INPAINT), byTask.keys)
        byTask.values.forEach { assertEquals(1, it.size) }
        check.accepted.forEach { assertEquals("litert-1.4.0", it.spec.runtime) }
    }

    @Test
    fun theEraserUsesTheSignedRangeWithNoPadding() {
        val eraser = ModelManifestReader.parse(text).accepted.single { it.spec.task == ModelTask.INPAINT }
        assertEquals(ValueRange.SIGNED, eraser.spec.range)
        assertEquals(0, eraser.spec.pad)
        assertEquals(Inpaint.SIZE, eraser.spec.tile)
    }
}
