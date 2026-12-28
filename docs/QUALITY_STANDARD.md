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
| Preview while a slider moves | 30 fps, no frame over 66 ms | self-test editor cases |
| App start to live preview | 1.5 s | self-test and CI benchmark |
| Java heap | under 400 MB | diagnostics |
| Native memory | must not grow over a run by more than 150 MB | diagnostics |
| Caught error or crash during a case | none | the case fails |

Budgets are tightened as builds get faster, never loosened to make a build pass.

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

15. After the first round of this plan: a portrait quality round (his choice, Dec 28: "Only
    portrait"): clean background-blur edges around hair and glasses, lens-like bokeh shapes, natural
    light on faces. Same process: design note, tests, gate, S25/iPhone comparison. No video round.

## 6a. Self-test zips: every finding is fixed (his words, Dec 28)

"The zips amalysis and finding must fixe all problems , enhance, and analyse and make
interperetation s and finding and do them". For every self-test zip he sends:
- Every finding becomes a line in the requests ledger: each fail, warning and logged error with its
  root cause, every interpretation drawn from the pictures, logs and timings, and every enhancement
  idea, passed cases included.
- Every line gets fixed or built, with the usual proof (design note, regression test that fails on
  the old code, before/after on his photos, gate entry). Reporting a finding is not the end of it.
- A line that cannot be done on this phone says why, with the evidence (for example the probe).

## 6b. The engineering bar and who checks it (his words, Dec 28)

"All solution must be deeply ingenneered and a senior pro samsung iphone dev camera men" and "No
mistakes allowed no week solution or medium solution". So every fix:
- starts from a root cause proven from data (logs, measurements, his photos), not a guess;
- has a design note naming two or three options and why the chosen one wins;
- is measured on his photos and, for image work, against S25 and iPhone shots;
- meets its budgets in section 3.

A fix rated weak or medium is a release blocker, not a note: one that works only on test images,
patches a symptom, misses a budget, or is not the best of the options considered.

Who checks (his asks, Dec 28):
- The supervisor ("Lumora supervisor: design and review") reviews each design note before code
  and each finished fix before merge; a blocked fix is redesigned.
- The image-quality expert reviewer judges each build's real photos (whole image, 100% and 200%
  crops, every lens, mode and tool) against S25 and iPhone; an image regression it flags blocks
  the release. It gets each build's emulator output and gate images, and every phone zip.
- The pre-release reviewer still reviews each release against this file.

## 7. Engineering extras he approved (Dec 25)

- Crash and freeze reports sent from the phone automatically. This needs a service account
  (for example Sentry or Firebase Crashlytics); the options go to him and he chooses and signs up.
- A tester build and instructions for other Android phones; inviting testers is his to do.
