# Test results

Generated from `docs/test-cases.csv` by `tools/testcases/Build-Report.ps1`. Record a result with
`tools/testcases/Set-Result.ps1`. Details of every case (description, steps, expected result) are in the CSV.

Total: 254 cases. Pass 6, Fail 9, Partial 11, Blocked 37, Not run 191.

| Area | Cases | Pass | Fail | Partial | Blocked | Not run |
|---|---:|---:|---:|---:|---:|---:|
| Setup | 5 | 1 | 0 | 2 | 0 | 2 |
| Changes of this session | 27 | 2 | 3 | 4 | 0 | 18 |
| Photo capture | 19 | 2 | 0 | 2 | 0 | 15 |
| Multi-frame | 8 | 0 | 0 | 1 | 0 | 7 |
| Video | 10 | 0 | 0 | 0 | 0 | 10 |
| Editor | 13 | 0 | 0 | 0 | 0 | 13 |
| Camera Lab and data | 8 | 0 | 0 | 0 | 0 | 8 |
| Reliability | 7 | 1 | 1 | 0 | 0 | 5 |
| Performance | 9 | 0 | 1 | 0 | 0 | 8 |
| Preset | 51 | 0 | 4 | 2 | 37 | 8 |
| Look | 22 | 0 | 0 | 0 | 0 | 22 |
| Portrait tool | 21 | 0 | 0 | 0 | 0 | 21 |
| Setting | 34 | 0 | 0 | 0 | 0 | 34 |
| Comparison | 20 | 0 | 0 | 0 | 0 | 20 |

## Fail (9)

- **N09 Capture read-back and XMP** (build 331dd56, 2026-12-21 17:25): Log line present but the plain JPEG has no pcc XMP block (pcc=False). *The XMP rewrite did not take effect. [phone thermal status 2, throttled: timings are pessimistic]*
- **N13 Noise profile in merged RAW** (build 331dd56, 2026-12-21 17:35): Merged DNG PC_20261221_172819_395.dng. No RAW merge line in the log. NoiseProfile tag in main IFD: True. *Noise comparison against one frame still needs a viewer. [phone thermal status 1]*
- **N14 Keep RAW bursts** (build 331dd56, 2026-12-21 17:35): No kept burst frames. Log:  *Check the preset and the capture. [phone thermal status 1]*
- **R07 Thirty captures in a row** (build 331dd56, 2026-12-21 17:40): 15 presses, 0 photos saved, alive=True. TOTAL PSS: 1563396 TOTAL RSS: 1703136 TOTAL SWAP PSS: 113 *[phone thermal status 1]*
- **F04 Smart merge time** (build 331dd56, 2026-12-21 17:24): No SMART timings within 120 s. *[phone thermal status 2, throttled: timings are pessimistic]*
- **P26 Preset: Cinematic 24** (build 331dd56, 2026-12-21 17:44): No video saved. Warnings: Phone is near its heat limit: recording may stop soon *Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]*
- **P29 Preset: Smooth 60** (build 331dd56, 2026-12-21 17:44): No video saved. Warnings: Phone is near its heat limit: recording may stop soon *Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]*
- **P30 Preset: Slow-mo 240** (build 331dd56, 2026-12-21 17:45): No video saved. Warnings: Phone is near its heat limit: saving power to keep shooting / Slow motion runs on auto exposure, white balance and focus, without the look or HDR / On this phone “Slow-mo 240” changes: Slow motion runs on auto exposure, white balance and focus, without the look or HDR *Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]*
- **P42 Preset: HDR 60** (build 331dd56, 2026-12-21 17:45): No video saved. Warnings: Phone is near its heat limit: saving power to keep shooting *Tap-to-start/tap-to-stop may not be how this preset records. [thermal 1]*

## Partial (11)

