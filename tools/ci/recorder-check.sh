#!/usr/bin/env bash
# The crash recorder's check on an emulator (docs/design/crash-reporting.md, "Tests").
#
#   tools/ci/recorder-check.sh APP_A.apk APP_B.apk TEST.apk OUT_DIR
#
# APP_A and APP_B are the same debug app built with -PrecorderCheck=a and =b (two versions, one
# package). Version A gets a forced Java crash, a native crash (SIGSEGV) and a 4 s freeze; then B is
# installed over it and gets a Java crash. B's Export diagnostics zip must file each one under the
# version that had it, with nothing private in it (tools/ci/check_recorder_zip.py). Then the UI
# test taps Settings > Export diagnostics and checks the size dialog and the share sheet. Then the
# recorder's own CPU over 10 minutes of open preview must stay under 0.1 %. Last, two planted start
# crashes in a row must give the "Lumora stopped" screen, whose export holds both and whose Try
# again opens the camera.
set -euo pipefail
A=$1; B=$2; TEST=$3; OUT=$4
mkdir -p "$OUT"
PKG=com.presetcam.debug
FAULTS=$PKG/com.presetcam.diagnostics.recorder.DebugFaultsActivity

log() { echo "[recorder-check] $*"; }
# On any failure, what the app and the system said, in the job's own log (the artifact may be out of reach).
dump() {
  code=$?
  [ "$code" -eq 0 ] && return
  echo "::group::[recorder-check] what the phone said (exit $code)"
  echo "adb: $(adb get-state 2>&1); devices: $(adb devices 2>&1 | tr '\n' ' ')"
  # The dump never stops on a failed command: with set -e, a pidof that finds nothing would end it.
  set +e
  p=$(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')
  echo "pid: ${p:-(not running)}"
  adb exec-out "run-as $PKG sh -c 'ls -la files files/diagnostics/recorder; echo --- step; cat files/recorder-check.step; echo --- stacks; cat files/recorder-check.stacks' 2>&1" || true
  if [ -n "$p" ]; then
    echo "--- threads (name, state)"
    adb exec-out "run-as $PKG sh -c 'for t in /proc/$p/task/*; do echo \$(cat \$t/comm) \$(cut -d\" \" -f3 \$t/stat); done; grep -i \"^State\" /proc/$p/status'" 2>&1 | head -120 || true
    echo "--- the system's view of the process"
    adb shell dumpsys activity processes "$PKG" 2>/dev/null | grep -E "ProcessRecord|procState|curProcState|setAdj|isFrozen|lastStateTime" | head -20 || true
    adb shell "cat /sys/fs/cgroup/uid_*/pid_$p/cgroup.freeze /sys/fs/cgroup/apps/uid_*/pid_$p/cgroup.freeze" 2>/dev/null || true
  fi
  echo "--- screen and focus"
  adb shell dumpsys power 2>/dev/null | grep -E "mWakefulness=|mStayOn=|Display Power: state" || true
  adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp" | head -3 || true
  adb logcat -d -v brief 2>/dev/null | grep -iE "presetcam|AndroidRuntime|Recorder|FATAL|DEBUG +:|ActivityTaskManager|am_crash|ANR" | tail -250 || true
  echo "::endgroup::"
}
trap dump EXIT
# The emulator only: no "keeps stopping" dialogs between the forced crashes.
adb shell settings put global hide_error_dialogs 1 || true
# The screen stays on and unlocked for the whole check. A phone whose screen turns off stops the
# app in front, and Android then freezes its process, which stopped the export here before.
adb shell svc power stayon true || true
adb shell settings put system screen_off_timeout 1800000 || true
adb shell input keyevent KEYCODE_WAKEUP || true
adb shell wm dismiss-keyguard || true
# Debug builds open on the camera, not the first-run tour (the UI tests below need the camera).
adb shell settings put global presetcam_skip_first_run 1 || true
adb logcat -c || true

# adb can lose the emulator for a moment after a native crash's tombstone; that is not "the app is
# not running", so wait for the device (logged) before asking.
device_back() {
  [ "$(adb get-state 2>/dev/null)" = device ] && return 0
  log "adb lost the emulator; waiting for it"
  timeout 90 adb wait-for-device >/dev/null 2>&1 || true
  adb shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 1; done' >/dev/null 2>&1 || true
  [ "$(adb get-state 2>/dev/null)" = device ]
}
running() { device_back || { log "the emulator did not come back"; exit 1; }; [ -n "$(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')" ]; }
start_app() {
  # A new task: after a native crash Android may keep the fault screen on top of the old task and
  # bring it back instead of the main screen (hub run 52505500615).
  adb shell am start -W --activity-clear-task -n "$PKG/com.presetcam.MainActivity" >/dev/null
  # The recorder files the earlier processes' exits after the first preview frame or 5 s.
  sleep 10
  running || { log "the app is not running after its start"; exit 1; }
}
pid_now() { adb shell pidof "$PKG" 2>/dev/null | tr -d '\r' || true; }
fault() {
  FAULT_PID=$(pid_now)
  FAULT_N=$((${FAULT_N:-0} + 1))
  log "fault: $1 (process ${FAULT_PID:-none})"
  # The token makes each fault one-shot (DebugFaultsActivity), should Android bring the screen back.
  adb shell am start -n "$FAULTS" --es fault "$1" --es token "check-$$-$FAULT_N" >/dev/null
}
wait_gone() {
  for _ in $(seq 1 30); do running || return 0; sleep 1; done
  log "the app did not die after the $1"; exit 1
}

adb uninstall "$PKG" >/dev/null 2>&1 || true
log "install version A"
adb install -r -g "$A" >/dev/null
start_app; fault java; wait_gone "Java crash"
start_app; fault native; NATIVE_PID=$FAULT_PID; wait_gone "native crash"
start_app; fault freeze; FREEZE_PID=$FAULT_PID; sleep 8
running || { log "the app died during the freeze"; exit 1; }

log "install version B over A"
adb install -r -g "$B" >/dev/null
start_app; fault java; wait_gone "Java crash"
start_app
adb shell run-as "$PKG" rm -f files/recorder-check.done files/recorder-check.zip files/recorder-check.step
fault export
for _ in $(seq 1 120); do
  # exec-out joins the phone's error output to the file's text, so the phone's shell drops its
  # errors itself: before the file exists, this gives nothing instead of "No such file".
  done_text=$(adb exec-out "run-as $PKG sh -c 'cat files/recorder-check.done 2>/dev/null'" || true)
  [ -n "$done_text" ] && break
  sleep 1
done
[ "${done_text:-}" = ok ] || { log "export did not finish: ${done_text:-no answer in 120 s}"; exit 1; }
adb exec-out run-as "$PKG" cat files/recorder-check.zip > "$OUT/recorder-check.zip"
log "export: $(stat -c %s "$OUT/recorder-check.zip") bytes"
unzip -l "$OUT/recorder-check.zip" > "$OUT/recorder-check-files.txt" || true

status=0
python3 -I tools/ci/check_recorder_zip.py "$OUT/recorder-check.zip" \
  --a "0.0.1-recorder-check-a (9001)" --b "0.0.2-recorder-check-b (9002)" \
  --native-pid "$NATIVE_PID" --freeze-pid "$FREEZE_PID" || status=1

log "UI test: Settings > Export diagnostics"
adb install -r -g "$TEST" >/dev/null
adb shell am instrument -w -e class com.presetcam.uitest.ExportDiagnosticsButtonTest \
  "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee "$OUT/ui-test.txt"
grep -q "^OK (1 test)" "$OUT/ui-test.txt" || status=1

log "CPU: 10 minutes of open preview"
adb shell settings put global presetcam_skip_first_run 1 || true
start_app
sleep 30
pid=$(adb shell pidof "$PKG" | tr -d '\r')
# One string for the phone's shell, so its own quoting reaches run-as whole.
# A thread that ends between the list and its read is left out (its error stays on the phone).
thread_stats() { adb exec-out "run-as $PKG sh -c 'cat /proc/$pid/stat; for t in /proc/$pid/task/*; do cat \$t/stat 2>/dev/null; done'"; }
thread_stats > "$OUT/cpu-before.txt"
sleep 600
thread_stats > "$OUT/cpu-after.txt"
running || { log "the app died during the idle preview"; status=1; }
python3 -I tools/ci/recorder_cpu.py "$OUT/cpu-before.txt" "$OUT/cpu-after.txt" 600 | tee "$OUT/cpu.txt" || status=1

log "crash loop: two planted start crashes, then the stopped screen"
fault plant-start-crash
sleep 2
adb shell am force-stop "$PKG"
# Each start waits for its own crash: -W returns once the start crashed, and the planted count
# must have gone down by one before the next start, so two starts are two crashes.
planted_left() { adb exec-out "run-as $PKG sh -c 'cat files/recorder-start-crash 2>/dev/null'" | tr -d '\r\n '; }
for n in 1 2; do
  adb shell am start -W -n "$PKG/com.presetcam.MainActivity" >/dev/null || true
  wait_gone "planted start crash $n"
  left=$(planted_left)
  [ "$left" = "$((2 - n))" ] || { log "planted start crash $n: $left left, expected $((2 - n))"; exit 1; }
done
adb shell am instrument -w -e recorderCheck 1 -e class com.presetcam.uitest.CrashLoopScreenTest \
  "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee "$OUT/crash-loop-test.txt"
grep -q "^OK (1 test)" "$OUT/crash-loop-test.txt" || status=1

log "start check: its time on the main thread, from version B's counts"
adb exec-out "run-as $PKG sh -c 'cat files/diagnostics/recorder/v/9002-0.0.2-recorder-check-b/counts.txt 2>/dev/null'" \
  | tr -d '\r' | grep '^start_check' | tee "$OUT/start-check.txt" || true
python3 -I tools/ci/start_check_time.py "$OUT/start-check.txt" || status=1

adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true
exit $status
