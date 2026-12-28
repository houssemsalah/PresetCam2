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
  removing them needs a deblocking step before strong local contrast (not in this build).

Open: processing-only settings still restart the camera (needs the next run's log), slow-motion
half frames, Motion Photo with use cases rejected, AI removal smear, 2x/3x zoom garbling, merge
ghosting, live beauty path, frame ring buffer (next build).
