package com.presetcam.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every animation goes through the shared motion helpers, so each one has a timing from Motion and
 * stops animating when the phone's "Remove animations" setting is on.
 */
class MotionTokensTest {

    private val ui = listOf(File("src/main/java/com/presetcam/ui"), File("app/src/main/java/com/presetcam/ui"))
        .first { it.isDirectory }

    private val rawSpec = Regex("""(?<![A-Za-z_.])(tween|spring|keyframes)\s*(<[^>]*>)?\s*\(""")

    @Test
    fun `no screen builds its own tween or spring`() {
        val strays = ui.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "Motion.kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line ->
                    val code = line.substringBefore("//")
                    if (code.trimStart().startsWith("import ") || code.trimStart().startsWith("*")) null
                    else if (rawSpec.containsMatchIn(code)) "${file.name}:${i + 1}: ${line.trim()}" else null
                }
            }
            .toList()
        assertEquals("animations outside the motion tokens:\n" + strays.joinToString("\n"), emptyList<String>(), strays)
    }

    @Test
    fun `remove animations turns every helper into an immediate change`() {
        assertTrue(Motion.animationsOff(0f))
        assertTrue(!Motion.animationsOff(1f))
        val off = motionTween<Float>(reduceMotion = true, durationMillis = Motion.FOCUS_OUT_MS, delayMillis = Motion.FOCUS_HOLD_MS)
        assertTrue("delayed fade should still wait, then jump", off is androidx.compose.animation.core.SnapSpec<*>)
        assertEquals(Motion.FOCUS_HOLD_MS, (off as androidx.compose.animation.core.SnapSpec<*>).delay)
        assertTrue(fingerSpring<Float>(reduceMotion = true) is androidx.compose.animation.core.SnapSpec<*>)
        assertTrue(motionTween<Float>(reduceMotion = false) is androidx.compose.animation.core.TweenSpec<*>)
        assertTrue(fingerSpring<Float>(reduceMotion = false) is androidx.compose.animation.core.SpringSpec<*>)
    }
}
