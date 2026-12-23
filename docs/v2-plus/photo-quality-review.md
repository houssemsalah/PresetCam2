# PresetCam image quality review

Reviewed code: commit b3844d19 in /home/user/presetcam-iq-review. Nothing in the project was changed.

## 1. Short answer

**Does it beat iPhone and Samsung today? No.** Nothing in the evidence shows a win over either.
**Overall score: 5.5 / 10** for the results we can show, against about 9 for iPhone Pro and 8.5 for the S25 Ultra camera.

- At 1x in one dim room it is nearly equal to Samsung. That is a good base.
- At 5x and 0.6x it is clearly behind Samsung. Noise is the reason. At 0.6x straight lines also bend.
- The app's own RAW HDR photo can look good, but on 4 of 9 test scenes it came out smeared, soft, dark or dull, and on 1 it turned the photo purple.
- The editor and looks are the strongest part.

**The score has a big limit.** Every phone photo we have is from 21 December. All later quality fixes have no phone photo behind them. The current version may be better than the photos show. Section 8 lists the shots that would settle it.

## 2. What the evidence is

| Evidence | What it is | What it can prove |
|---|---|---|
| docs/evidence, 129 files | All 640 px wide, no EXIF, no colour profile, no gain map | Colour, brightness, strong noise. Not fine detail |
| Same-scene pairs | 3 only: 1x, 5x, 0.6x against Samsung. One indoor scene | A small direct comparison |
| About 20 look photos | Colour stripes instead of the picture (bug R23, marked fixed) | Nothing about looks |
| 9 public HDR+ bursts | I ran the app's real merge and develop code on them. They were not named in the tuning commits | The current RAW HDR code at full size |
| Editor test images | Public sample portraits, processed in the emulator | Looks and retouch |

Missing completely: any iPhone photo, any phone photo of a person, daylight outdoors, video, macro, and any full-size file.

The HDR+ comparison is against Google phones from 2014-2016, not against today's iPhone or Samsung. Those bursts are also darker by design than an S25 burst.

## 3. What I measured

### Against Samsung (640 px copies)

Noise is the variation in flat areas. Lower is better. The three numbers are dark, middle and bright areas.

| Zoom | PresetCam noise | Samsung noise | Mean colour difference (dE00) | Verdict |
|---|---|---|---|---|
| 1x | 0.91 / 0.50 / 0.63 | 0.87 / 0.50 / 0.66 | 2.5 | Near tie. PresetCam slightly brighter and yellower |
| 5x | 1.62 / 1.98 / 1.43 | 0.39 / 0.49 / 0.66 | 4.3 | Samsung clearly better. PresetCam about 4x noisier in dark and middle areas, and darker |
| 0.6x | 0.74 / 0.96 / 0.60 | 0.17 / 0.63 / 0.40 | 1.9 | Samsung better. The door frame bends in PresetCam |

### RAW HDR, current code, 9 bursts

| Burst | Result against Google HDR+ |
|---|---|
| City hall, gourds, coaster, window portrait | Good. dE 2.7-3.3. Natural colour and usable detail |
| Backlit selfie | Skin and hair smeared. Fine detail 2.5 against 5.5 |
| Church | Much too dark (median L* 17 against 25) and colour lost (chroma 12 against 20) |
| Night street | Clean, but dull (chroma 8 against 12) |
| Dog in flowers | Softer, greyer greens. Fine detail 2.9 against 7.7 |
| Living room | **Whole photo purple.** One frame alone is correct |

HDR+ sharpens strongly, so its higher detail number is partly sharpening.
Develop took 10-16 s per photo on this server. That is not a phone timing.

## 4. Main findings

**A. The RAW noise meter reads texture as noise.** Confirmed.
`domain/raw/RawDenoise.kt:369-401`. It compares the two green pixels in each block. In hair, skin or leaves they differ because of detail. On smooth scenes it matches the camera's own noise data (0.0174 against 0.0169). On textured scenes it reads up to 2x too high (church: 0.0350 against 0.0177). The app then smooths real detail, and also lowers colour, clarity and sharpening.
I tested a fix in a private copy. Selfie fine detail rose from 2.49 to 3.21 and forehead lines came back. Church window colours came back, with a little more grain. The city hall, coaster and window portrait barely changed. The dog did not change, because that file has no noise data.

