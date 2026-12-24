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

    fun markdown(plan: List<TestCase>, snap: RunSnapshot): String = buildString {
        val results = latest(snap)
        val c = RunCounts.of(plan.size, results.values)
        val info = snap.info
        appendLine("# PresetCam full self-test")
        appendLine()
        appendLine("- **Run:** ${info.runId}, started ${info.startedAt}")
        appendLine("- **State:** ${snap.phase.label}, ${c.done} of ${c.total} cases done, ${c.left} left, ${duration(snap.activeMs)} of testing")
        appendLine("- **App:** ${info.appVersion}")
        appendLine("- **Phone:** ${info.device}, Android ${info.android}, screen ${info.screen}")
        appendLine("- **Results:** ${c.pass} pass, ${c.warn} warning, ${c.fail} fail, ${c.error} error, ${c.skip} skipped")
        snap.note?.let { appendLine("- **Note:** $it") }
        appendLine()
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
        appendLine("## All cases")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area }
            if (cases.isEmpty()) return@forEach
            appendLine()
            appendLine("### ${area.label}")
            cases.forEach { tc ->
                val r = results[tc.id]
                appendLine()
                appendLine("#### ${tc.id}: ${tc.title}")
                appendLine()
                appendLine("- **Status:** ${statusOf(tc, r, snap)}${r?.let { ", ${it.durationMs} ms" } ?: ""}")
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
                    if (r.images.isNotEmpty()) appendLine("- **Pictures:** ${r.images.joinToString(", ")}")
                }
            }
        }
    }

    fun csv(plan: List<TestCase>, snap: RunSnapshot): String = buildString {
        val results = latest(snap)
        appendLine(
            listOf(
                "id", "area", "kind", "title", "status", "severity", "duration_ms", "config", "steps", "expected", "actual",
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

    fun html(plan: List<TestCase>, snap: RunSnapshot): String = buildString {
        val results = latest(snap)
        val c = RunCounts.of(plan.size, results.values)
        val info = snap.info
        append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        append("<title>PresetCam self-test ${esc(info.runId)}</title><style>")
        append(
            "body{font:14px/1.45 system-ui,sans-serif;background:#111;color:#eee;margin:0;padding:16px;max-width:1100px}" +
                "h1{font-size:22px}h2{font-size:18px;margin-top:28px}table{border-collapse:collapse;width:100%}" +
                "td,th{border-bottom:1px solid #333;padding:6px 8px;text-align:left;vertical-align:top}" +
                ".PASS{color:#7bd88f}.WARN{color:#f4c35a}.FAIL,.ERROR{color:#ff6b6b}.SKIP,.LEFT{color:#999}" +
                "details{border-bottom:1px solid #2a2a2a;padding:6px 0}summary{cursor:pointer}" +
                ".meta{color:#aaa}.kv{color:#ccc}img{max-width:240px;max-height:240px;margin:4px;border-radius:6px}" +
                "input{background:#222;color:#eee;border:1px solid #444;border-radius:8px;padding:8px;width:100%;box-sizing:border-box}",
        )
        append("</style></head><body>")
        append("<h1>PresetCam full self-test</h1><p class=\"meta\">")
        append("Run ${esc(info.runId)}, started ${esc(info.startedAt)}<br>")
        append("${esc(snap.phase.label)}: ${c.done} of ${c.total} done, ${c.left} left, ${duration(snap.activeMs)} of testing<br>")
        append("App ${esc(info.appVersion)} on ${esc(info.device)}, Android ${esc(info.android)}, ${esc(info.screen)}<br>")
        append("<span class=\"PASS\">${c.pass} pass</span>, <span class=\"WARN\">${c.warn} warning</span>, ")
        append("<span class=\"FAIL\">${c.fail} fail</span>, <span class=\"ERROR\">${c.error} error</span>, <span class=\"SKIP\">${c.skip} skipped</span></p>")
        snap.note?.let { append("<p>${esc(it)}</p>") }
        append("<h2>By area</h2><table><tr><th>Area</th><th>Cases</th><th>Done</th><th>Pass</th><th>Warn</th><th>Fail</th><th>Error</th><th>Skip</th><th>Time</th></tr>")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area }
            if (cases.isEmpty()) return@forEach
            val rs = cases.mapNotNull { results[it.id] }
            val ac = RunCounts.of(cases.size, rs)
            append("<tr><td>${esc(area.label)}</td><td>${ac.total}</td><td>${ac.done}</td><td class=PASS>${ac.pass}</td><td class=WARN>${ac.warn}</td>")
            append("<td class=FAIL>${ac.fail}</td><td class=ERROR>${ac.error}</td><td class=SKIP>${ac.skip}</td><td>${duration(rs.sumOf { it.durationMs })}</td></tr>")
        }
        append("</table><h2>Cases</h2><input id=q placeholder=\"Filter by id, title, status or text\" oninput=\"f()\">")
        TestArea.entries.forEach { area ->
            val cases = plan.filter { it.area == area }
            if (cases.isEmpty()) return@forEach
            append("<h2>${esc(area.label)}</h2>")
            cases.forEach { tc ->
                val r = results[tc.id]
                val st = r?.status?.name ?: "LEFT"
                append("<details class=case><summary><span class=$st>${esc(statusOf(tc, r, snap))}</span> <b>${esc(tc.id)}</b> ${esc(tc.title)}")
                r?.let { append(" <span class=meta>${it.durationMs} ms</span>") }
                append("</summary><table>")
                row("Kind", "${tc.kind.label}; severity if it fails: ${tc.severity.label}")
                if (tc.config.isNotEmpty()) row("Config", tc.config.entries.joinToString("; ") { "${it.key}: ${it.value}" })
                row("Steps", tc.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"))
                row("Expected", tc.expected)
                if (r != null) {
                    row("Actual", r.actual)
                    r.severity?.let { row("Severity", it.label) }
                    if (r.timingsMs.isNotEmpty()) row("Timings", r.timingsMs.entries.joinToString("\n") { "${label(it.key)}: ${it.value} ms" })
                    if (r.metrics.isNotEmpty()) row("Measured", r.metrics.entries.joinToString("\n") { "${label(it.key)}: ${num(it.value)}" })
                    if (r.problems.isNotEmpty()) row("Problems", r.problems.joinToString("\n"))
                    if (r.remarks.isNotEmpty()) row("Remarks", r.remarks.joinToString("\n"))
                }
                append("</table>")
                r?.images?.forEach { append("<a href=\"${esc(it)}\"><img loading=lazy src=\"${esc(it)}\" alt=\"${esc(it)}\"></a>") }
                append("</details>")
            }
        }
        append("<script>function f(){var q=document.getElementById('q').value.toLowerCase();")
        append("document.querySelectorAll('details.case').forEach(function(d){d.style.display=d.textContent.toLowerCase().indexOf(q)<0?'none':''})}</script>")
        append("</body></html>")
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
