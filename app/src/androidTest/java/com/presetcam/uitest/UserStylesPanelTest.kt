package com.presetcam.uitest

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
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
}
