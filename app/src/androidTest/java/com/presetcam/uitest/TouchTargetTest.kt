package com.presetcam.uitest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.domain.ZoomStop
import com.presetcam.ui.components.LensPills
import com.presetcam.ui.components.ZoomPills
import com.presetcam.ui.components.ZoomRuler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R-041: the zoom numbers are drawn 34-40 dp wide to match One UI. This checks that the part a
 * finger can hit is still the 48 dp Android asks for, and that TalkBack reports that size.
 */
@RunWith(AndroidJUnit4::class)
class TouchTargetTest {
    @get:Rule
    val compose = createComposeRule()

    private val stops = listOf(
        ZoomStop(0.6f, ZoomStop.Kind.LENS, 0.6f),
        ZoomStop(1f, ZoomStop.Kind.LENS, 1f),
        ZoomStop(2f, ZoomStop.Kind.CROP, 1f),
        ZoomStop(3f, ZoomStop.Kind.LENS, 2.74f),
        ZoomStop(5f, ZoomStop.Kind.LENS, 5.06f),
    )

    @Test
    fun everyZoomStopReportsAtLeast48dp() {
        compose.setContent { ZoomPills(stops = stops, current = 1f, onSelect = {}) }
        val min = with(compose.density) { 48.dp.toPx() } - 1f
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertEquals(stops.size, nodes.size)
        nodes.forEach { node ->
            val r = node.touchBoundsInRoot
            assertTrue("${node.config} touch ${r.width}x${r.height} < $min", r.width >= min && r.height >= min)
        }
    }

    /** The Pro lens pill draws 36 dp discs 38 dp apart; each still answers to a 48 dp touch. */
    @Test
    fun everyProLensReportsAtLeast48dp() {
        compose.setContent { LensPills(stops = stops, current = 1f, onSelect = {}) }
        assertAllAtLeast48dp(expected = 4)
    }

    /** The fine zoom ruler's close button is drawn 32 dp across. */
    @Test
    fun fineZoomCloseReportsAtLeast48dp() {
        compose.setContent { ZoomRuler(stops = stops, current = 1f, minZoom = 0.6f, maxZoom = 10f, onZoom = {}, onClose = {}) }
        val min = with(compose.density) { 48.dp.toPx() } - 1f
        val close = compose.onNodeWithContentDescription("Close fine zoom").fetchSemanticsNode()
        val r = close.touchBoundsInRoot
        assertTrue("Close fine zoom touch ${r.width}x${r.height} < $min", r.width >= min && r.height >= min)
    }

    private fun assertAllAtLeast48dp(expected: Int) {
        val min = with(compose.density) { 48.dp.toPx() } - 1f
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertEquals(expected, nodes.size)
        nodes.forEach { node ->
            val r = node.touchBoundsInRoot
            assertTrue("${node.config} touch ${r.width}x${r.height} < $min", r.width >= min && r.height >= min)
        }
    }

    @Test
    fun tapJustOutsideTheDrawnDiscStillSelectsTheStop() {
        var picked = 0f
        compose.setContent {
            Box(Modifier.size(120.dp).testTag("area"), contentAlignment = Alignment.Center) {
                ZoomPills(stops = listOf(stops[3]), current = 1f, onSelect = { picked = it })
            }
        }
        // The inactive disc is 34 dp across: 22 dp right of its centre is outside it but inside 48 dp.
        val dx = with(compose.density) { 22.dp.toPx() }
        compose.onNodeWithTag("area").performTouchInput { click(Offset(centerX + dx, centerY)) }
        compose.waitForIdle()
        assertEquals(3f, picked, 0f)
    }
}
