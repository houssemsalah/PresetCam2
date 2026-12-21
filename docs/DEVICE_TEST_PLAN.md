# PresetCam: device test plan (Galaxy S25 Ultra)

One batch, run after a group of changes is built (see `IMAGING_SPEC.md` §17 for the method).
Every row says what to do, what counts as a pass, and who does it.

**Who:** **A** = I run it over USB and read the result (log, file, screenshot, pulled photo).
**Y** = needs you (hands, tripod, a scene, a light, an external app). **A+Y** = you set up, I check.
Result column: `[ ]` open, `[x]` pass, `[!]` fail (note what happened).

How I read results: `events.log` / `errors.log` in the app's files (run-as), `adb pull` of photos and
DNGs, UI dump of the screen, and images viewed directly. Not available: `ffprobe` (network blocks the
download), so video codec and transfer details need FFmpeg saved from your browser.

---

## S. Setup (once)

| # | Step | Pass | Who | |
|---|---|---|---|---|
| S1 | Install the CI APK over the old one | `adb install -r` says Success; presets, favourites and settings still there | A | [ ] |
| S2 | Installed APK hash equals the one in Extract (`apkSha256`) | identical SHA-256 | A | [ ] |
| S3 | First launch: camera, microphone and location prompts | no crash; each permission asks once | A+Y | [ ] |
| S4 | Free storage | at least 5 GB (RAW bursts are large) | A | [ ] |
| S5 | Clear the diagnostics log, set lab flags to a known state | log empty; flags as the test needs | A | [ ] |

## N. Changes of this session (new code, never run on the phone before)

| # | Test | How | Pass | Who | |
|---|---|---|---|---|---|
| N1 | Super-resolution timing | Lab switch on; Daily + Smart; shoot | log shows align and splat times; total merge < 60 s; photo 5774×4330 | A | [ ] |
| N2 | Super-resolution quality | same scene static, then handheld, then normal Smart; 100 % crops of text, foliage, fabric | handheld shows more real detail than static or normal Smart; no invented texture | A+Y | [ ] |
| N3 | Super-resolution ghosting | wave a hand through the frame during the burst | no double hand; moving area comes from one frame | A+Y | [ ] |
| N4 | Super-resolution stability | 5 shots in a row | no out-of-memory, app not killed, each photo saved | A | [ ] |
| N5 | RAW developer vs phone decoder | open one DNG in the editor with the lab switch off, then on; compare crops: grey card, skin, foliage, sky, light source | neutrals neutral; colours close; highlights roll to white (no magenta); orientation upright; opens < 10 s | A (I view) | [ ] |
| N6 | RAW developer fallback | open a JPEG renamed `.dng` and a non-Bayer DNG | falls back to the phone decoder; no crash | A | [ ] |
| N7 | Burst formats probe repeat | Camera Lab → Test bursts twice | same formats, fps within 20 %; report shareable | A | [ ] |
| N8 | Highlight priority | Night city preset, histogram on, dark room with one bright lamp, then cover it | log shows `Highlight priority: -x EV` steps to at most -2 EV, back to 0 when covered; not active on Daily, Moon, Concert, Night (extension) | A+Y (a lamp) | [ ] |
| N9 | Capture read-back XMP | shoot a plain JPEG (Daily) and an Ultra HDR photo | log line `Read-back <preset>`; XMP block (`pcc:`) in the plain JPEG only; both files open with gain map intact | A | [ ] |
| N10 | Read-back difference | manual exposure preset (Moon) with the lens swapped by hand if possible | difference listed in log and XMP | A | [ ] |
| N11 | Frame-rate fallback warning | a 60 fps video preset on a combination that falls back | warning chip says it records 30 fps; time-lapse shows none | A+Y | [ ] |
| N12 | Focus calibration | Pro mode, manual focus; Street zone preset | distance shows `≈` if the lens reports uncalibrated; zone preset shows the note | A | [ ] |
| N13 | Noise profile in merged RAW | Night RAW (tripod preset), pull the DNG | tag 51041 present; flat patch noise lower than a single frame | A | [ ] |
| N14 | Keep RAW bursts | switch on; Tripod night RAW | frames − 1 DNGs in `Pictures/PresetCam/Bursts/<time>/`, ~25 MB each; switch off → none | A | [ ] |
| N15 | Re-merge a kept burst | Camera Lab → pick the DNGs | new `PC_REMERGE_*.dng` opens; picking one file or a non-DNG gives a clear message | A | [ ] |
| N16 | Editor areas | on one photo: each of the 8 areas with Exposure, Highlights, Saturation | preview equals the saved copy; undo/redo; area survives closing the editor; old edits (5 documents already on the phone) still load | A (I view) | [ ] |
| N17 | Defringe | photo with purple fringes on dark branches against sky | fringes reduced; a flat purple object unchanged | A+Y (scene) | [ ] |
| N18 | Moiré | photo of fine fabric or a screen | colour moiré reduced; plain colour unchanged | A+Y | [ ] |
| N19 | Halation | night lights photo | warm glow around lights; nothing on a dim scene; zero = no change | A | [ ] |
| N20 | Edit provenance XMP | save an AI eraser edit, an AI 2× edit, a Slim edit, and a plain tone edit | first three carry `presetcam:Generated` / `Reconstructed` / `Reshaped`; tone edit carries none; all open in the gallery | A | [ ] |
| N21 | Personal-use models switch | AI models sheet | switch persists; text explains it; nothing personal listed (none published) | A | [ ] |
| N22 | Flat to standard `.cube` | Settings → export | valid header, 35,937 data lines; loads in an editor and the flat clip looks normal | A (file) + Y (editor) | [ ] |
| N23 | Extract | Extract everything, then import it | contains `buildCommit`, `apkSha256`, `looks[].lutSkin`, Bleach bypass `skinException`; import works | A | [ ] |
| N24 | "Flat" label | looks list, Cinematic flat info | label "Flat"; preset still records HLG | A | [ ] |
| N25 | arm64-only build | use ML Kit faces, LiteRT AI, GPU looks, RAW | no `UnsatisfiedLinkError` anywhere | A | [ ] |
| N26 | Error log after the whole batch | read `errors.log` | no repeated entries; every remaining error explained | A | [ ] |
| N27 | RAW on all four lenses (after lens-lock fix) | Daylight RAW at 0.6, 1, 3, 5 | DNG focal lengths differ per lens (≈2.2 / 6.3 / ~9 / ~15 mm) | A | [ ] |

