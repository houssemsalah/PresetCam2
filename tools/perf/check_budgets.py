#!/usr/bin/env python3
"""Checks Lumora's hard budgets (docs/QUALITY_STANDARD.md section 3, docs/design/ci-budgets.md).

Modes (any combination, each failure makes the exit code 1):
  --phone RUN_JSON      a phone self-test export (run.json) against the phone budgets
  --ci PERF_JSON        a CI benchmark result (tools/perf/compare_perf.py output) against the CI ceilings
  --doc STANDARD_MD     the budgets table in the standard must match budgets.json, row for row
  --no-loosen OLD...    no budget or ceiling in budgets.json may be above its strictest value in OLD...

Only the Python standard library is used, so it runs anywhere CI runs.
"""
from __future__ import annotations

import argparse
import json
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


@dataclass
class Report:
    title: str
    findings: list[Finding] = field(default_factory=list)
    problems: list[str] = field(default_factory=list)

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
                verdict = "ok" if f.ok else "BROKEN"
                lines.append(f"| {f.budget} | {f.where} | {f.value} | {f.limit} | {verdict} | {f.note} |")
            lines.append("")
        broken = [f for f in self.findings if not f.ok]
        lines.append(f"{len(broken)} broken of {len(self.findings)} checked.")
        for p in self.problems:
            lines.append(f"- PROBLEM: {p}")
        return "\n".join(lines) + "\n"


def load_budgets(path: Path = DEFAULT_BUDGETS) -> dict[str, dict[str, Any]]:
    data = json.loads(path.read_text(encoding="utf-8"))
    if data.get("schema") != 1:
        raise ValueError(f"{path}: unknown schema {data.get('schema')!r}")
    budgets = {b["id"]: b for b in data["budgets"]}
    if len(budgets) != len(data["budgets"]):
        raise ValueError(f"{path}: duplicate budget ids")
    return budgets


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


def check_phone(run: dict[str, Any], budgets: dict[str, dict[str, Any]]) -> Report:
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
            report.add(Finding("plain_photo_save", r["id"], f"{total:.0f} ms", f"{plain_max} ms", total <= plain_max))
        elif kind == "multi":
            report.add(Finding("multi_frame_save", r["id"], f"{total:.0f} ms", f"{multi_max} ms", total <= multi_max))
        else:
            frames = (r.get("timingsMs") or {}).get("shutter_to_frames")
            if frames is None:
                report.add(Finding("long_exposure_processing", r["id"], "no frames time", f"{long_max} ms", False,
                                   "the case does not say when its last frame arrived"))
            else:
                after = total - float(frames)
                report.add(Finding("long_exposure_processing", r["id"], f"{after:.0f} ms after the last frame",
                                   f"{long_max} ms", after <= long_max, f"{total:.0f} ms in all"))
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
            report.add(Finding("slider_preview", r["id"], "not measured", "", False, "average_ms and slowest_ms missing"))
            continue
        report.add(Finding("slider_preview", r["id"], f"{avg:.1f} ms average", f"{slider['max_average_ms']} ms (30 fps)",
                           avg <= slider["max_average_ms"]))
        report.add(Finding("slider_preview", r["id"], f"{slowest:.0f} ms slowest", f"{slider['max_ms']} ms",
                           slowest <= slider["max_ms"]))

    start_max = budgets["start_to_preview"]["phone"]["max_ms"]
    starts = [(r["id"], float(r["metrics"]["start_to_preview_ms"])) for r in results
              if (r.get("metrics") or {}).get("start_to_preview_ms") is not None]
    if not starts:
        report.add(Finding("start_to_preview", "run", "not measured", f"{start_max} ms", False,
                           "the self-test does not record app start to live preview yet"))
    for where, value in starts:
        report.add(Finding("start_to_preview", where, f"{value:.0f} ms", f"{start_max} ms", value <= start_max))

    java_max = budgets["java_heap"]["phone"]["max_mb"]
    native_max = budgets["native_growth"]["phone"]["max_mb"]
    with_memory = [r for r in results if (r.get("metrics") or {}).get("memory_java_mb") is not None]
    if not with_memory:
        report.problems.append("no case recorded memory: the memory budgets cannot be checked")
    else:
        peak = max(with_memory, key=lambda r: r["metrics"]["memory_java_mb"])
        value = peak["metrics"]["memory_java_mb"]
        report.add(Finding("java_heap", f"peak at {peak['id']}", f"{value:.0f} MB", f"{java_max} MB", value < java_max))
        natives = [r for r in with_memory if r["metrics"].get("memory_native_mb") is not None]
        if natives:
            first, last = natives[0], natives[-1]
            growth = last["metrics"]["memory_native_mb"] - first["metrics"]["memory_native_mb"]
            top = max(natives, key=lambda r: r["metrics"]["memory_native_mb"])
            note = (f"{first['metrics']['memory_native_mb']:.0f} MB at {first['id']}, {last['metrics']['memory_native_mb']:.0f} MB "
                    f"at the end, peak {top['metrics']['memory_native_mb']:.0f} MB at {top['id']}")
            report.add(Finding("native_growth", "first to last case", f"{growth:+.0f} MB", f"{native_max} MB",
                               growth <= native_max, note))

    errors = []
    for r in results:
        for remark in (r.get("remarks") or []) + (r.get("problems") or []):
            if ERROR_REMARK.search(remark):
                errors.append((r["id"], remark))
    report.add(Finding("errors", "all cases", f"{len(errors)}", "0", not errors,
                       "; ".join(f"{i}: {t[:100]}" for i, t in errors[:5])))
    return report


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


def doc_rows(markdown: str) -> dict[str, str]:
    section = re.search(r"^## 3\. Hard budgets.*?$(.*?)(?=^## |\Z)", markdown, re.M | re.S)
    if not section:
        raise ValueError("section 3 (Hard budgets) not found")
    rows = {}
    for line in section.group(1).splitlines():
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cells) >= 2 and cells[0] and cells[0] != "Measure" and not set(cells[0]) <= {"-"}:
            rows[cells[0]] = cells[1]
    return rows


def check_doc(markdown: str, budgets: dict[str, dict[str, Any]]) -> Report:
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
    return report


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
    reports = []
    if args.doc:
        reports.append(check_doc(args.doc.read_text(encoding="utf-8"), budgets))
    if args.no_loosen:
        reports.append(check_no_loosen([load_budgets(p) for p in args.no_loosen], budgets))
    if args.phone:
        reports.append(check_phone(json.loads(args.phone.read_text(encoding="utf-8")), budgets))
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
