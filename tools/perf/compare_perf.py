#!/usr/bin/env python3
"""Lumora's speed benchmarks: collect, fetch earlier results, compare (docs/design/ci-benchmarks.md).

  collect DIR... --out perf.json      merge the benchmark files (jvm.*.json, device.*.json) into one
  fetch --out DIR                     download the perf results of earlier builds from GitHub
  compare perf.json --baselines DIR   fail when a measure got slower than the earlier builds
  newest DIR                          print the commit of the newest result in a fetched folder

Comparing, same machine (--base, --base-confirm): the CI jobs also run the newest build that passed
on the same machine, in the order base, this, this, base. Each round of this build is compared with
the base round next to it; a measure fails only when both rounds are slower. GitHub's machines are
not all alike (one build's ratios came out 55 % above the next build's, unchanged code), so this is
the comparison that decides whenever the base run has the measure, taken the same way.
Comparing, earlier builds (the fallback): the baseline of a measure is the median of its medians in
up to BASELINE_RUNS earlier builds that passed (same branch first, then the branch it was cut from). A measure fails when it is
slower than the baseline by more than its tolerance AND by more than its absolute floor, and the
confirming re-run (--confirm) is slower too. Tolerance is the larger of the kind's start value and
four times the measure's own run-to-run spread, capped at MAX_TOLERANCE; the report prints it, so a
noisy measure's blind spot is in the open. A slowdown wanted on purpose is listed in
tools/perf/accepted.json in the same push; once that build passes it becomes the new baseline.

Only the Python standard library is used.
"""
from __future__ import annotations

import argparse
import io
import json
import os
import statistics
import sys
import urllib.error
import urllib.parse
import urllib.request
import zipfile
from dataclasses import dataclass
from pathlib import Path
from typing import Any

SCHEMA = 1
BASELINE_RUNS = 5
MAX_TOLERANCE = 0.25
ARTIFACT = "perf-results"

# kind (prefix before the first dot, or the unit) -> start tolerance, absolute floor and its unit field
KINDS: dict[str, dict[str, Any]] = {
    "jvm": {"tolerance": 0.08, "floor": 5.0, "floor_field": "median_ms", "floor_unit": "ms"},
    "device_ms": {"tolerance": 0.15, "floor": 50.0, "floor_field": "median", "floor_unit": "ms"},
    "device_mb": {"tolerance": 0.15, "floor": 10.0, "floor_field": "median", "floor_unit": "MB"},
    "device_count": {"tolerance": 0.0, "floor": 0.5, "floor_field": "median", "floor_unit": ""},
}


def kind_of(name: str, measure: dict[str, Any]) -> str:
    if name.startswith("jvm."):
        return "jvm"
    unit = measure.get("unit", "")
    if unit == "MB" or name.endswith("_mb"):
        return "device_mb"
    if unit == "count" or name.endswith(("_count", "errors_and_crashes")):
        return "device_count"
    return "device_ms"


# ---------------------------------------------------------------------------------------------
# collect


def _machine(d: Path) -> str | None:
    """The runner's CPU, from the machine.txt the job wrote next to its round folders."""
    for f in (d / "machine.txt", d.parent / "machine.txt"):
        if f.is_file():
            text = f.read_text().strip()
            return text.removeprefix("Machine:").strip() or None
    return None


def collect(dirs: list[Path], out: Path, commit: str, branch: str) -> int:
    measures: dict[str, Any] = {}
    for d in dirs:
        if not d.exists():
            continue
        machine = _machine(d)
        for f in sorted(d.rglob("*.json")):
            if not (f.name.startswith("jvm.") or f.name.startswith("device.")):
                continue
            data = json.loads(f.read_text())
            name = data["name"]
            if name in measures:
                print(f"::error title=Benchmarks::{name} measured twice ({f})")
                return 1
            if machine:
                data["machine"] = machine
            measures[name] = data
    if not measures:
        print("::error title=Benchmarks::no benchmark results found in " + ", ".join(map(str, dirs)))
        return 1
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"schema": SCHEMA, "commit": commit, "branch": branch, "passed": False,
                               "measures": measures}, indent=2, sort_keys=True) + "\n")
    print(f"Collected {len(measures)} measures into {out}")
    return 0


# ---------------------------------------------------------------------------------------------
# fetch


