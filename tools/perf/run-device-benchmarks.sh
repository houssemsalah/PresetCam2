#!/usr/bin/env bash
# The device half of the speed benchmarks (docs/design/ci-benchmarks.md), inside
# reactivecircus/android-emulator-runner in android.yml's perf-device job.
#
# Installs the "fast" APK (the build the phone runs) and its test APK, then in each of two rounds:
#   1. runs PerfBenchmarkTest (shutter to saved, Smart merge, slider render, memory, errors);
#   2. times COLD_STARTS cold starts from the launch intent to the camera's first preview frame,
#      both read from the same log clock (ActivityTaskManager "START u0" and CameraEngine
#      "First frame N ms after bind"), after one untimed launch.
# Results: $OUT/round1 and $OUT/round2, one device.<measure>.json each. Exit 1 on any failure.
set -uo pipefail

APP=com.presetcam.debug
RUNNER=$APP.test/androidx.test.runner.AndroidJUnitRunner
OUT=${PERF_OUT:-perf-device}
COLD_STARTS=${COLD_STARTS:-5}
FAST_APK=${FAST_APK:-app/build/outputs/apk/fast/app-fast.apk}
TEST_APK=${TEST_APK:-app/build/outputs/apk/androidTest/fast/app-fast-androidTest.apk}
mkdir -p "$OUT"
status=0

adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put global hide_error_dialogs 1 || true
adb shell getprop ro.build.version.release > "$OUT/emulator.txt"
adb uninstall "$APP" >/dev/null 2>&1 || true
adb uninstall "$APP.test" >/dev/null 2>&1 || true
adb shell rm -rf "/sdcard/Android/data/$APP" || true
adb install -r -g "$FAST_APK" || exit 1
adb install -r -g "$TEST_APK" || exit 1
# A fresh emulator compiles a new app in the background for minutes after install, which made the
# first round up to 23 % slower than the second. Compile both ahead of time now, so every round
# measures the same compiled code (a phone reaches this state once the app has been used a while).
adb shell cmd package compile -m speed -f "$APP" || exit 1
adb shell cmd package compile -m speed -f "$APP.test" || exit 1
# The fast build is not debuggable: say so in the log, so a debug APK here is noticed.
adb shell dumpsys package "$APP" | grep -m1 -o 'flags=\[[^]]*\]' | tee -a "$OUT/emulator.txt"
if adb shell dumpsys package "$APP" | grep -m1 'flags=\[' | grep -q DEBUGGABLE; then
  echo "::error title=Benchmarks::the APK under test is debuggable; the benchmarks must run on the fast build"
  exit 1
fi

cold_starts() {
  local round=$1 file="$OUT/round$1/device.cold_start_to_preview_ms.json"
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
      echo "::error title=Benchmarks::cold start $i of round $round showed no camera preview within 60 s"
      adb logcat -d > "$OUT/round$round/cold-start-$i-logcat.txt"
      status=1
      return
    fi
    echo "round $round cold start $i: $ms ms"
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

for round in 1 2; do
  echo "::group::Round $round"
  mkdir -p "$OUT/round$round"
  adb logcat -c
  timeout 1500 adb shell am instrument -w -r -e class com.presetcam.uitest.PerfBenchmarkTest -e round "$round" "$RUNNER" | tee "$OUT/round$round/instrument.txt"
  code=${PIPESTATUS[0]}
  adb logcat -d > "$OUT/round$round/logcat.txt"
  if [ "$code" = 124 ] || grep -qE 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_CODE: 0$' "$OUT/round$round/instrument.txt"; then
    echo "::error title=Benchmarks::PerfBenchmarkTest round $round failed (see instrument.txt)"
    grep -A15 -E 'FAILURES!!!|There was 1 failure|Exception' "$OUT/round$round/instrument.txt" | head -40
    status=1
  fi
  adb shell sync
  sleep 2
  rm -rf "$OUT/.pull" && mkdir -p "$OUT/.pull"
  adb pull "/sdcard/Android/data/$APP/files/ui-gallery/perf" "$OUT/.pull/" >/dev/null 2>&1 || true
  cp "$OUT/.pull/perf/round$round/"*.json "$OUT/round$round/" 2>/dev/null || { echo "::error title=Benchmarks::no results from round $round"; status=1; }
  tail -12 "$OUT/.pull/perf/summary.md" 2>/dev/null || true
  rm -rf "$OUT/.pull"
  cold_starts "$round"
  ls -la "$OUT/round$round"
  echo "::endgroup::"
done

exit $status
