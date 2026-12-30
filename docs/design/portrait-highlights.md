# Portrait highlight protection (IQ11 part 2, C4)

Target: Galaxy S25 Ultra, One UI 9, Android 17, front camera, Portrait (Bokeh extension).

## What went wrong

PRE-SHOT-21 (front Portrait, preset Selfie portrait, look Natural) has 15.3% of the frame at 255:
the white wall behind his head and shoulder is flat white, with a hard edge against the hair.
The face itself is fine (median about 120, 0.03% clipped).

| Shot (same room, seconds apart) | Mode | ISO | Shutter | Frame at 255 |
|---|---|---|---|---|
| PRE-SHOT-18 | Photo | 516 | 1/30 s | 0.0% |
| PRE-SHOT-20 | Photo | about 600 | 1/30 s | 0.1% |
| PRE-SHOT-21 | Portrait (Bokeh) | 800 | 1/30 s | 15.3% |

Same shutter, about 0.4 EV more gain: the Bokeh extension's own meter weights the face and lets
a large bright background go. Two things in Lumora let that through:

1. Highlight priority (B-14) only ran for NIGHT presets without a vendor extension
   (`HighlightPriority.appliesTo`), and only while the histogram overlay was on, because the
   viewfinder histogram was sampled only for the overlay.
2. Vendor photos get no finishing (`FinishSettings.forCapture` returns NONE for vendor modes), so
   nothing after the capture rolls highlights off. Clipped data can't be brought back anyway.

The S25 Ultra probe (`device-profiles/SM-S938B_android17.json`) lists
`android.control.aeExposureCompensation` among the BOKEH extension's capture request keys on
both front cameras (ids 1 and 3), so the extension session accepts exposure compensation.

Sheet: `gate-1.24.0/iq11-portrait/clipping-portrait-vs-photo.jpg` (cyan = blown).

## Options

1. **Highlight rolloff on the vendor JPEG only.** Cheap, but the wall is already 255 in the file:
   a curve can only turn flat white into flat light grey. Rejected: it can't fix clipping.
2. **Own capture plus Lumora's own depth blur.** Full control of exposure and HDR, but it replaces
   Samsung's segmentation and face rendering with ours for one exposure problem. Far larger risk
   to the portrait look than the bug warrants. Rejected for this item.
3. **Expose for the highlights, develop the middle tones back (chosen).** Run highlight priority
   for Portrait with its own profile, so the extension is told to take the photo up to ⅔ EV
   darker while a large share of the frame clips. Then develop the saved photo with a tone curve
   that gives shadows and middle tones the full gain back (the face lands where it was) and eases
   everything above linear 0.5 into the top of the range. This is what a raw shooter does in
   Lightroom (expose right up to clipping, then lift shadows and pull highlights), and what the
   iPhone and Samsung pipelines do with their own HDR. The extension's depth blur and face
   rendering are untouched: Lumora only changes the exposure it asks for and a global tone curve.

## Design

`HighlightPriority.Profile` holds the thresholds; `profileFor(plan)` picks one.

| | Night (unchanged) | Portrait (new) |
|---|---|---|
| Applies to | photo, auto exposure, NIGHT category, no extension, no tripod, no HDR merge | photo, auto exposure, Bokeh extension |
| Steps down when clipped share is | 0.4% to 15%, on a dark field | 2% or more (the viewfinder's own clipping warning), any field |
| Comes back up when | clipped share under 0.08% | the frame would clip under 0.4% even a third brighter |
| Furthest | -2 EV | -⅔ EV (the measured gap was 0.42 EV) |

The Portrait return rule looks a third of a stop ahead (histogram above level 228, which reaches
250 a third brighter), so a wall that sits just under white after the step doesn't pull exposure
back up and clip again: no pumping.

The viewfinder histogram is now sampled whenever highlight priority applies, shown or not
(`CameraScreen`), at the same rate and size as the overlay (72x96 pixels, twice a second, slowed
by the power plan). This also closes the night gap: B-14 used to do nothing unless the histogram
overlay was on.

At the shutter the engine reads the compensation the camera really runs, minus the preset's own
(`appliedHighlightThirds`). For a vendor photo that bias goes to the finishing pass as
`restoreThirds`, which is the only step a vendor photo gets. When the session can't take
compensation the engine logs it and the bias is 0, so a photo that wasn't taken darker is never
brightened.

`ExposureRestore` (per channel, in linear light, g = 2^(-bias/3)):

- below `KNEE_OUT / g`: y = g x (full gain back);
- above: a rational shoulder from linear 0.5 to 1.0, with slope g where it meets the straight part
  and 1.0 still at 1.0.

With -⅔ EV: face levels come back within 1.5 levels; light at the old clipping point lands near
234, 1.2x near 243, 1.5x near 253; a white top that was at 237 comes out near 225. The per-channel
curve fades near-white colours slightly toward white, as a film shoulder does.

Sheet: `gate-1.24.0/iq11-portrait/develop-roundtrip-and-wall.jpg`: PRE-SHOT-20 taken ⅔ EV darker
and developed (mean difference 4.5 levels, mostly in the near-whites) and a wall ramp from 0.4x to
1.6x of the clipping point, before and after.

## Tests

- `HighlightPriorityTest`: front Portrait gets the Portrait profile and night keeps its own; a
  wall blown on 15% of the frame steps Portrait down to -⅔ EV and the night rule ignores it; the
  look-ahead holds the bias while the wall would clip a third brighter and gives it back when the
  wall leaves; 1.2% clipping (a lamp, a window corner) changes nothing. Three of the four fail on
  the old code (no profile, no step, no hold).
- `ExposureRestoreTest`: face levels round-trip, the old clipping range lands in order below white,
  a white top stays bright, the curve is smooth and monotonic, a vendor photo gets only the develop
  step and only with a bias, and the finishing pass develops a synthetic face-and-wall frame.

## To check on the phone (S25 Ultra)

Repeat PRE-SHOT-21: the log should show `Highlight priority: -0.3 EV` then `-0.7 EV`, then
`vendor photo taken -0.7 EV, developed back`; the Portrait EXIF should read about ISO 500 at
1/30 s instead of 800; the wall should keep its shading with no flat white patch, and the face
should match the Photo-mode selfie of the same room. If the log says compensation isn't supported
here, the extension ignored the key and this needs the own-capture route (option 2).
