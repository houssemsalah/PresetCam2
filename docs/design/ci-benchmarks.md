# Speed benchmarks in every build (ledger item 14)

## Problem

Nothing measures speed on a push. Slowdowns are found only on Houssem's phone, days later: in his
full self-tests, multi-frame saves had a median of 5.3 s in 1.23.21 and 6.8 s in 1.23.24 (more cases
ran in 1.23.24, so the two are not like for like, and no build could tell which change cost time). The standard asks for shutter, save
and start-up benchmarks on every build that flag any build slower than the last.

## Options

1. Time the whole emulator UI suite. Rejected: 55 minutes, dispatch-only, and the hub's notes show
   its timings vary run to run by more than the slowdowns we must catch.
2. Jetpack Macrobenchmark module. Strong for start-up and frame timing, but it needs a profileable
   benchmark build type and Perfetto tracing on the emulator, and it cannot reach the camera view
   model to choose a mode or read the engine's own stage timings. Kept as a later addition for
   frame timing only.
3. **Two layers, each compared with a rolling baseline** (chosen):
   - **JVM processing benchmarks** (low noise, seconds to run): the code that dominates save time,
     run on the desktop JVM: 4-frame Smart merge (`StackMerger`), a full develop pass (`DevelopCpu`),
     the portrait retouch (`RetouchEngine`), each on fixed synthetic frames.
   - **Device benchmarks** on an emulator, on the **fast** APK (debugging off, the build Houssem
     installs; a debuggable build runs this code up to 10x slower and would hide real changes):
     cold start to live preview, plain photo shutter to saved, Smart photo shutter to saved,
     the engine's stage times (frames, merge, save), slider preview render, Java heap and native
     memory over the run, and no crash or caught error.

## Design

- **Noise control.** Every measure is repeated (JVM: 3 warm-up, 9 timed; device: 1 discarded,
  7 timed) and reported as median with its spread (median absolute deviation). JVM times are also
  divided by a calibration workload timed in the same process, interleaved with the benchmarks, so
  a faster or slower runner CPU cancels out. Device runs pin the emulator settings the UI tests use
  (pixel_6, 8 GB, SwiftShader, animations off) and the virtual scene camera.
- **Baseline.** Each run uploads `perf.json` as an artifact. The next run fetches the `perf.json`
  of up to five earlier successful runs, newest first: the same branch first, then the build hub
  branch. The reference for each measure is the median of those medians, so one lucky or unlucky
  run never becomes the bar.
- **Verdict per measure.** Slower than the reference by more than its tolerance and by more than an
  absolute floor (so 3 ms to 4 ms is not "33 % slower"): the measure is run again; if the second run
  agrees, the build fails and the log names the measure, both values, the reference runs and the
  stage that grew. A slowdown under the tolerance but over half of it is a warning annotation.
  Tolerances start at 8 % (JVM, normalised) and 15 % (emulator) and are set from the spread seen in
  the first ten runs: tolerance = max(start value, 4 x relative spread).
- **Absolute ceilings.** The CI ceilings in `tools/perf/budgets.json` (item 9) are checked on the
  same numbers, so a slow drift of small steps still stops at the ceiling.
- **Accepted slowdowns.** A slower build that is wanted (a better merge that costs time) passes only
  with an entry in `tools/perf/accepted.json`: measure, new value, reason, commit. The reviewer sees
  that file in the gate. It never lifts a budget ceiling.
- **Where it runs.** A `perf` job in `android.yml` on every push, in parallel with the others; the
  `publish` job needs it, so a slow build is never published. Device benchmarks run as an
  instrumented test class, `PerfBenchmarkTest`, against the fast APK (same package and key as the
  debug app, so the debug test APK can drive it), plus `am start -W` and logcat timestamps for the
  cold start (process start to the app's existing "First frame" event).
- Results are printed in the job log as a table and kept as `perf.json` and `perf.md`.

## How it is proven

- A `[hold]` commit adding 300 ms to every merged frame must fail the JVM Smart-merge benchmark and
  the device Smart shutter-to-saved benchmark; a commit adding 1 s to app start must fail the
  start-up benchmark. Both are reverted after the failing runs are recorded.
- Two clean runs of the same commit must both pass (no false alarm), which also measures the noise.
