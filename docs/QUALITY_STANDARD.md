# Lumora quality standard

Every build starts by reading this file. A build that breaks a rule here is not released.
It collects what Houssem asked for (Dec 18 to Dec 25, 2026). The full list of his asks, each with its
status and proof, is kept in `requests-ledger.md` in the project folder; this file is the rulebook.

## 1. The bar

- **Goal:** professional images and results that compete with the Samsung S25 Ultra camera, the
  iPhone 17 Pro and Lightroom Mobile. His five goals, in this order: image and result quality,
  performance, usability, utility, user experience.
- **Natural, never fake.** Every tool, preset and filter looks natural at its default and clearly
  visible at its maximum. Face identity never changes. Super-resolution and AI only where they add
  real detail; never paint fake texture or enlarge a crop that has nothing to recover.
- **Configs apply fully.** Every setting, slider and preset applies live in the preview and in the
  saved photo or video, the same way in both.
- **Enhance, don't only fix.** Each release also improves something that already passed, and any
  weakness found along the way is added to the plan without waiting to be asked.
- **Look at each change as** a UX expert, a professional photographer, an experienced senior
  engineer and a solution engineer.
- **Fixed rules:** English only. Style A (thin white line icons, white pill for the active or main
  action, plain white shutter) everywhere. Keep all presets. Every push with a feature or fix gets a
  new versionName and versionCode and its own APK release; an old APK is never replaced.

## 2. How work is done

1. **Design before code.** Each feature or root-cause fix gets a short design note in
   `docs/design/` before the code: the problem, two or three options, why one wins, how it is
   measured.
2. **Profile before changing.** Trace where the milliseconds and megabytes go (diagnostics log,
   self-test timings, heap and native memory) and fix the real cause, not the symptom.
3. **Hardware first.** Use the phone's camera hardware and GPU before CPU code. No needless frame
   copies; buffers and bitmaps are reused and released.
4. **Root cause, measured.** A fix is "done" only when a measurement shows it working: on his real
   full-size photos (golden set, kept in the project folder, never in the repo), on the self-test, and
   on the emulator run.
5. **Every reported bug gets a regression test** that fails if the bug comes back.
6. **Strict code checks.** Lint warnings that point to leaks, wrong threads or unsafe patterns fail
   the build.

## 3. Hard budgets (fail the case or the build)

| Measure | Budget | Where it is checked |
|---|---|---|
| Plain photo, shutter to saved | 1.0 s | self-test capture cases |
| SMART / multi-frame photo, shutter to saved | 2.5 s | self-test capture cases |
| Long-exposure photo (night, tripod, astro, brackets), work after the last frame | 2.5 s | self-test capture cases |
| Preview while a slider moves | 30 fps, no frame over 66 ms | self-test editor cases |
| App start to live preview | 1.5 s | self-test and CI benchmark |
| Beauty tool preview, each tool on a portrait | 66 ms per render | self-test portrait cases, tool by tool |
| AI tool (denoise, eraser, heal, remove, lens blur), tap to result | 1.5 s | self-test AI cases |
| AI 2x upscale, tap to result | 3.0 s | self-test AI cases |
| AI 4x upscale, tap to result | 10 s | self-test AI cases |
| AI model load, first use | 1.0 s | self-test AI cases |
| Java heap | under 400 MB | diagnostics |
| Native memory | must not grow over a run by more than 150 MB | diagnostics |
| Native memory peak | at most 300 MB over its level at the first case | diagnostics and CI benchmark |
| Caught error or crash during a case | none | the case fails |

### Budget debt

Breaks the app is known to have, measured on the 1.23.24 phone run (Dec 25), each owned by a line of
the requests ledger. On the phone a break inside its recorded value shows as debt; a new break, or one
worse than its debt, fails. Debt only shrinks: CI fails a commit that adds an entry for an existing
budget or raises one (`tools/perf/budgets.json`, `"debt"`; `docs/design/ci-budgets.md`).

| Measure | Cases in debt | Worst | Ledger |
|---|---|---|---|
| Plain photo, shutter to saved | 11 | 3905 ms (PRE-SHOT-09) | BD1 |
| SMART / multi-frame photo, shutter to saved | 42 | 16793 ms (CAM-MODE-07) | BD2 |
| Long-exposure photo (night, tripod, astro, brackets), work after the last frame | 2 | 10917 ms (PRE-SHOT-50) | BD3 |
| Preview while a slider moves | 2 | 112 ms (ENG-05 slowest) | BD4 |
| App start to live preview | 1 | not measured | BD5 |
| Beauty tool preview, each tool on a portrait | 1 | 305 ms (POR-30) | BD8 |
| AI model load, first use | 1 | not measured | BD9 |
| Java heap | 1 | 472 MB (peak) | BD6 |
| Native memory | 1 | 297 MB (first to last case) | BD7 |
| Native memory peak | 1 | 420 MB (peak over the first case) | BD10 |

