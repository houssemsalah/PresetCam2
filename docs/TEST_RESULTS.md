# Test results

Generated from `docs/test-cases.csv` by `tools/testcases/Build-Report.ps1`. Record a result with
`tools/testcases/Set-Result.ps1`. Details of every case (description, steps, expected result) are in the CSV.

Total: 254 cases. Pass 4, Fail 3, Partial 7, Blocked 0, Not run 240.

| Area | Cases | Pass | Fail | Partial | Blocked | Not run |
|---|---:|---:|---:|---:|---:|---:|
| Setup | 5 | 1 | 0 | 2 | 0 | 2 |
| Changes of this session | 27 | 1 | 1 | 3 | 0 | 22 |
| Photo capture | 19 | 2 | 1 | 1 | 0 | 15 |
| Multi-frame | 8 | 0 | 0 | 1 | 0 | 7 |
| Video | 10 | 0 | 0 | 0 | 0 | 10 |
| Editor | 13 | 0 | 0 | 0 | 0 | 13 |
| Camera Lab and data | 8 | 0 | 0 | 0 | 0 | 8 |
| Reliability | 7 | 0 | 0 | 0 | 0 | 7 |
| Performance | 9 | 0 | 1 | 0 | 0 | 8 |
| Preset | 51 | 0 | 0 | 0 | 0 | 51 |
| Look | 22 | 0 | 0 | 0 | 0 | 22 |
| Portrait tool | 21 | 0 | 0 | 0 | 0 | 21 |
| Setting | 34 | 0 | 0 | 0 | 0 | 34 |
| Comparison | 20 | 0 | 0 | 0 | 0 | 20 |

## Fail (3)

- **N09 Capture read-back and XMP** (build 47e256f, 2026-12-21 16:53): No Read-back log line after the shot. *[phone thermal status 2, throttled: timings are pessimistic]*
- **C03 Lens lock follows the zoom** (build c0aff3e, 2026-12-21): Daylight RAW preset (1x lens locked): DNG focal length 2.2 mm at 0.6, 6.3 mm at 1, 3 and 5. *The 3x and 5x DNGs come from the main sensor although the pills say lens. Needs the lens-lock fix.*
- **F04 Smart merge time** (build 47e256f, 2026-12-21 16:54): Normal Smart merge ran out of memory in the finishing step (StackTone.apply, 50 MB allocation at the 512 MB heap limit) and saved only one frame. *Real app bug, also seen 4 times in the older logs. Fix committed: the merge sums become the colour planes in place and the weights are freed (about 200 MB less at the peak). Retest after the next install.*

## Partial (7)

- **S02 Installed APK hash equals the extract** (build 47e256f, 2026-12-21 16:47): Installed APK sha256 577cfd4b131e equals the file the phone downloaded from the CI release. *Comparison with the apkSha256 inside an Extract file is still to do. [phone thermal status 2, throttled: timings are pessimistic]*
- **S03 First launch and permissions** (build 2db4fd9, 2026-12-21): App launched and the camera ran without a crash. *Permissions were already granted, so the first-run prompts were not exercised.*
- **N07 Burst formats probe** (build c0aff3e, 2026-12-21): P010, YUV and RAW: 8 of 8 frames at 4080x3060, 21.0, 21.1 and 23.9 fps, noise profile in every format. *First run only; the second run for repeatability is still to do.*
- **N25 arm64-only build** (build 2db4fd9, 2026-12-21): Camera, merges, RAW, GPU looks and the editor ran; APK is 147 MB (was 282 MB). *ML Kit faces and LiteRT AI were not exercised yet.*
- **N26 Error log after the batch** (build 47e256f, 2026-12-21 16:53): errors.log now: 8x ERROR [CameraEngine] Adaptive detail not applied; 2x ERROR [Stack] Merge out of memory *Re-read after the whole batch. [phone thermal status 2, throttled: timings are pessimistic]*
- **C04 Ultra HDR per lens** (build c0aff3e, 2026-12-21): On screen: the 1x lens cannot save Ultra HDR; the lens comes first, so the photo is a standard JPEG. *Other lenses and the gain map itself were not checked.*
- **M01 Smart photo** (build 2db4fd9, 2026-12-21): Smart merge of 4 frames saved a photo with super-resolution on; no out-of-memory. *Normal Smart (switch off), quality and handheld not yet compared.*
