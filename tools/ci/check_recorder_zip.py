#!/usr/bin/env python3
"""Checks an Export diagnostics zip from tools/ci/recorder-check.sh (docs/design/crash-reporting.md).

The check app was built as version A and version B; on the emulator A had a Java crash, a native
crash (SIGSEGV) and a 4 s freeze, then B was installed over it and had a Java crash. This passes only
if each record is filed under the version that had it, with its details, and if nothing private that
the forced crash's message carried (a photo path, a place) is anywhere in the zip.

    check_recorder_zip.py ZIP --a "0.0.1-recorder-check-a (9001)" --b "0.0.2-recorder-check-b (9002)" \
        [--native-pid PID] [--freeze-pid PID]

With the pids of the processes the check crashed and froze, the forced records are told apart from
real ones the recorder also caught on the emulator (a slow first start is a real freeze). Those
pass, but each is printed with the head of its record so it can be looked into; a crash or freeze
filed twice for one process still fails.
"""
import argparse
import io
import json
import re
import sys
import zipfile

PRIVATE = ["PRIVATE_0001", "/storage/emulated", "DCIM/Camera", "36.80650", "10.18150"]


def entries(z, prefix=""):
    """Every file in the zip as (path, text), going into zips inside it."""
    out = []
    for info in z.infolist():
        if info.is_dir():
            continue
        data = z.read(info)
        path = prefix + info.filename
        if info.filename.endswith(".zip"):
            with zipfile.ZipFile(io.BytesIO(data)) as inner:
                out += entries(inner, path + "!/")
        else:
            out.append((path, data.decode("utf-8", "replace")))
    return out


def pid_of(path):
    m = re.search(r"_pid(\d+)_", path)
    return int(m.group(1)) if m else None


def head(text, lines=14):
    """The record's first lines and the top of its first stack, for a note."""
    rows = text.splitlines()
    top = [r for r in rows[:6] if r.strip()]
    stack = [r for r in rows if r.lstrip().startswith("at ") or r.lstrip().startswith("#0")][:lines - len(top)]
    return " | ".join(top + [r.strip() for r in stack])


def check(zip_path, a, b, native_pid=None, freeze_pid=None):
    problems = []
    notes = []
    with zipfile.ZipFile(zip_path) as z:
        files = entries(z)
    by = dict(files)

    def under(version, kind):
        return {p: t for p, t in files if p.startswith(f"{version}/{kind}/")}

    for need in ("index.md", "index.json", "device.txt"):
        if need not in by:
            problems.append(f"{need} is missing")
    try:
        index = json.loads(by.get("index.json", "{}"))
        folders = [v.get("folder") for v in index.get("versions", [])]
        if folders[:2] != [b, a]:
            problems.append(f"index.json should list {b!r} then {a!r} first (newest first); it lists {folders}")
    except json.JSONDecodeError as e:
        problems.append(f"index.json does not parse: {e}")
        index = {}

    a_java = {p: t for p, t in under(a, "crashes").items() if "Recorder check: forced crash" in t}
    if len(a_java) != 1:
        problems.append(f"{a}: expected 1 record of the forced Java crash, found {len(a_java)}: {sorted(under(a, 'crashes'))}")
    for p, t in a_java.items():
        for want in ("IllegalStateException", "DebugFaultsActivity", "Screen: debug-faults", "actions (oldest first"):
            if want not in t:
                problems.append(f"{p}: has no {want!r}")
    b_java = {p: t for p, t in under(b, "crashes").items() if "Recorder check: forced crash" in t}
    if len(b_java) != 1:
        problems.append(f"{b}: expected 1 record of the forced Java crash, found {len(b_java)}: {sorted(under(b, 'crashes'))}")
    b_other = {**under(b, "native"), **under(b, "freezes")}
    if native_pid is None and freeze_pid is None:
        if b_other:
            problems.append(f"{b}: has native crash or freeze records that belong to {a}: {sorted(b_other)}")
    else:
        for p, t in sorted(b_other.items()):
            if pid_of(p) in (native_pid, freeze_pid):
                problems.append(f"{p}: a record of {a}'s forced fault is filed under {b}")
            else:
                notes.append(f"{p}: also caught on the emulator: {head(t)}")

    for kind in ("native", "crashes"):
        for v in (a, b):
            pids = [pid_of(p) for p in under(v, kind) if pid_of(p) is not None]
            twice = sorted({x for x in pids if pids.count(x) > 1})
            if twice:
                problems.append(f"{v}/{kind}: filed more than once for process {twice}")

    native = under(a, "native")
    if native_pid is not None:
        for p, t in sorted(native.items()):
            if pid_of(p) != native_pid:
                notes.append(f"{p}: a native crash the check did not cause: {head(t)}")
        native = {p: t for p, t in native.items() if pid_of(p) == native_pid}
    if len(native) != 1:
        problems.append(f"{a}: expected 1 native crash record{'' if native_pid is None else f' for process {native_pid}'}, found {len(native)}: {sorted(under(a, 'native'))}")
    for p, t in native.items():
        if not re.search(r"SIGSEGV|signal 11", t):
            problems.append(f"{p}: does not name SIGSEGV")
        if "actions (oldest first" not in t:
            problems.append(f"{p}: has no recent actions")

    freezes = {p: t for p, t in under(a, "freezes").items() if not p.endswith("ongoing.txt")}
    if freeze_pid is not None:
        for p, t in sorted(under(a, "freezes").items()):
            if pid_of(p) != freeze_pid:
                notes.append(f"{p}: a freeze the check did not cause: {head(t)}")
        freezes = {p: t for p, t in freezes.items() if pid_of(p) == freeze_pid}
    if len(freezes) != 1:
        problems.append(f"{a}: expected 1 ended freeze, found {sorted(under(a, 'freezes'))}")
    for p, t in freezes.items():
        m = re.search(r"Main thread blocked for ([0-9.]+) s", t)
        if not m or not 3.0 <= float(m.group(1)) <= 8.0:
            problems.append(f"{p}: freeze length {m.group(1) if m else '?'} s, expected about 4 s")
        if "DebugFaultsActivity" not in t:
            problems.append(f"{p}: the main thread's stack does not show DebugFaultsActivity")

    for v in (a, b):
        log = by.get(f"{v}/log.txt", "")
        name = v.rsplit(" (", 1)[0]
        if f"App start: Lumora {name}" not in log:
            problems.append(f"{v}/log.txt has no app start line of {name}")
        if f"{v}/exits.csv" not in by:
            problems.append(f"{v}/exits.csv is missing")

    for p, t in files:
        for s in PRIVATE:
            if s in t:
                problems.append(f"{p}: holds private text {s!r}")
    return problems, len(files), notes


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("zip")
    ap.add_argument("--a", required=True)
    ap.add_argument("--b", required=True)
    ap.add_argument("--native-pid", type=int)
    ap.add_argument("--freeze-pid", type=int)
    args = ap.parse_args()
    problems, n, notes = check(args.zip, args.a, args.b, args.native_pid, args.freeze_pid)
    for note in notes:
        print(f"::warning title=Crash recorder, also caught::{note}")
    if problems:
        for p in problems:
            print(f"::error title=Crash recorder::{p}")
        sys.exit(1)
    print(f"Crash recorder check passed: {n} files, each fault filed under its version, nothing private")


if __name__ == "__main__":
    main()
