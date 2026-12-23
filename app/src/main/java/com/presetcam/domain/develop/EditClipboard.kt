package com.presetcam.domain.develop

import kotlinx.serialization.Serializable

/**
 * Edits copied from one photo to paste onto others, as Lightroom's Copy and Paste settings: the
 * global settings of the groups chosen (Light with its curves, Colour with its profile, Effects,
 * Detail). Crop, retouching and masks stay with their own photo, as Lightroom leaves them out by
 * default: a crop or a healed spot made for one frame would land in the wrong place on another.
 */
@Serializable
data class CopiedEdits(
    val settings: DevelopSettings,
    val groups: Set<DevelopGroup> = DevelopGroup.entries.toSet(),
    /** Whether white balance comes along: off when the photos were lit differently. */
    val whiteBalance: Boolean = true,
    val at: Long = 0L,
) {
    /** "Light, Colour, Effects" for the paste button and its message. */
    val label: String get() = DevelopGroup.entries.filter { it in groups }.joinToString(", ") { it.label }

    val isEmpty: Boolean get() = groups.none { !settings.isDefault(it) }
}

object EditPaste {

    private val WHITE_BALANCE = setOf(DevelopParam.TEMPERATURE, DevelopParam.TINT)

    /** [target] with every chosen group of [copied] in place of its own; groups not chosen stay as they are. */
    fun apply(target: DevelopSettings, copied: CopiedEdits): DevelopSettings {
        var out = target
        for (group in copied.groups) {
            val keptWb = if (group == DevelopGroup.COLOR && !copied.whiteBalance) WHITE_BALANCE.associateWith { target[it] } else emptyMap()
            out = out.reset(group)
            val values = copied.settings.values.filterKeys { it.group == group && (copied.whiteBalance || it !in WHITE_BALANCE) }
            out = out.with(values + keptWb)
            if (group == DevelopGroup.LIGHT) out = out.with(copied.settings.curve)
            if (group == DevelopGroup.COLOR) out = out.with(copied.settings.profile)
        }
        return out
    }

    /** What [settings] would copy: nothing from a group still at its defaults, so a paste never wipes a group for nothing. */
    fun copy(settings: DevelopSettings, at: Long = 0L, whiteBalance: Boolean = true): CopiedEdits =
        CopiedEdits(settings, DevelopGroup.entries.filter { !settings.isDefault(it) }.toSet(), whiteBalance, at)
}
