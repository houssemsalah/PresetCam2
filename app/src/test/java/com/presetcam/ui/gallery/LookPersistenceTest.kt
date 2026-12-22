package com.presetcam.ui.gallery

import com.presetcam.domain.Look
import com.presetcam.domain.develop.PhotoDocument
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The swiped look and its strength are kept with the photo's edits (UX analysis §B8). */
class LookPersistenceTest {
    /** The same settings as EditStore. */
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    @Test
    fun `look and strength survive a round trip`() {
        val doc = PhotoDocument().withLook(Look.WARM_FILM, 0.6f)
        val back = json.decodeFromString(PhotoDocument.serializer(), json.encodeToString(PhotoDocument.serializer(), doc))
        assertEquals(Look.WARM_FILM, back.look)
        assertEquals(0.6f, back.lookStrength, 0f)
        assertEquals(doc, back)
    }

    @Test
    fun `strength is clamped to 0 to 100 percent`() {
        assertEquals(1f, PhotoDocument().withLook(Look.RICH, 1.4f).lookStrength, 0f)
        assertEquals(0f, PhotoDocument().withLook(Look.RICH, -1f).lookStrength, 0f)
        assertEquals(1f, PhotoDocument().withLook(Look.RICH, Float.NaN).lookStrength, 0f)
    }

    @Test
    fun `files written before looks were kept still read`() {
        val old = json.encodeToString(PhotoDocument.serializer(), PhotoDocument())
        val back = json.decodeFromString(PhotoDocument.serializer(), old)
        assertNull(back.look)
        assertEquals(1f, back.lookStrength, 0f)
        // And a document with no look writes no look fields at all.
        assertEquals(false, old.contains("look"))
    }

    @Test
    fun `forgetting the look clears it`() {
        val doc = PhotoDocument().withLook(Look.COOL, 0.5f).withLook(null, 1f)
        assertNull(doc.look)
    }
}
