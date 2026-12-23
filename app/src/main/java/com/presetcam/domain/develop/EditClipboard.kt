package com.presetcam.domain.develop

import com.presetcam.domain.Look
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
    /** The look over the edits and its strength (R-036); null when the photo had none. Older clipboards have none. */
    val look: Look? = null,
    val lookStrength: Float = 1f,
    /** An imported .cube style in the look's place, by its style id (R-053). */
    val lut: String? = null,
) {
    /** "Light, Colour, Effects, Look" for the paste button and its message. */
    val label: String get() = (DevelopGroup.entries.filter { it in groups }.map { it.label } + listOfNotNull("Look".takeIf { look != null || lut != null }))
        .joinToString(", ")

    val isEmpty: Boolean get() = groups.none { !settings.isDefault(it) } && look == null && lut == null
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

    /** [target] with the copied groups and, when one was copied, the copied look in place of its own (R-036). */
    fun apply(target: EditState, copied: CopiedEdits): EditState {
        val settings = apply(target.settings, copied)
        return if (copied.look == null && copied.lut == null) {
            target.copy(settings = settings)
        } else {
            target.copy(settings = settings, look = copied.look, lookStrength = copied.lookStrength, lut = copied.lut)
        }
    }

    /**
     * What a photo's [settings] and [look] would copy (R-036: the look comes along, as on the
     * photo), or its imported .cube style [lut] in the look's place (R-053).
     */
    fun copy(settings: DevelopSettings, look: Look?, lookStrength: Float, at: Long = 0L, lut: String? = null): CopiedEdits =
        copy(settings, at).copy(look = look?.takeIf { it != Look.NONE && lut == null }, lookStrength = lookStrength, lut = lut)

    /** What [settings] would copy: nothing from a group still at its defaults, so a paste never wipes a group for nothing. */
    fun copy(settings: DevelopSettings, at: Long = 0L, whiteBalance: Boolean = true): CopiedEdits =
        CopiedEdits(settings, DevelopGroup.entries.filter { !settings.isDefault(it) }.toSet(), whiteBalance, at)
}
