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
  adb pull "/sdcard/Android/data/$APP/files/ui-gallery" "$OUT/" >/dev/null || echo "::warning::Nothing to pull after $class"
  # The GPU start-up check's report, in the job log too (artifacts may not be reachable).
  find "$OUT" -path '*develop-gpu*' -name summary.md -exec head -c 8000 {} \; 2>/dev/null || true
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
  adb shell am start -W -n "$APP/com.presetcam.MainActivity" >/dev/null 2>&1 || true
  timeout $(( seconds + 300 )) adb shell monkey -p "$APP" -s 2312 --throttle "$throttle" \
    --pct-syskeys 0 --pct-appswitch 0 --pct-anyevent 0 -v "$events" > "$OUT/monkey.txt" 2>&1
  adb logcat -d > "$OUT/monkey-logcat.txt"
  tail -n 40 "$OUT/monkey.txt"
  grep -n "CRASH\|ANR in\|NOT RESPONDING\|FATAL EXCEPTION" "$OUT/monkey.txt" "$OUT/monkey-logcat.txt" | head -40 || true
  echo "::endgroup::"
  if grep -q "// CRASH\|// NOT RESPONDING\|ANR in" "$OUT/monkey.txt" || ! grep -q "Monkey finished" "$OUT/monkey.txt"; then
    echo "::warning::Monkey run found a crash or ANR, or did not finish; see monkey.txt"
    echo "FAILURES!!! monkey"
    status=1
  else
    echo "OK (monkey: $events events, no crash or ANR)"
  fi
}

# UI_CLASSES picks the classes for this emulator ("Class:seconds ..."); the workflow runs the
# three groups on three emulators at once. With no value, run them all here one after another.
for entry in ${UI_CLASSES:-ScreenTourTest:2700 ProcessingGalleryTest:1800 LookRenderTest:600 DevelopGpuCheckTest:300 EditorQualityTest:2400}; do
  if [ "${entry%%:*}" = Monkey ]; then run_monkey "${entry##*:}"; else run_class "${entry%%:*}" "${entry##*:}"; fi
done

ls -R "$OUT" | head -200
echo "$status" > "$OUT/status.txt"
exit 0
