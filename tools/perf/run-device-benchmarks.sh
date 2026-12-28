#!/usr/bin/env bash
# The device half of the speed benchmarks (docs/design/ci-benchmarks.md), inside
# reactivecircus/android-emulator-runner in android.yml's perf-device job.
#
# Each round installs a "fast" APK (the build the phone runs) and its test APK, compiles both ahead
# of time, then:
#   1. runs PerfBenchmarkTest (shutter to saved, Smart merge, slider render, memory, errors);
#   2. times COLD_STARTS cold starts from the launch intent to the camera's first preview frame,
#      both read from the same log clock (ActivityTaskManager "START u0" and CameraEngine
#      "First frame N ms after bind"), after one untimed launch.
# When BASE_FAST_APK and BASE_TEST_APK name the newest build that passed, it runs on the same
# emulator in the order base, this, this, base, so compare_perf.py can compare each round of this
# build with the base round next to it (GitHub's machines differ too much for anything else).
# Results: $OUT/round1, round2 and, when the base ran both times, base-round1 and base-round2, one
# device.<measure>.json each. When a measure's two pairs disagree, a third pair (base-round3, then
# round3: the base is still installed) decides by two out of three. Exit 1 when this build fails; a base that fails only means no
# same-machine comparison, and says so.
set -uo pipefail

APP=com.presetcam.debug
RUNNER=$APP.test/androidx.test.runner.AndroidJUnitRunner
OUT=${PERF_OUT:-perf-device}
COLD_STARTS=${COLD_STARTS:-5}
FAST_APK=${FAST_APK:-app/build/outputs/apk/fast/app-fast.apk}
TEST_APK=${TEST_APK:-app/build/outputs/apk/androidTest/fast/app-fast-androidTest.apk}
mkdir -p "$OUT"
echo "Machine: $(lscpu | sed -n 's/^Model name:[[:space:]]*//p' | head -1), $(nproc) cores" | tee "$OUT/machine.txt"
status=0

adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put global hide_error_dialogs 1 || true
adb shell getprop ro.build.version.release > "$OUT/emulator.txt"
BASE_FAST_APK=${BASE_FAST_APK:-}
BASE_TEST_APK=${BASE_TEST_APK:-}

# install FAST TEST: a clean install of both APKs, compiled ahead of time. Returns 1 on failure.
install() {
  adb uninstall "$APP" >/dev/null 2>&1 || true
  adb uninstall "$APP.test" >/dev/null 2>&1 || true
  adb shell rm -rf "/sdcard/Android/data/$APP" || true
  adb install -r -g "$1" || return 1
  adb install -r -g "$2" || return 1
  # A fresh emulator compiles a new app in the background for minutes after install, which made the
  # first round up to 23 % slower than the second. Compile both ahead of time now, so every round
  # measures the same compiled code (a phone reaches this state once the app has been used a while).
  adb shell cmd package compile -m speed -f "$APP" || return 1
  adb shell cmd package compile -m speed -f "$APP.test" || return 1
  # The fast build is not debuggable: say so in the log, so a debug APK here is noticed.
  adb shell dumpsys package "$APP" | grep -m1 -o 'flags=\[[^]]*\]' | tee -a "$OUT/emulator.txt"
  if adb shell dumpsys package "$APP" | grep -m1 'flags=\[' | grep -q DEBUGGABLE; then
    echo "::error title=Benchmarks::the APK under test is debuggable; the benchmarks must run on the fast build"
    return 1
  fi
}

