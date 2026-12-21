# PresetCam fix plan (from the device test round of 21–22 Dec 2026)

Source: `docs/test-cases.csv` / `docs/TEST_TABLE.md` after the full phone round on build **64fc83c**
(Galaxy S25 Ultra, rear and front). Register at the time of writing: 29 Pass, 178 Partial, 38 Fail,
6 Blocked, 3 Skipped.

This plan groups every failure and every defect hidden inside a Partial by **root cause**, states how
sure we are of that cause, and gives for each: the fix, the unit test that locks it, and the device
test that proves it. Nothing here is fixed yet unless marked *written*.

Cause confidence:
- **Confirmed**: seen in code and in the logs or files.
- **Strong**: code path matches the symptom; one log line still needed.
- **Open**: symptom is clear, cause needs instrumentation first.

---

## 0. What the saved data shows (analysis of 22 Dec)

Data analysed: the app's five diagnostic files (`events.log`, `events.1.log`, `errors.log`,
`errors.1.log`, `crashes.txt`; 18–22 Dec), 434 photos/DNGs and the Samsung comparison shots, all copied
to `C:\Users\salahhou.LS\PresetCamEvidence`. Each finding below changed or confirmed the plan.

| # | Finding from the data | Numbers | Effect on the plan |
|---|---|---|---|
| D1 | **Two app crashes**, both out of memory: one in the editor's portrait tools (`RetouchEngine.skinMask`, 29 MB), one that exhausted the whole heap during drawing | crashes.txt 21 Dec 15:39 and 16:53 | R1 widened: memory is an app-wide problem, not only merges |
| D2 | Out-of-memory errors come from **three code paths**: finishing (`StackTone`) 20×, merging (`StackMerger.prepare`) 2×, face retouch (`RetouchEngine`) 1× + the crash | 23 OOMs, 45.8–47.6 MB = one 12.5 MP float plane; 11.9 MB = half-res plane | R1 fix must cover all three, not only finishing |
| D3 | **Manual exposure still capture hangs**: "frames in 54091 ms"; the file appeared only when the tester went back to Auto, so it was exposed by auto (ISO 476, 1/45) | one read-back mismatch, the only one in 2 days | R4a cause changed: the capture waits for auto-exposure that is switched off |
| D4 | **Slowest-shutter limit ignored when the ISO cap also applies**: `Auto ISO limit: ISO 343→200, shutter 29.99 ms kept (−0.78 EV)` with 1/125 s set | `BracketPlanner.limitAutoIso` clamps to `max(slowest, metered)` | R4b confirmed in code; one-line fix |
| D5 | **Heat guard fires with no heat**: 51 transitions; SAVING 19× at thermal status 0; COOLING at status 1; the phone never reached status 2 all day | headroom at status 0: 0.62–0.86 (avg 0.74); status 1: 0.76–0.91 (avg 0.83) | R17 thresholds set from data: status-driven, headroom only ≥ 0.95 sustained |
| D6 | **5x lens refusals are a timing race**: both happened right after a rebind while the old session was still closing (one with CAMERA_IN_USE); the same 5x bind works at other times; once refused, the configuration is never tried again | 2 refusals, 4 fallbacks "without lens lock 7" | New **R20**: transient refusals treated as permanent |
| D7 | **Video logs the request, not the result**: bind says `q=FHD@60`, the file is 30 fps; no log of what the recorder chose | all video binds | R5 must start by logging the real size and fps |
| D8 | **Long recordings stopped at ~305 s both times**; no stop reason is logged; no duration cap in the code; screen is kept on | 20:44:00 → 20:49:06 | R18: log every stop source first |
| D9 | **Hold-burst ended 0.9 s after it started**, while the first photo was still being captured: the burst's first `capture()` was refused | 20:31:30.566 capture, 20:31:31.456 "0 photos", 20:31:31.683 saved | R11 confirmed (timing) |
| D10 | **Read-back is not missing**: Selfie beauty logged it 13 s after the shot because face retouch took **11 s** at 4000x3000; the P05 retry was killed by the test script's force-stop at frame 8 of 16 | 00:09:57 → 00:10:11; "App start" at 23:53:32 | R12 withdrawn (test harness); new **R21** retouch speed |
| D11 | **Settings Extract writes `"showLevel": null`** and the app's own import rejects that file as damaged | errors 19 Dec, 2× | New **R22** (re-check on the current build) |
| D12 | "Adaptive detail not applied" (63×) is always `OperationCanceledException: updated with new options` — a superseded request, not a failure | 63/63 | R14: log as an event, not an error |
| D13 | "Use case combination rejected" 9× on 21 Dec (17:36–17:37) and "Slow-motion session rejected at 240 fps" 9× (CameraX lists no high-speed quality; the Camera2 path then takes over) | the matching events were rotated out of the log | R6/R14: keep, re-measure with logging |

---

## 1. Summary: root causes behind the 38 failures and the defects found inside Partials

| # | Root cause | Tests it explains | Severity | Confidence | Fix state |
|---|---|---|---|---|---|
| R1 | Out of memory in three paths (finishing, merging, face retouch) + 2 app crashes | F04 F05 F09 M02 M06 C01 P49 P50 N02 N13 M08, editor crash | P0 | Confirmed (D1, D2) | finishing written (9f1c406); merging and retouch not written |
| R2 | Editor hides the tab tools behind the develop sliders | N16 N17 N18 N19 (E06 remark) | P0 | Confirmed | written (59c4825), not installed |
| R3 | Locked 3x lens refused for RAW: asked a size it does not stream | C03 N27 | P0 | Strong | partly written (939ae2f, cd6c89f logs the size) |
| R4 | R4a manual still hangs 54 s until Auto returns; R4b slowest-shutter clamp bug | C07 ST23 | P1 | Confirmed (D3, D4) | not written |
| R5 | Video label and saved file disagree; no fallback warning | V01 V10 N11 P08 | P0 | Open | not written |
| R6 | Slow motion encodes too few frames | V04 | P1 | Open | not written |
| R7 | Refused bind drops the lens lock before Ultra HDR; Ultra HDR promise wrong | C04 | P1 | Confirmed | not written |
| R8 | Megapixel choice falls back to 1920x1440 | C06 ST17 | P2 | Strong | not written |
| R9 | Capture sent while the camera is still reopening | P05 (earlier run) | P1 | Confirmed | written, **uncommitted** |
| R10 | Front camera exposes no accessibility tree | C14 (and blocked automation) | P1 | Open | not written |
| R11 | Hold-for-burst ends after 0 photos | ST19 | P2 | Strong | not written |
| R12 | ~~Read-back missing~~ withdrawn: logged late (retouch 11 s) / killed by the test script | P05 P22 | — | Rejected (D10) | none |
| R13 | Looks move skin hue/chroma beyond the clamp | L21 (L22) | P1 | Open (measurement vs real output) | not written |
| R14 | Smaller defects: one-file re-merge silent, focus enhancer never lights, motion photo has no pre-roll, error-log noise | N15 C18 ST32 N26 | P2 | mixed | not written |
| R15 | DNG edits exported sideways on the platform decoder path | N05 | P1 | Confirmed (output) | not written |
| R16 | Looks clip highlights / crush shadows; 5x darker and oversaturated | L03 L04 L12 L18 L19 Q18 | P1 | Confirmed (sampled files) | not written |
| R17 | Heat guard warns at normal temperature and flaps | R04, most presets' warnings | P2 | Confirmed | not written |
| R18 | Long recordings stop early on a phantom release | V09 | P1 | Open | not written |
| R19 | Works, but the core claim is unproven (needs real scene/person) | G02 G08–G21 C12 K06 ST33 ST34 V03 C08 | — | — | test only |
| R20 | A transient camera refusal (rebind race, CAMERA_IN_USE) is remembered as permanent; the lens lock is lost for the session | C04 5x, P07/P45 fallbacks | P1 | Confirmed (D6) | not written |
| R21 | Face retouch takes 11 s on a 12 MP photo | P22, G-tools | P2 | Confirmed (D10) | not written |
| R22 | Settings Extract writes `null` for a boolean and its own import rejects it | K05 N23 | P2 | Confirmed on 19 Dec build (D11) | re-check, then fix |

**Corrections from the data:** R1 covers three code paths and two app crashes (D1, D2). R4 splits into
R4a, where a manual still capture hangs until Auto returns (D3), and R4b, the slowest-shutter clamp bug
(D4). R12 is withdrawn: the read-back was logged late (D10), not missed.

Not app bugs, fixed in the test scripts (already done): video presets P26–P31, P41–P43 tapped the
"Recording 00:05" timer instead of Stop (label pattern), Panorama left selected, presets hidden from the
strip, P12/P37/P50 selected the wrong preset during a strip fling. These must be re-run, not fixed.

---

## 2. Root causes in detail

### R1 — Multi-frame finishing runs out of memory (P0)

**Evidence.** `OutOfMemoryError: Failed to allocate 49939216 bytes` (one 12.5 MP float plane) in
`Raster.boxBlur ← StackTone.sharpen ← StackMerger.result`, 15 times in `errors.log`; also 12484816-byte
failures (a half-resolution plane). Every Smart, Night stack, Long exposure and Astro merge fell back to
one frame. After 6ce5585 the failure moved from the second blur to the first: the peak was still too high.

**Cause.** At finishing time the heap holds r, g, b (3 × 50 MB) + luma + out (2 × 50 MB) + the reference
ARGB frame (50 MB, kept alive by a local in `StackPipeline.stack`) + merger half-res planes, and sharpen
then allocated four more full planes (fine, medium, min, max) plus a temp per blur.

**Fix (written, 9f1c406).** Sharpen runs in 256-row strips with a 3-row halo (bit-identical result,
filter planes of about 4 MB); the merger no longer keeps the reference frame.

**Data (D1, D2).** 23 out-of-memory errors in three paths, plus two app crashes:
finishing `StackTone` 20×, merging `StackMerger.prepare` 2× (11.9 MB, while the next frame is prefetched),
face retouch `RetouchEngine.removeBlemishes` / `skinMask` 1× + one crash in the editor's portrait tools.

**Still to do.**
0. `StackMerger.prepare`: turn the prefetch off when free heap is below 3 planes; `RetouchEngine`: build the
   skin mask and blemish blur at half resolution or in strips (also R21); the editor's portrait render must
   catch OOM and fall back to a smaller working size instead of crashing.
1. Give every multi-frame engine a memory budget computed before it starts
   (`planes × width × height × 4 bytes` vs `Runtime.maxMemory() − used`), and pick strip processing or a
   lower working scale when it does not fit, instead of discovering it by OOM.
2. Apply the same strip treatment to `liftShadows` (guided filter allocates several planes) and to the
   Long exposure / Astro / Light trails mergers (M06 failed on the same 49.9 MB allocation).
3. Log `peak heap` per merge (Debug.getNativeHeapAllocatedSize + Runtime) in the SMART/NIGHT timing line
   so F09 is measured, not inferred.
4. When a fallback still happens, say so on screen ("Saved one frame: not enough memory") — M08 remark.

**Unit tests.** Strip sharpen equals whole-plane sharpen to 1e-6 on random planes and on plane heights
that are not multiples of the strip; budget function chooses strips for 12.5 MP at 512 MB.

**Device tests.** F04 (Smart ≤ 25 s, no OOM), F05, M02, M06, C01 Auto, P49, P50, F09 (peak logged
< 450 MB), N02 with a valid normal reference.

### R2 — Editor tools unreachable (P0)

**Evidence.** On Light/Colour/Effects/Detail the screen shows only `DevelopPanel`; `ToolPicker` (which
holds Defringe, Moiré, Halation and the area-capable tools) was only shown on Portrait and AI.
`AreaChips` exist but appear only inside an open tool.

**Fix (written, 59c4825).** Show the tab's tool row under the sliders.

**Still to do.** Make the UI say which control is global (slider) and which is a local tool with an
area, so "Exposure" on the slider and "Exposure" in the tool row are not confused (label the row
"Local tools"). Add a Compose UI test that each `EditTool` with `group = LIGHT|COLOR|DETAIL|EFFECTS`
is reachable from its tab.

**Device tests.** N16 (all 8 areas, persistence, old edit files still open), N17, N18, N19, E06.

### R3 — 3x lens refused for RAW (P0)

**Evidence.** `Bound PHOTO fmt=RAW_JPEG lens=6 … photo=4080x3060` → `STREAM_CONFIG` → fallback without lens
lock → DNG focal 6.3 mm (lens 5). The 3x lens's own map lists RAW 4000x3000. JPEG-only 3x now binds
(P47 saved 4000x3000), so lens locking itself works.

**Cause (strong).** With RAW+JPEG, CameraX sizes the RAW stream from the logical camera's list
(4080x3060), which lens 6 cannot stream. The selector size added in 331dd56/939ae2f either does not reach
the RAW stream or the lens cache is empty at bind time. cd6c89f logs `asked=` and `lensCache=` to tell
which.

**Fix.**
1. Install cd6c89f, shoot 3x RAW once, read the log line.
2. If `asked=largest` → the lens cache is not ready at bind: fill it before the first bind.
3. If `asked=4000x3000` but still refused → CameraX ignores the selector for RAW: set the RAW size through
   `Camera2Interop` stream configuration, or for a locked lens bind RAW-only + take the JPEG from the
   processed DNG (the own RAW developer already exists), or bind the physical camera id directly.
4. Never fall back silently to another lens for a RAW preset: if the lens cannot do RAW, warn before the
   shot ("3x lens: JPEG only") instead of saving a 1x DNG.

**Device tests.** N27 (2.2 / 6.3 / 18.6-ish focal for 0.6/1/3/5x, 3x must not be 6.3), C03.

### R4 — Manual exposure lost before the still (P1)

**Evidence.** Pro: planned ISO 250 1/400 → EXIF ISO 476 ~1/45; read-back reported the mismatch.
autoSlowestShutter=1/125 → saved ~1/33.

**Data (D3, D4) — this replaces the first hypothesis below.**
- **R4a:** the manual still did not take wrong values; it *hung* for 54 s and completed only when the
  tester switched back to Auto. CameraX's still sequence runs an auto-exposure precapture and waits for
  AE to converge, which never happens with `AE_MODE_OFF`. Fix: for a manual plan, skip the AE precapture
  (`CAPTURE_MODE_MINIMIZE_LATENCY` + flash off, and the Camera2 interop `CONTROL_AE_MODE_OFF` with the
  manual values on the still request itself). Also add a 3 s watchdog that logs and cancels a capture
  stuck waiting for 3A, instead of finishing later with other settings.
- **R4b:** `BracketPlanner.limitAutoIso`, branch `metered.iso > isoCap`, clamps the shutter to
  `max(slowest, metered.shutterNanos)`, so a slow metered shutter survives the 1/125 s limit. Fix: clamp
  to `slowest`, let ISO rise to the cap, and put any remainder into darker exposure (with the note).
  Unit test: metered ISO 343 / 30 ms, cap 200, slowest 8 ms → 8 ms, ISO 200, −1.9 EV note.

**First hypothesis (kept as a secondary risk).** Manual values go in with `setCaptureRequestOptions` (replace-all) in the session
options. Two other paths also replace all options: the metering-override restore
(`setCaptureRequestOptions(liveOptions)`) and "Restore session options" after a burst. `liveOptions` is
only updated after the await returns, so an override restore in that window re-applies the previous
**auto** set. The log shows frequent "Camera2 options superseded", i.e. overlapping replace-all calls.
For ST23 the slowest-shutter limit is only a planner value; nothing enforces it when AE is on.

**Fix.**
1. Keep one source of truth for session options; set `liveOptions` **before** issuing the request, and
   serialise all replace-all calls through one mutex/channel.
2. Use `addCaptureRequestOptions` for every partial change (metering, adaptive detail, focus step),
   never a replace with a stale snapshot.
3. For the still: re-assert manual AE (AE_MODE_OFF + ISO + time + frame duration) on the capture
   request itself via `Camera2Interop.Extender(captureBuilder)` when the plan is manual.
4. Enforce autoSlowestShutter with `CONTROL_AE_TARGET_FPS_RANGE` (min fps = 1/slowest) on the
   repeating request; if the device ignores it, switch to manual exposure computed from the AE result.
5. Read-back already detects the mismatch: make it a visible warning when > 1/3 stop.

**Unit tests.** Options reducer: any sequence of (manual, metering on/off, adaptive detail) ends with the
manual keys present.

**Device tests.** C07 (EXIF within 1/3 stop), ST23 (exposure ≤ 1/125 in dim light), ST24 ISO cap.

### R5 — Video label vs saved file (P0)

**Evidence.** Smooth 60 showed "FHD 60" and saved 30.01 fps with no warning; 4K30 once saved
2560x1440; Cinematic 4K24 saved 1080x1920 at 30. Bind log says `q=FHD@60` (what was asked, not what the
recorder chose).

**Cause (open).** The Recorder's `QualitySelector` fallback and the session frame-rate range can both
downgrade silently; the app logs and labels the request.

**Fix.**
1. After bind read `VideoCapture.resolutionInfo` and the frame-rate range CameraX actually set
   (`Camera2CameraInfo` capture result `CONTROL_AE_TARGET_FPS_RANGE`) and log them as `got=`.
2. Label the viewfinder with what was obtained; when it differs from the preset, show the warning
   already defined for this (N11/V10 expect it).
3. For 60 fps and 24 fps use `setTargetFrameRate` with an exact range and `isHighSpeed=false`; check
   `VideoCapabilities.getSupportedQualities` × `getSupportedFrameRateRanges` before choosing.
4. At stop, measure the finished file (frames / duration from MediaMetadataRetriever) and record it in
   the read-back.

**Device tests.** V01 (each quality and rate), V10, N11, P08, P29, P42, P26.

### R6 — Slow motion records too few frames (P1)

**Evidence.** FHD240 clips: ~97 encoded samples per capture second (should be 240). FHD120 is
nearly right (~119.5/s).

**Cause (open).** The Camera2 high-speed path likely feeds the encoder at the preview's rate, or the
encoder/muxer drops frames; constrained sessions need request lists (`createHighSpeedRequestList`) and an
encoder set to 240 with matching timestamps.

**Fix.** Instrument frames delivered to the encoder surface per second; use
`CameraConstrainedHighSpeedCaptureSession.createHighSpeedRequestList`; set `KEY_CAPTURE_RATE` 240 and
`KEY_FRAME_RATE` 240 then write the playback rate as metadata (or re-time to 30) rather than dropping.

**Device tests.** V04, P30, P31.

### R7 — Ultra HDR and lens fallback (P1)

**Evidence.** Fallback list in `CameraEngine` (the comment says it): drop the lens lock (keeping Ultra
HDR) **before** dropping Ultra HDR. So 5x + Ultra HDR saved from the 3x lens (7.9 mm). At locked 1x/3x the
app promised a standard JPEG (`uhdr=false`) but Samsung's JPEG already carried a gain map.

**Fix.**
1. Reverse the order when the lens lock came from the zoom pill or the preset: drop Ultra HDR first,
   keep the lens. Optical lens choice matters more than the HDR container.
2. Detect the gain map in the saved file (MPF + `hdrgm:`) and record it in read-back; reword the warning
   to "Ultra HDR is decided by the camera on this lens" when the device adds one anyway.

**Device tests.** C04 at 0.6/1/3/5x.

### R8 — Megapixel choice saves 1920x1440 (P2)

**Evidence.** 10 MP (3648x2736 advertised) and 3 MP both saved 1920x1440; 1:1 at "12M" saved 9.36 MP.

**Cause (strong).** Sizes come from the stream map, but CameraX only guarantees sizes for the bound use
case combination; when 3648x2736 is not allowed, `FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER` jumps down
to 1920x1440.

**Fix.** Offer only sizes CameraX reports for the combination
(`ImageCapture.getResolutionInfo` after a probe bind, or `CameraInfo` supported resolutions for
`ImageCapture`), and when the chosen size is unavailable fall back upward, then scale down in the
finisher to the advertised size. Label 1:1 and other crops with their real megapixels.

**Device tests.** C06, ST17.

### R9 — Capture while the camera reopens (P1)

**Evidence.** 2.5 min gap, then `Capture RAW_JPEG` → `Camera is closed` → whole 16-frame burst lost →
camera OPEN 3 s later.

**Fix (written, uncommitted).** `awaitCameraOpen()` in `takePhoto` waits up to 4 s for `OPEN` and logs
the wait. Also apply to recording start.

**Device tests.** P05 after screen-off/on; R04 (lock screen during capture).

### R10 — Front camera exposes no accessibility tree (P1)

**Evidence.** On the front camera uiautomator (also `--windows`) sees an empty `ComposeView`; the rear
camera exposes ~44 nodes. Screen readers would see nothing.

**Fix.** Find what differs on front: candidates are a full-screen front flash / ring-light overlay,
mirrored `graphicsLayer(scaleX=-1)` over the whole tree, or a secure surface. Reproduce with
Layout Inspector; keep any overlay out of the semantics tree (`Modifier.semantics { invisibleToUser() }`
on the overlay only), never on the controls. Add an instrumented test that the shutter has a content
description on both cameras.

**Device tests.** C14 with TalkBack; front presets via uiautomator instead of OCR.

### R11 — Hold-for-burst stops at 0 photos (P2)

**Evidence.** "Burst ended after 0 photos" after a 1.8 s hold; one JPEG saved.

**Cause (strong).** The first `capture()` in the burst loop returns false (likely refused because the
burst itself set `busy = true`, or the quick-tap shot is still finishing). Log the refusal reason, let
the burst bypass its own busy flag, and queue frames instead of refusing.

**Device tests.** ST19 (≥ 8 photos in 2 s), F03 shot-to-shot.

### R12 — Read-back missing (withdrawn after the data analysis)

**Data (D10).** Selfie beauty did log "Read-back Selfie beauty: as planned", 13 s after the shot, because
face retouch took 11 s; the test stopped waiting too early. The P05 retry was killed by the test script
itself at frame 8 of 16. No app change; the test now waits for the read-back line itself. The retouch time
is R21.

### R20 — Transient refusal remembered as permanent (P1)

**Data (D6).** Both 5x refusals came right after "Rebind: settings changed", while the previous session
was still closing (one reported CAMERA_IN_USE first). The same 5x JPEG bind succeeded at other times. The
refused key goes into `failedKeys` and is skipped for the rest of the session, so every later 5x shot
uses "fallback without lens lock 7" and comes from another lens.

**Fix.** Wait for the previous camera to reach CLOSED before binding; on STREAM_CONFIG or
CAMERA_IN_USE retry the same key once after 300 ms; add a key to `failedKeys` only after two refusals in a
row, and expire entries after a successful bind of a different key. Log "retry" and "gave up" lines.

**Device tests.** C03, C04, N27, P07, P45: switch presets quickly 20 times; the 5x lens must stay locked.

### R21 — Face retouch speed (P2)

**Data (D10).** "Retouch: 1 face(s) found" 11.1 s after capture on a 4000x3000 front photo; total finish
13.2 s. Fix: run the masks at half resolution and upsample, reuse the face mask across the tools, run the
skin smoothing on the GPU path the looks already use; target < 3 s. This also lowers the memory that
crashed the editor (D1).

### R22 — Extract file rejected by its own import (P2)

**Data (D11).** `Extract file is damaged: … had 'null' at path $.presets[0].preset.options.showLevel`.
Fix: give every option a non-null default in serialisation and accept `null` as the default on import;
add a round-trip unit test (export → import) for every built-in preset. Re-check on the current build
first.

### R13 — Skin under looks (P1, needs a decision on the measurement)

**Evidence.** L21: 136/160 swatch × look pairs exceed 5° hue or 0.85–1.18 chroma at the LUT stage,
although looks are meant to be baked with a skin clamp.

**Fix.** First check the measurement used skin-tone swatches (the clamp only applies inside the skin
region); then add a unit test over a Monk-scale skin set for every look at 100% that enforces the spec
limits, and re-bake the LUTs that fail. Decide whether 150% strength may exceed the clamp (L22).

### R14 — Smaller defects (P2)

- **N15** Re-merge with one DNG returns silently: show "Pick at least two frames".
- **C18** Focus enhancer never switches at 6 cm: check the trigger (focus distance from capture result
  vs lens minimum focus) and log it.
- **ST32** Motion photo has no pre-roll: the ring buffer starts at the shutter; it must hold the last
  1.5 s of frames before the press.
- **N26** Error-log noise: "Adaptive detail not applied" (8) and "Use case combination rejected" (9)
  should be events, not errors, when a fallback handles them; "Zoom not applied 0.6 in [1.0, 8.0]" is a
  real race: apply zoom only after the new camera's zoom range is known.
- **F02/F03** Shutter lag 255–454 ms and slow shot-to-shot: measure after R1/R4; consider
  `CAPTURE_MODE_ZERO_SHUTTER_LAG` for Daily single when supported.

### R15 — DNG edits exported sideways on the platform decoder path (P1)

**Evidence.** N05: the same Daylight RAW DNG exported with the own RAW developer OFF came out rotated
relative to the camera JPEG; with it ON the orientation was right.

**Fix.** Read the DNG `Orientation` tag (and EXIF orientation of the decoded bitmap) on the platform
path and rotate before editing; unit test with a 90°-tagged fixture through both paths.

### R16 — Several looks clip highlights or crush shadows (P1)

**Evidence.** L01–L20 sampled 4096 pixels of the same scene per look: Bright & airy 2213 samples at 255
(54%), Vivid pop 1949, Fresh food 1647, Golden hour 1167, Soft pastel 1156; Rich contrast 1627 at 0
(40%), True tone 1479 at 0 — True tone is meant to be neutral. Original: 10 at 255, 0 at 0. Q18: at 5x
PresetCam was darker (101 vs 112) and much more saturated (20% vs 14%) than Samsung.

**Fix.** Give every LUT a soft shoulder and toe (no hard clip before 250/5 for in-gamut input), make True
tone an identity-tone LUT with colour only, and add a unit test: for a mid-grey ramp and the Macbeth set,
each look at 100% clips < 2% of samples that the Original look does not clip. Check the 5x path for an
extra look/saturation stage.

### R17 — Heat guard too eager (P2)

**Evidence.** R04 and most video/photo presets: PowerCare switched NORMAL→SAVING→COOLING at thermal
status 1 (normal, 37 °C) because the headroom forecast was 0.85; the screen showed "Phone is near its
heat limit" during ordinary use.

**Data (D5).** 51 transitions in one day; the phone never passed thermal status 1. Headroom at status 0
ranged 0.62–0.86 (average 0.74), at status 1 0.76–0.91 (average 0.83), so the 0.70 / 0.85 thresholds
sit inside normal use on this phone.

**Fix.** Drive the levels by the thermal status: SAVING from MODERATE (2), COOLING from SEVERE (3),
CRITICAL from CRITICAL (4). Use headroom only as an early guard: SAVING when headroom ≥ 0.95 for 30 s.
Leave a level only after 60 s below its threshold (hysteresis). Show "near its heat limit" only from
COOLING. Unit test with the 51 recorded transitions: none of them may change the level.

### R18 — Long recordings stop early (P1, open)

**Evidence.** V09: two attempts at ten minutes ended early (305.7 s); the log shows a pointer-up event
just before STOPPING with no touch from the tester.

**Fix.** Log the source of every stop (button, volume key, hold-release, thermal, storage, lifecycle);
ignore a hold-release when the recording was started by a tap; re-test ten minutes.

### R19 — Not-yet-proven features (no defect seen, evidence missing)

These passed every check that could run, but the core claim is still unproven and needs the in-person
or controlled session: G02 Acne changed 0 pixels on a fixture that may have no blemishes (needs a real
blemish photo), G08–G21 portrait tools (visual naturalness), C12 AE/AF lock indicator not found in the
accessibility labels, K06 Lightroom XMP import, ST33/ST34 palm and voice shutter actually firing,
V03/ST09 stabilisation strength, C08 focus peaking accuracy.

---

## 3. Order of work

One build, one phone round (batch testing, as agreed).

1. **Stability first:** R1 (all three memory paths, no crash), R9, R20 (rebind race), R3 instrumentation already in.
2. **Correctness of what the user asked for:** R4a/R4b, R5, R7, R8, R17, R3 real fix (after reading its log).
3. **Reachability:** R2 polish + UI test, R10, R11, R12.
4. **Quality and speed:** R6, R13, R14, R15, R16, R18, R21, R22.
5. Unit tests for every item above, CI green, then install.

## 4. Verification round after the fix build

Re-run in one batch: every **Fail** (38), every Partial whose remark names a defect (N02 N13 N26 N27
M08 P05 P12 P22 P37 L21 ST19), the video presets with the corrected script, and P25. Then the five
in-person cases (N03 N08 M04 M05 R03) with you holding the phone.

Release gate: 0 Fail at P0/P1; no OOM in `errors.log` over the whole round; every saved file's
read-back "as planned" or with a visible warning.

## 5. Test harness changes (done)

- Preset finder: all presets on the strip, exact names, re-check before tap, strip anchor for video.
- Shutter: exact "Start recording" / "Stop recording" labels.
- Mode strip: swipe both ways (Panorama trap).
- Front camera: OCR (`tools/devicetests/ocr.ps1`, `front.ps1`) until R10 is fixed.
- Editor: `tools/devicetests/editor.ps1`.

---

## Appendix A — every test that is not a plain Pass

Generated from `docs/test-cases.csv` on 2026-12-22 00:19. Cause = the root cause above; `—` = works, only the open check in *Gap* is missing. Evidence names files on the phone (`/sdcard/Pictures/PresetCam`, `/sdcard/Movies/PresetCam`) and the app's `files/diagnostics` logs.

