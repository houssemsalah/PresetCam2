#!/usr/bin/env python3
"""Checks Lumora's hard budgets (docs/QUALITY_STANDARD.md section 3, docs/design/ci-budgets.md).

Modes (any combination, each failure makes the exit code 1):
  --phone RUN_JSON      a phone self-test export (run.json) against the phone budgets
  --ci PERF_JSON        a CI benchmark result (tools/perf/compare_perf.py output) against the CI ceilings
  --doc STANDARD_MD     the budgets table in the standard must match budgets.json, row for row
  --no-loosen OLD...    no budget or ceiling in budgets.json may be above its strictest value in OLD...,
                        and the budget debt may only shrink

Budget debt (docs/design/ci-budgets.md, "Budget debt"): a budget the app is known to break, case by
case, with the value measured, the date and the ledger line that owns the fix. On the phone a break
inside its recorded debt is shown as debt, not as a pass, and does not fail the run; a break that is
new or worse than its debt fails as before. The debt was seeded once, from the 1.23.24 phone run; after
that an entry may only go down or go away, and a new one is accepted only beside a budget that is new
in the same commit.

Only the Python standard library is used, so it runs anywhere CI runs.
"""
from __future__ import annotations

import argparse
import json
import math
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Iterable

HERE = Path(__file__).resolve().parent
DEFAULT_BUDGETS = HERE / "budgets.json"

# Multi-frame kinds as the app names them in its remarks ("SMART 4 frames", "NIGHT 16 frames").
# Long-exposure kinds take as long as the scene needs: only the work after the last frame counts.
LONG_EXPOSURE_KINDS = frozenset({
    "NIGHT", "LONG_EXPOSURE", "LIGHT_TRAILS", "ASTRO", "FOCUS_STACK", "AEB_3", "AEB_5", "AEB_7",
})
MULTI_FRAME_KINDS = frozenset({"SMART", "HDR", "RAW_FUSION"})
KIND_PATTERN = re.compile(r"\b([A-Z][A-Z0-9_]{2,}) (\d+) frames\b")
ERROR_REMARK = re.compile(r"^App log, error\b|\bcrash(ed|es)?\b", re.IGNORECASE)
SLIDER_CASE = re.compile(r"^Slider preview render\b")


@dataclass
class Finding:
    budget: str
    where: str
    value: str
    limit: str
    ok: bool
    note: str = ""
    number: float | None = None  # the value as a number, to hold against its debt; None when not measured
    debt: str = ""  # set when the break is inside its recorded debt


@dataclass
class Report:
    title: str
    findings: list[Finding] = field(default_factory=list)
    problems: list[str] = field(default_factory=list)
    notes: list[str] = field(default_factory=list)

    @property
    def failed(self) -> bool:
        return bool(self.problems) or any(not f.ok for f in self.findings)

    def add(self, finding: Finding) -> None:
        self.findings.append(finding)

    def render(self) -> str:
        lines = [f"## {self.title}", ""]
        if self.findings:
            lines += ["| Budget | Where | Value | Budget limit | Verdict | Note |", "|---|---|---|---|---|---|"]
            for f in self.findings:
                verdict = "debt" if f.debt else ("ok" if f.ok else "BROKEN")
                note = "; ".join(x for x in (f.debt, f.note) if x)
                lines.append(f"| {f.budget} | {f.where} | {f.value} | {f.limit} | {verdict} | {note} |")
            lines.append("")
        broken = [f for f in self.findings if not f.ok]
        debt = [f for f in self.findings if f.debt]
        lines.append(f"{len(broken)} broken of {len(self.findings)} checked"
                     + (f", {len(debt)} more inside their recorded debt." if debt else "."))
        for p in self.problems:
            lines.append(f"- PROBLEM: {p}")
        for n in self.notes:
            lines.append(f"- {n}")
        return "\n".join(lines) + "\n"


DebtKey = tuple[str, str]


