package com.presetcam.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Loading a model on the main thread freezes the viewfinder. The emulator's start-up profile showed
 * ML Kit's scene labeler taking 411 ms of the main thread the first time a frame was labelled
 * (R-063), and CameraX extensions taking 435 ms (R-049). Each of those is now made on a worker;
 * these checks keep it that way.
 */
class ModelLoadThreadTest {

    private val src = listOf(File("src/main/java/com/presetcam"), File("app/src/main/java/com/presetcam"))
        .first { it.isDirectory }

    private val lazyLabeler = Regex("""val\s+(\w+)\s*:\s*ImageLabeler\s+by\s+lazy""")

    private fun sources(): Sequence<Pair<File, String>> = src.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .map { it to withoutComments(it.readText()) }

    /** The code with its comments blanked out, so line numbers stay right and words in prose don't count. */
    private fun withoutComments(text: String): String =
        Regex("""//[^\n]*|/\*[\s\S]*?\*/""").replace(text) { m -> m.value.replace(Regex("[^\n]"), " ") }

    @Test
    fun everySceneLabelerIsFirstReadOnAWorker() {
        var labelers = 0
        val onCaller = sources().flatMap { (file, text) ->
            lazyLabeler.findAll(text).flatMap { m ->
                labelers++
                val name = m.groupValues[1]
                Regex("""(?<![\w.])$name(?!\w)""").findAll(text)
                    .filter { it.range.first != m.groups[1]!!.range.first }
                    .filterNot { use -> text.substring(maxOf(0, use.range.first - 40), use.range.first).contains("withContext(Dispatchers.Default) {") }
                    .map { use -> "${file.name}:${text.substring(0, use.range.first).count { it == '\n' } + 1} reads $name on the caller's thread" }
            }
        }.toList()
        assertEquals(2, labelers)
        assertTrue(onCaller.joinToString("\n"), onCaller.isEmpty())
    }

    @Test
    fun cameraExtensionsAreLoadedOnAWorker() {
        val engine = File(src, "camera/CameraEngine.kt").readText()
        val call = engine.indexOf("ExtensionsManager.getInstanceAsync(")
        assertTrue("CameraEngine no longer loads extensions", call >= 0)
        val before = engine.substring(maxOf(0, call - 200), call)
        assertTrue("extensions must be loaded inside withContext(Dispatchers.Default)", before.contains("withContext(kotlinx.coroutines.Dispatchers.Default)") || before.contains("withContext(Dispatchers.Default)"))
    }
}
