package com.presetcam.uitest

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.domain.ZoomStop
import com.presetcam.ui.components.CappedTextScale
import com.presetcam.ui.components.ZoomPills
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** R-046: with the phone's largest text (2x), the active zoom number still fits its disc. */
@RunWith(AndroidJUnit4::class)
class LargeTextCameraTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun zoomNumberFitsAtTheLargestTextSize() {
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, 2f)) {
                CappedTextScale {
                    ZoomPills(
                        stops = listOf(ZoomStop(1f, ZoomStop.Kind.LENS, 1f), ZoomStop(3f, ZoomStop.Kind.LENS, 3f)),
                        current = 3.2f,
                        onSelect = {},
                    )
                }
            }
        }
        val node = compose.onNodeWithText("3.2x", useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val l = layouts.single()
        // TextLayoutResult.hasVisualOverflow can't be used here: the result read through semantics
        // lays its paragraph out at the full allowed width, so a 88 px number in a 917 px allowance
        // read as "overflow" (run 51323758630). What the user would see clipped is checked instead:
        // the whole number on one line, its own width inside its laid-out width, and the text
        // inside the disc that clips it.
        val why = "size ${l.size}, constraints ${l.layoutInput.constraints}, lines ${l.lineCount}, " +
            "needs ${l.multiParagraph.maxIntrinsicWidth} x ${l.multiParagraph.height}, font scale ${l.layoutInput.density.fontScale}"
        assertFalse("The zoom number wraps or is cut short at 2x text: $why", l.multiParagraph.didExceedMaxLines)
        assertTrue("The zoom number is wider than its space at 2x text: $why", l.multiParagraph.maxIntrinsicWidth <= l.size.width + 0.5f)
        assertTrue("The zoom number is taller than its space at 2x text: $why", l.multiParagraph.height <= l.size.height + 0.5f)
        val disc = compose.onNode(hasClickAction() and hasAnyDescendant(hasText("3.2x")), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val text = node.boundsInRoot
        assertTrue(
            "The zoom number $text spills out of its disc $disc at 2x text",
            text.left >= disc.left - 0.5f && text.right <= disc.right + 0.5f && text.top >= disc.top - 0.5f && text.bottom <= disc.bottom + 0.5f,
        )
    }
}
