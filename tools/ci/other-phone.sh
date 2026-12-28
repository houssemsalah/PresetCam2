#!/usr/bin/env bash
# One "other phone" of the emulator matrix (docs/design/tester-build.md), run inside
# reactivecircus/android-emulator-runner by the other-phones job in android.yml.
#
# 1. The tester build: the fast APK installs and opens to a live camera picture on this Android
#    version and screen, as a tester's phone would get it.
# 2. The screen and capture tests named in UI_CLASSES, through tools/ui-tests/run-on-emulator.sh,
#    with their screenshots in ui-out/ for the gallery.
set -uo pipefail
APP=com.presetcam.debug
OUT=ui-out
mkdir -p "$OUT"
adb wait-for-device
{ echo "Android $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r'))"
  adb shell wm size; adb shell wm density; } | tee "$OUT/phone.txt"

echo "::group::Tester build opens"
adb uninstall "$APP" >/dev/null 2>&1 || true
fast_ok=0
if adb install -r -g app/build/outputs/apk/fast/app-fast.apk; then
  adb shell settings put global presetcam_skip_first_run 1 || true
  adb logcat -c
  adb shell am start -W -n "$APP/com.presetcam.MainActivity" | tee "$OUT/fast-start.txt"
  for _ in $(seq 1 90); do
    if adb logcat -d -s CameraEngine:I | grep -q "First frame"; then fast_ok=1; break; fi
    sleep 1
  done
  adb logcat -d > "$OUT/fast-logcat.txt"
  adb exec-out screencap -p > "$OUT/fast-first-screen.png" || true
  if adb shell pidof "$APP" >/dev/null; then :; else echo "The tester build is not running after start"; fast_ok=0; fi
else
  echo "The tester build did not install"
fi
adb uninstall "$APP" >/dev/null 2>&1 || true
echo "::endgroup::"
if [ "$fast_ok" != 1 ]; then
  echo "::error title=Other phones::the tester build did not reach a live camera picture within 90 s on $(head -1 "$OUT/phone.txt")"
fi

bash tools/ui-tests/run-on-emulator.sh
tests=$(cat "$OUT/status.txt" 2>/dev/null || echo 1)
# The runner exits 0 so the pictures are always kept; the job's last step reads this.
if [ "$fast_ok" = 1 ] && [ "$tests" = 0 ]; then echo 0 > "$OUT/status.txt"; else echo 1 > "$OUT/status.txt"; fi
exit 0
