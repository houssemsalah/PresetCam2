package com.presetcam.ui.editor

import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.DevelopSettings

/**
 * What hold-to-compare takes away while a slider panel is open: only that panel's own settings
 * (Light, Colour, Colour mix, Grading…), so "before" is the photo with every other edit and
 * without this section. Moving a slider inside the section never changes the "before" image,
 * so it is drawn once and shows at once.
 */
internal object CompareScope {
    /** [settings] with the open section of [group] back at its defaults. */
    fun without(settings: DevelopSettings, group: DevelopGroup, section: DevelopSection): DevelopSettings =
        if (section == DevelopSection.BASIC) {
            // The group's main list only: its other screens (curve, mix, grading) are sections of their own.
            settings.copy(values = settings.values.filterKeys { !(it.group == group && it.section == DevelopSection.BASIC) })
        } else {
            settings.reset(section)
        }

    /** True when the open section changes the photo, so comparing without it shows something. */
    fun changes(settings: DevelopSettings, group: DevelopGroup, section: DevelopSection): Boolean =
        without(settings, group, section) != settings

    /** The label shown on the "before" image, such as "Before Light" or "Before Colour mix". */
    fun title(group: DevelopGroup, section: DevelopSection): String =
        "Before " + if (section == DevelopSection.BASIC) group.label else section.label
}
