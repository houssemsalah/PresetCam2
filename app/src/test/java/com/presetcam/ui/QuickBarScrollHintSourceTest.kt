package com.presetcam.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The quick bar holds more icons than fit on a 412 dp wide phone, so the last ones (the speaker
 * among them) sat past its end with nothing to say the bar scrolls. Each edge with icons past it
 * now fades, on the side that matches the reading direction.
 */
class QuickBarScrollHintSourceTest {
    private fun screen(): String {
        val path = "com/presetcam/ui/CameraScreen.kt"
        val file = listOf(File("src/main/java/$path"), File("app/src/main/java/$path")).first { it.exists() }
        return file.readText()
    }

    private fun bar(): String = screen().substringAfter("val scroll = rememberScrollState()").substringBefore(") { items() }")

    @Test
    fun theScrollingBarFadesAnEdgeOnlyWhileIconsSitPastIt() {
        val bar = bar()
        assertTrue("fades the start while scrolled", bar.contains("val moreBefore = scroll.value > 0"))
        assertTrue("fades the end until the last icon shows", bar.contains("val moreAfter = scroll.value < scroll.maxValue"))
        assertTrue("the fade cuts the icons, not paints over the pill", bar.contains("BlendMode.DstOut"))
        assertTrue("the faded box scrolls with the same state", bar.contains(".horizontalScroll(scroll)"))
    }

    @Test
    fun rightToLeftSwapsTheFadedSides() {
        val bar = bar()
        assertTrue(bar.contains("val left = if (rtl) moreAfter else moreBefore"))
        assertTrue(bar.contains("val right = if (rtl) moreBefore else moreAfter"))
    }
}
