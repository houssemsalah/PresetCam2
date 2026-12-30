# Lens choice at 3x (IQ2) and ultra-wide focus (IQ6)

Image-quality baseline 1.23.24 (phone run 20261225_202200, S25 Ultra SM-S938B): IQ2 "3x sometimes
uses the main lens (1.4 MP crop)", IQ6 "0.6x ultra-wide out of focus". Both were release blockers.

## IQ2: why 3x came from the main sensor

The S25 Ultra's logical back camera (id 0) sits over four physical lenses: 2 (0.6x, 2.2 mm),
5 (1x, 6.3 mm), 6 (2.74x, 7.9 mm) and 7 (5.06x, 18.6 mm). Only lens 2 lists JPEG_R (Ultra HDR) in
its own stream formats (device-profiles/SM-S938B_android17.json).

Two paths left the 3x framing to the logical camera, which served it from a crop of lens 5:

1. **Ultra HDR released the lens lock.** `ExposurePlanner.resolveLens` gave the lock up for a
   FOLLOW_SETTING preset when the locked lens could not save the camera's own Ultra HDR and the
   Ultra HDR priority was ULTRA_HDR (the default). At 3x the log shows
   `Bound PHOTO ... lens=auto uhdr=true ... zoom=2.7408164` and the planner warned
   `LensUnlockedForUltraHdr`. The HAL then served 2.74x from the main sensor: CAM-ZOOM-04 saved
   EXIF FocalLength 6.3 mm, 1.4 MP of real pixels stretched to 25 MP (baseline: Q 0.11, 38.7 dB).
   The same case did it on 1.22.1 and 1.23.2 (`Read-back Daily: as planned (zoom 2.83x of
   2.7408164x ...)` with `uhdr=true`).
2. **A zoomable vendor extension.** Portrait 3x (BOKEH) runs on the logical camera, which can't be
   locked: `Bound PHOTO ext=BOKEH ... lens=auto ... zoom=2.7408164`, saved with EXIF 6.3 mm
   (PRE-SHOT-03, and the same on runs 01:29, 19:19 and 20:22 on Dec 25).

The read-back did not catch it: it compared lenses only when the plan locked one, and its zoom
check reads the 35 mm-equivalent focal length, which a main-sensor crop at 2.74x matches (2.83x of
2.74x is inside the 15% tolerance). The live active-lens id is also no witness for a locked
session: the engine reports the locked id itself (`activeLens = boundKey?.lockedLensId ?: ...`).

### Change

- `LensMap.logicalCameraServes(lens)`: true only for the 1x lens and wider, the lenses the logical
  camera is certain to use for their own framing. Past 1x the switch to a tele is the HAL's
  decision (alignment margin, light, focus distance) and, on this phone, it did not switch at 2.74x.
- `resolveLens`: Ultra HDR priority may release the lock only where `logicalCameraServes` holds.
  3x and 5x always keep their lock; their photos still get Lumora's highlight gain map
  (`CameraEngine` adds it to single photos when `tags.ultraHdr` is on and the session has no
  camera Ultra HDR; merges add it in `StackProcessor`), so nothing is lost by keeping the lens.
  The warning says so (`UltraHdrNotOnLens`), and the Settings text no longer promises that the
  camera may use another sensor.
- `resolveExtension`: a zoomable extension is dropped where the lens of that framing is not one
  the logical camera serves (`ExtensionDroppedForZoom`). Portrait 3x takes the real tele without the
  vendor blur; Portrait at 2x (a main-sensor crop whatever runs it) keeps Bokeh.
- `ExposurePlan.opticalLens`: the lens that should take the photo at any zoom
  (`LensMap.servingLens`: the lens of a lens stop, the lens a crop zoom is cut from), carried into
  `PlannedCapture`. The read-back now compares the saved photo's lens with it, locked or not.
- The saved file names its own sensor: `LensMap.lensByFocalLength` matches EXIF FocalLength
  (6.3 mm main, 7.9 mm tele, ...) to a lens, ahead of the live report.
- Read-back wording: a close-up hand-over (the focus enhancer released the lock because the
  subject is nearer than the tele's 40 cm) is told as a fact, "Close-up: the subject was nearer than
  the 3x lens can focus, so the 1x lens took this photo, cropped to the same framing"; any other
  sensor change is a fault, "Saved differently from the preset: Taken with the 1x lens (a crop)
  instead of the 3x lens". Both are in the photo's note and its XMP (`OpticalLens`, `CloseUp`,
  `ActualLens`).
