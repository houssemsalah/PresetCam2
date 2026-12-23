# PresetCam deep review ledger

Branch `claude/presetcam-deep-review`, started 2026-12-23 from `claude/presetcam-1.20-full-test` at a1a227c (1.20.1, code 29).
Re-read this file at the start of every cycle. Evidence labels: **verified** (I ran it), **measured** (a number from a run or log),
**inferred** (read from code or a source, not run), **untested**.

## Resume here

- State: cycle 2 in progress. Fixed in cycle 2: R-020, R-021, R-051, R-044, R-047, R-035, R-036, R-013, R-009, R-012, R-053, R-054, R-038, R-056, R-030, R-032, R-024. Emulator run 51320857503 (c1421ef): ViewfinderRtlTest, TouchTargetTest, UserStylesPanelTest, DevelopGpuCheckTest pass; LargeTextCameraTest fails (R-046 open).
- Next action: push, then dispatch ui-tests only="LargeTextCameraTest:600 DevelopGpuCheckTest:600" and read the printed sizes to find why "3.2x" overflows. Then R-041 touch targets, R-011/R-052 P3, R-010 gain maps, R-049; then a fresh 10-area pass and the cycle 2 report.
- Merge new commits from `claude/presetcam-1.20-full-test` (never push there). Push at most once per finished CI run.
- Local checks: `/home/claude/harness` (JVM build of domain + pure data codecs): `cd /home/claude/harness && timeout 2400 gradle --no-daemon -q --max-workers=2 test`. Android code is checked only by CI.
- No physical phone here. Device tests = CI emulator. Phone-only checks are in `docs/NEEDS_HOUSSEM.md` and stay **unverified**.

## Baseline (Step 0)

| Check | Result | Evidence |
|---|---|---|
| Build, unit tests, lint, release APK on 1.20.1 | pass | CI run 51288152199 (2026-12-23 08:35Z), recorded, not rerun by me |
| Emulator UI suite on 1.20.1 | in progress (owned by the full-test task) | run 51289340998; previous full run 51276661860 passed |
| Domain unit tests in local JVM harness | 1,277 pass, 0 fail | **verified** on c78b3b4 |
| Device capabilities | from Galaxy S25 Ultra probe `probe-SM-S938B-20261218.json` and `device-profiles/SM-S938B_android17.json` | max video UHD 30 fps in probe; tele RAW 4000x3000 only on physical camera 6 |

### Competitor reference (cited, current as of 2026-12-23)

