# Single-frame capture noise (IQ8, review C3)

## Problem

Pro 1x single frames at ISO 290-360 (PRE-SHOT-02, 09, 10; RAW + JPEG presets) came out with
2.7-2.9 levels of luma grain (NoiseEstimate) and 3.6-3.9 measured on flat walls. Samsung's own
high-quality Pro 1x frame of the same room at ISO 1816 (PRE-SHOT-16) reads 1.1 on a flat wall,
and our own 25 MP Pro frames at ISO 1600-1900 read 0.4-1.0. The cleanest sensor (1x, RAW noise
over signal 0.065-0.075, against 0.093 at 0.6x and 0.136 at 2x) gave the noisiest JPEG.

## Root cause (from the run's data)

- The ISO-adaptive detail tuner (DetailTuner) sets NOISE_REDUCTION_MODE for the viewfinder:
  ISO up to 200 gets Minimal, up to 800 Fast, above that High quality. It is set through
  Camera2CameraControl, so it reaches every request, the still capture included. Camera2's own
  still template asks for High quality; we overrode it.
- ISO 290-360 is the Fast band, so those stills were taken with the viewfinder's fast noise
  reduction. ISO 1600+ is the High quality band, so those were clean. That matches the table
  exactly: 2.70-2.91 at Fast, 0.36-1.04 at High quality.
- The finishing pass (CaptureFinish) then only sharpened the photo (colour noise reduction only
  above chroma 1.8), so it made the grain slightly worse (3.9 to 4.2 on the wall).
- Not provable without a phone: whether the RAW stream configuration also lowers the ISP's
  noise reduction for the JPEG. The fix below does not depend on it.

## Options

1. **Ask the ISP for High quality on the still only.** Cheapest and closest to Samsung's own
   result, since the phone's noise reduction sees the sensor data before demosaicing. But it
   cannot be checked off the phone, some RAW + JPEG configurations may still deliver a
   fast-processed JPEG, and a user who picks Fast or Minimal gets no help.
2. **App-side luma noise reduction in the finishing pass.** Works on every phone and every
   path, measured per photo, but costs time and sees only the JPEG.
3. **Both** (chosen). The ISP fix removes the cause for most shots; the app pass is a safety
   net that runs only when the finished photo still measures noisy, so a clean photo is never
   touched and the cost is paid only when it buys something.

## What was built

- `DetailTuner.stillNoiseReduction`: High quality when the camera lists it. CameraEngine holds
  the viewfinder tuner during the still (`stillHold`), adds the option around the capture with
  the existing request-override mechanism and restores the viewfinder's own setting after.
