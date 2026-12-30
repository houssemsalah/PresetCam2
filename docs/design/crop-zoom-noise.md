# Crop-zoom grain and the soft 0.6x RAW frame (review C2)

Review C2 named two shots from the 1.23.26 run:

- **PRE-SHOT-11** (Architecture 0.6x, RAW + JPEG) was called over-denoised.
- **PRE-SHOT-15** (Concert 2x, RAW + JPEG) showed "worm" grain at 100%.

The review guessed one cause for both: denoise strength not tied to the measured noise. The data shows two different causes, and neither one is that.

## What the data shows

### PRE-SHOT-11: the RAW itself is blurred

- Shot on the ultra-wide (lens 2) at ISO 228, 1/33 s. The finisher log says noise 0.9, detail 0.27, and no luma noise reduction ran.
- A plain develop of the DNG (no processing of ours) shows the same strong, one-direction smear across the whole frame.
- So the camera moved during the exposure. 1/33 s is inside the 1/(2 × 13 mm) handheld rule, so the shutter was not too slow for a still hand.
- The low noise figure comes from the blur, which averages the grain away.
- Nothing in the finisher touched this frame's detail. This shot is handled as its own item (a shake guard on the shutter), not here.

### PRE-SHOT-15: an enlarged crop, read at the wrong scale

| Shot | Session | Lens | Grain at 1 px | Grain 2 px wide | Energy above half resolution |
|---|---|---|---|---|---|
| PRE-SHOT-13 Food 2x | JPEG only | main (5) | 0.32 | 0.38 | 0.040 |
| PRE-SHOT-15 Concert 2x | RAW + JPEG | main (5) | 0.70 | 3.05 | 0.003 |
| PRE-SHOT-10 Landscape 1x | RAW + JPEG | main (5) | 2.90 | 2.71 | 0.065 |

- The last column is the power in the top quarter of frequencies over the 0.25 to 0.5 band, on a 1024 px centre crop.
- PRE-SHOT-15 has almost nothing above half resolution: it is a 2040 x 1530 crop of the binned 12 MP RAW-stream frame, enlarged 2x and sharpened by the camera.
- The same 2x in a JPEG-only session (PRE-SHOT-13, same scene and lens) is a full-detail sensor crop.
- The camera's enlargement turns its grain into blobs two or more pixels wide. Our noise reading uses a one-pixel kernel (Immerkær), which saw 0.5 levels, so:
  - luma noise reduction was skipped (it starts at 1.6);
  - coring was 1.0 instead of about 6;
  - sharpening ran at nearly full strength;
  - the 2.2 px texture band drew the blobs into worms.
- Measured on a synthetic crop-and-enlarge that matches those readings: the 1.23.x finish raised the 2 px grain from 3.03 to 3.78 (+25%).
- The DNG of a RAW + JPEG crop stays an uncropped 1x frame, so at 2x the RAW gives the user no detail that a sensor crop would not.

## Options

1. **Read noise at two scales, use the larger, when the camera enlarged a crop.**
   - Fixes the finisher for Pro, or any user preset with RAW at a zoom between lenses.
   - On its own, a Concert photo still has half its detail, because the camera threw it away before we saw it.
2. **Drop RAW where it costs the JPEG its detail.**
   - Concert becomes JPEG only, so the camera uses its sensor crop at 2x (PRE-SHOT-13 quality).
   - Its DNG was a 1x frame anyway.
   - User presets keep the format the user chose.
3. **Develop the 2x JPEG ourselves from the RAW (super-resolution from a burst).**
   - That is the image plan's RAW merge and super-resolution item, owned by the hub.
   - It is out of scope here, and it would still start from a 3 MP crop per frame.

**Chosen: 1 and 2 together.**

- Option 2 removes the cause for the built-in preset.
- Option 1 makes the finisher honest about grain it cannot see at one pixel, so an enlarged frame (Pro or a user preset with RAW at 2x) is cleaned and cored instead of sharpened into worms.
- Option 3 is the long-term path for RAW at crop zooms and stays with the hub.

## Design

- `LensMap.rawStreamEnlargement(zoom, lenses)` says how much a RAW-stream JPEG is enlarged: zoom over the serving lens's own zoom, or 1 at a lens's own zoom.
  - S25 Ultra: 2x → 2.0, 4x → 1.46, 10x → 1.98; 0.6x, 1x, 3x and 5x → 1.