| Item | Fact | Source |
|---|---|---|
| Galaxy S26 Ultra | 200 MP main f/1.4, 50 MP 5x tele f/2.9; APV up to 8K30; 360-degree horizontal lock; video to external storage | [GSMArena hands-on](https://www.gsmarena.com/samsung_galaxy_s26_ultra_s26_plus_s26_handson-review-2935p5.php) |
| One UI 9.5 camera (beta, Nov 2026) | quick-control grid, floating setting panels, custom Pro buttons, focal-length labels (23mm/115mm), Pro presets built in | [SamMobile, 2026-11-18](https://www.sammobile.com/news/one-ui-9-5-samsung-camera-app-easier-to-use-customize/) |
| One UI 9 on S25 | horizon lock arrives on S25 | [SamMobile](https://sammobile.com/news/galaxy-s25-camera-horizon-lock-one-ui-9-update) |
| iPhone 17 Pro | three 48 MP cameras; 4x and 8x optical-quality tele; 40x digital; 4K120 Dolby Vision; ProRes RAW, Apple Log 2, genlock; vapour chamber, up to 40% better sustained performance | [Apple Newsroom, Sept 2025](https://www.apple.com/uk/newsroom/2025/09/apple-unveils-iphone-17-pro-and-iphone-17-pro-max-the-most-powerful-and-advanced-pro-models-ever/) |
| iPhone 18 Pro | 48 MP main with variable aperture (about 50% more light wide open), six-blade iris; Cinematic effects after capture | [MacRumors, 2026-09-09](https://www.macrumors.com/2026/09/09/both-iphone-18-pro-models-variable-aperture-camera/) |

## 10/10 targets (written before cycle 1; never lowered)

| # | Area | 10/10 means (all must hold) |
|---|---|---|
| 1 | Image processing | Merge peak heap ≤ 60% of maxMemory and 0 OOM/crash in 50 Night merges; merged and single photos ΔE2000 mean ≤ 3 vs reference chart; banding ≤ 1.5x an ideal 8-bit ramp; ghosting < 0.1% of pixels on a moving-subject bracket; every saved JPEG has exactly one XMP packet with PresetCam fields (100%); gain map present on 100% of Ultra HDR saves incl. after edits; 0 truncated files after 30 kills mid-save |
| 2 | Capture | Shutter lag median ≤ 100 ms, p95 ≤ 150 ms; shot-to-shot ≤ 300 ms with 0 of 10 rapid taps dropped; 0 rebinds while pinching 1x-10x; RAW framing equals the JPEG framing at every zoom or the app says it doesn't; 0 lost photos on Back or process kill |
| 3 | Video | Delivered fps within ±0.5% of chosen; dropped frames ≤ 0.1% in 10 min 4K30; chosen resolution delivered or a stated reason; slow-motion fps as labelled; recording stops cleanly with a saved file at critical heat; low storage shown in video |
| 4 | Presets and editor | All 51 presets render as specified (PRESETS.md) on CPU and GPU paths (ΔE ≤ 2 between paths); edits survive reopen 100%; Lightroom import matches reference renders ΔE ≤ 4; every slider live during drag; compare instant (≤ 1 frame) |
| 5 | UI and styling | Every text and icon meets WCAG contrast (4.5:1 text, 3:1 icons) on light and dark scenes; touch targets ≥ 48 dp; matches One UI 9 layout rules (no clutter, zoom row visible on launch) |
| 6 | Motion and feel | All animations use the shared motion tokens; 0 jank frames > 32 ms on camera open, mode switch, editor open (macrobenchmark); haptics on shutter, zoom snap, mode change |
| 7 | Performance | Cold start to live viewfinder ≤ 700 ms (S25 Ultra); PSS ≤ 600 MB during merge; no main-thread work > 16 ms in camera screen (StrictMode clean) |
| 8 | Reliability | 0 crashes/ANRs in the full emulator suite and 30-min monkey run; every failure path ends in a saved file or a plain message; no data loss on Back, kill, low storage |
| 9 | Accessibility, localisation, privacy | Full English strings (French and Arabic dropped at Houssem's request, Dec 23); RTL layout correct on every screen; TalkBack labels on 100% of controls; font scale 200% without clipping; camera and mic permissions asked separately, rechecked on resume |
| 10 | Code quality | 0 lint errors/warnings regressions; unit tests on every critical path (20 named paths, currently about 9); no TODO/stub; no dead settings |

## Scores

| Area | Step 0 | After cycle 1 | Evidence for the score |
|---|---|---|---|
| 1 Image processing | 4 | 5 | measured on emulator: P3 colours kept, gain map stays in place after a flip (EditorQualityTest, run 51303473522); one XMP packet (JVM test). Merge heap on phone, ΔE, banding, ghosting unmeasured |
| 2 Capture | 4 | 4 | queue and pinch fixes JVM-tested only; shutter lag not measured (NEEDS_HOUSSEM #1, #13) |
| 3 Video | 4 | 4 | low storage in video (JVM test); fps, drops, heat stop unmeasured |
| 4 Presets and editor | 5 | 6 | emulator EditorQualityTest pass; Lightroom WB curve and look strength JVM tests; unreadable edits kept (DamagedFilesTest). Undo of looks (R-031) open |
| 5 UI and styling | 5 | 5 | one touch-target fix; zoom row on launch (R-039) and contrast (R-040) open; screenshots pending |
| 6 Motion and feel | 5 | 5 | nothing measured |
| 7 Performance | 3 | 3 | cold start and frame times unmeasured (NEEDS_HOUSSEM #17) |
| 8 Reliability | 5 | 6 | rewrite journal recovers a cut-short save (RewriteJournalTest); queue survives screen exit (JVM); emulator suite and monkey run not yet on this branch |
| 9 Access., l10n, privacy | 3 | 3 | RTL fix waiting for its emulator test; no French or Arabic strings yet (R-037) |
| 10 Code quality | 6 | 7 | lint clean on CI for 6c9d297; 8 new unit test classes on critical paths (about 15 of 20 named paths) |

Scores rise only when a measurement improves; a fix without a measurement keeps the area **unverified**.

## Findings

Severity: P0 crash or data loss for many users; P1 wrong result or broken feature users will hit; P2 noticeable gap vs Samsung/iPhone; P3 polish.
Status: open, fixed (commit, test), blocked (proof), verified (device or emulator proof).

| ID | Area | Sev | Finding | Evidence | Status | Commit | Test proof |
|---|---|---|---|---|---|---|---|
| R-001 | 1 | P1 | Ultra HDR and motion photos got no PresetCam capture record (read-back skipped any JPEG with XMP), and editor saves added a second XMP segment that first-packet readers ignore | CameraEngine.kt:2623 `if (JpegXmp.hasXmp) return`; PhotoEditor.kt:743 `append`; autoHdr default true, so most photos | fixed, CI pending | c78b3b4 | JpegXmpMergeTest (6 tests: one packet, gain map dir kept, MPF before XMP re-pointed, no duplicate fields, edit + capture coexist, fallback) **verified** locally |
| R-002 | 1, 8 | P0 | Night/Smart bursts held every frame JPEG in heap (up to 3 queued bursts), no OOM catch on the burst thread: a failed allocation crashes the app | CameraEngine.kt:2934 `spillDir = null`, :3393 `ByteArray(buffer.remaining())`, CaptureQueue MAX_PENDING 3 | fixed, CI pending; device memory unverified | fe64cab | StackShotTest (frame file read back, folder removed with last frame); heap numbers need NEEDS_HOUSSEM #4 |
| R-003 | 1, 3 | P1 | Heat note shown at Android "moderate" (ordinary use) naming 8K, though PowerPolicy means to stay quiet there and the S25 Ultra probe offers no 8K; settings status used old 0.70/0.85 thresholds | DeviceStatus.kt:17, CameraScreen.kt:699 fallback, BackupScreen.kt:427 | fixed, CI pending | 22f1c81 | PowerPolicyTest `a warm phone shows no viewfinder note, a hot one does` |
| R-004 | 1, 8 | P1 | A second time stack wiped the cache folder of an earlier time stack still waiting to merge (frames lost) | CameraEngine.kt timeStackDir deleted all siblings | fixed with R-002 | fe64cab | covered by code review; emulator time-stack run pending |
| R-005 | 1 | P1 | 50/200 MP merges silently come out at 1/4-1/16 size; no high-res guard or note | StackProcessor budget plan, no PlanWarning | fixed | 5eac9b6 | MergeSizeWarningTest (4) passes locally: 12 MP no warning, 50 and 200 MP warn "merges at about 12 MP" before the shot. The after-shot note already existed (StackProcessor Budgeted.note). Samsung and iPhone also shoot Night at 12 MP (inferred, not measured) |
| R-006 | 1 | P1 | superResolve has no memory budget, full-size luma | StackProcessor.kt:272-300 | fixed | 78d7497 | SuperResolution.framesThatFit/nearest keep the frames nearest the reference that fit; SuperResolutionBudgetTest. Lab-only path (flag off by default) |
| R-007 | 1, 8 | P1 | In-place "wt" rewrites of saved photos (look, Ultra HDR, read-back) can truncate a photo if killed mid-write; merges published without IS_PENDING | PhotoFilter.kt:196, UltraHdr.kt:72, CameraEngine.kt:2626, StackProcessor.kt:430-436 | fixed | b14f778 | RewriteJournalTest (4) passes locally: a write cut short is restored on the next start, once. All five photo rewrites (look, Ultra HDR, read-back, motion photo, RAW merge) go through SafeRewrite; merges saved IS_PENDING until EXIF is in. Kill-mid-write on a device: untested |
| R-008 | 1 | P2 | HDR bracket frames don't lock AWB | setExposure :3157 | fixed, device check pending | e18921b | setExposure now holds AWB (CONTROL_AWB_LOCK) with AE off, for HDR, AEB, stacks and the auto-ISO shot; restored with the session options afterwards. No JVM test possible (Camera2 request); phone check NEEDS_HOUSSEM #16 |
| R-009 | 1 | P2 | ExposureFusion single-scale: halos; clamp repeats edges; ghost check skipped in clipped areas | ExposureFusion.kt:85-86, :120-126; Aligner.kt alignExposures, globalOffset | fixed | 946bd77, 6eedc12, fa0041c | Root cause was two parts: MTB alignment drifted to (-8,-8) on frames with nothing to match (unnormalised counts, first offset won ties), and blurred weights spilled the window's weight onto the wall. Now: normalised cost + smaller-step tie rule (shared with Night/Smart globalOffset, which moved a flat frame 16 px), joint guided filter on weights, out-of-frame samples left out, ghost check covers clipped reference. **Measured** (JVM, ExposureFusionHaloTest 5/5): wall beside window 22 levels darker-or-brighter than far wall before (123 vs 101), 2 after (98.7 vs 101.1). Real scene **unverified**: NEEDS_HOUSSEM #22 |
| R-010 | 1 | P2 | Synthetic gain maps for merges | | open | | |
| R-011 | 1 | P2 | Display P3 colours clipped in look output | | open | | |
| R-012 | 1 | P3 | Stale EXIF IFD1 thumbnail after look/edit | JpegExif.insert copied the camera's EXIF with IFD1, so Gallery and file managers showed the unedited thumbnail | fixed | 8908175 | IFD0's link to IFD1 zeroed in place (II and MM), no bytes moved; JpegExifThumbnailTest 2/2 (JVM) |
| R-013 | 1 | P3 | No dither in 8-bit look output (banding on skies) | FilterShaders BODY, GradeCpu.apply | fixed | 41c70ad | ±0.4/255 hash dither in GPU and CPU twin. GradeCpuTest dither test (a smooth area between two levels keeps its average). Sky banding on phone **unverified** |
| R-014 | 2 | P1 | Rapid shutter taps dropped (busy gate until save): 10 taps gave 4 files | CameraViewModel.kt:1005 | fixed | c40ac2b | PendingPressesTest (2) pass locally; tap run on phone in NEEDS_HOUSSEM #1 |
| R-015 | 2, 7 | P1 | Shutter lag 255-454 ms (capture priority QUALITY by default) | AssistantSettings.kt:33; TEST_RESULTS F02 (Daily, QUALITY) | open, needs phone | | S25 Ultra lists PRIVATE_REPROCESSING, so ZSL can run there (Speed priority already asks for it on plain JPEG). Default left at Quality: changing it changes every photo, and Speed was never timed or compared for detail. iPhone defaults to Prioritize Faster Shooting, which lowers quality only during rapid taps (documented, Apple user guide). NEEDS_HOUSSEM #1 and #13 |
| R-016 | 2 | P1 | 3x pill locks the tele lens where RAW isn't offered: RAW dropped to JPEG; at other zooms the DNG is the uncropped logical frame | LensMap / probe: tele RAW 4000x3000 only on camera 6 | blocked (platform) | | CameraX picks the RAW size from the logical camera (4080x3060), which the 3x lens refuses; CameraX does not let apps choose the RAW size (CameraX team, camerax-developers "RAW and JPEG image sizes"). The planner already warns before the shot (PlanWarning.RawNotOnLens) and keeps the 3x lens for a JPEG. Best alternative: shoot 3x RAW from the main lens crop, which the logical camera can give. Bind-failure log still to read on the phone (NEEDS_HOUSSEM #2) |
| R-017 | 2 | P1 | Pinch zoom rebinds the camera at lens bases (3% lock) | LensMap.kt:50,59 | fixed | 56b3006 | ExposurePlannerHardwareTest pinch case passes locally |
| R-018 | 2, 8 | P1 | Pending merges cancelled on Back (CaptureQueue in viewModelScope): Night photo lost | CameraViewModel.kt:1037; Night finish 62.8 s | fixed | 9d0db92 | CaptureQueueTest survival case passes locally; a process kill mid-merge is still a risk (R-051) |
| R-019 | 2, 8 | P1 | Capture queue counts photos, not bytes | CaptureQueue.kt:63 | not a defect | | Checked: a queued photo is already saved and its burst frames are on disk; finishing runs one photo at a time under processingLock (CameraEngine.kt:2568) and merges under mergeLock, each planned against free heap. Waiting photos hold little memory |
| R-020 | 3 | P2 | Video bind tries stills first; 4K falls to 1440p | CameraEngine.kt bindVideo | fixed (unverified on phone) | b4f2794 | A bind whose video is smaller than asked is retried without the photo stream; photos only kept with the smaller video if the full size can't bind. VideoBindPlanTest 2/2. Phone step 19 |
| R-021 | 3 | P2 | 24/60 fps delivered as 30 with manual exposure (frame duration fixed at 1/30 s) | CameraEngine.kt live controls | fixed (unverified on phone) | 662645c | Frame lasts one frame of the bound rate. AeFrameRateTest 7/7. Phone step 19 |
| R-022 | 3 | P2 | Slow motion labelled 240 delivered about 97 fps (measured before the R6 encoder choice, Dec 22) | HighSpeedRecorder.kt | needs phone | | Root cause was an encoder that could not keep up; R6 picks one that declares the size and rate, and the read-back reports the real rate after each clip. Not re-measured since. Phone step 20 |
| R-023 | 3 | P2 | Low storage hidden while in video | CameraScreen.kt:701 | fixed | e68f6dd | StorageNote shows free space in video under 500 MB ("a long recording may stop early"); StorageNoteTest 3/3 |
| R-024 | 3 | P2 | No clean stop at critical heat while recording | CameraViewModel had a heat warning only | fixed | eb282ad | Stops and saves after 10 s at THERMAL_STATUS_CRITICAL, at once at EMERGENCY+, with a message; logged as "phone too hot". HeatStopTest 3/3 (JVM). Real heat on a phone: untested (no safe way to heat it on purpose) |
| R-025 | 4 | P1 | Display P3 photos get wrong colours on the GPU edit path (no target colour space) | DevelopGpu.uploadSource; PhotoEditor.loadDecoded :161-172 | fixed | fe02df1 | EditorQualityTest.displayP3PhotoKeepsItsColours (emulator, pending run) |
| R-026 | 4 | P1 | B&W looks: strength slider and output disagree between preview, GPU and saved | Grade.kt:144, FilterProgram.kt:111, GradeCpu.kt:61, LookCopySaver.kt:102 | fixed | aff4ff7 | MonoLookStrengthTest (2) pass locally |
| R-027 | 4 | P1 | Gain map not transformed after crop/rotate (aspect-only check) | PhotoEditor.attachGainmap :758-784 | fixed | c82da72 | EditorQualityTest.flippedUltraHdrKeepsItsGainMapInPlace (emulator, pending run) |
| R-028 | 4 | P1 | Imported styles saved but never offered in the Looks panel | StyleRepository used only by ImportViewModel; LooksPanel lists Look.entries | fixed (Lightroom styles) | 380a4b8 | Houssem chose "Finish preset import" (Dec 23). Looks tab lists usable styles under Your styles with thumbnails on the photo; tap = EditPaste-style group replace as one history step. StyleApplyTest 3/3 (JVM); UserStylesPanelTest (emulator, pending run). LUT styles split out as R-053 |
| R-029 | 4 | P1 | Lightroom white balance mapping uses the old formula; its test asserts that old formula | LightroomPresetMapper.kt:55,360-365 vs DevelopUniforms.kt:240-251; PresetParsingTest:157 | fixed | b802289 | PresetParsingTest round trip and LightroomPresetImporterTest pass locally |
| R-030 | 4 | P2 | Vignette applied before crop | DevelopKernel.vignetteStops and the shader used full-photo uv; develop runs before GeometryBitmap.apply | fixed | 7504c67 | Vignette drawn in the crop's frame (centre, axes, shape after turns, flips, straighten) on CPU and GPU; no crop gives the old result exactly. CropVignetteTest 4/4 (JVM: crop centre untouched, both crop corners alike, quarter turn swaps shape, straighten tilts it). GPU start-up check now uses a tilted off-centre frame: DevelopGpuCheckTest on the emulator, pending run |
| R-031 | 4 | P2 | Look changes not in undo history | EditorViewModel.kt:302 commitLook wrote document.look outside the history | fixed | e04bbf8 | Look and strength now in EditState; pick = history step; editor look follows undo/redo/jump/versions; older files read and migrate on the next pick. LookHistoryTest 5/5, LookPersistenceTest 4/4 (JVM). Emulator check of undo in editor untested |
| R-032 | 4 | P2 | Edits keyed by raw URI; trimmed at 500 | EditStore.kt:42-56 | fixed | 737cd3b | Local photos keyed by media store number (gallery, photo picker, Files app routes give one key); old raw-key files still read and moved on save. Trim now a 64 MB budget, never the newest 2,000. EditKeyTest 5/5 (JVM). Picker numbers equal media store numbers for the phone's own provider: inferred from the URI layout; phone check NEEDS_HOUSSEM #25 |
| R-033 | 4 | P2 | A decode failure overwrites saved edits | EditStore.kt:23 | fixed | 4e8d676 | Unreadable edit file set aside as .damaged-<time> (newest 20 kept) before the editor starts blank; DamagedFilesTest 3/3 |
| R-034 | 4 | P2 | Golden hour preset lacks its documented 0.6 look intensity | DefaultPresets.kt:118-131 vs PRESETS.md:43 | fixed | 2059c58 | GoldenHourPresetTest passes locally |
| R-035 | 4 | P2 | Texture and grain not live during drag | EditorViewModel.kt:1271-1273 | fixed | 18b9bcc | DraftPolicyTest 2/2 (JVM); drag on phone unverified |
| R-036 | 4 | P2 | Look overlay stale, histogram ignores look, copy/paste drops look, save race, GPU self-check coverage | various | fixed | 49a264b, 9720ce8, 834b311 | EditPasteTest 7/7, OverlayFitTest 2/2, DevelopSelfCheckTest 2/2 (JVM; every slider now in a start-up case). GPU check on emulator: next CI tour |
| R-037 | 9 | — | No localisation: about 1,426 UI literals, no French or Arabic | strings.xml has only app_name | won't do | | Houssem, Dec 23 10:29: "No arabic frensh plz no need". App stays English. Area 9 target for French and Arabic strings removed by his decision, not lowered by me; RTL layout (R-038) still matters because an Arabic phone language turns the layout right to left |
| R-038 | 9 | P1 | RTL breaks viewfinder geometry in 7 places | ViewfinderOverlays.kt:107, CameraControls.kt:671,680, ViewfinderExtras.kt:289, SceneChip.kt:153, CaptureExtrasOverlay.kt:120,148, CameraScreen.kt:568-570 | fixed, verified | 15f1a4a, a6ea073 | absoluteOffset/AbsoluteAlignment for sensor-placed marks; mode swipe follows reading order. ViewfinderRtlTest 2/2 on the emulator (run 51320857503, c1421ef) after a6ea073 aligned the parents top left (it failed in run 51317251949: expected 120, was 705). Arabic-language phone check: NEEDS_HOUSSEM #7 |
| R-039 | 5 | P2 | Zoom row hidden on launch | CameraScreen.kt:308,772,923 | open, needs reference | | The quick-settings pill opens on launch and takes the zoom row's place (One UI layout commit e6cbc0d, by design). Samsung's S25 page says quick settings sit at the bottom and expand, but not whether zoom shows on launch (samsung.com/in/support/mobile-devices/changes-in-camera-controls-layout-on-galaxy-s25). Stock-camera launch screenshot: NEEDS_HOUSSEM #15 |
| R-040 | 5 | P2 | Zoom pill contrast low on bright scenes | CameraControls.kt ZoomPills | fixed | 574fe1e | Before: inactive numbers had no disc (1:1 over white sky), active accent on 60% disc 2.7:1. After: 62%/72% black discs, crop text 85%: all ≥4.5:1 over white (WCAG AA small text). ZoomPillContrastTest 3/3 (JVM, computed, not a screen capture) |
| R-041 | 5 | P2 | Touch targets under 48 dp on 14+ control types | | open | | |
| R-053 | 4 | P2 | Imported .cube LUT styles can't be applied in the editor | DevelopEngine has no LUT stage; StyleApply.usable leaves them out | fixed | d0e4db8 | LUT goes in the look's place (EditState.lut): preview, Intensity, undo/history, copy/paste, batch paste, save. LutStyleTest 5/5, StyleApplyTest 3/3 (JVM); LutChoiceTest and UserStylesPanelTest LUT case run in CI; phone check NEEDS_HOUSSEM #23 |
| R-054 | 4 | P2 | Lightroom Calibration (primary hue/saturation, shadow tint) is kept but not applied | LightroomPresetMapper.mapCalibration stores CameraCalibration; no DevelopParam or shader stage uses it | fixed (primaries) | c1421ef | Import report already says "not applied"; many film presets (Mastin, VSCO-style) lean on Calibration, so their colours come out off. Tone curves are applied (checked). Now 6 Calibration sliders (Colour > Profile), one matrix after WB shared by GPU and CPU; grey kept exactly. CalibrationTest 6/6, importer tests updated for the new requirement, DevelopSelfCheck calibration case; GPU parity in DevelopGpuCheckTest (emulator, pending). Strength constants are inferred, not measured against Lightroom: NEEDS_HOUSSEM #24. Shadow tint still kept only (P3) |
| R-056 | 10 | P1 | Emulator job reported success with failing tests | run-on-emulator.sh exits 0 so images upload; nothing read status.txt in the emulator job | fixed, verified | acb1ce5 | New last step fails the job from the group's status. Run 51320857503 now shows the emulator job as failed for LargeTextCameraTest |
| R-055 | 7 | P1 | All four Compose-rule emulator tests failed before any test code on API 37 | Espresso 3.5 calls InputManager.getInstance, removed in API 37 | fixed | d5c63c0 | Espresso 3.7.0; UserStylesPanelTest OK (1 test) in ui-tests 51317251949 |
| R-042 | 5 | P2 | Unlabelled HSL swatches and histogram for TalkBack | ColourPanels.kt:273, DevelopPanel.kt:488 | fixed | 9ebdb1e | Swatch cell takes the tap (was 24 dp) and reads colour, selected, edited; histogram reads tones and clipping (HistogramSpokenTest 3/3). TalkBack pass on phone untested |
| R-043 | 7 | P2 | previewView.bitmap read on the main thread (9 sites); pro levels recompose per frame | CameraScreen.kt:338-671 | open, needs measurement | | PreviewView.getBitmap is main-thread only (documented on the View), so reads can't move off it; real fix is one shared sampled frame or an ImageAnalysis stream. Each read copies the whole view (about 11 MB). Frame-time trace on phone first: NEEDS_HOUSSEM #17 |
| R-044 | 9 | P2 | AE/AF lock only on release | CameraScreen.kt viewfinder gesture | fixed | 44f226a | Lock fires mid-press after 550 ms still, as on an iPhone; the release does nothing. PressLockTest 2/2 |
| R-045 | 9 | P2 | Camera and mic permissions asked together; not rechecked on resume | MainActivity.kt:386-399 | fixed | 39085d9 | Mic asked once (not every launch after a no); 'Mic off · tap to allow' asks again or opens app settings; both reread on ON_RESUME. MicRequestTest 2/2 (JVM). Dialog flow on device untested: NEEDS_HOUSSEM #18 |
| R-046 | 9 | P2 | Large font scale clips camera controls | CameraScreen root | open (re-fix did not pass) | 9eea0b5, 8566592 | CameraTextScaleTest 1/1. LargeTextCameraTest still fails on the emulator after 8566592 (run 51320857503): "3.2x" reports overflow. Cause not yet known: the test now prints its sizes and constraints, re-run pending |
| R-047 | 6 | P3 | Haptics missing on zoom snap and mode change | CameraScreen gestures | fixed | a657f82 | ZoomTickTest 2/2; feel on phone unverified |
| R-048 | 6 | P3 | 17 raw tweens outside the motion tokens | | open | | |
| R-049 | 7 | P3 | Cold start waits for ExtensionsManager; preview fps cap in bind key forces rebinds | | open | | |
| R-050 | 10 | P3 | Raw exception text shown to users | EditorViewModel.kt:485,864,1258,1299,1528 | fixed | a5b483f | FailureText names a plain cause (moved or deleted, out of memory, no access, read/write); full text still in the log. FailureTextTest 2/2 |
| R-051 | 8 | P2 | A Night merge runs only in the app process: if Android kills the app in the background mid-merge, the photo is lost (no foreground service) | FinishingPhotosService | fixed (unverified on phone) | a341a21 | Short foreground service while the capture queue has photos finishing. FinishingHoldTest 2/2. Phone step 21 |
| R-052 | 4 | P2 | P3 photos are edited in sRGB: colours outside sRGB are clipped (Samsung and iPhone keep P3 end to end) | PhotoEditor.loadDecoded after fe02df1 | open | | |

## Checked and fine (not findings)

- The four items done by the full-test task (QuickTake slide-to-lock removed, instant compare, compare scoped to the open section, live sliders): re-check in cycle 2 review.
- All 37 settings in SettingsCatalog are read somewhere (no dead settings).

## Cycle log

### Cycle 1 (started 2026-12-23)
- c78b3b4 R-001 XMP merge. 22f1c81 R-003 heat note. fe64cab R-002/R-004 burst frames to cache, frame OOM caught.
- 9d0db92 R-018, c40ac2b R-014, 2059c58 R-034, b802289 R-029, aff4ff7 R-026, 56b3006 R-017, fe02df1 R-025, c82da72 R-027.
- b14f778 R-007 safe rewrites. 5eac9b6 R-005 merge-size warning. 78d7497 R-006 super-resolution budget. 15f1a4a R-038 RTL.
- 4e8d676 R-033, e68f6dd R-023, 9ebdb1e R-042, e18921b R-008, a5b483f R-050. Merged base 960c26c (1.20.2).
- Proof: local JVM suite 1,295 pass on 6c9d297 plus new storage, histogram, failure-text tests; CI run 51305701400 (unit tests, lint, APKs, release) pass on 6c9d297; EditorQualityTest on emulator pass.
- Decided not a defect: R-019. Blocked by platform: R-016 (CameraX can't pick the RAW size). Needs phone: R-015, R-039 reference, R-043.
### Cycle 2 (started 2026-12-23)
- R-020 b4f2794, R-021, R-051, R-044: see rows. R-022 needs a phone read-back.

- Cycle 2 focus (set at end of cycle 1): R-031 look undo, R-028 preset import (Houssem: "Finish preset import"), R-040/R-041 contrast and touch targets, R-045 permissions, R-051 merge service, video R-020..R-022.