## C. Photo capture

| # | Test | Pass | Who | |
|---|---|---|---|---|
| C1 | Modes: Auto, Photo, Video, Pro, Pro video, Beauty | each opens, previews, captures | A | [ ] |
| C2 | Zoom pills 0.6 / 1 / 2 / 3 / 5 / 10 | labelled lens or crop correctly; status line shows the lens in use | A | [ ] |
| C3 | Lens lock per zoom | the locked lens matches the pill (EXIF focal length) | A | [ ] |
| C4 | Ultra HDR per lens | on ultra-wide and 1×; other lenses give a standard JPEG and say so | A | [ ] |
| C5 | Formats JPEG, RAW, RAW+JPEG | DNG is valid 16-bit Bayer, JPEG matches | A | [ ] |
| C6 | Aspect 3:4, 9:16, 1:1, 16:9; 12 MP size | saved size matches the choice | A | [ ] |
| C7 | Manual ISO, shutter, EV | EXIF matches what was set | A | [ ] |
| C8 | Manual focus and infinity; focus peaking | focus moves; peaking shows | A+Y | [ ] |
| C9 | AWB presets and lock | white balance changes; lock holds | A+Y | [ ] |
| C10 | Flash on, off, auto; torch | fires as set | A+Y | [ ] |
| C11 | Timer 2/5/10 s; hold for burst; volume keys | each fires; burst up to 50 frames | A | [ ] |
| C12 | Tap to focus, AE/AF lock, face detection | focus box, lock icon, face boxes | A+Y | [ ] |
| C13 | Grid thirds/square/golden, level, histogram, zebras | overlays correct, no lag | A | [ ] |
| C14 | Front camera: mirror, screen flash, Selfie presets | mirror setting respected | A+Y | [ ] |
| C15 | Location tags on/off | GPS only when on | A | [ ] |
| C16 | Motion photo, shutter sound | video part plays; sound as set | A+Y | [ ] |
| C17 | Preset strip: select, favourite, edit, save as new, revert, delete | each works; built-ins keep their ids | A | [ ] |
| C18 | Focus enhancer: close subject | switches to the close-up lens and says so | A+Y | [ ] |
| C19 | Smart Auto suggestions (night, macro) | chip appears in the right light | A+Y | [ ] |

