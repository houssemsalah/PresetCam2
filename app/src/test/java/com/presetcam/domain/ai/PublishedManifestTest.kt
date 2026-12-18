package com.presetcam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The manifest published on the "models" release must pass every check the app makes. */
class PublishedManifestTest {
    private val text: String = requireNotNull(javaClass.getResource("/models/published-manifest.json")).readText()

    @Test
    fun everyPublishedModelIsAccepted() {
        val check = ModelManifestReader.parse(text)
        assertTrue("rejected: ${check.rejected}", check.rejected.isEmpty())
        val tasks = check.accepted.map { it.spec.task }.toSet()
        assertTrue(ModelTask.DENOISE in tasks)
        assertTrue(ModelTask.SUPER_RESOLUTION_2X in tasks)
        check.accepted.forEach { assertTrue("${it.spec.id} keeps a core", it.core >= 128) }
        assertEquals(2, check.accepted.first { it.spec.task == ModelTask.SUPER_RESOLUTION_2X }.scale)
    }
}
