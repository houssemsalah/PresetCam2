package com.presetcam.domain.settings

import java.util.Locale

/**
 * The search at the top of Settings: a row matches when every word typed is found in its title,
 * summary, group or choices, in any order and any case ("hdr video" finds "Video HDR").
 */
object SettingsQuery {

    fun words(query: String): List<String> =
        query.lowercase(Locale.ROOT).split(' ', '\t', ',').map { it.trim() }.filter { it.isNotEmpty() }

    fun matches(query: String, vararg texts: String?): Boolean {
        val wanted = words(query)
        if (wanted.isEmpty()) return true
        val hay = texts.filterNotNull().joinToString(" ").lowercase(Locale.ROOT)
        return wanted.all { hay.contains(it) }
    }
}
