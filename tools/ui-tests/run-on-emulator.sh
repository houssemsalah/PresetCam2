#!/usr/bin/env bash
# Runs PresetCam's emulator tests and pulls everything they saved into ui-out/.
# Called by .github/workflows/ui-tests.yml inside reactivecircus/android-emulator-runner.
set -uo pipefail

APP=com.presetcam.debug
RUNNER=$APP.test/androidx.test.runner.AndroidJUnitRunner
OUT=ui-out
mkdir -p "$OUT"

adb wait-for-device
# Animations off so screenshots are taken on settled screens.
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
# The emulator's launcher can stall on a busy CI machine; hide "isn't responding" dialogs so they don't cover the app.
adb shell settings put global hide_error_dialogs 1 || true
adb shell getprop ro.build.version.release > "$OUT/emulator-android-version.txt"
adb shell wm size >> "$OUT/emulator-android-version.txt"

# Start from a clean app: no data, models or results left from an earlier run.
adb uninstall "$APP" >/dev/null 2>&1 || true
adb uninstall "$APP.test" >/dev/null 2>&1 || true
adb shell rm -rf "/sdcard/Android/data/$APP" || true
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb install -r -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell settings put global presetcam_skip_first_run 1  # debug builds then skip the first-run tour

status=0
PROFILE=""

# "S25:1" makes the classes after it run like a Galaxy S25 Ultra set as its owner uses it:
# 1440 x 3120, the larger display size (density 640, 360 dp wide), text at 1.1x and the bold font.
# Their pictures go in ui-gallery/s25/.
use_s25() {
  echo "::group::Galaxy S25 Ultra profile"
  adb shell wm size 1440x3120
  adb shell wm density 640
  adb shell settings put system font_scale 1.1
  adb shell settings put secure font_weight_adjustment 300 || true
  adb shell wm size; adb shell wm density
  sleep 3
  PROFILE=s25
  echo "::endgroup::"
}

run_class() {
  local class=$1
  echo "::group::$class"
  adb logcat -c
  # ART can dump the whole memory map into the log under memory pressure: keep room for the app's own lines.
  adb logcat -G 16M >/dev/null 2>&1 || true
  # The first-launch test needs the app as a new user meets it: no camera or microphone
  # permission. Revoking from inside the test would kill its own process, so do it here.
  case "$class" in *firstLaunchPermissions*)
    adb shell pm revoke "$APP" android.permission.CAMERA || true
    adb shell pm revoke "$APP" android.permission.RECORD_AUDIO || true
    adb shell am force-stop "$APP" || true ;;
  esac
  # A hung class must not use up the whole job: give each one at most $2 seconds.
  timeout "$2" adb shell am instrument -w -r -e class "com.presetcam.uitest.$class" "$RUNNER" | tee "$OUT/$class.txt"
  [ "${PIPESTATUS[0]}" = 124 ] && echo "TIMED OUT after $2 s" | tee -a "$OUT/$class.txt" && status=1
  adb logcat -d > "$OUT/$class-logcat.txt"
  # Pull after every class, so a later hang or timeout still leaves these images.
  adb shell sync
  sleep 2
  if [ -n "$PROFILE" ]; then
    # A phone profile's pictures go in their own folder, so they never replace the default ones.
    rm -rf "$OUT/.pull" && mkdir -p "$OUT/.pull" "$OUT/ui-gallery/$PROFILE"
    adb pull "/sdcard/Android/data/$APP/files/ui-gallery" "$OUT/.pull/" >/dev/null || echo "::warning::Nothing to pull after $class"
    cp -r "$OUT/.pull/ui-gallery/." "$OUT/ui-gallery/$PROFILE/" 2>/dev/null || true
    rm -rf "$OUT/.pull"
  else
    adb pull "/sdcard/Android/data/$APP/files/ui-gallery" "$OUT/" >/dev/null || echo "::warning::Nothing to pull after $class"
  fi
  # The GPU start-up check's report, in the job log too (artifacts may not be reachable).
  find "$OUT" -path '*develop-gpu*' -name summary.md -exec head -c 8000 {} \; 2>/dev/null || true
  # A failed class's FAIL rows and the app's own errors and warnings, in the job log too, so a
  # failure can be read without the artifact (Dec 30: back camera photos on Android 10 and 13).
  if grep -q "FAILURES!!!\|INSTRUMENTATION_FAILED\|Process crashed\|TIMED OUT" "$OUT/$class.txt"; then
    echo "--- FAIL rows in the gallery summaries"
    grep -rh "FAIL" --include=summary.md "$OUT/ui-gallery" 2>/dev/null | cut -c1-600 | tail -40 || true
    echo "--- app errors and warnings (last 120)"
    app_pids=$(grep -oE "Start proc ([0-9]+):$APP" "$OUT/$class-logcat.txt" | grep -oE "[0-9]+" | sort -u | tr '\n' '|' | sed 's/|$//')
    # The app's process ids from the start lines; with none (started before the log was cleared),
    # the lines of the app's own tags.
    if [ -n "$app_pids" ]; then pattern="^\S+ \S+ +($app_pids) +[0-9]+ [EWF] "
    else pattern=" [EWF] (CameraEngine|Camera[A-Za-z]*|Stack[A-Za-z]*|Develop[A-Za-z]*|Capture[A-Za-z]*|Photo[A-Za-z]*|AndroidRuntime) *:"; fi
    grep -E "$pattern" "$OUT/$class-logcat.txt" | grep -vE "EGL_emulation|OpenGLRenderer|chatty|HostConnection" | cut -c1-300 | tail -120 || true
    echo "--- camera and merge events (last 80)"
    grep -E " [IDEW] (CameraEngine|Stack|PhotoCapture|CaptureFlow) *:" "$OUT/$class-logcat.txt" | cut -c1-300 | tail -80 || true
  fi
  echo "::endgroup::"
  # am instrument exits 0 even when tests fail; read its report instead.
  if grep -q "FAILURES!!!\|INSTRUMENTATION_FAILED\|Process crashed\|TIMED OUT" "$OUT/$class.txt"; then
    echo "::warning::$class had failures, see $class.txt"
    status=1
  fi
}

