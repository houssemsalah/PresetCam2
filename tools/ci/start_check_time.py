#!/usr/bin/env python3
"""Judges the crash-loop start check's time on the main thread (docs/design/crash-reporting.md, 11).

Reads the start_check_* counters of one version's counts.txt. The usual path reads and rewrites
starts.bin alone and must stay at or under 2 ms on the emulator at its slowest start; the rare
path that also asks Android for its exit records is reported, not judged.
"""
import sys

LIMIT_US = 2000


def judge(lines):
    c = {}
    for line in lines:
        k, _, v = line.strip().partition("=")
        if k and v.lstrip("-").isdigit():
            c[k] = int(v)
    starts = c.get("start_checks", 0)
    if starts < 1:
        return False, "no start check was counted for this version"
    mean = c.get("start_check_us_total", 0) / starts
    fast = c.get("start_check_file_us_max")
    asked = c.get("start_check_asked_android", 0)
    text = f"{starts} starts, mean {mean / 1000:.2f} ms"
    if fast is not None:
        text += f", slowest from starts.bin {fast / 1000:.2f} ms (limit {LIMIT_US / 1000:.0f} ms)"
    parts = [(k, c[f"start_check_{k}_us_max"]) for k in ("read", "write", "cpu") if f"start_check_{k}_us_max" in c]
    if parts:
        text += " (slowest " + ", ".join(f"{k} {us / 1000:.2f} ms" for k, us in parts) + ")"
    if asked:
        text += f", {asked} asked Android, slowest {c.get('start_check_asked_us_max', 0) / 1000:.2f} ms"
    if fast is None:
        return False, text + ": no start took the usual path"
    return fast <= LIMIT_US, text


def main():
    with open(sys.argv[1], encoding="utf-8") as f:
        ok, text = judge(f.readlines())
    print(("start check passed: " if ok else "start check FAILED: ") + text)
    if not ok:
        print(f"::error title=Crash recorder start check::{text}")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