def _api(url: str, token: str) -> Any:
    req = urllib.request.Request(url, headers={"Authorization": f"Bearer {token}",
                                               "Accept": "application/vnd.github+json",
                                               "X-GitHub-Api-Version": "2022-11-28"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read())


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):  # noqa: D102 - stdlib hook
        return None


def _download(url: str, token: str) -> bytes:
    """GitHub answers an artifact download with a redirect to signed storage, which refuses the
    request if the GitHub token goes along: follow it by hand, without the token."""
    opener = urllib.request.build_opener(_NoRedirect)
    req = urllib.request.Request(url, headers={"Authorization": f"Bearer {token}",
                                               "Accept": "application/vnd.github+json"})
    try:
        with opener.open(req, timeout=120) as r:
            return r.read()
    except urllib.error.HTTPError as e:
        if e.code not in (301, 302, 303, 307, 308) or not e.headers.get("Location"):
            raise
        location = e.headers["Location"]
    with urllib.request.urlopen(urllib.request.Request(location), timeout=120) as r:
        return r.read()


def fetch(out: Path, repo: str, branches: list[str], token: str, exclude_run: str | None) -> int:
    """Downloads the perf results of up to BASELINE_RUNS earlier builds that passed, newest first."""
    out.mkdir(parents=True, exist_ok=True)
    found = 0
    unreadable = 0
    seen_commits: set[str] = set()
    for branch in [b for b in branches if b]:
        page = 1
        while found < BASELINE_RUNS and page <= 10:
            q = urllib.parse.urlencode({"name": ARTIFACT, "per_page": 100, "page": page})
            listing = _api(f"https://api.github.com/repos/{repo}/actions/artifacts?{q}", token)
            artifacts = listing.get("artifacts", [])
            if not artifacts:
                break
            for a in artifacts:
                run = a.get("workflow_run") or {}
                if a.get("expired") or run.get("head_branch") != branch or str(run.get("id")) == str(exclude_run):
                    continue
                if run.get("head_sha") in seen_commits:
                    continue
                try:
                    blob = _download(a["archive_download_url"], token)
                    with zipfile.ZipFile(io.BytesIO(blob)) as z:
                        data = json.loads(z.read("perf.json"))
                except (urllib.error.URLError, KeyError, zipfile.BadZipFile, json.JSONDecodeError) as e:
                    print(f"::error title=Benchmarks::could not read earlier result {a.get('id')}: {e}")
                    unreadable += 1
                    continue
                if not data.get("passed"):
                    continue  # a build that was too slow is never the yardstick
                seen_commits.add(run.get("head_sha"))
                (out / f"{found:02d}-{branch.replace('/', '_')}-{run.get('head_sha', '')[:7]}.json").write_text(json.dumps(data))
                found += 1
                if found >= BASELINE_RUNS:
                    break
            page += 1
        if found >= BASELINE_RUNS:
            break
    print(f"Fetched {found} earlier result(s) into {out}")
    # Fail closed: an earlier result that exists but cannot be read must not turn every measure
    # into "new" and let a slower build through.
    return 1 if unreadable else 0


def newest(d: Path) -> int:
    """Prints the commit of the newest passed result that fetch wrote (files are numbered newest first)."""
    for f in sorted(d.glob("*.json")):
        try:
            data = json.loads(f.read_text())
        except json.JSONDecodeError:
            continue
        commit = str(data.get("commit", ""))
        if data.get("passed") and len(commit) == 40 and all(c in "0123456789abcdef" for c in commit):
            print(commit)
            return 0
    return 0


# ---------------------------------------------------------------------------------------------
# compare


@dataclass
class Verdict:
    name: str
    status: str  # ok, warn, slower, new, accepted, gone
    current: float
    baseline: float | None
    change: float | None
    tolerance: float
    note: str = ""


def _load_baselines(d: Path | None) -> list[dict[str, Any]]:
    if d is None or not d.exists():
        return []
    out = []
    for f in sorted(d.glob("*.json")):
        try:
            data = json.loads(f.read_text())
        except json.JSONDecodeError:
            continue
        if data.get("schema") == SCHEMA and data.get("passed"):
            out.append(data)
    return out[:BASELINE_RUNS]