Budgets are tightened as builds get faster, never loosened to make a build pass.

The numbers live in `tools/perf/budgets.json`, which must match this table (a unit test checks).
`tools/perf/check_budgets.py --phone run.json` checks a phone self-test export against them and is a
box of the release gate; CI checks its own ceilings on every push and fails any commit that raises a
budget (`docs/design/ci-budgets.md`).

## 4. How quality is judged

- **Every self-test case is reviewed**, passed ones too: every picture at full size, every log line and
  every timing. Each area is rated out of 10 against S25, iPhone and Lightroom, with what would
  improve it.
- **No one-pixel passes.** Each tool has a minimum visible effect where it should act and a maximum
  change where it should not. Portrait tools are tested on a face with planted, measured flaws
  (spots of several sizes, dark circles) and must remove a set share of them.
- **Measured image quality** on fixed scenes and his photos: sharpness (MTF50 / edge width), noise
  (luma and chroma), colour accuracy (Delta E on a colour chart), skin tone hue, text legibility at
  each zoom, highlight clipping.
- **Blind comparison.** He picks the better of two unlabelled photos, Lumora against the S25 camera,
  on the same scene.
- **Speed benchmarks** run in CI on every build (shutter, save, app start) and flag any slowdown.

## 5. Release process

1. Build passes CI (unit tests, strict lint) and the emulator UI run. Builds for review are pushed
   with `[hold]` in the commit message: CI checks them and keeps the APKs as run artifacts, and
   publishes nothing.
2. `docs/RELEASE_GATE.md` is filled in for the version, with before and after proof per fix.
3. A separate reviewer session checks the build against this file. Findings are fixed first.
4. Only then the APK is published as `apk-<version>` (normal and debug), by a push without `[hold]`.
   Each published version is new; an old link never gets another APK.
5. The requests ledger is updated: every item done, in progress or not started, with its proof.

## 6. Image-quality plan (his order, Dec 25)

First ship 1.23.26 (memory, beauty tools, no fake 25 MP). Then items 1 to 3 (item 1 changed Dec 28, see below), then measure against
S25 and iPhone shots before going further. Each item goes through the design note, budgets and gate.
For each item, first check what the S25 Ultra actually exposes to apps, and say plainly where it
doesn't.

1. RAW multi-frame super-resolution: several handheld 12 MP RAW frames, aligned to a fraction of a
   pixel and merged, for real extra detail (as Pixel's Super Res Zoom does). Swapped in for "true
   50 and 200 MP" on Dec 28 (his words: "Swap it in the plan"): the phone's probe of Dec 18 shows
   Samsung gives apps at most 4080x3060 on every lens, RAW included, and its max-resolution map
   offers only 1920x1080. One phone check confirms the 50 MP mode stays closed. Never a plain
   enlargement presented as more detail.
2. The phone's own Night, HDR and Bokeh processing (CameraX extensions) where it beats ours, with
   Lumora's looks on top.
3. RAW multi-frame align-and-merge (HDR+ style) for noise and dynamic range.
4. Motion-aware merging: no ghosts or double edges.
5. Zero shutter lag: a frame ring buffer, so the photo is the moment of the press.
6. Per-lens colour calibration against a chart, with skin-tone protection and matching colour across
   lenses.
7. Per-lens corrections: distortion, dark corners, colour fringing.
8. Natural tone mapping: local contrast and gentle highlight roll-off.
9. Region-aware tuning: sky, skin, foliage and text treated separately.
10. Halo-free detail sharpening.
11. Smarter white balance from the scene, faces and light source.
12. AI only where it adds real detail (masks, denoise, upscale), never painted texture.
13. 10-bit Ultra HDR output.
14. Proof every time: the same scenes on Lumora, the S25 camera and iPhone samples, scored, plus his
    blind pick.

## 7. Engineering extras he approved (Dec 25)

- Crash and freeze reports sent from the phone automatically. This needs a service account
  (for example Sentry or Firebase Crashlytics); the options go to him and he chooses and signs up.
- A tester build and instructions for other Android phones; inviting testers is his to do.