## M. Multi-frame and special modes

| # | Test | Pass | Who | |
|---|---|---|---|---|
| M1 | Smart photo, static and handheld | sharper and less noisy than one frame; < 25 s | A+Y | [ ] |
| M2 | Night stack handheld (8 frames) and tripod (16) | clean shadows; lights not blown; note on movement | A+Y | [ ] |
| M3 | HDR merge, backlit window | window and room both kept; no halos | A+Y | [ ] |
| M4 | Moving person during Smart, Night, HDR | one sharp person; no ghost trail | Y + A | [ ] |
| M5 | Foliage in wind, water, night traffic, signs, repeating pattern, hair and fabric, flicker | no ghosting or false detail; merge never worse than the best single frame | Y + A | [ ] |
| M6 | Focus stack, long exposure, light trails, astro | each saves a plausible result | A+Y | [ ] |
| M7 | AEB bracket, panorama, time-lapse, multi-exposure | each saves; panorama seam-free | A+Y | [ ] |
| M8 | Out-of-memory path | frames merge or one frame is saved with a note | A | [ ] |

## P. The 51 built-in presets (one shot or clip each)

For every preset: the lens in use is the one promised, exposure fits the subject (or the deliberate
offset is explained), warnings shown match what is saved, the file opens, orientation is right.
Extra check per preset:

| Preset | Extra check |
|---|---|
| Daily | neutral look; says 1× lens gives standard JPEG |
| Daylight RAW | DNG + JPEG pair; auto WB |
| Portrait 3x / Portrait 3x warm | 3× lens (after fix); warm look; faces natural |
| Night | vendor Night extension; strength slider |
| Tripod night RAW | 16 frames, merged DNG kept, 2 s timer |
| Action | 1/1000 s; ISO rises, not blur |
| Zoom 5x | 5× lens (after fix); Ultra HDR note |
| Video 4K30 | records 4K at 30 |
| Golden hour, Landscape | no orange skin; hyperfocal focus |
| Architecture 0.6x | ultra-wide; straight lines; distortion |
| Food | 2× labelled crop |
| Close-up / macro | switches to the close-focus lens |
| Concert | 2× crop, -⅔ EV, 1/250 s |
| Kids & pets | 1/320 s, speed priority |
| Night city | highlight priority active |
| Selfie natural, bright, warm glow, portrait, beauty, night, B&W | front camera; skin natural; no unwanted reshaping |
| Reels 1080p, Vlog selfie, Vlog walk | size, fps, front stabilisation warning |
| Cinematic 24, flat, night, B&W, film | 24 fps, 1/48 s; flat is HLG; grain steady |
| Smooth 60, HDR 60 | 60 fps or a clear fallback warning |
| Slow-mo 240, 120 | recorded rate really 240/120 |
| Beauty portrait | retouch reversible; original kept |
| Vivid everyday, True tone, Vivid, Muted fade | no clipping; skin held |
| Mono street, Film 400 | channel-aware B&W; film tones |
| Moon | dark sky warning shown; craters not clipped (tripod, real moon) |
| Sport 5x | 5× lens; burst |
| Street zone focus | fixed 3 m, `≈` note |
| Backlit portrait | face exposed, sky kept |
| Snow & beach | +⅔ EV, no grey snow |
| Smart photo, Night stack, HDR merge | merge runs, note if movement |

## L. Looks (20) and skin

