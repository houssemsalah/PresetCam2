package com.presetcam.ui.halo

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.PhotoSize
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.stack.HiResPolicy
import com.presetcam.domain.stack.MultiFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * IQ3: the Size control must say what is really saved. With Hi-Res on, a lens whose super-resolution
 * has not passed the chart test saves at its own 12 MP, so the control reads "12M", not "25M HR",
 * and the Hi-Res option names the lens's own size. Before the fix it read "25M HR" on every lens.
 */
class HiResSizeLabelTest {
    private val sizes = listOf(PhotoSize(4080, 3060), PhotoSize(4000, 3000), PhotoSize(2560, 1920))

    private fun sizeItem(hiRes: Boolean, decision: HiResPolicy.Decision): ControlItem {
        val state = ControlsState(
            assistant = AssistantSettings(hiRes = hiRes),
            preset = DefaultPresets.DAILY,
            flash = null,
            video = false,
            ultraHdrAvailable = false,
            rawAvailable = false,
            photoChoices = sizes,
            boundPhotoSize = PhotoSize(4080, 3060),
            looksOpen = false,
            looksUsable = true,
            lookActive = false,
            multiFrame = null,
            videoKind = null,
            slowRates = emptyList(),
            sensorInfo = false,
            soundForcedReason = null,
            hiRes = decision,
        )
        val act = object : ControlsActions {
            override fun assistant(change: (AssistantSettings) -> AssistantSettings) = Unit
            override fun options(change: (com.presetcam.domain.PresetOptions) -> com.presetcam.domain.PresetOptions) = Unit
            override fun format(format: PhotoFormat) = Unit
            override fun multiFrame(value: MultiFrame) = Unit
            override fun videoKind(kind: com.presetcam.domain.extras.VideoKind) = Unit
            override fun slowRate(fps: Int) = Unit
            override fun looks() = Unit
            override fun presets() = Unit
            override fun sensorInfo() = Unit
            override fun editPreset() = Unit
            override fun sounds(on: Boolean) = Unit
            override fun message(text: String) = Unit
        }
        return CameraControls.items(state, act).first { it.title == "Size" }
    }

    @Test fun hiResOnALensThatHasNotPassedSavesAndSaysTheLensSize() {
        val item = sizeItem(hiRes = true, decision = HiResPolicy.Decision.NOT_PROVEN)
        assertEquals("12M", item.value)
        val option = item.options.first { it.tag == "hiResSize" }
        assertEquals("Hi-Res: 12M on this lens", option.label)
        assertTrue(option.note.orEmpty().contains("own size") || option.note.orEmpty().contains("Same size"))
        assertFalse(item.description.contains("25"))
    }

    @Test fun hiResOnAProvenLensSaysTheLargerSize() {
        val item = sizeItem(hiRes = true, decision = HiResPolicy.Decision.HI_RES)
        assertTrue(item.value, item.value.endsWith("M HR"))
        assertTrue(item.options.first { it.tag == "hiResSize" }.label.startsWith("Hi-Res "))
    }
}