def load_debt(path: Path = DEFAULT_BUDGETS) -> dict[DebtKey, dict[str, Any]] | None:
    """The budget debt by (budget, where); None for a budgets.json from before the debt table."""
    data = json.loads(path.read_text(encoding="utf-8"))
    if "debt" not in data:
        return None
    out: dict[DebtKey, dict[str, Any]] = {}
    for entry in data["debt"]:
        key = (entry["budget"], entry["where"])
        if key in out:
            raise ValueError(f"{path}: debt for {key} listed twice")
        for field_name in ("value", "since", "ledger"):
            if field_name not in entry:
                raise ValueError(f"{path}: debt for {key} has no '{field_name}'")
        if not str(entry["ledger"]).strip() or not str(entry["since"]).strip():
            raise ValueError(f"{path}: debt for {key} needs its date and ledger line")
        out[key] = entry
    return out


def load_budgets(path: Path = DEFAULT_BUDGETS) -> dict[str, dict[str, Any]]:
    data = json.loads(path.read_text(encoding="utf-8"))
    if data.get("schema") != 1:
        raise ValueError(f"{path}: unknown schema {data.get('schema')!r}")
    budgets = {b["id"]: b for b in data["budgets"]}
    if len(budgets) != len(data["budgets"]):
        raise ValueError(f"{path}: duplicate budget ids")
    for entry in data.get("debt") or []:
        if entry.get("budget") not in budgets:
            raise ValueError(f"{path}: debt for unknown budget {entry.get('budget')!r}")
    return budgets


def apply_debt(report: Report, debt: dict[DebtKey, dict[str, Any]] | None) -> None:
    """Marks each break that is inside its recorded debt; notes debt that is paid or can go down."""
    if not debt:
        return
    seen: set[DebtKey] = set()
    for f in report.findings:
        key = (f.budget, f.where)
        entry = debt.get(key)
        if entry is None:
            continue
        seen.add(key)
        recorded = entry["value"]
        if f.ok:
            report.notes.append(f"{f.budget} at {f.where} is now within its budget: its debt ({entry['ledger']}) "
                                "can be removed from budgets.json")
            continue
        if f.number is None:
            inside = recorded is None  # still not measured, as recorded
        else:
            inside = recorded is not None and f.number <= float(recorded)
        if not inside:
            if recorded is None:
                f.note = "; ".join(x for x in (f.note, f"recorded as not measured ({entry['ledger']}), "
                                                     "now measured over its budget") if x)
            else:
                f.note = "; ".join(x for x in (f.note, f"worse than its recorded debt {recorded:g} "
                                                     f"({entry['ledger']})") if x)
            continue
        f.ok = True
        shown = "not measured" if recorded is None else f"{recorded:g}"
        f.debt = f"known debt since {entry['since']}: {shown}, ledger {entry['ledger']}"
        if recorded is not None and f.number is not None and math.ceil(f.number) < float(recorded):
            report.notes.append(f"{f.budget} at {f.where}: {f.number:g} is under its recorded debt {recorded:g}, "
                                "so the debt can go down to it")


# ---------------------------------------------------------------------------------------------
# Phone self-test export


def capture_kind(result: dict[str, Any]) -> str | None:
    """'plain', 'multi' or 'long' for a capture case, None when the case saved no photo."""
    timings = result.get("timingsMs") or {}
    metrics = result.get("metrics") or {}
    if "shutter_to_saved" not in timings and "shutter_to_saved_ms" not in metrics:
        return None
    kinds = {m.group(1) for r in result.get("remarks") or [] for m in KIND_PATTERN.finditer(r)}
    if kinds & LONG_EXPOSURE_KINDS:
        return "long"
    if kinds & MULTI_FRAME_KINDS or "merge" in timings:
        # Any merge stage counts as multi-frame, even of a kind this script does not know yet:
        # an unknown kind is judged by the stricter of the two time budgets that could apply.
        return "multi"
    return "plain"


