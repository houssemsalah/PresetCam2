package com.presetcam.domain.selftest

import java.util.Locale

/**
 * The full self-test's report, as Markdown (to paste in a chat), HTML (to open in a browser, with
 * the pictures) and CSV (one row per case, for a spreadsheet). Every case is listed with its id,
 * area, kind, configuration, steps, expected and actual result, status, severity, timings,
 * measurements, problems, remarks and pictures; cases not run yet are listed as left.
 */
object FullTestReport {
    fun counts(plan: List<TestCase>, snap: RunSnapshot): RunCounts = RunCounts.of(plan.size, latest(snap).values)

    /** The newest result of each case (a resumed case can have an older, interrupted result). */
    fun latest(snap: RunSnapshot): Map<String, CaseResult> = snap.results.associateBy { it.id }

    /** A full-size file the camera saved for a case, as the report lists it. */
    data class Original(val name: String, val detail: String, val src: String, val isPicture: Boolean)

    /**
     * What the app adds to a report: the phone's state now, the size of each picture, the original
     * camera files, how the HTML points at a picture (a path, or embedded data), and, for one part of
     * a split export, the cases that part holds.
     */
    data class Extras(
        val phoneNow: String? = null,
        val files: Map<String, String> = emptyMap(),
        val originals: Map<String, List<Original>> = emptyMap(),
        val src: (String) -> String = { it },
        val only: Set<String>? = null,
        val partNote: String? = null,
        /** The run before this one (its id and its results), to show what got better or worse. */
        val previousRun: String? = null,
        val previous: Map<String, CaseResult> = emptyMap(),
    )

    /** Shutter lag and save time of every camera case: (case, mode, zoom, tap to capture, tap to saved, save). */
    data class Speed(val id: String, val mode: String, val zoom: String, val lagMs: Long?, val savedMs: Long?, val saveMs: Long?)

    fun cameraSpeed(plan: List<TestCase>, snap: RunSnapshot): List<Speed> {
        val results = latest(snap)
        return plan.filter { it.needsCamera }.mapNotNull { tc ->
            val r = results[tc.id] ?: return@mapNotNull null
            val t = r.timingsMs
            val lag = t["shutter_to_frames"] ?: t["start_recording"]
            val saved = t["shutter_to_saved"] ?: t["stop_to_saved"]
            if (lag == null && saved == null) return@mapNotNull null
            Speed(tc.id, tc.config["mode"] ?: tc.config["preset"] ?: "", tc.config["zoom"] ?: "", lag, saved, t["save"])
        }
    }

    /**
     * A 0 to 10 score per part of the app, to compare runs: 10 x (passes + half the warnings) over
     * the cases that ran, with a fail of a P0 or P1 case costing double. Skipped cases don't count.
     */
    fun scoreCard(plan: List<TestCase>, snap: RunSnapshot): List<Pair<String, Double>> {
        val results = latest(snap)
        val groups = linkedMapOf<String, (TestCase) -> Boolean>(
            "Photo" to { it.area == TestArea.CAMERA && it.exec != CaseExec.CAMERA_VIDEO || it.area == TestArea.PRESET_CAPTURE },
            "Video" to { it.exec == CaseExec.CAMERA_VIDEO },
            "Editor" to { it.area in setOf(TestArea.DEVELOP, TestArea.TOOL, TestArea.PORTRAIT, TestArea.AI, TestArea.EXPORT) },
            "Presets and looks" to { it.area == TestArea.PRESET || it.area == TestArea.LOOK },
            "Speed" to { it.kind == TestKind.PERFORMANCE || it.area == TestArea.ENGINE },
            "UX and usability" to { it.area == TestArea.UX || it.area == TestArea.USABILITY },
        )
        return groups.mapNotNull { (name, test) ->
            var got = 0.0
            var of = 0.0
            plan.filter(test).forEach { tc ->
                val r = results[tc.id] ?: return@forEach
                val weight = if ((r.severity ?: tc.severity) <= Severity.P1) 2.0 else 1.0
                when (r.status) {
                    CaseStatus.PASS -> { got += 1.0; of += 1.0 }
                    CaseStatus.WARN -> { got += 0.5; of += 1.0 }
                    CaseStatus.FAIL, CaseStatus.ERROR -> of += weight
                    CaseStatus.SKIP -> Unit
                }
            }
            if (of == 0.0) null else name to (10.0 * got / of)
        }
    }

