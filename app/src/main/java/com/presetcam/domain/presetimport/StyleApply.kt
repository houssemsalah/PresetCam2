package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.EditPaste

/**
 * Imported and saved styles in the editor (R-028). A style sets the groups of sliders it changes
 * (Light with its curves, Colour with its profile, Effects, Detail) and leaves the others as they
 * are, as a Lightroom preset leaves the settings it doesn't include. Crop and retouching stay.
 */
object StyleApply {
    /**
     * The styles the editor offers. A .cube style needs the LUT drawn in the editor's renderer,
     * which it doesn't have yet (R-053), so it isn't offered rather than applied wrongly.
     */
    fun usable(styles: List<UserStyle>): List<UserStyle> =
        styles.filter { it.source != StyleSource.CUBE && !it.settings.isDefault }

    fun onto(target: DevelopSettings, style: UserStyle): DevelopSettings =
        EditPaste.apply(target, EditPaste.copy(style.settings))

    /** The history list's line. */
    fun label(style: UserStyle): String = "Style ${style.name}"
}
