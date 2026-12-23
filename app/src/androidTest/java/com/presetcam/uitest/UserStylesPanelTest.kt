package com.presetcam.uitest

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.Look
import com.presetcam.domain.presetimport.CubeLut
import com.presetcam.domain.presetimport.StyleSource
import com.presetcam.domain.presetimport.UserStyle
import com.presetcam.ui.editor.LookChoice
import com.presetcam.ui.editor.LooksPanel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** R-028: imported styles show in the editor's Looks tab and a tap hands that style to the editor. */
@RunWith(AndroidJUnit4::class)
class UserStylesPanelTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun importedStyleIsListedAndTappable() {
        val style = UserStyle(id = "warm", name = "Warm Film", settings = DevelopSettings().with(DevelopParam.TEMPERATURE, 18f))
        var applied: UserStyle? = null
        compose.setContent {
            LooksPanel(
                preview = null,
                choice = LookChoice(),
                enabled = true,
                previewOnly = false,
                onPreview = {},
                onCommit = {},
                styles = listOf(style),
                onApplyStyle = { applied = it },
            )
        }
        compose.onNodeWithText("Your styles").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Style Warm Film").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(style, applied)
    }

    @Test
    fun aLutStyleOnThePhotoIsMarkedAndHasIntensity() {
        // R-053: a .cube style is drawn in the look's place; the panel marks it and offers Intensity.
        val cube = UserStyle(id = "cube-1", name = "Teal film", source = StyleSource.CUBE, lutFile = "lut-cube-1.bin", lutSize = 33)
        compose.setContent {
            LooksPanel(
                preview = null,
                choice = LookChoice(Look.NONE, 0.6f, lutId = cube.id, lutName = cube.name, lut = CubeLut.identity(2)),
                enabled = true,
                previewOnly = false,
                onPreview = {},
                onCommit = {},
                styles = listOf(cube),
            )
        }
        // Editor Style A: the style's name shows over the photo; the panel offers its Strength.
        compose.onNodeWithText("Strength").assertIsDisplayed()
        compose.onNodeWithText("60%").assertIsDisplayed()
        compose.onNodeWithContentDescription("Style Teal film").performScrollTo().assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Applied"))
        // Original takes the style off the photo.
        compose.onNodeWithContentDescription("Original", substring = true).assertIsEnabled()
    }
}