def shutter_to_saved(result: dict[str, Any]) -> float:
    timings = result.get("timingsMs") or {}
    if "shutter_to_saved" in timings:
        return float(timings["shutter_to_saved"])
    return float(result["metrics"]["shutter_to_saved_ms"])


BEAUTY_CASE = re.compile(r"^POR-\d+$")
AI_CASE = re.compile(r"^AI-\d+$")
UPSCALE = re.compile(r"\bAI (\d)x detail\b")


def _tap_to_result(result: dict[str, Any]) -> float | None:
    value = (result.get("timingsMs") or {}).get("render")
    return None if value is None else float(value)


def check_phone(run: dict[str, Any], budgets: dict[str, dict[str, Any]],
                debt: dict[DebtKey, dict[str, Any]] | None = None) -> Report:
    info = run.get("info") or {}
    report = Report(f"Phone budgets: {info.get('appVersion', '?')} on {info.get('device', '?')}, run {info.get('runId', '?')}")
    results = [r for r in run.get("results") or [] if r.get("status") != "SKIP"]
    if not results:
        report.problems.append("the export has no results")
        return report

    plain_max = budgets["plain_photo_save"]["phone"]["max_ms"]
    multi_max = budgets["multi_frame_save"]["phone"]["max_ms"]
    long_max = budgets["long_exposure_processing"]["phone"]["max_ms"]
    captures = 0
    for r in results:
        kind = capture_kind(r)
        if kind is None:
            continue
        captures += 1
        total = shutter_to_saved(r)
        if kind == "plain":
            report.add(Finding("plain_photo_save", r["id"], f"{total:.0f} ms", f"{plain_max} ms", total <= plain_max,
                               number=total))
        elif kind == "multi":
            report.add(Finding("multi_frame_save", r["id"], f"{total:.0f} ms", f"{multi_max} ms", total <= multi_max,
                               number=total))
        else:
            frames = (r.get("timingsMs") or {}).get("shutter_to_frames")
            if frames is None:
                report.add(Finding("long_exposure_processing", r["id"], "no frames time", f"{long_max} ms", False,
                                   "the case does not say when its last frame arrived"))
            else:
                after = total - float(frames)
                report.add(Finding("long_exposure_processing", r["id"], f"{after:.0f} ms after the last frame",
                                   f"{long_max} ms", after <= long_max, f"{total:.0f} ms in all", number=after))
    if captures == 0:
        report.problems.append("no capture case saved a photo: the save budgets cannot be checked")

    slider = budgets["slider_preview"]["phone"]
    slider_cases = [r for r in results if SLIDER_CASE.match(r.get("actual") or "")]
    if not slider_cases:
        report.problems.append("no slider preview case (ENG-05): the slider budget cannot be checked")
    for r in slider_cases:
        m = r.get("metrics") or {}
        avg, slowest = m.get("average_ms"), m.get("slowest_ms")
        if avg is None or slowest is None:
            report.add(Finding("slider_preview", f"{r['id']} average", "not measured", "", False,
                               "average_ms and slowest_ms missing"))
            continue
        report.add(Finding("slider_preview", f"{r['id']} average", f"{avg:.1f} ms", f"{slider['max_average_ms']} ms (30 fps)",
                           avg <= slider["max_average_ms"], number=float(avg)))
        report.add(Finding("slider_preview", f"{r['id']} slowest", f"{slowest:.0f} ms", f"{slider['max_ms']} ms",
                           slowest <= slider["max_ms"], number=float(slowest)))

    start_max = budgets["start_to_preview"]["phone"]["max_ms"]
    starts = [(r["id"], float(r["metrics"]["start_to_preview_ms"])) for r in results
              if (r.get("metrics") or {}).get("start_to_preview_ms") is not None]
    if not starts:
        report.add(Finding("start_to_preview", "run", "not measured", f"{start_max} ms", False,
                           "the self-test does not record app start to live preview yet"))
    for where, value in starts:
        report.add(Finding("start_to_preview", where, f"{value:.0f} ms", f"{start_max} ms", value <= start_max,
                           number=value))

    _check_tools(report, results, budgets)

    java_max = budgets["java_heap"]["phone"]["max_mb"]
    native_max = budgets["native_growth"]["phone"]["max_mb"]
    with_memory = [r for r in results if (r.get("metrics") or {}).get("memory_java_mb") is not None]
    if not with_memory:
        report.problems.append("no case recorded memory: the memory budgets cannot be checked")
    else:
        peak = max(with_memory, key=lambda r: r["metrics"]["memory_java_mb"])
        value = float(peak["metrics"]["memory_java_mb"])
        report.add(Finding("java_heap", "peak", f"{value:.0f} MB", f"{java_max} MB", value < java_max,
                           f"at {peak['id']}", number=value))
        natives = [r for r in with_memory if r["metrics"].get("memory_native_mb") is not None]
        if natives:
            first, last = natives[0], natives[-1]
            start_mb = float(first["metrics"]["memory_native_mb"])
            growth = float(last["metrics"]["memory_native_mb"]) - start_mb
            top = max(natives, key=lambda r: r["metrics"]["memory_native_mb"])
            top_mb = float(top["metrics"]["memory_native_mb"])
            note = (f"{start_mb:.0f} MB at {first['id']}, {last['metrics']['memory_native_mb']:.0f} MB "
                    f"at the end, peak {top_mb:.0f} MB at {top['id']}")
            report.add(Finding("native_growth", "first to last case", f"{growth:+.0f} MB", f"{native_max} MB",
                               growth <= native_max, note, number=growth))
            if "native_peak_over_start" in budgets:
                peak_max = budgets["native_peak_over_start"]["phone"]["max_mb"]
                over = top_mb - start_mb
                report.add(Finding("native_peak_over_start", "peak over the first case", f"{over:.0f} MB",
                                   f"{peak_max} MB", over <= peak_max,
                                   f"{top_mb:.0f} MB at {top['id']} over {start_mb:.0f} MB at {first['id']}",
                                   number=over))

    errors = []
    for r in results:
        for remark in (r.get("remarks") or []) + (r.get("problems") or []):
            if ERROR_REMARK.search(remark):
                errors.append((r["id"], remark))
    report.add(Finding("errors", "all cases", f"{len(errors)}", "0", not errors,
                       "; ".join(f"{i}: {t[:100]}" for i, t in errors[:5]), number=float(len(errors))))
    apply_debt(report, debt)
    return report


