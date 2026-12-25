package com.presetcam.domain.selftest

import java.util.Locale

/** One element of a screen as TalkBack sees it, with its bounds in pixels. */
data class UiNode(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val clickable: Boolean,
    /** The label TalkBack reads: its text or its content description, blank when none. */
    val name: String,
    /** The text it draws, if it is text. */
    val text: String?,
    /** True when the drawn text was cut short or runs out of its box. */
    val textOverflow: Boolean = false,
    /** Font size of its text in sp, when known. */
    val fontSp: Float? = null,
    /** Text contrast measured from the screen, when the text was sampled. */
    val contrast: Double? = null,
    /** Test tag, for the report. */
    val tag: String? = null,
    /** True when a scrolling list or the screen edge cuts part of it off, so its bounds show only the visible part. */
    val clipped: Boolean = false,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val describe: String get() = when {
        name.isNotBlank() -> "\"${name.take(40)}\""
        !tag.isNullOrBlank() -> "[$tag]"
        else -> "unnamed element at $left,$top"
    }
}

/** The screen a [UiNode] list was read from. */
data class ScreenInfo(val widthPx: Int, val heightPx: Int, val density: Float, val topInsetPx: Int = 0, val bottomInsetPx: Int = 0)

/**
 * The user experience checks on a screen's elements, the same ones Android's accessibility
 * scanner makes: tap target size, names, text that fits, readable sizes, contrast, on-screen
 * bounds and overlapping targets. Pure Kotlin, unit tested.
 */
object UxRules {
    const val MIN_TARGET_DP: Float = 48f
    /** Inline links and tiny icons tolerated a little under 48: the scanner's own leeway. */
    const val TARGET_LEEWAY_DP: Float = 2f
    const val MIN_TEXT_SP: Float = 11f
    const val MIN_CONTRAST: Double = 4.5
    const val MIN_CONTRAST_LARGE: Double = 3.0
    const val LARGE_TEXT_SP: Float = 18f
    const val OPEN_WARN_MS: Long = 800
    const val OPEN_FAIL_MS: Long = 2000