# "Monkey:seconds" runs random taps, swipes and keys inside the app (and nowhere else) for that
# long, with a fixed seed so a crash can be replayed, and fails on any crash or ANR.
run_monkey() {
  local seconds=$1
  local throttle=250
  local events=$(( seconds * 1000 / throttle * 9 / 10 ))
  echo "::group::Monkey ($seconds s, $events events)"
  adb logcat -c
  # Crashes and ANRs are streamed to a file as they happen: the full log rolls over long before
  # 30 minutes are up.
  adb logcat -v time AndroidRuntime:E ActivityManager:E '*:S' > "$OUT/monkey-errors.txt" 2>&1 &
  local logger=$!
  adb shell am start -W -n "$APP/com.presetcam.MainActivity" >/dev/null 2>&1 || true
  timeout $(( seconds + 300 )) adb shell monkey -p "$APP" -s 2312 --throttle "$throttle" \
    --pct-syskeys 0 --pct-appswitch 0 --pct-anyevent 0 --ignore-crashes --ignore-timeouts \
    -v "$events" > "$OUT/monkey.txt" 2>&1
  kill "$logger" 2>/dev/null || true
  adb logcat -d > "$OUT/monkey-logcat.txt"
  tail -n 40 "$OUT/monkey.txt"
  grep -n "CRASH\|ANR in\|NOT RESPONDING\|FATAL EXCEPTION" "$OUT/monkey.txt" "$OUT/monkey-logcat.txt" | head -40 || true
  # The run goes on after a crash, so print every crash's stack here: the log is all a reader may get.
  grep -A30 "FATAL EXCEPTION\|ANR in" "$OUT/monkey-errors.txt" | cut -c1-240 | head -300 || true
  # What took the screen from the app: activity starts the monkey allowed or refused, and the
  # app's process ending, in the minute before the first freeze (the log is all a reader gets).
  local first
  first=$(grep -m1 -n "NOT RESPONDING\|// CRASH" "$OUT/monkey.txt" | cut -d: -f1)
  if [ -n "$first" ]; then
    echo "-- monkey.txt before the first crash or freeze"
    sed -n "$(( first > 60 ? first - 60 : 1 )),$(( first + 5 ))p" "$OUT/monkey.txt" | grep -v "^    // Injection Failed" | cut -c1-200
  fi
  echo "-- activity changes"
  grep -E "ActivityTaskManager: (START|Displayed)|Rejecting start|Allowing start|has died|Force finishing|Process $APP" "$OUT/monkey-logcat.txt" | cut -c1-220 | tail -60 || true
  grep -c "Monkey finished" "$OUT/monkey.txt" | sed 's/^/monkey finished: /'
  echo "::endgroup::"
  # A freeze in another app (the launcher, say) is reported above but is not the app's: the app
  # fails on its own crash or freeze, or when the run did not reach its end.
  if grep -q "// CRASH: $APP\|// NOT RESPONDING: $APP\|ANR in $APP" "$OUT/monkey.txt" || ! grep -q "Monkey finished" "$OUT/monkey.txt"; then
    echo "::warning::Monkey run found a crash or ANR, or did not finish; see monkey.txt"
    echo "FAILURES!!! monkey"
    status=1
  else
    echo "OK (monkey: $events events, no crash or ANR)"
  fi
}