- Honest size: `LensMap.likelySource` is what Hi-Res is judged on. An unlocked framing past 1x
  (close-up, auto lens switching) assumes the 1x lens, so a 2.74x crop of it is a digital crop and
  is never "super-resolved" to 25 MP.

### Rejected

- **Raise the zoom ratio until the HAL switches** (e.g. ask 3.0x for the 2.74x stop): changes the
  framing the preset asked for and still leaves the switch to the HAL's light and focus rules.
- **Keep Ultra HDR first and accept the crop**: the reviewer scores the crop 2.0 against 4.5 for the
  tele; a gain map does not pay for 1/6 of the pixels.
- **Keep Bokeh at 3x**: the vendor blur on a 1.4 MP crop is the worst of both. A Lumora lens blur on
  the tele photo is a separate follow-up (the editor's lens blur exists; running it at capture needs
  its own review).
- **Downscale a close-up crop to its real pixel count**: Samsung's own camera saves 12 MP for the
  same hand-over; the note and XMP say it is a crop, and Hi-Res is off for it.

## IQ6: why the 0.6x photo was out of focus

PRE-SHOT-11 (Architecture 0.6x, RAW+JPEG, autofocus) on 1.23.24: the whole frame is evenly soft
(Laplacian variance 78-88 in the centre, top, bottom and left 512 px tiles), not a corner or depth
problem. The log:

```
20:27:53.213 Bound PHOTO ext=NONE fmt=RAW_JPEG ... lens=2 ... zoom=0.5986394
20:27:53.744 First frame 539 ms after bind
20:27:54.308 Capture RAW_JPEG uhdr=false gpu=false mirror=false
```

The shutter came 564 ms after the ultra-wide's first frame, and nothing waited for focus: without
"Focus before each photo" the engine took the picture whatever the AF state. The ultra-wide focuses
from 5 cm (20 dioptres), so a lens caught at the start of its first passive scan is far from a
building. The same preset on the earlier Dec 25 runs fired 711 ms (03:21 run) and 1109 ms
(01:29 run) after the first frame and is sharp (centre variance 713 and 801 on the same scene).
19:19 fired at 563 ms. The focus mode (CONTINUOUS_PICTURE), the lock to lens 2 and the focus
distance range are right; the timing was luck.

### Change

- `FocusReadiness` (domain, pure): fed every preview frame with AF mode, AF state, LENS_STATE and
  the lens; reset on every bind, lens change and AF-mode change. Continuous AF is settled on
  PASSIVE_FOCUSED / PASSIVE_UNFOCUSED / *_LOCKED with the lens still; ACTIVE_SCAN, PASSIVE_SCAN or a
  moving lens are never settled; INACTIVE counts only after 30 still frames (about 1 s, longer than
  the 564 ms that failed), so a HAL that reports INACTIVE before its first scan can't pass.
  Manual focus waits for the lens to stop. A camera that reports no AF state is not held.
- `CameraEngine.awaitFocusReady`: when focus-first is off, the photo waits up to 700 ms for the
  gate; still not settled, one centre focus scan (the focus-first path, 1.2 s cap) decides. A
  settled camera costs nothing. Skipped for manual focus, a tap lock, and the later frames of a
  hold-burst (they keep their pace). The locked lens's own physical result is read where the HAL
  gives one (API 31+).
- Each photo logs `Focus gate: ...` with the AF mode, state, lens and frame count, and the stage
  line shows `focus wait N ms`, so the phone run shows what the gate saw.

### Rejected

- **Always run a focus scan before the photo** (turn focus-first on): costs 300-1200 ms on every
  shot, including ones taken with a settled lens; stock cameras don't.
- **A fixed delay after a lens switch**: either too short for a slow scan or wasted on a fast one.
- **Hyperfocal on the ultra-wide**: right for some scenes, wrong for anything near; the preset asks
  for autofocus.

## Tests that fail on the old code