- **S02 Installed APK hash equals the extract** (build 331dd56, 2026-12-21 17:20): Installed APK sha256 2841776eb8cd equals the file the phone downloaded from the CI release. *Comparison with the apkSha256 inside an Extract file is still to do. [phone thermal status 1]*
- **S03 First launch and permissions** (build 2db4fd9, 2026-12-21): App launched and the camera ran without a crash. *Permissions were already granted, so the first-run prompts were not exercised.*
- **N07 Burst formats probe** (build c0aff3e, 2026-12-21): P010, YUV and RAW: 8 of 8 frames at 4080x3060, 21.0, 21.1 and 23.9 fps, noise profile in every format. *First run only; the second run for repeatability is still to do.*
- **N25 arm64-only build** (build 331dd56, 2026-12-21 17:40): No missing-library error after the camera, merges, RAW and super-resolution ran. *ML Kit faces and LiteRT AI not exercised in the batch. [phone thermal status 1]*
- **N26 Error log after the batch** (build 331dd56, 2026-12-21 17:40): errors.log: 8x ERROR [CameraEngine] Adaptive detail not applied; 3x ERROR [Stack] Merge out of memory; 2x ERROR [CameraEngine] Zoom not applied; 9x ERROR [CameraEngine] Use case combination rejected; 1x ERROR [Panorama] Turn the phone slowly to one side to take a panorama *Judge after the full batch. [phone thermal status 1]*
- **N27 RAW from all four lenses (after the lens-lock fix)** (build 331dd56, 2026-12-21 17:27): DNG focal lengths: 0.6x = 2.2 mm, 1x = 6.3 mm, 3x = 6.3 mm, 5x = 18.6 mm. *Expect four different lenses (about 2.2, 6.3, 9, 15 mm). [phone thermal status 2, throttled: timings are pessimistic]*
- **C03 Lens lock follows the zoom** (build 331dd56, 2026-12-21 17:27): Lens lock per zoom pill: 0.6x = 2.2 mm, 1x = 6.3 mm, 3x = 6.3 mm, 5x = 18.6 mm. *[phone thermal status 2, throttled: timings are pessimistic]*
- **C04 Ultra HDR per lens** (build c0aff3e, 2026-12-21): On screen: the 1x lens cannot save Ultra HDR; the lens comes first, so the photo is a standard JPEG. *Other lenses and the gain map itself were not checked.*
- **M01 Smart photo** (build 331dd56, 2026-12-21 17:22): Super-resolution Smart saved (30988 ms, 5774x4330). *Normal Smart timing recorded in F04; quality comparison needs a handheld A/B. [phone thermal status 2, throttled: timings are pessimistic]*
- **P08 Preset: Video 4K30** (build 331dd56, 2026-12-21 17:43): Recorded PC_20261221_174334_345.mp4: 12 s, 3840x2160, 105492 KB, 0 new errors. Warnings on screen: none. *Saved and error-free; frame rate, codec and picture not judged (no ffprobe). [thermal 1]*
- **P51 Preset: HDR merge** (build 331dd56, 2026-12-21 17:43): Saved PC_20261221_174302_157.jpg 4080x3060 2965 KB; 0 new errors; read-back Daily: as planned; 2026-12-21 17:43:02.157 INFO  [CameraEngine] Capture JPEG uhdr=false gpu=false mirror=false. Warnings on screen: none. *Saved and error-free; exposure, colour and the look were not judged by eye. [thermal 1]*

## Blocked (37)

