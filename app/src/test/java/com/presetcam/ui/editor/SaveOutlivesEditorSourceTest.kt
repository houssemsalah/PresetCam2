package com.presetcam.ui.editor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A save must not run in the editor screen's own scope (R-066): closing the screen cancelled it,
 * and the edited copy never appeared. The emulator test SaveOutlivesEditorTest proves the
 * behaviour; this keeps the source from sliding back.
 */
class SaveOutlivesEditorSourceTest {
    private val source = listOf(
        File("src/main/java/com/presetcam/ui/editor/EditorViewModel.kt"),
        File("app/src/main/java/com/presetcam/ui/editor/EditorViewModel.kt"),
    ).first { it.isFile }.readText()

    private fun body(start: String, end: String): String {
        val from = source.indexOf(start)
        assertTrue("$start not found", from >= 0)
        return source.substring(from, source.indexOf(end, from))
    }

    @Test
    fun theSaveRunsInAScopeThatOutlivesTheScreen() {
        val save = body("    fun save() {", "    private suspend fun fullSize()")
        assertTrue("save() should launch on the app-wide scope", "outlives.launch" in save)
        assertFalse("save() must not launch in viewModelScope", "viewModelScope.launch" in save)
    }

    @Test
    fun closingTheScreenWaitsForTheSaveBeforeLettingTheModelsGo() {
        val cleared = body("    override fun onCleared() {", "    private fun toastIfClosed")
        assertTrue("onCleared should wait for a running save", "job.join()" in cleared)
    }

    @Test
    fun theSaveUsesTheFullSizeAiRunStartedInTheBackground() {
        val save = body("    fun save() {", "    private suspend fun fullSize()")
        assertTrue("save() should wait for the background AI run", "fullAiFor(history.steps)" in save)
        val prepare = body("    private fun prepareFullAi(", "    private fun cancelFullAi()")
        assertTrue("the background AI run should outlive the screen, like the save", "outlives.async" in prepare)
        val cleared = body("    override fun onCleared() {", "    private fun toastIfClosed")
        assertTrue("closing with no save running should stop the background AI run", "cancelFullAi()" in cleared)
    }
}
