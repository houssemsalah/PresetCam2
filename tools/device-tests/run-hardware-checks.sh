#!/usr/bin/env bash
# Runs PresetCam's hardware checks (HardwareCheckTest) on a real phone connected over adb: a phone on
# USB, or a Samsung Remote Test Lab phone connected with its rdb tool. Works from Git Bash on Windows.
#
#   tools/device-tests/run-hardware-checks.sh <folder with the two APKs> [serial] [Test#method]
#
# The folder holds app-debug.apk and app-debug-androidTest.apk (the CI artifact "presetcam-apks").
# Results land in device-out/<date>/: summary.md, one log and one screenshot per check.
set -uo pipefail
export MSYS_NO_PATHCONV=1

APKS=${1:?"Give the folder holding app-debug.apk and app-debug-androidTest.apk"}
SERIAL=${2:-}
ONLY=${3:-}
ADB=${ADB:-adb}
command -v "$ADB" >/dev/null 2>&1 || ADB="$LOCALAPPDATA/Android/platform-tools/adb.exe"
[ -n "$SERIAL" ] || SERIAL=$("$ADB" devices | awk 'NR > 1 && $2 == "device" { print $1; exit }')
[ -n "$SERIAL" ] || { echo "No phone connected (adb devices is empty)"; exit 1; }
A() { "$ADB" -s "$SERIAL" "$@"; }

APP=com.presetcam.debug
RUNNER=$APP.test/androidx.test.runner.AndroidJUnitRunner
CLASS=com.presetcam.uitest.HardwareCheckTest${ONLY:+#$ONLY}
OUT=device-out/$(date +%Y%m%d-%H%M%S)
mkdir -p "$OUT"

app_apk=$(find "$APKS" -name 'app-debug.apk' | head -1)
test_apk=$(find "$APKS" -name 'app-debug-androidTest.apk' | head -1)
[ -f "$app_apk" ] && [ -f "$test_apk" ] || { echo "Both APKs are needed in $APKS"; exit 1; }

echo "Phone: $(A shell getprop ro.product.model | tr -d '\r') Android $(A shell getprop ro.build.version.release | tr -d '\r') ($SERIAL)"
A shell input keyevent KEYCODE_WAKEUP
A shell svc power stayon true >/dev/null 2>&1 || true
A shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true

echo "Installing..."
A install -r -g "$app_apk" || exit 1
A install -r -g "$test_apk" || exit 1
A shell rm -rf "/sdcard/Android/data/$APP/files/ui-gallery/hardware"

echo "Running $CLASS (about 10 minutes for all checks)..."
A shell am instrument -w -r -e class "$CLASS" "$RUNNER" | tee "$OUT/instrument.txt"

A pull "/sdcard/Android/data/$APP/files/ui-gallery/hardware" "$OUT/" >/dev/null || echo "Nothing to pull"
A logcat -d -v time > "$OUT/logcat.txt"
A shell svc power stayon false >/dev/null 2>&1 || true

echo
cat "$OUT/hardware/summary.md" 2>/dev/null || echo "No summary: see $OUT/instrument.txt"
echo
echo "Results in $OUT"
