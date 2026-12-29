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
noisy measure's blind spot is in the open. A measure too noisy for that fails only when it may be
slower than its start tolerance: on one machine, the one-sided upper bound of the slowdown in each pair
(Hodges-Lehmann shift, exact Mann-Whitney law, 2.5 % risk) passes it (L12). A slowdown wanted on purpose is listed in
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
    status: str  # ok, warn, slower, noisy, new, accepted, gone, unmatched
    current: float
    baseline: float | None
    change: float | None
    tolerance: float
    note: str = ""
    # Same machine only: the pairs (this round against the base round next to it) disagreed, so a
    # third pair decides (run-jvm-benchmarks.sh and run-device-benchmarks.sh run one).
    undecided: bool = False
    # Same machine only: how far the base build's own rounds are apart (max - min over their mean),
    # set when that is more than the start tolerance, so the job warns that the base was unsteady.
    base_gap: float | None = None


# For roughly normal samples, the median of n has a standard error of 1.2533 sigma / sqrt(n), and
# sigma is about IQR / 1.349: so 0.929 x IQR / sqrt(n). Spreads here are IQR / median.
MEDIAN_SE_PER_IQR = 1.2533 / 1.349


def _samples(x: dict[str, Any]) -> int:
    return len(x.get("samples") or x.get("ms") or [])


def pair_noise(pairs: list[tuple[dict[str, Any], dict[str, Any]]]) -> float | None:
    """What an unchanged build may differ from its base by, on one machine: the larger of
    4 standard errors of the difference of the two medians (each from its own spread and number of
    samples), and twice the gap between the base's own rounds (what "no change" looked like in this
    very job). None when a round does not say how many samples it took."""
    errors = []
    for cur, ref in pairs:
        n_cur, n_ref = _samples(cur), _samples(ref)
        if n_cur < 3 or n_ref < 3:
            return None
        se_cur = MEDIAN_SE_PER_IQR * cur.get("spread", 0.0) / n_cur ** 0.5
        se_ref = MEDIAN_SE_PER_IQR * ref.get("spread", 0.0) / n_ref ** 0.5
        errors.append((se_cur ** 2 + se_ref ** 2) ** 0.5)
    noise = 4.0 * statistics.median(errors)
    bases = [ref["median"] for _, ref in pairs if ref.get("median")]
    if len(bases) >= 2:
        gap = (max(bases) - min(bases)) / statistics.mean(bases)
        noise = max(noise, 2.0 * gap)
    return noise


# One-sided risk of each pair's upper bound on the slowdown (L12): the bound is passed by a real
# slowdown at most 2.5 % of the time.
UPPER_RISK = 0.025


def _mann_whitney_counts(m: int, n: int) -> list[int]:
    """How many of the C(m+n, m) orderings of two samples of sizes M and N give each value of the
    Mann-Whitney U (0..m*n), when both samples come from one distribution: the exact null law."""
    # counts[j][u] for the first sample's size so far (rows) and the second's size N.
    prev = [[1] + [0] * (m * n) for _ in range(n + 1)]  # size 0 against any: U = 0, one ordering
    for i in range(1, m + 1):
        cur = [[0] * (m * n + 1) for _ in range(n + 1)]
        cur[0][0] = 1  # against an empty second sample: U = 0
        for j in range(1, n + 1):
            row, left, up = cur[j], cur[j - 1], prev[j]
            for u in range(i * j + 1):
                # The largest of all i + j values is either in the first sample (it beats all j: U - j
                # from the rest) or in the second (it adds nothing to U).
                row[u] = (up[u - j] if u >= j else 0) + left[u]
        prev = cur
    return prev[n]


def _upper_rank_cut(m: int, n: int, risk: float) -> int | None:
    """The largest K with P(U <= K) <= RISK under no change, or None when even U = 0 is likelier
    (too few samples for a bound at that risk)."""
    counts = _mann_whitney_counts(m, n)
    total = sum(counts)
    acc, cut = 0, None
    for k, c in enumerate(counts):
        acc += c
        if acc / total > risk:
            break
        cut = k
    return cut


def _values(x: dict[str, Any]) -> list[float]:
    return [float(v) for v in (x.get("ms") or x.get("samples") or [])]


