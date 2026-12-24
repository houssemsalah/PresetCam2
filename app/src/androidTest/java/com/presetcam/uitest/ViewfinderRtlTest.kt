package com.presetcam.uitest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.ui.components.FocusReticle
import com.presetcam.ui.theme.CamColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * R-038: viewfinder marks are placed in sensor coordinates, so they must stay where the finger or
 * the subject is when the phone's language runs right to left (Arabic). The focus box used to be
 * mirrored to the other side of the frame.
 */
@RunWith(AndroidJUnit4::class)
class ViewfinderRtlTest {
    @get:Rule
    val compose = createComposeRule()

    private fun reticleCentreX(direction: LayoutDirection, tapX: Float): Float {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                // Black behind the box: the focus colour is white now, like the screen behind an empty frame.
                Box(Modifier.size(300.dp).background(Color.Black).testTag("frame")) {
                    FocusReticle(position = Offset(tapX, tapX), key = 1L)
                }
            }
        }
        // Past the 220 ms settle, before the fade starts at 1.4 s.
        compose.mainClock.advanceTimeBy(400)
        val map = compose.onNodeWithTag("frame").captureToImage().toPixelMap()
        val accent = CamColors.Accent
        val xs = (0 until map.width).filter { x ->
            (0 until map.height).any { y ->
                val c = map[x, y]
                abs(c.red - accent.red) < 0.12f && abs(c.green - accent.green) < 0.12f && abs(c.blue - accent.blue) < 0.12f && c.alpha > 0.5f
            }
        }
        assertTrue("The focus box was not drawn", xs.isNotEmpty())
        return (xs.first() + xs.last()) / 2f
    }

    @Test
    fun focusBoxStaysUnderTheFingerLeftToRight() {
        assertEquals(120f, reticleCentreX(LayoutDirection.Ltr, 120f), 6f)
    }

    @Test
    fun focusBoxStaysUnderTheFingerRightToLeft() {
        assertEquals(120f, reticleCentreX(LayoutDirection.Rtl, 120f), 6f)
    }
}
