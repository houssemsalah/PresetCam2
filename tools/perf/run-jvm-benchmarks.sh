#!/usr/bin/env bash
# The JVM half of the speed benchmarks (docs/design/ci-benchmarks.md), in android.yml's perf-jvm job.
#
# GitHub's machines differ in speed in ways the calibration does not cancel, so the newest build
# that passed (BASE_DIR, a git worktree) runs on this same machine, in the order base, this, this,
# base; compare_perf.py compares each round of this build with the base round next to it.
# Results: perf-jvm/round1, round2 and, when the base ran both times, base-round1 and base-round2.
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
fi
exit 0