def shift_upper(cur: list[float], ref: list[float], risk: float = UPPER_RISK) -> float | None:
    """A one-sided upper bound on how much slower CUR is than REF, in their units: the Moses bound for
    the Hodges-Lehmann shift (the order statistic of all pairwise differences cur - ref that the
    exact Mann-Whitney law puts at RISK). It needs no normal law, so a few runs that a busy machine
    slowed (two modes, 160 and 190 ms) widen it only as much as they make the shift uncertain.
    None when either sample has fewer than 3 values; +inf when they are too few for the RISK."""
    m, n = len(cur), len(ref)
    if m < 3 or n < 3:
        return None
    cut = _upper_rank_cut(m, n, risk)
    if cut is None:
        return float("inf")
    diffs = sorted(c - r for c in cur for r in ref)
    return diffs[m * n - 1 - cut]


def _noisy_but_bounded(pairs: list[tuple[dict[str, Any], dict[str, Any]]], kind: dict[str, Any]) -> tuple[bool, str]:
    """L12 (supervisor, Dec 29): a measure too noisy to judge fails only when it may be slower than
    its start tolerance. For each pair, the upper bound on the slowdown (shift_upper) over the base
    round's median; the measure is cleared only when no pair's bound passes the start tolerance and
    the absolute floor. Each pair is its own ABBA neighbour, so a base round that ran slow (making
    this build look fast) never clears a slow round of this build: with two pairs the largest bound
    decides. Two pairs that are not cleared ask for a third (undecided, below): one base round that
    ran fast makes this build look slow just as one that ran slow hides a slowdown (run 52555312182:
    base rounds 4219 and 3381 ms, this build 3940 and 3953 ms). With three pairs the middle bound
    decides, so two of the three must clear, the same majority that judges a slowdown.
    Returns (cleared, a note with the deciding bound)."""
    bounds: list[tuple[float, float]] = []
    for cur, ref in pairs:
        c, r = _values(cur), _values(ref)
        up = shift_upper(c, r)
        if up is None or not r:
            return False, ""
        base_median = statistics.median(r)
        bounds.append((up / base_median if base_median else float("inf"), up))
    bounds.sort(reverse=True)
    three = len(bounds) >= 3
    rel, absolute = bounds[1] if three else bounds[0]
    start = kind["tolerance"]
    cleared = not (rel > start and absolute > kind["floor"])
    if rel == float("inf"):
        bound = "unbounded (too few runs)"
    else:
        bound = f"{rel * 100:+.1f} % ({absolute:+.4g} {kind['floor_unit']}".rstrip() + ")"
    how = f"in 2 of {len(bounds)} pairs" if three else "pair by pair"
    return cleared, f"slower by at most {bound} at {UPPER_RISK * 100:g} % risk, {how}"


def _tolerance(kind: dict[str, Any], spreads: list[float], fixed: bool,
               noise: float | None = None) -> tuple[float, bool]:
    """The tolerance of a measure and whether it is too noisy to judge.

    Tolerance starts at the kind's value and grows with the measure's noise, but only up to twice
    the start (L6, supervisor Dec 28): a measure noisier than that is not judged on a wider
    tolerance, it fails as too noisy, because a benchmark that cannot see its own budget's slowdowns
    hides them. FIXED (the cumulative limit against the last release) never grows.

    The noise is NOISE when given (same machine: pair_noise, the uncertainty of the compared
    medians), else 4x the median spread of single samples (the fallback, whose results come from
    other jobs and say nothing of their round-to-round gap).
    """
    start = kind["tolerance"]
    if noise is None:
        noise = 4.0 * statistics.median(spreads) if spreads else 0.0
    noisy = start > 0 and noise > 2.0 * start
    if fixed:
        return start, noisy
    return min(MAX_TOLERANCE, max(start, noise)), noisy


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


def _same_machine(name: str, m: dict[str, Any], rounds: list[dict[str, Any] | None],
                  base_rounds: list[dict[str, Any] | None]) -> list[tuple[dict[str, Any], dict[str, Any]]] | None:
    """The pairs (this build's round, the base round next to it) of NAME taken the same way, or None.

    ROUNDS are this build's rounds 2 and 3 (round 1 is M), BASE_ROUNDS the base's rounds 1 to 3. The
    first two pairs are required; the third counts only when both of its rounds have the measure.
    """
    mine = [m, *rounds]
    pairs = []
    for i, (cur_run, base_run) in enumerate(zip(mine, base_rounds)):
        if cur_run is None or base_run is None:
            if i < 2:
                return None
            continue
        cur = cur_run if i == 0 else cur_run["measures"].get(name)
        ref = base_run["measures"].get(name)
        if cur is None or ref is None or cur.get("version") != m.get("version") or ref.get("version") != m.get("version"):
            if i < 2:
                return None
            continue
        pairs.append((_time_basis(cur), _time_basis(ref)))
    return pairs