def _accepted(current: Path | None, before: Path | None) -> dict[str, dict[str, Any]]:
    """Entries of accepted.json added in this push (not in the file at the commit before it)."""
    def load(p: Path | None) -> list[dict[str, Any]]:
        if p is None or not p.exists():
            return []
        data = json.loads(p.read_text())
        return data.get("accepted", [])
    old_ids = {e.get("id") for e in load(before)}
    new = {}
    for e in load(current):
        if e.get("id") in old_ids:
            continue
        for field in ("id", "measure", "max_change", "reason"):
            if field not in e:
                raise SystemExit(f"accepted.json entry {e} lacks '{field}'")
        new[e["measure"]] = e
    return new


def _same_machine(name: str, m: dict[str, Any], confirm: dict[str, Any] | None, base: dict[str, Any] | None,
                  base_confirm: dict[str, Any] | None) -> tuple[dict[str, Any], dict[str, Any], dict[str, Any]] | None:
    """The base build's two rounds and this build's second round of NAME, when all were taken the same way."""
    if base is None or base_confirm is None or confirm is None:
        return None
    parts = [confirm["measures"].get(name), base["measures"].get(name), base_confirm["measures"].get(name)]
    if any(x is None or x.get("version") != m.get("version") for x in parts):
        return None
    return parts[0], parts[1], parts[2]


def _over(cur: dict[str, Any], ref: dict[str, Any], kind: dict[str, Any], tolerance: float) -> tuple[bool, float, float]:
    b = ref["median"]
    change = (cur["median"] - b) / b if b else (float("inf") if cur["median"] > 0 else 0.0)
    floor_delta = cur.get(kind["floor_field"], cur["median"]) - ref.get(kind["floor_field"], b)
    return change > tolerance and floor_delta > kind["floor"], change, floor_delta


def _verdict(name: str, over: bool, change: float, floor_delta: float, cur: float, base_value: float,
             tolerance: float, kind: dict[str, Any], note: str, accepted: dict[str, dict[str, Any]]) -> Verdict:
    if over:
        a = accepted.get(name)
        if a is not None and change <= float(a["max_change"]):
            return Verdict(name, "accepted", cur, base_value, change, tolerance, f"accepted ({a['id']}): {a['reason']}")
        if a is not None:
            note += f"; slower than the {float(a['max_change']) * 100:.0f} % accepted in {a['id']}"
        return Verdict(name, "slower", cur, base_value, change, tolerance, note)
    if change > tolerance / 2 and floor_delta > kind["floor"] / 2:
        return Verdict(name, "warn", cur, base_value, change, tolerance, note)
    return Verdict(name, "ok", cur, base_value, change, tolerance, note)


def _judge_same_machine(name: str, m: dict[str, Any], pair: tuple[dict[str, Any], dict[str, Any], dict[str, Any]],
                        kind: dict[str, Any], accepted: dict[str, dict[str, Any]], base: dict[str, Any] | None) -> Verdict:
    cm, b1, b2 = pair
    spreads = [x.get("spread", 0.0) for x in (m, cm, b1, b2)]
    tolerance = min(MAX_TOLERANCE, max(kind["tolerance"], 4.0 * statistics.median(spreads)))
    over1, change1, floor1 = _over(m, b1, kind, tolerance)
    over2, change2, floor2 = _over(cm, b2, kind, tolerance)
    commit = str((base or {}).get("commit", ""))[:7]
    note = (f"same machine as build {commit}; tolerance {tolerance * 100:.0f} %, floor {kind['floor']:g} "
            f"{kind['floor_unit']}".rstrip() + f"; round 2 {change2 * 100:+.1f} %")
    over = over1 and over2
    if over1 and not over2:
        note += ", so not confirmed"
    elif over:
        note += ", confirmed"
    # The smaller of the two rounds' changes is the one both rounds agree on.
    change = min(change1, change2)
    floor_delta = min(floor1, floor2)
    return _verdict(name, over, change, floor_delta, m["median"], b1["median"], tolerance, kind, note, accepted)


