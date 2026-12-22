#!/usr/bin/env bash
# One phone session for everything that still needs a real phone (docs/PHONE_BATCH.md, docs/FIX_PLAN.md):
# a phone on USB, or a Samsung Remote Test Lab phone connected with its rdb tool. Git Bash on Windows.
#
#   tools/device-tests/run-phone-batch.sh <folder with the two APKs> [serial] [--auto-only]
#
# The folder holds app-debug.apk and app-debug-androidTest.apk (CI artifact "presetcam-apks").
# Part 1 runs on its own (instrumentation: GPU self-check, every hardware check). Part 2 asks for a few
# taps on the phone (remote screen or in hand), one step at a time, and reads the app's own log lines
# after each. --auto-only skips part 2. Everything lands in device-out/<date>/, with summary.md.
set -uo pipefail
export MSYS_NO_PATHCONV=1

APKS=${1:?"Give the folder holding app-debug.apk and app-debug-androidTest.apk"}
SERIAL=${2:-}
AUTO_ONLY=0
for a in "$@"; do [ "$a" = "--auto-only" ] && AUTO_ONLY=1; done
[ "$SERIAL" = "--auto-only" ] && SERIAL=""
ADB=${ADB:-adb}
command -v "$ADB" >/dev/null 2>&1 || ADB="$LOCALAPPDATA/Android/platform-tools/adb.exe"
[ -n "$SERIAL" ] || SERIAL=$("$ADB" devices | awk 'NR > 1 && $2 == "device" { print $1; exit }')
[ -n "$SERIAL" ] || { echo "No phone connected (adb devices is empty)"; exit 1; }
A() { "$ADB" -s "$SERIAL" "$@"; }

APP=com.presetcam.debug
RUNNER=$APP.test/androidx.test.runner.AndroidJUnitRunner
GALLERY=/sdcard/Android/data/$APP/files/ui-gallery
OUT=device-out/$(date +%Y%m%d-%H%M%S)
SUMMARY=$OUT/summary.md
mkdir -p "$OUT"

app_apk=$(find "$APKS" -name 'app-debug.apk' | head -1)
test_apk=$(find "$APKS" -name 'app-debug-androidTest.apk' | head -1)
[ -f "$app_apk" ] && [ -f "$test_apk" ] || { echo "Both APKs are needed in $APKS"; exit 1; }

MODEL=$(A shell getprop ro.product.model | tr -d '\r')
{
  echo "# Phone batch on $MODEL Android $(A shell getprop ro.build.version.release | tr -d '\r') ($SERIAL), $(date '+%Y-%m-%d %H:%M')"
  echo
  echo "| Item | Result | Measured |"
  echo "|---|---|---|"
} > "$SUMMARY"
row() { echo "| $1 | $2 | $(echo "$3" | tr '|\n' '/ ' | cut -c1-400) |" | tee -a "$SUMMARY"; }

A shell input keyevent KEYCODE_WAKEUP
A shell svc power stayon true >/dev/null 2>&1 || true
A shell settings put system screen_off_timeout 1800000 >/dev/null 2>&1 || true
A logcat -G 16M >/dev/null 2>&1 || true

echo "Installing on $MODEL..."
A install -r -g "$app_apk" || exit 1
A install -r -g "$test_apk" || exit 1
A shell rm -rf "$GALLERY/hardware" "$GALLERY/develop-gpu"

# ------------------------------------------------------------------ part 1: automatic

echo; echo "== 1/2 Editor GPU self-check on a real GPU (DevelopGpuCheckTest)"
A shell am instrument -w -r -e class com.presetcam.uitest.DevelopGpuCheckTest "$RUNNER" > "$OUT/develop-gpu-instrument.txt"
A pull "$GALLERY/develop-gpu" "$OUT/" >/dev/null 2>&1
gpu_note=$(cat "$OUT/develop-gpu/summary.md" 2>/dev/null | grep -m1 -E '^- (ok|FAIL)' || true)
if grep -q '^- ok' <<<"$gpu_note"; then row "Editor GPU matches the CPU reference" PASS "$gpu_note"
elif [ -n "$gpu_note" ]; then row "Editor GPU matches the CPU reference" FAIL "$gpu_note"
else row "Editor GPU matches the CPU reference" FAIL "no result; see develop-gpu-instrument.txt"; fi

