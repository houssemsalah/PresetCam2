# A tester build for other Android phones (ledger item 17)

## Problem

Every build is tuned and tested on one phone, Houssem's Galaxy S25 Ultra (Snapdragon 8 Elite,
Android 17). Other phones differ in what matters most for a camera app: camera hardware levels
(LIMITED vs FULL vs LEVEL_3), RAW support, memory, GPU, NPU (Hexagon versions, or none on
Exynos, Tensor and MediaTek chips), screen size and Android version (the app supports Android 10+).
Bugs there are invisible until a user meets them.

## Options

1. A separate "tester" flavour with its own package. Rejected: it would not install over his app,
   and it would be a second build to keep green.
2. Google Play internal testing. Not now: it needs a Play developer account, a store listing and
   app signing by Google; his account and payment, a step that is his to choose later.
3. **The fast APK already published with each release, plus a tester guide and wider emulator
   coverage** (chosen):
   - The fast APK (`Lumora-<version>.apk`) is the tester build: debugging off, arm64 phones, Android
     10 and later. Each release is a GitHub release on the public repository, so a tester needs only
     the link; the release notes already list what changed.
   - `docs/TESTERS.md`: install (allow installs from the browser, Play Protect may warn because the
     app is not from the Play Store), what to try in five minutes, how to run the quick self-test
     and share its zip, what the zip contains (test photos and phone details, never their gallery),
     how to remove the app. Plain English, phone screenshots later from the emulator runs.
   - The app's self-test export already records the phone model, chip (SoC), Android version,
     screen, lenses and camera extensions, so a tester's zip is enough to reproduce.
   - **Emulator matrix for other phones** in the UI-test workflow: the camera and editor smoke tests
     on Android 10 (API 29, the oldest supported), Android 13 (API 33) and the current API, and on a
     small screen (5.0", 360 x 640 dp) and a tablet, so start-up, layout and capture are checked on
     shapes other than the S25 Ultra on every release.
   - Phones with no Hexagon NPU: the AI tools must fall back to the GPU or CPU; the emulator has
     no NPU, so the matrix checks this fallback every run.

## As built

- `docs/TESTERS.md` is the guide to send with the link.
- Removed Dec 30 at Houssem's word ("What tablet test i dont want them only s25ultra oneui 9
  android 17"): the `other-phones` and `phones-build` jobs (Android 10, Android 13 small screen,
  Android 17 tablet) and `tools/ci/other-phone.sh`. Releases are checked for his S25 Ultra on
  Android 17 only: unit tests, strict lint, builds, budgets and the Android 17 emulator.

## What stays his

Choosing and inviting testers, and any Play Console account.

## How it is proven

- The matrix run passes on each API level and screen, with its screenshots in the gallery branch.
- The fast APK of the build installs and opens on the API 29 emulator (oldest supported Android).
