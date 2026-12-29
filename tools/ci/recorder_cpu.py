"""The crash recorder's own CPU from two snapshots of /proc/<pid>/stat and its threads' stat.

    python3 -I tools/ci/recorder_cpu.py BEFORE AFTER SECONDS

Each snapshot is the process's stat line, then one line per thread. The recorder's threads are
LumoraRecorder and LumoraRecFrames; together they must use under 0.1 % of one core over SECONDS
(docs/design/crash-reporting.md, "Cost"). The whole app's CPU is printed for context.
"""
import re
import sys

LIMIT = 0.001
THREADS = ("LumoraRecorder", "LumoraRecFrames")
TICKS = 100  # USER_HZ on Android


def parse(path):
    rows = []
    with open(path, encoding="utf-8", errors="replace") as f:
        for line in f:
            m = re.match(r"^(\d+) \((.*)\) (.*)$", line.strip())
            if not m:
                continue
            rest = m.group(3).split()
            # Fields after "(comm)": state is index 0, utime index 11, stime index 12.
            rows.append((int(m.group(1)), m.group(2), int(rest[11]) + int(rest[12])))
    return rows


def main(argv):
    if len(argv) != 4:
        print(__doc__)
        return 2
    before, after, seconds = parse(argv[1]), parse(argv[2]), float(argv[3])
    if not before or not after:
        print("FAIL: no stat lines read")
        return 1
    app = (after[0][2] - before[0][2]) / TICKS / seconds
    b = {tid: (name, t) for tid, name, t in before[1:]}
    used = 0
    found = []
    for tid, name, t in after[1:]:
        if name in THREADS:
            found.append(name)
            used += t - b.get(tid, (name, 0))[1]
    share = used / TICKS / seconds
    print(f"app: {app * 100:.2f} % of one core over {seconds:.0f} s")
    print(f"recorder threads {sorted(set(found))}: {used} ticks, {share * 100:.3f} % (limit {LIMIT * 100:.1f} %)")
    if "LumoraRecorder" not in found:
        print("FAIL: the LumoraRecorder thread was not found")
        return 1
    if share >= LIMIT:
        print("FAIL: the recorder costs too much CPU")
        return 1
    print("OK")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
