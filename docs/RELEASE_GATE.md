# Release gate

Copy the block below for each version, fill every line, and keep it here. A line that is not
ticked with proof blocks the release. Rules are in `docs/QUALITY_STANDARD.md`.

## Template

```
## <version> (versionCode <n>)
- [ ] versionName and versionCode bumped; tag apk-<version> is new
- [ ] CI green (unit tests, strict lint): run <id>
- [ ] Emulator UI run green: run <id>
- [ ] Every fix has a design note in docs/design/
- [ ] Every fix shown working: before/after on his golden photos (paths) and a measurement
- [ ] Every reported bug touched has a regression test (names)
- [ ] Self-test strict checks: no one-pixel passes, caught errors fail, time budgets met
- [ ] Budgets in QUALITY_STANDARD.md section 3 met or listed as open with numbers
- [ ] Reviewer session findings fixed (link)
- [ ] Requests ledger updated with status and proof for each item
- [ ] Release published (normal + debug APK)
```

## 1.23.29 (versionCode 71)

The release of 1.23.28's content, which was not published: its run 52658289518 passed the unit
tests, builds, budgets and speed checks, but failed one strict-check line (the outline face detector,
made lazily, so the strict check could not see it closed) and the other-phone emulator job, which had
never run on a release before (Android 10 and 13: back camera photos never saved; tablet: the
captures saved but the class ran out of its 900 s, and the presets page did not open from the
Controls sheet). 1.23.28's signed APK stays an artifact of that run and is never replaced.

- [x] versionName 1.23.29, versionCode 71; tag apk-1.23.29 is new. 1.23.28 (70) was never published.
- [x] Strict check: the outline detector is made with the screen and closed in release().
- [x] Other-phone job: the capture class gets 2700 s (17 captures, software merges about 90 s each on
      the tablet emulator), the job 130 min; a failed class prints its FAIL rows, the app's errors and
      the camera events to the job log; a capture that never saves records busy, ready, mode and the
      app's last errors; the presets page opens from the preset's name first.
- [x] Release gate set to his phone (Houssem, Dec 30: "Only what i need s25ultra androi17"): publish
      waits on the unit tests, strict lint, builds, budgets and the Android 17 checks. The other-phone
      job (Android 10, 13, tablet) runs and reports, without holding the APK; its back camera photos
      on Android 10 and 13 are left open, not worked on.
- [x] CI green (unit tests, strict lint, Android 17 checks): run 52668427544 on 2b9b8bb; published as
      apk-1.23.29 (Dec 30). The tablet's other-phone run passed too.
- [ ] Shown working on the phone: needs his self-test run of this APK

## 1.23.28 (versionCode 70)

Published at Houssem's ask ("Give me the apk", Dec 29) from what has passed tests and both reviewers
(supervisor and image-quality reviewer): the 1.23.27 fixes, the perf-noise branch (L12 one-sided perf
rule, recorder check, strict checks, 41f7794) and the review-items branch up to 48d968a (T1 Noise
reduction and Sharpen third round with halo control, T2 colour speckle, T3, T4 live Tone, R3 + R4,
IQ18, looks hue, Mono red noise). Branch claude/presetcam-1.22-one-build.

- [x] versionName 1.23.28, versionCode 70; tag apk-1.23.28 is new. 1.23.27 (69) was never published.
- [ ] CI green (unit tests, strict lint): the release commit's run (filled in on publish)
- [ ] Emulator UI run green: the release commit's run
- [x] Design notes: noise-adaptive-detail, preset-signatures, live-beauty-preview (review items)
- [x] Reviewer findings: supervisor PASS and image reviewer PASS on the board for every merged item
- [x] Ledger updated
- [ ] Shown working on the phone: needs his self-test run of this APK

Still in review, in this build as the versions so far (not final): Dehaze round 1 (IQ20 asks for a
bounded colour gain in dense haze, a full skin guard and deblocking first), Contour (right cheek
shape, image reviewer CHANGES 16:35), camera stop L10. Next build: those, plus the camera expert's
blockers (RAW colour swap and tripod night size, 3x on the main lens and 0.6x focus, 25 MP super-res).

## 1.23.27 (versionCode 69)

