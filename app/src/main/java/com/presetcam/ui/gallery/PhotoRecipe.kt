package com.presetcam.ui.gallery

import com.presetcam.domain.Look
import kotlin.math.min

/**
 * What a photo was made with, for the card on the viewer: read from what PresetCam itself wrote
 * into the photo, never guessed.
 *
 * @property preset the preset's name when the photo was taken with one, so it can be used again.
 * @property look the look put on it afterwards.
 */
internal data class PhotoRecipe(val title: String, val detail: String, val preset: String? = null, val look: Look? = null)

internal object PhotoRecipes {
    /** From a photo's EXIF description and software, or null when PresetCam wrote nothing there. */
    fun ofPhoto(description: String?, software: String?): PhotoRecipe? {
        val written = GallerySearch.presetFromDescription(description)
        return when {
            written != null && written.startsWith(LOOK_PREFIX) -> ofLook(written.removePrefix(LOOK_PREFIX))
            written != null -> PhotoRecipe(written, "Photo", preset = written)
            software == EDITOR || software == OLD_EDITOR -> PhotoRecipe("Your edit", description?.trim()?.takeIf { it.isNotEmpty() } ?: "Edited")
            software == PANORAMA || software == OLD_PANORAMA -> PhotoRecipe("Panorama", "Photo")
            else -> null
        }
    }

    /** A video's card: its size as people say it, and how long it is. */
    fun ofVideo(width: Int, height: Int, durationMs: Long): PhotoRecipe {
        val facts = listOfNotNull(videoSize(width, height), durationMs.takeIf { it > 0 }?.let(::clock))
        return PhotoRecipe("Video", facts.joinToString(", ").ifEmpty { "Lumora" })
    }

    private fun ofLook(label: String): PhotoRecipe {
        val look = Look.entries.filter { label == it.label || label.startsWith(it.label + " ") }.maxByOrNull { it.label.length }
        val strength = look?.let { label.removePrefix(it.label).trim() }.orEmpty().replace(" %", "%")
        return PhotoRecipe(look?.label ?: label, if (strength.isEmpty()) "Edited" else "Edited, $strength", look = look)
    }

    private fun videoSize(width: Int, height: Int): String? {
        val short = min(width, height)
        return when {
            short <= 0 -> null
            short >= UHD_8K -> "8K"
            short >= UHD_4K -> "4K"
            short >= FULL_HD -> "Full HD"
            short >= HD -> "HD"
            else -> null
        }
    }

    /** "0:12", "1:02:03". */
    fun clock(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    private const val LOOK_PREFIX = "look "
    private const val EDITOR = "Lumora editor"
    private const val PANORAMA = "Lumora Panorama"

    /** Photos saved before the app was renamed from PresetCam (1.23.16). */
    private const val OLD_EDITOR = "PresetCam editor"
    private const val OLD_PANORAMA = "PresetCam Panorama"
    private const val UHD_8K = 4320
    private const val UHD_4K = 2160
    private const val FULL_HD = 1080
    private const val HD = 720
}
