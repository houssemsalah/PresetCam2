package com.presetcam.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Two small rules found in cycle 4, kept from sliding back. */
class StartupAndCancelSourceTest {
    private fun source(path: String): String =
        listOf(File("src/main/java/com/presetcam/$path"), File("app/src/main/java/com/presetcam/$path")).first { it.isFile }.readText()

    @Test
    fun shortcutsArePublishedOffTheMainThread() {
        val main = source("MainActivity.kt")
        val onCreate = main.substring(main.indexOf("override fun onCreate("), main.indexOf("setContent {", main.indexOf("override fun onCreate(")))
        assertTrue("publishShortcuts should run on Dispatchers.Default", "launch(Dispatchers.Default) { publishShortcuts() }" in onCreate)
    }

    @Test
    fun aCancelledPlaceLookUpIsNotTurnedIntoAFailure() {
        val library = source("ui/gallery/MediaLibrary.kt")
        val lookUp = library.substring(library.indexOf("private suspend fun lookUp("), library.indexOf("private fun areaKey("))
        assertTrue("lookUp should rethrow CancellationException", "CancellationException) {" in lookUp && "throw e" in lookUp)
    }
}
