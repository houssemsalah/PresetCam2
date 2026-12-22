#!/usr/bin/env bash
# Smoke checks nothing else makes, run inside reactivecircus/android-emulator-runner by
# .github/workflows/smoke.yml. Results go to smoke-out/; exit status 1 on any failure.
#
#   smoke.sh release   The minified (R8) release APK: install, open the camera, open the editor on a
#                      shared photo, share a photo to it; fails on a crash or a class or method R8
#                      removed or renamed (ClassNotFoundException, NoSuchMethodError...).
#   smoke.sh monkey    5000 random events on the debug APK with a fixed seed; fails on a crash or ANR.
set -uo pipefail

MODE=${1:?usage: smoke.sh release|monkey}
OUT=smoke-out
mkdir -p "$OUT"
status=0
fail() { echo "::error::$*"; echo "FAIL: $*" >> "$OUT/result.txt"; status=1; }

case "$MODE" in
  release) APP=com.presetcam; APK=apks/release/app-release-smoke.apk ;;
  monkey) APP=com.presetcam.debug; APK=apks/debug/app-debug.apk ;;
  *) echo "unknown mode $MODE"; exit 2 ;;
esac

adb wait-for-device
adb shell settings put global hide_error_dialogs 1 || true
adb shell getprop ro.build.version.release > "$OUT/emulator-android-version.txt"
adb uninstall "$APP" >/dev/null 2>&1 || true
adb install -r "$APK" || { fail "install of $APK failed"; exit 1; }
for p in CAMERA RECORD_AUDIO ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION POST_NOTIFICATIONS READ_MEDIA_IMAGES; do
  adb shell pm grant "$APP" "android.permission.$p" 2>/dev/null || true
done
adb logcat -c
adb logcat -b crash -c || true
adb logcat -G 16M || true

# The app's process ids seen during the run, to pick its lines out of the full log.
PIDS="$OUT/pids.txt"
: > "$PIDS"
note_pid() { adb shell pidof "$APP" 2>/dev/null | tr ' ' '\n' | sed '/^$/d' >> "$PIDS"; }

# A photo in MediaStore for the editor intents: a screenshot of whatever is on screen.
shared_photo() {
  adb exec-out screencap -p > "$OUT/smoke-photo.png"
  adb shell content insert --uri content://media/external/images/media \
    --bind _display_name:s:presetcam-smoke.png --bind relative_path:s:Pictures/ --bind mime_type:s:image/png >/dev/null
  local id
  id=$(adb shell content query --uri content://media/external/images/media --projection _id \
    --where "_display_name=\'presetcam-smoke.png\'" | sed -n 's/.*_id=\([0-9]*\).*/\1/p' | tail -1)
  [ -n "$id" ] || return 1
  local uri="content://media/external/images/media/$id"
  adb shell content write --uri "$uri" < "$OUT/smoke-photo.png" || return 1
  adb shell content update --uri "$uri" --bind is_pending:i:0 >/dev/null 2>&1 || true
  echo "$uri"
}

if [ "$MODE" = release ]; then
  echo "== camera"
  adb shell am start -W -n "$APP/.MainActivity" | tee "$OUT/start-camera.txt"
  sleep 15; note_pid
  adb exec-out screencap -p > "$OUT/release-camera.png"
  [ -s "$PIDS" ] || fail "the release app was not running 15 s after launch"

  if uri=$(shared_photo); then
    echo "== editor from EDIT $uri"
    adb shell am start -W -a android.intent.action.EDIT -t image/png -d "$uri" --grant-read-uri-permission -n "$APP/.MainActivity" | tee "$OUT/start-edit.txt"
    sleep 20; note_pid
    adb exec-out screencap -p > "$OUT/release-editor-edit.png"
    echo "== editor from SEND"
    adb shell am start -W -a android.intent.action.SEND -t image/png --eu android.intent.extra.STREAM "$uri" --grant-read-uri-permission -n "$APP/.MainActivity" | tee "$OUT/start-send.txt"
    sleep 20; note_pid
    adb exec-out screencap -p > "$OUT/release-editor-send.png"
  else
    fail "could not put a test photo in MediaStore; the editor was not opened"
  fi
  # Back to the camera, then let it run a little longer.
  adb shell am start -W -n "$APP/.MainActivity" >/dev/null
  sleep 10; note_pid
  [ -n "$(adb shell pidof "$APP" 2>/dev/null)" ] || fail "the release app's process died during the smoke run"
else
  echo "== monkey"
  adb shell am start -W -n "$APP/.MainActivity" >/dev/null
  sleep 8; note_pid
  # Fixed seed so a failure replays exactly; system keys off so it stays inside the app.
  adb shell monkey -p "$APP" --pct-syskeys 0 --throttle 100 -s 20261222 -v 5000 > "$OUT/monkey.txt" 2>&1
  note_pid
  tail -5 "$OUT/monkey.txt"
  grep -q "// CRASH\|// NOT RESPONDING\|ANR in $APP" "$OUT/monkey.txt" && fail "monkey hit a crash or ANR (see monkey.txt)"
  grep -q "Monkey finished" "$OUT/monkey.txt" || fail "monkey did not finish its 5000 events (see monkey.txt)"
fi

adb logcat -d > "$OUT/logcat.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>/dev/null || true
if grep -q "$APP" "$OUT/crash.txt"; then
  fail "crash buffer has a crash of $APP: $(grep -m1 -A2 'FATAL EXCEPTION' "$OUT/crash.txt" | tr '\n' ' ')"
fi
grep -q "ANR in $APP" "$OUT/logcat.txt" && fail "ANR in $APP"
# R8 problems: a class, method or field that minification removed or renamed, even when caught.
sort -u "$PIDS" -o "$PIDS"
while read -r pid; do
  [ -n "$pid" ] || continue
  grep -E "^[0-9-]+ [0-9:.]+ +$pid " "$OUT/logcat.txt" \
    | grep -E "ClassNotFoundException|NoSuchMethodError|NoSuchFieldError|AbstractMethodError|NoClassDefFoundError|IncompatibleClassChangeError" \
    >> "$OUT/r8-problems.txt" || true
done < "$PIDS"
if [ -s "$OUT/r8-problems.txt" ]; then
  fail "missing classes or methods in $APP: $(head -3 "$OUT/r8-problems.txt" | tr '\n' ' ')"
fi

[ "$status" = 0 ] && echo "PASS: $MODE" >> "$OUT/result.txt"
cat "$OUT/result.txt"
exit "$status"