def _time_basis(x: dict[str, Any]) -> dict[str, Any]:
    """A JVM measure as its own milliseconds, for a comparison on one machine.

    The calibration ratio exists to compare runs on different machines. On one machine, base and
    this build interleaved, it only adds the calibration's own noise: on Dec 29 (run 52413214599)
    the four rounds' workloads were steady to within 1-3 % while the calibration moved 23 % between
    two Gradle runs (develop 1435 ms in both, ratio 13.0 against 10.6). So the same-machine verdict
    uses the timed runs' milliseconds; device measures are times already.
    """
    ms = x.get("ms")
    if not str(x.get("name", "")).startswith("jvm.") or not ms:
        return x
    s = sorted(float(v) for v in ms)
    med = statistics.median(s)
    out = dict(x)
    out.update(median=med, median_ms=med, unit="ms",
               spread=(s[(len(s) * 3) // 4] - s[len(s) // 4]) / med if med else 0.0)
    return out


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


def _judge_same_machine(name: str, pairs: list[tuple[dict[str, Any], dict[str, Any]]], kind: dict[str, Any],
                        accepted: dict[str, dict[str, Any]], base: dict[str, Any] | None, release: bool) -> Verdict:
    m, b1 = pairs[0]
    spreads = [x.get("spread", 0.0) for pair in pairs for x in pair]
    noise = pair_noise(pairs)
    tolerance, noisy = _tolerance(kind, spreads, fixed=release, noise=noise)
    results = [_over(cur, ref, kind, tolerance) for cur, ref in pairs]
    overs = [r[0] for r in results]
    changes = sorted(r[1] for r in results)
    floors = sorted(r[2] for r in results)
    commit = str((base or {}).get("commit", ""))[:7]
    who = f"the last release, build {commit}" if release else f"build {commit}"
    limit = "cumulative limit" if release else "tolerance"
    note = (f"same machine as {who}; {limit} {tolerance * 100:.0f} %, floor {kind['floor']:g} "
            f"{kind['floor_unit']}".rstrip() + f"; spread {statistics.median(spreads) * 100:.1f} %"
            + (f", noise of the medians {noise * 100:.1f} %" if noise is not None else "")
            + "; rounds " + ", ".join(f"{r[1] * 100:+.1f} %" for r in results))
    # Two pairs: slower only when both are. Three pairs (the third run because the first two
    # disagreed): slower when at least two are. The change shown is the one those rounds agree on.
    if len(pairs) >= 3:
        over = sum(overs) >= 2
        change, floor_delta = changes[1], floors[1]
        note += f"; {sum(overs)} of 3 pairs over"
        undecided = False
    else:
        over = all(overs)
        change, floor_delta = changes[0], floors[0]
        undecided = any(overs) and not over
        if undecided:
            note += "; the two pairs disagree, so not confirmed"
        elif over:
            note += "; both pairs over, confirmed"
    bases = [ref["median"] for _, ref in pairs if ref.get("median")]
    base_gap = (max(bases) - min(bases)) / statistics.mean(bases) if len(bases) >= 2 else 0.0
    unsteady = base_gap if base_gap > kind["tolerance"] else None
    if unsteady is not None:
        note += (f"; the base's own rounds are {base_gap * 100:.0f} % apart ("
                 + " / ".join(f"{b:.4g}" for b in bases) + ")")
    if noisy:
        said = (noise if noise is not None else 4 * statistics.median(spreads)) * 100
        why = f"its noise ({said:.0f} %) is over twice its start tolerance (2 x {kind['tolerance'] * 100:.0f} %)"
        cleared, bound = _noisy_but_bounded(pairs, kind)
        if not cleared:
            # Two pairs not cleared: a third pair decides (the jobs run it when needs-third lists this).
            third = len(pairs) < 3
            v = Verdict(name, "noisy", m["median"], b1["median"], change, tolerance,
                        note + f"; too noisy to judge: {why}" + (f", and it may be {bound}" if bound else "")
                        + ("; a third pair decides" if third else ""), base_gap=unsteady)
            v.undecided = third
            return v
        # Noisy, but even its worst case is inside the start tolerance: it cannot hide a slowdown.
        note += f"; noisy ({why}), but {bound}, inside the start tolerance {kind['tolerance'] * 100:.0f} %"
        v = _verdict(name, False, change, floor_delta, m["median"], b1["median"], kind["tolerance"], kind, note, accepted)
        v.base_gap = unsteady
        return v
    v = _verdict(name, over, change, floor_delta, m["median"], b1["median"], tolerance, kind, note, accepted)
    v.undecided = undecided
    v.base_gap = unsteady
    return v


def judge(current: dict[str, Any], baselines: list[dict[str, Any]], confirm: dict[str, Any] | None,
          accepted: dict[str, dict[str, Any]], base: dict[str, Any] | None = None,
          base_confirm: dict[str, Any] | None = None, third: dict[str, Any] | None = None,
          base_third: dict[str, Any] | None = None, release: bool = False) -> list[Verdict]:
    """Verdicts for every measure of CURRENT (round 1); CONFIRM is round 2 and THIRD round 3.

    BASE, BASE_CONFIRM and BASE_THIRD are the base build's rounds on the same machine. RELEASE: the base
    is the last release, so its limit is the kind's start tolerance, fixed (cumulative, against drift).
    """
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
        pairs = None
        if base is not None and base_confirm is not None and confirm is not None:
            pairs = _same_machine(name, m, [confirm, third], [base, base_confirm, base_third])
        if pairs is not None:
            verdicts.append(_judge_same_machine(name, pairs, kind, accepted, base, release))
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
        tolerance, noisy = _tolerance(kind, spreads, fixed=False)
        cur = m["median"]
        change = (cur - base_value) / base_value if base_value else (float("inf") if cur > 0 else 0.0)
        floor_delta = m.get(kind["floor_field"], cur) - base_floor_value
        over = change > tolerance and floor_delta > kind["floor"]
        note = (f"tolerance {tolerance * 100:.0f} %, floor {kind['floor']:g} {kind['floor_unit']}".strip()
                + f"; spread {statistics.median(spreads) * 100:.1f} %")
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
        if noisy:
            # One-sided (L12): fail only when the change plus its noise (4x the spread) may pass the
            # start tolerance and the floor; the re-run's change counts when it is the larger.
            worst = change
            if confirm is not None and name in confirm["measures"] and base_value:
                worst = max(worst, (confirm["measures"][name]["median"] - base_value) / base_value)
            spread_noise = 4.0 * statistics.median(spreads)
            upper = worst + spread_noise
            if upper > kind["tolerance"] and upper * base_floor_value > kind["floor"]:
                verdicts.append(Verdict(name, "noisy", cur, base_value, change, tolerance,
                                        note + "; too noisy to judge: 4x its spread is over twice its start tolerance, "
                                        f"and it may be slower by {upper * 100:+.1f} %"))
                continue
            note += (f"; noisy (4x its spread is over twice its start tolerance), but slower by at most "
                     f"{upper * 100:+.1f} %, inside the start tolerance {kind['tolerance'] * 100:.0f} %")
            verdicts.append(_verdict(name, False, change, floor_delta, cur, base_value, kind["tolerance"], kind,
                                     note, accepted))
            continue
        verdicts.append(_verdict(name, over, change, floor_delta, cur, base_value, tolerance, kind, note, accepted))
    return verdicts


def report(verdicts: list[Verdict], n_baselines: int, base_commit: str | None = None, release: bool = False) -> str:
    head = []
    if base_commit:
        which = "the last release" if release else "the newest build that passed"
        head.append(f"Baseline: build {base_commit[:7]}, {which}, run on the same machine in this job "
                    "(order: base, this, this, base, and a third pair where the first two disagree). "
                    "Measures it did not take the same way use earlier builds.")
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
            mark_passed: bool, base_path: Path | None = None, base_confirm_path: Path | None = None,
            third_path: Path | None = None, base_third_path: Path | None = None, release: bool = False,
            require_base: bool = False) -> int:
    current = json.loads(current_path.read_text())
    baselines = _load_baselines(baselines_dir)
    confirm = json.loads(confirm_path.read_text()) if confirm_path else None
    accepted = _accepted(accepted_path, accepted_before)
    base = _load_optional(base_path)
    base_confirm = _load_optional(base_confirm_path)
    third = _load_optional(third_path)
    base_third = _load_optional(base_third_path)
    if (base is None) != (base_confirm is None):
        print("::warning title=Benchmarks::only one round of the base build ran, so no same-machine comparison")
        base = base_confirm = None
    if (third is None) != (base_third is None):
        third = base_third = None
    verdicts = judge(current, baselines, confirm, accepted, base, base_confirm, third, base_third, release)
    text = report(verdicts, len(baselines), str(base.get("commit")) if base else None, release)
    print(text)
    if report_path:
        report_path.write_text(text)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a") as f:
            f.write(text)
    failing = [v for v in verdicts if v.status in ("slower", "gone", "noisy")]
    for v in verdicts:
        if v.status == "unmatched":
            print(f"::warning title=Benchmark not compared::{v.name}: {v.note}")
        if v.base_gap is not None:
            print(f"::warning title=Benchmark base unsteady::{v.name}: the base build's own rounds are "
                  f"{v.base_gap * 100:.0f} % apart, more than the start tolerance; judged pair by pair ({v.note})")
        if v.status == "warn":
            print(f"::warning title=Slower build::{v.name} {v.change * 100:+.1f} % (fails at {v.tolerance * 100:.0f} %)")
    for v in failing:
        if v.status == "slower":
            against = ("the last release" if release else "the base build") if v.note.startswith("same machine") \
                else "earlier builds"
            print(f"::error title=Slower build::{v.name} {v.change * 100:+.1f} % against {against} ({v.note})")
        elif v.status == "noisy":
            print(f"::error title=Benchmark too noisy::{v.name}: {v.note}")
        else:
            print(f"::error title=Benchmark missing::{v.name} {v.note}")
    failed = bool(failing)
    if require_base and base is None:
        # L9 (supervisor, Dec 28): a build that is published must have been compared on the same machine.
        print("::error title=Benchmarks::this build would be published, but the base build did not run on the "
              "same machine, so its speed was not compared; nothing is published without that comparison")
        failed = True
    if mark_passed and not failed:
        current["passed"] = True
        current_path.write_text(json.dumps(current, indent=2, sort_keys=True) + "\n")
    return 1 if failed else 0


def needs_third(paths: list[Path], release: bool) -> int:
    """Prints the measures whose two same-machine pairs disagree: the jobs then run a third pair."""
    current, confirm, base, base_confirm = (json.loads(p.read_text()) for p in paths)
    for v in judge(current, [], confirm, {}, base, base_confirm, release=release):
        if v.undecided:
            print(v.name)
    return 0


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
    k.add_argument("--third", type=Path, help="round 3 of this build, run when the first two pairs disagreed")
    k.add_argument("--base-third", type=Path, help="round 3 of the base build")
    k.add_argument("--release", action="store_true", help="the base is the last release: fixed cumulative limit")
    k.add_argument("--require-base", action="store_true", help="fail when the base did not run (a build to publish)")
    t = sub.add_parser("needs-third")
    t.add_argument("current", type=Path)
    t.add_argument("confirm", type=Path)
    t.add_argument("base", type=Path)
    t.add_argument("base_confirm", type=Path)
    t.add_argument("--release", action="store_true")
    n = sub.add_parser("newest")
    n.add_argument("dir", type=Path)
    a = p.parse_args(argv)
    if a.cmd == "newest":
        return newest(a.dir)
    if a.cmd == "needs-third":
        return needs_third([a.current, a.confirm, a.base, a.base_confirm], a.release)
    if a.cmd == "collect":
        return collect(a.dirs, a.out, a.commit, a.branch)
    if a.cmd == "fetch":
        token = os.environ.get("GITHUB_TOKEN", "")
        if not token or not a.repo:
            print("::error title=Benchmarks::GITHUB_TOKEN and the repository are needed to fetch earlier results")
            return 1
        return fetch(a.out, a.repo, a.branch, token, a.exclude_run)
    return compare(a.current, a.baselines, a.confirm, a.accepted, a.accepted_before, a.report, a.mark_passed,
                   a.base, a.base_confirm, a.third, a.base_third, a.release, a.require_base)


if __name__ == "__main__":
    sys.exit(main())