def _check_tools(report: Report, results: list[dict[str, Any]], budgets: dict[str, dict[str, Any]]) -> None:
    """Beauty tools one by one, the AI tools, the two upscales and the AI model load (L7)."""
    if "beauty_tool_preview" in budgets:
        limit = budgets["beauty_tool_preview"]["phone"]["max_ms"]
        cases = [r for r in results if BEAUTY_CASE.match(r.get("id", ""))]
        if not cases:
            report.problems.append("no Beauty case (POR-..): the Beauty tool budget cannot be checked")
        for r in cases:
            ms = (r.get("metrics") or {}).get("render_ms")
            tool = (r.get("actual") or "").split(" at ")[0].split(" painted")[0][:30]
            if ms is None:
                report.add(Finding("beauty_tool_preview", r["id"], "not measured", f"{limit} ms", False,
                                   f"{tool}: the case recorded no render_ms"))
                continue
            report.add(Finding("beauty_tool_preview", r["id"], f"{float(ms):.0f} ms", f"{limit} ms",
                               float(ms) <= limit, tool, number=float(ms)))

    ai_cases = [r for r in results if AI_CASE.match(r.get("id", ""))]
    wanted = [b for b in ("ai_tool_result", "ai_upscale_2x", "ai_upscale_4x", "ai_model_load") if b in budgets]
    if wanted and not ai_cases:
        report.problems.append("no AI case (AI-..): the AI budgets cannot be checked")
    seen_upscale: set[str] = set()
    for r in ai_cases:
        m = UPSCALE.search(r.get("actual") or "")
        bid = f"ai_upscale_{m.group(1)}x" if m else "ai_tool_result"
        if bid not in budgets:
            continue
        if m:
            seen_upscale.add(bid)
        limit = budgets[bid]["phone"]["max_ms"]
        ms = _tap_to_result(r)
        tool = (r.get("actual") or "").split(" ran in ")[0].split(" painted")[0].split(" at ")[0][:30]
        if ms is None:
            report.add(Finding(bid, r["id"], "not measured", f"{limit} ms", False, f"{tool}: no tap-to-result time"))
            continue
        report.add(Finding(bid, r["id"], f"{ms:.0f} ms", f"{limit} ms", ms <= limit, tool, number=ms))
    for bid in ("ai_upscale_2x", "ai_upscale_4x"):
        if bid in budgets and ai_cases and bid not in seen_upscale:
            report.add(Finding(bid, "run", "not measured", f"{budgets[bid]['phone']['max_ms']} ms", False,
                               "no upscale case in the run"))
    if "ai_model_load" in budgets and ai_cases:
        limit = budgets["ai_model_load"]["phone"]["max_ms"]
        loads = [(r["id"], float(r["metrics"]["model_load_ms"])) for r in ai_cases
                 if (r.get("metrics") or {}).get("model_load_ms") is not None]
        if not loads:
            report.add(Finding("ai_model_load", "run", "not measured", f"{limit} ms", False,
                               "the AI cases do not record how long their model took to load"))
        for where, ms in loads:
            report.add(Finding("ai_model_load", where, f"{ms:.0f} ms", f"{limit} ms", ms <= limit, number=ms))


