# PresetCam — Professional Camera & Imaging Specification

**Version:** v4.1 (source and device-evidence update to v4; replaces v3 as the implementation reference)
**Project type:** personal, local use on the S25 Ultra; photographic quality first (v3 §21, §24 kept and binding)
**Reference device:** Samsung Galaxy S25 Ultra (SM-S938B, SM8750, Android 17 / API 37)
**Original source baseline:** PresetCam 0.14.0 (17) at `db900c7`. **v4.1 source reviewed:** `939ae2f` plus local work in progress. Device results below are identified by the build actually tested.
**Companion documents:** [FEATURE_MATRIX.md](../FEATURE_MATRIX.md) (hardware probe), [PRESETS.md](../PRESETS.md),
[IMAGE_QUALITY_TESTING.md](IMAGE_QUALITY_TESTING.md), [AI_EDITING.md](AI_EDITING.md), [EDITOR_REVIEW.md](EDITOR_REVIEW.md)

This document is the project's reference and goal. It says what PresetCam must become, what exists
today (checked against the source, not only the APK), what is wrong or missing, and how each change
is proven. A source change, a lab result and a release pass are different evidence.

### Release decision (2026-12-21)

Keep the high-precision imaging roadmap, but do not promote experimental paths or call the
reference build ready. Close the capture reliability and output-truth gates first:

| Gate | Evidence and what must be verified next |
|---|---|
| Build identity (S02) | Install and CI artifact hashes matched in the latest recorded run, but the extract comparison is still missing. Record the full installed APK and extract SHA-256, commit, device/OS and active lab flags for each gate run. |
| Normal Smart (F04/N26) | Build `331dd56` timed out waiting for normal Smart timing and logged a merge OOM in `StackTone.sharpen` → `Raster.boxBlur`, on a ~50 MB allocation. The local finishing change is not device-verified. Repeat full-size normal Smart with lab super-resolution **off**; record per-stage time, Java heap and process PSS. Under warm or memory-constrained conditions, require a usable result or an explicitly reported, recoverable fallback, not a lost capture. |
| Lens truth (N27/C03, B-09) | On `331dd56`, the 3× lock attempted lens 6, then fell back to lens 5. DNG focal lengths at 0.6×/1×/3×/5× were 2.2/6.3/6.3/18.6 mm. `939ae2f` changes locked RAW size selection but has no recorded device pass. Require bound/active camera evidence plus saved DNG focal length, size and crop evidence; if 3× telephoto is unavailable, show the substitution before capture or refuse the lock. |
| JPEG read-back (N09, B-11) | On `331dd56`, the capture log exists but the plain JPEG lacked the PresetCam XMP block. Check the exact saved URI, MIME type, any preexisting XMP, write result and parsed namespace/fields. A log line is not a file-level pass; preserve existing EXIF/XMP, gain maps and motion payloads. |
| Tripod RAW and preset harness (N13/N14/P05) | An earlier attempt captured Daylight RAW; the later record does not establish that Tripod Night RAW was selected. Treat those attempts as inconclusive for the target preset, even where the report says Fail. Assert the active preset ID and freshness of the capture before checking the DNG and kept-frame count. Verify the pull by exit status and by decoding the exact returned file. Rerun no-output cases with correct start/stop gestures and a controlled thermal state before attributing them to the app. |

Lab super-resolution (N01) produced one 5774×4330 image in 30.99 s on `331dd56`; that is an
execution result, not a normal Smart performance or photographic-quality pass. See
[TEST_RESULTS.md](TEST_RESULTS.md) for the recorded cases and their original statuses.

---

## 0. What changed from v3

v3 was written from the APK, the config export and the diagnostic extract, without the source. Its
structure and principles are kept, and so are its later policy sections: personal use (§21),
quality-first tool choice (§24), Rust policy (§25.3), the execution contract (§26) and the task format
(§26.3). Its factual errors are corrected below, and it now describes the code as it is, so the
backlog builds on working parts instead of rebuilding them. v3 §19 asked for a source audit; this
document is that audit for the areas it covers.

### 0.1 Corrections (v3 was wrong or out of date)

