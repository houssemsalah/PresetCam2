#!/usr/bin/env bash
# The JVM half of the speed benchmarks (docs/design/ci-benchmarks.md), in android.yml's perf-jvm job.
#
# GitHub's machines differ in speed in ways the calibration does not cancel, so the newest build
# that passed (BASE_DIR, a git worktree) runs on this same machine, in the order base, this, this,
# base; compare_perf.py compares each round of this build with the base round next to it.
# Results: perf-jvm/round1, round2 and, when the base ran both times, base-round1 and base-round2;
# when a measure's two pairs disagree (one round slower, the other not), a third pair, base-round3
# then round3, decides by two out of three (L9, supervisor Dec 28).
# Exit 1 when this build's benchmarks fail; a base that cannot run only means no same-machine
# comparison (the job then compares with earlier builds), and says so.
set -uo pipefail
OUT=${PERF_OUT:-perf-jvm}
BASE_DIR=${BASE_DIR:-}
mkdir -p "$OUT"
echo "Machine: $(lscpu | sed -n 's/^Model name:[[:space:]]*//p' | head -1), $(nproc) cores" | tee "$OUT/machine.txt"

# run DIR LABEL: one round of the benchmarks of the checkout in DIR, results to $OUT/LABEL.
run() {
  local dir=$1 label=$2 log="${RUNNER_TEMP:-/tmp}/bench-$2.log"
  echo "::group::$label ($(git -C "$dir" rev-parse --short HEAD))"
  rm -rf "$dir/app/build/perf"
  (cd "$dir" && env -u GITHUB_SHA ./gradlew --no-daemon :app:testDebugUnitTest -Pbenchmarks=true) > "$log" 2>&1
  local code=$?
  grep -E '^PERF |FAILED|BUILD' "$log" || true
  echo "::endgroup::"
  if [ "$code" != 0 ] || ! ls "$dir"/app/build/perf/jvm.*.json >/dev/null 2>&1; then
    tail -40 "$log"
    return 1
  fi
  mkdir -p "$OUT/$label" && mv "$dir"/app/build/perf/* "$OUT/$label/"
  # Gradle keeps the tests' own output to itself, so the results are printed from what they wrote.
  python3 -I - "$OUT/$label" <<'PY' || true
import json, pathlib, sys
for f in sorted(pathlib.Path(sys.argv[1]).glob("jvm.*.json")):
    d = json.loads(f.read_text())
    gc = sum(d.get("gc_ms") or [])
    print(f"PERF {d['name']} median {d['median']:.3f} ({d.get('median_ms', 0):.1f} ms), "
          f"spread {d['spread'] * 100:.1f} %, gc in timed runs {gc:.0f} ms, ms {d.get('ms')}")
PY
}

base=false
if [ -n "$BASE_DIR" ]; then
  if run "$BASE_DIR" base-round1; then base=true
  else echo "::warning title=Benchmarks::the base build's JVM benchmarks did not run, so they are compared with earlier builds only"; fi
fi
run . round1 || { echo "::error title=Benchmarks::JVM benchmarks failed in round 1"; exit 1; }
run . round2 || { echo "::error title=Benchmarks::JVM benchmarks failed in round 2"; exit 1; }
if $base && ! run "$BASE_DIR" base-round2; then
  echo "::warning title=Benchmarks::the base build's second JVM round did not run, so no same-machine comparison"
  rm -rf "$OUT/base-round1"
  base=false
fi
if $base; then
  undecided=$(bash tools/perf/needs-third.sh "$OUT") || exit 1
  if [ -n "$undecided" ]; then
    echo "The two pairs disagree on: $undecided; running a third pair"
    if run "$BASE_DIR" base-round3; then
      run . round3 || { echo "::error title=Benchmarks::JVM benchmarks failed in round 3"; exit 1; }
    else
      echo "::warning title=Benchmarks::the base build's third JVM round did not run; the two pairs stand"
      rm -rf "$OUT/base-round3"
    fi
  fi
fi
exit 0
