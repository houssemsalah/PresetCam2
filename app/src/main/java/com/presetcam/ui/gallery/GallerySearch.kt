package com.presetcam.ui.gallery

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The gallery's search, as in the stock gallery's search box: every word typed has to match the
 * photo. A word matches a kind ("videos", "photos", "raw", "favourites"), a time ("today",
 * "yesterday", a month such as "dec" or "décembre", a year such as "2026"), or part of the
 * album, file name or PresetCam preset the photo was taken with. Accents and case are ignored,
 * so English and French words both work.
 *
 * Pure Kotlin, so the JVM tests check it without a phone.
 */
object GallerySearch {
    /** What a photo can be found by. [preset] is the PresetCam preset read from the photo, when known. */
    data class Fields(
        val isVideo: Boolean,
        val mimeType: String?,
        val favourite: Boolean,
        val timeMillis: Long,
        val album: String?,
        val displayName: String?,
        val preset: String?,
    )

    fun fields(item: GalleryItem, preset: String?): Fields =
        Fields(item.isVideo, item.mimeType, item.favourite, item.timeMillis, item.album, item.displayName, preset)

    /** The words of [query], folded (no accents, lower case); empty for a blank query. */
    fun words(query: String): List<String> = fold(query).split(' ', '\t', ',').filter { it.isNotBlank() }

    /** True when every word of [query] matches [fields]; a blank query matches everything. */
    fun matches(fields: Fields, query: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val words = words(query)
        if (words.isEmpty()) return true
        val day = Instant.ofEpochMilli(fields.timeMillis).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val text = listOfNotNull(fields.album, fields.displayName, fields.preset).joinToString(" ") { fold(it) }
        return words.all { word -> wordMatches(word, fields, day, today, text) }
    }

    /** [items] whose fields match [query], in their order; [presets] maps an item id to its preset. */
    fun filter(items: List<GalleryItem>, query: String, presets: Map<Long, String>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<GalleryItem> {
        if (words(query).isEmpty()) return items
        return items.filter { matches(fields(it, presets[it.id]), query, now, zone) }
    }

    /**
     * Quick searches for the chips under the search box: the kinds the list holds, then the
     * presets used most, at most [max] in all.
     */
    fun suggestions(items: List<GalleryItem>, presets: Map<Long, String>, max: Int = 8): List<String> {
        val out = ArrayList<String>()
        if (items.any { it.isVideo }) out += "Videos"
        if (items.any { it.favourite }) out += "Favourites"
        if (items.any { isRaw(it.mimeType) }) out += "RAW"
        presets.values.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .forEach { if (out.size < max) out += it.key }
        return out.take(max)
    }

    /**
     * The preset name PresetCam writes into a photo's EXIF description ("PresetCam preset: Film"),
     * or null when the text is not PresetCam's. Edited copies ("look Film 80%") count too.
     */
    fun presetFromDescription(description: String?): String? {
        val text = description?.trim() ?: return null
        if (!text.startsWith(DESCRIPTION_PREFIX)) return null
        return text.removePrefix(DESCRIPTION_PREFIX).trim().takeIf { it.isNotEmpty() }
    }

    const val DESCRIPTION_PREFIX: String = "PresetCam preset:"

    private fun wordMatches(word: String, fields: Fields, day: LocalDate, today: LocalDate, text: String): Boolean {
        when (word) {
            in VIDEO_WORDS -> return fields.isVideo
            in PHOTO_WORDS -> return !fields.isVideo
            in RAW_WORDS -> return isRaw(fields.mimeType) || text.contains(word)
            in FAVOURITE_WORDS -> return fields.favourite
            in TODAY_WORDS -> return day == today
            in YESTERDAY_WORDS -> return day == today.minusDays(1)
        }
        year(word)?.let { return day.year == it || text.contains(word) }
        month(word)?.let { return day.monthValue == it || text.contains(word) }
        return text.contains(word)
    }

    private fun isRaw(mime: String?): Boolean = mime != null && (mime.contains("dng", ignoreCase = true) || mime.contains("raw", ignoreCase = true))

    private fun year(word: String): Int? = word.takeIf { it.length == 4 && it.all(Char::isDigit) }?.toInt()?.takeIf { it in 1900..2200 }

    /** 1 to 12 when [word] is a month name, or the first three letters or more of one, in English or French. */
    private fun month(word: String): Int? {
        if (word.length < 3 || !word.all(Char::isLetter)) return null
        MONTHS.forEachIndexed { index, names -> if (names.any { it.startsWith(word) }) return index + 1 }
        return null
    }

    /** Lower case without accents, so "Décembre" finds "decembre" and the other way round. */
    fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()

    private val ACCENTS = Regex("\\p{Mn}+")

    private val VIDEO_WORDS = setOf("video", "videos", "clip", "clips")
    private val PHOTO_WORDS = setOf("photo", "photos", "picture", "pictures", "image", "images")
    private val RAW_WORDS = setOf("raw", "dng")
    private val FAVOURITE_WORDS = setOf("favourite", "favourites", "favorite", "favorites", "favori", "favoris", "heart", "hearts")
    private val TODAY_WORDS = setOf("today", "aujourdhui", "aujourd'hui")
    private val YESTERDAY_WORDS = setOf("yesterday", "hier")

    private val MONTHS: List<List<String>> = listOf(
        listOf("january", "janvier"),
        listOf("february", "fevrier"),
        listOf("march", "mars"),
        listOf("april", "avril"),
        listOf("may", "mai"),
        listOf("june", "juin"),
        listOf("july", "juillet"),
        listOf("august", "aout"),
        listOf("september", "septembre"),
        listOf("october", "octobre"),
        listOf("november", "novembre"),
        listOf("december", "decembre"),
    )
}
