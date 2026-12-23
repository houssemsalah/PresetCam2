package com.presetcam.uitest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.ui.components.CountdownBadge
import com.presetcam.ui.components.InfoTag
import com.presetcam.ui.components.StatusLine
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.pow

/**
 * Measured on screen: overlay text drawn over a white scene, as on a bright sky. The ratio is
 * taken between the brightest and darkest pixels inside the text's box (the glyphs and what is
 * behind them), so it is what a person sees, blending included.
 */
@RunWith(AndroidJUnit4::class)
class OverlayContrastScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun luminance(c: Color): Double {
        fun lin(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }

    /**
     * The backing is the part of the box darker than the white scene (padding outside it is the
     * scene itself); [centre] keeps only that middle share of it, for a round backing whose
     * corners show the scene. Text: the brightest 1% of pixels there; backing: the median.
     */
    private fun measured(tag: String, centre: Float = 1f): Double {
        val map = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        var x0 = map.width; var y0 = map.height; var x1 = -1; var y1 = -1
        for (y in 0 until map.height) for (x in 0 until map.width) {
            if (luminance(map[x, y]) < 0.9) { x0 = minOf(x0, x); y0 = minOf(y0, y); x1 = maxOf(x1, x); y1 = maxOf(y1, y) }
        }
        assertTrue("$tag has no backing over white", x1 >= x0 && y1 >= y0)
        val cw = ((x1 - x0 + 1) * centre).toInt().coerceAtLeast(1)
        val ch = ((y1 - y0 + 1) * centre).toInt().coerceAtLeast(1)
        val cx = x0 + (x1 - x0 + 1 - cw) / 2
        val cy = y0 + (y1 - y0 + 1 - ch) / 2
        val values = buildList { for (y in cy until cy + ch) for (x in cx until cx + cw) add(luminance(map[x, y])) }.sorted()
        val text = values[values.size - 1 - values.size / 100]
        val back = values[values.size / 2]
        val ratio = (maxOf(text, back) + 0.05) / (minOf(text, back) + 0.05)
        Gallery.note("contrast", "- $tag over white: ${"%.2f".format(ratio)}:1")
        return ratio
    }

    @Test
    fun overlayTextReadsOverWhite() {
        compose.setContent {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                androidx.compose.foundation.layout.Column {
                    StatusLine("ISO 100  1/250", "Lens 6 locked", Modifier.testTag("status-limit"))
                    StatusLine("ISO 100  1/250", null, Modifier.testTag("status"))
                    InfoTag("4K 30", Modifier.testTag("info"))
                }
                CountdownBadge(3)
            }
        }
        val limit = measured("status-limit")
        val plain = measured("status")
        val info = measured("info")
        val countdown = measured("countdown", centre = 0.7f)
        assertTrue("status line with a limit $limit", limit >= 4.5)
        assertTrue("status line $plain", plain >= 4.5)
        assertTrue("info tag $info", info >= 4.5)
        // Large text: WCAG asks 3:1.
        assertTrue("countdown $countdown", countdown >= 3.0)
    }
}
