package com.presetcam.domain.develop

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditPasteTest {

    private val source = DevelopSettings()
        .with(DevelopParam.EXPOSURE, 0.5f)
        .with(DevelopParam.CONTRAST, 20f)
        .with(DevelopParam.TEMPERATURE, 15f)
        .with(DevelopParam.VIBRANCE, 25f)
        .with(Profile.LANDSCAPE)

    @Test
    fun copyTakesOnlyTheGroupsThatChanged() {
        val copied = EditPaste.copy(source)
        assertEquals(setOf(DevelopGroup.LIGHT, DevelopGroup.COLOR), copied.groups)
        assertEquals("Light, Colour", copied.label)
    }

    @Test
    fun pasteReplacesTheCopiedGroupsAndKeepsTheRest() {
        val target = DevelopSettings()
            .with(DevelopParam.EXPOSURE, -1f)
            .with(DevelopParam.HIGHLIGHTS, -40f)
            .with(DevelopParam.SHARPENING, 70f)
        val out = EditPaste.apply(target, EditPaste.copy(source))
        assertEquals(0.5f, out[DevelopParam.EXPOSURE])
        // Highlights belongs to Light, which was copied whole: it goes back to the copy's value.
        assertEquals(DevelopParam.HIGHLIGHTS.default, out[DevelopParam.HIGHLIGHTS])
        // Detail was not copied, so the target's sharpening stays.
        assertEquals(70f, out[DevelopParam.SHARPENING])
        assertEquals(Profile.LANDSCAPE, out.profile)
        assertEquals(15f, out[DevelopParam.TEMPERATURE])
    }

    @Test
    fun whiteBalanceCanStayWithEachPhoto() {
        val target = DevelopSettings().with(DevelopParam.TEMPERATURE, -30f)
        val out = EditPaste.apply(target, EditPaste.copy(source, whiteBalance = false))
        assertEquals(-30f, out[DevelopParam.TEMPERATURE])
        assertEquals(25f, out[DevelopParam.VIBRANCE])
    }

    @Test
    fun copiedEditsSurviveARestart() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
        val copied = EditPaste.copy(source, at = 42L)
        val back = json.decodeFromString(CopiedEdits.serializer(), json.encodeToString(CopiedEdits.serializer(), copied))
        assertEquals(copied, back)
        assertTrue(!back.isEmpty)
    }
}