| ID | v3 said | The source / probe says | Change in v4 |
|---|---|---|---|
| C1 | Moon is the "highest-priority correction": ~4 EV underexposure must be recalibrated. | ISO 50 at 1/640 s is the sunlit-moon rule (f/11 at 1/ISO gives about 1/500 s at f/3.4) ([DefaultPresets.kt:563](../app/src/main/java/com/presetcam/domain/DefaultPresets.kt#L563)). The meter reads the black sky, so the warning is expected, and the app says so ([PresetCaveats.kt:18](../app/src/main/java/com/presetcam/domain/PresetCaveats.kt#L18)). | Not a defect. Validation item: real lunar captures, crater highlights not clipped (§7, B-16). |
| C2 | Hue-shifting looks show `skinProtect: 0.0`; skin protection may not work. | Look colour moved into baked 3D LUTs. The shader-stage `skinProtect` is 0 because the shader no longer shifts hue for looks ([Grade.kt:57-67](../app/src/main/java/com/presetcam/domain/Grade.kt#L57-L67)). Protection lives in the LUT baker: skin hue may move at most 5°, chroma stays within 0.85–1.18 ([LutBaker.kt:142](../app/src/main/java/com/presetcam/domain/look/LutBaker.kt#L142)). | The real defect is the **extract**: it reports the unused shader field, not the recipe's `skin` value (B-03). Also review the recipes that set `skin = 0` or `0.6` (B-04). |
| C3 | Food/Concert 2× and Moon 10× crops must be disclosed. | Already disclosed in preset caveats, plan warnings and the zoom pills ([PresetCaveats.kt:34](../app/src/main/java/com/presetcam/domain/PresetCaveats.kt#L34), [PlanWarningText.kt:28](../app/src/main/java/com/presetcam/ui/PlanWarningText.kt#L28), [CameraControls.kt:225](../app/src/main/java/com/presetcam/ui/components/CameraControls.kt#L225)). | Requirement kept; state is *Connected in source*. Open item: confirm it is visible **before** the shot. |
| C4 | RAW only on the main camera. | The hardware probe lists RAW on physical ids 2, 5, 6, 7 ([FEATURE_MATRIX.md](../FEATURE_MATRIX.md)). The extract and the probe disagree. | Marked *Not verified / unknown* until a DNG from each lens is opened and checked (B-09). |
| C5 | Tripod night RAW with a null shutter is "incomplete". | Deliberate: the shutter is metered up to the main lens's 255 ms limit, then 16 frames are stacked ([DefaultPresets.kt:61](../app/src/main/java/com/presetcam/domain/DefaultPresets.kt#L61)). The logical camera stops at 176 ms; exposures of 1 s or longer are only possible by stacking. The other frames' DNGs are merged into the gallery DNG after capture ([CameraEngine.kt:2515](../app/src/main/java/com/presetcam/camera/CameraEngine.kt#L2515)), so the saved DNG is the RAW stack, with a note when the merge falls back to one frame. | Record the hardware limit (§4.1). "Long exposure" always means a stack on this phone. The preset's KDoc ("first frame kept as DNG") is stale; fix it. |
| C6 | Benchmark NAFNet/Restormer/SCUNet; use ONNX Runtime Mobile. | LiteRT 1.4.0 with the GPU delegate is in use. NAFNet-SIDD denoise and Real-ESRGAN 2× are published. SCUNet, SwinIR/HAT and CodeFormer were evaluated and rejected, with reasons ([ModelShortlist.kt](../app/src/main/java/com/presetcam/domain/upscale/ModelShortlist.kt)). | **LiteRT stays the default runtime.** ONNX/NCNN/MNN only for a model that wins an A/B and cannot run on LiteRT (§11.7). The existing model process is described in §11 and §14. |
| C7 | "Not proven that AI models are bundled, licensed, invoked." | Models are downloaded from a manifest, load-checked against LiteRT, and refused unless the weights are Apache-2.0/MIT/BSD ([ModelManifest.kt:41-56](../app/src/main/java/com/presetcam/domain/ai/ModelManifest.kt#L41-L56)). | Licence gate is *Connected in source*. What is in the 269 MiB APK still needs a listing (B-22). |
| C8 | Multi-frame: three modes, internals unknown. | Six modes with documented algorithms: coarse-to-fine tile alignment (HDR+-style), robust per-pixel merge, Mertens exposure fusion, focus stacking, mean/lighten time stacks, merged DNG ([domain/stack/](../app/src/main/java/com/presetcam/domain/stack/)). CI regression tests exist ([IMAGE_QUALITY_TESTING.md](IMAGE_QUALITY_TESTING.md)). | §9 describes what exists; the upgrades are specific (RAW/YUV input, noise model). |
| C9 | (Not noticed.) | Smart/Night/HDR rendered stacks use 8-bit JPEG input; the separate Night RAW path merges CFA data in float. The editor uses half-float GPU intermediates but 8-bit bitmap boundaries. An in-app DNG developer is connected behind a lab switch and also produces an 8-bit bitmap ([PhotoEditor.kt](../app/src/main/java/com/presetcam/processing/PhotoEditor.kt)). | Improve input and preserve precision past decode (§9.3, §10, B-05…B-08) after the reliability gates. |
| C10 | Video: "4K60 must not silently record 4K30". | 4K60 is not exposed on this phone. HLG10 + 60 fps + preview stabilisation is supported as a CameraX feature group. The planner warns on fps fallback ([ExposurePlanner.kt:542](../app/src/main/java/com/presetcam/domain/ExposurePlanner.kt#L542)). When a 60 fps session still fails to bind, the engine retries at 30 ([CameraEngine.kt:1152](../app/src/main/java/com/presetcam/camera/CameraEngine.kt#L1152)), logs it, and the status line shows the bound rate ([CameraScreen.kt:1174](../app/src/main/java/com/presetcam/ui/CameraScreen.kt#L1174)), but no warning is raised. | Not silent, but easy to miss. Raise the same `FpsFallback` warning for the bind-time case (B-12, P2). |
| C11 | "Cinematic flat" must not be called Log. | The preset records 10-bit HLG and uses the flat curve only as an 8-bit fallback ([DefaultPresets.kt:382](../app/src/main/java/com/presetcam/domain/DefaultPresets.kt#L382)). Only the **look label** "Flat (log)" overclaims. | Rename the look to "Flat" (B-15). Publish the curve as a `.cube` so grading tools can invert it (B-26). |
| C12 | `looksKeepUltraHdr = true` "retains Ultra HDR". | The GPU colour stage and Ultra HDR/RAW cannot share a CameraX session. Ultra HDR is in the stream map of the ultra-wide and the logical camera only. The planner trades these explicitly ([ExposurePlanner.kt:201](../app/src/main/java/com/presetcam/domain/ExposurePlanner.kt#L201)). | §15 states the real rule. Ultra HDR is lens- **and** look-dependent. |
| C13 | "Portrait 3x warm" has a naming/intent mismatch. | The name already says "warm". Only the id `builtin.portrait_natural` and the KDoc are left over. | Keep the id (renaming breaks overrides and exports) or add an id migration. Fix the KDoc. |
| C14 | 35-preset and 51-preset exports are both cited. | The source has 51 built-ins ([DefaultPresets.kt:659](../app/src/main/java/com/presetcam/domain/DefaultPresets.kt#L659)) and 20 looks. The README still says 42 (stale). | One baseline: 51/20. Drop the 35-preset file. Update the README (B-27). |
| C15 | Pin the APK by byte size. | Debug APKs differ per build. | Pin by **commit hash + SHA-256** of the APK. |
| C16 | §25: the APK "packages native code", so trace `libxeno_native.so` and decide on C/C++/Rust. | The repo has **no app-owned native code** (no C/C++/Rust sources, no CMake, no `externalNativeBuild`). Every `.so` therefore comes from a dependency (LiteRT, LiteRT GPU, ML Kit, CameraX, AndroidX). Which dependency ships `libxeno_native.so` is not checked (likely ML Kit pose detection; confirm with `./gradlew :app:dependencies` and the merged native-libs folder). All PresetCam processing is Kotlin + GLSL. | The architecture is Kotlin + GLSL + LiteRT. Native code would be a new module, chosen through the benchmark gate (§14, v3 §25.5). |
| C17 | §25.1: 282 MB APK with four ABIs. | No `abiFilters` in [app/build.gradle.kts](../app/build.gradle.kts), so `x86`, `x86_64` and `armeabi-v7a` copies of LiteRT and ML Kit ship for nothing on an S25 Ultra. | `abiFilters += "arm64-v8a"` for the personal build (B-22). Expect a large size cut; measure it. |
| C18 | §17, §18, §23 and §27.5 give four different priority orders. | They conflict (e.g. §17 puts AI denoise at P2; it is already shipped). | One backlog (§18 here), with the v3 IDs mapped (§18.1). |
| C19 | §2.4 defines six evidence states; §25.4 says "use three". | Internal inconsistency. | The six states of §2.2 apply everywhere. |
| C20 | §20 references: CameraX, Media3, ONNX Runtime, LibRaw. | Two of four are not used or needed; the key algorithm papers are missing. | References replaced (§20 here). |
| C21 | §21 personal use, but the model gate refuses non-commercial weights. | [ModelManifest.kt:41-56](../app/src/main/java/com/presetcam/domain/ai/ModelManifest.kt#L41-L56) accepts only Apache/MIT/BSD: a commercial-distribution rule. | Add a *personal-use* licence tier, off by default, for weights whose terms allow private non-commercial use (B-32). Technical rejections (SCUNet ops, SwinIR size) are unaffected. |
| C22 | §21.3 lean testing vs §16 full QA programme. | Both present in v3. | Lean loop is the default; the CI that already exists stays because it costs nothing to run; lab charts only when an A/B is too close to call (§17). |

### 0.2 How sure this document is

| Kind of claim | Confidence | Examples |
|---|---|---|
| Read in the source at the reference commit (file:line given) | High for *what the code does*; says nothing about output quality on the phone | C1, C2, C5, C9, C10, C16, C17, §3 |
| Taken from repo docs (README, FEATURE_MATRIX, KDoc) | Medium: docs can be stale (README says 42 presets, v0.2; a KDoc was wrong in C5) | §4.1 limits, Ultra HDR stream map |
| Android / DNG behaviour from general knowledge, not tested on this phone | Medium–low; each is marked "verify" where it matters | `DngCreator` writing GainMap/WarpRectilinear opcodes, `SENSOR_NOISE_PROFILE` being filled on the S25 Ultra, platform DNG decoding |
| Algorithm recommendations (HDR+, RCD, local Laplacian…) | Established methods; **their gain on this phone is a hypothesis** until the A/B in §17 | §9.3, §10.2, §11 |
| Performance numbers in §16.1 | Starting goals, not measurements | §16.1 |
| Licence readings (CodeFormer/S-Lab, RCD/GPL) | Medium: re-read the actual licence file before using anything | §10.4, §11.7 |

Nothing here was run on the device during this review. Every "Connected" state means "read in
source", never "works".

### 0.3 Additions

- §3: an architecture snapshot of what exists, so work builds on it.
- §4.1: S25 Ultra hardware limits from the probe (shutter, ISO, Kelvin WB, extensions).
- §9–10: concrete algorithm targets (RAW/YUV burst merge, a noise model taken from `SENSOR_NOISE_PROFILE`, a RAW development pipeline).
- §14: a technology decision table: in use / adopt / evaluate / rejected, with reasons.
- §16–17: the performance and validation chapters (cut off in v3), rewritten, with measurable targets and named tools.
- §18: a backlog with IDs, priority, evidence state and acceptance criteria.
- §19: non-regression rules.
- §7: preset findings only where there is a real finding; the generic advice moves into one shared checklist.

---

## 1. Executive direction

PresetCam is a photographic imaging system, not a set of screens, filters and AI buttons. The target
is repeatable results: correct exposure, dependable focus, believable colour, preserved highlights,
natural skin, real detail, controlled noise, predictable lens choice and reliable video.

Every feature must answer four questions before it ships:

1. What photographic problem does it solve?
2. What input data and camera capabilities does it need (on this device, per lens)?
3. What exactly does it do to the capture or the pixels?
4. How do we prove it is better than not doing it, with no unacceptable artefacts?

### 1.1 Principles (unchanged from v3, still binding)

- Preserve the original capture and its metadata. Keep originals linked to edits.
- Never silently substitute a different physical lens or a materially different capture mode.
- Label zoom as **optical**, **sensor crop** or **digital crop**. A crop never claims extra detail.
- Separate a real camera capability from an app-side simulation, and say which one it is.
- A flat curve is not Log. HLG is not HDR10. AI reconstruction does not recover facts.
- Processing is non-destructive and reversible wherever possible.
- Preset application is deterministic and reports partial application.
- Neutral rendering ("Natural") is the trusted baseline.
- Restraint over "clarity", sharpening, saturation and face smoothing. Face geometry defaults to zero.
- Judge quality on real photos, with numerical metrics as guard rails, not as the goal.
- Unavailable features are shown as unavailable, never as dead controls.

### 1.2 Project constraints (from v3 §21 and §24, binding)

- **Personal, local use.** No app-store, analytics, accounts, cloud or commercial support work. Device-specific code for the S25 Ultra is allowed, isolated from the generic Android path.
- **Decision rule (v3 §24.8):** 1. photographic result, 2. reliability, 3. device cost (memory, heat, latency), 4. maintainability, 5. convenience (tie-breaker only).
- **Any legitimate tool is a candidate:** Android APIs, open-source and research code, native C/C++/Rust, GPU compute, desktop tools as offline references. Licences and terms still apply as written (private use may avoid redistribution duties; it does not turn non-commercial or research-only terms into anything else).
- **Choose the imaging method before the integration method (v3 §24.1).** Prototype on desktop if that is faster; port the winner.
- **Preserve the existing architecture by default; replace a component only through the benchmark gate** (v3 §25.5): frozen inputs, A/B against the current path, adopt only on a visible, repeatable gain at acceptable device cost.
- **No blanket Rust or native migration** (v3 §25.3). A native module needs a named weakness, a prototype and an A/B win.
- **Free only.** Every tool, SDK, library, model and desktop application must be free to obtain and use for this project: open source (any licence whose terms allow private use, GPL included), free official SDKs (Qualcomm, Adobe DNG SDK, Google), and free model weights. No paid software, subscriptions or paid tiers.

---

## 2. Evidence

### 2.1 Sources, in order of strength

1. **Source code** at the reference commit (strongest for "what is wired").
2. **On-device runtime evidence:** saved files, merge logs ([MergeLog.kt](../app/src/main/java/com/presetcam/processing/MergeLog.kt)), diagnostics, bench reports.
3. **Hardware probe:** Camera Lab → `device_profile.json`, [FEATURE_MATRIX.md](../FEATURE_MATRIX.md) (32 supported, 5 partial, 12 not exposed).
4. **Diagnostic extract** `presetcam.extract` v2 (diagnostic only, not importable as a config).
5. **Config export** `presetcam.config` v2 (schema: [presetcam-config.schema.json](presetcam-config.schema.json)).
6. **APK inspection** (weakest: names prove only that something is packaged).

When two sources disagree (e.g. C4), the entry is **Not verified / unknown** until a runtime test settles it.

### 2.2 Evidence states (mandatory on every feature, defect and backlog item)

| State | Meaning | What may be claimed |
|---|---|---|
| **Packaged** | Class, resource, model or string present in the APK. | Only that it is packaged. |
| **Configured** | Value present in an export. | Only that the export contains it. |
| **Connected** | Reachable from UI/workflow in source; code path wired. | Wired, output unproven. |
| **Invoked** | Ran in a real session on the reference device (log, merge report). | Runs under the stated conditions. |
| **Verified** | Output checked against a written acceptance criterion. | Passed only those conditions. |
| **Unknown** | Missing or conflicting evidence. | No positive claim. |

Each tracked item records: state, evidence source (file:line, log, test name or file), device,
build hash, conditions, date. A unit test on synthetic data moves an item to **Verified** only for
the property the test pins (e.g. "no ghost on a synthetic moving square"), not for real-world quality.

### 2.3 Baseline counts (source, reference commit)

| Item | Count | Source |
|---|---:|---|
| Built-in presets | 51 | `DefaultPresets.ALL` |
| Looks | 20 | `Look` enum |
| Assistant settings | 34 | extract v2 |
| Multi-frame modes | Smart, Night (handheld/tripod), HDR, Focus stack, Time stacks (mean/lighten), merged DNG | `domain/stack`, `domain/raw` |
| Downloadable AI tasks | denoise, 2× and 4× SR, inpaint | `ModelTask` |
| Probe features | 32 supported / 5 partial / 12 not exposed | FEATURE_MATRIX.md |

---

## 3. Architecture snapshot (what exists today)

This is the map the backlog builds on. Items are *Connected* unless marked otherwise.

| Layer | What exists | Notes / known limit |
|---|---|---|
| Camera | CameraX 1.7.0 + Camera2 interop ([CameraEngine.kt](../app/src/main/java/com/presetcam/camera/CameraEngine.kt)); physical-lens locking; CameraX extensions (Night, Bokeh, Face retouch); high-speed sessions; Camera Lab probe | Camera2 overrides cleared on every new session. HDR/AUTO extensions not exposed on this phone. |
| Planning | [ExposurePlanner.kt](../app/src/main/java/com/presetcam/domain/ExposurePlanner.kt) resolves each preset against per-lens capabilities and emits `PlanWarning`s (crop, fps fallback, under/over-exposure, RAW+JPEG unsupported, Ultra HDR lost…) | This is the "preset transaction" v3 asked for; extend it, don't replace it (§6). |
| Presets | Kotlin built-ins, `PresetCodec` (versioned JSON), `PresetOverrides`, Lightroom XMP/lrtemplate import | Built-ins are code, user edits are overrides. |
| Viewfinder colour | GPU filter shader + baked 3D look LUTs (OKLab, skin clamp, gamut mapping) | 8-bit, display-referred. |
| Multi-frame | Tile-pyramid alignment, robust merge, Mertens fusion, focus stack, time stack, RAW merge to DNG | **Input is 8-bit JPEG** (except RAW merge). |
| RAW | DNG capture, 16-bit CFA reader, float-accumulating Night RAW merge, and lens profiles from DNG opcodes | The optional in-app DNG developer is connected, but still feeds the editor an 8-bit bitmap; device A/B pending (§10). |
| Editor | Develop engine (GPU with a CPU reference, tiled, half-float GPU intermediates): Light, Colour, Colour mix (8 hues × HSL), Grading (3-way + global), B&W mixer; tool masks: brush strokes and Whole photo / Faces only / All but faces; retouch & portrait tools; AI repair. **Built in `domain/` but not yet wired to any screen** (corrected 2026-12-21): the full mask engine (`MaskModel`/`MaskRenderer`: linear, radial, range, AI segments for sky, vegetation, people, skin…), the segmentation and depth model catalog (incl. Depth Anything V2 Small), `LensBlur`, and the geometry tools (crop, upright, lens profile; only an upright guide is used at capture) | Source and output bitmaps are **8-bit `ARGB_8888`**. |
| AI | LiteRT 1.4.0 + GPU delegate; manifest with licence gate; tiling with overlap blending; device/memory gates; ML Kit face/pose/labelling; MediaPipe segmentation | Models downloaded, not bundled (verify, B-22). |
| Output | JPEG, Ultra HDR (gain map) where the stream allows, DNG, RAW+JPEG, app-side HEIF (HeifWriter) | Display P3 and P010 are supported by the hardware and unused. |
| Video | CameraX Recorder, HLG10, EIS / preview stabilisation, high-speed 120/240, pro audio path, time-lapse | No in-app video editor. |
| Quality | CI image-quality regression tests, on-device compare/NR/lens benches, merge logs | Real-photo protocol exists but is manual. |

---

## 4. Camera and photographic foundations

### 4.1 Hardware limits on the reference device (from the probe)

| Limit | Value | Consequence |
|---|---|---|
| Largest output for apps | 4080×3060 (12.5 MP) on every lens | 50/200 MP never offered; the menu says why. |
| ISO range | 12–3200 | Planner keeps the main sensor at ISO ≤ 400 for handheld quality (README); document this precedence against `autoIsoMax` (§5). |
| Exposure time | 83 µs – 176 ms (logical); 350 ms max on physical id 6 | ≥ 1 s exposures exist only as stacks. |
| White balance | No CCT mode; gains + CCM via `MANUAL_POST_PROCESSING` | Kelvin/tint must be computed by the app (B-20). |
| Ultra HDR (JPEG_R) | Ultra-wide and logical camera only | Locking main/3×/5× saves standard JPEG (labelled). |
| Video | 4K30 max; 1080p60; high-speed 120/240; HLG10; no HDR10/HDR10+; no 4K60/8K/960 fps | Presets must never imply otherwise. |
| OIS | Readable per lens, not switchable by apps on the logical stream | Planner uses the reading in the handheld rule. |
| Extensions | Night, Bokeh, Face retouch (front and back); HDR and Auto not exposed | Vendor modes photo-only. |
| Concurrent cameras | [0,1], [0,3] | Dual recording possible (planned). |

### 4.2 Exposure

Exposure is decided by the subject, not by one global rule. The planner's rules (keep and extend):

- Handheld limit 1/(2 × equivalent focal length), relaxed two stops with OIS on.
- People: 1/125 s or faster. Motion presets: shutter priority, ISO rises within the quality ceiling.
- Tripod (detected or declared): long frames at low ISO, merged as a stack.
- Warnings in stops ("too dark by N stops") and an ND suggestion for video.

Required additions:

- **Subject motion from the viewfinder** (already sampled by `SmartAuto`/`ShakeMeter`) should drive the shutter target, not only the preset's `SubjectHint`.
- **Highlight-priority metering** when the scene has a bright subject on a dark field (stage, moon, neon). The vendor does not expose highlight-weighted metering, so compute it from the histogram of the YUV preview stream and apply it as EV compensation.
- **Zebras and waveform** in Pro and video modes (the histogram and `ExposureScopes` exist; expose them in photo Pro too).

### 4.3 Video shutter

180° is the starting point, not a law: 24 fps → 1/48 s, 25 → 1/50, 30 → 1/60, 50 → 1/100, 60 → 1/120,
120 → 1/240. Under 50 Hz lighting, prefer 1/50 or 1/100 to avoid banding even at 30/60 fps, and say so.
When the requested shutter cannot be held (too much light, no ND), show the real shutter value and the angle.

### 4.4 Focus

Required: continuous and single AF, tap-to-focus with a visible region, AE/AF lock, manual focus in
metres (calibrated per lens: the camera reports dioptres, often uncalibrated, so check
`LENS_INFO_FOCUS_DISTANCE_CALIBRATION`), focus peaking, face priority via ML Kit face boxes as AF/AE
regions, close-up handling (the focus enhancer releases the lens lock to the ultra-wide at ~5 cm and
says so).

Eye AF and subject tracking are **not** hardware features exposed here. They may only be offered as
"face/eye regions fed to the camera's AF", and named that way.

Zone focus (Street preset, 3 m) is only accurate if the dioptre scale is calibrated. If calibration is
`UNCALIBRATED` or `APPROXIMATE`, label the distance "approximate" (B-21).

### 4.5 Physical lenses

The model of each camera (id, facing, focal length and 35 mm equivalent, sensor size, aperture,
minimum focus, sizes, RAW, OIS, fps, dynamic-range profiles, zoom transitions) is already built by
the probe and `CameraCapabilities`/`LensMap`. Rules (unchanged and binding):

1. Auto lens switching off by default.
2. A user- or preset-selected lens is never swapped to rescue another feature; the trade-off is shown.
3. Zoom labelled optical / sensor crop / digital crop.
4. No lens switching during recording unless that transition was tested.
5. Calibrate and validate each physical lens separately (`LensConsistencyRunner` exists; use it for colour, exposure and sharpness matching across lenses).

---

## 5. Global configuration

The v3 table is kept as the recommended baseline, with these corrections:

| Setting | Baseline | Correction / required behaviour |
|---|---|---|
| `autoIsoMax` | `0` | "0 = no global ceiling" is **not** the whole truth: the planner has its own handheld quality ceiling. Document the precedence: preset > global > planner ceiling, and show which one limited the shot. |
| `protectSkinTones` | `true` | Applies to the shader path (filters with warmth/tint/split) **and** to looks via each LUT recipe's `skin` value. The extract must report both (B-03). |
| `looksKeepUltraHdr` | `true` | Only when the lens's stream map has JPEG_R and the look can be applied after capture to the SDR base while keeping the gain map. Otherwise the planner reports the loss. |
| `ultraHdrPriority` | `LENS` | Correct: keep the lens, save standard JPEG, say so. |
| `hdrVideo` | `false` | HLG10 as an explicit opt-in; preset may override (Cinematic flat, HDR 60). |
| `noiseReduction` | `ADAPTIVE` | Must also define what "adaptive" means for **merged** photos (merge already reduced noise; do not apply full-strength NR again). |
| `sharpening` | `LIGHT` | Must be resolution-aware (§11.2). |

All other v3 rows stand as written.

---

## 6. Preset system

### 6.1 Direction: evolve, don't rewrite

The v3 JSON schema is a sound target shape (separate `capture`, `processing`, `compatibility`
sections; explicit units; `null` distinct from zero). It must be reached by **migration** of the
existing `PresetCodec` format, not by a new parallel format, because three things depend on today's
format: user overrides (`PresetOverrides`), exported presets/configs in users' hands, and Lightroom
import (`domain/presetimport`).

Rules:

- Codec version bump with a tested migration from every earlier version (round-trip tests on real exported files).
- Built-in ids never change. A rename is a display-name change only.
- `ExposurePlanner` remains the resolver. The "transaction" is: validate → resolve against capabilities → warnings → apply → **read back** → report.

### 6.2 What to add to the transaction

| Step | Today | Add |
|---|---|---|
| Resolve & warn | Done (`PlanWarning`, `resolvedChanges` in extract) | Show blocking trade-offs before the shot, not only in the info sheet. |
| Apply | Camera2 interop + CameraX rebinds | — |
| Read back | Partial (status line shows the lens in use) | Compare `CaptureResult` (ISO, exposure, AF mode, OIS, lens id, zoom) to the plan and log differences. |
| Record | Preset name in EXIF | Write the resolved plan + actual values to an XMP sidecar block (`presetcam:` namespace) so any photo can be audited later. |

---

## 7. Presets: shared checklist and specific findings

### 7.1 Shared checklist (applies to every preset; lean, per v3 §21.3)

A preset is **Verified** when one real shot (or one short clip) on the S25 Ultra shows:

1. The lens in use (status line / EXIF) is the one the plan promised; crop zooms are labelled as crops.
2. Exposure looks right for the subject, or the deliberate offset is explained (Moon, Snow & beach).
3. Neutrals stay neutral and skin stays believable at fit-to-screen and 100 %; the look adds no clipping that "Natural" does not have.
4. Warnings shown before the shot match what was saved.
5. The file opens elsewhere, with correct orientation and EXIF; the gain map is there when promised.
6. Video: `ffprobe` shows the promised resolution, fps, codec and transfer (HLG = `arib-std-b67`), and the clip plays.

Charts (ColorChecker ΔE2000, step chart) are used only when two renderings are too close to judge by eye.

### 7.2 Preset-specific findings (only where something must change or be checked)

| # | Preset | Finding | Action | State |
|---:|---|---|---|---|
| 5 | Tripod night RAW | Shutter capped by hardware (255 ms main / 176 ms logical); 16-frame stack; the gallery DNG is replaced by the RAW merge. | Verify the merged DNG opens with correct colour in darktable/Lightroom and is cleaner than one frame (B-07). Fix the stale KDoc. | Connected |
| 7, 45 | Zoom 5x, Sport 5x | 5× locked lens loses Ultra HDR. | Correct trade-off; confirm warning visible pre-shot. | Connected |
| 11 | Architecture 0.6x | Ultra-wide distortion and convergence. | Check `DISTORTION_CORRECTION_MODE`; add Upright suggestion after capture (Upright exists). | Unknown |
| 12 | Portrait 3x warm | id `portrait_natural`, look WARM_FILM. | Fix KDoc; keep id (C13). | Connected |
| 13, 15 | Food, Concert | 2× crop of main (deliberate: f/1.7 beats the f/2.4 tele in the dark). | Keep; disclose (done). Concert EV is −⅔ EV (`evThirds = -2`). | Connected |
| 14 | Close-up / macro | Uses lens auto-switch to the ultra-wide (~5 cm). | Name the lens in use when it switches (done in status line); verify the crop to 1× is labelled as crop. | Connected |
| 16 | Kids & pets | 1/320 s (not 1/500 as v3's older export said). | Use viewfinder motion to go faster in good light. | Connected |
| 25 | Vlog selfie | No standard stabilisation on the front camera. | Warning before recording. | Verify |
| 27 | Cinematic flat | HLG primary, flat curve fallback. | Rename look label (C11); publish `.cube` (B-26). | Connected |
| 30, 31 | Slow-mo 240/120 | High-speed sessions: auto 3A, no look, no HDR. | Show limits; `ffprobe` must report 240/120 fps capture rate. | Verify |
| 42 | HDR 60 | 4K60 not exposed. | Confirm 1080p60 HLG10 + stabilisation feature group; label resolution. | Verify |
| 44 | Moon | Exposure correct by design (C1). 10× = crop of 5×. | Validate on real moon; add optional "Moon stack" (short frames, align, mean) later. | Connected |
| 46 | Street zone focus | 3 m in uncalibrated dioptres. | Label "approx." when uncalibrated (B-21). | Unknown |
| 49–51 | Smart, Night stack, HDR merge | Merge on 8-bit JPEG. | RAW/YUV input track (§9.3). | Invoked (CI synthetic) |
| 2, 15, 5 | RAW presets | Lab DNG development exists, with 8-bit editor input. | Validate the RAW develop track (§10). | Connected in source |

All other presets: shared checklist only. Their looks are reviewed in §8.

---

## 8. Looks and colour

### 8.1 What exists

Each look is a `LookRecipe` (tone curve, saturation, chroma follow, split toning, grain, skin
strength) baked into a 3D LUT in OKLab with a skin clamp (≤ 5° hue, chroma 0.85–1.18) and gamut
mapping. The skin weight is stored in the LUT atlas alpha so strengths above 100 % keep skin at the
designed look. Mono looks use channel-weighted conversion (`MonoFilter`). This is a sound design;
keep it.

### 8.2 Required changes

| Item | Why | Action |
|---|---|---|
| Recipes with `skin = 0` / `0.6` | Rule says ≥ 0.8 for hue-shifting looks. | Either justify per look (e.g. Bleach bypass desaturates everything) and document it, or raise it. Add a unit test that enforces the rule with an explicit allow-list (B-04). |
| "Flat (log)" label | Overclaims. | "Flat" (B-15). |
| "True tone" | Undefined promise. | Define it: Natural + ΔE2000 ≤ 2 on neutrals and ≤ 4 mean on the ColorChecker under D65 and 3200 K. Otherwise rename. |
| Grain on video | Per-frame random grain flickers. | Use a static blue-noise tile shifted per frame by a low-discrepancy offset, luminance-weighted, scaled to output resolution. |
| Film looks | Need shoulder, black point, crossover, grain size. | Already partly in recipes; add a highlight shoulder per film look and test with an exposure ramp (−3…+3 EV) for consistency. |
| Skin test set | Skin protection validated only on synthetic colours. | Monk Skin Tone scale (10 tones) set under D65, 3200 K, mixed and coloured light; measure hue shift per look (B-04). |

### 8.3 Colour pipeline target

| Stage | Today | Target |
|---|---|---|
| Capture colour space | sRGB | Display P3 for photo where the lens supports it (probe: supported), sRGB fallback. |
| Working space | Editor: half-float GPU intermediates on 8-bit sRGB sources. Viewfinder looks and merges: 8-bit display sRGB | **Linear, half-float end to end** (`RGBA_F16` sources/outputs, GL `RGBA16F`), primaries Rec.2020 or linear P3, scene-referred until the tone map, for RAW and P010 inputs. |
| Look LUTs | 8-bit display in/out | Keep LUT in display space but feed it 16-bit; 33³ minimum for tone curves with strong shoulders. |
| Output | sRGB JPEG + gain map | sRGB or P3 JPEG with an embedded ICC profile; Ultra HDR gain map computed from the linear HDR intermediate (not only from highlights). |

---

## 9. Computational photography

### 9.1 What exists (keep)

| Mode | Algorithm | Evidence |
|---|---|---|
| Alignment | Coarse-to-fine tile pyramid on luma, global search at the coarsest level, sub-pixel at the finest, bilinear offset field ([Aligner.kt](../app/src/main/java/com/presetcam/domain/stack/Aligner.kt)) | CI tests |
| Smart / Night | Robust temporal merge: weight falls to zero where a frame disagrees beyond noise + alignment error; moving areas keep the reference; detail finishing with coring and halo clamping; guided-filter shadow lift; highlight knee ([StackMerger.kt](../app/src/main/java/com/presetcam/domain/stack/StackMerger.kt)) | CI tests |
| HDR | Mertens exposure fusion with exposure-invariant alignment and ghost rejection ([ExposureFusion.kt](../app/src/main/java/com/presetcam/domain/stack/ExposureFusion.kt)) | CI tests |
| Focus stack | Laplacian energy, soft maximum, focus-breathing alignment | Connected |
| Time stack | Mean (water, astro) and lighten (trails), global shift only | Connected |
| RAW merge | Float accumulation on CFA, per-channel black levels, merged DNG ([RawMerge.kt](../app/src/main/java/com/presetcam/domain/raw/RawMerge.kt)) | Connected |

### 9.2 The gap

Merging camera JPEGs means the frames were already demosaiced, denoised, sharpened, tone-mapped and
quantised to 8 bits by the ISP. Consequences: noise is no longer white or signal-dependent in a known
way (merge weights are guesses), highlights clipped in every frame stay clipped, and Mertens fusion on
tone-mapped frames cannot do true highlight recovery. This caps the quality of Night and HDR.

### 9.3 Targets (in order)

1. **Noise model from the camera.** Use `SENSOR_NOISE_PROFILE` in its normalized RAW domain (per-channel shot/read coefficients S, O: σ² = S·x + O). For processed YUV/P010, fit or validate an output-domain noise model using flat patches; the presence of sensor metadata does not prove its coefficients describe ISP output.
2. **Compare P010, 8-bit YUV and JPEG before choosing a capture path.** P010 removes 8-bit input quantization; `YUV_420_888` does not. Both are ISP-processed, even if vendor NR and sharpening requests are reduced. Verify the actual controls and stream metadata, including range, transfer, primaries and YCbCr conversion, before merging in a common working space. N07 shows isolated Camera2 burst feasibility on camera 0, not support with production preview, physical-lens lock, or sustained capture. Use the existing aligner and bound buffer lifetimes first. Keep JPEG as a known fallback; choose P010 or RAW by measured detail, noise, motion artifacts, latency and memory, not bit depth alone.
3. **RAW burst merge to developed image** (needs §10). Same aligner on the green channel (or a half-resolution luma made from the CFA quad), then either:
   - **Frequency-domain robust merge** (HDR+, Hasinoff et al. 2016: per-tile Wiener-style shrinkage of the difference to the reference, using the noise model), or
   - **Kernel-regression merge with demosaicing** (Wronski et al. 2019, "Handheld multi-frame super-resolution"): merges and demosaics in one step, gains resolution from hand shake. More work; best detail. Later.
4. **HDR by underexposed same-exposure burst** (HDR+ approach): protect highlights, merge N frames to reduce shadow noise, then tone map locally. Fixed exposure simplifies alignment but still requires motion rejection. Compare with bracketed Mertens fusion in static high-dynamic-range and moving scenes; keep bracketing where it wins.
5. **Local tone mapping** on the linear merge: exposure fusion of synthetic exposures (as HDR+ does) or a fast local Laplacian filter (Paris et al. 2011; Aubry et al. 2014). Both GPU-friendly; both halo-controllable. Pick by the halo/contrast test (§17).
6. **Motion-aware frame count.** Use gyro (`SceneSensors`) and viewfinder motion to choose N and per-frame exposure before capture (Night Sight style: fewer, longer frames when steady; more, shorter when shaking).

### 9.4 Advanced processing (after the foundation)

Ordered by expected visible gain. Each one is opt-in until it wins the A/B (§17).

| ID | Technique | What it does | Free basis |
|---|---|---|---|
| B-37 | **Region-aware rendering** | Segment sky, skin, foliage, buildings, background; give each its own tone, colour, NR and sharpening (darker skies, protected skin, textured foliage, no sharpening on skin) | MediaPipe / DeepLab masks (have) |
| B-38 | **Better auto white balance** | Fast Fourier Color Constancy (Barron & Tsai 2017) plus a face-skin check, for mixed light | FFCC paper; own implementation |
| B-39 | **Gyro-based motion deblur** | The gyro trace during the exposure gives the blur kernel; non-blind deconvolution (Richardson-Lucy / Wiener) with ringing control | Own code |
| B-40 | **Learned local tone mapping (personal style)** | HDRnet-style bilateral-grid model (Gharbi 2017) trained on the user's own edits | HDRnet paper; own small model |
| B-41 | **Depth and lens blur** | Depth Anything V2 (small) depth map → physically based bokeh, depth-aware haze and relighting | Depth Anything V2 Small (Apache-2.0) |
| B-42 | **Multi-camera fusion** | Use the main camera's cleaner signal to denoise a 3×/5× frame (reference-based) | Own code |
| B-43 | **Joint demosaic + denoise on RAW** | One model for both steps at high ISO | Research models (*check*) |
| B-44 | **Astro mode** | Sky/foreground split, star alignment for the sky, separate foreground stack | Own code + segmentation |
| B-45 | Purple fringe / lateral CA removal | Edge-local desaturation of purple/green fringes; radial channel scale | Own code |
| B-46 | Moiré / aliasing suppression | Chroma low-pass where luma frequency is near Nyquist | Own code |
| B-47 | Dehaze | Dark-channel prior (He et al. 2009) with guided-filter refinement | Own code |
| B-48 | Halation / bloom for film looks | Highlight-masked red-weighted glow | Own code |

### 9.5 Acceptance (adds to the existing CI floors)

- CI synthetic floors stay as they are (noise ratio, PSNR, ghosting, clipping; [IMAGE_QUALITY_TESTING.md](IMAGE_QUALITY_TESTING.md)).
- Real scenes (manual, per release): the v3 list (static HDR on tripod, handheld static, moving person, foliage, water, night traffic, signage, repeating patterns, hair and fabric, flickering light).
- Each merged result is compared with the **best single frame** and with Samsung Camera at the same lens. A merge that loses to the best single frame on detail-to-noise falls back to that frame and logs why.
- Capture-to-saved time and peak memory are recorded per mode (§16).

---

## 10. RAW development (new track)

### 10.1 Today

DNG capture (uncompressed CFA stored in 16-bit samples), RAW+JPEG and merged DNG are connected.
With the RAW developer lab switch on, the editor tries the in-app CPU path for supported Bayer
DNGs; unsupported inputs or failed development use the platform decoder. The in-app result is
`ARGB_8888`, not a high-precision editor source. Keep this path as a reference while measuring and
improving output precision; do not build a second decoder for the same files.

### 10.2 Pipeline to build (GPU, half-float, with a CPU reference like `DevelopEngine`)

1. Parse DNG: CFA pattern, black levels (per channel), white level, `AsShotNeutral`, `ColorMatrix1/2`, `ForwardMatrix1/2`, `CalibrationIlluminant1/2`, `NoiseProfile`, opcode lists. Extend [RawDng.kt](../app/src/main/java/com/presetcam/domain/raw/RawDng.kt).
2. Black subtraction, normalise by white level.
3. **Lens shading:** apply the `GainMap` opcode from `OpcodeList2` when present (DngCreator writes it from the lens-shading map when the capture result carries one; enable `STATISTICS_LENS_SHADING_MAP_MODE_ON` on RAW captures and verify on S25U DNGs).
4. White balance gains (from `AsShotNeutral` or the user's Kelvin/tint, §10.3), applied before demosaic, with highlight-aware clipping.
5. **Demosaic:** Malvar-He-Cutler (MHC, 5×5 linear) for the live preview; **RCD** (ratio-corrected demosaicing, as used in RawTherapee/darktable) for export. RCD gives low zipper and false colour at modest cost and maps well to a fragment/compute shader. Evaluate AMaZE only if RCD fails the resolution chart.
6. Camera → XYZ → working space with the dual-illuminant matrix interpolated by CCT (DNG spec §6).
7. **Highlight reconstruction:** where one or two channels clip, rebuild from the unclipped channels' ratio with neighbours (as in darktable's "inpaint opposed"), then a soft shoulder.
8. Optics: reuse `LensProfile.fromDngOpcodes` (exists) for distortion and vignetting; lateral CA by per-channel radial scale.
9. Noise reduction driven by `NoiseProfile`: luma and chroma separately (§11.1).
10. Tone map + look LUT + editor develop settings (the same `DevelopSettings` as JPEG, so one editor).
11. Export: 8-bit JPEG (sRGB/P3, ICC) with Ultra HDR gain map from the linear image; optionally 16-bit TIFF.

### 10.3 Kelvin/tint white balance

No CCT mode on this phone. For RAW: compute gains from CCT + tint via the DNG matrices (exact). For
JPEG capture: `COLOR_CORRECTION_MODE_TRANSFORM_MATRIX` with gains + CCM computed from the same model;
label it "approximate" since the vendor's own AWB matrices are not exposed.

### 10.4 Tools for the RAW track

- **Quality reference:** use chart targets for absolute color and compare identical DNGs with a fixed phone RAW editor version and settings (B-34). Use darktable or RawTherapee as optional desktop reference renderers if available, not release prerequisites. A different default tone curve is not evidence of incorrect color.
- **Algorithm choice:** keep MHC as the baseline. Evaluate RCD against it on false color, zippering, fine detail and runtime before adopting it; retain the simpler path where RCD does not win. Consult papers and tool outputs first; review licence compatibility before reusing any implementation. A separate module or licence header alone does not establish compatibility.
- **Decoding:** the Android DNGs are uncompressed 16-bit CFA, so the existing reader (extended) is enough. **LibRaw** adds a native build and nothing for our own files; adopt it only if opening other cameras' RAWs becomes a goal. The Adobe DNG SDK, likewise.
- **Implementation path:** GLSL compute/fragment shaders first (the develop engine already runs GLSL with a CPU reference). Move to **Halide** or C++/NEON (or Rust) through JNI only if a stage is too slow or too awkward in GLSL, measured on the device.
- **Colour management:** the DNG matrices are the camera profile. **LittleCMS** is only needed if we embed or convert arbitrary ICC profiles; for sRGB/P3 output, fixed matrices + a stock ICC blob are enough.

---

## 11. Enhancement and AI

### 11.1 Denoising

- **Classical first, always available:** a noise-profile-driven filter in a luma/chroma space: chroma NR at larger radius (chroma noise is low-frequency), luma NR with an edge-aware guided or bilateral filter at a strength proportional to σ(x). Fast enough for the capture path.
- **AI (opt-in, editor):** NAFNet-SIDD (published, MIT, ~46 ms per 256 tile on GPU). Feed it the noise level; blend the output with the input (detail-preserving strength) and protect faces with the face mask at reduced strength.
- Never stack AI denoise on a merged photo at full strength; the merge already removed most noise.

### 11.2 Sharpening

Unsharp mask in luma only, with: amount, radius, detail (coring threshold above σ), masking (edge
mask), and halo clamp to the local 3×3 min/max plus a small margin (as `StackMerger` already does).
Output sharpening scaled to the export size. One implementation shared by preview and export.

### 11.3 Upscaling

- Conventional: Lanczos-3 with anti-ringing clamp (`Resample.kt` exists). Labelled "Enlarge".
- AI: Real-ESRGAN general v3 2× (published, BSD-3); 4× with the `wdn` weight mix (to convert). Labelled "AI detail"; original kept; faces and text get a warning; strength slider blends with Lanczos.

### 11.4 Deblur

NAFNet-GoPro (MIT, to convert). Opt-in, face-protected at reduced strength (it over-sharpens faces).

### 11.5 Portrait retouch

Unchanged from v3 (opt-in, local, non-destructive, geometry defaults to zero, original kept). Add:
`IdentityGuard` (exists) must run on every geometry tool and block results that move facial
landmarks beyond a set limit. Test on the Monk Skin Tone set, ages, facial hair, glasses, makeup.

### 11.6 AI fill / eraser

PatchMatch + Poisson (classical) and MI-GAN / LaMa (AI) exist. Requirements from v3 stand: show the
modified area, undo, mask refine, mark the file as edited with generated content (XMP
`presetcam:generated=true`; consider C2PA content credentials for exports, B-28).

### 11.7 Model rules

Keep: op-compatibility scan against LiteRT, overlap tiling, device RAM gate, measured ms/tile in the
manifest. New models enter through `ModelShortlist` only.

Change for personal use (C21): the licence gate becomes two tiers. **Redistributable**
(Apache-2.0, MIT, BSD) as today, and **personal** (weights whose terms allow private non-commercial
use, e.g. CC BY-NC, S-Lab), off by default and marked in the UI. This re-opens face restoration
(CodeFormer) as an *opt-in, labelled-generative* tool, A/B-tested against identity drift with
`IdentityGuard`. Research-only or unclear terms stay refused.

Runtime: LiteRT remains the default. A second runtime (ONNX Runtime, NCNN, MNN) is justified only
when a specific model wins the A/B (e.g. SCUNet or Restormer beating NAFNet on real S25 Ultra noise)
and cannot run on LiteRT. SCUNet's current blocker is one op (PAD v5) in its export; try re-exporting
first, which is far cheaper than a second runtime.

---

## 12. Editor

### 12.1 Exists

Light (exposure, contrast, highlights, shadows, whites, blacks), colour (temp, tint, vibrance,
saturation), colour mix (8 hues × hue/sat/lum), 3-way grading, B&W mixer, detail tools (texture,
clarity, dehaze, sharpen, noise, colour noise, vignette, grain, defringe, moiré, halation), tool masks
(brush; whole photo, faces only, all but faces), retouch, AI repair. GPU engine matched to a CPU
reference; tiled export.

In `domain/` only, not wired to a screen yet: the full local-mask engine (linear, radial, range, AI
segments: sky, vegetation, people, face/body skin, hair, water, architecture…), depth (Depth
Anything V2 Small) with `LensBlur`, and geometry (crop, upright, lens profile). Wiring these is
backlog item B-49.

### 12.2 Gaps

| Gap | Action |
|---|---|
| 8-bit source/output bitmaps (GPU intermediates are already half-float) | Accept `RGBA_F16` sources for RAW, P010 and merge outputs, and export from the half-float result. For JPEG sources this gains little (the source is 8-bit), so it is tied to B-06/B-08, not done on its own. |
| RAW input | §10. |
| Tone curve / RGB curves, texture, clarity, dehaze, vignette, grain in the editor | Check against `DevelopSettings` (only partially listed here); add what is missing with restrained defaults. |
| Edit recipe portability | Store edits as a recipe (exists: `EditStore`/`EditModel`). Also write it to XMP in exports so the photo carries its history. |
| 100 % zoom of the final render | Required for judging NR, sharpening and masks. |

---

## 13. Video

Requirements from v3 §12 stand. Additions:

- **Validation tooling:** `ffprobe` / MediaInfo on every video preset in CI-on-device (instrumented test that records 5 s and asserts the stream properties).
- **Flicker:** anti-banding AUTO plus a shutter suggestion locked to mains frequency (1/50, 1/100 under 50 Hz).
- **Log:** our flat curve is our own curve. Publish its exact definition and a `.cube` LUT to convert it to Rec.709 (B-26).
- **Editing:** AndroidX **Media3 Transformer** is the right tool for trim/crop/transcode and HLG→SDR tone mapping; adopt it when a video editor is scheduled, not before.
- **Dual recording** (concurrent [0,1]) stays *Planned* until a 10-minute test passes.

---

## 14. Technology decisions

Statuses: **In use** (keep) · **Next** (planned adoption) · **Candidate** (only through the benchmark
gate, v3 §25.5) · **Not needed now** (no current problem it solves; reconsider if one appears). Nothing
is ruled out on popularity or convenience grounds (v3 §21.2).

| Area | Choice | Status | Reason |
|---|---|---|---|
| Camera | CameraX 1.7 + Camera2 interop; direct Camera2 sessions where CameraX cannot (high-speed, P010/RAW bursts with per-frame control) | In use | Full control where needed. |
| Image algorithms | In-house Kotlin + GLSL, GPU/CPU bit-matched | In use | Tested; matches preview and export. |
| AI runtime | LiteRT 1.4 + GPU delegate | In use | Op scanning and published models built on it. |
| Other AI runtimes | ONNX Runtime, NCNN, MNN | Candidate | Only for a model that wins an A/B and cannot run on LiteRT (§11.7). |
| NPU (Hexagon, Snapdragon 8 Elite) | LiteRT Qualcomm NPU accelerator, or Qualcomm AI Engine Direct (QNN) SDK; models compiled/profiled with Qualcomm AI Hub | Next | Free official tools (check current terms when downloading). Could make today's models much faster and allow larger ones that are too slow on the GPU (B-35). |
| Face/pose/labelling | ML Kit | In use | On-device. |
| Segmentation | MediaPipe models via LiteRT | In use | Small, good hair/person masks. SAM-family (e.g. EfficientSAM/MobileSAM) is a Candidate for tap-to-select masks. |
| RAW development | Own GLSL pipeline (§10) | Next | darktable/RawTherapee as the desktop quality reference. |
| Demosaic | MHC (preview), RCD (export) | Next | AMaZE/LMMSE as Candidates if RCD loses on the resolution test. |
| Native compute | Halide, C++/NEON, Rust via JNI | Candidate | Per module, when GLSL/Kotlin is measured too slow or awkward. |
| GPU API | OpenGL ES 3 (+ compute shaders) | In use | Vulkan compute is a Candidate when profiling shows GL as the bottleneck. |
| OpenCV | — | Not needed now | Alignment, inpaint, panorama exist in-house. Candidate for dense optical flow (DIS) if tile alignment fails on moving subjects. |
| LibRaw / Adobe DNG SDK | — | Not needed now | Own DNGs are uncompressed; §10.4. |
| Colour management | Fixed matrices + stock ICC | Next | LittleCMS / OpenColorIO only if arbitrary profile conversion is needed. |
| Ultra HDR | Android `Gainmap` API (API 34+) | In use | libultrahdr not needed on API 37. |
| HEIF | `HeifWriter` (app side) | In use | HAL HEIC absent. |
| Video editing | Media3 Transformer | Candidate | When a video editor is scheduled. FFmpeg builds for offline checks/transcodes. |
| Persistence | DataStore + JSON codecs | In use | — |
| Metadata | AndroidX ExifInterface; add an XMP writer | In use / Next | Plan sidecar and edit recipes (§6.2, §12.2). |
| Offline evaluation | `ffprobe`/MediaInfo, darktable/RawTherapee, Python (`colour-science`, `lpips`), MTF Mapper | Next | Desktop-side A/B and, when needed, numbers. All free. |
| Desktop re-develop (optional) | darktable / RawTherapee / ART for RAW; chaiNNer or plain Python + PyTorch for running NAFNet, SCUNet, Restormer, Real-ESRGAN at full size on a PC GPU | Candidate | Free. For bursts kept as RAW, when the phone result is not enough (B-36). |

### 14.1 Best free choice per pipeline stage

The strongest free option known for each stage, where it runs, and what it replaces. "Best" here is
a starting hypothesis: each entry is adopted only after it wins the A/B on the test set (§17), and
the best stage-by-stage choices must also work well together. Licences marked *check* must be read
before use.

| Stage | Best free choice | Runs on | Replaces / adds | Licence |
|---|---|---|---|---|
| Burst capture | Direct Camera2 session with a RAW_SENSOR (or P010) ring buffer, zero shutter lag, per-frame `CaptureResult` + gyro samples | Phone | JPEG bursts through CameraX | Platform |
| Noise model | `SENSOR_NOISE_PROFILE` (S, O per channel) | Phone | Image-estimated noise | Platform |
| Alignment | Existing tile pyramid (HDR+-style), seeded by gyro; **DIS optical flow** (OpenCV) for local motion if tiles fail on moving subjects | Phone | — / adds | OpenCV: Apache-2.0 |
| Burst merge | HDR+ frequency-domain robust merge; reference: Tim Brooks' open Halide `hdr-plus` | Phone (Halide or GLSL) | Spatial merge on JPEGs | *check* |
| Multi-frame super-resolution | Wronski et al. kernel-regression merge; reference: the IPOL "Handheld Multi-Frame Super-Resolution" implementation | Phone (GPU) | Plain crop at 10× | *check* |
| Demosaic | **librtprocess** (RawTherapee's algorithms as a library: RCD, AMaZE, LMMSE, DCB) | Phone (native) or port to GLSL | None today | GPL-3.0 (fine for a private build) |
| RAW denoise (AI) | **PMRID** (built for mobile RAW denoising) or SID-style models on RAW | Phone (NPU/GPU) | — | *check* |
| RGB denoise (AI) | NAFNet-SIDD (have); Restormer and SCUNet as desktop/NPU challengers | Phone / PC | — | MIT / *check* / Apache-2.0 |
| Classical denoise | Noise-profiled non-local means + wavelets (as in darktable "denoise (profiled)"); BM3D on desktop | Phone / PC | — | GPL-3.0 / *check* |
| Highlight reconstruction | darktable "inpaint opposed" / "segmentation based" | Phone (port) | Soft clip only | GPL-3.0 |
| Local tone mapping | Local Laplacian filter (Halide reference app) or HDR+ synthetic-exposure fusion | Phone | Shadow lift + knee | MIT (Halide) |
| Colour management | DNG dual-illuminant matrices; **LittleCMS** for ICC | Phone | sRGB only | MIT |
| Ultra HDR output | Platform `Gainmap`; **libultrahdr** if more control is needed | Phone | — | Apache-2.0 |
| Lens correction | DNG opcodes (have); lensfun database as fallback | Phone | — | LGPL-3.0 |
| Sharpening / deconvolution | Halo-clamped unsharp mask (have); Richardson-Lucy with a measured PSF for the 5× lens | Phone | — | Own code |
| Super-resolution (single image) | Real-ESRGAN compact (have); HAT/DAT on desktop | Phone / PC | — | BSD-3 / *check* |
| Deblur | NAFNet-GoPro | Phone (NPU/GPU) | — | MIT |
| Face landmarks | **MediaPipe Face Landmarker** (478 points) | Phone | ML Kit contours for retouch | Apache-2.0 |
| Segmentation / mattes | MediaPipe (have); **EfficientSAM / SAM 2** for tap-to-select; **BiRefNet** for hair-accurate mattes | Phone (NPU) / PC | — | Apache-2.0 / Apache-2.0 / MIT |
| Inpainting | LaMa, MI-GAN (have); big-LaMa on desktop | Phone / PC | — | Apache-2.0 / MIT |
| Native image pipelines | **Halide** (one algorithm, schedules for CPU NEON / GPU) | Phone | Hand-written Kotlin loops where too slow | MIT |
| AI acceleration | LiteRT GPU (have) + **Qualcomm NPU** (QNN / AI Hub) | Phone | — | Free official |
| Video | CameraX Recorder (have), Media3 Transformer, FFmpeg for desktop checks | Phone / PC | — | Apache-2.0 / LGPL |
| Desktop reference and re-develop | darktable, RawTherapee, ART, chaiNNer, Python + PyTorch | PC | — | GPL / GPL / GPL / GPL / BSD |

Two limits that no tool removes: the 12.5 MP output cap and the closed Samsung image processor
(§4.1). The stack above works around the first with multi-frame super-resolution and replaces the
second with our own RAW pipeline. It does not unlock them.

---

## 15. Ultra HDR, HLG and output

- **Ultra HDR rule (real):** available when the active stream supports JPEG_R (ultra-wide, logical camera) **and** the look path does not require the GPU colour stage in the capture session, unless `looksKeepUltraHdr` applies the look after capture and keeps the gain map. In every other case the planner says "standard JPEG" and why.
- Gain-map photos are validated on an HDR display and an SDR display; SDR base must look correct alone.
- Merged photos (Smart/Night/HDR) write a gain map from `HighlightGainMap`. Target: compute it from the linear merge (§9.3) so the HDR rendition carries real recovered highlights.
- HLG10 video: opt-in; metadata checked with `ffprobe` (`color_transfer=arib-std-b67`, `color_primaries=bt2020`). Never labelled HDR10/HDR10+.
- *Planned* (stay hidden or marked Planned until tests pass): AEB 3/5/7, app-side 10-bit HEIF, P010 GPU path, Display P3 pipeline, dual recording.

---

## 16. Performance, reliability and data integrity

### 16.1 Starting goals on the reference device (profile first; none is claimed as achieved)

| Metric | Target |
|---|---|
| Viewfinder | ≥ 30 fps with look + histogram; no frame > 50 ms over a 60 s run |
| Shutter lag (single, Quality) | ≤ 300 ms press-to-capture; ≤ 150 ms in Speed priority |
| Shot-to-shot (single) | ≤ 500 ms |
| Smart photo (4 frames) | merged and saved ≤ 2.5 s |
| Night stack (8 handheld) | ≤ 5 s after the last frame |
| Editor slider | preview update ≤ 50 ms at screen resolution |
| Full-res export (12.5 MP, no AI) | ≤ 2 s |
| AI denoise (12.5 MP, GPU) | measured and shown as an estimate before running (manifest ms/tile exists) |
| Peak memory | no OOM at 12.5 MP with any merge mode; file-backed frames for long bursts (exists) |

### 16.2 Reliability rules

- Keep a usable reference frame recoverable before heavy processing starts. Test that a kill during merge leaves a recoverable image without a corrupt or duplicate gallery entry. A clean gallery with no saved image checks integrity, not recovery.
- Merges run in a foreground-safe job that survives leaving the camera screen; progress is visible.
- Low storage: check before a burst or video; refuse with the reason.
- Thermal: `PowerPolicy` reduces frame counts and AI use under thermal status ≥ SEVERE; the UI says so.
- Cancelling an edit or export frees GPU and bitmap memory (test with LeakCanary in debug).
- Camera and GL resources are released on pause; resume restores the preset state (exists: `SessionStateRepository`).

### 16.3 Data safety (v3 §15.2, kept)

Never overwrite an original without an explicit action. Write to a pending MediaStore entry
(`IS_PENDING`) and finalise only after the file is complete and decodes. No duplicate or half-written
gallery entries after a crash. Imports are validated before the library changes.

---

## 17. Verification (lean, per v3 §21.3 and §26.4)

**Default loop for any image change:** same frozen input → old vs new → look at fit-to-screen and
100 % → check the intended gain and the likely side effect → keep it only if visibly better.

| Change type | Minimum check |
|---|---|
| UI / config | Build; open the screen; apply the preset. |
| Capture request | One real capture: lens, exposure, size, EXIF in the saved file. |
| Image processing | A/B on 5–10 frozen real photos (faces, foliage, fabric, night, high contrast). |
| RAW / HDR / burst / AI / GPU | Same A/B plus format-specific file validation in an independent reader. For release gates, repeat captures at a controlled baseline and under warm conditions; log sample count, median and tail latency, Java heap/PSS, fallback and file integrity. Count timeouts separately rather than dropping them from the results. |
| Preset schema / migration | Old exports load; new save round-trips; bad file refused without damage. |
| Video | One real clip: `ffprobe` (size, fps, codec, transfer) and playback. |

**Keep what already exists and runs by itself:** the CI unit tests and the image-quality regression
floors ([IMAGE_QUALITY_TESTING.md](IMAGE_QUALITY_TESTING.md)) cost nothing per change and protect the
merges; floors only move up. Add an automated test only when it protects something that has broken
before or is hard to check by eye (codec migrations, the skin rule B-04, extract fields).

**Frozen test set:** a folder of ~20 real S25 Ultra captures (JPEG + DNG) covering v3 §16.1's scene
list (skin tones under warm/cool/mixed light, backlight, night neon, tripod night, moving subject,
hair/fabric/foliage, architecture, moon, front-camera low light). Every A/B uses it, so results are
comparable over time.

**Numbers only when the eye can't decide:** ΔE2000 on a ColorChecker for colour, MTF Mapper on a
slanted edge for sharpness, SNR on a grey patch for noise, LPIPS for AI model swaps. No single metric
overrides a clearly worse-looking photo.

**Diagnostic tools:** start with on-device stage timings and Android heap/PSS samples; use Perfetto
when scheduling, GC or buffer lifetimes need a trace. Use an XMP-aware parser for the exact saved
JPEG, a DNG tag reader for lens/RAW metadata, and `ffprobe` for video stream properties. These are
validation tools, not new runtime dependencies.

Record the outcome on the backlog item (state, build hash, input set, what was looked at).

---

## 18. Backlog

Priority: **P0** = blocks "professional" quality or misleads users; **P1** = large quality gain;
**P2** = completeness; **P3** = later.

| ID | Pri | Item | Acceptance | State now |
|---|---|---|---|---|
| B-01 | P0 | Adopt this document; retire v3 | Linked from README | — |
| B-02 | P0 | Pin reference builds by commit + APK SHA-256 in every extract | Extract contains both | Unknown |
| B-03 | P0 | Extract reports each look recipe's LUT `skin` value (and the shader value, labelled) | Extract test asserts the field per look | Connected (bug) |
| B-04 | P0 | Skin-rule test + Monk-scale measurement per look | Every hue-shifting look ≥ 0.8 or on an explained allow-list; hue shift ≤ 5° measured | Connected |
| B-05 | P1 | 16-bit source/output path for the develop engine (GPU intermediates already half-float), used by RAW and P010 inputs | A P010 or RAW source pushed +2 EV with a strong curve shows no banding that the 8-bit path shows | Partial (GPU half-float) |
| B-06 | P1 | Compare P010, YUV and RAW burst inputs for Smart/Night | Repeat with production preview and required lens/mode; beat JPEG at matched output size on chart detail/noise without worse motion artifacts, and meet the memory and latency budget | Partial (N07, `c0aff3e`): one isolated camera-0 run, eight frames per format at 4080×3060; P010 21.0 fps, YUV 21.1, RAW 23.9. Repeatability and production pipeline unverified |
| B-07 | P1 | Verify the merged Night RAW DNG | Exact capture is confirmed as Tripod Night RAW and logs a successful merge, not a single-frame fallback. Independent decode succeeds; metadata is preserved; repeated flat patches show lower noise than frame 1 developed the same way | Connected; N13 evidence inconclusive |
| B-08 | P1 | RAW developer (§10.2) | On a controlled chart capture, mean neutral-patch ΔE2000 ≤ 3 against chart references after matching exposure and white balance; inspect false colour and zippering on a resolution chart. Compare the same DNG with the fixed B-34 reference render | Stage 1 connected behind a lab switch: MHC demosaic, dual-illuminant colour and 8-bit sRGB output. Device A/B pending; lens shading, high-precision editor input (B-05) and any demosaic upgrade must be verified independently |
| B-09 | P0 | Resolve RAW-per-lens conflict (C4) | Verify each pill's DNG and active sensor evidence; UI discloses fallback before capture | `331dd56`: 5× DNG focal length differs from main; 3× still fell back to main. `939ae2f` unverified (N27/C03) |
| B-10 | P1 | Drive merge weights and NR with a calibrated noise model | Measure residual σ across flat patches at multiple exposure levels; compare against the 20% tolerance in the correct input domain | RAW uses the DNG `NoiseProfile` as a floor; processed input needs separate calibration |
| B-11 | P0 | Plan read-back and embedded JPEG XMP | Parsed PresetCam namespace on eligible plain JPEG; existing metadata and auxiliary images remain valid; unsupported containers have a correlated log entry. Distinguish preview-derived estimates from still-capture metadata | Connected; device failure on `331dd56` (N09). Existing XMP is skipped by the current writer; cause of the tested omission is not established |
| B-12 | P2 | Bind-time fps fallback raises the `FpsFallback` warning (status line already shows the real rate) | Forced bind failure shows "records 30 fps" before recording | Connected (log + status line) |
| B-13 | P1 | HDR by underexposed burst + local tone map | Halved clipped area vs bracket fusion at equal or lower ghosting | — |
| B-14 | P1 | Highlight-priority metering from preview histogram | Stage/neon scenes: clipped highlights ≤ 0.5 % | Connected for auto-exposure night photo presets (`HighlightPriority`, ⅓-stop steps to −2 EV with hysteresis; needs the live histogram on). Not for Concert: its shutter priority resolves to fixed sensor values, so it keeps its −⅔ EV design. Unit tested; device check pending |
| B-15 | P0 | Rename look "Flat (log)" → "Flat" | Label changed, id kept | — |
| B-16 | P1 | Moon validation on real captures | Crater highlights ≤ 0.1 % clipped; sharp at 10× on tripod | Connected |
| B-17 | P1 | Pre-shot visibility of blocking trade-offs (lens, Ultra HDR, crop) | Shown in viewfinder, not only info sheet | Met (checked 2026-12-21): result risks show in full in the viewfinder's limits card; lens, Ultra HDR, crop and fps trade-offs show as the viewfinder warning chip (tap for all) |
| B-18 | P1 | Classical NR with luma/chroma split for capture path | Texture retention ≥ current on dead-leaves at equal SNR | Partial (checked 2026-12-21): the editor has separate luma (Noise) and chroma (Colour noise) tools; captures use the camera's adaptive NR modes (`DetailTuner`). An own capture-path NR only makes sense on un-NR'd input, so it moves with B-06 (P010 bursts with vendor NR minimal) |
| B-19 | P1 | Resolution-aware output sharpening with halo clamp | No halo > 2 % overshoot on the edge chart | Met by the existing design (checked 2026-12-21): `CaptureFinish` sharpens luma only in two bands (~1 px, ~2 px), cores detail below the measured noise, lowers the amount with noise, protects skin, and clamps to the 3×3 range plus a small overshoot. Output is always full size, so no resize-dependent step is needed. Edge-chart check pending on device |
| B-20 | P2 | Kelvin/tint WB (RAW exact, JPEG approximate, labelled) | Grey card within ±150 K of set value (RAW) | RAW maths implemented (`RawDevelop.neutralFor`: Planckian locus → XYZ → camera ColorMatrix at that temperature; unit tested). Not yet reachable from the editor UI; the JPEG capture path stays on the camera's AWB presets |
| B-21 | P2 | Focus calibration state shown; zone focus labelled approximate when uncalibrated | Label present | Unknown |
| B-22 | P1 | `abiFilters += "arm64-v8a"`; list remaining APK contents (dex count, ML Kit/MediaPipe assets) | APK size before/after recorded; app still opens, captures, runs AI denoise | Configured (4 ABIs) |
| B-23 | P2 | Display P3 capture and export with ICC | P3 patches outside sRGB preserved on a P3 display | — |
| B-24 | P2 | Temporally stable grain for video looks | No flicker in a static-scene 10 s clip (frame-difference metric) | Met by the existing design (checked 2026-12-21): grain is luminance-only, sized per output short side, midtone-weighted, with a constant per-frame mean; a new pattern each frame is how film grain behaves. Re-open only if a clip shows flicker |
| B-25 | P2 | NAFNet-GoPro deblur, Real-ESRGAN 4× conversion | Pass op scan; LPIPS improvement on the blur/SR test set | Shortlisted |
| B-26 | P2 | Publish flat curve definition + `.cube` | Round trip flat→709 matches the standard render within ΔE 2 | Connected: `CubeLut`, Settings → "Save Flat to standard LUT"; round-trip unit test |
| B-27 | P2 | README counts and status updated (51 presets, 20 looks, v0.14) | README matches source | — |
| B-28 | P3 | Generated-content marking (XMP flag only; no C2PA for a personal build) | Edited/generated exports carry the flag | Connected: `EditProvenance` + `JpegXmp` in editor saves; unit tested |
| B-29 | P1 | Multi-frame super-resolution from hand-shake bursts (Wronski et al. 2019): 2× output at 1×, and 10× from the 5× lens instead of a plain crop | Visibly more real detail than the single frame upscaled with Lanczos on the test set; no invented texture, no ghosts | Stage 1 connected behind a lab switch (Settings → "Smart photo super-resolution"): Smart photo's 4 JPEG frames splatted onto a grid up to 25 MP (1.4× linear at 12.5 MP), full-resolution tile alignment, neighbourhood-range robustness against ghosts, strip processing. Unit tested (beats a bilinear upscale on aliasing-prone detail; a moved subject does not ghost). Next: RAW/P010 input (B-06/B-08), anisotropic kernels, the 10× case; device A/B pending |
| B-30 | P3 | Media3 Transformer video editor | Trim/crop/HLG→SDR export validated with `ffprobe` | — |
| B-31 | P0 | Freeze the ~20-photo real test set (JPEG + DNG, v3 §16.1 scenes) | Folder exists; every later A/B uses it | — |
| B-32 | P2 | Personal-use licence tier for models (C21) | Off by default; tier shown in the UI; research-only still refused | Connected: `PersonalLicence`, switch in the AI models sheet; unit tested |
| B-33 | P2 | Re-export SCUNet without PAD v5; A/B against NAFNet | Loads on LiteRT GPU; keep the winner on the test set | Rejected (export) |
| B-34 | P1 | RAW reference on the phone: develop the test-set DNGs in a free Android RAW editor (e.g. Snapseed RAW, or the platform decoder) and keep them as B-08's baseline. The PC is for coding only (2026-12-21), so darktable/RawTherapee are used as algorithm sources, not as tools to run | Reference JPEGs stored next to the inputs | — |
| B-35 | P1 | NPU path: run NAFNet (then larger denoise/SR models) on the Hexagon NPU via the LiteRT Qualcomm accelerator or QNN; compare with the GPU | Same output as the GPU path (A/B), time per 12.5 MP photo recorded; larger model adopted only if it wins the A/B | — |
| B-36 | P2 | "Keep the burst" option and **re-develop on the phone** later (when charging/idle) at full strength: heavier merge, AI denoise at full size. No PC step (the PC is for coding only) | Re-developed result compared with the capture-time result on the test set | Keeping connected (lab switch "Keep RAW bursts": every Night RAW frame's DNG saved to Pictures/PresetCam/Bursts/<time>/) and Camera Lab → "Re-merge a kept burst" (RawMerge with the noise-model floor, saved as a new DNG). Device check pending |
| B-49 | P1 | Wire the domain-only editor features into the editor: local masks (linear, radial, range, AI segments) with develop settings per mask, crop/upright/lens profile, depth + lens blur | Each reachable from the editor and saved in the edit recipe; existing edits still load | Stage 1 connected: every Light, Colour and Detail tool has an area picker (whole photo, top/sky, bottom/ground, centre, edges, shadows, midtones, highlights) drawn by the mask engine and saved in the step; unit tested. Open: AI segments (needs a segmentation model runner), free-form gradient/radial handles, crop/upright/lens profile, depth + lens blur |
| B-37…B-48 | P1/P2 | Advanced processing, §9.4 (B-37…B-40 P1, the rest P2) | Each wins its A/B before becoming a default | B-45 Defringe, B-46 Moiré and B-48 Halation: connected as editor Detail tools, unit tested. B-47 Dehaze: already existed (dark-channel prior with guided-filter transmission, checked 2026-12-21). Partly existing: B-38 (editor Auto white balance from near-grey areas, skin and clipped areas left out; no FFCC model, capture keeps the camera's AWB), B-44 (Astro: up to 64 frames aligned and averaged; no separate sky/foreground alignment yet). Depend on B-49: B-37 (region-aware rendering needs the segment masks wired) and B-41 (Depth Anything V2 Small and `LensBlur` exist in domain). Open: B-39, B-40, B-42, B-43 |

### 18.1 v3 backlog mapping

| v3 ID | v3 item | Here | Note |
|---|---|---|---|
| P0-01 | Moon exposure | B-16 | Cause known (C1); reproduce on device to close, don't "fix" the exposure. |
| P0-02 | Truthful preset application | B-11, B-12, B-17 | Planner already resolves and warns; add read-back and pre-shot visibility. |
| P0-03 | Skin protection trace | B-03, B-04 | Traced (C2); extract fix + rule test. |
| P0-04 | RAW integrity | B-09, B-07, B-08 | Verify capture and merge on-device; the lab developer exists but does not yet preserve precision into the editor. |
| P0-05 | Video output | B-12 + §7.1 item 6 | |
| P0-06 | Multi-frame integrity | §9.5, B-06 | CI floors exist; best-single-frame fallback to add. |
| P1-01 | Reference RAW/colour pipeline | B-05, B-08, B-34 | |
| P1-02 | Lens-aware processing | §10.2 steps 3 and 8, §7.2 #11 | |
| P1-03 | Subject-aware exposure/focus | B-14, §4.2, B-21 | |
| P1-04 | Neutral colour and skin baseline | B-04, §8.2 "True tone" | |
| P1-05 | Preset naming/intent | B-15, C13 | |
| P2-01 | Advanced denoising | B-10, B-18, B-33 | NAFNet already shipped. |
| P2-02 | Super-resolution | B-25, B-29 | Single-image AI and multi-frame SR kept distinct. |
| P2-03 | Portrait retouching | §11.5 | Exists; identity guard rule added. |
| P2-04 | Object removal / AI fill | §11.6, B-28 | Exists (PatchMatch, MI-GAN, LaMa). |
| P2-05 | HDR/night/RAW burst | B-06, B-13, B-29 | |

### 18.2 Execution order

1. Pin the installed build (B-02/S02), repair and smoke-test the harness, then rerun F04/N26, B-09, B-11, and B-07/B-36. Use targeted runs before repeating all presets. Freeze the B-31 test set in parallel.
2. Close the reproduced capture/metadata defects and confirm the required fallback behavior. Keep diagnostics and label corrections (B-03/B-04/B-15) separate from output changes.
3. Compare P010, RAW and JPEG at matched conditions (B-06/B-10). Extend the existing B-08 developer and preserve precision at the B-05 editor boundary only where the measured output improves; use B-34's phone reference.
4. Gate B-13 HDR and B-29 super-resolution on reliable capture and a real-scene win over the best single frame at matched output size.
5. B-35 NPU path (independent; can start any time after B-31).
6. Everything else by expected visible gain (v3 §27.5: order is a default, not a lock).

Each task, when started, is written in the v3 §26.3 format (ID, evidence state, current behaviour,
problem, expected behaviour, scope, constraints, candidate approach, acceptance, verification,
regression notes). "Investigation required" when the behaviour is not yet reproduced.

---

## 19. Non-regression rules

1. No item is rebuilt from scratch when a working implementation exists (§3); it is extended behind the same interface, and its existing tests keep passing.
2. Built-in preset ids, codec versions and export formats stay readable forever; every format change ships with a migration test using real exported files.
3. The GPU path and the CPU reference must stay bit-matched (`DevelopSelfCheck`); a change to one changes both.
4. Image-quality CI floors only move up. Lowering a floor needs a written reason in the commit.
5. Every new model goes through `ModelShortlist` (licence tier, op scan, ms/tile, RAM gate).
6. Every user-visible claim (labels, warnings, mode names) is checked against §4.1 limits and the evidence state of the feature behind it.
7. A new algorithm ships opt-in next to the known-good path until it wins the A/B; then it becomes the default and the old path stays as fallback for one release.
8. No global preset or rendering change to fix a problem in one preset or one lens.
9. A successful build is not a result. Report what was actually checked, on which input.

### 19.1 Execution contract (v3 §26, condensed; binding for people and coding agents)

Read the relevant source first and explain the existing flow before changing it. Make the smallest
change that fixes the stated problem, inside the existing architecture. Check downstream callers
before touching shared models. No broad rewrites, speculative cleanup or dependency/build changes
outside the task. Never push, publish or change remotes without an explicit request. Separate what
was done from what is recommended, and stop and ask when the task needs a product decision.

---

## 20. References

Platform: CameraX and Camera2 interop (developer.android.com/media/camera/camerax), Camera2
`CaptureResult.SENSOR_NOISE_PROFILE` and `DngCreator`, Ultra HDR / `Gainmap`
(developer.android.com/media/platform/hdr-image-format), Media3 Transformer, LiteRT
(ai.google.dev/edge/litert).

Algorithms:

- Hasinoff et al., *Burst photography for high dynamic range and low-light imaging on mobile cameras* (HDR+), SIGGRAPH Asia 2016.
- Liba et al., *Handheld mobile photography in very low light* (Night Sight), SIGGRAPH Asia 2019.
- Wronski et al., *Handheld multi-frame super-resolution*, SIGGRAPH 2019.
- Mertens, Kautz, Van Reeth, *Exposure fusion*, Pacific Graphics 2007.
- Paris, Hasinoff, Kautz, *Local Laplacian filters*, SIGGRAPH 2011; Aubry et al., *Fast local Laplacian filters*, ToG 2014.
- Malvar, He, Cutler, *High-quality linear interpolation for demosaicing of Bayer-patterned color images*, ICASSP 2004.
- Sanz (L. Sanz Rodríguez), RCD demosaicing (RawTherapee / darktable source).
- Adobe *DNG Specification* 1.6/1.7 (colour matrices, opcode lists, NoiseProfile).
- Chen et al., *NAFNet: Simple baselines for image restoration*, ECCV 2022.
- Wang et al., *Real-ESRGAN*, ICCVW 2021.

Reference tools: darktable, RawTherapee, MTF Mapper, `colour-science` (Python), `lpips`, FFmpeg/`ffprobe`, MediaInfo.

---

## 21. Acceptance standard (v3 §22, kept)

PresetCam is "professional" not because of 51 presets, 20 looks or its class names, but when:
settings match real camera behaviour; the lens in use is known and respected; exposure and focus are
reliable for the subject; RAW is preserved **and developed** correctly; merges don't ghost; skin and
neutrals stay believable; denoising keeps texture; sharpening has no halos; AI never passes off
invented detail as real; editing is non-destructive; video files match their mode; unsupported
combinations are stated plainly; and the app survives heat, low storage and interruption.

**Photographic quality first, capture and data correctness always, feature count last.**