def judge(current: dict[str, Any], baselines: list[dict[str, Any]], confirm: dict[str, Any] | None,
          accepted: dict[str, dict[str, Any]], base: dict[str, Any] | None = None,
          base_confirm: dict[str, Any] | None = None) -> list[Verdict]:
    verdicts: list[Verdict] = []
    names = sorted(set(current["measures"]) | {n for b in baselines for n in b["measures"]}
                   | (set(base["measures"]) if base else set()))
    for name in names:
        m = current["measures"].get(name)
        if m is None:
            verdicts.append(Verdict(name, "gone", float("nan"), None, None, 0.0,
                                    "measured by earlier builds but not by this one"))
            continue
        kind = KINDS[kind_of(name, m)]
        pair = _same_machine(name, m, confirm, base, base_confirm)
        if pair is not None:
            verdicts.append(_judge_same_machine(name, m, pair, kind, accepted, base))
            continue
        # Only earlier builds that measured it the same way (same calibration and input version).
        history = [b["measures"][name] for b in baselines
                   if name in b["measures"] and b["measures"][name].get("version") == m.get("version")]
        if not history:
            verdicts.append(Verdict(name, "new", m["median"], None, None, kind["tolerance"],
                                    "no earlier build measured it this way (version " + str(m.get("version")) + ")"))
            continue
        # GitHub's machines are not alike, and the calibration does not cancel the difference (one
        # build's ratios came out 13 % to 35 % above the next build's, unchanged code, unevenly per
        # workload). So without the base, only earlier builds measured on the same kind of machine.
        same = [h for h in history if h.get("machine") and h.get("machine") == m.get("machine")]
        if not same:
            verdicts.append(Verdict(name, "unmatched", m["median"], None, None, kind["tolerance"],
                                    "the base build did not run and no earlier build ran on this kind of machine "
                                    f"({m.get('machine') or 'unknown'}), so only the CI ceilings apply"))
            continue
        history = same
        base_value = statistics.median(h["median"] for h in history)
        base_floor_value = statistics.median(h.get(kind["floor_field"], h["median"]) for h in history)
        spreads = [h.get("spread", 0.0) for h in history] + [m.get("spread", 0.0)]
        tolerance = min(MAX_TOLERANCE, max(kind["tolerance"], 4.0 * statistics.median(spreads)))
        cur = m["median"]
        change = (cur - base_value) / base_value if base_value else (float("inf") if cur > 0 else 0.0)
        floor_delta = m.get(kind["floor_field"], cur) - base_floor_value
        over = change > tolerance and floor_delta > kind["floor"]
        note = f"tolerance {tolerance * 100:.0f} %, floor {kind['floor']:g} {kind['floor_unit']}".strip()
        if over and confirm is not None:
            cm = confirm["measures"].get(name)
            if cm is not None:
                c_change = (cm["median"] - base_value) / base_value if base_value else 0.0
                c_floor = cm.get(kind["floor_field"], cm["median"]) - base_floor_value
                if not (c_change > tolerance and c_floor > kind["floor"]):
                    over = False
                    note += f"; re-run was {c_change * 100:+.1f} %, so not confirmed"
                else:
                    note += f"; re-run confirmed it at {c_change * 100:+.1f} %"
        if base is not None:
            note += "; the base build did not measure it this way, so compared with earlier builds"
        verdicts.append(_verdict(name, over, change, floor_delta, cur, base_value, tolerance, kind, note, accepted))
    return verdicts


def report(verdicts: list[Verdict], n_baselines: int, base_commit: str | None = None) -> str:
    head = []
    if base_commit:
        head.append(f"Baseline: build {base_commit[:7]}, the newest that passed, run on the same machine in this job "
                    "(order: base, this, this, base). Measures it did not take the same way use earlier builds.")
    head.append(f"Earlier builds: median of {n_baselines} that passed." if n_baselines else
                "No earlier build to compare with: this run becomes the first baseline.")
    lines = ["## Speed against the last builds that passed", "", *head, "",
             "| Measure | This build | Baseline | Change | Verdict | Note |", "|---|---|---|---|---|---|"]
    for v in verdicts:
        base = "" if v.baseline is None else f"{v.baseline:.4g}"
        change = "" if v.change is None else f"{v.change * 100:+.1f} %"
        cur = "" if v.current != v.current else f"{v.current:.4g}"
        lines.append(f"| {v.name} | {cur} | {base} | {change} | {v.status} | {v.note} |")
    return "\n".join(lines) + "\n"


