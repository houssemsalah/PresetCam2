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

## Design (as built)

- **Measures.** JVM (`app/src/test/java/com/presetcam/perf`, run with `-Pbenchmarks=true`):
  `stackMerge4Frames`, `superResolution2x`, `developCpu`, `retouchPortrait`, on fixed synthetic
  frames. Device (`PerfBenchmarkTest` plus `tools/perf/run-device-benchmarks.sh`, on the emulator):
  `cold_start_to_preview_ms` (launch intent to the engine's "First frame", 5 cold starts),
  `plain_shutter_to_saved_ms` (5 shots), `smart_shutter_to_saved_ms` and `smart_merge_ms`
  (5 shots; the test fails if the planner did not merge, so the number is never a plain photo's),
  `slider_render_ms` (15 develop steps on a preview-sized image), `java_heap_peak_mb`,
  `native_growth_mb` and `errors_and_crashes`.
- **The fast build.** The device benchmarks run against the fast APK (`-PtestBuildType=fast`, so the
  test APK targets it); the script refuses a debuggable APK. In the full emulator suite, on the
  debug build, `PerfBenchmarkTest` skips itself.
- **Noise control.** JVM: 3 warm-up and 9 timed runs, garbage collected outside the timing, each
  timed run divided by a calibration workload timed right before it in the same process, so a
  faster or slower runner cancels out; the median ratio and its spread (IQR / median) are kept.
  Device: both APKs compiled ahead of time right after install (a fresh emulator otherwise compiles
  the app in the background and the first round ran up to 23 % slower), one untimed warm-up shot
  per mode, then the median of the timed ones.
- **Two rounds.** Every measure is taken twice in the same run (two Gradle runs; two instrument
  runs on one emulator). A measure fails only when both rounds are slower than the reference, so
  one noisy round never fails a build and a real slowdown still fails on its first push.
- **Why the reference runs on the same machine.** The first design compared each build with the
  median of earlier builds' results, on the theory that the calibration cancels the runner's speed.
  The first runs showed it does not: on two consecutive builds with unchanged processing code, the
  JVM ratios differed by 35 % (develop 20.09 against 13.1), 22 % (merge), 15 % (super-resolution)
  and 7 % (retouch). GitHub hands out machines with different CPUs, and memory-bound and
  compute-bound work shift by different amounts, so no single factor corrects it. Against an 8 %
  tolerance that is a false failure waiting to happen, or, on a faster machine, a hidden slowdown.
- **Reference: the base build on the same machine** (as built). A small job, `perf-base`, fetches
  the earlier results (below) and names the newest one that passed: the base. `perf-jvm` and
  `perf-device` check the base out next to this build (`git worktree`) and run both on the same
  machine in the order base, this, this, base. Round 1 of this build is compared with base round
  1, round 2 with base round 2, so a machine that slows down or warms up during the job affects
  both builds alike (the order cancels a steady drift). The device job builds the base's fast APK
  and test APK with the same flags and reinstalls between builds, compiled ahead of time each
  time. Both builds measure with this build's scripts; a measure is compared only when both builds
  took it the same way (same version). It costs about 4 minutes on the JVM job and about 12 on the
  device job, which run in parallel with the other checks.
- **Fallback when the base cannot run** (its commit cannot be checked out, does not build, or a
  round fails: each says so as a warning): the earlier results, but only those measured on the
  same kind of machine (each measure records the runner's CPU model and core count). With none,
  the measure is reported as not compared and only the absolute ceilings apply to it, rather than
  a comparison known to be wrong. A slow creep, each build a little slower than the last, is caught
  by those ceilings, which the budgets gate only lets tighten.
- **Earlier results.** `perf.json` (round 1) and `confirm.json` (round 2) are kept as the
  `perf-results` artifact of every run (90 days). `perf-base` fetches up to five earlier results
  that passed, newest first, from this branch and then the branches in
  `tools/perf/baseline-branches.txt`. A result that cannot be downloaded or read fails the job
  rather than leaving a measure without a reference.
- **Verdict per measure.** Fails when slower than the reference by more than its tolerance and an
  absolute floor, in both rounds. Tolerance = min(25 %, max(start, 4 x the median spread of the
  four rounds, or of the reference runs in the fallback)); start and floor: JVM 8 % and 5 ms, device times 15 % and 50 ms, memory 15 % and
  10 MB, error count 0. Over half the tolerance is a warning. A measure that disappears fails.
- **Absolute ceilings** from `tools/perf/budgets.json` are checked on the same numbers (item 9).
- **Accepted slowdowns.** Only an entry added in this push to `tools/perf/accepted.json` (measure,
  largest change, reason) lets a measure be slower, by at most that change. It never lifts a ceiling.
- **Jobs.** `perf-base` names the base; `perf-jvm` and `perf-device` measure in parallel; `perf`
  compares and checks the ceilings; `publish` needs `perf`. The report is in the job summary and
  the artifact.

## How it is proven

- A `[hold]` commit adding 300 ms to every merged frame must fail the JVM Smart-merge benchmark and
  the device Smart shutter-to-saved benchmark; a commit adding 1 s to app start must fail the
  start-up benchmark. Both are reverted after the failing runs are recorded.
- Two clean runs of the same commit must both pass (no false alarm), which also measures the noise.
