package com.presetcam.domain.develop

import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.edit.ToolMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditClipboardTest {
    private val warm = DevelopSettings.DEFAULT.with(mapOf(DevelopParam.EXPOSURE to 0.4f, DevelopParam.TEMPERATURE to 20f))
    private val smooth = EditStep(EditTool.SKIN_SMOOTH, 55, mode = ToolMode.AUTO)
    private val brushed = EditStep(
        EditTool.SKIN_SMOOTH,
        55,
        mode = ToolMode.MANUAL,
        strokes = listOf(Stroke(listOf(BrushPoint(10f, 10f), BrushPoint(20f, 20f)), 8f)),
    )

    @Test
    fun anUneditedPhotoHasNothingToCopy() {
        assertNull(EditClipboard.copyOf(EditState()))
    }

    @Test
    fun slidersAndAutomaticToolsTravelButBrushWorkDoesNot() {
        val copied = EditClipboard.copyOf(EditState(settings = warm, steps = listOf(smooth, brushed)))!!
        assertEquals(warm, copied.settings)
        assertEquals(listOf(smooth), copied.steps)
        assertEquals("Sliders and 1 tool", copied.summary)
    }

    @Test
    fun onlyBrushWorkIsNothingToCopy() {
        assertNull(EditClipboard.copyOf(EditState(steps = listOf(brushed))))
    }

    @Test
    fun pastingKeepsThePhotosOwnCropAndBrushWork() {
        val crop = GeometrySettings.NONE.copy(quarterTurns = 1)
        val target = EditState(steps = listOf(brushed), geometry = crop)
        val pasted = EditClipboard.paste(target, CopiedEdits(warm, listOf(smooth)))
        assertEquals(warm, pasted.settings)
        assertEquals(listOf(brushed, smooth), pasted.steps)
        assertEquals(crop, pasted.geometry)
    }

    @Test
    fun pastingTwiceDoesNotDoubleATool() {
        val once = EditClipboard.paste(EditState(), CopiedEdits(warm, listOf(smooth)))
        val twice = EditClipboard.paste(once, CopiedEdits(warm, listOf(smooth)))
        assertEquals(listOf(smooth), twice.steps)
    }
}
