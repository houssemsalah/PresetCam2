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

## 1. Summary: 14 root causes behind the 38 failures

| # | Root cause | Tests it explains | Severity | Confidence | Fix state |
|---|---|---|---|---|---|
| R1 | Multi-frame finishing runs out of the 512 MB heap | F04 F05 F09 M02 M06 C01 P49 P50 N02 N13 M08 | P0 | Confirmed | written (9f1c406), not installed |
| R2 | Editor hides the tab tools behind the develop sliders | N16 N17 N18 N19 (E06 remark) | P0 | Confirmed | written (59c4825), not installed |
| R3 | Locked 3x lens refused for RAW: asked a size it does not stream | C03 N27 | P0 | Strong | partly written (939ae2f, cd6c89f logs the size) |
| R4 | Manual ISO / shutter / slowest-shutter lost before the still | C07 ST23 | P1 | Strong | not written |
| R5 | Video label and saved file disagree; no fallback warning | V01 V10 N11 P08 | P0 | Open | not written |
| R6 | Slow motion encodes too few frames | V04 | P1 | Open | not written |
| R7 | Refused bind drops the lens lock before Ultra HDR; Ultra HDR promise wrong | C04 | P1 | Confirmed | not written |
| R8 | Megapixel choice falls back to 1920x1440 | C06 ST17 | P2 | Strong | not written |
| R9 | Capture sent while the camera is still reopening | P05 (earlier run) | P1 | Confirmed | written, **uncommitted** |
| R10 | Front camera exposes no accessibility tree | C14 (and blocked automation) | P1 | Open | not written |
| R11 | Hold-for-burst ends after 0 photos | ST19 | P2 | Strong | not written |
| R12 | Read-back missing on some capture paths | P05 P22 | P2 | Strong | not written |
| R13 | Looks move skin hue/chroma beyond the clamp | L21 (L22) | P1 | Open (measurement vs real output) | not written |
| R14 | Smaller defects: one-file re-merge silent, focus enhancer never lights, motion photo has no pre-roll, error-log noise | N15 C18 ST32 N26 | P2 | mixed | not written |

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

**Still to do.**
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

**Cause (strong).** Manual values go in with `setCaptureRequestOptions` (replace-all) in the session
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

### R12 — Read-back missing (P2)

**Evidence.** No read-back line for Selfie beauty (front, extension) and one Tripod night RAW shot.

**Fix.** Record read-back on every path that saves (extension captures, RAW bursts, fallbacks), with
"source: extension" when sensor values are not available. Unit test that every `CaptureOutcome.Saved`
path calls it.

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

---

## 3. Order of work

One build, one phone round (batch testing, as agreed).

1. **Stability first:** R1 (finish budget + strips everywhere), R9, R3 instrumentation already in.
2. **Correctness of what the user asked for:** R4, R5, R7, R8, R3 real fix (after reading its log).
3. **Reachability:** R2 polish + UI test, R10, R11, R12.
4. **Quality:** R6, R13, R14.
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
