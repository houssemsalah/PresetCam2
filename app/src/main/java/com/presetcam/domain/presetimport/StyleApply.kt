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
     * The styles the editor offers: Lightroom styles that set something, and .cube styles that
     * have their table saved (R-053), drawn in the look's place.
     */
    fun usable(styles: List<UserStyle>): List<UserStyle> =
        styles.filter { if (isLut(it)) it.lutFile != null else !it.settings.isDefault }

    /** True for a .cube style: it goes in the look's place rather than onto the sliders. */
    fun isLut(style: UserStyle): Boolean = style.source == StyleSource.CUBE

    fun onto(target: DevelopSettings, style: UserStyle): DevelopSettings =
        EditPaste.apply(target, EditPaste.copy(style.settings))

    /** The history list's line. */
    fun label(style: UserStyle): String = "Style ${style.name}"
}