    fun check(code: String, nodes: List<UiNode>, screen: ScreenInfo, openMs: Long?): Judgement {
        val problems = mutableListOf<String>()
        val remarks = mutableListOf<String>()
        val metrics = linkedMapOf<String, Double>()
        val targets = nodes.filter { it.clickable && it.width > 0 && it.height > 0 }
        metrics["elements"] = nodes.size.toDouble()
        metrics["tap_targets"] = targets.size.toDouble()
        var status = CaseStatus.PASS
        var severity: Severity? = null
        fun flag(s: CaseStatus, sev: Severity) {
            if (order(s) > order(status)) status = s
            if (severity == null || sev.ordinal < severity!!.ordinal) severity = sev
        }
        val actual: String = when (code) {
            "OPEN" -> {
                val ms = openMs ?: -1
                metrics["open_ms"] = ms.toDouble()
                when {
                    ms < 0 -> { flag(CaseStatus.WARN, Severity.P3); "Opening time could not be measured" }
                    ms > OPEN_FAIL_MS -> { problems += "Took $ms ms to open (over $OPEN_FAIL_MS ms)"; flag(CaseStatus.FAIL, Severity.P1); "Opened in $ms ms" }
                    ms > OPEN_WARN_MS -> { problems += "Took $ms ms to open (aim under $OPEN_WARN_MS ms)"; flag(CaseStatus.WARN, Severity.P2); "Opened in $ms ms" }
                    else -> "Opened in $ms ms"
                }
            }
            "TAP" -> {
                val min = (MIN_TARGET_DP - TARGET_LEEWAY_DP) * screen.density
                // A control half scrolled out of a list measures only its visible part (the phone run
                // read a 48 dp settings row as 29 dp), so only whole controls count.
                val partial = targets.count { it.clipped }
                val small = targets.filter { !it.clipped && (it.width < min || it.height < min) }
                metrics["partly_scrolled_targets"] = partial.toDouble()
                if (partial > 0) remarks += "$partial tap targets were partly scrolled out of view and not measured"
                small.take(MAX_LISTED).forEach {
                    problems += "${it.describe} is %s x %s dp".format(Locale.US, dp(it.width, screen), dp(it.height, screen))
                }
                if (small.size > MAX_LISTED) problems += "and ${small.size - MAX_LISTED} more"
                metrics["small_targets"] = small.size.toDouble()
                metrics["smallest_target_dp"] = targets.filter { !it.clipped }.minOfOrNull { minOf(it.width, it.height) / screen.density.toDouble() } ?: 0.0
                if (small.isNotEmpty()) flag(if (small.size > 3) CaseStatus.FAIL else CaseStatus.WARN, Severity.P2)
                "${targets.size} tap targets, ${small.size} under 48 dp"
            }
            "NAME" -> {
                val unnamed = targets.filter { it.name.isBlank() }
                unnamed.take(MAX_LISTED).forEach { problems += "${it.describe} has no label for TalkBack" }
                if (unnamed.size > MAX_LISTED) problems += "and ${unnamed.size - MAX_LISTED} more"
                metrics["unnamed_targets"] = unnamed.size.toDouble()
                if (unnamed.isNotEmpty()) flag(if (unnamed.size > 2) CaseStatus.FAIL else CaseStatus.WARN, Severity.P2)
                "${targets.size - unnamed.size} of ${targets.size} tap targets have a name"
            }
            "TEXT" -> {
                val texts = nodes.filter { !it.text.isNullOrBlank() }
                val cut = texts.filter { it.textOverflow }
                cut.take(MAX_LISTED).forEach { problems += "\"${it.text!!.take(40)}\" does not fit its box" }
                if (cut.size > MAX_LISTED) problems += "and ${cut.size - MAX_LISTED} more"
                metrics["texts"] = texts.size.toDouble()
                metrics["cut_texts"] = cut.size.toDouble()
                if (cut.isNotEmpty()) flag(CaseStatus.WARN, Severity.P2)
                "${texts.size} texts, ${cut.size} cut off"
            }
            "SIZE" -> {
                val sized = nodes.filter { !it.text.isNullOrBlank() && it.fontSp != null }
                val tiny = sized.filter { it.fontSp!! < MIN_TEXT_SP - 0.25f }
                tiny.take(MAX_LISTED).forEach { problems += "\"${it.text!!.take(30)}\" is %.1f sp".format(Locale.US, it.fontSp) }
                if (tiny.size > MAX_LISTED) problems += "and ${tiny.size - MAX_LISTED} more"
                metrics["smallest_text_sp"] = sized.minOfOrNull { it.fontSp!!.toDouble() } ?: 0.0
                metrics["tiny_texts"] = tiny.size.toDouble()
                if (sized.isEmpty()) remarks += "Text sizes could not be read on this screen"
                if (tiny.isNotEmpty()) flag(CaseStatus.WARN, Severity.P3)
                "${sized.size} texts measured, ${tiny.size} under 11 sp"
            }
            "CONTRAST" -> {
                val sampled = nodes.filter { !it.text.isNullOrBlank() && it.contrast != null }
                val low = sampled.filter { n ->
                    val need = if ((n.fontSp ?: 0f) >= LARGE_TEXT_SP) MIN_CONTRAST_LARGE else MIN_CONTRAST
                    n.contrast!! < need
                }
                low.take(MAX_LISTED).forEach { problems += "\"${it.text!!.take(30)}\" has contrast %.1f:1".format(Locale.US, it.contrast) }
                if (low.size > MAX_LISTED) problems += "and ${low.size - MAX_LISTED} more"
                metrics["lowest_contrast"] = sampled.minOfOrNull { it.contrast!! } ?: 0.0
                metrics["low_contrast_texts"] = low.size.toDouble()
                if (sampled.isEmpty()) remarks += "Contrast could not be sampled on this screen"
                if (low.isNotEmpty()) flag(CaseStatus.WARN, Severity.P2)
                remarks += "Text over the live camera picture changes with the scene; it was measured once"
                "${sampled.size} texts sampled, ${low.size} below the contrast they need"
            }
            "BOUNDS" -> {
                val off = targets.filter { it.left < -1 || it.top < -1 || it.right > screen.widthPx + 1 || it.bottom > screen.heightPx + 1 }
                val underBars = targets.filter {
                    it !in off && (it.top < screen.topInsetPx - 1 || it.bottom > screen.heightPx - screen.bottomInsetPx + 1)
                }
                off.take(MAX_LISTED).forEach { problems += "${it.describe} is partly off the screen" }
                underBars.take(MAX_LISTED).forEach { remarks += "${it.describe} reaches under a system bar" }
                metrics["off_screen"] = off.size.toDouble()
                metrics["under_system_bars"] = underBars.size.toDouble()
                if (off.isNotEmpty()) flag(CaseStatus.WARN, Severity.P2)
                "${off.size} tap targets off the screen, ${underBars.size} under a system bar"
            }
            "OVERLAP" -> {
                val pairs = mutableListOf<Pair<UiNode, UiNode>>()
                for (i in targets.indices) {
                    for (j in i + 1 until targets.size) {
                        val a = targets[i]
                        val b = targets[j]
                        if (overlapShare(a, b) > 0.3 && !contains(a, b) && !contains(b, a)) pairs += a to b
                    }
                }
                pairs.take(MAX_LISTED).forEach { (a, b) -> problems += "${a.describe} overlaps ${b.describe}" }
                if (pairs.size > MAX_LISTED) problems += "and ${pairs.size - MAX_LISTED} more"
                metrics["overlapping_pairs"] = pairs.size.toDouble()
                if (pairs.isNotEmpty()) flag(CaseStatus.WARN, Severity.P2)
                "${pairs.size} pairs of overlapping tap targets"
            }
            else -> { flag(CaseStatus.ERROR, Severity.P3); "Unknown check $code" }
        }
        return Judgement(status, severity, actual, problems, remarks, metrics)
    }

    private fun order(s: CaseStatus): Int = when (s) {
        CaseStatus.PASS, CaseStatus.SKIP -> 0
        CaseStatus.WARN -> 1
        CaseStatus.FAIL -> 2
        CaseStatus.ERROR -> 3
    }

    private fun dp(px: Int, screen: ScreenInfo): String = "%.0f".format(Locale.US, px / screen.density)

    private fun overlapShare(a: UiNode, b: UiNode): Double {
        val w = minOf(a.right, b.right) - maxOf(a.left, b.left)
        val h = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
        if (w <= 0 || h <= 0) return 0.0
        val smaller = minOf(a.width.toLong() * a.height, b.width.toLong() * b.height).coerceAtLeast(1)
        return (w.toLong() * h).toDouble() / smaller
    }

    private fun contains(outer: UiNode, inner: UiNode): Boolean =
        inner.left >= outer.left && inner.top >= outer.top && inner.right <= outer.right && inner.bottom <= outer.bottom

    private const val MAX_LISTED = 8
}
