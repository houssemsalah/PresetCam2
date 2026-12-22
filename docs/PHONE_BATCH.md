# Phone batch: everything that still needs a real phone

One session covers every item in docs/FIX_PLAN.md that the emulator cannot check. Run it on the
Samsung Remote Test Lab Galaxy S25 Ultra (connect with its `rdb` tool first) or on your own phone on USB.

```bash
tools/device-tests/run-phone-batch.sh <folder with app-debug.apk and app-debug-androidTest.apk> [serial]
tools/device-tests/run-phone-batch.sh <folder> [serial] --auto-only   # part 1 only, no taps needed
```

The APKs are the CI artifact `presetcam-apks` of the commit under test. The results go to
`device-out/<date>/`, with `summary.md` giving one row per item: PASS, FAIL or NEEDS-EYES.

## Part 1: automatic (about 12 minutes, no taps)

| Item | How it runs | Pass when |
|---|---|---|
| Editor GPU engine on a real GPU | `DevelopGpuCheckTest` | `- ok:` in develop-gpu/summary.md. A FAIL there carries the full diagnosis (variants, analysis probe, tone values) |
| R20, R24, R3, R4 timing, R7, R23, R9, R11, R1, R5, R6 | `HardwareCheckTest` (every check; one row each from hardware/summary.md) | each row PASS |

## Part 2: a few taps (about 15 minutes, most of it the 10-minute recording)

The script asks for each step, then reads the app's own log lines.

| Item | What you do | What the script reads | Pass when |
|---|---|---|---|
| R4 item 4: slowest shutter as the AE frame rate | Settings > Slowest auto shutter > 1/30 s; Daily; dim corner; 3 photos | `Slowest shutter 1/N s: auto exposure frame rate L-U fps` and the `Read-back` lines | the line is there. NEEDS-EYES: the read-back exposure times are ≤ the limit (the camera honoured the range) |
| F02 shutter lag | slowest shutter back to *Camera decides*; Daily; 10 quick taps | `Photo …: frames in N ms` | every N ≤ 300 ms |
| F03 shot to shot | (the same 10 taps) | `Saved …` lines | 10 photos saved for 10 taps |
| R21 face retouch speed | *Selfie beauty*; 2 selfies at arm's length | `Retouch: N face(s) found…` and `Photo …: finished in N ms` | retouch ran and finish ≤ 3000 ms |
| R18 long recording | *Video 4K30*; record, phone still, stop after 10:00 | `Recording started by…`, `Recording stop requested by…`, `Recording saved … after N s` | saved, N ≥ 595 s, the stop came from you |
| R17 heat guard | (during the same recording) | `Power level A -> B (…): thermal=T …` | no level change at thermal status 0 |

Type `s` and Enter to skip a step. Each step's log is kept as `<step>.log`.

## Stays manual: judged by eye

The script pulls the session's photos into `photos/` and lists them as NEEDS-EYES.

1. **R4 item 4 exposure.** In `r4-readback.txt`, the exposure time of each of the 3 photos must be
   1/30 s or faster.
2. **Looks (R13, R16 re-measure, R23).** Take the same scene with Natural, Warm film, Teal & orange,
   Tungsten cinema and Golden at 100%, with a face in frame. Check that:
   - each look is clearly itself;
   - skin keeps its colour under every look (no green, grey or orange cast), and the darkest skin
     too if a darker-skinned person is in the photo;
   - highlights don't clip into flat white.
3. **5x colour note (R16).** Take a 5x photo next to a 1x photo of the same scene. Check that 5x is
   not visibly darker or more saturated.
4. **Portrait tools.** Open a selfie in the editor and use Portrait > Smooth, Eyes, Eye size, Slim
   and Face light at full strength, then at half. Check that:
   - no halo or seam shows at the face edge;
   - pores stay visible at half strength.
5. **Editor sliders on the GPU.** On a landscape, move Highlights −100, Shadows +100, Clarity +100
   and Dehaze +100. Check that:
   - the preview updates at once (GPU), not after a pause (CPU fallback);
   - no light rim shows along a dark edge against a bright sky.
6. **Heat (R17).** Feel the phone after the 10-minute recording. The app's heat warning should only
   have appeared if the phone was really hot.

Steps the PC can't automate and that need a person in the scene (M04, M05, N03, N08 in
docs/FIX_PLAN.md) stay as listed there.
