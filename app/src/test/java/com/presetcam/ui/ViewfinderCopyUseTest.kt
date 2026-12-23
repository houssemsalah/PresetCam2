package com.presetcam.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The screen's repeating viewfinder samplers use ViewfinderCopier, never PreviewView.getBitmap,
 * which held the main thread for 118 ms per copy on the emulator (R-043). The one getBitmap left is
 * the still frame shown while the camera rebinds: it must be taken before the surface goes away,
 * and it happens once per rebind, not on a timer.
 */
class ViewfinderCopyUseTest {

    private val ui = listOf(File("src/main/java/com/presetcam/ui"), File("app/src/main/java/com/presetcam/ui"))
        .first { it.isDirectory }

    @Test
    fun onlyTheRebindStillUsesGetBitmap() {
        val uses = ui.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line ->
                if (Regex("""previewView\.(bitmap|getBitmap\(\))""").containsMatchIn(line)) "${file.name}:${i + 1}: ${line.trim()}" else null
            }
        }.toList()
        assertEquals(uses.joinToString("\n"), 1, uses.size)
        assertEquals(true, uses.single().contains("frozenFrame"))
    }
}