| ID | Status | Test | What happened | Gap / finding | Cause | Evidence | Build |
|---|---|---|---|---|---|---|---|
| C01 | Fail | Shooting modes | All six rear modes opened and saved. Photo, Beauty, Pro and Auto produced decodable 4080x3060 JPEGs. Video and Pro Video finalized 3840x2160 AVC with audio: 140 frames/4.665 s and 144 frames/4.798 s. Auto requested a four-frame Smart capture but the merge ran … | Fails the every-mode-without-error criterion despite a readable Auto fallback. Beauty saw no face; this is a mode smoke test, not a retouch quality check. Returned to rea… | R1 | Events 22:12:29-22:13:47, MediaStore 29738-29744; JPEG decode and finalized MP4 sample tables. | 939ae2f |
| C03 | Fail | Lens lock follows the zoom | At 3x, RAW+JPEG attempted lens 6 with photo=4080x3060, camera refused to stream, and read-back confirmed lens 5. Fresh DNG is 6.3 mm. | 3x JPEG preview bound lens 6; this retest isolates the RAW+JPEG failure. | R3 | events.log, PC_20261221_174851_341.dng | 939ae2f |
| C04 | Fail | Ultra HDR per lens | Daily Single with Ultra HDR on: 0.6x produced a valid gain-map JPEG. At locked 1x and 3x the app promised standard JPEG and logged uhdr=false, but both saved files had HDR gain-map XMP, MPF and independently decodable auxiliary images. At 5x it switched to len… | Output does not match the pre-shot warnings or 5x selection. Ultra HDR toggle restored to off. | R7 | events.log; PC_20261221_175715_616.jpg; PC_20261221_175855_679.jpg; PC_20261221_175914_791.jpg; PC_20261221_175933_770.j… | 939ae2f |
| C06 | Fail | Aspect and megapixels | 9:16 9M: 4000x2252 PC_20261221_193123_401.jpg; 1:1 12M: 3060x3060 PC_20261221_193137_736.jpg; 2:3 12M: 4080x2720 PC_20261221_193152_046.jpg; 3:4 12M: 4080x3060 PC_20261221_193206_454.jpg; 10MP: 1920x1440 PC_20261221_193236_866.jpg; 3MP: 1920x1440 PC_20261221_1… | The 1:1 chip displayed 12M but the file contains 9.36 MP. At 3:4 the driver offered three sizes; restored 3:4 12M after checking them. The aspect cycle offered 2:3 rather… | R8 | 9:16 9M: 4000x2252 PC_20261221_193123_401.jpg; 1:1 12M: 3060x3060 PC_20261221_193137_736.jpg; 2:3 12M: 4080x2720 PC_2026… | 939ae2f |
| C07 | Fail | Manual ISO, shutter, EV | Delayed JPEG finalized: planned ISO 250, 1/400 s; EXIF ISO 476, 0.022450394 s (~1/45), EV 0. App read-back independently reported both mismatches. Frame stage took 54091 ms. Both exceed 1/3 stop. | File appeared during recovery to Auto; no second shutter press. Nonzero EV not established. ISO and shutter returned to Auto. | R4 | PC_20261221_193712_236.jpg; events.log 19:38:08.192-193 | 939ae2f |
| C14 | Fail | Front camera | On the front camera the app exposes no accessibility nodes (uiautomator, even with --windows, sees an empty ComposeView); on the rear camera the same screen exposes about 44. TalkBack users could not operate the front camera. | Found while automating the front presets; tests used OCR instead. | R10 | uiautomator dumps | 64fc83c |
| C18 | Fail | Focus enhancer | With the user confirming printed text about 6 cm away, the rear 1x lens stayed locked and Focus enhancer: Auto stayed unlit, including after a center focus tap and repeated reads in Photo and Auto. Forcing close-up displayed Close-up: On, still with a 1x statu… | Fails the automatic chip/lens indication for this setup. No optical sharpness conclusion. Restored enhancer to Auto. | R14 | User-confirmed distance; guarded UI readouts 22:35-22:36. | 939ae2f |
| F02 | Fail | Shutter lag | Six Daily request-to-capture-start lags: 335, 348, 335, 318, 454 and 255 ms; five exceeded 300 ms. | Not capture-to-save time. Speed priority not separately verified. | R14 | CameraEngine Daily capture logs, 17:56:55 to 18:57:01 | 939ae2f |
| F03 | Fail | Shot to shot | Ten rear Daily Single shutter taps, input intervals ms: 421, 412, 411, 375, 378, 368, 382, 377, 372; 4 new JPEGs after 14 s; capture filename intervals ms: 828, 760, 2199. | Input measured on device; output timing based on capture filenames, not gallery refresh latency. | R11 | PC_20261221_193329_565.jpg; PC_20261221_193330_393.jpg; PC_20261221_193331_153.jpg; PC_20261221_193333_352.jpg | 939ae2f |
| F04 | Fail | Smart merge time | No SMART timings within 120 s. | [phone thermal status 1] | R1 | events.log | 64fc83c |
| F05 | Fail | Night stack time | Night stack (8 frames) took 3431 ms acquisition, 62837 ms reported finish, ran out of memory and saved a one-frame fallback rather than a merged image. | Production Night stack, not Tripod Night RAW; a handheld night scene and image quality were not assessed. | R1 | P50 events.log/errors.log 19:25:48 to 19:26:55, PC_20261221_192548_733.jpg | 939ae2f |
| F09 | Fail | Peak memory | Six or more merge OOMs on 939ae2f. Failed allocations included 12484816 and 49939216 bytes under a 536870912-byte heap growth limit. | The limit is not a measured peak; an OOM disproves the no-OOM requirement. | R1 | errors.log, including 17:53, 17:56, 18:48, 18:50, 19:25 and 19:26 | 939ae2f |
| M02 | Fail | Night stack | Night stack captured eight frames but the JPEG merge OOMed and saved one frame. Separate Tripod night RAW trials successfully merged 16 DNGs, not the JPEGs. | Motion, shadows and highlights cannot qualify a failed eight-frame merge. | R1 | P50 events.log/errors.log 19:26; N13/N14 retained DNG tests | 939ae2f |
| M06 | Fail | Focus stack, long exposure, light trails… | Stable support, four Pro modes: Focus stack saved 8/8 (15.25 s merge); Light trails saved 24/24 (69.58 s). Long exposure acquired 24 and Astro acquired 16, but both merges failed on 49,939,216-byte allocations and saved just one frame each. All four JPEGs pres… | The two fallbacks cannot deliver the advertised multi-frame effect. Static scene did not establish trail, star or near/far image quality for the other modes. | R1 | MediaStore 29761-29764, CameraEngine + Stack logs 22:39:47-22:44:43. | 939ae2f |
| N11 | Fail | Frame-rate fallback warning | Smooth 60 displayed FHD 60 before recording; the only warning concerned high ISO. The same capture finalized 1920x1080 AVC, 261 frames in 8.697 s (30.01 fps). No warning that the saved clip would be 30 fps. Time-lapse showed 4K 15 without a fallback warning. | The engine reported an FHD@60 bind. This establishes the user-visible warning/output mismatch, not that CameraX rejected the 60-fps bind. | R5 | PC_20261221_205211_613.mp4; pre-record UI; events.log 20:51:53.952; MP4 stts/stsd | 939ae2f |
| N15 | Fail | Re-merge a kept burst | Three retained Tripod DNGs merged successfully (92% mean agreement); the new DNG tag check found 6.3 mm and NoiseProfile. Two JPEG inputs were rejected with a clear Bayer-DNG error and no new output. A one-DNG selection returned silently with no output. | Only the one-file feedback requirement failed in the validation checks. Independent RAW development of the successful output remains unchecked. | R14 | Camera Lab UI and output count, PC_REMERGE_20261221_180308.dng, DNG tags | 939ae2f |
| N16 | Fail | Editor areas | Tool 'Exposure' not found on the Light tab. | Could not reach the eight requested areas, so persistence and backward compatibility are unverified. | R2 | uiautomator | 64fc83c |
| N17 | Fail | Defringe | Tool 'Defringe' not found on the Detail tab. | Image-quality criterion not run. In this build Detail routes to DevelopPanel rather than the tool picker containing the standalone adjustment. | R2 | uiautomator | 64fc83c |
| N18 | Fail | Moire | Tool 'Moir' not found on the Detail tab. | Image-quality criterion not run. In this build Detail routes to DevelopPanel rather than the tool picker containing the standalone adjustment. | R2 | uiautomator | 64fc83c |
| N19 | Fail | Halation | Tool 'Halation' not found on the Detail tab. | Image-quality criterion not run. In this build Detail routes to DevelopPanel rather than the tool picker containing the standalone adjustment. | R2 | uiautomator | 64fc83c |
| P08 | Fail | Preset: Video 4K30 | 4K30 preset bound UHD@30 and saved a finalized clip. Video sample entry: avc1, 2560x1440, 30 fps over 31.97 s. Later rear 4K30 trial produced 3840x2160 at 30.01 fps over 305.665 s; earlier mismatch is not universal. | Stopped manually after automated stop did not take effect. PowerCare was in heat-saving mode by headroom; this capture does not establish what caused any downgrade. Playb… | R5 | CameraEngine events.log and finalized MP4 video-track sample description/time table; PC_20261221_185835_168.mp4; PC_2026… | 939ae2f |
| P26 | Fail | Preset: Cinematic 24 | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P27 | Fail | Preset: Cinematic flat | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P28 | Fail | Preset: Cinematic night | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P29 | Fail | Preset: Smooth 60 | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P30 | Fail | Preset: Slow-mo 240 | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P31 | Fail | Preset: Slow-mo 120 | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P41 | Fail | Preset: Cinematic film | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P42 | Fail | Preset: HDR 60 | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P43 | Fail | Preset: Vlog walk | No video saved. Warnings: Phone is near its heat limit: recording may stop soon | Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1] | Harness: rerun | adb ls | 64fc83c |
| P49 | Fail | Preset: Smart photo | Saved PC_20261221_233729_214.jpg 4080x3060 7454 KB; 1 new errors; read-back Smart photo: as planned ; 2026-12-21 23:37:29.215 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | R1 | adb pull, events.log | 64fc83c |
| P50 | Fail | Preset: Night stack | Saved PC_20261221_235043_861.jpg 4080x3060 5172 KB; 1 new errors; read-back Night stack: as planned ; 2026-12-21 23:50:43.861 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: Phone is near its heat limit: saving power to… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1] | R1 | adb pull, events.log | 64fc83c |
| ST17 | Fail | Setting: photoMegapixels | 10 MP advertised 3648x2736 and survived app restart (10M chip; extract photoMegapixels=10). The new rear JPEG decoded at only 1920x1440. Restored 12M. | Reproduces C06 after a restart. | R8 | PC_20261221_205511_154.jpg; presetcam-extract-20261221-2055.json | 939ae2f |
| ST23 | Fail | Setting: autoSlowestShutter | autoSlowestShutter=125 persisted. Single JPEG recorded exposure 2705/90184 s (~1/33), slower than the selected 1/125 s minimum. Engine retained 29994234 ns even when enforcing ISO cap. | Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter. | R4 | presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_… | 939ae2f |
| ST32 | Fail | Setting: motionPhoto | Setting persisted and produced embedded AVC video. First file: 34 frames/1.399 s, still at 0. Retest after >8 s active preview: 49 frames/1.833 s, still timestamp 311195 microseconds. Neither contains the advertised 1.5 s before the still. | Verified on two rear Daily Single shots from XMP and MP4 timing tables. Motion photos restored off. | R14 | PC_20261221_211257_281.jpg; PC_20261221_211434_405.jpg; presetcam-extract-20261221-2113.json | 939ae2f |
| V01 | Fail | Resolution and frame rate | Saved-track checks: 4K30 produced 2560x1440 at 30 fps; Cinematic 4K24 produced 1080x1920 at 30 fps; Smooth FHD60 produced 1920x1080 at 30 fps. HDR FHD60 produced 1080x1920 HEVC HLG with 49.83 average fps. Later rear 4K30 trial produced 3840x2160 at 30.01 fps o… | The required label-to-output match fails on tested combinations; other combinations not yet measured. These are averages from finalized MP4 sample timing, not sensor rate… | R5 | P08/P26/P29/P42 finalized MP4 track sample descriptions and timing tables; PC_20261221_204400_573.mp4 track tables | 939ae2f |
| V04 | Fail | Slow motion | Two FHD240-mode clips encoded 921/76.139 and 918/75.773 samples per playback second interval (about 12.1 fps playback); the intended 8x playback conversion gives only ~97 encoded samples per capture second. FHD120 produced 1002 frames / 33.554 s (~119.5/s at i… | Encoded output does not substantiate 240 fps capture; these rates are not measurements of sensor callbacks. Auto exposure not verified. | R6 | MP4 video tracks of 29562, 29563 and 29568; HighSpeed events | 939ae2f |
| V10 | Fail | Fallback warning in video | Smooth 60 displayed FHD 60 before recording; the only warning concerned high ISO. The same capture finalized 1920x1080 AVC, 261 frames in 8.697 s (30.01 fps). No warning that the saved clip would be 30 fps. Time-lapse showed 4K 15 without a fallback warning. | The engine reported an FHD@60 bind. This establishes the user-visible warning/output mismatch, not that CameraX rejected the 60-fps bind. | R5 | PC_20261221_205211_613.mp4; pre-record UI; events.log 20:51:53.952; MP4 stts/stsd | 939ae2f |
| M04 | Blocked | Moving person | Not automatable from the PC: needs a person walking through the frame. | Run it with the phone in your hands; I can pull and compare the files afterwards. | In person |  | 64fc83c |
| M05 | Blocked | Difficult scenes | Not automatable from the PC: needs difficult real scenes (lights, water, foliage) and a judgement of the result. | Run it with the phone in your hands; I can pull and compare the files afterwards. | In person |  | 64fc83c |
| N03 | Blocked | Super-resolution ghosting | Not automatable from the PC: needs a person to wave a hand in front of the phone during the super-resolution burst. | Run it with the phone in your hands; I can pull and compare the files afterwards. | In person |  | 64fc83c |
| N08 | Blocked | Highlight priority | Not automatable from the PC: needs a bright lamp in the scene and covering it. | Run it with the phone in your hands; I can pull and compare the files afterwards. | In person |  | 64fc83c |
| P25 | Blocked | Preset: Vlog selfie | Preset 'Vlog selfie' not found on the front strip by OCR. | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R10 | events.log, saved file | 64fc83c |
| R03 | Blocked | Low storage | Not executed on the personal phone: the test requires intentionally exhausting shared storage before a RAW burst. | Needs a disposable volume or a dedicated low-storage device. No user storage was filled. | In person | Precondition review only. | 939ae2f |
| C08 | Partial | Manual focus and peaking | Moved Pro manual focus from ≈3.7m to ≈14cm, toggled Peak and restored AF. Distance and warning changed at both ends. | No near/far physical targets were repositioned; optical focus and edge-highlighting accuracy unverified. | R19 | Pro focus slider, Peak control, AF read-back 21:10 | 939ae2f |
| C09 | Partial | White balance presets and lock | WB Tungsten R/B=0.383 PC_20261221_211055_203.jpg; WB Fluor. R/B=0.725 PC_20261221_211107_781.jpg; WB Daylight R/B=1.065 PC_20261221_211120_428.jpg; WB Cloudy R/B=1.362 PC_20261221_211133_023.jpg; WB Lock R/B=1.014 PC_20261221_211145_529.jpg | Verified preset read-back and sampled saved colour on fixed scene, restored AWB. Lighting was not changed during lock, so lock stability not established. | — | WB Tungsten R/B=0.383 PC_20261221_211055_203.jpg; WB Fluor. R/B=0.725 PC_20261221_211107_781.jpg; WB Daylight R/B=1.065 … | 939ae2f |
| C10 | Partial | Flash and torch | Flash auto for this preset EXIF Flash=0 PC_20261221_212756_303.jpg; Flash on for this preset EXIF Flash=1 PC_20261221_212807_592.jpg; Flash off for this preset EXIF Flash=0 PC_20261221_212818_560.jpg | Rear Daily; this scene was not independently darkened. EXIF is camera metadata, not an external light measurement. Torch not verified. | — | Flash auto for this preset EXIF Flash=0 PC_20261221_212756_303.jpg; Flash on for this preset EXIF Flash=1 PC_20261221_21… | 939ae2f |
| C11 | Partial | Timer, burst, volume keys | Timers with fresh JPEGs: 2s -> PC_20261221_203353_815.jpg; 3s -> PC_20261221_203423_921.jpg; 5s -> PC_20261221_203437_986.jpg; 10s -> PC_20261221_203456_836.jpg. Volume-up saved PC_20261221_203308_891.jpg. With 1.8 s burst hold and focus-first enabled one fram… | Timer restored off. 50-frame burst capacity not verified. | R11 | 2s -> PC_20261221_203353_815.jpg; 3s -> PC_20261221_203423_921.jpg; 5s -> PC_20261221_203437_986.jpg; 10s -> PC_20261221… | 939ae2f |
| C12 | Partial | Tap to focus and exposure lock | Tapping the rear preview produced Tracking subject. Long press ended tracking; no unambiguous AE/AF lock indicator found in the accessible labels. | Face boxes and visual lock icon not independently verified. | R19 | Rear PHOTO UI 21:12 | 939ae2f |
| C13 | Partial | Overlays | On-device settings checks: grid switched 3x3 to Square; hiding and restoring level and histogram removed and returned the respective readouts. Rear Pro video offered Zebra 95. | Consolidated prior runs; no controlled tilt, clipped highlight reference or measured overlay-on display cadence. No visual accuracy or smoothness pass. | — | ST11, ST29, ST30 and V05, same installed build. | 939ae2f |
| C15 | Partial | Location tags | Fresh extract reports locationTags=false with coarse and fine permissions not granted. No EXIF GPS IFD pointer in any of four rear JPEGs from Photo, Beauty, Pro and Auto (13 IFD0 entries each). | Off path only. Did not enable location permissions or collect coordinates. | — | presetcam-extract-20261221-2221.json; C01 four decoded JPEGs 22:12-22:13 | 939ae2f |
| C16 | Partial | Motion photo and shutter sound | motionPhoto=true persisted; camera showed Motion photo on. JPEG contains finalized 1440x1080 avc1 MP4, 34 frames over 1.399 s. Engine logged still at 0 ms. | Motion payload inspected; audible shutter and gallery playback not verified. | R14 | PC_20261221_211257_281.jpg | 939ae2f |
| C17 | Partial | Preset strip operations | Edited Daily in memory, used Save as new, verified user.e61e3d1c-1348-4bc0-9469-3a8648788a7c was the only custom preset with zero built-in overrides. Long-press removed its star. Applied a different look in the editor: Revert changes was enabled before reverti… | Long press verified favourite to unfavourite, not the reverse direction. Underlying user copy has a distinct ID; did not directly compare all built-in IDs before and afte… | — | Rear UI, preset store 22:18-22:19; explicit named-delete notice. | 939ae2f |
| C19 | Partial | Smart Auto suggestions | At the confirmed close-distance text target, Auto displayed Low light / Smart 4 fr / True tone, including after center autofocus. No tappable Macro suggestion appeared in the sampled UI; the visible Night entry was a preset-strip item. | Not a controlled dark-room transition. No suggestion was available to apply; no Night-suggestion pass claimed. | — | Rear Auto mode labels at 6 cm, 22:35-22:36. | 939ae2f |
| E01 | Partial | Light tools | Six Light controls accepted Exposure +1 EV, Contrast +40, Highlights -65, Shadows +55, Whites +25, Blacks -25. Decoded chart neutral patch changed from (132,132,132) to (182,182,182); dark patch from 52 to 83. Group reset returned controls to zero. | Synthetic chart; did not establish smoothness while dragging, sky recovery or absence of halos across the full range. | — | PC_EDIT_20261221_215809.jpg; PC_EDIT_20261221_220247.jpg | 939ae2f |
| E02 | Partial | Colour tools | Temperature +20, Tint -10, Vibrance +45 and Saturation +25 applied and exported. Neutral patch changed from (132,132,132) to (133,132,127); purple from (132,1,133) to (132,6,129). | Synthetic chart; no skin or controlled clipping assessment. | — | PC_EDIT_20261221_215809.jpg; PC_EDIT_20261221_220134.jpg | 939ae2f |
| E03 | Partial | Develop sliders | Picked purple in Colour Mix, set Hue +50: neutral and dark patches unchanged; purple changed from (132,1,133) to (130,18,130). B&W red filter export had R=G=B at all 6144 sampled sites. | Not all hue bands or grading wheels tested. Evidence concerns saved pixels, not just controls. | — | PC_EDIT_20261221_220016.jpg; PC_EDIT_20261221_220043.jpg; PC_EDIT_20261221_215809.jpg | 939ae2f |
| E04 | Partial | Detail tools | Exported 768x512 synthetic chart with Sharpening, Noise reduction and Colour noise all at 100; Reset restored all three to 0. | Output and reset exercised; no skin in this fixture and no conclusion about skin texture or natural-scene halos. | R2 | PC_EDIT_20261221_215809.jpg; PC_EDIT_20261221_215902.jpg | 939ae2f |
| E05 | Partial | Auto and Enhance | Auto and Enhance applied on a fresh rear test JPEG. Enhance changed exposure to -0.53 EV and highlights to -2; Undo returned the Light controls to baseline. | Reversibility checked numerically; whether the automatic edits improved the scene was not independently judged. | — | PC_20261221_205511_154.jpg; Light editor UI before/after undo | 939ae2f |
| E06 | Partial | Tool masks | Public 512x512 astronaut, same +0.10 EV control in all exports. Smooth/manual brush affected 4154 pixels (RGB absolute-difference sum >12), confined to x140-348/y217-302. Erasing half the stroke reduced that count to 1885; 2807 initially changed pixels moved c… | All three automatic area masks were reachable via AI denoise, though not the Develop tabs. Manual brush/erase verified separately via Smooth. Counts alone do not certify … | R2 | PC_EDIT_20261221_221652.jpg (control), 221728 (paint), 221745 (paint and erase); PC_EDIT_20261221_222618, 222644, 222700… | 939ae2f |
| E07 | Partial | Undo, redo, history, compare | Exposure +0.75 EV -> Undo 0.00 -> Redo +0.75. History listed Original and Exposure +0.75. Both split and side-by-side displayed Before Light and Edited. | Numeric edit state and both compare controls verified; pixel identity not measured. | — | PC_20261221_193333_352.jpg; PC_EDIT_20261221_193514.jpg | 939ae2f |
| E08 | Partial | Preview equals export | Synthetic flat patch interiors at fit after Exposure +0.80 EV and Contrast +20, display RGB vs saved JPEG: 88,88: 157/22/156 vs 157/23/156; 80,333: 171/171/171 vs 171/171/171; 650,350: 62/62/62 vs 62/62/62; 320,95: 255/255/255 vs 255/255/255; 383,376: 255/255/… | Mapped chart coordinates using fitted viewport bounds. Flat patches only, not a 100% crop identity test; JPEG and display pipelines can round differently. | — | PC_TEST_CHART_3af85ccf.png; PC_EDIT_20261221_220451.jpg; chart screenshot sampled locally | 939ae2f |
| E09 | Partial | Save as copy | Saved a separate full-resolution JPEG. Original SHA-256 a9ab7630304e2e7444f21f0b9b9553f3a37b6a81adbb4338483d9c3f047c22be and mtime 1797878021 unchanged. Both files report samsung, SM-S938B and DateTimeOriginal 2026:12:21 19:33:33. | Location retention cannot be demonstrated with this source; did not enable geotagging. | — | PC_20261221_193333_352.jpg; PC_EDIT_20261221_193514.jpg | 939ae2f |
| E12 | Partial | AI models | All three installed GPU models executed on a rear test photo. NAFNet full-size 475 tiles/58.289 s, Real-ESRGAN 336 tiles/71.690 s producing a decoded 6120x8160 edit; MI-GAN filled the marked area in 2.839 s at full size and saved a separate copy. | Models were already installed; did not delete user models to test download or reclaimed storage. | — | PC_EDIT_20261221_203910.jpg; PC_EDIT_20261221_204011.jpg; events.log 20:36-20:40 | 939ae2f |
| E13 | Partial | AI denoise quality | Denoise 80 on 512x512 public astronaut darkened to 55% with seeded synthetic RGB noise (+/-20 codes). Clean reference, noisy control and denoised render all exported with +0.10 EV. RGB RMSE vs clean over 65536 evenly spaced pixels changed from 8.759 to 5.795 c… | Controlled synthetic noise, not a sensor night photo. RMSE does not prove natural skin, hair and foliage retention. | — | PC_EDIT_20261221_222738 (clean), 222539 (noisy), 222618 (denoise 80); events.log | 939ae2f |
| F01 | Partial | Viewfinder frame rate | Rear look preview: 1813 buffers over 60.408 s (30.013 fps); counters 1063 -> 2876. | Counts buffers delivered to the look renderer. Final composited display cadence can be lower; not inferred from display refresh rate. | — | dumpsys media.camera SurfaceTexture-2-8816-1 timestamps 1152244834331761 to 1152305241909470 ns | 939ae2f |
| F06 | Partial | Slider response | Two one-second Exposure drags changed the value to -1.01 EV. Across 117 new input-associated app frames, handle-input-start to frame-completed median 16.53 ms, maximum 19.26 ms; none exceeded 50 ms. | Frame completion excludes input queueing, display presentation and proof of changed preview pixels; not a pass of the 50 ms end-to-end target. | — | On-device gfxinfo framestats with before/after FrameTimelineVsyncId cutoff; public astronaut fixture | 939ae2f |
| F08 | Partial | AI denoise time | On the 12 MP test photo, denoise at 40 took 9418 ms for 117 preview tiles and 58289 ms for 475 full-size tiles on GPU. | No initial time estimate was captured to compare against the 30% tolerance. | — | PC_20261221_203456_836.jpg; Editor events.log 20:36:25 and 20:37:56 | 939ae2f |
| G01 | Partial | Portrait tool: Smooth | Smooth on NASA astronaut fixture; draft numeric value 55. Exported 512x512 copy; compared to identical +0.10 EV control, 410 sampled pixels changed by >3 in an RGB channel, 410 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual … | One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal phot… | — | PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213735.jpg; MediaStore 29717; on-device portrait UI/history (selected gall… | 939ae2f |
| G02 | Partial | Portrait tool: Acne | Acne on NASA astronaut fixture; draft numeric value 70. Exported 512x512 copy; compared to identical +0.10 EV control, 0 sampled pixels changed by >3 in an RGB channel, 0 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path e… | One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal phot… | R19 | PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213801.jpg; MediaStore 29717; on-device portrait UI/history (selected gall… | 939ae2f |
| G03 | Partial | Portrait tool: Skin tone | Skin tone on NASA astronaut fixture; draft numeric value 50. Exported 512x512 copy; compared to identical +0.10 EV control, 265 sampled pixels changed by >3 in an RGB channel, 265 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manu… | One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal phot… | — | PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213828.jpg; MediaStore 29717; on-device portrait UI/history (selected gall… | 939ae2f |
| G04 | Partial | Portrait tool: Redness | Redness on NASA astronaut fixture; draft numeric value 50. Exported 512x512 copy; compared to identical +0.10 EV control, 139 sampled pixels changed by >3 in an RGB channel, 139 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual… | One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal phot… | — | PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213854.jpg; MediaStore 29717; on-device portrait UI/history (selected gall… | 939ae2f |
| G05 | Partial | Portrait tool: Dark circles | Dark circles on NASA astronaut fixture; draft numeric value 55. Exported 512x512 copy; compared to identical +0.10 EV control, 59 sampled pixels changed by >3 in an RGB channel, 59 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted man… | One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal phot… | — | PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213920.jpg; MediaStore 29717; on-device portrait UI/history (selected gall… | 939ae2f |
| G06 | Partial | Portrait tool: Whiten | Whiten on NASA astronaut fixture; draft numeric value 45. Exported 512x512 copy; compared to identical +0.10 EV control, 24 sampled pixels changed by >3 in an RGB channel, 24 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual pa… | One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal phot… | — | PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213949.jpg; MediaStore 29717; on-device portrait UI/history (selected gall… | 939ae2f |
| G07 | Partial | Portrait tool: Eyes | Eyes on NASA astronaut fixture; draft numeric value 40. Exported 512x512 copy; compared to identical +0.10 EV control, 13 sampled pixels changed by >3 in an RGB channel, 13 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path… | One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal phot… | — | PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_214021.jpg; MediaStore 29717; on-device portrait UI/history (selected gall… | 939ae2f |
| G08 | Partial | Portrait tool: Eye size | Selected gallery photo: applied Eye size 30 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G09 | Partial | Portrait tool: Slim | Selected gallery photo: applied Slim 35 and verified it in History, then used Undo. Saved separate copy; verified Reshaped=true on device. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G10 | Partial | Portrait tool: Face light | Selected gallery photo: applied Face light 40 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G11 | Partial | Portrait tool: Contour | Selected gallery photo: applied Contour 35 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G12 | Partial | Portrait tool: Retouch (one tap) | Selected gallery photo: applied Retouch 70 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G13 | Partial | Portrait tool: Makeup | Selected gallery photo: applied Makeup 45 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G14 | Partial | Portrait tool: Teeth fix | Selected gallery photo: applied Teeth fix 50 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G15 | Partial | Portrait tool: Hair | Selected gallery photo: applied Hair 50 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G16 | Partial | Portrait tool: Firm | Selected gallery photo: applied Firm 40 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G17 | Partial | Portrait tool: Chin | Selected gallery photo: applied Chin 45 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G18 | Partial | Portrait tool: Nose | Selected gallery photo: applied Nose 35 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G19 | Partial | Portrait tool: Volume | Selected gallery photo: applied Volume 32 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G20 | Partial | Portrait tool: Head | Selected gallery photo: applied Head 32 and verified it in History, then used Undo. | Personal photo stayed on device; visual naturalness and texture not scored. | R19 | on-device portrait UI/history (selected gallery photo; identifying details omitted) | 939ae2f |
| G21 | Partial | Portrait tool: Body slim | Explicit Manual mode plus a painted stroke committed: Body 40 appeared in History. Undid the change. | User-selected photo stayed on device; no Body copy saved. Background distortion and visual quality not scored. | R19 | On-device portrait UI/history (identifying details omitted) | 939ae2f |
| K02 | Partial | NR benchmark, lens consistency, vendor l… | Noise benchmark wrote JSON/Markdown for ISO 100, 640, 3200 and opened Android share sheet without sending. Lens consistency also wrote both reports, but only camera 2 (ultrawide, ISO 372, 1/33) measured. No comparison across lenses possible. | Vendor lab not run in this batch. No controlled grey-card or texture target; these are report-generation checks. | — | nr_benchmark.json and NR_BENCHMARK.md (21:19); lens_consistency.json and LENS_CONSISTENCY.md (21:21) | 939ae2f |
| K04 | Partial | Backup and restore | Back up now completed; Last backup updated. Local archive opened as a ZIP with 17 entries (manifest.json:1, config.json:1, pro-video.json:1, care.json:1, edits:13). Picker appended .zip to .pcbackup. | Did not clear app data or apply a restore on the primary installation. No upload or account access. | — | PresetCam backup 2026-12-21 2123.pcbackup.zip; MediaStore 29702; 9574 bytes | 939ae2f |
| K05 | Partial | Import and export | Export all produced a parseable presetcam.config with 34 assistant entries, builtInChanges and presets. Four values matched UI baseline. | No valid or corrupted import attempted; no user library overwritten. | — | presetcam-config-20261221-1939.json | 939ae2f |
| K06 | Partial | QR and Lightroom import | Generated a QR from built-in Daily and read its screenshot back through the app picker. Read-back UI: Add this preset?; Daily; Cancel; Add | No duplicate preset added; Lightroom XMP import not tested. | R19 | QR code for Daily; on-device QR decoder and confirmation UI | 939ae2f |
| L01 | Partial | Look: Original | Original selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=NONE. At 4096 evenly spaced pixels: 10 with any channel at 255, 0 at 0, 157 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210036_115.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L02 | Partial | Look: Natural | Natural selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=NATURAL. At 4096 evenly spaced pixels: 7 with any channel at 255, 3 at 0, 93 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210044_138.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L03 | Partial | Look: Rich contrast | Rich contrast selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=RICH. At 4096 evenly spaced pixels: 827 with any channel at 255, 1627 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210054_831.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L04 | Partial | Look: Bright & airy | Bright & airy selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=BRIGHT. At 4096 evenly spaced pixels: 2213 with any channel at 255, 0 at 0, 517 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210105_999.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L05 | Partial | Look: Warm film | Warm film selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=WARM_FILM. At 4096 evenly spaced pixels: 339 with any channel at 255, 39 at 0, 1 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210117_026.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L06 | Partial | Look: Cool | Cool selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=COOL. At 4096 evenly spaced pixels: 48 with any channel at 255, 33 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210204_766.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L07 | Partial | Look: Matte fade | Matte fade selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=MATTE. At 4096 evenly spaced pixels: 0 with any channel at 255, 0 at 0, 1 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210217_395.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L08 | Partial | Look: Teal & orange | Teal & orange selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TEAL_ORANGE. At 4096 evenly spaced pixels: 408 with any channel at 255, 928 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210439_801.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L09 | Partial | Look: Night tungsten | Night tungsten selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=NIGHT_TUNGSTEN. At 4096 evenly spaced pixels: 305 with any channel at 255, 1352 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210453_662.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L10 | Partial | Look: Golden hour | Golden hour selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=GOLDEN. At 4096 evenly spaced pixels: 1167 with any channel at 255, 350 at 0, 1 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210504_280.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L11 | Partial | Look: Flat | Flat selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=FLAT_LOG. At 4096 evenly spaced pixels: 0 with any channel at 255, 0 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210518_788.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L12 | Partial | Look: Fresh food | Fresh food selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=FRESH_FOOD. At 4096 evenly spaced pixels: 1647 with any channel at 255, 789 at 0, 200 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210529_761.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L13 | Partial | Look: Soft pastel | Soft pastel selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=SOFT_PASTEL. At 4096 evenly spaced pixels: 1156 with any channel at 255, 0 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210543_549.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L14 | Partial | Look: Tungsten cinema | Tungsten cinema selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TUNGSTEN_CINEMA. At 4096 evenly spaced pixels: 249 with any channel at 255, 636 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210555_002.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L15 | Partial | Look: Bleach bypass | Bleach bypass selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=BLEACH_BYPASS. At 4096 evenly spaced pixels: 0 with any channel at 255, 2 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210609_803.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L16 | Partial | Look: Mono red filter | Mono red filter selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=MONO_RED. At 4096 evenly spaced pixels: 1 with any channel at 255, 1 at 0, 4096 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210621_388.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L17 | Partial | Look: Toned mono | Toned mono selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TONED_MONO. At 4096 evenly spaced pixels: 0 with any channel at 255, 0 at 0, 2377 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210635_956.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L18 | Partial | Look: Vivid pop | Vivid pop selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=VIVID_POP. At 4096 evenly spaced pixels: 1949 with any channel at 255, 774 at 0, 11 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210647_552.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L19 | Partial | Look: True tone | True tone selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TRUE_TONE. At 4096 evenly spaced pixels: 700 with any channel at 255, 1479 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210702_284.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L20 | Partial | Look: Soft glow | Soft glow selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=SOFT_GLOW. At 4096 evenly spaced pixels: 950 with any channel at 255, 14 at 0, 0 with R=G=B. | Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established. | R16 | PC_20261221_210713_597.jpg; decoded JPEG pixels, capture XMP and Daily read-back | 939ae2f |
| L21 | Partial | Skin tones under every hue-shifting look | At 100% strength, 136/160 synthetic swatch/look pairs exceeded either the 5-degree OKLab hue threshold or the 0.85-1.18 chroma-ratio range at the LUT stage. Range of ratios: 0.009-3.023. Maximum angle 172.74 degrees (Cool on nearly neutral dark 292420; hue is … | Measurements from resident phone LUTs, not photos or full GPU outputs. Ten digital swatches under one input transform do not establish skin rendition under warm/cool/mixe… | R13 | Installed 939ae2f: read-only debugger snapshot of all 16 non-mono graded 33x33x33 RGBA lookup tables; trilinear lookup a… | 939ae2f |
| L22 | Partial | Look strength 0 to 150 percent | Applied the installed shader LUT-stage calculation to the exact resident atlases at 50%, 100%, 150%. All 160 swatch/look pairs changed from 50% to 100%. From 100% to 150%, 125/160 differed by at least one 8-bit RGB code; largest single-channel difference 17. T… | Controlled same-input stage test, not slider interaction or saved skin pixels. Later rendering stages and actual portrait appearance not assessed. | R13 | Installed 939ae2f: read-only debugger snapshot of all 16 non-mono graded 33x33x33 RGBA lookup tables; trilinear lookup a… | 939ae2f |
| M01 | Partial | Smart photo | Super-resolution Smart saved (27953 ms, 5774x4330). | Normal Smart timing recorded in F04; quality comparison needs a handheld A/B. [phone thermal status 1] | R1 | events.log | 64fc83c |
| M03 | Partial | HDR merge | P51 logged HDR saved from 3 frames; merge 11615 ms, save 233 ms, decoded JPEG at 4080x3060. | Did not compare a controlled backlit scene to single frame or assess halos. | — | events.log and PC_20261221_192704_252.jpg | 939ae2f |
| M07 | Partial | Bracket, panorama, time-lapse, multi-exp… | AEB 3 produced distinct EXIF ISO x seconds: 4.63 (-1EV), 9.27 (0EV), 18.55 (+1EV). Time-lapse saved 116 frames/3.867 s. Two presses with Multiple exposure enabled produced: PC_20261221_213116_513.jpg; PC_20261221_213126_901.jpg; PC_20261221_213132_801_multi.jp… | Restored Multiple exposure off. Panorama with a physical pan and scene-dependent blend quality not tested. | — | PC_20261221_213015_231 bracket files; PC_20261221_212920_554.mp4; PC_20261221_213116_513.jpg; PC_20261221_213126_901.jpg… | 939ae2f |
| M08 | Partial | Out-of-memory path | A real OOM during the 16-frame Tripod Night RAW JPEG stage saved a one-frame JPEG fallback. Normal Smart likewise saved a one-frame JPEG after OOM on 331dd56. | Fallback saves verified in app logs and gallery listing; sharpest-frame choice and visible fallback message not verified. | R1 | events.log (17:47 and 17:53); errors.log; gallery file listing | 939ae2f |
| N02 | Partial | Super-resolution quality | Same text/cloth setup. Normal Smart acquired 4 frames, ran out of memory and saved a 4080x3060 single-frame fallback. Static lab super-resolution saved 5774x4330 from 4 frames, agreement 94%. Native 256x256 center mean horizontal luma gradient: 12.549 vs 8.394… | No valid normal four-frame reference and no verified handheld export. Native gradient is not resolving power or evidence of better detail. No pass for texture or halos; l… | R1 | PC_20261221_223043_034.jpg, PC_20261221_223206_693.jpg; events.log 22:30:43-22:33:58. | 939ae2f |
| N05 | Partial | RAW developer against the phone decoder | Same Daylight RAW DNG with +0.10 EV exported twice. Flag OFF then ON: PC_EDIT_20261221_220549.jpg 4064x3044, orientation=1, mean RGB=141/150.1/128.4; PC_EDIT_20261221_220636.jpg 3060x4080, orientation=1, mean RGB=81.8/89.2/77. ON run logged PresetCam developme… | The platform-decoded edit export is sideways relative to the camera JPEG; the PresetCam developer output has portrait dimensions. Do not equate editor-shell readiness wit… | R15 | PC_20261221_185049_375.dng; both named exports; events.log 22:06:21; PC_20261221_185049_375.jpg | 939ae2f |
| N06 | Partial | RAW developer fallback | With own RAW developer verified ON, a JPEG copied to .dng (MediaStore MIME image/x-adobe-dng) opened in the editor and Exposure responded. Same PID throughout; restored flag OFF. | No fallback reason found in app events/errors during trial. File opened, but which decoder handled it is unproven. No non-Bayer fixture tested. | R15 | PC_TEST_N06_50c98bab.dng; MediaStore 29699; UI and diagnostics 21:15-21:16 | 939ae2f |
| N13 | Partial | Noise profile in merged RAW | Confirmed Tripod night RAW preset. RAW merge wrote 16 frames in 25383 ms. Fresh merged DNG contains NoiseProfile. The separate JPEG merge ran out of memory and saved a one-frame fallback. | DNG tag verified; independent RAW development and paired noise measurement still pending. | R1 | events.log, errors.log, PC_20261221_175231_343.dng | 939ae2f |
| N20 | Partial | Edit provenance in XMP | The decoded +0.75 EV edit copy has XMP Generated=false, Reconstructed=false and Reshaped=false. Denoise + AI 2x copy decoded at 6120x8160; XMP Generated=false, Reconstructed=true, Reshaped=false. Eraser-only decoded JPEG: presetcam:Generated="true", presetcam:… | Four edit types now have file provenance evidence. Not all four were separately opened in Gallery; other flags on Slim were not inspected. | — | PC_20261221_193333_352.jpg; PC_EDIT_20261221_193514.jpg; PC_EDIT_20261221_203910.jpg; PC_EDIT_20261221_204011.jpg; user-… | 939ae2f |
| N21 | Partial | Personal-use models switch | Toggled the actual Personal-use models switch from off to on, closed and reopened Models: checked=true. Sheet explained non-commercial licensing and listed only three MIT/BSD models, 79 MB installed. | Sheet showed Saved list, offline. No rejected-list text visible; cannot verify current remote catalog. Restored switch off. | — | Editor > AI > Models on device (20:36) | 939ae2f |
| N22 | Partial | Flat to standard LUT export | Export completed: LUT_3D_SIZE 33, 35937 numeric RGB rows, expected 35937. | Header and payload validated; visual Flat-to-standard grading in an independent editor not checked. | — | presetcam-flat-to-standard.cube | 939ae2f |
| N23 | Partial | Extract contents and round trip | Extract JSON parsed: format=presetcam.extract, version=2, buildCommit=939ae2f0bd9ff6940187d63336fb5c5d8198049f, matching APK hash=True, 18/20 looks have lutSkin; Bleach bypass exception: Bleach bypass desaturates everything, skin included; full protection woul… | Diagnostic extract is distinct from an importable configuration; no backup restore performed. | — | presetcam-extract-20261221-1928.json | 939ae2f |
| N24 | Partial | Flat look label | The on-phone looks strip reads Flat. Cinematic flat output independently measured as hvc1 2160x3840 with colr transfer=18 (HLG). | Look strip and saved transfer verified; did not inspect the preset info sheet. | — | Rear PHOTO looks list; PC_20261221_191553_021.mp4 (P27) | 939ae2f |
| N25 | Partial | arm64-only build | No missing-library error after the camera, merges, RAW and super-resolution ran. | ML Kit faces and LiteRT AI not exercised in the batch. [phone thermal status 1] | — | errors.log | 331dd56 |
| N26 | Partial | Error log after the batch | errors.log now: 8x ERROR [CameraEngine] Adaptive detail not applied; 15x ERROR [Stack] Merge out of memory; 2x ERROR [CameraEngine] Zoom not applied; 9x ERROR [CameraEngine] Use case combination rejected; 1x ERROR [Panorama] Turn the phone slowly to one side t… | Re-read after the whole batch. [phone thermal status 1] | R14 | errors.log | 64fc83c |
| N27 | Partial | RAW from all four lenses (after the lens… | 3x retest still produced a 6.3 mm DNG from lens 5; lens 6 refused to stream. | Earlier build 331dd56: 0.6x / 1x / 3x / 5x = 2.2 / 6.3 / 6.3 / 18.6 mm. Only 3x was rerun on 939ae2f. | R3 | events.log, DNG focal length tag | 939ae2f |
| P01 | Partial | Preset: Daily | Saved PC_20261221_231335_514.jpg 4080x3060 5273 KB; 0 new errors; read-back Daily: as planned ; 2026-12-21 23:13:35.515 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P02 | Partial | Preset: Daylight RAW | Saved PC_20261221_231402_902.jpg 4080x3060 6721 KB + DNG PC_20261221_231402_902.dng; 0 new errors; read-back Daylight RAW: as planned ; 2026-12-21 23:14:02.903 INFO [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P03 | Partial | Preset: Portrait 3x | Saved PC_20261221_231419_883.jpg 4080x3060 1345 KB; 0 new errors; read-back Portrait 3x: as planned ; 2026-12-21 23:14:19.884 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P04 | Partial | Preset: Night | Saved PC_20261221_231436_581.jpg 4080x3060 2436 KB; 0 new errors; read-back Night: as planned ; 2026-12-21 23:14:36.581 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P05 | Partial | Preset: Tripod night RAW | Saved + DNG PC_20261221_235323_878.dng; 0 new errors; no read-back line; 2026-12-21 23:53:23.879 INFO [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false . Warnings on screen: Phone is near its heat limit: saving power to keep shooting. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1] | R9 | adb pull, events.log | 64fc83c |
| P06 | Partial | Preset: Action | Saved PC_20261221_231923_129.jpg 4080x3060 5903 KB; 0 new errors; read-back Action: as planned ; 2026-12-21 23:19:23.130 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: Limits of this shot / • Too dark for these setting… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P07 | Partial | Preset: Zoom 5x | Saved PC_20261221_231940_392.jpg 4080x3060 2980 KB; 0 new errors; read-back Zoom 5x: as planned ; 2026-12-21 23:19:40.392 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P09 | Partial | Preset: Golden hour | Saved PC_20261221_232658_744.jpg 4080x3060 1274 KB + DNG PC_20261221_232658_744.dng; 0 new errors; read-back Golden hour: as planned ; 2026-12-21 23:26:58.745 INFO [CameraEngine] Capture RAW_JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P10 | Partial | Preset: Landscape | Saved PC_20261221_232716_073.jpg 4080x3060 6274 KB + DNG PC_20261221_232716_073.dng; 0 new errors; read-back Landscape: as planned ; 2026-12-21 23:27:16.073 INFO [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false . Warnings on screen: Limits of … | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P11 | Partial | Preset: Architecture 0.6x | Saved PC_20261221_232732_931.jpg 4080x3060 5038 KB + DNG PC_20261221_232732_931.dng; 0 new errors; read-back Architecture 0.6x: as planned ; 2026-12-21 23:27:32.932 INFO [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false . Warnings on screen: no… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P12 | Partial | Preset: Portrait 3x warm | Saved PC_20261221_232750_248.jpg 4080x3060 5039 KB + DNG PC_20261221_232750_248.dng; 0 new errors; read-back Architecture 0.6x: as planned ; 2026-12-21 23:27:50.248 INFO [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false . Warnings on screen: no… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | Harness: rerun | adb pull, events.log | 64fc83c |
| P13 | Partial | Preset: Food | Saved PC_20261221_232826_822.jpg 4080x3060 1340 KB; 0 new errors; read-back Food: as planned ; 2026-12-21 23:28:26.823 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: 2x is a crop of the 1x lens: slightly softer detail t… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P14 | Partial | Preset: Close-up / macro | Saved PC_20261221_232843_830.jpg 4080x3060 5444 KB; 0 new errors; read-back Close-up / macro: as planned ; 2026-12-21 23:28:43.831 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P15 | Partial | Preset: Concert | Saved PC_20261221_232928_649.jpg 4080x3060 3865 KB + DNG PC_20261221_232928_649.dng; 0 new errors; read-back Concert: as planned ; 2026-12-21 23:29:28.650 INFO [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false . Warnings on screen: 2x is a crop… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P16 | Partial | Preset: Kids & pets | Saved PC_20261221_232945_896.jpg 4080x3060 5723 KB; 0 new errors; read-back Kids & pets: as planned ; 2026-12-21 23:29:45.896 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: For this light the shutter is 1/250 instead o… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P17 | Partial | Preset: Night city | Saved PC_20261221_233030_176.jpg 4080x3060 1323 KB; 0 new errors; read-back Night city: as planned ; 2026-12-21 23:30:30.177 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P18 | Partial | Preset: Selfie natural | New photo: PC_20261222_000833_923.jpg; 0 new errors; INFO [CameraEngine] Read-back Selfie natural: as planned | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R10 | events.log, saved file | 64fc83c |
| P19 | Partial | Preset: Selfie bright | New photo: PC_20261222_000850_091.jpg; 0 new errors; INFO [CameraEngine] Read-back Selfie bright: as planned | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R10 | events.log, saved file | 64fc83c |
| P20 | Partial | Preset: Selfie warm glow | New photo: PC_20261222_000905_484.jpg; 0 new errors; INFO [CameraEngine] Read-back Selfie warm glow: as planned | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R10 | events.log, saved file | 64fc83c |
| P21 | Partial | Preset: Selfie portrait | New photo: PC_20261222_000924_682.jpg; 0 new errors; INFO [CameraEngine] Read-back Selfie portrait: as planned | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R10 | events.log, saved file | 64fc83c |
| P22 | Partial | Preset: Selfie beauty | New photo: PC_20261222_000957_687.jpg; 0 new errors; no read-back line | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R12 | events.log, saved file | 64fc83c |
| P23 | Partial | Preset: Selfie night | New photo: PC_20261222_001020_280.jpg; 0 new errors; INFO [CameraEngine] Read-back Selfie night: as planned | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R10 | events.log, saved file | 64fc83c |
| P24 | Partial | Preset: Reels 1080p | Recorded PC_20261221_234152_073.mp4: 12 s, 1080x1920, 28302 KB, 0 new errors. Warnings on screen: Phone is near its heat limit: saving power to keep shooting. | Saved and error-free; frame rate, codec and picture not judged (no ffprobe). [thermal 1] | R5 | adb pull, mp4 header | 64fc83c |
| P32 | Partial | Preset: Beauty portrait | Saved PC_20261221_233047_352.jpg 4080x3060 1210 KB; 0 new errors; read-back Beauty portrait: as planned ; 2026-12-21 23:30:47.352 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P33 | Partial | Preset: Vivid everyday | Saved PC_20261221_233130_984.jpg 4080x3060 1385 KB; 0 new errors; read-back Vivid everyday: as planned ; 2026-12-21 23:31:30.985 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P34 | Partial | Preset: True tone | Saved PC_20261221_233218_948.jpg 4080x3060 1394 KB; 0 new errors; read-back True tone: as planned ; 2026-12-21 23:32:18.948 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P35 | Partial | Preset: Mono street | Saved PC_20261221_233236_136.jpg 4080x3060 2343 KB; 0 new errors; read-back Mono street: as planned ; 2026-12-21 23:32:36.136 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P36 | Partial | Preset: Film 400 | Saved PC_20261221_233327_600.jpg 4080x3060 2392 KB; 0 new errors; read-back Film 400: as planned ; 2026-12-21 23:33:27.601 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P37 | Partial | Preset: Vivid | Saved PC_20261221_234906_560.jpg 4080x3060 1399 KB; 0 new errors; read-back Vivid: as planned ; 2026-12-21 23:49:06.561 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: Phone is near its heat limit: saving power to keep s… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1] | — | adb pull, events.log | 64fc83c |
| P38 | Partial | Preset: Muted fade | Saved PC_20261221_233436_181.jpg 4080x3060 1751 KB; 0 new errors; read-back Muted fade: as planned ; 2026-12-21 23:34:36.182 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P39 | Partial | Preset: Selfie B&W | New photo: PC_20261222_001101_968.jpg; 0 new errors; INFO [CameraEngine] Read-back Selfie B&W: as planned | Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera. | R10 | events.log, saved file | 64fc83c |
| P40 | Partial | Preset: Cinematic B&W | Recorded PC_20261221_234557_883.mp4: 12 s, 1080x1920, 22285 KB, 0 new errors. Warnings on screen: Phone is near its heat limit: saving power to keep shooting. | Saved and error-free; frame rate, codec and picture not judged (no ffprobe). [thermal 1] | R5 | adb pull, mp4 header | 64fc83c |
| P44 | Partial | Preset: Moon | Saved PC_20261221_233455_524.jpg 4080x3060 1381 KB; 0 new errors; read-back Moon: as planned ; . Warnings on screen: Limits of this shot / • 10x is a crop of the 5x lens, so fine detail is softer than an optical zoom. / • Too dark for these settings: the photo… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P45 | Partial | Preset: Sport 5x | Saved PC_20261221_233548_089.jpg 4080x3060 3328 KB; 0 new errors; read-back Sport 5x: as planned ; 2026-12-21 23:35:48.089 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: Limits of this shot / • Too dark for these setti… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P46 | Partial | Preset: Street zone focus | Saved PC_20261221_233604_787.jpg 4080x3060 6243 KB; 0 new errors; read-back Street zone focus: as planned ; 2026-12-21 23:36:04.788 INFO [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false . Warnings on screen: Limits of this shot / For this light the… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P47 | Partial | Preset: Backlit portrait | Saved PC_20261221_233621_641.jpg 4000x3000 3561 KB; 0 new errors; read-back Backlit portrait: as planned ; 2026-12-21 23:36:21.642 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P48 | Partial | Preset: Snow & beach | Saved PC_20261221_233712_298.jpg 4080x3060 5516 KB; 0 new errors; read-back Snow & beach: as planned ; 2026-12-21 23:37:12.298 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: none. | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0] | — | adb pull, events.log | 64fc83c |
| P51 | Partial | Preset: HDR merge | Saved PC_20261221_235221_662.jpg 4080x3060 3129 KB; 0 new errors; read-back HDR merge: as planned ; 2026-12-21 23:52:21.663 INFO [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false . Warnings on screen: Phone is near its heat limit: saving power to k… | Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1] | — | adb pull, events.log | 64fc83c |
| Q01 | Partial | Against Samsung Camera: Daylight portrai… | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q02 | Partial | Against Samsung Camera: Shade portrait | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q03 | Partial | Against Samsung Camera: Tungsten indoor … | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q04 | Partial | Against Samsung Camera: Mixed-light port… | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q05 | Partial | Against Samsung Camera: Backlit portrait | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q06 | Partial | Against Samsung Camera: Dark skin, warm … | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q07 | Partial | Against Samsung Camera: Light skin, warm… | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q08 | Partial | Against Samsung Camera: Moving child or … | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q09 | Partial | Against Samsung Camera: Fast action | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q10 | Partial | Against Samsung Camera: Concert with sta… | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q11 | Partial | Against Samsung Camera: Night street wit… | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q12 | Partial | Against Samsung Camera: Tripod night lan… | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q13 | Partial | Against Samsung Camera: High-dynamic-ran… | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q14 | Partial | Against Samsung Camera: Architecture wit… | Same desk scene shot from the PC in both apps. 0.6x - Samsung: 4000x3000 2590 KB, luma 144.1, sat 6.5%, clip hi 0.02% lo 0%, edge 6.56 / PresetCam: 4080x3060 5121 KB, luma 146, sat 9.2%, clip hi 0.03% lo 0%, edge 6.75 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q15 | Partial | Against Samsung Camera: Ultra-wide close… | Same desk scene shot from the PC in both apps. 0.6x - Samsung: 4000x3000 2590 KB, luma 144.1, sat 6.5%, clip hi 0.02% lo 0%, edge 6.56 / PresetCam: 4080x3060 5121 KB, luma 146, sat 9.2%, clip hi 0.03% lo 0%, edge 6.75 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q16 | Partial | Against Samsung Camera: Food with mixed … | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| Q17 | Partial | Against Samsung Camera: Fine hair, fabri… | User set up printed text and cloth under steady light. Samsung rear 1x and Daily rear 1x shots five seconds apart: displayed 3000x4000 vs 3060x4080. Across 14400 normalized central-grid samples, luminance correlation 0.984; mean luma 147.8 vs 143.9; any channe… | Real paired cloth scene, not all required hair/fabric/foliage subjects. Clipping and normalized luminance do not determine true fine-detail or colour accuracy. No overall… | — | 20261221_223012.jpg (Samsung) and PC_20261221_223017_236.jpg (Daily) | 939ae2f |
| Q18 | Partial | Against Samsung Camera: Moon against dar… | Same desk scene shot from the PC in both apps. 5x - Samsung: 4000x3000 3353 KB, luma 112.2, sat 13.9%, clip hi 0.03% lo 0%, edge 10.13 / PresetCam: 4080x3060 5590 KB, luma 100.9, sat 20.4%, clip hi 0.02% lo 0%, edge 10.32 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | R16 | pulled JPEG pair | 64fc83c |
| Q19 | Partial | Against Samsung Camera: Reflections and … | Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 / PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44 | The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare. | — | pulled JPEG pair | 64fc83c |
| R02 | Partial | Rotation, split screen, lock screen | Requested landscape on the rear camera. Android reported SCREEN_ORIENTATION_PORTRAIT and actual rotation 0 throughout. Rear ISO and shutter controls remained accessible. Restored original free rotation and user_rotation=0. | No actual landscape transition occurred; physical rotation, split screen and lock/unlock recovery are not verified. | — | ADB window displays, wm user-rotation and guarded viewfinder accessibility checks at 22:11-22:12. | 939ae2f |
| R04 | Partial | Heat | During ordinary testing the app logged SAVING to COOLING (thermal=1, headroom 0.855), then COOLING to SAVING (0.769). During the shooting-mode sweep it logged NORMAL to SAVING for heat before the Auto merge. | No deliberate thermal stress or ten-minute recording. Power-state changes do not prove reduced merge work or a user-visible notice. | R17 | PowerCare events 21:02:55, 21:04:16, 22:12:53 | 939ae2f |
| R06 | Partial | Camera used by another app | Samsung Camera owned device 20 and saved a rear photo. Switching to PresetCam produced a Samsung disconnect and a PresetCam device 0 connect in the same second. PresetCam saved a valid 3060x4080 displayed JPEG about three seconds later. | Normal foreground handoff works. Android released the other client; no simultaneous ownership conflict occurred, so the in-use warning was not tested. | — | CameraService 22:30:14; Samsung 20261221_223012.jpg and Daily PC_20261221_223017_236.jpg | 939ae2f |
| R07 | Partial | Thirty captures in a row | 30 spaced Daily Single shutter presses, 30 new JPEGs, same PID=True. PSS KiB at 0/5/10/15/20/25/30: 344498, 433922, 373672, 353337, 452881, 390854, 401640; preview buffers/s per interval: 30.01, 30.01, 30.01, counter reset (invalid interval), 24.01, 24.01. | 4.2 s between inputs plus ADB/sampling overhead. Preview counter reset between shots 15 and 20; excluded that interval. Later intervals measured 24 vs 30 buffers/s earlie… | — | PC_20261221_194703_566.jpg through PC_20261221_194915_871.jpg; device preview counters and dumpsys meminfo | 939ae2f |
| S02 | Partial | Installed APK hash equals the extract | Installed APK sha256 a93f4008d742 equals the file the phone downloaded from the CI release. | Comparison with the apkSha256 inside an Extract file is still to do. [phone thermal status 0] | — | adb sha256sum | 64fc83c |
| S03 | Partial | First launch and permissions | App launched and the camera ran without a crash. | Permissions were already granted, so the first-run prompts were not exercised. | — | UI dump | 2db4fd9 |
| S05 | Partial | Clean log and known lab flags | Read all three lab flags directly after the batch: super_resolution=false, keep_raw_bursts=false, own_raw_developer=false. Existing errors.log was 178136 bytes and retained. | Did not erase diagnostic history or assert a clean-log start. Batch attribution used device timestamps and individual media IDs. | — | Read-only lab preferences and errors.log byte count, 22:24. | 939ae2f |
| ST01 | Partial | Setting: sharpening | Changed via UI, force-stopped and relaunched; fresh extract reports FULL. No controlled sharpness comparison. | Tested in a shared restart batch. Restored and checked original UI value. | — | presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48 | 939ae2f |
| ST02 | Partial | Setting: noiseReduction | Changed via UI, force-stopped and relaunched; fresh extract reports MINIMAL. No controlled noise/texture comparison. | Tested in a shared restart batch. Restored and checked original UI value. | — | presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48 | 939ae2f |
| ST03 | Partial | Setting: autoLensSwitching | Changed via UI, force-stopped and relaunched; fresh extract reports true. Camera rebound with lens=auto; no lighting or distance change to trigger actual physical switching. | Tested in a shared restart batch. Restored and checked original UI value. | — | presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48 | 939ae2f |
| ST04 | Partial | Setting: capturePriority | Changed via UI, force-stopped and relaunched; fresh extract reports SPEED. No matched quality/speed exposure pair. | Tested in a shared restart batch. Restored and checked original UI value. | — | presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48 | 939ae2f |
| ST06 | Partial | Setting: ultraHdrPriority | Changed via UI, force-stopped and relaunched; fresh extract reports ULTRA_HDR. Tested at 1x; no lens-priority conflict induced. | Tested in a shared restart batch. Restored and checked original UI value. | R7 | presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48 | 939ae2f |
| ST07 | Partial | Setting: gradeVendorPhotos | Changed via UI, force-stopped and relaunched; fresh extract reports true. No vendor Night or Portrait comparison in this batch. | Tested in a shared restart batch. Restored and checked original UI value. | — | presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48 | 939ae2f |
| ST08 | Partial | Setting: looksKeepUltraHdr | Changed via UI, force-stopped and relaunched; fresh extract reports false. No active-look HDR comparison in this batch. | Tested in a shared restart batch. Restored and checked original UI value. | R7 | presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48 | 939ae2f |
| ST09 | Partial | Setting: videoStabilization | Super steady persisted in the settings extract and bound as stab=SUPER_STEADY on the rear UHD recording. Restored Standard. | Walking footage or a repeatable motion rig is needed to verify stabilization strength and crop. | R19 | PC_20261221_211724_925.mp4; presetcam-extract-20261221-2117.json; events.log 21:17:19 | 939ae2f |
| ST11 | Partial | Setting: grid | Grid changed from 3x3 to Square. Restarted app and verified grid=SQUARE in fresh extract, then restored 3x3. | Square line positions were not visually measured. | — | presetcam-config-20261221-1939.json; presetcam-extract-20261221-1941.json; camera UI before/after restart | 939ae2f |
| ST12 | Partial | Setting: flash | Preset flash changed Off to Auto and camera showed Auto after restart. Global flash entry in Extract remained OFF. Auto, on and off captures recorded separately in C10. | Tested preset override, not a verified change to global flash; restored flash off. | — | presetcam-extract-20261221-2127.json; C10 | 939ae2f |
| ST13 | Partial | Setting: protectSkinTones | protectSkinTones=false persisted. No lit face or controlled hue comparison. | Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter. | R13 | presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_… | 939ae2f |
| ST14 | Partial | Setting: antiBanding | antiBanding=HZ_50 persisted. No controlled flickering light for a banding comparison. | Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter. | — | presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_… | 939ae2f |
| ST15 | Partial | Setting: haptics | Disabled haptic feedback; fresh extract after restart showed haptics=false. Restored switch on. | Tactile feedback cannot be felt over ADB. | — | presetcam-extract-20261221-2113.json | 939ae2f |
| ST19 | Partial | Setting: burstOnHold | Selected Burst photos instead of Record a video; after restart shutter read Hold for burst. A 1.8 s hold saved one JPEG; log said Burst ended after 0 photos before save. Extract burstOnHold=true in both baseline and burst modes; does not distinguish them. | Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter. | R11 | presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_… | 939ae2f |
| ST20 | Partial | Setting: quickShutter | quickShutter=false persisted. Press-versus-release capture timing not independently measured. | Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter. | — | presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_… | 939ae2f |
| ST24 | Partial | Setting: shutterSound | Shutter sound changed from off to on, survived restart and extracted as true. Rear captures completed. Restored off. | No independent microphone or listener confirmed sound. | — | presetcam-extract-20261221-2127.json; C10 | 939ae2f |
| ST26 | Partial | Setting: keepRetouchOriginal | Keep original of retouched photos changed from on to off, survived restart and extracted as false. Restored on. | No face retouch was performed while original retention was disabled. | — | presetcam-extract-20261221-2127.json | 939ae2f |
| ST27 | Partial | Setting: locationTags | Fresh extract reports locationTags=false with coarse and fine permissions not granted. No EXIF GPS IFD pointer in any of four rear JPEGs from Photo, Beauty, Pro and Auto (13 IFD0 entries each). | Off path only. Did not enable location permissions or collect coordinates. | — | presetcam-extract-20261221-2221.json; C01 four decoded JPEGs 22:12-22:13 | 939ae2f |
| ST28 | Partial | Setting: focusEnhancer | focusEnhancer=false persisted; camera showed Focus enhancer: Off. A near-to-far physical test was not performed. | Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter. | — | presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_… | 939ae2f |
| ST33 | Partial | Setting: palmShutter | Enabled Palm shutter; after process restart camera reported Palm shutter on and extract palmShutter=true. Restored original off state. | No person presented an open palm beside their head; timer trigger not verified. | R19 | presetcam-extract-20261221-2113.json | 939ae2f |
| ST34 | Partial | Setting: voiceShutter | Enabled Voice shutter from off. After force-stop and restart, UI said Voice shutter listening; diagnostic explicitly reported on-device recogniser. Fresh Extract had voiceShutter=true, defaultValue=false. Restored switch off and verified unchecked. | No spoken command provided; did not establish that speech fired a shutter. | R19 | presetcam-extract-20261221-2221.json; Gestures 22:21:04 and 22:21:07 | 939ae2f |
| V02 | Partial | HLG 10-bit | Two real HEVC clips carry 10-bit HEVC, BT.2020 primaries and HLG transfer. One was Standard and one Super steady. | Stabilization off and visual HDR playback not yet verified. | — | MP4 sample entries; media IDs 29564 and 29566 | 939ae2f |
| V03 | Partial | Stabilisation | Standard and Super steady both finalized playable-format tracks: 278 frames/9.264 s and 281/9.367 s respectively. | Actual walking steadiness and front-camera warning not verified. | R19 | Finalized MP4s, IDs 29569 and 29571 | 939ae2f |
| V05 | Partial | Pro video overlays | Exercised Zebra 95, false colour, waveform/RGB parade, and frame lines on rear Pro video. UI changed to Parade and 2.39:1 frame lines. | No calibrated highlight target or external scope comparison; control response does not establish overlay accuracy. | — | Rear Pro video UI 20:52-20:53 | 939ae2f |
| V06 | Partial | Audio | Locally decoded the normal rear video audio to 48 kHz stereo PCM: 220160 frames per channel, peak magnitude 0.134, RMS 0.0120, zero samples at or above full scale. | Short ambient clip. Digital peak check does not exclude upstream clipping. No controlled speech, wind, voice-isolation A/B or external microphone tested. | — | PC_20261221_221245_775.mp4; local OfflineAudioContext decode, no playback or upload. | 939ae2f |
| V07 | Partial | Dual, snapshots, time-lapse | Rear snapshot during a 9.464 s 4K recording published a separate 3840x2160 JPEG. Rear time-lapse recorded for ~15.9 s and finalized with 116 frames in 3.867 s, 30 fps, audio=False. | Dual camera excluded to honor no front camera. Playback not visually judged. | — | PC_20261221_212905_143_still.jpg; PC_20261221_212902_529.mp4; PC_20261221_212920_554.mp4; MediaStore and MP4 track table… | 939ae2f |
| V08 | Partial | Codec, transfer, bitrate | 4K HLG UI clip: hvc1, HEVC Main 10 (profile 2, 10-bit), BT.2020 primaries 9, HLG transfer 18. 228 video samples, 56572572 video-only bytes over 7.597466666666667 s; average 59.57 Mbps. | Read MP4 configuration, sample sizes and timing directly. HLG label matches transfer; no numeric bitrate target was displayed for comparison. Not an ffprobe or playback t… | — | PC_20261221_211724_925.mp4; verified rear 4K/HLG UI and binding (ST10); hvcC/colr/stsz/stts | 939ae2f |
| Q20 | Skipped | Against Samsung Camera: Low-light selfie | Not executed: front-camera tests excluded by user. | Scope exclusion, not a test result. | In person | User requested to keep skipping the front camera. | 939ae2f |
| ST25 | Skipped | Setting: mirrorSelfies | Not executed: front-camera tests excluded by user. | Scope exclusion, not a test result. | In person | User requested to keep skipping the front camera. | 939ae2f |
| V09 | Skipped | Ten minutes continuous | Retest: finalized 3840x2160 avc1, 9173 frames in 305.665 s (30.01 fps), audio=True. At 20:49:06.336 pointer up preceded STOPPING at .339. Earlier attempt ended similarly after 77.474 s. No stop sent by the monitor in either attempt. | K: skipped at user request; do not retry. Both measured files short of 600 s; pointer source not identified. Sampled thermal status 0 while recording, status 1 after seco… | R18 | PC_20261221_204054_798.mp4; PC_20261221_204400_573.mp4; finalized MP4 track tables, MediaStore, Recorder and pointer log… | 939ae2f |


---

## Appendix B — every non-Pass test in full, with its images

Order: Fail, Blocked, Skipped, Partial. Images are 640-px copies in `docs/evidence/`; the full-resolution originals (434 photos/DNGs, Samsung pairs, all diagnostic logs) are on the PC in `C:\Users\salahhou.LS\PresetCamEvidence`. Videos were not kept (size).

### C01 — Shooting modes

**Status:** Fail · **Priority:** P0 · **Area:** Photo capture · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 22:14 · **Who:** Auto · **Spec:** S3

**What it checks.** Auto, Photo, Video, Pro, Pro video and Beauty all work.

**Preconditions.** Camera open.

**Steps.**

    1. Select each mode
    2. Wait for the preview
    3. Capture

**Expected.** Each opens, previews and captures without error.

**What happened.**

> All six rear modes opened and saved. Photo, Beauty, Pro and Auto produced decodable 4080x3060 JPEGs. Video and Pro Video finalized 3840x2160 AVC with audio: 140 frames/4.665 s and 144 frames/4.798 s. Auto requested a four-frame Smart capture but the merge ran out of memory and the app logged a one-frame save.

**Remarks / gap.** Fails the every-mode-without-error criterion despite a readable Auto fallback. Beauty saw no face; this is a mode smoke test, not a retouch quality check. Returned to rear Photo/Daily.

**Evidence.** Events 22:12:29-22:13:47, MediaStore 29738-29744; JPEG decode and finalized MP4 sample tables.

### C03 — Lens lock follows the zoom

**Status:** Fail · **Priority:** P0 · **Area:** Photo capture · **Root cause:** R3 — 3x lens refused for RAW · **Build:** 939ae2f · **Tested:** 2026-12-21 17:50 · **Who:** Auto · **Spec:** B-09

**What it checks.** The locked lens must match the chosen pill.

**Preconditions.** Daylight RAW preset.

**Steps.**

    1. Shoot at each pill
    2. Read EXIF focal length

**Expected.** Different lenses for 0.6, 1, 3, 5.

**What happened.**

> At 3x, RAW+JPEG attempted lens 6 with photo=4080x3060, camera refused to stream, and read-back confirmed lens 5. Fresh DNG is 6.3 mm.

**Remarks / gap.** 3x JPEG preview bound lens 6; this retest isolates the RAW+JPEG failure.

**Evidence.** events.log, PC_20261221_174851_341.dng

**Other files (full size on the PC, not shown):** PC_20261221_174851_341.dng

### C04 — Ultra HDR per lens

**Status:** Fail · **Priority:** P1 · **Area:** Photo capture · **Root cause:** R7 — Ultra HDR and lens fallback · **Build:** 939ae2f · **Tested:** 2026-12-21 18:00 · **Who:** Auto · **Spec:** S15

**What it checks.** Ultra HDR is saved where the lens supports it and the app says so elsewhere.

**Preconditions.** Auto HDR on.

**Steps.**

    1. Shoot on 0.6, 1, 3 and 5
    2. Check the gain map
    3. Read the on-screen note

**Expected.** Gain map on ultra-wide and where available; a clear note on lenses without it.

**What happened.**

> Daily Single with Ultra HDR on: 0.6x produced a valid gain-map JPEG. At locked 1x and 3x the app promised standard JPEG and logged uhdr=false, but both saved files had HDR gain-map XMP, MPF and independently decodable auxiliary images. At 5x it switched to lens=auto and the saved HDR JPEG measured 7.9 mm, matching 3x rather than the 18.6 mm 5x RAW reference.

**Remarks / gap.** Output does not match the pre-shot warnings or 5x selection. Ultra HDR toggle restored to off.

**Evidence.** events.log; PC_20261221_175715_616.jpg; PC_20261221_175855_679.jpg; PC_20261221_175914_791.jpg; PC_20261221_175933_770.jpg

**Images.**

![PC_20261221_175715_616.jpg](evidence/PC_20261221_175715_616.jpg) ![PC_20261221_175855_679.jpg](evidence/PC_20261221_175855_679.jpg) ![PC_20261221_175914_791.jpg](evidence/PC_20261221_175914_791.jpg) ![PC_20261221_175933_770.jpg](evidence/PC_20261221_175933_770.jpg)

### C06 — Aspect and megapixels

**Status:** Fail · **Priority:** P2 · **Area:** Photo capture · **Root cause:** R8 — megapixel choice saves 1920x1440 · **Build:** 939ae2f · **Tested:** 2026-12-21 19:33 · **Who:** Auto · **Spec:** S2

**What it checks.** The chosen aspect and size are saved.

**Preconditions.** Camera open.

**Steps.**

    1. Choose 3:4, 9:16, 1:1, 16:9 and each listed size
    2. Shoot
    3. Read the pixel size

**Expected.** Saved size equals the choice.

**What happened.**

> 9:16 9M: 4000x2252 PC_20261221_193123_401.jpg; 1:1 12M: 3060x3060 PC_20261221_193137_736.jpg; 2:3 12M: 4080x2720 PC_20261221_193152_046.jpg; 3:4 12M: 4080x3060 PC_20261221_193206_454.jpg; 10MP: 1920x1440 PC_20261221_193236_866.jpg; 3MP: 1920x1440 PC_20261221_193257_398.jpg

**Remarks / gap.** The 1:1 chip displayed 12M but the file contains 9.36 MP. At 3:4 the driver offered three sizes; restored 3:4 12M after checking them. The aspect cycle offered 2:3 rather than a separate 16:9 choice.

**Evidence.** 9:16 9M: 4000x2252 PC_20261221_193123_401.jpg; 1:1 12M: 3060x3060 PC_20261221_193137_736.jpg; 2:3 12M: 4080x2720 PC_20261221_193152_046.jpg; 3:4 12M: 4080x3060 PC_20261221_193206_454.jpg; 10MP: 1920x1440 PC_20261221_193236_866.jpg; 3MP: 1920x1440 PC_20261221_193257_398.jpg

**Images.**

![PC_20261221_193123_401.jpg](evidence/PC_20261221_193123_401.jpg) ![PC_20261221_193137_736.jpg](evidence/PC_20261221_193137_736.jpg) ![PC_20261221_193152_046.jpg](evidence/PC_20261221_193152_046.jpg) ![PC_20261221_193206_454.jpg](evidence/PC_20261221_193206_454.jpg) ![PC_20261221_193236_866.jpg](evidence/PC_20261221_193236_866.jpg) ![PC_20261221_193257_398.jpg](evidence/PC_20261221_193257_398.jpg)

### C07 — Manual ISO, shutter, EV

**Status:** Fail · **Priority:** P1 · **Area:** Photo capture · **Root cause:** R4 — manual exposure lost before the still · **Build:** 939ae2f · **Tested:** 2026-12-21 19:38 · **Who:** Auto · **Spec:** S3.1

**What it checks.** EXIF matches what was set.

**Preconditions.** Pro mode.

**Steps.**

    1. Set ISO, shutter and EV
    2. Shoot
    3. Read EXIF

**Expected.** Values match within one third of a stop.

**What happened.**

> Delayed JPEG finalized: planned ISO 250, 1/400 s; EXIF ISO 476, 0.022450394 s (~1/45), EV 0. App read-back independently reported both mismatches. Frame stage took 54091 ms. Both exceed 1/3 stop.

**Remarks / gap.** File appeared during recovery to Auto; no second shutter press. Nonzero EV not established. ISO and shutter returned to Auto.

**Evidence.** PC_20261221_193712_236.jpg; events.log 19:38:08.192-193

**Images.**

![PC_20261221_193712_236.jpg](evidence/PC_20261221_193712_236.jpg)

### C14 — Front camera

**Status:** Fail · **Priority:** P1 · **Area:** Photo capture · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:12 · **Who:** Both · **Spec:** P

**What it checks.** Selfie mirroring, screen flash and presets work.

**Preconditions.** Front camera.

**Steps.**

    1. Switch camera
    2. Shoot with mirror on and off
    3. Use a Selfie preset

**Expected.** Mirror setting respected; skin natural.

**What happened.**

> On the front camera the app exposes no accessibility nodes (uiautomator, even with --windows, sees an empty ComposeView); on the rear camera the same screen exposes about 44. TalkBack users could not operate the front camera.

**Remarks / gap.** Found while automating the front presets; tests used OCR instead.

**Evidence.** uiautomator dumps

### C18 — Focus enhancer

**Status:** Fail · **Priority:** P2 · **Area:** Photo capture · **Root cause:** R14 — smaller defects · **Build:** 939ae2f · **Tested:** 2026-12-21 22:37 · **Who:** Both · **Spec:** S3.4

**What it checks.** A close subject switches to the close-focus lens.

**Preconditions.** Focus enhancer Auto.

**Steps.**

    1. Move the phone to 6 cm from an object
    2. Read the chip and status line

**Expected.** Close-up chip lights; status line names the lens.

**What happened.**

> With the user confirming printed text about 6 cm away, the rear 1x lens stayed locked and Focus enhancer: Auto stayed unlit, including after a center focus tap and repeated reads in Photo and Auto. Forcing close-up displayed Close-up: On, still with a 1x status readout.

**Remarks / gap.** Fails the automatic chip/lens indication for this setup. No optical sharpness conclusion. Restored enhancer to Auto.

**Evidence.** User-confirmed distance; guarded UI readouts 22:35-22:36.

### F02 — Shutter lag

**Status:** Fail · **Priority:** P1 · **Area:** Performance · **Root cause:** R14 — smaller defects · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** Auto · **Spec:** S16.1

**What it checks.** Press to capture.

**Preconditions.** Daily.

**Steps.**

    1. Time press to capture

**Expected.** 300 ms or less (150 ms in Speed priority).

**What happened.**

> Six Daily request-to-capture-start lags: 335, 348, 335, 318, 454 and 255 ms; five exceeded 300 ms.

**Remarks / gap.** Not capture-to-save time. Speed priority not separately verified.

**Evidence.** CameraEngine Daily capture logs, 17:56:55 to 18:57:01

### F03 — Shot to shot

**Status:** Fail · **Priority:** P2 · **Area:** Performance · **Root cause:** R11 — hold-for-burst stops at 0 photos · **Build:** 939ae2f · **Tested:** 2026-12-21 19:33 · **Who:** Auto · **Spec:** S16.1

**What it checks.** Time between photos.

**Preconditions.** Daily.

**Steps.**

    1. Take 10 photos in a row

**Expected.** 500 ms or less.

**What happened.**

> Ten rear Daily Single shutter taps, input intervals ms: 421, 412, 411, 375, 378, 368, 382, 377, 372; 4 new JPEGs after 14 s; capture filename intervals ms: 828, 760, 2199.

**Remarks / gap.** Input measured on device; output timing based on capture filenames, not gallery refresh latency.

**Evidence.** PC_20261221_193329_565.jpg; PC_20261221_193330_393.jpg; PC_20261221_193331_153.jpg; PC_20261221_193333_352.jpg

**Images.**

![PC_20261221_193329_565.jpg](evidence/PC_20261221_193329_565.jpg) ![PC_20261221_193330_393.jpg](evidence/PC_20261221_193330_393.jpg) ![PC_20261221_193331_153.jpg](evidence/PC_20261221_193331_153.jpg) ![PC_20261221_193333_352.jpg](evidence/PC_20261221_193333_352.jpg)

### F04 — Smart merge time

**Status:** Fail · **Priority:** P1 · **Area:** Performance · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 64fc83c · **Tested:** 2026-12-21 22:57 · **Who:** Auto · **Spec:** S16.1

**What it checks.** Four frames merged and saved.

**Preconditions.** Daily + Smart.

**Steps.**

    1. Read SMART timings

**Expected.** 25 s or less today; 2.5 s needs the P010 path.

**What happened.**

> No SMART timings within 120 s.

**Remarks / gap.** [phone thermal status 1]

**Evidence.** events.log

### F05 — Night stack time

**Status:** Fail · **Priority:** P1 · **Area:** Performance · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** Auto · **Spec:** S16.1

**What it checks.** Eight handheld frames.

**Preconditions.** Night stack.

**Steps.**

    1. Read timings

**Expected.** 5 s after the last frame (goal).

**What happened.**

> Night stack (8 frames) took 3431 ms acquisition, 62837 ms reported finish, ran out of memory and saved a one-frame fallback rather than a merged image.

**Remarks / gap.** Production Night stack, not Tripod Night RAW; a handheld night scene and image quality were not assessed.

**Evidence.** P50 events.log/errors.log 19:25:48 to 19:26:55, PC_20261221_192548_733.jpg

**Images.**

![PC_20261221_192548_733.jpg](evidence/PC_20261221_192548_733.jpg)

### F09 — Peak memory

**Status:** Fail · **Priority:** P0 · **Area:** Performance · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** Auto · **Spec:** S16.1

**What it checks.** No out-of-memory in any mode.

**Preconditions.** All modes.

**Steps.**

    1. Run each mode
    2. Read errors.log

**Expected.** No OOM; heap under 512 MB.

**What happened.**

> Six or more merge OOMs on 939ae2f. Failed allocations included 12484816 and 49939216 bytes under a 536870912-byte heap growth limit.

**Remarks / gap.** The limit is not a measured peak; an OOM disproves the no-OOM requirement.

**Evidence.** errors.log, including 17:53, 17:56, 18:48, 18:50, 19:25 and 19:26

### M02 — Night stack

**Status:** Fail · **Priority:** P0 · **Area:** Multi-frame · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** Both · **Spec:** S9

**What it checks.** Eight handheld or sixteen tripod frames merged.

**Preconditions.** Night stack preset.

**Steps.**

    1. Shoot a night street handheld, then on a tripod

**Expected.** Clean shadows; lights not blown; movement note when needed.

**What happened.**

> Night stack captured eight frames but the JPEG merge OOMed and saved one frame. Separate Tripod night RAW trials successfully merged 16 DNGs, not the JPEGs.

**Remarks / gap.** Motion, shadows and highlights cannot qualify a failed eight-frame merge.

**Evidence.** P50 events.log/errors.log 19:26; N13/N14 retained DNG tests

### M06 — Focus stack, long exposure, light trails, astro

**Status:** Fail · **Priority:** P2 · **Area:** Multi-frame · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 22:44 · **Who:** Both · **Spec:** S9

**What it checks.** Each time or focus stack saves a plausible result.

**Preconditions.** Tripod.

**Steps.**

    1. Run each mode

**Expected.** Plausible result saved; note on skipped frames.

**What happened.**

> Stable support, four Pro modes: Focus stack saved 8/8 (15.25 s merge); Light trails saved 24/24 (69.58 s). Long exposure acquired 24 and Astro acquired 16, but both merges failed on 49,939,216-byte allocations and saved just one frame each. All four JPEGs present.

**Remarks / gap.** The two fallbacks cannot deliver the advertised multi-frame effect. Static scene did not establish trail, star or near/far image quality for the other modes.

**Evidence.** MediaStore 29761-29764, CameraEngine + Stack logs 22:39:47-22:44:43.

### N11 — Frame-rate fallback warning

**Status:** Fail · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** R5 — video label vs saved file · **Build:** 939ae2f · **Tested:** 2026-12-21 20:52 · **Who:** Both · **Spec:** B-12

**What it checks.** When the camera records at a lower rate than planned, the app says so.

**Preconditions.** A 60 fps video preset on a combination that falls back.

**Steps.**

    1. Select the preset
    2. Look at the warning chip
    3. Check a time-lapse shows no such warning

**Expected.** Chip says it records 30 fps; no warning for time-lapse.

**What happened.**

> Smooth 60 displayed FHD 60 before recording; the only warning concerned high ISO. The same capture finalized 1920x1080 AVC, 261 frames in 8.697 s (30.01 fps). No warning that the saved clip would be 30 fps. Time-lapse showed 4K 15 without a fallback warning.

**Remarks / gap.** The engine reported an FHD@60 bind. This establishes the user-visible warning/output mismatch, not that CameraX rejected the 60-fps bind.

**Evidence.** PC_20261221_205211_613.mp4; pre-record UI; events.log 20:51:53.952; MP4 stts/stsd

**Other files (full size on the PC, not shown):** PC_20261221_205211_613.mp4

### N15 — Re-merge a kept burst

**Status:** Fail · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** R14 — smaller defects · **Build:** 939ae2f · **Tested:** 2026-12-21 18:05 · **Who:** Both · **Spec:** B-36

**What it checks.** Kept frames can be merged again into a new DNG.

**Preconditions.** N14 passes.

**Steps.**

    1. Camera Lab > Re-merge > pick the frames
    2. Pick a single file
    3. Pick a non-DNG

**Expected.** New PC_REMERGE DNG opens; one file or a non-DNG gives a clear message and no file.

**What happened.**

> Three retained Tripod DNGs merged successfully (92% mean agreement); the new DNG tag check found 6.3 mm and NoiseProfile. Two JPEG inputs were rejected with a clear Bayer-DNG error and no new output. A one-DNG selection returned silently with no output.

**Remarks / gap.** Only the one-file feedback requirement failed in the validation checks. Independent RAW development of the successful output remains unchecked.

**Evidence.** Camera Lab UI and output count, PC_REMERGE_20261221_180308.dng, DNG tags

**Other files (full size on the PC, not shown):** PC_REMERGE_20261221_180308.dng

### N16 — Editor areas

**Status:** Fail · **Priority:** P0 · **Area:** Changes of this session · **Root cause:** R2 — editor tools unreachable · **Build:** 64fc83c · **Tested:** 2026-12-21 23:54 · **Who:** Auto · **Spec:** B-49

**What it checks.** Each Light, Colour and Detail tool can be limited to an area.

**Preconditions.** One photo open in the editor.

**Steps.**

    1. For Exposure, Highlights and Saturation pick each of: Whole, Top, Bottom, Centre, Edges, Shadows, Midtones, Highlights
    2. Save a copy
    3. Reopen the edit
    4. Open the five older edit documents

**Expected.** Preview equals the saved copy; undo and redo work; the area is remembered; older edits load unchanged.

**What happened.**

> Tool 'Exposure' not found on the Light tab.

**Remarks / gap.** Could not reach the eight requested areas, so persistence and backward compatibility are unverified.

**Evidence.** uiautomator

### N17 — Defringe

**Status:** Fail · **Priority:** P2 · **Area:** Changes of this session · **Root cause:** R2 — editor tools unreachable · **Build:** 64fc83c · **Tested:** 2026-12-21 23:54 · **Who:** Both · **Spec:** B-45

**What it checks.** Purple and green fringes on high-contrast edges are reduced.

**Preconditions.** Photo with purple fringes (dark branches against sky).

**Steps.**

    1. Apply Defringe at 100
    2. Zoom to 100 percent
    3. Check a flat purple object

**Expected.** Fringes fade; the flat purple object keeps its colour.

**What happened.**

> Tool 'Defringe' not found on the Detail tab.

**Remarks / gap.** Image-quality criterion not run. In this build Detail routes to DevelopPanel rather than the tool picker containing the standalone adjustment.

**Evidence.** uiautomator

### N18 — Moire

**Status:** Fail · **Priority:** P2 · **Area:** Changes of this session · **Root cause:** R2 — editor tools unreachable · **Build:** 64fc83c · **Tested:** 2026-12-21 23:55 · **Who:** Both · **Spec:** B-46

**What it checks.** Colour moire on fine patterns is reduced.

**Preconditions.** Photo of fabric or a screen.

**Steps.**

    1. Apply Moire
    2. Compare before and after

**Expected.** Moire colour reduced; plain coloured areas unchanged.

**What happened.**

> Tool 'Moir' not found on the Detail tab.

**Remarks / gap.** Image-quality criterion not run. In this build Detail routes to DevelopPanel rather than the tool picker containing the standalone adjustment.

**Evidence.** uiautomator

### N19 — Halation

**Status:** Fail · **Priority:** P2 · **Area:** Changes of this session · **Root cause:** R2 — editor tools unreachable · **Build:** 64fc83c · **Tested:** 2026-12-21 23:56 · **Who:** Auto · **Spec:** B-48

**What it checks.** A warm glow appears around bright lights.

**Preconditions.** Night photo with lights.

**Steps.**

    1. Apply Halation at default and at zero
    2. Try a dim photo

**Expected.** Warm glow around lights; none on a dim photo; zero gives an identical picture.

**What happened.**

> Tool 'Halation' not found on the Detail tab.

**Remarks / gap.** Image-quality criterion not run. In this build Detail routes to DevelopPanel rather than the tool picker containing the standalone adjustment.

**Evidence.** uiautomator

### P08 — Preset: Video 4K30

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** R5 — video label vs saved file · **Build:** 939ae2f · **Tested:** 2026-12-21 20:49 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Video 4K30 preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: records 4K at 30 fps.

**What happened.**

> 4K30 preset bound UHD@30 and saved a finalized clip. Video sample entry: avc1, 2560x1440, 30 fps over 31.97 s. Later rear 4K30 trial produced 3840x2160 at 30.01 fps over 305.665 s; earlier mismatch is not universal.

**Remarks / gap.** Stopped manually after automated stop did not take effect. PowerCare was in heat-saving mode by headroom; this capture does not establish what caused any downgrade. Playback and picture quality not checked.

**Evidence.** CameraEngine events.log and finalized MP4 video-track sample description/time table; PC_20261221_185835_168.mp4; PC_20261221_204400_573.mp4 track tables

**Other files (full size on the PC, not shown):** PC_20261221_185835_168.mp4, PC_20261221_204400_573.mp4

### P26 — Preset: Cinematic 24

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:42 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Cinematic 24 preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 24 fps; 1/48 s.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P27 — Preset: Cinematic flat

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:42 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Cinematic flat preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: records HLG; flat look.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P28 — Preset: Cinematic night

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:43 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Cinematic night preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: white balance fits mixed light.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P29 — Preset: Smooth 60

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:43 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Smooth 60 preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 60 fps or a clear fallback warning.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P30 — Preset: Slow-mo 240

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:44 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Slow-mo 240 preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: recorded rate really 240.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P31 — Preset: Slow-mo 120

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:45 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Slow-mo 120 preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: recorded rate really 120.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P41 — Preset: Cinematic film

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:46 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Cinematic film preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: grain does not flicker.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P42 — Preset: HDR 60

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:47 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the HDR 60 preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: HLG; plays on SDR and HDR screens.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P43 — Preset: Vlog walk

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:47 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Vlog walk preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: stabilisation while walking.

**What happened.**

> No video saved. Warnings: Phone is near its heat limit: recording may stop soon

**Remarks / gap.** Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]

**Evidence.** adb ls

### P49 — Preset: Smart photo

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 64fc83c · **Tested:** 2026-12-21 23:38 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Smart photo preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: merge runs; note if movement.

**What happened.**

> Saved PC_20261221_233729_214.jpg 4080x3060 7454 KB; 1 new errors; read-back Smart photo: as planned; 2026-12-21 23:37:29.215 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233729_214.jpg](evidence/PC_20261221_233729_214.jpg)

### P50 — Preset: Night stack

**Status:** Fail · **Priority:** P1 · **Area:** Preset · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 64fc83c · **Tested:** 2026-12-21 23:52 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Night stack preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: merge runs; note if movement.

**What happened.**

> Saved PC_20261221_235043_861.jpg 4080x3060 5172 KB; 1 new errors; read-back Night stack: as planned; 2026-12-21 23:50:43.861 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: Phone is near its heat limit: saving power to keep shooting.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_235043_861.jpg](evidence/PC_20261221_235043_861.jpg)

### ST17 — Setting: photoMegapixels

**Status:** Fail · **Priority:** P2 · **Area:** Setting · **Root cause:** R8 — megapixel choice saves 1920x1440 · **Build:** 939ae2f · **Tested:** 2026-12-21 20:55 · **Who:** Both · **Spec:** S5

**What it checks.** The photoMegapixels setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> 10 MP advertised 3648x2736 and survived app restart (10M chip; extract photoMegapixels=10). The new rear JPEG decoded at only 1920x1440. Restored 12M.

**Remarks / gap.** Reproduces C06 after a restart.

**Evidence.** PC_20261221_205511_154.jpg; presetcam-extract-20261221-2055.json

**Images.**

![PC_20261221_205511_154.jpg](evidence/PC_20261221_205511_154.jpg)

### ST23 — Setting: autoSlowestShutter

**Status:** Fail · **Priority:** P2 · **Area:** Setting · **Root cause:** R4 — manual exposure lost before the still · **Build:** 939ae2f · **Tested:** 2026-12-21 20:32 · **Who:** Both · **Spec:** S5

**What it checks.** The autoSlowestShutter setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> autoSlowestShutter=125 persisted. Single JPEG recorded exposure 2705/90184 s (~1/33), slower than the selected 1/125 s minimum. Engine retained 29994234 ns even when enforcing ISO cap.

**Remarks / gap.** Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter.

**Evidence.** presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_203130_147.jpg; events.log 20:31:30-33

**Images.**

![PC_20261221_203113_340.jpg](evidence/PC_20261221_203113_340.jpg) ![PC_20261221_203130_147.jpg](evidence/PC_20261221_203130_147.jpg)

### ST32 — Setting: motionPhoto

**Status:** Fail · **Priority:** P2 · **Area:** Setting · **Root cause:** R14 — smaller defects · **Build:** 939ae2f · **Tested:** 2026-12-21 21:15 · **Who:** Both · **Spec:** S5

**What it checks.** The motionPhoto setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Setting persisted and produced embedded AVC video. First file: 34 frames/1.399 s, still at 0. Retest after >8 s active preview: 49 frames/1.833 s, still timestamp 311195 microseconds. Neither contains the advertised 1.5 s before the still.

**Remarks / gap.** Verified on two rear Daily Single shots from XMP and MP4 timing tables. Motion photos restored off.

**Evidence.** PC_20261221_211257_281.jpg; PC_20261221_211434_405.jpg; presetcam-extract-20261221-2113.json

**Images.**

![PC_20261221_211257_281.jpg](evidence/PC_20261221_211257_281.jpg) ![PC_20261221_211434_405.jpg](evidence/PC_20261221_211434_405.jpg)

### V01 — Resolution and frame rate

**Status:** Fail · **Priority:** P0 · **Area:** Video · **Root cause:** R5 — video label vs saved file · **Build:** 939ae2f · **Tested:** 2026-12-21 20:49 · **Who:** Auto · **Spec:** S12.2

**What it checks.** Recorded size and rate match the label.

**Preconditions.** Video mode.

**Steps.**

    1. Record 5 s at each quality and rate
    2. Pull the file
    3. Read size and duration

**Expected.** 480p to 4K at 24, 30, 60 as offered; size matches.

**What happened.**

> Saved-track checks: 4K30 produced 2560x1440 at 30 fps; Cinematic 4K24 produced 1080x1920 at 30 fps; Smooth FHD60 produced 1920x1080 at 30 fps. HDR FHD60 produced 1080x1920 HEVC HLG with 49.83 average fps. Later rear 4K30 trial produced 3840x2160 at 30.01 fps over 305.665 s; earlier mismatch is not universal.

**Remarks / gap.** The required label-to-output match fails on tested combinations; other combinations not yet measured. These are averages from finalized MP4 sample timing, not sensor rates.

**Evidence.** P08/P26/P29/P42 finalized MP4 track sample descriptions and timing tables; PC_20261221_204400_573.mp4 track tables

**Other files (full size on the PC, not shown):** PC_20261221_204400_573.mp4

### V04 — Slow motion

**Status:** Fail · **Priority:** P1 · **Area:** Video · **Root cause:** R6 — slow motion encodes too few frames · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** Auto · **Spec:** S12

**What it checks.** 120 and 240 fps really record at that rate.

**Preconditions.** Slow-mo presets.

**Steps.**

    1. Record
    2. Check the frame count

**Expected.** Real rate; auto exposure.

**What happened.**

> Two FHD240-mode clips encoded 921/76.139 and 918/75.773 samples per playback second interval (about 12.1 fps playback); the intended 8x playback conversion gives only ~97 encoded samples per capture second. FHD120 produced 1002 frames / 33.554 s (~119.5/s at intended 4x).

**Remarks / gap.** Encoded output does not substantiate 240 fps capture; these rates are not measurements of sensor callbacks. Auto exposure not verified.

**Evidence.** MP4 video tracks of 29562, 29563 and 29568; HighSpeed events

### V10 — Fallback warning in video

**Status:** Fail · **Priority:** P1 · **Area:** Video · **Root cause:** R5 — video label vs saved file · **Build:** 939ae2f · **Tested:** 2026-12-21 20:52 · **Who:** Both · **Spec:** B-12

**What it checks.** The 60 to 30 fallback is announced.

**Preconditions.** A failing 60 fps session.

**Steps.**

    1. Select the preset
    2. Read the warning

**Expected.** Warning shown before recording.

**What happened.**

> Smooth 60 displayed FHD 60 before recording; the only warning concerned high ISO. The same capture finalized 1920x1080 AVC, 261 frames in 8.697 s (30.01 fps). No warning that the saved clip would be 30 fps. Time-lapse showed 4K 15 without a fallback warning.

**Remarks / gap.** The engine reported an FHD@60 bind. This establishes the user-visible warning/output mismatch, not that CameraX rejected the 60-fps bind.

**Evidence.** PC_20261221_205211_613.mp4; pre-record UI; events.log 20:51:53.952; MP4 stts/stsd

**Other files (full size on the PC, not shown):** PC_20261221_205211_613.mp4

### M04 — Moving person

**Status:** Blocked · **Priority:** P0 · **Area:** Multi-frame · **Root cause:** Needs you in person · **Build:** 64fc83c · **Tested:** 2026-12-21 22:53 · **Who:** Both · **Spec:** S9.5

**What it checks.** No ghost trails in Smart, Night or HDR.

**Preconditions.** Each mode.

**Steps.**

    1. Have a person walk through the frame
    2. Shoot in each mode

**Expected.** One sharp person; no trail.

**What happened.**

> Not automatable from the PC: needs a person walking through the frame.

**Remarks / gap.** Run it with the phone in your hands; I can pull and compare the files afterwards.

### M05 — Difficult scenes

**Status:** Blocked · **Priority:** P1 · **Area:** Multi-frame · **Root cause:** Needs you in person · **Build:** 64fc83c · **Tested:** 2026-12-21 22:53 · **Who:** Both · **Spec:** S9.5

**What it checks.** Foliage, water, traffic, signs, patterns, hair, flicker.

**Preconditions.** Smart and Night.

**Steps.**

    1. Shoot each scene
    2. Compare with the best single frame

**Expected.** Never worse than the best single frame; no false detail.

**What happened.**

> Not automatable from the PC: needs difficult real scenes (lights, water, foliage) and a judgement of the result.

**Remarks / gap.** Run it with the phone in your hands; I can pull and compare the files afterwards.

### N03 — Super-resolution ghosting

**Status:** Blocked · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** Needs you in person · **Build:** 64fc83c · **Tested:** 2026-12-21 22:53 · **Who:** Both · **Spec:** B-29

**What it checks.** Moving things must not double.

**Preconditions.** N01 passes.

**Steps.**

    1. Start the burst
    2. Wave a hand through the frame
    3. Inspect the result

**Expected.** No see-through or doubled hand; the moving area comes from one frame.

**What happened.**

> Not automatable from the PC: needs a person to wave a hand in front of the phone during the super-resolution burst.

**Remarks / gap.** Run it with the phone in your hands; I can pull and compare the files afterwards.

### N08 — Highlight priority

**Status:** Blocked · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** Needs you in person · **Build:** 64fc83c · **Tested:** 2026-12-21 22:53 · **Who:** Both · **Spec:** B-14

**What it checks.** Exposure steps down while a small bright subject clips on a dark frame.

**Preconditions.** Night city preset; histogram on; dark room with one bright lamp.

**Steps.**

    1. Aim at the lamp
    2. Watch events.log for Highlight priority lines
    3. Cover the lamp
    4. Try Daily, Moon, Concert and Night (extension)

**Expected.** Steps of one third down to at most -2 EV; returns to 0 after covering; never active on the other four presets.

**What happened.**

> Not automatable from the PC: needs a bright lamp in the scene and covering it.

**Remarks / gap.** Run it with the phone in your hands; I can pull and compare the files afterwards.

### P25 — Preset: Vlog selfie

**Status:** Blocked · **Priority:** P1 · **Area:** Preset · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:11 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Vlog selfie preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: front stabilisation warning.

**What happened.**

> Preset 'Vlog selfie' not found on the front strip by OCR.

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

### R03 — Low storage

**Status:** Blocked · **Priority:** P1 · **Area:** Reliability · **Root cause:** Needs you in person · **Build:** 939ae2f · **Tested:** 2026-12-21 22:28 · **Who:** Both · **Spec:** S15

**What it checks.** The app warns before a large capture.

**Preconditions.** Fill the storage.

**Steps.**

    1. Try a RAW burst

**Expected.** Clear message; no corrupt file.

**What happened.**

> Not executed on the personal phone: the test requires intentionally exhausting shared storage before a RAW burst.

**Remarks / gap.** Needs a disposable volume or a dedicated low-storage device. No user storage was filled.

**Evidence.** Precondition review only.

### Q20 — Against Samsung Camera: Low-light selfie

**Status:** Skipped · **Priority:** P1 · **Area:** Comparison · **Root cause:** Needs you in person · **Build:** 939ae2f · **Tested:** 2026-12-21 22:18 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Low-light selfie with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Not executed: front-camera tests excluded by user.

**Remarks / gap.** Scope exclusion, not a test result.

**Evidence.** User requested to keep skipping the front camera.

### ST25 — Setting: mirrorSelfies

**Status:** Skipped · **Priority:** P2 · **Area:** Setting · **Root cause:** Needs you in person · **Build:** 939ae2f · **Tested:** 2026-12-21 22:18 · **Who:** Both · **Spec:** S5

**What it checks.** The mirrorSelfies setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Not executed: front-camera tests excluded by user.

**Remarks / gap.** Scope exclusion, not a test result.

**Evidence.** User requested to keep skipping the front camera.

### V09 — Ten minutes continuous

**Status:** Skipped · **Priority:** P2 · **Area:** Video · **Root cause:** R18 — long recordings stop early · **Build:** 939ae2f · **Tested:** 2026-12-21 20:51 · **Who:** You · **Spec:** S15

**What it checks.** No dropped frames or forced stop.

**Preconditions.** Room temperature.

**Steps.**

    1. Record 10 minutes at 4K30

**Expected.** Completes; thermal notice only if hot.

**What happened.**

> Retest: finalized 3840x2160 avc1, 9173 frames in 305.665 s (30.01 fps), audio=True. At 20:49:06.336 pointer up preceded STOPPING at .339. Earlier attempt ended similarly after 77.474 s. No stop sent by the monitor in either attempt.

**Remarks / gap.** K: skipped at user request; do not retry. Both measured files short of 600 s; pointer source not identified. Sampled thermal status 0 while recording, status 1 after second clip. Recorder idle after finalization. Not a confirmed endurance failure.

**Evidence.** PC_20261221_204054_798.mp4; PC_20261221_204400_573.mp4; finalized MP4 track tables, MediaStore, Recorder and pointer logcat

**Other files (full size on the PC, not shown):** PC_20261221_204054_798.mp4, PC_20261221_204400_573.mp4

### C08 — Manual focus and peaking

**Status:** Partial · **Priority:** P1 · **Area:** Photo capture · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:10 · **Who:** Both · **Spec:** S3.3

**What it checks.** Focus moves and peaking helps.

**Preconditions.** Pro mode.

**Steps.**

    1. Drag the focus slider
    2. Turn peaking on
    3. Aim at a near and a far object

**Expected.** Focus changes; peaking highlights the in-focus edges.

**What happened.**

> Moved Pro manual focus from ≈3.7m to ≈14cm, toggled Peak and restored AF. Distance and warning changed at both ends.

**Remarks / gap.** No near/far physical targets were repositioned; optical focus and edge-highlighting accuracy unverified.

**Evidence.** Pro focus slider, Peak control, AF read-back 21:10

### C09 — White balance presets and lock

**Status:** Partial · **Priority:** P1 · **Area:** Photo capture · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:11 · **Who:** Both · **Spec:** S3

**What it checks.** AWB presets change colour; lock holds it.

**Preconditions.** Pro mode.

**Steps.**

    1. Pick each preset
    2. Lock
    3. Change the light

**Expected.** Colour changes with the preset; locked colour does not follow the light.

**What happened.**

> WB Tungsten R/B=0.383 PC_20261221_211055_203.jpg; WB Fluor. R/B=0.725 PC_20261221_211107_781.jpg; WB Daylight R/B=1.065 PC_20261221_211120_428.jpg; WB Cloudy R/B=1.362 PC_20261221_211133_023.jpg; WB Lock R/B=1.014 PC_20261221_211145_529.jpg

**Remarks / gap.** Verified preset read-back and sampled saved colour on fixed scene, restored AWB. Lighting was not changed during lock, so lock stability not established.

**Evidence.** WB Tungsten R/B=0.383 PC_20261221_211055_203.jpg; WB Fluor. R/B=0.725 PC_20261221_211107_781.jpg; WB Daylight R/B=1.065 PC_20261221_211120_428.jpg; WB Cloudy R/B=1.362 PC_20261221_211133_023.jpg; WB Lock R/B=1.014 PC_20261221_211145_529.jpg

**Images.**

![PC_20261221_211055_203.jpg](evidence/PC_20261221_211055_203.jpg) ![PC_20261221_211107_781.jpg](evidence/PC_20261221_211107_781.jpg) ![PC_20261221_211120_428.jpg](evidence/PC_20261221_211120_428.jpg) ![PC_20261221_211133_023.jpg](evidence/PC_20261221_211133_023.jpg) ![PC_20261221_211145_529.jpg](evidence/PC_20261221_211145_529.jpg)

### C10 — Flash and torch

**Status:** Partial · **Priority:** P2 · **Area:** Photo capture · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:28 · **Who:** Both · **Spec:** S5

**What it checks.** Flash modes fire as set.

**Preconditions.** Rear camera.

**Steps.**

    1. Set On, Off, Auto
    2. Shoot in the dark
    3. Turn the torch on

**Expected.** Fires only when set.

**What happened.**

> Flash auto for this preset EXIF Flash=0 PC_20261221_212756_303.jpg; Flash on for this preset EXIF Flash=1 PC_20261221_212807_592.jpg; Flash off for this preset EXIF Flash=0 PC_20261221_212818_560.jpg

**Remarks / gap.** Rear Daily; this scene was not independently darkened. EXIF is camera metadata, not an external light measurement. Torch not verified.

**Evidence.** Flash auto for this preset EXIF Flash=0 PC_20261221_212756_303.jpg; Flash on for this preset EXIF Flash=1 PC_20261221_212807_592.jpg; Flash off for this preset EXIF Flash=0 PC_20261221_212818_560.jpg

**Images.**

![PC_20261221_212756_303.jpg](evidence/PC_20261221_212756_303.jpg) ![PC_20261221_212807_592.jpg](evidence/PC_20261221_212807_592.jpg) ![PC_20261221_212818_560.jpg](evidence/PC_20261221_212818_560.jpg)

### C11 — Timer, burst, volume keys

**Status:** Partial · **Priority:** P1 · **Area:** Photo capture · **Root cause:** R11 — hold-for-burst stops at 0 photos · **Build:** 939ae2f · **Tested:** 2026-12-21 20:35 · **Who:** Auto · **Spec:** S4

**What it checks.** Timers and hold-to-burst fire.

**Preconditions.** Camera open.

**Steps.**

    1. Timer 2, 5, 10 s
    2. Hold the shutter
    3. Volume key as shutter

**Expected.** Each fires; burst up to 50 frames.

**What happened.**

> Timers with fresh JPEGs: 2s -> PC_20261221_203353_815.jpg; 3s -> PC_20261221_203423_921.jpg; 5s -> PC_20261221_203437_986.jpg; 10s -> PC_20261221_203456_836.jpg. Volume-up saved PC_20261221_203308_891.jpg. With 1.8 s burst hold and focus-first enabled one frame saved; burst log reported zero before save.

**Remarks / gap.** Timer restored off. 50-frame burst capacity not verified.

**Evidence.** 2s -> PC_20261221_203353_815.jpg; 3s -> PC_20261221_203423_921.jpg; 5s -> PC_20261221_203437_986.jpg; 10s -> PC_20261221_203456_836.jpg; PC_20261221_203130_147.jpg

**Images.**

![PC_20261221_203353_815.jpg](evidence/PC_20261221_203353_815.jpg) ![PC_20261221_203423_921.jpg](evidence/PC_20261221_203423_921.jpg) ![PC_20261221_203437_986.jpg](evidence/PC_20261221_203437_986.jpg) ![PC_20261221_203456_836.jpg](evidence/PC_20261221_203456_836.jpg) ![PC_20261221_203308_891.jpg](evidence/PC_20261221_203308_891.jpg) ![PC_20261221_203130_147.jpg](evidence/PC_20261221_203130_147.jpg)

### C12 — Tap to focus and exposure lock

**Status:** Partial · **Priority:** P1 · **Area:** Photo capture · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:13 · **Who:** Both · **Spec:** S3.3

**What it checks.** Touch focus and lock work with face detection.

**Preconditions.** Camera open.

**Steps.**

    1. Tap a subject
    2. Long-press to lock
    3. Aim at a face

**Expected.** Focus box; lock icon; face boxes.

**What happened.**

> Tapping the rear preview produced Tracking subject. Long press ended tracking; no unambiguous AE/AF lock indicator found in the accessible labels.

**Remarks / gap.** Face boxes and visual lock icon not independently verified.

**Evidence.** Rear PHOTO UI 21:12

### C13 — Overlays

**Status:** Partial · **Priority:** P2 · **Area:** Photo capture · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:11 · **Who:** Auto · **Spec:** S4.2

**What it checks.** Grid, level, histogram and zebras draw correctly without lag.

**Preconditions.** Camera open.

**Steps.**

    1. Turn each on
    2. Tilt the phone
    3. Aim at clipped highlights

**Expected.** Overlays correct; viewfinder stays smooth.

**What happened.**

> On-device settings checks: grid switched 3x3 to Square; hiding and restoring level and histogram removed and returned the respective readouts. Rear Pro video offered Zebra 95.

**Remarks / gap.** Consolidated prior runs; no controlled tilt, clipped highlight reference or measured overlay-on display cadence. No visual accuracy or smoothness pass.

**Evidence.** ST11, ST29, ST30 and V05, same installed build.

### C15 — Location tags

**Status:** Partial · **Priority:** P2 · **Area:** Photo capture · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:22 · **Who:** Auto · **Spec:** S4

**What it checks.** GPS is written only when enabled.

**Preconditions.** Location permission.

**Steps.**

    1. Shoot with the setting on, then off
    2. Read EXIF GPS

**Expected.** GPS present only when on.

**What happened.**

> Fresh extract reports locationTags=false with coarse and fine permissions not granted. No EXIF GPS IFD pointer in any of four rear JPEGs from Photo, Beauty, Pro and Auto (13 IFD0 entries each).

**Remarks / gap.** Off path only. Did not enable location permissions or collect coordinates.

**Evidence.** presetcam-extract-20261221-2221.json; C01 four decoded JPEGs 22:12-22:13

### C16 — Motion photo and shutter sound

**Status:** Partial · **Priority:** P2 · **Area:** Photo capture · **Root cause:** R14 — smaller defects · **Build:** 939ae2f · **Tested:** 2026-12-21 21:13 · **Who:** Both · **Spec:** S4

**What it checks.** The video part plays; the sound follows the setting.

**Preconditions.** Settings.

**Steps.**

    1. Turn motion photo on
    2. Shoot
    3. Play it
    4. Toggle the sound

**Expected.** Short video plays; sound as set.

**What happened.**

> motionPhoto=true persisted; camera showed Motion photo on. JPEG contains finalized 1440x1080 avc1 MP4, 34 frames over 1.399 s. Engine logged still at 0 ms.

**Remarks / gap.** Motion payload inspected; audible shutter and gallery playback not verified.

**Evidence.** PC_20261221_211257_281.jpg

**Images.**

![PC_20261221_211257_281.jpg](evidence/PC_20261221_211257_281.jpg)

### C17 — Preset strip operations

**Status:** Partial · **Priority:** P1 · **Area:** Photo capture · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:20 · **Who:** Auto · **Spec:** S6

**What it checks.** Select, favourite, edit, save as new, revert and delete.

**Preconditions.** Camera open.

**Steps.**

    1. Long-press to favourite
    2. Edit a built-in and save as new
    3. Revert
    4. Delete the copy

**Expected.** Each works; built-in ids never change.

**What happened.**

> Edited Daily in memory, used Save as new, verified user.e61e3d1c-1348-4bc0-9469-3a8648788a7c was the only custom preset with zero built-in overrides. Long-press removed its star. Applied a different look in the editor: Revert changes was enabled before reverting and disabled afterwards. Delete removed just the named copy and returned to Daily. Final store: zero custom and zero overrides.

**Remarks / gap.** Long press verified favourite to unfavourite, not the reverse direction. Underlying user copy has a distinct ID; did not directly compare all built-in IDs before and after.

**Evidence.** Rear UI, preset store 22:18-22:19; explicit named-delete notice.

### C19 — Smart Auto suggestions

**Status:** Partial · **Priority:** P2 · **Area:** Photo capture · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:37 · **Who:** Both · **Spec:** S5

**What it checks.** Night and Macro suggestions appear in the right light.

**Preconditions.** Auto mode.

**Steps.**

    1. Darken the room
    2. Move close to an object

**Expected.** Suggestion chips appear; tapping applies the preset.

**What happened.**

> At the confirmed close-distance text target, Auto displayed Low light / Smart 4 fr / True tone, including after center autofocus. No tappable Macro suggestion appeared in the sampled UI; the visible Night entry was a preset-strip item.

**Remarks / gap.** Not a controlled dark-room transition. No suggestion was available to apply; no Night-suggestion pass claimed.

**Evidence.** Rear Auto mode labels at 6 cm, 22:35-22:36.

### E01 — Light tools

**Status:** Partial · **Priority:** P0 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:03 · **Who:** Auto · **Spec:** S11.1

**What it checks.** Exposure, Brightness, Contrast, Highlights, Shadows, Whites, Blacks.

**Preconditions.** Photo open.

**Steps.**

    1. Move each slider through its range

**Expected.** Smooth; Highlights recovers sky; Shadows without halos.

**What happened.**

> Six Light controls accepted Exposure +1 EV, Contrast +40, Highlights -65, Shadows +55, Whites +25, Blacks -25. Decoded chart neutral patch changed from (132,132,132) to (182,182,182); dark patch from 52 to 83. Group reset returned controls to zero.

**Remarks / gap.** Synthetic chart; did not establish smoothness while dragging, sky recovery or absence of halos across the full range.

**Evidence.** PC_EDIT_20261221_215809.jpg; PC_EDIT_20261221_220247.jpg

**Images.**

![PC_EDIT_20261221_215809.jpg](evidence/PC_EDIT_20261221_215809.jpg) ![PC_EDIT_20261221_220247.jpg](evidence/PC_EDIT_20261221_220247.jpg)

### E02 — Colour tools

**Status:** Partial · **Priority:** P0 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:03 · **Who:** Auto · **Spec:** S11.2

**What it checks.** Temperature, Tint, Vibrance, Saturation.

**Preconditions.** Photo open.

**Steps.**

    1. Move each slider

**Expected.** Vibrance protects skin; no clipping.

**What happened.**

> Temperature +20, Tint -10, Vibrance +45 and Saturation +25 applied and exported. Neutral patch changed from (132,132,132) to (133,132,127); purple from (132,1,133) to (132,6,129).

**Remarks / gap.** Synthetic chart; no skin or controlled clipping assessment.

**Evidence.** PC_EDIT_20261221_215809.jpg; PC_EDIT_20261221_220134.jpg

**Images.**

![PC_EDIT_20261221_215809.jpg](evidence/PC_EDIT_20261221_215809.jpg) ![PC_EDIT_20261221_220134.jpg](evidence/PC_EDIT_20261221_220134.jpg)

### E03 — Develop sliders

**Status:** Partial · **Priority:** P1 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:03 · **Who:** Auto · **Spec:** S11

**What it checks.** Colour mix, grading, black and white mixer.

**Preconditions.** Photo open.

**Steps.**

    1. Move each hue band
    2. Use the three-way grading
    3. Use B&W

**Expected.** Each changes only its range.

**What happened.**

> Picked purple in Colour Mix, set Hue +50: neutral and dark patches unchanged; purple changed from (132,1,133) to (130,18,130). B&W red filter export had R=G=B at all 6144 sampled sites.

**Remarks / gap.** Not all hue bands or grading wheels tested. Evidence concerns saved pixels, not just controls.

**Evidence.** PC_EDIT_20261221_220016.jpg; PC_EDIT_20261221_220043.jpg; PC_EDIT_20261221_215809.jpg

**Images.**

![PC_EDIT_20261221_220016.jpg](evidence/PC_EDIT_20261221_220016.jpg) ![PC_EDIT_20261221_220043.jpg](evidence/PC_EDIT_20261221_220043.jpg) ![PC_EDIT_20261221_215809.jpg](evidence/PC_EDIT_20261221_215809.jpg)

### E04 — Detail tools

**Status:** Partial · **Priority:** P0 · **Area:** Editor · **Root cause:** R2 — editor tools unreachable · **Build:** 939ae2f · **Tested:** 2026-12-21 21:59 · **Who:** Auto · **Spec:** S11.4

**What it checks.** Texture, Clarity, Dehaze, Sharpen, Noise, Colour noise, Vignette, Grain.

**Preconditions.** Photo open.

**Steps.**

    1. Apply each at default and maximum

**Expected.** No halos; skin not plastic.

**What happened.**

> Exported 768x512 synthetic chart with Sharpening, Noise reduction and Colour noise all at 100; Reset restored all three to 0.

**Remarks / gap.** Output and reset exercised; no skin in this fixture and no conclusion about skin texture or natural-scene halos.

**Evidence.** PC_EDIT_20261221_215809.jpg; PC_EDIT_20261221_215902.jpg

**Images.**

![PC_EDIT_20261221_215809.jpg](evidence/PC_EDIT_20261221_215809.jpg) ![PC_EDIT_20261221_215902.jpg](evidence/PC_EDIT_20261221_215902.jpg)

### E05 — Auto and Enhance

**Status:** Partial · **Priority:** P1 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:56 · **Who:** Auto · **Spec:** S11

**What it checks.** One-tap improvements.

**Preconditions.** Photo open.

**Steps.**

    1. Tap Auto then Enhance

**Expected.** Sensible and reversible.

**What happened.**

> Auto and Enhance applied on a fresh rear test JPEG. Enhance changed exposure to -0.53 EV and highlights to -2; Undo returned the Light controls to baseline.

**Remarks / gap.** Reversibility checked numerically; whether the automatic edits improved the scene was not independently judged.

**Evidence.** PC_20261221_205511_154.jpg; Light editor UI before/after undo

**Images.**

![PC_20261221_205511_154.jpg](evidence/PC_20261221_205511_154.jpg)

### E06 — Tool masks

**Status:** Partial · **Priority:** P1 · **Area:** Editor · **Root cause:** R2 — editor tools unreachable · **Build:** 939ae2f · **Tested:** 2026-12-21 22:27 · **Who:** Both · **Spec:** S11.6

**What it checks.** Whole photo, Faces only, All but faces, brush and eraser.

**Preconditions.** Portrait photo.

**Steps.**

    1. Apply a tool with each mask
    2. Paint and erase

**Expected.** Clean mask boundaries at 100 percent.

**What happened.**

> Public 512x512 astronaut, same +0.10 EV control in all exports. Smooth/manual brush affected 4154 pixels (RGB absolute-difference sum >12), confined to x140-348/y217-302. Erasing half the stroke reduced that count to 1885; 2807 initially changed pixels moved closer to control. Also exercised Whole photo, Faces only and All but faces via AI denoise 80 on identical noisy input: 40540/1968/38638 of 65536 sampled pixels exceeded the same RGB delta vs control; 1642/1534/136 in the 100x100 face-region box.

**Remarks / gap.** All three automatic area masks were reachable via AI denoise, though not the Develop tabs. Manual brush/erase verified separately via Smooth. Counts alone do not certify natural boundaries at 100%.

**Evidence.** PC_EDIT_20261221_221652.jpg (control), 221728 (paint), 221745 (paint and erase); PC_EDIT_20261221_222618, 222644, 222700 vs 222539

**Images.**

![PC_EDIT_20261221_221652.jpg](evidence/PC_EDIT_20261221_221652.jpg)

### E07 — Undo, redo, history, compare

**Status:** Partial · **Priority:** P0 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:36 · **Who:** Auto · **Spec:** S11.7

**What it checks.** Editing is reversible and deterministic.

**Preconditions.** Several edits.

**Steps.**

    1. Undo all
    2. Redo all
    3. Open history
    4. Use split and side-by-side

**Expected.** Identical results each time.

**What happened.**

> Exposure +0.75 EV -> Undo 0.00 -> Redo +0.75. History listed Original and Exposure +0.75. Both split and side-by-side displayed Before Light and Edited.

**Remarks / gap.** Numeric edit state and both compare controls verified; pixel identity not measured.

**Evidence.** PC_20261221_193333_352.jpg; PC_EDIT_20261221_193514.jpg

**Images.**

![PC_20261221_193333_352.jpg](evidence/PC_20261221_193333_352.jpg) ![PC_EDIT_20261221_193514.jpg](evidence/PC_EDIT_20261221_193514.jpg)

### E08 — Preview equals export

**Status:** Partial · **Priority:** P1 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:04 · **Who:** Auto · **Spec:** S11.7

**What it checks.** The saved copy matches the preview.

**Preconditions.** Several edits.

**Steps.**

    1. Zoom to 100 percent
    2. Save
    3. Compare crops

**Expected.** Identical.

**What happened.**

> Synthetic flat patch interiors at fit after Exposure +0.80 EV and Contrast +20, display RGB vs saved JPEG: 88,88: 157/22/156 vs 157/23/156; 80,333: 171/171/171 vs 171/171/171; 650,350: 62/62/62 vs 62/62/62; 320,95: 255/255/255 vs 255/255/255; 383,376: 255/255/255 vs 255/255/255

**Remarks / gap.** Mapped chart coordinates using fitted viewport bounds. Flat patches only, not a 100% crop identity test; JPEG and display pipelines can round differently.

**Evidence.** PC_TEST_CHART_3af85ccf.png; PC_EDIT_20261221_220451.jpg; chart screenshot sampled locally

**Images.**

![PC_EDIT_20261221_220451.jpg](evidence/PC_EDIT_20261221_220451.jpg)

### E09 — Save as copy

**Status:** Partial · **Priority:** P0 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:36 · **Who:** Auto · **Spec:** S15.2

**What it checks.** A new file is written and the original is untouched.

**Preconditions.** Edited photo.

**Steps.**

    1. Save
    2. Compare original timestamp and bytes

**Expected.** Original unchanged; EXIF date, camera and location kept.

**What happened.**

> Saved a separate full-resolution JPEG. Original SHA-256 a9ab7630304e2e7444f21f0b9b9553f3a37b6a81adbb4338483d9c3f047c22be and mtime 1797878021 unchanged. Both files report samsung, SM-S938B and DateTimeOriginal 2026:12:21 19:33:33.

**Remarks / gap.** Location retention cannot be demonstrated with this source; did not enable geotagging.

**Evidence.** PC_20261221_193333_352.jpg; PC_EDIT_20261221_193514.jpg

**Images.**

![PC_20261221_193333_352.jpg](evidence/PC_20261221_193333_352.jpg) ![PC_EDIT_20261221_193514.jpg](evidence/PC_EDIT_20261221_193514.jpg)

### E12 — AI models

**Status:** Partial · **Priority:** P1 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:40 · **Who:** Auto · **Spec:** S11.7

**What it checks.** Download, run and delete.

**Preconditions.** Network on.

**Steps.**

    1. Download denoise
    2. Run AI denoise
    3. Run AI 2x
    4. Run AI eraser
    5. Delete a model

**Expected.** Each runs with progress; delete frees space.

**What happened.**

> All three installed GPU models executed on a rear test photo. NAFNet full-size 475 tiles/58.289 s, Real-ESRGAN 336 tiles/71.690 s producing a decoded 6120x8160 edit; MI-GAN filled the marked area in 2.839 s at full size and saved a separate copy.

**Remarks / gap.** Models were already installed; did not delete user models to test download or reclaimed storage.

**Evidence.** PC_EDIT_20261221_203910.jpg; PC_EDIT_20261221_204011.jpg; events.log 20:36-20:40

**Images.**

![PC_EDIT_20261221_203910.jpg](evidence/PC_EDIT_20261221_203910.jpg) ![PC_EDIT_20261221_204011.jpg](evidence/PC_EDIT_20261221_204011.jpg)

### E13 — AI denoise quality

**Status:** Partial · **Priority:** P1 · **Area:** Editor · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:27 · **Who:** Both · **Spec:** S10.1

**What it checks.** Noise down, texture kept.

**Preconditions.** Noisy night photo.

**Steps.**

    1. Run AI denoise at 80
    2. Compare skin, hair, foliage

**Expected.** Cleaner; no waxy skin; no smeared detail.

**What happened.**

> Denoise 80 on 512x512 public astronaut darkened to 55% with seeded synthetic RGB noise (+/-20 codes). Clean reference, noisy control and denoised render all exported with +0.10 EV. RGB RMSE vs clean over 65536 evenly spaced pixels changed from 8.759 to 5.795 codes with whole-frame AI. Confirmed GPU NAFNet execution.

**Remarks / gap.** Controlled synthetic noise, not a sensor night photo. RMSE does not prove natural skin, hair and foliage retention.

**Evidence.** PC_EDIT_20261221_222738 (clean), 222539 (noisy), 222618 (denoise 80); events.log

### F01 — Viewfinder frame rate

**Status:** Partial · **Priority:** P1 · **Area:** Performance · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:46 · **Who:** Auto · **Spec:** S16.1

**What it checks.** Smooth preview with look and histogram.

**Preconditions.** Look on.

**Steps.**

    1. Run 60 s
    2. Read the perf counters

**Expected.** 30 fps or more.

**What happened.**

> Rear look preview: 1813 buffers over 60.408 s (30.013 fps); counters 1063 -> 2876.

**Remarks / gap.** Counts buffers delivered to the look renderer. Final composited display cadence can be lower; not inferred from display refresh rate.

**Evidence.** dumpsys media.camera SurfaceTexture-2-8816-1 timestamps 1152244834331761 to 1152305241909470 ns

### F06 — Slider response

**Status:** Partial · **Priority:** P2 · **Area:** Performance · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:18 · **Who:** Auto · **Spec:** S16.1

**What it checks.** Editor preview speed.

**Preconditions.** Editor.

**Steps.**

    1. Drag sliders

**Expected.** 50 ms or less.

**What happened.**

> Two one-second Exposure drags changed the value to -1.01 EV. Across 117 new input-associated app frames, handle-input-start to frame-completed median 16.53 ms, maximum 19.26 ms; none exceeded 50 ms.

**Remarks / gap.** Frame completion excludes input queueing, display presentation and proof of changed preview pixels; not a pass of the 50 ms end-to-end target.

**Evidence.** On-device gfxinfo framestats with before/after FrameTimelineVsyncId cutoff; public astronaut fixture

### F08 — AI denoise time

**Status:** Partial · **Priority:** P2 · **Area:** Performance · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:38 · **Who:** Auto · **Spec:** S16.1

**What it checks.** The estimate shown matches reality.

**Preconditions.** Model installed.

**Steps.**

    1. Read the estimate
    2. Run

**Expected.** Within 30 percent.

**What happened.**

> On the 12 MP test photo, denoise at 40 took 9418 ms for 117 preview tiles and 58289 ms for 475 full-size tiles on GPU.

**Remarks / gap.** No initial time estimate was captured to compare against the 30% tolerance.

**Evidence.** PC_20261221_203456_836.jpg; Editor events.log 20:36:25 and 20:37:56

**Images.**

![PC_20261221_203456_836.jpg](evidence/PC_20261221_203456_836.jpg)

### G01 — Portrait tool: Smooth

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:43 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Smooth tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Smooth on NASA astronaut fixture; draft numeric value 55. Exported 512x512 copy; compared to identical +0.10 EV control, 410 sampled pixels changed by >3 in an RGB channel, 410 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path exercised=True. Selected gallery photo: applied Smooth 55 and verified it in History, then used Undo.

**Remarks / gap.** One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213735.jpg; MediaStore 29717; on-device portrait UI/history (selected gallery photo; identifying details omitted)

**Images.**

![PC_EDIT_20261221_213557.jpg](evidence/PC_EDIT_20261221_213557.jpg) ![PC_EDIT_20261221_213735.jpg](evidence/PC_EDIT_20261221_213735.jpg)

### G02 — Portrait tool: Acne

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:44 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Acne tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Acne on NASA astronaut fixture; draft numeric value 70. Exported 512x512 copy; compared to identical +0.10 EV control, 0 sampled pixels changed by >3 in an RGB channel, 0 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path exercised=True. Selected gallery photo: applied Acne 70 and verified it in History, then used Undo.

**Remarks / gap.** One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213801.jpg; MediaStore 29717; on-device portrait UI/history (selected gallery photo; identifying details omitted)

**Images.**

![PC_EDIT_20261221_213557.jpg](evidence/PC_EDIT_20261221_213557.jpg) ![PC_EDIT_20261221_213801.jpg](evidence/PC_EDIT_20261221_213801.jpg)

### G03 — Portrait tool: Skin tone

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:44 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Skin tone tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Skin tone on NASA astronaut fixture; draft numeric value 50. Exported 512x512 copy; compared to identical +0.10 EV control, 265 sampled pixels changed by >3 in an RGB channel, 265 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path exercised=True. Selected gallery photo: applied Skin tone 50 and verified it in History, then used Undo.

**Remarks / gap.** One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213828.jpg; MediaStore 29717; on-device portrait UI/history (selected gallery photo; identifying details omitted)

**Images.**

![PC_EDIT_20261221_213557.jpg](evidence/PC_EDIT_20261221_213557.jpg) ![PC_EDIT_20261221_213828.jpg](evidence/PC_EDIT_20261221_213828.jpg)

### G04 — Portrait tool: Redness

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:44 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Redness tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Redness on NASA astronaut fixture; draft numeric value 50. Exported 512x512 copy; compared to identical +0.10 EV control, 139 sampled pixels changed by >3 in an RGB channel, 139 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path exercised=True. Selected gallery photo: applied Redness 50 and verified it in History, then used Undo.

**Remarks / gap.** One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213854.jpg; MediaStore 29717; on-device portrait UI/history (selected gallery photo; identifying details omitted)

**Images.**

![PC_EDIT_20261221_213557.jpg](evidence/PC_EDIT_20261221_213557.jpg) ![PC_EDIT_20261221_213854.jpg](evidence/PC_EDIT_20261221_213854.jpg)

### G05 — Portrait tool: Dark circles

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:45 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Dark circles tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Dark circles on NASA astronaut fixture; draft numeric value 55. Exported 512x512 copy; compared to identical +0.10 EV control, 59 sampled pixels changed by >3 in an RGB channel, 59 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path exercised=True. Selected gallery photo: applied Dark circles 55 and verified it in History, then used Undo.

**Remarks / gap.** One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213920.jpg; MediaStore 29717; on-device portrait UI/history (selected gallery photo; identifying details omitted)

**Images.**

![PC_EDIT_20261221_213557.jpg](evidence/PC_EDIT_20261221_213557.jpg) ![PC_EDIT_20261221_213920.jpg](evidence/PC_EDIT_20261221_213920.jpg)

### G06 — Portrait tool: Whiten

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:45 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Whiten tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Whiten on NASA astronaut fixture; draft numeric value 45. Exported 512x512 copy; compared to identical +0.10 EV control, 24 sampled pixels changed by >3 in an RGB channel, 24 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path exercised=True. Selected gallery photo: applied Whiten 45 and verified it in History, then used Undo.

**Remarks / gap.** One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_213949.jpg; MediaStore 29717; on-device portrait UI/history (selected gallery photo; identifying details omitted)

**Images.**

![PC_EDIT_20261221_213557.jpg](evidence/PC_EDIT_20261221_213557.jpg) ![PC_EDIT_20261221_213949.jpg](evidence/PC_EDIT_20261221_213949.jpg)

### G07 — Portrait tool: Eyes

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:45 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Eyes tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Eyes on NASA astronaut fixture; draft numeric value 40. Exported 512x512 copy; compared to identical +0.10 EV control, 13 sampled pixels changed by >3 in an RGB channel, 13 inside the portrait face rectangle. Reshaped=false. Undo exercised; painted manual path exercised=True. Selected gallery photo: applied Eyes 40 and verified it in History, then used Undo.

**Remarks / gap.** One 512px portrait, sampled every third pixel. Does not certify skin texture, identity preservation, or absence of halos. Zero change is not a quality pass. Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** PC_EDIT_20261221_213557.jpg; PC_EDIT_20261221_214021.jpg; MediaStore 29717; on-device portrait UI/history (selected gallery photo; identifying details omitted)

**Images.**

![PC_EDIT_20261221_213557.jpg](evidence/PC_EDIT_20261221_213557.jpg) ![PC_EDIT_20261221_214021.jpg](evidence/PC_EDIT_20261221_214021.jpg)

### G08 — Portrait tool: Eye size

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:46 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Eye size tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Eye size 30 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G09 — Portrait tool: Slim

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:46 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Slim tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Slim 35 and verified it in History, then used Undo. Saved separate copy; verified Reshaped=true on device.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G10 — Portrait tool: Face light

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:47 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Face light tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Face light 40 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G11 — Portrait tool: Contour

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:47 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Contour tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Contour 35 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G12 — Portrait tool: Retouch (one tap)

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:47 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Retouch (one tap) tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Retouch 70 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G13 — Portrait tool: Makeup

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:48 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Makeup tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Makeup 45 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G14 — Portrait tool: Teeth fix

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:48 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Teeth fix tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Teeth fix 50 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G15 — Portrait tool: Hair

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:49 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Hair tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Hair 50 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G16 — Portrait tool: Firm

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:49 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Firm tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Firm 40 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G17 — Portrait tool: Chin

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:50 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Chin tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Chin 45 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G18 — Portrait tool: Nose

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:50 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Nose tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Nose 35 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G19 — Portrait tool: Volume

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:51 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Volume tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Volume 32 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G20 — Portrait tool: Head

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:52 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Head tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Selected gallery photo: applied Head 32 and verified it in History, then used Undo.

**Remarks / gap.** Personal photo stayed on device; visual naturalness and texture not scored.

**Evidence.** on-device portrait UI/history (selected gallery photo; identifying details omitted)

### G21 — Portrait tool: Body slim

**Status:** Partial · **Priority:** P1 · **Area:** Portrait tool · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:53 · **Who:** Both · **Spec:** S11.6

**What it checks.** Apply the Body slim tool in Auto and Manual mode on a face photo and a group photo.

**Preconditions.** A portrait photo with faces found.

**Steps.**

    1. Open the tool
    2. Apply in Auto at default
    3. Apply in Manual by painting
    4. Zoom to 100 percent
    5. Undo

**Expected.** Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.

**What happened.**

> Explicit Manual mode plus a painted stroke committed: Body 40 appeared in History. Undid the change.

**Remarks / gap.** User-selected photo stayed on device; no Body copy saved. Background distortion and visual quality not scored.

**Evidence.** On-device portrait UI/history (identifying details omitted)

### K02 — NR benchmark, lens consistency, vendor lab

**Status:** Partial · **Priority:** P2 · **Area:** Camera Lab and data · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:23 · **Who:** Both · **Spec:** S17

**What it checks.** The other benches finish.

**Preconditions.** Steady scene.

**Steps.**

    1. Run each

**Expected.** Reports written and shareable.

**What happened.**

> Noise benchmark wrote JSON/Markdown for ISO 100, 640, 3200 and opened Android share sheet without sending. Lens consistency also wrote both reports, but only camera 2 (ultrawide, ISO 372, 1/33) measured. No comparison across lenses possible.

**Remarks / gap.** Vendor lab not run in this batch. No controlled grey-card or texture target; these are report-generation checks.

**Evidence.** nr_benchmark.json and NR_BENCHMARK.md (21:19); lens_consistency.json and LENS_CONSISTENCY.md (21:21)

### K04 — Backup and restore

**Status:** Partial · **Priority:** P1 · **Area:** Camera Lab and data · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:24 · **Who:** Auto · **Spec:** S15

**What it checks.** Archive restores presets, edits and settings.

**Preconditions.** Some edits.

**Steps.**

    1. Make a backup
    2. Clear data or use another install
    3. Restore

**Expected.** Everything returns.

**What happened.**

> Back up now completed; Last backup updated. Local archive opened as a ZIP with 17 entries (manifest.json:1, config.json:1, pro-video.json:1, care.json:1, edits:13). Picker appended .zip to .pcbackup.

**Remarks / gap.** Did not clear app data or apply a restore on the primary installation. No upload or account access.

**Evidence.** PresetCam backup 2026-12-21 2123.pcbackup.zip; MediaStore 29702; 9574 bytes

### K05 — Import and export

**Status:** Partial · **Priority:** P0 · **Area:** Camera Lab and data · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:42 · **Who:** Auto · **Spec:** S5.1

**What it checks.** Valid files import; broken files are refused without damage.

**Preconditions.** Presets exist.

**Steps.**

    1. Export all
    2. Import it
    3. Import a corrupted file

**Expected.** Valid imports; broken file refused, library unchanged.

**What happened.**

> Export all produced a parseable presetcam.config with 34 assistant entries, builtInChanges and presets. Four values matched UI baseline.

**Remarks / gap.** No valid or corrupted import attempted; no user library overwritten.

**Evidence.** presetcam-config-20261221-1939.json

### K06 — QR and Lightroom import

**Status:** Partial · **Priority:** P2 · **Area:** Camera Lab and data · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:26 · **Who:** Both · **Spec:** S5

**What it checks.** Preset sharing and XMP import.

**Preconditions.** A Lightroom XMP file.

**Steps.**

    1. Export a QR
    2. Scan it
    3. Import the XMP

**Expected.** Preset arrives; notes list unsupported fields.

**What happened.**

> Generated a QR from built-in Daily and read its screenshot back through the app picker. Read-back UI: Add this preset?; Daily; Cancel; Add

**Remarks / gap.** No duplicate preset added; Lightroom XMP import not tested.

**Evidence.** QR code for Daily; on-device QR decoder and confirmation UI

### L01 — Look: Original

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:00 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Original look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Original selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=NONE. At 4096 evenly spaced pixels: 10 with any channel at 255, 0 at 0, 157 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210036_115.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210036_115.jpg](evidence/PC_20261221_210036_115.jpg)

### L02 — Look: Natural

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:00 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Natural look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Natural selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=NATURAL. At 4096 evenly spaced pixels: 7 with any channel at 255, 3 at 0, 93 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210044_138.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210044_138.jpg](evidence/PC_20261221_210044_138.jpg)

### L03 — Look: Rich contrast

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:00 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Rich contrast look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Rich contrast selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=RICH. At 4096 evenly spaced pixels: 827 with any channel at 255, 1627 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210054_831.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210054_831.jpg](evidence/PC_20261221_210054_831.jpg)

### L04 — Look: Bright & airy

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:01 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Bright & airy look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Bright & airy selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=BRIGHT. At 4096 evenly spaced pixels: 2213 with any channel at 255, 0 at 0, 517 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210105_999.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210105_999.jpg](evidence/PC_20261221_210105_999.jpg)

### L05 — Look: Warm film

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:01 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Warm film look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Warm film selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=WARM_FILM. At 4096 evenly spaced pixels: 339 with any channel at 255, 39 at 0, 1 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210117_026.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210117_026.jpg](evidence/PC_20261221_210117_026.jpg)

### L06 — Look: Cool

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:02 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Cool look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Cool selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=COOL. At 4096 evenly spaced pixels: 48 with any channel at 255, 33 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210204_766.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210204_766.jpg](evidence/PC_20261221_210204_766.jpg)

### L07 — Look: Matte fade

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:02 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Matte fade look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Matte fade selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=MATTE. At 4096 evenly spaced pixels: 0 with any channel at 255, 0 at 0, 1 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210217_395.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210217_395.jpg](evidence/PC_20261221_210217_395.jpg)

### L08 — Look: Teal & orange

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:04 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Teal & orange look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Teal & orange selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TEAL_ORANGE. At 4096 evenly spaced pixels: 408 with any channel at 255, 928 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210439_801.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210439_801.jpg](evidence/PC_20261221_210439_801.jpg)

### L09 — Look: Night tungsten

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:04 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Night tungsten look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Night tungsten selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=NIGHT_TUNGSTEN. At 4096 evenly spaced pixels: 305 with any channel at 255, 1352 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210453_662.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210453_662.jpg](evidence/PC_20261221_210453_662.jpg)

### L10 — Look: Golden hour

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:05 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Golden hour look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Golden hour selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=GOLDEN. At 4096 evenly spaced pixels: 1167 with any channel at 255, 350 at 0, 1 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210504_280.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210504_280.jpg](evidence/PC_20261221_210504_280.jpg)

### L11 — Look: Flat

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:05 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Flat look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Flat selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=FLAT_LOG. At 4096 evenly spaced pixels: 0 with any channel at 255, 0 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210518_788.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210518_788.jpg](evidence/PC_20261221_210518_788.jpg)