**B. Purple photo from a number overflow.** Confirmed.
`domain/raw/RawDng.kt:100-110`. The merge multiplies the black level by 4. When a file stores it as a very large fraction, the 32-bit number overflows. Whether S25 files store it that way is not known. The fix is tiny.

**C. RAW HDR does not capture more highlights.** From code.
`camera/CameraEngine.kt:3365`. All 8 frames use the same exposure. A highlight that is clipped in one is clipped in all. The label in `MultiFrame.kt:27` promises "more highlight detail". Frames are also saved one at a time, which gives more time for shake.

**D. Noise settings ignore the lens.** Code confirmed; it is the likely cause of the 5x and 0.6x noise, not proven.
`domain/DetailTuner.kt:86` uses ISO 200 and 800 for every lens. The 5x and 0.6x sensors have about a third of the main sensor's area, so the same ISO is noisier there.

**E. Blues are pushed to one shade in RAW HDR.** Confirmed by calculation.
`domain/raw/RawLook.kt:27-31`. Input hues 236-272 all land on 268-272, and between 245 and 262 the order reverses. Different blues become the same blue. Teal objects also turn blue.

**F. Wide-gamut photos with a look may lose colour.** Code risk. Check needed.
`processing/PhotoFilter.kt:434`. The result is labelled sRGB even if the input is Display P3. This matters only if the phone hands the app P3 files. The editor already handles this correctly.

**G. The HDR glow on merged RAW photos is a guess.** From code.
`CameraEngine.kt:2876` and `HighlightGainMap.kt`. It brightens anything near white, including white paper. The HDR bracket mode does this properly with `SceneGainMap`.

**H. Smart, Night and HDR modes merge finished 8-bit JPEGs.** From code.
The phone has already cut highlights and smoothed detail. This limits how far those modes can go. Samsung and Apple merge RAW data.

**I. Night and Smart failed on the phone.** Measured on 21 December. They ran out of memory and saved one frame. A fix exists, but no phone test does.

### Ideas I checked and dropped

- **Banding from several 8-bit steps:** not seen. Two skies had no missing levels and were about as smooth as HDR+.
- **RAW merge always softens:** not proven. One scene lost 16% fine detail, two gained.

## 5. Ratings

The PresetCam column is what the evidence supports. The other columns are estimates from published reviews, not my own tests.

| Category | PresetCam | iPhone Pro | S25 Ultra | Confidence | Basis |
|---|---|---|---|---|---|
| Daylight main | 6.5 | 9 | 8.5 | Low | No phone daylight photo; 1x indoor tie |
| Zoom 3x / 5x | 4.5 | 8.5 | 8.5 | Medium for 5x | 5x pair; 3x not measured |
| Ultrawide | 5 | 8.5 | 8 | Medium | 0.6x pair |
| Low light / night | 4 | 9 | 8.5 | Medium | Phone failures; HDR+ night burst |
| Portrait | 5 | 8.5 | 8.5 | Low | 3x saved as 1x on 21 Dec; fix untested |
| Skin / selfie | 5.5 | 9 | 8 | Low | No phone photo of a person; RAW smears |
| Macro | 5 | 8 | 8.5 | Very low | Not measured |
| HDR / highlights | 5 | 9 | 8.5 | Medium | Code and HDR+ bursts |
| Colour / white balance | 6.5 | 9 | 8 | Medium | 1x close; RAW blues wrong |
| Detail / texture | 5.5 | 8.5 | 8 | Medium | HDR+ crops; no full-size phone file |
| Noise | 4.5 | 8.5 | 8.5 | Medium | 3 pairs |
| Video | 5 | 9.5 | 8.5 | Very low | Code only; 4K30 maximum |
| Editor output | 8 | 7.5 | 8 | Medium | Code and emulator samples |
| Reliability | 4.5 | 9.5 | 9 | Medium | 71 fails, 144 partial of 254 lab tests |
| **Overall** | **5.5** | **9** | **8.5** | Medium-low | Judgement, not an average |

Published reviews generally put the iPhone 17 Pro ahead in low light, skin tones and natural detail. Zoom results are mixed.

