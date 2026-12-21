# Test results

Generated from `docs/test-cases.csv` by `tools/testcases/Build-Report.ps1`. Record a result with
`tools/testcases/Set-Result.ps1`. Details of every case (description, steps, expected result) are in the CSV.

Total: 254 cases. Pass 6, Fail 4, Partial 10, Blocked 0, Not run 234.

| Area | Cases | Pass | Fail | Partial | Blocked | Not run |
|---|---:|---:|---:|---:|---:|---:|
| Setup | 5 | 1 | 0 | 2 | 0 | 2 |
| Changes of this session | 27 | 2 | 2 | 5 | 0 | 18 |
| Photo capture | 19 | 2 | 0 | 2 | 0 | 15 |
| Multi-frame | 8 | 0 | 0 | 1 | 0 | 7 |
| Video | 10 | 0 | 0 | 0 | 0 | 10 |
| Editor | 13 | 0 | 0 | 0 | 0 | 13 |
| Camera Lab and data | 8 | 0 | 0 | 0 | 0 | 8 |
| Reliability | 7 | 1 | 1 | 0 | 0 | 5 |
| Performance | 9 | 0 | 1 | 0 | 0 | 8 |
| Preset | 51 | 0 | 0 | 0 | 0 | 51 |
| Look | 22 | 0 | 0 | 0 | 0 | 22 |
| Portrait tool | 21 | 0 | 0 | 0 | 0 | 21 |
| Setting | 34 | 0 | 0 | 0 | 0 | 34 |
| Comparison | 20 | 0 | 0 | 0 | 0 | 20 |

## Fail (4)

- **N13 Noise profile in merged RAW** (build 47e256f, 2026-12-21 17:06): Merged DNG PC_20261221_165923_676.dng. No RAW merge line in the log. NoiseProfile tag in main IFD: True. *Noise comparison against one frame still needs a viewer. [phone thermal status 1]*
- **N14 Keep RAW bursts** (build 47e256f, 2026-12-21 17:06): No kept burst frames. Log:  *Check the preset and the capture. [phone thermal status 1]*
- **R07 Thirty captures in a row** (build 47e256f, 2026-12-21 17:07): 15 presses, 10 photos saved, alive=False.  *[phone thermal status 1]*
- **F04 Smart merge time** (build 47e256f, 2026-12-21 16:57): Normal Smart merge ran out of memory in StackTone.apply twice in a row (16:49:58 and 16:52:48), each time saving one frame. *Real app bug, reproducible; fix 6ce5585 (in-place planes, weights freed) pending install and retest.*

## Partial (10)

- **S02 Installed APK hash equals the extract** (build 47e256f, 2026-12-21 16:47): Installed APK sha256 577cfd4b131e equals the file the phone downloaded from the CI release. *Comparison with the apkSha256 inside an Extract file is still to do. [phone thermal status 2, throttled: timings are pessimistic]*
- **S03 First launch and permissions** (build 2db4fd9, 2026-12-21): App launched and the camera ran without a crash. *Permissions were already granted, so the first-run prompts were not exercised.*
- **N07 Burst formats probe** (build c0aff3e, 2026-12-21): P010, YUV and RAW: 8 of 8 frames at 4080x3060, 21.0, 21.1 and 23.9 fps, noise profile in every format. *First run only; the second run for repeatability is still to do.*
- **N09 Capture read-back and XMP** (build 47e256f, 2026-12-21 16:57): Read-back log line for every shot (as planned). Both pulled plain JPEGs carry the pcc XMP block (PresetId, ActualLens, Differences). *Ultra HDR file left untouched is not verified: neither photo had a gain map (the lens comes first, standard JPEG).*
- **N25 arm64-only build** (build 47e256f, 2026-12-21 17:07): No missing-library error after the camera, merges, RAW and super-resolution ran. *ML Kit faces and LiteRT AI not exercised in the batch. [phone thermal status 1]*
- **N26 Error log after the batch** (build 47e256f, 2026-12-21 17:07): errors.log: 8x ERROR [CameraEngine] Adaptive detail not applied; 2x ERROR [Stack] Merge out of memory; 1x ERROR [CameraEngine] Zoom not applied *Judge after the full batch. [phone thermal status 1]*
- **N27 RAW from all four lenses (after the lens-lock fix)** (build 47e256f, 2026-12-21 16:58): DNG focal lengths: 0.6x = 2.2 mm, 1x = 6.3 mm, 3x = 6.3 mm, 5x = 18.6 mm. *Expect four different lenses (about 2.2, 6.3, 9, 15 mm). [phone thermal status 2, throttled: timings are pessimistic]*
- **C03 Lens lock follows the zoom** (build 47e256f, 2026-12-21 16:58): Lens lock per zoom pill: 0.6x = 2.2 mm, 1x = 6.3 mm, 3x = 6.3 mm, 5x = 18.6 mm. *[phone thermal status 2, throttled: timings are pessimistic]*
- **C04 Ultra HDR per lens** (build c0aff3e, 2026-12-21): On screen: the 1x lens cannot save Ultra HDR; the lens comes first, so the photo is a standard JPEG. *Other lenses and the gain map itself were not checked.*
- **M01 Smart photo** (build 2db4fd9, 2026-12-21): Smart merge of 4 frames saved a photo with super-resolution on; no out-of-memory. *Normal Smart (switch off), quality and handheld not yet compared.*