# ---------------------------------------------------------------------------------------------
# CI benchmark result


def check_ci(perf: dict[str, Any], budgets: dict[str, dict[str, Any]]) -> Report:
    report = Report(f"CI budgets: commit {perf.get('commit', '?')[:12]}, run {perf.get('run_id', '?')}")
    measures = perf.get("measures") or {}
    for budget in budgets.values():
        ci = budget.get("ci")
        if not ci or ci.get("max") is None:
            continue
        name = ci["measure"]
        m = measures.get(name)
        if m is None:
            report.add(Finding(budget["id"], name, "missing", str(ci["max"]), False, "the benchmark did not report it"))
            continue
        value = float(m["median"])
        report.add(Finding(budget["id"], name, f"{value:g} {m.get('unit', '')}".strip(), str(ci["max"]), value <= ci["max"]))
    return report


# ---------------------------------------------------------------------------------------------
# The standard's table and budgets.json agree


def _section3(markdown: str) -> str:
    section = re.search(r"^## 3\. Hard budgets.*?$(.*?)(?=^## |\Z)", markdown, re.M | re.S)
    if not section:
        raise ValueError("section 3 (Hard budgets) not found")
    return section.group(1)


def _table(text: str) -> list[list[str]]:
    rows = []
    for line in text.splitlines():
        if not line.strip().startswith("|"):
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if cells and cells[0] and not set(cells[0]) <= {"-", ":"}:
            rows.append(cells)
    return rows[1:]  # the header row


def doc_rows(markdown: str) -> dict[str, str]:
    body = _section3(markdown).split("### Budget debt")[0]
    rows = {}
    for line in body.splitlines():
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cells) >= 2 and cells[0] and cells[0] != "Measure" and not set(cells[0]) <= {"-"}:
            rows[cells[0]] = cells[1]
    return rows


