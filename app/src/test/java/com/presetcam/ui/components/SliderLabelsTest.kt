package com.presetcam.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every slider tells a screen reader what it sets (R-061). A bare Material slider is read as
 * "slider, 40 percent" with no name, so in the editor nobody could tell Intensity from Brush size.
 * A slider passes the check when its own arguments, or the code just before it (a parent that
 * merges its children), set semantics.
 */
class SliderLabelsTest {

    private val ui = listOf(File("src/main/java/com/presetcam/ui"), File("app/src/main/java/com/presetcam/ui"))
        .first { it.isDirectory }

    private val call = Regex("""(?<![A-Za-z_.])(Slider|ThinSlider)\s*\(""")

    /** The text of the call's arguments, up to its matching closing bracket. */
    private fun arguments(text: String, open: Int): String {
        var depth = 0
        for (i in open until text.length) {
            when (text[i]) {
                '(' -> depth++
                ')' -> if (--depth == 0) return text.substring(open, i + 1)
            }
        }
        return text.substring(open)
    }

    private fun unlabelled(): List<String> = ui.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .flatMap { file ->
            val text = file.readText()
            call.findAll(text).mapNotNull { m ->
                val before = text.substring(maxOf(0, m.range.first - LOOK_BACK), m.range.first)
                val line = text.substring(text.lastIndexOf('\n', m.range.first) + 1, text.indexOf('\n', m.range.first).let { if (it < 0) text.length else it })
                when {
                    before.trimEnd().endsWith("fun") -> null // the definition itself
                    line.trimStart().startsWith("*") || line.trimStart().startsWith("//") || line.trimStart().startsWith("import") -> null
                    // ThinSlider passes its caller's modifier, so its callers are checked instead.
                    file.name == "ThinSlider.kt" -> null
                    "semantics" in arguments(text, m.range.last) || "semantics" in before -> null
                    else -> "${file.name}:${text.substring(0, m.range.first).count { it == '\n' } + 1}"
                }
            }
        }
        .toList()

    @Test
    fun `every slider has a name a screen reader can say`() {
        val missing = unlabelled()
        assertEquals("sliders with no screen-reader name:\n" + missing.joinToString("\n"), emptyList<String>(), missing)
    }

    @Test
    fun `the check finds the sliders`() {
        val total = ui.walkTopDown().filter { it.isFile && it.extension == "kt" }.sumOf { call.findAll(it.readText()).count() }
        // The photo editor's sliders became rulers (ValueRuler, labelled by its own semantics), so
        // fewer Slider calls remain; a dozen still means the scan is reading the screens.
        assertTrue("found only $total slider calls; the scan is not reading the screens", total >= 12)
    }

    private companion object {
        const val LOOK_BACK = 400
    }
}