### L12 — Look: Fresh food

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:05 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Fresh food look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Fresh food selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=FRESH_FOOD. At 4096 evenly spaced pixels: 1647 with any channel at 255, 789 at 0, 200 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210529_761.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210529_761.jpg](evidence/PC_20261221_210529_761.jpg)

### L13 — Look: Soft pastel

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:05 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Soft pastel look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Soft pastel selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=SOFT_PASTEL. At 4096 evenly spaced pixels: 1156 with any channel at 255, 0 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210543_549.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210543_549.jpg](evidence/PC_20261221_210543_549.jpg)

### L14 — Look: Tungsten cinema

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:06 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Tungsten cinema look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Tungsten cinema selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TUNGSTEN_CINEMA. At 4096 evenly spaced pixels: 249 with any channel at 255, 636 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210555_002.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210555_002.jpg](evidence/PC_20261221_210555_002.jpg)

### L15 — Look: Bleach bypass

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:06 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Bleach bypass look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Bleach bypass selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=BLEACH_BYPASS. At 4096 evenly spaced pixels: 0 with any channel at 255, 2 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210609_803.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210609_803.jpg](evidence/PC_20261221_210609_803.jpg)

### L16 — Look: Mono red filter

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:06 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Mono red filter look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Mono red filter selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=MONO_RED. At 4096 evenly spaced pixels: 1 with any channel at 255, 1 at 0, 4096 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210621_388.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210621_388.jpg](evidence/PC_20261221_210621_388.jpg)