| # | Test | Pass | Who | |
|---|---|---|---|---|
| L1 | Each of the 20 looks on one test photo and on live view | distinct, no clipping that Natural lacks; Original and Natural untouched | A (I view) | [ ] |
| L2 | Skin under each hue-shifting look, 10 skin tones, warm / cool / mixed light | hue moves at most 5°; no orange, grey or green faces | Y (models or photos) + A | [ ] |
| L3 | Strength 0–150 % | skin never gets more than the designed look | A | [ ] |
| L4 | Look on photo vs live preview | same result | A | [ ] |
| L5 | Looks with Ultra HDR kept | gain map survives or the plan says why not | A | [ ] |

## V. Video

| # | Test | Pass | Who | |
|---|---|---|---|---|
| V1 | 480p–4K at 24/30/60 | recorded size and fps match the label | A | [ ] |
| V2 | HLG 10-bit, with and without stabilisation | plays on phone; HDR looks right on an HDR screen | A+Y | [ ] |
| V3 | Standard and Super steady stabilisation, walking | steady; front camera notice | Y | [ ] |
| V4 | Slow motion 120 and 240 | real rate; auto exposure | A | [ ] |
| V5 | Pro video: shutter angle, zebras, false colour, scopes, frame lines | each overlay correct | A+Y | [ ] |
| V6 | Audio: levels, wind filter, voice isolation, external mic | audio recorded, no clipping | A+Y | [ ] |
| V7 | Dual recording; photo while recording; time-lapse | each saves and plays | A+Y | [ ] |
| V8 | Codec, transfer and bitrate | `ffprobe` shows what the label says | Y (FFmpeg) | [ ] |
| V9 | 10 minutes continuous, thermal | no dropped frames or forced stop at room temperature | Y | [ ] |
| V10 | 60 → 30 fallback on a failing session | warning shown (N11) | A | [ ] |

## E. Editor

| # | Test | Pass | Who | |
|---|---|---|---|---|
| E1 | Light: Exposure, Brightness, Contrast, Highlights, Shadows, Whites, Blacks | smooth; Highlights recovers sky; Shadows no halos | A | [ ] |
| E2 | Colour: Temperature, Tint, Vibrance, Saturation | skin protected by Vibrance | A | [ ] |
| E3 | Develop sliders: colour mix (8 hues), grading (3-way, global), B&W mixer | each changes only its range | A | [ ] |
| E4 | Detail: Texture, Clarity, Dehaze, Sharpen, Noise, Colour noise, Vignette, Grain | no halos; no plastic skin | A | [ ] |
| E5 | Auto and Enhance | sensible; reversible | A | [ ] |
| E6 | Tool masks: Whole photo, Faces only, All but faces; brush on and erase | mask boundaries clean at 100 % | A+Y | [ ] |
| E7 | Undo, redo, history sheet, compare split / side by side | deterministic | A | [ ] |
| E8 | Zoom to 100 %, preview vs full-size save | identical | A | [ ] |
| E9 | Save as copy | new file, EXIF kept, original untouched | A | [ ] |
| E10 | Interrupt the save (home, kill) | no half-written gallery entry | A | [ ] |
| E11 | 50 MP+ image | opens or refuses with a clear message; no crash | A | [ ] |
| E12 | AI: download a model, AI denoise, AI 2×, AI eraser | each runs; progress shown; delete frees space | A | [ ] |
| E13 | AI denoise on a noisy night photo | noise down, texture kept (skin, hair, foliage) | A (I view) | [ ] |

## G. Portrait tools (21): on a face photo and a group photo

Smooth, Acne, Skin tone, Redness, Dark circles, Whiten, Eyes, Eye size, Slim, Face light, Contour,
Retouch (one tap), Makeup, Teeth fix, Hair, Firm, Chin, Nose, Volume, Head, Body slim.
Each: Auto and Manual; pass = natural result, pores and hair texture kept, face identity unchanged
(identity guard), no mask halo at hair edges and glasses; geometry tools default to 0. **A+Y** [ ]

## K. Camera Lab, data and settings