def check_doc(markdown: str, budgets: dict[str, dict[str, Any]],
              debt: dict[DebtKey, dict[str, Any]] | None = None) -> Report:
    report = Report("The standard's budget table and tools/perf/budgets.json")
    rows = doc_rows(markdown)
    listed = {b["doc_measure"]: b for b in budgets.values()}
    for measure, budget in listed.items():
        if measure not in rows:
            report.problems.append(f"budgets.json has '{measure}', the standard's table does not")
        elif rows[measure] != budget["doc_budget"]:
            report.problems.append(f"'{measure}': the standard says '{rows[measure]}', budgets.json '{budget['doc_budget']}'")
    for measure in rows:
        if measure not in listed:
            report.problems.append(f"the standard has '{measure}', budgets.json does not")
    if debt is not None:
        _check_doc_debt(markdown, budgets, debt, report)
    return report


def debt_summary(budgets: dict[str, dict[str, Any]], debt: dict[DebtKey, dict[str, Any]]) -> dict[str, tuple[str, str]]:
    """Per budget in debt: (cases, ledger lines) as the standard's debt table states them."""
    out: dict[str, tuple[str, str]] = {}
    for bid in budgets:
        entries = [e for (b, _), e in debt.items() if b == bid]
        if entries:
            ledgers = sorted({str(e["ledger"]) for e in entries})
            out[budgets[bid]["doc_measure"]] = (str(len(entries)), ", ".join(ledgers))
    return out


def _check_doc_debt(markdown: str, budgets: dict[str, dict[str, Any]], debt: dict[DebtKey, dict[str, Any]],
                    report: Report) -> None:
    parts = _section3(markdown).split("### Budget debt")
    want = debt_summary(budgets, debt)
    if len(parts) < 2:
        if want:
            report.problems.append("budgets.json lists budget debt; the standard has no 'Budget debt' table")
        return
    have = {row[0]: (row[1], row[-1]) for row in _table(parts[1]) if len(row) >= 3}
    for measure, (count, ledgers) in want.items():
        if measure not in have:
            report.problems.append(f"the standard's debt table has no row for '{measure}' ({count} in debt)")
        elif have[measure] != (count, ledgers):
            report.problems.append(f"the standard's debt row for '{measure}' says {have[measure][0]} ({have[measure][1]}), "
                                   f"budgets.json {count} ({ledgers})")
    for measure in have:
        if measure not in want:
            report.problems.append(f"the standard's debt table has '{measure}', budgets.json has no debt for it")


# ---------------------------------------------------------------------------------------------
# Never loosened


def limits(budget: dict[str, Any]) -> Iterable[tuple[str, float]]:
    for side in ("phone", "ci"):
        part = budget.get(side) or {}
        for key, value in part.items():
            if isinstance(value, (int, float)) and not isinstance(value, bool):
                yield f"{side}.{key}", float(value)


def check_no_loosen(old: dict[str, dict[str, Any]] | list[dict[str, dict[str, Any]]],
                    new: dict[str, dict[str, Any]]) -> Report:
    """Every limit in NEW must be at or under the strictest value it ever had in OLD.

    OLD is one earlier budgets.json or every earlier version of it (the CI job passes the file at
    each commit of its history). Comparing with the strictest value ever, not just the commit
    before, closes the gap where a loosened budget fails once and the next commit, compared with
    the already loosened one, passes.
    """
    versions = old if isinstance(old, list) else [old]
    strictest: dict[str, dict[str, float]] = {}
    for version in versions:
        for bid, budget in version.items():
            keys = strictest.setdefault(bid, {})
            for key, value in limits(budget):
                keys[key] = min(value, keys.get(key, value))
    report = Report("Budgets are only tightened")
    for bid, before in strictest.items():
        after = new.get(bid)
        if after is None:
            report.problems.append(f"budget '{bid}' was removed")
            continue
        now = dict(limits(after))
        for key, value in before.items():
            if key not in now:
                report.problems.append(f"'{bid}' {key} was {value:g} and is now unset")
            elif now[key] > value:
                report.problems.append(f"'{bid}' {key} is {now[key]:g}, above its strictest earlier value {value:g}")
            else:
                report.add(Finding(bid, key, f"{now[key]:g}", f"{value:g} strictest before", True))
    return report