### L17 — Look: Toned mono

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:06 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Toned mono look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Toned mono selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TONED_MONO. At 4096 evenly spaced pixels: 0 with any channel at 255, 0 at 0, 2377 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210635_956.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210635_956.jpg](evidence/PC_20261221_210635_956.jpg)

### L18 — Look: Vivid pop

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:06 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Vivid pop look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Vivid pop selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=VIVID_POP. At 4096 evenly spaced pixels: 1949 with any channel at 255, 774 at 0, 11 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210647_552.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210647_552.jpg](evidence/PC_20261221_210647_552.jpg)

### L19 — Look: True tone

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:07 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the True tone look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> True tone selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=TRUE_TONE. At 4096 evenly spaced pixels: 700 with any channel at 255, 1479 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210702_284.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210702_284.jpg](evidence/PC_20261221_210702_284.jpg)

### L20 — Look: Soft glow

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 939ae2f · **Tested:** 2026-12-21 21:07 · **Who:** Both · **Spec:** S8

**What it checks.** Apply the Soft glow look to a test photo and to live view.

**Preconditions.** A test photo with a face, foliage, sky and a neutral patch.

**Steps.**

    1. Select the look
    2. Compare with Natural at fit and 100 percent
    3. Check skin and neutrals
    4. Compare live view with the saved photo