## 6. What the app can and cannot reach

**Hard or impossible for a third-party app on this phone:** Samsung's private RAW merge and AI processing, 50/200 MP capture, 4K60, 8K. The phone does not offer these to the app.

**Where it can realistically win:**
- Natural detail with less sharpening
- Consistent, editable colour and looks
- RAW control and a clear, repeatable result
- Skin that is not smoothed unless asked

"Better than Samsung on everything" is not realistic. "More natural than Samsung in good light, with better looks and control" is.

## 7. Plan

Put each change behind its own switch. Compare old and new on the same files before making it the default.

### Step 1: safe and small

**1. Noise meter cap** (finding A). In `RawDenoise.of`, replace the return at line 401. `effectiveFrames` is `1 + (frames - 1) * meanWeight`, both already in `RawMerge.Result`. Pass it through `RawDevelop.Settings`. Both calls at `RawDevelop.kt:333` and `:358` need it.

```kotlin
val planes = (profile?.size ?: 0) / 2
if (profile == null || planes == 0) return RawDenoise(fitS, fitO)
val k = 1.2 / max(1.0, effectiveFrames)
val s = (0 until planes).sumOf { profile[it * 2] } / planes * k
val o = (0 until planes).sumOf { profile[it * 2 + 1] } / planes * k
return RawDenoise(min(fitS, s), min(fitO, o))
```

My test used 0.75 x frame count in place of `effectiveFrames`, so re-run it with the real value. For files without noise data, measure only on the flattest 20% of blocks.
Gain: about +29% fine detail on the selfie. Risk: a little more grain. Guard: flat-patch noise must not rise more than 15% on the smooth scenes.

**2. Overflow fix** (finding B). In `RawDng.scaleBlack`, divide the denominator when it divides evenly, else rewrite the fraction using `Long`:

```kotlin
val num = read32(out, pos).toLong() and 0xFFFFFFFFL
val den = read32(out, pos + 4).toLong() and 0xFFFFFFFFL
if (num * scale <= 0xFFFFFFFFL) put32(out, pos, (num * scale).toInt())
else { put32(out, pos, (num.toDouble() / den * scale * 65536).roundToLong().toInt()); put32(out, pos + 4, 65536) }
```

Test: numerator 4294967295, denominator 82138896, scale 4 must give 209.16.

**3. Lens-aware noise settings** (finding D). In `CameraEngine.adaptDetail` (4408), before `state.tuner.update(iso)`, use `iso * mainSensorArea / activeLensArea`. Find the active lens from `LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID`. The factors are 1 for main, 4.8 for 3x, 2.9 for 5x and 2.9 for 0.6x.
Before coding, prove the cause: shoot 5x with noise reduction forced to high quality, then with today's setting.
Target: 5x noise within 1.5x of Samsung. Risk: softer texture on zoom. Main lens is unchanged.

**4. Blue hue fix** (finding E). In `RawLook.kt:30-31` set `SKY_TO = 292.0` and `SKY_TURN = 24.0`. The order of blues is then always kept (lowest slope 0.36 instead of -0.33). A cyan sky at hue 230 moves to 253 instead of 260, so re-check the original 9 bursts. Add a test that output hue always rises with input hue.

**5. Keep the colour label** (finding F). In `PhotoFilter.draw` line 434:

```kotlin
return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888, true, source.colorSpace ?: ColorSpace.get(ColorSpace.Named.SRGB))
```

Also log the input colour space once per photo. No change for sRGB photos.

**6. Honest label.** Until step 7 is done, change `MultiFrame.kt:27` to "cleaner shadows".

### Step 2: medium

**7. Real highlight protection in RAW HDR** (finding C).
- Queue the frames together, as `takeQueued` (3009) already does, instead of waiting for each save.
- When more than 0.5% of preview pixels are clipped, shoot all frames at -1 EV. Use -1.7 EV above 3%.
- Develop with `exposureEv` set to the same amount up.
- Do not mix exposures yet: `RawMerge` limits the brightness match to 0.7-1.4x.

Target: at least 1 stop more highlight detail. Risk: noisier shadows, partly paid back by the 8 frames. Guard: no change when nothing clips.