| # | Test | Pass | Who | |
|---|---|---|---|---|
| K1 | Run probe | `device_profile.json` and `FEATURE_MATRIX.md` written | A | [ ] |
| K2 | NR benchmark, lens consistency, vendor lab | each finishes, report shareable | A+Y (steady scene) | [ ] |
| K3 | Compare with another camera | measured table and 100 % crops | Y (two photos) + A | [ ] |
| K4 | Backup, restore, keep-forever, Drive | archive restores presets, edits, settings | A | [ ] |
| K5 | Export all, import (config, single preset, bundle, extract), invalid file | valid files import; broken file refused, library unchanged | A | [ ] |
| K6 | QR share and scan; Lightroom XMP / lrtemplate import | preset arrives with notes on unsupported fields | A+Y | [ ] |
| K7 | Every one of the 34 settings changes behaviour as described | no dead setting | A | [ ] |
| K8 | Reset built-in presets | built-ins restored, own presets kept | A | [ ] |
| K9 | Send error report | report text complete | A | [ ] |

## R. Reliability

| # | Test | Pass | Who | |
|---|---|---|---|---|
| R1 | Home or phone call during a merge | merge finishes or a frame is saved; nothing lost | A+Y | [ ] |
| R2 | Rotation, split screen, lock screen | camera recovers | A | [ ] |
| R3 | Low storage | clear message before a big capture | A+Y | [ ] |
| R4 | Heat: 10 min video, then merges | thermal notice; processing reduced | Y | [ ] |
| R5 | Kill the app mid-capture, reopen | no corrupt gallery entry; session restored | A | [ ] |
| R6 | Camera used by another app | clear message, recovers | A+Y | [ ] |
| R7 | 30 captures in a row | no leak: memory steady, viewfinder fps steady | A | [ ] |

## F. Performance (starting goals; measure, then tighten)

| # | Metric | Goal | Who | |
|---|---|---|---|---|
| F1 | Viewfinder with look and histogram | ≥ 30 fps | A | [ ] |
| F2 | Shutter lag, single | ≤ 300 ms (150 ms in Speed priority) | A | [ ] |
| F3 | Shot to shot | ≤ 500 ms | A | [ ] |
| F4 | Smart (4 frames) merged and saved | ≤ 25 s today; goal ≤ 2.5 s needs the P010 path | A | [ ] |
| F5 | Night stack 8 handheld | ≤ 5 s after the last frame (goal) | A | [ ] |
| F6 | Editor slider response | ≤ 50 ms | A | [ ] |
| F7 | 12.5 MP export, no AI | ≤ 2 s | A | [ ] |
| F8 | AI denoise 12.5 MP | time shown before running; actual within 30 % | A | [ ] |
| F9 | Peak memory per mode | no OOM; stays under the 512 MB heap | A | [ ] |

## Q. Quality against Samsung Camera (the "is it better" test)

Same lens, same spot, seconds apart; judged at fit-to-screen and 100 %. **Y** for all shooting.

| Scenes (20) | What to look at |
|---|---|
| Daylight, shade, tungsten and mixed-light portraits; dark and light skin under warm and cool light | skin colour, texture, hair edges |
| Backlit portrait; HDR landscape | highlights and shadows both kept |
| Moving child or pet; sports; concert; night neon street | motion, noise, blown lights |
| Tripod night landscape; moon | noise, detail, no halos |
| Architecture; ultra-wide close foreground | lines, edge stretching |
| Food; fine hair, fabric, foliage; reflections and water | detail vs smearing, colour |
| Front camera in low light | honest low-light limits |

Numbers only when the eye cannot decide: ColorChecker ΔE2000, slanted-edge MTF, grey-patch noise,
LPIPS for AI model swaps (needs printed charts).

## Not testable yet (not built)

Burst HDR (B-13), P010/RAW merge path (B-06 build), AI areas and region-aware rendering (B-37),
crop/upright/lens profile and depth blur in the editor, 16-bit editor path (B-05), NPU (B-35),
video editor (B-30), Display P3 (B-23), gyro deblur, multi-camera fusion.
