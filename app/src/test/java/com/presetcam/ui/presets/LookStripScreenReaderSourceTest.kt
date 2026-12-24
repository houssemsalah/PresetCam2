package com.presetcam.ui.presets

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R-078: the looks strip rebuilt its pictures one look at a time, so a screen reader's view of the
 * thumbnails changed about fifty times every refresh and their nodes could not be read. Pictures
 * now arrive in batches, each thumbnail is one merged node, and each row is one group of choices.
 */
class LookStripScreenReaderSourceTest {
    private fun source(): String {
        val path = "com/presetcam/ui/presets/LookBrowser.kt"
        val file = listOf(File("src/main/java/$path"), File("app/src/main/java/$path")).first { it.exists() }
        return file.readText()
    }

    @Test
    fun picturesArriveInBatchesNotOneByOne() {
        val produce = source().substringAfter("val thumbs by produceState").substringBefore("val turn = ")
        assertTrue("several looks per update", LOOK_PICTURE_BATCH in 2..16)
        assertTrue(produce.contains("ready.size == LOOK_PICTURE_BATCH || index == looks.lastIndex"))
        assertFalse("no update per look", produce.contains("value = value + (look to picture)"))
    }

    @Test
    fun eachThumbnailIsOneSelectableNodeInAGroup() {
        val src = source()
        assertTrue("the thumbnails' row is one group", src.contains("Row(Modifier.selectableGroup()"))
        val thumb = src.substringAfter("private fun LookThumb(")
        assertTrue("one merged node per thumbnail", thumb.contains(".semantics(mergeDescendants = true) {"))
        assertTrue("says which look is in use", thumb.contains("selected = active"))
        assertTrue("read as a choice", thumb.contains("role = Role.RadioButton"))
    }
}
