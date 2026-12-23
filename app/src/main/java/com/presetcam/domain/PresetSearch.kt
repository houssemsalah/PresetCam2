package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame
import java.util.Locale

/**
 * Search over presets by name and by what they do (UX analysis §B4): "raw", "4k", "60",
 * "slow", "night", "zoom", "tripod", "hdr" find presets whose settings match even when the name
 * doesn't say so. Pure and cheap enough to run on every keystroke over all presets, whatever
 * camera or mode is active.
 */
object PresetSearch {

    // Name matches rank above setting matches, so typing "night" lists "Night" before "Concert".
    private const val NAME_PREFIX = 100
    private const val NAME_WORD_PREFIX = 60
    private const val KEYWORD_EXACT = 40
    private const val NAME_CONTAINS = 30
    private const val KEYWORD_PREFIX = 20
    private const val KEYWORD_CONTAINS = 5
    private const val MIN_CONTAINS_LENGTH = 3

    private val SEPARATORS = Regex("[\\s/&,.+()\\-_]+")

    /** Lower case, separators collapsed to single spaces. */
    fun normalize(text: String): String = text.lowercase(Locale.ROOT).split(SEPARATORS).filter { it.isNotEmpty() }.joinToString(" ")

    /** Words (single, normalised tokens) a preset can be found by besides its name, from its group and its real settings. */
    fun keywords(preset: CameraPreset): Set<String> = buildSet {
        val group = PresetGroups.groupOf(preset)
        addAll(normalize(group.label).split(' '))
        if (preset.look != Look.NONE) addAll(normalize(preset.look.label).split(' '))
        if (preset.facing == CameraFacing.FRONT) addAll(listOf("selfie", "front"))
        if (preset.favourite) add("favourite")
        when (preset.mode) {
            CaptureMode.PHOTO -> {
                add("photo")
                if (preset.photoFormat.includesRaw) addAll(listOf("raw", "dng"))
                when (preset.multiFrame) {
                    MultiFrame.NIGHT -> addAll(listOf("night", "stack"))
                    MultiFrame.HDR -> addAll(listOf("hdr", "merge"))
                    MultiFrame.RAW_FUSION -> addAll(listOf("raw", "hdr", "merge"))
                    MultiFrame.OFF -> Unit
                    else -> add("merge")
                }
                when (preset.extension) {
                    ExtensionKind.NIGHT -> add("night")
                    ExtensionKind.HDR -> add("hdr")
                    ExtensionKind.BOKEH -> addAll(listOf("portrait", "bokeh", "blur"))
                    ExtensionKind.FACE_RETOUCH -> add("beauty")
                    else -> Unit
                }
                if (preset.smartAuto) addAll(listOf("smart", "auto"))
            }
            CaptureMode.VIDEO -> {
                add("video")
                when (preset.video.quality) {
                    VideoQuality.UHD -> addAll(listOf("4k", "uhd", "2160"))
                    VideoQuality.FHD -> addAll(listOf("1080", "1080p", "fhd"))
                    VideoQuality.HD -> addAll(listOf("720", "720p", "hd"))
                    VideoQuality.SD -> add("sd")
                }
                val fps = preset.video.fps
                add("$fps")
                add("${fps}fps")
                if (fps == 60) add("smooth")
                if (fps > ExposurePlanner.MAX_NORMAL_FPS) addAll(listOf("slow", "slowmo", "motion"))
                if (preset.options.hdrVideo == true) addAll(listOf("hdr", "hlg"))
            }
        }
        if (group == PresetGroup.NIGHT) add("night")
        if (preset.onTripod) add("tripod")
        when {
            preset.zoomRatio >= 1.5f -> addAll(listOf("zoom", "tele", "${zoomLabel(preset.zoomRatio)}x"))
            preset.zoomRatio < 0.95f -> addAll(listOf("wide", "ultrawide", "${zoomLabel(preset.zoomRatio)}x"))
        }
    }

    /**
     * How well [preset] matches [query]: 0 for no match, higher is better. Every word of the
     * query must match (name or keyword); the preset's score is the sum. Name prefix beats a
     * word start in the name, which beats a match on a setting, which beats a substring.
     */
    fun score(query: String, preset: CameraPreset): Int = score(query, preset, keywords(preset))

    private fun score(query: String, preset: CameraPreset, keywords: Set<String>): Int {
        val terms = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (terms.isEmpty()) return 0
        val name = normalize(preset.name)
        val nameWords = name.split(' ')
        var total = 0
        for (term in terms) {
            val best = maxOf(
                when {
                    name.startsWith(term) -> NAME_PREFIX
                    nameWords.any { it.startsWith(term) } -> NAME_WORD_PREFIX
                    term.length >= MIN_CONTAINS_LENGTH && name.contains(term) -> NAME_CONTAINS
                    else -> 0
                },
                when {
                    term in keywords -> KEYWORD_EXACT
                    keywords.any { it.startsWith(term) } -> KEYWORD_PREFIX
                    term.length >= MIN_CONTAINS_LENGTH && keywords.any { it.contains(term) } -> KEYWORD_CONTAINS
                    else -> 0
                },
            )
            if (best == 0) return 0
            total += best
        }
        return total
    }

    /**
     * [presets] that match [query], best first; ties keep the given order. A blank query returns
     * the list unchanged.
     */
    fun search(presets: List<CameraPreset>, query: String): List<CameraPreset> {
        if (query.isBlank()) return presets
        return presets.asSequence()
            .mapIndexed { index, preset -> Triple(preset, score(query, preset), index) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Triple<CameraPreset, Int, Int>> { it.second }.thenBy { it.third })
            .map { it.first }
            .toList()
    }

    private fun zoomLabel(zoom: Float): String {
        val rounded = kotlin.math.round(zoom * 10f) / 10f
        return if (rounded % 1f == 0f) rounded.toInt().toString() else rounded.toString()
    }
}
