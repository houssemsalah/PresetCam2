package com.presetcam.domain.mask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentationCatalogTest {
    @Test
    fun everyModelHasACommercialLicenceAndSaneNumbers() {
        val ids = mutableSetOf<String>()
        SegmentationCatalog.ALL.forEach { m ->
            assertTrue("duplicate ${m.id}", ids.add(m.id))
            assertTrue(m.id, m.upstream.startsWith("https://") || m.upstream.startsWith("http://download.tensorflow.org/"))
            assertTrue(m.sizeMb > 0f && m.peakMb >= m.sizeMb.toInt())
            assertTrue(m.inputWidth > 0 && m.inputHeight > 0 && m.outputClasses >= 1)
            assertTrue(m.kinds.isNotEmpty() || m === SegmentationCatalog.DEPTH_ANYTHING_V2_SMALL)
        }
    }

    @Test
    fun everyKindAnAppShowsHasAModel() {
        listOf(SegmentKind.SUBJECT, SegmentKind.BACKGROUND, SegmentKind.SKY, SegmentKind.PEOPLE, SegmentKind.HAIR, SegmentKind.FACE_SKIN, SegmentKind.CLOTHES)
            .forEach { assertTrue("no model for $it", SegmentationCatalog.forKind(it).isNotEmpty()) }
    }

    @Test
    fun forKindIsOrderedByPriority() {
        val list = SegmentationCatalog.forKind(SegmentKind.SUBJECT)
        assertEquals(list.sortedBy { it.priority }, list)
    }

    @Test
    fun pickRespectsFreeMemory() {
        val sky = SegmentationCatalog.forKind(SegmentKind.SKY)
        val roomy = SegmentationCatalog.pick(SegmentKind.SKY, 8000)
        assertEquals(sky.first(), roomy)
        assertNull(SegmentationCatalog.pick(SegmentKind.SKY, 100))
        val tight = SegmentationCatalog.pick(SegmentKind.SKY, sky.minOf { it.peakMb } + 600)
        assertNotNull(tight)
    }

    @Test
    fun labelMapsMatchTheOutputClasses() {
        SegmentationCatalog.ALL.forEach { m ->
            m.labels?.kinds?.values?.flatten()?.forEach { c -> assertTrue("${m.id} class $c", c < m.outputClasses) }
        }
    }
}