- **P01 Preset: Daily** (build 331dd56, 2026-12-21 17:40): Preset 'Daily' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P02 Preset: Daylight RAW** (build 331dd56, 2026-12-21 17:40): Preset 'Daylight RAW' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P03 Preset: Portrait 3x** (build 331dd56, 2026-12-21 17:40): Preset 'Portrait 3x' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P04 Preset: Night** (build 331dd56, 2026-12-21 17:40): Preset 'Night' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P05 Preset: Tripod night RAW** (build 331dd56, 2026-12-21 17:40): Preset 'Tripod night RAW' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P06 Preset: Action** (build 331dd56, 2026-12-21 17:41): Preset 'Action' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P07 Preset: Zoom 5x** (build 331dd56, 2026-12-21 17:41): Preset 'Zoom 5x' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P09 Preset: Golden hour** (build 331dd56, 2026-12-21 17:41): Preset 'Golden hour' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P10 Preset: Landscape** (build 331dd56, 2026-12-21 17:41): Preset 'Landscape' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P11 Preset: Architecture 0.6x** (build 331dd56, 2026-12-21 17:41): Preset 'Architecture 0.6x' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P12 Preset: Portrait 3x warm** (build 331dd56, 2026-12-21 17:41): Preset 'Portrait 3x warm' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P13 Preset: Food** (build 331dd56, 2026-12-21 17:41): Preset 'Food' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P14 Preset: Close-up / macro** (build 331dd56, 2026-12-21 17:41): Preset 'Close-up / macro' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P15 Preset: Concert** (build 331dd56, 2026-12-21 17:41): Preset 'Concert' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P16 Preset: Kids & pets** (build 331dd56, 2026-12-21 17:41): Preset 'Kids & pets' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P17 Preset: Night city** (build 331dd56, 2026-12-21 17:41): Preset 'Night city' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P24 Preset: Reels 1080p** (build 331dd56, 2026-12-21 17:43): Preset 'Reels 1080p' not found in the rear-video list. *Screen automation could not select it. [thermal 1]*
- **P27 Preset: Cinematic flat** (build 331dd56, 2026-12-21 17:44): Preset 'Cinematic flat' not found in the rear-video list. *Screen automation could not select it. [thermal 1]*
- **P28 Preset: Cinematic night** (build 331dd56, 2026-12-21 17:44): Preset 'Cinematic night' not found in the rear-video list. *Screen automation could not select it. [thermal 1]*
- **P31 Preset: Slow-mo 120** (build 331dd56, 2026-12-21 17:45): Preset 'Slow-mo 120' not found in the rear-video list. *Screen automation could not select it. [thermal 1]*
- **P32 Preset: Beauty portrait** (build 331dd56, 2026-12-21 17:41): Preset 'Beauty portrait' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P33 Preset: Vivid everyday** (build 331dd56, 2026-12-21 17:42): Preset 'Vivid everyday' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P34 Preset: True tone** (build 331dd56, 2026-12-21 17:42): Preset 'True tone' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P35 Preset: Mono street** (build 331dd56, 2026-12-21 17:42): Preset 'Mono street' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P36 Preset: Film 400** (build 331dd56, 2026-12-21 17:42): Preset 'Film 400' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P37 Preset: Vivid** (build 331dd56, 2026-12-21 17:42): Preset 'Vivid' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P38 Preset: Muted fade** (build 331dd56, 2026-12-21 17:42): Preset 'Muted fade' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P40 Preset: Cinematic B&W** (build 331dd56, 2026-12-21 17:45): Preset 'Cinematic B&W' not found in the rear-video list. *Screen automation could not select it. [thermal 1]*
- **P41 Preset: Cinematic film** (build 331dd56, 2026-12-21 17:45): Preset 'Cinematic film' not found in the rear-video list. *Screen automation could not select it. [thermal 1]*
- **P43 Preset: Vlog walk** (build 331dd56, 2026-12-21 17:45): Preset 'Vlog walk' not found in the rear-video list. *Screen automation could not select it. [thermal 1]*
- **P44 Preset: Moon** (build 331dd56, 2026-12-21 17:42): Preset 'Moon' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P45 Preset: Sport 5x** (build 331dd56, 2026-12-21 17:42): Preset 'Sport 5x' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P46 Preset: Street zone focus** (build 331dd56, 2026-12-21 17:42): Preset 'Street zone focus' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P47 Preset: Backlit portrait** (build 331dd56, 2026-12-21 17:42): Preset 'Backlit portrait' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P48 Preset: Snow & beach** (build 331dd56, 2026-12-21 17:42): Script error: You cannot call a method on a null-valued expression. *[thermal 1]*
- **P49 Preset: Smart photo** (build 331dd56, 2026-12-21 17:42): Preset 'Smart photo' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
- **P50 Preset: Night stack** (build 331dd56, 2026-12-21 17:42): Preset 'Night stack' not found in the rear-photo list. *Screen automation could not select it. [thermal 1]*
