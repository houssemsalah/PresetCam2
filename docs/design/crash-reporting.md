# On-device crash and freeze recorder, with one export (ledger item 15)

Decided Dec 29 by Houssem: "No service account"; crashes, freezes and logs are "saved inside app
and exportdd together woth tests", and "A button to export all zips and all logs and crashed each
related to a version to know". So there is no Sentry, Crashlytics or any other service, no key,
no network: everything stays in the app's own storage until he taps one button. (The earlier
comparison of services is dropped; git history keeps it.)

## Problem

`DiagnosticsLog` (hub) already keeps a Java crash handler (`crashes.txt`), an error file and a
rotating event timeline. What is missing:

1. **Native crashes** (LiteRT, QNN/Hexagon, MediaPipe, libjpeg-turbo, the camera HAL's client
   libraries) kill the process before any Java code runs, so nothing is written.
2. **ANRs** (Android's "app isn't responding") are not recorded at all, and neither are shorter
   **freezes** (the camera preview stuck for 2 s while a merge runs on the main thread), which are
   what he actually feels on the phone.
3. **Kills by the system** (low memory while a 200 MB RAW stack merges, excessive CPU, a failed
   start) leave no trace; the app simply restarts on the camera.
4. Nothing is **filed by version**: one `crashes.txt` mixes every build since the log was cleared,
   so a crash cannot be tied to the build that had it.
5. The **self-test zips** carry `diagnostics.txt`, a text report trimmed to its newest lines, not
   the crashes, freezes and exit reasons of the version under test.
6. There is no way to hand over **everything at once**: each self-test zip is exported on its own,
   and `export()` deletes the previous zip from the share folder.

## Goals and the bar

- Every Java crash, native crash, ANR, freeze of 2 s or more, and abnormal system kill is
  recorded on the phone, **filed under the version and build code that had it**, with: time,
  thread, stack (Java) or tombstone / ANR trace (system), device and Android build, memory and
  thermal state just before, the screen on show and the last 64 app actions.
- **No photos, picture contents, locations or file names** in any record. The recorder's text is
  scrubbed before it is written (7); the self-test zips exported alongside are his own test
  output and are copied as they are.
- Recording costs nothing he can measure: no work on the main thread, no disk write per action,
  at most one 1 KB write every 15 s; the watchdog adds under 0.1 % CPU. Checked by the existing
  benchmarks (cold start, shutter-to-saved) and their budgets: none may move.
- Bounded storage: 20 MB for all records, oldest version dropped first, then oldest record; one
  record at most 512 KB (a tombstone is trimmed from the middle, keeping the crashing thread).
- Survives app updates (records are in app storage, which an update keeps) and the process
  dying at any instant (nothing is held only in memory).
- One **Export diagnostics** button builds one zip with a folder per version and an index, then
  opens the share sheet.
- Each self-test zip also carries that version's crashes, freezes, exits and log.

## Design

New package `com.presetcam.diagnostics.recorder` (owned by the build-checks branch; no change to
any feature code). Five one-line hooks in hub files, listed at the end.

### 1. Sessions: tying every process to its version

At each process start the recorder writes one line to `recorder/sessions.jsonl`: session id
(random 64-bit), pid, wall-clock and uptime start, `versionName`, `versionCode`, build type,
fingerprint. On Android 11+ it also calls
`ActivityManager.setProcessStateSummary("v=<code>;n=<name>;s=<session>")` (at most 128 bytes),
which the system hands back inside that process's `ApplicationExitInfo`. So a native crash or an
ANR, which is only read on the **next** start (possibly after an update to a newer build), is
filed under the version of the process that died, not the one reading it. Without a summary
(Android 10, or an exit the system recorded before the summary was set) it matches by pid and
start time in `sessions.jsonl`; failing that it is filed under "unknown version" in the index,
never under the current one.

### 2. Java crashes

The recorder installs its `UncaughtExceptionHandler` after `DiagnosticsLog.install()`, so the
chain is recorder, then `DiagnosticsLog` (unchanged `crashes.txt`), then the system. It writes
synchronously (the process is dying): the throwable with causes and suppressed, the thread, every
other thread's stack (bounded to 200 threads, 64 frames each), the heartbeat state (5), the
screen and the breadcrumbs. A second crash while writing (re-entry) skips straight to the next
handler. The exit reason the system later reports for that pid (REASON_CRASH) is merged into the
same record, not filed twice.

### 3. Native crashes, ANRs and system kills: `ApplicationExitInfo`

On each start, off the main thread, after the first preview frame (so cold start is untouched):
`getHistoricalProcessExitReasons(packageName, 0, 0)`, keeping exits not seen before (a
`seen.txt` of pid + timestamp, last 200). For each:

| Reason | Filed as | Extra |
|---|---|---|
| CRASH_NATIVE | `native/` | Android 12+: the tombstone from `getTraceInputStream()` (protobuf, decoded to text: signal, fault address, abort message, backtrace of the crashing thread with library, offset and BuildId, then the other threads), trimmed to 512 KB |
| ANR | `anr/` | Android 11+: the ANR trace (every thread's stack at that moment), trimmed |
| CRASH | merged into the Java crash with the same pid; if none (the handler could not write), `crashes/` with the system's description | |
| LOW_MEMORY, EXCESSIVE_RESOURCE_USAGE, INITIALIZATION_FAILURE, SIGNALED (not by us), DEPENDENCY_DIED | `exits/` record | importance at death (foreground or not), PSS and RSS at death, description |
| USER_REQUESTED, USER_STOPPED, EXIT_SELF, PERMISSION_CHANGE, PACKAGE_UPDATED, OTHER | one line in `exits.csv` only | context, not a fault |

Each record also gets the last heartbeat (5) and breadcrumbs (4) of **that** session, read from
the session's mapped ring file (kept until its exit is filed).

Android 10 (minSdk 29) has no `ApplicationExitInfo`: there, only Java crashes and freezes are
recorded, and the index says so. His phone and the testers' are Android 14+.

### 4. Breadcrumbs, crash-safe without a write per action

The last 64 actions (every `DiagnosticsLog` INFO, WARN and ERROR line, plus screen changes) go
to a 64 KB ring in a **memory-mapped file** (`MappedByteBuffer`, one per session). Writing is a
copy into the page cache; the kernel keeps dirty pages of a shared file mapping when the process
dies, by SIGSEGV or the low-memory killer included, so the ring is readable on the next start
with no `fsync` and no I/O on the calling thread. Each slot: uptime, level, tag, scrubbed text
(at most 240 bytes), a sequence number and a checksum, so a slot torn by the crash is skipped,
not misread.

### 5. Heartbeat state

Every 15 s (and on a screen change), the watchdog thread overwrites a 1 KB slot in the same
mapped file: Java heap used and max, native heap allocated, `ActivityManager.MemoryInfo`
(available, low-memory flag, threshold), `PowerManager.currentThermalStatus`, battery level and
charging, foreground or not, the screen, and the camera mode and lens if the engine published
them through `DiagnosticsLog.setState`. A system-reported record takes the last heartbeat; a Java
crash also reads the live values.

### 6. Freezes: main-thread watchdog

A dedicated thread posts a tick to the main `Handler` every 500 ms and measures how late it runs,
on `SystemClock.uptimeMillis` (deep sleep does not count, so a locked phone is not a freeze).
When the main thread has not answered for 2 s, it samples the main thread's stack every 500 ms
(up to 20 samples); when the main thread answers, it files a freeze with its length, the samples
merged into a tree with counts (the frame that held it shows as the hottest), the screen,
heartbeat and breadcrumbs. Stalls under 2 s are counted per version (0.5-1 s and 1-2 s) but not
filed one by one. If the process dies while frozen, the freeze is already on disk as "ongoing"
(written at 2 s, updated at 5 s and 10 s), and the system's ANR record, if any, is merged into
it. It does nothing while a debugger is attached.

### 7. Privacy scrubber

Applied to every text the recorder writes and to the timeline it exports: `content://` and
`file://` URIs become `<uri>`; absolute paths under `/storage`, `/sdcard`, `/data`, `/mnt` become
`<path>`; any file name with a picture, video or RAW extension becomes `<file>`; decimal
coordinate pairs (two numbers of 4 or more decimals, in latitude and longitude range) become
`<location>`; e-mail addresses become `<email>`. Stack frames and library names are kept. Unit
tests cover each pattern, and the emulator check plants a crash whose message holds a URI, a
path, a DNG name and a coordinate and checks the record holds none of them.

### 8. Files and limits

```
files/diagnostics/recorder/
  sessions.jsonl                 one line per process start
  seen.txt                       exits already filed
  ring-<session>.bin             64 KB mapped: heartbeat + breadcrumbs (last 8 sessions kept)
  v/<versionCode>-<versionName>/
     crashes/  native/  anr/  freezes/  exits/   one .txt per record
     exits.csv                   every exit reason of this version
     counts.json                 per kind, plus the stall counts
```

The budget is enforced at each write: 20 MB in total, oldest version folder first, then the
oldest record of the largest kind. The existing "Clear diagnostics log" row clears these too.

### 9. Export diagnostics (one button)

Settings > Diagnostics, the first row after the two self-tests, a Style A `ActionRow`: **Export
diagnostics**, "Every self-test run, crash, freeze and log in one zip, filed by version".
Tapping it builds one zip in `cache/share/`, off the main thread with a progress note, and opens
the share sheet (`ACTION_SEND`, `application/zip`, through the existing `.probe` FileProvider):

```
Lumora-diagnostics_<date>_<time>.zip
  index.md      newest version first: first and last seen, sessions, crashes, native crashes,
                ANRs, freezes (and the stall counts), system kills, self-test runs and their
                pass and fail counts; which Android limits apply on this phone
  index.json    the same, for a script
  device.txt    phone, Android build, SoC, memory, free storage
  1.23.28 (70)/
     crashes/ native/ anr/ freezes/ exits/ exits.csv counts.json
     log.txt                     the timeline lines of this version (split at each
                                 "=== App start: Lumora <version>" line), scrubbed
     selftests/<runId>.zip       each self-test run of this version, zipped as its own
                                 export would be, pictures STORED (not compressed again)
  1.23.27 (69)/ ...
  unknown version/ ...           only if an exit could not be tied to a version
```

Self-test runs are filed by their `RunInfo.appVersion`. Before building, the size is estimated
from the folders; over 1 GB it asks once whether to leave out the full-size pictures (the reports
and crops stay). A run whose folder was deleted is listed in the index as missing.

### 10. Self-test zips carry their version's records

`FullTestStore.export()` and `exportResults()` add a `diagnostics/` folder: this version's
crashes, native crashes, ANRs, freezes, exits, counts and scrubbed log, through
`CrashRecorder.writeVersion(zip, versionCode)`. `diagnostics.txt` stays as it is.

## Tests (each fails on today's code)

JVM unit tests (pure Kotlin; Android classes behind small interfaces):

- `ScrubberTest`: every pattern above in, none out; stack frames untouched.
- `ExitFilingTest`: fake exit infos: summary present, missing (pid and time fallback), after an
  update (filed under the older version), duplicate (filed once), CRASH merged with the Java
  record, unknown kept apart.
- `RingTest`: write 1,000 entries, read back the last 64 in order; a torn slot (bad checksum)
  is skipped; wrap-around.
- `BudgetTest`: 25 MB of records leaves 20 MB, oldest version first.
- `ExportLayoutTest`: two versions, three runs, a crash and a freeze: the zip has exactly the
  folders, and an index whose counts match.
- `WatchdogTest`: with a fake clock, a main thread blocked 2.6 s gives one freeze of 2.5-3 s
  with the blocking frame hottest; a 1.2 s stall is only counted; time asleep is not a freeze.

On the emulator (CI, debug build only), through a debug-only activity `DebugFaults` in
`src/debug/` that is not in the release or fast builds, driven from the host by
`tools/ci/recorder-check.sh`, because a crash also kills an instrumentation run:

1. Install build A (`-PrecorderCheck=a`: versionName `<v>-ra`, versionCode `n`). Start it and
   trigger a **Java crash** on the main thread with a URI, a path, a DNG name and a coordinate
   in its message.
2. Install build B over it (`-PrecorderCheck=b`: `<v>-rb`, `n+1`), data kept. Trigger a
   **native crash** (`Os.kill(pid, SIGSEGV)` from a background thread), restart, trigger a
   **freeze** (main thread blocked 4 s), then an **ANR** (main thread blocked 30 s with key
   events sent, and the system dialog's Close tapped).
3. Restart, trigger the export through `DebugFaults`, pull the zip with `run-as`, and check it
   with `tools/ci/check_recorder_zip.py`: the Java crash is under A only; the native crash, the
   freeze (2.5-5 s, hottest frame the blocking call) and the ANR are under B only; the index
   counts match; no URI, path, file name or coordinate in any record; every record has device,
   memory, screen and at least 5 breadcrumbs; the native record has the signal and a backtrace;
   every self-test entry is a valid zip.

A UI test taps **Export diagnostics** in Settings and checks that the share sheet opens with one
zip whose index lists the running version. The benchmarks and budgets run as on every push.

## Hooks in hub-owned files (one line each, nothing else)

| File | Hook |
|---|---|
| `PresetCamApp.kt` (AppContainer) | `val recorder = CrashRecorder(context, diagnostics)`; `container.recorder.install()` after `diagnostics.install()` |
| `DiagnosticsLog.kt` | in `log()`: `breadcrumbs?.invoke(level, tag, message)`; in `clear()`: `onClear?.invoke()` |
| `MainActivity.kt` | when `screen` changes: `recorder.screen(screen.name)` |
| `SettingsScreen.kt` | the Export diagnostics row |
| `FullTestStore.kt` | `recorder.writeVersion(out, BuildConfig.VERSION_CODE)` in both exports |

The recorder is built on its own branch from the hub's newest commit
(`claude/lumora-crash-recorder`), so the hooks apply to the hub's current files, and the hub
merges it after the supervisor's PASS.

## What it does not do

- Nothing leaves the phone except by his tap on Export (or a self-test export).
- No symbol upload: native backtraces show library, offset and BuildId; CI keeps the unstripped
  `.so` files of each release as an artifact so an offset can be resolved later.
- Android 10: no native crashes or ANRs (the system does not report them to apps there).
