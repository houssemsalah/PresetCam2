package com.presetcam.ui.components

import java.util.Locale

/**
 * What the recording timer shows and says. The shown time ticks every second; the spoken text
 * changes at most every [SPOKEN_STEP_S] seconds, so TalkBack (a polite live region) reports the
 * length now and then instead of every second.
 */
internal object RecordingClock {
    const val SPOKEN_STEP_S = 10L

    fun display(elapsedNanos: Long): String {
        val total = (elapsedNanos / NANOS_PER_SECOND).coerceAtLeast(0)
        val hours = total / 3600
        val minutes = (total / 60) % 60
        val seconds = total % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun spoken(elapsedNanos: Long): String {
        val total = (elapsedNanos / NANOS_PER_SECOND).coerceAtLeast(0)
        val rounded = total / SPOKEN_STEP_S * SPOKEN_STEP_S
        if (rounded == 0L) return "Recording"
        val minutes = rounded / 60
        val seconds = rounded % 60
        val parts = buildList {
            if (minutes > 0) add(if (minutes == 1L) "1 minute" else "$minutes minutes")
            if (seconds > 0) add("$seconds seconds")
        }
        return "Recording, " + parts.joinToString(" ")
    }

    private const val NANOS_PER_SECOND = 1_000_000_000L
}

/**
 * The notices chip: the first notice and how many more, folded; every notice when opened. It
 * shrinks to an icon with the count after [COMPACT_AFTER_MS], so it stops covering the frame.
 */
internal object Notices {
    const val COMPACT_AFTER_MS = 6_000L

    fun folded(lines: List<String>): String? = when (lines.size) {
        0 -> null
        1 -> lines[0]
        else -> "${lines[0]} · ${lines.size - 1} more"
    }

    /** What TalkBack reads for the chip, folded or compact. */
    fun spoken(lines: List<String>): String = when (lines.size) {
        0 -> ""
        1 -> "Notice: ${lines[0]}"
        else -> "${lines.size} notices. ${lines[0]}"
    }
}
