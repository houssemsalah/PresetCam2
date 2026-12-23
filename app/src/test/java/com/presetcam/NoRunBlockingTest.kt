package com.presetcam

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * runBlocking in app code stalls whatever thread calls it. The gallery used it in onCleared, which
 * runs on the main thread, to finish a delete waiting for Undo (one disk write per photo). App code
 * hands such work to the app-wide scope instead. Comments are skipped.
 */
class NoRunBlockingTest {

    private val main = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }

    @Test
    fun appCodeNeverBlocksOnACoroutine() {
        val uses = main.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line ->
                val code = line.substringBefore("//")
                if (Regex("""\brunBlocking\b""").containsMatchIn(code)) "${file.name}:${i + 1}: ${line.trim()}" else null
            }
        }.toList()
        assertEquals(uses.joinToString("\n"), 0, uses.size)
    }
}