- `FinishSettings.lumaNoise`: on for single frames unless the user chose Minimal ("keeps fine
  detail and grain on every shot"); off for merges (they averaged the grain), the original look
  and vendor modes.
- `CaptureDenoise`: the editor's wavelet noise reduction (scale by scale Wiener gains against
  the photo's own noise profile, inter-scale edge guard), luma only, run band by band over the
  full photo with one shared profile, so no band edge can show (tested: bit-identical across
  thread counts, no step at band edges). Strength follows the measured noise: none up to 1.6
  levels, 0.4 at 2.8, at most 0.5.
- **Profile guard** (`CaptureDenoise.capped`): a brightness band reading more than 1.8 times
  the median band is brought down. On PRE-SHOT-10 the brightest band read 5.0 against a 2.0
  median: the curtain and window, texture read as noise. The editor keeps the raw reading
  because its user sees the result; this pass runs unseen and must not guess high.
- **Oriented detail** (`OrientedDetail`): what noise reduction removed is averaged along the
  texture's own direction (structure tensor of the photo before noise reduction, nine samples)
  and added back in proportion to coherence (0.3 to 0.7). Grain has no direction and cancels;
  cloth weave, wood grain and curtain threads add up and come back. A wall keeps its cleaning.
  Without it, the weave of the shirt in PRE-SHOT-02 (stripes about 2.4 noise deviations strong)
  was flattened, as any energy-based filter must.
- **Texture give-back** (`OrientedDetail.textureMap`): carpet, stone and gravel have no one
  direction, and the wavelet filter, judging each spot alone, cleaned the spots where their
  contrast dipped: smooth blotches in the carpet of PRE-SHOT-09. Texture is found in the photo
  before noise reduction, in a band of about 1 to 4 px that grain mostly drops out of (on
  PRE-SHOT-09 the wall reads 0.07 noise variances there, the carpet 2 to 3.5, so the two never
  overlap). The map is opened (radius 12) so a lone line or speck on a wall does not count, and
  closed (radius 10) so a gap inside texture is filled without spreading onto the wall next to
  it. Inside texture half of the rest of what was removed comes back, evenly. Grain is hidden
  there by the texture itself. Two other masks were tried and dropped: the cleaned photo's own
  detail energy (the blotches read as less textured, so it gave back least where it was needed:
  the test's median rose only 0.70 to 0.73), and a lower threshold on it (walls regrained, flat
  grain 1.4 to 2.9).
- **Sharpening after noise reduction** keeps its coring at the photo's original grain
  (2 × noise before): the few outliers noise reduction leaves are of that size, and sharpening
  cored at the new, lower level drew them back as dark specks (door in PRE-SHOT-10). The gain
  still follows the cleaned photo, which brings back texture.

## Results on his shots (desktop, 4 threads)

| Shot | Flat-wall grain before | After | Texture kept | Time before | After |
|---|---|---|---|---|---|
| PRE-SHOT-10 Pro 1x | 3.91 | 1.35 | 112% | 1.0-1.5 s | 5.2 s |
| PRE-SHOT-02 Pro 1x | 3.59 | 1.34 | 113% | | 5.1 s |
| PRE-SHOT-09 Pro 1x | 3.68 | 1.26 | 111% | | 5.6 s |
| PRE-SHOT-11 Pro 0.6x (clean, 0.77) | | untouched | | 1.0 s | 1.0 s |
| PRE-SHOT-45 Pro 5x (clean, 0.94) | | untouched | | 1.4 s | 1.4 s |

Samsung's HQ frame reads 1.1. Strength 0.25 left 1.7-1.9 with visible mottling; 0.55 left
0.98 but began to look waxy, so 0.4 at the reference noise was chosen.

Times are the first run in a fresh JVM; warm, PRE-SHOT-09 takes 0.7 s without the pass and
3.9 s with it. Cost: about +3 s on a noisy single frame on this 4-core desktop (wavelet pass,
profile, direction and texture steps), none on a clean one. It runs after the photo is saved
and does not hold the shutter. Once the ISP fix reaches the still, most frames should measure
clean and skip the pass.

## Tests (fail on the old code)

`CaptureDenoiseTest`, on a synthetic scene (flat wall, low-contrast weave, hard edges) with
phone-like grain (correlated so its fine-scale reading is 0.75 of its deviation, as on his
frames):

- grainy single frame: flat grain 3.7 to under 1.5 (now 0.7); the old pass left 3.7+;
- weave kept over 90% (now 102%; 89% without oriented detail), closer to the true cloth than
  the grainy photo, edges keep over 95% of their contrast;
- carpet-like texture with no direction (random field, about 4 px, 2.5 noise deviations):
  16 px blocks keep a median over 80% of their texture (now 86%), one block in twenty over 65%
  (now 71%), the worst over 50% (now 60%); without the give-back 70%, 45% and 27%;
- a clean photo is byte-identical to the old finishing pass;
- Minimal and merged shots get no luma noise reduction;
- strength mapping is monotonic and capped; coring after noise reduction is 2 × the grain
  before; bands join without seams and threads do not change the result.

`DetailTunerTest`: stills ask for High quality when listed, nothing otherwise.

## Only the phone can check

- Whether High quality reaches the still on the S25 Ultra (CaptureResult NOISE_REDUCTION_MODE
  in the capture log), and whether preview frame rate dips during the shot.
- Whether a RAW + JPEG still is still processed fast by the ISP; the app pass covers it either way.
- Time added on a noisy frame on the phone's 8 cores (logged by CaptureFinisher; it runs after
  saving, so it never holds the next shot).