    /** Battery used per area, in mAh, from each case's measured battery use. */
    fun batteryByArea(plan: List<TestCase>, snap: RunSnapshot): Map<TestArea, Double> {
        val results = latest(snap)
        return plan.groupBy { it.area }.mapValues { (_, cs) -> cs.sumOf { results[it.id]?.metrics?.get("battery_used_mah") ?: 0.0 } }.filterValues { it > 0.0 }
    }

    /** One case that changed since the last run. */
    data class Change(val id: String, val what: String, val better: Boolean)

    /** What got better or worse since the last run: status, and time when it moved a lot. */
    fun changes(snap: RunSnapshot, previous: Map<String, CaseResult>): List<Change> {
        if (previous.isEmpty()) return emptyList()
        return latest(snap).values.mapNotNull { now ->
            val was = previous[now.id] ?: return@mapNotNull null
            if (now.status == CaseStatus.SKIP || was.status == CaseStatus.SKIP) return@mapNotNull null
            val r = rank(now.status) - rank(was.status)
            when {
                r < 0 -> Change(now.id, "${was.status.label} then, ${now.status.label} now", better = true)
                r > 0 -> Change(now.id, "${was.status.label} then, ${now.status.label} now", better = false)
                now.durationMs > 500 + was.durationMs * 3 / 2 -> Change(now.id, "slower: ${was.durationMs} ms then, ${now.durationMs} ms now", better = false)
                was.durationMs > 500 + now.durationMs * 3 / 2 -> Change(now.id, "faster: ${was.durationMs} ms then, ${now.durationMs} ms now", better = true)
                else -> null
            }
        }
    }

    /**
     * What kind of run this was, when it was not a full one (R 1.23.24): a quick run of 44 cases
     * read as "472 of 472 cases done" with 428 skipped, so a reader took it for a full run and its
     * 4-photo score card for the camera's score. Null for a full run.
     */
    fun runScope(snap: RunSnapshot): String? {
        val results = latest(snap).values
        val quick = results.count { r -> r.status == CaseStatus.SKIP && r.remarks.any { it.startsWith("Left out of the quick run") } }
        val leftOut = results.count { r -> r.status == CaseStatus.SKIP && r.remarks.any { it.startsWith("Left out when the run was started") || it.startsWith("An optional run") } }
        val tested = results.count { it.status != CaseStatus.SKIP }
        return when {
            quick > 0 -> "Quick run: $tested cases tested, ${quick + leftOut} left out (a full run tests every case; the score card covers only the cases tested)"
            leftOut > 0 -> "Part run: $tested cases tested, $leftOut left out when the run was started"
            else -> null
        }
    }

    private val clock = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun time(ms: Long): String = if (ms <= 0L) "" else synchronized(clock) { clock.format(java.util.Date(ms)) }

    /** The ten cases that took longest. */
    fun slowest(snap: RunSnapshot, n: Int = 10): List<CaseResult> = latest(snap).values.sortedByDescending { it.durationMs }.take(n)

    /** First case start to last case end, as a clock time span. */
    fun span(snap: RunSnapshot): String {
        val rs = latest(snap).values.filter { it.startedAt > 0L }
        if (rs.isEmpty()) return ""
        val first = rs.minOf { it.startedAt }
        val last = rs.maxOf { it.startedAt + it.durationMs }
        return "${time(first)} to ${time(last)} (${duration(last - first)} on the clock)"
    }

    private fun pictureLine(path: String, x: Extras): String = x.files[path]?.let { "$path ($it)" } ?: path

