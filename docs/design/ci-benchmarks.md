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
  `cold_start_to_preview_ms` (launch intent to the engine's "First frame", 9 cold starts),
  `plain_shutter_to_saved_ms` (5 shots), `smart_shutter_to_saved_ms` and `smart_merge_ms`
  (9 shots; the test fails if the planner did not merge, so the number is never a plain photo's),
  `slider_render_ms` (15 develop steps on a preview-sized image, with the camera stopped as in the
  editor), `java_heap_peak_mb`, `native_growth_mb`, `native_peak_over_start_mb` (the highest native
  heap after the camera opened, over its level then: the memory a capture takes and gives back,
  which first-to-last growth misses and which is what ends in an out-of-memory kill on a phone)
  and `errors_and_crashes`.
  **Native heap at rest** (supervisor, L13, Dec 29): the two native measures read their start and
  end marks after two garbage collections with finalizers between them (a bitmap's pixels are
  freed by its cleaner only then), as the median of 3 reads 100 ms apart. Read straight, the mark
  caught whatever garbage still held native memory: on run 52511344545 the base build's own rounds
  of `native_peak_over_start_mb` were 16.3, 17.9 and 24.0 MB, 39 % apart, so the measure could only
  warn. No malloc trim: it gives free pages back to the system, which changes resident memory but
  not the bytes in use that `Debug.getNativeHeapAllocatedSize` reports. The peak itself stays the
  highest 100 ms sample, garbage included, because that is what an out-of-memory kill sees. The two
  measures carry version d4 (the rest d3), so only they start again from the first build with it.
- **What the emulator's numbers are for.** The emulator draws with SwiftShader, on the processor:
  its slider and merge times are several times the phone's and its GPU paths are not the phone's
  GPU. So they are used only to see a build get slower than another on the same machine, never as
  a measure of the phone's speed; the phone's own numbers are the self-test's, against the phone
  budgets (`docs/design/ci-budgets.md`).
- **The fast build.** The device benchmarks run against the fast APK (`-PtestBuildType=fast`, so the
  test APK targets it); the script refuses a debuggable APK. In the full emulator suite, on the
  debug build, `PerfBenchmarkTest` skips itself.
- **Noise control.** JVM: 3 warm-up and 9 timed runs, garbage collected outside the timing, each
  timed run divided by a calibration workload timed right before it in the same process, so a
  faster or slower runner cancels out; the median ratio and its spread (IQR / median) are kept.
  The benchmark JVM has a fixed 3 GB heap with a 2 GB young generation (parallel collector, no
  adaptive sizing, pages touched at start): the collection before each timed run empties the young
  generation, and no timed run allocates enough to fill it, so no collection lands inside the
  timing. Under Gradle's default 512 MB test heap the retouch benchmark (hundreds of MB per run)
  was collected a different number of times in each run: its tolerance sat at the 25 % cap on the
  first same-machine run. Each run's collection time inside the timing is written (`gc_ms`) and
  printed, so a noisy measure shows whether that is the cause. With it, the first run (Dec 29,
  52413214599) had every workload steady to 0.5 to 3 % (it was up to 16 %), but showed the
  calibration itself moving 23 % between two Gradle runs on one machine (develop 1435 ms in both
  rounds, ratio 13.0 in one and 10.6 in the other). So on one machine, where base and this build run
  side by side and the order cancels drift, a JVM measure is judged on its milliseconds; the ratio is
  kept for the fallback, which compares with results from other machines.
  Device: both APKs compiled ahead of time right after install (a fresh emulator otherwise compiles
  the app in the background and the first round ran up to 23 % slower), one untimed warm-up shot
  per mode, a garbage collection before each shot (Smart merges took either about 2.0 or about
  2.6 s on one build, as a collection landed in them or not: spread 6.5 to 24.7 %), and the slider
  renders with the camera stopped (the emulator's camera draws its 3D scene on the same processor;
  with it running the renders varied 15 to 23 %); then the median of the timed ones.
- **Two rounds, and a third when they disagree.** Every measure is taken twice in the same run (two
  Gradle runs; two instrument runs on one emulator). A measure fails when both rounds are slower
  than the reference. When exactly one is, the job runs a third pair (base, then this build:
  `tools/perf/needs-third.sh` lists the measures in doubt) and two of three decide, so a single
  noisy round neither fails a build nor lets a real slowdown through as "not confirmed".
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
  absolute floor, in both rounds (or two of three). Tolerance = max(start, noise), and it may grow
  only to twice the start. On one machine the noise is that of the compared **medians**, not of
  single samples: 4 standard errors of the difference of the two medians (0.929 x IQR / sqrt(n)
  for each), and at least twice the gap between the base's own two rounds, which is what "no
  change" looked like in that same job. In the fallback, where results come from other jobs, it
  stays 4 x the median spread of single samples. (Dec 29: the first rule used 4 x the spread of
  single cold starts and called an unchanged build too noisy, with a spread of 7.5 % over 5 starts
  and rounds +1.6 % and -3.8 %; the medians' noise there was 18 %, inside the 30 % cap, and a
  start one second slower, +28 %, is still caught. Cold starts went from 5 to 9 per round, which
  brings that noise to about 15 %.) A measure whose noise is over twice its start fails as **too
  noisy** (supervisor, L6), since
  a benchmark that cannot see a slowdown of its own tolerance hides it; the fix is in the benchmark,
  not a wider tolerance. **One-sided** (supervisor, L12, Dec 29): too noisy fails only when the
  measure may be slower than its start tolerance. Hub run 52479815859 failed two measures as too
  noisy that were faster in both rounds: the slider render (-77.6 %, -3.2 %; the base's first
  round took 1596 ms, its second 372 ms) and super resolution (-0.9 %, -10.0 %; a busy machine
  gives runs a 160 and a 180-200 ms mode, and the base's medians fell in different modes). Noise
  says how far a change can be from the truth in either direction; only the slower direction can
  hide a regression. So for a noisy measure, each same-machine pair gets an upper bound on how much
  slower this round is than the base round next to it: the Moses bound of the Hodges-Lehmann shift
  (the order statistic of all differences this - base that the exact Mann-Whitney law puts at
  2.5 % one-sided risk; no normal law, so a two-mode machine widens it only as far as it makes the
  shift uncertain). The measure is cleared only when no pair's bound, over that base round's
  median, passes the **start** tolerance (no widening) and the absolute floor; otherwise it still
  fails as too noisy. The largest bound decides, so a base round that ran slow (making this build
  look fast) never clears a slow round of this build. With fewer than 3 runs a side, or too few
  for a bound at 2.5 % (3 against 3), it is not cleared. In run 52479815859 the worst bounds were
  +6.2 % (super resolution, under 8 %) and +1.5 % (slider, under 15 %); 10 % slower super
  resolution runs, or 20 % slower slider runs, still fail. In the fallback (results of other
  jobs, medians only) the bound is the larger of the two rounds' changes plus 4 x the median
  spread. A noisy measure that two pairs do not clear asks for a **third pair** (as two pairs that
  disagree do), and with three the middle bound decides, so two of the three must clear: one base
  round that ran fast makes this build look slow just as one that ran slow hides a slowdown. Run
  52555312182 failed plain shutter-to-saved this way: base rounds 4219 and 3381 ms (22 % apart),
  this build 3940 and 3953 ms, bound +23.4 % from the fast base round alone. Two pairs never clear
  a slow round on their own, and two slow pairs of three still fail.
  A base whose own rounds are further apart than the start tolerance is flagged with a
  warning ("Benchmark base unsteady") and in the report's note, so an unsteady base is in the
  open even when the verdict passes. Start and floor: JVM 8 % and 5 ms, device times 15 % and 50 ms, memory
  15 % and 10 MB, error count 0 (never noisy). Over half the tolerance is a warning. A measure that
  disappears fails. The report shows each measure's spread.
- **Against the last release when publishing** (supervisor, L5/L9). Each step is judged against
  the build before it, so ten builds each 5 % slower would pass one by one. A push that publishes
  (no `[hold]`) therefore takes as its base the last release (the highest `apk-*` tag, once a
  release has the benchmarks), run on the same machine in the same order, and judges it with the
  cumulative limit: the start tolerance fixed, never widened by spread (JVM 8 %, device 15 %), and
  only the slowdowns accepted since that release (entries of `accepted.json` that the release did
  not have). A push that publishes also fails when the base did not run: nothing is published
  without a same-machine comparison. `[hold]` pushes keep the newest passed build as their base.
  The same judging can be started by hand without publishing: Run workflow with `release_base`
  set to a tag or full commit SHA that has the benchmarks. It takes that reference as the base,
  with the fixed cumulative limit and a required base, and skips the other-phones jobs. It is how
  the proof against a release is run, and a check before a release. (No `apk-*` tag has the
  benchmarks yet: the first release after this branch merges is the first real reference.)
- **Absolute ceilings** from `tools/perf/budgets.json` are checked on the same numbers (item 9).
- **Accepted slowdowns.** Only an entry added in this push to `tools/perf/accepted.json` (measure,
  largest change, reason) lets a measure be slower, by at most that change. It never lifts a ceiling.
- **Jobs.** `perf-base` names the base (and whether it is the last release); `perf-jvm` and
  `perf-device` measure in parallel; `perf` compares and checks the ceilings; `publish` needs
  `perf`. The report is in the job summary and the artifact.

## How it is proven

- A `[hold]` commit adding 300 ms to every merged frame must fail the JVM Smart-merge benchmark and
  the device Smart shutter-to-saved benchmark; a commit adding 1 s to app start must fail the
  start-up benchmark. Both are reverted after the failing runs are recorded.
- Done, judged as a release by hand: branch `claude/lumora-proof-slow` (5ce7d76, never merged),
  Run workflow with `release_base` 38d7219, run 52426125479. The `perf` job failed on
  `device.cold_start_to_preview_ms` +35.3 % (3 of 3 pairs over a 15 % limit),
  `device.smart_merge_ms` +26.7 % (3 of 3) and `jvm.stack_merge_4_frames` +231.6 % (both pairs,
  confirmed). The plain shutter-to-saved time stayed at -0.7 %, as it should: the planted cost is in
  the merge only. Detekt failed the same commit on both planted `Thread.sleep` calls. Nothing was
  published.
- Two clean runs of the same commit must both pass (no false alarm), which also measures the noise.
  Done: 38d7219 (run 52420107078) and 8f1be1d (run 52426017009, the design note only) both passed.
