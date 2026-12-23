package com.presetcam.uitest

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.domain.ZoomStop
import com.presetcam.ui.components.CappedTextScale
import com.presetcam.ui.components.ZoomPills
import org.junit.Assert.assertFalse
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
        // The sizes go in the message so a failure on the emulator says which way it overflows.
        val why = "size ${l.size}, constraints ${l.layoutInput.constraints}, lines ${l.lineCount}, " +
            "text width ${l.multiParagraph.width}, height ${l.multiParagraph.height}, " +
            "width overflow ${l.didOverflowWidth}, height overflow ${l.didOverflowHeight}, font scale ${l.layoutInput.density.fontScale}"
        assertFalse("The zoom number is clipped at 2x text: $why", l.hasVisualOverflow)
    }
}
