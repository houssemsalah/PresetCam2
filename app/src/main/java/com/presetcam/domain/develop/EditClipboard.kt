package com.presetcam.domain.develop

import com.presetcam.domain.edit.EditHistory
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.ToolMode
import kotlinx.serialization.Serializable

/**
 * Copy and paste edits between photos, as in Lightroom and the stock gallery's "Copy edits".
 *
 * What travels: every develop slider (light, colour, mix, grading, detail) and the automatic tool
 * steps, which work from what they find in the new photo (faces, skin). What stays behind: brush
 * strokes, which are drawn on the first photo's pixels, and the crop and turns, which belong to
 * that photo's framing. Pure, so it can be unit tested.
 */
object EditClipboard {
    /** The part of [state] worth copying, or null when it holds nothing to paste. */
    fun copyOf(state: EditState): CopiedEdits? {
        val steps = state.steps.filter(::travels)
        if (state.settings.isDefault && steps.isEmpty()) return null
        return CopiedEdits(state.settings, steps)
    }

    /**
     * [current] with [copied] pasted in: the sliders are replaced by the copied ones, the copied
     * automatic steps follow the photo's own steps (skipping one already there), and the photo's
     * own brush work and crop are kept.
     */
    fun paste(current: EditState, copied: CopiedEdits): EditState {
        val added = copied.steps.filter { step -> current.steps.none { it.tool == step.tool && it.mode == step.mode } }
        return current.copy(settings = copied.settings, steps = (current.steps + added).take(EditHistory.MAX_STEPS))
    }

    /** True when a step can be replayed on another photo. */
    fun travels(step: EditStep): Boolean = step.mode == ToolMode.AUTO && step.strokes.isEmpty() && !step.isNoOp
}

/** Edits copied from one photo, ready to paste on others; kept between app launches. */
@Serializable
data class CopiedEdits(val settings: DevelopSettings, val steps: List<EditStep> = emptyList()) {
    /** A short line for the menu, such as "Sliders and 2 tools". */
    val summary: String
        get() = when {
            settings.isDefault -> "${steps.size} tool${if (steps.size == 1) "" else "s"}"
            steps.isEmpty() -> "Sliders"
            else -> "Sliders and ${steps.size} tool${if (steps.size == 1) "" else "s"}"
        }
}