    fun markdown(plan: List<TestCase>, snap: RunSnapshot, x: Extras = Extras()): String = buildString {
        val results = latest(snap)
        val c = RunCounts.of(plan.size, results.values)
        val info = snap.info
        appendLine("# Lumora full self-test")
        appendLine()
        appendLine("- **Run:** ${info.runId}, started ${info.startedAt}")
        appendLine("- **State:** ${snap.phase.label}, ${c.done} of ${c.total} cases done, ${c.left} left, ${duration(snap.activeMs)} of testing")
        runScope(snap)?.let { appendLine("- **Kind of run:** $it") }
        appendLine("- **App:** ${info.appVersion}")
        appendLine("- **Phone:** ${info.device}, Android ${info.android}, screen ${info.screen}")
        if (info.phoneAtStart.isNotEmpty()) appendLine("- **Phone at start:** ${info.phoneAtStart}")
        if (info.buildNote.isNotEmpty()) appendLine("- **Build:** ${info.buildNote}")
        x.phoneNow?.let { appendLine("- **Phone now:** $it") }
        span(snap).takeIf { it.isNotEmpty() }?.let { appendLine("- **Time:** ${duration(snap.activeMs)} of testing, $it") }
        appendLine("- **Results:** ${c.pass} pass, ${c.warn} warning, ${c.fail} fail, ${c.error} error, ${c.skip} skipped")
        snap.note?.let { appendLine("- **Note:** $it") }
        x.partNote?.let { appendLine("- **This file:** $it") }
        appendLine()
        val score = scoreCard(plan, snap)
        if (score.isNotEmpty()) {
            appendLine(if (runScope(snap) != null) "## Score card (cases tested in this run only)" else "## Score card")
            appendLine()
            appendLine(score.joinToString(" · ") { "**${it.first}** ${"%.1f".format(Locale.US, it.second)}/10" })
            appendLine()
        }
        val slow = slowest(snap)
        if (slow.isNotEmpty()) {
            val titles = plan.associateBy { it.id }
            appendLine("## Slowest ${slow.size} cases")
            appendLine()
            appendLine("| Case | Title | Status | Time |")
            appendLine("|---|---|---|---|")
            slow.forEach { appendLine("| ${it.id} | ${titles[it.id]?.title ?: ""} | ${it.status.label} | ${it.durationMs} ms |") }
            appendLine()
        }
        val speed = cameraSpeed(plan, snap)
        if (speed.isNotEmpty()) {
            appendLine("## Camera speed by mode")
            appendLine()
            appendLine("| Case | Mode | Zoom | Tap to capture | Tap to saved | Save |")
            appendLine("|---|---|---|---|---|---|")
            speed.forEach { appendLine("| ${it.id} | ${it.mode} | ${it.zoom} | ${it.lagMs?.let { v -> "$v ms" } ?: ""} | ${it.savedMs?.let { v -> "$v ms" } ?: ""} | ${it.saveMs?.let { v -> "$v ms" } ?: ""} |") }
            appendLine()
        }
        val battery = batteryByArea(plan, snap)
        if (battery.isNotEmpty()) {
            appendLine("## Battery used by area")
            appendLine()
            battery.forEach { (a, mah) -> appendLine("- ${a.label}: ${num(mah)} mAh") }
            appendLine("- Total: ${num(battery.values.sum())} mAh")
            appendLine()
        }
        val ch = changes(snap, x.previous)
        if (x.previousRun != null) {
            appendLine("## Since the last run (${x.previousRun})")
            appendLine()
            if (ch.isEmpty()) appendLine("No case changed its result, and no time moved by more than half.")
            ch.filter { !it.better }.forEach { appendLine("- Worse: **${it.id}** ${it.what}") }
            ch.filter { it.better }.forEach { appendLine("- Better: **${it.id}** ${it.what}") }
            appendLine()
        }
        appendLine("## Summary by area")
        appendLine()
        appendLine("| Area | Cases | Done | Pass | Warn | Fail | Error | Skip | Time |")
        appendLine("|---|---|---|---|---|---|---|---|---|")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area }
            if (cases.isEmpty()) return@forEach
            val rs = cases.mapNotNull { results[it.id] }
            val ac = RunCounts.of(cases.size, rs)
            appendLine("| ${area.label} | ${ac.total} | ${ac.done} | ${ac.pass} | ${ac.warn} | ${ac.fail} | ${ac.error} | ${ac.skip} | ${duration(rs.sumOf { it.durationMs })} |")
        }
        appendLine()
        val problems = plan.mapNotNull { tc -> results[tc.id]?.takeIf { it.status.isProblem }?.let { tc to it } }
            .sortedWith(compareBy({ rank(it.second.status) * -1 }, { (it.second.severity ?: it.first.severity).ordinal }))
        appendLine("## Problems (${problems.size})")
        appendLine()
        if (problems.isEmpty()) appendLine("None so far.")
        problems.forEach { (tc, r) ->
            val sev = r.severity ?: tc.severity
            appendLine("- **${tc.id}** ${r.status.label}, ${sev.label}: ${tc.title}. ${r.problems.firstOrNull() ?: r.actual}")
        }
        appendLine()
        appendLine(if (x.only == null) "## All cases" else "## Cases in this file")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area }
            if (cases.none { x.only == null || it.id in x.only }) return@forEach
            appendLine()
            appendLine("### ${area.label}")
            cases.filter { x.only == null || it.id in x.only }.forEach { tc ->
                val r = results[tc.id]
                appendLine()
                appendLine("#### ${tc.id}: ${tc.title}")
                appendLine()
                appendLine("- **Status:** ${statusOf(tc, r, snap)}${r?.let { ", ${it.durationMs} ms" } ?: ""}")
                appendLine("- **Area:** ${tc.area.label}")
                r?.startedAt?.takeIf { it > 0L }?.let { appendLine("- **Started:** ${time(it)}") }
                x.previous[tc.id]?.let { appendLine("- **Last run:** ${it.status.label}, ${it.durationMs} ms") }
                appendLine("- **Kind:** ${tc.kind.label}; severity if it fails: ${tc.severity.label}")
                if (tc.config.isNotEmpty()) appendLine("- **Config:** ${tc.config.entries.joinToString("; ") { "${it.key} ${it.value}" }}")
                appendLine("- **Steps:** ${tc.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString(" ")}")
                appendLine("- **Expected:** ${tc.expected}")
                if (r != null) {
                    appendLine("- **Actual:** ${r.actual}")
                    if (r.timingsMs.isNotEmpty()) appendLine("- **Timings:** ${r.timingsMs.entries.joinToString("; ") { "${label(it.key)} ${it.value} ms" }}")
                    if (r.metrics.isNotEmpty()) appendLine("- **Measured:** ${r.metrics.entries.joinToString("; ") { "${label(it.key)} ${num(it.value)}" }}")
                    r.problems.forEach { appendLine("- **Problem:** $it") }
                    r.remarks.forEach { appendLine("- **Remark:** $it") }
                    if (r.images.isNotEmpty()) appendLine("- **Pictures:** ${r.images.joinToString(", ") { pictureLine(it, x) }}")
                }
                x.originals[tc.id]?.takeIf { it.isNotEmpty() }?.let { o -> appendLine("- **Full-size files:** ${o.joinToString(", ") { "${it.name} (${it.detail})" }}") }
            }
        }
    }

    fun csv(plan: List<TestCase>, snap: RunSnapshot): String = buildString {
        val results = latest(snap)
        appendLine(
            listOf(
                "id", "area", "kind", "title", "status", "severity", "started_at", "duration_ms", "config", "steps", "expected", "actual",
                "timings_ms", "metrics", "problems", "remarks", "images",
            ).joinToString(",") { cell(it) },
        )
        plan.forEach { tc ->
            val r = results[tc.id]
            appendLine(
                listOf(
                    tc.id,
                    tc.area.label,
                    tc.kind.label,
                    tc.title,
                    statusOf(tc, r, snap),
                    (r?.severity ?: if (r?.status?.isProblem == true) tc.severity else null)?.label ?: "",
                    r?.startedAt?.let { time(it) } ?: "",
                    r?.durationMs?.toString() ?: "",
                    tc.config.entries.joinToString("; ") { "${it.key}=${it.value}" },
                    tc.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString(" "),
                    tc.expected,
                    r?.actual ?: "",
                    r?.timingsMs?.entries?.joinToString("; ") { "${it.key}=${it.value}" } ?: "",
                    r?.metrics?.entries?.joinToString("; ") { "${it.key}=${num(it.value)}" } ?: "",
                    r?.problems?.joinToString(" | ") ?: "",
                    r?.remarks?.joinToString(" | ") ?: "",
                    r?.images?.joinToString(" ") ?: "",
                ).joinToString(",") { cell(it) },
            )
        }
    }

    fun html(plan: List<TestCase>, snap: RunSnapshot, x: Extras = Extras()): String = buildString {
        val results = latest(snap)
        val c = RunCounts.of(plan.size, results.values)
        val info = snap.info
        append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        append("<title>Lumora self-test ${esc(info.runId)}</title><style>")
        append(
            "body{font:14px/1.45 system-ui,sans-serif;background:#111;color:#eee;margin:0;padding:16px;max-width:1100px}" +
                "h1{font-size:22px}h2{font-size:18px;margin-top:28px}table{border-collapse:collapse;width:100%}" +
                "td,th{border-bottom:1px solid #333;padding:6px 8px;text-align:left;vertical-align:top}" +
                ".PASS{color:#7bd88f}.WARN{color:#f4c35a}.FAIL,.ERROR{color:#ff6b6b}.SKIP,.LEFT{color:#999}" +
                "details{border-bottom:1px solid #2a2a2a;padding:6px 0}summary{cursor:pointer}" +
                ".meta{color:#aaa}.kv{color:#ccc}img{max-width:240px;max-height:240px;margin:4px;border-radius:6px}img.full{max-width:100%;max-height:none}a{color:#9cf}" +
                "input{background:#222;color:#eee;border:1px solid #444;border-radius:8px;padding:8px;width:100%;box-sizing:border-box}",
        )
        append("</style></head><body>")
        append("<h1>Lumora full self-test</h1><p class=\"meta\">")
        append("Run ${esc(info.runId)}, started ${esc(info.startedAt)}<br>")
        append("${esc(snap.phase.label)}: ${c.done} of ${c.total} done, ${c.left} left, ${duration(snap.activeMs)} of testing<br>")
        runScope(snap)?.let { append("<b>${esc(it)}</b><br>") }
        append("App ${esc(info.appVersion)} on ${esc(info.device)}, Android ${esc(info.android)}, ${esc(info.screen)}<br>")
        append("<span class=\"PASS\">${c.pass} pass</span>, <span class=\"WARN\">${c.warn} warning</span>, ")
        append("<span class=\"FAIL\">${c.fail} fail</span>, <span class=\"ERROR\">${c.error} error</span>, <span class=\"SKIP\">${c.skip} skipped</span></p>")
        if (info.phoneAtStart.isNotEmpty()) append("<p class=meta>Phone at start: ${esc(info.phoneAtStart)}")
        x.phoneNow?.let { append("<br>Phone now: ${esc(it)}") }
        if (info.buildNote.isNotEmpty()) append("<p class=meta><b>${esc(info.buildNote)}</b>")
        span(snap).takeIf { it.isNotEmpty() }?.let { append("<br>Time: ${esc(it)}") }
        append("</p>")
        snap.note?.let { append("<p>${esc(it)}</p>") }
        x.partNote?.let { append("<p><b>${esc(it)}</b></p>") }
        val score = scoreCard(plan, snap)
        if (score.isNotEmpty()) {
            append("<h2>Score card</h2><table><tr>")
            score.forEach { append("<th>${esc(it.first)}</th>") }
            append("</tr><tr>")
            score.forEach { val v = it.second; append("<td class=${if (v >= 9) "PASS" else if (v >= 7) "WARN" else "FAIL"} style=\"font-size:22px\">${"%.1f".format(Locale.US, v)}</td>") }
            append("</tr></table>")
        }
        val slow = slowest(snap)
        if (slow.isNotEmpty()) {
            val titles = plan.associateBy { it.id }
            append("<h2>Slowest ${slow.size} cases</h2><table><tr><th>Case</th><th>Title</th><th>Status</th><th>Time</th></tr>")
            slow.forEach { append("<tr><td>${esc(it.id)}</td><td>${esc(titles[it.id]?.title ?: "")}</td><td class=${it.status.name}>${esc(it.status.label)}</td><td>${it.durationMs} ms</td></tr>") }
            append("</table>")
        }
        val speed = cameraSpeed(plan, snap)
        if (speed.isNotEmpty()) {
            append("<h2>Camera speed by mode</h2><table><tr><th>Case</th><th>Mode</th><th>Zoom</th><th>Tap to capture</th><th>Tap to saved</th><th>Save</th></tr>")
            speed.forEach { append("<tr><td>${esc(it.id)}</td><td>${esc(it.mode)}</td><td>${esc(it.zoom)}</td><td>${it.lagMs?.let { v -> "$v ms" } ?: ""}</td><td>${it.savedMs?.let { v -> "$v ms" } ?: ""}</td><td>${it.saveMs?.let { v -> "$v ms" } ?: ""}</td></tr>") }
            append("</table>")
        }
        val battery = batteryByArea(plan, snap)
        if (battery.isNotEmpty()) {
            append("<h2>Battery used by area</h2><table>")
            battery.forEach { (a, mah) -> append("<tr><td>${esc(a.label)}</td><td>${num(mah)} mAh</td></tr>") }
            append("<tr><th>Total</th><th>${num(battery.values.sum())} mAh</th></tr></table>")
        }
        val ch = changes(snap, x.previous)
        if (x.previousRun != null) {
            append("<h2>Since the last run (${esc(x.previousRun)})</h2>")
            if (ch.isEmpty()) append("<p>No case changed its result, and no time moved by more than half.</p>")
            else {
                append("<table>")
                ch.sortedBy { it.better }.forEach { append("<tr><td class=${if (it.better) "PASS" else "FAIL"}>${if (it.better) "Better" else "Worse"}</td><td>${esc(it.id)}</td><td>${esc(it.what)}</td></tr>") }
                append("</table>")
            }
        }
        append("<h2>By area</h2><table><tr><th>Area</th><th>Cases</th><th>Done</th><th>Pass</th><th>Warn</th><th>Fail</th><th>Error</th><th>Skip</th><th>Time</th></tr>")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area }
            if (cases.isEmpty()) return@forEach
            val rs = cases.mapNotNull { results[it.id] }
            val ac = RunCounts.of(cases.size, rs)
            append("<tr><td>${esc(area.label)}</td><td>${ac.total}</td><td>${ac.done}</td><td class=PASS>${ac.pass}</td><td class=WARN>${ac.warn}</td>")
            append("<td class=FAIL>${ac.fail}</td><td class=ERROR>${ac.error}</td><td class=SKIP>${ac.skip}</td><td>${duration(rs.sumOf { it.durationMs })}</td></tr>")
        }
        append("</table><h2>${if (x.only == null) "Cases" else "Cases in this file"}</h2><input id=q placeholder=\"Filter by id, title, status or text\" oninput=\"f()\">")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area && (x.only == null || it.id in x.only) }
            if (cases.isEmpty()) return@forEach
            append("<h2>${esc(area.label)}</h2>")
            cases.forEach { tc ->
                val r = results[tc.id]
                val st = r?.status?.name ?: "LEFT"
                append("<details class=case><summary><span class=$st>${esc(statusOf(tc, r, snap))}</span> <b>${esc(tc.id)}</b> ${esc(tc.title)}")
                r?.let { append(" <span class=meta>${it.durationMs} ms</span>") }
                append("</summary><table>")
                row("Area", tc.area.label)
                row("Kind", "${tc.kind.label}; severity if it fails: ${tc.severity.label}")
                if (tc.config.isNotEmpty()) row("Config", tc.config.entries.joinToString("; ") { "${it.key}: ${it.value}" })
                row("Steps", tc.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"))
                row("Expected", tc.expected)
                if (r != null) {
                    if (r.startedAt > 0L) row("Started", "${time(r.startedAt)}, took ${r.durationMs} ms")
                    x.previous[tc.id]?.let { row("Last run", "${it.status.label}, ${it.durationMs} ms") }
                    row("Actual", r.actual)
                    r.severity?.let { row("Severity", it.label) }
                    if (r.timingsMs.isNotEmpty()) row("Timings", r.timingsMs.entries.joinToString("\n") { "${label(it.key)}: ${it.value} ms" })
                    if (r.metrics.isNotEmpty()) row("Measured", r.metrics.entries.joinToString("\n") { "${label(it.key)}: ${num(it.value)}" })
                    if (r.problems.isNotEmpty()) row("Problems", r.problems.joinToString("\n"))
                    if (r.remarks.isNotEmpty()) row("Remarks", r.remarks.joinToString("\n"))
                    if (r.images.isNotEmpty()) row("Pictures", r.images.joinToString("\n") { pictureLine(it, x) })
                }
                val originals = x.originals[tc.id].orEmpty()
                if (originals.isNotEmpty()) row("Full-size files", originals.joinToString("\n") { "${it.name} (${it.detail})" })
                append("</table>")
                r?.images?.forEach { val src = esc(x.src(it)); append("<img loading=lazy src=\"$src\" alt=\"${esc(it)}\">") }
                originals.forEach { o ->
                    if (o.isPicture) append("<div><img class=full loading=lazy src=\"${esc(o.src)}\" alt=\"${esc(o.name)}\"><br><span class=meta>${esc(o.name)}, ${esc(o.detail)}</span></div>")
                    else append("<div><a download=\"${esc(o.name)}\" href=\"${esc(o.src)}\">Download ${esc(o.name)}</a> <span class=meta>${esc(o.detail)}</span></div>")
                }
                append("</details>")
            }
        }
        append("<script>function f(){var q=document.getElementById('q').value.toLowerCase();")
        append("document.querySelectorAll('details.case').forEach(function(d){d.style.display=d.textContent.toLowerCase().indexOf(q)<0?'none':''})}</script>")
        append("</body></html>")
    }

    /**
     * A photo viewer: every picture of the run as a large grid, each with its case, settings and
     * result; tap one to see it full screen, arrows to move. Editor and preset cases show their
     * before and after strips side by side.
     */
    fun viewer(plan: List<TestCase>, snap: RunSnapshot, x: Extras = Extras()): String = buildString {
        val results = latest(snap)
        append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        append("<title>Lumora self-test photos ${esc(snap.info.runId)}</title><style>")
        append(
            "body{font:14px/1.4 system-ui,sans-serif;background:#000;color:#eee;margin:0;padding:12px}" +
                ".grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(320px,1fr));gap:12px}" +
                ".card{background:#111;border-radius:10px;padding:8px}.card img{width:100%;border-radius:6px;cursor:zoom-in;display:block;margin-bottom:6px}" +
                ".meta{color:#aaa;font-size:12px}.PASS{color:#7bd88f}.WARN{color:#f4c35a}.FAIL,.ERROR{color:#ff6b6b}.SKIP{color:#999}" +
                "#lb{position:fixed;inset:0;background:#000e;display:none;align-items:center;justify-content:center;flex-direction:column}" +
                "#lb img{max-width:100vw;max-height:88vh}#lb p{margin:8px;color:#ccc}h2{font-size:16px;margin:20px 0 8px}",
        )
        append("</style></head><body><h1>Lumora self-test photos</h1><p class=meta>Run ${esc(snap.info.runId)}, ${esc(snap.info.device)}, ${esc(snap.info.appVersion)}. Tap a picture to see it full screen; left and right arrows move.</p>")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area && (x.only == null || it.id in x.only) }.filter { tc ->
                results[tc.id]?.images?.isNotEmpty() == true || x.originals[tc.id].orEmpty().any { it.isPicture }
            }
            if (cases.isEmpty()) return@forEach
            append("<h2>${esc(area.label)}</h2><div class=grid>")
            cases.forEach { tc ->
                val r = results[tc.id]
                val caption = "${tc.id} ${tc.title}"
                append("<div class=card>")
                x.originals[tc.id].orEmpty().filter { it.isPicture }.forEach { o ->
                    append("<img loading=lazy src=\"${esc(o.src)}\" data-c=\"${esc("$caption, full size: ${o.detail}")}\">")
                }
                r?.images?.forEach { path ->
                    append("<img loading=lazy src=\"${esc(x.src(path))}\" data-c=\"${esc("$caption, ${pictureLine(path, x)}")}\">")
                }
                append("<b>${esc(tc.id)}</b> ${esc(tc.title)}<br>")
                r?.let { append("<span class=${it.status.name}>${esc(it.status.label)}</span> <span class=meta>${it.durationMs} ms</span><br>") }
                if (tc.config.isNotEmpty()) append("<span class=meta>${esc(tc.config.entries.joinToString("; ") { "${it.key}: ${it.value}" })}</span><br>")
                r?.metrics?.takeIf { it.isNotEmpty() }?.let { m -> append("<span class=meta>${esc(m.entries.take(8).joinToString("; ") { "${label(it.key)} ${num(it.value)}" })}</span>") }
                append("</div>")
            }
            append("</div>")
        }
        append("<div id=lb onclick=\"this.style.display='none'\"><img id=lbi><p id=lbc></p></div><script>")
        append("var a=[].slice.call(document.querySelectorAll('.card img')),k=0;function show(i){k=(i+a.length)%a.length;document.getElementById('lbi').src=a[k].src;")
        append("document.getElementById('lbc').textContent=a[k].dataset.c;document.getElementById('lb').style.display='flex'}")
        append("a.forEach(function(e,i){e.onclick=function(){show(i)}});document.onkeydown=function(e){if(document.getElementById('lb').style.display!='flex')return;")
        append("if(e.key=='ArrowRight')show(k+1);if(e.key=='ArrowLeft')show(k-1);if(e.key=='Escape')document.getElementById('lb').style.display='none'}</script></body></html>")
    }

    private fun StringBuilder.row(k: String, v: String) {
        append("<tr><th>${esc(k)}</th><td class=kv>${esc(v).replace("\n", "<br>")}</td></tr>")
    }

    private fun statusOf(tc: TestCase, r: CaseResult?, snap: RunSnapshot): String = when {
        r != null -> r.status.label
        snap.current == tc.id -> "Running"
        else -> "Not run yet"
    }

    private fun rank(s: CaseStatus): Int = when (s) {
        CaseStatus.ERROR -> 3
        CaseStatus.FAIL -> 2
        CaseStatus.WARN -> 1
        else -> 0
    }

    fun duration(ms: Long): String {
        val s = ms / 1000
        return when {
            s < 60 -> "${s}s"
            s < 3600 -> "${s / 60}m ${s % 60}s"
            else -> "${s / 3600}h ${(s % 3600) / 60}m"
        }
    }

    fun label(key: String): String = key.replace('_', ' ')

    fun num(v: Double): String = when {
        v.isNaN() -> "n/a"
        v == v.toLong().toDouble() && kotlin.math.abs(v) < 1e12 -> v.toLong().toString()
        kotlin.math.abs(v) >= 100 -> "%.0f".format(Locale.US, v)
        kotlin.math.abs(v) >= 1 -> "%.2f".format(Locale.US, v)
        else -> "%.3f".format(Locale.US, v)
    }

    private fun cell(s: String): String {
        val needs = s.contains(',') || s.contains('"') || s.contains('\n')
        val v = s.replace("\"", "\"\"").replace("\n", " ")
        return if (needs) "\"$v\"" else v
    }

    fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