- At the shutter, the engine sets `FinishSettings.enlargedCrop` when the capture has a RAW stream and the live zoom gives an enlargement of at least 1.2.
  - This covers Pro or a user preset with RAW at a pinch zoom.
  - The diagnostics log says "JPEG enlarged 2.0x, grain read at two scales".
- `NoiseEstimate.coarseSigma` runs the same tiled, low-percentile Immerkær reading on the photo binned 2x2, over the same tiles.
  - White one-pixel noise of σ reads σ/2 there (tested at 1, 2.8 and 4 levels).
  - Grain enlarged from a crop reads its own size.
- For an enlarged crop only, `NoiseEstimate.effective = max(sigma, coarseSigma)` feeds every decision in the finisher: the noise gate, the coring, the luma noise reduction strength (`CaptureDenoise.amountFor`) and the texture recovery after it.
  - No constant was retuned: the existing curves now get the grain the sharpening would actually amplify.
- Why it is gated on the capture, not on the pixels alone:
  - A soft photo taken at full size with texture edge to edge also reads high two pixels wide (`CaptureFinishTest.detailBringsBackSoftenedTexture` read 3.45).
  - The pixels cannot tell that texture from enlarged grain, but the capture knows whether it enlarged a crop.
  - So every photo taken at full size keeps exactly the 1.23.x reading.
- `DefaultPresets.CONCERT` saves JPEG only.
  - Built-in presets with a user override keep the user's own fields (`PresetOverrides`), so anyone who set RAW on Concert keeps RAW, and the finisher handles their enlarged JPEG.

## Effect on his photos (readings on the saved JPEGs)

- **Concert 2x** (PRE-SHOT-15): now a JPEG-only session, so the camera's sensor crop is used, as in PRE-SHOT-13. If the user puts RAW back on, the grain reads 3.05 instead of 0.70, so noise reduction 0.48, coring 6.1, detail 0.15 instead of 0.29.
- **Every photo taken at a lens's own zoom, and every JPEG-only photo**: no change, the same reading as 1.23.x.
- **A real enlarged input run through the enlarged path** (PRE-SHOT-45, a 5x frame grown back to size): 0.94 → 2.81, noise reduction 0.40, and the 2 px grain is cleaned instead of sharpened. See the sheet.

## Tests (`CropNoiseTest`)

- `enlargedGrainIsSeenAtTheCoarseScale`: a sharpened 2x enlargement reads under 1.6 at one pixel and 2.4 to 4.0 coarse.
- `fullResolutionGrainReadsTheSameAsBefore`: white noise at 1, 2.8 and 4 levels reads the same as before.
- `aPhotoTakenAtFullSizeKeepsTheOnePixelReading`: without the enlarged flag, the plan keeps the one-pixel reading and runs no noise reduction.
- `rawStreamEnlargementFollowsTheServingLens`: 1 at each lens's own zoom; 2.0 at 2x, 1.46 at 4x, 1.98 at 10x.
- `finisherCleansAndCoresEnlargedGrain`: luma noise reduction above 0.25, coring at least 4.4, detail below 80% of Light. **Fails on 1.23.x**: noise reduction 0.0.
- `finishingLeavesLessWormGrainThanBefore`: the 2 px grain goes down by at least 15%. **Fails on 1.23.x**: 3.03 → 3.78.
- `builtInRawPresetsSitOnALens`: no built-in preset saves RAW off a lens's own zoom. **Fails on 1.23.x**: Concert at 2x.

## Sheets

These are in `gate-1.24.0/c2-crop-noise/`:

- `cause-sensor-crop-vs-enlarged-crop.jpg`: PRE-SHOT-13 against PRE-SHOT-15 at the same scale. PRE-SHOT-13 had more light, so compare detail, not grain level.
- `finish-old-vs-new-5x-enlarged.jpg`: PRE-SHOT-45 as the camera saved it, with the 1.23.x finish, and with the new finish.

## Phone check

1. Shoot Concert at 2x in the same room light, before and after:
   - the new photo should be a full-detail JPEG at the main lens's JPEG size, with no worm grain at 100%;
   - no DNG is saved, by design.
2. In Pro with RAW + JPEG, pinch to 2x in dim light:
   - the log should say "JPEG enlarged 2.0x";
   - the JPEG should show no worms at 100%.