**8. True HDR glow for RAW HDR** (finding G). Build the gain map in `RawDevelop` from the linear image before the highlight curve: `log2(linear / displayed)`, limited to 0-2 stops, at quarter size. Attach it in `developRawFusion`. White paper must then not glow.

**9. Brighter, richer dark scenes.** The church and night street were dark and dull. Do fix 1 first, because the wrong noise value also lowers colour. Then re-measure before touching `RawExposure`. Target: median brightness within 4 L* of the reference.

**10. Ultrawide lines.** Log whether the phone offers distortion correction and which mode the photo really used. If it is not applied, correct the photo using `LENS_DISTORTION` and `LENS_INTRINSIC_CALIBRATION`. Use one resample only. Test with a door frame or tiles.

**11. Prove Night and Smart** (finding I). Run 20 shots of each in a row. Require 20 of 20 merged and no memory failure.

### Step 3: big bets

- **RAW merge for Smart and Night** instead of finished JPEGs. This is the largest possible gain in detail and highlights. Keep the JPEG path as the fallback.
- **Better alignment in RawMerge:** choose the sharpest frame as the base, overlap the tiles, and align to part of a pixel. Do it only after proving a gain, since my softness results were mixed.
- **Faster develop:** run it on several threads or the GPU. It uses one thread today.
- **P3 output** for RAW HDR.

### Do not break

- The 1x result, and Samsung's own tone curve kept in `applyTone`
- Skin protection inside looks
- The GPU check in `PhotoFilter` that catches a wrong render
- Editor working precision, dither, P3 and gain map handling
- The fallback to the camera JPEG when RAW develop fails
- Halo limits in sharpening

## 8. Phone test shots

Send **original full-size files**, not screenshots or chat copies. For each scene shoot PresetCam, then Samsung, then an iPhone if one is available.

1. Outdoor daylight, 1x, with trees and sky
2. Same place at 0.6x, with a straight building edge
3. Same place at 3x and 5x
4. Indoor, dim, 1x and 5x
5. Person near a window, 1x, back camera
6. Same person, front camera
7. Same person, Portrait at 3x
8. Bright window from inside: normal, HDR, RAW HDR
9. Night street: Night mode, handheld
10. Something small at 5 cm
11. Clear blue sky with a blue or teal object: normal, RAW HDR, one look
12. 10 seconds of 4K video while walking

Shots 1, 4, 5, 8 and 9 matter most.

## 9. What I could not check

- Real phone output of the current version
- Fine detail, EXIF, P3 and gain maps from the phone
- Any iPhone photo
- Video, panorama, motion photo and macro results. I read only part of that code
- Phone speed of the current RAW HDR
- DxOMark and similar pages could not be opened, so I relied on search summaries

## 10. Comparison images

All in /tmp/claude-0/s/192139277751/scratchpad/iq/crops/

- pair_1_PresetCam-left_Samsung-right.jpg
- pair_5_PresetCam-left_Samsung-right.jpg
- pair_0.6_PresetCam-left_Samsung-right.jpg
- rawhdr_heldout_A_PresetCam-left_HDRplus-right.jpg
- rawhdr_heldout_B_PresetCam-left_HDRplus-right.jpg
- rawhdr_100pct_crops_PresetCam-left_HDRplus-right.jpg
- noisefix_selfie_now_fixed_HDRplus.jpg (now, with fix, Google)
- purple_burst_vs_single_vs_HDRplus.jpg

Review sources: [Tom's Guide S25 Ultra](https://www.tomsguide.com/phones/i-shot-over-200-photos-with-the-iphone-17-pro-max-vs-galaxy-s25-ultra-heres-the-winner), [Notebookcheck](https://www.notebookcheck.net/iPhone-17-Pro-Max-Apple-s-new-camera-outperforms-Samsung-Galaxy-S25-Ultra-in-first-reviews.1120330.0.html), [Tom's Guide S26 Ultra](https://www.tomsguide.com/phones/i-shot-200-photos-with-galaxy-s26-ultra-vs-iphone-17-pro-max-theres-a-clear-winner), [DXOMARK S26 Ultra](https://www.dxomark.com/samsung-galaxy-s26-ultra-camera-test/)
