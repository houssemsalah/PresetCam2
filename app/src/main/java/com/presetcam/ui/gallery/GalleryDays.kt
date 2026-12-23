package com.presetcam.ui.gallery

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The gallery grid's date headers: "Today", "Yesterday", then "Monday 21 December" or "21 December 2025". */
object GalleryDays {
    /** Groups [items] (already newest first) under one header per day, keeping their order. */
    fun <T> group(items: List<T>, timeMillis: (T) -> Long, now: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): List<Pair<String, List<T>>> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val groups = LinkedHashMap<LocalDate, MutableList<T>>()
        items.forEach { item ->
            val day = Instant.ofEpochMilli(timeMillis(item)).atZone(zone).toLocalDate()
            groups.getOrPut(day) { mutableListOf() }.add(item)
        }
        return groups.map { (day, list) -> header(day, today, locale) to list }
    }

    fun header(day: LocalDate, today: LocalDate, locale: Locale = Locale.getDefault()): String = when {
        day == today -> "Today"
        day == today.minusDays(1) -> "Yesterday"
        day.isAfter(today.minusDays(7)) && !day.isAfter(today) -> day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale))
        day.year == today.year -> day.format(DateTimeFormatter.ofPattern("d MMMM", locale))
        else -> day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale))
    }

    /** When a photo was taken, as people say it: "Just now", "5 min ago", "Today, 14:32", "21 December 2025, 09:10". */
    fun moment(timeMillis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String {
        val ago = now - timeMillis
        if (ago in 0 until MINUTE_MS) return "Just now"
        if (ago in MINUTE_MS until HOUR_MS) return "${ago / MINUTE_MS} min ago"
        val at = Instant.ofEpochMilli(timeMillis).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return header(at.toLocalDate(), today, locale) + ", " + at.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }

    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 3_600_000L
}