**Expected.** Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.

**What happened.**

> Soft glow selected on rear Daily Single; saved 4080x3060 JPEG, XMP look=SOFT_GLOW. At 4096 evenly spaced pixels: 950 with any channel at 255, 14 at 0, 0 with R=G=B.

**Remarks / gap.** Same rear setup, separate exposures. Sample counts describe this JPEG; skin hue, live-to-saved match and full-resolution controlled comparison not established.

**Evidence.** PC_20261221_210713_597.jpg; decoded JPEG pixels, capture XMP and Daily read-back

**Images.**

![PC_20261221_210713_597.jpg](evidence/PC_20261221_210713_597.jpg)

### L21 — Skin tones under every hue-shifting look

**Status:** Partial · **Priority:** P0 · **Area:** Look · **Root cause:** R13 — skin under looks · **Build:** 939ae2f · **Tested:** 2026-12-21 22:42 · **Who:** You · **Spec:** B-04

**What it checks.** Ten skin tones under warm, cool and mixed light must stay natural.

**Preconditions.** Photos or models of a range of skin tones.

**Steps.**

    1. Apply each hue-shifting look
    2. Measure the skin hue shift
    3. Look for orange, grey or green faces

**Expected.** Hue moves at most 5 degrees; chroma stays 0.85 to 1.18 of the original.