def check_debt_shrinks(old: list[tuple[dict[str, dict[str, Any]], dict[DebtKey, dict[str, Any]] | None]],
                       new_budgets: dict[str, dict[str, Any]],
                       new_debt: dict[DebtKey, dict[str, Any]] | None) -> Report:
    """The budget debt may only shrink.

    OLD holds every earlier (budgets, debt) version. An entry must be in every earlier version that had
    a debt table, at or under its lowest value there; so debt that was paid off cannot come back. A new
    entry is accepted only for a budget that no earlier version had (its debt is seeded with it), and
    the whole table only while no earlier version had one (the first seeding).
    """
    report = Report("Budget debt only shrinks")
    with_table = [d for _, d in old if d is not None]
    if new_debt is None:
        if with_table:
            report.problems.append("the debt table was removed from budgets.json")
        return report
    if not with_table:
        report.notes.append(f"debt table seeded with {len(new_debt)} entries")
        return report
    known_budgets = {bid for budgets, _ in old for bid in budgets}
    for key, entry in sorted(new_debt.items()):
        bid, where = key
        if bid not in known_budgets:
            report.add(Finding(bid, where, str(entry["value"]), "new budget", True, "seeded with the budget"))
            continue
        if not all(key in d for d in with_table):
            report.problems.append(f"new debt for '{bid}' at {where}: debt may only shrink (fix the break instead)")
            continue
        earlier = [d[key]["value"] for d in with_table]
        if entry["value"] is None:
            if any(v is not None for v in earlier):
                report.problems.append(f"debt for '{bid}' at {where} was measured before and is now 'not measured'")
            else:
                report.add(Finding(bid, where, "not measured", "not measured before", True))
            continue
        measured = [float(v) for v in earlier if v is not None]
        lowest = min(measured) if measured else None
        if lowest is not None and float(entry["value"]) > lowest:
            report.problems.append(f"debt for '{bid}' at {where} is {entry['value']:g}, above its lowest earlier {lowest:g}")
        else:
            report.add(Finding(bid, where, f"{entry['value']:g}", "lowest before" if lowest is None else f"{lowest:g}", True))
    return report


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--budgets", type=Path, default=DEFAULT_BUDGETS)
    parser.add_argument("--phone", type=Path)
    parser.add_argument("--ci", type=Path)
    parser.add_argument("--doc", type=Path)
    parser.add_argument("--no-loosen", type=Path, dest="no_loosen", nargs="+", help="earlier budgets.json versions")
    parser.add_argument("--report", type=Path, help="also write the report here (Markdown)")
    args = parser.parse_args(argv)
    if not any((args.phone, args.ci, args.doc, args.no_loosen)):
        parser.error("give at least one of --phone, --ci, --doc, --no-loosen")

    budgets = load_budgets(args.budgets)
    debt = load_debt(args.budgets)
    reports = []
    if args.doc:
        reports.append(check_doc(args.doc.read_text(encoding="utf-8"), budgets, debt))
    if args.no_loosen:
        reports.append(check_no_loosen([load_budgets(p) for p in args.no_loosen], budgets))
        reports.append(check_debt_shrinks([(load_budgets(p), load_debt(p)) for p in args.no_loosen], budgets, debt))
    if args.phone:
        reports.append(check_phone(json.loads(args.phone.read_text(encoding="utf-8")), budgets, debt))
    if args.ci:
        reports.append(check_ci(json.loads(args.ci.read_text(encoding="utf-8")), budgets))

    text = "\n".join(r.render() for r in reports)
    print(text)
    if args.report:
        args.report.write_text(text, encoding="utf-8")
    failed = [r.title for r in reports if r.failed]
    if failed:
        for title in failed:
            print(f"::error title=Hard budget broken::{title}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