def _load_optional(p: Path | None) -> dict[str, Any] | None:
    """A base run's results, or None when the job wrote none (no base build, or it did not run)."""
    if p is None or not p.exists():
        return None
    data = json.loads(p.read_text())
    return data if data.get("measures") else None


def compare(current_path: Path, baselines_dir: Path | None, confirm_path: Path | None,
            accepted_path: Path | None, accepted_before: Path | None, report_path: Path | None,
            mark_passed: bool, base_path: Path | None = None, base_confirm_path: Path | None = None) -> int:
    current = json.loads(current_path.read_text())
    baselines = _load_baselines(baselines_dir)
    confirm = json.loads(confirm_path.read_text()) if confirm_path else None
    accepted = _accepted(accepted_path, accepted_before)
    base = _load_optional(base_path)
    base_confirm = _load_optional(base_confirm_path)
    if (base is None) != (base_confirm is None):
        print("::warning title=Benchmarks::only one round of the base build ran, so no same-machine comparison")
        base = base_confirm = None
    verdicts = judge(current, baselines, confirm, accepted, base, base_confirm)
    text = report(verdicts, len(baselines), str(base.get("commit")) if base else None)
    print(text)
    if report_path:
        report_path.write_text(text)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a") as f:
            f.write(text)
    slower = [v for v in verdicts if v.status == "slower"]
    gone = [v for v in verdicts if v.status == "gone"]
    for v in verdicts:
        if v.status == "unmatched":
            print(f"::warning title=Benchmark not compared::{v.name}: {v.note}")
        if v.status == "warn":
            print(f"::warning title=Slower build::{v.name} {v.change * 100:+.1f} % (fails at {v.tolerance * 100:.0f} %)")
    for v in slower:
        against = "the base build" if v.note.startswith("same machine") else "earlier builds"
        print(f"::error title=Slower build::{v.name} {v.change * 100:+.1f} % against {against} ({v.note})")
    for v in gone:
        print(f"::error title=Benchmark missing::{v.name} {v.note}")
    failed = bool(slower or gone)
    if mark_passed and not failed:
        current["passed"] = True
        current_path.write_text(json.dumps(current, indent=2, sort_keys=True) + "\n")
    return 1 if failed else 0


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest="cmd", required=True)
    c = sub.add_parser("collect")
    c.add_argument("dirs", type=Path, nargs="+")
    c.add_argument("--out", type=Path, required=True)
    c.add_argument("--commit", default=os.environ.get("GITHUB_SHA", "local"))
    c.add_argument("--branch", default=os.environ.get("GITHUB_REF_NAME", "local"))
    f = sub.add_parser("fetch")
    f.add_argument("--out", type=Path, required=True)
    f.add_argument("--repo", default=os.environ.get("GITHUB_REPOSITORY", ""))
    f.add_argument("--branch", action="append", default=[], help="branch to take results from, in order")
    f.add_argument("--exclude-run", default=os.environ.get("GITHUB_RUN_ID"))
    k = sub.add_parser("compare")
    k.add_argument("current", type=Path)
    k.add_argument("--baselines", type=Path)
    k.add_argument("--confirm", type=Path)
    k.add_argument("--accepted", type=Path)
    k.add_argument("--accepted-before", type=Path)
    k.add_argument("--report", type=Path)
    k.add_argument("--mark-passed", action="store_true", help="set passed=true in CURRENT when it passes")
    k.add_argument("--base", type=Path, help="round 1 of the base build, run on the same machine")
    k.add_argument("--base-confirm", type=Path, help="round 2 of the base build, run on the same machine")
    n = sub.add_parser("newest")
    n.add_argument("dir", type=Path)
    a = p.parse_args(argv)
    if a.cmd == "newest":
        return newest(a.dir)
    if a.cmd == "collect":
        return collect(a.dirs, a.out, a.commit, a.branch)
    if a.cmd == "fetch":
        token = os.environ.get("GITHUB_TOKEN", "")
        if not token or not a.repo:
            print("::error title=Benchmarks::GITHUB_TOKEN and the repository are needed to fetch earlier results")
            return 1
        return fetch(a.out, a.repo, a.branch, token, a.exclude_run)
    return compare(a.current, a.baselines, a.confirm, a.accepted, a.accepted_before, a.report, a.mark_passed,
                   a.base, a.base_confirm)


if __name__ == "__main__":
    sys.exit(main())