**What happened.**

> At 100% strength, 136/160 synthetic swatch/look pairs exceeded either the 5-degree OKLab hue threshold or the 0.85-1.18 chroma-ratio range at the LUT stage. Range of ratios: 0.009-3.023. Maximum angle 172.74 degrees (Cool on nearly neutral dark 292420; hue is unstable at low chroma).

**Remarks / gap.** Measurements from resident phone LUTs, not photos or full GPU outputs. Ten digital swatches under one input transform do not establish skin rendition under warm/cool/mixed light.

**Evidence.** Installed 939ae2f: read-only debugger snapshot of all 16 non-mono graded 33x33x33 RGBA lookup tables; trilinear lookup and FilterShaders strength formula. Input sRGB: f6ede4,f3e7db,f7ead0,eadaba,d7bd96,a07e56,825c43,604134,3a312a,292420.

### L22 — Look strength 0 to 150 percent

**Status:** Partial · **Priority:** P1 · **Area:** Look · **Root cause:** R13 — skin under looks · **Build:** 939ae2f · **Tested:** 2026-12-21 22:42 · **Who:** Auto · **Spec:** S8

**What it checks.** Skin never gets more than the designed look above 100 percent.

**Preconditions.** Any look.

**Steps.**

    1. Set 50, 100, 150 percent
    2. Compare skin

**Expected.** Skin identical at 100 and 150.

**What happened.**

> Applied the installed shader LUT-stage calculation to the exact resident atlases at 50%, 100%, 150%. All 160 swatch/look pairs changed from 50% to 100%. From 100% to 150%, 125/160 differed by at least one 8-bit RGB code; largest single-channel difference 17. Thus this stage does not cap all ten tested skin-colour swatches identically.

**Remarks / gap.** Controlled same-input stage test, not slider interaction or saved skin pixels. Later rendering stages and actual portrait appearance not assessed.

**Evidence.** Installed 939ae2f: read-only debugger snapshot of all 16 non-mono graded 33x33x33 RGBA lookup tables; trilinear lookup and FilterShaders strength formula. Input sRGB: f6ede4,f3e7db,f7ead0,eadaba,d7bd96,a07e56,825c43,604134,3a312a,292420.

### M01 — Smart photo

**Status:** Partial · **Priority:** P0 · **Area:** Multi-frame · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 64fc83c · **Tested:** 2026-12-21 22:55 · **Who:** Both · **Spec:** S9

**What it checks.** Four frames merged: less noise, more detail than one.

**Preconditions.** Daily, Smart chip.

**Steps.**

    1. Shoot static, then handheld
    2. Compare with a single frame at 100 percent

**Expected.** Cleaner and sharper; saved within 25 s.

**What happened.**

> Super-resolution Smart saved (27953 ms, 5774x4330).

**Remarks / gap.** Normal Smart timing recorded in F04; quality comparison needs a handheld A/B. [phone thermal status 1]

**Evidence.** events.log

### M03 — HDR merge

**Status:** Partial · **Priority:** P0 · **Area:** Multi-frame · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** Both · **Spec:** S9

**What it checks.** Three exposures merged.

**Preconditions.** HDR merge preset.

**Steps.**

    1. Shoot a backlit window scene

**Expected.** Window and room both kept; no halos.

**What happened.**

> P51 logged HDR saved from 3 frames; merge 11615 ms, save 233 ms, decoded JPEG at 4080x3060.

**Remarks / gap.** Did not compare a controlled backlit scene to single frame or assess halos.

**Evidence.** events.log and PC_20261221_192704_252.jpg

**Images.**

![PC_20261221_192704_252.jpg](evidence/PC_20261221_192704_252.jpg)

### M07 — Bracket, panorama, time-lapse, multi-exposure

**Status:** Partial · **Priority:** P2 · **Area:** Multi-frame · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:31 · **Who:** Both · **Spec:** S9

**What it checks.** Each special mode saves.

**Preconditions.** Camera open.

**Steps.**

    1. Run each
    2. Pan slowly for the panorama

**Expected.** Each saves; panorama seam-free.

