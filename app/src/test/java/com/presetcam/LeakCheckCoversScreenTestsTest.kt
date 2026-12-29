package com.presetcam

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every emulator test that opens the app's screens also checks them for leaks
 * (docs/design/static-analysis.md): LeakCanary's DetectLeaksAfterTestSuccess fails the test when a
 * screen, view model, bitmap or camera object is still reachable after the screen closed. A new
 * screen test without it would let a leak through unnoticed, so this test lists any that lack it.
 */
class LeakCheckCoversScreenTestsTest {
    private fun file(path: String): File = listOf(File(path), File("../$path")).first { it.exists() }

    /**
     * PerfBenchmarkTest runs against the fast build, which has no LeakCanary (it is a debug-only
     * dependency) and would measure LeakCanary's own work if it had.
     */
    private val notChecked = setOf("PerfBenchmarkTest")

    @Test
    fun everyTestThatOpensTheAppChecksForLeaks() {
        val tests = file("app/src/androidTest/java/com/presetcam/uitest").listFiles().orEmpty()
            .filter { it.name.endsWith("Test.kt") }
        val opensTheApp = tests.filter { f ->
            val text = f.readText()
            "ActivityScenario.launch" in text || "am start" in text || "createAndroidComposeRule" in text
        }
        assertTrue("Expected the screen tests to be found, found ${opensTheApp.size}", opensTheApp.size >= 10)
        val missing = opensTheApp
            .filterNot { it.name.removeSuffix(".kt") in notChecked }
            .filterNot { Regex("""@get:Rule\(order = Int\.MIN_VALUE\)\s+val \w+ = DetectLeaksAfterTestSuccess\(""").containsMatchIn(it.readText()) }
            .map { it.name.removeSuffix(".kt") }
        assertTrue("Screen tests without the leak check (outermost DetectLeaksAfterTestSuccess rule): $missing", missing.isEmpty())
    }
}
