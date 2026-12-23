package com.presetcam.processing

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A photo or video the app writes into the gallery stays hidden (IS_PENDING = 1) until its last
 * byte is in, then is shown (IS_PENDING = 0). Without that, a kill or a full disk mid-write leaves a
 * broken or empty file in the person's gallery (R-064: the "original before retouch" copy and the
 * Camera Lab re-merge were written in plain view).
 */
class PendingSaveTest {

    private val src = listOf(File("src/main/java/com/presetcam"), File("app/src/main/java/com/presetcam"))
        .first { it.isDirectory }

    private val insert = Regex("""\.insert\(\s*(?:android\.provider\.)?MediaStore\.(?:Images|Video)\.Media\.EXTERNAL_CONTENT_URI""")

    @Test
    fun everyGallerySaveIsHiddenUntilItIsComplete() {
        var saves = 0
        val problems = src.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { file ->
            val text = file.readText()
            insert.findAll(text).mapNotNull { m ->
                saves++
                val where = "${file.name}:${text.substring(0, m.range.first).count { it == '\n' } + 1}"
                val before = text.substring(maxOf(0, m.range.first - LOOK_BACK), m.range.first)
                // A recorder can show its file in a later stop function, so the rest of the file counts.
                val after = text.substring(m.range.first)
                when {
                    !before.contains("IS_PENDING, 1") -> "$where is shown in the gallery while it is written"
                    !after.contains("IS_PENDING, 0") -> "$where is never shown once it is written"
                    else -> null
                }
            }
        }.toList()
        assertTrue("found only $saves gallery saves; the scan lost its way", saves >= 12)
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private companion object {
        const val LOOK_BACK = 900
    }
}