**What happened.**

> AEB 3 produced distinct EXIF ISO x seconds: 4.63 (-1EV), 9.27 (0EV), 18.55 (+1EV). Time-lapse saved 116 frames/3.867 s. Two presses with Multiple exposure enabled produced: PC_20261221_213116_513.jpg; PC_20261221_213126_901.jpg; PC_20261221_213132_801_multi.jpg

**Remarks / gap.** Restored Multiple exposure off. Panorama with a physical pan and scene-dependent blend quality not tested.

**Evidence.** PC_20261221_213015_231 bracket files; PC_20261221_212920_554.mp4; PC_20261221_213116_513.jpg; PC_20261221_213126_901.jpg; PC_20261221_213132_801_multi.jpg

**Images.**

![PC_20261221_213116_513.jpg](evidence/PC_20261221_213116_513.jpg) ![PC_20261221_213126_901.jpg](evidence/PC_20261221_213126_901.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_212920_554.mp4

### M08 — Out-of-memory path

**Status:** Partial · **Priority:** P1 · **Area:** Multi-frame · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 18:47 · **Who:** Auto · **Spec:** S16

**What it checks.** A merge that runs out of memory still saves something.

**Preconditions.** Large frames.

**Steps.**

    1. Shoot Smart with the heap near full (open several heavy apps)
    2. Read the result

**Expected.** Merged photo or the sharpest single frame saved with a note.

**What happened.**

> A real OOM during the 16-frame Tripod Night RAW JPEG stage saved a one-frame JPEG fallback. Normal Smart likewise saved a one-frame JPEG after OOM on 331dd56.

**Remarks / gap.** Fallback saves verified in app logs and gallery listing; sharpest-frame choice and visible fallback message not verified.

**Evidence.** events.log (17:47 and 17:53); errors.log; gallery file listing

### N02 — Super-resolution quality

**Status:** Partial · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 22:37 · **Who:** Both · **Spec:** B-29

**What it checks.** The extra pixels must hold real detail, not smoothing.

**Preconditions.** N01 passes.

**Steps.**

    1. Shoot the same scene three ways: static, handheld, normal Smart (switch off)
    2. Pull the photos
    3. Compare 100 percent crops of text, foliage and fabric

**Expected.** Handheld super-resolution shows more real detail than normal Smart; static is no worse; no invented texture or halos.

**What happened.**

> Same text/cloth setup. Normal Smart acquired 4 frames, ran out of memory and saved a 4080x3060 single-frame fallback. Static lab super-resolution saved 5774x4330 from 4 frames, agreement 94%. Native 256x256 center mean horizontal luma gradient: 12.549 vs 8.394 (different image scales). Handheld trial acquired 4 frames and logged 94% agreement, but no final JPEG or save event was verified after Home during processing.

**Remarks / gap.** No valid normal four-frame reference and no verified handheld export. Native gradient is not resolving power or evidence of better detail. No pass for texture or halos; lab switch restored off.

**Evidence.** PC_20261221_223043_034.jpg, PC_20261221_223206_693.jpg; events.log 22:30:43-22:33:58.

**Images.**

![PC_20261221_223043_034.jpg](evidence/PC_20261221_223043_034.jpg) ![PC_20261221_223206_693.jpg](evidence/PC_20261221_223206_693.jpg)

### N05 — RAW developer against the phone decoder

**Status:** Partial · **Priority:** P0 · **Area:** Changes of this session · **Root cause:** R15 — DNG edits sideways on the platform path · **Build:** 939ae2f · **Tested:** 2026-12-21 22:07 · **Who:** Auto · **Spec:** B-08

**What it checks.** The in-app RAW developer must give a faithful picture.

**Preconditions.** A DNG from the Daylight RAW preset including a grey card or neutral surface, skin and sky.

**Steps.**

    1. Open the DNG in the editor with the lab switch off
    2. Open it again with the switch on
    3. Pull both renders
    4. Compare neutral, skin, foliage, sky and a light source

**Expected.** Neutrals neutral; colours close to the phone decoder; blown highlights go white, not magenta; picture upright; opens in under 10 s.

**What happened.**

> Same Daylight RAW DNG with +0.10 EV exported twice. Flag OFF then ON: PC_EDIT_20261221_220549.jpg 4064x3044, orientation=1, mean RGB=141/150.1/128.4; PC_EDIT_20261221_220636.jpg 3060x4080, orientation=1, mean RGB=81.8/89.2/77. ON run logged PresetCam development in 3802 ms. Editor controls appeared in 2362/2397 ms; not a full-render latency measurement. Rotation check against the paired, EXIF-oriented camera JPEG (central 56x56 luminance correlation): PC_EDIT_20261221_220549.jpg 0/90/180/270=0.007/0.76/0.014/-0.098; PC_EDIT_20261221_220636.jpg 0/90/180/270=0.834/0.099/0.055/0.1

**Remarks / gap.** The platform-decoded edit export is sideways relative to the camera JPEG; the PresetCam developer output has portrait dimensions. Do not equate editor-shell readiness with render time or infer colour accuracy without a target.

**Evidence.** PC_20261221_185049_375.dng; both named exports; events.log 22:06:21; PC_20261221_185049_375.jpg

**Images.**

![PC_EDIT_20261221_220549.jpg](evidence/PC_EDIT_20261221_220549.jpg) ![PC_EDIT_20261221_220636.jpg](evidence/PC_EDIT_20261221_220636.jpg) ![PC_20261221_185049_375.jpg](evidence/PC_20261221_185049_375.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_185049_375.dng

### N06 — RAW developer fallback

**Status:** Partial · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** R15 — DNG edits sideways on the platform path · **Build:** 939ae2f · **Tested:** 2026-12-21 21:16 · **Who:** Auto · **Spec:** B-08

**What it checks.** A file the developer cannot read must still open.

**Preconditions.** Lab switch on.

**Steps.**

    1. Rename a JPEG to .dng and open it
    2. Open a non-Bayer DNG if available

**Expected.** The phone decoder is used; no crash; a log line says why.

**What happened.**

> With own RAW developer verified ON, a JPEG copied to .dng (MediaStore MIME image/x-adobe-dng) opened in the editor and Exposure responded. Same PID throughout; restored flag OFF.

**Remarks / gap.** No fallback reason found in app events/errors during trial. File opened, but which decoder handled it is unproven. No non-Bayer fixture tested.

**Evidence.** PC_TEST_N06_50c98bab.dng; MediaStore 29699; UI and diagnostics 21:15-21:16

### N13 — Noise profile in merged RAW

**Status:** Partial · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** R1 — multi-frame finishing runs out of memory · **Build:** 939ae2f · **Tested:** 2026-12-21 17:53 · **Who:** Both · **Spec:** B-10

**What it checks.** The merged DNG carries the camera noise model and is cleaner than a single frame.

**Preconditions.** Tripod or table, dim scene.

**Steps.**

    1. Shoot Tripod night RAW
    2. Pull the DNG
    3. Read tag 51041
    4. Compare flat-patch noise with a single-frame DNG

**Expected.** Tag present; merged noise clearly lower; colours unchanged.

**What happened.**

> Confirmed Tripod night RAW preset. RAW merge wrote 16 frames in 25383 ms. Fresh merged DNG contains NoiseProfile. The separate JPEG merge ran out of memory and saved a one-frame fallback.

**Remarks / gap.** DNG tag verified; independent RAW development and paired noise measurement still pending.

**Evidence.** events.log, errors.log, PC_20261221_175231_343.dng

**Other files (full size on the PC, not shown):** PC_20261221_175231_343.dng

### N20 — Edit provenance in XMP

**Status:** Partial · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:53 · **Who:** Auto · **Spec:** B-28

**What it checks.** A saved edit says whether it holds generated, reconstructed or reshaped content.

**Preconditions.** AI models downloaded.

**Steps.**

    1. Save one edit each with AI eraser, AI 2x, Slim and a plain tone edit
    2. Pull the four files and read the XMP

**Expected.** First three carry Generated, Reconstructed and Reshaped true; the tone edit none; all open in the gallery.

**What happened.**

> The decoded +0.75 EV edit copy has XMP Generated=false, Reconstructed=false and Reshaped=false. Denoise + AI 2x copy decoded at 6120x8160; XMP Generated=false, Reconstructed=true, Reshaped=false. Eraser-only decoded JPEG: presetcam:Generated="true", presetcam:Reconstructed="false", presetcam:Reshaped="false". Slim-only edit copy confirmed presetcam:Reshaped=true directly on device, without pulling the selected photo.

**Remarks / gap.** Four edit types now have file provenance evidence. Not all four were separately opened in Gallery; other flags on Slim were not inspected.

**Evidence.** PC_20261221_193333_352.jpg; PC_EDIT_20261221_193514.jpg; PC_EDIT_20261221_203910.jpg; PC_EDIT_20261221_204011.jpg; user-selected Slim copy verified on phone; filename withheld

**Images.**

![PC_20261221_193333_352.jpg](evidence/PC_20261221_193333_352.jpg) ![PC_EDIT_20261221_193514.jpg](evidence/PC_EDIT_20261221_193514.jpg) ![PC_EDIT_20261221_203910.jpg](evidence/PC_EDIT_20261221_203910.jpg) ![PC_EDIT_20261221_204011.jpg](evidence/PC_EDIT_20261221_204011.jpg)

### N21 — Personal-use models switch

**Status:** Partial · **Priority:** P2 · **Area:** Changes of this session · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:36 · **Who:** Auto · **Spec:** B-32

**What it checks.** The setting that allows non-commercial models works and persists.

**Preconditions.** Editor AI models sheet.

**Steps.**

    1. Turn the switch on
    2. Reopen the sheet
    3. Read the rejected list text

**Expected.** The switch persists; the text explains it; nothing personal is listed because none are published.

**What happened.**

> Toggled the actual Personal-use models switch from off to on, closed and reopened Models: checked=true. Sheet explained non-commercial licensing and listed only three MIT/BSD models, 79 MB installed.

**Remarks / gap.** Sheet showed Saved list, offline. No rejected-list text visible; cannot verify current remote catalog. Restored switch off.

**Evidence.** Editor > AI > Models on device (20:36)

### N22 — Flat to standard LUT export

**Status:** Partial · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:29 · **Who:** Both · **Spec:** B-26

**What it checks.** The Flat look can be inverted in any grading tool.

**Preconditions.** Settings.

**Steps.**

    1. Settings > Save Flat to standard LUT
    2. Pull the .cube
    3. Count the lines
    4. Load it in an editor on a Flat clip

**Expected.** Valid header; 35937 data lines; the flat clip looks normal after the LUT.

**What happened.**

> Export completed: LUT_3D_SIZE 33, 35937 numeric RGB rows, expected 35937.

**Remarks / gap.** Header and payload validated; visual Flat-to-standard grading in an independent editor not checked.

**Evidence.** presetcam-flat-to-standard.cube

### N23 — Extract contents and round trip

**Status:** Partial · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:37 · **Who:** Auto · **Spec:** B-02, B-03

**What it checks.** The extract names the build and each look real skin protection.

**Preconditions.** App installed.

**Steps.**

    1. Extract everything
    2. Read buildCommit, apkSha256, looks[].lutSkin, the Bleach bypass skinException
    3. Import the file

**Expected.** All fields present; import works.

**What happened.**

> Extract JSON parsed: format=presetcam.extract, version=2, buildCommit=939ae2f0bd9ff6940187d63336fb5c5d8198049f, matching APK hash=True, 18/20 looks have lutSkin; Bleach bypass exception: Bleach bypass desaturates everything, skin included; full protection would bring skin colour back and undo the look. Original and Natural lack a numeric lutSkin; Flat, Mono red filter and Toned mono are 0.0; Bleach bypass 0.6; fourteen others 1.0.

**Remarks / gap.** Diagnostic extract is distinct from an importable configuration; no backup restore performed.

**Evidence.** presetcam-extract-20261221-1928.json

### N24 — Flat look label

**Status:** Partial · **Priority:** P2 · **Area:** Changes of this session · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:39 · **Who:** Auto · **Spec:** B-15

**What it checks.** The look is named Flat, not Log.

**Preconditions.** None.

**Steps.**

    1. Open the looks list
    2. Open the Cinematic flat preset info

**Expected.** Label Flat; the preset still records HLG.

**What happened.**

> The on-phone looks strip reads Flat. Cinematic flat output independently measured as hvc1 2160x3840 with colr transfer=18 (HLG).

**Remarks / gap.** Look strip and saved transfer verified; did not inspect the preset info sheet.

**Evidence.** Rear PHOTO looks list; PC_20261221_191553_021.mp4 (P27)

**Other files (full size on the PC, not shown):** PC_20261221_191553_021.mp4

### N25 — arm64-only build

**Status:** Partial · **Priority:** P0 · **Area:** Changes of this session · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 331dd56 · **Tested:** 2026-12-21 17:40 · **Who:** Auto · **Spec:** B-22

**What it checks.** Removing other ABIs must not break any native feature.

**Preconditions.** APK 147 MB build.

**Steps.**

    1. Use ML Kit faces, LiteRT AI, GPU looks, RAW, super-resolution
    2. Read errors.log

**Expected.** No UnsatisfiedLinkError or missing library.

**What happened.**

> No missing-library error after the camera, merges, RAW and super-resolution ran.

**Remarks / gap.** ML Kit faces and LiteRT AI not exercised in the batch. [phone thermal status 1]

**Evidence.** errors.log

### N26 — Error log after the batch

**Status:** Partial · **Priority:** P1 · **Area:** Changes of this session · **Root cause:** R14 — smaller defects · **Build:** 64fc83c · **Tested:** 2026-12-21 22:58 · **Who:** Auto · **Spec:** B-11

**What it checks.** No avoidable errors remain.

**Preconditions.** Whole batch run.

**Steps.**

    1. Read errors.log
    2. Group by message

**Expected.** No repeated entries; every remaining error is understood and noted.

**What happened.**

> errors.log now: 8x ERROR [CameraEngine] Adaptive detail not applied; 15x ERROR [Stack] Merge out of memory; 2x ERROR [CameraEngine] Zoom not applied; 9x ERROR [CameraEngine] Use case combination rejected; 1x ERROR [Panorama] Turn the phone slowly to one side to take a panorama; 6x ERROR [CameraEngine] Slow-motion session rejected at 240 fps; 3x ERROR [CameraEngine] Slow-motion session rejected at 120 fps

**Remarks / gap.** Re-read after the whole batch. [phone thermal status 1]

**Evidence.** errors.log

### N27 — RAW from all four lenses (after the lens-lock fix)

**Status:** Partial · **Priority:** P0 · **Area:** Changes of this session · **Root cause:** R3 — 3x lens refused for RAW · **Build:** 939ae2f · **Tested:** 2026-12-21 17:50 · **Who:** Auto · **Spec:** B-09

**What it checks.** The DNG from each zoom pill comes from its own lens.

**Preconditions.** Lens-lock fix installed.

**Steps.**

    1. Daylight RAW at 0.6, 1, 3 and 5
    2. Pull the DNGs
    3. Read the EXIF focal length

**Expected.** Focal lengths differ per lens (about 2.2, 6.3, 9 and 15 mm).

**What happened.**

> 3x retest still produced a 6.3 mm DNG from lens 5; lens 6 refused to stream.

**Remarks / gap.** Earlier build 331dd56: 0.6x / 1x / 3x / 5x = 2.2 / 6.3 / 6.3 / 18.6 mm. Only 3x was rerun on 939ae2f.

**Evidence.** events.log, DNG focal length tag

### P01 — Preset: Daily

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:13 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Daily preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: neutral look; 1x lens says it gives a standard JPEG.

**What happened.**

> Saved PC_20261221_231335_514.jpg 4080x3060 5273 KB; 0 new errors; read-back Daily: as planned; 2026-12-21 23:13:35.515 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_231335_514.jpg](evidence/PC_20261221_231335_514.jpg)

### P02 — Preset: Daylight RAW

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:14 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Daylight RAW preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: DNG plus JPEG pair; auto white balance.

**What happened.**

> Saved PC_20261221_231402_902.jpg 4080x3060 6721 KB + DNG PC_20261221_231402_902.dng; 0 new errors; read-back Daylight RAW: as planned; 2026-12-21 23:14:02.903 INFO  [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_231402_902.jpg](evidence/PC_20261221_231402_902.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_231402_902.dng

### P03 — Preset: Portrait 3x

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:14 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Portrait 3x preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 3x lens (after fix); faces natural.

**What happened.**

> Saved PC_20261221_231419_883.jpg 4080x3060 1345 KB; 0 new errors; read-back Portrait 3x: as planned; 2026-12-21 23:14:19.884 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_231419_883.jpg](evidence/PC_20261221_231419_883.jpg)

### P04 — Preset: Night

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:14 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Night preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: vendor Night extension; strength slider works.

**What happened.**

> Saved PC_20261221_231436_581.jpg 4080x3060 2436 KB; 0 new errors; read-back Night: as planned; 2026-12-21 23:14:36.581 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_231436_581.jpg](evidence/PC_20261221_231436_581.jpg)

### P05 — Preset: Tripod night RAW

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R9 — capture while the camera reopens · **Build:** 64fc83c · **Tested:** 2026-12-21 23:53 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Tripod night RAW preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 16 frames; merged DNG kept; 2 s timer.

**What happened.**

> Saved  + DNG PC_20261221_235323_878.dng; 0 new errors; no read-back line; 2026-12-21 23:53:23.879 INFO  [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false. Warnings on screen: Phone is near its heat limit: saving power to keep shooting.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1]

**Evidence.** adb pull, events.log

**Other files (full size on the PC, not shown):** PC_20261221_235323_878.dng

### P06 — Preset: Action

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:19 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Action preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 1/1000 s; ISO rises rather than blur.

**What happened.**

> Saved PC_20261221_231923_129.jpg 4080x3060 5903 KB; 0 new errors; read-back Action: as planned; 2026-12-21 23:19:23.130 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: Limits of this shot / • Too dark for these settings: the photo will be about 1.0 stop dark. Use a tripod preset or Night / For this light the shutter is 1/500 instead of 1/1000, to keep the picture clean  (+1).

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_231923_129.jpg](evidence/PC_20261221_231923_129.jpg)

### P07 — Preset: Zoom 5x

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:19 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Zoom 5x preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 5x lens (after fix); Ultra HDR note.

**What happened.**

> Saved PC_20261221_231940_392.jpg 4080x3060 2980 KB; 0 new errors; read-back Zoom 5x: as planned; 2026-12-21 23:19:40.392 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_231940_392.jpg](evidence/PC_20261221_231940_392.jpg)

### P09 — Preset: Golden hour

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:27 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Golden hour preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: no orange skin.

**What happened.**

> Saved PC_20261221_232658_744.jpg 4080x3060 1274 KB + DNG PC_20261221_232658_744.dng; 0 new errors; read-back Golden hour: as planned; 2026-12-21 23:26:58.745 INFO  [CameraEngine] Capture RAW_JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232658_744.jpg](evidence/PC_20261221_232658_744.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_232658_744.dng

### P10 — Preset: Landscape

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:27 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Landscape preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: hyperfocal focus; highlights protected.

**What happened.**

> Saved PC_20261221_232716_073.jpg 4080x3060 6274 KB + DNG PC_20261221_232716_073.dng; 0 new errors; read-back Landscape: as planned; 2026-12-21 23:27:16.073 INFO  [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false. Warnings on screen: Limits of this shot.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232716_073.jpg](evidence/PC_20261221_232716_073.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_232716_073.dng

### P11 — Preset: Architecture 0.6x

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:27 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Architecture 0.6x preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: ultra-wide; lines straight; distortion low.

**What happened.**

> Saved PC_20261221_232732_931.jpg 4080x3060 5038 KB + DNG PC_20261221_232732_931.dng; 0 new errors; read-back Architecture 0.6x: as planned; 2026-12-21 23:27:32.932 INFO  [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232732_931.jpg](evidence/PC_20261221_232732_931.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_232732_931.dng

### P12 — Preset: Portrait 3x warm

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** Test harness — rerun, not an app bug · **Build:** 64fc83c · **Tested:** 2026-12-21 23:27 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Portrait 3x warm preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 3x lens; warm film look.

**What happened.**

> Saved PC_20261221_232750_248.jpg 4080x3060 5039 KB + DNG PC_20261221_232750_248.dng; 0 new errors; read-back Architecture 0.6x: as planned; 2026-12-21 23:27:50.248 INFO  [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232750_248.jpg](evidence/PC_20261221_232750_248.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_232750_248.dng

### P13 — Preset: Food

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:28 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Food preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 2x crop labelled; colours restrained.

**What happened.**

> Saved PC_20261221_232826_822.jpg 4080x3060 1340 KB; 0 new errors; read-back Food: as planned; 2026-12-21 23:28:26.823 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: 2x is a crop of the 1x lens: slightly softer detail than the lens's own view.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232826_822.jpg](evidence/PC_20261221_232826_822.jpg)

### P14 — Preset: Close-up / macro

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:28 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Close-up / macro preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: switches to the close-focus lens.

**What happened.**

> Saved PC_20261221_232843_830.jpg 4080x3060 5444 KB; 0 new errors; read-back Close-up / macro: as planned; 2026-12-21 23:28:43.831 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232843_830.jpg](evidence/PC_20261221_232843_830.jpg)

### P15 — Preset: Concert

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:29 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Concert preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 2x crop; -2/3 EV; 1/250 s.

**What happened.**

> Saved PC_20261221_232928_649.jpg 4080x3060 3865 KB + DNG PC_20261221_232928_649.dng; 0 new errors; read-back Concert: as planned; 2026-12-21 23:29:28.650 INFO  [CameraEngine] Capture RAW_JPEG uhdr=false gpu=false mirror=false. Warnings on screen: 2x is a crop of the 1x lens: slightly softer detail than the lens's own view  (+1).

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232928_649.jpg](evidence/PC_20261221_232928_649.jpg)

**Other files (full size on the PC, not shown):** PC_20261221_232928_649.dng

### P16 — Preset: Kids & pets

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:29 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Kids & pets preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 1/320 s; speed priority.

**What happened.**

> Saved PC_20261221_232945_896.jpg 4080x3060 5723 KB; 0 new errors; read-back Kids & pets: as planned; 2026-12-21 23:29:45.896 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: For this light the shutter is 1/250 instead of 1/320, to keep the picture clean  (+1).

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_232945_896.jpg](evidence/PC_20261221_232945_896.jpg)

### P17 — Preset: Night city

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:30 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Night city preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: highlight priority active.

**What happened.**

> Saved PC_20261221_233030_176.jpg 4080x3060 1323 KB; 0 new errors; read-back Night city: as planned; 2026-12-21 23:30:30.177 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233030_176.jpg](evidence/PC_20261221_233030_176.jpg)

### P18 — Preset: Selfie natural

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:08 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Selfie natural preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: front camera; skin natural.

**What happened.**

> New photo: PC_20261222_000833_923.jpg; 0 new errors; INFO  [CameraEngine] Read-back Selfie natural: as planned

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

**Images.**

![PC_20261222_000833_923.jpg](evidence/PC_20261222_000833_923.jpg)

### P19 — Preset: Selfie bright

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:08 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Selfie bright preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: background not clipped.

**What happened.**

> New photo: PC_20261222_000850_091.jpg; 0 new errors; INFO  [CameraEngine] Read-back Selfie bright: as planned

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

**Images.**

![PC_20261222_000850_091.jpg](evidence/PC_20261222_000850_091.jpg)

### P20 — Preset: Selfie warm glow

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:09 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Selfie warm glow preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: warmth restrained; skin protected.

**What happened.**

> New photo: PC_20261222_000905_484.jpg; 0 new errors; INFO  [CameraEngine] Read-back Selfie warm glow: as planned

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

**Images.**

![PC_20261222_000905_484.jpg](evidence/PC_20261222_000905_484.jpg)

### P21 — Preset: Selfie portrait

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:09 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Selfie portrait preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: hair and glasses edges clean.

**What happened.**

> New photo: PC_20261222_000924_682.jpg; 0 new errors; INFO  [CameraEngine] Read-back Selfie portrait: as planned

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

**Images.**

![PC_20261222_000924_682.jpg](evidence/PC_20261222_000924_682.jpg)

### P22 — Preset: Selfie beauty

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R12 — read-back missing · **Build:** 64fc83c · **Tested:** 2026-12-22 00:10 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Selfie beauty preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: retouch reversible; geometry zero.

**What happened.**

> New photo: PC_20261222_000957_687.jpg; 0 new errors; no read-back line

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

**Images.**

![PC_20261222_000957_687.jpg](evidence/PC_20261222_000957_687.jpg)

### P23 — Preset: Selfie night

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:10 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Selfie night preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: honest low-light limits.

**What happened.**

> New photo: PC_20261222_001020_280.jpg; 0 new errors; INFO  [CameraEngine] Read-back Selfie night: as planned

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

**Images.**

![PC_20261222_001020_280.jpg](evidence/PC_20261222_001020_280.jpg)

### P24 — Preset: Reels 1080p

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R5 — video label vs saved file · **Build:** 64fc83c · **Tested:** 2026-12-21 23:42 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Reels 1080p preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: size, fps, audio as labelled.

**What happened.**

> Recorded PC_20261221_234152_073.mp4: 12 s, 1080x1920, 28302 KB, 0 new errors. Warnings on screen: Phone is near its heat limit: saving power to keep shooting.

**Remarks / gap.** Saved and error-free; frame rate, codec and picture not judged (no ffprobe). [thermal 1]

**Evidence.** adb pull, mp4 header

**Other files (full size on the PC, not shown):** PC_20261221_234152_073.mp4

### P32 — Preset: Beauty portrait

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:30 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Beauty portrait preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: retouch reversible; original kept.

**What happened.**

> Saved PC_20261221_233047_352.jpg 4080x3060 1210 KB; 0 new errors; read-back Beauty portrait: as planned; 2026-12-21 23:30:47.352 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233047_352.jpg](evidence/PC_20261221_233047_352.jpg)

### P33 — Preset: Vivid everyday

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:31 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Vivid everyday preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: no clipping; skin held.

**What happened.**

> Saved PC_20261221_233130_984.jpg 4080x3060 1385 KB; 0 new errors; read-back Vivid everyday: as planned; 2026-12-21 23:31:30.985 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233130_984.jpg](evidence/PC_20261221_233130_984.jpg)

### P34 — Preset: True tone

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:32 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the True tone preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: neutrals neutral.

**What happened.**

> Saved PC_20261221_233218_948.jpg 4080x3060 1394 KB; 0 new errors; read-back True tone: as planned; 2026-12-21 23:32:18.948 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233218_948.jpg](evidence/PC_20261221_233218_948.jpg)

### P35 — Preset: Mono street

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:32 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Mono street preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: channel-aware black and white.

**What happened.**

> Saved PC_20261221_233236_136.jpg 4080x3060 2343 KB; 0 new errors; read-back Mono street: as planned; 2026-12-21 23:32:36.136 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233236_136.jpg](evidence/PC_20261221_233236_136.jpg)

### P36 — Preset: Film 400

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:33 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Film 400 preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: film tones; restrained grain.

**What happened.**

> Saved PC_20261221_233327_600.jpg 4080x3060 2392 KB; 0 new errors; read-back Film 400: as planned; 2026-12-21 23:33:27.601 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233327_600.jpg](evidence/PC_20261221_233327_600.jpg)

### P37 — Preset: Vivid

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:49 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Vivid preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: gamut and clipping protected.

**What happened.**

> Saved PC_20261221_234906_560.jpg 4080x3060 1399 KB; 0 new errors; read-back Vivid: as planned; 2026-12-21 23:49:06.561 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: Phone is near its heat limit: saving power to keep shooting.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_234906_560.jpg](evidence/PC_20261221_234906_560.jpg)

### P38 — Preset: Muted fade

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:34 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Muted fade preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: tonal separation kept.

**What happened.**

> Saved PC_20261221_233436_181.jpg 4080x3060 1751 KB; 0 new errors; read-back Muted fade: as planned; 2026-12-21 23:34:36.182 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233436_181.jpg](evidence/PC_20261221_233436_181.jpg)

### P39 — Preset: Selfie B&W

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R10 — front camera exposes no accessibility tree · **Build:** 64fc83c · **Tested:** 2026-12-22 00:11 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Selfie B&W preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: skin and background separate.

**What happened.**

> New photo: PC_20261222_001101_968.jpg; 0 new errors; INFO  [CameraEngine] Read-back Selfie B&W: as planned

**Remarks / gap.** Front camera; preset found by OCR because the app exposes no accessibility nodes on the front camera.

**Evidence.** events.log, saved file

**Images.**

![PC_20261222_001101_968.jpg](evidence/PC_20261222_001101_968.jpg)

### P40 — Preset: Cinematic B&W

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** R5 — video label vs saved file · **Build:** 64fc83c · **Tested:** 2026-12-21 23:46 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Cinematic B&W preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: noise and grain steady.

**What happened.**

> Recorded PC_20261221_234557_883.mp4: 12 s, 1080x1920, 22285 KB, 0 new errors. Warnings on screen: Phone is near its heat limit: saving power to keep shooting.

**Remarks / gap.** Saved and error-free; frame rate, codec and picture not judged (no ffprobe). [thermal 1]

**Evidence.** adb pull, mp4 header

**Other files (full size on the PC, not shown):** PC_20261221_234557_883.mp4

### P44 — Preset: Moon

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:35 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Moon preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: dark-sky warning; craters not clipped (tripod, real moon).

**What happened.**

> Saved PC_20261221_233455_524.jpg 4080x3060 1381 KB; 0 new errors; read-back Moon: as planned; . Warnings on screen: Limits of this shot / • 10x is a crop of the 5x lens, so fine detail is softer than an optical zoom. / • Too dark for these settings: the photo will be about 9.0 stops dark. Use a tripod preset or Night / 10x is a crop of the 5x lens: slightly softer detail than the lens's own view.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233455_524.jpg](evidence/PC_20261221_233455_524.jpg)

