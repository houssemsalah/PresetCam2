package com.presetcam

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * An emulator run with no list must run every emulator test class (R-072). Before, it ran 5 of
 * 24, so the others ran only when someone named them, and "the whole suite passed" was untrue.
 */
class EmulatorSuiteCoversEveryTestTest {
    private fun file(path: String): File = listOf(File(path), File("../$path")).first { it.exists() }

    @Test
    fun theDefaultRunNamesEveryTestClass() {
        val workflow = file(".github/workflows/ui-tests.yml").readText()
        val start = workflow.indexOf("          else\n")
        val defaults = workflow.substring(start, workflow.indexOf("          fi\n", start))
        val classes = file("app/src/androidTest/java/com/presetcam/uitest").listFiles().orEmpty()
            .map { it.name }.filter { it.endsWith("Test.kt") }.map { it.removeSuffix(".kt") }
        assertTrue("No emulator test classes found", classes.size >= 20)
        val missing = classes.filterNot { Regex("\\b$it[:#]").containsMatchIn(defaults) }
        assertTrue("Not in the default emulator run: $missing", missing.isEmpty())
    }
}