- `S25UltraLensChoiceTest` (lenses built from the phone's own characteristics): 3x locks lens 6
  (old: lens null, `LensUnlockedForUltraHdr`); Portrait 3x drops Bokeh and locks lens 6 (old: BOKEH
  on the logical camera); an unlocked or crop-zoom photo from the main sensor gives a visible note
  (old: nothing); Hi-Res judges an unlocked 3x as a crop of the 1x lens (old: as the tele); the
  file's focal length names its lens.
- `ExposurePlannerHardwareTest`, `ExposurePlannerTest`: the old "unlock for Ultra HDR at 3x" and
  "Bokeh at 3x" expectations are reversed.
- `FocusReadinessTest`: the PRE-SHOT-11 sequence (INACTIVE then a scan with the lens moving) holds
  the shutter until the lens settles; INACTIVE for 17 frames (564 ms) is not settled. Before the
  gate the shutter had no notion of a scan at all.
- `LensChecksTest` (the phone self-test's checks): CAM-ZOOM-04's 1.23.24 facts (planned lens 6,
  file 6.3 mm) fail through the case as the phone runs it, where the old verdict passed; the tele's
  own file passes; the close-up hand-over is only noted; CAM-UWFOCUS-01 fails a soft first photo and
  passes a held shutter.

## Phone self-test: what each run now checks and records (IQ2, IQ6)

The 1.23.24 self-test passed CAM-ZOOM-04 (3x from a 1.4 MP crop of the main sensor) and PRE-SHOT-11
(0.6x mid-scan): it reported the live lens id, which a locked session sets to the locked lens
itself, and it waited 900 ms before every shot, longer than the 564 ms that failed. Both bars need
the real lenses, so the self-test now measures them (`domain/selftest/LensChecks.kt`, `LensChecksTest`).

- **Every photo** carries a `LensCheck` from the camera's read-back: the lens the plan wanted
  (`opticalLens`, locked or not), the lens the saved file's EXIF FocalLength names, that focal
  length, the close-up flag, the focus wait and the focus gate's own log line. A photo from another
  sensor than planned fails P1 ("Taken with the 1x lens (a crop) instead of the 3x lens (file focal
  length 6.3 mm)"); the close-up hand-over (subject nearer than the tele's 40 cm) is only noted, as
  the camera must do it; a file with no focal length is reported, not passed silently. Metrics
  `lens_as_planned`, `focal_length_mm`, `focus_wait_ms`. The photo self-test's report line gains
  "file 7.9 mm, lens 6 as planned, focus wait 0 ms" (or "INSTEAD OF lens 6"). The report's lens id is
  now the file's lens, no longer the live id.
- **CAM-UWFOCUS-01 (new, P1)**: a photo at 1x, then switch to 0.6x and press at once (no settle
  wait: as soon as the camera reports ready), then a second 0.6x photo 2 s later on the same lens.
  The first must keep at least 80% of the settled photo's sharpness (the self-test's own
  `PixelStats.sharpness` on the 1024 px copy). Both photos are kept in the run folder, the first
  also judged as any photo (lens, time to save). Measured on the phone's own 0.6x files with that
  same function: PRE-SHOT-11 of the 20:22 run (the soft one) **3.25**, the same preset on the two
  earlier Dec 25 runs **11.22 and 8.01** (ratios 0.29 and 0.41, both fail the 0.8 bar); CAM-ZOOM-01
  0.6x across four runs and times of day 6.48 to 7.73 (worst pair 0.84), so scene and light changes
  between runs stay above the bar, and two photos seconds apart much more so.

### What the phone run must show

1. CAM-ZOOM-04 (3x Photo), PRE-SHOT-03 (Portrait 3x), CAM-RAWZ-01 (RAW HDR 3x): PASS with
   `lens_as_planned` 1, `focal_length_mm` 7.9 (lens 6), 4000x3000 pixels; no "Taken with the 1x lens"
   problem in normal light at 1 m or more.
2. CAM-ZOOM-05 (5x): `focal_length_mm` 18.6 (lens 7).
3. CAM-UWFOCUS-01: PASS, `first_to_settled` at least 0.8 (expected 0.9 or more), the focus gate line
   `Focus gate: lens settled after N ms (...)` on the first photo with N above 0 (proof that the
   gate held the shutter), and `first_focus_wait_ms` under 700 + 1200 ms.
4. Every 1x photo on a settled camera: `focus_wait_ms` 0 (the gate costs nothing there) and shutter
   lag unchanged against 1.23.29.

## Only the phone can confirm

- 3x Photo / Portrait 3x / RAW HDR 3x saved with EXIF FocalLength 7.9 mm and 4000x3000 pixels;
  no "Taken with the 1x lens" note in normal light at 1 m or more.
- A close-up at 3x (under 40 cm) shows the close-up note, and the photo is not 25 MP.
- 0.6x right after switching lens: sharp at 100% (Architecture, Photo, Pro); the log line
  `Focus gate:` shows the wait and the AF state; shutter lag on a settled camera unchanged.