### P45 — Preset: Sport 5x

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:35 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Sport 5x preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: 5x lens (after fix); burst.

**What happened.**

> Saved PC_20261221_233548_089.jpg 4080x3060 3328 KB; 0 new errors; read-back Sport 5x: as planned; 2026-12-21 23:35:48.089 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: Limits of this shot / • Too dark for these settings: the photo will be about 2.7 stops dark. Use a tripod preset or Night / For this light the shutter is 1/500 instead of 1/1000, to keep the picture clean.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233548_089.jpg](evidence/PC_20261221_233548_089.jpg)

### P46 — Preset: Street zone focus

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:36 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Street zone focus preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: fixed 3 m with approximate note.

**What happened.**

> Saved PC_20261221_233604_787.jpg 4080x3060 6243 KB; 0 new errors; read-back Street zone focus: as planned; 2026-12-21 23:36:04.788 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=true mirror=false. Warnings on screen: Limits of this shot / For this light the shutter is 1/250 instead of 1/500, to keep the picture clean  (+1).

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233604_787.jpg](evidence/PC_20261221_233604_787.jpg)

### P47 — Preset: Backlit portrait

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:36 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Backlit portrait preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: face exposed; sky kept.

**What happened.**

> Saved PC_20261221_233621_641.jpg 4000x3000 3561 KB; 0 new errors; read-back Backlit portrait: as planned; 2026-12-21 23:36:21.642 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233621_641.jpg](evidence/PC_20261221_233621_641.jpg)

### P48 — Preset: Snow & beach

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:37 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the Snow & beach preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: +2/3 EV; no grey snow.

**What happened.**

> Saved PC_20261221_233712_298.jpg 4080x3060 5516 KB; 0 new errors; read-back Snow & beach: as planned; 2026-12-21 23:37:12.298 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 0]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_233712_298.jpg](evidence/PC_20261221_233712_298.jpg)

### P51 — Preset: HDR merge

**Status:** Partial · **Priority:** P1 · **Area:** Preset · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:52 · **Who:** Both · **Spec:** S7

**What it checks.** Shoot one photo or a short clip with the HDR merge preset and check it does what it promises.

**Preconditions.** Camera running.

**Steps.**

    1. Select the preset from the strip (All list)
    2. Read the warnings and the status line
    3. Shoot one photo or 10 s of video
    4. Pull the file and read EXIF and size
    5. Open it

**Expected.** Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: merge runs; no halos.

**What happened.**

> Saved PC_20261221_235221_662.jpg 4080x3060 3129 KB; 0 new errors; read-back HDR merge: as planned; 2026-12-21 23:52:21.663 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: Phone is near its heat limit: saving power to keep shooting.

**Remarks / gap.** Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1]

**Evidence.** adb pull, events.log

**Images.**

![PC_20261221_235221_662.jpg](evidence/PC_20261221_235221_662.jpg)

### Q01 — Against Samsung Camera: Daylight portrait

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Daylight portrait with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q02 — Against Samsung Camera: Shade portrait

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Shade portrait with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q03 — Against Samsung Camera: Tungsten indoor portrait

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Tungsten indoor portrait with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q04 — Against Samsung Camera: Mixed-light portrait

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Mixed-light portrait with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q05 — Against Samsung Camera: Backlit portrait

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Backlit portrait with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q06 — Against Samsung Camera: Dark skin, warm and cool light

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Dark skin, warm and cool light with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q07 — Against Samsung Camera: Light skin, warm and cool light

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Light skin, warm and cool light with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q08 — Against Samsung Camera: Moving child or pet

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Moving child or pet with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q09 — Against Samsung Camera: Fast action

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Fast action with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q10 — Against Samsung Camera: Concert with stage lights

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Concert with stage lights with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q11 — Against Samsung Camera: Night street with neon

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Night street with neon with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q12 — Against Samsung Camera: Tripod night landscape

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Tripod night landscape with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q13 — Against Samsung Camera: High-dynamic-range landscape

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot High-dynamic-range landscape with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q14 — Against Samsung Camera: Architecture with straight lines

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Architecture with straight lines with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 0.6x - Samsung: 4000x3000 2590 KB, luma 144.1, sat 6.5%, clip hi 0.02% lo 0%, edge 6.56 | PresetCam: 4080x3060 5121 KB, luma 146, sat 9.2%, clip hi 0.03% lo 0%, edge 6.75

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 0.6 x](evidence/Q_samsung_0.6.jpg) ![PresetCam 0.6 x](evidence/Q_presetcam_0.6.jpg)

### Q15 — Against Samsung Camera: Ultra-wide close foreground

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Ultra-wide close foreground with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 0.6x - Samsung: 4000x3000 2590 KB, luma 144.1, sat 6.5%, clip hi 0.02% lo 0%, edge 6.56 | PresetCam: 4080x3060 5121 KB, luma 146, sat 9.2%, clip hi 0.03% lo 0%, edge 6.75

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 0.6 x](evidence/Q_samsung_0.6.jpg) ![PresetCam 0.6 x](evidence/Q_presetcam_0.6.jpg)

### Q16 — Against Samsung Camera: Food with mixed colours

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Food with mixed colours with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### Q17 — Against Samsung Camera: Fine hair, fabric and foliage

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:33 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Fine hair, fabric and foliage with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> User set up printed text and cloth under steady light. Samsung rear 1x and Daily rear 1x shots five seconds apart: displayed 3000x4000 vs 3060x4080. Across 14400 normalized central-grid samples, luminance correlation 0.984; mean luma 147.8 vs 143.9; any channel at 255 in 39 vs 41 samples, and no near-black (all channels <5) in either.

**Remarks / gap.** Real paired cloth scene, not all required hair/fabric/foliage subjects. Clipping and normalized luminance do not determine true fine-detail or colour accuracy. No overall winner assigned.

**Evidence.** 20261221_223012.jpg (Samsung) and PC_20261221_223017_236.jpg (Daily)

**Images.**

![PC_20261221_223017_236.jpg](evidence/PC_20261221_223017_236.jpg)

### Q18 — Against Samsung Camera: Moon against dark sky

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** R16 — looks clip / 5x darker and oversaturated · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Moon against dark sky with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 5x - Samsung: 4000x3000 3353 KB, luma 112.2, sat 13.9%, clip hi 0.03% lo 0%, edge 10.13 | PresetCam: 4080x3060 5590 KB, luma 100.9, sat 20.4%, clip hi 0.02% lo 0%, edge 10.32

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 5 x](evidence/Q_samsung_5.jpg) ![PresetCam 5 x](evidence/Q_presetcam_5.jpg)

### Q19 — Against Samsung Camera: Reflections and water

**Status:** Partial · **Priority:** P1 · **Area:** Comparison · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 23:04 · **Who:** You · **Spec:** B-31

**What it checks.** Shoot Reflections and water with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.

**Preconditions.** Both apps at 12 MP; phone steady where possible.

**Steps.**

    1. Shoot with Samsung Camera
    2. Shoot with PresetCam (Daily, and the best matching preset)
    3. Pull both
    4. View at fit-to-screen and at 100 percent
    5. Compare noise, detail, colour, highlights, skin

**Expected.** PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.

**What happened.**

> Same desk scene shot from the PC in both apps. 1x - Samsung: 4000x3000 2689 KB, luma 139.5, sat 8.4%, clip hi 0.13% lo 0%, edge 8.42 | PresetCam: 4080x3060 3999 KB, luma 145.4, sat 9.5%, clip hi 0.17% lo 0%, edge 8.44

**Remarks / gap.** The named scene (subject, light) was not set up; numbers compare exposure, colour, clipping and detail on the scene in front of the phone. Files in scratchpad qcompare.

**Evidence.** pulled JPEG pair

**Images.**

![Samsung 1 x](evidence/Q_samsung_1.jpg) ![PresetCam 1 x](evidence/Q_presetcam_1.jpg)

### R02 — Rotation, split screen, lock screen

**Status:** Partial · **Priority:** P1 · **Area:** Reliability · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:14 · **Who:** Auto · **Spec:** S15

**What it checks.** The camera recovers.

**Preconditions.** Camera open.

**Steps.**

    1. Rotate
    2. Split screen
    3. Lock and unlock

**Expected.** Preview returns.

**What happened.**

> Requested landscape on the rear camera. Android reported SCREEN_ORIENTATION_PORTRAIT and actual rotation 0 throughout. Rear ISO and shutter controls remained accessible. Restored original free rotation and user_rotation=0.

**Remarks / gap.** No actual landscape transition occurred; physical rotation, split screen and lock/unlock recovery are not verified.

**Evidence.** ADB window displays, wm user-rotation and guarded viewfinder accessibility checks at 22:11-22:12.

### R04 — Heat

**Status:** Partial · **Priority:** P1 · **Area:** Reliability · **Root cause:** R17 — heat guard too eager · **Build:** 939ae2f · **Tested:** 2026-12-21 22:18 · **Who:** You · **Spec:** S15

**What it checks.** Processing adapts to heat.

**Preconditions.** After 10 minutes of video.

**Steps.**

    1. Run merges

**Expected.** Thermal notice; reduced work.

**What happened.**

> During ordinary testing the app logged SAVING to COOLING (thermal=1, headroom 0.855), then COOLING to SAVING (0.769). During the shooting-mode sweep it logged NORMAL to SAVING for heat before the Auto merge.

**Remarks / gap.** No deliberate thermal stress or ten-minute recording. Power-state changes do not prove reduced merge work or a user-visible notice.

**Evidence.** PowerCare events 21:02:55, 21:04:16, 22:12:53

### R06 — Camera used by another app

**Status:** Partial · **Priority:** P2 · **Area:** Reliability · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:33 · **Who:** Both · **Spec:** S15

**What it checks.** The app explains and recovers.

**Preconditions.** Another camera app.

**Steps.**

    1. Open the other app first
    2. Open PresetCam

**Expected.** Clear message; recovers.

**What happened.**

> Samsung Camera owned device 20 and saved a rear photo. Switching to PresetCam produced a Samsung disconnect and a PresetCam device 0 connect in the same second. PresetCam saved a valid 3060x4080 displayed JPEG about three seconds later.

**Remarks / gap.** Normal foreground handoff works. Android released the other client; no simultaneous ownership conflict occurred, so the in-use warning was not tested.

**Evidence.** CameraService 22:30:14; Samsung 20261221_223012.jpg and Daily PC_20261221_223017_236.jpg

**Images.**

![PC_20261221_223017_236.jpg](evidence/PC_20261221_223017_236.jpg)

### R07 — Thirty captures in a row

**Status:** Partial · **Priority:** P1 · **Area:** Reliability · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:49 · **Who:** Auto · **Spec:** S15

**What it checks.** No memory or speed decay.

**Preconditions.** Daily.

**Steps.**

    1. Take 30 photos
    2. Watch memory and fps

**Expected.** Steady memory; steady viewfinder.

**What happened.**

> 30 spaced Daily Single shutter presses, 30 new JPEGs, same PID=True. PSS KiB at 0/5/10/15/20/25/30: 344498, 433922, 373672, 353337, 452881, 390854, 401640; preview buffers/s per interval: 30.01, 30.01, 30.01, counter reset (invalid interval), 24.01, 24.01.

**Remarks / gap.** 4.2 s between inputs plus ADB/sampling overhead. Preview counter reset between shots 15 and 20; excluded that interval. Later intervals measured 24 vs 30 buffers/s earlier. PSS is sampled, not peak memory.

**Evidence.** PC_20261221_194703_566.jpg through PC_20261221_194915_871.jpg; device preview counters and dumpsys meminfo

**Images.**

![PC_20261221_194703_566.jpg](evidence/PC_20261221_194703_566.jpg) ![PC_20261221_194915_871.jpg](evidence/PC_20261221_194915_871.jpg)

### S02 — Installed APK hash equals the extract

**Status:** Partial · **Priority:** P1 · **Area:** Setup · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 64fc83c · **Tested:** 2026-12-21 22:53 · **Who:** Auto · **Spec:** B-02

**What it checks.** Every extract names the exact build it came from.

**Preconditions.** S01 done.

**Steps.**

    1. Run Extract everything and read apkSha256
    2. adb shell sha256sum on the installed base.apk
    3. Compare

**Expected.** The two SHA-256 values are identical; buildCommit matches the pushed commit.

**What happened.**

> Installed APK sha256 a93f4008d742 equals the file the phone downloaded from the CI release.

**Remarks / gap.** Comparison with the apkSha256 inside an Extract file is still to do. [phone thermal status 0]

**Evidence.** adb sha256sum

### S03 — First launch and permissions

**Status:** Partial · **Priority:** P1 · **Area:** Setup · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 2db4fd9 · **Tested:** 2026-12-21 · **Who:** Both · **Spec:** S1

**What it checks.** The app asks for camera, microphone and location only when needed.

**Preconditions.** Fresh install or permissions revoked.

**Steps.**

    1. Launch
    2. Grant camera
    3. Start a video
    4. Turn on location tags

**Expected.** No crash; each permission is asked once and the feature works after granting.

**What happened.**

> App launched and the camera ran without a crash.

**Remarks / gap.** Permissions were already granted, so the first-run prompts were not exercised.

**Evidence.** UI dump

### S05 — Clean log and known lab flags

**Status:** Partial · **Priority:** P1 · **Area:** Setup · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:28 · **Who:** Auto · **Spec:** S5

**What it checks.** Each batch starts from a known state so errors can be attributed.

**Preconditions.** App installed.

**Steps.**

    1. Settings > Clear diagnostics log
    2. Set lab flags in shared_prefs/presetcam_lab.xml (force-stop first)
    3. Relaunch

**Expected.** errors.log is empty; the three lab switches show the intended state.

**What happened.**

> Read all three lab flags directly after the batch: super_resolution=false, keep_raw_bursts=false, own_raw_developer=false. Existing errors.log was 178136 bytes and retained.

**Remarks / gap.** Did not erase diagnostic history or assert a clean-log start. Batch attribution used device timestamps and individual media IDs.

**Evidence.** Read-only lab preferences and errors.log byte count, 22:24.

### ST01 — Setting: sharpening

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:27 · **Who:** Both · **Spec:** S5

**What it checks.** The sharpening setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Changed via UI, force-stopped and relaunched; fresh extract reports FULL. No controlled sharpness comparison.

**Remarks / gap.** Tested in a shared restart batch. Restored and checked original UI value.

**Evidence.** presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48

**Images.**

![PC_20261221_202648_150.jpg](evidence/PC_20261221_202648_150.jpg)

### ST02 — Setting: noiseReduction

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:27 · **Who:** Both · **Spec:** S5

**What it checks.** The noiseReduction setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Changed via UI, force-stopped and relaunched; fresh extract reports MINIMAL. No controlled noise/texture comparison.

**Remarks / gap.** Tested in a shared restart batch. Restored and checked original UI value.

**Evidence.** presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48

**Images.**

![PC_20261221_202648_150.jpg](evidence/PC_20261221_202648_150.jpg)

### ST03 — Setting: autoLensSwitching

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:27 · **Who:** Both · **Spec:** S5

**What it checks.** The autoLensSwitching setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Changed via UI, force-stopped and relaunched; fresh extract reports true. Camera rebound with lens=auto; no lighting or distance change to trigger actual physical switching.

**Remarks / gap.** Tested in a shared restart batch. Restored and checked original UI value.

**Evidence.** presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48

**Images.**

![PC_20261221_202648_150.jpg](evidence/PC_20261221_202648_150.jpg)

### ST04 — Setting: capturePriority

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:27 · **Who:** Both · **Spec:** S5

**What it checks.** The capturePriority setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Changed via UI, force-stopped and relaunched; fresh extract reports SPEED. No matched quality/speed exposure pair.

**Remarks / gap.** Tested in a shared restart batch. Restored and checked original UI value.

**Evidence.** presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48

**Images.**

![PC_20261221_202648_150.jpg](evidence/PC_20261221_202648_150.jpg)

### ST06 — Setting: ultraHdrPriority

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** R7 — Ultra HDR and lens fallback · **Build:** 939ae2f · **Tested:** 2026-12-21 20:27 · **Who:** Both · **Spec:** S5

**What it checks.** The ultraHdrPriority setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Changed via UI, force-stopped and relaunched; fresh extract reports ULTRA_HDR. Tested at 1x; no lens-priority conflict induced.

**Remarks / gap.** Tested in a shared restart batch. Restored and checked original UI value.

**Evidence.** presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48

**Images.**

![PC_20261221_202648_150.jpg](evidence/PC_20261221_202648_150.jpg)

### ST07 — Setting: gradeVendorPhotos

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:27 · **Who:** Both · **Spec:** S5

**What it checks.** The gradeVendorPhotos setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Changed via UI, force-stopped and relaunched; fresh extract reports true. No vendor Night or Portrait comparison in this batch.

**Remarks / gap.** Tested in a shared restart batch. Restored and checked original UI value.

**Evidence.** presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48

**Images.**

![PC_20261221_202648_150.jpg](evidence/PC_20261221_202648_150.jpg)

### ST08 — Setting: looksKeepUltraHdr

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** R7 — Ultra HDR and lens fallback · **Build:** 939ae2f · **Tested:** 2026-12-21 20:27 · **Who:** Both · **Spec:** S5

**What it checks.** The looksKeepUltraHdr setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Changed via UI, force-stopped and relaunched; fresh extract reports false. No active-look HDR comparison in this batch.

**Remarks / gap.** Tested in a shared restart batch. Restored and checked original UI value.

**Evidence.** presetcam-extract-20261221-2026.json; PC_20261221_202648_150.jpg; events.log 20:26:45-48

**Images.**

![PC_20261221_202648_150.jpg](evidence/PC_20261221_202648_150.jpg)

### ST09 — Setting: videoStabilization

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:18 · **Who:** Both · **Spec:** S5

**What it checks.** The videoStabilization setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Super steady persisted in the settings extract and bound as stab=SUPER_STEADY on the rear UHD recording. Restored Standard.

**Remarks / gap.** Walking footage or a repeatable motion rig is needed to verify stabilization strength and crop.

**Evidence.** PC_20261221_211724_925.mp4; presetcam-extract-20261221-2117.json; events.log 21:17:19

**Other files (full size on the PC, not shown):** PC_20261221_211724_925.mp4

### ST11 — Setting: grid

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:42 · **Who:** Both · **Spec:** S5

**What it checks.** The grid setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Grid changed from 3x3 to Square. Restarted app and verified grid=SQUARE in fresh extract, then restored 3x3.

**Remarks / gap.** Square line positions were not visually measured.

**Evidence.** presetcam-config-20261221-1939.json; presetcam-extract-20261221-1941.json; camera UI before/after restart

### ST12 — Setting: flash

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:28 · **Who:** Both · **Spec:** S5

**What it checks.** The flash setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Preset flash changed Off to Auto and camera showed Auto after restart. Global flash entry in Extract remained OFF. Auto, on and off captures recorded separately in C10.

**Remarks / gap.** Tested preset override, not a verified change to global flash; restored flash off.

**Evidence.** presetcam-extract-20261221-2127.json; C10

### ST13 — Setting: protectSkinTones

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** R13 — skin under looks · **Build:** 939ae2f · **Tested:** 2026-12-21 20:32 · **Who:** Both · **Spec:** S5

**What it checks.** The protectSkinTones setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> protectSkinTones=false persisted. No lit face or controlled hue comparison.

**Remarks / gap.** Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter.

**Evidence.** presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_203130_147.jpg; events.log 20:31:30-33

**Images.**

![PC_20261221_203113_340.jpg](evidence/PC_20261221_203113_340.jpg) ![PC_20261221_203130_147.jpg](evidence/PC_20261221_203130_147.jpg)

### ST14 — Setting: antiBanding

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:32 · **Who:** Both · **Spec:** S5

**What it checks.** The antiBanding setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> antiBanding=HZ_50 persisted. No controlled flickering light for a banding comparison.

**Remarks / gap.** Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter.

**Evidence.** presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_203130_147.jpg; events.log 20:31:30-33

**Images.**

![PC_20261221_203113_340.jpg](evidence/PC_20261221_203113_340.jpg) ![PC_20261221_203130_147.jpg](evidence/PC_20261221_203130_147.jpg)

### ST15 — Setting: haptics

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:13 · **Who:** Both · **Spec:** S5

**What it checks.** The haptics setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Disabled haptic feedback; fresh extract after restart showed haptics=false. Restored switch on.

**Remarks / gap.** Tactile feedback cannot be felt over ADB.

**Evidence.** presetcam-extract-20261221-2113.json

### ST19 — Setting: burstOnHold

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** R11 — hold-for-burst stops at 0 photos · **Build:** 939ae2f · **Tested:** 2026-12-21 20:32 · **Who:** Both · **Spec:** S5

**What it checks.** The burstOnHold setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Selected Burst photos instead of Record a video; after restart shutter read Hold for burst. A 1.8 s hold saved one JPEG; log said Burst ended after 0 photos before save. Extract burstOnHold=true in both baseline and burst modes; does not distinguish them.

**Remarks / gap.** Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter.

**Evidence.** presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_203130_147.jpg; events.log 20:31:30-33

**Images.**

![PC_20261221_203113_340.jpg](evidence/PC_20261221_203113_340.jpg) ![PC_20261221_203130_147.jpg](evidence/PC_20261221_203130_147.jpg)

### ST20 — Setting: quickShutter

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:32 · **Who:** Both · **Spec:** S5

**What it checks.** The quickShutter setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> quickShutter=false persisted. Press-versus-release capture timing not independently measured.

**Remarks / gap.** Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter.

**Evidence.** presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_203130_147.jpg; events.log 20:31:30-33

**Images.**

![PC_20261221_203113_340.jpg](evidence/PC_20261221_203113_340.jpg) ![PC_20261221_203130_147.jpg](evidence/PC_20261221_203130_147.jpg)

### ST24 — Setting: shutterSound

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:28 · **Who:** Both · **Spec:** S5

**What it checks.** The shutterSound setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Shutter sound changed from off to on, survived restart and extracted as true. Rear captures completed. Restored off.

**Remarks / gap.** No independent microphone or listener confirmed sound.

**Evidence.** presetcam-extract-20261221-2127.json; C10

### ST26 — Setting: keepRetouchOriginal

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:28 · **Who:** Both · **Spec:** S5

**What it checks.** The keepRetouchOriginal setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Keep original of retouched photos changed from on to off, survived restart and extracted as false. Restored on.

**Remarks / gap.** No face retouch was performed while original retention was disabled.

**Evidence.** presetcam-extract-20261221-2127.json

### ST27 — Setting: locationTags

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:22 · **Who:** Both · **Spec:** S5

**What it checks.** The locationTags setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Fresh extract reports locationTags=false with coarse and fine permissions not granted. No EXIF GPS IFD pointer in any of four rear JPEGs from Photo, Beauty, Pro and Auto (13 IFD0 entries each).

**Remarks / gap.** Off path only. Did not enable location permissions or collect coordinates.

**Evidence.** presetcam-extract-20261221-2221.json; C01 four decoded JPEGs 22:12-22:13

### ST28 — Setting: focusEnhancer

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:32 · **Who:** Both · **Spec:** S5

**What it checks.** The focusEnhancer setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> focusEnhancer=false persisted; camera showed Focus enhancer: Off. A near-to-far physical test was not performed.

**Remarks / gap.** Changed via Settings, restarted app, checked Extract and restored original choice. Shared batch also enabled ISO cap and minimum shutter.

**Evidence.** presetcam-extract-20261221-2030.json; rear Daily Single PC_20261221_203113_340.jpg; events.log 20:31:13-16; PC_20261221_203130_147.jpg; events.log 20:31:30-33

**Images.**

![PC_20261221_203113_340.jpg](evidence/PC_20261221_203113_340.jpg) ![PC_20261221_203130_147.jpg](evidence/PC_20261221_203130_147.jpg)

### ST33 — Setting: palmShutter

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 21:13 · **Who:** Both · **Spec:** S5

**What it checks.** The palmShutter setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Enabled Palm shutter; after process restart camera reported Palm shutter on and extract palmShutter=true. Restored original off state.

**Remarks / gap.** No person presented an open palm beside their head; timer trigger not verified.

**Evidence.** presetcam-extract-20261221-2113.json

### ST34 — Setting: voiceShutter

**Status:** Partial · **Priority:** P2 · **Area:** Setting · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 22:22 · **Who:** Both · **Spec:** S5

**What it checks.** The voiceShutter setting changes behaviour as its description says.

**Preconditions.** Settings open.

**Steps.**

    1. Read the description
    2. Change the value
    3. Use the camera to see the effect
    4. Restart the app
    5. Read the value in Extract

**Expected.** The effect matches the description; the value survives a restart and appears in Extract.

**What happened.**

> Enabled Voice shutter from off. After force-stop and restart, UI said Voice shutter listening; diagnostic explicitly reported on-device recogniser. Fresh Extract had voiceShutter=true, defaultValue=false. Restored switch off and verified unchecked.

**Remarks / gap.** No spoken command provided; did not establish that speech fired a shutter.

**Evidence.** presetcam-extract-20261221-2221.json; Gestures 22:21:04 and 22:21:07

### V02 — HLG 10-bit

**Status:** Partial · **Priority:** P1 · **Area:** Video · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** Both · **Spec:** S12

**What it checks.** HLG records and plays.

**Preconditions.** HDR video on.

**Steps.**

    1. Record with and without stabilisation
    2. Play on the phone

**Expected.** Plays; HDR look on an HDR screen.

**What happened.**

> Two real HEVC clips carry 10-bit HEVC, BT.2020 primaries and HLG transfer. One was Standard and one Super steady.

**Remarks / gap.** Stabilization off and visual HDR playback not yet verified.

**Evidence.** MP4 sample entries; media IDs 29564 and 29566

### V03 — Stabilisation

**Status:** Partial · **Priority:** P1 · **Area:** Video · **Root cause:** R19 — works, core claim unproven · **Build:** 939ae2f · **Tested:** 2026-12-21 19:28 · **Who:** You · **Spec:** S12

**What it checks.** Standard and Super steady while walking.

**Preconditions.** Video mode.

**Steps.**

    1. Walk while recording in each mode

**Expected.** Steady footage; front-camera notice shown.

**What happened.**

> Standard and Super steady both finalized playable-format tracks: 278 frames/9.264 s and 281/9.367 s respectively.

**Remarks / gap.** Actual walking steadiness and front-camera warning not verified.

**Evidence.** Finalized MP4s, IDs 29569 and 29571

### V05 — Pro video overlays

**Status:** Partial · **Priority:** P2 · **Area:** Video · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 20:54 · **Who:** Both · **Spec:** S12

**What it checks.** Shutter angle, zebras, false colour, scopes, frame lines.

**Preconditions.** Pro video.

**Steps.**

    1. Turn each on

**Expected.** Each overlay correct.

**What happened.**

> Exercised Zebra 95, false colour, waveform/RGB parade, and frame lines on rear Pro video. UI changed to Parade and 2.39:1 frame lines.

**Remarks / gap.** No calibrated highlight target or external scope comparison; control response does not establish overlay accuracy.

**Evidence.** Rear Pro video UI 20:52-20:53

### V06 — Audio

**Status:** Partial · **Priority:** P1 · **Area:** Video · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:20 · **Who:** Both · **Spec:** S12

**What it checks.** Levels, wind filter, voice isolation, external mic.

**Preconditions.** Microphone permission.

**Steps.**

    1. Record speech
    2. Toggle the filters
    3. Plug in a mic

**Expected.** Audio recorded without clipping.

**What happened.**

> Locally decoded the normal rear video audio to 48 kHz stereo PCM: 220160 frames per channel, peak magnitude 0.134, RMS 0.0120, zero samples at or above full scale.

**Remarks / gap.** Short ambient clip. Digital peak check does not exclude upstream clipping. No controlled speech, wind, voice-isolation A/B or external microphone tested.

**Evidence.** PC_20261221_221245_775.mp4; local OfflineAudioContext decode, no playback or upload.

**Other files (full size on the PC, not shown):** PC_20261221_221245_775.mp4

### V07 — Dual, snapshots, time-lapse

**Status:** Partial · **Priority:** P2 · **Area:** Video · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 21:30 · **Who:** Both · **Spec:** S12

**What it checks.** Special video modes save and play.

**Preconditions.** Video mode.

**Steps.**

    1. Record each

**Expected.** Each saves and plays.

**What happened.**

> Rear snapshot during a 9.464 s 4K recording published a separate 3840x2160 JPEG. Rear time-lapse recorded for ~15.9 s and finalized with 116 frames in 3.867 s, 30 fps, audio=False.

**Remarks / gap.** Dual camera excluded to honor no front camera. Playback not visually judged.

**Evidence.** PC_20261221_212905_143_still.jpg; PC_20261221_212902_529.mp4; PC_20261221_212920_554.mp4; MediaStore and MP4 track tables

**Other files (full size on the PC, not shown):** PC_20261221_212902_529.mp4, PC_20261221_212920_554.mp4

### V08 — Codec, transfer, bitrate

**Status:** Partial · **Priority:** P1 · **Area:** Video · **Root cause:** none — the feature worked; only the gap below is open · **Build:** 939ae2f · **Tested:** 2026-12-21 22:08 · **Who:** You · **Spec:** S12.2

**What it checks.** The file says what the label says.

**Preconditions.** FFmpeg saved from the browser.

**Steps.**

    1. ffprobe the file

**Expected.** Codec, profile, transfer (HLG = arib-std-b67) and bitrate as labelled.

**What happened.**

> 4K HLG UI clip: hvc1, HEVC Main 10 (profile 2, 10-bit), BT.2020 primaries 9, HLG transfer 18. 228 video samples, 56572572 video-only bytes over 7.597466666666667 s; average 59.57 Mbps.

**Remarks / gap.** Read MP4 configuration, sample sizes and timing directly. HLG label matches transfer; no numeric bitrate target was displayed for comparison. Not an ffprobe or playback test.

**Evidence.** PC_20261221_211724_925.mp4; verified rear 4K/HLG UI and binding (ST10); hvcC/colr/stsz/stts

**Other files (full size on the PC, not shown):** PC_20261221_211724_925.mp4