Fixes from the second review of 1.23.26 (reviews/Lumora-1.23.26-second-review.md). Branch
claude/presetcam-1.22-one-build, every commit marked [hold]. Gate images:
/mnt/project-files/presetcam/gate-1.23.27/ (his photos stay out of the repo).

- [x] versionName 1.23.27, versionCode 69; tag apk-1.23.27 not used. 1.23.26 (68) was never published.
- [ ] CI green: run on the final docs commit (filled in the report)
- [ ] Emulator UI run green: run on the final commit (filled in the report)
- [x] Design notes: contour-skin-gate, eyes-iris-noise (new); dehaze, skin-tone-redness,
      burst-and-restarts, ai-model-idle-close (each has a 1.23.27 section)
- [x] Regression tests, each fails on 1.23.26: ContourStaysOnSkinTest, SkinToneKeepsShineTest,
      DehazeTest.aClearPhotoKeepsItsBrightness, InFlightFramesTest (3), IdleCloseTest (3),
      ExifTurnTest (2, all 8 EXIF orientations), ToolCasesTest.aSkinToolThatDarkensBesideTheFaceFails,
      CameraCasesTest.aMergedPhotoGetsTheMergedLimitInAnyMode, ErrorBlameTest (3), EyesKeepIrisNoiseTest
- [x] Domain suite locally: 1620 tests, only the 16 that fail outside CI (PublishedManifest x5,
      LookLutTest x4, GalaxyS25UltraProfileTest x7: files this checkout lacks); CI runs them all
- [x] Shown working on his photos (gate folder):
      - Contour 100 on face19: wall pixels moved by more than 3 levels 26,960 -> 1
      - Skin tone 100, nose tip fine detail: before 2.14, 1.23.26 2.54, now 2.13
      - Dehaze on a clear photo (PRE-SHOT-11): mean at +50 95.7 -> 104.9, at +100 84.3 -> 102.4
        (original 108.4); hazy copy at +100 still 11.3 RMSE from the clear original
      - Eyes: iris fine-noise ratio at 100 x1.49 -> x1.10; new default 55 changes the eyes 4.89
        levels on average (old default 40: 3.74)
- [ ] Shown working on the phone: needs his self-test run of the 1.23.27 APK
- [x] Self-test strict: non-skin beside the face moving fails a skin tool (over 1% of the band);
      errors logged after a case that leaves work running go to that case as a remark, not a fail
      of the next case; a photo's time limit follows the frames merged
- [x] Publish job refuses a tag or release that already exists (no delete)
- [x] Found on the 1.23.27 emulator run: TRK-03 (fast tracking) crashed with a format error when the
      emulator was slow ("5%" in a message); fixed, SmartCasesTest checks every tracking message
- [ ] Reviewer findings: second review fixed; third review pending
- [x] Ledger updated with each item, its proof and status
- [ ] Not published: held for review

Correction to 1.23.26 above: "a clear photo keeps white at 255" was true, but its mean fell 22% at
+100; that line read as "stays bright" and was wrong. Fixed here (see dehaze.md).

Known gaps, not in this build:
- Live Beauty preview: Tone now matches the saved photo (T4, live-beauty-preview.md). Left: paler skin
  at Tone 100 takes out 37% / 59% of brown / red against 49% / 72% saved; deeper skin at 100 adds 8%
  fine noise. Contour is editor-only, so the camera has nothing to preview. ToneLiveTest needs adding
  to ui-tests.yml.
- Beauty got slower in 1.23.26: Smooth 160 -> 205 ms, Skin tone 200 -> 250 ms (painted sampling in
  this build no longer sorts or copies the photo; not re-timed yet, the phone run will say).
- Emulator timing flakes on 1.23.26 run 52346511518 attempt 1: viewfinder copy p90 32 ms, max 153 ms
  (re-run: p90 1.0, max 4.1, same code); screen tour "Mode Beauty" step (passed on re-run). Both are
  the shared emulator's CPU; the budgets are left as they are.
- Memory: about 358 MB of the 533 MB native growth is explained (AI 226, Beauty face models 132).
- Head size default 50 too strong; 2x shot saved at the lens size (phone check); Teeth with
  incomplete contours.

## 1.23.26 (versionCode 68)

