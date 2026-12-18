package com.presetcam.domain.edit

import com.presetcam.domain.retouch.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {
    @Test
    fun undoAndRedoWalkTheRecipeAndANewEditClearsRedo() {
        val h = EditHistory()
            .add(EditStep.of(EditTool.AI_DENOISE))
            .add(EditStep.of(EditTool.SKIN_SMOOTH))
            .add(EditStep.of(EditTool.TEETH))
        val undone = h.undo().undo()
        assertEquals(listOf(EditTool.AI_DENOISE), undone.steps.map { it.tool })
        assertTrue(undone.canRedo)
        assertEquals(h, undone.redo().redo())
        val branched = undone.add(EditStep.of(EditTool.EYES))
        assertFalse(branched.canRedo)
        assertEquals(EditHistory(), EditHistory().undo())
    }

    @Test
    fun movingTheSliderReplacesOnlyTheLastStep() {
        val h = EditHistory().add(EditStep.of(EditTool.FACE_LIGHT))
        val changed = h.replaceLast(EditStep(EditTool.FACE_LIGHT, 90))
        assertEquals(90, changed.steps.single().intensity)
        assertEquals(1f, EditStep(EditTool.EYES, 150).amount)
    }

    @Test
    fun oneUpscaleAtMostAndDenoiseMustComeFirst() {
        val up = EditHistory().add(EditStep.of(EditTool.AI_UPSCALE_2X))
        assertEquals(2, up.scale)
        assertNotNull(up.refusal(EditTool.AI_UPSCALE_2X))
        assertNotNull(up.refusal(EditTool.AI_DENOISE))
        assertNull(up.refusal(EditTool.SKIN_SMOOTH))
    }

    @Test
    fun autoPortraitStepsNeedAFaceManualAndAdjustStepsDoNot() {
        assertTrue(EditStep.of(EditTool.SKIN_SMOOTH).needsFace)
        assertFalse(EditStep.of(EditTool.SKIN_SMOOTH, ToolMode.MANUAL).needsFace)
        assertFalse(EditStep.of(EditTool.BRIGHTNESS).needsFace)
        assertEquals(MaskTarget.entries, EditTool.AI_DENOISE.masks)
        assertTrue(EditTool.SKIN_SMOOTH.masks.isEmpty())
        assertEquals(listOf(ToolMode.AUTO), EditTool.CONTOUR.modes)
        assertEquals(EditorTab.PORTRAIT, EditTool.SLIM.tab)
        assertEquals(EditorTab.ADJUST, EditTool.WARMTH.tab)
        assertEquals(-0.5f, EditStep(EditTool.WARMTH, -50).amount, 1e-6f)
        assertEquals(0f, EditStep(EditTool.SKIN_SMOOTH, -50).amount, 1e-6f)
    }

    @Test
    fun aToolSessionPaintsUndoesStrokesAndResetsOnModeChange() {
        val stroke = Stroke(listOf(BrushPoint(10f, 10f), BrushPoint(20f, 10f)), 5f)
        var s = ToolSession(EditStep.of(EditTool.SKIN_SMOOTH, ToolMode.MANUAL))
        assertTrue(s.step.isNoOp)
        s = s.addStroke(stroke).addStroke(stroke.copy(erase = true))
        assertEquals(2, s.step.strokes.size)
        assertFalse(s.step.isNoOp)
        s = s.undoStroke()
        assertTrue(s.canRedoStroke)
        assertEquals(2, s.redoStroke().step.strokes.size)
        assertTrue(s.withMode(ToolMode.AUTO).step.strokes.isEmpty())
        assertEquals(100, s.withIntensity(500).step.intensity)
        assertEquals(-100, ToolSession(EditStep.of(EditTool.TINT)).withIntensity(-500).step.intensity)
        assertTrue(ToolSession(EditStep.of(EditTool.BRIGHTNESS)).step.isNoOp)
    }

    @Test
    fun faceMaskIsOneOnTheFaceZeroFarAwayAndInvertible() {
        val face = Box(100f, 100f, 200f, 220f)
        val faces = RegionMask(listOf(face), MaskTarget.FACES)
        val others = RegionMask(listOf(face), MaskTarget.EXCEPT_FACES)
        assertEquals(1f, faces.at(150f, 160f), 1e-6f)
        assertEquals(0f, faces.at(500f, 500f), 1e-6f)
        assertEquals(0f, others.at(150f, 160f), 1e-6f)
        assertEquals(1f, RegionMask(emptyList(), MaskTarget.WHOLE_PHOTO).at(1f, 1f), 1e-6f)
        val edge = faces.at(150f + 0.6f * 65f * 0.9f, 160f)
        assertTrue(edge in 0f..1f)
    }
}