# cold_starts LABEL: cold starts of the installed app, to $OUT/LABEL. Returns 1 on failure.
cold_starts() {
  local round=$1 file="$OUT/$1/device.cold_start_to_preview_ms.json"
  local samples=()
  adb shell am force-stop "$APP"
  sleep 2
  adb shell am start -W -n "$APP/com.presetcam.MainActivity" >/dev/null 2>&1   # untimed: warms the OS caches
  sleep 8
  for i in $(seq 1 "$COLD_STARTS"); do
    adb shell am force-stop "$APP"
    sleep 3
    adb logcat -c
    adb shell am start -n "$APP/com.presetcam.MainActivity" >/dev/null
    local ms=""
    for _ in $(seq 1 120); do
      sleep 0.5
      ms=$(adb logcat -d -v epoch -s ActivityTaskManager:I CameraEngine:I | tr -d '\r' | python3 -I -c '
import re, sys
start = frame = None
for line in sys.stdin:
    m = re.match(r"\s*(\d+\.\d+)\s", line)
    if not m:
        continue
    t = float(m.group(1))
    if start is None and "START u0" in line and "com.presetcam.MainActivity" in line:
        start = t
    elif start is not None and "First frame" in line and "after bind" in line:
        frame = t
        break
if start is not None and frame is not None:
    print(round((frame - start) * 1000))
')
      [ -n "$ms" ] && break
    done
    if [ -z "$ms" ]; then
      echo "::error title=Benchmarks::cold start $i of $round showed no camera preview within 60 s"
      adb logcat -d > "$OUT/$round/cold-start-$i-logcat.txt"
      return 1
    fi
    echo "$round cold start $i: $ms ms"
    samples+=("$ms")
    sleep 4
  done
  python3 -I - "$file" "${samples[@]}" <<'EOF'
import json, statistics, sys
path, values = sys.argv[1], [float(v) for v in sys.argv[2:]]
s = sorted(values)
median = statistics.median(s)
spread = (s[(len(s) * 3) // 4] - s[len(s) // 4]) / median if len(s) >= 3 and median else 0.0
json.dump({"name": "device.cold_start_to_preview_ms", "version": "d2", "unit": "ms", "median": median,
           "spread": spread, "samples": values}, open(path, "w"))
print(f"round {path}: cold start to preview median {median:.0f} ms, spread {spread * 100:.1f} %")
EOF
}

# measure LABEL ROUND: one round of the installed build, to $OUT/LABEL. Returns 1 on failure.
measure() {
  local label=$1 round=$2 dir="$OUT/$1" failed=0
  echo "::group::$label"
  mkdir -p "$dir"
  adb logcat -c
  timeout 1500 adb shell am instrument -w -r -e class com.presetcam.uitest.PerfBenchmarkTest -e round "$round" "$RUNNER" | tee "$dir/instrument.txt"
  local code=${PIPESTATUS[0]}
  adb logcat -d > "$dir/logcat.txt"
  if [ "$code" = 124 ] || grep -qE 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_CODE: 0$' "$dir/instrument.txt"; then
    echo "::warning title=Benchmarks::PerfBenchmarkTest failed in $label (see instrument.txt)"
    grep -A15 -E 'FAILURES!!!|There was 1 failure|Exception' "$dir/instrument.txt" | head -40
    failed=1
  fi
  adb shell sync
  sleep 2
  rm -rf "$OUT/.pull" && mkdir -p "$OUT/.pull"
  adb pull "/sdcard/Android/data/$APP/files/ui-gallery/perf" "$OUT/.pull/" >/dev/null 2>&1 || true
  cp "$OUT/.pull/perf/round$round/"*.json "$dir/" 2>/dev/null || { echo "::warning title=Benchmarks::no results from $label"; failed=1; }
  tail -12 "$OUT/.pull/perf/summary.md" 2>/dev/null || true
  rm -rf "$OUT/.pull"
  cold_starts "$label" || failed=1
  ls -la "$dir"
  echo "::endgroup::"
  return $failed
}

# run_this LABEL ROUND: a round of this build, whose failure fails the job.
run_this() {
  measure "$1" "$2" && return 0
  echo "::error title=Benchmarks::the device benchmarks failed in $1"
  status=1
}

base=false
if [ -n "$BASE_FAST_APK" ] && [ -n "$BASE_TEST_APK" ]; then
  if install "$BASE_FAST_APK" "$BASE_TEST_APK" && measure base-round1 1; then base=true
  else
    echo "::warning title=Benchmarks::the base build did not run on the emulator, so the device measures are compared with earlier builds only"
    rm -rf "$OUT/base-round1"
  fi
fi
install "$FAST_APK" "$TEST_APK" || { echo "::error title=Benchmarks::could not install this build"; exit 1; }
run_this round1 1
run_this round2 2
if $base; then
  if ! { install "$BASE_FAST_APK" "$BASE_TEST_APK" && measure base-round2 2; }; then
    echo "::warning title=Benchmarks::the base build's second round did not run, so no same-machine comparison"
    rm -rf "$OUT/base-round1" "$OUT/base-round2"
    base=false
  fi
fi
if $base; then
  undecided=$(bash tools/perf/needs-third.sh "$OUT") || { echo "::error title=Benchmarks::could not read the rounds"; exit 1; }
  if [ -n "$undecided" ]; then
    echo "The two pairs disagree on: $undecided; running a third pair"
    if measure base-round3 3; then
      install "$FAST_APK" "$TEST_APK" || { echo "::error title=Benchmarks::could not install this build"; exit 1; }
      run_this round3 3
    else
      echo "::warning title=Benchmarks::the base build's third round did not run; the two pairs stand"
      rm -rf "$OUT/base-round3"
    fi
  fi
fi

exit $status