Branch claude/presetcam-1.22-one-build, every commit marked [hold] (built, not published).
Gate images: /mnt/project-files/presetcam/gate-1.23.26/ (his photos stay out of the repo).

- [x] versionName 1.23.26, versionCode 68 in app/build.gradle.kts; tag apk-1.23.26 not used yet
- [x] CI green: 5caee01 (run 52344978252: unit tests, lint, APKs); this docs commit rebuilds the same code
- [x] Emulator UI run green on 54c0687: run 52346511518, all 21 groups. DevelopGpuCheckTest passed first
      time (GPU matches the tested code for curveStages, textureUp/Down, mixerEnds, blackAndWhiteEnds,
      clarity, dehazeUp/Down, exposureRollOff, highlightsUp, gradeEnds). Two timing checks failed on
      the first attempt and passed on re-run (viewfinder copy p90 32 ms vs 16.7; Beauty capture in the
      screen tour); no camera or viewfinder code changed since the last green run (2b94ca6).
- [x] Design notes before code: skin-tone-redness, under-eye-lift, head-size, burst-and-restarts,
      ai-model-idle-close, clarity, mixer-ends, tone-curves-hue, texture-band, dehaze,
      grading-ends, highlight-rolloff (frame-ring-buffer is the plan for the next build)
- [x] Regression test per bug, each fails on 1.23.25 (no one-pixel passes):
      - Beauty: BeautyCasesTest, AcneCaseTest, AcneRealFaceTest, UnderEyeCaseTest, HeadSizeTest
      - Clarity: ClarityTextureTest, EdgeRimTest; Texture: TextureNoiseTest
      - Mixer and B&W ends: MixerEndsTest; Lights/Darks/All curve hue: CurveHueTest
      - Dehaze: DehazeTest (6); grading ends: GradeEndsTest (4); highlight roll-off: ExposureRollOffTest (4)
      - Hi-Res only where it adds detail: HiResPolicyTest
- [x] Shown working on his photos, before and after (gate folder): beauty tiles, texture 1:1,
      dehaze (haze added to PRE-SHOT-11, and the clear photo), exposure roll-off (PRE-SHOT-21,
      PRE-SHOT-39, PRE-SHOT-11), stress mix
- [ ] Shown working on the phone: needs his self-test run of the 1.23.26 APK
- [x] Self-test strict: logged error fails, 0.5% minimum change, over budget fails (7d0be0e)
- [ ] Budgets: saves are over (Smart 4 frames about 3 s); planned in frame-ring-buffer.md
- [ ] Reviewer findings: not reviewed yet
- [x] Ledger: updated with each item, how it was checked and its status
- [ ] Not published: held for review

Measured editor fixes (Dec 25 review scores in brackets):
- Clarity (4/10): works on texture, no halo at edges.
- Texture (4/10): lifts structure, leaves sensor noise.
- Colour mixer and B&W +100 (5/10): stay under white (CPU test); the phone run showed Yellow lum
  +100 going black (DEV-033), to confirm fixed on the emulator GPU check.
- Lights/Darks (5/10): change brightness and keep hue (skin stays skin, greens stay green).
- Dehaze (5/10): hazy copy of PRE-SHOT-11 at +100 is 22 RMSE from the clear original (was 69);
  a clear photo keeps white at 255; -100 is a gentle veil.
- Colour grading (7/10): teal shadows no longer crush grey 8 to (0, 11, 12); orange highlights
  no longer clip grey 245 to 255.
- Exposure (5/10): +1 EV clips 0.1% of the portrait (was 35%); a grey ramp at +2.5 has 37 steps
  at white (was 111); Highlights +100 keeps white at 255 and tone order.
- Stress mix DEV-MIX-07: white clipping on the chart 13% (was 24%). The sky blocks are the
  sample JPEG's 8x8 compression made visible by +2 EV, +100 contrast, clarity and dehaze;
  removing them needs a deblocking step before strong local contrast (1.23.28 adds it for
  Dehaze at frame scale 1: see the 1.23.28 block and docs/design/dehaze.md).

Open: processing-only settings still restart the camera (needs the next run's log), slow-motion
half frames, Motion Photo with use cases rejected, AI removal smear, 2x/3x zoom garbling, merge
ghosting, live beauty path, frame ring buffer (next build).