echo; echo "== 2/2 Hardware checks (HardwareCheckTest, about 10 minutes)"
A shell am instrument -w -r -e class com.presetcam.uitest.HardwareCheckTest "$RUNNER" > "$OUT/hardware-instrument.txt"
A pull "$GALLERY/hardware" "$OUT/" >/dev/null 2>&1
if [ -f "$OUT/hardware/summary.md" ]; then
  # One row per check, as the test wrote it (PASS / FAIL / ERROR).
  grep -E '^\| R[0-9]' "$OUT/hardware/summary.md" | tee -a "$SUMMARY"
else
  row "Hardware checks" FAIL "no summary; see hardware-instrument.txt"
fi

if [ "$AUTO_ONLY" = 1 ]; then
  A shell svc power stayon false >/dev/null 2>&1 || true
  echo; echo "Part 2 skipped (--auto-only). Results in $OUT"; exit 0
fi

# ------------------------------------------------------------------ part 2: a few taps

# Asks for one step, clears the log first, then saves the log of that step to $OUT/<slug>.log.
step() {
  local slug=$1; shift
  A logcat -c
  A shell am start -n "$APP/com.presetcam.MainActivity" >/dev/null 2>&1
  echo; echo "== $slug"; printf '%s\n' "$@"
  read -r -p "Press Enter when done (s + Enter to skip): " answer
  A logcat -d -v time > "$OUT/$slug.log"
  [ "$answer" != "s" ]
}
lines() { grep -h "$2" "$OUT/$1.log" 2>/dev/null; }

# R4 item 4: the slowest-shutter setting reaches the camera as an AE frame-rate range.
if step r4-slowest-shutter \
  "In PresetCam: Settings > Slowest auto shutter > 1/30 s (or the nearest offered), back to the camera," \
  "pick the Daily preset, aim at a dim corner of the room and take 3 photos."; then
  fr=$(lines r4-slowest-shutter "Slowest shutter 1/" | tail -1 | sed 's/.*Slowest shutter/Slowest shutter/')
  if [ -n "$fr" ]; then row "R4.4 slowest shutter as AE frame rate" PASS "$fr (check below that the photos' exposure is at or faster than the limit)"
  else row "R4.4 slowest shutter as AE frame rate" FAIL "no 'Slowest shutter' line: the setting did not reach the session (or the phone lists no fitting range)"; fi
  lines r4-slowest-shutter "Read-back" | tail -3 | sed 's/.*Read-back/Read-back/' > "$OUT/r4-readback.txt"
  row "R4.4 exposure of the 3 photos" NEEDS-EYES "read-back lines in r4-readback.txt: exposure time must be <= the limit"
fi

# F02 shutter lag and F03 shot to shot.
if step f02-f03-shutter \
  "Settings > Slowest auto shutter back to 'Camera decides'. On Daily, in normal room light," \
  "tap the shutter 10 times as fast as the app takes them."; then
  lags=$(lines f02-f03-shutter "Photo .*: frames in" | sed -E 's/.*frames in ([0-9]+) ms.*/\1/' | tr '\n' ' ')
  n=$(wc -w <<<"$lags"); over=$(for v in $lags; do [ "$v" -gt 300 ] && echo x; done | wc -l)
  if [ "$n" -eq 0 ]; then row "F02 shutter lag" FAIL "no 'Photo ...: frames in' lines"
  elif [ "$over" -eq 0 ]; then row "F02 shutter lag" PASS "$n photos, press to frames ms: $lags"
  else row "F02 shutter lag" FAIL "$over of $n over 300 ms: $lags"; fi
  saved=$(lines f02-f03-shutter "CameraEngine.*Saved " | wc -l)
  times=$(lines f02-f03-shutter "CameraEngine.*Saved " | awk '{print $2}' | tr '\n' ' ')
  if [ "$saved" -ge 10 ]; then row "F03 shot to shot" PASS "10 taps -> $saved saved; times $times"
  else row "F03 shot to shot" FAIL "10 taps -> $saved saved; times $times"; fi
