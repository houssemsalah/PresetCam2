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

Filled in as the work lands; see the bottom of this section for open items.

- [x] versionName 1.23.26, versionCode 68 in app/build.gradle.kts; tag apk-1.23.26 not used yet
- [ ] CI green: last green run 52325242016 (7d0be0e); d0e68e9 building
- [ ] Emulator UI run green: not run yet
- [x] Design notes: skin-tone-redness, under-eye-lift, head-size, burst-and-restarts,
      ai-model-idle-close (frame-ring-buffer is the plan for the next build)
- [ ] Shown working: beauty tools and head size on the staged face and his selfie (tiles in
      /mnt/project-files/presetcam/gate-1.23.26/); burst, restarts and memory need the phone run
- [x] Regression tests: BeautyCasesTest (skin tone, redness, smooth), evenToneLeavesTheShineItsOwnColour,
      smoothKeepsTheNoseAndEyesButOpensForeheadAndCheeks, HeadSizeTest (2)
- [x] Self-test strict: logged error fails, 0.5% minimum change, over budget fails (7d0be0e)
- [ ] Budgets: saves are over (Smart 4 frames about 3 s); open, planned in frame-ring-buffer.md
- [ ] Reviewer findings: not reviewed yet
- [ ] Ledger: to update
- [ ] Not published: held for review

Open: processing-only settings still restart the camera (needs the next run's log), slow-motion
half frames, Motion Photo with use cases rejected, editor highlight roll-off and Clarity, AI removal
smear, 2x/3x zoom garbling, merge ghosting.
