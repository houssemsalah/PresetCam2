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

### Second look (22 Dec): every saved file opened, EXIF read, every Pass re-read

| # | Finding | Evidence | Effect |
|---|---|---|---|
| D14 | **Photos with a colour look save the LUT atlas instead of the picture.** 24 files are horizontal colour-gradient stripes: P09 P13 P17 P19 P20 P22 P32–P39 and looks L03–L05, L07–L20. Only Original, Natural and Cool (no LUT) and the no-look presets saved real photos. Every one of these had been recorded as "saved, 0 errors". | Contact sheets of all 434 files; every affected shot logged `gpu=true` | New **R23**, P0 and first to fix; 24 tests moved to Fail |
| D15 | Cause in code: `FilterProgram.draw` binds the photo to unit 0, then `lutTexture()` creates the LUT texture with `glBindTexture(GL_TEXTURE_2D)` while unit 0 is active, on its first use in the GL context. The photo path's input is also `GL_TEXTURE_2D`, so the LUT replaces the photo. The viewfinder uses an external OES texture, so it never shows the fault; a second photo with the same look would be correct (LUT cached), which is why P46 after P38 was fine. | `FilterProgram.kt` lines 85–126 | R23 fix is a few lines; add a GPU instrumented test that renders a known image through every look |
| D16 | **R16 (looks clip) was measured on the atlases**, not on photos, so its numbers are invalid. | L03–L20 files are atlases | R16 withdrawn except the Q18 5x colour note (that shot had no look) |
| D17 | **Portrait 3x saves a 1x photo**: EXIF 6.3 mm, 23 mm equivalent, no digital zoom; the bind was `ext=BOKEH zoom=2.74`. The read-back said "as planned" because it never compares zoom. Backlit portrait (no extension) correctly used the 3x lens (7.9 mm). | P03 EXIF, events 23:14:13 | New **R24** |
| D18 | Every other preset used the intended lens or crop: Food and Concert 2x crop (46 mm / visible crop), Zoom 5x and Sport 5x 18.6 mm, Moon 10x 230 mm, Architecture 0.6x 2.2 mm, selfies 3.3 mm. P12 actually shot Architecture 0.6x (test picked the wrong preset). | EXIF of all preset photos | P12 → Blocked (rerun) |
| D19 | Own RAW developer is about **0.55 EV darker** than the camera JPEG of the same DNG (mean 82 vs 120; platform decoder 141). The green cast seen in N05 is also in the camera JPEG (Daylight white balance under indoor light), so it is not a decoder fault. | Mean RGB of the three outputs | R15 widened; N05 → Fail |
| D20 | All 29 Passes re-read: they hold. N09's latest automated record did not exercise Ultra HDR, but the manual run on 939ae2f did. | test-cases.csv | No change |

Register after the second look: 29 Pass, 144 Partial, 71 Fail, 7 Blocked, 3 Skipped.

---

## 1. Summary: root causes behind the failures and the defects found inside Partials

| # | Root cause | Tests it explains | Severity | Confidence | Fix state |
|---|---|---|---|---|---|
| **R23** | **Photos with a colour look save the LUT atlas, not the picture** | P09 P13 P17 P19 P20 P22 P32–P39, L03–L05, L07–L20 | **P0** | Confirmed (D14, D15) | not written |
| R24 | Portrait 3x (Bokeh extension) saves a 1x photo; read-back ignores zoom | P03 | P1 | Confirmed (D17) | not written |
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
| R15 | RAW developer: platform path sideways; own developer 0.55 EV darker than the camera JPEG | N05 | P1 | Confirmed (D19) | not written |
| R16 | ~~Looks clip~~ withdrawn (measured on LUT atlases, D16); 5x darker/more saturated note stays | Q18 | P2 | — | re-measure after R23 |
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

### R23 — Photos with a colour look save the LUT atlas (P0, first to fix)

**Evidence (D14, D15).** 24 saved JPEGs are the 33×33×33 LUT atlas (stripes), not the photo. Every one was
shot with `gpu=true` and a LUT look; looks without a LUT were fine.

**Cause (confirmed in code).** `FilterProgram.draw()` activates unit 0 and binds the photo texture
(`GL_TEXTURE_2D` on the photo path), then calls `lutTexture(look)`, which on the first use of that look in
the GL context generates and binds the LUT with `glBindTexture(GL_TEXTURE_2D, id)` — still on unit 0 —
replacing the photo. It then binds the LUT to unit 1 correctly, so both samplers read the LUT.

**Fix.**
1. Resolve `lutTexture(look)` **before** binding the input (or activate unit 1 before creating it), and
   re-bind the input to unit 0 immediately before the draw.
2. `lutTexture()` must leave the binding state as it found it (save/restore `GL_TEXTURE_BINDING_2D`).
3. Safety net in `PhotoFilter`: after the GPU render, compare a 16×16 thumbnail of the output with the
   input (correlation of luminance); if it does not resemble the input, log an error and use the CPU path.
4. Instrumented test on the device and a unit test on the CPU reference: render a known photo through
   every look at 0/100/150 % and check the result correlates with the input (> 0.8) and is not the atlas.

**Device tests.** Every look L01–L20, every look-based preset (P09 P13 P17 P19 P20 P22 P32–P39), first
shot after app start and second shot (cached LUT); E08 preview equals export.

### R24 — Portrait 3x saves a 1x photo (P1)

**Evidence (D17).** P03: bind `ext=BOKEH zoom=2.74`; saved EXIF 6.3 mm, 23 mm-equivalent, digital zoom 1.0.

**Fix.** Vendor extensions ignore the zoom ratio on this phone: for a zoomed portrait preset, either use
the in-app portrait path (depth/segmentation blur, B-49) on the locked 3x lens, or apply the zoom as a
centre crop of the extension output and say so. Add `zoom` (EXIF FocalLengthIn35mmFilm vs planned) to the
read-back so any future mismatch is reported.

### R16 — Several looks clip highlights or crush shadows (withdrawn, see D16)

The numbers below were measured on the LUT atlas images of R23, not on photos. Re-measure after R23 is
fixed; only the Q18 note (5x darker and more saturated, no look involved) still stands.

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

0. **Broken output first:** R23 (look photos are the LUT atlas), with its safety net and test.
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