fi

# R21 face retouch speed on a 12 MP selfie.
if step r21-retouch \
  "Pick the 'Selfie beauty' preset (front camera, retouch on), face the camera at arm's length," \
  "take 2 selfies, wait until both are saved."; then
  faces=$(lines r21-retouch "Retouch: " | tail -1 | sed 's/.*Retouch: /Retouch: /')
  fin=$(lines r21-retouch "Photo .*finished in" | sed -E 's/.*finished in ([0-9]+) ms.*/\1/' | tr '\n' ' ')
  worst=$(for v in $fin; do echo "$v"; done | sort -n | tail -1)
  if [ -z "$faces" ]; then row "R21 face retouch < 3 s" FAIL "no 'Retouch:' line (retouch did not run); finish ms: $fin"
  elif [ -n "$worst" ] && [ "$worst" -le 3000 ]; then row "R21 face retouch < 3 s" PASS "$faces; finish ms: $fin"
  else row "R21 face retouch < 3 s" FAIL "$faces; finish ms: $fin"; fi
fi

# R18 long recording and R17 heat guard, together: 10 minutes of 4K.
if step r17-r18-recording \
  "Pick the 'Video 4K30' preset, start recording, leave the phone still." \
  "This step takes 10 minutes: stop the recording yourself after 10:00 on the timer."; then
  start=$(lines r17-r18-recording "Recording started by" | tail -1 | sed 's/.*Recording started/Recording started/')
  stop=$(lines r17-r18-recording "Recording stop requested by" | tail -1 | sed 's/.*Recording stop/Recording stop/')
  saved=$(lines r17-r18-recording "Recording saved\|Recording ended without\|Recording finalized with error" | tail -1 | sed -E 's/.*(Recording (saved|ended|finalized))/\1/')
  secs=$(sed -nE 's/.*after ([0-9]+)(\.[0-9])? s.*/\1/p' <<<"$saved")
  if [ -n "$secs" ] && [ "$secs" -ge 595 ] && grep -q "Recording saved" <<<"$saved"; then row "R18 10-minute recording" PASS "$start; $stop; $saved"
  else row "R18 10-minute recording" FAIL "$start; $stop; $saved"; fi
  power=$(lines r17-r18-recording "Power level" | sed 's/.*Power level/Power level/')
  cold=$(grep -c "thermal=0" <<<"$power")
  if [ -z "$power" ]; then row "R17 heat guard" PASS "no power level change in 10 minutes"
  elif [ "$cold" -eq 0 ]; then row "R17 heat guard" PASS "$(wc -l <<<"$power") changes, none at thermal status 0: $(tail -1 <<<"$power")"
  else row "R17 heat guard" FAIL "$cold changes at thermal status 0: $(grep -m1 'thermal=0' <<<"$power")"; fi
fi

# What only eyes can judge: the photos of this session, pulled for a look.
mkdir -p "$OUT/photos"
A shell "ls -t /sdcard/Pictures/PresetCam 2>/dev/null | head -40" | tr -d '\r' | while read -r f; do
  [ -n "$f" ] && A pull "/sdcard/Pictures/PresetCam/$f" "$OUT/photos/" >/dev/null 2>&1
done
row "Looks and tools, visual" NEEDS-EYES "photos of this session in photos/; checklist in docs/PHONE_BATCH.md"

A logcat -d -v time > "$OUT/logcat-end.txt"
A shell svc power stayon false >/dev/null 2>&1 || true
echo; echo "Summary: $SUMMARY"; echo "Results in $OUT"