# Cold start, measured the way Android reports it (am start -W TotalTime): the app is stopped
# before each launch. A debug build on an emulator, so the numbers only compare runs of this
# script with each other, never with a phone (NEEDS_HOUSSEM #17 has the phone measurement).
run_startup() {
  local runs=$1
  echo "::group::Startup ($runs cold starts)"
  : > "$OUT/startup.txt"
  adb shell am start -W -n "$APP/com.presetcam.MainActivity" >/dev/null 2>&1 || true  # first launch compiles; not counted
  sleep 5
  for i in $(seq 1 "$runs"); do
    adb shell am force-stop "$APP"
    sleep 2
    adb shell am start -W -n "$APP/com.presetcam.MainActivity" | tr -d '\r' | awk -F': ' '/TotalTime/ {print $2}' >> "$OUT/startup.txt"
    sleep 4
  done
  cat "$OUT/startup.txt"
  # One more launch with the method profiler on (sampling every 0.5 ms), so the slow parts of
  # start-up can be named. The profiler slows the app, so this launch is not counted above.
  adb shell am force-stop "$APP"
  sleep 2
  adb shell rm -f /data/local/tmp/startup.trace
  adb shell am start -W -n "$APP/com.presetcam.MainActivity" --start-profiler /data/local/tmp/startup.trace --sampling 500 >/dev/null 2>&1 || true
  sleep 4
  adb shell am profile stop "$APP" || true
  sleep 4
  if adb pull /data/local/tmp/startup.trace "$OUT/startup.trace" >/dev/null 2>&1; then
    # The slowest methods on the main thread during that launch, printed so the log alone names them.
    python3 "$(dirname "$0")/dmtrace_summary.py" "$OUT/startup.trace" main 45 || echo "startup trace not readable"
  else
    echo "no startup trace"
  fi
  local count
  count=$(grep -c '^[0-9]' "$OUT/startup.txt" || true)
  echo "::endgroup::"
  if [ "$count" -lt "$runs" ]; then
    echo "FAILURES!!! startup: only $count of $runs launches reported a time"
    status=1
  else
    echo "OK (startup ms, median of $runs: $(sort -n "$OUT/startup.txt" | awk '{a[NR]=$1} END {print a[int((NR+1)/2)]}'), min $(sort -n "$OUT/startup.txt" | head -1), max $(sort -n "$OUT/startup.txt" | tail -1))"
  fi
}

# UI_CLASSES picks the classes for this emulator ("Class:seconds ..."); the workflow runs the
# three groups on three emulators at once. With no value, run them all here one after another.
for entry in ${UI_CLASSES:-ScreenTourTest:2700 ProcessingGalleryTest:1800 LookRenderTest:600 DevelopGpuCheckTest:300 EditorQualityTest:2400}; do
  case "${entry%%:*}" in
    Monkey) run_monkey "${entry##*:}" ;;
    Startup) run_startup "${entry##*:}" ;;
    S25) use_s25 ;;
    *) run_class "${entry%%:*}" "${entry##*:}" ;;
  esac
done

# The self-test's own results, printed so the log alone has them (the artifact can be hard to reach).
for f in "$OUT"/ui-gallery/full-selftest/summary.md "$OUT"/ui-gallery/full-selftest/results.csv; do
  [ -f "$f" ] || continue
  echo "::group::$(basename "$f")"
  echo "=== BEGIN $(basename "$f") ==="
  cat "$f"
  echo "=== END $(basename "$f") ==="
  echo "::endgroup::"
done

ls -R "$OUT" | head -200
echo "$status" > "$OUT/status.txt"
exit 0
